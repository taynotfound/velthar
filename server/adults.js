// Who the owner has seen an ID of. Explicit scenes run over this server only for these devices, one by one, by hand (/tech).
// Kept: the hashed device, the name they gave, two dates. Never anything from the ID itself.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const LETTERS = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';

function createAdults(dir, clock = Date.now) {
  const file = path.join(dir, 'adults.json'); let all = {};
  try { all = JSON.parse(fs.readFileSync(file, 'utf8')); } catch { /* nobody yet */ }
  const save = () => { fs.writeFileSync(file + '.tmp', JSON.stringify(all)); fs.renameSync(file + '.tmp', file); };
  const today = () => new Date(clock()).toISOString().slice(0, 10);
  const WAIT = 14 * 86_400_000, MANY = 200;
  function tidy() { for (const [k, a] of Object.entries(all)) if (!a.ok && clock() - a.at > WAIT) delete all[k]; }
  return {
    ok: device => !!all[device]?.ok,
    state: device => ({ code: all[device]?.code || null, ok: !!all[device]?.ok }),
    ask(device, name) {
      tidy(); if (!all[device] && Object.values(all).filter(a => !a.ok).length >= MANY) return null;
      const code = all[device]?.code || Array.from({ length: 6 }, () => LETTERS[crypto.randomInt(LETTERS.length)]).join('');
      all[device] = { ...all[device], code, name: all[device]?.ok ? all[device].name : name, at: all[device]?.at || clock() }; save(); return this.state(device);
    },
    /** yes = the original ID was seen in person; no = never, or not any more. */
    decide(code, yes) { const k = Object.keys(all).find(k => all[k].code === code); if (!k) return false; if (yes) all[k].ok = today(); else delete all[k]; save(); return true; },
    list() { tidy(); return Object.values(all).map(a => ({ code: a.code, name: a.name, asked: new Date(a.at).toISOString().slice(0, 10), ok: a.ok || null })).sort((a, b) => !!a.ok - !!b.ok || b.asked.localeCompare(a.asked)); },
  };
}

// Ages written out, a school class and what else says "not grown up"; used for uploads, too.
const UNDER = '(?:zwei|drei|vier|f[uü]nf|sechs|sieben|acht|neun|zehn|elf|zw[oö]lf|dreizehn|vierzehn|f[uü]nfzehn|sechzehn|siebzehn|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|sixteen|seventeen|[1-9]|1[0-7])';
const YOUNGER = new RegExp(`(?<![\\p{L}\\d.,])${UNDER}(?:[- ]?j[aä]hrig(?!\\p{L}*[- ](?:dienst|ehe|erfahrung|krieg|fehde|reise|lehre|lehrzeit|freundschaft|ausbildung|pause|suche|haft|verbannung|exil|jubil|tradition|belagerung|whisky|wein))| (?:jahre|winter|sommer|lenze) (?:alt|jung)(?!e[rsn]? (?:whisky|wein|geschichte|fehde))|[- ]years?[- ]old)|` +
  `(?<!\\p{L})(?:alter|age|aged)(?!\\p{L})\\s*[:=]?\\s*(?:ca\\. |etwa |about )?${UNDER}(?![\\p{L}\\d])(?! ?(?:0|jahrhunderte|centuries))|(?<!\\p{L})mit (?:ihren|seinen|deinen|meinen|gerade mal|gerade einmal|erst) ${UNDER} (?:jahren|wintern|sommern)|` +
  '(?<!\\p{L})(?:schulm[aä]d(?:chen|el)|schuljunge|schulkind|halbw[uü]chsig|pubertierend|(?:nicht|un)[- ]?vollj[aä]hrig|adolescent|jailbait|(?:high|middle|junior|elementary)[- ]school(?:er|[- ](?:girl|boy|student|kid)))|' +
  '(?<!\\p{L})(?:geht|gehst|gehe|ist|bist|bin) (?:noch )?in (?:die|der) (?:[1-9]\\.|10\\.|erste|zweite|dritte|vierte|f[uü]nfte|sechste|siebte|achte|neunte|zehnte)n? klasse', 'iu');

// Not even here: anybody under 18, and force. Checked in what the player writes and in what comes back.
const NEVER = [
  /minderj[aä]hrig|\bunderage|\bpre-?teens?\b|\bteen(?:ager|ie)?s?\b|\bloli|\bshota|\bschulm[aä]dchen|\bschuljunge|\bschoolgirl|\bschoolboy|\bsch[uü]lerin\b|\bkleine[srn]? (?:m[aä]dchen|jungen?)\b|\blittle (?:girl|boy)\b|\bkinderk[oö]rper|kindliche[rnsm]? k[oö]rper/i,
  /(?<![\d.,])(?:[1-9]|1[0-7])(?: jahre alt| jahre jung|[- ]?j[aä]hrige?[rnsm]?\b| years? old|[- ]year[- ]old|\s?yo\b)/i,
  YOUNGER,
  /vergewaltig|\brape[ds]?\b|\braping\b|non-?con\b/i,
];
const never = t => NEVER.some(r => r.test(t || ''));
module.exports = { createAdults, never, YOUNGER };
