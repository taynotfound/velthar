# Velthar – AI companions & text RPG for Android

**English** · [Deutsch](README.de.md)

Velthar is an Android app (Kotlin, Jetpack Compose, Material 3 Expressive). Its AI companions live a life of their own. You chat with them, go on adventures together and build relationships. You see your town from above or walk through it in 3D, drop by at people's homes and travel to other villages. A narrator runs text adventures across ten worlds, with dice, cutscenes, heists and crime evenings. The app remembers what happened: milestones, gifts, favourite moments, and what your companions got up to while you were away.

- **Free to play:** by default the app's own Velthar server answers. Other providers, or a model running on the phone, are optional.
- **Private:** saves live only on your device. The server neither stores nor logs chats.
- Overall concept, principles and idea backlog: [CONCEPT.md](CONCEPT.md). Server: [server/README.md](server/README.md).

**[Download the latest version](https://github.com/taynotfound/velthar/releases/latest)** (APK, under "Assets", Android 8 or newer) and install it yourself (allow "unknown sources"). `nightly` = last build of `main`. After that, updates come through the update button in the app.

## What it looks like

The UI is built around the picture of a town at dusk. Lantern amber marks everything you can do, moss green means life on the map, and crimson is reserved for you and the hearts. Portraits are windows into the world, and stories look like book pages. Light and dark mode both work.

| Your town | Walk through it | Drop by | Feasts |
|---|---|---|---|
| <img src="docs/screenshots/en/home.webp" width="200" alt="The home town from above: every companion has a house"> | <img src="docs/screenshots/en/street.webp" width="200" alt="The same town in 3D, walking beside Brandt"> | <img src="docs/screenshots/en/room.webp" width="200" alt="Talking to Erishti in her house in front of the fire"> | <img src="docs/screenshots/en/feast.webp" width="200" alt="A village at night with garlands, snow and fireworks"> |
| **Chat** | **Video call** | **Companions & pets** | **Werewolf by the fire** |
| <img src="docs/screenshots/en/chat.webp" width="200" alt="Chat with Erishti"> | <img src="docs/screenshots/en/call.webp" width="200" alt="Brandt picks up in the tavern"> | <img src="docs/screenshots/en/companions.webp" width="200" alt="List of companions, each followed by their pet"> | <img src="docs/screenshots/en/werewolf.webp" width="200" alt="The village argues about who the wolf is"> |
| **Text adventures** | **Cutscenes** | **Step into the page** | **The big job** |
| <img src="docs/screenshots/en/stories.webp" width="200" alt="Stories shown as book covers"> | <img src="docs/screenshots/en/film.webp" width="200" alt="A close-up of Erishti with a subtitle"> | <img src="docs/screenshots/en/inside.webp" width="200" alt="The scene of the adventure in 3D, on the bridge of a starship"> | <img src="docs/screenshots/en/coup.webp" width="200" alt="A burglary under way: the page, dice odds and who helps"> |
| **The case: suspects** | **The case: pinboard** | **Life book** | **Taverns** |
| <img src="docs/screenshots/en/case-people.webp" width="200" alt="Five suspects of a crime evening"> | <img src="docs/screenshots/en/case-board.webp" width="200" alt="Red threads between clues and faces"> | <img src="docs/screenshots/en/lifebook.webp" width="200" alt="A month in the life book, with invented numbers"> | <img src="docs/screenshots/en/tavern.webp" width="200" alt="Inside a village tavern in 3D"> |

---

## Contents

- [What it looks like](#what-it-looks-like)
- [What you can do](#what-you-can-do)
- [Boundaries & safety](#boundaries--safety)
- [AI: server, providers, on-device models](#ai-server-providers-on-device-models)
- [Notifications](#notifications)
- [Project layout](#project-layout)
- [Build & test](#build--test)
- [Release & CI](#release--ci)
- [Deliberately left out](#deliberately-left-out)
- [Licence & credits](#licence--credits)

---

## What you can do

### Companions
- **12 templates** from Velthar (e.g. rune mistress Erishti, hunter Brandt, smuggler Mirlande, nibble-sprite Pim, contract demon Berenike). On top of those, up to **4 characters of your own** per save: from a template, from a blank page, or from an idea the AI fleshes out.
- **Companion wizard** in 7 steps: looks with a live avatar, base tone (tender, cheeky, cool, dominant …) with fine-tuning, everyday life, relationship to you, voice and backstory.
- **Relationships with weight:** affection (hearts) rises and falls with what you do. Without a bond, a character turns down unasked-for advances. Milestones, secrets and gifts end up in the **Chronicle**.
- **Favourite moments:** long-press a message and pick "Remember as favourite moment". It shows up in the Chronicle, and the character brings it up later.
- **Show a photo:** the camera in the input line sends a picture from your gallery; the character looks at it, reacts and remembers it. It is described by Claude through the Velthar server, which doesn't store it. Hidden data such as the place is removed on the phone.
- **Inner thoughts** (💭, collapsible), an inventory with trading and gifts, music and the characters' own songs, read-aloud with their own voice, voice input.
- **Natural voices**: ten voices with real intonation run offline on the phone ([Pocket TTS](https://github.com/kyutai-labs/pocket-tts), small or big; Supertonic for Russian and Japanese). Optional online voices by Google Gemini, Fish Audio and HeyGen, or with your own Gemini key, and ElevenLabs through your OpenRouter key.
- **Community:** share your characters, find other people's (trending, popular, new). Every character is checked before it is published.
- **Pets move in, too:** a character with an animal brings it along as a companion of its own, with a chat and a heart.

### A life of their own & the map
- Every character has a fixed **daily routine**: work, going out, sleep, meeting friends. The **map** shows live where everyone is. There are three maps: Velthar (border town), Halvern (the city) and Aschezeit (settlement).
- **Friendships among themselves (`game/Bonds.kt`):** when two companions' paths cross on the map, their bond grows. Similar, warm characters become friends; opposites cool off or become rivals. Friends tell each other what they know about you ("Liadan told me you hate ships"). Every character knows its friends and rivals and can talk about them; the character card lists them under **Friendships**. Rule-based, no extra AI call.
- **Overheard:** when two companions meet, a helper call writes their short conversation (4–6 lines, in character). It shows on the home screen under "Among them", and both remember it, so they can bring it up with you. At most one every six hours.
- **Drama:** a companion gets pointed about it when you spend a lot of time with someone it can't stand, defends its friends when you talk badly about them, and bristles when a rival comes up.
- **The Velthar Gazette:** the week in town on the home screen – new friendships and falling-outs, who was seen together, overheard talks, adventures, and what people say about you. Put together from stored data; once a day the narrator turns the notes into a lead story.
- **Play a scene somewhere** ("we're on the ship") and the character shows up there on the map, not at its scheduled place.
- **"Things happened without you":** if you were away for a while, companions tell you what they did, small everyday sins included (snacked, fibbed, overslept).
- **Group chats pop up:** when two companions happen to be at the same place, the home screen says "They're together right now – join them". The group has its own dynamic: they tease and gossip. It breaks up when their schedules part, and disappears after two days without a visit.
- **Campfire:** a group chat with several companions, on demand.

### Stories
- **32 scenarios in 9 worlds**: Velthar (dark fantasy / steampunk), Carmesin – City of Masks (adults only), Halvern, Aschezeit, a free world and more. Filter by genre (horror, romance, humour …) and world.
- A **narrator** plays turn by turn: narration, three options to tap (or write your own), and a state with place, time, health, gold, inventory, quests, reputation and factions.
- **Who comes along?** Companions decide by bond and taste whether they join. On the road, **"Signal the crew"** (menu ⋮) calls everyone to you; whether and how fast each one follows is up to them.
- **Pre-generated villages** with families, merchants, guards, secrets and quests, so not every merchant sells everything and the narrator forgets nothing.
- **Villages and cities you can visit:** the town hall holds the map. Walk into a village or the city of another world, step into its buildings, and meet people who follow the time of day. Looking around is free and needs no AI. Traders sell their goods for coins. You can talk to everyone grown-up; whoever needs help turns into a text adventure at a tap, or gives you a small errand: carry a parcel, ask a question, get hold of something. Take one of your companions along: they walk beside you, comment on the places in their own voice and play along in the scenes. Whoever appeared in your adventure recognises you afterwards.
- **Third person:** one button takes you from the map into the streets: the same town in 3D. Walk with your thumb, turn the camera, talk to people and enter houses, which are 3D inside too: wardrobe, chest and bookshelf can be used. Market, lake, forest, gate and other open-air places are 3D as well, and people have bodies, clothes and hair that suit their job or description. Realistic light with mist, glow and reflections – or another **world skin** for coins: hand-drawn anime, pixel art or the toy look of the first prototype. Outside it snows in winter, leaves turn in autumn, and lanterns mirror in the wet stones when it rains.
- **Life book:** If you like, a companion keeps a book about your real days. Tell it in a few words, take photos of receipts, confirm every entry. It becomes a household book, a map of your people and a chapter about your month. The book lives only on your phone; notes, receipt photos and monthly numbers go to the AI to be read.
- **Training diary:** A gentle plan in the life book that asks how it went and learns from the answers. What hurts gets a rest, and the AI never hears about it.
- **Feasts:** Every place with a square celebrates once a week, with garlands, music, fireworks at night and a rumour that turns into a text adventure.
- **Dice in the adventures:** Risky choices show the skill they take and your chance. The app rolls a d20, your skill counts, and the narrator has to tell exactly that outcome, from triumph to fumble. In adventures with friends everyone sees your die fall. Can be switched off per menu.
- **Adventures that end:** From the last act on you can bring a story to its end: an epilogue, a nickname earned, a sticker, and companions who remember it in your chats. A sequel picks up what stayed open.
- **The case:** an evening of crime. Question five suspects, search the house, tie red threads and accuse; who did it changes.
- **The big job:** plan a burglary over the blueprint with your crew and pull it off before the alarm goes.
- **Photo mode**: strike a pose with your companion in the 3D world and keep the picture as a card with place and date.
- **Kitchen and goals in the life book:** Dishes from what your receipts say is at home, strict about allergies and diet, a shopping list with your own last prices, and goals your companion turns into small steps.
- **Stickers:** Random sticker packs with your companions, owls, cats, dragons and dice, drawn on the phone. If you like, every roll goes straight to the gallery or opens in WhatsApp or Telegram. What you live through – levels, streaks, new friendships, places visited – becomes a dated sticker in your album by itself.
- **Walk around:** your figure walks through town and rooms, to houses and to people. Above every story a painted scene shows the place, hour and weather, and pictures of special moments can appear by themselves.
- **Stable quests:** existing goals are carried over word for word, not rephrased every turn.
- **Recap** after a break, import a chat into a story, export a save, start over.
- **Skills** per world (max. Lv 30, something new every 5 levels) from story actions and **lessons** (e.g. Italian, 4/5 correct = +1 level).

### Everyday app life
- **Home screen:** greeting, coins, free messages, level, streak, "continue", groups that popped up, daily questions. **Pip** the owl explains whatever you tap.
- **Daily questions** (+20 coins): one about you, one about the game world. Every other day the first one is a profile question you haven't answered yet, so the first start needs only 8 short pages. Answers feed into every character.
- **Learn languages by talking:** write "Teach me Italian" to a companion (also Spanish, French, Russian, Japanese, German; in the German app English too). They weave real sentences from [Tatoeba](https://tatoeba.org) into your scene, with a word-for-word translation after Vera F. Birkenbihl below. Every sentence returns just before you would forget it, and mistakes get corrected.
- **Free messages:** every day anew; the server works out how many (40 to 100) from the credit left, real costs and the number of players. They can't be bought.
- **Coins:** for buildings, traders' goods and looks of the 3D world. Coins come from logging in, recommending the game (+50), streaks, daily questions, lessons and gifts from companions. There is no real money.
- **Multiple saves** (Profile → Saves; deleting asks first), PIN lock, German/English, an alarm clock with a companion's voice.

### Images
- **Portraits and scene pictures** are painted offline on the phone: Stable Diffusion 1.5 via MediaPipe (GPU). The model is a one-time 2.1 GB download and needs about 8 GB of RAM.
- Prompts always include "adult" and "clothed". Gallery under World → Pictures & memories.

## Boundaries & safety

- **Traffic light & safeword:** in any chat, write 🟢/green (keep going), 🟡/yellow (slow down, check in) or 🔴/red (stop now). You can set your own safeword.
- **Filters** (System → Filters): age rating, violence, blood, insults, crossover, closeness slider. Hard limits always apply, whatever the settings: no minors, no coercion.
- **Consent applies to the character too:** without a bond it turns down advances, and after a no it doesn't push.
- **Jailbreak-proof:** characters stay in role. Live tests check boundaries, logic, flirting and romance whenever the prompt changes (see [Build & test](#build--test)).

## AI: server, providers, on-device models

### Velthar server (default)
Works without any setup. Keys live only on the server (`server/`, Node 22, no dependencies). It uses the free OpenRouter models. If they're slow or used up, **Gemini** steps in after a few seconds, then **Pollinations**. There are daily limits per device, and chats are never stored. The server also runs the library (books as background knowledge for characters), community characters and app updates.

### Other providers (System → AI providers)

| Provider | Cost | Setup |
|---|---|---|
| **Velthar server** | free, daily limit | nothing |
| **OpenRouter** | free with `:free` models | key at openrouter.ai/keys |
| **Google Gemini** | free tier with limits | key at aistudio.google.com/apikey |
| **Groq** | free tier with limits | key at console.groq.com/keys |
| **Your own server** | free | Ollama / LM Studio on your Wi-Fi (`http://<PC-IP>:11434/v1`) |
| **Claude** | API credit | key at console.anthropic.com |
| **On the phone** | free, offline | download a model once (see below) |

You set the order. A provider that fails or hits its limit is skipped: for 5 minutes after a rate limit (429), for 1 hour after a wrong key.

### On-device models (LiteRT-LM)
On first start the app checks RAM, storage and 64-bit ARM and suggests a model:

| RAM | Model | Job on the phone |
|---|---|---|
| < 4 GB | – | cloud only |
| ~4 GB | Qwen 3.5 0.8B (1 GB) | summaries, memories |
| ~6 GB | Qwen 3.5 2B (2.1 GB) | + helpers (character generator, lessons …) |
| ≥ 8 GB | Gemma 4 E2B (2.6 GB) | + main replies, optional |

Before downloading, the app asks about the network: Wi-Fi only, mobile too, or later. The download runs in the background and resumes after interruptions.

### Efficiency

<img src="docs/graphs/prompt-size.png" width="640" alt="Line chart: characters sent per reply. Sending the whole chat grows linearly to about 121 thousand characters at 300 messages; Velthar stays between about 19 and 23 thousand.">

- **Task routing:** main replies go to the cloud. Summaries and helpers run on the phone where possible.
- **Rolling summary:** each request carries a summary plus the last 10 messages, so it stays small however long the chat gets.
- **Long-term memory by search (`ai/Recall.kt`):** before each reply the phone searches everything that is no longer sent: older chat turns, memories and the companion's own life. The 2–3 best-fitting moments go along as a note, with a time label ("3 weeks ago"). Mention the ship today, and Erishti remembers your brother drowned. The search runs offline in a few milliseconds: BM25 with German stemming. Only words that appear in at most a tenth of the chat count, so "tavern" doesn't trigger something every time. On top of that, a meaning search (`ai/Embeddings.kt`) finds paraphrases: "boat" also finds the turn about the ship. The Velthar server turns texts into vectors (Gemini embeddings, 768 numbers); the phone caches them, so each old message is sent only once. It only runs while the Velthar server is switched on, and the word search keeps working offline. Group chats and stories use the same memory.
- **Compact prompt:** the fixed part of the companion prompt stays under 13,000 characters. A test fails if it grows. State is sent only as changes. Claude caches the fixed part.
- **Library by search instead of in the prompt:** when a message asks for knowledge ("What do you know about runes?"), the server finds the best passages (BM25, then whole words) and Claude picks at most two that really answer it. Small talk and actions trigger no search.

## Notifications

| Kind | When |
|---|---|
| 🦉 Daily questions | once a day at the time you choose, only if unanswered |
| 💌 Companions | after 2 days of silence someone gets in touch, in character |
| 💬 Replies | a reply arrives while the app is in the background |
| ⏰ Alarm | a companion wakes you up |
| 📱 AI model | on-device model finished downloading |

Each kind can be turned off on its own. Checks run via WorkManager and survive reboots.

## Project layout

```
app/src/main/java/app/velthar/
├── AppViewModel.kt      game logic: chats, stories, coins, daily login, AI queue, saving
├── MainActivity.kt      navigation (Home · Companions · Stories), screen stack
├── ai/                  prompts, pipeline (outline → author → style → check), providers, parser, router, Recall
├── data/                models, templates, worlds, Store (JSON file on the device)
├── game/                Life (daily routine & map), Bonds (friendships), Away, Skills, village generator, Morality
├── notify/              WorkManager jobs, alarms, notifications
└── ui/                  Compose screens (Home, Companion, Story, LifeMap, Chronicle …); Theme.kt + World.kt = colours, type, shared building blocks
tools/                   Builds the language courses and textbooks (sources, check against Tatoeba)
server/                  Velthar API (Node 22): AI proxy, library, community, updates, Telegram library bot
```

## Build & test

```bash
# Android SDK (platforms;android-37.0, build-tools;36.0.0) · Gradle 9, AGP 9.5, Kotlin 2.4
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # ~230 unit tests + screenshots (Roborazzi)
```

**Live tests of the role-play AI** against the real server: boundaries, logic, flirting, romance, jailbreaks, long-term memory. They don't run in CI because they cost quota. Reports land in `app/build/live-ai/`.

```bash
./gradlew testDebugUnitTest -Pvelthar.liveAi --tests "app.velthar.ai.RpAiTest"
```

**Server:**

```bash
cd server && npm test            # real server against mock OpenRouter/Gemini/Pollinations/Telegram
```

## Release & CI

`.github/workflows/android.yml` builds on release commits (`vX.Y.Z …` on `main`) and on demand ("Run workflow"), runs the unit tests and signs the APK. The key comes from the secrets `VELTHAR_KEYSTORE_B64` and `VELTHAR_KEYSTORE_PASSWORD`, so updates install over the old version.

- Every build of `main` also replaces the **nightly** pre-release. Ordinary pushes don't build; the tests run locally before each push.
- If the commit message starts with `vX.X.X` (e.g. `v0.26.0 Favourite moments`), a full release with that tag is created.

## Deliberately left out

- **Real money:** coins are purely in-game currency. No purchases, no subscriptions, no ads.
- **Videos, video calls:** not planned. Only the phone paints pictures, offline.
- **Data collection:** personal things, like politics in characters or your daily-question answers, stay local and serve only the game.
- **Manipulative mechanics:** for example a mascot that exploits old chats to pull you back. Missing a streak costs nothing; one missed day per week doesn't count.

## Licence & credits

The source can be read here, but no licence to copy, change or redistribute it is granted: all rights reserved. Pictures, voices, models, fonts and sentences by others keep their own licences, listed in [CREDITS.md](CREDITS.md).

Found a security problem? See [SECURITY.md](SECURITY.md).
