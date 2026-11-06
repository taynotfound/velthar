package app.velthar.ai

import kotlin.math.ln

/**
 * World bibles can be long (pasted wiki pages, rulebooks). Dumping all of it into every prompt
 * gets it cut off (on-device models keep ~6000 characters) or skimmed, and nobody can tell whether
 * the narrator really used it. Instead: split it into titled sections, pick the sections that match
 * what is happening right now (BM25 over the recent action, place, quests and names), and send those
 * in full. The narrator has to name the sections it used, and only real section titles are shown.
 */
object Lore {
    data class Section(val title: String, val text: String) {
        val words: List<String> by lazy { tokens("$title $text") }
    }

    private val STOP = setOf(
        "der", "die", "das", "und", "oder", "aber", "ein", "eine", "einen", "einem", "einer", "eines", "den", "dem", "des",
        "ist", "sind", "war", "hat", "haben", "mit", "von", "zu", "zum", "zur", "im", "in", "an", "am", "auf", "aus", "bei",
        "für", "nicht", "kein", "keine", "sich", "sie", "er", "es", "ich", "du", "wir", "ihr", "man", "auch", "noch", "nur",
        "wie", "als", "wenn", "dass", "so", "was", "wer", "the", "and", "of", "to", "a", "is", "in", "it", "you",
    )

    fun tokens(s: String): List<String> =
        s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 2 && it !in STOP }.map { stem(it) }

    /** Very light German/English stemming so "Runen" finds "Rune" and "Wälder" finds "Wald"-ish words. */
    private fun stem(w: String): String {
        var x = w.replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss")
        for (suf in listOf("ungen", "ung", "en", "er", "es", "e", "n", "s")) if (x.length > suf.length + 3 && x.endsWith(suf)) { x = x.dropLast(suf.length); break }
        return x
    }

    /**
     * Splits on headings ("# Title", "TITLE:", "Title:" at line start, blank-line paragraphs) and keeps
     * sections around [target] characters, so each one is a coherent piece the model can quote from.
     */
    fun split(lore: String, target: Int = 900): List<Section> {
        // Markdown headings win when the text has them; otherwise "TITLE:" / "Title: text" lines start sections.
        // (Mixing both made prose like "Die dunkle Seite: …" swallow the real "# Die Rote Schuld" section.)
        val markdown = lore.lines().any { it.trimStart().startsWith("#") }
        val heading = if (markdown) Regex("^\\s*#{1,4}\\s+.+$")
            else Regex("^\\s*([A-ZÄÖÜ][A-ZÄÖÜ0-9 &/–-]{2,40}:.*|[A-ZÄÖÜ][\\p{L} &/–-]{2,40}:\\s.*)$")
        val raw = mutableListOf<Pair<String, StringBuilder>>()
        lore.lines().forEach { line ->
            val m = heading.matchEntire(line)
            if (m != null) {
                val h = line.trim().trimStart('#').trim()
                val title = (if (markdown) h else h.substringBefore(':')).trim().take(40)
                raw += title to StringBuilder(if (markdown) "" else h.substringAfter(':', "").trim())
            } else {
                if (raw.isEmpty()) raw += "" to StringBuilder()
                raw.last().second.append('\n').append(line)
            }
        }
        val out = mutableListOf<Section>()
        raw.forEach { (title, sb) ->
            val text = sb.toString().trim()
            if (text.isBlank()) return@forEach
            // Long sections are split at paragraph or sentence boundaries; parts keep the title.
            val paras = text.split(Regex("\\n\\s*\\n")).flatMap { p -> if (p.length <= target) listOf(p) else p.split(Regex("(?<=[.!?])\\s+")) }
            var cur = StringBuilder(); var part = 1
            fun flush() {
                if (cur.isNotBlank()) {
                    val t = title.ifBlank { cur.toString().trim().split(Regex("\\s+")).take(4).joinToString(" ") }
                    out += Section(if (part > 1) "$t ($part)" else t, cur.toString().trim()); part++
                }
                cur = StringBuilder()
            }
            paras.forEach { p -> if (cur.length + p.length > target && cur.isNotEmpty()) flush(); cur.append(p.trim()).append('\n') }
            flush()
        }
        return out
    }

    /** BM25 ranking of [sections] for [query]; the first section (the world's overview) is always kept. */
    fun select(sections: List<Section>, query: String, budget: Int = 3500): List<Section> {
        if (sections.isEmpty()) return emptyList()
        if (sections.sumOf { it.text.length } <= budget) return sections
        val q = tokens(query).distinct()
        val n = sections.size.toDouble()
        val avg = sections.map { it.words.size }.average().coerceAtLeast(1.0)
        val df = q.associateWith { t -> sections.count { t in it.words } }
        val scored = sections.mapIndexed { i, s ->
            val tf = s.words.groupingBy { it }.eachCount()
            val titleWords = tokens(s.title).toSet()
            val score = q.sumOf { t ->
                val f = (tf[t] ?: 0).toDouble()
                if (f == 0.0) 0.0 else {
                    val idf = ln(1 + (n - df.getValue(t) + 0.5) / (df.getValue(t) + 0.5))
                    idf * f * 2.2 / (f + 1.2 * (0.25 + 0.75 * s.words.size / avg)) * (if (t in titleWords) 2.0 else 1.0)
                }
            }
            Triple(i, s, score)
        }
        val chosen = mutableListOf(sections.first())
        var used = sections.first().text.length
        scored.drop(1).filter { it.third > 0 }.sortedByDescending { it.third }.forEach { (_, s, _) ->
            if (used + s.text.length <= budget) { chosen += s; used += s.text.length }
        }
        // Keep the original order so the excerpts read naturally.
        return chosen.sortedBy { sections.indexOf(it) }
    }

    /** "<src>Glasheiden, Gastrecht, Erfunden</src>" → only titles that really were in the excerpts. */
    fun validSources(claimed: List<String>, given: List<Section>): List<String> =
        claimed.mapNotNull { c ->
            given.firstOrNull { it.title.equals(c.trim(), true) }?.title
                ?: given.firstOrNull { c.trim().length >= 4 && it.title.contains(c.trim(), true) }?.title
        }.distinct()
}
