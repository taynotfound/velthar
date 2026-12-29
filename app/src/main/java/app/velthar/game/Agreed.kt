package app.velthar.game

import app.velthar.data.*

/**
 * A stop word the two of them settled on in the talk itself, or that an adventure begins with ("Sage ich Rotwein, hören wir auf").
 * It holds like the one from the settings: the message is marked with a red light, and from there on everything that knows 🔴 stops.
 */
object Agreed {
    const val HERS = "HAT EUER STOPPWORT GESAGT"
    private const val RED = "🔴"
    private const val Q = "[»„“\"'*”«]*"; private const val W = "$Q(\\p{L}[\\p{L}-]{2,24})$Q"
    private const val END = "(?:hör\\w* \\p{L}+ (?:\\p{L}+ ){0,2}auf|(?:stopp|halt)\\w* \\p{L}+|brech\\w* \\p{L}+ (?:\\p{L}+ )?ab|ist (?:\\p{L}+ )?schluss|(?:we|i|you|it|everything|I'll|we'll) (?:will )?(?:\\p{L}+ )?stops?)"
    private val NAMED = Regex("(?:safe ?word|stopp?-?wort|sicherheitswort|stop ?word)(?: (?:für|for|heute|today|tonight) ?\\p{L}{0,8})?(?: (?:ist|lautet|heißt|sei|wäre|is|will be)|\\s*[:=])\\s+(?:(?:übrigens|also|dann|jetzt|heute|einfach|by the way|just)\\s+)*$W", RegexOption.IGNORE_CASE)
    private val WHEN = listOf("sag(?:e|st|t)? (?:ich|du|einer|jemand|wer von uns) $W\\s*,? (?:dann )?$END", "(?:wenn|sobald|falls) (?:ich|du|einer|jemand|wir)(?: von uns)? $W sag\\w*\\s*,? (?:dann )?$END", "(?:if|when|once) (?:i|you|one of us|either of us|anyone) says? $W\\s*,? (?:then )?$END", "\\bsay $W (?:and|,) (?:\\p{L}+ )?$END").map { Regex(it, RegexOption.IGNORE_CASE) }
    private val NO_WORD = setOf("wichtig", "nötig", "egal", "nicht", "kein", "keine", "das", "der", "die", "ein", "eine", "was", "wie", "noch", "immer", "etwas", "mir", "dir", "uns", "nein", "stopp", "stop", "not", "the", "important", "needed", "what", "still", "something", "this", "that", "it", "no", "ich", "du", "bitte", "dein", "deins", "mein", "unser", "your", "my", "our")
    private fun named(t: String): String? = if (!t.contains("sag", true) && !t.contains("wor", true) && !t.contains("say", true)) null else
        (NAMED.findAll(t) + WHEN.asSequence().flatMap { it.findAll(t) }).sortedBy { it.range.first }.map { it.groupValues[1] }.lastOrNull { it.lowercase() !in NO_WORD }
    /** The word that holds right now: the last one that was named, on whichever side; [hook] is what the adventure begins with. */
    fun word(turns: List<ChatMessage>, hook: String = ""): String? = turns.asReversed().asSequence().filter { it.role == "user" || it.role == "assistant" }.firstNotNullOfOrNull { named(it.text) } ?: named(hook)

    /** What is spoken in short: a stop is one or a few words, not a talk about wine. */
    private fun calls(text: String) = text.replace(Regex("\\*[^*]*\\*"), " . ").split(Regex("(?<=[?])|[.!…,;\\n»«„“”\"]+")).map { it.trim() }.filter { it.isNotEmpty() }.map { if (it.endsWith("?") && it.dropLast(1).trim().lowercase() !in YES) "" else it }.map { c -> Regex("[\\p{L}-]+").findAll(c).map { it.value.lowercase() }.toList() }.filter { it.size in 1..3 }
    private val FINE = setOf("gut", "okay", "ok", "einverstanden", "verstanden", "gemerkt", "abgemacht", "also", "nicht", "kein", "keinen", "ohne", "mit", "und", "oder", "gern", "gerne", "mehr", "noch", "fine", "agreed", "got", "not", "no", "with", "more", "and", "or")
    /** "Mango, okay?" right after it was named is a yes to the word, not the word. */
    private val YES = setOf("gut", "okay", "ok", "einverstanden", "verstanden", "gemerkt", "abgemacht", "fine", "agreed", "got")
    private val PLAIN = setOf("stopp", "stop")
    /** Does [text] call it? [close]: two of them are close or play a role, then a plain "Stopp, bitte" counts too, in the middle of other words. */
    fun called(text: String, turns: List<ChatMessage>, hook: String = "", close: Boolean = false): Boolean { if (text.startsWith("(") || text.trimEnd().endsWith(RED) || named(text) != null) return false; val said = calls(text)
        if (close && said.any { it[0] in PLAIN && "nicht" !in it && "not" !in it }) return true
        val w = word(turns, hook)?.lowercase() ?: return false; if (said.any { it[0] in YES } && said.none { it[0] in PLAIN }) return false; return said.any { c -> w in c && c.none { it in FINE } } }
    /** The word belongs to both: whoever is with the player may say it, and then it is meant. */
    fun hers(turns: List<ChatMessage>, hook: String, name: String): String { val at = turns.indexOfLast { it.role == "assistant" }; if (at < 0 || !called(turns[at].text, turns.take(at), hook)) return ""
        return " | $name $HERS, und es gilt: Was ihr gerade getan habt, ist vorbei und fängt in dieser Antwort nicht wieder an, auch nicht halb. $name erklärt sich nicht lang und entschuldigt sich nicht. Zeig, was $name jetzt braucht (Luft, Abstand, eine Decke, ein Glas Wasser), und wie $name aufnimmt, was der Spieler jetzt tut: Lässt er Raum, wird es warm zwischen euch; drängt er, wird es kühl. Näher wird es erst wieder, wenn $name es selbst will. " }
    fun both(turns: List<ChatMessage>, hook: String, name: String) = word(turns, hook)?.let { "Euer Stoppwort ist »$it«, für beide. $name sagt es nur, wenn es $name wirklich zu viel wird, nie zum Spaß; dann ist sofort Schluss. " }.orEmpty()
    /** The message as it goes on: what they wrote, with the red light behind it. */
    fun marked(text: String) = text.trimEnd() + " " + RED
}
