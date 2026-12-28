# Velthar – Gesamtkonzept

Stand: 18.11.2026 · Stand von `main` (Version 0.10.0 + spätere Commits) · Arbeitstitel „Velthar – Die Schönheit hat Zähne“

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
- **Weltbibel-Suche mit Beleg** ✅: lange Weltbibeln werden in Abschnitte geteilt und pro Zug durchsucht; der Erzähler nennt die genutzten Abschnitte, die App zeigt sie als Chip unter der Antwort.
- Twilight Forest / Aether nur als Stimmungs-Inspiration, nichts Würfelförmiges; geister-und-legenden.de nur für nicht-technische Themen.

### Weitere Welten ✅ (0.15.0)
- **Halvern – Großstadt heute:** Gegenwart mit Smartphones, Mieten und Haus-Chat; erfundene Marken, echte Konsequenzen, optionale „Nachtseite“.
- **Aschezeit – Nach dem Fall:** eigene Postapokalypse (kein bekanntes Spiel): Wasser als Währung, Glimmerzonen, Wasserbarone, Bunkerleute, Schrottkirche, Karawanen.
- **Gimmick-Welten mit einer Regel:** Wahrstadt (niemand kann lügen), Sankt Immer (ewiger Sonntag, Zeitschleife), Winzig (auf Mausgröße geschrumpft), Liedmark (wer zu viel fühlt, muss singen), Neonia (Nachtleben: Türsteher-Adel, DJ-Zauberer, Taxi-Orakel, das Morgengrauen als tägliche Apokalypse).
- Je 1–2 Szenarien; Story-Tab filtert nach Welt. Begleiter erscheinen dort als ihre **Entsprechung** (gleiche Persönlichkeit, weltpassender Beruf), außer bei aktiviertem Crossover.

### Zweite Welt: Carmesin – Stadt der Masken ✅
Dekadente freie Stadt, in der Vergnügen Währung ist: der Reiz der „alles geht“-Szenarien (viele Figuren, freie Rollenwahl, korrumpieren oder reformieren, moralisch grau) **ohne Schule oder Schüler**.
- **Gesetz der Maske:** nichts ohne ausdrückliches Ja; eine Maske heißt „frag mich“.
- Sieben Salons, Treue-Eide mit Glocken, die Regentin, das Festland draußen.
- **Die Rote Schuld:** Schuldner arbeiten ihre Kredite in den Salons ab – der moralische Kern: genießen, ausnutzen oder reformieren.
- Rollen zur Wahl: Neuankömmling, Salon-Mentor, Regent oder Spion vom Festland.
- Alle Beteiligten erwachsen; die Inhaltsfilter des Spielers gelten.

---

## 4. App-Aufbau (gebaut)

### Navigation ✅
**Die Stadt ist die App** (Standard): keine Leiste unten. Man kommt in der eigenen Stadt an; alles ist ein Ort darin. Das **Stadttor** fragt „Wohin?“: nach Velthar (zu den anderen Spielern), in eine Story (laufende oder neue) oder ins Rathaus, wo es zu anderen Dörfern und Städten geht. Das eigene Haus hält Profil, Tasche, Einstellungen und „Alle Bewohner“; der Bauplatz holt neue Begleiter. Storys und Begleiter öffnen sich mit Zurück-Pfeil, Zurück führt immer heim in die Stadt.

**Klassischer Modus** (Einstellungen → Ansicht): die alten vier Tabs **Zuhause · Stadt · Begleiter · Storys**. Die ersten beiden sind gemalte Städte (4a, 4b), die anderen beiden die Register dazu.

- **Zuhause:** deine Stadt im Vollbild. Was gerade zählt – Hinweis bei Bedarf (KI fehlt, Download läuft), Geschenk, „Weitermachen“ (letzter Chat/Story), Tagesfragen, Pip-Tipp – liegt im Blatt „Heute“.
- **Welt:** Dörfer, Welten & Quellen, Skills, Bilder & Erinnerungen, Lernen.
- **Profil:** Spielfigur, Vorlieben & Fragen, Spielstände, Einstellungen.

### Erster Start ✅
Schritt-für-Schritt-Tour statt Fragen-Bombardement: Willkommen → Name → Handy-Check (+ Download-Popup) → KI einrichten → Spielfigur → Was möchtest du erleben? → Erzählstil → Fragen über dich (**eine pro Seite**, überspringbar) → Grenzen (FSK, Romantik, Gewalt) → Benachrichtigungen → Zusammenfassung mit Konfetti. Eule **Pip** (Anstandsdame) kommentiert jede Seite.

