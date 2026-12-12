// Velthar library bot: send it a link or a document in Telegram, it downloads the text and shelves it
// in the library. No dependencies – PDF/EPUB/DOCX/ZIP text extraction is done here with zlib only.
// Config: TELEGRAM_BOT_TOKEN and TELEGRAM_OWNER_ID / TELEGRAM_CHAT_IDS in .env (see .env.example).
// Any number of chats and groups work: the owner approves them at runtime with /allow <chat-id>.
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const crypto = require('crypto');

const MAX_BYTES = 19 * 1024 * 1024;        // Telegram's own bot download limit is 20 MB
const MAX_TEXT = 400_000;
const MAX_URLS = 10;                       // per message (Telegram caps a message at 4096 characters)
const EDIT_EVERY = 1200;                    // ms between edits of a progress message (Telegram's flood limit)
const API = 'https://api.telegram.org';

// ------------------------------------------------------------------ text cleanup
const ESC = { n: '\n', r: '\r', t: '\t', b: '\b', f: '\f', '(': '(', ')': ')', '\\': '\\' };

function decodeLiteral(s) {
  let out = '';
  for (let i = 0; i < s.length; i++) {
    const c = s[i];
    if (c !== '\\') { out += c; continue; }
    const nx = s[++i];
    if (nx === undefined) break;
    if (nx >= '0' && nx <= '7') {
      let oct = nx;
      while (oct.length < 3 && s[i + 1] >= '0' && s[i + 1] <= '7') oct += s[++i];
      out += String.fromCharCode(parseInt(oct, 8));
      continue;
    }
    if (nx === '\n') continue;
    if (nx === '\r') { if (s[i + 1] === '\n') i++; continue; }
    out += ESC[nx] ?? nx;
  }
  return out;
}

function hexString(h) {
  const hex = h.replace(/[^0-9A-Fa-f]/g, '');
  let raw = '';
  for (let i = 0; i + 1 < hex.length; i += 2) raw += String.fromCharCode(parseInt(hex.slice(i, i + 2), 16));
  if (raw.charCodeAt(0) === 0xfe && raw.charCodeAt(1) === 0xff) {      // UTF-16BE
    let s = '';
    for (let i = 2; i + 1 < raw.length; i += 2) s += String.fromCharCode((raw.charCodeAt(i) << 8) | raw.charCodeAt(i + 1));
    return s;
  }
  return raw;
}

