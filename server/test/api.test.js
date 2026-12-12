// Runs the real server against a mock OpenRouter. node --test test/
'use strict';
const test = require('node:test');
const assert = require('node:assert');
const http = require('http');
const fs = require('fs');
const os = require('os');
const path = require('path');

const seen = [];
let flaky = 0;
let moderation = '{"ok":true}';
const mock = http.createServer((req, res) => {
  let b = ''; req.on('data', c => b += c); req.on('end', () => {
    const body = JSON.parse(b); seen.push({ body, auth: req.headers.authorization, url: req.url });
    if (req.url === '/embed') {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ data: body.input.map((s, index) => ({ index, embedding: Array.from({ length: 3072 }, (_, k) => (k === s.length % 8 ? 3 : 0) + (k < 8 ? 1 : 0)) })) }));
    }
    const last = body.messages.at(-1)?.content;
    if (req.url === '/poll') {
      if (last === 'quota gone') { res.writeHead(402, { 'Content-Type': 'application/json' }); return res.end('{"error":{"message":"no pollen"}}'); }
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ model: body.model, choices: [{ message: { role: 'assistant', content: 'Hallo von Pollinations.' } }] }));
    }
    if (body.model === 'limited/model:free') {
      res.writeHead(429, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ error: { message: 'Rate limit exceeded: free-models-per-day' } }));
    }
    if (req.url === '/gemini' && (last === 'quota gone' || last === 'gemini empty')) {
      res.writeHead(429, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ error: { message: 'Quota exceeded' } }));
    }
    if (req.url === '/gemini') {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ model: body.model, choices: [{ message: { role: 'assistant', content: 'Hallo von Gemini.' } }] }));
    }
    if (body.model === 'flaky/model:free' && !(flaky++ % 2)) {
      res.writeHead(503, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ error: { message: 'This model is currently experiencing high demand.' } }));
    }
    if (body.model === 'slow/model:free') return setTimeout(() => {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ choices: [{ message: { role: 'assistant', content: 'Zu spät.' } }] }));
    }, 1500);
    if (body.model === 'think/model:free' && body.reasoning?.enabled === false) {
      res.writeHead(400, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ error: { message: 'Reasoning is mandatory for this endpoint and cannot be disabled.' } }));
    }
    const sys = body.messages[0]?.content || '';
    const content = sys.includes('You review user-made characters') ? moderation : 'Hallo aus dem Mock.';
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ choices: [{ message: { role: 'assistant', content } }] }));
  });
});

// Mock GitHub: one release with an APK; the asset download redirects to "storage" like the real API.
const ghSeen = [];
const APK_BYTES = Buffer.from('PK fake apk bytes');
const github = http.createServer((req, res) => {
  ghSeen.push({ url: req.url, auth: req.headers.authorization });
  const rel = { tag_name: 'v0.15.1', name: 'Velthar v0.15.1', body: 'Neonia', published_at: '2026-11-29T01:00:00Z', assets: [{ id: 7, name: 'velthar-v0.15.1.apk', size: APK_BYTES.length }] };
  if (req.url.endsWith('/releases/latest') || req.url.endsWith('/releases/tags/v0.15.1')) { res.writeHead(200, { 'Content-Type': 'application/json' }); return res.end(JSON.stringify(rel)); }
  if (req.url.endsWith('/releases/assets/7')) { res.writeHead(302, { Location: `http://127.0.0.1:${github.address().port}/storage/blob` }); return res.end(); }
  if (req.url === '/storage/blob') { res.writeHead(200, { 'Content-Type': 'application/octet-stream' }); return res.end(APK_BYTES); }
  res.writeHead(404); res.end('{}');
});

let base;
const DEV = { 'X-Velthar-Device': 'device-aaaaaaaaaaaaaaaa', 'Content-Type': 'application/json' };
const DEV2 = { 'X-Velthar-Device': 'device-bbbbbbbbbbbbbbbb', 'Content-Type': 'application/json' };
async function call(method, p, body, headers = DEV) {
  const r = await fetch(base + p, { method, headers, body: body ? JSON.stringify(body) : undefined });
  const t = r.headers.get('content-type') || '';
  return { status: r.status, json: t.includes('json') ? await r.json() : await r.arrayBuffer() };
}

