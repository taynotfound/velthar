package app.velthar.ui.street

/** What a face shows; the numbers are the same in [Shaders]. */
enum class Mien { CALM, GLAD, SAD, CROSS, STARTLED }

/**
 * What someone does while they speak, read from the words around it: "*verschränkt die Arme* Nein." or, in a story,
 * "Rae nickt langsam." Nobody is asked for this; whatever is not understood is simply not acted.
 */
internal class Gesture(val act: Act, val mien: Mien, /** They let go of each other. */ val parts: Boolean = false) {
    /** Kept up after the talking is over, until something else is said. */
    val stays get() = act == Act.CROSSED || act == Act.HIPS || act == Act.THINK || act == Act.CUDDLE || act == Act.HANDS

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
        /** What takes two. It goes before a nod or a smile in the same sentence. */
        private val CLOSE = listOf(
            Act.HUG to r("""\bumarm(e|st|t|te|ten)\b|\b(nimm|nehm|nahm)\w*\s[^.!?]{0,30}\b(in\sden\sarm|in\s(die|deine|meine|seine|ihre)\sarme)\b|\bschlie(ß|ss)\w*\s[^.!?]{0,20}\barme\b|\bschling\w*\s[^.!?]{0,20}\barme\b|\bfällt\s[^.!?]{0,20}\bum\sden\shals|\b(drück|zieh|press)\w*\s(dich|mich|ihn|sie|\p{Lu}\p{L}+)\s[^.!?]{0,16}\b(an\s(sich|mich|dich)|in\s\w+\sarme)\b|\bhug(s|ged|ging)\b|\bhug\s(you|him|her|them|me)\b|\bembrac(e|es|ed|ing)\s(you|him|her|them|me|\p{Lu})|\barms\saround\b"""),
            Act.CUDDLE to r("""\b(kuschel|schmieg)(e|st|t|te|n)\b[^.!?]{0,30}\b(an|ein)\b|\blehn\w*\s[^.!?]{0,36}(schulter|\ban\s(dich|mich|ihn|sie)\b)|\bleg\w*\s[^.!?]{0,24}\bkopf\s[^.!?]{0,20}schulter|\bleg\w*\s[^.!?]{0,30}\barm\s(um|über)\b|\bcuddl(es|ed|ing)\b|\bcuddle\s(up|you|against)|\bsnuggl(e|es|ed|ing)\b|\bnestl(e|es|ed|ing)\b|\blean\w*\s[^.!?]{0,24}(shoulder|against\s(you|me|him|her)\b)|\barm\saround\b|\bhead\son\s\w+\sshoulder"""),
            Act.HANDS to r("""\b(nimm|nehm|nahm|greif|ergreif|halt|hält|drück|fass)\w*\s[^.!?]{0,14}\b(deine|meine)\s(\p{L}+\s)?h(a|ä)nde?\b(?!\s(hoch|weg|auf|fest\sum|vom|von))|\b(nimm|nehm|nahm|fass|halt|hält)\w*\s(dich|mich|ihn|sie|\p{Lu}\p{L}+)\s(an|bei)\sder\shand|\bhand\sin\shand\b|\b(tak|took|hold|held|squeez|clasp)\w*\s(your|my)\s(\w+\s)?hands?\b|\bby\sthe\shand\b"""))
        private val APART = r("""\blös\w*\s[^.!?]{0,20}(umarmung|\bvon\s(dir|mir|ihm|ihr)\b)|\bl(ä|a)(ss|ß)\w*\s(dich|mich|ihn|sie|deine|meine|\p{Lu}\p{L}+)\s[^.!?]{0,12}\blos\b|\b(weich|tritt|trete|geht?|rück)\w*\s[^.!?]{0,24}\b(zurück|von\s(dir|mir)\sab)\b|\blets?\sgo\s(of\s(you|me|your|my|him|her)|of\sthe\shug)|\b(pull|step|back|mov)(s|ed|es)?\s(away|back)\b|\bbreaks?\sthe\s(hug|embrace)""")
        private val MIENS = listOf(
            Mien.GLAD to r("""\b(auf)?lach(e|t|te|en|end)\b|\blächel|\bgrins|\bstrahlt|\bschmunzel|\bfreu(t|d)|\bkicher|\bsmil(es?|ed|ing)|\bgrin|\bbeam(s|ed|ing)|\blaugh|\bchuckl|\bgiggl"""),
            Mien.SAD to r("""\btraurig|\bseufz|\bwein(t|end)\b|\bträne|\bsenkt\s[^.!?]{0,12}(blick|kopf|augen)|\bschluchz|\bbedrückt|\bwehmütig|\bsad(ly)?\b|\bsigh|\b(cry|cries|crying)\b|\btears\b|\bsob(s|bing)|\blooks\sdown\b"""),
            Mien.CROSS to r("""\bknurr|\bwütend|\bzornig|\bfunkel\w*\s[^.!?]{0,10}an\b|\brunzel|\bverdreh\w*\s[^.!?]{0,8}augen|\bschnaub|\bgrummel|\bfinster|\bgrimmig|\bstreng\b|\bglar(es?|ed|ing)|\bscowl|\bfrown|\bgrowl|\bangr(y|ily)|\bsnort|\brolls\s\w+\seyes"""),
            Mien.STARTLED to r("""\berschr|\bzuckt\szusammen|\bfährt\s(zusammen|herum)|\büberrasch|\breißt\s[^.!?]{0,14}augen|\bstaun|\b(hebt|zieht)\s[^.!?]{0,18}brauen?\b|\bstartl|\bsurpris|\bgasp|\bwide.?eyed|\brais\w+\s[^.!?]{0,14}eyebrow"""))
        private val BEFORE = r("""\b(nicht|nie|niemals|ohne|kein\w*|statt|not|never|without|n't|doesn’t|don’t)\s+(\w+\s+){0,2}$"""); private val AFTER = r("""^\w*(\s\w+)?\s+(nicht|nie|keineswegs|not)\b(?!\s+nur)""")

        private fun <T> found(all: List<Pair<T, Regex>>, text: String) = all.flatMap { (t, re) -> re.findAll(text).filter { m -> !BEFORE.containsMatchIn(text.take(m.range.first)) && !AFTER.containsMatchIn(text.drop(m.range.last + 1)) }.map { it.range.first to t } }
        /** The first thing they do, and the face they are left with. */
        fun of(does: String?): Gesture { if (does.isNullOrBlank()) return NOTHING
            APART.find(does)?.let { return Gesture(found(ACTS, does).minByOrNull { it.first }?.second ?: Act.NONE, found(MIENS, does).maxByOrNull { it.first }?.second ?: Mien.CALM, parts = true) }
            found(CLOSE, does).minByOrNull { it.first }?.let { return Gesture(it.second, found(MIENS, does).maxByOrNull { m -> m.first }?.second ?: Mien.GLAD) }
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
