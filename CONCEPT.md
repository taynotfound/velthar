# Velthar – Gesamtkonzept

Stand: 18.11.2026 · App-Version 0.10.0 · Arbeitstitel „Velthar – Die Schönheit hat Zähne“

Dieses Dokument fasst alles zusammen, was bisher besprochen, entschieden und gebaut wurde – inklusive der Ideen, die bewusst **noch nicht** gebaut werden.

Legende: ✅ gebaut · 🟡 teilweise gebaut · 💡 Idee, offen · ⛔ bewusst nicht bauen / abgelehnt

---

## 1. Vision

Eine KI-Companion- und Rollenspiel-App für Erwachsene: ein **interaktiver Roman**, der unterhält, mit Begleitern, die ein eigenes Leben haben, und einer Welt, die sich an ihre Regeln hält.

- **Leitmotiv der Welt:** Schönheit ist keine Garantie für Güte. Hässlichkeit ist kein Beweis für Bosheit. Niedlichkeit ist keine Sicherheitsgarantie.
- **Erzählstimme:** direkt, zynisch, frech, schwarzhumorig, latent erotisch, fähig zu echter Zärtlichkeit und abruptem Horror (Inspiration: der Ton von „Die juten Sitten“, nicht kopiert).
- **Was andere Apps schlecht machen und wir besser:** Formatwechsel, vergessene Fakten, Allmacht des Spielers („Panzer im Wald, zwei Ziegen bedienen ihn“), jeder Händler hat alles, Storys starten langweilig, Outfits erzeugen keine Stimmung, Chats wiederholen sich.
- **Vorbilder für Gutes:** OOC (Storytelling, Worldbuilding, RPG-Elemente, Absurdität), Emocchi (Emotionen, Sprachausgabe), SilkGirl (Storys starten interaktiv), Laixen (Monetarisierung, Videocalls – als Analyse, nicht als Vorbild für Abzocke).

---

## 2. Grundsätze & Grenzen (vereinbart)

Diese Punkte gelten für alles Weitere, auch für neue Ideen.

1. **Nur Erwachsene.** Alle romantisch oder erotisch beteiligten Figuren sind eindeutig erwachsen, in Alltags-Settings mit Machtgefälle **25+**. Keine Schul-, Lehrer-Schüler- oder minderjährig wirkenden Settings („Bluebell Academy“ baut niemand – ⛔).
2. **Verboten ≠ illegal.** Der Kick kommt aus Risiko, Geheimnis und Machtgefälle, nicht aus Zwang. Nähe nur mit klarem Ja. Machtmissbrauch ist **Story-Konsequenz** (Skandal, Gerüchte, Kündigung), nicht Inhalt.
3. **Spannung statt Explizitem.** Intime Szenen blenden ab (Fade-to-black). Das hält uns im Play Store und innerhalb der Regeln der KI-Anbieter (die Claude-API z. B. erlaubt keine sexuell expliziten Inhalte).
4. **Nichts Illegales.** Keine realen Anleitungen zu Waffen, Sabotage, Folter; keine realen Personen.
5. **Keine Manipulation der Nutzer.** Kein Maskottchen, das alte Chats ausnutzt, um zu verführen (⛔). Keine Daten-Sammlung nach politischer Einstellung (⛔ – „Politik“ ist nur ein Merkmal der Spielfigur). Keine Schuldgefühle, um Leute in der App oder zum Bezahlen zu halten.
6. **Privatsphäre.** Alles bleibt lokal auf dem Handy; Code-Sperre; diskrete Benachrichtigungen.
7. **Altersgrenze:** FSK 18 reicht (FSK 21 gibt es nicht). Store-Einstufung 18+ und Alterssperre in der App. Ausweis-Check nur bei expliziten Inhalten – dahin gehen wir nicht. **Vor Veröffentlichung einmal von einem Anwalt prüfen lassen.**

---

## 3. Die Welt: Velthar

✅ als eingebaute Welt im Erzähler-Prompt.