test.before(async () => {
  await new Promise(r => mock.listen(0, r));
  await new Promise(r => github.listen(0, r));
  Object.assign(process.env, {
    OPENROUTER_API_KEY: 'sk-test', OPENROUTER_URL: `http://127.0.0.1:${mock.address().port}`, SERVER_PORT: '0',
    DATA_DIR: fs.mkdtempSync(path.join(os.tmpdir(), 'velthar-')), ADMIN_TOKEN: 'admintoken', DEFAULT_MODEL: 'free/model:free', ALLOWED_MODELS: 'paid/model,think/model:free,slow/model:free,flaky/model:free,limited/model:free',
    GEMINI_API_KEY: 'gm-test', GEMINI_URL: `http://127.0.0.1:${mock.address().port}/gemini`, GEMINI_EMBED_URL: `http://127.0.0.1:${mock.address().port}/embed`,
    POLLINATIONS_API_KEY: 'pk-test', POLLINATIONS_URL: `http://127.0.0.1:${mock.address().port}/poll`, HEDGE_MS: '300',
    DAILY_PUBLISH_LIMIT: '3', HIDE_AFTER_REPORTS: '2', IMAGE_MODEL: 'img/model:free',
    GITHUB_TOKEN: 'ghp-test', GITHUB_API: `http://127.0.0.1:${github.address().port}`,
  });
  const { server } = require('../server.js');
  await new Promise(r => server.listening ? r() : server.once('listening', r));
  base = `http://127.0.0.1:${server.address().port}`;
});
test.after(() => { mock.close(); github.close(); require('../server.js').server.close(); });

test('embeddings: cut to 768 dims, unit length, key stays on the server', async () => {
  const r = await call('POST', '/v1/embeddings', { input: ['Schiff', 'Taverne'] });
  assert.equal(r.status, 200);
  assert.equal(r.json.data.length, 2);
  const v = r.json.data[0].embedding;
  assert.equal(v.length, 768);
  assert.ok(Math.abs(Math.hypot(...v) - 1) < 1e-3);
  const sent = seen.findLast(s => s.url === '/embed');
  assert.equal(sent.auth, 'Bearer gm-test');
  assert.equal(sent.body.model, 'gemini-embedding-001');
  assert.equal((await call('POST', '/v1/embeddings', { input: [] })).status, 400);
  assert.equal((await call('POST', '/v1/embeddings', { input: ['x'] }, { 'Content-Type': 'application/json' })).status, 400);
});

test('health', async () => {
  const r = await call('GET', '/health');
  assert.equal(r.json.ok, true); assert.equal(r.json.ai, true);
});

test('chat proxy keeps the key server-side and picks the model', async () => {
  const r = await call('POST', '/v1/chat/completions', { model: 'anthropic/claude-expensive', messages: [{ role: 'user', content: 'Hi' }], max_tokens: 99999 });
  assert.equal(r.status, 200);
  assert.equal(r.json.choices[0].message.content, 'Hallo aus dem Mock.');
  const sent = seen.at(-1);
  assert.equal(sent.auth, 'Bearer sk-test');
  assert.equal(sent.body.model, 'free/model:free');          // unknown model → default
  assert.equal(sent.body.max_tokens, 1500);             // capped
  assert.deepEqual(sent.body.reasoning, { enabled: false, exclude: true });
});

test('a slow free model is hedged with Gemini, which answers without thinking', async () => {
  const t = Date.now();
  const r = await call('POST', '/v1/chat/completions', { model: 'slow/model:free', messages: [{ role: 'user', content: 'Hi' }] });
  assert.equal(r.status, 200);
  assert.equal(r.json.choices[0].message.content, 'Hallo von Gemini.');
  assert.ok(Date.now() - t < 1400, 'did not wait for the slow model');
  const g = seen.findLast(s => s.url === '/gemini');
  assert.equal(g.body.reasoning_effort, 'none');
  assert.equal(g.auth, 'Bearer gm-test');
});

