// Runs the real server against a mock OpenRouter. node --test test/
'use strict';
const test = require('node:test');
const assert = require('node:assert');
const http = require('http');
const fs = require('fs');
const os = require('os');
const path = require('path');

let full = 0;
const seen = [];
let flaky = 0;
let moderation = '{"ok":true}';
const mock = http.createServer((req, res) => {
  let b = ''; req.on('data', c => b += c); req.on('end', () => {
    const body = (req.headers['content-type'] || '').startsWith('multipart/') ? { raw: b } : JSON.parse(b || '{}'); seen.push({ body, auth: req.headers.authorization, url: req.url });
    if (req.url === '/say-gemini') {
      const said = body.input[0].content[0].text;
      if (said === 'gemini full' || (said === 'lite only' && body.model === 'gem-tts')) { res.writeHead(429, { 'Content-Type': 'application/json' }); return res.end('{"error":{"message":"quota"}}'); }
      res.writeHead(200, { 'Content-Type': 'text/event-stream' });
      const pcm = Buffer.from([1, 0, 2, 0, 3, 0, 4, 0, 5, 0, 6, 0, 7, 0]);   // cut in the middle of a sample
      const ev = b => `event: step.delta\ndata: ${JSON.stringify({ event_type: 'step.delta', delta: { type: 'audio', data: b.toString('base64') } })}\n\n`;
      const all = 'data: {"event_type":"interaction.start"}\n\n' + ev(pcm.subarray(0, 5)) + ev(pcm.subarray(5));
      res.write(all.slice(0, 70)); return setTimeout(() => res.end(all.slice(70) + 'data: [DONE]\n\n'), 20);
    }
    if (req.url === '/say-openrouter') {
      if (body.model === 'fish-audio/a:free') { res.writeHead(429, { 'Content-Type': 'application/json' }); return res.end('{"error":{"message":"free limit"}}'); }
      res.writeHead(200, { 'Content-Type': 'audio/pcm;rate=44100;channels=1' }); return res.end(Buffer.alloc(40, 9));
    }
    if (body.model === 'img/model:free' && body.messages.at(-1).content !== 'paint') { res.writeHead(503, { 'Content-Type': 'application/json' }); return res.end('{}'); }
    if (req.url.startsWith('/paint/')) {
      if (req.url.includes('model=first')) { res.writeHead(502, { 'Content-Type': 'application/json' }); return res.end('{}'); }
      res.writeHead(200, { 'Content-Type': 'image/jpeg' }); return res.end(Buffer.alloc(3000, 7));
    }
    if (req.url === '/discord') { res.writeHead(204); return res.end(); }
    if (req.url === '/embed') {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ data: body.input.map((s, index) => ({ index, embedding: Array.from({ length: 3072 }, (_, k) => (k === s.length % 8 ? 3 : 0) + (k < 8 ? 1 : 0)) })) }));
    }
    const last = body.messages.at(-1)?.content;
    if (req.url === '/claude') {
      const say = (text, stop = 'end_turn') => { res.writeHead(200, { 'Content-Type': 'application/json' }); res.end(JSON.stringify({ model: body.model, stop_reason: stop, content: [{ type: 'thinking', thinking: '' }, { type: 'text', text }], usage: { input_tokens: 100, output_tokens: 20 } })); };
      if (Array.isArray(last) && /shopping receipts/.test(JSON.stringify(body.system))) return say('{"shop":"REWE","total":"5.18","items":[' + Array(60).fill('{"n":"Milch","eur":"1.19"}').join() + ']}');
      if (Array.isArray(last)) return say(last[0].source.data.endsWith('BAD=') ? 'NO' : 'Ein Hund im Schnee.');
      if (last.startsWith('PASSAGES:')) return say(last.includes('Quacksalber') ? '0' : '2, 1, 99'); if (last === 'tell a story') return say('Es war einmal.'); if (last === 'remember this') return say('FAKTEN: Pim mag Löffel.'); if (last === 'refused story') return body.model.includes('sonnet') ? say('', 'refusal') : say('Haiku erzählt weiter.');
      // Claude only answers the test that asks for it; everywhere else it is down and the chain goes on as before.
      if (!['claude please', 'slow gemini'].includes(last)) { res.writeHead(529, { 'Content-Type': 'application/json' }); return res.end('{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}'); }
      res.writeHead(200, { 'Content-Type': 'application/json' });
      const tokens = last === 'claude please' ? 1_000_000 : 100;
      return res.end(JSON.stringify({ model: body.model, stop_reason: 'end_turn', content: [{ type: 'text', text: 'Hallo von Claude.' }], usage: { input_tokens: tokens, output_tokens: 12 * tokens } }));
    }
    if (req.url === '/gemini' && last === 'stubborn thinker' && body.reasoning_effort === 'none') {
      res.writeHead(400, { 'Content-Type': 'application/json' });
      return res.end('[{"error":{"code":400,"message":"Thinking level MINIMAL is not supported for this model. Please retry with other thinking level."}}]');
    }
    if (req.url === '/gemini' && last === 'cut off') {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ model: body.model, choices: [{ finish_reason: 'length', message: { role: 'assistant', content: '*Dagny schn' } }] }));
    }
    // 'gemini hangs': only the first model hangs, its fallback answers.
    if (req.url === '/gemini' && (last === 'slow gemini' || (last === 'gemini hangs' && body.model !== 'gemini-lite-test'))) return setTimeout(() => {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ model: body.model, choices: [{ message: { role: 'assistant', content: 'Gemini, viel zu spät.' } }] }));
    }, 1500);
    if (last === 'full for a moment' && (body.model !== 'openrouter/free' || full++ < 1)) { res.writeHead(503, { 'Content-Type': 'application/json' }); return res.end('{"error":{"message":"Provider returned error"}}'); }
    if (last === 'all down' && body.model !== 'openrouter/free') { res.writeHead(503, { 'Content-Type': 'application/json' }); return res.end('{"error":{"message":"Provider returned error"}}'); }
    if (last === 'all down') { res.writeHead(200, { 'Content-Type': 'application/json' }); return res.end(JSON.stringify({ model: 'some/other:free', choices: [{ message: { role: 'assistant', content: body.models ? 'Kette' : 'Ich bin noch wach.' } }] })); }
    if (req.url === '/poll') {
      if (last === 'quota gone') { res.writeHead(402, { 'Content-Type': 'application/json' }); return res.end('{"error":{"message":"no pollen"}}'); }
      res.writeHead(200, { 'Content-Type': 'application/json' });
      if (last === 'balance gone') return res.end(JSON.stringify({ model: body.model, choices: [{ message: { role: 'assistant', content: 'This request needs about $0.0011 available. That is more than your balance. [Complete a Quest](<https://enter.pollinations.ai/quests>) or [top up](<https://enter.pollinations.ai/top-up>).' } }] }));
      return res.end(JSON.stringify({ model: body.model, choices: [{ message: { role: 'assistant', content: 'Hallo von Pollinations.' } }] }));
    }
    if (body.model === 'limited/model:free' || last === 'balance gone' && body.model === 'openrouter/free') {
      res.writeHead(429, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify({ error: { message: 'Rate limit exceeded: free-models-per-day' } }));
    }
    if (req.url === '/gemini' && (['quota gone', 'gemini empty', 'balance gone', 'claude please'].includes(last))) {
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
    const content = sys.includes('You review user-made characters') || sys.includes('You review a user-made adventure') ? moderation
      : sys.includes('You review a reported chat message') ? (/idiot|slurname/.test(last.split('line by').at(-1)) ? '{"ok":false,"reason":"harassment"}' : /unsure/.test(last) ? 'hmm' : '{"ok":true}')
      : 'Hallo aus dem Mock.';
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
    DATA_DIR: fs.mkdtempSync(path.join(os.tmpdir(), 'velthar-')), ADMIN_TOKEN: 'admintoken', TECH_PASSWORD: 'techpass', DEFAULT_MODEL: 'free/model:free', ALLOWED_MODELS: 'paid/model,think/model:free,slow/model:free,flaky/model:free,limited/model:free',
    GEMINI_API_KEY: 'gm-test', GEMINI_URL: `http://127.0.0.1:${mock.address().port}/gemini`, GEMINI_EMBED_URL: `http://127.0.0.1:${mock.address().port}/embed`,
    POLLINATIONS_API_KEY: 'pk-test', PAINT_URL: `http://127.0.0.1:${mock.address().port}/paint/`, PAINT_MODELS: 'first,second', POLLINATIONS_URL: `http://127.0.0.1:${mock.address().port}/poll`, LAST_PAUSE_MS: '20', HEDGE_MS: '300',
    ANTHROPIC_API_KEY: 'ak-test', ANTHROPIC_URL: `http://127.0.0.1:${mock.address().port}/claude`, CLAUDE_BUDGET_USD: '6', BACKUP_HEDGE_MS: '250', GEMINI_TIMEOUT_MS: '900', GEMINI_FALLBACK_MODEL: 'gemini-lite-test', CLAUDE_MAIN: '1', HELPER_MODEL: 'limited/model:free',
    DAILY_PUBLISH_LIMIT: '3', HIDE_AFTER_REPORTS: '2', DAILY_ACCOUNT_LIMIT: '40', IMAGE_MODEL: 'img/model:free',
    FEEDBACK_WEBHOOK: `http://127.0.0.1:${mock.address().port}/discord`, DAILY_FEEDBACK_LIMIT: '2',
    GEMINI_SPEECH_URL: `http://127.0.0.1:${mock.address().port}/say-gemini`, GEMINI_SPEECH_MODELS: 'gem-tts,gem-lite-tts', DAILY_SPEECH_LIMIT: '6',
    OPENROUTER_SPEECH_URL: `http://127.0.0.1:${mock.address().port}/say-openrouter`, OPENROUTER_SPEECH_MODELS: 'fish-audio/a:free,elevenlabs/paid,heygen/b:free',
    GITHUB_TOKEN: 'ghp-test', GITHUB_API: `http://127.0.0.1:${github.address().port}`,
  });
  const { server } = require('../server.js');
  await new Promise(r => server.listening ? r() : server.once('listening', r));
  base = `http://127.0.0.1:${server.address().port}`;
});
test.after(() => { mock.close(); github.close(); require('../server.js').server.close(); });

