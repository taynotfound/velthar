package app.velthar.game

/**
 * A choice in an adventure is something the player does: "Ich küsse dich langsam" leaves open whom, since "du" on the page is the player.
 * While two of them are close it can only be the other one, and the phone puts the name there. What is said in quotes stays as it is.
 */
object Address {
    private fun w(s: String) = Regex("(?<!\\p{L})(?:$s)(?!\\p{L})")
    private val YOU = w("[Dd]u|dich|dir|dein(?:e[mnrs]?)?")
    private val QUOTED = Regex("[„“\"»][^„“”\"«»]*[“”\"«]")
    /** Words that end like a verb of "du" and are none. */
    private val NONE = setOf("fast", "erst", "zuerst", "selbst", "sonst", "meist", "längst", "ernst", "fest", "zunächst", "nächst", "möglichst", "umsonst", "lust", "last", "angst", "brust", "faust")
    private val ODD = mapOf("hast" to "hat", "bist" to "ist", "willst" to "will", "kannst" to "kann", "musst" to "muss", "sollst" to "soll", "darfst" to "darf", "magst" to "mag", "weißt" to "weiß", "wirst" to "wird", "hattest" to "hatte", "hättest" to "hätte", "warst" to "war", "wärst" to "wäre", "wolltest" to "wollte", "konntest" to "konnte", "könntest" to "könnte", "möchtest" to "möchte", "würdest" to "würde", "solltest" to "sollte")
    private fun third(verb: String): String = ODD[verb] ?: when { verb.endsWith("sst") || verb.endsWith("ßt") || verb.endsWith("zt") -> verb; verb.endsWith("tst") -> verb.dropLast(2); verb.endsWith("est") -> verb.dropLast(2) + "t"; else -> verb.dropLast(2) + "t" }

    /** [gender]: like Prompts.genderOf. Unchanged unless the line is told by the player ("Ich …") and speaks to somebody. */
    fun named(option: String, name: String, gender: String?): String {
        val said = QUOTED.findAll(option).map { it.range }.toList(); fun out(i: Int) = said.none { i in it }
        if (!w("[Ii]ch|mich|mir").findAll(option).any { out(it.range.first) }) return option
        val hits = YOU.findAll(option).filter { out(it.range.first) }.toList(); if (hits.isEmpty()) return option
        val she = gender?.startsWith("weib"); var known = w(Regex.escape(name)).containsMatchIn(option); val sb = StringBuilder(); var at = 0; val verbs = mutableListOf<IntRange>()
        for (h in hits) if (h.value.lowercase() == "du") { val from = option.lastIndexOfAny(charArrayOf(',', '.', ':', ';'), h.range.first) + 1; val to = option.indexOfAny(charArrayOf(',', '.', ':', ';', '!', '?', '„', '“', '"'), h.range.first).let { if (it < 0) option.length else it }
            val found = Regex("\\p{Ll}{2,}(?:st|ßt|zt)(?!\\p{L})").findAll(option.substring(from, to)).map { it.range.first + from..it.range.last + from }.filter { r -> r.first == 0 || !option[r.first - 1].isLetter() }.filter { option.substring(it) !in NONE }.toList()
            if (found.isEmpty()) return option; verbs += found }
        val marks = (hits.map { it.range to it.value } + verbs.distinct().map { it to "" }).sortedBy { it.first.first }
        for ((r, v) in marks) { sb.append(option, at, r.first); at = r.last + 1; val low = v.lowercase()
            sb.append(when { v.isEmpty() -> third(option.substring(r)); low.startsWith("dein") -> if (!known || she == null) { known = true; if (name.last() in "sxzß") "$name’" else name + "s" } else (if (she) "ihr" else "sein") + low.drop(4)
                !known || she == null -> { known = true; name }
                low == "du" -> if (she) "sie" else "er"; low == "dich" -> if (she) "sie" else "ihn"; else -> if (she) "ihr" else "ihm" }) }
        return sb.append(option.substring(at)).toString()
    }
}