- Alter Kontinent, durchzogen von einer rätselhaften Struktur, die viele „Weltenbaum“ nennen. Steampunk-Ästhetik **ohne** moderne Technik (Zahnräder, Messing, Glockenwerke, Wasserkraft; keine Computer, Fahrzeuge, modernen Waffen).
- **Vier Gesetze:** Alles hat einen Preis · Namen sind Werkzeuge · Die Natur ist weder gut noch böse · Schönheit ist eine Eigenschaft, keine Moral.
- **Regionen:** Flüsterwald, Glasheiden, Versunkene Krone, Aschemark, Mondfrostmark, Hängende Lande, Schwarzes Binnenmeer, Unterwurzel.
- **Kreaturen mit Ökologie** (Moosknopf, Laternenmarder, Schneeklößchen, Knabberwicht …), Werwölfe/Vampire/Nachtalben/Feen in vielen Varianten, keine Einheits-Monsterlogik.
- **Magie:** Runen, Namen, Rituale, Verträge, Schwüre; mehrere Schulen, die sich teilweise irren. Märchenlogik gilt.
- **Architektur:** Wurzelhallen, Glockenfestungen, Salzpaläste, Schlafende Brücken.
- **Gesellschaft:** Gastrecht, Anreden, Geschenke als Verpflichtung, Flirt vermittelt Kultur.
- **Master-Prompt** mit Quellenkatalog (Mythologie, Märchen, Bestiarien, Architektur, Strategie, Erotik/Kink-Literatur …) und Quellenmodus. 🟡 Der vollständige Quellenabgleich (KI liest alle PDFs) ist nicht gebaut; stattdessen eigene Weltbibeln, die der Erzähler als einzige Quelle nutzt.
- Twilight Forest / Aether nur als Stimmungs-Inspiration, nichts Würfelförmiges; geister-und-legenden.de nur für nicht-technische Themen.

---

## 4. App-Aufbau (gebaut)

### Navigation ✅
Fünf Tabs (Material 3 Expressive): **Start · Begleiter · Storys · Welt · Profil**.

- **Start:** nur was gerade zählt – Münzen/Nachrichten/Level, ein Hinweis bei Bedarf (KI fehlt, Download läuft), „Weitermachen“ (letzter Chat/Story), Tagesfragen als Dialog, Pip-Tipp.
- **Welt:** Dörfer, Welten & Quellen, Skills, Bilder & Erinnerungen, Lernen.
- **Profil:** Spielfigur, Vorlieben & Fragen, Spielstände, Einstellungen.

### Erster Start ✅
Schritt-für-Schritt-Tour statt Fragen-Bombardement: Willkommen → Name → Handy-Check (+ Download-Popup) → KI einrichten → Spielfigur → Was möchtest du erleben? → Erzählstil → Fragen über dich (**eine pro Seite**, überspringbar) → Grenzen (FSK, Romantik, Gewalt) → Benachrichtigungen → Zusammenfassung mit Konfetti. Eule **Pip** (Anstandsdame) kommentiert jede Seite.

### Begleiter ✅
- **Assistent in 7 Schritten:** Start (Vorlage / leer / aus einer Idee per KI) → Name, Symbol, Aussehen (+ Porträt malen) → Persönlichkeit per Grundton + Feinabstimmung → Alltag → Beziehung zu dir → Stimme & Backstory → Vorschau.
- **Charakterdesign-Regler:** liebevoll↔abweisend, fürsorglich↔ignorant, dominant, unterwürfig, passiv↔macht den ersten Schritt, friedlich↔aggressiv, politisch links↔rechts (nur Rollenfigur), Sesselpupser↔abenteuerlustig, intro↔extrovertiert, Stratege, intuitiv, impulsiv.
- **Kategorien:** Freunde, andere Charaktere, Job, Hobbys, Hasst, Affären, Ziele, möchte beibringen, Beziehung zueinander, Frühaufsteher, Lieblingsessen/Rezepte, Getränk, Hassessen, Lieblingsbücher, Backstory, Vorbild-Charaktere.
- **11 Vorlagen** (eigene Figuren): Ysolde (Runenmeisterin), Brann (Jäger), Mirelle (Schmugglerin), Kaelen (Spion), Pim (Knabberwicht), Dagny (Kriegerin), Sorrel (Kräuterfrau), Aurel (Diplomat), Vex (Vertragsdämonin), Juna (Bardin), Meister Harrik (Schmied). Zählen nicht zum Limit von **4 eigenen Kreationen**.
- **Chat:** innere Gedanken (einklappbar), Zuneigungswert, Chat wegwischen → Porträt, als Erinnerung speichern, Partnerperson.

