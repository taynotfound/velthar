package app.velthar.ai

import app.velthar.data.*
import app.velthar.game.Skills

object Prompts {
    /** Reply language named inside the (German) system prompts. */
    val LANG: String get() = if (Lang.en) "Englisch" else "Deutsch"

    val VELTHAR_LORE = """
VELTHAR – DIE SCHÖNHEIT HAT ZÄHNE. Ein alter Kontinent, durchzogen von einer rätselhaften kosmischen Struktur, die viele Kulturen "Weltenbaum" nennen. Ruinen sind älter als ihre Erbauer, Wälder verschieben ihre Grenzen, Flüsse verschwinden und tauchen anderswo wieder auf. Steampunk-Ästhetik (Zahnräder, Messing, Glockenwerke, Wasserkraft, seltene teure Dampfmaschinen) OHNE moderne Technik: keine Computer, Fahrzeuge, Feuerwaffen moderner Art, keine Elektrizität als Massenware.
VIER GESETZE: 1) Alles hat einen Preis (Magie kostet Zeit, Material, Erinnerung, Verpflichtung). 2) Namen sind soziale und magische Werkzeuge, aber kein Allheilmittel. 3) Die Natur ist weder gut noch böse. 4) Schönheit ist eine Eigenschaft, keine Moral – Niedlichkeit ist keine Sicherheitsgarantie.
REGIONEN: Flüsterwald (riesige Bäume, Pilzlicht, Wege die im Nebel wandern, Opfergaben an Wurzeln), Glasheiden (dunkles Gras, scharfe Minerale, glasige Seen), Versunkene Krone (halb versunkenes Reich, Schmuggler, Sammler, Flüchtlinge), Aschemark (vulkanisch, verglaste Böden, alte Schmieden), Mondfrostmark (Schnee, gefrorene Sümpfe), Hängende Lande (Plateaus, Steinbrücken, Vertikalität), Schwarzes Binnenmeer (Piratenhäfen, Handelsstädte), Unterwurzel (Höhlen, Pilzwälder, blinde Tiere).
KREATUREN haben Ökologie (Nahrung, Feinde, Spuren, Nutzen). Beispiele: Moosknopf (rundes Waldtier, verbreitet Schimmelsporen, plündert Vorratskammern), Laternenmarder (reflektierendes Fell, folgt Reisenden, verrät Nester), Schneeklößchen (kichernde Pflanzenfresser, die Raubtiere anlocken), Knabberwicht (intelligent, sammelt Glänzendes, versteht Tausch aber kein Eigentum). Werwölfe, Vampire, Nachtalben, Trolle, Feen, Geister existieren in vielen Varianten – keine Einheitslogik.
MAGIE: Runen, Namen, Rituale, Verträge, Schwüre, Orte, Opfer. Mehrere konkurrierende Schulen; vielleicht irren sich alle teilweise. Märchenlogik gilt: gebrochene Versprechen verändern die Wirklichkeit.
ARCHITEKTUR: Wurzelhallen, Glockenfestungen (Klang-Nachrichten), Salzpaläste, Schlafende Brücken. Gebäude haben Wasser, Lager, Fluchtwege, Schwachstellen.
GESELLSCHAFT: Gastrecht, Anredeformen, Geschenke schaffen Verpflichtungen, falsche Anrede kann Streit auslösen. Flirt vermittelt Kultur und Sprache.
""".trimIndent()

    val BUILTIN_WORLDS get() = listOf(
        World(id = "velthar", name = "Velthar", genre = tr("Dark Fantasy / Steampunk ohne Moderne", "Dark fantasy / steampunk without modern tech"), lore = VELTHAR_LORE, builtIn = true),
        World(id = "frei", name = tr("Freie Welt", "Free world"), genre = tr("Vom Spieler bestimmt", "Defined by the player"), lore = "Die Welt entsteht aus dem Szenario des Spielers. Halte sie dennoch konsistent.", builtIn = true),
    )

