# Velthar – KI-Companion & Text-RPG (Android)

Android-App (Kotlin, Jetpack Compose) aus den Design-Notizen. Kein eigener Server: Die App spricht direkt mit dem KI-Anbieter deiner Wahl – oder mit einem Modell, das komplett auf dem Handy läuft.

Gesamtkonzept, Grundsätze und Ideen-Backlog: siehe [CONCEPT.md](CONCEPT.md).

## KI-Anbieter (kostenlos möglich)

| Anbieter | Kosten | Einrichtung |
|---|---|---|
| **Velthar-Server** (Standard) | gratis für Spieler, Tageslimit | nichts – läuft sofort. Eigener Server in `server/`, der OpenRouter-Schlüssel liegt nur dort |
| **OpenRouter** | gratis mit `:free`-Modellen (Tageslimit) | Schlüssel auf openrouter.ai/keys; Modell `openrouter/free` wählt automatisch ein freies Modell, "Kostenlose Modelle laden" zeigt alle |
| **Google Gemini** | Gratis-Tarif mit Limit (Google darf Gratis-Eingaben nutzen) | Schlüssel auf aistudio.google.com/apikey |
| **Groq** | Gratis-Tarif mit Limit | Schlüssel auf console.groq.com/keys |
| **Auf dem Handy** | komplett gratis, offline, privat | Modell einmalig laden (Qwen 3.5 0,8B ≈ 1 GB, Qwen 3.5 2B ≈ 2,1 GB, Gemma 4 E2B ≈ 2,6 GB) oder eigene `.litertlm`-Datei importieren; läuft über Google LiteRT-LM |
| **Eigener Server** | gratis | Ollama / LM Studio auf dem PC im WLAN (`http://<PC-IP>:11434/v1`) |
| **Claude** | kostenpflichtig (API-Guthaben) | Schlüssel auf console.anthropic.com (direkter HTTP-Aufruf, kein SDK – hält die APK klein) |

Unter **System → KI-Anbieter** legst du die Reihenfolge fest. Ist ein Anbieter nicht erreichbar, hat keinen Schlüssel oder sein Gratis-Limit ist voll, springt automatisch der nächste ein (z. B. OpenRouter → Gemini → Handy). Auf dem Startbildschirm steht, wer zuletzt geantwortet hat.

## Geräte-Check & automatischer Modell-Download

Beim ersten Start (und einmalig nach dem Update) prüft die App das Handy: RAM, freier Speicher, 64-Bit-ARM, WLAN.

| Handy (RAM) | Stufe | Modell (automatisch geladen) | Läuft auf dem Handy |
|---|---|---|---|
| < 4 GB / kein 64-Bit | keine | – | nichts, nur Cloud |
| ~4 GB | klein | Qwen 3.5 0,8B (1 GB) | Zusammenfassungen & Erinnerungen |
| ~6 GB | mittel | Qwen 3.5 2B (2,1 GB) | + Helfer (Drehbuch, Abgleich, Charakter-Generator, Lerneinheiten) |
| ≥ 8 GB | groß | Gemma 4 E2B (2,6 GB) | wie mittel; Hauptantworten optional per Schalter |

Vor jedem Download fragt ein Popup: **nur über WLAN** (wartet, bis WLAN da ist), **auch über mobile Daten** oder **später** – mit Modellgröße und Hinweis, ob du gerade im WLAN bist. Ein wartender Download lässt sich jederzeit mit „Jetzt mobil laden“ starten. Der Download läuft über den Android-Download-Manager: im Hintergrund, mit Benachrichtigung, setzt nach Abbrüchen fort. Reicht der Speicher nicht, wird automatisch ein kleineres Modell gewählt.

## Effizienz

- **Aufgaben-Routing:** Jeder KI-Aufruf hat eine Rolle (Hauptantwort, Helfer, Zusammenfassung). Was das Handy kann, macht das Handy – kostenlos und ohne Datenverbrauch. Nur die Hauptantworten gehen standardmäßig in die Cloud.
- **Laufende Zusammenfassung:** Statt immer längerer Verläufe werden ältere Nachrichten im Hintergrund zu einer kurzen Zusammenfassung gefaltet. Gesendet werden nur Zusammenfassung + die letzten 10 Nachrichten – jede Anfrage bleibt klein, egal wie lang der Chat ist.
- **Cooldown statt Wiederholen:** Hat ein Anbieter sein Limit erreicht (429), wird er 5 Min. übersprungen; falscher Schlüssel/kein Guthaben 1 Std. So kostet keine Nachricht einen sinnlosen Umweg.
- **Vorladen:** Beim Öffnen eines Chats wird das Handy-Modell schon im Hintergrund geladen.
- **JSON-Absicherung:** Liefert das kleine Handy-Modell unbrauchbares JSON (Charakter-Generator, Lerneinheiten), wird einmal in der Cloud wiederholt.
- Kurze Antworten, Prompt-Caching bei Claude, Zustand nur als Änderungen.

