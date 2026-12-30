package app.velthar.ai

import app.velthar.data.callName

/**
 * Alone with somebody, a gesture sometimes slips into the novel: *Die Tinte verschmiert an seiner Wange*, and it is the player's own cheek
 * (measured 2026-12-30: four answers out of twelve with one companion). Where she is a she, his cheek can only be yours.
 * Only German, only while the two are close, only parts of a body, and only as long as nobody else has turned up in the gesture before.
 */
object OnlyYou {
    private val GESTURE = Regex("\\*([^*\\n]+)\\*")
    private const val BODY = "(?:Wangen?|Hals|Kinn|Lippen?|Unterlippe|Mund|Mundwinkel|Brust|Schultern?|Schulterblatt|Haar|Haare|Haaransatz|Nacken|Hand|Handgelenk|Handrücken|Handfläche|Finger|Fingern|Ohr|Ohrläppchen|Stirn|Schläfe|Rücken|Hüfte|Knie|Arm|Oberarm|Unterarm|Taille|Gesicht|Kiefer|Nase|Nasenspitze|Augen|Haut|Bauch|Kehle|Schlüsselbein|Puls|Herz|Herzschlag|Atem|Kragen|Hemd|Ärmel|Mantelkragen)"
    /** A thing that is a "he" in German has no cheek; a raven has a neck. */
    private val THING = Regex("$BODY|\\p{Lu}\\p{Ll}*(?:mantel|kragen|ärmel|umhang|stoff|becher|stuhl|tisch|finger|daumen)|Mantel|Stoff|Umhang|Becher|Stuhl|Tisch|Daumen|Kuss|Blick|Raum|Boden|Wein|Tee|Regen|Wind|Schein|Moment|Augenblick|Duft|Geruch|Gürtel|Knopf|Handschuh|Zeigefinger|Rand|Abstand")
    private val HE = Regex("(?<!\\p{L})(?:[Ee]r|[Dd]er|[Ee]in|[Jj]emand|[Kk]einer)(?!\\p{L})(?: (\\p{Lu}\\p{Ll}+))?"); private val HE_IS = Regex("[Ee]r|[Jj]emand")
    private val SOMEBODY = Regex("(?:^|[.!?…] |, | und )(\\p{Lu}\\p{Ll}+) \\p{Ll}+t(?!\\p{L})")
    private val OWN = setOf("Sie", "Ihr", "Ihre", "Es", "Das")
    private val HIS = Regex("(?<!\\p{L})([Ss])ein(e[mnrs]?)? (?=(?:\\p{Ll}+ )?$BODY(?!\\p{L}))"); private val HERS = Regex("(?<!\\p{L})(?:([Ii])hr)(e[mnrs]?)? (?=(?:\\p{Ll}+ )?$BODY(?!\\p{L}))")
    private val HIM = Regex("(?<!\\p{L})((?:zieht?|ziehe|küsst|küsse|drückt|drücke|schiebt|schiebe|hält|halte) )ihn(?= (?:am|an sich|an mich|zu sich|zu mir|näher|noch einmal|fester|enger|auf d)(?!\\p{Ll}{3}))"); private val TO_HIM = Regex("(?<!\\p{L})ihm(?= (?:über|durch|auf|an|in|um|von) d(?:ie|en|as|er) $BODY(?!\\p{L})| (?:durchs|ins) (?:Haar|Gesicht|Ohr))")
    private const val LOOKS = "(?:sieht|sehe|schaut|schaue|blickt|blicke|mustert|mustere|betrachtet|betrachte|beobachtet|beobachte|umarmt|umarme)"
    private const val AT = "(?: (?:nur|kurz|lange?|einen (?:Moment|Augenblick|Herzschlag)(?: lang)?|wieder|dabei|ernst|ruhig|direkt|von (?:oben bis unten|der Seite)))*(?: an(?!\\p{L})|(?=[.,;!?…]|$| und(?!\\p{L})))"
    private const val PART = "(?:die|eine|beide|ihre|seine|meine|den|einen|ihren|seinen|meinen) (?:\\p{Ll}+ )?(?:Hand|Hände|Finger|Fingerspitzen|Handfläche|Stirn|Arm|Arme|Kopf|Daumen|Wange|Zeigefinger)"
    /** "legt ihm die Hand flach auf die Brust", "sieht ihn an": whoever a gesture of one's own is meant for is never oneself, so this holds for two men or two women, too. */
    private fun face(who: String) = Regex("(?<!\\p{L})($LOOKS )$who(?=$AT)")
    private fun touch(who: String) = Regex("(?<!\\p{L})$who(?= $PART (?:\\p{Ll}+ )?(?:auf|an|in|um|über|unter) (?:d(?:ie|en|as|er) )(?:\\p{Ll}+ )?$BODY(?!\\p{L})| $PART (?:\\p{Ll}+ )?(?:ans|ins|aufs|um den|um die) $BODY(?!\\p{L}))")
    private val GIVES = Regex("^((?:(?:[Ee]r|[Ss]ie|[Ii]ch) )?(?:[Rr]eicht?|[Rr]eiche|[Ss]chiebt|[Ss]chiebe|[Gg]ibt|[Gg]ebe|[Dd]rückt|[Dd]rücke|[Hh]ält|[Hh]alte|[Gg]ießt|[Ss]chenkt|[Zz]upft|[Ss]treicht|[Ss]treiche) )(ihm|ihr)(?= (?:ein|eine|einen|den|die|das|etwas|noch|wortlos|kurz|über|durch)(?!\\p{L}))")
    private val FACE_HIM = face("ihn"); private val FACE_HER = face("sie"); private val TOUCH_HIM = touch("ihm"); private val TOUCH_HER = touch("ihr")
    private val A_HER = Regex("(?<!\\p{L})(?:die|eine|ihre|seine|meine|diese|der|einer) \\p{Lu}")
    private val SHE = Regex("(?<!\\p{L})(?:[Ss]ie|[Jj]emand)(?!\\p{L})"); private val A_HE = Regex("(?<!\\p{L})(?:[Ee]r|[Jj]emand)(?!\\p{L})")
    /** Objects only; [woman]: the player is one. A thing or somebody else named before in the same gesture, and it stays. */
    private fun facing(s: String, woman: Boolean, name: String): String { fun free(b: String) = !(if (woman) A_HER else A_HIM).containsMatchIn(b) && !(if (woman) SHE else A_HE).containsMatchIn(b) && SOMEBODY.findAll(b).none { m -> m.groupValues[1].let { it !in OWN && it != name && it != "Ich" && !THING.matches(it) } }
        val a = (if (woman) FACE_HER else FACE_HIM).replace(s) { m -> if (free(s.take(m.range.first))) m.groupValues[1] + "dich" else m.value }
        // A gesture that opens with "schiebt ihm ein Stück Brot zu" has named nobody else it could be for.
        GIVES.find(a)?.takeIf { it.groupValues[2] == if (woman) "ihr" else "ihm" }?.let { m -> return m.groupValues[1] + "dir" + a.substring(m.range.last + 1).replace(if (woman) ", ohne sie anzusehen" else ", ohne ihn anzusehen", ", ohne dich anzusehen") }
        return (if (woman) TOUCH_HER else TOUCH_HIM).replace(a) { m -> if (free(a.take(m.range.first))) "dir" else m.value } }
    private val A_HIM = Regex("(?<!\\p{L})(?:den|einen|ihren|meinen|diesen|der|dem|einem) \\p{Lu}")