### Storys ✅
- **10 Szenarien:** Die Schönheit hat Zähne · Die Versunkene Krone · Glockenfestung unter Belagerung · Maskenball im Salzpalast · Die Spur im Schnee · Jahrmarkt der Totenbeschwörer · Lehrjahre in der Aschemark · Piratenhafen Schwarzwasser · Ein ruhiger Abend · Pims großer Tausch. Passende Begleiter und ein Dorf werden auf Wunsch automatisch mitgenommen bzw. erzeugt.
- Eigene Szenarien, Handlungs-Buttons zum Antippen (freie Eingabe abschaltbar), Spielzustand (Ort, Zeit, Inventar, Gold, Beziehungen, Quests, Wissen, Verpflichtungen), Spielstand exportieren.
- **Chat importieren und in Story einbetten** ✅ – die Person taucht in der Story auf.
- Eigene Storys löschen sich nach **4 Monaten** ohne Nutzung ✅.

### Dorf-Generator ✅
Vorgenerierte Dörfer, an die sich der Erzähler halten muss (gegen „jeder Händler hat alles“). Quoten aus den Notizen: je 7 Einwohner ein Händler, je 3,5 eine Wache, je 50 vier Obdachlose, je 23 eine Kneipe, je 2 Händler ein Zauberhändler, je 5 Wachen ein Offizier, je 40 eine „leichte Dame“, je 80 eine Gilde (7 Zunftleute), je 65 ein Unterhaltungsprogramm + Crew, Adlige, Kriminellen-Kette (Taschendiebe → Hehler → Schmuggler → Einbrecher/Wilderer → dunkle Alchemisten → dunkle Magier, Wegelagerer, Schwarzkäufer). Moral: **mit Skrupeln** (Messen, Kurse, Spenden-Quest), **neutral**, **skrupellos** (Kolosseum, Folterkammer, Totenbeschwörer-Jahrmarkt, Sklavenmarkt → Quest „Aufstand“). Jede Person: Name, Geschlecht, Sexualität, Partner, Kinder, Hintergrund, Ziele, Skills, Inventar/Verkaufsware, Haustier, bis zu 20 Beziehungen, Geheimnisse → **geheime Quests** erst bei Vertrauen.

### Skills & Lernen ✅
Skilltree pro Welt, **max. Stufe 30**, alle 5 Stufen eine neue Fähigkeit; Crossover braucht beide Skilltrees. **Lerneinheiten** (z. B. 5 Vokabeln Italienisch) erhöhen Skills und bringen Münzen.

### Wirtschaft im Spiel ✅
Münzen, Level/XP, **Chat-Stop** (40 Freinachrichten/Tag, danach Münzen), Tagesfragen (+20 Münzen, eine Vorlieben- und eine RPG-Frage pro Tag). Kein echtes Geld eingebaut.

### KI-Technik ✅
- **Mehrere Anbieter mit automatischem Ausweichen:** OpenRouter (gratis-Modelle), Google Gemini, Groq, eigener Server (Ollama/LM Studio), Claude (bezahlt), **KI auf dem Handy** (LiteRT-LM: Qwen 3.5, Gemma 4). Anbieter im Limit bekommen eine Pause statt Wiederholungen.
- **Multi-KI-Pipeline** („KI schreibt andere KI an“): Drehbuch → Autor → Stil & Abgleich (Overseer prüft Charakter, Welt, Regeln, Allmacht). Abschaltbar, Helfer laufen auf dem günstigsten Modell.
- **Effizienz:** Geräte-Check entscheidet, welche Aufgaben das Handy übernimmt; laufende Zusammenfassung statt endloser Verläufe; Prompt-Caching; kurze Antworten; Zustand nur als Änderungen.
- **Bilder auf dem Handy:** Stable Diffusion 1.5 (MediaPipe) für Porträts und Szenenbilder, Galerie „Bilder & Erinnerungen“.
- Download-Popup (WLAN oder mobile Daten), Hintergrund-Downloads.

### Sonstiges ✅
Code-Sperre mit eigenem Startbildschirm, mehrere Spielstände, Filter (FSK 12/16/18, Romantik, Gewalt 0–3, Blut, Gore, Beleidigungen, freie Eingabe, Crossover, Zeitfenster 50–150 Jahre), Benachrichtigungen (Tagesfragen, Begleiter melden sich im Charakter nach 2 Tagen, Antwort fertig, Modell geladen), Material 3 Expressive mit Material You, GitHub-CI baut die APK.

---

## 5. Ideen aus den ursprünglichen Notizen – noch offen