test('a quick "high demand" 503 is retried instead of shown to the player', async () => {
  const r = await call('POST', '/v1/chat/completions', { model: 'flaky/model:free', messages: [{ role: 'user', content: 'quota gone' }] });
  assert.equal(r.status, 200);
  assert.equal(r.json.choices[0].message.content, 'Hallo aus dem Mock.');
  assert.ok(seen.filter(s => s.body.model === 'flaky/model:free').length >= 2);
});

test('OpenRouter and Gemini out of quota: Pollinations answers with its model and key', async () => {
  const r = await call('POST', '/v1/chat/completions', { model: 'limited/model:free', messages: [{ role: 'user', content: 'gemini empty' }] });
  assert.equal(r.status, 200);
  assert.equal(r.json.choices[0].message.content, 'Hallo von Pollinations.');
  const p = seen.findLast(s => s.url === '/poll');
  assert.equal(p.auth, 'Bearer pk-test');
  assert.equal(p.body.model, 'deepseek/deepseek-v4.1-flash');
});

test('a fast OpenRouter reply never touches Gemini', async () => {
  const before = seen.filter(s => s.url === '/gemini').length;
  const r = await call('POST', '/v1/chat/completions', { model: 'velthar', messages: [{ role: 'user', content: 'Hi' }] });
  assert.equal(r.json.choices[0].message.content, 'Hallo aus dem Mock.');
  await new Promise(r => setTimeout(r, 400));
  assert.equal(seen.filter(s => s.url === '/gemini').length, before);
});

test('image requests use the image model', async () => {
  await call('POST', '/v1/chat/completions', { model: 'velthar', modalities: ['image', 'text'], messages: [{ role: 'user', content: 'paint' }] });
  assert.equal(seen.at(-1).body.model, 'img/model:free');
});

test('free only: an allowed but paid model is never used', async () => {
  await call('POST', '/v1/chat/completions', { model: 'paid/model', messages: [{ role: 'user', content: 'Hi' }] });
  assert.equal(seen.at(-1).body.model, 'openrouter/free');
});

test('models that require reasoning are retried with hidden reasoning', async () => {
  const r = await call('POST', '/v1/chat/completions', { model: 'think/model:free', messages: [{ role: 'user', content: 'Hi' }] });
  assert.equal(r.status, 200);
  assert.deepEqual(seen.at(-1).body.reasoning, { exclude: true });
});

test('chat needs a device id', async () => {
  const r = await call('POST', '/v1/chat/completions', { messages: [{ role: 'user', content: 'x' }] }, { 'Content-Type': 'application/json' });
  assert.equal(r.status, 400);
});

const pim = { name: 'Moosbart', tagline: 'Ein brummiger Waldgeist', emoji: '🌿', traits: { liebevoll: 3, extro: 99 }, categories: { Kernkonzept: 'Hütet einen Hain.', Aussehen: 'Moos statt Bart.' } };

let id;
test('publish, list, get, like, download count', async () => {
  const jpeg = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 1, 2, 3, 4]).toString('base64');
  const p = await call('POST', '/v1/characters', { character: pim, author: 'Tay', tags: ['Wald'], portrait: jpeg });
  assert.equal(p.status, 201); assert.equal(p.json.status, 'live'); id = p.json.id;
  const l = await call('GET', '/v1/characters?sort=new');
  assert.equal(l.json.items[0].name, 'Moosbart'); assert.equal(l.json.items[0].hasPortrait, true);
  const g = await call('GET', '/v1/characters/' + id, null, DEV2);
  assert.equal(g.json.traits.extro, 25);               // clamped
  assert.equal(g.json.categories.Kernkonzept, 'Hütet einen Hain.');
  assert.equal(g.json.mine, false);
  await call('GET', '/v1/characters/' + id, null, DEV2);  // second download same day doesn't count
  const g2 = await call('GET', '/v1/characters/' + id);
  assert.equal(g2.json.downloads, 1); assert.equal(g2.json.mine, true);
  const lk = await call('POST', `/v1/characters/${id}/like`, {}, DEV2);
  assert.deepEqual(lk.json, { likes: 1, liked: true });
  const img = await call('GET', `/v1/characters/${id}/portrait`);
  assert.equal(img.status, 200);
});

