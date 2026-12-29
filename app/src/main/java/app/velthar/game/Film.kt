package app.velthar.game

import app.velthar.ai.RadioPlay
import app.velthar.data.ChatMessage
import app.velthar.data.Story

/**
 * A page of a story as a short film. Nobody is asked for a script: who speaks is read from the page ([RadioPlay.cast]), and the
 * cuts follow the old rules. First where we are, then who is there; whoever speaks is seen from the front, two who talk are seen
 * from opposite sides, and at the end the camera leaves.
 */
object Film {
    /** How the camera looks. RISE opens a scene, LEAVE ends it; FACE close, HALF from the waist up, PAIR two in profile, OVER past a shoulder. */
    enum class Cut { RISE, WIDE, SIDE, FACE, HALF, PAIR, OVER, LEAVE }
    /** [who]: the name of whoever speaks, null for the narrator. [seen]: whom the camera looks at, null = everybody. [side] 1 or -1. */
    data class Shot(val cut: Cut, val text: String, val who: String?, val seen: String?, val seconds: Float, val side: Int, /** Said to whoever looks through the camera. */ val you: Boolean = false)

    private const val MOST = 118
    /** Pieces that fit under a picture, cut where one breathes. */
    fun pieces(text: String): List<String> {
        val out = mutableListOf<String>(); var now = ""
        fun add(s: String) { if (now.isEmpty()) now = s else if (now.length + 1 + s.length <= MOST) now += " $s" else { out += now; now = s } }
        for (sentence in text.replace(Regex("\\s+"), " ").trim().split(Regex("(?<=[.!?…][“”\"»«]?)\\s+")).filter { it.isNotBlank() }) {
            if (sentence.length <= MOST) { add(sentence); continue }
            var rest = sentence
            while (rest.length > MOST) { val head = rest.take(MOST); val at = listOf(", ", "; ", ": ", " – ").map { head.lastIndexOf(it) + 1 }.max().takeIf { it > MOST / 3 } ?: head.lastIndexOf(' ').takeIf { it > 0 } ?: MOST; add(rest.take(at).trim()); rest = rest.drop(at).trim() }
            if (rest.isNotEmpty()) add(rest)
        }
        if (now.isNotEmpty()) out += now
        return out.filter { p -> p.any(Char::isLetterOrDigit) }
    }
    /** As long as it takes to read, and never shorter than one can look. */
    fun seconds(text: String) = (1.5f + text.length * 0.058f).coerceIn(2.4f, 9f)

