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