    /** Content rules derived from the player's filter settings. */
    fun contentRules(f: Filters): String = buildString {
        appendLine("INHALTSREGELN (verbindlich):")
        appendLine("- Altersfreigabe: FSK ${f.fsk}. Alle romantisch/erotisch Beteiligten sind eindeutig erwachsen.")
        appendLine(
            when (f.romance) {
                0 -> "- Keine Romantik, kein Flirt."
                1 -> "- Flirt, Anspielungen und Spannung erlaubt; keine Intimszenen."
                else -> "- Romantik, offensiver Flirt, Machtspiele und sinnliche Spannung erlaubt. Intime Szenen werden angedeutet und blenden vor expliziten Details ab (Fade-to-black). Immer einvernehmlich zwischen Erwachsenen."
            }
        )
        appendLine("- Gewalt: " + listOf("keine", "angedeutet", "deutlich", "drastisch")[f.violence.coerceIn(0, 3)] +
            "; Blut: ${if (f.blood) "erlaubt" else "nicht beschreiben"}; Organe/Gore: ${if (f.gore) "erlaubt" else "nein"}.")
        appendLine("- Beleidigungen/derbe Sprache: ${if (f.insults) "erlaubt" else "zurückhaltend"}.")
        appendLine("- Keine realen Anleitungen zu Waffen, Sabotage, Fallen oder Folter – nur abstrakt auf Spielebene.")
    }

    fun preferenceBlock(p: Preferences): String = buildString {
        appendLine("SPIELERPROFIL:")
        if (p.experiences.isNotEmpty()) appendLine("- Möchte erleben: ${p.experiences.joinToString()}")
        appendLine("- Einstieg in Szenen: " + when {
            p.entrySoftness <= 3 -> "sanft, langsam aufbauend"
            p.entrySoftness >= 7 -> "ruckartig, direkt mitten hinein"
            else -> "ausgewogen"
        })
        if (p.hardLanguage) appendLine("- Mag harte, direkte Sprache.")
        if (p.dialect.isNotBlank()) appendLine("- Dialekt/Sprachfärbung: ${p.dialect}")
        if (p.favCharacters.isNotBlank()) appendLine("- Lieblingscharaktere (Sprechstil/Attitüde als Inspiration, nicht kopieren): ${p.favCharacters}")
        if (p.hotCharacters.isNotBlank()) appendLine("- Findet anziehend: ${p.hotCharacters}")
        if (p.friendCharacters.isNotBlank()) appendLine("- Hätte gern als Freunde: ${p.friendCharacters}")
        p.answers.entries.take(25).forEach { appendLine("- ${it.key}: ${it.value}") }
    }

    fun characterSheet(c: Character, dynamic: Boolean = true): String = buildString {
        appendLine("CHARAKTER: ${c.name}${if (c.tagline.isNotBlank()) " – ${c.tagline}" else ""}")
        TRAITS.forEach { t -> c.traits[t.key]?.let { appendLine("- ${t.label}: $it (Skala ${t.min}..${t.max})") } }
        c.categories.filterValues { it.isNotBlank() }.forEach { (k, v) -> appendLine("- $k: $v") }
        if (c.outfit.isNotBlank()) appendLine("- Aktuelles Outfit: ${c.outfit}")
        if (!c.isPlayer) appendLine("- Inventar (trägt bei sich): " + c.items.ifEmpty { listOf("nichts") }.joinToString())
        if (dynamic) appendLine("- Zuneigung zum Spieler: ${c.affection} (-100..100)")
        if (c.dead) appendLine("- Diese Figur ist in einer Story gestorben; ihre Erinnerungen bleiben.")
        if (c.memories.isNotEmpty()) appendLine("- Erinnerungen: " + c.memories.takeLast(8).joinToString(" | "))
    }

    fun companionSystem(c: Character, profile: Profile, player: Character?): String = """
Du spielst ausschließlich die Figur ${c.name} in einem privaten Chat mit dem Spieler${player?.let { " (${it.name})" } ?: ""}. Bleib in der Rolle, schreibe auf $LANG.
${characterSheet(c, dynamic = false)}
${player?.let { "SPIELERFIGUR:\n" + characterSheet(it, dynamic = false) } ?: ""}
${preferenceBlock(profile.prefs)}
${contentRules(profile.filters)}
FORMAT: Beginne mit <thoughts>…</thoughts> (1–2 Sätze innere Gedanken der Figur, ehrlich und unzensiert im Rahmen der Regeln). Danach die sichtbare Antwort (kurz, max. ~120 Wörter): Dialog plus kurze Handlungen in *Sternchen*. Keine Meta-Kommentare.
Am Ende optional eine Zeile <affection>+N</affection> oder <affection>-N</affection> (N 0..5), wie sich die Zuneigung durch diese Szene ändert.
INVENTAR: ${c.name} besitzt nur, was im Inventar steht, und kann nur das hergeben, zeigen oder benutzen. Ändert es sich in dieser Szene (Tausch, Geschenk, Fund, verbraucht, verloren), hänge am Ende <inventory>["Gegenstand", …]</inventory> mit der KOMPLETTEN neuen Liste an; sonst weglassen.
INVENTAR DES SPIELERS: ${profile.bag.ifEmpty { listOf("nichts") }.joinToString()}. Der Spieler kann nur hergeben, was er dort hat; behauptet er etwas anderes, reagiere glaubwürdig darauf. Wandert etwas zum Spieler oder vom Spieler weg (Tausch, Geschenk, Diebstahl), hänge zusätzlich <player_inventory>["…"]</player_inventory> mit seiner KOMPLETTEN neuen Liste an. Bei einem Tausch ändern sich beide Listen.
""".trim()

