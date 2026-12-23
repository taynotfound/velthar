#!/usr/bin/env python3
"""Turns tools/courses/<lang>.txt into app/src/main/assets/courses/<lang>.json.

Line format:  sentence | word-for-word German | word-for-word English | German | English
              (Japanese: sentence cut into words @ romaji). "!" = the unit's note (German | English).
Every sentence is looked up in Tatoeba (CC BY 2.0): it must be written, or rated correct, by a native speaker.
sources.json keeps the evidence (sentence id, author, "written"/"reviewed"), so a rebuild needs no download.
  build.py                  rebuild the JSON from sources.json
  build.py --verify DIR     look every sentence up again; DIR holds the Tatoeba exports
      per_language/<l>/<l>_sentences_detailed.tsv.bz2 as <l>.tsv.bz2, user_languages.tar.bz2, users_sentences.csv
"""
import bz2, json, re, sys, tarfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[1] / "app/src/main/assets/courses"
ISO = {"it": "ita", "es": "spa", "fr": "fra", "en": "eng", "ru": "rus", "ja": "jpn", "de": "deu"}
UNITS = ["hello", "me", "food", "way", "time", "shop", "feel", "past"]

def words(s):
    """Split at spaces; a lone "?" or "!" (French) belongs to the word before it."""
    out = []
    for w in s.split():
        if out and not re.search(r"\w", w): out[-1] += "\u00a0" + w
        else: out.append(w)
    return out

def key(s): return re.sub(r"[\s\u202f\u00a0.!?。！？¿¡…]", "", s.replace("’", "'")).lower().replace("ё", "е")

def parse(lang):
    units, errors = [], []
    for n, raw in enumerate((HERE / f"{lang}.txt").read_text("utf8").splitlines(), 1):
        if raw.startswith("# "): units.append({"id": raw[2:].strip(), "de": "", "en": "", "items": []}); continue
        if raw.startswith("!"):
            units[-1]["de"], units[-1]["en"] = (x.strip() for x in raw[1:].split("|")); continue
        t, gde, gen, de, en = (x.strip() for x in raw.split("|"))
        t, _, rom = t.partition("@")
        w = words(t); item = {"t": ("" if lang == "ja" else " ").join(w), "w": w}
        for name, g in (("r", rom), ("gd", gde), ("ge", gen)):
            if not g: continue
            item[name] = g.split()
            if len(item[name]) != len(w): errors.append(f"{lang}:{n} {name}: {len(item[name])} for {len(w)} words: {raw}")
        if de: item["de"] = de
        if en: item["en"] = en
        if ("gd" in item) != ("de" in item) or ("ge" in item) != ("en" in item) or (lang == "ja" and not rom): errors.append(f"{lang}:{n} incomplete")
        units[-1]["items"].append(item)
    if [u["id"] for u in units] != UNITS: errors.append(f"{lang}: units {[u['id'] for u in units]}")
    errors += [f"{lang}/{u['id']}: {len(u['items'])} sentences" for u in units if len(u["items"]) != 8]
    ks = [key(i["t"]) for u in units for i in u["items"]]
    errors += [f"{lang}: twice: {k}" for k in set(ks) if ks.count(k) > 1]
    return units, errors

def evidence(lang, d):
    want = {key(i["t"]) for u in parse(lang)[0] for i in u["items"]}
    natives = set()
    with tarfile.open(d / "user_languages.tar.bz2") as tar:
        for m in tar.getmembers():
            if m.name.endswith(".csv"):
                for r in tar.extractfile(m).read().decode("utf8").split("\n"):
                    p = r.split("\t")
                    if len(p) > 2 and p[0] == ISO[lang] and p[1] == "5": natives.add(p[2])
    hits = {}
    with bz2.open(d / f"{ISO[lang]}.tsv.bz2", "rt", encoding="utf8") as f:
        for r in f:
            p = r.rstrip("\n").split("\t")
            if key(p[2]) in want: hits[p[0]] = (key(p[2]), p[3])
    found = {}
    for i, (k, a) in hits.items():
        if a in natives: found.setdefault(k, [int(i), a, "written"])
    with open(d / "users_sentences.csv", encoding="utf8") as f:
        for r in f:
            p = r.split("\t")
            if len(p) > 2 and p[2] == "1" and p[1] in hits and p[0] in natives:
                k, a = hits[p[1]]; found.setdefault(k, [int(p[1]), a if a != "\\N" else "", "reviewed"])
    return lang, found

if __name__ == "__main__":
    src = HERE / "sources.json"
    if len(sys.argv) > 2 and sys.argv[1] == "--verify":
        with ProcessPoolExecutor() as ex: got = dict(ex.map(evidence, ISO, [Path(sys.argv[2])] * len(ISO)))
        src.write_text(json.dumps({l: dict(sorted(got[l].items())) for l in ISO}, ensure_ascii=False, indent=0) + "\n", "utf8")
    sources = json.loads(src.read_text("utf8")); bad = []; OUT.mkdir(parents=True, exist_ok=True)
    for lang in ISO:
        units, errors = parse(lang); bad += errors; missing = []
        for u in units:
            for i in u["items"]:
                e = sources[lang].get(key(i["t"]))
                if e: i["id"], i["by"] = e[0], e[1]
                else: missing.append(i["t"])
        (OUT / f"{lang}.json").write_text(json.dumps({"lang": lang, "units": units}, ensure_ascii=False, separators=(",", ":")), "utf8")
        print(lang, sum(len(u["items"]) for u in units), "sentences; without a native speaker's evidence:", missing or "none")
    if bad: sys.exit("\n".join(bad))