test('hard limits reject minors and school settings without asking the AI', async () => {
  const before = seen.length;
  const r = await call('POST', '/v1/characters', { character: { name: 'Lia', tagline: 'Schülerin, 16 Jahre alt' } });
  assert.equal(r.status, 422); assert.equal(seen.length, before);
});

test('AI moderation can reject', async () => {
  moderation = '{"ok":false,"reason":"reale Person"}';
  const r = await call('POST', '/v1/characters', { character: { name: 'Olaf Scholz', tagline: 'Kanzler' } }, DEV2);
  moderation = '{"ok":true}';
  assert.equal(r.status, 422); assert.match(r.json.error.message, /reale Person/);
});

test('reports hide, admin restores, owner deletes', async () => {
  await call('POST', `/v1/characters/${id}/report`, { reason: 'komisch' }, DEV2);
  await call('POST', `/v1/characters/${id}/report`, { reason: 'komisch' }, DEV2);  // same device counts once
  assert.equal((await call('GET', '/v1/characters')).json.total, 1);
  await call('POST', `/v1/characters/${id}/report`, { reason: 'x' }, { ...DEV, 'X-Velthar-Device': 'device-cccccccccccccccc' });
  assert.equal((await call('GET', '/v1/characters')).json.total, 0);
  assert.equal((await call('GET', '/v1/admin/queue')).status, 403);
  const admin = { ...DEV, Authorization: 'Bearer admintoken' };
  assert.equal((await call('GET', '/v1/admin/queue', null, admin)).json.items.length, 1);
  await call('POST', `/v1/admin/characters/${id}/approve`, {}, admin);
  assert.equal((await call('GET', '/v1/characters')).json.total, 1);
  assert.equal((await call('DELETE', '/v1/characters/' + id, null, DEV2)).status, 403);
  assert.equal((await call('DELETE', '/v1/characters/' + id)).status, 200);
});

test('app update: latest release and APK come through the server, token stays there', async () => {
  const r = await call('GET', '/v1/app/latest');
  assert.equal(r.status, 200);
  assert.equal(r.json.version, '0.15.1');
  assert.equal(r.json.apk, '/v1/app/apk/v0.15.1');
  assert.equal(r.json.assetId, undefined);
  assert.equal(ghSeen[0].auth, 'Bearer ghp-test');
  const apk = await fetch(base + r.json.apk);
  assert.equal(apk.status, 200);
  assert.equal(apk.headers.get('content-type'), 'application/vnd.android.package-archive');
  assert.deepEqual(Buffer.from(await apk.arrayBuffer()), APK_BYTES);
  // Storage never sees the token; the second download comes from disk.
  assert.equal(ghSeen.find(s => s.url === '/storage/blob').auth, undefined);
  const before = ghSeen.length;
  assert.equal((await fetch(base + r.json.apk)).status, 200);
  assert.equal(ghSeen.length, before);
  assert.equal((await call('GET', '/v1/app/apk/latest')).status, 400);
});

test('broken (looping) replies are recognised, normal German is not', () => {
  const { looksBroken } = require('../server.js');
  assert.equal(looksBroken('"Russisch," schnar du suchst eeinen Weg zur e eVerflechtung, aber duverstehst kaum, wie Russ isteeee ee eee eee e e ee e eee ee eee ee eee ee e ee e eee ee ee e ee eee'), true);
  assert.equal(looksBroken('Es ist spät, Svelator. Die Schatten ziehen sich lang, und die Glockenfestung scheint in dieser Stille zu atmen. Hast du etwas bemerkt?'), false);
  assert.equal(looksBroken('*schnurrt*'), false);
});

