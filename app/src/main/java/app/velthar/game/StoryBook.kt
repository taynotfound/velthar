package app.velthar.game

import app.velthar.data.*

/** An adventure you played, as the parts of a book: what the narrator told, what you did, the pictures, and the last page. No AI needed. */
object StoryBook {
    sealed interface Part
    data class Told(val text: String) : Part
    data class Move(val text: String, val roll: Roll?) : Part
    data class Plate(val image: String, val caption: String) : Part

    data class Whisper(val name: String, val asked: String, val told: String) : Part

    const val PLATES = 24        // so that a phone can hold them all at once
    fun may(s: Story) = s.messages.any { it.role == "assistant" && it.text.isNotBlank() }
    private val NOTE = Regex("\\s*\\([^()]{40,}\\)\\s*$")     // what only the narrator was told about a move
    fun parts(s: Story): List<Part> { var plates = 0
        val quiet = s.asides.groupBy { it.at - 1 }
        return s.messages.flatMapIndexed { i, m -> listOfNotNull(when {
            m.image != null -> if (plates++ < PLATES) Plate(m.image, "") else null
            m.role == "image" || m.text.isBlank() -> null
            m.role == "user" -> if (m.text.startsWith("(")) null else m.text.replace(NOTE, "").replace("*", "").trim().takeIf { it.isNotEmpty() }?.let { Move(it, m.roll) }
            else -> Told(m.text.trim())
        }) + quiet[i].orEmpty().map { Whisper(it.name, it.asked.replace("*", "").trim(), it.told.trim()) } } }
    fun paragraphs(text: String) = text.split(Regex("\\n\\s*\\n|\\n")).map { it.trim() }.filter { it.isNotEmpty() }
    /** The text without its stars, and which stretches of it stood between them. */
    fun italics(text: String): Pair<String, List<IntRange>> { val sb = StringBuilder(); val r = mutableListOf<IntRange>(); val p = text.split("*")
        p.forEachIndexed { i, t -> val from = sb.length; sb.append(t); if (i % 2 == 1 && i < p.lastIndex && t.isNotEmpty()) r += from until sb.length }
        return sb.toString() to r }
    fun rollLine(r: Roll) = "${label(r.skill)} · ${r.die} + ${r.bonus} ${tr("gegen", "against")} ${r.need} · ${Checks.end(r).label}"
    fun people(names: List<String>) = when (names.size) { 0 -> ""; 1 -> names[0]; else -> names.dropLast(1).joinToString(", ") + tr(" und ", " and ") + names.last() }
    fun fileName(title: String) = title.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss").replace(Regex("[^a-z0-9]+"), "-").trim('-').take(50).ifEmpty { "abenteuer" } + ".pdf"
}