**APK:** `dist/velthar.apk` bzw. auf GitHub unter Releases (`nightly` oder die neueste Version) (zum Sideloaden; "Unbekannte Quellen" erlauben). CI signiert jede APK mit demselben Schlüssel aus den GitHub-Secrets `VELTHAR_KEYSTORE_B64` und `VELTHAR_KEYSTORE_PASSWORD`, damit Updates sich installieren lassen.

## Was drin ist

| Notiz | Umsetzung |
|---|---|
| KI schreibt andere KI an (Drehbuch, Text, Stil, Abgleich) | Multi-KI-Pipeline: **Drehbuch → Autor → Stil → Abgleich/Overseer**, abschaltbar (System) |
| Einstieg sanft ↔ ruckartig | Slider im Profil |
| Fragen zu Persönlichkeit, Liebe, Beziehungen, Lieblings-/heißesten Charakteren | Onboarding-Fragebogen + Profil |
| Jeder Login eine Vorlieben- und eine RPG-Frage | Tagesfragen auf dem Startbildschirm (+20 Münzen) |
| Charakterdesign-Slider (liebevoll, dominant, intro/extro, …) & Kategorien (Freunde, Job, Hasst, Lieblingsessen, Backstory …) | Charakter-Editor, max. 4 Kreationen pro Spielstand |
| Automatisch erstellen | Charakter aus einer Idee per Claude generieren |
| Innere Gedanken | Jede Antwort hat einklappbare 💭-Gedanken |
| Chat wegwischen und Bild sehen | Auge-Button blendet Chat aus (Profilansicht statt Bild) |
| Chat-Stop | 40 Freinachrichten/Tag, danach 2 Münzen pro Nachricht |
| Lerneinheiten erhöhen Skills, geben Münzen | Lernen-Tab (z. B. Italienisch: 4/5 richtig = +1 Skillstufe) |
| Skillsystem pro Welt, max. Lv 30, alle 5 Stufen etwas Neues | Skilltrees (Velthar + Lernen), XP aus Story-Aktionen |
| Velthar-Masterprompt | Eingebaute Welt "Velthar" + Erzählstimme, rundenbasierte Regeln, Zustand/Inventar, Spielstand exportieren |
| Schwachstellen: Allmacht, jeder Händler hat alles, Erinnerungslücken | Overseer-Regeln + **vorgenerierte Dörfer**, an die sich der Erzähler halten muss |
| Dorf-Generator mit Quoten (je 7 Einwohner ein Händler, je 3,5 eine Wache, Kriminellen-Kette …) | `game/VillageGenerator.kt`: Familien, Sexualität, Beziehungen (max. 20), Ziele, Geheimnisse, Händler-Inventar, Quests; Moral skrupellos/neutral/mit Skrupeln |
| Handlungen antippen | Optionsbuttons unter jeder Szene, freie Eingabe abschaltbar |
| Chat importieren und in Story einbetten | Import-Button in der Story |
| Storys, 4 Monate ungenutzt → löschen | automatisch beim Login |
| Filter: FSK, Gewalt, Blut, Organe, Beleidigungen, Crossover, Zeitfenster 50–150 J. | System → Filter |
| Code zum Entsperren, eigener Desktop | PIN-Sperre + Startbildschirm als App-Raster |
| Mehrere Konten/Spielstände | Profil → Spielstände |
| Maskottchen-Anstandsdame | Eule "Pip" auf dem Startbildschirm |
| Eigene Quellen/Weltbibel statt Internet | Welten-Tab: eigene Lore einfügen; Erzähler nutzt nur diese |

## Bewusst (noch) nicht drin