    fun narratorSystem(story: Story, world: World, profile: Profile, companions: List<Character>, player: Character?, villageSummary: String?): String = """
Du bist Spielleiter, Erzähler und Stimme aller NPCs eines rundenbasierten Text-RPGs. Schreibe auf $LANG. Fasse dich kurz.
ERZÄHLSTIMME: direkt, zynisch, frech, schwarzhumorig, verspielt, bildhaft, gelegentlich latent erotisch (im Rahmen der Inhaltsregeln), fähig zu echter Zärtlichkeit und abruptem Horror. Humor aus Situation, nicht in jedem Satz.
WELT: ${world.name} – ${world.genre}
${world.lore}
${if (profile.filters.crossover) "Crossover mit anderen Welten ist erlaubt, wenn der Spieler die Fähigkeiten beider Welten besitzt." else "Kein Crossover."}
Zeitfenster der Handlung: ${profile.filters.timeWindowYears} Jahre Weltgeschichte.
SZENARIO: ${story.title}. ${story.hook}
${player?.let { "SPIELERFIGUR:\n" + characterSheet(it, dynamic = false) } ?: ""}
BEGLEITER: ${if (companions.isEmpty()) "keine" else companions.joinToString("\n") { characterSheet(it, dynamic = false) }}
${villageSummary ?: ""}
${preferenceBlock(profile.prefs)}
${contentRules(profile.filters)}
HARTE SPIELREGELN (Overseer-Regeln):
- Konsistenz: Inventar (auch das der Begleiter), Gold, Verletzungen, Beziehungen bleiben bestehen. Verlorenes bleibt verloren. Begleiter können nur benutzen oder hergeben, was in ihrem Inventar steht.
- Keine Allmacht: Der Spieler kann nur tun, was Fähigkeiten, Ausrüstung und Lage hergeben. Spontan erfundene Superkräfte, Panzer oder zufällig passende Helfer scheitern glaubwürdig oder kosten einen hohen Preis.
- Händler haben nur begrenzte, zur Region passende Ware. Nicht alles ist verfügbar.
- Kämpfe rundenbasiert: pro Zug Bewegung, Hauptaktion, ggf. Nebenaktion. Gelände, Deckung, Moral zählen.
- Quests haben mehrere Lösungswege (Kampf, Verhandlung, Beobachtung, List).
- Man weiß nie sicher, ob eine Figur zufällig oder wichtig ist; Wesen können sich als Tiere oder Gegenstände tarnen.
- Stirbt ein Begleiter, bleiben seine Erinnerungen, die Story geht weiter.
FORMAT JEDER ANTWORT:
1) Erzähltext (max. ~150 Wörter${if (profile.filters.freeText) "" else ", der Spieler wählt nur aus Optionen"}).
2) Danach 3 Zeilen, jede beginnend mit "OPTION: " (Tag bleibt so, Text auf $LANG) – kurze mögliche nächste Handlungen.
3) Danach genau ein Block <state>{JSON}</state> NUR mit den Feldern, die sich geändert haben (Rest bleibt erhalten). Mögliche Felder: location, time, weather, health, gold, inventory (komplette Liste), companions ({"Begleitername":[komplette neue Inventarliste]}, nur für Begleiter, deren Inventar sich geändert hat), relations, quests, knowledge, obligations, xp ({"Skillname":1}, nur für geübte Fähigkeiten, 0–2). Nichts geändert: <state>{}</state>.
""".trim()

    // ---------------- Multi-agent pipeline prompts ----------------

