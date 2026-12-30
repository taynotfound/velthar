package app.velthar.game

import app.velthar.data.ChatMessage
import app.velthar.data.Roll
import app.velthar.data.SkillProgress
import app.velthar.data.label
import app.velthar.data.tr

/**
 * Dice in a text adventure: the narrator marks a risky choice with the skill it takes ("[Klingenkampf mittel] Ich …"),
 * the app shows the chance and rolls a d20, and the narrator has to tell exactly that outcome. So skills count,
 * and nobody is lucky or unlucky just because the AI feels like it.
 */
object Checks {
    enum class Hard(val need: Int, val de: String, val en: String) { EASY(8, "leicht", "easy"), MEDIUM(12, "mittel", "medium"), HARD(16, "schwer", "hard"); val label get() = tr(de, en) }
    /** [helper] lends a hand with it, which is worth [help] points (Helpers.kt). [extra], [harder] and [twice] only come from the rulebook (PenPaper.kt). */
    data class Check(val skill: String, val hard: Hard, val helper: String = "", val help: Int = 0, val extra: Int = 0, val harder: Int = 0, val twice: Boolean = false)
    enum class End(val de: String, val en: String, val told: String) {
        TRIUMPH("Meisterhaft!", "Masterful!", "TRIUMPH: Es gelingt glänzend und bringt einen unerwarteten Vorteil dazu"),
        SUCCESS("Gelungen", "Success", "GELUNGEN: Es klappt wie gewollt"),
        PRICE("Gelungen, aber …", "Success, but …", "GELUNGEN MIT PREIS: Es klappt, kostet aber etwas oder bringt eine Komplikation"),
        FAIL("Misslungen", "Failed", "MISSLUNGEN: Es klappt nicht. Es geht trotzdem weiter, mit einer neuen Lage oder Gefahr, nie als Sackgasse"),
        FUMBLE("Patzer!", "Fumble!", "PATZER: Es geht auf denkwürdige, gern komische Weise schief und macht die Lage schlimmer, aber nicht aussichtslos");
        val label get() = tr(de, en); val good get() = this <= PRICE
    }

    private val TAG = Regex("^\\s*[\\[(]\\s*(?:Probe|Check)?\\s*:?\\s*([\\p{L}][\\p{L} \\-]{2,29}?)\\s*[,:|·–-]?\\s*(leicht|mittel|schwer|easy|medium|hard)\\s*[\\])]\\s*[:–-]?\\s*", RegexOption.IGNORE_CASE)
    /** A choice as the narrator wrote it: the check it takes, if any, and the words to show. */
    /** Whether somebody wants to be kissed is their own answer and never a throw: such a choice loses its bracket. */
    fun unrolled(option: String) = split(option).let { (c, text) -> if (c != null && Embers.near(text)) text else option }
    fun split(option: String): Pair<Check?, String> { val m = TAG.find(option) ?: return null to option; val text = option.substring(m.range.last + 1).trim(); if (text.isEmpty()) return null to option
        val skill = m.groupValues[1].trim(); val hard = m.groupValues[2].lowercase()
        return Check(Skills.def(skill)?.name ?: Skills.trees.values.flatten().firstOrNull { label(it.name).equals(skill, true) }?.name ?: skill.replaceFirstChar { it.uppercase() }, Hard.entries.first { it.de == hard || it.en == hard }) to text }

