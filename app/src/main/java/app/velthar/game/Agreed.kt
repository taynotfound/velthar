package app.velthar.game

import app.velthar.data.*

/**
 * A stop word the two of them settled on in the talk itself, or that an adventure begins with ("Sage ich Rotwein, hören wir auf").
 * It holds like the one from the settings: the message is marked with a red light, and from there on everything that knows 🔴 stops.
 */
object Agreed {
    const val HERS = "HAT EUER STOPPWORT GESAGT"
    private const val RED = "🔴"; private const val YELLOW = "🟡"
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
    /** The message as it goes on: what they wrote, with the light behind it. */
    fun marked(text: String) = text.trimEnd() + " " + RED
    fun slowed(text: String) = text.trimEnd() + " " + YELLOW

    private const val STOP = "(?=\\s*(?:[.!…,;*“”\"»«]|$))"
    /** How people say it when nobody thinks of a stop word. Only while two of them are close; "don't stop" is none of these. */
    private val ENOUGH = Regex("(?<!\\p{L})(?:hör\\w* (?:bitte |sofort |jetzt |damit |endlich )*auf(?=\\s*(?:[.!…,;*“”\"»«]|$|bitte|damit|jetzt|sofort|mich (?:zu |an))|\\s+mich \\p{L}+zu)|lass(?:t)? (?:das|es)(?: bitte| jetzt| sein| bleiben)*$STOP|(?:ich |i )?(?:will|möchte) (?:das |es |hier |jetzt |gerade |heute |doch |bitte )*nicht(?: mehr| weiter| weitermachen)*$STOP(?!\\s*,? dass)|(?:das |es )(?:geht|ist|wird) (?:mir )?(?:jetzt |gerade |echt |etwas )*zu (?:weit|viel)$STOP|mir (?:ist|wird|geht) (?:das|es) (?:jetzt |gerade |etwas )*zu (?:weit|viel)$STOP|" +
        "(?:lass uns|wir sollten|können wir) (?:bitte |jetzt |hier |lieber )*(?:aufhören|abbrechen|stoppen)|nicht weiter(?:machen)?$STOP|(?<=^|[.!,] )bitte nicht$STOP|fass mich nicht (?:mehr )?an|ich fühle? mich (?:gerade |damit |dabei |hier )*(?:nicht wohl|unwohl)|(?<!n['’]t )(?<!not )(?<!never )(?<!cannot )(?<!to )stop (?:it|this|that|now|please|touching|kissing)|i (?:do not|don['’]?t) (?:want (?:this|that|to)|wanna)(?: any ?more| right now)?$STOP|(?:this|that|it)(?:['’]s| is) (?:getting )?too (?:much|far)|let['’]?s stop$STOP|don['’]?t touch me|i['’]?m (?:not comfortable|uncomfortable)|get off me)", RegexOption.IGNORE_CASE)
    private val EASE = Regex("(?<!\\p{L})(?:(?<!nicht )(?<!nie )langsamer|nicht (?:ganz )?so (?:schnell|fest|grob|hart|wild|stürmisch|doll)|(?:etwas|bisschen|bitte|sei) (?:sanfter|vorsichtiger|sanft|vorsichtig)|(?<!nicht )(?:sanfter|vorsichtiger)$STOP|zu (?:schnell|grob|fest|hart|wild)|tut (?:mir )?weh|aua|autsch|(?<!not )(?<!n['’]t )slow(?:er| down| it down)|not so (?:fast|hard|rough)|too (?:fast|hard|rough)|(?:be |more )?(?:gentler|gentle)$STOP|that hurts|ouch)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val OWN_EASE = Regex("(?<!\\p{L})(?:ich mag das nicht$STOP|ich brauche? (?:\\p{L}+ ){0,2}(?:pause|moment|minute)|(?:kurze?|kleine) pause|gib mir (?:\\p{L}+ )?(?:moment|minute|sekunde)|i don['’]?t like (?:this|that)|i need a (?:\\p{L}+ )?(?:break|moment|minute|second)|give me a (?:moment|minute|second))", RegexOption.IGNORE_CASE)
    private val WAIT = Regex("(?:bitte |oh,? )?(?:warte|wart|moment|wait|hold on)(?: mal| kurz| bitte| noch| please| a (?:moment|second))*\\s*[.!…]*", RegexOption.IGNORE_CASE)
    /** Told about oneself or the other: "Mein Herz schlägt zu schnell", "Ich küsse dich langsamer" asks for nothing. */
    private val TOLD = Regex("^(?:und |dann |and |then )?(?:ich|mein\\w*|dein\\w*|er|sie|sein\\w*|ihr\\w*|unser\\w*|i|my|your|he|she|his|her|our)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private fun aloud(text: String) = text.replace(Regex("\\*[^*]*\\*"), " . ").trim()
    fun enough(text: String) = !lit(text) && ENOUGH.containsMatchIn(aloud(text))
    fun ease(text: String): Boolean { if (lit(text)) return false; val said = aloud(text).trim(' ', '.', '„', '“', '"', '»', '«'); return WAIT.matches(said) || OWN_EASE.containsMatchIn(said) ||
        said.split(Regex("[.!?…;,\\n„“”»«\"]+")).map { it.trim() }.any { it.isNotEmpty() && it.split(' ').size <= 8 && !TOLD.containsMatchIn(it) && EASE.containsMatchIn(it) } }
    // A plain no in the middle of a game: not a stop, but it holds at once. "No, don't stop" is none.
    private val NAY = Regex("^(?:oh |äh |hm,? |ach )?(?:nein|nee|nö|no|nope|lieber nicht|nicht da(?:s|hin)?|den nicht|not (?:that|there)|i['’]?d rather not|rather not)(?!\\p{L})|(?<!\\p{L})(?:das (?:mache?|mach['’]|tue?|zeige?) ich nicht|auf keinen fall|kommt nicht in ?frage|i won['’]?t(?: do (?:that|it))?$STOP|i['’]?m not doing (?:that|it)|no way$STOP|(?:ich )?schüttle (?:\\p{L}+ )?den kopf|(?:i )?shake my head)", RegexOption.IGNORE_CASE)
    private val YEA = Regex("(?:nicht|n['’]t|never) (?:\\p{L}+ ){0,2}(?:auf(?:hören)?|stop)(?!\\p{L})|(?<!\\p{L})(?:nicht aufhören|mach weiter|weiter so|noch (?:mal|einmal|nicht)|bleib|mehr davon|stay|keep going|go on|again|more|not yet|wie schön|how lovely)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val MUM = Regex("(?<!\\p{L})(?:(?:das )?(?:sage?|verrate?|erzähle?) ich (?:dir )?(?:lieber |jetzt |heute )*nicht|lieber nicht|(?:darauf|darüber|dazu) (?:\\p{L}+ ){1,3}(?:lieber |jetzt |heute )*(?:nicht|nichts)|kein kommentar|i['’]?d rather not|i['’]?m not telling|i won['’]?t (?:say|tell|answer)|no comment)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private fun words(text: String) = aloud(text).trim(' ', '.', '„', '“', '”', '"', '»', '«').ifEmpty { text.replace("*", "").trim() }
    fun no(text: String) = !lit(text) && '?' !in text && words(text).let { NAY.containsMatchIn(it) && !YEA.containsMatchIn(it) }
    /** They were asked something and would rather keep it to themselves. */
    fun keeps(text: String) = !lit(text) && '?' !in text && words(text).let { it.length < 90 && MUM.containsMatchIn(it) }
    private val WELL = listOf("Dann nicht. Worauf hast du stattdessen Lust?" to "Then we won't. What would you like instead?", "In Ordnung. Du sagst, wie es weitergeht." to "All right. You say how we go on.", "Gut, dass du es sagst. Komm, was anderes." to "Good that you say so. Come on, something else.")
    /** While they throw dice, dance or guess: a typed no takes that one thing off the table; the evening goes on. */
    fun noNote(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { val l = turns.lastOrNull()?.takeIf { it.role == "user" } ?: return ""; if (!Spot.may(p, c) || !no(l.text) || turns.dropLast(1).lastOrNull()?.text?.trimEnd(' ', '*', '“', '"', '”')?.endsWith("?") == true) return ""; val w = p.filters.safeword
        if (listOf(Tumble.state(turns, w)?.fresh, Waltz.state(turns, w)?.fresh, Blind.state(turns, c, w)?.fresh, Trace.state(turns, c, w)?.fresh).none { it == false }) return ""; val n = c.name.callName(); val (de, en) = WELL[Math.floorMod(turns.size / 2 + c.id.hashCode(), WELL.size)]
        return " | EIN NEIN: Der Spieler will das gerade nicht, und das gilt sofort: $n lässt es sein und holt es auch nicht auf anderem Weg nach. Die Antwort BEGINNT damit, dass $n beide Hände wegnimmt, sich ein kleines Stück zurücklehnt und ohne jede Kränkung sagt: „${tr(de, en)}“ Dann lächelt $n, macht es sich neben dem Spieler gemütlich und erzählt in einem Satz etwas Albernes vom heutigen Tag, sodass es warm bleibt zwischen euch. Angefasst wird der Spieler erst wieder, wenn er selbst damit anfängt. Die Antwort ist kurz. " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. " else "") }
    private fun lit(text: String) = text.startsWith("(") || text.trimEnd().let { it.endsWith(RED) || it.endsWith(YELLOW) }
    /** What the player meant, with the light behind it; null when it is an ordinary message. */
    fun heard(text: String, turns: List<ChatMessage>, hook: String = "", close: Boolean = false): String? = if (lit(text) || named(text) != null) null else if (called(text, turns, hook, close) || close && enough(text)) marked(text) else if (close && ease(text)) slowed(text) else null
}