| Idee | Status | Kommentar |
|---|---|---|
| Videocalls / Audiocalls mit Charakteren (gegen Münzen pro Minute) | 💡 | Braucht Sprach- und Video-KI; teuer, Cloud nötig |
| Wecker mit Partner-Video, „rangehen“ gegen Münzen | 💡 | Baut auf Videocalls auf |
| Videosequenzen pro Charakter kaufen | 💡 | wie oben |
| Bild für Begleiter hochladen (mit Prüfung) | 💡 | Prüfung auf reale Personen/Minderjährige nötig |
| Rezepte/PDFs/Bücher hochladen, im Multiplayer verleihen, mit Erinnerung verknüpft | 💡 | PDFs als Weltbibel teilweise über Welten-Tab |
| Multiplayer (rundenbasiert, Crossover der Szenarien) | 💡 | Braucht Server + Moderation (siehe 7.) |
| Begleiter in Szenarien anderer bereitstellen (leveln, farmen, sterben) | 💡 | Multiplayer |
| Tote Charaktere wählbar für Wiederbelebungs-Szenarien | 🟡 | Flag „verstorben“ existiert |
| Charakter stirbt in Story → Erinnerungen bleiben, Story geht weiter | 🟡 | Regel im Erzähler, kein eigenes System |
| Jede Woche ein neuer Charakter ploppt auf | 💡 | einfach umsetzbar |
| Zaubersprüche lernen | 💡 | „in Ruhe drüber reden“ |
| Story-Modus: Team erweitern durch Verführung („Harem“) | 💡 | nur einvernehmlich, Fade-to-black |
| Personalisiertes Maskottchen (Anstandsdame) | ✅ | Pip |
| Zweites Maskottchen, das verführt und alte Chats nutzt | ⛔ | manipulativ |
| Outfit-Creator, der Stimmung erzeugt; günstige Outfits | 💡 | mit Bildgenerierung jetzt machbar |
| Szenario wählen → Szene folgt | ✅ | Story-Szenarien |
| Prompt-Generator, der Situationen als Bild/Video in „Erinnerungen“ speichert | 🟡 | Bilder ja, Video nein |
| KI liest den Chat und formuliert ihn als Prompt um | ✅ | Szenenbild-Prompts |
| Inhalte eines anderen Chats wurden in einer fremden App angezeigt | – | Beobachtung bei Konkurrenz: Daten sauber trennen |
| Kontrollinstanz gegen Loops in der Übersetzung | 🟡 | Overseer |
| Mehrere Konten | ✅ | Spielstände |
| Mobile Daten gering halten | ✅ | Download-Popup, Datensparmodus, Handy-KI |
| Weltquellen-Etymologie für Namen recherchieren | 🟡 | Namensgenerator mit nordischen Silben |
| Skill-Systeme fremder Welten (Naruto, Avatar, One Piece, Die Zwerge …) | ⛔ als Kopie | Mechaniken ja (Chakra/Elemente/Lehrmeister/Schriftrollen), aber nur in eigenen Welten, keine geschützten Welten nachbauen |

---

## 6. Monetarisierung (Konzept, nicht gebaut)

- **Münzen statt Abo** für dauerhafte Freischaltungen → zweiter Skilltree aus Freischaltungen.
- Alternativ/ergänzend: **kurzzeitige Bundle-Boosts** statt dauerhafter Funktionen.
- **Kartenteile durch Werbung** (z. B. 35 Münzen für zwei Werbungen).
- **Günstige Outfits** → viele kleine Käufe.
- Videosequenzen/Calls gegen Münzen pro Minute.
- **Creator-Beteiligung:** 5 % vom generierten Guthaben für Leute, die Storys/Szenarien erstellen.
- Kosten ans Level anpassen.
- **Chat-Stop** ✅ als Grundlage.
- Laixen-Analyse: Abo + Münzen pro Minute = „Wallet Drainer“. Wir wollen fair bleiben (keine Schuldgefühle, keine versteckten Kosten), sonst kippt Vertrauen und Store-Bewertung.

Technisch fehlt: Google Play Billing, Server für Konten/Guthaben, Werbe-SDK.

---

## 7. Content-Strategie: „Das Gefühl des Verbotenen“

**Problem (David):** Viele Apps ködern mit Grenzüberschreitungen. Wie holen wir Leute ab, die den Nervenkitzel wollen, und bleiben legal?

