// Library bot against a fake Telegram, a fake website and a fake archive.org: many links at once, an album of
// files, a lending-only item (refused, free editions offered), the stop button, and a book replaced in place.
'use strict';
const test = require('node:test');
const assert = require('node:assert');
const http = require('http');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { createLibrary } = require('../library.js');
const { start, linksOf, extract } = require('../telegram.js');

const para = n => Array.from({ length: n }, (_, i) => `Absatz ${i}: Die Wanderer erreichten die Brücke über den Fluss, und der Wind trug den Geruch von Regen über das Tal.`).join('\n\n');

function fakeWorld() {
  const sent = [], edits = [], calls = [];
  let updates = [], nextId = 1;
  const files = { 'docs/a.txt': para(30), 'docs/b.txt': para(25), 'docs/c.rtf': '{\\rtf1\\ansi ' + para(20).replace(/\n\n/g, '\\par ') + '}' };
  const srv = http.createServer((req, res) => {
    let body = '';
    req.on('data', c => { body += c; });
    req.on('end', () => {
      const u = new URL(req.url, 'http://x');
      const json = (o, code = 200) => { res.writeHead(code, { 'Content-Type': 'application/json' }); res.end(JSON.stringify(o)); };
      // ---- Telegram Bot API
      const tg = u.pathname.match(/^\/botTOKEN\/(\w+)$/);
      if (tg) {
        const m = tg[1]; const b = body && body[0] === '{' ? JSON.parse(body) : {};
        calls.push(m);
        if (m === 'getUpdates') { const out = updates; updates = []; return setTimeout(() => json({ ok: true, result: out }), out.length ? 0 : 50); }
        if (m === 'sendMessage') { const msg = { message_id: nextId++, chat: { id: b.chat_id }, text: b.text, first: b.text, firstMarkup: b.reply_markup, reply_markup: b.reply_markup }; sent.push(msg); return json({ ok: true, result: msg }); }
        if (m === 'editMessageText') { edits.push(b); const msg = sent.find(s => s.message_id === b.message_id); if (msg) { msg.text = b.text; msg.reply_markup = b.reply_markup; } return json({ ok: true, result: true }); }
        if (m === 'getFile') return json({ ok: true, result: { file_path: b.file_id } });
        return json({ ok: true, result: true });
      }
      const f = u.pathname.match(/^\/file\/botTOKEN\/(.+)$/);
      if (f) { res.writeHead(200); return res.end(files[f[1]]); }
      // ---- websites
      if (u.pathname.startsWith('/page/s')) { return setTimeout(() => { res.writeHead(200, { 'Content-Type': 'text/html' }); res.end(`<html><title>Seite ${u.pathname.slice(6)}</title><body><p>${para(15)}</p></body></html>`); }, 300); }
      if (u.pathname.startsWith('/page/')) { res.writeHead(200, { 'Content-Type': 'text/html' }); return res.end(`<html><title>Seite ${u.pathname.slice(6)}</title><body><p>${para(15)}</p></body></html>`); }
      if (u.pathname === '/missing') { res.writeHead(404); return res.end('no'); }
      // ---- archive.org
      if (u.pathname === '/metadata/freebook') return json({ metadata: { title: 'Freies Buch', creator: 'Anon', language: 'ger' }, files: [{ name: 'freebook_djvu.txt', size: '5000' }] });
      if (u.pathname === '/metadata/lentbook') return json({ metadata: { title: 'Geliehenes Buch', creator: 'Autor', 'access-restricted-item': 'true' }, files: [{ name: 'lentbook_djvu.txt', private: 'true' }] });
      if (u.pathname === '/download/freebook/freebook_djvu.txt') { res.writeHead(200, { 'Content-Type': 'text/plain' }); return res.end(para(40)); }
      if (u.pathname === '/books/') return json({ results: [] });
      if (u.pathname === '/w/api.php') return json({ query: { pages: { 1: { title: 'Hildegard von Bingen', extract: 'Hildegard war eine Äbtissin.' } } } });
      if (u.pathname === '/advancedsearch.php' && /creator:\(Hildegard/.test(u.searchParams.get('q'))) { assert.match(u.searchParams.get('q'), /1929-12-31/); return json({ response: { docs: [{ identifier: 'freebook', title: 'Physica', creator: 'Hildegard', year: 1533 }] } }); }
      if (u.pathname === '/advancedsearch.php') return json({ response: { docs: [{ identifier: 'freeedition', title: 'Geliehenes Buch (frei)', creator: 'Autor' }] } });
      res.writeHead(404); res.end();
    });
  });
  return {
    srv, sent, edits, calls,
    push: msg => updates.push({ update_id: nextId++, message: { chat: { id: 42, type: 'private' }, from: { first_name: 'Tay' }, message_id: nextId++, ...msg } }),
    press: (data, message) => updates.push({ update_id: nextId++, callback_query: { id: 'cb' + nextId, data, message } }),
  };
}

const until = async (cond, ms = 15000) => { const t = Date.now(); let v; while (!(v = cond())) { if (Date.now() - t > ms) throw new Error('timeout'); await new Promise(r => setTimeout(r, 30)); } return v; };

test('telegram bot: link flood, album, lending item, stop button', async () => {
  const w = fakeWorld();
  await new Promise(r => w.srv.listen(0, '127.0.0.1', r));
  const base = `http://127.0.0.1:${w.srv.address().port}`;
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'tg-'));
  const library = createLibrary(dir);
  const logs = [];
  const site = base;     // the bot refuses internal addresses unless allowPrivate (only here)
  const bot = start({ token: 'TOKEN', chats: '42', library, dataDir: dir, apiBase: base, archiveBase: base, gutendexBase: base, wikiBase: base, allowPrivate: true, log: l => logs.push(l) });
  try {
    // 1. Twelve links in one message, one of them hidden behind text, one broken, one a duplicate.
    const links = Array.from({ length: 10 }, (_, i) => `${site}/page/${i}`);
    const text = 'Lies das: ' + links.join(' ') + ` ${site}/page/3 ${site}/missing hier #test`;
    w.push({ text, entities: [{ type: 'text_link', offset: 0, length: 4, url: `${site}/page/hidden` }] });
    const board = await until(() => w.sent.find(m => /12 Links/.test(m.first) && /im Regal/.test(m.text)));
    assert.match(board.text, /11 von 12 im Regal/);   // the duplicate counts once, the 404 fails
    assert.match(board.text, /❌/);
    assert.ok(library.list().length >= 10, 'pages shelved: ' + library.list().length);
    assert.ok(w.edits.length >= 1, 'board edited in place');

    // 2. The same link again: skipped, not read twice.
    w.push({ text: `${site}/page/1` });
    await until(() => w.sent.some(m => /Schon im Regal/.test(m.text)));

    // 3. An album of three files arrives as three messages: one board.
    for (const [i, name] of ['a.txt', 'b.txt', 'c.rtf'].entries())
      w.push({ media_group_id: 'g1', document: { file_id: 'docs/' + name, file_unique_id: 'u' + i, file_name: name, file_size: 4000 }, ...(i ? {} : { caption: '#album' }) });
    await until(() => w.sent.some(m => /Alle 3 im Regal/.test(m.text)));
    assert.ok(library.list().some(b => b.title === 'c' && b.tags.includes('album')));

    // 4. archive.org: a free book is shelved, a lending-only one is refused and free editions are offered.
    w.push({ text: `https://archive.org/details/freebook` });
    await until(() => library.list().some(b => b.title === 'Freies Buch'));
    w.push({ text: `https://archive.org/details/lentbook` });
    await until(() => w.sent.some(m => /nur ausleihbar/.test(m.text)));
    const offer = w.sent.find(m => /nur ausleihbar/.test(m.text));
    assert.ok(offer.reply_markup.inline_keyboard.some(r => /Geliehenes Buch \(frei\)/.test(r[0].text)));
    assert.ok(!library.list().some(b => b.title === 'Geliehenes Buch'));

    // A bare name: who that was, and what is free by and about them, all of it with one tap. A sentence is not a name.
    w.push({ text: 'Hildegard von Bingen' });
    const found = await until(() => w.sent.find(m => /Äbtissin/.test(m.text)));
    const keys = found.reply_markup.inline_keyboard.map(r => r[0].text);
    assert.ok(keys.some(k => /✍️ Physica \(1533\)/.test(k)), keys.join()); assert.match(keys.at(-1), /Alle 3 holen/);
    w.push({ text: 'Kannst du mir bitte sagen, wie das hier alles funktioniert?' });
    await until(() => w.sent.some(m => /einen Namen, einen Link/.test(m.text)));

    // 5. Stop button: pressing it during a long batch stops what is still waiting.
    const many = Array.from({ length: 20 }, (_, i) => `${site}/page/s${i}`).join(' ');
    w.push({ text: many });
    const live = await until(() => w.sent.find(m => /20 Links/.test(m.first)));
    w.press(live.firstMarkup.inline_keyboard[0][0].callback_data, { chat: { id: 42 }, message_id: live.message_id });
    await until(() => /Abgebrochen/.test(live.text));
    assert.ok(library.list().filter(b => /^Seite s/.test(b.title)).length < 20);

    // 6. /status and /suche answer.
    w.push({ text: '/status' });
    await until(() => w.sent.some(m => /Bücher/.test(m.text) && /Warteschlange/.test(m.text)));
    w.push({ text: '/suche Brücke Fluss' });
    await until(() => w.sent.some(m => /🔎/.test(m.text) && /\/buch_/.test(m.text)));
  } catch (e) { console.log(JSON.stringify(w.sent.map(m => m.text).slice(-4), null, 1), logs.slice(-10), w.calls.filter(c => c !== 'getUpdates').slice(-10)); throw e; } finally {
    bot.stop();
    w.srv.close(); w.srv.closeAllConnections?.();
  }
});