    /** Every three levels are worth a point, up to ten. */
    fun bonus(skills: List<SkillProgress>, skill: String) = ((skills.filter { it.skill.equals(skill, true) }.maxOfOrNull { it.level } ?: 0) + 2).div(3).coerceIn(0, 10)
    /** How often it works out in some way, in percent. A 1 always fails and a 20 always wins. */
    fun chance(c: Check, skills: List<SkillProgress>, on: Map<Gear.Slot, String> = emptyMap()): Int { val b = (bonus(skills, c.skill) + c.help + gear(c, on)).coerceAtMost(10) + c.extra; val p = (1..20).count { end(Roll(c.skill, it, b, c.hard.need + c.harder)).good } * 5; return if (c.twice) 100 - (100 - p) * (100 - p) / 100 else p }
    fun roll(c: Check, skills: List<SkillProgress>, random: kotlin.random.Random = kotlin.random.Random.Default, on: Map<Gear.Slot, String> = emptyMap()) = Roll(c.skill, random.nextInt(1, 21), (bonus(skills, c.skill) + c.help + gear(c, on)).coerceAtMost(10) + c.extra, c.hard.need + c.harder, c.helper)
    /** What you wear is worth a point where it fits. */
    private fun gear(c: Check, on: Map<Gear.Slot, String>) = if (Gear.helps(c.skill, on) != null) 1 else 0
    fun end(r: Roll) = when { r.die >= 20 -> End.TRIUMPH; r.die <= 1 -> End.FUMBLE; r.die + r.bonus >= r.need -> End.SUCCESS; r.die + r.bonus >= r.need - 3 -> End.PRICE; else -> End.FAIL }
    private val LINE = Regex("\\n?🎲 ([\\p{L}][\\p{L} \\-]{0,29}): (\\d{1,2}) \\+ (\\d{1,2}) (?:gegen|against) (\\d{1,2})\\s*$")
    /** In an adventure with friends the die travels with the words, so everyone sees it; older apps show it as text. */
    fun line(text: String, r: Roll) = "$text\n🎲 ${r.skill}: ${r.die} + ${r.bonus} ${tr("gegen", "against")} ${r.need}"
    fun lineOf(whole: String): Pair<String, Roll?> { val (text, book) = Party.split(whole); val m = LINE.find(text) ?: return text to null; val (s, d, b, n) = m.destructured; val r = Roll(s, d.toInt(), b.toInt(), n.toInt())
        // By the book, going all out adds to the throw and what sticks to you makes it harder.
        return if (r.die !in 1..20 || r.bonus > (if (book?.push == true) 10 + PenPaper.PUSH else 10) || Hard.entries.none { r.need - it.need in (if (book != null) setOf(0, PenPaper.HINDER, 2 * PenPaper.HINDER) else setOf(0)) }) text to null else text.substring(0, m.range.first).trim() to r }
    /** The same for the narrator of such an adventure, who works in English. */
    fun shared(text: String): String { val (said, r) = lineOf(text); return if (r == null) said else "$said (DICE, ${r.skill}: " + when (end(r)) { End.TRIUMPH -> "TRIUMPH, works brilliantly with an unexpected bonus"; End.SUCCESS -> "SUCCESS"; End.PRICE -> "SUCCESS AT A PRICE, a cost or complication"; End.FAIL -> "FAILURE, but the story moves on"; End.FUMBLE -> "FUMBLE, goes memorably and comically wrong" } + ")" }
    /** What can be rolled for: what you are good at first. */
    fun known(skills: List<SkillProgress>) = (skills.sortedByDescending { it.level * 100 + it.xp }.take(6).map { it.skill } + BASE + Skills.trees.getValue("velthar").map { it.name }).distinctBy { it.lowercase() }
    private val BASE get() = listOf(tr("Geschick", "Agility"), tr("Kraft", "Strength"), tr("Heimlichkeit", "Stealth"), tr("Wahrnehmung", "Perception"), tr("Mut", "Courage"))

    /** What the narrator is told about the roll. */
    fun told(r: Roll) = " | WÜRFELPROBE auf ${r.skill}, der Ausgang steht fest und ist genau so zu erzählen: ${end(r).told}. Zeig ihn im Geschehen, ohne Würfel, Zahlen oder das Wort Probe zu nennen." + Helpers.told(r)

    /** What a failure can cost, one after the other: otherwise every one of them is a slip, a noise and a pursuer. */
    private val COSTS = listOf("Es kostet Zeit: Anderswo ist inzwischen etwas geschehen", "Jemand Unbeteiligtes bekommt es mit und will etwas dafür", "Ein Gegenstand geht verloren oder kaputt", "Eine Wahrheit kommt ans Licht, die unbequem ist",
        "Wer gerade dabei ist, springt ein und zahlt dafür", "Der Weg ist versperrt, dafür tut sich ein anderer, schlechterer auf", "Die Gegenseite gewinnt etwas, zeigt dabei aber eine Schwäche")
    /** For the narrator: which kind of failure it is this time, and that a row of them has to lead somewhere. [before]: the tale up to this roll, or with it. */
    fun turn(before: List<ChatMessage>, r: Roll): String { if (end(r).good) return ""; val past = before.mapNotNull { it.roll }.let { if (it.lastOrNull() === r) it.dropLast(1) else it }; val lost = past.count { !end(it).good }
        val row = past.takeLastWhile { !end(it).good }.size
        return " FOLGE DIESMAL: ${COSTS[lost % COSTS.size]}. Nicht wieder dasselbe Missgeschick wie zuletzt." + if (row < 2) "" else " Es ist der ${row + 1}. Fehlschlag in Folge: Dieser hier führt trotz allem zu einer echten Entdeckung über den zentralen Konflikt, und die Bedrohung kommt nicht bloß noch näher." }

    /** At the end of every turn, where the model looks last: without it the brackets are gone after the first scene. */
    const val REMIND = " Riskante Optionen brauchen die Klammer: \"OPTION: [Geschick mittel] Ich …\" (Fähigkeit, dann leicht, mittel oder schwer), meist 1 oder 2 der 3."

    fun rules(skills: List<SkillProgress>) = "- PROBEN: Ist der Ausgang einer Option wirklich ungewiss und riskant, setz direkt hinter \"OPTION: \" die nötige Fähigkeit und Schwierigkeit in eckige Klammern: \"OPTION: [Diplomatie mittel] Ich überrede die Wache.\" Schwierigkeit nur leicht, mittel oder schwer. Meist 1 oder 2 der 3 Optionen, nie alle; Reden, Umsehen und Gefahrloses bleiben ohne Klammer. Fähigkeiten bevorzugt aus dieser Liste, sonst ein einzelnes treffendes Wort: " +
        (skills.sortedByDescending { it.level * 100 + it.xp }.take(6).map { it.skill } + Skills.trees.getValue("velthar").map { it.name } + listOf("Heimlichkeit", "Kraft", "Geschick", "Wahrnehmung")).distinctBy { it.lowercase() }.joinToString() + ". Steht im ZUSTAND eine WÜRFELPROBE, gilt ihr Ausgang."
}
