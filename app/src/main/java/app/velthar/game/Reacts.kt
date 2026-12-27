package app.velthar.game

import app.velthar.data.*

/** Small gestures in a chat: an emoji pinned to a message, and an answer to one particular line. Both cost nothing extra. */
object Reacts {
    val MARKS = listOf("❤️", "😂", "😮", "😢", "🔥", "👀")
    private val EMOJI = Regex("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{2B50}\\x{2B55}\\x{2049}\\x{203C}]")
    /** The one emoji a figure pins to what the player said; anything else is dropped. */
    fun clean(raw: String?): String? { val t = raw?.trim().orEmpty(); if (t.isEmpty() || t.any { it.isLetterOrDigit() } || EMOJI.find(t)?.range?.first != 0) return null
        val b = java.text.BreakIterator.getCharacterInstance(); b.setText(t); return t.substring(0, b.next().takeIf { it > 0 } ?: t.length).take(12) }
    /** The part of a message worth quoting: what was said, without the gestures around it, cut at a word. */
    fun quoteOf(m: ChatMessage): String { val said = m.text.replace(Regex("\\*[^*]+\\*"), " ").replace(Regex("\\s+"), " ").trim().ifBlank { m.text.replace("*", "").replace(Regex("\\s+"), " ").trim() }
        return if (said.length <= 160) said else said.take(160).substringBeforeLast(' ').trimEnd(',', ';', ':', ' ') + " …" }
    /** Marks set since the figure last wrote: it notices them once, with its next answer. */
    fun note(m: List<ChatMessage>): String { val since = m.lastOrNull { it.role == "assistant" }?.time ?: return ""
        val new = m.filter { it.role == "assistant" && it.mark != null && it.markedAt > since }.takeLast(2)
        return ASK + if (new.isEmpty()) "" else " | NEUE REAKTION: " + new.joinToString(" ") { "Der Spieler hat an deine Nachricht „${quoteOf(it).take(90)}“ ein ${it.mark} geheftet." } + " Das hast du gesehen: Lass es nebenbei anklingen, höchstens ein Satz, auf deine Art (freuen, aufziehen, dich ertappt fühlen), ohne das Emoji zu erklären." }
    private const val ASK = " | Bringt dich SEINE letzte Nachricht zum Lachen, rührt, ärgert oder überrascht sie dich, hänge ganz ans Ende <react>EMOJI</react> mit genau einem passenden Emoji (😂 ❤️ 😮 🙄 😢 🔥 👀): Es klebt dann an seiner Nachricht. Bei gewöhnlichen Nachrichten und Fragen lass es weg."
}
