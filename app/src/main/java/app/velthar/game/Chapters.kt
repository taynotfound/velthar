package app.velthar.game

import app.velthar.ai.Multiplayer
import app.velthar.data.ActOpening

/**
 * An adventure with friends has no last page; it is told in chapters. The page that opens one carries the heading as its
 * first line ("Kapitel 3 · Die letzte Glocke"), so everybody reads the same, older versions of the app included.
 */
object Chapters {
    private val HEAD = Regex("^[\\s#*_>]*(?:Kapitel|Chapter)\\s+(\\d{1,3}|[IVXL]{1,7})[*_]*(?:\\s*[·:–—-]\\s*[*_„“\"»]*([^\\n]{2,80}?)[*_„“”\"«]*)?[ \\t]*(?:\\n+|$)", RegexOption.IGNORE_CASE)
    /** The heading of [page], if it has one, and the page without it. */
    fun read(page: String): Pair<ActOpening?, String> { val m = HEAD.find(page) ?: return null to page
        return ActOpening(m.groupValues[1].toIntOrNull() ?: 0, m.groupValues[2].trim().trimEnd('.').take(60), chapter = true) to page.substring(m.range.last + 1).trim() }
    private fun pages(msgs: List<Multiplayer.Msg>) = msgs.filter { it.role == "narrator" }
    /**
     * How many pages were told so far. Counted from the last heading on; without one the pages the server no longer
     * hands out are estimated.
     */
    fun told(msgs: List<Multiplayer.Msg>): Int { val pages = pages(msgs); val at = pages.indexOfLast { read(it.text).first.let { h -> h != null && h.act > 0 } }
        if (at >= 0) return (read(pages[at].text).first!!.act - 1) * Multiplayer.CHAPTER + pages.size - at
        val gone = (msgs.firstOrNull()?.seq ?: 1) - 1; return pages.size + if (msgs.isEmpty()) 0 else gone * pages.size / msgs.size }
    /** The number of the chapter the next page opens; null when it belongs to the one that is going on. The first one needs no heading. */
    fun next(msgs: List<Multiplayer.Msg>): Int? = told(msgs).takeIf { it > 0 && it % Multiplayer.CHAPTER == 0 }?.let { it / Multiplayer.CHAPTER + 1 }
    /** The page as it is sent: with a proper heading where a chapter begins, and never with one elsewhere. */
    fun page(text: String, msgs: List<Multiplayer.Msg>, english: Boolean): String { val (head, rest) = read(text.trim()); val n = next(msgs) ?: return rest.ifBlank { text }
        if (rest.isBlank()) return ""
        return (if (english) "Chapter " else "Kapitel ") + n + head?.beat?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty() + "\n\n" + rest }
}
