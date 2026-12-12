# Velthar API

Backend for the app, running on the panel as server **velthar-api** (node *blackwater*, port **2521**, public as `https://velthar-api.taymaerz.de`). No dependencies, Node 22+.

## What it does
- **AI proxy** – `POST /v1/chat/completions` (OpenAI format). The OpenRouter key stays on the server; the app sends `model: "velthar"` (main replies) or `"velthar-helper"` (summaries, tags), requests with `modalities: ["image"]` use `IMAGE_MODEL`. With `FREE_ONLY=1` (default) only free models are ever used (`openrouter/free`, `*:free`). When OpenRouter fails or its free quota is used up, text requests go to Gemini's free tier (`GEMINI_API_KEY`). Models that refuse "reasoning off" are retried with hidden reasoning. Per-device daily limits (`X-Velthar-Device`, a random install id, stored only hashed), per-IP limit per minute, prompt size cap, `max_tokens` cap. Chat content is never logged or stored.
- **App updates** – `GET /v1/app/latest` (newest GitHub release: version, notes, size, APK path) and `GET /v1/app/apk/<tag>` (the APK, fetched from GitHub once and then served from `data/apk/`, newest three kept). The repo is private, so this needs `GITHUB_TOKEN` in `.env`: a fine-grained token with read-only **Contents** access to the repo. Without it both answer 503 and the app says updates aren't set up.
- **Library** – books the companions and the story narrator can draw on. Public read API (rate-limited per IP):
  - `GET /v1/library` – all books (title, author, tags, licence, number of passages)
  - `GET /v1/library/search?q=…&limit=4[&book=<id>&tag=…&lang=de]` – best passages (BM25, at most two per book)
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
- **Was es kann:** `archive.org/details/<id>` (free texts only, lending items are refused), `gutenberg.org/ebooks/<n>`, Wikipedia articles, any HTML page, and direct PDF/EPUB/DOCX/TXT URLs – plus files you upload in the chat (up to 19 MB). Hashtags in the message become tags (`#massage #geschichte`). `/status` shows the shelf count.
- **Mehrere Links:** up to 10 links in one message, one after the other (the shelf index is rebuilt per book, so imports queue instead of racing).
- **Fortschritt:** instead of one silent "Hole …", the bot edits a single message while it works – for one link as well as for ten. It shows `2/5 fertig` (or `Hole den Link …` for a single one), a line per link (⏳ waiting/running, ✅ title and passages, ❌ reason), and the current step with real numbers: `lade buch.pdf · ▰▰▰▰▱▱▱▱▱▱ 38% · 3.2 MB/8.4 MB`, `lese PDF · ▰▰▱▱▱▱▱▱▱▱ 21% · Seite 180/640`, `sortiere ins Regal …`. Silent stretches show an elapsed counter from 5 s on (`… · 24 s`). Edits are throttled to about one per 1.2 s per chat, so Telegram's flood limit is never hit and several chats can import at once. A queued import says how many are ahead of it.
- **Grenzen:** no Scribd (paywalled), no video/social links, and a PDF whose fonts have no character table is refused ("PDF-Text nicht lesbar") instead of shelving glyph soup – send an EPUB/TXT instead. Scans without a text layer are refused too.
- **Rights:** the bot cannot know them. It stores `Herkunft: <url> (Rechte nicht geprüft)` as the licence, and archive.org/Gutenberg/Wikipedia get their real licence. Adding a book rebuilds the full index, so one import at a time.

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

## Deploying a change
Upload `server.js` (panel file manager or the client API `files/write`) and restart. Data lives in `data/` (characters.json, portraits/) – keep it in backups.

## Tests
`npm test` – runs the real server against a mock OpenRouter.
