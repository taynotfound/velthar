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
const LINK_BYTES = 60 * 1024 * 1024;       // what the bot fetches by itself, from a link
const MAX_TEXT = 400_000;
const MAX_URLS = 60;                       // per message (Telegram caps a message at 4096 characters)
const MAX_QUEUE = 200;                     // imports waiting at once, all chats together
const JOB_TIMEOUT = 5 * 60_000;            // one link or file, download and reading together
const EDIT_EVERY = 1500;                   // ms between edits of a live message (Telegram's flood limit)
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

function rtfText(buf) {
  const s = buf.toString('latin1')
    .replace(/\\'([0-9a-f]{2})/gi, (_, h) => String.fromCharCode(parseInt(h, 16)))
    .replace(/\\u(-?\d+)\??/g, (_, n) => String.fromCharCode((+n + 65536) % 65536))
    .replace(/\\(par|line)\b ?/g, '\n').replace(/\{\\\*[^{}]*\}/g, '')
    .replace(/\\[a-z]+-?\d* ?/gi, '').replace(/[{}]/g, '');
  return tidy(s);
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
  const head = buf.subarray(0, 2000).toString('latin1');
  if (head.startsWith('%PDF') || ct.includes('pdf') || ext === 'pdf') return pdfTextSmart(buf, stage);
  if (head.slice(60, 68) === 'BOOKMOBI' || /^(mobi|azw3?|kfx|prc)$/.test(ext)) throw new Error('MOBI/AZW kann ich nicht lesen – bitte als EPUB schicken (Calibre wandelt um)');
  if (/^(doc|ppt|xls)$/.test(ext) || head.startsWith('\xd0\xcf\x11\xe0')) throw new Error('altes Word-Format (.doc) – bitte als DOCX, PDF oder TXT schicken');
  if (head.startsWith('{\\rtf')) return rtfText(buf);
  if (/<FictionBook/i.test(head) || ext === 'fb2') return tidy(stripHtml(buf.toString('utf8').replace(/<binary[\s\S]*?<\/binary>/g, '')));
  if (buf[0] === 0x50 && buf[1] === 0x4b) {                     // PK zip: EPUB, DOCX or ODT
    if (ext === 'docx' || ct.includes('wordprocessing')) return docxText(buf);
    if (ext === 'epub' || ct.includes('epub')) return epubText(buf);
    const files = unzip(buf);
    const odt = files.find(f => f.name === 'content.xml');
    if (odt) return tidy(stripHtml(odt.content.toString('utf8').replace(/<text:(p|h)[ >]/g, '\n\n<x ')));
    if (files.some(f => f.name === 'word/document.xml')) return docxText(buf);
    const e = epubText(buf); if (e.length > 500) return e;
    const txt = files.filter(f => /\.(txt|md)$/i.test(f.name));
    if (txt.length) return tidy(txt.map(f => txtText(f.content)).join('\n\n'));
    throw new Error('ZIP ohne lesbaren Text');
  }
  if (ct.startsWith('image/') || ct.startsWith('video/') || ct.startsWith('audio/')) throw new Error('Bild/Video/Audio – die Bibliothek braucht Text');
  if (/<html|<!doctype html|<body/i.test(buf.subarray(0, 2000).toString('utf8'))) return tidy(stripHtml(buf.toString('utf8')));
  if (ct.startsWith('text/') || !ct) return txtText(buf);
  throw new Error(`kein Textdokument (${ct.split(';')[0] || 'unbekannt'})`);
}

// ------------------------------------------------------------------ helpers
const UA = 'Mozilla/5.0 (compatible; VeltharLibraryBot/1.0)';

/** A download that reports how far it is: onProgress(bytesSoFar, bytesExpected) at most every 400 ms. */
async function fetchBuf(url, limit = MAX_BYTES, onProgress = () => {}, signal = null) {
  const timeout = AbortSignal.timeout(120_000);
  const r = await fetch(url, { headers: { 'User-Agent': UA, Accept: '*/*' }, redirect: 'follow', signal: signal ? AbortSignal.any([signal, timeout]) : timeout });
  if (!r.ok) throw new Error(r.status === 404 ? 'Seite nicht gefunden (404)' : r.status === 403 || r.status === 401 ? `kein Zugriff (${r.status}) – Login oder Paywall?` : `HTTP ${r.status}`);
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
const h = s => String(s ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const clock = ms => { const s = Math.round(ms / 1000); return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`; };
const shortUrl = u => u.replace(/^https?:\/\/(www\.)?/, '').replace(/\/$/, '').slice(0, 55);

/** An error as one short line a person understands. */
function friendly(e) {
  const m = String(e?.message || e || 'Fehler');
  if (e?.name === 'TimeoutError' || /aborted due to timeout/i.test(m)) return 'Zeitüberschreitung – die Seite antwortet zu langsam';
  if (e?.name === 'AbortError' || /aborted/i.test(m)) return 'abgebrochen';
  if (/ENOTFOUND|EAI_AGAIN/.test(m + (e?.cause?.code || ''))) return 'Seite nicht erreichbar (Adresse unbekannt)';
  if (/ECONNREFUSED|ECONNRESET|fetch failed|socket/i.test(m + (e?.cause?.code || ''))) return 'Verbindung abgebrochen – später nochmal versuchen';
  return m.slice(0, 160);
}

/** Every link in a message: plain ones and those hidden behind text (text_link entities). */
function linksOf(msg) {
  const text = String(msg.text || msg.caption || '');
  const ents = msg.entities || msg.caption_entities || [];
  const hidden = ents.filter(e => e.type === 'text_link' && e.url).map(e => e.url);
  const plain = text.match(/https?:\/\/[^\s<>"'«»]+/g) || [];
  return [...new Set([...plain, ...hidden].map(u => u.replace(/[).,;:!?]+$/, '')))];
}

function start({ token, chats = [], owner = '', library, dataDir, log = console.log, apiBase = API, archiveBase = 'https://archive.org',
  maxRssMb = +(process.env.BOT_MAX_RSS_MB || 820), allowPrivate = false, gutendexBase = 'https://gutendex.com', wikiBase = '' }) {
  const STATE = path.join(dataDir, 'telegram.json');
  const ids = v => (Array.isArray(v) ? v : String(v || '').split(',')).map(s => +String(s).trim()).filter(Boolean);
  // Chats from .env are always allowed (and are owners); everything else is approved at runtime and survives restarts.
  const envChats = new Set(ids(chats));
  const owners = new Set([...ids(owner), ...envChats]);
  let state = { offset: 0, seen: {}, allowed: [], denied: [], added: {} };
  try { state = { ...state, ...JSON.parse(fs.readFileSync(STATE, 'utf8')) }; } catch { /* first run */ }
  state.seen = state.seen || {};
  state.added = state.added || {};             // book id -> chat that shelved it (may remove it again)
  state.allowed = (state.allowed || []).map(Number).filter(Boolean);
  state.denied = (state.denied || []).map(Number).filter(Boolean);
  let saveTimer = null;
  const saveState = () => {
    if (saveTimer) return;
    saveTimer = setTimeout(() => { saveTimer = null; try { fs.writeFileSync(STATE, JSON.stringify(state)); } catch { /* disk full */ } }, 500);
  };

  const isAllowed = chat => envChats.has(chat) || (state.allowed.includes(chat) && !state.denied.includes(chat));
  const isOwner = chat => owners.has(chat);
  const allowChat = chat => { state.denied = state.denied.filter(c => c !== chat); if (!state.allowed.includes(chat)) state.allowed.push(chat); saveState(); };
  const denyChat = chat => { state.allowed = state.allowed.filter(c => c !== chat); if (!state.denied.includes(chat)) state.denied.push(chat); saveState(); };
  const tellOwners = (text, except) => { for (const o of owners) if (o !== except) send(o, text); };
  const chatList = () => Object.entries(state.seen).map(([id, v]) => ({ id: +id, name: v.name || '', at: v.at || '',
    allowed: isAllowed(+id), denied: state.denied.includes(+id), owner: isOwner(+id) }));

  // ---------------------------------------------------------------- Telegram API
  /** One Bot API call. Flood limits (429) are waited out instead of failing; "not modified" edits count as done. */
  async function api(method, body, tries = 3) {
    const isForm = body instanceof FormData;
    const r = await fetch(`${apiBase}/bot${token}/${method}`, {
      method: 'POST', headers: isForm ? {} : { 'Content-Type': 'application/json' },
      body: isForm ? body : JSON.stringify(body || {}), signal: AbortSignal.timeout(method === 'getUpdates' ? 70_000 : 60_000),
    });
    const j = await r.json().catch(() => ({}));
    if (j.ok) return j.result;
    const wait = j.parameters?.retry_after;
    if (r.status === 429 && wait && tries > 1 && wait <= 60) {
      await new Promise(res => setTimeout(res, wait * 1000 + 200));
      return api(method, body, tries - 1);
    }
    if (/message is not modified/i.test(j.description || '')) return true;
    throw new Error(j.description || `Telegram ${r.status}`);
  }
  const quiet = p => p.catch(e => { log('[bot] ' + e.message); return null; });
  const send = (chat, html, extra = {}) => quiet(api('sendMessage', { chat_id: chat, text: html.slice(0, 4000), parse_mode: 'HTML',
    link_preview_options: { is_disabled: true }, ...extra }));
  const react = (chat, msgId, emoji) => msgId && api('setMessageReaction', { chat_id: chat, message_id: msgId,
    reaction: emoji ? [{ type: 'emoji', emoji }] : [] }).catch(() => {});

  // Buttons carry a short key; what it does lives here (callback_data is capped at 64 bytes). Kept for a day.
  const actions = new Map();
  const button = (text, act) => {
    const key = crypto.randomBytes(6).toString('base64url');
    actions.set(key, { ...act, at: Date.now() });
    if (actions.size > 2000) for (const [k, v] of actions) if (Date.now() - v.at > 86_400_000 || actions.size > 1500) actions.delete(k);
    return { text, callback_data: key };
  };

  // ---------------------------------------------------------------- live message
  /**
   * One message per request that is edited while the work runs: a headline with a bar and the elapsed time,
   * a line per item (🕓 waiting · ⏳ running with its current step · ✅ shelved · ⏭ already there · ❌ why not),
   * and a stop button. Edits are throttled (EDIT_EVERY), so Telegram's flood limit is never hit.
   */
  function liveBoard(chat, replyTo, title) {
    const items = [];
    const started = Date.now();
    let msgId = null, last = 0, timer = null, closed = false, final = '', keyboard = null;
    const board = { chat, items, cancelled: false, ctrl: new AbortController() };
    const stopButton = button('⏹ Abbrechen', { kind: 'cancel', board });
    const count = st => items.filter(i => i.state === st).length;
    const done = () => items.filter(i => !['wait', 'run'].includes(i.state)).length;
    const icon = { wait: '🕓', run: '⏳', ok: '✅', skip: '⏭', fail: '❌', stop: '⏹' };
    const line = i => {
      if (i.state === 'ok') return `✅ <b>${h(i.result.title)}</b> · ${i.result.passages} Absätze${i.result.author ? ' · ' + h(i.result.author.slice(0, 40)) : ''}`;
      if (i.state === 'skip') return `⏭ <b>${h(i.result?.title || i.label)}</b> · schon im Regal`;
      if (i.state === 'fail') return `❌ ${h(i.label)}\n      <i>${h(i.error)}</i>`;
      if (i.state === 'run') return `⏳ ${h(i.label)}${i.stage ? `\n      ↳ ${h(i.stage)}` : ''}`;
      return `${icon[i.state]} ${h(i.label)}${i.state === 'wait' && i.ahead ? ` <i>(${i.ahead} vor dir)</i>` : ''}`;
    };
    const render = () => {
      const n = items.length, d = done();
      const head = final || (n === 1 ? `📥 <b>${h(title)}</b>` : `📥 <b>${h(title)}</b> · ${d}/${n} fertig`);
      const stats = [count('ok') && `✅ ${count('ok')}`, count('skip') && `⏭ ${count('skip')}`, count('fail') && `❌ ${count('fail')}`, count('stop') && `⏹ ${count('stop')}`].filter(Boolean).join('  ');
      const top = [head, `${n > 1 && !final ? bar(d / n, 12) + ' ' : ''}⏱ ${clock(Date.now() - started)}${stats && n > 1 ? '  ·  ' + stats : ''}`];
      // Long lists: everything running or failed, the last few done, the rest as a count.
      let shown = items;
      if (n > 25) {
        const keep = new Set([...items.filter(i => i.state === 'run' || i.state === 'fail').slice(-12), ...items.filter(i => i.state === 'wait').slice(0, 5),
          ...items.filter(i => i.state === 'ok' || i.state === 'skip').slice(-6)]);
        shown = items.filter(i => keep.has(i));
      }
      const hidden = n - shown.length;
      let text = [...top, '', ...shown.map(line), ...(hidden ? [`<i>… und ${hidden} weitere</i>`] : [])].join('\n');
      if (text.length > 4000) text = text.slice(0, text.lastIndexOf('\n', 3980)) + '\n…';   // whole lines: every line closes its own tags
      return text;
    };
    const markup = () => (closed ? (keyboard ? { inline_keyboard: keyboard } : { inline_keyboard: [] })
      : { inline_keyboard: [[stopButton]] });
    const paint = async () => {
      last = Date.now();
      if (!msgId) return;
      await quiet(api('editMessageText', { chat_id: chat, message_id: msgId, text: render(), parse_mode: 'HTML',
        link_preview_options: { is_disabled: true }, reply_markup: markup() }));
    };
    const soon = () => {
      if (closed) return;
      const wait = EDIT_EVERY - (Date.now() - last);
      if (wait <= 0) { paint(); return; }
      if (!timer) timer = setTimeout(() => { timer = null; paint(); }, wait);
    };
    const tick = setInterval(() => { if (!closed && Date.now() - last > 4000) paint(); }, 5000);
    tick.unref?.();
    Object.assign(board, {
      add(label) { const it = { label, state: 'wait', stage: '' }; items.push(it); return it; },
      async open() {
        const m = await send(chat, render(), { reply_markup: markup(), ...(replyTo ? { reply_parameters: { message_id: replyTo, allow_sending_without_reply: true } } : {}) });
        msgId = m?.message_id || null; last = Date.now();
        react(chat, replyTo, '👀');
      },
      update: soon,
      async close() {
        closed = true; clearTimeout(timer); clearInterval(tick);
        const ok = count('ok'), skip = count('skip'), fail = count('fail'), stop = count('stop');
        final = board.cancelled ? `⏹ <b>Abgebrochen</b> · ${ok} ins Regal gestellt`
          : ok + skip === items.length ? (items.length === 1 ? (ok ? '✅ <b>Im Regal</b>' : '⏭ <b>Schon im Regal</b>') : `✅ <b>Alle ${items.length} im Regal</b>`)
          : ok ? `⚠️ <b>${ok} von ${items.length} im Regal</b>` : '❌ <b>Nichts ins Regal gestellt</b>';
        if (stop && !board.cancelled) final += ` · ${stop} gestoppt`;
        const good = items.filter(i => i.state === 'ok');
        if (good.length === 1) {
          const b = good[0].result;
          keyboard = [[button('📖 Leseprobe', { kind: 'peek', book: b.id }), button('📄 Als Datei', { kind: 'file', book: b.id }),
            button('🗑 Entfernen', { kind: 'del', book: b.id })]];
        }
        await paint();
        react(chat, replyTo, ok ? '👍' : skip ? '👌' : '🤷');
        if (fail) log(`[bot] ${fail} failed in chat ${chat}`);
      },
    });
    return board;
  }

  // ---------------------------------------------------------------- import jobs
  /** One import at a time for all chats: reading a big PDF takes memory, two at once could fill the 1 GB box. */
  const queue = [];
  let busy = null;
  function enqueue(board, item, job) {
    if (queue.length >= MAX_QUEUE) { item.state = 'fail'; item.error = `Warteschlange voll (${MAX_QUEUE}) – bitte später nochmal`; return Promise.resolve(); }
    return new Promise(resolve => { queue.push({ board, item, job, resolve }); updateAhead(); run(); });
  }
  function updateAhead() {
    const seen = new Set();
    queue.forEach((q, i) => { q.item.ahead = i + (busy ? 1 : 0); if (!seen.has(q.board)) { seen.add(q.board); q.board.update(); } });
  }
  async function run() {
    if (busy || !queue.length) return;
    const q = busy = queue.shift();
    updateAhead();
    const { board, item, job } = q;
    try {
      if (board.cancelled) { item.state = 'stop'; return; }
      const rss = process.memoryUsage().rss / 1048576;
      if (rss > maxRssMb) {
        global.gc?.();
        await new Promise(r => setTimeout(r, 1500));
        if (process.memoryUsage().rss / 1048576 > maxRssMb) throw new Error(`Server ist gerade voll (${Math.round(rss)} MB) – gleich nochmal versuchen`);
      }
      item.state = 'run'; item.stage = 'starte …'; board.update();
      const timeout = AbortSignal.timeout(JOB_TIMEOUT);
      const signal = AbortSignal.any([board.ctrl.signal, timeout]);
      const stage = t => { if (signal.aborted) throw signal.reason || new Error('abgebrochen'); item.stage = t; board.update(); };
      // The job is raced against stop/timeout; whichever loses must not end up as an unhandled rejection.
      let off = () => {};
      const aborted = new Promise((_, rej) => { const f = () => rej(signal.reason); signal.addEventListener('abort', f, { once: true }); off = () => signal.removeEventListener('abort', f); });
      const work = Promise.resolve().then(() => job(stage, signal));
      aborted.catch(() => {}); work.catch(() => {});
      let r;
      try { r = await Promise.race([work, aborted]); } finally { off(); }
      item.state = r.skipped ? 'skip' : 'ok'; item.result = r.book || r;
    } catch (e) {
      item.state = board.cancelled ? 'stop' : 'fail';
      item.error = friendly(e); item.errorObj = e;
      if (!board.cancelled) log(`[bot] ${item.label}: ${String(e?.message || e).slice(0, 200)}`);
    } finally {
      item.stage = ''; board.update(); q.resolve();
      busy = null;
      setImmediate(run);            // lets the HTTP server breathe between two imports
    }
  }

  /** Already shelved from the same source? Then it is skipped instead of being read again. */
  const shelved = source => library.list().find(b => b.source === source);

  function importBook({ chat, title, author, year, lang, tags, source, license, text, summ, stage = () => {} }) {
    if (!text || text.length < 900) throw new Error(`zu wenig Text (${text ? text.length : 0} Zeichen) – ein Scan ohne Textebene?`);
    stage(`sortiere ${Math.round(text.length / 1000)}k Zeichen ins Regal …`);
    const m = library.add({ title, author: author || '', year: year || '', lang: lang || guessLang(text), tags,
      source, license: license || 'Herkunft: ' + source + ' (Rechte nicht geprüft)', summary: summ || summaryOf(text), text });
    if (chat) { state.added[m.id] = chat; saveState(); }
    log(`[bot] +${m.passages} passages "${m.title}" (${chat})`);
    return m;
  }

  const getJson = async (url, signal, ms = 30_000) => {
    const r = await fetch(url, { headers: { 'User-Agent': UA }, signal: AbortSignal.any([signal || new AbortController().signal, AbortSignal.timeout(ms)]) });
    if (!r.ok) throw new Error(`HTTP ${r.status} von ${new URL(url).hostname}`);
    return r.json();
  };

  /** Free editions of a work: archive.org texts anyone may download, and Project Gutenberg. */
  async function freeEditions(query, signal) {
    const q = String(query).replace(/[^\p{L}\p{N} ]+/gu, ' ').trim().slice(0, 120);
    if (!q) return [];
    const ia = getJson(`${archiveBase}/advancedsearch.php?q=${encodeURIComponent(`(${q}) AND mediatype:texts AND NOT collection:inlibrary AND NOT collection:printdisabled AND NOT collection:lendinglibrary`)}` +
      '&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=year&rows=6&output=json&sort[]=downloads+desc', signal)
      .then(j => (j.response?.docs || []).map(d => ({ kind: 'ia', id: d.identifier, title: String(d.title || d.identifier).slice(0, 80),
        author: String([].concat(d.creator || [])[0] || '').slice(0, 40), year: d.year || '' }))).catch(() => []);
    const gb = getJson(`${gutendexBase}/books/?search=${encodeURIComponent(q)}`, signal, 15_000)
      .then(j => (j.results || []).filter(b => !b.copyright).slice(0, 4).map(b => ({ kind: 'gb', id: b.id, title: String(b.title).slice(0, 80),
        author: String(b.authors?.[0]?.name || '').slice(0, 40), year: '' }))).catch(() => []);
    return [...await gb, ...await ia];
  }

  /** Is this message nothing but the name of a person (or a subject) to look into? */
  const looksLikeName = t => t.length > 2 && t.length <= 80 && !/[\n?!:;/@#]/.test(t) && t.split(/\s+/).length <= 7 && /\p{L}{2}/u.test(t);

  /** Everything free by and about a person: what they wrote, what was written about them, and who they were. Only works old enough to be free: what uploads say about their licence is often wrong. */
  async function research(name, signal) {
    const q = String(name).replace(/[^\p{L}\p{N} ]+/gu, ' ').replace(/\s+/g, ' ').trim().slice(0, 80);
    if (!q) return { by: [], about: [], gb: [], bio: null };
    const words = q.split(' ').filter(w => !/^(and|or|not|to)$/i.test(w)).join(' AND ');
    const ia = (field, rows) => getJson(`${archiveBase}/advancedsearch.php?q=${encodeURIComponent(`${field} AND mediatype:texts AND date:[1000-01-01 TO 1929-12-31] AND NOT collection:inlibrary AND NOT collection:printdisabled AND NOT collection:lendinglibrary`)}` +
      `&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=year&rows=${rows}&output=json&sort[]=downloads+desc`, signal)
      .then(j => (j.response?.docs || []).map(d => ({ kind: 'ia', id: d.identifier, title: String([].concat(d.title || d.identifier)[0]).slice(0, 80), author: String([].concat(d.creator || [])[0] || '').slice(0, 40), year: d.year || '' }))).catch(() => []);
    const wiki = async lang => {
      const j = await getJson(`${wikiBase || `https://${lang}.wikipedia.org`}/w/api.php?action=query&generator=search&gsrlimit=1&gsrsearch=${encodeURIComponent(q)}&prop=extracts&exintro=1&explaintext=1&exsentences=3&format=json`, signal, 12_000);
      const p = Object.values(j.query?.pages || {})[0];
      return p?.extract ? { title: p.title, text: p.extract.slice(0, 500), url: `https://${lang}.wikipedia.org/wiki/${encodeURIComponent(p.title.replace(/ /g, '_'))}` } : null;
    };
    const [by, about, gb, bio] = await Promise.all([ia(`creator:(${words})`, 6), ia(`(subject:(${words}) OR title:(${words}))`, 6),
      getJson(`${gutendexBase}/books/?search=${encodeURIComponent(q)}`, signal, 15_000).then(j => (j.results || []).filter(b => b.copyright === false).slice(0, 4)
        .map(b => ({ kind: 'gb', id: b.id, title: String(b.title).slice(0, 80), author: String(b.authors?.[0]?.name || '').slice(0, 40), year: '' }))).catch(() => []),
      wiki('de').catch(() => null).then(b => b || wiki('en').catch(() => null))]);
    const seen = new Set(); const fresh = l => l.filter(a => { const k = a.title.toLowerCase().replace(/[^\p{L}\p{N}]+/gu, '').slice(0, 40); return !seen.has(k) && seen.add(k); });
    return { gb: fresh(gb), by: fresh(by), about: fresh(about), bio };
  }

  const editionUrl = a => a.kind === 'gb' ? `https://www.gutenberg.org/ebooks/${a.id}` : `${archiveBase}/details/${a.id}`;

  async function showResearch(chat, name) {
    quiet(api('sendChatAction', { chat_id: chat, action: 'typing' }));
    const r = await research(name);
    const all = [...r.gb, ...r.by, ...r.about].slice(0, 12);
    if (!all.length && !r.bio) return send(chat, `Zu „${h(name)}" habe ich nichts Freies gefunden. Anders geschrieben, oder nur der Nachname?`);
    const urls = [...(r.bio ? [r.bio.url] : []), ...all.map(editionUrl)];
    const mark = a => r.gb.includes(a) ? '📗' : r.by.includes(a) ? '✍️' : '📘';
    const rows = all.map(a => [button(`${mark(a)} ${a.title}${a.year ? ` (${a.year})` : ''}`.slice(0, 60), { kind: 'import', url: editionUrl(a) })]);
    if (r.bio) rows.unshift([button(`🌐 Wikipedia: ${r.bio.title}`.slice(0, 60), { kind: 'import', url: r.bio.url })]);
    if (urls.length > 1) rows.push([button(`⬇️ Alle ${urls.length} holen`, { kind: 'import', urls, tag: String(name).toLowerCase().replace(/[^\p{L}\p{N}]+/gu, '-').slice(0, 30) })]);
    return send(chat, [`🔎 <b>${h(name)}</b>`, ...(r.bio ? ['', h(r.bio.text)] : []), '',
      '<i>📗 Gutenberg · ✍️ von der Person · 📘 über sie (archive.org, vor 1930 und damit gemeinfrei)</i>', all.length ? 'Antippen, und ich hole es selbst – auch große Dateien.' : 'Bücher habe ich keine freien gefunden.'].join('\n'), { reply_markup: { inline_keyboard: rows } });
  }

  /**
   * archive.org /details/<id>. Free texts: the OCR text (or an EPUB/TXT/text PDF). Lending items ("Ausleihen") are
   * copy-protected on purpose – the bot does not copy them; it looks for a free edition of the same work instead.
   */
  async function fromArchive(id, tags, stage, signal, chat) {
    stage('archive.org: Metadaten …');
    const meta = await getJson(`${archiveBase}/metadata/${encodeURIComponent(id)}`, signal);
    const md = meta.metadata || {};
    if (!md.title) throw new Error('archive.org: kein solcher Eintrag');
    const source = 'https://archive.org/details/' + id;
    const have = shelved(source);
    if (have) return { skipped: true, book: have };
    const title = String([].concat(md.title)[0]).slice(0, 180);
    const author = String([].concat(md.creator || [])[0] || '');
    const restricted = md['access-restricted-item'] === true || md['access-restricted-item'] === 'true';
    if (restricted) {
      stage('archive.org: nur zum Ausleihen – suche eine freie Ausgabe …');
      const alts = (await freeEditions(`${title} ${author.split(',')[0]}`, signal)).filter(a => a.id !== id);
      const err = new Error(`„${title}" ist nur zum Ausleihen (kopiergeschützt)` + (alts.length ? ' – freie Ausgaben stehen unten' : ' – keine freie Ausgabe gefunden'));
      err.alternatives = alts; err.lend = source;
      throw err;
    }
    const files = (meta.files || []).filter(f => f.private !== 'true' && f.private !== true);
    const pick = files.filter(f => /_djvu\.txt$/.test(f.name)).sort((a, b) => (+b.size || 0) - (+a.size || 0))[0]
      || files.find(f => /\.epub$/i.test(f.name))
      || files.find(f => /\.txt$/i.test(f.name))
      || files.filter(f => /\.pdf$/i.test(f.name) && (+f.size || 0) <= LINK_BYTES).sort((a, b) => (+a.size || 0) - (+b.size || 0))[0];
    if (!pick) throw new Error('archive.org: kein Text vorhanden (nur Scan-Bilder)');
    const url = `${archiveBase}/download/${encodeURIComponent(id)}/${encodeURIComponent(pick.name)}`;
    stage(`archive.org: ${downloadText(pick.name, 0, +pick.size || 0)}`);
    const { buf, type } = await fetchBuf(url, LINK_BYTES, (got, total) => stage(`archive.org: ${downloadText(pick.name, got, total || +pick.size || 0)}`), signal);
    stage(`archive.org: lese ${mb(buf.length)} …`);
    const text = /_djvu\.txt$|\.txt$/i.test(pick.name) ? tidy(buf.toString('utf8')) : await extract(buf, type, pick.name, stage);
    const lic = md.licenseurl ? String(md.licenseurl).slice(0, 160) : 'archive.org-Upload – Rechte ungeklärt';
    return importBook({ chat, title, author, year: String(md.date || md.year || '').slice(0, 10),
      lang: String([].concat(md.language || '')[0]).split(/[;, ]/)[0].slice(0, 2) || '', tags: [...tags, 'archive.org'], source, license: lic, text, stage });
  }

  async function fromGutenberg(id, tags, stage, chat) {
    const source = `https://www.gutenberg.org/ebooks/${id}`;
    const have = shelved(source);
    if (have) return { skipped: true, book: have };
    stage('Gutenberg: hole Buch …');
    const b = await library.importGutenberg({ id, tags: [...tags, 'gutenberg'], summary: 'Project-Gutenberg-Import über Telegram.' });
    if (chat) { state.added[b.id] = chat; saveState(); }
    log(`[bot] gutenberg ${id} "${b.title}"`);
    return b;
  }

  async function fromWikipedia(url, stage, signal, chat) {
    const have = shelved(url);
    if (have) return { skipped: true, book: have };
    stage('Wikipedia: hole Artikel …');
    const u = new URL(url);
    const title = decodeURIComponent(u.pathname.replace(/^\/wiki\//, ''));
    const lang = (u.hostname.split('.')[0] || 'de').slice(0, 3);
    const j = await getJson(`https://${lang}.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext=1&format=json&redirects=1&titles=${encodeURIComponent(title)}`, signal);
    const page = Object.values(j.query?.pages || {})[0];
    if (!page || !page.extract) throw new Error('Wikipedia: kein Text gefunden');
    return importBook({ chat, title: page.title, author: 'Wikipedia', tags: ['wikipedia'], source: url,
      license: 'CC BY-SA 4.0 (Wikipedia)', text: tidy(page.extract), stage });
  }

  async function fromUrl(url, tags, stage, signal, chat) {
    let u;
    try { u = new URL(url); } catch { throw new Error('kein gültiger Link'); }
    if (!/^https?:$/.test(u.protocol)) throw new Error('nur http(s)-Links');
    const host = u.hostname.replace(/^www\./, '');
    if (!allowPrivate && /^(localhost|127\.|10\.|192\.168\.|169\.254\.|\[|0\.)/.test(u.hostname) || /^172\.(1[6-9]|2\d|3[01])\./.test(u.hostname)) throw new Error('interne Adressen sind gesperrt');
    if (/(^|\.)scribd\.com$/.test(host)) throw new Error('Scribd ist paywalled – lade die Datei aus deinem Account herunter und schick sie mir direkt.');
    if (/(^|\.)(youtube\.com|youtu\.be|instagram\.com|tiktok\.com|twitter\.com|x\.com|spotify\.com)$/.test(host)) throw new Error('Video-/Social-Link: die Bibliothek braucht Text');
    if (host === 'archive.org' || host.endsWith('.archive.org')) {
      const m = u.pathname.match(/^\/(?:details|download|stream|embed)\/([^/?#]+)/);
      if (m) return fromArchive(decodeURIComponent(m[1]), tags, stage, signal, chat);
    }
    if (host === 'openlibrary.org') {
      // Open Library lends the same scans as archive.org; its page names the archive.org id (ocaid).
      stage('Open Library: suche den Scan …');
      const key = u.pathname.match(/^\/(works|books)\/(OL\w+)/);
      if (!key) throw new Error('Open Library: bitte einen /works/… oder /books/…-Link schicken');
      let j = await getJson(`https://openlibrary.org/${key[1]}/${key[2]}.json`, signal);
      if (!j.ocaid && key[1] === 'works') {
        const ed = await getJson(`https://openlibrary.org/works/${key[2]}/editions.json?limit=50`, signal);
        j = (ed.entries || []).find(e => e.ocaid) || j;
      }
      if (j.ocaid) return fromArchive(j.ocaid, tags, stage, signal, chat);
      const alts = await freeEditions(j.title || '', signal);
      throw Object.assign(new Error('Open Library: kein Scan vorhanden'), { alternatives: alts });
    }
    if (/(^|\.)gutenberg\.org$/.test(host)) {
      const m = u.pathname.match(/\/(?:ebooks|files|cache\/epub)\/(\d+)/);
      if (m) return fromGutenberg(+m[1], tags, stage, chat);
    }
    if (/(^|\.)wikipedia\.org$/.test(host) && /^\/wiki\//.test(u.pathname)) return fromWikipedia(url, stage, signal, chat);

    const have = shelved(url);
    if (have) return { skipped: true, book: have };
    stage(`verbinde mit ${host} …`);
    const { buf, type, url: final, disposition } = await fetchBuf(url, LINK_BYTES, (got, total) => stage(downloadText(host, got, total)), signal);
    const name = (disposition.match(/filename\*?=(?:UTF-8''|")?([^";]+)/i) || [])[1] || final;
    stage(`lese ${mb(buf.length)} ${type.split(';')[0] || 'Text'} …`);
    const text = await extract(buf, type, name, stage);
    const htmlTitle = type.includes('html') ? (buf.toString('utf8').match(/<title[^>]*>([\s\S]{1,200}?)<\/title>/i) || [])[1] : '';
    const title = (htmlTitle ? stripHtml(htmlTitle) : titleFromName(name)).slice(0, 180);
    return importBook({ chat, title, author: host, tags: [...tags, host], source: url, text, stage });
  }

  async function fromDocument(msg, doc, tags, stage, signal) {
    const fname = doc.file_name || 'Datei';
    if (doc.file_size > MAX_BYTES) throw new Error(`zu groß (${mb(doc.file_size)}) – Telegram lässt Bots nur bis 20 MB laden. Lade sie irgendwo hoch und schick mir den Link.`);
    const source = 'Telegram-Datei: ' + fname + (doc.file_unique_id ? ' #' + doc.file_unique_id : '');
    const have = shelved(source);
    if (have) return { skipped: true, book: have };
    stage('hole die Datei von Telegram …');
    const file = await api('getFile', { file_id: doc.file_id });
    if (!file.file_path) throw new Error('Telegram gibt die Datei nicht heraus');
    const { buf } = await fetchBuf(`${apiBase}/file/bot${token}/${file.file_path}`, MAX_BYTES,
      (got, total) => stage(downloadText(fname, got, total || doc.file_size)), signal);
    stage(`lese ${mb(buf.length)} …`);
    const text = await extract(buf, doc.mime_type || '', fname, stage);
    return importBook({ chat: msg.chat.id, title: titleFromName(fname), author: msg.from?.first_name || 'Telegram', tags: ['telegram', ...tags].slice(0, 10),
      source, text, stage });
  }

  // ---------------------------------------------------------------- requests
  const tagsOf = text => (String(text).match(/#[\p{L}\p{N}_-]+/gu) || []).map(t => t.slice(1).toLowerCase()).slice(0, 8);

  /** Links and files of one request (a message, or an album of files) on one live board. */
  async function importRequest(chat, replyTo, links, docs, msgOf, tags) {
    const n = links.length + docs.length;
    const title = docs.length && !links.length ? (n === 1 ? docs[0].file_name || 'Datei' : `${n} Dateien`)
      : links.length && !docs.length ? (n === 1 ? shortUrl(links[0]) : `${n} Links`) : `${n} Einträge`;
    const board = liveBoard(chat, replyTo, title);
    const jobs = [
      ...links.map(u => [board.add(shortUrl(u)), (stage, signal) => fromUrl(u, tags, stage, signal, chat)]),
      ...docs.map(d => [board.add('📎 ' + (d.file_name || 'Datei')), (stage, signal) => fromDocument(msgOf(d), d, tags, stage, signal)]),
    ];
    await board.open();
    await Promise.all(jobs.map(([item, job]) => enqueue(board, item, job)));
    await board.close();
    // Lending-only items get their own message with free editions to pick from.
    for (const it of board.items) {
      const alts = it.state === 'fail' && it.errorObj?.alternatives;
      if (alts?.length) await offerEditions(chat, `📕 <b>${h(it.label)}</b> ist nur ausleihbar. Freie Ausgaben:`, alts);
    }
  }

  async function offerEditions(chat, head, alts) {
    const rows = alts.slice(0, 8).map(a => [button(`${a.kind === 'gb' ? '📗' : '📘'} ${a.title}${a.author ? ' – ' + a.author : ''}`.slice(0, 60),
      { kind: 'import', url: a.kind === 'gb' ? `https://www.gutenberg.org/ebooks/${a.id}` : `https://archive.org/details/${a.id}` })]);
    return send(chat, `${head}\n<i>📗 Project Gutenberg · 📘 archive.org (frei) – antippen zum Importieren</i>`, { reply_markup: { inline_keyboard: rows } });
  }

  function bookAsText(b) {
    const out = [b.title + (b.author ? ' – ' + b.author : ''), b.source, ''];
    let heading = '';
    for (const c of b.chunks) { if (c.heading && c.heading !== heading) { heading = c.heading; out.push('', '## ' + heading, ''); } out.push(c.text, ''); }
    return out.join('\n');
  }

  async function sendBookFile(chat, id) {
    const b = library.get(id);
    if (!b) return send(chat, 'Das Buch gibt es nicht mehr.');
    const form = new FormData();
    form.append('chat_id', String(chat));
    form.append('caption', `${b.title}${b.author ? ' – ' + b.author : ''} · ${b.chunks.length} Absätze`.slice(0, 1000));
    form.append('document', new Blob([bookAsText(b)], { type: 'text/plain' }), titleFromName(b.title).replace(/[^\p{L}\p{N} _-]+/gu, '').slice(0, 60) + '.txt');
    return quiet(api('sendDocument', form));
  }

  const bookLine = b => `• <b>${h(b.title)}</b>${b.author ? ' – ' + h(b.author.slice(0, 40)) : ''} · ${b.passages} Abs. · /buch_${b.id}`;

  async function showBook(chat, id) {
    const b = library.get(id);
    if (!b) return send(chat, 'Kein Buch mit dieser ID. /neu zeigt die letzten, /suche findet welche.');
    const m = library.meta(b);
    return send(chat, [`📖 <b>${h(m.title)}</b>`, m.author && `✍️ ${h(m.author)}${m.year ? ' · ' + h(m.year) : ''}`,
      `📚 ${m.passages} Absätze · ${h(m.lang)} · ${m.tags.map(t => '#' + h(t)).join(' ')}`, m.source && `🔗 ${h(m.source)}`, `⚖️ ${h(m.license)}`,
      '', `<i>${h(m.summary.slice(0, 400))}</i>`].filter(Boolean).join('\n'),
    { reply_markup: { inline_keyboard: [[button('📖 Leseprobe', { kind: 'peek', book: id }), button('📄 Als Datei', { kind: 'file', book: id }),
      button('🗑 Entfernen', { kind: 'del', book: id })]] } });
  }

  async function onCallback(cb) {
    const chat = cb.message?.chat?.id;
    const act = actions.get(cb.data);
    const answer = text => quiet(api('answerCallbackQuery', { callback_query_id: cb.id, ...(text ? { text: text.slice(0, 190) } : {}) }));
    if (!chat || !isAllowed(chat)) return answer('Nicht freigegeben.');
    if (!act) return answer('Der Knopf ist abgelaufen – bitte neu anfragen.');
    if (act.kind === 'cancel') {
      act.board.cancelled = true; act.board.ctrl.abort(new Error('abgebrochen'));
      for (const it of act.board.items) if (it.state === 'wait') it.state = 'stop';
      act.board.update();
      return answer('Wird abgebrochen …');
    }
    if (act.kind === 'peek') {
      const b = library.get(act.book);
      if (!b) return answer('Das Buch gibt es nicht mehr.');
      const c = b.chunks[Math.min(b.chunks.length - 1, Math.floor(b.chunks.length / 5))];
      await answer();
      return send(chat, `📖 <b>${h(b.title)}</b> · Absatz ${c.i + 1}/${b.chunks.length}${c.heading ? '\n<i>' + h(c.heading) + '</i>' : ''}\n\n${h(c.text.slice(0, 1500))}`);
    }
    if (act.kind === 'file') { await answer('Kommt als Datei …'); return sendBookFile(chat, act.book); }
    if (act.kind === 'del') {
      if (!isOwner(chat) && state.added[act.book] !== chat) return answer('Nur der Besitzer oder der Chat, der es hinzugefügt hat.');
      const b = library.get(act.book);
      if (!b || !library.remove(act.book)) return answer('Schon entfernt.');
      delete state.added[act.book]; saveState();
      await answer('Entfernt.');
      return send(chat, `🗑 „${h(b.title)}" ist aus dem Regal.`);
    }
    if (act.kind === 'import') {
      await answer('Wird geholt …');
      return importRequest(chat, cb.message.message_id, act.urls || [act.url], [], null, act.tag ? [act.tag] : []);
    }
    return answer();
  }

  // Files sent together (an album) arrive as separate messages with one media_group_id: collect them for 1.5 s.
  const albums = new Map();

  async function handleMessage(msg) {
    const chat = msg.chat.id;
    const from = [msg.from?.first_name, msg.from?.last_name].filter(Boolean).join(' ') || msg.from?.username || '?';
    const where = msg.chat.title || from;
    const seen = state.seen[chat] || (state.seen[chat] = {});
    seen.name = where; seen.at = new Date().toISOString(); saveState();

    const text = String(msg.text || msg.caption || '').trim();
    const cmd = text.match(/^\/([A-Za-z_0-9]+?)(?:_([a-f0-9]{12}))?(?:@\w+)?(?:\s+([\s\S]*))?$/);
    const name = cmd ? cmd[1].toLowerCase() : '';
    const arg = (cmd ? cmd[2] || cmd[3] || '' : '').trim();

    if (!owners.size) {
      owners.add(chat); allowChat(chat);
      await send(chat, '👑 Dieser Chat ist jetzt Besitzer des Bots.\nWeitere Chats freigeben: /allow &lt;chat-id&gt; (die ID zeigt /chats).');
    }
    const ok = isAllowed(chat);
    const helpText = ['📚 <b>Velthar-Bibliothek</b>', '',
      'Schick mir Links oder Dateien – ich hole den Text, zeige live, wie weit ich bin, und stelle es ins Regal.', '',
      '<b>Was geht</b>',
      '• Dateien: PDF, EPUB, DOCX, ODT, FB2, RTF, TXT, HTML, ZIP (bis 20 MB, auch mehrere auf einmal)',
      '• Links: viele auf einmal (bis 60 pro Nachricht), auch versteckt hinter Text',
      '• archive.org, Open Library, Gutenberg, Wikipedia, jede Webseite oder Datei-URL',
      '• Nur-Ausleihen-Bücher von archive.org sind kopiergeschützt – dafür suche ich freie Ausgaben',
      '• #hashtags im Text werden Tags: #massage #geschichte', '',
      '• Nur ein Name (z. B. <i>Hildegard von Bingen</i>): ich suche alles Freie von und über die Person', '',
      '<b>Befehle</b>',
      '/person &lt;Name&gt; – dasselbe in Gruppen',
      '/finde &lt;Titel&gt; – freie Bücher online suchen (Gutenberg, archive.org)',
      '/suche &lt;Wörter&gt; – im Regal suchen',
      '/neu – zuletzt hinzugefügt · /status – Regal & Warteschlange',
      '/stop – laufende Importe dieses Chats abbrechen · /id – Chat-ID',
      ...(isOwner(chat) ? ['', '👑 /chats · /allow &lt;id&gt; · /deny &lt;id&gt;'] : [])].join('\n');

    if (name === 'id') return send(chat, `Chat-ID: <code>${chat}</code>`);
    if (name === 'start' || name === 'help' || name === 'hilfe') return send(chat, ok ? helpText :
      `Nicht freigegeben (Chat <code>${chat}</code>).\nDer Besitzer gibt dich frei: /allow ${chat}`);

    if (name === 'allow' || name === 'deny' || name === 'chats') {
      if (!isOwner(chat)) return send(chat, 'Nur der Besitzer kann Chats freigeben.');
      if (name === 'chats') {
        const rows = chatList();
        if (!rows.length) return send(chat, 'Noch hat niemand geschrieben.');
        const line = r => `${r.owner ? '👑' : r.allowed ? '✅' : r.denied ? '🚫' : '⏳'} <code>${r.id}</code> · ${h(r.name || '?')} · ${r.at.slice(0, 16).replace('T', ' ')}`;
        return send(chat, ['<b>Chats</b>', ...rows.slice(-40).map(line), '', '👑 Besitzer · ✅ frei · ⏳ wartet · 🚫 gesperrt', '/allow &lt;id&gt; · /deny &lt;id&gt;'].join('\n'));
      }
      const target = arg ? Number(arg.replace(/[^\d-]/g, '')) : chat;
      if (!target) return send(chat, 'Welcher Chat? /allow &lt;chat-id&gt; – die ID steht in /chats.');
      if (envChats.has(target)) return send(chat, `Chat ${target} steht in TELEGRAM_CHAT_IDS und ist immer freigegeben.`);
      if (name === 'allow') {
        allowChat(target);
        tellOwners(`✅ Chat ${target} (${h(state.seen[target]?.name || 'unbekannt')}) ist freigegeben.`, chat);
        if (target !== chat) send(target, '✅ Du bist freigegeben. Schick mir Links oder Dateien – /help zeigt alles.');
        return send(chat, `✅ Chat ${target} (${h(state.seen[target]?.name || 'unbekannt')}) darf jetzt importieren.`);
      }
      denyChat(target);
      return send(chat, `🚫 Chat ${target} ist gesperrt.` + (target === chat ? '\n(Selbst gesperrt – /allow bringt dich zurück.)' : ''));
    }

    if (!ok) {
      if (!seen.told) {
        seen.told = true; saveState();
        tellOwners(`🔔 Neuer Chat will rein:\n${h(where)} · <code>${chat}</code>\n/allow ${chat}`, chat);
      }
      return send(chat, `Nicht freigegeben (Chat <code>${chat}</code>).\nDer Besitzer gibt dich frei: /allow ${chat}`);
    }

    if (name === 'status') {
      const books = library.list();
      const passages = books.reduce((n, b) => n + b.passages, 0);
      const mine = queue.filter(q => q.board.chat === chat).length;
      return send(chat, [`📚 <b>${books.length}</b> Bücher · ${passages} Absätze`,
        `⏳ Warteschlange: ${queue.length + (busy ? 1 : 0)}${busy ? ` · gerade: ${h(busy.item.label)}` : ''}${mine ? ` · ${mine} von dir` : ''}`,
        `🧠 Speicher: ${Math.round(process.memoryUsage().rss / 1048576)} MB · läuft seit ${clock(process.uptime() * 1000)}`].join('\n'));
    }
    if (name === 'neu') {
      const books = library.list().sort((a, b) => String(b.added).localeCompare(String(a.added))).slice(0, 12);
      return send(chat, books.length ? ['🆕 <b>Zuletzt ins Regal</b>', ...books.map(bookLine)].join('\n') : 'Das Regal ist noch leer.');
    }
    if (name === 'buch') return arg ? showBook(chat, arg) : send(chat, 'Welches Buch? /buch_&lt;id&gt; – die IDs stehen in /neu und /suche.');
    if (name === 'suche') {
      if (!arg) return send(chat, 'Wonach? /suche Drachen Höhle');
      const hits = library.search(arg, { limit: 8 });
      if (!hits.length) return send(chat, `Nichts zu „${h(arg)}" im Regal. /finde ${h(arg)} sucht online.`);
      return send(chat, [`🔎 <b>${h(arg)}</b>`, ...hits.map(r => `• <b>${h(r.title)}</b> · Abs. ${r.passage + 1} · /buch_${r.book}\n  <i>${h(r.text.slice(0, 160))}…</i>`)].join('\n'));
    }
    if (name === 'person') return arg ? showResearch(chat, arg) : send(chat, 'Wen soll ich suchen? /person Hildegard von Bingen');
    if (name === 'finde') {
      if (!arg) return send(chat, 'Welches Buch? /finde Grimms Märchen');
      const alts = await freeEditions(arg);
      if (!alts.length) return send(chat, `Keine freie Ausgabe zu „${h(arg)}" gefunden.`);
      return offerEditions(chat, `🔎 Freie Bücher zu „<b>${h(arg)}</b>":`, alts);
    }
    if (name === 'stop') {
      const boards = new Set([...queue.filter(q => q.board.chat === chat).map(q => q.board), ...(busy?.board.chat === chat ? [busy.board] : [])]);
      for (const b of boards) { b.cancelled = true; b.ctrl.abort(new Error('abgebrochen')); for (const it of b.items) if (it.state === 'wait') it.state = 'stop'; b.update(); }
      return send(chat, boards.size ? `⏹ ${boards.size} Import(e) abgebrochen.` : 'Hier läuft gerade nichts.');
    }
    if (cmd && !linksOf(msg).length && !msg.document) return send(chat, 'Den Befehl kenne ich nicht. /help zeigt alles.');

    const doc = msg.document;
    if (doc && msg.media_group_id) {
      const key = chat + ':' + msg.media_group_id;
      let a = albums.get(key);
      if (!a) {
        a = { docs: [], msgs: new Map(), links: new Set(), tags: [], first: msg.message_id };
        albums.set(key, a);
        setTimeout(() => { albums.delete(key); importRequest(chat, a.first, [...a.links], a.docs, d => a.msgs.get(d.file_id), a.tags).catch(e => log('[bot] album: ' + e.message)); }, 1500);
      }
      a.docs.push(doc); a.msgs.set(doc.file_id, msg); linksOf(msg).forEach(l => a.links.add(l)); a.tags.push(...tagsOf(text));
      return;
    }
    const links = linksOf(msg).slice(0, MAX_URLS);
    if (!links.length && !doc) {
      if (msg.photo) return send(chat, 'Fotos kann ich nicht lesen – schick Text als PDF, EPUB oder Link.');
      if (msg.chat.type === 'private' && looksLikeName(text)) return showResearch(chat, text);
      return send(chat, 'Schick mir einen Namen, einen Link oder eine Datei. /help zeigt alles.');
    }
    const extra = linksOf(msg).length - links.length;
    if (extra > 0) send(chat, `Nur die ersten ${MAX_URLS} Links – ${extra} bitte in einer zweiten Nachricht.`);
    return importRequest(chat, msg.message_id, links, doc ? [doc] : [], () => msg, tagsOf(text));
  }

  // ---------------------------------------------------------------- polling
  let active = true, failures = 0;
  async function loop() {
    while (active) {
      try {
        const updates = await api('getUpdates', { offset: state.offset, timeout: 50, allowed_updates: ['message', 'callback_query'] });
        failures = 0;
        for (const u of updates) {
          state.offset = u.update_id + 1;
          // Every update runs on its own: one slow import never holds up the next message or button.
          if (u.message) handleMessage(u.message).catch(e => log('[bot] ' + e.message));
          if (u.callback_query) onCallback(u.callback_query).catch(e => log('[bot] button: ' + e.message));
        }
        if (updates.length) saveState();
      } catch (e) {
        failures++;
        if (failures === 1 || failures % 20 === 0) log('[bot] polling: ' + e.message + (/conflict/i.test(e.message) ? ' (läuft der Bot noch woanders?)' : ''));
        await new Promise(r => setTimeout(r, Math.min(30_000, 1000 * 2 ** Math.min(failures, 5))));
      }
    }
  }
  loop();
  log(`[bot] Telegram library bot on (${owners.size ? 'owner: ' + [...owners].join(', ') : 'noch kein Besitzer – der erste Chat wird es'}` +
    `, ${state.allowed.length} weitere freigegebene Chat(s))`);

  return {
    get active() { return active; },
    chats: chatList,
    allow: allowChat,
    deny: denyChat,
    queue: () => ({ waiting: queue.length, busy: busy?.item.label || null }),
    stop: () => { active = false; },
  };
}

module.exports = { start, extract, pdfText, epubText, docxText, rtfText, unzip, stripHtml, tidy, linksOf, friendly };
