// Keeps the books: what the AI costs, how long the credit has to last, and how many free messages that makes per player.
// The included Claude credit expires at the end of each billing month and does not roll over, so it is planned up to that day.
'use strict';
const fs = require('fs');
const path = require('path');

const HORIZON = 30;          // days the credit has to last while nobody has said on which day it renews
const REPLIES = 2;           // paid replies one message can lead to (groups answer with several voices)
const GUESS = { usd: 0.0005, replies: 200 };   // cost of a reply until enough have been measured (Haiku 5.5, ~4,500 tokens in)
const PLENTY = 100;          // messages a day that come first; more than these share what is left with the extras, half and half
const FEWEST_PLAYERS = 5;    // so a quiet day doesn't promise what a busy evening can't keep
const DAY = 86_400_000;
const WEEK = 7, KEPT = 35;   // days the calculation looks at · days kept for the statistics

const iso = t => new Date(t).toISOString().slice(0, 10);
/** The last renewal at or before [now] and the next one after it, for a credit that renews on [dom] of the month (shorter months: on their last day). */
function cycle(dom, now) {
  const d = new Date(now), at = m => Date.UTC(d.getUTCFullYear(), m, Math.min(dom, new Date(Date.UTC(d.getUTCFullYear(), m + 1, 0)).getUTCDate()));
  const m = d.getUTCMonth(), here = at(m);
  return here <= now ? { from: here, to: at(m + 1) } : { from: at(m - 1), to: here };
}
/** What may be spent on a day that starts with [left] dollars. */
const dayBudget = (left, dailyMax, daysLeft = HORIZON) => Math.max(0, Math.min(dailyMax, left / Math.max(1, daysLeft)));

/** [days]: {players, replies, usd}, today last. A day marked `unsure` had its players miscounted (test runs), so nothing is planned from them. Even if everyone uses up everything, [budget] holds. */
function freeMessages({ budget, days, min, max }) {
  const sum = k => days.reduce((n, d) => n + (d[k] || 0), 0);
  const perReply = (sum('usd') - sum('extra') + GUESS.usd * GUESS.replies) / (sum('replies') + sum('testReplies') - sum('nicer') + GUESS.replies);
  const players = Math.max(FEWEST_PLAYERS, Math.ceil(1.25 * Math.max(0, ...days.map(d => d.unsure ? 0 : d.players || 0))));
  const all = budget / (players * perReply * REPLIES);
  const n = Math.floor((all > PLENTY ? PLENTY + (all - PLENTY) / 2 : all) / 5) * 5;
  return { free: Math.max(min, Math.min(max, n)), players, perReply };
}