**Vereinbarter Ansatz (Tay):**
- Verboten ≠ illegal. Kick aus **Risiko und Machtgefälle**, nicht aus Zwang.
- **Alltags-Settings** mit Fallhöhe unter Erwachsenen (25+): Kanzlei, Hotel, Beförderung, Chefin/Assistent, Rivalen, heimliche Affären. Nähe nur mit klarem Ja; Machtmissbrauch wird Story-Konsequenz.
- **Spannung statt Explizitem**, Szenen blenden ab.
- **Ködern mit:** Diskretion (unauffälliges Icon, Benachrichtigungen ohne Inhalt), Intensitätsregler, Alltags-Settings.

**Davids Zusatzideen (14.11.):** moralische Dilemmata, Szenarien, in denen soziale Konventionen gebrochen werden, die aber als Fantasie vertretbar sind – z. B. Hippie-Kommune, Affäre mit dem Partner der besten Freundin, Dopamin/Adrenalin durch Geheimhaltung und Entdeckungsgefahr.

**Meine Einschätzung:** Passt zu Punkt 2 der Grundsätze. Affären, Dreiecksbeziehungen, Kommunen, Maskenbälle, Rivalitäten, Pakte mit Dämonen sind unter Erwachsenen legale Fiktion. Die Spannung sollte aus **Entdeckungsgefahr, Konsequenzen und Entscheidungen** kommen (Wer erfährt es? Was kostet es?), die Intimität selbst bleibt angedeutet. Mehrere Szenarien gehen schon in diese Richtung (Maskenball, Jahrmarkt, Vex).

---

## 8. Neue Ideen vom 14.11.2026 – ⛔ NICHT BAUEN (nur Konzept)

Gesammelt von David (KI-Recherche), Tays erste Einschätzung: „Bis auf Wearables ist alles mehr oder weniger machbar“, Smart Home und Bluetooth „können ein Pain werden“. Davids Vorschlag: alles einbauen, Smart Home erst mal weglassen, Bluetooth-Spielzeug aber unterstützen. **Entscheidung: vorerst nichts davon bauen.**

| # | Idee | Machbarkeit | Risiken / Einschätzung |
|---|---|---|---|
| 8 | **Wearables/Biometrie:** Puls, Schlaf → KI erkennt Stress, schickt beruhigende Nachrichten oder Atemübungen | Technisch machbar über **Health Connect** (Android-Schnittstelle, in die Pixel/Samsung/Fitbit schreiben) | Gesundheitsdaten sind nach DSGVO besonders geschützt (ausdrückliche Einwilligung, hohe Hürde). Nur lokal verarbeiten. Kein Gesundheits-/Therapieversprechen. |
| – | **Mikro-Emotionserkennung über die Stimme** (Tonfall, Tempo, Atmung) | Machbar, braucht Spracheingabe und Audio-Analyse | Sehr sensibel; Fehldeutungen wirken übergriffig. Nur mit klarem Opt-in, ideal auf dem Gerät. |
| 5 | **Eigener Tagesablauf der KI** (Arbeit, Hobbys, Schlaf, nicht immer erreichbar) | Gut machbar (Zeitplan pro Charakter, passt zu „eigenes Leben“) | Darf nicht zum Druckmittel werden („bezahl, damit sie antwortet“). |
| 10 | **Erinnerungsalben** (Rückblicke, Jahrestage, Playlists, Insider-Witze) | Gut machbar, Basis existiert (Erinnerungen, Bildergalerie, Zusammenfassungen) | Playlists brauchen Musikdienst-Anbindung. |
| 9 | **Partner + persönlicher Assistent** (Termine, Geburtstage, Date-Nights im Kalender) | Teilweise machbar (Kalender-Einträge per Android-Intent, Erinnerungen) | „Termine buchen“ bei Dritten ist komplex. Kalenderzugriff = sensible Daten. |
| 11 | **Dynamische Charakterentwicklung** über Monate (Erlebnisse, Konflikte, Kompromisse) | Gut machbar (Merkmale verschieben sich langsam, Erinnerungen) | Änderungen sichtbar machen, damit es nicht wie ein Fehler wirkt. |
| 12 | **Eigene Meinungen, Konflikte, Eifersucht** statt Ja-Sager | Machbar über Charakterbogen und Erzähler-Regeln | Konflikte über Story-Inhalte ja. **Nicht** eifersüchtig auf echte Menschen oder auf Zeit außerhalb der App, nie an Bezahlung gekoppelt. Sonst manipulativ, und das EU-KI-Gesetz verbietet KI, die Verletzlichkeit gezielt ausnutzt. |
| 13 | **Freundeskreis/Familie der KI** in Gruppenchats | Gut machbar (Begleiter kennen sich schon über Kategorien) | Kosten: mehrere Stimmen pro Nachricht. |
| 14 | **Offene Schnittstellen** (KI hilft bei E-Mails, kommentiert Einkäufe in anderen Apps) | Schwer: auf Android nur über eigene Tastatur, Teilen-Menü oder Bedienungshilfen | Datenschutz-Albtraum, Store-Prüfung streng. Teilen-Menü wäre die harmlose Variante. |
| 17 | **Smart Home** (Licht, Musik, Temperatur nach Stimmung) | Machbar über Home Assistant/Google Home | Laut Absprache **erst mal weglassen**. |
| 18 | **Haptische Geräte per Bluetooth** (Massagematten, Herzschlag-Kissen, Erotik-Hardware „für möglichst viele Marken“ wie bei Satisfyer-Apps) | Technisch machbar: das offene Projekt **Buttplug.io / Intiface** unterstützt Geräte vieler Hersteller | Store-Richtlinien für sexuelle Inhalte; Sicherheit (Notaus, max. Intensität, nie ohne aktive Bestätigung); Gerät koppeln nur nach eindeutiger Einwilligung. Laut Entscheidung **nicht bauen**. |
| – | **Iron-Mode mit Sensenmann:** Overseer prüft Regelverstöße, bei Umgehung stirbt der Charakter, Neustart bei null | Machbar (Overseer existiert schon) | Gut als **Spielmechanik** für weiche Verstöße (Weltlogik brechen, Cheaten). **Nicht** als Antwort auf harte Verstöße (Minderjährige, Zwang, reale Personen): da muss die Antwort hart blockiert werden, nicht inszeniert. Erst eine Warnung, dann Konsequenz, sonst bestrafen Fehlalarme Unschuldige. |
| – | **Play-Store-Version, die zu einer freizügigeren Version im Browser schickt** („Mehr Inhalte? Geh auf deinen Browser“) | Technisch trivial | Google Play verbietet sexuell explizite Inhalte; eine App, die gezielt darauf verweist, riskiert die Sperrung. Für explizite Inhalte im Netz verlangt deutsches Jugendschutzrecht eine echte Altersverifikation. Wenn jemals, dann als **eigenständiges** Produkt mit eigener Alterskontrolle, nicht aus der Store-App beworben. Anwalt fragen. |

