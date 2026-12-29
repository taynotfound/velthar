# Velthar API

Backend for the app, running on the panel as server **velthar-api** (node *blackwater*, port **2521**, public as `https://velthar-api.taymaerz.de`). No dependencies, Node 22+.

## What it does
- **AI proxy** – `POST /v1/chat/completions` (OpenAI format). The OpenRouter key stays on the server; the app sends `model: "velthar"` (main replies) or `"velthar-helper"` (summaries, tags), requests with `modalities: ["image"]` use `IMAGE_MODEL`. With `FREE_ONLY=1` (default) only free models are ever used (`openrouter/free`, `*:free`). When OpenRouter fails or its free quota is used up, text requests go to Gemini's free tier (`GEMINI_API_KEY`). Models that refuse "reasoning off" are retried with hidden reasoning. Per-device daily limits (`X-Velthar-Device`, a random install id, stored only hashed), per-IP limit per minute, prompt size cap, `max_tokens` cap. Chat content is never logged or stored.
- **Embeddings** – `POST /v1/embeddings` `{input: [up to 100 strings]}` for the app's memory search. Uses Gemini's `EMBED_MODEL` (default `gemini-embedding-001`) with `GEMINI_API_KEY`, cuts vectors to `EMBED_DIM` (768) and re-normalises them. Per-device daily limit `DAILY_EMBED_LIMIT`; texts are not stored.
- **Read-aloud voices** (`speech.js`) – `POST /v1/speech` `{text, voice: "f1"…"m5", lang, style?, provider?}` streams 16-bit mono sound (`audio/L16; rate=…`). Asks Gemini's voice models first, then the free Fish Audio and HeyGen models on OpenRouter (`FREE_ONLY` applies); one that fails or is out of quota rests for a minute up to an hour. `GET /v1/speech` lists the providers. Fish Audio copies our own offline voices from `voices/*.mp3`. Texts are neither logged nor stored. Without a free provider it answers 503 and the app speaks offline.
- **Voice models for the phone** – `GET /v1/app/voice/<file>` serves `data/voices/` with range support. Files over the panel's 100 MB upload limit lie there in pieces (`<file>.p0`, `.p1`, …). They are built with `tools/voices/`; sizes and checksums are in the app (`assets/voices.json`).
- **App updates** – `GET /v1/app/latest` (newest GitHub release: version, notes, size, APK path) and `GET /v1/app/apk/<tag>` (the APK, fetched from GitHub once and then served from `data/apk/`, newest three kept). This needs `GITHUB_TOKEN` in `.env`: a fine-grained token with read-only **Contents** access to the repo. Without it both answer 503 and the app says updates aren't set up.
- **Free messages** (`pace.js`) – `GET /v1/limits` → `{free}`: messages per player today, between `FREE_MESSAGES_MIN` (40) and `FREE_MESSAGES_MAX` (1000, the most the app accepts, so in practice the budget decides). Up to 100 come first; beyond that, messages and extras share what is left half and half. The credit left (`CLAUDE_BUDGET_USD`) is spread over the days until it renews (30 while that day is unknown), at most `CLAUDE_DAILY_USD` a day; after that the free models answer. The day's share is divided by the measured cost per reply and the players of the last 7 days (+25 %, at least 5), with two paid replies per message.
- **Love scenes** – requests with `no_claude: true` (the app sends it while a grown-up player has the level "Sensual" switched on) never reach Claude, neither for replies nor for summaries; the free chain answers.
- **Explicit scenes** – off for everybody. A player asks in the app and gets a code; the owner sees the original ID in person and approves the code on `/tech` (stored: hashed device, given name, dates; nothing from the ID). Only then `explicit: true` is accepted, answered by `EXPLICIT_MODEL` at `EXPLICIT_HOSTS` alone and never by the usual chain, up to `EXPLICIT_DAILY_USD` a day of OpenRouter credit.
- **Extras** – what is left of the day's budget once all free messages are set aside pays for: `CLAUDE_STORY_MODEL` (default Claude Sonnet 5.6) for requests with `model: "velthar-story"`, Claude for helper jobs (`CLAUDE_HELPERS`), and photos. When it is used up, stories and helpers go on with the models they had before. A free message is never taken away for an extra.
- **Photos** – `POST /v1/look` `{image: base64 JPEG, lang}` → `{text}`: Claude describes the picture so a companion can react to it. Nothing is stored; people are never identified; `DAILY_PHOTO_LIMIT` (20) per device.
- **Library use** – `/tech` counts the replies that were given a passage and those in which it shows (at least two longer words of the passage that stand nowhere else in the prompt; an estimate).
- **Tech page** (`tech.html`) – `/tech` shows messages in and out, tokens, cost, forecast, free messages and players. It opens with `TECH_PASSWORD` or `ADMIN_TOKEN` (eight wrong tries a minute per address). The day the credit renews is set there; on that day the spending starts at zero again. Numbers are kept for 35 days in `data/pace.json`, without ids.
- **Recommending** – `GET /get` leads to the newest APK. A new account (first 14 days, once per phone) names who sent it with `POST /v1/mp/me/recommended {handle}`; `GET /v1/mp/me` → `recommended` is the count from which the app pays the coins.
- **Library** – books the companions and the story narrator can draw on. Public read API (rate-limited per IP):
  - `GET /v1/library` – all books (title, author, tags, licence, number of passages)
  - `GET /v1/library/search?q=…&limit=4[&book=<id>&tag=…&lang=de]` – best passages (BM25, at most two per book). Without `strict=0`, `book` or `tag` it is an AI about to answer (`said` = the player's own words): only a question is looked up, and Claude picks at most two passages that answer it, often none
  - `GET /v1/library/books/<id>` – details and table of contents; `GET /v1/library/books/<id>/<n>?count=3` – read from passage n
  - The app searches with the player's message before each reply and puts the best matches (score ≥ 4) into the prompt as background; players can switch it off under World → Library.
  - Only the admin adds books (stored in `data/library/`):
    ```
    # public domain, straight from Project Gutenberg (by search or book number)
    curl -X POST -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
      -d '{"gutenberg":{"search":"Knigge Umgang mit Menschen","tags":["umgang"]}}' https://velthar-api.taymaerz.de/v1/admin/library
    # your own text (you need the rights to it)
    curl -X POST -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
      -d '{"title":"…","author":"…","tags":["…"],"license":"…","text":"…"}' https://velthar-api.taymaerz.de/v1/admin/library
    curl -X DELETE -H "Authorization: Bearer $ADMIN_TOKEN" https://velthar-api.taymaerz.de/v1/admin/library/<id>
    ```
  - Books tagged `sprachkurs` are language textbooks. Automatic chat searches (`strict`) skip them; lessons ask for them by tag (`lehrbuch-italienisch`, …). `tools/books/shelf.json` lists them, `tools/books/shelf.js` builds the files for `data/library/` (upload, then restart).
- **Community characters** – publish, list (`sort=hot|top|new`, `q=`, `mature=1`), get, portrait, like, report, delete (owner or admin).
  - Hard limits checked by rule first (minors, school settings, coercion) – no setting changes them.
  - Then an AI check (real persons, hate, spam, …). With a verdict "ok" it goes live; without AI it waits for an admin.
  - `HIDE_AFTER_REPORTS` reports hide a character until an admin looks at it.
  - Own photos are never uploaded by the app (could show real people); only preset or AI-painted portraits.

## Library bot (Telegram)
`telegram.js` – a bot that takes a link or a file and shelves the text. Runs inside this server (no second panel server, no npm packages), long-polling the Bot API.

- **Config:** `TELEGRAM_BOT_TOKEN` (from @BotFather) in `.env`, then restart. Without a token the bot stays off; `/health` shows `"bot": true` when it is running.
- **Mehrere Chats:** any number of chats and groups work side by side – each is checked on its own, and the shelf is shared.
  - `TELEGRAM_OWNER_ID` (one or more chat ids, comma-separated) names the owner; chats in `TELEGRAM_CHAT_IDS` are allowed from the start and are owners too. With neither set, the first chat that writes becomes owner, so the token alone is enough to begin.
  - The owner approves live in Telegram, no restart: `/chats` (👑 owner · ✅ allowed · ⏳ waiting · 🚫 blocked, with name and last message), `/allow <chat-id>`, `/deny <chat-id>`, and `/allow` without an id approves the chat it is sent in. Approvals live in `data/telegram.json` and survive restarts; chats from `.env` can only be removed there.
  - When a new chat writes, every owner gets a message with the id and the matching `/allow` line. `GET /v1/admin/telegram` lists the same chats over HTTP (`allowed`, `denied`, `owner`).
  - **Gruppen:** add the bot, then send `/allow` in the group (group ids are negative). With BotFather's default privacy mode a bot only receives commands and replies – run `/setprivacy` → *Disable* for the bot if plain links pasted in the group should arrive, or reply to the bot with the link.
- **Was es kann:** files in the chat – PDF, EPUB, DOCX, ODT, FB2, RTF, TXT, HTML, ZIP with texts (up to 20 MB, Telegram's limit for bots; several sent as an album land on one board) – and links: `archive.org/details|download|stream/<id>`, `openlibrary.org/works|books/…` (resolved to its archive.org scan), `gutenberg.org/ebooks/<n>`, Wikipedia, any HTML page or file URL. Links hidden behind text count too. Hashtags become tags (`#massage #geschichte`). MOBI/AZW and old `.doc` get a clear "convert it" answer.
- **archive.org-Ausleihe:** lending-only books ("Borrow for 1 hour/14 days") are copy-protected on purpose; the bot does not copy them. It answers with buttons for free editions of the same work it finds on Project Gutenberg and archive.org (public, not in `inlibrary`/`printdisabled`) – one tap imports one. `/finde <Titel>` runs the same search directly.
- **Viele Links:** up to 60 links per message (more → it says so). Every import of every chat goes through one queue (max. 200 waiting), one at a time, with a 5-minute limit per item; between two imports the HTTP server gets a turn. Something already on the shelf from the same source is skipped (⏭) instead of read again. Above `BOT_MAX_RSS_MB` (default 820 of the 1 GB box) an import waits briefly and then fails with "Server ist gerade voll" instead of freezing the container.
- **Live-Nachricht:** one message per request, edited while it works (about every 1.5 s, flood-limit safe, 429 `retry_after` is waited out): a headline with a bar, `3/12 fertig`, elapsed time and ✅/⏭/❌ counts; one line per item (🕓 waiting with "n vor dir", ⏳ running with the current step – `lade buch.pdf · ▰▰▰▰▱▱▱▱▱▱ 38% · 3.2 MB/8.4 MB`, `lese PDF · Seite 180/640` –, ✅ title, passages and author, ❌ the reason in plain words). A ⏹ Abbrechen button stops the rest; the bot reacts 👀 to your message while it works and 👍/🤷 when done. A single new book gets buttons: 📖 Leseprobe, 📄 Als Datei (the shelved text back as .txt), 🗑 Entfernen (owner or the chat that added it).
- **Befehle:** `/suche <Wörter>` (in the shelf, with `/buch_<id>` links), `/neu` (last added), `/buch_<id>` (details + buttons), `/finde <Titel>` (free books online), `/status` (shelf, queue, memory), `/stop` (cancel this chat's imports), `/help`.
- **Grenzen:** no Scribd (paywalled), no video/social links, no internal addresses, and a PDF whose fonts have no character table is refused ("PDF-Text nicht lesbar") instead of shelving glyph soup. Scans without a text layer are refused too.
- **Rights:** the bot cannot know them. It stores `Herkunft: <url> (Rechte nicht geprüft)` as the licence, and archive.org/Gutenberg/Wikipedia get their real licence.
- **Index:** adding a book appends to the search index (milliseconds) instead of rebuilding it; postings are flat number arrays, about a third less memory than before. Removed or replaced books are compacted away once they make up a quarter of the index.

## Setup on the panel
1. `.env` next to `server.js` (see `.env.example`): set `OPENROUTER_API_KEY` – until then `/health` says `"ai": false` and the app falls back to its other providers.
2. `ADMIN_TOKEN` is already set to a random value in the live `.env`.
3. Restart the server after changing `.env`.

## Admin (moderation)
```
curl -H "Authorization: Bearer $ADMIN_TOKEN" https://velthar-api.taymaerz.de/v1/admin/queue
curl -X POST -H "Authorization: Bearer $ADMIN_TOKEN" https://velthar-api.taymaerz.de/v1/admin/characters/<id>/approve   # or /hide
curl -X DELETE -H "Authorization: Bearer $ADMIN_TOKEN" https://velthar-api.taymaerz.de/v1/characters/<id>
```

## Multiplayer (`/v1/mp`, multiplayer.js)
Accounts are a handle plus a random secret token (header `X-Velthar-Account`), no e-mail. Players get a public lobby chat,
direct messages, friends (requests, accept, decline), blocks, and adventures for up to 6 players (invite-only or open in the
lobby). The AI narrator runs in each player's app on their own AI quota; the server only keeps the lines and lets one narrator
line through per turn (`after`, else 409 `already_narrated`). Rooms are polled while open; there are no push notifications.
Limits: `DAILY_ACCOUNT_LIMIT` new accounts per IP and day (default 5), `MP_PER_MINUTE_LIMIT` requests per IP and minute (300).

## Admin center
Open `https://velthar-api.taymaerz.de/admin` and paste `ADMIN_TOKEN` (owner) or a staff key.
- **Staff:** admins create keys for volunteers (role `mod`) or other admins; a key is shown once and stops working when removed.
  Mods handle reports, warn, mute and ban for 1–7 days. Admins also ban for good, delete accounts, change automod and manage staff.
- **Reports:** every report is judged by the AI at once (remove + strike, keep, or left open for a person). Staff can remove,
  keep, or restore a line the AI removed (the strike goes too).
- **Players:** search, filter (muted, banned, strikes), a page per player with recent lines, reports, history and a staff note.
- **Automod:** blocked words (never posted), flag words (posted, queued), AI scan of every lobby line (on by default) and of
  adventure lines, no links from accounts younger than N hours, repeat-spam check, 1 h mute when 3 different players report
  someone in a day. Strikes: 1 warns, 2 mute for a day, 3 ban (all adjustable).
- **Audit log:** every staff and automod action, searchable. Data is in `data/multiplayer.json`.

## Deploying a change
Upload `server.js`, `speech.js`, `voices/`, `library.js`, `multiplayer.js` and `admin.html` (panel file manager or the client API `files/write`) and restart. Data lives in `data/` (characters.json, portraits/) – keep it in backups.

## Tests
`npm test` – runs the real server against a mock OpenRouter.
