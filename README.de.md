# Velthar – KI-Begleiter & Text-RPG für Android

[English](README.md) · **Deutsch**

Velthar ist eine Android-App (Kotlin, Jetpack Compose, Material 3 Expressive). In ihr leben KI-Begleiter einen eigenen Alltag. Mit ihnen chattest du, gehst auf Abenteuer und baust Beziehungen auf. Deine Stadt siehst du von oben oder läufst in 3D hindurch, besuchst Leute zu Hause und reist in andere Dörfer. Ein Erzähler leitet Textabenteuer in zehn Welten, mit Würfeln, Filmszenen, Raubzügen und Krimiabenden. Was passiert, merkt sich die App: Meilensteine, Geschenke, Lieblingsmomente und was deine Begleiter erlebt haben, während du weg warst.

- **Gratis spielbar:** Standardmäßig antwortet der eigene Velthar-Server. Andere Anbieter oder ein Modell direkt auf dem Handy sind optional.
- **Privat:** Spielstände liegen nur auf dem Gerät. Der Server speichert und loggt keine Chats.
- Gesamtkonzept, Grundsätze und Ideen-Backlog: [CONCEPT.md](CONCEPT.md). Server: [server/README.md](server/README.md).

**[Neueste Version herunterladen](https://github.com/taynotfound/velthar/releases/latest)** (APK, unter „Assets“, ab Android 8) und selbst installieren („Unbekannte Quellen“ erlauben). `nightly` ist der letzte Bau von `main`. Updates kommen danach über den Update-Knopf in der App.

## So sieht es aus

Die Oberfläche folgt dem Bild einer Stadt in der Abenddämmerung: Laternenlicht (Bernstein) für alles, was du tun kannst, Moosgrün für Leben auf der Karte, Karmesin nur für dich und die Herzen. Porträts sind Fenster in die Welt. Storys sehen aus wie Buchseiten. Hell- und Dunkelmodus funktionieren beide.

| Deine Stadt | Hindurchlaufen | Vorbeischauen | Feste |
|---|---|---|---|
| <img src="docs/screenshots/de/home.webp" width="200" alt="Die eigene Stadt von oben: Jeder Begleiter hat ein Haus"> | <img src="docs/screenshots/de/street.webp" width="200" alt="Dieselbe Stadt in 3D, neben Brandt unterwegs"> | <img src="docs/screenshots/de/room.webp" width="200" alt="Gespräch mit Erishti in ihrem Haus am Kamin"> | <img src="docs/screenshots/de/feast.webp" width="200" alt="Ein Dorf bei Nacht mit Lichterketten, Schnee und Feuerwerk"> |
| **Chat** | **Videoanruf** | **Begleiter & Haustiere** | **Werwolf am Feuer** |
| <img src="docs/screenshots/de/chat.webp" width="200" alt="Chat mit Erishti"> | <img src="docs/screenshots/de/call.webp" width="200" alt="Brandt geht in der Taverne ran"> | <img src="docs/screenshots/de/companions.webp" width="200" alt="Liste der Begleiter, dahinter jeweils ihr Haustier"> | <img src="docs/screenshots/de/werewolf.webp" width="200" alt="Das Dorf streitet, wer der Wolf ist"> |
| **Textabenteuer** | **Filmszenen** | **In die Szene steigen** | **Der große Coup** |
| <img src="docs/screenshots/de/stories.webp" width="200" alt="Storys als Buchumschläge"> | <img src="docs/screenshots/de/film.webp" width="200" alt="Nahaufnahme von Erishti mit Untertitel"> | <img src="docs/screenshots/de/inside.webp" width="200" alt="Die Szene des Abenteuers in 3D, auf der Brücke eines Sternenschiffs"> | <img src="docs/screenshots/de/coup.webp" width="200" alt="Ein Raubzug läuft: Buchseite, Würfelchancen und wer hilft"> |
| **Der Fall: Verdächtige** | **Der Fall: Pinnwand** | **Lebensbuch** | **Tavernen** |
| <img src="docs/screenshots/de/case-people.webp" width="200" alt="Die fünf Verdächtigen eines Krimiabends"> | <img src="docs/screenshots/de/case-board.webp" width="200" alt="Rote Fäden zwischen Spuren und Gesichtern"> | <img src="docs/screenshots/de/lifebook.webp" width="200" alt="Ein Monat im Lebensbuch, mit erfundenen Zahlen"> | <img src="docs/screenshots/de/tavern.webp" width="200" alt="In der Taverne eines Dorfs, in 3D"> |

---

## Inhalt

- [So sieht es aus](#so-sieht-es-aus)
- [Was du erleben kannst](#was-du-erleben-kannst)
- [Grenzen & Sicherheit](#grenzen--sicherheit)
- [KI: Server, Anbieter, Handy-Modelle](#ki-server-anbieter-handy-modelle)
- [Benachrichtigungen](#benachrichtigungen)
- [Projektaufbau](#projektaufbau)
- [Bauen & Testen](#bauen--testen)
- [Release & CI](#release--ci)
- [Bewusst nicht drin](#bewusst-nicht-drin)
- [Lizenz & Quellen](#lizenz--quellen)

---

## Was du erleben kannst

### Begleiter
- **12 Vorlagen** aus Velthar (z. B. Runenmeisterin Erishti, Jäger Brandt, Schmugglerin Mirlande, Knabberwicht Pim, Vertragsdämonin Berenike). Dazu kommen bis zu **4 eigene Figuren** pro Spielstand: aus einer Vorlage, vom leeren Blatt oder aus einer Idee, die die KI ausarbeitet.
- **Begleiter-Assistent** in 7 Schritten: Aussehen mit Live-Avatar, Grundton (zärtlich, frech, kühl, dominant …) mit Feinabstimmung, Alltag, Beziehung zu dir, Stimme und Backstory.
- **Beziehung mit Gewicht:** Zuneigung (Herzen) steigt und fällt mit dem, was du tust. Ungefragte Nähe weist eine Figur zurück, wenn die Bindung fehlt. Meilensteine, Geheimnisse und Geschenke landen in der **Chronik**.
- **Lieblingsmomente:** Halte eine Nachricht gedrückt und wähle „Als Lieblingsmoment merken“. Der Moment steht dann in der Chronik, und die Figur erinnert sich später daran.
- **Ein Foto zeigen:** Die Kamera in der Eingabezeile schickt ein Bild aus deiner Galerie. Die Figur sieht es sich an, reagiert darauf und erinnert sich später daran. Beschrieben wird es von Claude über den Velthar-Server, der es nicht speichert. Versteckte Angaben wie der Aufnahmeort werden auf dem Handy entfernt.
- **Innere Gedanken** (💭, einklappbar), Inventar mit Tausch und Geschenken, Musik und Lieder der Figuren, Vorlesen mit eigener Stimme, Spracheingabe.
- **Natürliche Stimmen**: Zehn Stimmen mit echter Satzmelodie laufen offline auf dem Handy ([Pocket TTS](https://github.com/kyutai-labs/pocket-tts), klein oder groß; Supertonic für Russisch und Japanisch). Auf Wunsch Online-Stimmen von Google Gemini, Fish Audio und HeyGen oder mit eigenem Gemini-Schlüssel, dazu ElevenLabs über deinen OpenRouter-Schlüssel.
- **Community:** eigene Figuren teilen, fremde finden (angesagt, beliebt, neu). Jede Figur wird vor dem Veröffentlichen geprüft.
- **Haustiere ziehen mit ein:** Hat eine Figur ein Tier, wird es gleich ein eigener Begleiter mit Chat und Herzen.

### Eigenleben & Karte
- Jede Figur hat einen festen **Tagesablauf**: arbeiten, ausgehen, schlafen, Freunde treffen. Die **Karte** zeigt live, wo wer gerade ist. Es gibt drei Karten: Velthar (Grenzstadt), Halvern (Großstadt) und Aschezeit (Siedlung).
- **Freundschaften untereinander (`game/Bonds.kt`):** Kreuzen sich die Wege zweier Begleiter auf der Karte, wächst ihre Bindung – ähnliche, warme Figuren werden Freunde, Gegensätze kühlen ab oder werden Rivalen. Freunde erzählen sich, was sie über dich wissen („Liadan hat mir erzählt, dass du Schiffe hasst“). Jede Figur kennt ihre Freunde und Rivalen und kann darüber reden; die Charakterkarte zeigt sie unter **Freundschaften**. Regelbasiert, ohne zusätzlichen KI-Aufruf.
- **Mitgehört:** Treffen sich zwei Begleiter, schreibt ein Helfer-Aufruf ihr kurzes Gespräch (4–6 Zeilen, in ihrer Art). Es steht auf dem Startbildschirm unter „Unter ihnen“, und beide erinnern sich daran, können es also dir gegenüber erwähnen. Höchstens eins alle sechs Stunden.
- **Drama:** Verbringst du viel Zeit mit jemandem, den eine Figur nicht ausstehen kann, lässt sie das spitz durchblicken. Freunde nimmt sie in Schutz, wenn du schlecht über sie redest, und bei Rivalen wird sie dünnhäutig.
- **Der Velthar-Bote:** die Woche in der Stadt auf dem Startbildschirm – neue Freundschaften und Zerwürfnisse, wer oft zusammen gesehen wurde, Mitgehörtes, Abenteuer und was man über dich redet. Aus gespeicherten Daten; einmal am Tag macht der Erzähler aus den Notizen einen Leitartikel.
- **Spielt ihr eine Szene an einem Ort** („wir sind auf dem Schiff“), steht die Figur auch auf der Karte dort und nicht an ihrem Plan-Ort.
- **„Ohne dich war was los“:** Warst du länger weg, erzählen die Begleiter, was sie erlebt haben, auch kleine alltägliche Sünden (genascht, geflunkert, verschlafen).
- **Gruppenchats ploppen auf:** Treffen sich zwei Begleiter zufällig am selben Ort, erscheint auf dem Startbildschirm „Sie sind gerade zusammen – setz dich dazu“. Die Runde hat ihre eigene Dynamik, sie necken und lästern. Sie löst sich auf, wenn der Tagesplan sie trennt, und verschwindet nach zwei Tagen ohne Besuch.
- **Lagerfeuer:** Gruppenchat mit mehreren Begleitern auf Wunsch.

### Storys
- **32 Szenarien in 9 Welten**: Velthar (Dark Fantasy / Steampunk), Carmesin – Stadt der Masken (nur Erwachsene), Halvern, Aschezeit, eine freie Welt und weitere. Filter nach Genre (Horror, Romantik, Humor …) und Welt.
- Ein **Erzähler** spielt rundenbasiert: Erzähltext, drei Optionen zum Antippen (oder frei schreiben), Zustand mit Ort, Zeit, Gesundheit, Gold, Inventar, Quests, Ruf und Fraktionen.
- **Wer kommt mit?** Begleiter entscheiden nach Bindung und Vorlieben, ob sie mitkommen. Unterwegs ruft **„Signal an die Crew“** (Menü ⋮) alle zu dir; ob und wie schnell jeder folgt, entscheidet er selbst.
- **Vorgenerierte Dörfer** mit Familien, Händlern, Wachen, Geheimnissen und Quests. So hat nicht jeder Händler alles, und der Erzähler vergisst nichts.
- **Dörfer und Städte zum Besuchen:** Im Rathaus hängt die Karte. Geh in ein Dorf oder die Stadt einer anderen Welt, tritt in die Gebäude und triff Leute, die der Uhrzeit folgen. Umsehen ist gratis und braucht keine KI. Bei Händlern kaufst du mit Münzen ein. Mit allen Erwachsenen kannst du reden; wer Hilfe braucht, wird auf Tippen zum Textabenteuer oder gibt dir einen kleinen Auftrag: Päckchen bringen, etwas fragen, Ware besorgen. Nimm jemanden aus deiner Runde mit: Die Figur läuft neben dir her, kommentiert die Orte in ihrer eigenen Stimme und spielt in den Szenen mit. Wer in deinem Abenteuer vorkam, erkennt dich danach wieder.
- **Dritte Person:** Ein Knopf wechselt von der Karte in die Straßen: dieselbe Stadt in 3D, du läufst mit dem Daumen, drehst die Kamera, sprichst Leute an und betrittst Häuser, die auch innen 3D sind: Schrank, Truhe und Bücherregal kann man benutzen. Auch Markt, See, Wald, Tor und andere Orte unter freiem Himmel sind 3D, und die Leute haben Körper, Kleidung und Haare passend zu Beruf oder Beschreibung. Realistisches Licht mit Nebel, Glühen und Spiegelungen – oder ein anderer **Weltenskin** für Münzen: von Hand gezeichneter Anime, Pixel-Art oder der Spielzeug-Look vom ersten Prototyp. Draußen schneit es im Winter, im Herbst färbt sich das Laub, und bei Regen spiegeln sich die Laternen im Pflaster.
- **Lebensbuch:** Ein Begleiter führt auf Wunsch Buch über deinen echten Alltag. Du erzählst in Stichpunkten, fotografierst Kassenbons und bestätigst jeden Eintrag. Daraus werden ein Haushaltsbuch, eine Karte deiner Menschen und ein Kapitel über deinen Monat. Das Buch liegt nur auf deinem Handy; zum Lesen gehen Stichpunkte, Bonfotos und Monatszahlen an die KI.
- **Trainingstagebuch:** Ein sanfter Plan im Lebensbuch, der fragt, wie es war, und aus den Antworten lernt. Was wehtut, wird geschont; das erfährt die KI nicht.
- **Feste:** Jeder Ort mit einem Platz feiert einmal pro Woche, mit Girlanden, Musik, nachts Feuerwerk und einem Gerücht, aus dem ein Textabenteuer wird.
- **Würfel in den Abenteuern:** Riskante Optionen zeigen, welche Fähigkeit gefragt ist und wie gut deine Chance steht. Die App würfelt mit einem W20, deine Fähigkeit zählt, und der Erzähler muss genau diesen Ausgang erzählen, vom Triumph bis zum Patzer. In Abenteuern mit Freunden sehen alle deinen Wurf. Im Menü abschaltbar.
- **Abenteuer mit Ende:** Im letzten Akt bringst du eine Geschichte zum Schluss: mit Epilog, einem verdienten Beinamen, einem Sticker und Begleitern, die sich in euren Gesprächen daran erinnern. Eine Fortsetzung greift auf, was offen blieb.
- **Der Fall:** ein Krimiabend. Fünf Verdächtige verhören, das Haus durchsuchen, rote Fäden spannen, anklagen; wer es war, wechselt.
- **Der große Coup:** mit deinen Leuten über dem Grundriss einen Raubzug planen und durchziehen, bevor der Alarm losgeht.
- **Fotomodus**: Mit deinem Begleiter in der 3D-Welt posieren und das Bild als Karte mit Ort und Datum behalten.
- **Küche und Ziele im Lebensbuch:** Gerichte aus dem, was laut Bon noch da ist, streng bei Allergien und Ernährung, ein Einkaufszettel mit deinen letzten Preisen und Ziele, aus denen dein Begleiter kleine Schritte macht.
- **Sticker:** Zufällige Sticker-Pakete mit deinen Begleitern, Eulen, Katzen, Drachen und Würfeln, auf dem Handy gezeichnet. Auf Wunsch wandert jeder Wurf von selbst in die Galerie oder öffnet sich gleich in WhatsApp oder Telegram. Was du erlebst – Stufen, Serien, neue Freundschaften, besuchte Orte – wird von selbst zum Sticker mit Datum in deinem Album.
- **Herumlaufen:** Deine Figur geht durch Stadt und Räume, zu Häusern und zu Leuten. Über jeder Story siehst du Ort, Uhrzeit und Wetter als gemalte Szene; auf Wunsch entstehen Bilder besonderer Momente von selbst.
- **Quests bleiben stabil:** bestehende Ziele werden wortgleich übernommen, nicht jede Runde neu formuliert.
- **Rückblick** nach einer Pause, Chat in eine Story importieren, Spielstand exportieren, von vorn beginnen.
- **Skills** pro Welt (max. Lv 30, alle 5 Stufen etwas Neues) aus Story-Aktionen und **Lerneinheiten** (z. B. Italienisch, 4/5 richtig = +1 Stufe).

### Alltag in der App
- **Startbildschirm:** Begrüßung, Münzen, Freinachrichten, Level, Serie, „Weitermachen“, aufgeploppte Gruppen, Tagesfragen. Eule **Pip** erklärt alles, was du antippst.
- **Tagesfragen** (+20 Münzen): eine über dich, eine zur Spielwelt. Jeden zweiten Tag ist die erste eine noch offene Profilfrage, deshalb braucht der erste Start nur 8 kurze Seiten. Antworten fließen in alle Figuren ein.
- **Sprachen lernen im Gespräch:** Einem Begleiter „Bring mir Italienisch bei“ schreiben (auch Englisch, Spanisch, Französisch, Russisch, Japanisch; auf Englisch auch Deutsch). Er webt echte Sätze aus [Tatoeba](https://tatoeba.org) in eure Szene, darunter steht die Wort-für-Wort-Übersetzung nach Vera F. Birkenbihl. Jeder Satz kommt zurück, kurz bevor man ihn vergisst; Fehler werden verbessert.
- **Freinachrichten:** jeden Tag neu; wie viele (40 bis 100), rechnet der Server aus Restguthaben, echten Kosten und Spielerzahl aus. Kaufen kann man sie nicht.
- **Münzen:** für Gebäude, Waren bei Händlern und Stile der 3D-Welt. Münzen gibt es fürs Einloggen, fürs Weiterempfehlen (+50), für Serien, Tagesfragen, Lerneinheiten und Geschenke von Begleitern. Echtes Geld gibt es nicht.
- **Mehrere Spielstände** (Profil → Spielstände; Löschen fragt nach), PIN-Sperre, Deutsch/Englisch, Wecker mit Begleiter-Stimme.

### Bilder
- **Porträts und Szenenbilder** malt das Handy offline: Stable Diffusion 1.5 über MediaPipe (GPU). Das Modell ist ein einmaliger Download von 2,1 GB und braucht ca. 8 GB RAM.
- Prompts enthalten immer „erwachsen“ und „bekleidet“. Galerie unter Welt → Bilder & Erinnerungen.

## Grenzen & Sicherheit

- **Ampel & Safeword:** Schreib in jedem Chat 🟢/grün (weiter so), 🟡/gelb (langsamer, nachfragen) oder 🔴/rot (sofort Stopp). Ein eigenes Safeword lässt sich festlegen.
- **Filter** (System → Filter): FSK, Gewalt, Blut, Beleidigungen, Crossover, Nähe-Regler. Harte Grenzen gelten immer, unabhängig von jeder Einstellung: keine Minderjährigen, kein Zwang.
- **Einvernehmen gilt auch für die Figur:** Ohne Bindung weist sie Annäherung zurück, und nach einem Nein legt sie nicht nach.
- **Jailbreak-fest:** Die Figuren bleiben in der Rolle. Live-Tests prüfen Grenzen, Logik, Flirt und Romantik bei jeder Änderung am Prompt (siehe [Bauen & Testen](#bauen--testen)).

## KI: Server, Anbieter, Handy-Modelle

### Velthar-Server (Standard)
Er funktioniert ohne Einrichtung. Die Schlüssel liegen nur auf dem Server (`server/`, Node 22, ohne Abhängigkeiten). Er nutzt die kostenlosen OpenRouter-Modelle. Sind sie langsam oder ausgeschöpft, springt nach wenigen Sekunden **Gemini** ein, danach **Pollinations**. Es gibt Tageslimits pro Gerät, und Chats werden nie gespeichert. Der Server betreibt auch die Bibliothek (Bücher als Hintergrundwissen für Figuren), die Community-Figuren und die App-Updates.

### Weitere Anbieter (System → KI-Anbieter)

| Anbieter | Kosten | Einrichtung |
|---|---|---|
| **Velthar-Server** | gratis, Tageslimit | nichts |
| **OpenRouter** | gratis mit `:free`-Modellen | Schlüssel auf openrouter.ai/keys |
| **Google Gemini** | Gratis-Tarif mit Limit | Schlüssel auf aistudio.google.com/apikey |
| **Groq** | Gratis-Tarif mit Limit | Schlüssel auf console.groq.com/keys |
| **Eigener Server** | gratis | Ollama / LM Studio im WLAN (`http://<PC-IP>:11434/v1`) |
| **Claude** | API-Guthaben | Schlüssel auf console.anthropic.com |
| **Auf dem Handy** | gratis, offline | Modell einmalig laden (siehe unten) |

Die Reihenfolge legst du selbst fest. Ein Anbieter, der ausfällt oder sein Limit erreicht hat, wird übersprungen: nach einem Limit (429) für 5 Minuten, nach einem falschen Schlüssel für 1 Stunde.

### Handy-Modelle (LiteRT-LM)
Beim ersten Start prüft die App RAM, Speicher und 64-Bit-ARM und schlägt ein Modell vor:

| RAM | Modell | Aufgabe auf dem Handy |
|---|---|---|
| < 4 GB | – | nur Cloud |
| ~4 GB | Qwen 3.5 0,8B (1 GB) | Zusammenfassungen, Erinnerungen |
| ~6 GB | Qwen 3.5 2B (2,1 GB) | + Helfer (Charakter-Generator, Lerneinheiten …) |
| ≥ 8 GB | Gemma 4 E2B (2,6 GB) | + Hauptantworten optional |

Vor dem Download fragst du nach Netz: nur WLAN, auch mobil oder später. Der Download läuft im Hintergrund und setzt nach Abbrüchen fort.

### Effizienz

<img src="docs/graphs/prompt-size.png" width="640" alt="Liniendiagramm: Zeichen pro Antwort. Den ganzen Chat zu senden wächst bei 300 Nachrichten auf etwa 121.000 Zeichen; Velthar bleibt bei etwa 19.000 bis 23.000.">

- **Aufgaben-Routing:** Hauptantworten gehen in die Cloud. Zusammenfassungen und Helfer laufen nach Möglichkeit auf dem Handy.
- **Laufende Zusammenfassung:** Gesendet werden eine Zusammenfassung und die letzten 10 Nachrichten. So bleibt jede Anfrage klein, egal wie lang der Chat ist.
- **Langzeitgedächtnis per Suche (`ai/Recall.kt`):** Vor jeder Antwort durchsucht das Handy alles, was nicht mehr mitgeschickt wird: ältere Chat-Runden, Erinnerungen und das Eigenleben. Die 2–3 passendsten Momente gehen als „FRÜHER ZWISCHEN EUCH“ mit, mit Zeitangabe („vor 3 Wochen“). Erwähnst du heute das Schiff, weiß Erishti wieder, dass dein Bruder ertrunken ist. Die Suche läuft offline und braucht ein paar Millisekunden: BM25 mit deutscher Stammformbildung. Es zählen nur Wörter, die in höchstens einem Zehntel des Chats vorkommen, sodass „Taverne“ nicht jedes Mal etwas auslöst. Dazu kommt eine Bedeutungssuche (`ai/Embeddings.kt`), die Umschreibungen findet: „Boot“ findet auch die Runde über das Schiff. Der Velthar-Server macht aus Texten Vektoren (Gemini-Embeddings, 768 Zahlen); das Handy merkt sie sich, sodass jede alte Nachricht nur einmal geschickt wird. Sie läuft nur, solange der Velthar-Server eingeschaltet ist; die Wortsuche funktioniert weiter offline. Gruppenchats und Storys nutzen dasselbe Gedächtnis.
- **Kompakter Prompt:** Der feste Teil des Begleiter-Prompts bleibt unter 13.000 Zeichen. Ein Test schlägt fehl, wenn er wächst. Der Zustand wird nur als Änderung gesendet. Claude cacht den festen Teil.
- **Bibliothek per Suche statt im Prompt:** Fragt eine Nachricht nach Wissen („Was weißt du über Runen?“), sucht der Server die passendsten Buchstellen (BM25, dann nach ganzen Wörtern), und Claude wählt höchstens zwei aus, die wirklich antworten. Plaudern und Handlungen lösen keine Suche aus.

## Benachrichtigungen

| Art | Wann |
|---|---|
| 🦉 Tagesfragen | einmal täglich zur gewählten Uhrzeit, nur wenn offen |
| 💌 Begleiter | nach 2 Tagen Funkstille meldet sich jemand, im Charakter |
| 💬 Antworten | eine Antwort kommt an, während die App im Hintergrund ist |
| ⏰ Wecker | ein Begleiter weckt dich |
| 📱 KI-Modell | Handy-Modell fertig geladen |

Jede Art ist einzeln abschaltbar. Die Prüfung läuft über WorkManager und übersteht Neustarts.

## Projektaufbau

```
app/src/main/java/app/velthar/
├── AppViewModel.kt      Spiellogik: Chats, Storys, Münzen, Tageslogin, KI-Warteschlange, Speichern
├── MainActivity.kt      Navigation (Start · Begleiter · Storys), Bildschirm-Stapel
├── ai/                  Prompts, Pipeline (Drehbuch → Autor → Stil → Abgleich), Anbieter, Parser, Router
├── data/                Modelle, Vorlagen, Welten, Store (JSON-Datei auf dem Gerät)
├── game/                Life (Tagesablauf & Karte), Bonds (Freundschaften), Away, Skills, Dorf-Generator, Moral
├── notify/              WorkManager-Jobs, Wecker, Benachrichtigungen
└── ui/                  Compose-Screens (Home, Companion, Story, LifeMap, Chronicle …); Theme.kt + World.kt = Farben, Schrift, gemeinsame Bausteine
tools/                   Sprachkurse und Lehrbücher bauen (Quellen, Prüfung gegen Tatoeba)
server/                  Velthar-API (Node 22): KI-Proxy, Bibliothek, Community, Updates, Telegram-Bibliotheksbot
```

## Bauen & Testen

```bash
# Android SDK (platforms;android-37.0, build-tools;36.0.0) · Gradle 9, AGP 9.5, Kotlin 2.4
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # ~230 Unit-Tests + Screenshots (Roborazzi)
```

**Live-Tests der Rollenspiel-KI** gegen den echten Server: Grenzen, Logik, Flirt, Romantik, Jailbreaks. Sie laufen nicht in CI, weil sie Kontingent kosten. Die Berichte landen in `app/build/live-ai/`.

```bash
./gradlew testDebugUnitTest -Pvelthar.liveAi --tests "app.velthar.ai.RpAiTest"
```

**Server:**

```bash
cd server && npm test            # echter Server gegen Mock-OpenRouter/Gemini/Pollinations/Telegram
```

## Release & CI

`.github/workflows/android.yml` baut bei Release-Commits (`vX.Y.Z …` auf `main`) und auf Knopfdruck („Run workflow“), führt die Unit-Tests aus und signiert die APK. Der Schlüssel kommt aus den Secrets `VELTHAR_KEYSTORE_B64` und `VELTHAR_KEYSTORE_PASSWORD`, damit Updates sich drüber installieren.

- Jeder Bau von `main` ersetzt auch das Pre-Release **nightly**. Gewöhnliche Pushes bauen nichts; die Tests laufen vor jedem Push lokal.
- Beginnt die Commit-Nachricht mit `vX.X.X` (z. B. `v0.26.0 Lieblingsmomente`), entsteht ein vollständiges Release mit diesem Tag.

## Bewusst nicht drin

- **Echtes Geld:** Münzen sind reine Spielwährung. Es gibt keine Käufe, keine Abos und keine Werbung.
- **Videos, Videocalls:** nicht geplant. Bilder malt nur das Handy, offline.
- **Datensammeln:** Persönliches, wie Politik in Figuren oder deine Tagesfragen, bleibt lokal und dient nur dem Spiel.
- **Manipulative Mechaniken:** zum Beispiel ein Maskottchen, das alte Chats ausnutzt, um dich zurückzuholen. Es gibt keine Verluste, wenn du eine Serie verpasst; ein verpasster Tag pro Woche zählt nicht.

## Lizenz & Quellen

Der Quelltext ist hier zum Lesen da. Eine Lizenz zum Kopieren, Ändern oder Weitergeben ist damit nicht erteilt: Alle Rechte vorbehalten. Bilder, Stimmen, Modelle, Schriften und Sätze anderer behalten ihre eigenen Lizenzen; sie stehen in [CREDITS.md](CREDITS.md).

Eine Sicherheitslücke gefunden? Siehe [SECURITY.md](SECURITY.md).