    /** "Also, Spieler.": the word is ours, from the notes, and nobody talks to anybody like that (measured 2026-12-30). */
    fun called(text: String, player: String?): String = CALLED.replace(text) { val n = player?.callName().orEmpty(); if (n.isEmpty()) "" else ", $n" }
    private val CALLED = Regex(", Spieler(?=[.!?…,])")

    /** [gender] of the one who speaks as [Prompts.genderOf] says it, [player]: "m", "w" or unsaid, [name]: what the speaker is called, [others]: everybody else around. */
    fun told(text: String, gender: String?, player: String, name: String, others: List<String>): String { val she = gender?.startsWith("w") ?: return text
        // Two women, two men: whose cheek it is stays open, and what stays open stays as it is.
        val same = she && player == "w" || !she && player != "w"
        return text.replace(GESTURE) { g -> var t = g.groupValues[1]; if (t.any { it in "„“”»«\"" } || others.any { it.length > 2 && t.contains(it, true) }) return@replace g.value
            fun alone(before: String) = HE.findAll(before).none { m -> m.groupValues[1].let { n -> if (n.isEmpty()) HE_IS.matches(m.value) else !THING.matches(n) } } && SOMEBODY.findAll(before).none { m -> m.groupValues[1].let { it !in OWN && it != name && !THING.matches(it) } }
            t = facing(t, player == "w", name); if (same) return@replace "*$t*"
            if (she) { t.let { s -> t = HIS.replace(s) { m -> if (alone(s.take(m.range.first))) (if (m.groupValues[1] == "S") "D" else "d") + "ein" + m.groupValues[2] + " " else m.value } }
                t.let { s -> t = HIM.replace(s) { m -> s.take(m.range.first).let { b -> if (alone(b) && !A_HIM.containsMatchIn(b)) m.groupValues[1] + "dich" else m.value } } }
                t.let { s -> t = TO_HIM.replace(s) { m -> s.take(m.range.first).let { b -> if (alone(b) && !A_HIM.containsMatchIn(b)) "dir" else m.value } } }
            } else t.let { s -> t = HERS.replace(s) { m -> if (s.take(m.range.first).let { b -> Regex("(?<!\\p{L})(?:[Ss]ie|[Dd]ie|[Ee]ine)(?!\\p{L})(?! (?:(?:\\p{Ll}+) )?$BODY)").containsMatchIn(b) || SOMEBODY.findAll(b).any { it.groupValues[1] !in setOf("Er", "Sein", "Seine", "Es", name) } }) m.value else (if (m.groupValues[1] == "I") "D" else "d") + "ein" + m.groupValues[2] + " " } }
            "*$t*" } }
}
