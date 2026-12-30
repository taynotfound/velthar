package app.velthar.game

import app.velthar.data.*

/** What you can start round a campfire: games and questions that get everybody talking, also with each other. */
object Fireside {
    data class Round(val emoji: String, private val de: String, private val en: String, private val sayDe: String, private val sayEn: String) { val title get() = tr(de, en); val say get() = tr(sayDe, sayEn) }
    val ROUNDS = listOf(
        Round("👻", "Gruselgeschichte", "Ghost story", "Lasst uns reihum eine Gruselgeschichte erzählen. Einer fängt mit zwei Sätzen an, der Nächste spinnt sie weiter, und an der spannendsten Stelle bin ich dran.", "Let's tell a ghost story in turns. One starts with two sentences, the next spins it on, and at the scariest point it's my turn."),
        Round("🤥", "Zwei Wahrheiten, eine Lüge", "Two truths and a lie", "Zwei Wahrheiten, eine Lüge! Einer von euch erzählt drei Dinge über sich, eins davon ist gelogen. Die anderen raten mit, und ich auch.", "Two truths and a lie! One of you tells three things about yourself, one of them made up. The others guess, and so do I."),
        Round("⚖️", "Streitfrage", "A thing to argue about", "Sagt mal ehrlich: Würdet ihr einen Freund anlügen, um ihn zu schützen? Ich glaube, da seid ihr euch nicht einig.", "Honestly now: would you lie to a friend to protect them? I don't think you agree on that."),
        Round("🧩", "Rätsel", "Riddle", "Gebt mir ein Rätsel auf, eins mit nur einer richtigen Lösung. Und verratet die Lösung nicht, auch nicht, wenn sich einer von euch verplappert.", "Give me a riddle, one with a single right answer. And don't tell me the answer, even if one of you nearly lets it slip."),
        Round("👀", "Was haltet ihr voneinander?", "What do you make of each other?", "Was dachtet ihr voneinander, als ihr euch zum ersten Mal gesehen habt? Jeder sagt was Nettes und was Gemeines.", "What did you make of each other when you first met? Everyone says one kind thing and one mean thing."),
        Round("🎒", "Drei Dinge", "Three things", "Wir müssen heute Nacht weg und jeder darf nur drei Dinge mitnehmen. Was packt ihr ein, und wer packt das Falsche?", "We have to leave tonight and everyone may take only three things. What do you pack, and who packs the wrong ones?"),
        Round("🌠", "Sternschnuppe", "Shooting star", "Da, eine Sternschnuppe! Jeder wünscht sich was. Und ja, laut, sonst gilt es nicht.", "There, a shooting star! Everyone makes a wish. And yes, out loud, or it doesn't count."),
        Round("🍲", "Was kocht über dem Feuer?", "What's cooking?", "Wir haben einen Topf, ein Feuer und Hunger. Jeder wirft etwas hinein. Was wird das?", "We have a pot, a fire and we're hungry. Everyone throws something in. What will it be?"),
        Round("🎭", "Macht euch nach!", "Impressions", "Macht euch mal gegenseitig nach! Einer redet so, wie jemand anderes hier am Feuer immer redet, und die anderen sagen, ob es sitzt. Seid ruhig ein bisschen gemein.", "Do impressions of each other! One of you talks the way somebody else here at the fire always talks, and the others say whether it fits. Feel free to be a little mean."),
        Round("📜", "Größte Dummheit", "Biggest blunder", "Was ist das Dümmste, das ihr je gemacht habt? Wer die schlimmste Geschichte hat, bekommt das letzte Stück Brot.", "What's the most foolish thing you ever did? Whoever has the worst story gets the last piece of bread."))
    class Riddle(private val de: String, private val en: String, private val solDe: String, private val solEn: String) { val ask get() = tr(de, en); val answer get() = tr(solDe, solEn) }
    /** Old folk riddles: made-up ones rarely have an answer. */
    val RIDDLES = listOf(
        Riddle("Es hat Zähne und kann doch nicht beißen.", "It has teeth and yet it cannot bite.", "ein Kamm", "a comb"),
        Riddle("Je mehr man davon wegnimmt, desto größer wird es.", "The more you take away from it, the bigger it gets.", "ein Loch", "a hole"),
        Riddle("Es fällt ins Wasser und wird nicht nass.", "It falls into the water and does not get wet.", "ein Schatten", "a shadow"),
        Riddle("Es hat Städte, aber keine Häuser, Wälder, aber keine Bäume, und Flüsse, aber kein Wasser.", "It has towns but no houses, forests but no trees, and rivers but no water.", "eine Landkarte", "a map"),
        Riddle("Wer es macht, der sagt es nicht. Wer es nimmt, der kennt es nicht. Wer es kennt, der nimmt es nicht.", "Whoever makes it doesn't tell. Whoever takes it doesn't know. Whoever knows it doesn't take it.", "Falschgeld", "counterfeit money"),
        Riddle("Es wird umso nasser, je mehr es trocknet.", "The more it dries, the wetter it gets.", "ein Handtuch", "a towel"),
        Riddle("Es spricht ohne Mund und antwortet jedem, aber nie zuerst.", "It speaks without a mouth and answers everyone, but never first.", "das Echo", "an echo"),
        Riddle("Ein Häuschen ohne Tür und Fenster, und wer hinauswill, muss die Wand zerbrechen.", "A little house without door or window, and whoever wants out must break the wall.", "ein Ei", "an egg"),
        Riddle("Es gehört dir, und doch gebrauchen es die anderen öfter als du.", "It belongs to you, and yet others use it more than you do.", "dein Name", "your name"),
        Riddle("Am Tag hat es nichts zu tun, nachts weint es sich klein und macht doch alles hell.", "By day it has nothing to do, by night it weeps itself small and yet makes everything bright.", "eine Kerze", "a candle"))
    private val RIDDLE get() = ROUNDS.first { it.emoji == "🧩" }.say
    /** While a riddle is open the figures know it and keep the answer. The same one for the whole round. */
    fun riddle(m: List<ChatMessage>): Riddle? { val i = m.indexOfLast { it.role == "user" && it.text == RIDDLE }; if (i < 0 || m.drop(i + 1).count { it.role == "user" } > 6) return null; return RIDDLES[((m[i].time / 1000) % RIDDLES.size).toInt()] }
    /** Short words must stand alone ("Ei" is not in "Ein Fisch"), longer ones may have an ending. */
    private fun hits(r: Riddle, said: String): Boolean { val w = Find.flat(r.answer.substringAfterLast(' ')); return Regex("(^|[^\\p{L}])" + Regex.escape(w) + if (w.length < 4) "(?!\\p{L})" else "").containsMatchIn(Find.flat(said)) }
    /** The phone checks the answer, not the AI: it tends to talk right past it. */
    fun note(m: List<ChatMessage>): String { val r = riddle(m) ?: return ""; val tries = m.drop(m.indexOfLast { it.role == "user" && it.text == RIDDLE } + 1).filter { it.role == "user" }
        if (tries.dropLast(1).any { hits(r, it.text) }) return ""     // solved a while ago
        val now = when { tries.isEmpty() -> "Eine Figur stellt es jetzt wörtlich, die anderen raten daneben."
            hits(r, tries.last().text) -> return " | RÄTSEL GELÖST: Auf das Rätsel \"${r.ask}\" hat der Spieler gerade richtig geantwortet: ${r.answer}. Sagt ihm sofort und deutlich, dass das stimmt, und feiert ihn, jeder auf seine Art (auch neidisch). Danach ist das Rätsel vorbei."
            else -> "Der Spieler hat es noch nicht gelöst. Meint seine Nachricht mit anderen Worten dasselbe wie die Lösung, gilt sie als richtig: feiert ihn. Ist sie ein anderer Versuch, ist er falsch: gebt einen kleinen Hinweis. Gibt er auf, sagt ihm die Lösung." }
        return " | RÄTSELRUNDE: Das Rätsel lautet genau so: \"${r.ask}\" Die Lösung ist: ${r.answer}. Verratet sie nie von selbst. $now" }

