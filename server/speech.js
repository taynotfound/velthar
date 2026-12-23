// Read-aloud voices from the internet: one request, whichever free provider answers. No dependencies.
// The reply is a stream of raw 16-bit mono sound ("audio/L16; rate=…"), so the phone starts to speak at the first piece.
// Texts are neither logged nor stored.
'use strict';
const fs = require('fs');
const path = require('path');

const GEMINI = 'https://generativelanguage.googleapis.com/v1beta/interactions';
/** The app's ten voices in each provider's own cast. Fish Audio gets a short recording
 *  instead (voices/<id>-<de|en>.mp3): the offline voices of the app, so a companion sounds like themselves everywhere. */
const CAST = {
  gemini: { f1: 'Aoede', f2: 'Leda', f3: 'Vindemiatrix', f4: 'Laomedeia', f5: 'Gacrux', m1: 'Orus', m2: 'Enceladus', m3: 'Alnilam', m4: 'Charon', m5: 'Algenib' },
  heygen: { f1: 'nadine', f2: 'tabitha', f3: 'meredith', f4: 'noelle', f5: 'sabrina', m1: 'bram', m2: 'gareth', m3: 'weston', m4: 'lucian', m5: 'vincent' },
};
const NAMES = { gemini: 'Google Gemini', fish: 'Fish Audio', heygen: 'HeyGen' };
const providerOf = model => /^fish-audio\//.test(model) ? 'fish' : /^heygen\//.test(model) ? 'heygen' : /^google\//.test(model) ? 'gemini' : null;

/** Sample rate from "audio/pcm;rate=24000" or the like. */
const rateOf = (type, fallback) => +(/rate=(\d{4,6})/.exec(type || '')?.[1] || fallback);

/** The pieces of an SSE stream as parsed objects. */
async function* events(body) {
  const dec = new TextDecoder(); let rest = '';
  for await (const chunk of body) {
    rest += dec.decode(chunk, { stream: true });
    const lines = rest.split(/\r?\n/); rest = lines.pop();
    for (const l of lines) if (l.startsWith('data:') && !/^data:\s*\[DONE\]/.test(l)) { try { yield JSON.parse(l.slice(5)); } catch { /* half a line or a comment */ } }
  }
}

/** Whole samples only (a piece may end in the middle of one), and no WAV header in front. */
async function* samples(pieces, meta) {
  let carry = Buffer.alloc(0), first = true;
  for await (const p of pieces) {
    let b = Buffer.concat([carry, p]);
    if (first) {
      if (b.length < 12) { carry = b; continue; }
      if (b.toString('latin1', 0, 4) === 'RIFF') {
        const at = b.indexOf('data', 12, 'latin1');
        if (at < 0 || b.length < at + 8) { carry = b; continue; }
        meta.rate = b.readUInt32LE(24); b = b.subarray(at + 8);
      }
      first = false;
    }
    const n = b.length & ~1; carry = b.subarray(n);
    if (n) yield b.subarray(0, n);
  }
}

