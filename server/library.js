// Velthar library: books the companions can read from. Full-text search (BM25) over passages, no dependencies.
// Books are added by the admin only (text, or a public-domain import from Project Gutenberg); the app asks for
// a few passages that fit the conversation and the companion weaves them in, in their own words.
'use strict';
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const STOP = new Set(('der die das den dem des ein eine einer eines einem einen und oder aber nicht ist sind war waren wird werden ' +
  'hat haben hatte ich du er sie es wir ihr mich dich sich mir dir uns euch mit von zu zum zur im in an am auf aus bei für ' +
  'über unter nach vor als wie so auch noch nur schon dann wenn dass daß was wer wo man kann können muss soll will mein dein ' +
  'sein ihre ihr diese dieser dieses jener sehr mehr ganz doch ja nein hier da dort nun also denn weil ob bis um ohne gegen ' +
  'the a an and or but not is are was were be been to of in on at by for with from as that this these those it its he she ' +
  'they we you i me my your his her our their what which who will would can could should do does did have has had so if then ' +
  // chat filler: says nothing about the topic
  'hallo hey hi erzähl erzähle erzählst sag sagst zeig zeigst bitte danke heute morgen gestern geht gehts gut mal gerade wirklich einfach ' +
  'etwas viel viele immer wieder jetzt gern gerne okay ok klar genau eigentlich vielleicht irgendwie bisschen weißt glaube denke finde ' +
  'machen mache macht gemacht tun tust bin bist hast habe hab gibt gib komm kommst lass uns euch deinen deine deinem deiner meinen meine meinem meiner ' +
  'tell show please today thanks really just maybe know think').split(/\s+/));

/** Lowercase words, crude German/English stemming so "Gespräche" finds "Gespräch". */
function tokens(s) {
  return String(s).toLowerCase().normalize('NFC').match(/[\p{L}\p{N}]{2,}/gu)?.filter(w => !STOP.has(w))
    .map(w => w.length > 5 ? w.slice(0, 5) : w) ?? [];   // German bends words at the end: a 5-letter prefix finds härten/härtet, Entschuldigung/entschuldigen
}

/**
 * Is somebody asking for knowledge, or telling a tale's worth of topic? Only then do the AIs look things up; small talk, feelings
 * and actions ("Ich öffne die Tür") never do. Whether a passage really answers it is decided afterwards (server.js, pick).
 */
const ASKS = new RegExp('(?:^|[^\\p{L}])(?:' + [
  'was (?:ist|sind|war|waren|bedeutet|bedeuten|heißt|besagt|passiert)', 'was (?:weißt|weisst|kannst) du', 'wer (?:ist|war|waren|hat|sind)', 'wie (?:\\p{L}+ ){0,2}(?:funktionier|entsteh|mach|bau|schmied|brau|koch|heil|stell|nenn|nannt|leb|kämpf|heiß|heiss|sah|war|wurd|wird|werd|geht das|geht ein)\\p{L}*',
  'warum', 'wieso', 'weshalb', 'woher', 'woran', 'womit', 'wozu', 'wodurch', 'wofür', 'welche[rsnm]?', 'kennst du', 'weißt du', 'weisst du', 'erklär\\p{L}*', 'bring(?:st)? mir', 'lehr\\p{L}* mich',
  'erzähl\\p{L}*(?: \\p{L}+){0,3} (?:von|vom|über|sage\\p{L}*|legende\\p{L}*|märchen|mythos|mythen|geschichte\\p{L}*)', '(?:sage|legende|märchen|mythos|mythen|rezept|bedeutung) (?:von|vom|über|für|der|des)',
  'what (?:is|are|was|were|does|do you know)', 'who (?:is|was|were)', 'how (?:do|does|did|is|are|was|were|to)', 'why', 'where does', 'which', 'do you know', 'explain', 'teach me', 'tell me (?:about|of|more|a (?:story|tale|legend|myth)|the (?:story|tale|legend|myth))',
].join('|') + ')(?=$|[^\\p{L}])', 'iu');
const asksForKnowledge = s => ASKS.test(String(s).replace(/\*[^*]*\*/g, ' '));