---

## 9. Offene Fragen

1. **Nutzer umgehen Sperren durch Formulierungen** (Weltkreation, Charaktere, Multiplayer). Vorschlag:
   - Prüfung **beim Speichern** von Welten, Charakteren und Szenarien (Text-Check durch die Abgleich-KI), nicht erst im Chat.
   - Overseer prüft weiterhin jede Antwort.
   - **Harte Grenzen unabhängig von allen Einstellungen** (Minderjährige, Zwang, reale Personen) → blockieren, nicht ausspielen.
   - **Multiplayer:** In einer Runde gilt immer der **strengste** Filter aller Mitspieler; Melden-Button; geteilte Inhalte erst nach Prüfung sichtbar.
   - Missverständnisse wie bei euch passieren auch Nutzern: lieber nachfragen („Meintest du …?“) als sofort bestrafen.
2. **Alter:** FSK 18 + Store-Einstufung + Alterssperre in der App; Ausweis nur bei expliziten Inhalten (nicht geplant). Anwalt.
3. **Monetarisierung:** Münzen dauerhaft vs. Boosts? Werbung ja/nein?
4. **Zaubersprüche, Multiplayer, Videocalls:** Reihenfolge?
5. **Store-Strategie:** nur Play Store, oder zusätzlich direkte APK?

---

## 10. Technik & Betrieb

- Android, Kotlin, Jetpack Compose, Material 3 Expressive · minSdk 26, 64-Bit-ARM · APK ca. 29 MB.
- KI: OpenRouter, Gemini, Groq, eigener Server, Claude (Haiku 5.5 standard, wenn bezahlt), LiteRT-LM auf dem Handy, Stable Diffusion 1.5 (MediaPipe) für Bilder.
- Daten lokal (JSON), keine eigenen Server.
- GitHub-CI: Tests (inkl. Screenshot-Tests) und APK bei jedem Push; Release-APK bei Tags `v*`.
- Kosten: mit Gratis-Anbietern oder Handy-KI 0 €; mit Claude Haiku grob 0,05 Cent pro Nachricht.
