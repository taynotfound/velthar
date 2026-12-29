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

    private val COMMON = ("aber|auch|dass|dann|doch|eben|eine|einen|einem|einer|eines|etwas|ganz|gerade|haben|hast|hatte|hätte|habe|heute|hier|immer|jetzt|kann|kannst|kein|keine|keinen|könnte|machen|mach|mehr|mein|meine|meinen|meiner|mich|muss|nach|nicht|nichts|noch|nur|oder|ohne|schon|sein|sehr|sich|sind|soll|über|unter|viel|vielleicht|wäre|warum|weil|weiß|weißt|wenn|werden|wieder|will|willst|wird|wirst|wirklich|würde|zwei|dein|deine|deinen|deiner|dich|dieser|diese|dieses|diesen|damit|darf|denn|einfach|bist|macht|sagen|sage|sagt|lass|gibt|geht|kommt|komm|gehen|" +
        "that|this|with|have|what|when|your|you're|just|like|them|they|from|about|would|could|there|here|will|been|than|then|only|know|think|don't|because|something|nothing|really").split('|').toSet()
    private val CALLS = Regex(", (\\p{Lu}\\p{Ll}{2,})(?=\\s*[.!?,…])")
    /** What is said over and over: the same way into a sentence, the same word in nearly every reply, the name at the end of it. */
    fun refrain(replies: List<String>): List<String> { val last = replies.takeLast(5).map { ACT.replace(it, " . ").replace(Regex("[„“”\"»«]"), " ") }; if (last.size < 2) return emptyList()
        fun again(n: Int, of: (String) -> List<String>) = last.flatMap { of(it).distinct() }.groupingBy { it }.eachCount().filter { it.value >= n }.entries.sortedByDescending { it.value }.map { it.key }
        val starts = again(2) { t -> t.split(Regex("[.!?…\\n]+")).map { s -> WORD.findAll(s).map { it.value.lowercase() }.toList() }.filter { it.size >= 3 }.map { it.take(3).joinToString(" ") } }.take(3)
        val words = again(4) { t -> WORD.findAll(t).map { it.value.lowercase() }.filter { it.length >= 4 && it !in COMMON }.toList() }.take(2)
        val name = again(3) { t -> CALLS.findAll(t).map { it.groupValues[1] }.toList() }.firstOrNull()
        return starts.map { "»$it …«" } + words.filter { w -> name?.equals(w, true) != true }.map { "»$it«" } + listOfNotNull(name?.let { "»$it« als Anrede" }) }
    fun unsaid(replies: List<String>) = refrain(replies).let { if (it.isEmpty()) "" else "Das hast du zuletzt immer wieder gesagt, diesmal kommt es nicht vor (und auch kein Wort darüber): ${it.joinToString()}. " }
    private fun sentences(t: String) = t.split(Regex("[.!?…*\\n]+")).map { s -> WORD.findAll(s).joinToString(" ") { it.value.lowercase() } }.filter { it.count { c -> c == ' ' } >= 2 }
    /** How much of [text] was already said word for word in the replies before it, 0 to 1. A tired model sends the same answer twice. */
    fun copied(text: String, replies: List<String>): Double { val mine = sentences(text); val all = mine.sumOf { it.length }; if (all < 60) return 0.0; val old = replies.takeLast(10).flatMap(::sentences).toSet(); return mine.filter { it in old }.sumOf { it.length }.toDouble() / all }
    const val TOO_MUCH = 0.35

    /** The same for a round at the fire: several people in one reply, and not all of them fiddle with something before they speak. [nameless] = the player's name if they never said he or she. */
    fun round(history: List<ChatMessage>, nameless: String? = null): String { val said = history.filter { it.role == "assistant" }; val still = said.takeLast(4).none { "*" in it.text }
        val worn = said.takeLast(12).groupBy { it.speaker.orEmpty() }.mapNotNull { (n, l) -> worn(l.map { it.text }, history.lastOrNull { it.role == "user" }?.text.orEmpty(), 2).take(3).ifEmpty { null }?.let { "$n: ${it.joinToString()}" } }
        return " | RHYTHMUS DIESER RUNDE: Sie reden einfach los, ohne vorher etwas zu tun. " +
            (if (still) "Höchstens EINE Figur tut nebenbei etwas Kleines in *Sternchen*, mitten im Reden; alle anderen reden nur. " else "Diesmal KEINE Handlungen in Sternchen, bei niemandem. ") + "Sie antworten aufeinander, fallen sich ins Wort, widersprechen; mal ist es ein Wort, mal sind es drei Sätze; zusammen höchstens fünf Wortmeldungen. " +
            (nameless?.let { "Der Spieler wird mit „du“ angeredet, der Name fällt höchstens einmal in der Runde; reden sie untereinander über den Spieler, heißt es „lass $it erzählen“, nie „lass ihn“ oder „lass sie“; auch kein „Herr“, „Kerl“, „Junge“, „Dame“ oder „Mädchen“ für den Spieler. " } ?: "") +
            (if (worn.isEmpty()) "" else "Verbraucht, diesmal nicht: ${worn.joinToString("; ")}. ") }

    /** A player who writes "*I sit down*" is imitated: the companion's gestures turn to "I" as well, and back again a line later (measured: 17 of 22).
     *  Said right behind the last words, where it counts. A thought in the first person ([note]) stays one. */
    fun staged(sent: List<ChatMessage>, note: String?, name: String): List<ChatMessage> { val at = sent.lastIndex; if (at < 0 || sent[at].role != "user" || "🔴" in sent[at].text || "Ich-Form, " in sent[at].text || "in der Ich-Form" in note.orEmpty()) return sent
        if (sent.takeLast(6).none { acts(it.text).isNotEmpty() }) return sent
        return sent.dropLast(1) + sent[at].copy(text = sent[at].text + "\n\n(Regie: Was $name tut, beginnt in Sternchen gleich mit dem Verb in der dritten Person, ohne „ich“, „mein“, „sie“, „er“ und ohne Namen. Der Spieler heißt dabei immer „du“, „dich“, „dir“, nie beim Namen. Gesprochen sagt $name natürlich „ich“.)") }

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
        return " | RHYTHMUS DIESER ANTWORT (wichtiger als das übliche Format): " + size + shape + (if (worn.isEmpty()) "" else "Verbraucht, lass es diesmal weg: ${worn.joinToString()}. ") + unsaid(replies) + "Die Tags bleiben wie immer und zählen nicht mit: <thoughts>, <ideas>, <later>, <affection> – und <fact>, sobald er etwas Neues über sich, seine Leute oder seine Pläne erzählt." }
}
