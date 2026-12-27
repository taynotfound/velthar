package app.velthar.game

import app.velthar.data.*

/** Finds what was said, in every chat, campfire and adventure. On the phone, without any AI. */
object Find {
    enum class Where { CHAT, FIRE, STORY }
    /** [at]: the message's place in its conversation (-1 = the last page of an adventure). [marks]: the found words inside [text]. */
    data class Hit(val where: Where, val id: String, val at: Int, val title: String, val who: String, val text: String, val marks: List<IntRange>, val time: Long)
    const val LEAST = 2; const val MOST = 60; private const val EACH = 8; private const val WIDE = 130

    /** Lower case and without accents, letter for letter, so that places in it are places in the original. */
    internal fun flat(s: String): String { val c = CharArray(s.length); for (i in s.indices) { val ch = s[i].lowercaseChar(); c[i] = if (ch < '\u0080') ch else java.text.Normalizer.normalize(ch.toString(), java.text.Normalizer.Form.NFD).firstOrNull() ?: ch }; return String(c) }
    private fun words(q: String) = flat(q).split(Regex("[\\s,;]+")).map { it.trim('"', '„', '“', '»', '«') }.filter { it.length >= LEAST }.distinct().take(6)

    /** The stretch of a message around the first found word. */
    internal fun cut(text: String, words: List<String>): Pair<String, List<IntRange>>? { val plain = text.replace("*", "").replace(Regex("\\s+"), " ").trim(); val f = flat(plain); if (words.isEmpty() || words.any { it !in f }) return null
        val first = words.minOf { f.indexOf(it) }; var a = (first - WIDE / 3).coerceAtLeast(0); if (a > 0) a = plain.indexOf(' ', a).let { if (it < 0 || it >= first) first else it + 1 }
        var z = (a + WIDE).coerceAtMost(plain.length); if (z < plain.length) z = plain.lastIndexOf(' ', z).takeIf { it > first + words.minOf { w -> w.length } } ?: z
        val pre = if (a > 0) "… " else ""; val part = pre + plain.substring(a, z) + if (z < plain.length) " …" else ""; val g = flat(part)
        val marks = words.flatMap { w -> generateSequence(g.indexOf(w).takeIf { it >= 0 }) { i -> g.indexOf(w, i + w.length).takeIf { it >= 0 } }.map { it until it + w.length }.toList() }.sortedBy { it.first }
        return part to marks.fold(mutableListOf()) { l, r -> if (l.isNotEmpty() && r.first <= l.last().last) l[l.lastIndex] = l.last().first..maxOf(l.last().last, r.last) else l += r; l } }

    fun search(p: Profile, query: String, you: String): List<Hit> { val w = words(query); if (w.isEmpty()) return emptyList(); val out = mutableListOf<Hit>()
        fun look(where: Where, id: String, title: String, m: List<ChatMessage>, teller: String) { var n = 0
            for (i in m.indices.reversed()) { if (n >= EACH) break; val x = m[i]; if (x.role == "image" || x.text.startsWith("(")) continue; val (t, marks) = cut(x.text, w) ?: continue; n++
                out += Hit(where, id, i, title, if (x.role == "user") you else x.speaker?.takeIf { it.isNotBlank() }?.substringBefore(' ') ?: teller, t, marks, x.time) } }
        p.chats.forEach { c -> p.characters.firstOrNull { it.id == c.characterId }?.let { look(Where.CHAT, it.id, it.name, c.messages, it.name.substringBefore(' ')) } }
        p.groups.forEach { look(Where.FIRE, it.id, it.title, it.messages, it.title) }
        p.stories.forEach { s -> look(Where.STORY, s.id, s.title, s.messages, tr("Erzähler", "Narrator")); s.ending?.let { e -> cut(e.title + ". " + e.text, w)?.let { (t, marks) -> out += Hit(Where.STORY, s.id, -1, s.title, tr("Die letzte Seite", "The last page"), t, marks, e.time) } } }
        return out.sortedByDescending { it.time }.take(MOST) }
}