    /** The fire was cold for hours: it is another evening, and nobody goes on in the middle of a sentence. */
    fun pause(before: List<ChatMessage>, now: Long = System.currentTimeMillis()): String { val last = before.lastOrNull { it.role != "image" }?.time ?: return ""; val gap = now - last; if (gap < 4 * 3_600_000L) return ""
        return " | ZEIT: Seit dem letzten Wort am Feuer sind ${Life.duration(gap)} vergangen, jetzt ist ${Life.daypart(now)}. Alle waren inzwischen weg und sitzen wieder zusammen; eine Figur darf in einem Halbsatz zeigen, was sie seitdem getan hat. Das Gespräch von damals ist vorbei: Knüpft nur daran an, wenn der Spieler es tut oder etwas offen blieb. Kein Vorwurf wegen der Pause." }

    /** A few of them, others every evening, and none that was played round this fire lately. */
    fun offered(g: GroupChat, day: Long, n: Int = 5): List<Round> { val said = g.messages.filter { it.role == "user" }.takeLast(12).map { it.text }.toSet(); val left = ROUNDS.filter { it.say !in said }; if (left.isEmpty()) return emptyList()
        val from = ((day * 3 + g.id.hashCode()) % left.size + left.size).toInt() % left.size; return (0 until minOf(n, left.size)).map { left[(from + it) % left.size] } }
    /**
     * For a talk of two: the evening round the fire that [c] was at last, so nobody has forgotten it by the next morning. Who sat there, what the
     * player said, what [c] said and what somebody else threw in. Older ones and those without a word from the player are left out.
     */
    fun remembered(c: Character, p: Profile, now: Long = System.currentTimeMillis()): String {
        fun said(m: ChatMessage) = m.role == "user" && !m.text.startsWith("(") && (p.filters.safeword.isBlank() || !m.text.contains(p.filters.safeword, true))
        fun short(t: String, n: Int) = t.replace(Regex("\\s+"), " ").trim().let { if (it.length <= n) it else it.take(n).substringBeforeLast(' ') + " …" }
        val g = p.groups.filter { c.id in it.memberIds && it.messages.any(::said) && now - it.messages.last().time < 14 * 86_400_000L }.maxByOrNull { it.messages.last().time } ?: return ""
        val all = p.characters.filter { it.id in g.memberIds }; val secret = Hush.later(c, g.messages, p, all); val told = Hush.knows(c, g.messages, p, all)
        val evening = g.messages.filter { (told || !Hush.secret(it.text)) && it.role != "image" && it.time > g.messages.last().time - 6 * 3_600_000L }.takeLast(24); val mine = evening.filter(::said); if (mine.isEmpty()) return ""
        val others = p.characters.filter { it.id in g.memberIds && it.id != c.id }.map { it.name }; val lines = evening.filter { it.role == "assistant" }
        val days = localDay(now) - localDay(evening.last().time)
        return " | AM LAGERFEUER (${if (days <= 0L) "heute, vorhin" else if (days == 1L) "gestern" else "vor $days Tagen"}): ${c.name} saß dort mit dem Spieler" + (if (others.isEmpty()) "" else " und ${others.joinToString()}") + ". Der Spieler sagte: ${mine.takeLast(3).joinToString(" ") { "»${short(it.text, 160)}«" }}." +
            (lines.lastOrNull { it.speaker.equals(c.name, true) }?.let { " ${c.name} sagte zuletzt: »${short(it.text, 160)}«." } ?: "") + (lines.lastOrNull { it.speaker != null && !it.speaker.equals(c.name, true) }?.let { " ${it.speaker}: »${short(if (told) it.text else BackThen.spoken(it.text), 120)}«." } ?: "") +
            "$secret ${c.name} weiß das noch. Unter vier Augen darf es ehrlicher klingen als in der Runde; greif es auf, wenn es passt, aber nicht in jeder Antwort."
    }
    const val GO_ON = "(Der Spieler hört nur zu und schaut ins Feuer. Redet untereinander weiter: greift das Letzte auf, widersprecht euch, erzählt etwas oder bringt ein neues Thema auf. Sprecht den Spieler nicht an und wartet nicht auf ihn.)"
}
