// Multiplayer: player accounts, direct messages and shared adventures (several players, one AI narrator).
// Accounts are a handle plus a random secret the app keeps; the server stores only its hash. No e-mail, no password.
// Rooms are polled (GET …?after=<seq>): no sockets, nothing kept open on the panel.
// The narrator's lines are written by the app of the player who asks for them (with that player's AI) and
// posted here as role "narrator", so this server spends no AI quota on adventures.
// Moderation: every line passes the hard filter; a reported line goes to the AI judge (moderate) at once:
// a "no" removes it and gives its author a strike (warning, then a day's mute, then a ban). What the AI can't
// decide waits for a person on the admin page (/admin). Players can block each other.
// Lobby: one public chat everyone can read and write, a list of who is online (seen in the last ONLINE_MS) and
// the public adventures anyone may join. Friends: a request, then accept; friends see each other online.
// Adventures know each player's character (heroes) for the narrator, and only one narrator line may follow a
// given line (the "after" check), so two phones writing at once don't both post.
'use strict';
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const HANDLE = /^[a-z0-9_]{3,20}$/;
const MAX_TEXT = 2000;
const KEEP_MSGS = 500;           // per room; older lines are dropped
const MAX_MEMBERS = 6;           // per adventure
const PER_MINUTE = 20;           // lines per account per minute
const REMOVED = '[removed by moderation]';
const ONLINE_MS = 120_000;
const LOBBY = 'lobby';
// The districts of Velthar (app: game/Town.kt). Only these get a chat of their own, so nobody can make up rooms.
const PLACES = ['tavern', 'gate', 'raven', 'masks', 'garden', 'home', 'library', 'stage', 'river'];
const MAX_TOWN = 400;            // players one lobby call returns; the counts per district cover everyone
const DAY = 86_400_000;
const REFER_DAYS = 14;           // how long a new player can say who recommended the game
// Nobody may call themselves this: lines from "staff" and "automod" must be unmistakable.
const RESERVED = new Set(['staff', 'automod', 'narrator', 'system', 'lobby', 'admin', 'owner', 'moderator', 'velthar']);
const OFFICIAL = /\b(staff|moderator|admin|stadtwache|town watch)\b/i;
const NOT_EMOJI = /[\p{L}\p{N}<>]/u;   // an avatar is a picture, not a word
// Auto-moderation settings, editable in the admin center (admins only).
const DEFAULT_SETTINGS = {
  blockedWords: [],          // a line containing one is refused
  flagWords: [],             // a line containing one is posted, then judged by the AI and queued for staff
  aiScanLobby: true,         // every lobby line is judged by the AI right after posting
  aiScanAdventures: false,   // same for adventure lines (costs AI quota)
  newAccountLinkHours: 24,   // accounts younger than this can't post links
  autoMuteReporters: 3,      // this many different players reporting someone within a day mutes them for an hour
  muteAfterStrikes: 2,       // strike 1 is a warning, this one mutes for a day …
  banAfterStrikes: 3,        // … and this one bans
  slowModeSeconds: 0,        // town chat: one line per player in this many seconds (0 = off); staff switch it in the live view
};
const MOD_MAX_BAN_DAYS = 7;  // volunteers may ban for at most a week; permanent bans are for admins