function createSpeech({ geminiKey, geminiUrl = GEMINI, geminiModels, openrouterKey, openrouterUrl, openrouterModels, dailyGemini, dailyOpenrouter, count, timeoutMs = 20_000, voicesDir = path.join(__dirname, 'voices') }) {
  let refs = {};
  try { refs = JSON.parse(fs.readFileSync(path.join(voicesDir, 'voices.json'), 'utf8')); } catch { /* no recordings: Fish Audio stays off */ }
  const engines = [
    ...(geminiKey ? geminiModels.map(model => ({ id: 'gemini', model, run: gemini })) : []),
    ...(openrouterKey ? openrouterModels.map(model => ({ id: providerOf(model), model, run: openrouter })).filter(e => e.id && (e.id !== 'fish' || Object.keys(refs).length)) : []),
  ];
  const resting = new Map();   // model → { until, wait }: out of quota or down, asked again later

  async function gemini({ text, voice, style }, model, signal) {
    const part = { type: 'text', text };
    if (style) part.annotations = [{ type: 'speech_metadata', style }];
    const r = await fetch(geminiUrl, {
      method: 'POST', headers: { 'x-goog-api-key': geminiKey, 'Content-Type': 'application/json' }, signal,
      body: JSON.stringify({ model, input: [{ type: 'user_input', content: [part] }], response_format: { type: 'audio' }, generation_config: { speech_config: [{ voice: CAST.gemini[voice] }] }, store: false, stream: true }),
    });
    if (!r.ok) throw Object.assign(new Error('gemini ' + r.status + ' ' + (await r.text()).slice(0, 300).replace(/\s+/g, ' ')), { status: r.status });
    const meta = { rate: 24000 };
    return { meta, pieces: (async function* () {
      for await (const e of events(r.body)) {
        if (e.error) throw Object.assign(new Error('gemini ' + (e.error.message || 'error')), { status: +e.error.code || 502 });
        if (e.delta?.type === 'audio' && e.delta.data) yield Buffer.from(e.delta.data, 'base64');
      }
    })() };
  }

  async function openrouter({ text, voice, style, lang }, model, signal) {
    const id = providerOf(model); const body = { model, input: text, response_format: 'pcm' };
    if (id === 'fish') {
      body.input_references = [
        { type: 'input_audio', input_audio: { data: 'data:audio/mpeg;base64,' + fs.readFileSync(path.join(voicesDir, `${voice}-${lang}.mp3`)).toString('base64') } },
        { type: 'text', text: refs[lang].text },
      ];
      if (style) body.input = `[${style}] ${text}`;
    } else body.voice = CAST[id][voice];
    const r = await fetch(openrouterUrl, {
      method: 'POST', signal, body: JSON.stringify(body),
      headers: { Authorization: 'Bearer ' + openrouterKey, 'Content-Type': 'application/json', 'HTTP-Referer': 'https://velthar-api.taymaerz.de', 'X-Title': 'Velthar' },
    });
    const type = r.headers.get('content-type') || '';
    if (!r.ok || /json/.test(type)) throw Object.assign(new Error(model + ' ' + r.status + ' ' + (await r.text()).slice(0, 300).replace(/\s+/g, ' ')), { status: r.ok ? 502 : r.status });
    return { meta: { rate: rateOf(type, id === 'gemini' ? 24000 : 44100) }, pieces: r.body };
  }

  const awake = () => engines.filter(e => !(resting.get(e.model)?.until > Date.now()));
  /** Providers the app can offer, with what each may still do right now. */
  const list = () => [...new Set(engines.map(e => e.id))].map(id => ({ id, name: NAMES[id], ready: awake().some(e => e.id === id) }));

  /**
   * Speaks [text]: tries the providers in order until one delivers sound, then hands out {id, model, rate, pieces}.
   * Null if none can right now – the app then uses the voice on the phone.
   */
  async function speak({ text, voice, style, provider, lang }, signal) {
    for (const e of awake().filter(x => !provider || provider === 'auto' || x.id === provider)) {
      if (!count(e.id === 'gemini' ? 'speech:gemini' : 'speech:openrouter', e.id === 'gemini' ? dailyGemini : dailyOpenrouter)) continue;
      const mine = new AbortController(); const timer = setTimeout(() => mine.abort(), timeoutMs);
      try {
        const { meta, pieces } = await e.run({ text, voice, style, lang: lang === 'en' ? 'en' : 'de' }, e.model, AbortSignal.any([signal, mine.signal]));
        const it = samples(pieces, meta); const first = await it.next(); clearTimeout(timer);   // sound is coming: from here on it may take its time
        if (first.done) throw Object.assign(new Error(e.model + ' sent no sound'), { status: 502 });
        resting.delete(e.model);
        return { id: e.id, model: e.model, rate: meta.rate, pieces: (async function* () { yield first.value; yield* it; })() };
      } catch (x) {
        clearTimeout(timer);
        if (signal.aborted) throw x;
        // A text it refuses (400) says nothing about the next one; anything else rests: a minute first, up to an hour.
        // Gemini's free tier allows three requests a minute per model and says when the next one is welcome.
        const soon = x.status === 429 && +/retry in ([\d.]+)\s*s/i.exec(x.message)?.[1];
        if (soon) resting.set(e.model, { until: Date.now() + soon * 1000 + 500, wait: 30_000 });
        else if (x.status !== 400) { const wait = Math.min((resting.get(e.model)?.wait || 30_000) * 2, 3_600_000); resting.set(e.model, { until: Date.now() + wait, wait }); }
        console.error('[speech]', e.model, x.status || x.name, x.status ? x.message.slice(0, 260) : '');
      }
    }
    return null;
  }
  return { speak, list };
}
module.exports = { createSpeech, CAST, samples, events };