/** [cfg]: paid (is there a Claude key), resetDay (until one is set on /tech), budget and daily ($), min and max (messages), price: model → $ per million tokens {in, out, read: a cache read's share of in}. */
function createPace(dir, cfg, clock = Date.now) {
  const SPEND = path.join(dir, 'claude-spend.json'), DAYS = path.join(dir, 'pace.json');
  const read = (f, d) => { try { return JSON.parse(fs.readFileSync(f, 'utf8')); } catch { return d; } };
  // total: spent of the current credit · ever: of all credits · since: when the current one began · resetDay: day of the month it renews (0 = unknown)
  let spend = { total: 0, day: iso(clock()), today: 0, resetDay: cfg.resetDay || 0, since: '', ...read(SPEND, {}) };
  spend.ever ??= spend.total;
  let days = read(DAYS, []).filter(d => d && d.day);
  const players = new Set();   // hashed, in memory only; the file holds nothing but numbers
  let timer = null;
  const flush = () => { clearTimeout(timer); timer = null; fs.writeFileSync(DAYS, JSON.stringify(days)); fs.writeFileSync(SPEND, JSON.stringify(spend)); };
  const save = () => { timer ??= setTimeout(() => { try { flush(); } catch (e) { console.error('[pace]', e.message); } }, 1000); timer.unref?.(); };

  /** Today's page of the books; turns the day and, when it is due, the credit over. */
  function today() {
    const now = clock(), day = iso(now);
    if (spend.day !== day) { spend.day = day; spend.today = 0; save(); }
    if (spend.resetDay) {
      const since = iso(cycle(spend.resetDay, now).from);
      if (spend.since !== since) { if (spend.since) { spend.total = 0; console.log(`[ai] new credit from ${since}`); } spend.since = since; save(); }
    }
    if (days.at(-1)?.day !== day) { days = [...days, { day, players: 0, in: 0, replies: 0, failed: 0, helper: 0, ms: 0, usd: spend.today, extra: 0, nicer: 0, photos: 0, booksGiven: 0, booksUsed: 0, tokensIn: 0, cacheRead: 0, cacheWrite: 0, tokensOut: 0, models: {} }].slice(-KEPT); players.clear(); }
    return days.at(-1);
  }
  const daysLeft = () => spend.resetDay ? Math.ceil((cycle(spend.resetDay, clock()).to - Date.parse(iso(clock()))) / DAY) : HORIZON;
  const budgetToday = () => { today(); return dayBudget(cfg.budget - spend.total + spend.today, cfg.daily, daysLeft()); };
  /** [test]: a test run may take a third of the day and no more; the rest belongs to the players. */
  const allowed = (test = false) => { const d = today(); return spend.total < cfg.budget && spend.today < budgetToday() && (!test || (d.testUsd || 0) < budgetToday() / 3); };
  /** [extra]: for something nicer than the plain reply; paid from what the free messages leave over. */
  function spent(u, model, extra = false, test = false) {
    const price = cfg.price[model] || Object.values(cfg.price)[0];
    const d = today(), write = u.cache_creation_input_tokens || 0, cached = u.cache_read_input_tokens || 0;
    const usd = (((u.input_tokens || 0) + write * 1.25 + cached * price.read) * price.in + (u.output_tokens || 0) * price.out) / 1e6;
    if (Math.floor(spend.total + usd) > Math.floor(spend.total)) console.log(`[ai] Claude spend passed $${Math.floor(spend.total + usd)} of $${cfg.budget}`);
    spend.total += usd; spend.today += usd; spend.ever += usd; d.usd += usd; if (extra) d.extra = (d.extra || 0) + usd;
    if (test) { d.testUsd = (d.testUsd || 0) + usd; if (extra) d.testExtra = (d.testExtra || 0) + usd; }
    d.tokensIn += u.input_tokens || 0; d.cacheWrite += write; d.cacheRead += cached; d.tokensOut += u.output_tokens || 0; save();
  }
  /** A request came in: a player's message, or a helper job (summary, tags) that belongs to one. */
  function asked(device, helper) { const d = today(); players.add(device); d.players = Math.max(d.players, players.size); if (helper) d.helper++; else d.in++; save(); }
  /** A test run of the app: its cost counts, it is nobody's message. [reply]: a plain reply, which tells what one costs. */
  function tested(reply) { const d = today(); d.tests = (d.tests || 0) + 1; if (reply) d.testReplies = (d.testReplies || 0) + 1; save(); }
  function answered(helper, ok, model, ms, extra = false) {
    const d = today(); if (ok) d.models[model] = (d.models[model] || 0) + 1;
    if (!helper) { if (ok) { d.replies++; d.ms += ms; if (extra) d.nicer = (d.nicer || 0) + 1; } else d.failed++; } save();
  }
  function free() {
    today();
    const recent = days.filter(d => Date.parse(d.day) > clock() - WEEK * DAY);
    const f = freeMessages({ budget: budgetToday(), days: recent, min: cfg.min, max: cfg.max });
    const now = !cfg.paid || spend.total >= cfg.budget ? { ...f, free: cfg.min } : f, d = today();
    d.free = Math.max(d.free || 0, now.free); return now;
  }
  /** The most anybody was promised today. */
  const promised = () => Math.max(free().free, today().free);
  /** What today's share still has for extras once every player's free messages are set aside. */
  function extrasToday() { const f = free(), d = today(), whole = Math.max(0, budgetToday() - f.players * f.free * f.perReply * REPLIES); return { whole, left: Math.max(0, whole - (d.extra || 0) - ((d.testUsd || 0) - (d.testExtra || 0))) }; }
  const spare = () => extrasToday().left;
  /** How full the purse for extras still is, 1 to 0. Whoever pays from it can go easy before it is empty. */
  function purse(test = false) { if (!cfg.paid || !allowed(test)) return 0; const e = extrasToday(); return e.whole > 0 ? e.left / e.whole : 0; }
  const photo = () => { today().photos = (today().photos || 0) + 1; save(); };
  /** A reply had a passage from the library to draw on; [used]: something of it turned up in the reply. */
  function books(used) { const d = today(); d.booksGiven = (d.booksGiven || 0) + 1; if (used) d.booksUsed = (d.booksUsed || 0) + 1; save(); }
  /** Everything for the statistics page. The forecast takes the mean of the last seven full days, or today's pace on the first day. */
  function stats() {
    const now = clock(), f = free(), full = days.slice(0, -1).filter(d => Date.parse(d.day) > now - (WEEK + 1) * DAY);
    const perDay = full.length ? full.reduce((n, d) => n + d.usd, 0) / full.length : spend.today / Math.max(0.1, (now % DAY) / DAY);
    const c = spend.resetDay ? cycle(spend.resetDay, now) : null, rest = c ? (c.to - now) / DAY : HORIZON;
    return { free: f.free, min: cfg.min, max: cfg.max, plannedPlayers: f.players, perReply: f.perReply, budget: cfg.budget, dailyMax: cfg.daily, budgetToday: budgetToday(), spareToday: spare(), spentToday: spend.today, spent: spend.total, spentEver: spend.ever,
      resetDay: spend.resetDay, since: spend.since, resetsOn: c ? iso(c.to) : null, daysLeft: daysLeft(), perDay, projected: spend.total + perDay * rest, unused: Math.max(0, cfg.budget - spend.total - perDay * rest), days };
  }
  /** The credit renews on this day of the month (0 = unknown). What has been spent so far stays with the current credit. */
  function setResetDay(n) { if (!Number.isInteger(n) || n < 0 || n > 31) return false; spend.resetDay = n; spend.since = ''; today(); save(); return true; }
  return { allowed, spent, asked, tested, answered, free, promised, purse, extras: (test = false) => cfg.paid && allowed(test) && spare() > 0,
    // Looking at a photo is paid for with free messages in the app, so it comes out of the same share.
    looks: () => cfg.paid && allowed(), photo, books, stats, setResetDay, flush };
}

module.exports = { createPace, dayBudget, freeMessages, cycle };