/** Text out of one PDF content stream: the strings of Tj/TJ, a line break on Td, TD, T-star and ET. */
function contentText(s) {
  const lines = [];
  let line = '';
  const stack = [];
  const push = v => {
    const top = stack[stack.length - 1];
    if (Array.isArray(top)) top.push(v); else stack.push(v);
  };
  const add = v => { if (v) line += v; };
  const brk = () => { lines.push(line); line = ''; };
  const isStr = v => v && typeof v === 'object' && typeof v.str === 'string';

  let i = 0;
  while (i < s.length) {
    const c = s[i];
    if (c === '(') {
      let j = i + 1, depth = 1, body = '';
      while (j < s.length) {
        const ch = s[j];
        if (ch === '\\') { body += s.slice(j, j + 2); j += 2; continue; }
        if (ch === '(') depth++;
        else if (ch === ')') { depth--; if (!depth) { j++; break; } }
        body += ch; j++;
      }
      push({ str: decodeLiteral(body) });
      i = j;
      continue;
    }
    if (c === '<' && s[i + 1] !== '<') {
      const j = s.indexOf('>', i);
      if (j < 0) break;
      push({ str: hexString(s.slice(i + 1, j)) });
      i = j + 1;
      continue;
    }
    if (c === '[') { push([]); i++; continue; }
    if (c === ']') { i++; continue; }
    if (/[0-9+\-.]/.test(c)) {
      let j = i;
      while (j < s.length && /[0-9+\-.]/.test(s[j])) j++;
      const n = parseFloat(s.slice(i, j));
      if (Number.isFinite(n)) push(n);
      i = j;
      continue;
    }
    if (/[A-Za-z*'"]/.test(c)) {
      let j = i;
      while (j < s.length && /[A-Za-z0-9*'"]/.test(s[j])) j++;
      const op = s.slice(i, j);
      i = j;
      if (op === 'Tj' || op === "'" || op === '"') {
        for (let k = stack.length - 1; k >= 0; k--) if (isStr(stack[k])) { add(stack[k].str); break; }
      } else if (op === 'TJ') {
        const arr = stack.find(Array.isArray);
        if (arr) for (const v of arr) { if (isStr(v)) add(v.str); else if (typeof v === 'number' && v < -120) add(' '); }
      } else if (op === 'Td' || op === 'TD' || op === 'T*' || op === 'ET' || op === "'") {
        brk();
      }
      stack.length = 0;
      continue;
    }
    i++;
  }
  lines.push(line);
  return lines.map(l => l.replace(/\s+/g, ' ').trim()).filter(Boolean).join('\n');
}

const LIGATURES = [[/\u00ef\u00ac\u0080/g, 'fi'], [/\u00ef\u00ac\u0081/g, 'fl'], [/\ufb00/g, 'ff'], [/\ufb01/g, 'fi'], [/\ufb02/g, 'fl'],
  [/\ufb03/g, 'ffi'], [/\ufb04/g, 'ffl'], [/\u00ad/g, '']];

function tidy(text) {
  let s = String(text || '');
  for (const [re, rep] of LIGATURES) s = s.replace(re, rep);
  s = s.replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, '');
  s = s.replace(/[ \t]+/g, ' ').replace(/\n{3,}/g, '\n\n').trim();
  return s.slice(0, MAX_TEXT);
}

/** Subset fonts without a character table produce one-letter tokens (") R X U 7 L P H V"); that text is useless. */
function looksGarbled(s) {
  const toks = s.split(/\s+/).filter(Boolean).slice(0, 3000);
  if (toks.length < 40) return false;
  const single = toks.filter(t => t.length === 1).length / toks.length;
  const letters = (s.match(/[A-Za-zÄÖÜäöüß]/g) || []).length / Math.max(1, s.length);
  return single > 0.45 || letters < 0.45;
}

function pdfText(buf) {
  const raw = buf.toString('latin1');
  const streams = [];
  let pos = 0;
  while (streams.length < 4000) {
    const s = raw.indexOf('stream', pos);
    if (s < 0) break;
    let start = s + 6;
    if (raw[start] === '\r') start++;
    if (raw[start] === '\n') start++;
    const end = raw.indexOf('endstream', start);
    if (end < 0) break;
    pos = end + 9;
    const slice = buf.subarray(start, end);
    let data = null;
    try { data = zlib.inflateSync(slice); } catch { try { data = zlib.inflateRawSync(slice); } catch { data = null; } }
    if (!data) continue;
    const str = data.toString('latin1');
    if (str.includes('BT') && /T[Jj]/.test(str)) streams.push(str);
  }
  const text = tidy(streams.map(contentText).join('\n\n'));
  if (looksGarbled(text)) throw new Error('PDF-Text nicht lesbar (Font ohne Zeichentabelle) – bitte als EPUB, TXT oder Text-PDF schicken');
  return text;
}

// ------------------------------------------------------------------ zip (EPUB, DOCX)
function unzip(buf) {
  let eocd = -1;
  for (let i = buf.length - 22; i >= Math.max(0, buf.length - 65_557); i--) {
    if (buf.readUInt32LE(i) === 0x06054b50) { eocd = i; break; }
  }
  if (eocd < 0) throw new Error('kein gültiges ZIP');
  const count = buf.readUInt16LE(eocd + 10);
  let off = buf.readUInt32LE(eocd + 16);
  const files = [];
  for (let n = 0; n < count && off + 46 <= buf.length; n++) {
    if (buf.readUInt32LE(off) !== 0x02014b50) break;
    const method = buf.readUInt16LE(off + 10);
    const csize = buf.readUInt32LE(off + 20);
    const nameLen = buf.readUInt16LE(off + 28);
    const extraLen = buf.readUInt16LE(off + 30);
    const commentLen = buf.readUInt16LE(off + 32);
    const localOff = buf.readUInt32LE(off + 42);
    const name = buf.toString('utf8', off + 46, off + 46 + nameLen).replace(/\\/g, '/');
    off += 46 + nameLen + extraLen + commentLen;
    if (localOff + 30 > buf.length || buf.readUInt32LE(localOff) !== 0x04034b50) continue;
    const start = localOff + 30 + buf.readUInt16LE(localOff + 26) + buf.readUInt16LE(localOff + 28);
    const data = buf.subarray(start, start + csize);
    let content;
    try { content = method === 0 ? data : zlib.inflateRawSync(data); } catch { continue; }
    files.push({ name, content });
  }
  return files;
}

function stripHtml(html) {
  let s = String(html)
    .replace(/<!--[\s\S]*?-->/g, ' ')
    .replace(/<(script|style|head|nav|footer|header|form|svg)[^>]*>[\s\S]*?<\/\1>/gi, ' ')
    .replace(/<\/(p|div|li|tr|h[1-6]|blockquote|section|article)>/gi, '\n\n')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&nbsp;/gi, ' ').replace(/&amp;/gi, '&').replace(/&lt;/gi, '<').replace(/&gt;/gi, '>')
    .replace(/&quot;/gi, '"').replace(/&#39;|&apos;/gi, "'").replace(/&#(\d+);/g, (_, d) => String.fromCharCode(+d));
  return s.replace(/[ \t]+/g, ' ').replace(/\n{3,}/g, '\n\n').trim();
}

function epubText(buf) {
  const files = unzip(buf).filter(f => /\.(x?html?|htm)$/i.test(f.name) && !/toc|nav|cover/i.test(f.name))
    .sort((a, b) => a.name.localeCompare(b.name));
  return tidy(files.map(f => stripHtml(f.content.toString('utf8'))).join('\n\n'));
}

function docxText(buf) {
  const doc = unzip(buf).find(f => f.name === 'word/document.xml');
  if (!doc) throw new Error('kein word/document.xml');
  return tidy(stripHtml(doc.content.toString('utf8').replace(/<w:p[ >]/g, '\n\n<w:p ')));
}

function txtText(buf) {
  const s = buf.toString('utf8');
  return tidy(/^\uFFFD/.test(s) || (s.match(/\uFFFD/g) || []).length > 20 ? buf.toString('latin1') : s);
}

// pdf.js ships in vendor/pdfjs (see README) and reads far more PDFs than the extractor above: it uses the
// character tables inside the file. Missing vendor folder = the simple extractor still works.
let pdfjs = null;
let pdfjsTried = false;
async function loadPdfjs() {
  if (pdfjsTried) return pdfjs;
  pdfjsTried = true;
  try {
    const dir = path.join(__dirname, 'vendor', 'pdfjs');
    const mod = await import('file://' + path.join(dir, 'pdf.mjs').replace(/\\/g, '/'));
    mod.GlobalWorkerOptions.workerSrc = path.join(dir, 'pdf.worker.mjs');
    pdfjs = { mod, dir };
  } catch (e) {
    console.warn('[bot] pdf.js not available (' + e.message.slice(0, 80) + '), using the built-in extractor');
    pdfjs = null;
  }
  return pdfjs;
}

async function pdfTextSmart(buf, stage = () => {}) {
  const lib = await loadPdfjs();
  if (lib) {
    let doc = null;
    try {
      doc = await lib.mod.getDocument({
        data: new Uint8Array(buf), verbosity: 0, isEvalSupported: false, useSystemFonts: false,
        cMapUrl: path.join(lib.dir, 'cmaps') + path.sep, cMapPacked: true,
        standardFontDataUrl: path.join(lib.dir, 'standard_fonts') + path.sep,
      }).promise;
      let out = '';
      const pages = Math.min(doc.numPages, 1500);
      for (let p = 1; p <= pages && out.length < MAX_TEXT; p++) {
        if (p === 1 || p % 20 === 0) stage(`lese PDF · ${bar(p / pages)} ${Math.floor((p / pages) * 100)}% · Seite ${p}/${pages}`);
        const tc = await (await doc.getPage(p)).getTextContent();
        for (const it of tc.items) out += it.str + (it.hasEOL ? '\n' : ' ');
        out += '\n\n';
      }
      const text = tidy(out);
      if (text.length > 400) return text;
    } catch { /* fall back below */ } finally { if (doc) await doc.destroy().catch(() => {}); }
  }
  return pdfText(buf);
}

/** Text of a downloaded file, sniffed by magic bytes first and content type second. */
async function extract(buf, contentType = '', name = '', stage = () => {}) {
  const ct = String(contentType).toLowerCase();
  const ext = (name.match(/\.([a-z0-9]{2,5})$/i) || [])[1]?.toLowerCase() || '';
  if (buf.subarray(0, 4).toString('latin1') === '%PDF' || ct.includes('pdf') || ext === 'pdf') return pdfTextSmart(buf, stage);
  if (buf[0] === 0x50 && buf[1] === 0x4b) {                     // PK zip: EPUB or DOCX
    if (ext === 'docx' || ct.includes('wordprocessing')) return docxText(buf);
    if (ext === 'epub' || ct.includes('epub')) return epubText(buf);
    try { const e = epubText(buf); if (e.length > 500) return e; } catch { /* not an ebook */ }
    return docxText(buf);
  }
  if (/<html|<!doctype html|<body/i.test(buf.subarray(0, 2000).toString('utf8'))) return tidy(stripHtml(buf.toString('utf8')));
  if (ct.startsWith('text/') || !ct) return txtText(buf);
  throw new Error(`kein Textdokument (${ct.split(';')[0] || 'unbekannt'})`);
}

// ------------------------------------------------------------------ helpers
const UA = 'Mozilla/5.0 (compatible; VeltharLibraryBot/1.0)';

/** A download that reports how far it is: onProgress(bytesSoFar, bytesExpected) at most every 400 ms. */
async function fetchBuf(url, limit = MAX_BYTES, onProgress = () => {}) {
  const r = await fetch(url, { headers: { 'User-Agent': UA, Accept: '*/*' }, redirect: 'follow', signal: AbortSignal.timeout(120_000) });
  if (!r.ok) throw new Error(`HTTP ${r.status}`);
  const len = +r.headers.get('content-length') || 0;
  if (len > limit) throw new Error(`Datei zu groß (${Math.round(len / 1048576)} MB)`);
  let buf;
  if (len && r.body && typeof r.body.getReader === 'function') {
    const reader = r.body.getReader();
    const chunks = [];
    let got = 0, last = 0;
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      chunks.push(Buffer.from(value));
      got += value.length;
      if (got > limit) { reader.cancel().catch(() => {}); throw new Error(`Datei zu groß (${Math.round(got / 1048576)} MB)`); }
      if (Date.now() - last > 400) { last = Date.now(); onProgress(got, len); }
    }
    buf = Buffer.concat(chunks);
  } else {
    buf = Buffer.from(await r.arrayBuffer());
  }
  onProgress(buf.length, len || buf.length);
  if (buf.length > limit) throw new Error(`Datei zu groß (${Math.round(buf.length / 1048576)} MB)`);
  if (!buf.length) throw new Error('leere Antwort');
  return { buf, type: r.headers.get('content-type') || '', url: r.url || url, disposition: r.headers.get('content-disposition') || '' };
}

/** "▰▰▰▱▱▱▱▱▱▱ 34%" and "4.2 MB" – for the progress message. */
function bar(frac, width = 10) {
  const filled = Math.round(Math.max(0, Math.min(1, Number(frac) || 0)) * width);
  return '▰'.repeat(filled) + '▱'.repeat(width - filled);
}
const mb = b => (b >= 1_048_576 ? (b / 1_048_576).toFixed(b >= 104_857_600 ? 0 : 1) + ' MB' : Math.max(1, Math.round(b / 1024)) + ' KB');
const downloadText = (name, got, total) => total
  ? `lade ${name} · ${bar(got / total)} ${Math.floor((got / total) * 100)}% · ${mb(got)}/${mb(total)}`
  : `lade ${name} · ${mb(got)} …`;

function guessLang(text) {
  const de = (text.match(/\b(der|die|das|und|nicht|eine?|mit|von|für|ist|sind|wird|werden|auch|sich)\b/gi) || []).length;
  const en = (text.match(/\b(the|and|of|to|is|are|was|were|with|for|that|this|from)\b/gi) || []).length;
  return de >= en ? 'de' : 'en';
}

function titleFromName(name) {
  return decodeURIComponent(String(name || '').split('/').pop())
    .replace(/\.(pdf|epub|docx?|txt|rtf|html?|mobi|azw3?|zip)$/i, '')
    .replace(/[_.]+/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 160) || 'Ohne Titel';
}

function summaryOf(text) {
  const first = text.split(/\n\s*\n/).find(p => p.length > 120) || text.slice(0, 300);
  return first.replace(/\s+/g, ' ').slice(0, 300);
}

// ------------------------------------------------------------------ the bot
function start({ token, chats = [], owner = '', library, dataDir, log = console.log }) {
  const STATE = path.join(dataDir, 'telegram.json');
  const ids = v => (Array.isArray(v) ? v : String(v || '').split(',')).map(s => +String(s).trim()).filter(Boolean);
  // Chats from .env are always allowed (and are owners); everything else is approved at runtime and survives restarts.
  const envChats = new Set(ids(chats));
  const owners = new Set([...ids(owner), ...envChats]);
  let state = { offset: 0, seen: {}, allowed: [], denied: [] };
  try { state = { ...state, ...JSON.parse(fs.readFileSync(STATE, 'utf8')) }; } catch { /* first run */ }
  state.seen = state.seen || {};
  state.allowed = (state.allowed || []).map(Number).filter(Boolean);
  state.denied = (state.denied || []).map(Number).filter(Boolean);
  const saveState = () => { try { fs.writeFileSync(STATE, JSON.stringify(state)); } catch { /* disk full */ } };

  // Several chats at once: every chat is checked on its own, so a second group can be added or removed live.
  const isAllowed = chat => envChats.has(chat) || (state.allowed.includes(chat) && !state.denied.includes(chat));
  const isOwner = chat => owners.has(chat);
  const allowChat = chat => {
    state.denied = state.denied.filter(c => c !== chat);
    if (!state.allowed.includes(chat)) state.allowed.push(chat);
    saveState();
  };
  const denyChat = chat => {
    state.allowed = state.allowed.filter(c => c !== chat);
    if (!state.denied.includes(chat)) state.denied.push(chat);
    saveState();
  };
  /** Every owner except [except] gets a message (new chat wants in, or a chat was approved). */
  const tellOwners = (text, except) => { for (const o of owners) if (o !== except) reply(o, text).catch(() => {}); };
  const chatList = () => Object.entries(state.seen).map(([id, v]) => ({ id: +id, name: v.name || '', at: v.at || '',
    allowed: isAllowed(+id), denied: state.denied.includes(+id), owner: isOwner(+id) }));

  const api = async (method, body) => {
    const r = await fetch(`${API}/bot${token}/${method}`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body || {}), signal: AbortSignal.timeout(90_000),
    });
    const j = await r.json().catch(() => ({}));
    if (!j.ok) throw new Error(j.description || `Telegram ${r.status}`);
    return j.result;
  };

  const reply = (chat, text, extra = {}) => api('sendMessage', { chat_id: chat, text: text.slice(0, 4000), disable_web_page_preview: true, ...extra }).catch(() => null);

  async function importBook({ chat, title, author, year, lang, tags, source, license, text, summ, stage = () => {} }) {
    if (!text || text.length < 900) throw new Error(`zu wenig Text (${text ? text.length : 0} Zeichen) – Scan ohne Textebene?`);
    stage('sortiere ins Regal …');
    const m = library.add({ title, author: author || '', year: year || '', lang: lang || guessLang(text), tags,
      source, license: license || 'Herkunft: ' + source + ' (Rechte nicht geprüft)', summary: summ || summaryOf(text), text });
    log(`[bot] +${m.passages} passages "${m.title}" (${chat})`);
    return m;
  }

  /** archive.org /details/<id> – free texts only; lending-restricted items are refused. */
  async function fromArchive(id, stage = () => {}) {
    stage('archive.org: Metadaten …');
    const meta = await (await fetch(`https://archive.org/metadata/${encodeURIComponent(id)}`, { signal: AbortSignal.timeout(30_000) })).json();
    const md = meta.metadata || {};
    if (!md.title) throw new Error('archive.org: kein solcher Eintrag');
    if (md['access-restricted-item']) throw new Error('archive.org: nur Leihzugriff (nicht frei)');
    const texts = (meta.files || []).filter(f => /_djvu\.txt$/.test(f.name)).sort((a, b) => (+b.size || 0) - (+a.size || 0));
    if (!texts.length) throw new Error('archive.org: kein Text vorhanden (nur Scan)');
    const file = `https://archive.org/download/${encodeURIComponent(id)}/${encodeURIComponent(texts[0].name)}`;
    stage(`archive.org: ${downloadText(texts[0].name, 0, +texts[0].size || 0)}`);
    const { buf } = await fetchBuf(file, MAX_BYTES, (got, total) => stage(`archive.org: ${downloadText(texts[0].name, got, total)}`));
    stage(`archive.org: lese ${Math.round(buf.length / 1024)} KB Text …`);
    const text = tidy(buf.toString('utf8'));
    const lic = md.licenseurl ? String(md.licenseurl).slice(0, 160) : 'archive.org-Upload – Rechte ungeklärt';
    return importBook({ title: String(md.title).slice(0, 180), author: (Array.isArray(md.creator) ? md.creator[0] : md.creator) || '',
      year: String(md.date || md.year || '').slice(0, 10), lang: String(md.language || '').split(/[;, ]/)[0].slice(0, 2) || 'de',
      tags: ['archive.org', 'import'], source: 'https://archive.org/details/' + id, license: lic, text, stage });
  }

  async function fromWikipedia(url, stage = () => {}) {
    stage('Wikipedia: hole Artikel …');
    const u = new URL(url);
    const title = decodeURIComponent(u.pathname.replace(/^\/wiki\//, ''));
    const lang = (u.hostname.split('.')[0] || 'de').slice(0, 2);
    const apiUrl = `https://${lang}.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext=1&format=json&redirects=1&titles=${encodeURIComponent(title)}`;
    const j = await (await fetch(apiUrl, { headers: { 'User-Agent': UA }, signal: AbortSignal.timeout(30_000) })).json();
    const page = Object.values(j.query?.pages || {})[0];
    if (!page || !page.extract) throw new Error('Wikipedia: kein Text gefunden');
    return importBook({ title: page.title, author: 'Wikipedia', tags: ['wikipedia', 'import'], source: url,
      license: 'CC BY-SA 4.0 (Wikipedia)', text: tidy(page.extract), stage });
  }

  async function fromUrl(url, tags, stage = () => {}) {
    const u = new URL(url);
    const host = u.hostname.replace(/^www\./, '');
    if (/(^|\.)scribd\.com$/.test(host)) throw new Error('Scribd ist paywalled – lade die Datei aus deinem Account herunter und schick sie mir direkt.');
    if (/(^|\.)youtube\.com$|(^|\.)youtu\.be$|(^|\.)instagram\.com$|(^|\.)tiktok\.com$/.test(host)) throw new Error('Video-/Social-Link: die Bibliothek braucht Text, kein Video.');
    if (host === 'archive.org' || host.endsWith('.archive.org')) {
      const m = u.pathname.match(/^\/details\/([^/]+)/);
      if (m) return fromArchive(decodeURIComponent(m[1]), stage);
      const d = u.pathname.match(/^\/download\/([^/]+)\//);
      if (d) return fromArchive(decodeURIComponent(d[1]), stage);
    }
    if (/(^|\.)gutenberg\.org$/.test(host)) {
      const m = u.pathname.match(/\/ebooks\/(\d+)/);
      if (m) {
        stage('Gutenberg: hole Buch …');
        const b = await library.importGutenberg({ id: +m[1], tags: [...tags, 'gutenberg'], summary: 'Project-Gutenberg-Import über Telegram.' });
        log(`[bot] gutenberg ${m[1]} "${b.title}"`);
        return b;
      }
    }
    if (/(^|\.)wikipedia\.org$/.test(host) && /^\/wiki\//.test(u.pathname)) return fromWikipedia(url, stage);

    stage(`lade ${host} …`);
    const { buf, type, url: final, disposition } = await fetchBuf(url, MAX_BYTES, (got, total) => stage(downloadText(host, got, total)));
    const name = (disposition.match(/filename\*?=(?:UTF-8''|")?([^";]+)/i) || [])[1] || final;
    stage(`lese ${Math.round(buf.length / 1024)} KB ${type.split(';')[0] || 'Text'} …`);
    const text = await extract(buf, type, name, stage);
    const htmlTitle = type.includes('html') ? (buf.toString('utf8').match(/<title[^>]*>([\s\S]{1,200}?)<\/title>/i) || [])[1] : '';
    const title = (htmlTitle ? stripHtml(htmlTitle) : titleFromName(name)).slice(0, 180);
    return importBook({ title, author: host, tags: [...tags, host], source: final, text, stage });
  }

  async function handleDocument(msg, stage = () => {}) {
    const doc = msg.document;
    if (doc.file_size > MAX_BYTES) throw new Error(`Datei zu groß (${Math.round(doc.file_size / 1048576)} MB, max. 19 MB)`);
    stage('hole die Datei von Telegram …');
    const file = await api('getFile', { file_id: doc.file_id });
    if (!file.file_path) throw new Error('Telegram gibt die Datei nicht heraus');
    const fname = doc.file_name || 'Datei';
    const { buf } = await fetchBuf(`${API}/file/bot${token}/${file.file_path}`, MAX_BYTES,
      (got, total) => stage(downloadText(fname, got, total || doc.file_size)));
    stage(`lese ${Math.round(buf.length / 1024)} KB …`);
    const text = await extract(buf, doc.mime_type || '', doc.file_name || '', stage);
    const title = titleFromName(doc.file_name || 'Ohne Titel');
    const tags = ['telegram', ...(msg.caption || '').match(/#[\p{L}\p{N}_-]+/gu)?.map(t => t.slice(1).toLowerCase()) || []].slice(0, 8);
    return importBook({ title, author: msg.from?.first_name || 'Telegram', tags, source: 'Telegram-Datei: ' + (doc.file_name || 'ohne Namen'), text, stage });
  }

  const queue = [];
  let busy = false;
  const enqueue = job => new Promise((resolve, reject) => { queue.push({ job, resolve, reject }); run(); });
  async function run() {
    if (busy || !queue.length) return;
    busy = true;
    const { job, resolve, reject } = queue.shift();
    // A failed job must reach its chat as an error, not as an unhandled rejection that leaves "Hole …" hanging.
    try { resolve(await job()); } catch (e) { reject(e); } finally { busy = false; setImmediate(run); }
  }

  async function handleMessage(msg) {
    const chat = msg.chat.id;
    const from = [msg.from?.first_name, msg.from?.last_name].filter(Boolean).join(' ') || msg.from?.username || '?';
    const where = msg.chat.title || from;                       // group title, else the person
    const seen = state.seen[chat] || (state.seen[chat] = {});
    seen.name = where; seen.at = new Date().toISOString(); saveState();

    const text = String(msg.text || msg.caption || '').trim();
    const cmd = text.match(/^\/([A-Za-z_]+)(?:@\w+)?(?:\s+([\s\S]*))?$/);   // /allow@MyBot works in groups too
    const name = cmd ? cmd[1].toLowerCase() : '';
    const arg = (cmd ? cmd[2] || '' : '').trim();

    // No owner anywhere: the first chat to write becomes owner, so one token in .env is enough to start.
    if (!owners.size) {
      owners.add(chat); allowChat(chat);
      reply(chat, `✅ Dieser Chat ist jetzt Besitzer des Bots.\nWeitere Chats freigeben: /allow <chat-id> (die ID zeigt /chats).`);
    }

    const ok = isAllowed(chat);
    const helpText = ['Velthar-Bibliothek.', '',
      'Schick mir einen Link oder eine Datei, ich hole den Text und stelle ihn ins Regal.', '',
      '• PDF, EPUB, DOCX, TXT direkt hochladen',
      '• archive.org/details/… (nur freie Titel)',
      '• gutenberg.org/ebooks/…',
      '• Wikipedia-Artikel, beliebige HTML-Seite',
      '• Hashtags im Text werden zu Tags: #massage #geschichte', '',
      'Mehrere Chats und Gruppen sind möglich – das Regal ist gemeinsam.',
      '/status – Regal-Übersicht · /id – Chat-ID',
      ...(isOwner(chat) ? ['', 'Besitzer: /chats – alle Chats · /allow <id> · /deny <id>'] : [])].join('\n');

    if (name === 'id') return reply(chat, `Chat-ID: ${chat}`);
    if (name === 'start' || name === 'help') return reply(chat, ok ? helpText :
      `Nicht freigegeben (Chat ${chat}).\nDer Besitzer gibt dich frei: /allow ${chat}`);

    // Owner commands work from any chat the owner writes in – approved or not.
    if (name === 'allow' || name === 'deny' || name === 'chats') {
      if (!isOwner(chat)) return reply(chat, 'Nur der Besitzer kann Chats freigeben.');
      if (name === 'chats') {
        const rows = chatList();
        if (!rows.length) return reply(chat, 'Noch hat niemand geschrieben.');
        const line = r => `${r.owner ? '👑' : r.allowed ? '✅' : r.denied ? '🚫' : '⏳'} ${r.id} · ${r.name || '?'} · ${r.at.slice(0, 16).replace('T', ' ')}`;
        return reply(chat, ['Chats:', ...rows.slice(-40).map(line), '', '👑 Besitzer · ✅ frei · ⏳ wartet · 🚫 gesperrt', '/allow <id> · /deny <id>'].join('\n'));
      }
      const target = arg ? Number(arg.replace(/[^\d-]/g, '')) : chat;
      if (!target) return reply(chat, 'Welcher Chat? /allow <chat-id> – die ID steht in /chats.');
      if (envChats.has(target)) return reply(chat, `Chat ${target} steht in TELEGRAM_CHAT_IDS und ist immer freigegeben.`);
      if (name === 'allow') {
        allowChat(target);
        tellOwners(`✅ Chat ${target} (${state.seen[target]?.name || 'unbekannt'}) ist freigegeben.`, chat);
        if (target !== chat) reply(target, '✅ Du bist freigegeben. Schick mir einen Link oder eine Datei.').catch(() => {});
        return reply(chat, `✅ Chat ${target} (${state.seen[target]?.name || 'unbekannt'}) darf jetzt importieren.`);
      }
      denyChat(target);
      return reply(chat, `🚫 Chat ${target} ist gesperrt.` + (target === chat ? '\n(Selbst gesperrt – /allow bringt dich zurück.)' : ''));
    }

    if (!ok) {
      if (!seen.told) {
        seen.told = true; saveState();
        tellOwners(`Neuer Chat will rein:\n${where} · ${chat}\n/allow ${chat}`, chat);
      }
      return reply(chat, `Nicht freigegeben (Chat ${chat}).\nDer Besitzer gibt dich frei: /allow ${chat}`);
    }

    if (name === 'status') {
      const books = library.list();
      const chars = books.reduce((n, b) => n + b.passages, 0);
      return reply(chat, `${books.length} Bücher, ${chars} Absätze.`);
    }

    // One editable progress message per request: a headline plus a line per link, repainted at most every ~1.2 s
    // (Telegram's edit flood limit). Every chat has its own, so several people can import at the same time.
    const progress = (messageId, head0) => {
      let last = 0, timer = null, closed = false, head = head0;
      const started = Date.now();
      const rows = [];
      // Elapsed seconds go on the headline from 5 s on, so a slow import visibly keeps working.
      const text = () => {
        const s = Math.round((Date.now() - started) / 1000);
        return [head + (s >= 5 ? ` · ${s} s` : ''), ...(rows.length ? ['', ...rows] : [])].join('\n').slice(0, 3900);
      };
      const paint = () => {
        last = Date.now();
        return api('editMessageText', { chat_id: chat, message_id: messageId, disable_web_page_preview: true, text: text() }).catch(() => {});
      };
      const soon = () => {
        if (closed) return;
        const wait = EDIT_EVERY - (Date.now() - last);
        if (wait <= 0) return paint();
        if (!timer) timer = setTimeout(() => { timer = null; paint(); }, wait);
      };
      // While a download is silent (a slow archive.org text), the elapsed counter still moves.
      const tick = setInterval(() => { if (!closed) paint(); }, 5000);
      return {
        rows,
        set(h) { if (closed) return; if (h != null) head = h; soon(); },
        now(h) { if (h != null) head = h; clearTimeout(timer); timer = null; return paint(); },
        close(h) { if (h != null) head = h; closed = true; clearTimeout(timer); timer = null; clearInterval(tick); return paint(); },
      };
    };
    const queueNote = () => (busy || queue.length ? ` (wartet, ${queue.length + (busy ? 1 : 0)} davor)` : '');

    if (msg.document) {
      const fname = msg.document.file_name || 'Datei';
      const note = await reply(chat, `Lade „${fname}" …`);
      const p = progress(note.message_id, `Lade „${fname}" …`);
      try {
        if (busy || queue.length) p.set(`Lade „${fname}" …${queueNote()}`);
        const m = await enqueue(() => handleDocument(msg, t => p.set(`Lade „${fname}" · ${t}`)));
        p.rows.push(`${m.passages} Absätze${m.author ? ' · ' + m.author : ''}`);
        await p.close(`✅ „${m.title}"`);
      } catch (e) {
        await p.close('❌ ' + e.message);
      }
      return;
    }

    const urls = [...new Set((text.match(/https?:\/\/[^\s<>"']+/g) || []))].slice(0, MAX_URLS);
    if (!urls.length) return reply(chat, 'Schick mir einen Link oder eine Datei.');
    const tags = (text.match(/#[\p{L}\p{N}_-]+/gu) || []).map(t => t.slice(1).toLowerCase()).slice(0, 8);
    const short = u => u.replace(/^https?:\/\//, '').replace(/\/$/, '').slice(0, 60);
    const note = await reply(chat, `Hole ${urls.length === 1 ? 'den Link' : urls.length + ' Links'} …`);
    const one = urls.length === 1;
    const p = progress(note.message_id, one ? 'Hole den Link …' : `0/${urls.length} fertig`);
    p.rows.push(...urls.map(u => `⏳ ${short(u)}`));
    let done = 0, good = 0;
    for (let i = 0; i < urls.length; i++) {
      const at = one ? 'den Link' : `${i + 1} von ${urls.length}`;
      p.rows[i] = `⏳ ${short(urls[i])}`;
      p.set(`Hole ${at} …${queueNote()}`);
      try {
        const m = await enqueue(() => fromUrl(urls[i], tags, t => p.set(`Hole ${at} · ${t}`)));
        p.rows[i] = `✅ „${m.title}" – ${m.passages} Absätze`;
        good++;
      } catch (e) {
        p.rows[i] = `❌ ${short(urls[i])}: ${String(e.message).slice(0, 140)}`;
      }
      done++;
      await p.now(one ? (good ? 'Fertig' : 'Nicht geladen') : `${done}/${urls.length} fertig`);
    }
    return p.close(one ? (good ? 'Fertig' : 'Nicht geladen')
      : `${done}/${urls.length} fertig` + (good < done ? ` · ${done - good} Fehler` : ''));
  }

  let active = true;
  async function loop() {
    while (active) {
      try {
        const updates = await api('getUpdates', { offset: state.offset, timeout: 50, allowed_updates: ['message'] });
        for (const u of updates) {
          state.offset = u.update_id + 1;
          if (u.message) {
            handleMessage(u.message).catch(e => log('[bot] ' + e.message));
          }
        }
        if (updates.length) saveState();
      } catch (e) {
        log('[bot] polling: ' + e.message);
        await new Promise(r => setTimeout(r, 15_000));
      }
    }
  }
  loop();
  log(`[bot] Telegram library bot on (${owners.size ? 'owner: ' + [...owners].join(', ') : 'noch kein Besitzer – der erste Chat wird es'}` +
    `, ${state.allowed.length} weitere freigegebene Chat(s))`);

  return {
    active,
    chats: chatList,
    allow: allowChat,
    deny: denyChat,
    stop: () => { active = false; },
  };
}

module.exports = { start, extract, pdfText, epubText, docxText, unzip, stripHtml, tidy };