function createMultiplayer(dataDir, { clean, hardBlock, moderate = async () => ({ ok: null }) }) {
  const FILE = path.join(dataDir, 'multiplayer.json');
  let db = { accounts: [], referred: [], rooms: [], reports: [], staff: [], log: [], settings: {} };
  try { db = { ...db, ...JSON.parse(fs.readFileSync(FILE, 'utf8')) }; } catch { /* first start */ }
  const cfg = () => ({ ...DEFAULT_SETTINGS, ...db.settings });
  const lastLines = new Map();   // handle → [{text, at}] for the repeat check
  const lastLobby = new Map();   // handle → time of their last town-chat line, for slow mode
  /** Audit log: every staff and automod action, newest last. */
  function audit(by, action, target, note) {
    db.log.push({ at: Date.now(), by, action, target, note: note ? String(note).slice(0, 300) : '' });
    if (db.log.length > 5000) db.log.splice(0, db.log.length - 5000);
  }
  const recent = new Map();   // handle → send times in the last minute
  let timer = null;
  const save = () => {
    clearTimeout(timer);
    timer = setTimeout(flush, 300);
  };
  function flush() {
    clearTimeout(timer);
    const tmp = FILE + '.tmp';
    fs.writeFileSync(tmp, JSON.stringify(db));
    fs.renameSync(tmp, FILE);
  }

  const sha = s => crypto.createHash('sha256').update(s).digest('hex');
  const byHandle = h => db.accounts.find(a => a.handle === h);
  const room = id => db.rooms.find(r => r.id === id);
  const fail = (status, message, code) => { throw Object.assign(new Error(message), { status, code }); };
  const pub = a => ({ handle: a.handle, name: a.name });
  // at: the place in town they stand at · emoji: their face on the map · buddy: the companion walking with them ({name, emoji})
  const card = a => ({ ...pub(a), bio: a.bio || '', lfg: !!a.lfg, tags: a.tags || [], online: Date.now() - (a.seen || 0) < ONLINE_MS,
    emoji: a.emoji || '', at: a.at || 'square', buddy: a.buddy || null });
  /** A line as players get it: without the text staff removed. */
  const pubMsg = ({ orig, ...m }) => m;
  // Every district of the city has its own talk (room "lobby-<place>"); "lobby" itself is the market square, which everyone hears.
  const isTown = id => id === LOBBY || (typeof id === 'string' && id.startsWith('lobby-') && PLACES.includes(id.slice(6)));
  const lobby = (id = LOBBY) => room(id) || (db.rooms.push({ id, kind: 'lobby', title: id === LOBBY ? 'Lobby' : 'Town chat · ' + id.slice(6), members: [], msgs: [], seq: 0, updated: Date.now() }), room(id));

  function auth(token) {
    if (!token) fail(401, 'Not signed in', 'no_account');
    const h = sha(String(token));
    const a = db.accounts.find(x => x.tokenHash === h);
    if (!a) fail(401, 'Unknown account', 'no_account');
    if (a.banned && a.bannedUntil && Date.now() > a.bannedUntil) { a.banned = false; a.bannedUntil = 0; a.bannedWhy = ''; }
    if (a.banned) fail(403, a.bannedUntil ? `This account is banned until ${new Date(a.bannedUntil).toISOString().slice(0, 16).replace('T', ' ')} UTC` : 'This account was banned for breaking the rules', 'banned');
    a.seen = Date.now();   // presence for the lobby; saved with the next real change
    return a;
  }

  const blocks = (a, b) => (a.blocked || []).includes(b.handle);
  /** Strike 1 warns, muteAfterStrikes mutes for a day, banAfterStrikes bans. */
  function strike(handle, why, by = 'automod') {
    const a = byHandle(handle);
    if (!a) return;
    a.strikes = (a.strikes || 0) + 1;
    a.warning = why || 'Breaking the rules';
    const c = cfg();
    if (a.strikes >= c.banAfterStrikes) { a.banned = true; a.bannedUntil = 0; a.bannedWhy = why; audit(by, 'ban', a.handle, `strike ${a.strikes}: ${why}`); }
    else if (a.strikes >= c.muteAfterStrikes) { a.mutedUntil = Date.now() + DAY; audit(by, 'mute', a.handle, `strike ${a.strikes}, 24 h: ${why}`); }
    else audit(by, 'strike', a.handle, why);
  }
  const muted = a => (a.mutedUntil || 0) > Date.now();
  function removeLine(r, seq) {
    const m = r && r.msgs.find(x => x.seq === seq);
    if (m && !m.removed) { m.orig = m.text; m.text = REMOVED; m.removed = true; }   // staff still see the original and can put it back
  }
  function restoreLine(r, seq, text) {
    const m = r && r.msgs.find(x => x.seq === seq);
    if (m && m.removed) { m.text = m.orig ?? text ?? m.text; delete m.orig; m.removed = false; }
    return m;
  }

  /**
   * "@handle recommended the game to me": once per account and once per phone, only for new accounts. The app of the
   * recommender reads the count (GET me → recommended) and pays out the coins. One's own phone doesn't count.
   */
  function refer(me, handle, device) {
    const x = byHandle(String(handle || '').trim().replace(/^@/, '').toLowerCase());
    if (!device) fail(400, 'Missing X-Velthar-Device header', 'no_device');
    if (me.recommendedBy) fail(409, 'Already said who recommended the game', 'referred');
    if (Date.now() - me.created > REFER_DAYS * DAY) fail(409, 'Only new players can do this', 'too_old');
    if (!x || x.banned) fail(404, 'No player with that handle', 'no_user');
    if (x === me || x.device === device || x.recommendedBy === me.handle) fail(422, 'You cannot recommend the game to yourself', 'self');
    if (db.referred.includes(device)) fail(409, 'This phone has already been counted', 'referred');
    me.recommendedBy = x.handle; x.recommended = (x.recommended || 0) + 1; db.referred.push(device); save();
    return { recommendedBy: x.handle };
  }

  async function register(body, device) {
    const handle = String(body.handle || '').trim().toLowerCase();
    if (!HANDLE.test(handle)) fail(400, 'Handle: 3–20 letters a–z, digits or _', 'bad_handle');
    const name = clean(body.name, 40) || handle;
    if (hardBlock(handle + ' ' + name) || OFFICIAL.test(name)) fail(422, 'Name not allowed', 'rejected');
    if (byHandle(handle) || RESERVED.has(handle)) fail(409, 'Handle already taken', 'taken');
    if ((await moderate(handle + ' / ' + name)).ok === false) fail(422, 'Name not allowed', 'rejected');
    if (byHandle(handle)) fail(409, 'Handle already taken', 'taken');   // taken while the AI looked
    const token = crypto.randomBytes(24).toString('base64url');
    const a = { handle, name, tokenHash: sha(token), created: Date.now(), device: device || '' };
    db.accounts.push(a); save();
    return { ...pub(a), token };
  }

  function summary(r, me) {
    const last = r.msgs.at(-1) || null;
    return { id: r.id, kind: r.kind, public: !!r.public, heroes: r.heroes || {}, title: r.kind === 'dm' ? (r.members.find(m => m !== me) || me) : r.title,
      premise: r.premise || '', members: r.members.map(h => pub(byHandle(h) || { handle: h, name: h })), seq: r.seq, updated: r.updated, last: last && pubMsg(last) };
  }

  function member(a, id) {
    if (isTown(id)) return lobby(id);
    const r = room(id);
    if (r && r.kind === 'adventure' && r.public && !r.members.includes(a.handle)) return r;   // a peek before joining
    if (!r || !r.members.includes(a.handle)) fail(404, 'No such room', 'no_room');
    return r;
  }

  function post(r, from, role, text) {
    r.seq += 1;
    const m = { seq: r.seq, from, name: byHandle(from)?.name || from, role, text, at: Date.now() };
    r.msgs.push(m);
    if (r.msgs.length > KEEP_MSGS) r.msgs.splice(0, r.msgs.length - KEEP_MSGS);
    r.updated = m.at; save();
    return m;
  }

  function dm(a, other) {
    const b = byHandle(String(other || '').toLowerCase());
    if (!b) fail(404, 'No player with that handle', 'no_user');
    if (b.handle === a.handle) fail(400, "That's you", 'self');
    if (blocks(b, a) || b.banned) fail(404, 'No player with that handle', 'no_user');
    const id = 'dm_' + [a.handle, b.handle].sort().join('_');
    let r = room(id);
    if (!r) { r = { id, kind: 'dm', title: '', members: [a.handle, b.handle], msgs: [], seq: 0, updated: Date.now() }; db.rooms.push(r); save(); }
    return summary(r, a.handle);
  }

  function adventure(a, body) {
    const title = clean(body.title, 80);
    if (title.length < 2) fail(400, 'Title missing', 'bad_title');
    const premise = clean(body.premise, 1200);
    if (hardBlock(title + '\n' + premise)) fail(422, 'Not allowed', 'rejected');
    const invites = (Array.isArray(body.invite) ? body.invite : []).map(h => String(h).toLowerCase()).filter(h => h && h !== a.handle);
    const missing = invites.find(h => !byHandle(h) || byHandle(h).banned || blocks(byHandle(h), a));
    if (missing) fail(404, 'No player with the handle ' + missing, 'no_user');
    const r = { id: 'adv_' + crypto.randomBytes(6).toString('base64url'), kind: 'adventure', title, premise, public: !!body.public,
      owner: a.handle, members: [a.handle], msgs: [], seq: 0, updated: Date.now() };
    db.rooms.push(r);
    post(r, a.handle, 'system', `${a.name} started the adventure`);
    for (const h of invites.slice(0, MAX_MEMBERS - 1)) invite(a, r, h);
    return summary(r, a.handle);
  }

  function invite(a, r, handle) {
    if (r.kind !== 'adventure') fail(400, 'Only adventures take invites', 'not_adventure');
    if (!r.members.includes(a.handle)) fail(403, 'Join the adventure first', 'not_member');
    const b = byHandle(String(handle || '').toLowerCase());
    if (!b || blocks(b, a) || b.banned) fail(404, 'No player with that handle', 'no_user');
    if (r.members.includes(b.handle)) return;
    if (r.members.length >= MAX_MEMBERS) fail(400, `At most ${MAX_MEMBERS} players`, 'full');
    r.members.push(b.handle);
    post(r, a.handle, 'system', `${b.name} joined`);
  }

  function say(a, r, body) {
    const text = clean(body.text, MAX_TEXT);
    if (!text) fail(400, 'Empty message', 'empty');
    const role = body.role === 'narrator' && r.kind === 'adventure' ? 'narrator' : 'player';
    if (r.kind === 'adventure' && !r.members.includes(a.handle)) fail(403, 'Join the adventure first', 'not_member');
    if (hardBlock(text)) fail(422, 'Not allowed here (minors, school, coercion)', 'rejected');
    if (muted(a) && role === 'player') fail(403, `You're muted until ${new Date(a.mutedUntil).toISOString().slice(11, 16)} UTC`, 'muted');
    const c = cfg(), low = text.toLowerCase();
    const hit = ws => ws.find(w => w && low.includes(String(w).toLowerCase()));
    if (r.kind === 'lobby' && role === 'player' && c.slowModeSeconds > 0) {
      const wait = c.slowModeSeconds * 1000 - (Date.now() - (lastLobby.get(a.handle) || 0));
      if (wait > 0) fail(429, `Slow mode: wait ${Math.ceil(wait / 1000)} s`, 'slow_mode');
    }
    if (role === 'player' && hit(c.blockedWords)) fail(422, "That word isn't allowed here", 'blocked_word');
    if (r.kind !== 'dm' && /https?:\/\/|www\.|\.(com|net|org|gg|io|ru)\b/i.test(text) && Date.now() - (a.created || 0) < c.newAccountLinkHours * 3_600_000)
      fail(422, "New accounts can't post links yet", 'new_link');
    const mine = (lastLines.get(a.handle) || []).filter(x => Date.now() - x.at < 120_000);
    if (role === 'player' && text.length > 3 && mine.filter(x => x.text === low).length >= 2) fail(429, 'Same message again? Give it a moment', 'spam');
    lastLines.set(a.handle, [...mine, { text: low, at: Date.now() }].slice(-10));
    if (r.kind === 'dm' && r.members.some(h => h !== a.handle && byHandle(h) && blocks(byHandle(h), a))) fail(403, "This player doesn't take messages from you", 'blocked');
    const now = Date.now(), times = (recent.get(a.handle) || []).filter(t => now - t < 60_000);
    if (times.length >= PER_MINUTE) fail(429, 'Slow down a little', 'rate_minute');
    times.push(now); recent.set(a.handle, times);
    if (role === 'narrator' && body.after !== undefined && r.msgs.some(m => m.seq > +body.after && m.role === 'narrator'))
      fail(409, 'Another player\'s narrator was quicker', 'already_narrated');
    const m = post(r, a.handle, role, text);
    if (r.kind === 'lobby') lastLobby.set(a.handle, m.at);
    const flagged = hit(c.flagWords);
    if (flagged || (r.kind === 'lobby' && c.aiScanLobby) || (r.kind === 'adventure' && role === 'player' && c.aiScanAdventures)) autoCheck(r, m, flagged);
    return m;
  }

  function join(a, r) {
    if (r.kind !== 'adventure' || !r.public) fail(403, 'This adventure is invite-only', 'private');
    if (r.members.some(h => byHandle(h) && blocks(byHandle(h), a))) fail(403, 'This adventure is invite-only', 'private');
    if (r.members.includes(a.handle)) return;
    if (r.members.length >= MAX_MEMBERS) fail(400, `At most ${MAX_MEMBERS} players`, 'full');
    r.members.push(a.handle);
    post(r, a.handle, 'system', `${a.name} joined`);
  }

  function leave(a, r) {
    if (r.kind === 'lobby') fail(400, "You can't leave the lobby", 'lobby');
    r.members = r.members.filter(h => h !== a.handle);
    if (!r.members.length) db.rooms = db.rooms.filter(x => x !== r);
    else post(r, a.handle, 'system', `${a.name} left`);
    save();
  }

  function addReport(r, m, by, reason) {
    const context = r.msgs.filter(x => x.seq < m.seq && x.role !== 'system').slice(-4).map(x => `${x.from}: ${x.text}`);
    const rep = { id: crypto.randomBytes(5).toString('hex'), room: r.id, roomKind: r.kind, seq: m.seq, author: m.from, text: m.text, context,
      by, reason: clean(reason, 300), at: Date.now(), status: 'open' };
    db.reports.push(rep);
    if (db.reports.length > 2000) db.reports.splice(0, db.reports.length - 2000);
    return rep;
  }
  /** The AI's verdict on a line: a "no" removes it and strikes its author. */
  function judge(rep, r, v) {
    if (v.ok === false) { rep.status = 'removed'; rep.ai = v.reason || 'AI'; removeLine(r, rep.seq); strike(rep.author, v.reason || 'removed by the AI'); }
    else if (v.ok === true) { rep.status = 'kept'; rep.ai = 'AI: fine'; }
  }
  const pending = new Set();
  /** Automod: judge a fresh line in the background; flagged lines always reach the staff queue. */
  function autoCheck(r, m, flagged) {
    const p = moderate(`${r.kind === 'lobby' ? 'Public lobby' : r.kind} line by ${m.from}: ${m.text}`).then(v => {
      if (v.ok !== false && !flagged) return;
      const rep = addReport(r, m, 'automod', flagged ? 'flag word: ' + flagged : 'AI scan');
      judge(rep, r, v);
      if (flagged && v.ok === true) rep.status = 'open';   // a person still looks at flag-word hits
      save();
    }).catch(() => {}).finally(() => pending.delete(p));
    pending.add(p);
  }

  async function report(a, r, body) {
    const m = r.msgs.find(x => x.seq === +body.seq);
    if (!m || m.role === 'system' || m.role === 'staff' || m.removed) fail(404, 'No such message', 'no_msg');
    if (m.from === a.handle) fail(400, "That's your own message", 'self');
    if (db.reports.some(x => x.room === r.id && x.seq === m.seq && x.by === a.handle)) return { status: 'duplicate' };
    const rep = addReport(r, m, a.handle, body.reason);
    if (body.block) block(a, m.from);
    // Several different players reporting the same person within a day: muted for an hour until staff look.
    const author = byHandle(m.from), reporters = new Set(db.reports.filter(x => x.author === m.from && x.by !== 'automod' && Date.now() - x.at < DAY).map(x => x.by));
    if (author && reporters.size >= cfg().autoMuteReporters && !muted(author)) { author.mutedUntil = Date.now() + 3_600_000; audit('automod', 'mute', author.handle, `${reporters.size} players reported them, 1 h`); }
    save();
    const prompt = (rep.context.length ? 'Earlier lines:\n' + rep.context.join('\n') + '\n\n' : '') + `Reported line by ${m.from}: ${m.text}` + (rep.reason ? `\nReporter says: ${rep.reason}` : '');
    judge(rep, r, await moderate(prompt));
    save();
    return { status: rep.status };
  }

  function unfriend(a, b) {
    a.friends = (a.friends || []).filter(h => h !== b.handle); b.friends = (b.friends || []).filter(h => h !== a.handle);
    a.requests = (a.requests || []).filter(h => h !== b.handle); b.requests = (b.requests || []).filter(h => h !== a.handle);
  }
  /** A friend request; when they already asked you, you are friends at once. */
  function befriend(a, handle) {
    const b = byHandle(String(handle || '').toLowerCase().replace(/^@/, ''));
    if (!b || b === a || b.banned || blocks(b, a)) fail(404, 'No player with that handle', 'no_user');
    if ((a.friends || []).includes(b.handle)) return 'friends';
    if ((a.requests || []).includes(b.handle)) { accept(a, b.handle); return 'friends'; }
    if (!(b.requests || []).includes(a.handle)) b.requests = [...(b.requests || []), a.handle].slice(-100);
    save();
    return 'requested';
  }
  function accept(a, handle) {
    const b = byHandle(handle);
    if (!b || !(a.requests || []).includes(handle)) fail(404, 'No such request', 'no_request');
    unfriend(a, b);
    a.friends = [...(a.friends || []), b.handle]; b.friends = [...(b.friends || []), a.handle];
    save();
  }
  function friendsOf(a) {
    const list = hs => (hs || []).map(byHandle).filter(x => x && !x.banned).map(card);
    return { friends: list(a.friends).sort((x, y) => y.online - x.online), incoming: list(a.requests),
      outgoing: db.accounts.filter(x => (x.requests || []).includes(a.handle)).map(x => x.handle) };
  }

  function block(a, handle) {
    const h = String(handle || '').toLowerCase();
    if (!byHandle(h) || h === a.handle) fail(404, 'No player with that handle', 'no_user');
    unfriend(a, byHandle(h));
    a.blocked = [...new Set([...(a.blocked || []), h])];
    save();
  }

  // ------------------------------------------------------------ staff: the owner (ADMIN_TOKEN), admins and volunteer moderators
  /** The staff member a key belongs to, or null. Keys are random; only their hash is stored. */
  function staffFor(key) {
    if (!key) return null;
    const h = sha(String(key));
    const s = db.staff.find(x => x.keyHash === h && !x.disabled);
    if (s) s.seen = Date.now();
    return s ? { name: s.name, role: s.role } : null;
  }

  function accountView(x) {
    return { ...card(x), created: x.created, seen: x.seen || 0, strikes: x.strikes || 0, warning: x.warning || '', banned: !!x.banned, bannedUntil: x.bannedUntil || 0,
      bannedWhy: x.bannedWhy || '', mutedUntil: muted(x) ? x.mutedUntil : 0, note: x.staffNote || '',
      rooms: db.rooms.filter(r => r.members.includes(x.handle)).length, reports: db.reports.filter(r => r.author === x.handle).length,
      friends: (x.friends || []).length };
  }

  /**
   * Admin center API (parts start after "mp"). [staff] = {name, role}: "mod" handles reports, mutes, bans up to a week and
   * reads everything; "admin" also deletes accounts, bans for good, manages staff and the automod settings.
   */
  async function admin(method, parts, url, readBody, staff) {
    const [a, b, c, d] = parts;
    const adminOnly = () => { if (staff.role !== 'admin') fail(403, 'Admins only', 'admin_only'); };
    const who = staff.name;
    if (a === 'whoami') return [200, staff];
    // Direct messages are private: staff open one only when a line in it was reported.
    const staffRoom = r => { if (r.kind === 'dm' && !db.reports.some(x => x.room === r.id)) fail(403, 'Direct messages open only after a report in them', 'private'); return r; };
    const decorate = r => ({ ...r, authorBanned: !!byHandle(r.author)?.banned, authorMuted: !!byHandle(r.author) && muted(byHandle(r.author)), strikes: byHandle(r.author)?.strikes || 0 });
    // One call for the live desk: the room's new lines, the open queue, who is in town, and the rooms worth a look.
    if (a === 'live' && method === 'GET') {
      const id = url.searchParams.get('room') || LOBBY, after = +url.searchParams.get('after') || 0, now = Date.now();
      const r = isTown(id) ? lobby(id) : room(id);
      if (!r) fail(404, 'No such room');
      staffRoom(r);
      const open = db.reports.filter(x => x.status === 'open');
      const view = x => ({ id: x.id, kind: x.kind, title: x.kind === 'dm' ? x.members.join(' ↔ ') : x.id === LOBBY ? 'Town chat' : x.title, members: x.members.length,
        updated: x.updated, public: !!x.public, open: open.filter(o => o.room === x.id).length });
      const rooms = [lobby(), ...db.rooms.filter(x => x.kind === 'lobby' && x.id !== LOBBY && x.msgs.length), ...db.rooms.filter(x => x.kind === 'adventure').sort((x, y) => y.updated - x.updated).slice(0, 30),
        ...db.rooms.filter(x => x.kind === 'dm' && open.some(o => o.room === x.id))];
      return [200, {
        room: { ...view(r), premise: r.premise || '', memberList: r.members, heroes: r.heroes || {}, slow: cfg().slowModeSeconds },
        msgs: after ? r.msgs.filter(m => m.seq > after) : r.msgs.slice(-150),
        removed: r.msgs.filter(m => m.removed).map(m => m.seq),
        reports: open.slice().reverse().slice(0, 100).map(decorate),
        online: db.accounts.filter(x => !x.banned && now - (x.seen || 0) < ONLINE_MS).sort((x, y) => y.seen - x.seen).slice(0, 150)
          .map(x => ({ ...card(x), strikes: x.strikes || 0, muted: muted(x) })),
        rooms: rooms.map(view),
      }];
    }
    if (a === 'slow' && method === 'POST') {
      const seconds = Math.max(0, Math.min(600, Math.round(+(await readBody()).seconds || 0)));
      db.settings = { ...db.settings, slowModeSeconds: seconds }; audit(who, 'slow mode', '', seconds ? `${seconds} s` : 'off'); save();
      return [200, { slow: seconds }];
    }
    if (a === 'overview' && method === 'GET') {
      const now = Date.now(), today = db.log.filter(l => now - l.at < DAY);
      return [200, {
        accounts: db.accounts.length, online: db.accounts.filter(x => now - (x.seen || 0) < ONLINE_MS).length,
        newToday: db.accounts.filter(x => now - x.created < DAY).length,
        rooms: db.rooms.length, adventures: db.rooms.filter(r => r.kind === 'adventure').length,
        lines24h: db.rooms.reduce((n, r) => n + r.msgs.filter(m => now - m.at < DAY).length, 0),
        openReports: db.reports.filter(r => r.status === 'open').length,
        removedToday: db.reports.filter(r => r.status === 'removed' && now - r.at < DAY).length,
        banned: db.accounts.filter(x => x.banned).length, muted: db.accounts.filter(muted).length,
        actionsToday: today.length, automodToday: today.filter(l => l.by === 'automod').length,
        staffOnline: db.staff.filter(s => now - (s.seen || 0) < 10 * 60_000).map(s => s.name),
      }];
    }
    if (a === 'reports' && !b && method === 'GET') {
      const status = url.searchParams.get('status') || '';
      return [200, { reports: db.reports.filter(r => !status || r.status === status).slice().reverse().slice(0, 200)
        .map(decorate) }];
    }
    if (a === 'reports' && b && ['remove', 'keep'].includes(c) && method === 'POST') {
      const rep = db.reports.find(r => r.id === b);
      if (!rep) fail(404, 'No such report');
      const note = clean((await readBody()).note, 300);
      if (c === 'remove' && rep.status !== 'removed') { removeLine(room(rep.room), rep.seq); strike(rep.author, note || 'removed by staff', who); }
      // A line the AI removed but staff keep comes back, and its strike is taken away.
      if (c === 'keep' && rep.status === 'removed') {
        restoreLine(room(rep.room), rep.seq, rep.text);
        const x = byHandle(rep.author); if (x && x.strikes) x.strikes -= 1;
      }
      rep.status = c === 'remove' ? 'removed' : 'kept'; rep.handledBy = who; rep.handledAt = Date.now();
      audit(who, c === 'remove' ? 'remove' : 'keep', rep.author, note || rep.text.slice(0, 80)); save();
      return [200, rep];
    }
    if (a === 'accounts' && !b && method === 'GET') {
      const q = (url.searchParams.get('q') || '').toLowerCase(), f = url.searchParams.get('filter') || '';
      return [200, { accounts: db.accounts.filter(x => (!q || x.handle.includes(q) || x.name.toLowerCase().includes(q))
        && (f !== 'banned' || x.banned) && (f !== 'muted' || muted(x)) && (f !== 'strikes' || x.strikes > 0)
        && (f !== 'online' || Date.now() - (x.seen || 0) < ONLINE_MS)).slice(-200).reverse().map(accountView) }];
    }
    if (a === 'accounts' && b && !c && method === 'GET') {
      const x = byHandle(b);
      if (!x) fail(404, 'No such account');
      const lines = db.rooms.filter(r => r.kind !== 'dm' || db.reports.some(rep => rep.room === r.id)).flatMap(r => r.msgs.filter(m => m.from === x.handle && m.role === 'player').map(m => ({ room: r.id, kind: r.kind, title: r.kind === 'dm' ? 'DM' : r.title, ...m })))
        .sort((p, q) => q.at - p.at).slice(0, 40);
      return [200, { ...accountView(x), lines, reportsAgainst: db.reports.filter(r => r.author === x.handle).slice(-20).reverse(),
        log: db.log.filter(l => l.target === x.handle).slice(-30).reverse() }];
    }
    if (a === 'accounts' && b && c && method === 'POST') {
      const x = byHandle(b);
      if (!x) fail(404, 'No such account');
      const body = await readBody(), note = clean(body.note, 300);
      if (c === 'ban') {
        const days = Math.max(0, +body.days || 0);
        if (staff.role !== 'admin' && (days === 0 || days > MOD_MAX_BAN_DAYS)) fail(403, `Moderators ban for 1–${MOD_MAX_BAN_DAYS} days`, 'admin_only');
        x.banned = true; x.bannedUntil = days ? Date.now() + days * DAY : 0; x.bannedWhy = note || 'staff';
        audit(who, 'ban', x.handle, (days ? days + ' days' : 'permanent') + (note ? ': ' + note : ''));
      } else if (c === 'unban') { x.banned = false; x.bannedUntil = 0; x.bannedWhy = ''; audit(who, 'unban', x.handle, note); }
      else if (c === 'mute') { const h = Math.min(24 * 30, Math.max(1, +body.hours || 1)); x.mutedUntil = Date.now() + h * 3_600_000; audit(who, 'mute', x.handle, `${h} h` + (note ? ': ' + note : '')); }
      else if (c === 'unmute') { x.mutedUntil = 0; audit(who, 'unmute', x.handle, note); }
      else if (c === 'warn') { x.warning = note || 'Please keep to the rules'; audit(who, 'warn', x.handle, note); }
      else if (c === 'strikes') { x.strikes = 0; audit(who, 'clear strikes', x.handle, note); }
      else if (c === 'note') { x.staffNote = note; audit(who, 'note', x.handle, note); }
      // A bad name, bio or companion name: back to the bare handle.
      else if (c === 'reset') { x.name = x.handle; x.bio = ''; x.buddy = null; x.emoji = ''; audit(who, 'reset profile', x.handle, note); }
      else fail(404, 'Unknown action');
      save();
      return [200, accountView(x)];
    }
    if (a === 'accounts' && b && !c && method === 'DELETE') {
      adminOnly();
      const x = byHandle(b);
      if (!x) fail(404, 'No such account');
      for (const r of db.rooms.filter(r => r.members.includes(x.handle))) leave(x, r);
      db.accounts = db.accounts.filter(y => y !== x); audit(who, 'delete account', x.handle); save();
      return [200, { deleted: x.handle }];
    }
    if (a === 'rooms' && b && !c && method === 'GET') {
      const r = isTown(b) ? lobby(b) : room(b);
      if (!r) fail(404, 'No such room');
      return [200, { ...staffRoom(r), msgs: r.msgs.slice(-100) }];
    }
    // Staff speak in the town chat or an adventure as the town watch.
    if (a === 'rooms' && b && c === 'messages' && !d && method === 'POST') {
      const r = isTown(b) ? lobby(b) : room(b), text = clean((await readBody()).text, MAX_TEXT);
      if (!r || r.kind === 'dm') fail(404, 'No such room');
      if (!text) fail(400, 'Empty message', 'empty');
      const m = post(r, 'staff', 'staff', text); m.name = who;
      audit(who, 'announce', '', `${r.kind === 'lobby' ? 'town chat' : r.title}: ${text.slice(0, 80)}`); save();
      return [201, m];
    }
    if (a === 'rooms' && b && c === 'messages' && d && parts[4] === 'restore' && method === 'POST') {
      const r = isTown(b) ? lobby(b) : room(b), m = r && restoreLine(staffRoom(r), +d);
      if (!m) fail(404, 'No such line');
      audit(who, 'restore', m.from, m.text.slice(0, 80)); save();
      return [200, m];
    }
    if (a === 'rooms' && b && c === 'messages' && d && method === 'DELETE') {
      const r = isTown(b) ? lobby(b) : room(b), m = r && staffRoom(r).msgs.find(x => x.seq === +d);
      if (!m) fail(404, 'No such line');
      const said = m.text;
      removeLine(r, m.seq); audit(who, 'remove', m.from, said.slice(0, 80)); save();
      return [200, { ok: true }];
    }
    if (a === 'log' && method === 'GET') {
      const q = (url.searchParams.get('q') || '').toLowerCase();
      return [200, { log: db.log.filter(l => !q || [l.by, l.action, l.target, l.note].join(' ').toLowerCase().includes(q)).slice(-300).reverse() }];
    }
    if (a === 'settings' && method === 'GET') return [200, cfg()];
    if (a === 'settings' && method === 'PATCH') {
      adminOnly();
      const body = await readBody(), next = { ...cfg() };
      const words = v => (Array.isArray(v) ? v : String(v || '').split(/[\n,]/)).map(w => clean(w, 40).toLowerCase()).filter(Boolean).slice(0, 500);
      if (body.blockedWords !== undefined) next.blockedWords = words(body.blockedWords);
      if (body.flagWords !== undefined) next.flagWords = words(body.flagWords);
      for (const k of ['aiScanLobby', 'aiScanAdventures']) if (body[k] !== undefined) next[k] = !!body[k];
      for (const k of ['newAccountLinkHours', 'autoMuteReporters', 'muteAfterStrikes', 'banAfterStrikes', 'slowModeSeconds']) if (body[k] !== undefined) next[k] = Math.max(0, Math.min(1000, Math.round(+body[k] || 0)));
      db.settings = next; audit(who, 'settings', '', Object.keys(body).join(', ')); save();
      return [200, next];
    }
    if (a === 'staff') {
      adminOnly();
      if (!b && method === 'GET') return [200, { staff: db.staff.map(s => ({ id: s.id, name: s.name, role: s.role, created: s.created, seen: s.seen || 0, disabled: !!s.disabled })) }];
      if (!b && method === 'POST') {
        const body = await readBody(), name = clean(body.name, 40);
        if (!name) fail(400, 'Name missing');
        const key = 'vmod_' + crypto.randomBytes(18).toString('base64url');
        const s = { id: crypto.randomBytes(4).toString('hex'), name, role: body.role === 'admin' ? 'admin' : 'mod', keyHash: sha(key), created: Date.now() };
        db.staff.push(s); audit(who, 'add staff', name, s.role); save();
        return [201, { id: s.id, name, role: s.role, key }];   // the key is shown once
      }
      if (b && method === 'DELETE') {
        const s = db.staff.find(x => x.id === b);
        if (!s) fail(404, 'No such staff member');
        db.staff = db.staff.filter(x => x !== s); audit(who, 'remove staff', s.name); save();
        return [200, { ok: true }];
      }
    }
    fail(404, 'Unknown admin route');
  }

  /** Resolves when every background automod check has finished (tests, shutdown). */
  const idle = () => Promise.all([...pending]);
  /** Router for /v1/mp/…; parts start after "mp". Returns [status, body]; throws {status} on bad input. */
  async function route(method, parts, url, token, readBody, device) {
    const [a, b, c] = parts;
    if (a === 'account' && method === 'POST') return [201, await register(await readBody(), device)];
    if (a === 'users' && b && method === 'GET') {
      const u = byHandle(b.toLowerCase());
      if (!u || u.banned) fail(404, 'No player with that handle', 'no_user');
      return [200, card(u)];
    }
    const me = auth(token);
    if (device && !me.device) { me.device = device; save(); }   // accounts from before recommendations
    if (a === 'me' && b === 'recommended' && method === 'POST') return [200, refer(me, (await readBody()).handle, device)];
    if (a === 'me' && !b && method === 'GET') return [200, { ...card(me), blocked: me.blocked || [], warning: me.warning || '', strikes: me.strikes || 0, mutedUntil: muted(me) ? me.mutedUntil : 0,
      recommended: me.recommended || 0, recommendedBy: me.recommendedBy || '', canRefer: !me.recommendedBy && Date.now() - me.created <= REFER_DAYS * DAY }];
    if (a === 'me' && b === 'warning' && method === 'DELETE') { me.warning = ''; save(); return [200, { ok: true }]; }
    if (a === 'me' && b === 'friends' && !c && method === 'GET') return [200, friendsOf(me)];
    if (a === 'me' && b === 'friends' && !c && method === 'POST') return [200, { status: befriend(me, (await readBody()).handle) }];
    if (a === 'me' && b === 'friends' && c && method === 'POST' && parts[3] === 'accept') { accept(me, c); return [200, friendsOf(me)]; }
    if (a === 'me' && b === 'friends' && c && method === 'POST' && parts[3] === 'decline') { me.requests = (me.requests || []).filter(h => h !== c); save(); return [200, friendsOf(me)]; }
    if (a === 'me' && b === 'friends' && c && method === 'DELETE') { const x = byHandle(c); if (x) unfriend(me, x); save(); return [200, friendsOf(me)]; }
    if (a === 'me' && b === 'block' && method === 'POST') { block(me, (await readBody()).handle); return [200, { blocked: me.blocked }]; }
    if (a === 'me' && b === 'block' && c && method === 'DELETE') { me.blocked = (me.blocked || []).filter(h => h !== c); save(); return [200, { blocked: me.blocked }]; }
    if (a === 'me' && !b && method === 'PATCH') {
      const body = await readBody();
      const name = clean(body.name, 40), bio = clean(body.bio, 160);
      if (name && !hardBlock(name) && !OFFICIAL.test(name)) me.name = name;
      if (body.emoji !== undefined) { const e = clean(body.emoji, 8); me.emoji = NOT_EMOJI.test(e) ? '' : e; }
      if (body.buddy !== undefined) {
        const bn = clean(body.buddy?.name, 30), be = clean(body.buddy?.emoji, 8), low = bn.toLowerCase();
        if (!bn) me.buddy = null;
        else if (hardBlock(bn) || OFFICIAL.test(bn) || cfg().blockedWords.some(w => w && low.includes(w))) fail(422, 'Name not allowed', 'rejected');
        else me.buddy = { name: bn, emoji: NOT_EMOJI.test(be) ? '' : be };
      }
      if (body.bio !== undefined && !hardBlock(bio)) me.bio = bio;
      if (body.lfg !== undefined) me.lfg = !!body.lfg;
      if (Array.isArray(body.tags)) me.tags = body.tags.map(t => clean(t, 24).toLowerCase()).filter(Boolean).slice(0, 12);
      save();
      return [200, card(me)];
    }
    if (a === 'me' && !b && method === 'DELETE') {
      for (const r of db.rooms.filter(r => r.members.includes(me.handle))) leave(me, r);
      db.accounts = db.accounts.filter(x => x !== me); save();
      return [200, { ok: true }];
    }
    if (a === 'lobby' && !b && method === 'GET') {
      const at = url.searchParams.get('at');
      if (at && /^[a-z]{2,12}$/.test(at)) me.at = at;   // where they walked to; everyone sees it
      const blockedMe = x => blocks(x, me) || blocks(me, x);
      const here = me.at || 'square', friend = x => (me.friends || []).includes(x.handle);
      const all = db.accounts.filter(x => !x.banned && x !== me && !blockedMe(x) && Date.now() - (x.seen || 0) < ONLINE_MS);
      const places = {};
      for (const x of [me, ...all]) places[x.at || 'square'] = (places[x.at || 'square'] || 0) + 1;
      // A full town still sends a light answer: those near you and your friends first, then who looks for a group.
      const players = all.sort((x, y) => ((y.at || 'square') === here) - ((x.at || 'square') === here) || friend(y) - friend(x) || (y.lfg - x.lfg) || (y.seen - x.seen))
        .slice(0, MAX_TOWN).map(card);
      const open = db.rooms.filter(r => r.kind === 'adventure' && r.public && r.members.length < MAX_MEMBERS && !r.members.includes(me.handle))
        .sort((x, y) => y.updated - x.updated).slice(0, 50).map(r => summary(r, me.handle));
      return [200, { me: card(me), players, places, adventures: open, online: all.length + 1, requests: (me.requests || []).length }];
    }
    if (a === 'rooms' && !b && method === 'GET')
      return [200, { rooms: db.rooms.filter(r => r.members.includes(me.handle)).sort((x, y) => y.updated - x.updated).map(r => summary(r, me.handle)) }];
    if (a === 'dm' && b && method === 'POST') return [200, dm(me, b)];
    if (a === 'adventures' && !b && method === 'POST') return [201, adventure(me, await readBody())];
    if (a === 'rooms' && b) {
      const r = member(me, b);
      if (!c && method === 'GET') {
        const after = +url.searchParams.get('after') || 0;
        return [200, { room: summary(r, me.handle), msgs: r.msgs.filter(m => m.seq > after).map(pubMsg) }];
      }
      if (c === 'messages' && method === 'POST') return [201, say(me, r, await readBody())];
      if (c === 'invite' && method === 'POST') { invite(me, r, (await readBody()).handle); return [200, summary(r, me.handle)]; }
      if (c === 'leave' && method === 'POST') { leave(me, r); return [200, { ok: true }]; }
      if (c === 'join' && method === 'POST') { join(me, r); return [200, summary(r, me.handle)]; }
      if (c === 'hero' && method === 'POST') {
        if (r.kind !== 'adventure' || !r.members.includes(me.handle)) fail(403, 'Join the adventure first', 'not_member');
        const hero = clean((await readBody()).hero, 300);
        if (hardBlock(hero)) fail(422, 'Not allowed here (minors, school, coercion)', 'rejected');
        r.heroes = { ...(r.heroes || {}), [me.handle]: hero }; save();
        return [200, summary(r, me.handle)];
      }
      if (c === 'report' && method === 'POST') return [200, await report(me, r, await readBody())];
    }
    fail(404, 'Not found');
  }

  const counts = () => ({ accounts: db.accounts.length, online: db.accounts.filter(x => Date.now() - (x.seen || 0) < ONLINE_MS).length });
  return { route, admin, counts, staffFor, idle, flush, audit: (...a) => { audit(...a); save(); } };
}

module.exports = { createMultiplayer };