    /** The film of a page. [there]: the names of those one can show, as they stand in the page. */
    fun of(lines: List<RadioPlay.Line>, there: List<String>, title: Float = 3.6f, does: (RadioPlay.Line) -> String? = { null }): List<Shot> {
        val out = mutableListOf(Shot(Cut.RISE, "", null, null, title, 1)); val sides = HashMap<String, Int>(); var last: String? = null; var wide = 0
        fun named(t: String) = there.map { n -> n to words(n).mapNotNull { w -> Regex("(?<!\\p{L})" + Regex.escape(w) + "s?(?!\\p{L})", RegexOption.IGNORE_CASE).find(t)?.range?.first }.let { it.minOrNull() ?: -1 } }.filter { it.second >= 0 }.minByOrNull { it.second }?.first
        for (l in lines) pieces(if (l.role != null) RadioPlay.whole(l.text) else l.text).forEachIndexed { i, p ->
            val who = l.role?.name?.let { n -> there.firstOrNull { it.equals(n, true) } ?: n }; val before = out.last()
            if (who != null && who in there) {
                val side = sides.getOrPut(who) { if (sides.size % 2 == 0) 1 else -1 }
                // The same face twice in a row would be a jump: from close to a little farther, or past the shoulder.
                val cut = if (before.seen != who || before.cut == Cut.PAIR) (if (last != null && last != who && i == 0 && wide % 3 == 2) Cut.OVER else Cut.FACE) else if (before.cut == Cut.FACE) Cut.HALF else Cut.FACE
                out += Shot(cut, p, who, who, seconds(p), side); if (i == 0) wide++; last = who
            } else {
                val seen = does(l)?.takeIf { it in there } ?: named(p); val cut = if (seen != null && !(before.seen == seen && before.cut == Cut.HALF)) Cut.HALF else when (wide++ % 3) { 0 -> Cut.SIDE; 1 -> if (there.size > 1) Cut.PAIR else Cut.WIDE; else -> Cut.WIDE }
                out += Shot(if (cut == before.cut && cut != Cut.HALF) Cut.WIDE.takeIf { before.cut != Cut.WIDE } ?: Cut.SIDE else cut, p, who, if (cut == Cut.HALF) seen else null, seconds(p), if (cut == Cut.HALF) sides[seen] ?: 1 else if (wide % 2 == 0) 1 else -1)
            }
        }
        out += Shot(Cut.LEAVE, "", null, null, 3f, 1)
        return out
    }
    /** The pages a film of the whole story is made of: how it began, every new act, where it was close, and the last. */
    fun scenes(s: Story, most: Int = 6): List<ChatMessage> {
        val pages = s.messages.withIndex().filter { (_, m) -> m.role == "assistant" && m.text.length >= 40 }.toList(); if (pages.size <= 3) return pages.map { it.value }
        val must = pages.filterIndexed { i, p -> i == 0 || i == pages.lastIndex || p.value.opens != null }
        fun worth(p: IndexedValue<ChatMessage>): Int { val end = s.messages.take(p.index).lastOrNull { it.role != "image" }?.roll?.let(Checks::end)
            return (when (end) { Checks.End.FUMBLE, Checks.End.TRIUMPH -> 5; null -> 0; else -> 1 }) + (if (p.value.milestone != null) 4 else 0) + (if (p.value.text.any { it == '„' || it == '"' || it == '“' }) 1 else 0) }
        val more = (pages - must.toSet()).filter { worth(it) > 0 }.sortedByDescending(::worth).take((most - must.size).coerceAtLeast(0))
        return (must + more).sortedBy { it.index }.map { it.value }
    }
    /** One of those pages, in a few seconds: where it is, what happens, and the word that stays. */
    fun short(lines: List<RadioPlay.Line>, there: List<String>, last: Boolean = false): List<Shot> {
        val all = of(lines, there, 2.6f); val mid = all.drop(1).dropLast(1); val told = mid.firstOrNull { it.who == null }
        val said = mid.filter { it.who != null && it.text.length in 8..100 }.maxByOrNull { (if (it.text.any { c -> c == '!' || c == '?' }) 40 else 0) - kotlin.math.abs(it.text.length - 40) }
        val two = listOfNotNull(told, said).ifEmpty { mid.take(2) }.sortedBy(mid::indexOf)
        return listOf(all.first()) + two + (if (last) all.last() else all.last().copy(seconds = 1.4f))
    }
    /** They noticed the one behind the camera: the last words are said to them, and everybody looks round. */
    fun caught(shots: List<Shot>): List<Shot> { val last = shots.indexOfLast { it.who != null }; if (last < 0) return shots; val who = shots[last].who; var from = last; while (from > 0 && shots[from - 1].who == who) from--
        return shots.mapIndexed { i, x -> if (i >= from) x.copy(you = true) else x } }
    /** Who else was in it, for the names at the end. */
    fun others(s: Story, most: Int = 6) = s.state.npcs.keys.filter { it.isNotBlank() }.sortedByDescending { n -> s.messages.count { it.role == "assistant" && n in it.text } }.take(most)
    /** The part of a talk that ends with [m]: what was said to it, what came back, and a little of what went before when that was short. */
    fun exchange(all: List<ChatMessage>, m: ChatMessage, enough: Int = 260): List<ChatMessage> { val till = all.indexOfFirst { it === m }.takeIf { it >= 0 } ?: all.indexOf(m); if (till < 0) return listOf(m)
        val out = ArrayDeque<ChatMessage>(); var i = till
        while (i >= 0 && out.size < 8) { val x = all[i--]; if (x.role != "user" && x.role != "assistant" || x.image != null) continue
            if (out.isNotEmpty() && x.role == "assistant" && out.first().role == "user" && out.sumOf { it.text.length } >= enough) break
            if (out.isNotEmpty() && m.time - x.time > 6 * 3_600_000L && x.time > 0) break
            out.addFirst(x) }
        return out.toList() }
    private val ACT = Regex("\\*([^*]+)\\*")
    /** A chat as lines: what stands between asterisks is told, the rest is said. With each line whoever does or says it. */
    fun talk(messages: List<ChatMessage>, role: (ChatMessage) -> RadioPlay.Role, call: (ChatMessage) -> String): List<Pair<RadioPlay.Line, String>> = messages.flatMap { m -> val who = role(m); val out = mutableListOf<Pair<RadioPlay.Line, String>>(); var from = 0; val t = m.text
        fun said(x: String) { x.replace(Regex("\\s+"), " ").trim().takeIf { s -> s.any(Char::isLetterOrDigit) }?.let { out += RadioPlay.Line(it, who, t) to who.name } }
        for (a in ACT.findAll(t)) { said(t.substring(from, a.range.first)); from = a.range.last + 1
            val act = a.groupValues[1].trim(); if (act.none(Char::isLetterOrDigit)) continue
            out += RadioPlay.Line((if (m.role == "assistant" && act[0].isLowerCase()) call(m) + " " + act else act.replaceFirstChar(Char::uppercase)).let { if (it.last().isLetterOrDigit()) "$it." else it }, null, t) to who.name }
        said(t.substring(from)); out }
    /** How something is said: the words around it, "knurrt Osdred und ballt die Faust". What stands between two quotes belongs to the first, a sentence that ends in a colon to the second. */
    fun how(page: String, said: String): String { val text = page.replace(Regex("\\s+"), " "); val at = text.indexOf(said.take(24)).takeIf { it >= 0 && said.isNotBlank() } ?: return said
        val end = text.indexOfAny(charArrayOf('“', '”', '"', '«'), at + minOf(said.length, 24)).takeIf { it >= 0 } ?: return said
        val after = text.drop(end + 1).takeWhile { it !in "„“»\"" }.let { t -> if (Regex("^\\s*[,–-]?\\s*\\p{Ll}").containsMatchIn(t)) t.substringBefore(". ").removeSuffix(".") else "" }
        val before = text.take(at).trimEnd('„', '“', '»', '"', ' ').takeIf { it.endsWith(":") }?.dropLast(1)?.split(Regex("(?<=[.!?…“”«])\\s+"))?.last().orEmpty()
        return listOf(before, after).filter { it.isNotBlank() }.joinToString(". ") }
    private fun words(name: String) = listOf(name) + name.split(' ').filter { it.length > 3 && it[0].isUpperCase() }
}
