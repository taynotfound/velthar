# Velthar – KI-Companion & Text-RPG (Android)

Android-App (Kotlin, Jetpack Compose) aus den Design-Notizen. Die KI dahinter ist **dein eigenes Claude**: Du trägst beim ersten Start deinen Anthropic-API-Schlüssel ein (console.anthropic.com), alle Anfragen laufen direkt vom Handy über das offizielle Anthropic-Java-SDK an Claude. Kein eigener Server.

**APK:** `dist/velthar-0.1.0.apk` (mit Debug-Schlüssel signiert → zum Sideloaden; "Unbekannte Quellen" erlauben).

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

## Bauen

```bash
# Android SDK (platforms;android-35, build-tools;35.0.0) in local.properties: sdk.dir=...
./gradlew assembleRelease        # → app/build/outputs/apk/release/app-release.apk
./gradlew testReleaseUnitTest    # Dorf-Generator, Skills, Parser
```

## Kosten

Jede Nachricht kostet API-Guthaben auf deinem Anthropic-Konto. Mit eingeschalteter Pipeline sind es 4 Claude-Aufrufe pro Nachricht. Günstiger wird es mit Sonnet 5.5 / Haiku 5.5 (System → Modell) oder ohne Pipeline.
