package app.velthar.ui.street

/** What a face shows; the numbers are the same in [Shaders]. */
enum class Mien { CALM, GLAD, SAD, CROSS, STARTLED }

/**
 * What someone does while they speak, read from the words around it: "*verschränkt die Arme* Nein." or, in a story,
 * "Rae nickt langsam." Nobody is asked for this; whatever is not understood is simply not acted.
 */
internal class Gesture(val act: Act, val mien: Mien) {
    /** Kept up after the talking is over, until something else is said. */
    val stays get() = act == Act.CROSSED || act == Act.HIPS || act == Act.THINK

    companion object {
        val NOTHING = Gesture(Act.NONE, Mien.CALM)
        private fun r(s: String) = Regex(s, RegexOption.IGNORE_CASE)
        private val ACTS = listOf(
            Act.LAUGH to r("""\b(auf|los)?lach(e|t|te|en|end)\b|\bgelacht\b|\bkicher|\bprustet?\b|\blaugh|\bchuckl|\bgiggl|\bsnicker"""),
            Act.NOD to r("""\bnick(e|t|te|en|end)\b|\bnod(s|ded|ding)?\b"""),
            Act.SHAKE to r("""\bschüttel\w*\s[^.!?]{0,24}\bkopf|kopfschütteln|\b(shak(es?|ing)|shook)\s(\w+\s)?head"""),
            Act.BOW to r("""\bverbeug|\bverneig|\bknickst?\b|\bbow(s|ed|ing)\b|\bcurts"""),
            Act.POINT to r("""\bzeig(e|t|te)\s(mit|auf|zu|nach|in|zum|zur)\b|\bdeute(t|te)?\s(mit|auf|zu|nach|in|zum|zur)\b|\bpoint(s|ed|ing)?\s(to|at|toward|over|a|out)"""),
            Act.SHRUG to r("""\bzuck\w*\s[^.!?]{0,20}(schulter|achsel)|(schulter|achsel)zuck|\bshrug"""),
            Act.THINK to r("""\b(kratzt?|reibt?|streicht?|fasst?)\s[^.!?]{0,26}\b(kopf|kinn|bart|schläfe)|\büberleg(e|t|te|end)\b|\bgrübel|\bdenk(e|t)\s[^.!?]{0,12}nach\b|\bnachdenklich|\b(strok|scratch|rub)\w*\s(\w+\s)?(chin|beard|head)|\bponder|\bthoughtful"""),
            Act.CROSSED to r("""\bverschränk\w*\s[^.!?]{0,12}arme|\barme\s[^.!?]{0,14}verschränkt|\b(cross|fold)(es|ed|ing)?\s[^.!?]{0,10}arms|\barms\s(crossed|folded)"""),
            Act.HIPS to r("""\bstemm\w*\s[^.!?]{0,30}(hüfte|seite)|\bhände?\s[^.!?]{0,14}hüfte|\bhands?\son\s\w+\ship"""),
            Act.WAVE to r("""\bwink(e|t|te|en|end)\b(?!\s+ab)|\bwav(es?|ed|ing)\s(at|to|you|hello|a|his|her|their|goodbye|back)\b"""))
        private val MIENS = listOf(
            Mien.GLAD to r("""\b(auf)?lach(e|t|te|en|end)\b|\blächel|\bgrins|\bstrahlt|\bschmunzel|\bfreu(t|d)|\bkicher|\bsmil(es?|ed|ing)|\bgrin|\bbeam(s|ed|ing)|\blaugh|\bchuckl|\bgiggl"""),
            Mien.SAD to r("""\btraurig|\bseufz|\bwein(t|end)\b|\bträne|\bsenkt\s[^.!?]{0,12}(blick|kopf|augen)|\bschluchz|\bbedrückt|\bwehmütig|\bsad(ly)?\b|\bsigh|\b(cry|cries|crying)\b|\btears\b|\bsob(s|bing)|\blooks\sdown\b"""),
            Mien.CROSS to r("""\bknurr|\bwütend|\bzornig|\bfunkel\w*\s[^.!?]{0,10}an\b|\brunzel|\bverdreh\w*\s[^.!?]{0,8}augen|\bschnaub|\bgrummel|\bfinster|\bgrimmig|\bstreng\b|\bglar(es?|ed|ing)|\bscowl|\bfrown|\bgrowl|\bangr(y|ily)|\bsnort|\brolls\s\w+\seyes"""),
            Mien.STARTLED to r("""\berschr|\bzuckt\szusammen|\bfährt\s(zusammen|herum)|\büberrasch|\breißt\s[^.!?]{0,14}augen|\bstaun|\b(hebt|zieht)\s[^.!?]{0,18}brauen?\b|\bstartl|\bsurpris|\bgasp|\bwide.?eyed|\brais\w+\s[^.!?]{0,14}eyebrow"""))
        private val BEFORE = r("""\b(nicht|nie|niemals|ohne|kein\w*|statt|not|never|without|n't|doesn’t|don’t)\s+(\w+\s+){0,2}$"""); private val AFTER = r("""^\w*(\s\w+)?\s+(nicht|nie|keineswegs|not)\b(?!\s+nur)""")

        private fun <T> found(all: List<Pair<T, Regex>>, text: String) = all.flatMap { (t, re) -> re.findAll(text).filter { m -> !BEFORE.containsMatchIn(text.take(m.range.first)) && !AFTER.containsMatchIn(text.drop(m.range.last + 1)) }.map { it.range.first to t } }
        /** The first thing they do, and the face they are left with. */
        fun of(does: String?): Gesture { if (does.isNullOrBlank()) return NOTHING
            val act = found(ACTS, does).minByOrNull { it.first }?.second; val mien = found(MIENS, does).maxByOrNull { it.first }?.second
            return if (act == null && mien == null) NOTHING else Gesture(act ?: Act.NONE, mien ?: Mien.CALM) }

        /** The stage directions of a chat message: everything between asterisks. */
        fun inside(text: String): String = Regex("""\*([^*]+)\*""").findAll(text).joinToString(". ") { it.groupValues[1] }
        private val SAID = Regex("""„[^“”"]*[“”"]|“[^”]*”|»[^«]*«|«[^»]*»|"[^"]*"""")
        /** What a page of a story tells about [name]: the sentences with that name, and the one after it that goes on with "sie" or "he". */
        fun about(page: String, name: String): String { val first = name.trim().substringBefore(' ').takeIf { it.length > 1 } ?: return ""
            val own = Regex("""(?<![\p{L}])${Regex.escape(first)}s?(?![\p{L}])""", RegexOption.IGNORE_CASE); var on = false
            return SAID.replace(page, " ").split(Regex("""(?<=[.!?…])\s+|\n+""")).filter { s -> on = own.containsMatchIn(s) || on && Regex("""^\W*(Er|Sie|Dann|He|She|They|Then)\b""").containsMatchIn(s); on }.joinToString(" ") }
    }
}
