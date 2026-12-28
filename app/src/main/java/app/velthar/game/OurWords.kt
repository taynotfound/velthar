package app.velthar.game

import app.velthar.data.*

/** "Your words": what the two of you keep coming back to, picked up by one from the other. Counted in the chat itself, without any AI. */
object OurWords {
    /** [mine]: you brought it up. [line]: the sentence in which it first came up. */
    data class Word(val word: String, val times: Int, val mine: Boolean, val line: String, val time: Long)

    private val german = Regex("(?<=[\\p{Ll},;–] )\\p{Lu}\\p{L}{3,}")   // inside a sentence only a noun has a capital letter
    private val english = Regex("(?<!\\p{L})\\p{L}{5,}(?!\\p{L})")
    // Words everybody uses are nobody's own.
    private val plain = ("abend morgen mittag nacht nachmittag heute gestern montag dienstag mittwoch donnerstag freitag samstag sonntag woche wochen monat jahr jahre stunde stunden minute minuten " +
        "zeit leute mensch menschen sache sachen ding dinge dingen frage fragen antwort wort worte wörter teil stück mann frau kind kinder hand hände händen auge augen kopf gesicht stimme blick herz seite ende anfang " +
        "arbeit haus hause leben welt lust angst glück recht moment augenblick schluss spaß grund idee name namen problem gedanken euch ihnen ihrer ihre ihren eure eurem dein deine deiner beiden stimmt danke bitte " +
        "about after again against almost already always another anything around because before behind being believe better between could every everything exactly first friend getting going great guess happy having hello " +
        "maybe might morning never night nothing other people please probably quite really right should since someone something sometimes sorry still thank thanks their there these thing things think thinking those though thought through " +
        "today together tomorrow tonight under until wanted wants where which while without would wouldn yesterday yours little looks looking maybe course world whole after years").split(' ').toSet()
    /** One word in its forms: "Gans", "Gänse" stay two, "Löffel" and "Löffels" are one. */
    private fun root(w: String) = w.lowercase().let { if (it.length > 5) it.removeSuffix("s") else it }

    /** At most [most] words, the most loved first. [names]: people and places are no words of yours. [serious]: what was said in a hard hour is not turned into a game. */
    fun of(messages: List<ChatMessage>, names: List<String> = emptyList(), most: Int = 6, serious: (String) -> Boolean = { false }): List<Word> {
        val not = names.flatMap { it.split(Regex("[^\\p{L}]+")) }.filter { it.length > 2 }.map(::root).toSet()
        val said = LinkedHashMap<String, MutableList<Pair<ChatMessage, String>>>()
        messages.filter { (it.role == "user" || it.role == "assistant") && !serious(it.text) }.forEach { m ->
            val t = BackThen.spoken(m.text)
            (if (tr("de", "en") == "de") german else english).findAll(t).map { it.value }.distinctBy(::root).forEach { w -> val r = root(w)
                if (r !in plain && w.lowercase() !in plain && r !in not) said.getOrPut(r) { mutableListOf() } += m to w } }
        return said.values.filter { l -> l.size >= 3 && l.any { it.first.role == "user" } && l.any { it.first.role == "assistant" } }
            // Shared evenly counts more than one of you repeating it.
            .sortedWith(compareByDescending<List<Pair<ChatMessage, String>>> { l -> minOf(l.count { it.first.role == "user" }, l.count { it.first.role == "assistant" }) }.thenByDescending { it.size })
            .take(most).map { l -> val (m, w) = l.first(); Word(w, l.size, m.role == "user", sentence(BackThen.spoken(m.text), w), m.time) }
    }
    private fun sentence(t: String, w: String): String { val s = t.split(Regex("(?<=[.!?…])\\s+")).firstOrNull { w in it } ?: t
        if (s.length <= 160) return s; val at = s.indexOf(w); val from = (at - 70).coerceAtLeast(0); val cut = s.substring(from, (at + w.length + 70).coerceAtMost(s.length))
        return (if (from > 0) "… " + cut.substringAfter(' ') else cut).let { if (at + w.length + 70 < s.length) it.substringBeforeLast(' ') + " …" else it } }
}
