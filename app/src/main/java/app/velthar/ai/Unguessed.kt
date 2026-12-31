package app.velthar.ai

/**
 * A companion's thoughts about a player who never said whether they are a he or a she: small models guess "er" all the
 * same. The name stands in for it, wherever it is clear that nobody else can be meant.
 */
object Unguessed {
    /** A masculine word that "er" may stand for: "der Rabe", "ein weicher Punkt", "den Brief"; not "in der Festung" or "mein Geheimnis". */
    private val OTHER_DE = Regex("(?<!\\p{L})(?:(?<!(?<!\\p{L})(?:in|mit|von|zu|bei|aus|an|auf|nach|vor|hinter|unter|über|neben|seit) )(?:[Dd]er|[Dd]ieser|[Jj]eder)|[Dd]en|[Dd]iesen|[Ee]inen|[Kk]einen|[MmDdSs]einen|[Ii]hren|(?:[Ee]in|[Kk]ein|[MmDdSs]ein|[Ii]hr)(?= \\p{Ll}+er ))\\s+(?:\\p{Ll}+\\s+)?\\p{Lu}\\p{L}+")
    private val OTHER_EN = Regex("(?<!\\p{L})(the|this|that|my|an?) (?:\\p{Ll}+ )?(man|boy|guard|king|lord|smith|father|brother|son|cat|dog|raven|horse)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val HE_DE = Regex("(?<!\\p{L})([Ee]r|[Ii]hn|[Ii]hm)(?!\\p{L})"); private val HE_EN = Regex("(?<!\\p{L})(he|him|He|Him)(?!\\p{L})")

    /** "Der Mann – Tay – lügt": the guess stands right beside the name it is about. */
    private fun beside(name: String) = Regex("(?<!\\p{L})(?:[Dd](?:er|en|em)|[Dd]iese[rmn]|[Tt]h(?:e|is)) (?:\\p{Ll}+ )?(?:Mann|Kerl|Junge|Jungen|Bursche|Burschen|Typ|Herr|Herrn|man|guy|boy|fellow|lad)(\\s*[–—,-]) ?" + Regex.escape(name) + "(?:\\s*[–—,-](?!\\p{L})|(?=[.!?…]))")

    /** "Mal sehen, ob der Kerl was dabeihat": nobody else has come up, so it is the player. "Der Kerl am Tor" is somebody else. */
    private val FELLOW = Regex("(?<![\\p{L}])(?<!, )(?:[Dd]er|[Dd]ieser|[Dd]en|[Dd]iesen|[Dd]em|[Dd]iesem) (?:Kerl|Typ|Bursche|Burschen)(?!\\p{L})(?!,? (?:am|an|auf|aus|bei|beim|da|der|den|dem|die|dort|hinter|im|in|mit|neben|unter|vom|von|vor|mein\\p{L}*|sein\\p{L}*)(?!\\p{L}))")
    private val HIS = Regex("(?<!(?<!\\p{L})[Ee]in\\p{L}{0,2} )(?<!\\p{L})(?:sein(?:e[rnms]?)?(?= (?:\\p{Ll}+ )?\\p{Lu})|his(?= \\p{Ll}))")
    /** A line kept about the player: "Tay fährt zu seiner Schwester" becomes "Tay fährt zu Tays Schwester". Only where the name itself leads and nobody else has come up. */
    fun fact(x: String, name: String?, gender: String): String { if (name.isNullOrBlank() || gender == "m" || gender == "w" || !Regex("^" + Regex.escape(name) + " ").containsMatchIn(x)) return x
        val m = HIS.find(x) ?: return x; val his = if (m.value == "his") "$name's" else if (name.last().lowercaseChar() in "sxzß") "$name’" else name + "s"
        // "Tay mag Lena und ihren Hund, sein Fell": by then it is somebody else's.
        return if (',' in x.take(m.range.first)) x else x.replaceRange(m.range, his) }

    private const val WHO = "(?:mein (?:Lieber|Bester|Guter|Herr|Junge|Hübscher|Schöner|Süßer|Freund)|junger (?:Mann|Herr)|guter Mann|alter Junge|Bursche|Kerl|Kumpel|Meister|meine Dame|junge (?:Frau|Dame)|gnädige Frau|Fräulein|(?:my )?good (?:man|sir)|my (?:boy|lad|lady)|young (?:man|lady)|lad|laddie|lass|sir|madam)"
    private val CALLED = Regex(", $WHO(?=\\s*[.!?,…»“”\"*—–])", RegexOption.IGNORE_CASE)
    private val FIRST = Regex("(^|[»„“”\".!?…*]\\s*)$WHO, (\\p{L})", RegexOption.IGNORE_CASE)
    private val LIKE_YOU = Regex("(?<!\\p{L})([Ee])in(en|em)? (?:\\p{Ll}+ )?(?:Mann|Kerl|Bursche|Frau) wie (?=(?:du|dich|dir|Sie|Ihnen)(?!\\p{L}))"); private val LIKE_YOU_EN = Regex("(?<!\\p{L})([Aa]) (?:man|guy|woman|lady) like you(?!\\p{L})")
    private val YOU_ARE = Regex("((?<!\\p{L})(?:[Dd]u|[Ss]ie) [^.!?…„“”\"*]{0,50}?(?<!\\p{L}))(?:ein|der) (?:Mann|Kerl|Bursche), der(?!\\p{L})"); private val YOU_ARE_EN = Regex("((?<!\\p{L})[Yy]ou(?:'re)? [^.!?…„“”\"*]{0,50}?(?<!\\p{L}))(?:a|the) (?:man|guy) who(?!\\p{L})")
    private val ONLY = Regex("((?<!\\p{L})(?:[Dd]u|[Ss]ie) (?:bist|sind) (?:\\p{Ll}+ )?)der Einzige, der(?!\\p{L})")
    private val CROWD = Regex("(?<!\\p{L})(most|other|few|many) (?:men|guys|women)(?= (?:would|are|do|don|never|can|could|will|get|try|have)(?!\\p{L}))|(?<!\\p{L})(than|with|like) a (?:man|woman)['’]s(?!\\p{L})|(?<!\\p{L})(die meisten|andere|viele|wenige) (?:Männer|Frauen)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** "Most men would be tripping over themselves, but you …": set beside others, the player is taken for one of them. */
    fun crowd(t: String, gender: String): String = if (gender == "m" || gender == "w") t else t.replace(CROWD) { m -> val (a, b, c) = m.destructured; if (a.isNotEmpty()) "$a people" else if (b.isNotEmpty()) "$b somebody’s" else "$c Leute" }
    /** What is said to a player who never told: "mein Lieber" goes, "ein Mann wie du" is "jemand wie du". What the player called themselves ([own] words) stays. Only where just the two of them talk. */
    fun spoken(t: String, gender: String, own: List<String> = emptyList()): String { if (gender == "m" || gender == "w") return t
        fun mine(m: MatchResult) = m.value.trim(' ', ',', '„', '“', '"', '*', '.', '!', '?').substringBefore(',').let { w -> own.any { it.contains(w, true) } }
        return crowd(t, gender).replace(CALLED) { m -> if (mine(m)) m.value else "" }.replace(FIRST) { m -> if (mine(m)) m.value else m.groupValues[1] + m.groupValues[2].uppercase() }
            .replace(LIKE_YOU) { m -> (if (m.groupValues[1] == "E") "J" else "j") + "emand" + m.groupValues[2] + " wie " }.replace(LIKE_YOU_EN) { m -> (if (m.groupValues[1] == "A") "S" else "s") + "omeone like you" }
            .replace(YOU_ARE) { m -> m.groupValues[1] + "jemand, der" }.replace(ONLY) { m -> m.groupValues[1] + "der einzige Mensch, der" }.replace(YOU_ARE_EN) { m -> m.groupValues[1] + "someone who" } }

    /** [others]: everybody else who could be a "he" here (pets, companions, people of the town). */
    fun thoughts(t: String?, name: String?, gender: String, others: Collection<String> = emptyList()): String? {
        if (t == null || name.isNullOrBlank() || gender == "m" || gender == "w") return t
        val out = StringBuilder(); var nobody = true
        // Sentence by sentence: once somebody else has come up, "er" may well be them.
        for (line in beside(name).replace(t, Regex.escapeReplacement(name)).split(Regex("(?<=[.!?…])(?=\\s)"))) { val s = if (nobody && others.none { it.length > 2 && it in line }) FELLOW.replace(line) { m -> if (OTHER_DE.containsMatchIn(line.take(m.range.first))) m.value else name } else line; val somebody = OTHER_DE.find(s)?.range?.first ?: OTHER_EN.find(s)?.range?.first; val named = others.filter { it.length > 2 && !it.equals(name, true) }.mapNotNull { n -> Regex("(?<!\\p{L})" + Regex.escape(n) + "(?!\\p{L})").find(s)?.range?.first }.minOrNull()
            val until = if (!nobody) 0 else listOfNotNull(somebody, named).minOrNull() ?: s.length
            fun put(r: Regex, x: String) = r.replace(x) { m -> if (m.range.first < until) name else m.value }
            out.append(put(HE_EN, put(HE_DE, s))); if (somebody != null || named != null) nobody = false }
        return out.toString()
    }
}