test('library: admin adds a book, anyone searches and reads passages', async () => {
  const ADM = { Authorization: 'Bearer admintoken', 'Content-Type': 'application/json' };
  const text = [
    'Vom Umgang mit Fremden',
    'Wer in eine fremde Stadt kommt, der höre zuerst zu, ehe er spricht. Die Sitten des Ortes lernt man durch Beobachtung, nicht durch Belehrung.',
    'Vom Gespräch',
    'Ein gutes Gespräch gleicht einem Spiel mit dem Ball: Man wirft ihn zurück, statt ihn festzuhalten. Fragen öffnen, Urteile schließen.',
    'Von der Freundschaft',
    'Freundschaft verlangt Geduld und Ehrlichkeit. Wer nur schmeichelt, ist kein Freund; wer nur tadelt, auch nicht.',
  ].join('\n\n').repeat(3);
  assert.equal((await call('POST', '/v1/admin/library', { title: 'Kleine Umgangslehre', author: 'Test', text }, DEV)).status, 403);
  const add = await call('POST', '/v1/admin/library', { title: 'Kleine Umgangslehre', author: 'Test', tags: 'umgang,gespräch', text }, ADM);
  assert.equal(add.status, 201);
  assert.ok(add.json.passages >= 1);
  const list = await call('GET', '/v1/library');
  assert.equal(list.json.books[0].title, 'Kleine Umgangslehre');
  const s = await call('GET', '/v1/library/search?strict=0&q=' + encodeURIComponent('Wie führe ich ein Gespräch mit Fremden?'));
  assert.equal(s.status, 200);
  assert.ok(s.json.results.length >= 1);
  assert.match(s.json.results[0].text, /Gespräch|Fremd/);
  assert.equal((await call('GET', '/v1/library/search?q=' + encodeURIComponent('Quantenchromodynamik'))).json.results.length, 0);
  // AI lookups (strict, the default): chat filler finds nothing
  assert.equal((await call('GET', '/v1/library/search?q=' + encodeURIComponent('Hallo, wie geht es dir heute?'))).json.results.length, 0);
  const book = await call('GET', '/v1/library/books/' + add.json.id);
  assert.ok(book.json.contents.includes('Vom Gespräch'));
  const p = await call('GET', `/v1/library/books/${add.json.id}/0?count=2`);
  assert.ok(p.json.passages.length >= 1);
  assert.equal((await call('POST', '/v1/library', {}, DEV)).status, 405);
  assert.equal((await call('DELETE', '/v1/admin/library/' + add.json.id, null, ADM)).status, 200);
  assert.equal((await call('GET', '/v1/library')).json.books.length, 0);
});

test('library: Gutenberg licence header and footer are stripped, headings travel with passages', () => {
  const { stripGutenberg, chunk, tokens } = require('../library.js');
  const t = stripGutenberg('Header blah\n*** START OF THE PROJECT GUTENBERG EBOOK X ***\nERSTES KAPITEL\n\nText hier.\n*** END OF THE PROJECT GUTENBERG EBOOK X ***\nLicence');
  assert.equal(t, 'ERSTES KAPITEL\n\nText hier.');
  assert.equal(chunk(t)[0].heading, 'ERSTES KAPITEL');
  assert.deepEqual(tokens('Die Gespräche'), tokens('das Gespräch'));
});

test('library: a maintenance page from Gutenberg is refused, not shelved', async () => {
  const { createLibrary } = require('../library.js');
  const lib = createLibrary(fs.mkdtempSync(path.join(os.tmpdir(), 'lib-')));
  const html = async url => ({ ok: url.includes('gutendex'), status: url.includes('gutendex') ? 200 : 503,
    headers: { get: () => url.includes('gutendex') ? 'application/json' : 'text/html' },
    json: async () => ({ id: 1, title: 'X', authors: [], formats: { 'text/plain; charset=utf-8': 'https://gutenberg/x.txt' } }), text: async () => '<html>down</html>' });
  await assert.rejects(lib.importGutenberg({ id: 1 }, html), /unavailable/);
  assert.equal(lib.list().length, 0);
});