/** About 700 characters around the rarest word that was asked for, so the reader sees the place and not the start of the page. */
function excerpt(text, words, size = 700) {
  if (text.length <= size) return text;
  const low = text.toLowerCase();
  const at = [...words].sort((a, b) => b.idf - a.idf).map(w => low.search(new RegExp('(?<![\\p{L}\\p{N}])' + w.stem, 'u'))).find(i => i >= 0) ?? 0;
  let from = Math.max(0, Math.min(at - 200, text.length - size));
  if (from) { const s = text.slice(from, at).search(/[.!?]\s+\S/); from += s >= 0 ? s + 2 : Math.max(0, text.slice(from).indexOf(' ') + 1); }
  return (from ? '… ' : '') + text.slice(from, from + size).trim();
}

/** Paragraphs grouped into ~1000-character passages; a heading (short line) travels with what follows. */
function chunk(text) {
  const paras = String(text).replace(/\r/g, '').split(/\n\s*\n/).map(p => p.replace(/\s*\n\s*/g, ' ').trim()).filter(Boolean);
  const out = []; let cur = ''; let heading = '';
  const flush = () => { if (cur.trim()) out.push({ heading, text: cur.trim() }); cur = ''; };
  for (const p of paras) {
    if (p.length < 80 && !/[.!?:;,]$/.test(p) && /^[\p{Lu}\dIVX]/u.test(p)) { flush(); heading = p.slice(0, 120); continue; }
    if (cur && cur.length + p.length > 1100) flush();
    if (p.length > 1600) { for (let i = 0; i < p.length; i += 1000) { flush(); cur = p.slice(i, i + 1000); } continue; }
    cur += (cur ? '\n\n' : '') + p;
  }
  flush();
  return out.map((c, i) => ({ i, ...c }));
}

/** Project Gutenberg wraps every text in a licence header and footer; the book is what's between. */
function stripGutenberg(t) {
  const s = t.search(/\*\*\*\s*START OF (THE|THIS) PROJECT GUTENBERG[^\n]*\n/i);
  const e = t.search(/\*\*\*\s*END OF (THE|THIS) PROJECT GUTENBERG/i);
  return t.slice(s >= 0 ? t.indexOf('\n', s) + 1 : 0, e >= 0 ? e : undefined).trim();
}

