package app.velthar.ai

/**
 * Gestures are told without a subject: *lässt die Hand liegen*. Small models begin like that and then slip into the first
 * person: *Lässt deine Hand in meiner liegen, bevor ich sie wegziehe*. Within one gesture it is one and the same person.
 * Only German, only where it is certain; whatever isn't clear stays as it was written.
 */
object OnePerson {
    private val QUOTED = Regex("„[^“”\"]*[“”\"]|»[^«]*«|“[^”]*”|\"[^\"]*\"")
    private val I = Regex("(?<!\\p{L})(?:ich|I)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** A page of an adventure is told to "you". Where nobody says "I" outside of the quotes, "my sleeve" is a slip and means the player's. */
    fun page(t: String): String { val q = QUOTED.findAll(t).map { it.range }.toList(); fun told(i: Int) = q.none { i in it }
        if (I.findAll(t).any { told(it.range.first) }) return t
        return Regex("(?<!\\p{L})(?:(m)(ein(?:e[rnms]?)?)|(m)(ich|ir)|(my|me|mine))(?!\\p{L})", RegexOption.IGNORE_CASE).replace(t) { m -> val w = m.value; if (!told(m.range.first)) w else { val g = m.groupValues[5].lowercase(); val r = if (g.isNotEmpty()) mapOf("my" to "your", "me" to "you", "mine" to "yours").getValue(g) else "d" + w.drop(1); if (w[0].isUpperCase()) r.replaceFirstChar { it.uppercase() } else r } } }
    private val GESTURE = Regex("\\*([^*\\n]+)\\*")
    /** It begins with what they do: "lehnt", "lässt", "zieht". */
    private val DOES = Regex("^\\s*(?!(?:nicht|erst|fast|seit|mit|dort|jetzt|sonst|selbst|längst|zuerst|zuletzt|sacht|sanft|dicht|leicht|fest|laut|halt|gut|tut mir|seht|kommt)(?!\\p{L}))\\p{L}+t(?!\\p{L})(?! (?:ihr|ich)(?!\\p{L}))(?<!(?:zieht|küsst|sieht|hält|packt|nimmt|fragt|schaut|gibt|zeigt|reicht)(?= (?:mich|mir)(?!\\p{L})))", RegexOption.IGNORE_CASE)
    private val MINE = Regex("(?<!\\p{L})mein(e[rnms]?)?(?!\\p{L})"); private val ME = Regex("(?<!\\p{L})(?:mich|mir|ich)(?!\\p{L})")
    private val AT_ME = Regex("(?<!\\p{L})(an|in|auf|bei|zu|von|vor|hinter|neben|unter|über|mit|zwischen|gegen|um|für|durch|ohne) (mir|mich)(?!\\p{L})")
    private val SELF = Regex("(?<!\\p{L})(?:mich|mir)(?!\\p{L})")
    /** From here on somebody or something else is at it: "während dein Arm mich umschließt". */
    private val OTHER = Regex(", (?:bevor|während|bis|dass|sodass|weil|wenn|damit|ob|als|obwohl|was|wie|wo|wobei|der|die|das) ")
    private val CLAUSE = Regex("(?<!\\p{L})(bevor|während|bis|dass|weil|wenn|damit|ob|als|obwohl|was|wie|wo) ich( [^,.;:!?–—]*?)? (\\p{Ll}+)(?=\\s*(?:[,.;:!?–—]|$))")
    private val STRONG = mapOf("lasse" to "lässt", "halte" to "hält", "sehe" to "sieht", "trage" to "trägt", "gebe" to "gibt", "nehme" to "nimmt", "spreche" to "spricht", "breche" to "bricht", "trete" to "tritt", "lese" to "liest", "schlafe" to "schläft", "falle" to "fällt", "fange" to "fängt", "vergesse" to "vergisst",
        "werfe" to "wirft", "habe" to "hat", "werde" to "wird", "laufe" to "läuft", "fahre" to "fährt", "stoße" to "stößt", "helfe" to "hilft", "treffe" to "trifft", "schlage" to "schlägt", "verrate" to "verrät", "esse" to "isst", "bin" to "ist")
    private val SAME = setOf("kann", "will", "muss", "darf", "soll", "mag", "weiß", "war", "hatte", "wollte", "konnte", "musste", "durfte", "sollte", "wäre", "hätte", "könnte", "würde", "möchte")
    /** "wegziehe" to "wegzieht"; null when it isn't certain. */
    internal fun verb(v: String): String? { if (v in SAME) return v
        STRONG.entries.firstOrNull { v == it.key || v.endsWith(it.key) && it.key.length > 3 }?.let { return v.dropLast(it.key.length) + it.value }
        if (v.endsWith("iere") && v.length > 5 || v in setOf("zögere", "flüstere", "zittere", "kichere", "lächele", "murmele", "erinnere", "klammere")) return v.dropLast(1) + "t"
        // "lächle", "streichle": the e moves.
        if (Regex("(?:[^aeiouäöühlry]|ch)le$").containsMatchIn(v)) return v.dropLast(2) + "elt"
        if (!v.endsWith("e") || v.length < 4 || v.endsWith("te") && v !in setOf("hefte", "achte", "warte", "richte", "aufrichte", "abwarte") || v.endsWith("ele") || v.endsWith("ere")) return null
        val s = v.dropLast(1); return if (s.endsWith("t") || s.endsWith("d") || s.endsWith("chn") || s.endsWith("tm") || s.endsWith("ffn")) s + "et" else s + "t" }

    private val SENTENCE = Regex("(?<=[.!?…])(?=\\s+\\p{Lu})"); private val MINE_BIG = Regex("(?<!\\p{L})Mein(e[rnms]?)?(?!\\p{L})"); private val THEY = Regex("(?<!\\p{L})(?:du|er|sie|es|man)(?!\\p{L})")
    private val BEGINS = Regex("^(\\s*)Ich (\\p{Ll}+)(?!\\p{L})"); private val AFTER = Regex("(?<!\\p{L})(\\p{Ll}+) ich(?!\\p{L})"); private val AND_I = Regex("((?:, (?:und |dann |aber )?|(?<!\\p{L})und ))ich (\\p{Ll}+)(?!\\p{L})")
    private val MORE = Regex("((?:, | und |, und |, dann ))(\\p{Ll}{2,}e)(?= (?:mich|mir|dich|dir|dein\\p{L}*|mein\\p{L}*|die|den|das|dem|der|ein\\p{L}*|leise|kurz|langsam|sanft|an|mit|auf|über)(?!\\p{L})|(?<=lache|warte|lächle|schweige|grinse|seufze|nicke|atme|zögere)(?: und(?!\\p{L})|\\s*(?:[.,;!?…]|$)))")

    fun gesture(g: String, her: Boolean): String { if (!DOES.containsMatchIn(g) || !MINE.containsMatchIn(g) && !MINE_BIG.containsMatchIn(g) && !ME.containsMatchIn(g) && !Regex("(?<!\\p{L})Ich(?!\\p{L})").containsMatchIn(g) || g.any { it in "„“»«\"" }) return g; return turned(g, her) ?: g }
    /** The whole gesture told of "her" or "him"; null when one word of it isn't certain. */
    private fun turned(g: String, her: Boolean): String? = g.split(SENTENCE).map { sentence(it, her) ?: return null }.joinToString("")
    /** What the player does, told of "him": "Ich küsse dich" is "Er küsst dich", with "dich" still the one it was done to. Null when it isn't certain. */
    fun ofPlayer(g: String): String? = turned(g.trim(), false)
    private fun sentence(g: String, her: Boolean): String? { val she = if (her) "sie" else "er"; var sure = true
        fun own(m: MatchResult) = (if (her) "ihr" else "sein") + m.groupValues[1]
        fun at(m: MatchResult) = m.groupValues[1] + " " + if (m.groupValues[2] == "mir") (if (her) "ihr" else "ihm") else if (her) "sie" else "ihn"
        val self = BEGINS.containsMatchIn(g); var s = g
        // "Ich ziehe dich an mich": up to the first clause of its own it is themselves, whoever else is in it.
        if (self) { val cut = OTHER.find(s)?.range?.first ?: s.length; val head = s.take(cut); if (!THEY.containsMatchIn(head)) s = head.replace(SELF, "sich") + s.drop(cut) }
        var t = s.replace(CLAUSE) { m -> val v = verb(m.groupValues[3]); val between = m.groupValues[2]; if (v == null || " und " in between || " oder " in between) { sure = false; m.value } else "${m.groupValues[1]} $she${between.replace(SELF, "sich")} $v" }
        t = t.replace(MINE, ::own).replace(MINE_BIG) { m -> own(m).replaceFirstChar { it.uppercase() } }
        // Outside of such a clause "mich" is themselves only as long as nobody else has come into the sentence.
        if (THEY.containsMatchIn(t)) t = t.replace(AT_ME, ::at) else t = t.replace(Regex("(?<!\\p{L})ohne (mich|mir) zu(?!\\p{L})"), "ohne sich zu").replace(SELF) { m -> if (!OTHER.containsMatchIn(t.take(m.range.first))) "sich" else if (m.value == "mir") (if (her) "ihr" else "ihm") else if (her) "sie" else "ihn" }
        if (self) { t = t.replace(MORE) { m -> val v = verb(m.groupValues[2]); if (v == null) { if (m.groupValues[2].let { w -> w.length > 4 && w !in setOf("beide", "keine", "seine", "deine", "meine", "ohne", "diese", "jede", "ihre") }) sure = false; m.value } else m.groupValues[1] + v } }
        t = t.replace(BEGINS) { m -> val v = verb(m.groupValues[2]); if (v == null) { sure = false; m.value } else "${m.groupValues[1]}${she.replaceFirstChar { it.uppercase() }} $v" }
            .replace(AND_I) { m -> verb(m.groupValues[2])?.let { "${m.groupValues[1]}$she $it" } ?: m.value }.replace(AFTER) { m -> verb(m.groupValues[1])?.let { "$it $she" } ?: m.value }
        return if (!sure || ME.containsMatchIn(t) || Regex("(?<!\\p{L})Ich(?!\\p{L})").containsMatchIn(t)) null else t }
    /** An answer that begins with "lacht leise" goes on like that: "*Ich lehne mich vor*" becomes "*lehnt sich vor*". */
    private fun alike(text: String, her: Boolean): String { val all = GESTURE.findAll(text).map { it.groupValues[1] }.toList(); if (all.size < 2 || !DOES.containsMatchIn(all[0]) || all.drop(1).none { BEGINS.containsMatchIn(it) }) return text
        val she = if (her) "Sie " else "Er "; return text.replace(GESTURE) { m -> val g = m.groupValues[1]; if (!BEGINS.containsMatchIn(g) || g.any { it in "„“»«\"" }) m.value else turned(g, her)?.let { "*" + it.trimStart().removePrefix(she) + "*" } ?: m.value } }

    /** [gender] of the one who speaks, as [Prompts.genderOf] says it; null changes nothing. */
    fun told(text: String, gender: String?): String { if (gender == null) return text; val her = gender.startsWith("w"); return alike(text.replace(GESTURE) { "*" + english(gesture(it.groupValues[1], her), her) + "*" }, her) }
    private val DOES_EN = Regex("^\\s*(?!(?:this|his|its|hers|yours|as|is|was|perhaps|always|sometimes|less)(?!\\p{L}))\\p{L}+s (?!of )", RegexOption.IGNORE_CASE); private val MY = Regex("(?<!\\p{L})my(?!\\p{L})")
    /** "tightens my grip on your wrist": the grip is theirs. With an "I" or a "me" in it, it isn't certain any more. */
    private fun english(g: String, her: Boolean) = if (!DOES_EN.containsMatchIn(g) || !MY.containsMatchIn(g) || Regex("(?<!\\p{L})(?:I|me|myself|mine)(?!\\p{L})").containsMatchIn(g) || g.any { it in "„“”»«\"" }) g else g.replace(MY, if (her) "her" else "his")
}
