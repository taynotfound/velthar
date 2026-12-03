package app.velthar.ai

/**
 * Catches replies where the model fell into a loop ("e ee eee e ee …", the same word over and over,
 * letters smeared into words). Weak free models and small on-phone models do this now and then; such
 * a reply must never reach the chat. [salvage] keeps the clean part before the collapse if it is long enough.
 */
object Degenerate {
    private val WORD = Regex("[\\p{L}\\p{N}']+")

    private fun words(text: String) = WORD.findAll(text).map { it.value.lowercase() }.toList()

    /** A "word" made of one letter repeated, like "eee" or "aaaa". */
    private fun smear(w: String) = w.length >= 2 && w.all { it == w[0] }

    private fun windowBad(ws: List<String>): Boolean {
        if (ws.size < 12) return false
        val unique = ws.toSet().size.toDouble() / ws.size
        val smears = ws.count(::smear)
        val tiny = ws.count { it.length <= 2 }
        return unique < 0.3 || smears >= ws.size / 4 || tiny >= ws.size * 3 / 4
    }

    fun isBroken(text: String): Boolean {
        val ws = words(text)
        if (ws.size < 12) return false
        return ws.windowed(16, 4, partialWindows = false).any(::windowBad) || windowBad(ws.takeLast(16))
    }

    /** The part before the loop, cut back to the last finished sentence; null if too little is left. */
    fun salvage(text: String, minChars: Int = 80): String? {
        val matches = WORD.findAll(text).toList()
        val ws = matches.map { it.value.lowercase() }
        val start = (0..(ws.size - 12).coerceAtLeast(-1)).firstOrNull { windowBad(ws.subList(it, minOf(ws.size, it + 16))) } ?: return text
        // Loops start a few words before they become obvious: step back, then to the last finished sentence.
        val cut = text.substring(0, matches[(start - 8).coerceAtLeast(0)].range.first)
        var end = cut.indexOfLast { it in ".!?…" }
        if (end < 0) return null
        while (end + 1 < cut.length && cut[end + 1] in "\"“”»*") end++
        val clean = cut.substring(0, end + 1).trim()
        // An unclosed *action* would swallow everything after it in the chat bubble.
        val fixed = if (clean.count { it == '*' } % 2 == 1) clean.substring(0, clean.lastIndexOf('*')).trim() else clean
        return fixed.takeIf { it.length >= minChars && !isBroken(it) }
    }
}