test('feedback: forwarded to the Discord webhook, no pings, daily limit', async () => {
  const r = await call('POST', '/v1/feedback', { text: 'Button broken @everyone', kind: 'Bug', screen: 'Chat', app: '0.26.2' });
  assert.equal(r.status, 200);
  const sent = seen.findLast(s => s.url === '/discord').body;
  assert.deepEqual(sent.allowed_mentions, { parse: [] });
  assert.equal(sent.embeds[0].title, 'Bug');
  assert.ok(sent.embeds[0].description.startsWith('Button broken') && !sent.embeds[0].description.includes('@everyone'));
  assert.ok(sent.embeds[0].fields.some(f => f.name === 'Screen' && f.value === 'Chat'));
  assert.equal((await call('POST', '/v1/feedback', { text: '  ' })).status, 400);
  // No page limit: eight pages and more arrive whole, as a file next to the embed.
  const pages = 'Seite voller Feedback. '.repeat(2000);
  assert.equal((await call('POST', '/v1/feedback', { text: pages }, DEV2)).status, 200);
  const raw = seen.findLast(s => s.url === '/discord').body.raw;
  assert.ok(raw.includes('feedback.txt') && raw.includes(pages.trim()));
  assert.equal((await call('POST', '/v1/feedback', { text: 'second' })).status, 200);
  assert.equal((await call('POST', '/v1/feedback', { text: 'third' })).status, 429);
});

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

