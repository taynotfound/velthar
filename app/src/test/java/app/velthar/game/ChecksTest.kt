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
    @Test fun failuresDifferAndARowOfThemLeadsSomewhere() {
        fun r(die: Int) = app.velthar.data.Roll("Mut", die, 0, 12)
        fun m(vararg d: Int) = d.map { app.velthar.data.ChatMessage("user", "Ich wage es.", roll = r(it)) }
        assertEquals("", Checks.turn(m(2, 3), r(15))); val one = Checks.turn(m(), r(3)); val two = Checks.turn(m(3), r(3)); assertTrue("FOLGE DIESMAL" in one && "FOLGE DIESMAL" in two && one != two)
        assertTrue("Fehlschlag in Folge" !in two); assertTrue("3. Fehlschlag in Folge" in Checks.turn(m(15, 3, 1), r(4))); assertTrue("Fehlschlag in Folge" !in Checks.turn(m(3, 3, 18), r(4)))
        val now = m(3, 4); assertEquals("the roll itself does not count twice", Checks.turn(now.take(1), now[1].roll!!), Checks.turn(now, now[1].roll!!)) }
    @Test fun companionsLendAHand() { fun c(n: String, tag: String, a: Int = 10) = app.velthar.data.Character(id = n, name = n, tagline = tag, affection = a)
        val ulf = c("Ulf", "Holzfäller und Werwolf"); val mira = c("Mira", "Diebin", 60); val joe = c("Joe", "sitzt gern herum")
        val push = Checks.Check("Kraft", Checks.Hard.HARD); with(Helpers) { assertEquals(Helpers.Helper("Ulf", Helpers.ABLE), of(push, listOf(joe, mira, ulf), emptyList())); assertEquals("a friend helps with anything", Helpers.Helper("Mira", Helpers.FRIEND), of(push, listOf(joe, mira), emptyList())); assertEquals(null, of(push, listOf(joe), emptyList()))
            val asked = push.with(of(push, listOf(ulf), emptyList())); assertEquals(Checks.chance(push, emptyList()) + 20, Checks.chance(asked, emptyList())); val r = Checks.roll(asked, emptyList()); assertEquals("Ulf" to 4, r.helper to r.bonus); assertTrue("Ulf packt" in Checks.told(r)); assertTrue("packt" !in Checks.told(r.copy(helper = "")))
            fun turns(n: Int) = listOf(app.velthar.data.ChatMessage("user", "x", roll = r)) + (1..n).flatMap { listOf(app.velthar.data.ChatMessage("assistant", "y"), app.velthar.data.ChatMessage("user", "z")) }
            assertEquals("needs a breather", null, of(push, listOf(ulf), turns(2))); assertEquals("Ulf", of(push, listOf(ulf), turns(3))?.name) } }
    @Test fun englishNamesAreTheSameSkill() { Lang.en = true; try { assertEquals("Diplomatie", Checks.split("[Diplomacy hard] I talk.").first!!.skill) } finally { Lang.en = false } }
    @Test fun skillsCount() {
        val good = listOf(SkillProgress("Diplomatie", "velthar", 9), SkillProgress("Kraft", "velthar", 30)); assertEquals(3, Checks.bonus(good, "diplomatie")); assertEquals(10, Checks.bonus(good, "Kraft")); assertEquals(0, Checks.bonus(good, "Mut"))
        fun p(s: String, h: Checks.Hard) = Checks.chance(Checks.Check(s, h), good)
        assertEquals(60, p("Mut", Checks.Hard.MEDIUM)); assertEquals(75, p("Diplomatie", Checks.Hard.MEDIUM)); assertEquals(40, p("Mut", Checks.Hard.HARD)); assertEquals(95, p("Kraft", Checks.Hard.EASY))
        val ends = (1..20).map { Checks.end(Roll("Mut", it, 0, 12)) }; assertEquals(Checks.End.FUMBLE, ends.first()); assertEquals(Checks.End.TRIUMPH, ends.last()); assertEquals(3, ends.count { it == Checks.End.PRICE }); assertEquals(8, ends.count { it == Checks.End.SUCCESS })
        val r = kotlin.random.Random(1); val dice = List(4000) { Checks.roll(Checks.Check("Mut", Checks.Hard.EASY), good, r).die }; assertEquals((1..20).toSet(), dice.toSet()); assertEquals(10.5, dice.average(), 0.4)
    }
}
