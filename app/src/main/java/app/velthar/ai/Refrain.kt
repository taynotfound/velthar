package app.velthar.ai

/**
 * "… and from the shelf the raven caws": once a model has found a pretty last line, every answer ends on it (measured 2026-12-30: the same
 * raven closed six answers out of eight). What closed one of the last two answers doesn't close this one; the words before it are the better end.
 */
object Refrain {
    private val WORD = Regex("\\p{L}+")
    /** Hands, looks and breath belong to everybody, always; they are no refrain. */
    private val BODY = Regex("(?:Hand|Hände|Finger|Daumen|Mund|Lippe|Auge|Blick|Atem|Herz|Stirn|Wange|Nacken|Hals|Schulter|Kopf|Haar|Stimme|Lächeln|Lachen|Kuss|Stück|Moment|Sekunde|Rücken|Arm|Brust|Nase|Gesicht|Körper|Haut|Seite|Kinn|Knie|Hüfte|Ohren|Braue|Schläfe|Worte?$|Nacht|Abend)\\p{L}*")
    /** Something is worn, taken or given here: that has to stay, others go by it. */
    private val COUNTS = Regex("(?<!\\p{L})(?:zieh\\p{L}*|streif\\p{L}*|leg\\p{L}*|gib\\p{L}*|reich\\p{L}*|nimm\\p{L}*|steck\\p{L}*|lösch\\p{L}*|zünd\\p{L}*|geh\\p{L}*|verl[aä]ss\\p{L}*|takes?|gives?|hands?|puts?|pulls?|lights?|leaves?)(?!\\p{L})", RegexOption.IGNORE_CASE)

    /** In a tale the last line is plain prose; whoever speaks in it has something to say. */
    private fun lastPage(t: String): String? = t.trim().split(Regex("\\n+")).lastOrNull()?.trim()?.takeIf { it.length in 3..220 && it.none { c -> c in "„“”»«\"?" } }
    private fun last(t: String): String? = t.trim().split(Regex("\\n+")).lastOrNull()?.trim()?.takeIf { it.length > 2 && it.first() == '*' && it.last() == '*' && it.count { c -> c == '*' } == 2 }
    /** Capitalised words, and whether they stand where every word would be capitalised. */
    private fun nouns(t: String): List<Pair<String, Boolean>> = WORD.findAll(t).filter { it.value.length > 3 && it.value[0].isUpperCase() && !BODY.matches(it.value) }.map { m -> m.value to (t.substring(0, m.range.first).trimEnd(' ', '*', '„', '»', '\n').lastOrNull().let { it == null || it in ".!?…:" }) }.toList()