test('telegram bot: links behind text, trailing punctuation, RTF', async () => {
  const links = linksOf({ text: 'Siehe (https://a.de/x). und hier', entities: [{ type: 'text_link', url: 'https://b.de/y' }] });
  assert.deepEqual(links, ['https://a.de/x', 'https://b.de/y']);
  const t = await extract(Buffer.from('{\\rtf1\\ansi Hallo\\par Welt \\\'e4\\par}'), '', 'x.rtf');
  assert.match(t, /Hallo\nWelt ä/);
});

test('library: replacing and removing a book keeps search right without a rebuild', () => {
  const lib = createLibrary(fs.mkdtempSync(path.join(os.tmpdir(), 'lib-')));
  const a = lib.add({ title: 'Alpha', text: para(10) + '\n\nZebrafinken singen laut.' });
  lib.add({ title: 'Beta', text: para(10) });
  assert.equal(lib.search('Zebrafinken')[0].book, a.id);
  lib.add({ title: 'Alpha', text: para(10) + '\n\nKolibris schwirren leise.' });   // same id: replaced
  assert.equal(lib.search('Zebrafinken').length, 0);
  assert.equal(lib.search('Kolibris')[0].title, 'Alpha');
  lib.remove(a.id);
  assert.equal(lib.search('Kolibris').length, 0);
  assert.equal(lib.list().length, 1);
});
