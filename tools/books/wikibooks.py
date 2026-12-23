#!/usr/bin/env python3
"""Reads the Wikibooks in shelf.json out of the official dumps and writes them as plain text.
  pip install mwparserfromhell
  wikibooks.py DUMP_DIR OUT_DIR      DUMP_DIR holds de.xml.bz2 and en.xml.bz2
                                     (dumps.wikimedia.org/<l>wikibooks/latest/<l>wikibooks-latest-pages-articles.xml.bz2)
"""
import bz2, html, json, re, sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path
import mwparserfromhell as mw

SHELF = json.loads((Path(__file__).parent / "shelf.json").read_text("utf8"))
# Talk, housekeeping, templates, giant generated tables and old literature: nothing a lesson can use.
SKIP = re.compile(r"Vorlage|TOPNAV|TOC|Navigation|Discussion|Q&A|Reader/|Projekt|Weblinks|Autoren|Authors|Contributors|Archive|Inhaltsverzeichnis|Contents|Print|Druck|Template|"
                  r"Konjugationstabelle|Kunyomi|Verb conjugation table|Sandbox|To ?Do|Typing|Video games|Glaciology|Hanafi|Eselsbrücke|Cover|Planning|Lizenz|Quellen|External|Test", re.I)
DROP = re.compile(r"^(#|!|:|vorlage|navigation|toc|audio|bookcat|bookcategory|regal|wikipedia|text default color|stage|newpage|sectstub|color|colour|absatz|prettytable|japanese kana$|ref$|"
                  r"radical|participio|subjuntivo|presente|gerundio|benutzer|user:|.*topnav|.*footer|.*nav|status|print|merge|cleanup|clear|category|displaytitle|listen|wikify|shortcut)", re.I)

def table(m):
    rows = []
    for row in re.split(r"\n\s*\|-[^\n]*", m.group(0)[2:-2]):
        cells = []
        for line in row.split("\n"):
            line = line.strip()
            if not line or line[0] not in "|!" or line.startswith("|+"): continue
            for c in re.split(r"\|\||!!", line[1:]):
                c = re.sub(r"^\s*(?:[\w-]+\s*=\s*(?:\"[^\"]*\"|\S+)\s*)+\|(?!\|)", "", c).strip()
                if c: cells.append(c)
        if cells: rows.append(" – ".join(cells))
    return "\n\n" + ";\n".join(rows) + ".\n\n"

def text(wiki):
    x = re.sub(r"<!--.*?-->|<ref[^>/]*/>|<ref.*?</ref>|<gallery.*?</gallery>|<math.*?</math>", "", wiki, flags=re.S)
    x = re.sub(r"\[\[(?:Datei|Bild|File|Image|Kategorie|Category|[a-z]{2,3}):[^\[\]]*(?:\[\[[^\]]*\]\][^\[\]]*)*\]\]", "", x, flags=re.I)
    x = re.sub(r"<br\s*/?>", " ", x)
    for _ in range(4):                       # innermost templates first
        def t(m):
            p = m.group(1).split("|"); name = p[0].strip()
            if DROP.match(name): return ""
            args = [re.sub(r"^\s*\d+\s*=", "", a).strip() for a in p[1:]]
            return " – ".join(a for a in args if a and not re.match(r"^[\w-]+\s*=", a) and len(a) < 400)
        x = re.sub(r"\{\{([^{}]*)\}\}", t, x)
    for _ in range(3): x = re.sub(r"\{\|(?:(?!\{\||\|\}).)*\|\}", table, x, flags=re.S)
    x = re.sub(r"^=+\s*(.*?)\s*=+\s*$", r"\n\n\1\n\n", x, flags=re.M)
    x = mw.parse(x).strip_code()
    x = re.sub(r"\{\{|\}\}|\{\||\|\}|__\w+__|'{2,}", "", x)
    x = re.sub(r"</?[a-zA-Z][^<>]*>?", " ", x)                     # tags the parser gave up on
    x = re.sub(r"^\s*[*#:;|]+\s*", "", x, flags=re.M)
    x = re.sub(r"^\s*(begin|end|\d+px|align=.*|class=.*|style=.*)\s*$", "", x, flags=re.M)
    x = re.sub(r"[ \t]+", " ", x)
    return re.sub(r"\n\s*\n+", "\n\n", x).strip()

def run(args):
    wiki, dumps, out = args
    books = {b["book"]: [] for b in SHELF["wikibooks"] if b["wiki"] == wiki}
    rx = re.compile(r"^(" + "|".join(books) + r")(?:$|[/:]\s*(.*))")
    title = body = None; hit = None
    for r in bz2.open(Path(dumps) / f"{wiki}.xml.bz2", "rt", encoding="utf8"):
        if "<title>" in r:
            title = html.unescape(re.search("<title>(.*?)</title>", r)[1]); hit = rx.match(title); body = None
            if hit and SKIP.search(hit[2] or ""): hit = None
        elif not hit: continue
        elif "<redirect" in r: hit = None
        else:
            if "<text" in r: body = []; r = re.sub(r".*?<text[^>]*>", "", r)
            if body is not None:
                body.append(r.split("</text>")[0])
                if "</text>" in r:
                    t = text(html.unescape("".join(body)))
                    if len(t) > 400: books[hit[1]].append((hit[2] or "Einführung", t))
                    hit = None
    for b, pages in books.items():
        pages.sort(key=lambda p: (not re.search(r"intro|einleit|einführ|lesson|lektion|level", p[0], re.I), [int(x) if x.isdigit() else 0 for x in re.findall(r"\d+", p[0])], p[0]))
        (Path(out) / f"wiki-{wiki}-{b}.txt").write_text("\n\n".join(f"{n.split('/')[-1].strip()[:70]}\n\n{t}" for n, t in pages), "utf8")
        print(wiki, b, len(pages), "pages", sum(len(t) for _, t in pages), "chars")

if __name__ == "__main__":
    with ProcessPoolExecutor() as ex: list(ex.map(run, [(w, sys.argv[1], sys.argv[2]) for w in ("de", "en")]))
