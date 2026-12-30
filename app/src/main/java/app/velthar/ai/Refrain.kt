package app.velthar.ai

/**
 * "… and from the shelf the raven caws": once a model has found a pretty last line, every answer ends on it (measured 2026-12-30: the same
 * raven closed six answers out of eight). What closed one of the last two answers doesn't close this one; the words before it are the better end.
 */
object Refrain {
    private val WORD = Regex("\\p{L}+")
    /** Hands, looks and breath belong to everybody, always; they are no refrain. */
    private val BODY = Regex("(?:Hand|Hände|Finger|Daumen|Mund|Lippe|Auge|Blick|Atem|Herz|Stirn|Wange|Nacken|Hals|Schulter|Kopf|Haar|Stimme|Lächeln|Lachen|Kuss|Stück|Moment|Sekunde|Rücken|Arm|Brust|Nase|Gesicht|Körper|Haut|Seite|Kinn|Knie|Hüfte|Ohren|Braue|Schläfe|Worte?$|Nacht|Abend)\\p{L}*")
    /** Something is worn, taken or given here: that has to stay, others go by it. */
    private val COUNTS = Regex("(?<!\\p{L})(?:zieh\\p{L}*|streif\\p{L}*|leg\\p{L}*|gib\\p{L}*|reich\\p{L}*|nimm\\p{L}*|steck\\p{L}*|lösch\\p{L}*|zünd\\p{L}*|geh\\p{L}*|verl[aä]ss\\p{L}*|takes?|gives?|hands?|puts?|pulls?|lights?|leaves?)(?!\\p{L})", RegexOption.IGNORE_CASE)

    private fun last(t: String): String? = t.trim().split(Regex("\\n+")).lastOrNull()?.trim()?.takeIf { it.length > 2 && it.first() == '*' && it.last() == '*' && it.count { c -> c == '*' } == 2 }
    /** Capitalised words, and whether they stand where every word would be capitalised. */
    private fun nouns(t: String): List<Pair<String, Boolean>> = WORD.findAll(t).filter { it.value.length > 3 && it.value[0].isUpperCase() && !BODY.matches(it.value) }.map { m -> m.value to (t.substring(0, m.range.first).trimEnd(' ', '*', '„', '»', '\n').lastOrNull().let { it == null || it in ".!?…:" }) }.toList()

    /** [before]: the answers so far, the newest last. [said]: the player's message; what they speak of may close an answer. [names]: whoever is in it anyway. */
    fun spared(text: String, before: List<String>, said: String, names: List<String>): String { val end = last(text) ?: return text; val rest = text.trim().removeSuffix(end).trimEnd(); if (rest.length < 80 || COUNTS.containsMatchIn(end)) return text
        val ends = before.takeLast(2).mapNotNull(::last); if (ends.isEmpty()) return text
        val sure = (ends + end + before.takeLast(4)).flatMap(::nouns).filter { !it.second }.map { it.first }.toSet(); val own = names.flatMap { n -> WORD.findAll(n).map { it.value } }.toSet()
        fun of(t: String) = nouns(t).map { it.first }.filter { it in sure && it !in own }.toSet()
        val again = of(end) intersect ends.flatMap(::of).toSet(); return if (again.none { !said.contains(it, true) }) text else rest }
}
