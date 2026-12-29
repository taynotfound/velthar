package app.velthar.data

/**
 * Small secrets for people who poke at things. Each one fires once per save: a toast, a few coins, and –
 * for chat eggs – a hidden stage direction so the reply plays along. Hints stay vague on purpose.
 */
object EasterEggs {
    data class Egg(
        val id: String, val emoji: String, val title: String, val hint: String,
        val prompt: String = "",                                         // stage direction for the reply (German, like all prompts)
        val chat: ((Character, String) -> Boolean)? = null,             // fires in a private chat
        val story: ((String) -> Boolean)? = null,                        // fires on a story action
    )

    private fun has(text: String, vararg words: String) = text.lowercase().let { t -> words.any { it in t } }
    private fun tpl(c: Character, id: String) = c.fromTemplate == id

    val ALL: List<Egg> get() = listOf(
        Egg("spoon", "🥄", tr("Der Löffel-Prozess", "The spoon trial"), tr("Frag einen kleinen Dieb nach etwas aus der Küche.", "Ask a little thief about something from the kitchen."),
            "Der Spieler fragt nach dem Löffel. Pim legt ein dramatisches, völlig absurdes Geständnis ab – mit dem Tisch als Hauptzeugen, der »nichts gesagt hat«.",
            chat = { c, t -> tpl(c, "pim") && has(t, "löffel", "spoon") }),
        Egg("table", "🍽️", tr("Der schweigsame Zeuge", "The silent witness"), tr("Manche Möbel wissen mehr, als sie sagen.", "Some furniture knows more than it says."),
            "Der Spieler fragt nach dem Tisch. Pim behauptet ernsthaft, mit dem Tisch befreundet zu sein, und übersetzt dessen »Meinung«.",
            chat = { c, t -> tpl(c, "pim") && has(t, "tisch", "table") }),
        Egg("fortytwo", "🌌", tr("Die Antwort auf alles", "The answer to everything"), tr("Eine Zahl, die angeblich alles erklärt.", "A number that supposedly explains everything."),
            "Der Spieler nennt die Zahl 42 oder fragt nach dem Sinn des Lebens. Reagiere, als sei das in Velthar eine uralte, verbotene Zahl – mit einer kurzen, absurden Legende dazu.",
            chat = { _, t -> Regex("\\b42\\b").containsMatchIn(t) || has(t, "sinn des lebens", "meaning of life") }),
        Egg("contract", "✍️", tr("Kleingedrucktes", "Fine print"), tr("Sag einer Dämonin, dass du unterschreibst.", "Tell a demon you'll sign."),
            "Der Spieler will unterschreiben. Berenike zückt sofort einen absurd langen Vertrag; Krümel hat ihn schon mit Fußabdrücken mitunterschrieben. Paragraph 7 regelt Umarmungen.",
            chat = { c, t -> tpl(c, "vex") && has(t, "unterschreib", "i'll sign", "i sign", "sign it") }),
        Egg("isolde", "📏", tr("Erishti, nicht Irischti", "Erishti, not Irishty"), tr("Sprich einen Namen falsch aus. Mit Absicht.", "Mispronounce a name. On purpose."),
            "Der Spieler hat Erishtis Namen falsch geschrieben. Sie hält eine kurze, empörte, aber heimlich amüsierte Lektion über die korrekte Aussprache – mit Kreide an der nächsten Wand.",
            chat = { c, t -> tpl(c, "ysolde") && has(t, "irischti", "erischti", "irishti", "irishty", "erishty", "eristi", "isolde", "yzolde") }),
        Egg("beans", "🍲", tr("Die ewigen Bohnen", "The eternal beans"), tr("Was steht eigentlich auf Urpis Herd?", "What's actually on Urpi's stove?"),
            "Der Spieler fragt nach den Bohnen. Urpi gesteht, dass auf ihrem Herd seit Jahren dieselben Bohnen köcheln – ihre Ausrede für alles. Sie bietet dir trotzdem welche an.",
            chat = { c, t -> tpl(c, "sorrel") && has(t, "bohne", "bean") }),
        Egg("water", "💨", tr("Dampfbad", "Steam bath"), tr("Gib einem feurigen Hund etwas Nasses.", "Give a fiery dog something wet."),
            "Der Spieler bietet Brösel Wasser an oder macht ihn nass. Er verdampft zischend und beleidigt zu einer kleinen, empörten Rauchwolke – und taucht dann rückwärts wieder auf.",
            chat = { c, t -> tpl(c, "broesel") && has(t, "wasser", "water", "bad", "bath", "regen", "rain") }),
        Egg("midnight", "🌙", tr("Geisterstunde", "Witching hour"), tr("Schreib jemandem, wenn alle anderen schlafen.", "Text someone while everyone else sleeps."),
            "Es ist Mitternacht in der echten Welt. Die Figur bemerkt die Geisterstunde, wird kurz unheimlich ernst – und bricht dann mit einem Witz darüber ab, dass du auch schlafen solltest.",
            chat = { _, _ -> java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) == 0 }),
        Egg("backwards", "🔁", tr("Rahtlev", "Rahtlev"), tr("Manche Welten haben einen Namen, den man auch rückwärts lesen kann.", "Some worlds have a name you can read backwards too."),
            "Der Spieler hat »Velthar« rückwärts geschrieben. Für einen Atemzug flackert die Welt: Uhren laufen rückwärts, ein Satz der Figur kommt verkehrt herum heraus. Dann ist alles wie vorher, und niemand will darüber reden.",
            chat = { _, t -> has(t, "rahtlev") }, story = { t -> has(t, "rahtlev") }),
        Egg("abracadabra", "🎩", tr("Billige Magie", "Cheap magic"), tr("Versuch es mit einem Zauberspruch vom Jahrmarkt.", "Try a spell from the fairground."),
            "Der Spieler sagt einen Kinder-Zauberspruch auf. Im Sinne der Gesetze Velthars (alles hat einen Preis) passiert tatsächlich etwas Winziges, Nutzloses – und es kostet etwas Absurdes (z. B. ein Schnurrbarthaar, das Erinnern an einen Wochentag).",
            chat = { _, t -> has(t, "abrakadabra", "abracadabra", "hokuspokus", "hocus pocus", "simsalabim") },
            story = { t -> has(t, "abrakadabra", "abracadabra", "hokuspokus", "hocus pocus", "simsalabim") }),
        Egg("pip", "🦉", tr("Pips Protest", "Pip's protest"), tr("Nenn eine Figur wie eine gewisse Anstandseule.", "Name a character after a certain chaperone owl.")),
        Egg("pet", "🐾", tr("Sprich mit dem Tier", "Talk to the animal"), tr("Frag ein Haustier nach seiner Meinung zur Weltpolitik.", "Ask a pet about world politics."),
            "Der Spieler stellt einem Tier eine ernste, komplizierte Frage. Das Tier antwortet mit einer einzigen, perfekt getimten tierischen Handlung, die erstaunlich treffend wirkt.",
            chat = { c, t -> c.kindOf == Kind.PET && has(t, "politik", "politics", "steuer", "tax", "philosoph", "sinn ", "meinung", "opinion") }),
    )

    fun key(id: String) = "egg:$id"
    fun found(unlocks: Set<String>) = ALL.filter { key(it.id) in unlocks }

    /** First not-yet-found egg this chat message triggers. */
    fun forChat(c: Character, text: String, unlocks: Set<String>) =
        ALL.firstOrNull { e -> key(e.id) !in unlocks && e.chat?.invoke(c, text) == true && text.isNotBlank() }

    fun forStory(action: String, unlocks: Set<String>) =
        ALL.firstOrNull { e -> key(e.id) !in unlocks && e.story?.invoke(action) == true }

    fun byId(id: String) = ALL.first { it.id == id }
    const val REWARD = 25
}