- **Bilder, Videos, Videocalls, Wecker-Videos, Outfit-Bilder**: Claude erzeugt keine Bilder/Videos. Dafür bräuchte es einen weiteren Anbieter.
- **Echte Bezahlung** (Münzen kaufen, Abos, Creator-5%): Münzen sind reine Spielwährung; für echtes Geld braucht es Google Play Billing + Backend.
- **Multiplayer**: braucht einen Server.
- **Explizite Sexszenen**: Die Anthropic-Nutzungsrichtlinien erlauben über die API keine sexuell expliziten Inhalte. Die App erlaubt Flirt, Romantik, Machtspiel-Dynamiken und Spannung, blendet bei Intimität aber ab (Fade-to-black).
- **Politische Einstufung als Trigger für "alle Daten sammeln"**: nicht umgesetzt. Politik ist nur ein Merkmal der Rollenfigur; die App sammelt keine Nutzerdaten (alles bleibt lokal auf dem Gerät).
- **Verführer-Maskottchen, das alte Chats ausnutzt**: weggelassen (manipulativ).

## Einrichtung beim ersten Start

Eine Schritt-für-Schritt-Tour statt eines langen Formulars – ein Thema pro Seite, mit Fortschrittsbalken, Zurück und Überspringen:

1. Willkommen → 2. Name des Spielstands → 3. Handy-Check (+ Download-Popup) → 4. KI einrichten (OpenRouter in zwei Schritten, weitere Anbieter optional) → 5. Spielfigur → 6. Was möchtest du erleben? → 7. Erzählstil → 8. Fragen über dich, **eine pro Seite**, jede überspringbar, „Restliche Fragen überspringen“ jederzeit → 9. Grenzen (FSK, Romantik, Gewalt) → 10. Zusammenfassung.

Alles lässt sich später im Profil bzw. unter System ändern.

Die Tour lebt: Eule Pip kommentiert jede Seite (Text tippt sich Buchstabe für Buchstabe), im Hintergrund treiben weiche Material-Formen, das Symbol jeder Seite ploppt federnd auf, atmet und dreht sich langsam, Inhalte gleiten nacheinander herein, jede Seite hat ihre eigene Akzentfarbe, Tippen gibt haptisches Feedback, der Handy-Check zeigt eine kurze Prüf-Animation, und am Ende gibt es Konfetti.

## Benachrichtigungen

| Art | Wann |
|---|---|
| 🦉 Tagesfragen | einmal täglich zur gewählten Uhrzeit (9/13/19/21 Uhr), nur wenn noch nicht beantwortet |
| 💌 Begleiter | ein Begleiter meldet sich nach 2 Tagen Funkstille – im Charakter (liebevoll, kühl, dominant …), Partnerperson zuerst; Tippen öffnet den Chat |
| 💬 Antworten | wenn eine Antwort ankommt, während die App im Hintergrund ist (z. B. langsame Handy-KI); Tippen öffnet Chat/Story |
| 📱 KI-Modell | wenn das Handy-Modell fertig geladen ist |

Jede Art einzeln abschaltbar (System → Benachrichtigungen, auch als Seite in der Einrichtung). Die tägliche Prüfung läuft über WorkManager und übersteht Neustarts. Ab Android 13 wird die Erlaubnis abgefragt.

## Navigation

Fünf Tabs unten (Material-3-Expressive-Navigationsleiste): **Start** (nur was gerade zählt: Status, „Weitermachen“, Tagesfragen als Dialog mit einer Frage pro Seite), **Begleiter**, **Storys**, **Welt** (Dörfer, Welten, Skills, Lernen) und **Profil** (Spielfigur, Vorlieben, Spielstände, Einstellungen). In Unterseiten verschwindet die Leiste.

## Begleiter & Storys

- **Begleiter-Assistent** (7 Schritte, gleiche Animationen wie die Einrichtung): Start mit Vorlage, leerem Blatt oder einer Idee (KI schreibt den Rest) → Name, Symbol & Aussehen mit Live-Avatar → Persönlichkeit per Grundton (Zärtlich, Frech, Kühl, Dominant …) plus optionale Feinabstimmung → Alltag → Beziehung zu dir → Stimme & Backstory → Vorschaukarte mit Konfetti.
- **11 Vorlagen** (eigene Velthar-Figuren, z. B. Runenmeisterin Ysolde, Jäger Brann, Schmugglerin Mirelle, Knabberwicht Pim, Vertragsdämonin Vex) im Karussell mit Vorschau: „Mitnehmen“ oder „Anpassen“. Vorlagen zählen nicht zum Limit von 4 eigenen Kreationen.
- **10 Story-Szenarien** im Karussell (Gasthaus am Flüsterwald, Versunkene Krone, Belagerung der Glockenfestung, Maskenball im Salzpalast, Spur im Schnee, Jahrmarkt der Totenbeschwörer, Lehrjahre in der Aschemark, Piratenhafen Schwarzwasser, Ein ruhiger Abend, Pims großer Tausch). Vorschau mit Stimmung und Begleitern; auf Wunsch kommen die passenden Begleiter mit und ein passendes Dorf wird erzeugt.
- Jede Figur und Story hat eine eigene Form, Farbe und ein Symbol – ohne Bilddateien.

