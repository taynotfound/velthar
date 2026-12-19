package app.velthar.data

/**
 * What a version brought, in the player's words: shown once after an update ("what's new") and any time from
 * System → Updates. The newest entry comes first. A release without an entry simply shows no popup.
 */
object Changelog {
    class Section(val title: String, val points: List<String>)
    class Entry(val version: String, val title: String, val intro: String, val sections: List<Section>, val notes: List<String>)

    val ENTRIES: List<Entry> get() = listOf(
        Entry(
            "0.27.0", tr("Pip zieht ein", "Pip moves in"),
            tr("Die Dezember-Runde: schnellere Antworten, Pips Baumhaus, lebendiges Lernen und ein Kleiderschrank. Danke an alle, die getestet und geschrieben haben.",
                "The December round: faster replies, Pip's treehouse, learning that lives and a wardrobe. Thanks to everyone who tested and wrote in."),
            listOf(
                Section(tr("🦉 Pips Baumhaus", "🦉 Pip's treehouse"), listOf(
                    tr("Steht jetzt in jeder deiner Städte, gleich bei deinem Haus. Tippe darauf: Pip sagt dir, wo was ist und wie es geht.", "Now stands in each of your towns, right by your house. Tap it: Pip tells you where things are and how they work."),
                    tr("Sechs Fragen beantwortet sie sofort, auch ohne Netz. Alles andere schlägt sie nach.", "She answers six questions at once, even offline. Everything else she looks up."),
                    tr("Fragen an Pip kosten keine Freinachricht.", "Questions to Pip cost no free message."))),
                Section(tr("📚 Lebendig lernen", "📚 Learning that lives"), listOf(
                    tr("Lernen im Chat nach Vera F. Birkenbihl: Dein Begleiter bringt dir eine Sprache mitten im Gespräch bei, übersetzt Wort für Wort und ersetzt nach und nach deutsche Wörter durch die, die du schon kannst.",
                        "Learning in the chat after Vera F. Birkenbihl: your companion teaches you a language in the middle of the conversation, translates word for word and bit by bit swaps in the words you already know."),
                    tr("Du wählst den Ton: freundschaftlich, romantisch oder erotisch.", "You pick the mood: friendly, romantic or erotic."),
                    tr("Neue Themen: Konsens, BDSM-Grundlagen, Mathe, Chemie, Statik, Zeichnen, Technisches Zeichnen, Kochen.", "New topics: consent, BDSM basics, maths, chemistry, statics, drawing, technical drawing, cooking."),
                    tr("Sprachabenteuer: eine Story an einem Ort, an dem alle die Sprache sprechen.", "Language adventures: a story in a place where everyone speaks the language."),
                    tr("Belohnung: 3 Münzen pro neuem Wort, ein Tagesbonus und eine Lernserie. Zu finden in der Bibliothek unter „Lernen“.", "Reward: 3 coins per new word, a daily bonus and a learning streak. Find it in the library under \"Learn\"."))),
                Section(tr("👗 Kleiderschrank", "👗 Wardrobe"), listOf(
                    tr("In deinem Haus und im Haus jedes Begleiters: Outfits beschreiben, aufbewahren und anziehen.", "In your house and in every companion's house: describe outfits, keep them and put them on."),
                    tr("Ein Bild vom Outfit kostet Münzen – je mehr Worte und je freizügiger, desto mehr.", "A picture of the outfit costs coins – the more words and the more revealing, the more."))),
                Section(tr("⚡ Antworten", "⚡ Replies"), listOf(
                    tr("Antworten kommen in wenigen Sekunden statt nach einer Minute.", "Replies arrive in a few seconds instead of after a minute."),
                    tr("Die Gratis-Cloud antwortet wieder – kein „Alle Anbieter fehlgeschlagen“ mehr wegen eines alten Modellnamens.", "The free cloud answers again – no more \"All providers failed\" because of an old model name."),
                    tr("Abrechnungshinweise fremder Dienste landen nicht mehr als Nachricht im Chat.", "Billing notices of other services no longer land in the chat as a message."))),
                Section(tr("🎭 Im Gespräch", "🎭 In conversation"), listOf(
                    tr("Nur was in »Anführungszeichen« steht, hast du laut gesagt. Was du drumherum denkst, hört dein Gegenüber nicht mehr.", "Only what stands in \"quotation marks\" was said aloud. What you think around it is no longer heard."),
                    tr("Antwortvorschläge passen zur Szene: Wer schon im Wasser sitzt, steigt nicht noch einmal hinein.", "Reply suggestions fit the scene: whoever already sits in the water doesn't climb in again."),
                    tr("Was du neu baust, gilt eine Woche lang als neu – man redet darüber.", "What you build is new for a week – people talk about it."),
                    tr("Eine Absage bleibt eine Absage und wird nicht mehr als Versprechen erinnert.", "A refusal stays a refusal and is no longer remembered as a promise."))),
            ),
            listOf(
                tr("Romantisch und erotisch gibt es nur, wenn deine Filter es erlauben (System → Filter; erotisch ab FSK 18 mit Romantik).", "Romantic and erotic exist only if your filters allow them (System → Filters; erotic from age rating 18 with romance)."),
                tr("Bilder brauchen eine Bild-Engine (System → KI-Anbieter → Bilder). Münzen gehen erst ab, wenn das Bild da ist.", "Pictures need an image engine (System → AI providers → Images). Coins only leave when the picture is there."),
                tr("Gebäude, die schon vor diesem Update standen, gelten nicht als neu.", "Buildings that stood before this update don't count as new."),
                tr("Hat deine Stadt sieben oder mehr Bewohner, ist ein Haus dem Baumhaus zuliebe einen Platz weitergerückt.", "If your town has seven or more residents, one house has moved one lot on to make room for the treehouse."),
                tr("Etwas hakt? Der Feedback-Knopf ist auf jedem Bildschirm.", "Something stuck? The feedback button is on every screen."),
            ),
        ),
    )

    private fun plain(version: String) = version.trim().removePrefix("v").substringBefore('-').substringBefore(' ')
    fun entry(version: String): Entry? = ENTRIES.firstOrNull { it.version == plain(version) }
}
