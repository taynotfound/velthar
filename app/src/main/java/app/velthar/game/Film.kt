package app.velthar.game

import app.velthar.ai.RadioPlay

/**
 * A page of a story as a short film. Nobody is asked for a script: who speaks is read from the page ([RadioPlay.cast]), and the
 * cuts follow the old rules. First where we are, then who is there; whoever speaks is seen from the front, two who talk are seen
 * from opposite sides, and at the end the camera leaves.
 */
object Film {
    /** How the camera looks. RISE opens a scene, LEAVE ends it; FACE close, HALF from the waist up, PAIR two in profile, OVER past a shoulder. */
    enum class Cut { RISE, WIDE, SIDE, FACE, HALF, PAIR, OVER, LEAVE }
    /** [who]: the name of whoever speaks, null for the narrator. [seen]: whom the camera looks at, null = everybody. [side] 1 or -1. */
    data class Shot(val cut: Cut, val text: String, val who: String?, val seen: String?, val seconds: Float, val side: Int)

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
    fun of(lines: List<RadioPlay.Line>, there: List<String>, title: Float = 3.6f): List<Shot> {
        val out = mutableListOf(Shot(Cut.RISE, "", null, null, title, 1)); val sides = HashMap<String, Int>(); var last: String? = null; var wide = 0
        fun named(t: String) = there.map { n -> n to words(n).mapNotNull { w -> Regex("(?<!\\p{L})" + Regex.escape(w) + "s?(?!\\p{L})", RegexOption.IGNORE_CASE).find(t)?.range?.first }.let { it.minOrNull() ?: -1 } }.filter { it.second >= 0 }.minByOrNull { it.second }?.first
        for (l in lines) pieces(l.text).forEachIndexed { i, p ->
            val who = l.role?.name?.let { n -> there.firstOrNull { it.equals(n, true) } ?: n }; val before = out.last()
            if (who != null && who in there) {
                val side = sides.getOrPut(who) { if (sides.size % 2 == 0) 1 else -1 }
                // The same face twice in a row would be a jump: from close to a little farther, or past the shoulder.
                val cut = if (before.seen != who || before.cut == Cut.PAIR) (if (last != null && last != who && i == 0 && wide % 3 == 2) Cut.OVER else Cut.FACE) else if (before.cut == Cut.FACE) Cut.HALF else Cut.FACE
                out += Shot(cut, p, who, who, seconds(p), side); if (i == 0) wide++; last = who
            } else {
                val seen = named(p); val cut = if (seen != null && !(before.seen == seen && before.cut == Cut.HALF)) Cut.HALF else when (wide++ % 3) { 0 -> Cut.SIDE; 1 -> if (there.size > 1) Cut.PAIR else Cut.WIDE; else -> Cut.WIDE }
                out += Shot(if (cut == before.cut && cut != Cut.HALF) Cut.WIDE.takeIf { before.cut != Cut.WIDE } ?: Cut.SIDE else cut, p, who, if (cut == Cut.HALF) seen else null, seconds(p), if (cut == Cut.HALF) sides[seen] ?: 1 else if (wide % 2 == 0) 1 else -1)
            }
        }
        out += Shot(Cut.LEAVE, "", null, null, 3f, 1)
        return out
    }
    private fun words(name: String) = listOf(name) + name.split(' ').filter { it.length > 3 && it[0].isUpperCase() }
}