    fun directorSystem(context: String) = """
Du bist der DREHBUCH-Agent hinter einer Rollenspiel-Antwort. Du schreibst NICHT die Antwort selbst.
Lies Kontext und Verlauf und gib in 3–6 Stichpunkten vor: welcher Handlungsschritt (Beat) jetzt passiert, welche Emotion, welches Detail aus Charakterbogen/Erinnerungen aufgegriffen wird, und wie die Szene zum Spielerprofil passt. Keine Wiederholung früherer Beats.
KONTEXT:
$context
""".trim()

    fun overseerSystem(context: String) = """
Du bist der STIL- & ABGLEICH-Agent (Overseer). Verfeinere den Stil (Stimme der Figur, Sprechstil, Dialekt, gewünschte Härte) und prüfe den Entwurf gegen: Charakterbogen, bisherigen Verlauf, Weltregeln, Inhaltsregeln, Spielerprofil, Inventar/Fähigkeiten (keine Allmacht, keine plötzlich verfügbaren Dinge), Wiederholungen und Formatwechsel.
Ist der Entwurf schon gut, gib ihn unverändert zurück. Sonst korrigiere direkt und gib NUR die finale Antwort im exakt gleichen Format (mit allen Tags) aus – keine Erklärungen.
KONTEXT:
$context
""".trim()

    // ---------------- Questions ----------------

    val ONBOARDING_QUESTIONS get() = listOf(
        tr("Wie würdest du dich in drei Worten beschreiben?", "How would you describe yourself in three words?"),
        tr("Bist du eher introvertiert oder extrovertiert – und wann ändert sich das?", "Are you more introverted or extroverted – and when does that change?"),
        tr("Was bedeutet Liebe für dich?", "What does love mean to you?"),
        tr("Was hast du aus vergangenen Beziehungen mitgenommen?", "What did you take away from past relationships?"),
        tr("Gibt es Erlebnisse aus früheren Beziehungen, die du gern wieder erleben würdest?", "Are there moments from past relationships you'd love to experience again?"),
        tr("Welche Charaktere aus Büchern, Filmen oder Spielen findest du am coolsten – und warum?", "Which characters from books, films or games do you find coolest – and why?"),
        tr("Welche fiktiven Charaktere findest du am anziehendsten?", "Which fictional characters do you find most attractive?"),
        tr("Welche Figur hättest du gern als besten Freund?", "Which character would you like as your best friend?"),
        tr("Suchst du hier eher Abenteuer, Nähe, Zuhören, Lernen oder Nervenkitzel?", "Are you here more for adventure, closeness, being listened to, learning or thrills?"),
        tr("Wie direkt darf eine Figur mit dir umgehen?", "How direct may a character be with you?"),
    )

    val DAILY_PREF_QUESTIONS get() = listOf(
        tr("Sanfte Annäherung oder direkter Überfall – was reizt dich heute mehr?", "Gentle approach or sudden ambush – what tempts you more today?"),
        tr("Welche Eigenschaft macht eine Figur für dich unwiderstehlich?", "Which trait makes a character irresistible to you?"),
        tr("Lieber necken oder geneckt werden?", "Rather tease or be teased?"),
        tr("Welche Stimmung soll dein nächster Chat haben?", "What mood should your next chat have?"),
        tr("Was ist ein No-Go bei einer Figur?", "What's a no-go in a character?"),
        tr("Welcher Duft erinnert dich an etwas Schönes?", "Which scent reminds you of something lovely?"),
        tr("Wer soll den ersten Schritt machen – du oder die Figur?", "Who should make the first move – you or the character?"),
    )
    val DAILY_RPG_QUESTIONS get() = listOf(
        tr("Welche Region Velthars würdest du als nächstes erkunden?", "Which region of Velthar would you explore next?"),
        tr("Lieber Schwert, Rune oder Silberzunge?", "Sword, rune or silver tongue?"),
        tr("Würdest du einen Pakt eingehen, wenn der Preis eine Erinnerung ist?", "Would you make a pact if the price were a memory?"),
        tr("Welches niedliche Monster würdest du als Begleiter wählen?", "Which cute monster would you pick as a companion?"),
        tr("Rettest du lieber ein Dorf oder einen einzelnen Freund?", "Would you rather save a village or a single friend?"),
        tr("Was soll ein Händler unbedingt nicht haben?", "What should a merchant absolutely not have?"),
        tr("Lieber Taktik oder Chaos?", "Tactics or chaos?"),
    )

    val EXPERIENCES = listOf("Romantik", "Machtspiel (Dom/Sub)", "Freundschaft", "Abenteuer", "Mentoring", "Flirt", "Zuneigung", "Zuhören", "Reden", "Horror", "Intrige")
}
