package app.velthar.game

import app.velthar.data.*

/** An adventure you played, as the parts of a book: what the narrator told, what you did, the pictures, and the last page. No AI needed. */
object StoryBook {
    sealed interface Part
    data class Told(val text: String) : Part
    data class Move(val text: String, val roll: Roll?) : Part
    data class Found(val paper: Written) : Part
    data class Plate(val image: String, val caption: String) : Part

    /** From here on the tale plays somewhere else. */
    data class Chapter(val n: Int, val where: Where) : Part
    /** The leaf between two acts. */
    data class Act(val opens: ActOpening) : Part
    data class Whisper(val name: String, val asked: String, val told: String, val heard: Boolean = false, val eyes: Boolean = false) : Part

    /** An adventure played with friends, in the shape of a story: whose move it was stands in front of it. */
    fun kept(msgs: List<app.velthar.ai.Multiplayer.Msg>) = msgs.filter { !it.removed && (it.role == "narrator" || it.role == "player") }
    fun ofRoom(r: app.velthar.ai.Multiplayer.Room, msgs: List<app.velthar.ai.Multiplayer.Msg>) = Story(id = r.id, title = r.title, hook = listOf(r.title, r.premise, msgs.firstOrNull { it.role == "narrator" && !it.removed }?.text.orEmpty()).joinToString(" "), genre = "", lastPlayed = msgs.lastOrNull()?.at?.takeIf { it > 0 } ?: r.updated,
        messages = kept(msgs).map { m -> val (said, roll) = if (m.role == "player") Checks.lineOf(m.text) else m.text to null
            if (m.role == "narrator") Finds.read(said).let { (all, p) -> val (head, page) = Chapters.read(all); ChatMessage("assistant", page, time = m.at, paper = p, opens = head) } else ChatMessage("user", m.name.ifBlank { r.nameOf(m.from) } + ": " + said, time = m.at, roll = roll) })

    const val PLATES = 24        // so that a phone can hold them all at once
    fun may(s: Story) = s.messages.any { it.role == "assistant" && it.text.isNotBlank() }
    private val NOTE = Regex("\\s*\\([^()]{40,}\\)\\s*$")     // what only the narrator was told about a move
    /** What the player did, without what only the narrator was told about it. */
    fun move(m: ChatMessage): String? = if (m.text.startsWith("(")) null else m.text.replace(NOTE, "").replace("*", "").trim().takeIf { it.isNotEmpty() }
    fun parts(s: Story): List<Part> { var plates = 0
        val quiet = s.asides.groupBy { it.at - 1 }; val new = Journey.arrivals(s); var chapter = 0
        // A tale that never leaves its place needs no chapters; otherwise the first one stands at the beginning too.
        val start = if (new.isEmpty()) null else s.messages.firstOrNull { !it.place?.place.isNullOrBlank() }
        return s.messages.flatMapIndexed { i, m -> listOfNotNull(m.opens?.let { Act(it) }, (new[m] ?: m.place.takeIf { m === start })?.let { Chapter(++chapter, it) }, when {
            m.image != null -> if (plates++ < PLATES) Plate(m.image, "") else null
            m.role == "image" || m.text.isBlank() -> null
            m.role == "user" -> move(m)?.let { Move(it, m.roll) }
            else -> Told(Finds.split(m.text, m.paper).first)
        }, m.paper?.let { Found(it) }, m.paper?.let { Finds.split(m.text, it).second }?.takeIf { it.isNotBlank() }?.let { Told(it) }) + quiet[i].orEmpty().map { Whisper(it.name, it.asked.replace("*", "").trim(), it.told.trim(), it.lines.isNotEmpty(), it.eyes) } } }
    fun paragraphs(text: String) = text.split(Regex("\\n\\s*\\n|\\n")).map { it.trim() }.filter { it.isNotEmpty() }
    /** The text without its stars, and which stretches of it stood between them. */
    fun italics(text: String): Pair<String, List<IntRange>> { val sb = StringBuilder(); val r = mutableListOf<IntRange>(); val p = text.split("*")
        p.forEachIndexed { i, t -> val from = sb.length; sb.append(t); if (i % 2 == 1 && i < p.lastIndex && t.isNotEmpty()) r += from until sb.length }
        return sb.toString() to r }
    fun rollLine(r: Roll) = "${label(r.skill)} · ${r.die} + ${r.bonus} ${tr("gegen", "against")} ${r.need}${if (r.helper.isBlank()) "" else tr(" · mit ", " · with ") + r.helper.substringBefore(' ')} · ${Checks.end(r).label}"
    fun people(names: List<String>) = when (names.size) { 0 -> ""; 1 -> names[0]; else -> names.dropLast(1).joinToString(", ") + tr(" und ", " and ") + names.last() }
    fun fileName(title: String) = title.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss").replace(Regex("[^a-z0-9]+"), "-").trim('-').take(50).ifEmpty { "abenteuer" } + ".pdf"
}