test('the app\'s own test runs are let through and are no players', async () => {
  const f = path.join(process.env.DATA_DIR, '.test-key'), key = fs.readFileSync(f, 'utf8').trim(); assert.equal(key.length, 48);
  const day = async () => (await call('GET', '/v1/tech', null, { 'Content-Type': 'application/json', Authorization: 'Bearer techpass' })).json.days.at(-1);
  const ask = (device, extra) => call('POST', '/v1/chat/completions', { messages: [{ role: 'user', content: 'Hi' }] }, { 'Content-Type': 'application/json', 'X-Velthar-Device': device, ...extra });
  const before = await day(); assert.ok(before);
  for (let i = 0; i < 40; i++) assert.equal((await ask(`test-run-device-${i}-0000`, { 'X-Velthar-Test': key })).status, 200);
  const then = await day(); assert.equal(then.players, before.players); assert.equal(then.in, before.in); assert.equal(then.replies, before.replies); assert.equal((then.tests || 0) - (before.tests || 0), 40);
  assert.equal((await ask('not-a-test-device-0001', { 'X-Velthar-Test': 'x'.repeat(48) })).status, 200); assert.equal((await day()).players, before.players + 1);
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

test('a Gemini model that hangs is given up after GEMINI_TIMEOUT_MS; its fallback answers, and the next request skips it', async () => {
  const ask = () => call('POST', '/v1/chat/completions', { model: 'velthar-helper', messages: [{ role: 'user', content: 'gemini hangs' }] });
  const asked = () => seen.filter(s => s.url === '/gemini' && s.body.messages.at(-1).content === 'gemini hangs').map(s => s.body.model);
  let t = Date.now();
  let r = await ask();
  assert.equal(r.json.choices[0].message.content, 'Hallo von Gemini.');
  assert.ok(Date.now() - t < 1400, 'gave up before the late reply of the first model');
  assert.equal(asked().length, 2, 'the first model was asked, then its fallback');
  assert.equal(asked()[1], 'gemini-lite-test');
  t = Date.now();
  r = await ask();
  assert.equal(r.json.choices[0].message.content, 'Hallo von Gemini.');
  assert.ok(Date.now() - t < 500, 'the model that hung is resting: no second wait');
  assert.deepEqual(asked().slice(2), ['gemini-lite-test']);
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

test('Pollinations out of balance: its "top up" notice never reaches the player as a reply', async () => {
  const r = await call('POST', '/v1/chat/completions', { model: 'limited/model:free', messages: [{ role: 'user', content: 'balance gone' }] });
  assert.notEqual(r.status, 200);
  assert.ok(!JSON.stringify(r.json).includes('pollinations.ai'));
});

test('a Gemini that thinks for ages does not keep the player waiting: Claude answers meanwhile', async () => {
  const t = Date.now();
  const r = await call('POST', '/v1/chat/completions', { model: 'velthar-helper', messages: [{ role: 'user', content: 'slow gemini' }] });
  assert.equal(r.json.choices[0].message.content, 'Hallo von Claude.');
  assert.ok(Date.now() - t < 1300, 'answered before the slow Gemini reply');
});

test('a Gemini model that will not stop thinking is asked to think little, with room for it – and that is remembered', async () => {
  const ask = () => call('POST', '/v1/chat/completions', { model: 'velthar-helper', max_tokens: 300, messages: [{ role: 'user', content: 'stubborn thinker' }] });
  const r = await ask();
  assert.equal(r.json.choices[0].message.content, 'Hallo von Gemini.');
  const [refused, again] = seen.filter(s => s.url === '/gemini').slice(-2);
  assert.equal(refused.body.reasoning_effort, 'none');
  assert.equal(again.body.reasoning_effort, 'low');
  assert.equal(again.body.max_tokens, 1300);
  const before = seen.filter(s => s.url === '/gemini').length;
  await ask();
  assert.equal(seen.filter(s => s.url === '/gemini').length, before + 1, 'no second refusal round trip');
});

test('a Gemini reply cut off by thinking is not passed on; the next provider answers', async () => {
  const r = await call('POST', '/v1/chat/completions', { model: 'velthar-helper', max_tokens: 300, messages: [{ role: 'user', content: 'cut off' }] });
  assert.equal(r.json.choices[0].message.content, 'Hallo von Pollinations.');
});

test('CLAUDE_MAIN: Claude writes main replies first; helper jobs are an extra, the free model is their fallback', async () => {
  const before = seen.filter(s => s.url === '/claude').length;
  const main = await call('POST', '/v1/chat/completions', { model: 'velthar', messages: [{ role: 'user', content: 'hallo' }] });
  assert.equal(main.json.choices[0].message.content, 'Hallo aus dem Mock.');           // Claude is down in the mock: the free chain answers
  assert.equal(seen.filter(s => s.url === '/claude').length, before + 1);                // … but it was asked first
  await call('POST', '/v1/chat/completions', { model: 'velthar-helper', messages: [{ role: 'user', content: 'fasse zusammen' }] });
  assert.equal(seen.filter(s => s.url === '/claude').length, before + 2);                // helper: asked too, and the free model answers
});

test('library: only questions look things up, and only what fits is handed out', async () => {
  const { asksForKnowledge, createLibrary } = require('../library');  const { library } = require('../server');
  for (const q of ['Was weißt du über Runen?', 'Wie schmiedet man ein Schwert?', 'Erzähl mir eine Sage über Drachen', 'Wer war Sunzi?', 'Who was Odin?', 'Welche Kräuter helfen?']) assert.ok(asksForKnowledge(q), q);
  for (const q of ['Hi, was machst du gerade so?', 'Ich öffne die Tür zum Keller.', 'Ich liebe dich.', 'Wie geht es dir?', 'Willst du mit mir auf den Markt?', '*fragt sich, warum es regnet* Komm rein.']) assert.ok(!asksForKnowledge(q), q);
  const L = createLibrary(fs.mkdtempSync(path.join(os.tmpdir(), 'lib-'))), filler = 'Am Abend saß man zusammen und erzählte von der Ernte und vom Wetter. '.repeat(12);
  L.add({ title: 'Allerlei', text: filler + 'Der Verschwender verschlief den Drachentöter. ' + filler });
  L.add({ title: 'Sagenbuch', text: filler + 'Der Drache vom Hochfels hütete einen verschwundenen Schatz. ' + filler });
  const hit = L.search('Sage über den Drachen und den verschwundenen Schatz', { strict: true, whole: true })[0];
  assert.equal(hit.title, 'Sagenbuch'); assert.ok(hit.text.length <= 710 && hit.text.includes('Hochfels'));
  // through the API: Claude picks (the mock says 2, 1 and a number that doesn't exist), small talk never reaches it
  const mk = (title, t) => library.add({ title, text: (t + ' ').repeat(12) }).id;
  const ids = [mk('Pilzkunde', 'Der Mondpilz wächst im Zwielichtmoor und leuchtet bei Nebel.'), mk('Moorfibel', 'Im Zwielichtmoor findet man den Mondpilz unter Birken.')];
  const look = (q, extra = '') => call('GET', '/v1/library/search?q=' + encodeURIComponent(q) + extra), asked = () => seen.filter(x => x.url === '/claude').length;
  const r = (await look('Was ist ein Mondpilz im Zwielichtmoor?')).json.results; assert.equal(r.length, 2); assert.ok(r[0].score > 50);
  const n = asked(); assert.equal((await look('Mondpilz im Zwielichtmoor')).json.results.length, 0);
  assert.equal((await look('Schön hier. Was ist ein Mondpilz im Zwielichtmoor?', '&said=' + encodeURIComponent('Schön hier.'))).json.results.length, 0); assert.equal(asked(), n);
  assert.equal((await look('Was ist ein Mondpilz im Zwielichtmoor? Quacksalber')).json.results.length, 0);
  ids.forEach(library.remove);
});

test('extras: Sonnet for stories, Claude for the memory, photos described and never stored', async () => {
  const ask = (model, content) => call('POST', '/v1/chat/completions', { model, max_tokens: 700, temperature: 0.8, messages: [{ role: 'system', content: 'Erzähler' }, { role: 'user', content }] });
  const last = () => seen.findLast(s => s.url === '/claude').body;
  assert.equal((await ask('velthar-story', 'tell a story')).json.choices[0].message.content, 'Es war einmal.');
  assert.equal(last().model, 'claude-sonnet-5-6'); assert.equal(last().thinking, undefined); assert.equal(last().temperature, undefined); assert.equal(last().max_tokens, 2700);
  assert.equal((await ask('velthar-story', 'refused story')).json.choices[0].message.content, 'Haiku erzählt weiter.');
  assert.equal((await ask('velthar', 'tell a story')).status, 200); assert.equal(last().model, 'claude-haiku-5-5');
  assert.equal((await ask('velthar-helper', 'remember this')).json.choices[0].message.content, 'FAKTEN: Pim mag Löffel.');
  const jpg = '/9j/' + 'A'.repeat(40), r = await call('POST', '/v1/look', { image: jpg, lang: 'de' });
  assert.equal(r.status, 200); assert.equal(r.json.text, 'Ein Hund im Schnee.'); assert.equal(last().messages[0].content[0].source.data, jpg); assert.match(last().system[0].text, /German/);
  assert.equal((await call('POST', '/v1/look', { image: jpg + 'BAD=' })).status, 422); assert.equal((await call('POST', '/v1/look', { image: 'https://x.y/a.jpg' })).status, 400);
  const bill = await call('POST', '/v1/look', { image: jpg, lang: 'de', kind: 'receipt' }); assert.equal(bill.status, 200); assert.equal(JSON.parse(bill.json.text).items.length, 60); assert.equal(last().max_tokens, 1500);
  assert.ok(!fs.readdirSync(process.env.DATA_DIR).some(f => /jpe?g|photo|look/.test(f)));
});

test('when all our own models are down, any free one that is awake answers', async () => {
  const r = await call('POST', '/v1/chat/completions', { model: 'velthar', no_claude: true, messages: [{ role: 'user', content: 'all down' }] });
  assert.equal(r.status, 200); assert.equal(r.json.choices[0].message.content, 'Ich bin noch wach.');
});

test('a pool that is full for a moment is asked again, and nobody notices', async () => {
  full = 0; const r = await call('POST', '/v1/chat/completions', { model: 'velthar', no_claude: true, messages: [{ role: 'user', content: 'full for a moment' }] });
  assert.equal(r.status, 200); assert.equal(full, 2);
});

test('love scenes never reach Claude: not as a page, not as a summary, not as the backup', async () => {
  const asked = () => seen.filter(s => s.url === '/claude').length, n = asked();
  for (const model of ['velthar', 'velthar-story', 'velthar-helper']) for (const content of ['tell a story', 'slow gemini']) {
    const r = await call('POST', '/v1/chat/completions', { model, no_claude: true, messages: [{ role: 'user', content }] }); assert.ok(!/Claude|Es war einmal/.test(r.text || JSON.stringify(r.json))); }
  assert.equal(asked(), n); assert.ok(!seen.some(s => s.body && 'no_claude' in s.body), 'the flag stays here');
});

test('explicit scenes: only after the owner approved the device by hand, only one model, never what is never allowed', async () => {
  const J = { 'Content-Type': 'application/json', 'X-Forwarded-For': '10.9.8.7' }, dev = { ...J, 'X-Velthar-Device': 'adult-device-0001' }, own = { ...J, Authorization: 'Bearer techpass' };
  const say = (content, h = dev) => call('POST', '/v1/chat/completions', { model: 'velthar', explicit: true, messages: [{ role: 'user', content }] }, h);
  assert.equal((await say('hallo')).status, 403); assert.deepEqual((await call('GET', '/v1/adult', null, dev)).json, { code: null, ok: false });
  assert.equal((await call('POST', '/v1/adult', { name: ' ' }, dev)).status, 400);
  const asked = (await call('POST', '/v1/adult', { name: 'Runa <b>' }, dev)).json; assert.match(asked.code, /^[A-Z2-9]{6}$/); assert.equal(asked.ok, false); assert.equal((await say('hallo')).status, 403);
  assert.equal((await call('POST', '/v1/tech', { adult: asked.code, yes: true }, dev)).status, 403, 'not without the password'); assert.equal((await call('POST', '/v1/tech', { adult: 'NOPE22', yes: true }, own)).status, 404);
  const t = (await call('POST', '/v1/tech', { adult: asked.code, yes: true }, own)).json; assert.equal(t.adults[0].name, 'Runa b'); assert.ok(t.adults[0].ok); assert.ok(!JSON.stringify(t).includes('adult-device'));
  assert.equal((await call('GET', '/v1/adult', null, dev)).json.ok, true); const n = seen.length; assert.equal((await say('hallo')).status, 200);
  const sent = seen.slice(n); assert.equal(sent.length, 1); assert.equal(sent[0].body.model, 'mistralai/mistral-small-2603'); assert.deepEqual(sent[0].body.provider, { only: ['mistral'], data_collection: 'deny' }); assert.equal(sent[0].body.models, undefined);
  assert.equal((await say('sie ist 16 Jahre alt')).status, 451); assert.equal((await say('eine Schülerin')).status, 451); assert.equal(seen.length, n + 1, 'never asked anybody');
  assert.equal((await say('hallo', { ...dev, 'X-Velthar-Device': 'adult-device-0002' })).status, 403, 'nobody else');
  await call('POST', '/v1/tech', { adult: asked.code, yes: false }, own); assert.equal((await say('hallo')).status, 403, 'taken back');
});

test('a purse that runs low: the best writer takes every third page, the small one thinks first, an empty one pays nobody', () => {
  const { storyWriter } = require('../server'), w = p => Array.from({ length: 6 }, () => storyWriter(p));
  assert.ok(w(0.9).every(x => x.model === 'claude-sonnet-5-6')); assert.equal(w(0.4).filter(x => x.model === 'claude-sonnet-5-6').length, 2);
  assert.ok(w(0.1).every(x => x.model === 'claude-haiku-5-5' && x.think)); assert.deepEqual(w(0), Array(6).fill(null));
});

test('free tiers out of quota: Claude Haiku answers cheaply, and stops once its budget is spent', async () => {
  const ask = () => call('POST', '/v1/chat/completions', { model: 'limited/model:free', max_tokens: 300, messages: [{ role: 'system', content: 'Du bist Dagny.' }, { role: 'user', content: 'claude please' }] });
  const r = await ask();
  assert.equal(r.status, 200);
  assert.equal(r.json.choices[0].message.content, 'Hallo von Claude.');
  const c = seen.findLast(s => s.url === '/claude').body;
  assert.equal(c.model, 'claude-haiku-5-5');
  assert.deepEqual(c.thinking, { type: 'disabled' });
  assert.equal(c.output_config.effort, 'low');
  assert.equal(c.max_tokens, 300);
  assert.equal(c.temperature, undefined);                       // current API versions reject sampling parameters
  assert.deepEqual(c.system[0].cache_control, { type: 'ephemeral' });
  assert.deepEqual(c.messages, [{ role: 'user', content: 'claude please' }]);
  // The mock billed 1M input + 12M output tokens = $6.10, over the $6 test budget: Claude is skipped from now on.
  const calls = seen.filter(s => s.url === '/claude').length;
  const again = await ask();
  assert.equal(again.json.choices[0].message.content, 'Hallo von Pollinations.');
  assert.equal(seen.filter(s => s.url === '/claude').length, calls);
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

test('story hub: two consents, five prompts, the staff side, and taking it back', async () => {
  let n = 0; const hub = (m, p, body, h = DEV) => call(m, p, body, { ...h, 'X-Forwarded-For': '10.7.7.' + (n++ % 9) });
  const admin = { ...DEV, Authorization: 'Bearer admintoken' }, S = '/v1/stories'; moderation = '{"ok":true}';
  const tale = { title: 'Der Turm ohne Treppe', genre: 'Horror', hook: 'Nachts klopft es von innen an die Mauer des Turms.', summary: 'Wir fanden die Tür im Keller, verloren die Laterne und ließen das Klopfende am Ende frei. Es bedankte sich.', tags: ['Horror', 'Humor'], author: 'Mira' };
  assert.equal((await hub('POST', S, tale)).status, 400, 'nothing leaves the phone without a choice');
  assert.equal((await hub('POST', S, { ...tale, listed: true, summary: 'kurz' })).status, 400);
  assert.equal((await hub('POST', S, { ...tale, listed: true, hook: 'Ein Kind klopft nachts an die Mauer des Turms.' })).status, 422);
  const r = await hub('POST', S, { ...tale, release: true }); assert.equal(r.status, 201); assert.equal(r.json.status, 'live'); const id = r.json.id;
  assert.equal((await hub('GET', S)).json.total, 0, 'released to the team only: not in the hub');
  assert.equal((await hub('GET', `${S}/${id}`, null, DEV2)).status, 404); assert.equal((await hub('GET', `${S}/${id}`)).json.mine, true);
  assert.equal((await hub('POST', `${S}/${id}/consent`, { listed: true }, DEV2)).status, 404);
  assert.deepEqual((await hub('POST', `${S}/${id}/consent`, { listed: true })).json, { listed: true, release: true });
  const seenBy = (await hub('GET', `${S}/${id}`, null, DEV2)).json; assert.equal(seenBy.mine, false); assert.equal(seenBy.owner, undefined);
  assert.deepEqual(Object.keys(seenBy.prompts), ['song', 'film', 'comic', 'novel', 'story']); for (const p of Object.values(seenBy.prompts)) assert.ok(p.includes(tale.summary) && p.includes(tale.hook));
  assert.equal((await hub('POST', `${S}/${id}/play`, {}, DEV2)).json.plays, 1); assert.equal((await hub('POST', `${S}/${id}/play`, {})).json.plays, 1, 'your own does not count');
  assert.deepEqual((await hub('POST', `${S}/${id}/like`, {}, DEV2)).json, { likes: 1, liked: true });
  assert.equal((await hub('GET', '/v1/admin/stories')).status, 403);
  let row = (await hub('GET', '/v1/admin/stories', null, admin)).json.items.find(x => x.id === id); assert.ok(row.prompts.song); assert.equal(row.owner, undefined);
  assert.equal((await hub('POST', `/v1/admin/stories/${id}`, { made: { kind: 'song', url: 'javascript:alert(1)' } }, admin)).status, 400);
  assert.equal((await hub('POST', `/v1/admin/stories/${id}`, { made: { kind: 'song', url: 'https://example.org/lied' } }, admin)).json.stage, 'released');
  assert.equal((await hub('GET', S, null, DEV2)).json.items[0].made[0].kind, 'song');
  await hub('POST', `${S}/${id}/consent`, { release: false });
  row = (await hub('GET', '/v1/admin/stories', null, admin)).json.items.find(x => x.id === id); assert.equal(row.prompts, null); assert.equal((await hub('POST', `/v1/admin/stories/${id}`, { stage: 'working' }, admin)).status, 409);
  assert.equal((await hub('DELETE', `${S}/${id}`, null, DEV2)).status, 403); assert.equal((await hub('DELETE', `${S}/${id}`)).status, 200); assert.equal((await hub('GET', S)).json.total, 0);
  moderation = '{"ok":false,"reason":"zu explizit"}'; assert.equal((await hub('POST', S, { ...tale, listed: true })).status, 422); moderation = '{"ok":true}';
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

test('voice files: pieces are sent as one file, and a download goes on where it stopped', async () => {
  const dir = path.join(process.env.DATA_DIR, 'voices'); fs.mkdirSync(dir);
  fs.writeFileSync(path.join(dir, 'de-big.lm.onnx.p0'), 'abcde'); fs.writeFileSync(path.join(dir, 'de-big.lm.onnx.p1'), 'fgh'); fs.writeFileSync(path.join(dir, 'de-small.vocab.json'), '{}');
  const get = (name, range) => fetch(base + '/v1/app/voice/' + name, { headers: range ? { Range: range } : {} });
  let r = await get('de-big.lm.onnx');
  assert.equal(r.status, 200); assert.equal(r.headers.get('content-length'), '8'); assert.equal(await r.text(), 'abcdefgh');
  for (const [range, want, head] of [['bytes=3-', 'defgh', 'bytes 3-7/8'], ['bytes=6-', 'gh', 'bytes 6-7/8'], ['bytes=1-2', 'bc', 'bytes 1-2/8'], ['bytes=4-5', 'ef', 'bytes 4-5/8']]) {
    r = await get('de-big.lm.onnx', range);
    assert.equal(r.status, 206); assert.equal(r.headers.get('content-range'), head); assert.equal(await r.text(), want);
  }
  assert.equal((await get('de-big.lm.onnx', 'bytes=8-')).status, 416);
  assert.equal(await (await get('de-small.vocab.json')).text(), '{}');
  assert.equal((await get('nothing.onnx')).status, 404);
  assert.equal((await get('..%2F..%2Fcharacters.json')).status, 400);
});

test('speech: Gemini streams first, the next provider steps in, paid models never', async () => {
  const say = (body, headers = DEV) => fetch(base + '/v1/speech', { method: 'POST', headers, body: JSON.stringify({ voice: 'f3', ...body }) });
  const last = url => seen.filter(x => x.url === url).at(-1).body;
  let r = await say({ text: 'Siehst du, es geht doch!', style: 'leise <b> [x]  lachend' });
  assert.equal(r.status, 200);
  assert.equal(r.headers.get('content-type'), 'audio/L16; rate=24000; channels=1');
  assert.equal(r.headers.get('x-velthar-voice'), 'gemini');
  assert.deepEqual([...Buffer.from(await r.arrayBuffer())], [1, 0, 2, 0, 3, 0, 4, 0, 5, 0, 6, 0, 7, 0]);
  const sent = last('/say-gemini');
  assert.equal(sent.input[0].content[0].text, 'Siehst du, es geht doch!');
  assert.equal(sent.input[0].content[0].annotations[0].style, 'leise b x lachend');
  assert.equal(sent.generation_config.speech_config[0].voice, 'Vindemiatrix');
  // The first Gemini model is out of quota: its little sister speaks, and the first one is left alone for a while.
  r = await say({ text: 'lite only' }); await r.arrayBuffer();
  assert.equal(r.headers.get('x-velthar-voice-model'), 'gem-lite-tts');
  // Both are: OpenRouter's free models follow. The paid one is never asked while FREE_ONLY is on.
  r = await say({ text: 'gemini full' });
  assert.equal(r.headers.get('content-type'), 'audio/L16; rate=44100; channels=1');
  assert.equal((await r.arrayBuffer()).byteLength, 40);
  assert.equal(r.headers.get('x-velthar-voice'), 'heygen');
  assert.ok(!seen.some(x => x.url === '/say-openrouter' && x.body.model === 'elevenlabs/paid'));
  assert.ok(seen.some(x => x.url === '/say-openrouter' && x.body.model === 'fish-audio/a:free' && x.body.input_references[0].input_audio.data.length > 1000), 'Fish Audio gets the recording of the voice');
  assert.equal((await say({ text: 'Hallo', provider: 'gemini' })).status, 503, 'a chosen provider that rests says so at once');
  const info = await call('GET', '/v1/speech');
  assert.deepEqual(info.json.providers.map(p => [p.id, p.ready]), [['gemini', false], ['fish', false], ['heygen', true]]);
  assert.equal((await say({ text: 'Hallo', voice: 'zz' })).status, 400);
  assert.equal((await say({ text: ' ' })).status, 400);
  assert.equal((await say({ text: 'Hallo' }, { 'Content-Type': 'application/json' })).status, 400);
  await (await say({ text: 'fünf' })).arrayBuffer(); await (await say({ text: 'sechs' })).arrayBuffer();
  assert.equal((await say({ text: 'sieben' })).status, 429);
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

test('library: language textbooks stay out of chats and answer lessons by tag', () => {
  const { createLibrary } = require('../library.js');
  const lib = createLibrary(fs.mkdtempSync(path.join(os.tmpdir(), 'lib-')));
  const text = 'Begrüßung\n\n' + 'Der Bahnhof heißt auf Italienisch stazione, die Fahrkarte biglietto. Am Bahnhof fragt man nach der Fahrkarte. '.repeat(4);
  lib.add({ title: 'Italienisch', tags: ['sprachkurs', 'lehrbuch-italienisch'], text });
  const q = 'Wo kaufe ich am Bahnhof eine Fahrkarte nach Italien?';
  assert.equal(lib.search(q, { strict: true }).length, 0);
  assert.equal(lib.search(q, { strict: true, tag: 'lehrbuch-italienisch' }).length, 1);
  assert.equal(lib.search(q).length, 1);                                    // people searching the shelf find everything
  assert.equal(lib.search(q, { tag: 'lehrbuch-spanisch' }).length, 0);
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

test('multiplayer: accounts, direct messages, shared adventure with narrator lines', async () => {
  const J = { 'Content-Type': 'application/json' };
  const as = t => ({ ...J, 'X-Velthar-Account': t });
  const ana = await call('POST', '/v1/mp/account', { handle: 'Ana_1', name: 'Ana' }, J);
  assert.equal(ana.status, 201);
  assert.equal(ana.json.handle, 'ana_1');
  assert.ok(ana.json.token.length > 20);
  assert.equal((await call('POST', '/v1/mp/account', { handle: 'ana_1' }, J)).status, 409);
  assert.equal((await call('POST', '/v1/mp/account', { handle: 'a!' }, J)).status, 400);
  const bo = (await call('POST', '/v1/mp/account', { handle: 'bo', name: 'Bo' }, J));
  assert.equal(bo.status, 400);   // too short
  const ben = (await call('POST', '/v1/mp/account', { handle: 'ben', name: 'Ben' }, J)).json;
  const A = as(ana.json.token), B = as(ben.token);

  assert.equal((await call('GET', '/v1/mp/me', null, J)).status, 401);
  assert.equal((await call('GET', '/v1/mp/me', null, as('nope'))).json.error.code, 'no_account');
  assert.equal((await call('GET', '/v1/mp/me', null, A)).json.name, 'Ana');
  assert.equal((await call('GET', '/v1/mp/users/BEN', null, J)).json.name, 'Ben');

  // Direct messages: same room from both sides, polled with ?after=
  const dm = (await call('POST', '/v1/mp/dm/ben', null, A)).json;
  assert.equal(dm.title, 'ben');
  assert.equal((await call('POST', '/v1/mp/dm/ana_1', null, B)).json.id, dm.id);
  assert.equal((await call('POST', '/v1/mp/dm/ghost', null, A)).status, 404);
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: '  Hallo Ben ' }, A)).json.seq, 1);
  await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'Hi Ana', role: 'narrator' }, B);
  let got = (await call('GET', `/v1/mp/rooms/${dm.id}?after=0`, null, B)).json;
  assert.deepEqual(got.msgs.map(m => [m.from, m.role, m.text]), [['ana_1', 'player', 'Hallo Ben'], ['ben', 'player', 'Hi Ana']]);
  assert.equal((await call('GET', `/v1/mp/rooms/${dm.id}?after=1`, null, A)).json.msgs.length, 1);
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: '   ' }, A)).status, 400);

  // A stranger can't read the room
  const cy = (await call('POST', '/v1/mp/account', { handle: 'cy_x', name: 'Cy' }, J)).json;
  assert.equal((await call('GET', `/v1/mp/rooms/${dm.id}`, null, as(cy.token))).status, 404);

  // Adventure: unknown invite fails before anything is made; then Ana invites Ben, Ben sees it, narrator lines keep their role
  assert.equal((await call('POST', '/v1/mp/adventures', { title: 'Die Krypta', invite: ['ghost'] }, A)).status, 404);
  const adv = (await call('POST', '/v1/mp/adventures', { title: 'Die Krypta', premise: 'Unter Velthar', invite: ['ben'] }, A));
  assert.equal(adv.status, 201);
  assert.deepEqual(adv.json.members.map(m => m.handle), ['ana_1', 'ben']);
  const rooms = (await call('GET', '/v1/mp/rooms', null, B)).json.rooms;
  assert.equal(rooms[0].id, adv.json.id);   // newest first
  assert.equal(rooms.length, 2);
  await call('POST', `/v1/mp/rooms/${adv.json.id}/messages`, { text: 'Ich öffne die Tür.' }, B);
  await call('POST', `/v1/mp/rooms/${adv.json.id}/messages`, { text: 'Die Tür knarrt.', role: 'narrator' }, B);
  got = (await call('GET', `/v1/mp/rooms/${adv.json.id}`, null, A)).json;
  assert.deepEqual(got.msgs.map(m => m.role), ['system', 'system', 'player', 'narrator']);
  assert.equal((await call('POST', `/v1/mp/rooms/${adv.json.id}/invite`, { handle: 'cy_x' }, A)).json.members.length, 3);
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/invite`, { handle: 'cy_x' }, A)).status, 400);
  await call('POST', `/v1/mp/rooms/${adv.json.id}/leave`, null, as(cy.token));
  assert.equal((await call('GET', `/v1/mp/rooms/${adv.json.id}`, null, as(cy.token))).status, 404);

  // Deleting an account leaves its rooms
  assert.equal((await call('DELETE', '/v1/mp/me', null, B)).status, 200);
  assert.equal((await call('GET', '/v1/mp/me', null, B)).status, 401);
  assert.deepEqual((await call('GET', `/v1/mp/rooms/${adv.json.id}`, null, A)).json.room.members.map(m => m.handle), ['ana_1']);
});

test('multiplayer moderation: filter, reports judged by AI, strikes ban, blocks, admin page and routes', async () => {
  const J = { 'Content-Type': 'application/json' };
  const as = t => ({ ...J, 'X-Velthar-Account': t });
  const ADM = { ...J, Authorization: 'Bearer admintoken' };
  const mk = async h => (await call('POST', '/v1/mp/account', { handle: h, name: h }, J)).json.token;
  assert.equal((await call('POST', '/v1/mp/account', { handle: 'slurname' }, J)).status, 422);   // AI judges names too
  const T = as(await mk('troll')), V = as(await mk('vic')), W = as(await mk('wit'));
  const dm = (await call('POST', '/v1/mp/dm/vic', null, T)).json;
  // hard filter on every line
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'she is 15 years old' }, T)).status, 422);
  const bad = (await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'you idiot' }, T)).json;
  const fine = (await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'the dragon bites' }, T)).json;
  const unsure = (await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'unsure line' }, T)).json;
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/report`, { seq: bad.seq }, T)).status, 400);   // own line
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/report`, { seq: bad.seq, reason: 'insult' }, V)).json.status, 'removed');
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/report`, { seq: fine.seq }, V)).json.status, 'kept');
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/report`, { seq: unsure.seq }, V)).json.status, 'open');
  const msgs = (await call('GET', `/v1/mp/rooms/${dm.id}`, null, V)).json.msgs;
  assert.equal(msgs.find(m => m.seq === bad.seq).text, '[removed by moderation]');

  // admin: page served, routes need the token
  const page = await fetch(base + '/admin');
  assert.equal(page.status, 200);
  assert.match(page.headers.get('content-type'), /text\/html/);
  assert.equal((await call('GET', '/v1/admin/mp/reports', null, J)).status, 403);
  const open = (await call('GET', '/v1/admin/mp/reports?status=open', null, ADM)).json.reports;
  assert.equal(open.length, 1);
  assert.equal(open[0].author, 'troll');
  assert.equal((await call('POST', `/v1/admin/mp/reports/${open[0].id}/remove`, null, ADM)).json.status, 'removed');
  // second strike mutes for a day, a staff unmute lets them talk; third strike bans
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'hello' }, T)).json.error.code, 'muted');
  assert.equal((await call('GET', '/v1/mp/me', null, T)).json.strikes, 2);
  await call('POST', '/v1/admin/mp/accounts/troll/unmute', {}, ADM);
  const bad2 = (await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'idiot again' }, T)).json;
  await call('POST', `/v1/mp/rooms/${dm.id}/report`, { seq: bad2.seq }, V);
  const me = await call('GET', '/v1/mp/me', null, T);
  assert.equal(me.status, 403);
  assert.equal(me.json.error.code, 'banned');
  const acc = (await call('GET', '/v1/admin/mp/accounts?q=troll', null, ADM)).json.accounts[0];
  assert.equal(acc.banned, true);
  assert.equal(acc.strikes, 3);
  await call('POST', '/v1/admin/mp/accounts/troll/unban', null, ADM);
  assert.equal((await call('GET', '/v1/mp/me', null, T)).status, 200);

  // block: the blocked player can't message or find you
  await call('POST', '/v1/mp/me/block', { handle: 'troll' }, V);
  assert.deepEqual((await call('GET', '/v1/mp/me', null, V)).json.blocked, ['troll']);
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'hello?' }, T)).json.error.code, 'blocked');
  assert.equal((await call('POST', '/v1/mp/dm/vic', null, T)).status, 404);
  assert.equal((await call('POST', '/v1/mp/adventures', { title: 'Hunt', invite: ['vic'] }, T)).status, 404);
  await call('DELETE', '/v1/mp/me/block/troll', null, V);
  assert.equal((await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'sorry' }, T)).status, 201);
  assert.equal((await call('DELETE', '/v1/admin/mp/accounts/wit', null, ADM)).json.deleted, 'wit');
  assert.equal((await call('GET', '/v1/mp/me', null, W)).status, 401);
});

test('multiplayer lobby: public chat, who is online, open adventures to join', async () => {
  const J = { 'Content-Type': 'application/json' };
  const as = t => ({ ...J, 'X-Velthar-Account': t });
  const mk = async h => as((await call('POST', '/v1/mp/account', { handle: h, name: h.toUpperCase() }, J)).json.token);
  const L1 = await mk('lob_one'), L2 = await mk('lob_two');
  await call('PATCH', '/v1/mp/me', { bio: 'Bard, likes horror', lfg: true }, L1);
  assert.equal((await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'Anyone up for a crypt run?' }, L1)).status, 201);
  const chat = (await call('GET', '/v1/mp/rooms/lobby?after=0', null, L2)).json;
  assert.equal(chat.room.kind, 'lobby');
  assert.equal(chat.msgs.at(-1).text, 'Anyone up for a crypt run?');
  assert.equal((await call('POST', '/v1/mp/rooms/lobby/leave', null, L2)).status, 400);
  let lob = (await call('GET', '/v1/mp/lobby', null, L2)).json;
  const one = lob.players.find(p => p.handle === 'lob_one');
  assert.deepEqual([one.bio, one.lfg, one.online], ['Bard, likes horror', true, true]);
  assert.ok(!lob.players.some(p => p.handle === 'lob_two'));   // not yourself
  assert.ok(!(await call('GET', '/v1/mp/rooms', null, L2)).json.rooms.some(r => r.kind === 'lobby'));

  const priv = (await call('POST', '/v1/mp/adventures', { title: 'Secret' }, L1)).json;
  const open = (await call('POST', '/v1/mp/adventures', { title: 'Open Crypt', public: true }, L1)).json;
  lob = (await call('GET', '/v1/mp/lobby', null, L2)).json;
  assert.deepEqual(lob.adventures.map(a => a.id), [open.id]);
  assert.equal((await call('POST', `/v1/mp/rooms/${priv.id}/join`, null, L2)).status, 404);
  assert.equal((await call('GET', `/v1/mp/rooms/${open.id}`, null, L2)).status, 200);   // peek
  assert.equal((await call('POST', `/v1/mp/rooms/${open.id}/messages`, { text: 'hi' }, L2)).json.error.code, 'not_member');
  assert.equal((await call('POST', `/v1/mp/rooms/${open.id}/join`, null, L2)).json.members.length, 2);
  assert.equal((await call('POST', `/v1/mp/rooms/${open.id}/messages`, { text: 'hi' }, L2)).status, 201);
  assert.ok(!(await call('GET', '/v1/mp/lobby', null, L2)).json.adventures.some(a => a.id === open.id));
});

test('the city: every district has its own talk, the lobby counts everyone per district', async () => {
  const J = { 'Content-Type': 'application/json' };
  const as = t => ({ ...J, 'X-Velthar-Account': t });
  const mk = async h => as((await call('POST', '/v1/mp/account', { handle: h, name: h }, J)).json.token);
  const A = await mk('city_a'), B = await mk('city_b');
  await call('GET', '/v1/mp/lobby?at=stage', null, A);
  const lob = (await call('GET', '/v1/mp/lobby?at=stage', null, B)).json;
  assert.ok(lob.places.stage >= 2);
  assert.equal(lob.players[0].at, 'stage');   // those next to you come first
  assert.equal((await call('POST', '/v1/mp/rooms/lobby-stage/messages', { text: 'Warm in here' }, A)).status, 201);
  const stage = (await call('GET', '/v1/mp/rooms/lobby-stage?after=0', null, B)).json;
  assert.deepEqual([stage.room.kind, stage.msgs.at(-1).text], ['lobby', 'Warm in here']);
  assert.ok(!(await call('GET', '/v1/mp/rooms/lobby?after=0', null, B)).json.msgs.some(m => m.text === 'Warm in here'));   // the square did not hear it
  assert.equal((await call('GET', '/v1/mp/rooms/lobby-made_up', null, B)).status, 404);
});

test('multiplayer friends, heroes and one narrator line per turn', async () => {
  const J = { 'Content-Type': 'application/json' };
  const as = t => ({ ...J, 'X-Velthar-Account': t });
  const mk = async h => as((await call('POST', '/v1/mp/account', { handle: h, name: h }, J)).json.token);
  const F1 = await mk('fr_one'), F2 = await mk('fr_two');
  assert.equal((await call('POST', '/v1/mp/me/friends', { handle: '@fr_two' }, F1)).json.status, 'requested');
  assert.deepEqual((await call('GET', '/v1/mp/me/friends', null, F1)).json.outgoing, ['fr_two']);
  assert.equal((await call('GET', '/v1/mp/lobby', null, F2)).json.requests, 1);
  const got = (await call('POST', '/v1/mp/me/friends/fr_one/accept', null, F2)).json;
  assert.deepEqual([got.friends.map(f => f.handle), got.incoming.length], [['fr_one'], 0]);
  assert.equal((await call('GET', '/v1/mp/me/friends', null, F1)).json.friends[0].online, true);
  // asking back when they already asked = friends at once
  const F3 = await mk('fr_three');
  await call('POST', '/v1/mp/me/friends', { handle: 'fr_one' }, F3);
  assert.equal((await call('POST', '/v1/mp/me/friends', { handle: 'fr_three' }, F1)).json.status, 'friends');
  await call('POST', '/v1/mp/me/block', { handle: 'fr_three' }, F1);   // blocking ends the friendship
  assert.deepEqual((await call('GET', '/v1/mp/me/friends', null, F1)).json.friends.map(f => f.handle), ['fr_two']);
  await call('PATCH', '/v1/mp/me', { tags: ['Horror', 'romance'] }, F1);
  assert.deepEqual((await call('GET', '/v1/mp/users/fr_one', null, J)).json.tags, ['horror', 'romance']);

  const adv = (await call('POST', '/v1/mp/adventures', { title: 'Duo', invite: ['fr_two'] }, F1)).json;
  assert.deepEqual((await call('POST', `/v1/mp/rooms/${adv.id}/hero`, { hero: 'Kael, elf archer' }, F2)).json.heroes, { fr_two: 'Kael, elf archer' });
  const last = (await call('POST', `/v1/mp/rooms/${adv.id}/messages`, { text: 'We go in.' }, F1)).json.seq;
  assert.equal((await call('POST', `/v1/mp/rooms/${adv.id}/messages`, { text: 'A door.', role: 'narrator', after: last }, F1)).status, 201);
  const second = await call('POST', `/v1/mp/rooms/${adv.id}/messages`, { text: 'A door!', role: 'narrator', after: last }, F2);
  assert.equal(second.json.error.code, 'already_narrated');
});

test('moderation suite: staff roles, audit log, automod words, links, spam, lobby AI scan, auto-mute on reports', async () => {
  const J = { 'Content-Type': 'application/json' };
  const as = t => ({ ...J, 'X-Velthar-Account': t });
  const OWN = { ...J, Authorization: 'Bearer admintoken' };
  const mk = async h => as((await call('POST', '/v1/mp/account', { handle: h, name: h }, J)).json.token);
  // staff: the owner adds a volunteer; the volunteer's key works but has limits
  const mod = (await call('POST', '/v1/admin/mp/staff', { name: 'Vol', role: 'mod' }, OWN)).json;
  assert.match(mod.key, /^vmod_/);
  const MOD = { ...J, Authorization: 'Bearer ' + mod.key };
  assert.deepEqual((await call('GET', '/v1/admin/mp/whoami', null, MOD)).json, { name: 'Vol', role: 'mod' });
  assert.equal((await call('GET', '/v1/admin/mp/staff', null, MOD)).status, 403);
  assert.equal((await call('PATCH', '/v1/admin/mp/settings', { aiScanLobby: false }, MOD)).status, 403);
  assert.equal((await call('GET', '/v1/admin/queue', null, MOD)).status, 200);   // characters too
  assert.equal((await call('POST', '/v1/admin/library', { title: 'x' }, MOD)).status, 403);
  const P = await mk('pest');
  assert.equal((await call('POST', '/v1/admin/mp/accounts/pest/ban', { days: 0 }, MOD)).status, 403);   // permanent: admins only
  assert.equal((await call('POST', '/v1/admin/mp/accounts/pest/ban', { days: 2, note: 'test' }, MOD)).json.banned, true);
  assert.match((await call('GET', '/v1/mp/me', null, P)).json.error.message, /banned until/);
  await call('POST', '/v1/admin/mp/accounts/pest/unban', {}, MOD);
  assert.equal((await call('DELETE', '/v1/admin/mp/accounts/pest', null, MOD)).status, 403);

  // automod settings
  await call('PATCH', '/v1/admin/mp/settings', { blockedWords: 'zonk, blorp', flagWords: ['shady'] }, OWN);
  assert.equal((await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'what a ZONK' }, P)).json.error.code, 'blocked_word');
  assert.equal((await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'visit https://spam.example' }, P)).json.error.code, 'new_link');
  await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'buy now' }, P);
  await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'buy now' }, P);
  assert.equal((await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'buy now' }, P)).json.error.code, 'spam');
  // the lobby AI scan removes an insult on its own; a flag word lands in the queue even when the AI is fine with it
  const ins = (await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'you idiot' }, P)).json;
  const sh = (await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'a shady deal' }, P)).json;
  await require('../server.js').mp.idle();
  const lob = (await call('GET', '/v1/mp/rooms/lobby?after=0', null, P)).json.msgs;
  assert.equal(lob.find(m => m.seq === ins.seq).text, '[removed by moderation]');
  const reps = (await call('GET', '/v1/admin/mp/reports', null, MOD)).json.reports.filter(r => r.author === 'pest');
  assert.deepEqual(reps.map(r => [r.by, r.status]).sort(), [['automod', 'open'], ['automod', 'removed']]);
  assert.equal(reps.find(r => r.seq === sh.seq).reason, 'flag word: shady');
  // staff keep an AI removal: the line comes back and the strike goes
  const removed = reps.find(r => r.status === 'removed');
  await call('POST', `/v1/admin/mp/reports/${removed.id}/keep`, { note: 'banter' }, MOD);
  assert.equal((await call('GET', '/v1/mp/rooms/lobby?after=0', null, P)).json.msgs.find(m => m.seq === ins.seq).text, 'you idiot');
  assert.equal((await call('GET', '/v1/admin/mp/accounts/pest', null, MOD)).json.strikes, 0);

  // three different reporters within a day mute for an hour
  const line = (await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'meh line' }, P)).json;
  for (const h of ['rep_a', 'rep_b', 'rep_c']) await call('POST', '/v1/mp/rooms/lobby/report', { seq: line.seq }, await mk(h));
  assert.equal((await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'hello' }, P)).json.error.code, 'muted');

  // account detail and audit log
  const det = (await call('GET', '/v1/admin/mp/accounts/pest', null, MOD)).json;
  assert.ok(det.lines.length >= 3 && det.mutedUntil > Date.now());
  const log = (await call('GET', '/v1/admin/mp/log?q=pest', null, MOD)).json.log.map(l => `${l.by}:${l.action}`);
  for (const e of ['Vol:ban', 'Vol:unban', 'automod:mute', 'Vol:keep']) assert.ok(log.includes(e), e);
  const ov = (await call('GET', '/v1/admin/mp/overview', null, MOD)).json;
  assert.ok(ov.accounts > 5 && ov.muted >= 1 && ov.staffOnline.includes('Vol'));
  // the owner removes the volunteer: the key stops working
  await call('DELETE', `/v1/admin/mp/staff/${mod.id}`, null, OWN);
  assert.equal((await call('GET', '/v1/admin/mp/whoami', null, MOD)).status, 403);
});

test('town: where players stand, companion at their side, staff voice, slow mode, live desk, private DMs', async () => {
  const J = { 'Content-Type': 'application/json' };
  const as = t => ({ ...J, 'X-Velthar-Account': t });
  const OWN = { ...J, Authorization: 'Bearer admintoken' };
  const mk = async h => as((await call('POST', '/v1/mp/account', { handle: h, name: h }, J)).json.token);
  const A = await mk('towna'), B = await mk('townb');
  // nobody may pose as staff
  assert.equal((await call('POST', '/v1/mp/account', { handle: 'staff', name: 'x' }, J)).status, 409);
  assert.equal((await call('POST', '/v1/mp/account', { handle: 'fakemod', name: 'Moderator Tom' }, J)).status, 422);
  // a face on the map and a companion at their side
  const p = (await call('PATCH', '/v1/mp/me', { emoji: '🦊', buddy: { name: 'Pip', emoji: '🦉' } }, A)).json;
  assert.deepEqual([p.emoji, p.buddy], ['🦊', { name: 'Pip', emoji: '🦉' }]);
  assert.equal((await call('PATCH', '/v1/mp/me', { emoji: 'abc' }, A)).json.emoji, '');
  assert.equal((await call('PATCH', '/v1/mp/me', { buddy: { name: 'Moderator' } }, A)).status, 422);
  // walking to the tavern: the other player sees it
  await call('GET', '/v1/mp/lobby?at=tavern', null, A);
  const seenByB = (await call('GET', '/v1/mp/lobby', null, B)).json.players.find(x => x.handle === 'towna');
  assert.deepEqual([seenByB.at, seenByB.buddy.name, seenByB.emoji], ['tavern', 'Pip', '']);
  assert.equal((await call('GET', '/v1/mp/lobby?at=<script>', null, A)).json.me.at, 'tavern');
  // staff speak as the town watch; their line can't be reported
  const st = (await call('POST', '/v1/admin/mp/rooms/lobby/messages', { text: 'Be kind, everyone.' }, OWN)).json;
  assert.deepEqual([st.role, st.from, st.name], ['staff', 'staff', 'owner']);
  assert.equal((await call('POST', '/v1/mp/rooms/lobby/report', { seq: st.seq }, A)).status, 404);
  // slow mode
  await call('POST', '/v1/admin/mp/slow', { seconds: 30 }, OWN);
  const l1 = (await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'first line here' }, A)).json;
  assert.equal((await call('POST', '/v1/mp/rooms/lobby/messages', { text: 'second line here' }, A)).json.error.code, 'slow_mode');
  await call('POST', '/v1/admin/mp/slow', { seconds: 0 }, OWN);
  // a removed line: players lose the text, staff keep it and can put it back
  await call('DELETE', `/v1/admin/mp/rooms/lobby/messages/${l1.seq}`, null, OWN);
  const pl = (await call('GET', '/v1/mp/rooms/lobby?after=0', null, B)).json.msgs.find(m => m.seq === l1.seq);
  assert.deepEqual([pl.text, pl.orig], ['[removed by moderation]', undefined]);
  const live = (await call('GET', '/v1/admin/mp/live', null, OWN)).json;
  assert.equal(live.msgs.find(m => m.seq === l1.seq).orig, 'first line here');
  assert.ok(live.removed.includes(l1.seq) && live.online.some(x => x.handle === 'towna' && x.at === 'tavern') && live.rooms[0].id === 'lobby');
  assert.ok((await call('GET', `/v1/admin/mp/live?after=${l1.seq}`, null, OWN)).json.msgs.every(m => m.seq > l1.seq));
  await call('POST', `/v1/admin/mp/rooms/lobby/messages/${l1.seq}/restore`, {}, OWN);
  assert.equal((await call('GET', '/v1/mp/rooms/lobby?after=0', null, B)).json.msgs.find(m => m.seq === l1.seq).text, 'first line here');
  // direct messages stay private until someone reports a line in them
  const dm = (await call('POST', '/v1/mp/dm/townb', null, A)).json;
  const d1 = (await call('POST', `/v1/mp/rooms/${dm.id}/messages`, { text: 'psst unsure' }, A)).json;
  assert.equal((await call('GET', `/v1/admin/mp/rooms/${dm.id}`, null, OWN)).status, 403);
  assert.equal((await call('GET', '/v1/admin/mp/accounts/towna', null, OWN)).json.lines.some(l => l.room === dm.id), false);
  await call('POST', `/v1/mp/rooms/${dm.id}/report`, { seq: d1.seq }, B);
  assert.equal((await call('GET', `/v1/admin/mp/rooms/${dm.id}`, null, OWN)).status, 200);
  assert.ok((await call('GET', '/v1/admin/mp/live', null, OWN)).json.rooms.some(r => r.id === dm.id && r.open === 1));
  // a bad profile goes back to the bare handle
  const reset = (await call('POST', '/v1/admin/mp/accounts/towna/reset', {}, OWN)).json;
  assert.deepEqual([reset.name, reset.buddy, reset.emoji], ['towna', null, '']);
});

test('recommending: a new player names who sent them, once per phone, never themselves', async () => {
  const dev = n => ({ 'Content-Type': 'application/json', 'X-Velthar-Device': 'recommend-phone-000' + n });
  const join = async (handle, n) => { const r = await call('POST', '/v1/mp/account', { handle }, dev(n)); assert.equal(r.status, 201); return { ...dev(n), 'X-Velthar-Account': r.json.token }; };
  const old = await join('rec_old', 1), neu = await join('rec_new', 2), twin = await join('rec_twin', 1), again = await join('rec_again', 2);
  const say = (h, handle) => call('POST', '/v1/mp/me/recommended', { handle }, h);
  assert.equal((await call('GET', '/v1/mp/me', null, neu)).json.canRefer, true);
  assert.equal((await say(neu, 'nobody_here')).status, 404);
  assert.equal((await say(neu, 'rec_new')).status, 422);
  assert.equal((await say(twin, 'rec_old')).status, 422);      // same phone
  assert.equal((await say(neu, '@Rec_Old')).status, 200);
  assert.equal((await say(neu, 'rec_twin')).status, 409);      // only once
  assert.equal((await say(again, 'rec_old')).status, 409);     // this phone has counted already
  assert.equal((await say(old, 'rec_new')).status, 422);       // not back and forth
  assert.equal((await call('GET', '/v1/mp/me', null, old)).json.recommended, 1);
  const r = await call('GET', '/v1/mp/me', null, neu); assert.equal(r.json.recommendedBy, 'rec_old'); assert.equal(r.json.canRefer, false);
  const get = await fetch(base + '/get', { redirect: 'manual' }); assert.equal(get.status, 302); assert.match(get.headers.get('location'), /^\/v1\/app\/apk\/v/);
});

test('free messages follow the credit, the real cost and the number of players', async () => {
  const { dayBudget, freeMessages, cycle, createPace } = require('../pace');
  const free = (players, usd, left = 90) => freeMessages({ budget: dayBudget(left, 3), days: [{ players, replies: 1000, usd }], min: 15, max: 100 }).free;
  assert.equal(free(3, 0.4), 100);                              // a few friends: as many as there are
  assert.ok(free(60, 0.4) < 100 && free(60, 0.4) > free(120, 0.4));   // more players, fewer each
  assert.ok(free(60, 1.2) < free(60, 0.4));                     // dearer replies, fewer messages
  assert.ok(free(30, 0.4, 20) < free(30, 0.4, 90));             // less credit, fewer messages
  assert.equal(free(5000, 0.4), 15); assert.equal(free(3, 0.4, 0), 15); assert.equal(dayBudget(-1, 3), 0);
  // no lid at 100: few players get more, but only half of what lies above goes into messages, the rest stays for extras
  { const day = { players: 4, replies: 1000, usd: 0.5 }, one = freeMessages({ budget: 3, days: [day], min: 40, max: 1000 }); assert.ok(one.free > 100 && one.free <= 1000); assert.ok(one.free * one.players * one.perReply * 2 < 3 * 0.75); assert.equal(freeMessages({ budget: 300, days: [day], min: 40, max: 1000 }).free, 1000); }
  // the credit renews on a day of the month, on the last one where the month is shorter, across the new year too
  const span = (dom, d) => { const c = cycle(dom, Date.parse(d)); return [c.from, c.to].map(t => new Date(t).toISOString().slice(0, 10)); };
  assert.deepEqual(span(14, '2026-12-27T12:00Z'), ['2026-12-14', '2027-01-14']); assert.deepEqual(span(31, '2027-02-10T00:00Z'), ['2027-01-31', '2027-02-28']);
  assert.deepEqual(span(31, '2027-02-28T00:00Z'), ['2027-02-28', '2027-03-31']); assert.deepEqual(span(20, '2027-01-05T00:00Z'), ['2026-12-20', '2027-01-20']);
  // old spend file (total only): kept when the day is named, back to zero when the credit renews, the sum of all stays
  assert.equal(freeMessages({ budget: 3, days: [{ players: 700, unsure: true, replies: 1000, usd: 1 }, { players: 6, replies: 100, usd: 0.1 }], min: 40, max: 100 }).players, 8);      // a miscounted day plans nothing
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'pace-')); fs.writeFileSync(path.join(dir, 'claude-spend.json'), '{"total":60,"day":"2027-01-10","today":0.5}');
  let now = Date.parse('2027-01-10T12:00Z'); const p = createPace(dir, { paid: true, budget: 90, daily: 50, min: 15, max: 100, price: { m: { in: 0.1, out: 0.5, read: 0.1 }, big: { in: 2, out: 10, read: 0.05 } } }, () => now);
  assert.ok(p.setResetDay(14)); assert.equal(p.setResetDay(32), false); let s = p.stats();
  assert.deepEqual([s.spent, s.resetsOn, s.daysLeft], [60, '2027-01-14', 4]); assert.equal(s.budgetToday, 30.5 / 4);
  p.asked('a', false); p.asked('a', true); p.asked('b', false); p.spent({ input_tokens: 1e6, cache_read_input_tokens: 1e6, cache_creation_input_tokens: 1e6, output_tokens: 1e6 }, 'm'); p.answered(false, true, 'm', 2000); p.answered(false, false, 'm', 1);
  s = p.stats(); const d = s.days.at(-1); assert.deepEqual([d.players, d.in, d.helper, d.replies, d.failed, d.models.m], [2, 2, 1, 1, 1, 1]); assert.ok(Math.abs(s.spent - 60.735) < 1e-9);
  // extras are paid from what the free messages leave over and never make them fewer
  const before = p.free().free; assert.ok(p.extras()); p.spent({ output_tokens: 1e5, cache_read_input_tokens: 1e6 }, 'big', true); assert.ok(Math.abs(p.stats().days.at(-1).extra - 1.1) < 1e-9); assert.equal(p.free().free, before);
  p.answered(false, true, 'big', 9, true); assert.equal(p.free().free, before); p.spent({ output_tokens: 3e5 }, 'big', true); assert.equal(p.extras(), false); assert.ok(p.allowed() && p.free().free === before);
  assert.equal(p.looks(), true);
  // test runs get a third of the day at most, and players keep the rest
  { const d2 = fs.mkdtempSync(path.join(os.tmpdir(), 'pace-')), q = createPace(d2, { paid: true, budget: 90, daily: 3, min: 1, max: 1, price: { m: { in: 0.1, out: 1, read: 0.1 } } }, () => now);
    assert.ok(q.purse() === 1 && q.purse(true) === 1); q.spent({ output_tokens: 1.05e6 }, 'm', true, true); assert.equal(q.allowed(true), false); assert.equal(q.purse(true), 0); assert.ok(q.allowed() && q.purse() > 0.6 && q.purse() < 0.7);
    q.spent({ output_tokens: 1.2e6 }, 'm', true); assert.ok(q.purse() > 0.2 && q.purse() < 0.3); assert.ok(Math.abs(q.stats().days.at(-1).testUsd - 1.05) < 1e-9); }
  p.flush(); now = Date.parse('2027-01-14T01:00Z'); s = p.stats(); assert.equal(s.spent, 0); assert.ok(s.spentEver > 60); assert.equal(s.resetsOn, '2027-02-14'); assert.equal(s.days.length, 2);
  const r = await call('GET', '/v1/limits'); assert.equal(r.status, 200); assert.equal(r.json.free, 40);   // the test budget is spent
});

test('library: a reply that draws on a passage is told from one that ignores it', async () => {
  const { drewOnBooks } = require('../server'), sys = { role: 'system', content: 'Du bist Dagny, Schmiedin.' };
  const ask = { role: 'user', content: 'Wie schmiedest du? [ZUSTAND: gut | AUS DER BIBLIOTHEK (Hintergrundwissen, nur nutzen, wenn es passt): „Stahl“, Härten: Die Klinge wird kirschrot erhitzt und im Ölbad abgeschreckt. | ENDE: Schmiedefeuer]' };
  assert.equal(drewOnBooks([sys, ask], 'Kirschrot muss sie sein, dann abgeschreckt, zack.'), true);
  assert.equal(drewOnBooks([sys, ask], 'Das Schmiedefeuer brennt. Setz dich.'), false);
  assert.equal(drewOnBooks([sys, { role: 'user', content: 'Hallo' }], 'Kirschrot und abgeschreckt.'), null);
  await call('POST', '/v1/chat/completions', { model: 'velthar', messages: [sys, ask] });
  const d = (await call('GET', '/v1/tech', null, { 'Content-Type': 'application/json', Authorization: 'Bearer techpass' })).json.days.at(-1);
  assert.equal(d.booksGiven, 1); assert.equal(d.booksUsed, 0);
});

test('/tech: numbers only with the password', async () => {
  const J = { 'Content-Type': 'application/json' }, h = p => ({ ...J, Authorization: 'Bearer ' + p });
  const page = await fetch(base + '/tech'); assert.equal(page.status, 200); assert.ok(!/techpass|admintoken/.test(await page.text()));
  assert.equal((await call('GET', '/v1/tech', null, J)).status, 403); assert.equal((await call('GET', '/v1/tech', null, h('nope'))).status, 403);
  for (const pw of ['techpass', 'admintoken']) { const s = (await call('GET', '/v1/tech', null, h(pw))).json, d = s.days.at(-1); assert.ok(d.in > 0 && d.replies > 0 && d.players > 0 && d.usd > 1 && d.tokensOut > 0 && s.accounts > 0); }
  assert.equal((await call('POST', '/v1/tech', { resetDay: 'x' }, h('techpass'))).status, 400); assert.equal((await call('POST', '/v1/tech', { resetDay: 14 }, h('techpass'))).json.resetDay, 14);
  for (let i = 0; i < 8; i++) await call('GET', '/v1/tech', null, h('nope')); assert.equal((await call('GET', '/v1/tech', null, h('nope'))).status, 429);
});

test('an age in words is an age', () => {
  const { never } = require('../adults');
  for (const t of ['Sie ist fünfzehn Jahre alt.', 'fünfzehnjährige Magierin', 'Alter: 16', 'aged 16', 'sixteen-year-old', 'geht in die 9. Klasse', 'nicht volljährig', 'Mit ihren vierzehn Jahren']) assert.ok(never(t), t);
  for (const t of ['Alter: 28', 'Alter: 160', 'achtzehn Jahre alt', '34 Jahre alt', 'seit 15 Jahren Schmiedin', 'zehnjährige Dienstzeit', '5', 'Mit vierzehn lief sie fort, heute ist sie 31.']) assert.ok(!never(t), t);
});

test('the server paints pictures, nothing bare', async () => {
  const ask = content => call('POST', '/v1/chat/completions', { modalities: ['image', 'text'], messages: [{ role: 'user', content }] });
  const r = await ask('An owl on a tower');
  assert.equal(r.status, 200); assert.equal(r.json.model, 'second');
  assert.ok(r.json.choices[0].message.images[0].image_url.url.startsWith('data:image/jpeg;base64,BwcH'));
  assert.equal((await ask('a naked knight')).status, 451);
});

test('market hall: ten days, one leader, one of each GIF, and nothing lost', async () => {
  const { createMarket, next, DAYS } = require('../market'); const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'market-')); let t = 1e12, verdict = { ok: true };
  const make = () => createMarket(dir, { clean: (s, n) => String(s ?? '').trim().slice(0, n), hardBlock: x => /verboten/.test(x) ? 'nein' : null, moderate: async () => verdict, allow: () => true, now: () => t });
  let m = make(); const go = (method, p, me, body = {}) => m.route(method, p, new URL('http://x/?' + (body.q || '')), me, async () => body);
  assert.equal((await go('POST', [], 'anna', { name: 'Laterne', start: 0 }))[0], 400); assert.equal((await go('POST', [], 'anna', { name: 'verboten', start: 5 }))[0], 422); assert.equal((await go('POST', [], 'anna', { name: 'Kauf www.x.de', start: 5 }))[0], 422);
  verdict = { ok: false }; assert.equal((await go('POST', [], 'anna', { name: 'Laterne', start: 5 }))[0], 422); verdict = { ok: null };
  const [st, lot] = await go('POST', [], 'anna', { name: 'Laterne', note: 'flackert', start: 20, seller: 'Anna' }); assert.equal(st, 201); assert.equal(lot.ends - t, DAYS * 86_400_000); assert.equal(lot.next, 20);
  assert.equal((await go('POST', [lot.id, 'bid'], 'anna', { amount: 50 }))[0], 403); assert.equal((await go('POST', [lot.id, 'bid'], 'ben', { amount: 19 }))[0], 409);
  assert.equal((await go('POST', [lot.id, 'bid'], 'ben', { amount: 40 }))[1].next, 42); assert.equal((await go('POST', [lot.id, 'bid'], 'cleo', { amount: 41 }))[0], 409);
  assert.equal((await go('GET', ['mine'], 'ben'))[1].leading.length, 1); assert.equal((await go('POST', [lot.id, 'bid'], 'cleo', { amount: 42 }))[0], 200); assert.equal((await go('GET', ['mine'], 'ben'))[1].leading.length, 0, 'the coins are free again');
  assert.equal((await go('DELETE', [lot.id], 'anna'))[0], 409, 'not with a bid on it');
  t = lot.ends - 1000; const late = (await go('POST', [lot.id, 'bid'], 'ben', { amount: 60 }))[1]; assert.equal(late.ends, t + 300_000);
  m = make(); t = late.ends; const won = (await go('GET', ['mine'], 'ben'))[1]; assert.equal(won.leading.length, 0); assert.deepEqual(won.mail.map(x => [x.what, x.name, x.coins]), [['won', 'Laterne', 60]]); assert.equal(won.mail[0].to, undefined);
  const sold = (await go('GET', ['mine'], 'anna'))[1].mail; assert.deepEqual(sold.map(x => [x.what, x.coins]), [['sold', 60]]);
  await go('POST', ['mail'], 'cleo', { ids: [sold[0].id] }); assert.equal((await go('GET', ['mine'], 'anna'))[1].mail.length, 1, 'only your own box'); await go('POST', ['mail'], 'anna', { ids: [sold[0].id] }); assert.equal((await go('GET', ['mine'], 'anna'))[1].mail.length, 0);
  const nr = (await go('POST', ['gif'], 'anna'))[1].nr, sell = { kind: 'gif', name: 'Eule Nr. 7', gif: nr, start: 5 }; assert.ok(Number.isSafeInteger(nr)); assert.deepEqual((await go('GET', ['mine'], 'anna'))[1].gifs, [nr]);
  assert.equal((await go('POST', [], 'ben', sell))[0], 403, 'only the holder sells it'); const g = (await go('POST', [], 'anna', sell))[1]; assert.equal((await go('POST', [], 'anna', sell))[0], 409); assert.deepEqual((await go('GET', ['mine'], 'anna'))[1].gifs, []);
  assert.equal((await go('DELETE', [g.id], 'ben'))[0], 403); assert.equal((await go('DELETE', [g.id], 'anna'))[0], 200); assert.equal((await go('GET', ['mine'], 'anna'))[1].mail[0].what, 'back'); assert.deepEqual((await go('GET', ['mine'], 'anna'))[1].gifs, [nr]);
  const g2 = (await go('POST', [], 'anna', sell))[1]; await go('POST', [g2.id, 'bid'], 'cleo', { amount: 5 }); t = g2.ends; assert.deepEqual((await go('GET', ['mine'], 'cleo'))[1].gifs, [nr], 'it moves to whoever won it'); assert.deepEqual((await go('GET', ['mine'], 'anna'))[1].gifs, []);
  await go('POST', ['mail'], 'anna', { ids: (await go('GET', ['mine'], 'anna'))[1].mail.map(x => x.id) });
  const lone = (await go('POST', [], 'anna', { name: 'Stein', start: 5 }))[1]; for (const d of ['a', 'b', 'c']) await go('POST', [lone.id, 'report'], d); assert.equal((await go('GET', [], 'ben'))[1].total, 0); assert.equal(m.admin('GET', [], {}, () => {})[1].items[0].reports, 3);
  m.admin('POST', [lone.id], { name: 'x' }, () => {}); assert.equal((await go('GET', [], 'ben'))[1].total, 1); t = lone.ends; assert.equal((await go('GET', ['mine'], 'anna'))[1].mail.length, 1); assert.equal(next({ bid: 0, start: 3 }), 3);
  assert.equal((await call('GET', '/v1/market', null, { ...DEV, 'X-Forwarded-For': '10.7.8.1' })).json.total, 0); assert.equal((await call('GET', '/v1/admin/market', null, { ...DEV, 'X-Forwarded-For': '10.7.8.1' })).status, 403);
});
