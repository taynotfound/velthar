package app.velthar.ai

/**
 * "… and pulls the hand back, as if burnt": small models hang a comparison onto nearly every gesture (measured 2026-12-30: about 150 of
 * them in 640 lines), and asking them not to changes nothing. Now and then it is a good one, so one in three answers may keep one; the
 * others simply end where the gesture ends. Only gestures between stars, never what somebody says.
 */
object AsIf {
    private val ACT = Regex("\\*([^*\n]+)\\*"); private val WORD = Regex("\\p{L}+")
    private val LIKE = Regex(",? (?:(?<=, )als (?:ob|hätte|wäre|würde|wollte|müsste|könnte|suchte|gäbe|sollte|dürfte)\\p{L}*|(?<=, )wie (?:jemand|einer|eine), (?:der|die)|as (?:if|though)|like (?:he|she|it|they)(?:['’](?:s|d|re|ve)| is| was| were| had| has| have)|(?<=, )like (?:someone|somebody|(?:an? )\\p{L}+ (?:who|that|\\p{L}{2,}ing)))(?!\\p{L})[^.!?…;:–„“”»«\"*\n]*", RegexOption.IGNORE_CASE)
    /** Without the comparison these would hang in the air: "tut so, als …", "looks as if …". */
    private val NEEDS = Regex("(?<!\\p{L})(?:so|tut|tust|tue|tat|tun|sieht|siehst|sehe|aussehen|aussieht|klingt|klingst|klinge|wirkt|wirkst|wirke|fühlt|fühle|fühlst|fühlen|hört|scheint|scheinst|anders|mehr|lieber|eher|länger|weniger|kürzer|looks?|sounds?|feels?|seems?|acts?|pretends?|not|nicht)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** Behind a comma these still belong to the comparison; anything else is a new gesture that must stay. */
    private val STILL = Regex("^\\s*(?:sondern|dass|ob|der|die|das|den|dem|deren|dessen|was|wie|wo|wer|wohin|etwas|nur|als|wenn|weil|bis|zu|ohne|um|but|that|which|who|what|where|if|because|only)(?!\\p{L})", RegexOption.IGNORE_CASE)

    private val OPEN = Regex(", ob |\\b(?:whether|if) you\\b", RegexOption.IGNORE_CASE)

    /** "A dry huff, almost a laugh": four times in five answers (measured 2026-12-30, English). Once in a while it may be one. */
    private val ALMOST = Regex("(?:, | that(?:['’]s| is| was) )(?:almost|half|nearly|not quite|maybe half) an? (?:laugh|smile|chuckle|grin)(?=[,.;*]|$)|, (?:(?:der|die|das) )?(?:fast|beinahe|halb) ein (?:Lachen|Lächeln|Grinsen)(?: (?:ist|war|wird))?(?=[,.;*]|$)", RegexOption.IGNORE_CASE)
    private fun oneLaugh(text: String, before: List<String>): String { var left = if (before.takeLast(6).any(ALMOST::containsMatchIn)) 0 else 1
        return ACT.replace(text) { m -> "*" + ALMOST.replace(m.groupValues[1]) { l -> if (left-- > 0) l.value else "" } + "*" } }

    fun has(t: String) = ACT.findAll(t).any { cut(it.groupValues[1], 0) != it.groupValues[1] }
    /** [before]: the answers that came before this one, the newest last. */
    fun spared(text: String, before: List<String>): String { var may = if (before.takeLast(2).any(::has)) 0 else 1
        return ACT.replace(oneLaugh(text, before)) { m -> val act = m.groupValues[1]; val n = LIKE.findAll(act).count(); if (n == 0) m.value else { val out = cut(act, may); if (cut(act, 0) != act) may = 0; "*$out*" } } }

    private val SAID = Regex("„[^“”\"]*[“”\"]|»[^«]*«|«[^»]*»|“[^”]*”|\"[^\"]*\"")
    /** The same for a page of a story, where nothing stands between stars: one a page. What is said in quotes stays as it is. */
    fun told(page: String): String = cut(page, 1, SAID.findAll(page).map { it.range }.toList())

    private fun cut(act: String, keep: Int, said: List<IntRange> = emptyList()): String { var left = keep; val out = StringBuilder(); var at = 0
        for (m in LIKE.findAll(act)) { val start = act.substring(0, m.range.first).indexOfLast { it in ".!?…;:–„“”»«\"\n" } + 1; val main = act.substring(start, m.range.first)
            if (said.any { m.range.first in it }) continue
            if (WORD.findAll(main).count() < 3 || NEEDS.containsMatchIn(main)) continue
            // "… as if to check whether you have ink on them. You don't.": the next sentence answers it.
            if (OPEN.containsMatchIn(m.value) && WORD.containsMatchIn(act.substring(m.range.last + 1))) continue
            if (left > 0) { left--; continue }
            // A second gesture behind a comma stays.
            val parts = m.value.removePrefix(",").split(","); val own = if (parts.size > 1 && Regex("^ wie (?:jemand|einer|eine)$", RegexOption.IGNORE_CASE).matches(parts[0])) 2 else 1
            var k = own; while (k < parts.size && STILL.containsMatchIn(parts[k])) k++
            out.append(act, at, m.range.first); at = m.range.last + 1; if (k < parts.size) out.append(parts.drop(k).joinToString(",").let { if (Regex("^ (?:und|and) ").containsMatchIn(it)) it else ",$it" }) else if (m.value.endsWith(" ")) out.append(" ") }
        return out.append(act.substring(at)).toString() }
}