## Bilder auf dem Handy

Porträts von Begleitern und Bilder der aktuellen Szene werden **offline auf dem Handy** gemalt – mit Stable Diffusion 1.5 über Googles MediaPipe Image Generator (GPU).

- Einmaliger Download des Bildmodells (2,1 GB, über das WLAN/Mobilfunk-Popup), wird danach automatisch entpackt. Braucht ca. 8 GB RAM.
- **Porträt malen** im Begleiter-Assistenten, im Charakter-Editor und in der Profilansicht des Chats; das Porträt erscheint danach überall in der Avatar-Form.
- **Szene malen** (Pinsel oben rechts) im Chat und in Storys: Die KI beschreibt die aktuelle Szene als englischen Bild-Prompt, das Handy malt sie, das Bild erscheint im Verlauf.
- Qualität wählbar (10/20/30 Schritte), Fortschritt als schwebende Karte, Vollbildansicht, Galerie unter Welt → Bilder & Erinnerungen.
- Prompts enthalten immer „erwachsen“ und „bekleidet“; das Text-Modell wird vor dem Malen entladen, damit der Speicher reicht.

## Design

Material 3 Expressive (`MaterialExpressiveTheme`, Compose Material 3 1.5): expressive Feder-Animationen zwischen Screens, Startbildschirm-Kacheln in Material-Formen (Cookie, Klee, Sonne …), die beim Antippen federn, morphende Buttons, verbundene Button-Gruppen, `LoadingIndicator` beim Warten auf die KI, wellige Fortschrittsbalken, betonte Typografie. Farben wahlweise vom Hintergrundbild (Material You) oder im Velthar-Gold/Violett, hell/dunkel/System.

## Bauen

```bash
# Android SDK (platforms;android-37.0, build-tools;36.0.0) in local.properties: sdk.dir=...  · Gradle 9, AGP 9.5, Kotlin 2.4
./gradlew assembleRelease        # → app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest      # Dorf-Generator, Skills, Parser, Effizienz + Screenshots (app/build/outputs/roborazzi)
```

## Kosten mit Claude (falls genutzt)

- **Claude-Standardmodell: Haiku 5.5** ($0.10 / $0.50 pro Mio. Token, ca. 40× günstiger als Opus). Sonnet/Opus lassen sich unter System wählen.
- **Effort "low"**, **Datensparmodus an**: kurze Antworten (max. 450 Token), nur die letzten 12 Nachrichten als Verlauf.
- **Prompt-Caching**: Der große, unveränderliche Teil (Weltbibel, Charakterbogen, Regeln) wird gecacht; Zuneigung, Spielzustand und Skills gehen als kleiner Zusatz in die letzte Nachricht, damit der Cache gültig bleibt.
- **Zustand nur als Änderung**: Der Erzähler schickt nur geänderte Felder im `<state>`-Block statt jedes Mal alles.
- **Pipeline standardmäßig aus.** Eingeschaltet sind es 3 Aufrufe (Drehbuch → Autor → Stil/Abgleich), die Helfer laufen immer auf Haiku.
- Charakter-Generator, Erinnerungen und Lerneinheiten laufen immer auf Haiku.
- Bestehende Installationen werden beim Update einmalig auf diese günstigen Einstellungen umgestellt.

## CI

`.github/workflows/android.yml` baut bei jedem Push/PR, führt die Unit-Tests aus und lädt die APK als Artefakt `velthar-apk` hoch (Actions → Lauf → Artifacts). Jeder Push auf `main` ersetzt das Pre-Release **nightly** mit der neuen APK. Beginnt die Commit-Nachricht mit `vX.X.X` (z. B. `v0.11.0 Englisch`), entsteht zusätzlich ein vollständiges Release mit diesem Tag.