function createLibrary(dataDir) {
  const DIR = path.join(dataDir, 'library');
  fs.mkdirSync(DIR, { recursive: true });
  const books = new Map();          // id -> book (with chunks)
  // Compact index: passages are numbered; a term's postings are one flat number array [passage, tf, passage, tf, …].
  // A Map per passage cost ~600 MB for 340 books and froze the 1 GB container; flat arrays need a fraction of that.
  // Adding a book only appends; a replaced or removed book leaves dead passages until the next compaction.
  let index = new Map();            // term -> number[]
  let pBook = [], pChunk = [], pLen = [];   // per passage: book object, chunk number, length in tokens
  let alive = 0, aliveLen = 0, dead = 0;
  const live = n => books.get(pBook[n].id) === pBook[n];

  function addToIndex(b) {
    for (const c of b.chunks) {
      const n = pBook.length;
      const tf = new Map();
      const ts = tokens((c.heading || '') + ' ' + c.text + ' ' + b.title);
      for (const t of ts) tf.set(t, (tf.get(t) || 0) + 1);
      for (const [t, k] of tf) { let post = index.get(t); if (!post) index.set(t, post = []); post.push(n, k); }
      pBook.push(b); pChunk.push(c.i); pLen.push(ts.length);
      alive++; aliveLen += ts.length;
    }
  }
  function dropFromIndex(b) {
    let len = 0; for (let n = 0; n < pBook.length; n++) if (pBook[n] === b) len += pLen[n];
    alive -= b.chunks.length; aliveLen -= len; dead += b.chunks.length;
  }
  function rebuild() {
    index = new Map(); pBook = []; pChunk = []; pLen = []; alive = 0; aliveLen = 0; dead = 0;
    for (const b of books.values()) addToIndex(b);
  }
  const compactIfNeeded = () => { if (dead > 2000 && dead > alive / 4) rebuild(); };

  for (const f of fs.readdirSync(DIR).filter(f => f.endsWith('.json'))) {
    try { const b = JSON.parse(fs.readFileSync(path.join(DIR, f), 'utf8')); books.set(b.id, b); } catch { /* skip broken file */ }
  }
  rebuild();

  const meta = b => ({ id: b.id, title: b.title, author: b.author, year: b.year, lang: b.lang, tags: b.tags, source: b.source,
    license: b.license, summary: b.summary, passages: b.chunks.length, added: b.added });

  function add({ title, author = '', year = '', lang = 'de', tags = [], source = '', license = '', summary = '', text }) {
    title = String(title || '').trim().slice(0, 200);
    if (!title || !text || String(text).length < 200) throw Object.assign(new Error('title and text (200+ chars) needed'), { status: 400 });
    const id = crypto.createHash('sha256').update(title + '|' + author).digest('hex').slice(0, 12);
    const b = { id, title, author: String(author).slice(0, 120), year: String(year).slice(0, 20), lang: String(lang).slice(0, 5),
      tags: (Array.isArray(tags) ? tags : String(tags).split(',')).map(t => String(t).trim().toLowerCase()).filter(Boolean).slice(0, 12),
      source: String(source).slice(0, 300), license: String(license).slice(0, 120), summary: String(summary).slice(0, 600),
      added: new Date().toISOString(), chunks: chunk(text) };
    if (!b.chunks.length) throw Object.assign(new Error('no text found'), { status: 400 });
    fs.writeFileSync(path.join(DIR, id + '.json'), JSON.stringify(b));
    const old = books.get(id);
    books.set(id, b);
    if (old) dropFromIndex(old);
    addToIndex(b);
    compactIfNeeded();
    return meta(b);
  }

  function remove(id) {
    const old = books.get(id);
    if (!old) return false;
    books.delete(id);
    try { fs.unlinkSync(path.join(DIR, id + '.json')); } catch { /* gone already */ }
    dropFromIndex(old);
    compactIfNeeded();
    return true;
  }

  /** BM25 over passages. Returns the best passages, at most two per book so one long book can't drown the rest. */
  // strict (for AI lookups): small talk ("Ich liebe dich") finds nothing; a passage needs two shared words or a strong single match.
  // whole: ranked again by whole words – the five-letter stems find plenty, but "versch…" is not "verschwunden"; rare words count most.
  function search(q, { limit = 5, book = '', tag = '', lang = '', strict = false, whole = false } = {}) {
    const terms = [...new Set(tokens(q))].slice(0, 24);
    if (!terms.length) return [];
    const N = alive || 1, k1 = 1.4, bb = 0.75, avg = aliveLen / N || 1;
    const score = new Map(), hits = new Map();
    for (const t of terms) {
      const post = index.get(t);
      if (!post) continue;
      const df = post.length / 2;      // dead passages count too until compaction: a slightly low idf, harmless
      const idf = Math.log(1 + (N - df + 0.5) / (df + 0.5));
      for (let j = 0; j < post.length; j += 2) {
        const n = post[j], tf = post[j + 1];
        if (!live(n)) continue;
        score.set(n, (score.get(n) || 0) + idf * (tf * (k1 + 1)) / (tf + k1 * (1 - bb + bb * pLen[n] / avg)));
        hits.set(n, (hits.get(n) || 0) + 1);
      }
    }
    const perBook = new Map(); const out = [];
    let ranked = [...score].sort((a, b) => b[1] - a[1]);
    let words = [];
    if (whole) {
      words = [...new Set((String(q).toLowerCase().normalize('NFC').match(/[\p{L}\p{N}]{3,}/gu) || []).filter(w => !STOP.has(w)))].map(w => {
        const df = (index.get(tokens(w)[0]) || []).length / 2;
        return { stem: w.slice(0, Math.max(3, w.length - (w.length > 5 ? 2 : 1))), idf: df ? Math.log(1 + N / df) : 0 };
      });
      const most = words.reduce((n, w) => n + w.idf ** 2, 0) || 1;
      ranked = ranked.slice(0, 400).map(([n, s]) => {
        const c = pBook[n].chunks[pChunk[n]], text = ` ${pBook[n].title} ${c.heading} ${c.text}`.toLowerCase().replace(/[^\p{L}\p{N}]+/gu, ' ');
        return [n, s * words.reduce((k, w) => k + (text.includes(' ' + w.stem) ? w.idf ** 2 : 0), 0) / most];
      }).filter(r => r[1] > 0).sort((a, b) => b[1] - a[1]);
    }
    for (const [n, s] of ranked) {
      const b = pBook[n], id = b.id;
      if (strict && (terms.length < 2 ? s < 5 : hits.get(n) < 2 && s < 3.5)) continue;   // a weak single shared word is chance, not a topic
      if (strict && !tag && !book && b.tags.includes('sprachkurs')) continue;   // "Guten Tag, wie geht es dir?" must not pull exercises into a chat; lessons ask by tag
      if ((book && id !== book) || (tag && !b.tags.includes(tag)) || (lang && b.lang !== lang)) continue;
      if ((perBook.get(id) || 0) >= 2) continue;
      perBook.set(id, (perBook.get(id) || 0) + 1);
      const c = b.chunks[pChunk[n]];
      out.push({ book: id, title: b.title, author: b.author, passage: c.i, heading: c.heading, text: whole ? excerpt(c.text, words) : c.text, score: Math.round(s * 100) / 100 });
      if (out.length >= limit) break;
    }
    return out;
  }

  /** Public domain import: Project Gutenberg plain text, by book number or a search via Gutendex. */
  async function importGutenberg({ id, search, tags = [], summary = '' }, fetchImpl = fetch) {
    // A maintenance page or an error must never end up on the shelf as a "book".
    const get = async (url, type) => {
      const r = await fetchImpl(url, { signal: AbortSignal.timeout(120_000) });
      const ct = r.headers.get('content-type') || '';
      if (!r.ok || !ct.includes(type)) throw Object.assign(new Error(`Project Gutenberg unavailable (${r.status} ${ct.split(';')[0]})`), { status: 502 });
      return type === 'json' ? r.json() : r.text();
    };
    let info;
    if (id) info = await get(`https://gutendex.com/books/${+id}`, 'json');
    else {
      const r = await get('https://gutendex.com/books/?search=' + encodeURIComponent(search), 'json');
      info = (r.results || []).find(b => Object.keys(b.formats || {}).some(k => k.startsWith('text/plain')));
    }
    if (!info || !info.id) throw Object.assign(new Error('not found on Project Gutenberg'), { status: 404 });
    if (info.copyright) throw Object.assign(new Error('not public domain'), { status: 400 });
    const url = Object.entries(info.formats || {}).find(([k]) => k.startsWith('text/plain'))?.[1];
    if (!url) throw Object.assign(new Error('no plain text version'), { status: 404 });
    const raw = await get(url, 'text/plain');
    if (raw.length < 5000 || /<html/i.test(raw.slice(0, 500))) throw Object.assign(new Error('text looks incomplete'), { status: 502 });
    return add({ title: info.title, author: (info.authors || []).map(a => a.name).join(', '), lang: (info.languages || ['de'])[0],
      year: (info.authors || [])[0]?.death_year ? `† ${info.authors[0].death_year}` : '', tags, summary,
      source: `https://www.gutenberg.org/ebooks/${info.id}`, license: 'Public domain (Project Gutenberg)', text: stripGutenberg(raw) });
  }

  return {
    list: () => [...books.values()].map(meta).sort((a, b) => a.title.localeCompare(b.title)),
    get: id => books.get(id),
    meta, add, remove, search, importGutenberg,
  };
}

module.exports = { asksForKnowledge, createLibrary, tokens, chunk, stripGutenberg };
