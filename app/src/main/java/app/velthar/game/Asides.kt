package app.velthar.game

import app.velthar.data.*

/** A quiet word with somebody at your side, in the middle of an adventure. The scene waits; the narrator hears of it afterwards. */
object Asides {
    const val MOST = 40            // kept per story
    private const val RECENT = 6   // the narrator is told about those of the last few pages
    fun key(storyId: String, charId: String) = "aside:$storyId:$charId"
    fun mates(s: Story, p: Profile): List<Character> = s.companionIds.mapNotNull { id -> p.characters.firstOrNull { it.id == id } }.filter { !it.dead && !it.isPlayer }
    /** Between two turns only: while the narrator is writing, nobody knows yet where you stand. */
    fun between(s: Story) = s.ending == null && s.messages.lastOrNull { it.role != "image" }?.role == "assistant"
    fun may(s: Story, p: Profile) = between(s) && mates(s, p).isNotEmpty()
    fun with(s: Story, charId: String) = s.asides.filter { it.who == charId && it.lines.isEmpty() && !it.eyes }

    /** What you and [c] whispered here so far, as a chat ending in [asked]. */
    fun talk(s: Story, c: Character, asked: String): List<ChatMessage> = with(s, c.id).takeLast(8).flatMap { listOf(ChatMessage("user", it.asked, time = it.time), ChatMessage("assistant", it.told, time = it.time + 1)) } + ChatMessage("user", asked)

    /** Where the two of you stand while whispering. */
    fun scene(s: Story): String { val last = s.messages.filter { it.role != "image" && !it.text.startsWith("(") }.takeLast(5)
        return listOf("ORT" to s.state.location, "ZEIT" to s.state.time, "WETTER" to s.state.weather, "WORUM ES GEHT" to s.state.conflict, "NOCH OFFEN" to (s.state.quests + s.state.threads).takeLast(6).joinToString("; "), "LEUTE" to s.state.npcs.entries.toList().takeLast(6).joinToString("; ") { "${it.key}: ${it.value}" }, "BISHER" to s.summary.take(1200))
            .filter { it.second.isNotBlank() }.joinToString("\n") { "${it.first}: ${it.second}" } + "\nZULETZT GESCHEHEN:\n" + last.joinToString("\n") { (if (it.role == "user") "Spieler: " else "Erzähler: ") + it.text.replace("\n", " ").take(1100) } }

    /** Only the words: no tags, no name in front. */
    fun clean(raw: String, c: Character, longest: Int = 1400): String { val t = raw.replace(Regex("</?say\\b[^>]*>", RegexOption.IGNORE_CASE), "").replace(Regex("<(\\w+)[^>]*>.*?</\\1>", RegexOption.DOT_MATCHES_ALL), "").replace(Regex("</?\\w+[^>]*>"), "").trim()
        return listOf(c.name, c.name.callName()).fold(t) { x, n -> x.replace(Regex("^\\**" + Regex.escape(n) + "\\**\\s*:\\s*\\**\\s*", RegexOption.IGNORE_CASE), "") }.trim().take(longest) }

    fun added(s: Story, a: Aside) = s.copy(asides = (s.asides + a.copy(at = a.at.coerceAtMost(s.messages.size))).takeLast(MOST))

    /** For the narrator's next turn. */
    fun note(s: Story, people: List<Character>): String = s.asides.filter { !it.eyes && it.at >= s.messages.size - RECENT }.takeLast(4).mapNotNull { a -> if (a.lines.isNotEmpty()) return@mapNotNull "- ${if (a.at >= s.messages.size) "gerade eben" else "kurz zuvor"} haben ${a.name} unter sich geredet, der Spieler hat gelauscht (${if (a.noticed) "sie haben es gemerkt" else "sie ahnen nichts davon"}): ${a.told.flat(700)}"
        val n = people.firstOrNull { it.id == a.who }?.name?.callName() ?: return@mapNotNull null
        "- ${if (a.at >= s.messages.size) "gerade eben" else "kurz zuvor"} mit $n: Spieler: „${a.asked.flat(300)}“ $n: „${a.told.flat(420)}“" }.takeIf { it.isNotEmpty() }
        ?.joinToString("\n", "\nBEISEITE GEFLÜSTERT (weiß nur, wer dabei war; die Figur hält sich an das, was sie zugesagt hat, oder bricht es aus einem Grund, den man sieht; nicht nacherzählen und nicht wiederholen, sondern wirken lassen):\n").orEmpty()
    private fun String.flat(n: Int) = replace("\n", " ").replace("*", "").take(n)

    /** Ways to begin, some of them about what is still open. */
    fun openers(s: Story, c: Character? = null): List<String> = listOfNotNull(tr("Ich habe euch vorhin gehört.", "I heard you two earlier.").takeIf { c != null && Eavesdrop.recall(s, c).isNotEmpty() }, tr("Was hältst du davon?", "What do you make of this?"),
        Met.people(s, Profile()).firstOrNull { (n, _) -> s.messages.lastOrNull { it.role == "assistant" }?.let { Met.named(it.text, n) } == true }?.let { tr("${it.first}: trauen oder nicht?", "${it.first}: trust or not?") },
        s.state.threads.lastOrNull { it.trim().endsWith("?") && it.length < 60 }, tr("Bleib dicht bei mir.", "Stay close to me."), tr("Lenk sie ab, wenn ich das Zeichen gebe.", "Distract them when I give the sign.")).distinct()
}