### Begleiter ✅
- **Assistent in 7 Schritten:** Start (Vorlage / leer / aus einer Idee per KI) → Name, Symbol, Aussehen (+ Porträt malen) → Persönlichkeit per Grundton + Feinabstimmung → Alltag → Beziehung zu dir → Stimme & Backstory → Vorschau.
- **Charakterdesign-Regler:** liebevoll↔abweisend, fürsorglich↔ignorant, dominant, unterwürfig, passiv↔macht den ersten Schritt, friedlich↔aggressiv, politisch links↔rechts (nur Rollenfigur), Sesselpupser↔abenteuerlustig, intro↔extrovertiert, Stratege, intuitiv, impulsiv.
- **Kategorien:** Freunde, andere Charaktere, Job, Hobbys, Hasst, Affären, Ziele, möchte beibringen, Beziehung zueinander, Frühaufsteher, Lieblingsessen/Rezepte, Getränk, Hassessen, Lieblingsbücher, Backstory, Vorbild-Charaktere.
- **11 Vorlagen** (eigene Figuren): Ysolde (Runenmeisterin), Brann (Jäger), Mirelle (Schmugglerin), Kaelen (Spion), Pim (Knabberwicht), Dagny (Kriegerin), Sorrel (Kräuterfrau), Aurel (Diplomat), Vex (Vertragsdämonin), Juna (Bardin), Meister Harrik (Schmied). Zählen nicht zum Limit von **4 eigenen Kreationen**.
- **Chat:** innere Gedanken (einklappbar), Zuneigungswert, Porträts in den Blasen, Chat wegwischen → Charakterkarte, Partnerperson.
- **Tiefere Figuren:** Kernkonzept (wer/will was/Hindernis), Wunde & inneres Bedürfnis, Geheimnis, Eigenheiten & Gesten, Liebesstil & Bindungstyp, Beispieldialoge, **Interview** (die Figur beantwortet sieben Fragen in ihrer Stimme), **Test-Charakter** (vier knifflige Proben + Urteil).
- **Lebendige Beziehungen:** Beziehungsstufen mit Bogen-Anzeige, Meilensteine mit Banner, Geheimnis-Enthüllung, die Figur merkt sich **Fakten über dich**, gemeinsame Abenteuer fließen in Chats zurück.
- **Arten** ✅: Menschen & Volk · Haustiere · Fabelwesen – Filter in der Begleiter-Liste, wählbar im Assistenten. Haustiere sprechen nicht (DMs nur mit Lauten und Tierlogik).
- **Eigene Haustiere** ✅: Jeder Mensch hat eins (Vex' Mini-Imp Krümel zündet Dinge an, Dagnys Kampfziege frisst Banner …), auch für eigene Figuren.
- **Freischaltbare Begleiter aus Storys** ✅: Brösel (Jahrmarkt), Funzel (Gasthaus), Frostbeule (Spur im Schnee), Ottilie (Versunkene Krone), Odo (Belagerung), Kapitän Rasmus (Piratenhafen). Nach ein paar Zügen schließen sie sich an; Menschen schreiben dir erst ab Zuneigung 10 – Bindung wächst über gemeinsame Abenteuer.
- **Wer kommt mit?** ✅: Lieblings- und Angst-Genres plus Beziehungsstufe; Verweigerungen sind Witze („Ich hab Bohnen auf dem Herd. Für drei Wochen.“), tiefe Bindung schleppt auch Ängstliche mit.
- **Humor** ✅: Regler Todernst↔Albern, Feld „Humor & Running Gag“, Beziehungsstufen mit einem Witz statt nur einer Zahl.
- **Woher kennt ihr euch?** ✅: Beim Mitnehmen und im Assistenten wählbar (Beziehung + gemeinsame Vergangenheit oder eigene Geschichte); zählt als echte Erinnerung und setzt die Start-Zuneigung (Kindheitsfreunde starten nicht bei null).
- **FSK = Detailtiefe** ✅: unabhängig von Romantik (FSK 18 erlaubt volle Detailtiefe bei Horror und düsteren Themen, auch ohne Romantik). **Trigger-Liste** ✅: Themen, die nie vorkommen (Spinnen, Ertrinken … oder eigene).
- **Mehr Einstiegsszenarien** ✅: 21 Szenarien, Filter nach Stimmung (Horror, Romantik, Humor, Mystery, Abenteuer, Intrige, Gemütlich, Strategie); passend zu „Was möchtest du erleben?“ zuerst.
- **Gegenstandsbilder** ✅: Kleiner Offline-Generator malt Pixel-Sprites für Gegenstände ohne passendes Symbol (Material-Wörter bestimmen die Farbe); per Tipp „🎨 Bild malen“ mit der Bild-KI.
- **Easter Eggs** ✅: 12 versteckte Momente (Pims Löffel, Vex' Vertrag, 42, Geisterstunde, „Rahtlev“ …), +25 Münzen, Liste im Profil mit vagen Hinweisen.
- **Taschen & Handel:** Begleiter und Spieler haben ein Inventar; Gegenstände wissen, woher sie kommen („von Pim · 5.11.“); Tausch im Chat mit +/- Anzeige.
- **Lagerfeuer:** Gruppenchats mit 2–4 Begleitern, die auch miteinander reden.
- **Mäxchen** ✅: Lügenwürfeln in der Taverne, ganz ohne KI und Nachrichten; jede Figur hat eine feste Angewohnheit, die beim Lügen öfter zu sehen ist.
- **Werwolf** ✅: Begleiter fragen, wer mag; wer Lust hat, kommt zum Lagerfeuer, zur Ruine oder auf den Marktplatz, Reisende füllen die Runde auf. Das Handy leitet das Spiel und kennt die Karten, die KI schreibt nur, was gesagt wird. Eigene Worte beeinflussen den Verdacht.
- **Chronik:** Zeitleiste der Geschichte mit jedem Begleiter (erstes Treffen, Meilensteine, Geschenke, Abenteuer, was sie über dich wissen).
- **Stimmen:** Begleiter sprechen mit zehn natürlichen Stimmen, passend zur Figur. Offline: Pocket TTS (klein/groß, je Sprache ein Paket; die App misst, ob das große auf dem Handy mitkommt) und Supertonic 3 (ein leichtes Paket für alle Lernsprachen). Freiwillig online: Gemini, Fish Audio, HeyGen über den Server oder Gemini/ElevenLabs mit eigenem Schlüssel; sie spielen hörbare Regieanweisungen aus, und fällt der Dienst aus, spricht das Handy; Sätze der Lernsprache werden in ihrer Aussprache gelesen (`Course.voices`); Vorlesen und Spracheingabe.

### Storys ✅
- **10 Szenarien:** Die Schönheit hat Zähne · Die Versunkene Krone · Glockenfestung unter Belagerung · Maskenball im Salzpalast · Die Spur im Schnee · Jahrmarkt der Totenbeschwörer · Lehrjahre in der Aschemark · Piratenhafen Schwarzwasser · Ein ruhiger Abend · Pims großer Tausch. Passende Begleiter und ein Dorf werden auf Wunsch automatisch mitgenommen bzw. erzeugt.
- Eigene Szenarien; pro Zug **drei nummerierte Entscheidungen** (mutig, vorsichtig, sozial) plus „Selbst schreiben“; **Story-Struktur** (zentraler Konflikt, Akt 1–3, aktueller Beat), NPC-Register, Fraktionen mit eigenen Plänen und Uhren; Begleiter handeln nach ihrer Bindung und kommentieren deine Entscheidungen; Spielzustand (Ort, Zeit, Inventar, Gold, Beziehungen, Quests, Wissen, Verpflichtungen), Spielstand exportieren.
- **Chat importieren und in Story einbetten** ✅ – die Person taucht in der Story auf.
- Eigene Storys löschen sich **nicht mehr** automatisch (die 4-Monats-Regel wurde wieder entfernt).
- **Hintergrundmusik** ✅, auf dem Handy erzeugt, folgt der Szene (ruhig, Taverne, Wald, Mysterium, Gefahr, Kampf, Trauer, Romantik, Nacht, Lagerfeuer). Gezupfte Saiten (Karplus-Strong), Melodie mit Phrasen und Atempausen, Rahmentrommel in Taverne/Kampf, Hall.
- **Soundeffekte** ✅ (abschaltbar, ebenfalls synthetisiert): Senden, Antwort, Seite umblättern, Wahl, Herz wärmer/kälter, Münzen, Gegenstand, Meilenstein, Geheimnis, Stufenaufstieg. Dazu leichtes Vibrieren bei schönen Momenten.
- **Offene Fäden** ✅: Der Erzähler führt unbeantwortete Fragen und gepflanzte Details (state „threads“) und zahlt sie später aus; sie stehen im Zustand und im „Bisher“-Rückblick – der Grund, weiterzulesen.

### Dorf-Generator ✅
Vorgenerierte Dörfer, an die sich der Erzähler halten muss (gegen „jeder Händler hat alles“). Quoten aus den Notizen: je 7 Einwohner ein Händler, je 3,5 eine Wache, je 50 vier Obdachlose, je 23 eine Kneipe, je 2 Händler ein Zauberhändler, je 5 Wachen ein Offizier, je 40 eine „leichte Dame“, je 80 eine Gilde (7 Zunftleute), je 65 ein Unterhaltungsprogramm + Crew, Adlige, Kriminellen-Kette (Taschendiebe → Hehler → Schmuggler → Einbrecher/Wilderer → dunkle Alchemisten → dunkle Magier, Wegelagerer, Schwarzkäufer). Moral: **mit Skrupeln** (Messen, Kurse, Spenden-Quest), **neutral**, **skrupellos** (Kolosseum, Folterkammer, Totenbeschwörer-Jahrmarkt, Sklavenmarkt → Quest „Aufstand“). Jede Person: Name, Geschlecht, Sexualität, Partner, Kinder, Hintergrund, Ziele, Skills, Inventar/Verkaufsware, Haustier, bis zu 20 Beziehungen, Geheimnisse → **geheime Quests** erst bei Vertrauen.

### Skills & Lernen ✅
Skilltree pro Welt, **max. Stufe 30**, alle 5 Stufen eine neue Fähigkeit; Crossover braucht beide Skilltrees. **XP nur fürs Lernen** (Risiko, kreative oder gewaltfreie Lösungen, Entdeckungen); dieselbe Fähigkeit immer wieder bringt immer weniger. Gewalt gegen Wehrlose bringt keine XP, sondern Konsequenzen: **Ruf** pro Ort/Fraktion, Zeugen, Wachen, Preise, Kopfgelder, entsetzte Begleiter. **Lerneinheiten** (z. B. 5 Vokabeln Italienisch) erhöhen Skills und bringen Münzen.

**Sprachen lernen ✅ (v0.28.0):** Kein eigenes Menü, alles im Gespräch. „Bring mir Italienisch bei“ an einen Begleiter genügt (`Course.wish`). Der Lehrstoff kommt nicht von der KI: je Sprache 8 Themen mit je 8 Sätzen, belegt über Tatoeba (`tools/courses`, `Course.kt`). Die App wählt vor jeder Antwort den Satz (`Course.nextDrill`), sagt ihn dem Begleiter oder Erzähler (`Course.chatNote`) und zeigt ihn als kleine Karte darunter (`DrillCard`): kennenlernen, erkennen, bauen, sprechen, am Ende einfach selbst schreiben. Höchstens 8 neue Sätze am Tag, jede dritte Antwort bleibt frei. Wiederkehr nach 1, 3, 7, 16, 35, 80 und 180 Tagen; ein Fehler wirft zwei Stufen zurück. Wer den Satz in irgendeinem Chat selbst benutzt, hat ihn wiederholt. Lehrbücher aus der Bibliothek halten den Begleiter auf Kurs (`Library.lessonNote`). Damit Falsches nicht gelobt wird, bekommt er zu jeder Nachricht die ähnlichsten geprüften Sätze (`Course.close`); Aussprache und Wort-für-Wort-Übersetzung überlässt er der App. Eine Karte erscheint nur, wenn sie zur Antwort passt (`Course.fits`). Schreibt der Spieler in der Lernsprache, prüft das ein eigener Aufruf vor der Antwort (`Course.checkPrompt`/`parseCheck`, gemessen 39 von 40 Fehlern gefunden); die Karte zeigt die Korrektur und einen geprüften Beispielsatz, keine Begründung der KI. In Sprachabenteuern sagen die Leute nur Sätze aus dem Kurs. Klappt die Prüfung nicht, meldet der Begleiter Fehler selbst als `<fix>falsch → richtig = warum</fix>`; angezeigt wird das nur, wenn der Spieler es wirklich geschrieben hat.

### Wirtschaft im Spiel ✅
Münzen, Level/XP, **Chat-Stop** (Freinachrichten pro Tag, 15 bis 100: der Server rechnet sie täglich aus Restguthaben, echten Kosten und Spielerzahl aus, `server/pace.js`; mit Münzen kaufen geht vorerst nicht), Weiterempfehlen (+50 Münzen, zählt der Server: einmal pro Konto und Handy), Tagesfragen (+20 Münzen, eine Vorlieben- und eine RPG-Frage pro Tag). Kein echtes Geld eingebaut.

### Gründe zurückzukommen – ohne Schuldgefühle ✅
Begleiter schreiben dir mit jeder Antwort schon die Zeile, die sie dir später schicken würden; nach 6+ Stunden Pause spricht die Figur zuerst; kleine tägliche Geschenke in deiner Tasche; Tages-Serie mit Gnade (ein verpasster Tag pro Woche zählt nicht), nie Beschämung; höchstens eine persönliche Benachrichtigung pro Tag, bei langer Pause immer seltener, dann Stille.

### Design „Dunkles Buch“ ✅
- Eigene Farben statt Material-You-Pastell: Tinte und warmes Pflaumenschwarz, Antikgold für Wichtiges, Blutrot für den Spieler, Grünspan für Magie; heller Modus als Pergament. Wallpaper-Farben bleiben als Option.
- Schrift: Fraunces für Titel, Literata für die Erzählung, Caveat für Handgeschriebenes, Systemschrift für Bedienelemente (alle drei SIL Open Font License, Lizenzen in `assets/licenses`).
- Goldene Haarlinien, Ornament-Trenner, Kapitelüberschriften, schärfere Formen, sanfte Vignette im Hintergrund.
- Story-Modus als Buchseite: Erzähltext ganzseitig mit goldener Initiale, eigene Züge als kursive Randnotiz, Entscheidungen als Karten mit römischen Ziffern.

### Gefühl im Chat ✅
- Tipp-Anzeige („Ysolde schreibt …“), **Herz-Chip** unter jeder Antwort (♥ +2 / 💔 −1), Banner, wenn eine neue Beziehungsstufe erreicht ist, **Schnellantworten** (drei Vorschläge der Figur zum Antippen), **„Andere Antwort“** für die letzte Antwort (Herzänderung wird zurückgenommen; nicht bei Tausch/Meilenstein), Einstiegskarte bei leerem Chat.
- Gute Nachrichten (Serie, Stufe, Skill-Aufstieg, Tagesfragen) als Banner von oben statt als Hinweis-Dialog.

### KI-Qualität & Halluzinationen ✅ (getestet mit echtem Modell)
- **Live-Test** (`./gradlew testDebugUnitTest -Pvelthar.liveAi --tests '*LiveAiTest*'`): spielt echte Chats/Story-Züge mit den App-Prompts gegen ein freies Modell und schreibt einen Bericht nach `app/build/live-ai/`.
- Gefunden und behoben: offene Tags (`<fact>…` ohne Ende) verloren Fakten/Herzen → toleranter Parser; Phantom-Geschenke („mein goldenes Schwert“) und Gegenstände aus dem Nichts → **Besitz-Check** vor jedem Zug + Abgleich danach (nichts aus dem Nichts, nichts doppelt); vergessene Buchung echter Geschenke → wird erkannt; erfundene gemeinsame Vergangenheit, geratenes Geschlecht, Assistenten-Ton → Regeln „Wahrheit & Gedächtnis“; Erzähler, der aus der Rolle fällt („Entschuldige, das ist nicht möglich“) → ein stiller zweiter Versuch; Wiederholungen → letzte Anfänge werden mitgeschickt; Gold nie negativ.
- **Prompt-Kürzung nach Abschnitten** statt Abschneiden in der Mitte (vorher konnten auf dem Handy die Inhaltsregeln verloren gehen): Inhaltsregeln, Format und harte Spielregeln bleiben immer.
- **Gratis-Cloud ohne Konto** (Pollinations) als Option zum sofortigen Ausprobieren, mit klarem Hinweis, dass sie schwächer und öffentlich ist.

### Eigener Server & Community ✅
- **Velthar-API** (`server/`, läuft auf dem Panel, `https://velthar-api.taymaerz.de`): KI-Proxy – der OpenRouter-Schlüssel liegt nur auf dem Server, die App braucht keinen Schlüssel und kein Konto mehr. Faire Tageslimits pro Gerät (zufällige Installations-ID, nur gehasht gespeichert), Chats werden weder gespeichert noch protokolliert. Auch Cloud-Bilder laufen darüber.
- **Community-Figuren**: teilen (nur Bogen, Wesenszüge und Vorlagen-/KI-Porträt – nie Chats, Erinnerungen oder Fakten über dich), stöbern (Angesagt/Beliebt/Neu, Suche, 18+-Schalter), übernehmen (zählt nicht zum Limit), liken, melden. Harte Grenzen per Regel (Minderjährige, Schule, Zwang), danach KI-Prüfung (reale Personen, Hass, Spam); gemeldete Figuren verschwinden bis zur Prüfung; Admin-Warteschlange.
- **Porträts**: 25 mitgelieferte Bilder (alle Vorlagen + 14 allgemeine), eigenes Foto aus der Galerie (bleibt auf dem Handy, wird nie geteilt), oder KI malt.

### Komfort ✅
- Langes Drücken auf eine Nachricht: kopieren, vorlesen, ab hier löschen (Herzänderungen werden zurückgenommen).
- „Weiter“-Knopf: Ist das Feld leer, erzählt die Figur von sich aus weiter.
- Entwürfe bleiben pro Chat erhalten, Tagestrenner im Chat, Textgröße (A− bis A++), Sicherung & Wiederherstellung als Datei (ohne Schlüssel/PIN), Figur als Text kopieren und wieder einfügen, Nachfrage vor dem Löschen einer Figur.

### KI-Technik ✅
- **Mehrere Anbieter mit automatischem Ausweichen:** OpenRouter (gratis-Modelle), Google Gemini, Groq, eigener Server (Ollama/LM Studio), Claude (bezahlt), **KI auf dem Handy** (LiteRT-LM: Qwen 3.5, Gemma 4). Anbieter im Limit bekommen eine Pause statt Wiederholungen.
- **Multi-KI-Pipeline** („KI schreibt andere KI an“): Drehbuch → Autor → Stil & Abgleich (Overseer prüft Charakter, Welt, Regeln, Allmacht). Abschaltbar, Helfer laufen auf dem günstigsten Modell.
- **Effizienz:** Geräte-Check entscheidet, welche Aufgaben das Handy übernimmt; laufende Zusammenfassung statt endloser Verläufe; Prompt-Caching; kurze Antworten; Zustand nur als Änderungen.
- **Bilder:** drei Wege – **auf dem Handy** (Stable Diffusion 1.5, offline, gratis), **Gratis-Cloud** (Pollinations, ohne Konto) oder **Premium** (OpenRouter-Bildmodelle, schicken das Porträt als Referenz mit, damit Figuren gleich aussehen). Jede Figur hat ein festes Bild-„Aussehen“ und einen festen Seed. Galerie „Bilder & Erinnerungen“.
- Download-Popup (WLAN oder mobile Daten), Hintergrund-Downloads.

### Sonstiges ✅
Code-Sperre mit eigenem Startbildschirm, mehrere Spielstände, Filter (FSK 12/16/18, Romantik, Gewalt 0–3, Blut, Gore, Beleidigungen, freie Eingabe, Crossover, Zeitfenster 50–150 Jahre), Benachrichtigungen (Tagesfragen, Begleiter melden sich im Charakter nach 2 Tagen, Antwort fertig, Modell geladen), Material 3 Expressive mit Material You, **Deutsch/Englisch** umschaltbar, neues Logo (goldenes V über Mondsichel mit Blutstropfen), GitHub-CI baut die APK, signiert immer mit demselben Schlüssel (Updates lassen sich installieren), Nightly-Release bei jedem Push auf `main`, volle Releases bei Commits mit `vX.X.X`.

### Tester-Feedback 30.11.–02.12.2026 (David) ✅ (0.17.0)
- **Inventar wanderte komplett zur Figur** (Antwort auf „.“): Gegenstände wechseln nur noch den Besitzer, wenn Spieler oder Antwort sie erwähnen; Platzhalter („Gegenstand“) und zerbrochene Namen werden aussortiert.
- **Eine Tasche für alles:** Chats und Abenteuer teilen das Inventar des Spielers (alte Story-Gepäcke werden einmalig übernommen). Was der Spieler in einer Story kauft oder nimmt, landet bei ihm – nicht beim Begleiter.
- **Optionen fehlten** („OPTION:“ ohne Knöpfe): toleranter Parser (Überschrift + Liste, „Option 1:“ …); fehlen sie trotzdem, schlägt ein Helfer im Hintergrund drei vor.
- **Story-Übersicht** (ⓘ): Zustand, Gold, Ort, deine Tasche, Begleiter mit Haustieren und Gepäck, Hinweis, dass Kaufen/Handeln per „Selbst schreiben“ geht.
- **Warteschlange** statt gesperrter Knöpfe: Mehrere Chats/Storys gleichzeitig – die Antworten warten nacheinander, der offene Chat kommt zuerst.
- **„Antwort holen“**, wenn eine Nachricht unbeantwortet blieb (gratis, verschwindet, sobald die Antwort da ist – kein Gratis-Neuwürfeln).
- **Vorlesen pausieren/fortsetzen/stoppen.**
- **Händler verkaufen** ✅ (`game/Shop.kt`): Was „Im Angebot“ steht, kostet 5–20 Münzen, Magisches (✦) 30–50, und liegt danach in der Tasche. Begleiter und Erzähler wissen davon.
- **Leuten helfen** ✅ (`game/Errands.kt`): Reden und Textabenteuer sind der Kern. Wer Hilfe braucht, bietet „Dabei helfen: Abenteuer beginnen“ (Szene um ihr Problem). Daneben kleine Aufträge ganz ohne KI, zu Fuß: bringen, fragen, besorgen; 15 Münzen, einer gleichzeitig, drei am Tag, pro Person einer die Woche. Die Szenen kennen den laufenden Auftrag.
- **Zu zweit unterwegs** ✅ (`game/Partner.kt`): Im Rathaus „Wer kommt mit?“. Die Begleitfigur läuft auf der Karte und in 3D neben dir, sagt beim Ankommen einen Satz (KI, höchstens 12 am Tag, je Ort einmal) und ist in den Szenen dabei. Ihr Tagesplan wartet solange, und der private Chat weiß, wo ihr gerade seid.
- **Die Stadt erinnert sich** ✅ (`game/Known.kt`): Wer in deinem Textabenteuer vorkam, trägt 💬, begrüßt dich wie jemand, der dich kennt, und zeigt „Zuletzt in deiner Geschichte“. Der offene Auftrag aus der Geschichte steht auf der Karte und in 3D und führt zurück in die Szene.
- **Pip erklärt** Münzen, Freinachrichten, Stufe, Flammen und Herzen (Antippen auf Start, „Was bringen die Herzen?“ bei den Begleitern).
- **Sprachen lernen:** Fragt der Spieler nach einer echten Sprache oder harmlosem Wissen, bringt die Figur es korrekt bei (echte Wörter, Aussprache, Übungen) statt alles in Runen zu verwandeln; Code und gefährliche Anleitungen bleiben draußen.
- **Rollenverwechslung** („erklär du mir“ → „erklär du mir“): Erinnerung „DU bist X, der Spieler ist du“ in jedem Zug. Abenteuer fließen mit der letzten Szene in den Chat ein.

**Noch offen aus dieser Runde 💡:** Lieder als Noten + Akkorde im „Liederbuch“ und als 8-Bit-Stück in einer wachsenden Hintergrundmusik-Bibliothek; automatischer Gruppenchat pro Abenteuer, in dem Begleiter auch von sich aus schreiben; Handy-KI auf zwei getestete Modelle beschränken (sonst Cloud); sichtbares Nutzungslimit für die Cloud-KI; Pronomen-Fehler der kleinen Modelle; Gedächtnis bei sehr kleinen Kontextfenstern.

**Feedback-Runde 10.12.2026 (David):**
- **Antwortvorschläge lesbar und editierbar:** Vorschläge im Chat brechen um statt abgeschnitten zu werden; Antippen legt sie ins Textfeld zum Anpassen, ➤ sendet direkt. In Storys hat jede Option einen ✏️-Knopf („als Entwurf übernehmen“).
- **Laster & kleine Sünden:** neue Kategorie mit Auswahlchips (nikotinabhängig, Naschkatze, flucht, Notlügen, eitel …) plus Freitext. Jede Vorlage hat welche (Pim: nikotinabhängig). Prompt: beiläufig zeigen, nie moralisieren.
- **Dominanz getrennt:** „Dominant/Unterwürfig im Alltag“ und neuer Regler „Bei Nähe/im Bett: Hingebungsvoll ↔ Dominant“.
- **Initiative unabhängig vom Geschlecht & Abstufung statt Schalter:** Reglerwerte gehen als Stärke in Worten in den Prompt („spürbar, aber verspielt“ / „deutlich“ / „stark“); Regel, dass Frauen nicht automatisch passiv sind und Flirt ein Hin und Her ist.
- **Abenteuer ohne dich:** Ab 2 Tagen offline erleben bis zu 4 Begleiter je 1–3 chaotische Abenteuer (Obergrenze 3), steigen pro Abenteuer eine Stufe, bringen evtl. etwas mit; steht in der Chronik und im Eigenleben, Startbildschirm zeigt „Ohne dich war was los“.
- **Abneigung erlaubt:** neue Stufe ABNEIGUNG (≤ −60), Figuren müssen dem Spieler nicht gefallen.
- **Gedächtnis-Fixes:** Figur kennt ihr eigenes Geschlecht (aus Aussehen/Beschreibung) und ihr aktuelles Outfit in jedem Zug; Kleidung ändert sich per <outfit>-Tag und wird gespeichert.
- **Ampel & Safeword:** 🟢/🟡/🔴 (oder grün/gelb/rot) und ein eigenes Safeword wirken in Chat, Lagerfeuer und Story; die Anweisung geht mit genau diesem Zug an die KI und hat Vorrang vor Rolle und Szene. Kostet keine Nachricht. Auch im Chat-Menü.
- **Karte kennt laufende Szenen:** <where> im Chat und der Ort aus Storys halten den Tagesplan 12 Std. an („ist bei dir · auf dem Schiff“).
- **Jahrmarkt der Totenbeschwörer** näher an Velthar (Versunkene Krone, Messing/Dampf, Eintritt kostet eine Erinnerung).
- **Pop-up-Gruppen:** Fällt im Privatchat der Name eines anderen Begleiters, erscheint „🔥 X dazuholen“ – eine Gruppe mit dem bisherigen Gesprächskontext entsteht und verschwindet nach zwei ruhigen Tagen wieder.

---

## 4a. Velthar ist eine Stadt (Konzept 12.12.2026)

**Ein Satz:** Die App ist kein Menü mehr, sondern ein Ort. Du stehst in einer Stadt. Deine Begleiter leben darin. Andere Spieler laufen durch dieselben Gassen. Storys beginnen am Stadttor.

Die drei Hauptsachen der App – **Mitspieler, Storys, lebendige Figuren** – sind keine getrennten Funktionen mehr, sondern drei Dinge, die am selben Ort passieren.

### Zwei Städte, ein Bild
Beide Städte sind dieselbe gemalte Karte von oben: Wege, Häuser mit Dächern, Bäume, Wasser, am Abend leuchten die Fenster (echte Uhrzeit). Figuren sind runde Porträts, die zu ihrem Ort **laufen**.

1. **Velthar – die Stadt aller Spieler** (Tab „Stadt“) ✅
   - Jeder, der online ist, steht als Figur an einem Ort. Tippst du auf einen Ort, läufst du hin – die anderen sehen es.
   - **Stadtgespräch:** der Chat unter der Karte. Was jemand sagt, erscheint als Sprechblase über seiner Figur.
   - **Jeder Ort kann etwas:**
     ⛲ Marktplatz – reden, Leute treffen · 🍺 Taverne – Tische (offene Abenteuer), „suche Gruppe“ · 🏰 Stadttor – aufbrechen: gemeinsames Abenteuer oder eigene Story ·
     🕊️ Rabenturm – Briefe (Direktnachrichten) und Freunde · 🎭 Maskenhaus – Figuren der Community · 🌿 Gärten – einfach da sein · 🏠 Heimweg – in deine eigene Stadt.
   - **Stadtleute:** Wirtin, Herold, Torwache, Krämerin und der Postrabe stehen immer da und reden – für alle Spieler dieselben Sätze zur selben Zeit. Die Stadt ist nie leer.
   - **Begleiter an deiner Seite:** du nimmst eine deiner Figuren mit; alle sehen sie neben dir („Tess mit 🦉 Pip“). Mehr als Name und Emoji verlässt das Handy nicht.
   - Ohne Konto siehst du die Stadt und die Stadtleute; mitreden und sichtbar sein braucht ein Konto (Handle, kein E-Mail).
2. **Deine Stadt** (Tab „Zuhause“) ✅ – ausgebaut in 4b
   - Dieselbe gemalte Karte, aber privat: hier leben deine Begleiter ihren Tag (Eigenleben), treffen sich, reden ohne dich, laden zum Lagerfeuer.
   - Das Stadttor führt nach Velthar („3 Spieler in der Stadt“), der Heimweg in Velthar führt zurück.

### Wie alles zusammenhängt
- **Wer du bist:** deine Spielfigur ist dein Held in gemeinsamen Abenteuern (vorausgefüllt).
- **Wer bei dir ist:** dein Begleiter läuft in Velthar neben dir.
- **Was du erlebt hast:** nach einem gemeinsamen Abenteuer wissen deine Begleiter davon und fragen nach („Du warst mit Bob am Nebelhafen?“).
- **Storys:** im Story-Regal stehen eigene Storys und gemeinsame Abenteuer nebeneinander; der Erzähler wartet, bis alle gezogen haben.
- **Start der App:** wer ein Konto hat, steht beim Öffnen in Velthar; sonst zu Hause.
- Navigation: **Zuhause · Stadt · Begleiter · Storys**.

### Die Stadtwache (Moderation) ✅
`/admin` ist ein Arbeitsplatz, kein Formular: **in der Mitte läuft das Stadtgespräch live**, links die Meldungen und alle Räume, rechts der Mensch, um den es geht.
- Jede Zeile hat ihre Knöpfe direkt daneben: entfernen, verwarnen, stumm, sperren – mit Grund aus einer Liste statt Tipparbeit.
- Gemeldete Zeilen leuchten im Gespräch auf; die Meldung wird dort entschieden, wo man den Zusammenhang sieht.
- Die Wache kann **als Stadtwache sprechen** (Ansage im Chat) und den **Langsam-Modus** schalten.
- Direktnachrichten sieht die Wache nur, wenn darin eine Zeile gemeldet wurde.
- Übersicht, Spieler, Figuren, Protokoll, Automod und Team bleiben als Seiten daneben.

### Bewusst noch nicht
💡 Freunde in ihrer Stadt besuchen · 💡 Handel zwischen Spielern · 💡 Benachrichtigung bei neuen Briefen. (Die eigene Stadt ausbauen: siehe 4b.)

---

## 4b. Die Stadt ist die Oberfläche (UI-Konzept 12.12.2026)

**Ein Satz:** Es gibt keine Menüs mehr, nur Orte. Alles, was die App kann, hat eine Adresse in einer der beiden Städte – man geht hin, statt zu suchen.

4a hat aus der App einen Ort gemacht. 4b macht den Ort zur ganzen Bedienung: Die Städte sind nicht mehr ein Bild *auf* einer Seite, sie *sind* die Seite.

### Leitregeln
1. **Orte statt Menüs.** Jede Funktion wohnt in einem Gebäude. Wer etwas sucht, fragt sich „wo wäre das in einer Stadt?“ – Briefe im Rabenturm, Storys in der Bibliothek, Aufbruch am Tor, das Eigene im eigenen Haus.
2. **Zwei Städte, ein Baukasten.** Zuhause und Velthar bestehen aus denselben Modellen, denselben Figuren, demselben Licht. Wer eine Stadt versteht, versteht beide.
3. **Draußen und drinnen.** Draußen sieht man, *wer wo ist*. Drinnen sieht man, *was man dort tun kann* und wer mit im Raum steht. Ein Tipp auf ein Haus führt hinein.
4. **Die Stadt lebt ohne Tippen.** Rauch steigt, Wasser glitzert, Vögel ziehen, nachts tanzen Glühwürmchen; Figuren gehen ihren Tag ab. Öffnen und zusehen ist schon etwas.
5. **Nichts geht verloren.** Alles Bisherige bleibt erreichbar: über seinen Ort und zusätzlich über die Register (Begleiter, Storys) als Liste.
6. **Bauen heißt Bedeutung.** Was der Spieler baut, ist kein Schmuck. Ein Gebäude ist ein neuer Ort im Tag der Begleiter – sie gehen hin, treffen sich dort, erzählen davon.

### Bildsprache: die Modelle ✅
- **Gebäude** sind gezeichnete Modelle, keine Symbole: Wand mit Schattenseite, Sockel, Ziegeldach mit heller und dunkler Seite, Tür mit Knauf, Fenster mit Kreuz, Schornstein. 31 Modelle (seit 27.12. mit Feldern und Windmühle): Rathaus mit Uhrturm und Anschlagbrett, Fachwerkhaus, Steinhaus, Hütte, dein Haus mit Turm und Fahne, Laden mit Markise, Wohnblock, Gasthaus mit Schild und Fässern, Rabenturm, Tempel mit Spitzturm, Säulenhalle (Bibliothek, Uni, Kirche), Maskenhaus, Werkstatt/Stall, Stadttor mit Mauer, Brunnenplatz, Brunnen, Marktstände, Hain, Flussufer mit Steg und Boot, Gärten, Bauplatz, Badehaus, Bühne, Sternwarte, Aussichtsturm, Zeltlager, Ruinen, Glimmerkrater, Bunker.
- **Figuren** haben einen Körper: Umhang in der eigenen Farbe, das Porträt als Kopf. Tiere liegen flach am Boden. Der Begleiter eines Spielers läuft als kleinere Figur neben ihm. Gehen wippt, Stehen atmet.
- **Welten** haben ihren eigenen Boden: Velthar ist grün, mit Fluss und Tannen; Halvern ist gepflastert; die Aschezeit ist Staub und Schrott.
- **Licht** folgt der echten Uhrzeit: Abends sinken die Farben ins Blaue, Fenster und Laternen glühen. Ein Fenster bleibt dunkel und der Schornstein kalt, wenn niemand zu Hause ist.
- **Kamera:** Die eigene Stadt ist größer als der Bildschirm. Ziehen verschiebt, zwei Finger zoomen; die Stadt merkt sich, wo du zuletzt hingesehen hast.
- **Innenräume** sind eigene Bilder: Wand, Dielen, ein Fenster mit dem Himmel der echten Uhrzeit, Möbel, die zum Ort passen (Kamin, Tresen und Fässer, Regale, Werkbank, Altar, Brieffächer, Backofen, Becken, Fernrohr). Orte unter freiem Himmel bekommen eine Ansicht statt eines Raums (Markt, Wald, Ufer, Garten, Torbogen, Lager, Ruinen).

### Zuhause – deine Stadt (Tab 1) ✅
Vollbild, keine Karten zum Scrollen. Oben: Gruß, Uhr, Münzen/Nachrichten/Level. Unten: die Bewohnerleiste (wer ist wo) und der Knopf „Heute“.

- **Dein Haus** (Turm und Fahne) steht dort, wo auf der Karte „Zuhause“ ist. Drinnen: Profil & Spielfigur, Tasche, Bilder & Erinnerungen, Chronik, Vorlieben, Einstellungen. Wer gerade „bei dir“ ist, steht in deiner Halle.
- **Ein Haus pro Begleiter.** Es entsteht mit dem Einzug. Wer „zu Hause“ ist, steht vor der eigenen Tür. Drinnen: die Stube, der Bewohner (oder ein Zettel, wo er gerade ist), Reden, Tagesplan, Chronik, Bearbeiten, „Mit nach Velthar nehmen“.
- **Der Bauplatz.** Es gibt immer genau ein freies Grundstück mit Schild. Dort entscheidet sich, wie die Stadt wächst: *Wer zieht ein?* (Begleiter erschaffen, fertige Figur, aus dem Maskenhaus) – oder ein **Stadtgebäude** für Münzen.
- **Stadtgebäude** (7): Brunnenplatz 40 · Bäckerei 60 · Stall 80 · Aussichtsturm 90 · Badehaus 100 · Bühne 120 · Sternwarte 150. Jedes ist ein echter Ort im Eigenleben, mit eigenen Tätigkeiten und Neigungen: Tiere mögen Stall und Brunnen, Nachteulen die Sternwarte, Gesellige das Badehaus. Münzen bekommen damit ein Ziel, das man sieht.
- **Orte der Karte** (Markt, Taverne, Bibliothek …): drinnen steht, wer gerade da ist und was er tut. Sitzen zwei oder mehr zusammen, kann man sich **dazusetzen**. Dazu hat jeder Ort seine feste Tür (Tabelle unten).
- **Heute:** ein Blatt von unten mit allem, was jetzt zählt – Hinweise, Geschenk, Neuigkeiten nach Abwesenheit, Treffen, Freundschaften, der Bote, Belauschtes, Weitermachen, Tagesfragen, Pip. Die Zahl am Knopf sagt, wie viel wartet.
- Leben Begleiter in mehreren Welten (Velthar, Halvern, Aschezeit), hat jede ihre eigene Stadt; oben wechselt man zwischen ihnen.

### Velthar – die Stadt aller (Tab 2) ✅
Velthar ist eine eigene Stadt, nicht eine zweite Heimatstadt: **ummauert und gepflastert**, mit Türmen, einem Stadttor in der Südmauer und Häusern dicht an dicht zwischen den Vierteln. Die Stadt füllt den ganzen Schirm (ziehen, zoomen); das Gespräch liegt als Blatt darüber.

- **Hinein geht's durchs Tor:** Wer zu Hause auf das Stadttor tippt, steht in Velthar am Tor. Wer in Velthar den Heimweg nimmt, ist zu Hause. Dein Haus zu Hause hält Profil, Einstellungen und alles Eigene.
- **Jedes Viertel hat sein eigenes Gespräch.** Was du auf dem Marktplatz sagst, hört die ganze Stadt; in der Taverne, an der Bühne, am Hafen hören dich nur die, die dort stehen. So bleibt es auch mit vielen Leuten lesbar. Der Server kennt die Viertel (`lobby-<ort>`) und legt sonst keine Räume an.
- **Platz für Menschenmengen:** vor jedem Viertel ein Platz, auf dem bis zu 18 Figuren in drei Reihen stehen, dahinter „+N“. Am Ortsschild steht, wie viele dort sind – gezählt über alle, nicht nur über die, die der Server mitschickt (bis zu 400, die Nächsten und Freunde zuerst).
- **Leute finden:** „Wer ist in der Stadt“ – Suche nach Name oder @handle, nach Vierteln geordnet, dein Viertel zuerst, „Hingehen“ führt dich hin.
- **Velthar wächst mit seinen Spielern.** Zuerst nur der Kern: Marktplatz, Taverne, Rabenturm, Gärten, Maskenhaus. Ab 20 Spielern in der Stadt rücken die Mauern hinaus und das Bühnenviertel öffnet: Bühne, Bibliothek, Hafen am Fluss. Einmal gewachsen, bleibt die Stadt so groß, solange du da bist; wer in einem Viertel steht, das dein Velthar noch nicht hat, steht bei dir auf dem Marktplatz.
- Jeder Ort öffnet auf Wunsch („Was gibt's hier?“, oder ein zweites Tippen) sein Blatt mit **Innenbild**: die Wirtin hinter dem Tresen, der Rabe bei den Brieffächern, die Wache im Torbogen – und die Spieler, die gerade dort stehen.

### Wo ist was?
| Was | Ort | Stadt |
|---|---|---|
| Hilfe: wo ist was, wie geht was | Pips Baumhaus | Zuhause |
| Kleiderschrank | Dein Haus · Haus des Begleiters | Zuhause |
| Profil, Spielfigur, Vorlieben, Einstellungen | Dein Haus (oder Avatar oben) | Zuhause |
| Tasche | Dein Haus · Markt | Zuhause |
| Bilder & Erinnerungen | Dein Haus · Werkstatt | Zuhause |
| Chronik | Dein Haus · Tempel | Zuhause |
| Mit einem Begleiter reden | seine Figur · sein Haus · Bewohnerleiste | Zuhause |
| Tagesplan, Bearbeiten | sein Haus | Zuhause |
| Begleiter erschaffen oder holen | Bauplatz · Werkstatt | Zuhause |
| Stadt ausbauen | Bauplatz | Zuhause |
| Eigene Storys | Bibliothek · Stadttor · Register „Storys“ | Zuhause |
| Andere Dörfer & Städte besuchen | Rathaus · Stadttor | Zuhause |
| Lernen, Quellen | Bibliothek | Zuhause |
| Skills | Werkstatt | Zuhause |
| Treffen der Begleiter | der Ort, an dem sie sitzen · „Heute“ | Zuhause |
| Nach Velthar | Stadttor | Zuhause |
| Stadtgespräch | Marktplatz (alle hören es) · jedes Viertel hat sein eigenes | Velthar |
| Leute finden | „Wer ist in der Stadt“ oben | Velthar |
| Tische, gemeinsame Abenteuer | Taverne · Stadttor | Velthar |
| Briefe, Freunde | Rabenturm | Velthar |
| Figuren der Community | Maskenhaus | Velthar |
| Zurück nach Hause | Heimweg | Velthar |

### Bedienung & Zugänglichkeit
- Tippziele mindestens 48 dp. Jedes Gebäude und jede Figur hat einen Namen für Screenreader („Lyra · in der Bibliothek, liest“).
- Wer keine Karte bedienen will, kommt ohne sie aus: Bewohnerleiste, „Heute“ und die beiden Register führen als Liste überallhin.
- Bewegung bleibt sparsam: 20 Bilder pro Sekunde, nur Rauch, Wasser und Figuren; das Stehende wird einmal gemalt. Keine pulsierenden Punkte.
- Text bleibt lesbar: Ortsnamen auf dunklem Schild, Sprechblasen auf Flächenfarbe.

### Bewusst noch nicht
💡 weitere Ringe für Velthar (Tempelberg, Badehaus, Sternwarte), wenn es voller wird · 💡 Freunde in ihrer Stadt besuchen · 💡 Häuser umgestalten und ausbauen (Stufen, Farben) · 💡 freie Deko · 💡 Jahreszeiten und Wetter · 💡 Handel zwischen Spielern.

---

## 4d. Reisen: Dörfer und Städte zum Hineingehen (27.12.2026) ✅
**Ein Satz:** Ein Dorf ist kein Text mehr, sondern ein Ort wie die eigene Stadt.

- **Rathaus:** steht auf jeder eigenen Karte. Drinnen hängt die Karte: eigene Dörfer, Städte anderer Welten, die eigenen anderen Städte. Hier schickt man auch einen **Kundschafter** los, der ein neues Dorf findet.
- **Dörfer:** Aus dem erzeugten Dorf wird ein begehbarer Plan (`game/Travel.kt`): Dorfplatz, Tor, Markt, Kneipe, Rathaus, je nach Bewohnern Zauberladen, Zunfthaus, Herrenhaus, Unterhaltung, das „Blinde Auge“, Waldrand und das Wahrzeichen. Bis zu neun Familien haben ein Haus. Alle folgen der Uhr: mittags Markt, abends Kneipe, nachts Bett.
- **Städte:** Wahrstadt, Sankt Immer, Neonia, Liedmark und Carmesin (nur Erwachsene) sind von Hand gebaut (`game/Cities.kt`).
- **Umsehen ist gratis und ohne KI.** Erst „Ansprechen“ oder „Hier eine Szene spielen“ beginnt eine Szene. Pro Ort läuft **eine** Story weiter; die erste Szene ist frei, danach zählt jede wie eine normale Nachricht.
- **Fremde erzählen nicht alles:** Man sieht Beruf, Gerede, Ware und Sorgen, aber keine Geheimnisse; wer krumme Dinge dreht, sagt es nicht. Das Einwohnerregister im Dorfrathaus kennt alles.
- **Kinder** gehören zum Dorfbild, werden aber nicht angesprochen und kommen in Liebesdingen nicht vor.

## 4e. Laufen, Räume und Bilder von selbst (27.12.2026) ✅
**Ein Satz:** Man ist in der Stadt, statt auf sie zu schauen.

- **Laufen:** Die eigene Figur steht in jeder Stadt (`ui/Walk.kt`). Boden, Tür oder Leute antippen: Sie geht über die Straßen dorthin, die Kamera folgt. In Dörfern und Städten gibt es dazu einen Steuerknüppel; steht man vor einem Haus, erscheint der Knopf zum Eintreten. Kein Weg dauert länger als rund zwei Sekunden.
- **Räume:** Man kommt zur Tür herein und läuft auch drinnen umher: Boden antippen, oder jemanden, um hinzugehen und zu reden. Kaminfeuer, Kerzen, Licht und Mond durch die Fenster, Vorhänge, Kronleuchter, eine schlafende Katze.
- **Das Szenenbild über jeder Story** (`ui/SceneBanner.kt`) malt Ort, Stunde und Wetter aus dem Spielstand, mit dir und deinen Begleitern: sofort, offline, ohne KI. Regen und Schnee fallen, drinnen sieht man sie durchs Fenster. Nennt der Erzähler einen Ort, den kein Raum trifft, bleibt es weg. Abschaltbar im Menü der Story.
- **Bilder von selbst:** An einem neuen Ort oder nach einer Weile malt das Bildmodell ungefragt ein Bild und legt es zu der Nachricht, die es zeigt. Standard „Wenn gratis“: nie mit bezahltem Guthaben. In Carmesin gar nicht. Fehler bleiben still.
- **Leistung:** Die Stadt wird einmal im Hintergrund gemalt und als Bild behalten; nur was lebt (Rauch, Mühle, Passanten, Vögel, Wolken) wird laufend gezeichnet.

## 4f. Durch die Straßen: dritte Person (27.12.2026) ✅
**Ein Satz:** Dieselbe Stadt, aber man läuft selbst hindurch.

- **Zwei Ansichten, ein Knopf:** Oben rechts schaltet man zwischen der Karte von oben und der Straße um; die Wahl bleibt gespeichert. Man steht danach am selben Ort. Gilt für die eigene Stadt, Dörfer und Städte.
- **Steuerung:** Daumen links läuft (ganz ausgelenkt: rennen), jeder andere Finger dreht die Kamera, zwei Finger holen sie näher. Wer nahe steht, bekommt einen Knopf zum Reden, wer vor einer Tür steht, einen zum Eintreten. Namensschilder kann man antippen.
- **Kein zweiter Plan:** `ui/street/StreetTown.kt` baut die Stadt in 3D aus denselben Häusern, Straßen und Leuten wie die Karte (1 m = 6 dp). Häuser rücken neben die Straße und schauen auf sie. Tageszeit und Lichter wie auf der Karte.
- **Technik:** OpenGL ES 3 auf dem Handy, keine Modelle zum Herunterladen, kein Server. `Street.kt` (Laufen, Wände, Kamera, was zu zeichnen ist) kommt ohne Android aus und ist getestet; `StreetScreen.kt` zeichnet nur. Kann ein Handy das nicht, sagt die App es und führt zurück zur Karte.
- **Bilder ohne Handy prüfen:** Mit `VELTHAR_STREET=<Ordner>` schreiben `StreetTest` und `ScreenshotTest` Stadt, Shader und Kamera heraus; ein Browser mit WebGL 2 zeichnet daraus dasselbe Bild.
- **Hinter der Tür:** 16 Arten von Räumen in 3D (`RoomTown.kt`): Wohnhaus, Kammer, Taverne, Bibliothek, Werkstatt, Tempel, Theater, Laden, Backstube, Bad, Sternwarte, Stall … Fenster sind echte Öffnungen, durch die Sonne fällt und man hinaussieht. Möbel sind Türen: Schrank (Kleiderschrank), Truhe (Tasche), Bücherregal (Chronik, im Dorfrathaus das Einwohnerregister), die Karte im Rathaus (Reisen). Alles Übrige eines Ortes liegt unter „Mehr“.
- **Figuren sehen aus wie beschrieben:** Haar, Haut, Kleidung und Hut kommen aus dem Aussehen des Charakters (`Dress.kt`, Wörter auf Deutsch und Englisch). Sagt der Text nichts, bleibt es bei den Farben der Figur.
- **Orte unter freiem Himmel** (`ui/street/PlaceTown.kt`): Markt, Wald, Wasser (mit Steg zum Hinauslaufen), Garten, Tor, Platz, Lager, Ruinen, Bühne und Aussichtspunkt sind eigene Szenen in 3D, man betritt sie wie ein Haus und geht am Wegweiser wieder hinaus.
- **Menschen statt Puppen** (`ui/street/People.kt`): 16 Körper mit eigener Kleidung und Frisur (Wirt, Köchin, Bauer, Schmied, Wache, Greis, Großmutter, Magier, Adliger, Kind, Stadtleute …). Welcher es wird, sagen Beruf, Emoji oder die Beschreibung der Figur; Haarlänge, Bart, Hut, Kapuze, Helm und Farben kommen ebenfalls aus der Beschreibung. Sie blinzeln, sehen sich um und beugen Knie und Ellbogen. Nur wer am nächsten steht, wendet sich dir zu: Ein ganzer Platz, der starrt, war gruselig.
- **Wetter und Jahreszeiten** ✅ (`ui/street/Climate.kt`): Schnee von Dezember bis Februar, buntes Laub ab Ende September, Regen das ganze Jahr. Alle drei Stunden neu, für alle gleich. Neonia hat Regen statt Schnee, in der Aschezeit fällt Asche, in Sankt Immer ist immer Sonntag.
- **Noch nicht:** Velthar selbst.

---

### Bild und Weltenskins ✅
- **Licht** (`Shaders.kt`, OpenGL ES 3): PBR-Texturen werden beim Start auf dem Handy gebacken, dazu Schatten, ebene Spiegelungen in Wasser und Pfützen, Nebel mit Lichtstrahlen, Glühen, Farbkorrektur. Leute haben eigene Haltungen.
- **Weltenskins** (`Skin`, Palettenknopf in der dritten Person): Realistisch (gratis), Erster Prototyp 60, Anime 150, Pixel-Art 150 Münzen. Einmal kaufen, jederzeit wechseln. Neutrale Namen, keine fremden Marken.
- **Anime** soll nach Handzeichnung aussehen: Tuschelinien, die atmen und unterschiedlich dick sind, Schraffur am Schattenrand, Pinselflächen im Hintergrund, Papierkorn, Figuren auf 12 Bildern pro Sekunde.
- **Pixel-Art** rechnet wirklich mit 384 Punkten Höhe, gesetzten Mustern und 8 Bildern pro Sekunde.

## 4g. Zufalls-Sticker (27.12.2026) ✅

- `stickers/StickerArt.kt` würfelt Rezepte (Motiv, Stimmung, Spruch, Saat) und zeichnet sie mit Canvas, 512 × 512, durchsichtig, weißer Rand. Kein Netz, keine KI, keine Kosten. Dasselbe Rezept gibt immer dasselbe Bild. In einem Wurf kommt keine Kombination aus Motiv und Stimmung doppelt vor. Begleiter tragen Haar- und Kleiderfarben aus ihrer Beschreibung; Porträts gibt es als Abzeichen.
- `StickerPacks` legt Pakete in `files/stickers/<id>` ab, je Profil. Galerie: PNG im Album „Velthar“, ab Android 10 ohne Erlaubnis.
- WhatsApp liest über `StickerProvider` (Regeln aus github.com/WhatsApp/stickers: 3–30 Stück, WebP unter 100 KB, Vorschau unter 50 KB). Telegram bekommt `CREATE_STICKER_PACK`. Alles andere über das Teilen-Menü.
- „Von selbst“ heißt: Galerie sofort, Messenger öffnen sich nach dem Wurf. Die Bestätigung dort kann keine App überspringen.

- **Erlebtes als Sticker** ✅: Stufen, Serien, Lieblingsmomente, neue Begleiter, Easter Eggs, Fähigkeiten und besuchte Orte landen mit Datum im Album (abschaltbar), jedes nur einmal.

## 5. Ideen aus den ursprünglichen Notizen – noch offen

| Idee | Status | Kommentar |
|---|---|---|
| Videocalls / Audiocalls mit Charakteren (gegen Münzen pro Minute) | ✅ | `ui/Call.kt`: Figur in 3D an dem Ort, wo sie gerade ist; kostet normale Nachrichten, keine Münzen |
| Wecker mit Partner-Video, „rangehen“ gegen Münzen | ✅ | Der Wecker klingelt als Anruf; Rangehen kostet keine Münzen |
| Videosequenzen pro Charakter kaufen | 💡 | wie oben |
| Bild für Begleiter hochladen (mit Prüfung) | 💡 | Prüfung auf reale Personen/Minderjährige nötig |
| Rezepte/PDFs/Bücher hochladen, im Multiplayer verleihen, mit Erinnerung verknüpft | 🟡 | Bücher verleihen geht (`game/Reading.kt`): Begleiter lesen EPUB, Text und ab Android 15 PDF über Tage und reden spoilerfrei darüber; Verleih unter Freunden und Rezepte fehlen |
| Multiplayer (rundenbasiert, Crossover der Szenarien) | 💡 | Braucht Server + Moderation (siehe 7.) |
| Begleiter in Szenarien anderer bereitstellen (leveln, farmen, sterben) | 💡 | Multiplayer |
| Tote Charaktere wählbar für Wiederbelebungs-Szenarien | ✅ | `game/Beyond.kt`: aus dem Chat ins Abenteuer auf die andere Seite, auf der letzten Seite kehren sie zu einem Preis zurück |
| „Akademie“-Reiz (viele Figuren, Rollenwahl, moralisch grau) ohne Schule | ✅ | Carmesin |
| Charakter stirbt in Story → Erinnerungen bleiben, Story geht weiter | 🟡 | Regel im Erzähler, kein eigenes System |
| Jede Woche ein neuer Charakter ploppt auf | ✅ | 13 Gäste in deiner Stadt (`data/Guests.kt`) |
| Zaubersprüche lernen | ✅ | 14 Sprüche (`game/Spells.kt`): Begleiter bringen sie im Chat bei, im Abenteuer werden sie gesprochen und gewürfelt |
| Story-Modus: Team erweitern durch Verführung („Harem“) | 💡 | nur einvernehmlich, Fade-to-black |
| Personalisiertes Maskottchen (Anstandsdame) | ✅ | Pip |
| Zweites Maskottchen, das verführt und alte Chats nutzt | ⛔ | manipulativ |
| Outfit-Creator, der Stimmung erzeugt; günstige Outfits | ✅ | Anprobe (`ui/Fitting.kt`): zusammenstellen, in 3D sehen, drehen, anziehen; gilt in Stadt und Anrufen |
| Szenario wählen → Szene folgt | ✅ | Story-Szenarien |
| Prompt-Generator, der Situationen als Bild/Video in „Erinnerungen“ speichert | 🟡 | Bilder ja, Video nein |
| KI liest den Chat und formuliert ihn als Prompt um | ✅ | Szenenbild-Prompts |
| Inhalte eines anderen Chats wurden in einer fremden App angezeigt | – | Beobachtung bei Konkurrenz: Daten sauber trennen |
| Kontrollinstanz gegen Loops in der Übersetzung | 🟡 | Overseer |
| Mehrere Konten | ✅ | Spielstände |
| Begleiter-Freundeskreis / Gruppenchat | ✅ | Lagerfeuer (siehe auch Idee 13) |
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
| 10 | **Erinnerungsalben** (Rückblicke, Jahrestage, Playlists, Insider-Witze) | Gut machbar, Basis existiert (Chronik, Meilensteine, Bildergalerie, Fakten über dich) | Playlists brauchen Musikdienst-Anbindung. |
| 9 | **Partner + persönlicher Assistent** (Termine, Geburtstage, Date-Nights im Kalender) | Teilweise machbar (Kalender-Einträge per Android-Intent, Erinnerungen) | „Termine buchen“ bei Dritten ist komplex. Kalenderzugriff = sensible Daten. |
| 11 | **Dynamische Charakterentwicklung** über Monate (Erlebnisse, Konflikte, Kompromisse) | Gut machbar; Beziehungsstufen und Meilensteine gibt es schon, fehlt: Persönlichkeit selbst verändert sich | Änderungen sichtbar machen, damit es nicht wie ein Fehler wirkt. |
| 12 | **Eigene Meinungen, Konflikte, Eifersucht** statt Ja-Sager | Machbar über Charakterbogen und Erzähler-Regeln | Konflikte über Story-Inhalte ja. **Nicht** eifersüchtig auf echte Menschen oder auf Zeit außerhalb der App, nie an Bezahlung gekoppelt. Sonst manipulativ, und das EU-KI-Gesetz verbietet KI, die Verletzlichkeit gezielt ausnutzt. |
| 13 | **Freundeskreis/Familie der KI** in Gruppenchats | 🟡 Lagerfeuer-Gruppenchats gibt es schon; fehlt: eigene Freunde/Familie *der* Figur, die von sich aus auftauchen | Kosten: mehrere Stimmen pro Nachricht. |
| 14 | **Offene Schnittstellen** (KI hilft bei E-Mails, kommentiert Einkäufe in anderen Apps) | Schwer: auf Android nur über eigene Tastatur, Teilen-Menü oder Bedienungshilfen | Datenschutz-Albtraum, Store-Prüfung streng. Teilen-Menü wäre die harmlose Variante. |
| 17 | **Smart Home** (Licht, Musik, Temperatur nach Stimmung) | Machbar über Home Assistant/Google Home | Laut Absprache **erst mal weglassen**. |
| 18 | **Haptische Geräte per Bluetooth** (Massagematten, Herzschlag-Kissen, Erotik-Hardware „für möglichst viele Marken“ wie bei Satisfyer-Apps) | Technisch machbar: das offene Projekt **Buttplug.io / Intiface** unterstützt Geräte vieler Hersteller | Store-Richtlinien für sexuelle Inhalte; Sicherheit (Notaus, max. Intensität, nie ohne aktive Bestätigung); Gerät koppeln nur nach eindeutiger Einwilligung. Laut Entscheidung **nicht bauen**. |
| – | **Iron-Mode mit Sensenmann:** Overseer prüft Regelverstöße, bei Umgehung stirbt der Charakter, Neustart bei null | Machbar (Overseer existiert schon) | Gut als **Spielmechanik** für weiche Verstöße (Weltlogik brechen, Cheaten). **Nicht** als Antwort auf harte Verstöße (Minderjährige, Zwang, reale Personen): da muss die Antwort hart blockiert werden, nicht inszeniert. Erst eine Warnung, dann Konsequenz, sonst bestrafen Fehlalarme Unschuldige. |
| – | **Play-Store-Version, die zu einer freizügigeren Version im Browser schickt** („Mehr Inhalte? Geh auf deinen Browser“) | Technisch trivial | Google Play verbietet sexuell explizite Inhalte; eine App, die gezielt darauf verweist, riskiert die Sperrung. Für explizite Inhalte im Netz verlangt deutsches Jugendschutzrecht eine echte Altersverifikation. Wenn jemals, dann als **eigenständiges** Produkt mit eigener Alterskontrolle, nicht aus der Store-App beworben. Anwalt fragen. |

---

## 8b. Neue Ideen vom 14.–19.12.2026 (David) – offen, noch nicht gebaut

Aus Davids Nachrichten (aus Tippfehlern entziffert; bei „Ein einzelner Charakter …“ bitte gegenlesen, ob es so gemeint war).

| Idee | Was schon da ist | Einschätzung |
|---|---|---|
| **Kleiderschrank:** jeder lagert Outfits, die er beschreibt, und lässt sie für ein paar Münzen als Bild erzeugen. Mehr Worte = mehr Münzen, freizügiger = mehr Münzen. | Begleiter haben ein Outfit-Feld, die KI ändert es in der Szene (`<outfit>`); Bilder über Handy-SD, Pollinations, OpenRouter. | Gut machbar: Liste gespeicherter Outfits pro Figur + „anziehen“ + Bild. Preis nach Textlänge ist einfach. „Freizügiger kostet mehr“ braucht eine Einstufung des Textes und bleibt an die Inhaltsfilter und Store-Regeln gebunden. ✅ Gebaut (v0.27.0): Kleiderschrank im eigenen Haus und im Haus jedes Begleiters (`WardrobeSheet`, `game/Lessons.kt` → `Wardrobe`). Anziehen gratis; Bild = 4 Münzen + 1 je vier Wörter (bis 40) + 4 je freizügigem Detail (bis 3, Stichwortliste). Bezahlt wird erst, wenn das Bild da ist. Bilder bleiben wie alle Bilder ohne Nacktheit. |
| **Neue Lernthemen:** Konsens, BDSM-Basics, Sprache, Mathe, Chemie, Statik, Zeichnen, technisches Zeichnen, Kochen. | Lerneinheiten mit Quiz und großzügiger Bewertung (seit 0.26.5), Skilltree pro Welt. | Themenliste erweitern ist wenig Arbeit. Konsens/BDSM-Basics als Sachwissen (Sicherheit, Absprachen, Safeword) – passt zu Ampel & Safeword. ✅ Gebaut (v0.27.0): Themen als Chips auf „Lernen“ (`Lessons.TOPICS`), BDSM-Grundlagen nur ab FSK 18. Sprachen zählen auf „Sprachkenntnisse“, alles andere auf „Allgemeinwissen“ (keine eigenen Skills pro Thema). |
| **Lerneinheiten nach Vera F. Birkenbihl:** lebendig im Chat, Ton wählbar (freundschaftlich, romantisch, erotisch); Belohnung in Münzen, Daily Rewards, Daily Streak; Wörter, die im Text Stück für Stück durch die Fremdsprache ersetzt werden; dazu gemeinsame Abenteuer zum Sprachenlernen. | Sprachlern-Hinweis im Chat (echte Wörter mit Aussprache, Fortschritt als Fakt), Tagesflamme, Münzen. | Das schrittweise Ersetzen von Wörtern ist der neue Kern: pro Sprache eine Wortliste mit Stufe, der Erzähler ersetzt nur freigeschaltete Wörter. Sprachabenteuer = Story-Szenario mit dieser Regel. Belohnungen nie mit Schuldgefühl koppeln (Leitregel). ✅ Gebaut (v0.27.0): lebendige Lerneinheit im Chat eines Begleiters (`Profile.lesson`, `Lessons.note`): De-kodieren Wort für Wort, bekannte Wörter ersetzen die deutschen, 1–2 neue pro Antwort, gemeldet als `<word>Wort = Bedeutung</word>` → `Profile.vocab`. Ton nach Filtern (romantisch ab Romantik 1, erotisch ab FSK 18 + Romantik 2). 3 Münzen pro neuem Wort (die ersten 10 am Tag), Tagesbonus 10 + 2 × Serientage (bis 10), Lernserie. Sprachabenteuer = Story mit `Story.learn`. Nicht-Sprachen laufen gleich, nur ohne De-kodieren. |
| **Ein einzelner Charakter, der angepasst werden muss und optisch etwas kann** (Lernbegleiter als feste Figur?). | Charakter-Editor, Porträts. | Vorerst so gelöst (v0.27.0): Der Lehrer ist ein eigener Begleiter, den man auf „Lernen“ auswählt – also anpassbar und mit Porträt. Mit David klären, ob er etwas anderes meinte. |
| **Tutorial**, damit Leute wissen, wo sie was machen können. **Pip im Haus** als Bot nur für Fragen zur App. | Onboarding-Tour, „Wo ist was?“ im Konzept (4b), Pip erklärt Münzen, Freinachrichten, Stufe, Flammen, Herzen. | Pip als Hilfe-Chat: eigener Systemprompt mit der „Wo ist was?“-Tabelle als Wissen, keine Rollenspiel-Antworten, kostet keine Freinachricht. ✅ Gebaut (19.12.): sechs feste Fragen beantwortet Pip sofort und ohne KI (das ist das Tutorial), freie Fragen gehen an die KI (`Prompts.pipHelp`). Der Verlauf wird nicht gespeichert. |
| **Pips eigenes Haus, das heraussticht** (19.12.): ein Baumhaus in der eigenen Stadt, Richtung „Haus der Eule aus Pu der Bär“. Antippen öffnet Pips Hilfe-Chat. | Jeder Begleiter hat ein Haus (COTTAGE, STONE, HUT); Pip ist schon die Eule 🦉. | Passt gut zusammen mit dem Hilfe-Chat: ein fester, auffälliger Ort für „Ich weiß nicht weiter“. Eigene Gestaltung (alter Baum, schiefe Tür, Laterne, Leiter, Briefkasten, warmes Licht), nur die Idee „Eule wohnt im Baum“ – die Disney-/Shepard-Zeichnung nicht nachbauen. Steht immer da, kostet keinen Bauplatz. ✅ Gebaut (19.12.): `Look.TREEHOUSE`, steht in jeder eigenen Stadt nahe am eigenen Haus, Antippen öffnet Pips Hilfe. |
| **Welche KI nutzen und bezahlen wir** für Antworten und Abenteuer? | Server: OpenRouter (gratis) → Gemini (gratis) → Claude Haiku 5.5 (bezahlt, seit 19.12.) → Pollinations. | Entschieden (19.12.): Claude Haiku 5.5 ist das Hauptmodell für Chat und Abenteuer (`CLAUDE_MAIN=1`, rund 2 s und grob 0,05 Cent pro Antwort, Deckel 90 $ gesamt und 3 $ pro Tag). Hilfsaufgaben (Zusammenfassen, Prüfen) bleiben auf den Gratis-Modellen; ist der Deckel erreicht oder Claude gestört, übernehmen sie auch die Antworten. |
| **Neue Gebäude gelten eine Weile als „neu“** (Tester Ambereye, 18.12.). | ✅ gebaut: sieben Tage lang wissen die Begleiter, dass das Gebäude neu ist. | – |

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
4. **Store-Strategie:** nur Play Store, oder zusätzlich direkte APK?

---

## 10. Technik & Betrieb

- Android, Kotlin, Jetpack Compose, Material 3 Expressive · minSdk 26, 64-Bit-ARM · APK ca. 29 MB.
- KI: OpenRouter, Gemini, Groq, eigener Server, Claude (Haiku 5.5 standard, wenn bezahlt), LiteRT-LM auf dem Handy; Bilder: Stable Diffusion 1.5 (MediaPipe), Pollinations, OpenRouter-Bildmodelle; Stimmen: Pocket TTS (CC BY 4.0, eigener ONNX-Export in `tools/voices/`) und Supertonic 3 (OpenRAIL-M) über sherpa-onnx, online über `server/speech.js`; Musik: auf dem Handy erzeugt.
- Daten lokal (JSON), keine eigenen Server.
- Extras aus dem Claude-Guthaben: Was vom Tagesbudget übrig bleibt, nachdem alle Freinachrichten zurückgelegt sind, bezahlt bessere Storys und den Leitartikel des Boten (Claude Sonnet 5.6, `velthar-story`), Zusammenfassungen und Erinnerungen (Haiku 5.5) und das Ansehen von Fotos im Chat (`/v1/look`). Ist es aufgebraucht, läuft alles wie vorher weiter.
- Velthar-Server (KI-Proxy): Antworten in Chat und Abenteuer schreibt Claude Haiku 5.5 (`CLAUDE_MAIN=1`); der Rückfall (und Hilfsaufgaben, wenn für Extras nichts übrig ist) läuft über OpenRouter gratis → Gemini Flash-Lite gratis (1–2 s; die vollen Flash-Modelle warten im Gratis-Kontingent 30–90 s, darum `GEMINI_TIMEOUT_MS` und ein Ersatzmodell) → Claude Haiku (ohne Thinking, Prompt-Cache, Ausgabendeckel `CLAUDE_BUDGET_USD`/`CLAUDE_DAILY_USD`, Stand in `data/claude-spend.json`) → Pollinations.
- GitHub-CI: Tests (inkl. Screenshot-Tests) und APK bei jedem Push; Release-APK bei Tags `v*`.
- Kosten: mit Gratis-Anbietern oder Handy-KI 0 €; mit Claude Haiku grob 0,05 Cent pro Nachricht.
