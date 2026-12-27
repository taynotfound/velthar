package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class ChecksTest {
    @Test fun aRiskyChoiceIsRead() {
        assertEquals(Checks.Check("Klingenkampf", Checks.Hard.MEDIUM) to "Ich springe vor.", Checks.split("[Klingenkampf mittel] Ich springe vor.")); assertEquals(Checks.Check("Heimlichkeit", Checks.Hard.HARD) to "Ich schleiche.", Checks.split("[Probe: heimlichkeit, schwer] Ich schleiche."))
        assertEquals("Kraft", Checks.split("(Kraft – easy): I push.").first!!.skill); for (plain in listOf("Ich gehe (leicht hinkend) weiter.", "[Karte] Ich lese.", "[Kraft mittel]", "Ich gehe.")) assertEquals(null to plain, Checks.split(plain))
        assertEquals("[Diplomatie mittel] Ich rede.", app.velthar.ai.OutputParser.parse("Szene.\nOPTION: [Diplomatie mittel] Ich rede.\nOPTION: Ich gehe.\n<state>{}</state>").options[0])
    }
    @Test fun diceTravelWithTheWords() { val r = Roll("Geschick", 14, 2, 12); for (en in listOf(false, true)) { Lang.en = en; assertEquals("Ich springe." to r, Checks.lineOf(Checks.line("Ich springe.", r))) }; Lang.en = false
        assertEquals("Ich springe. (DICE, Geschick: SUCCESS)", Checks.shared(Checks.line("Ich springe.", r))); for (odd in listOf("Hallo", "🎲 Kraft: 40 + 0 gegen 12", "🎲 Kraft: 20 + 99 gegen 12", "🎲 Kraft: 20 + 0 gegen 1")) { assertEquals(odd to null, Checks.lineOf(odd)); assertEquals(odd, Checks.shared(odd)) } }
    @Test fun englishNamesAreTheSameSkill() { Lang.en = true; try { assertEquals("Diplomatie", Checks.split("[Diplomacy hard] I talk.").first!!.skill) } finally { Lang.en = false } }
    @Test fun skillsCount() {
        val good = listOf(SkillProgress("Diplomatie", "velthar", 9), SkillProgress("Kraft", "velthar", 30)); assertEquals(3, Checks.bonus(good, "diplomatie")); assertEquals(10, Checks.bonus(good, "Kraft")); assertEquals(0, Checks.bonus(good, "Mut"))
        fun p(s: String, h: Checks.Hard) = Checks.chance(Checks.Check(s, h), good)
        assertEquals(60, p("Mut", Checks.Hard.MEDIUM)); assertEquals(75, p("Diplomatie", Checks.Hard.MEDIUM)); assertEquals(40, p("Mut", Checks.Hard.HARD)); assertEquals(95, p("Kraft", Checks.Hard.EASY))
        val ends = (1..20).map { Checks.end(Roll("Mut", it, 0, 12)) }; assertEquals(Checks.End.FUMBLE, ends.first()); assertEquals(Checks.End.TRIUMPH, ends.last()); assertEquals(3, ends.count { it == Checks.End.PRICE }); assertEquals(8, ends.count { it == Checks.End.SUCCESS })
        val r = kotlin.random.Random(1); val dice = List(4000) { Checks.roll(Checks.Check("Mut", Checks.Hard.EASY), good, r).die }; assertEquals((1..20).toSet(), dice.toSet()); assertEquals(10.5, dice.average(), 0.4)
    }
}