    /** [before]: the answers so far, the newest last. [said]: the player's message; what they speak of may close an answer. [names]: whoever is in it anyway. */
    fun spared(text: String, before: List<String>, said: String, names: List<String>): String = cut(kissedLike(text, before), before, said, names, ::last)
    /** The same in an adventure, where the rune under the sleeve glows on every page. What one of the [options] takes up stays. */
    fun page(text: String, before: List<String>, said: String, names: List<String>, options: List<String>): String = cut(unwaited(untold(directed(without(kissedLike(text, before), KIN)))), before, (options + said).joinToString(" "), names, ::lastPage)
    /** "She waits and leaves the next step to you": true of every page, since three choices stand right below it (measured 2026-12-30: eleven pages out of sixteen). */
    private val WAITS = Regex("^(?:Dann |Und |Aber )?(?:\\p{Lu}\\p{Ll}+ |er |sie )?(?:[Ww]artet|[Ww]aits)(?!\\p{L})|(?<!\\p{L})(?:lässt dir (?:die Wahl|den nächsten Schritt|Zeit)|leaves? (?:the choice|the next (?:step|move)) to you|^[Tt]he next (?:step|move) is yours|^[Dd]er nächste (?:Schritt|Zug) (?:gehört dir|liegt bei dir|ist deiner))(?!\\p{L})")
    private val AND_WAITS = Regex(",? (?:und|aber|and|but)(?: dann| then)?(?: er| sie| he| she)? (?:wartet|waits)(?!\\p{L})[^„“”»«\"\\n]*$")
    private fun unwaited(text: String): String { val t = text.trimEnd(); val from = Regex("[.!?…“»\"][ \\n]+(?=\\p{Lu})").findAll(t).lastOrNull()?.range?.let { it.last + 1 } ?: return text; val end = t.substring(from)
        if (end.length > 200 || end.last() !in ".…" || end.any { it in "„“”»«\"?" }) return text
        val cut = if (WAITS.containsMatchIn(end)) t.substring(0, from).trimEnd() else AND_WAITS.find(end)?.takeIf { it.range.first >= 12 }?.let { t.substring(0, from + it.range.first).trimEnd(',', ' ') + "." } ?: return text
        return if (cut.length < 80) text else cut }
    /** Stage directions read out loud: what stands in the note comes back word for word ("on a sudden one can feel: Brandt has a scar"). */
    private val FELT = Regex("Dabei ist (?:auf einmal|plötzlich) zu spüren: (?:\\p{Lu}\\p{Ll}+|er|sie|Er|Sie) hat ")
    private val FIRST_SAID = Regex(",? (?:und|aber|denn|doch) (?:sein|ihr|der) erster? (?:gesprochener? )?Satz [^„“”»«\"\\n.!?]{3,120}(?=[.!?](?:\\s|$))")
    private val FIRST_EN = Regex(",? (?:and|but) (?:his|her|the) first (?:spoken )?(?:sentence|words?) [^„“”»«\"\\n.!?]{3,120}(?=[.!?](?:\\s|$))")
    private val FIRST_DONE = Regex(",? und das ist das Erste, was (?:er|sie) tut(?=:)")
    /** "You kiss like somebody who …": once it is a compliment, the second time a habit of the model. */
    private val KISS_LIKE = Regex("(?<!\\p{L})(?:(?:Du|du) küss?s?t(?:est)?|(?:You|you) kiss(?:ed)?)(?: mich| me)?,? (?:wie|als|like|as if|as though) [^.!?…„“”»«\"*\n]*[.!?…]+")
    private fun kissedLike(text: String, before: List<String>): String = asked(if (before.none(KISS_LIKE::containsMatchIn)) text else without(text, KISS_LIKE))
    /** "Like a sister after the battle": about a kiss nobody says that. */
    private val KIN = Regex("(?<!\\p{L})(?:Wie (?:bei )?(?:ein\\p{L}*|meine\\p{L}?|der|dem) (?:Schwester|Bruder|Mutter|Vater|Oma|Opa|Tante|Onkel|Cousine)|Like (?:a|my|your) (?:sister|brother|mother|father|aunt|uncle|cousin))(?!\\p{L})[^.!?…„“”»«\"*\\n]*[.!?…]+")
    /** "I'm not waiting for permission anymore": whoever leads is still asked and still asks; as a boast it has no place here (measured 2026-12-30). */
    private val NO_ASKING = Regex("(?<!\\p{L})(?:(?:So |Then |Dann |Also )?(?:I['’]?m|I am|Ich) (?:not (?:waiting for permission|asking (?:for permission|anymore|any more|again))|done (?:asking|waiting for permission)|going to stop asking|(?:frage?|warte?) (?:dich )?(?:jetzt |ab jetzt |heute )?(?:nicht (?:mehr )?um Erlaubnis|nicht (?:mehr )?auf (?:deine )?Erlaubnis|nicht mehr(?= *[.!…])))|(?:You|Du) (?:stopped asking|don['’]t get a say|hast (?:hier |jetzt )?nichts (?:mehr )?zu sagen(?= *[.!…]))|(?:Und |Also )?[Ff]rag (?:mich )?(?:jetzt )?nicht(?: mehr| erst)?, ob|(?:Und |Also )?(?:Ich|ich) hab(?:e|['’])? dich nicht gefragt, ob|(?:And )?I (?:didn['’]t|did not) ask (?:you )?(?:if|whether) you|(?:Erst )?[Nn]icht fragen, (?:dann )?(?:einfach|nur) (?:tun|machen)|(?:And |So )?[Dd]on['’]t ask (?:me )?(?:if|whether) (?:it|you|this))(?!\\p{L})[^.!?…„“”»«\"*\\n]*[.!?…]+")
    /** "Also, was jetzt?", "Sag mir, was du als Nächstes machst": once it is an invitation, every other answer it leaves all the work to the player
     *  (six of fourteen answers, measured 2026-12-30). Never touches "Willst du das?" or "Ist das gut so?": whoever asks for a yes shall ask. */
    private val BALL = Regex("(?<!\\p{L})(?:" + listOf(
        "(?:(?:Also|Und|So|Na|Gut|Na gut|Also gut),? )*[Ww]as (?:jetzt|nun|machst du (?:jetzt|nun|als [Nn]ächstes|damit)|kommt (?:jetzt|als [Nn]ächstes))\\?",
        "(?:(?:Also|Und|So|Na gut|Also gut|Komm),? )*(?:(?:[Jj]etzt|[Nn]un) bist du|[Dd]u bist(?: jetzt| nun)?) (?:dran|am Zug|an der Reihe)[.!…]+",
        "(?:(?:Also|Und|So|Na gut|Also gut|Komm),? )*[Ss]ag (?:du )?(?:es )?mir(?: lieber| doch| jetzt)?,? was du (?:als [Nn]ächstes|jetzt|nun|damit) [^.!?…„“”»«\"*\\n]*[.!?…]+",
        "(?:[^.!?…„“”»«\"*\\n]*, )?(?:aber |und )?(?:[Dd]en|[Dd]er) (?:nächsten?|zweiten?) (?:Schritt )?(?:überlasse ich dir|gehört dir|liegt bei dir|machst du)[.!…]+",
        "(?:(?:So|And|Well|Now|Then|All right),? )*[Ww]hat (?:now|next|(?:are you going to|will you|do you) do (?:now|next|about it|with (?:it|that)))\\?",
        "(?:(?:So|And|Well|Now|Then|All right),? )*(?:[Ii]t['’]s )?[Yy]our (?:turn|move)(?: now)?[.!…]+",
        "(?:(?:So|And|Well|Now|Then|All right),? )*[Tt]ell me what (?:you(?:['’]ll| will|['’]re going to| are going to| want to)? do next|(?:happens|comes) next)[^.!?…„“”»«\"*\\n]*[.!?…]+").joinToString("|") + ")")
    /** For a scene that is already close; [before]: the answers so far. */
    fun ball(text: String, before: List<String>): String { if (before.takeLast(3).none(BALL::containsMatchIn)) return text; var t = text; repeat(3) { val n = without(t, BALL).trimEnd(); if (n == t.trimEnd()) return t; t = n }; return t }
    /** "…, und dass du nicht fragst, ob es in Ordnung ist": only this wish goes, the rest of the sentence stays. */
    private val NOT_TO_ASK = Regex(",? (?:und|and) (?:dass du|that you) (?:nicht (?:mehr |erst )?fragst|(?:don['’]t|stop) ask(?:ing)?),? (?:ob|if|whether) [^,.!?…„“”»«\"*\\n]*(?=[.!?…,])")
    /** "Ich ziehe die Hand nicht weg.": what somebody does not do is no gesture, and everybody says it (measured 2026-12-30). */
    private val NOT_AWAY = Regex("(?<!\\p{L})(?:Ich ziehe|\\p{Lu}\\p{Ll}+ zieht) (?:die|meine|seine|ihre|den|meinen|seinen|ihren) (?:Hand|Hände|Finger|Kopf|Arm) nicht (?:weg|zurück|fort)[.!…]+|(?<!\\p{L})(?:I don['’]t|\\p{Lu}\\p{Ll}+ (?:doesn['’]t|does not)) (?:pull|take|draw) (?:my|his|her|their) (?:hand|hands|fingers|arm|head) (?:away|back)[.!…]+")
    fun done(text: String): String = without(text, NOT_AWAY)
    private fun asked(text: String): String { var t = text; t = t.replace(NOT_TO_ASK, ""); repeat(4) { val n = without(t, NO_ASKING); if (n == t) return t; t = n }; return t }
    /** The first sentence [what] finds is left out, unless a quotation or the answer would be empty without it. */
    /** Nobody here goes over the other one's head, not even as a tease: "and you won't be asked whether you like it" (measured 2026-12-30). The sentence goes, the scene stays. */
    private val OVERRULED = Regex("(?!\\s)[^.!?…*„“”»«\"\\n]*(?<!\\p{L})(?:(?:du wirst|wirst du) (?:dabei |da |dann |auch )?nicht gefragt|ob (?:du|dir) [^.!?…,]{0,14}(?:willst|passt|recht ist) oder nicht|ob (?:du [^.!?…,]{0,10}willst|es dir (?:passt|recht ist)),? (?:ist|spielt) [^.!?…]{0,12}(?:egal|gleich|keine Rolle)|(?:du hast|hast du) (?:hier |da |dabei )?(?:nichts zu sagen|kein(?:e)? (?:Mitspracherecht|Wahl))|ein Nein (?:gilt|zählt) (?:hier )?nicht|whether you (?:like|want) (?:it|to) or not|you (?:don['’]t|won['’]t) (?:get|have) (?:a|any) (?:say|choice)|you won['’]t be asked)(?!\\p{L})[^.!?…*„“”»«\"\\n]*[.!?…]+", RegexOption.IGNORE_CASE)
    fun askedFirst(text: String): String = without(without(text, OVERRULED), OVERRULED)
    private fun without(text: String, what: Regex): String { for (m in what.findAll(text)) {
        val a = text.substring(0, m.range.first); val b = text.substring(m.range.last + 1); val opens = a.trimEnd().lastOrNull()
        if (opens != null && opens !in ".!?…*„“”»«\"" || b.isBlank() && a.isBlank() || opens != null && opens in "„“”»«\"" && b.isNotEmpty() && b.first() in "“”»«\"" || a.length + b.length < 40) continue
        return if (b.isNotEmpty() && b.first() in "“”»«\"") a.trimEnd() + b else if (b.isBlank()) a.trimEnd() else a + b.trimStart(' ') }
        return text }
    private fun directed(text: String) = text.replace(FELT, "Und dann, unter deinen Fingern: ").replace(FIRST_SAID, "").replace(FIRST_EN, "").replace(FIRST_DONE, "")
    /** "I don't let myself be rushed." in front of a page told from outside: what a companion was meant to think, not to tell. */
    private fun untold(text: String): String { val m = Regex("^\\s*(?:Ich|I) [^.!?…„“”»«\"\\n]{3,120}[.!…]\\s+(?=\\p{Lu})").find(text) ?: return text; val rest = text.substring(m.range.last + 1); return if (rest.length < 80 || Regex("^(?:Ich|I|Mein\\p{L}*|My) ").containsMatchIn(rest)) text else rest }
    private fun cut(text: String, before: List<String>, said: String, names: List<String>, last: (String) -> String?): String { val end = last(text) ?: return text; val rest = text.trim().removeSuffix(end).trimEnd(); if (rest.length < 80 || COUNTS.containsMatchIn(end)) return text
        val ends = before.takeLast(2).mapNotNull(last); if (ends.isEmpty()) return text
        val sure = (ends + end + before.takeLast(4)).flatMap(::nouns).filter { !it.second }.map { it.first }.toSet(); val own = names.flatMap { n -> WORD.findAll(n).map { it.value } }.toSet()
        fun of(t: String) = nouns(t).map { it.first }.filter { it in sure && it !in own }.toSet()
        val again = of(end) intersect ends.flatMap(::of).toSet(); return if (again.none { !said.contains(it, true) }) text else rest }

    private val ASIDE = Regex("^(\\s*\\*[^*.!?…]{5,}?)(?:,(?! (?:dass|ob|wie|wo|was|wer|als|um|bis|damit|weil|that|if|how|what|as|until|because)(?!\\p{L}))| und)( [^*,.!?…]+)(\\*)")
    /** At a table everybody has one short gesture, and the golden tooth flashes in all of them. [mine]: what the same one said before, the newest last. */
    fun gesture(text: String, mine: List<String>, said: String): String { val m = ASIDE.find(text) ?: return text; val (keep, aside, end) = m.destructured; if (COUNTS.containsMatchIn(aside)) return text
        val then = mine.takeLast(2).mapNotNull { Regex("^\\s*\\*[^*]+\\*").find(it)?.value }.joinToString(" "); fun stem(n: String) = n.take(maxOf(4, n.length - 2))
        val again = nouns(aside).filter { !it.second }.any { (n, _) -> !said.contains(n, true) && Regex("(?<!\\p{L})" + stem(n)).containsMatchIn(then) }; return if (again) keep + end + text.substring(m.range.last + 1) else text }
}
