package app.velthar.game

import app.velthar.data.ChatMessage

/**
 * Keeps a long talk from ticking like a clock. Left alone, a model finds one shape and stays with it: gesture, paragraph, gesture,
 * paragraph, eighty words to a story and eighty to "ok" (measured 2026-12-28: 25 of 25 replies began with a gesture).
 * What came before decides what this reply may not do again.
 */
object Rhythm {
    private val ACT = Regex("\\*([^*\n]+)\\*"); private val NOUN = Regex("(?<=\\p{L}[\\s,]{1,2})\\p{Lu}\\p{Ll}{3,}"); private val WORD = Regex("\\p{L}+")
    private val TELL = Regex("(?<!\\p{L})(erzähl\\w*|und dann|weiter|warum|wieso|weshalb|wie war|erklär\\w*|beschreib\\w*|geschichte|tell me|and then|go on|why|explain|describe|story)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val LINK = setOf("und", "als", "ob", "der", "die", "das", "den", "dem", "and", "as", "the", "if")
    private fun count(t: String) = WORD.findAll(t).count()
    private fun acts(t: String) = ACT.findAll(t).map { it.groupValues[1] }.toList()

    /** Things and moves that came up in at least [often] of the last six replies' gestures; [but] = what is being talked about just now. */
    fun worn(replies: List<String>, but: String = "", often: Int = 3): List<String> { val last = replies.takeLast(6).map { acts(it).joinToString(" . ") }
        fun again(of: (String) -> List<String>, n: Int) = last.flatMap { of(it).distinct() }.groupingBy { it }.eachCount().filter { it.value >= n }.entries.sortedByDescending { it.value }.map { it.key }.filter { w -> w.split(' ').none { x -> x.length > 3 && but.contains(x, true) } }
        val things = again({ t -> NOUN.findAll(t).map { it.value }.toList() }, often).take(5)
        // "hebt eine Braue" wears out faster than a cup on the table does.
        val moves = again({ t -> t.lowercase().split(Regex("[.,;–]")).flatMap { s -> WORD.findAll(s).map { it.value }.toList().windowed(3).map { it.joinToString(" ") }.filter { w -> w.substringBefore(' ') !in LINK } } }, 2).filter { m -> things.none { m.contains(it, true) } }.take(3)
        return things + moves }

    /** The same for a round at the fire: several people in one reply, and not all of them fiddle with something before they speak. [nameless] = the player's name if they never said he or she. */
    fun round(history: List<ChatMessage>, nameless: String? = null): String { val said = history.filter { it.role == "assistant" }; val still = said.takeLast(4).none { "*" in it.text }
        val worn = said.takeLast(12).groupBy { it.speaker.orEmpty() }.mapNotNull { (n, l) -> worn(l.map { it.text }, history.lastOrNull { it.role == "user" }?.text.orEmpty(), 2).take(3).ifEmpty { null }?.let { "$n: ${it.joinToString()}" } }
        return " | RHYTHMUS DIESER RUNDE: Sie reden einfach los, ohne vorher etwas zu tun. " +
            (if (still) "Höchstens EINE Figur tut nebenbei etwas Kleines in *Sternchen*, mitten im Reden; alle anderen reden nur. " else "Diesmal KEINE Handlungen in Sternchen, bei niemandem. ") + "Sie antworten aufeinander, fallen sich ins Wort, widersprechen; mal ist es ein Wort, mal sind es drei Sätze; zusammen höchstens fünf Wortmeldungen. " +
            (nameless?.let { "Der Spieler wird mit „du“ angeredet, der Name fällt höchstens einmal in der Runde; reden sie untereinander über den Spieler, heißt es „lass $it erzählen“, nie „lass ihn“ oder „lass sie“; auch kein „Herr“, „Kerl“, „Junge“, „Dame“ oder „Mädchen“ für den Spieler. " } ?: "") +
            (if (worn.isEmpty()) "" else "Verbraucht, diesmal nicht: ${worn.joinToString("; ")}. ") }

    /** What this reply should be like, given the ones before it and what was just [said]. */
    fun note(history: List<ChatMessage>, said: String): String { val replies = history.filter { it.role == "assistant" }.map { it.text }; if (replies.size < 2) return ""
        val last = replies.takeLast(3); val spoken = ACT.replace(said, " "); val n = count(spoken); val long = last.map(::count).average()
        val size = when { TELL.containsMatchIn(spoken) -> "darf länger werden, wenn es etwas zu erzählen gibt: eine richtige kleine Begebenheit mit Anfang und Ende, bis 120 Wörter. "
            n in 1..2 -> "höchstens 25 Wörter; auf so wenig passt kein Vortrag. "
            long > 55 -> "höchstens 45 Wörter. "
            else -> "so lang, wie es braucht. " }
        val shape = when { replies.size % 4 == 3 -> "Diesmal ganz ohne Handlung in Sternchen: nur, was du sagst. "
            replies.last().trimStart().startsWith("*") -> "Fang mit gesprochenen Worten an, nicht mit einer Handlung; höchstens eine kurze Handlung, irgendwo mittendrin. "
            last.all { acts(it).size > 1 } -> "Höchstens eine kurze Handlung. "
            else -> "" }
        val worn = worn(replies, said)
        return " | RHYTHMUS DIESER ANTWORT (wichtiger als das übliche Format): " + size + shape + (if (worn.isEmpty()) "" else "Verbraucht, lass es diesmal weg: ${worn.joinToString()}. ") + "Die Tags bleiben wie immer und zählen nicht mit: <thoughts>, <ideas>, <later>, <affection> – und <fact>, sobald er etwas Neues über sich, seine Leute oder seine Pläne erzählt." }
}
