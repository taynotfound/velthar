package app.velthar.ai

import app.velthar.data.ChatMessage

/**
 * Small models and free services take short prompts (on the phone ~6000 characters, the keyless cloud
 * 16000 including the chat). Cutting a prompt in the middle silently loses whatever sat there – content
 * rules, inventory rules. Instead the prompt is read as titled sections ("INHALTSREGELN:", "FORMAT:" …),
 * the nice-to-have ones go first, long craft lists are shortened, and the rules that keep the story
 * consistent and safe are never dropped.
 */
object PromptFit {
    data class Block(val name: String, val lines: List<String>) {
        val length get() = lines.sumOf { it.length + 1 }
        override fun toString() = lines.joinToString("\n")
    }

    /** Never dropped or shortened: what keeps replies safe, parseable and consistent. */
    private val HARD = listOf("INHALTSREGELN", "FORMAT", "HARTE SPIELREGELN")
    /** Not dropped by the normal rounds; only shortened (from the end – sheets list the important things first) as a last resort. */
    private val PROTECTED = HARD + listOf("CHARAKTER", "WAHRHEIT", "INVENTAR", "BEZIEHUNGSSTUFE", "")

    /** Dropped first, in this order. */
    private val DROP = listOf(
        "MEILENSTEINE", "ERFAHRUNG & RUF", "NÄHE & ROMANTIK", "GEMEINSAME ABENTEUER", "IDEEN", "BINDUNG WIRKT", "SPÄTER",
        "GRUPPENDYNAMIK", "QUELLEN", "ERZÄHLSTIMME",
    )

    /** Shortened next: keep the header and the first N lines (the most important bullets come first). */
    private val TRIM = listOf("SPIELERPROFIL" to 3, "ERZÄHLHANDWERK" to 4, "SCHAUSPIEL-REGELN" to 6, "WELTWISSEN" to 4, "BEGLEITER" to 8, "SPIELERFIGUR" to 3)

    fun headerOf(line: String): String? {
        val colon = line.indexOf(':')
        if (colon < 4 || colon > 70) return null
        val prefix = line.substring(0, colon).replace(Regex("\\(.*?\\)"), "").trim()
        val letters = prefix.filter { it.isLetter() }
        return if (letters.length >= 4 && letters.all { it.isUpperCase() }) prefix else null
    }

    fun blocks(system: String): List<Block> {
        val out = mutableListOf<Block>()
        var name = ""; var cur = mutableListOf<String>()
        system.lines().forEach { line ->
            val h = headerOf(line)
            if (h != null) { if (cur.isNotEmpty()) out += Block(name, cur); name = h; cur = mutableListOf(line) } else cur += line
        }
        if (cur.isNotEmpty()) out += Block(name, cur)
        return out
    }

    private fun Block.isProtected() = PROTECTED.any { p -> if (p.isEmpty()) name.isEmpty() else name.startsWith(p) }

    fun fit(system: String, budget: Int): String {
        if (system.length <= budget) return system
        var bs = blocks(system)
        fun total() = bs.sumOf { it.length }
        for (d in DROP) {
            if (total() <= budget) break
            bs = bs.filterNot { it.name.startsWith(d) && !it.isProtected() }
        }
        for ((t, keep) in TRIM) {
            if (total() <= budget) break
            bs = bs.map { if (it.name.startsWith(t) && !it.isProtected()) it.copy(lines = it.lines.take(1 + keep).map { l -> l.take(400) }) else it }
        }
        // Still too long: shorten the longest block that isn't a hard rule, line by line from its end.
        while (total() > budget) {
            val soft = bs.filterNot { it.isProtected() }.ifEmpty { bs.filterNot { b -> HARD.any { b.name.startsWith(it) } } }
            val longest = soft.maxByOrNull { it.length } ?: break
            bs = when {
                longest.lines.size > 2 -> bs.map { if (it === longest) it.copy(lines = it.lines.dropLast(1)) else it }
                longest.length > 300 -> bs.map { if (it === longest) it.copy(lines = it.lines.map { l -> l.take(l.length * 2 / 3) }) else it }
                else -> bs - longest
            }
        }
        return bs.joinToString("\n") { it.toString() }
    }

    /**
     * For services with a hard total limit: the system prompt gets [systemShare] of it, the newest messages
     * the rest (oldest dropped first; the last message is always kept, shortened if it must be).
     */
    fun fitAll(system: String, history: List<ChatMessage>, total: Int, systemShare: Double = 0.62): Pair<String, List<ChatMessage>> {
        val sys = fit(system, (total * systemShare).toInt())
        var left = total - sys.length
        val kept = ArrayDeque<ChatMessage>()
        for (m in history.asReversed()) {
            val len = m.text.length + 16
            if (len <= left) { kept.addFirst(m); left -= len }
            else { if (kept.isEmpty()) kept.addFirst(m.copy(text = m.text.takeLast((left - 16).coerceAtLeast(200)))); break }
        }
        return sys to kept.toList()
    }
}
