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
    private fun die(n: Int, skill: String = "Kraft") = Roll(skill, n, 0, 12)
    @Test fun threeWaysToPlay() { val old = AppSettings(); assertEquals("whoever played with dice still does", PlayMode.LITTLE, PlayMode.of(old)); assertEquals(PlayMode.NO, PlayMode.of(old.copy(dice = false)))
        for (m in PlayMode.entries) assertEquals(m, PlayMode.of(m.set(old))); assertEquals("the old rules stay as they were", 60, Checks.chance(Checks.Check("Mut", Checks.Hard.MEDIUM), emptyList())) }
    @Test fun theSheetChangesTheThrow() { val c = Checks.Check("Kraft", Checks.Hard.MEDIUM); fun p(s: Sheet?) = Checks.chance(PenPaper.on(c, s), emptyList())
        assertEquals(p(null), p(Sheet()))
        assertEquals("hurt makes it harder", p(null) - 10, p(Sheet(marks = listOf("HURT")))); assertEquals("but does not matter for talking", 60, Checks.chance(PenPaper.on(c.copy(skill = "Diplomatie"), Sheet(marks = listOf("HURT"))), emptyList()))
        assertEquals(p(null) + 20, p(Sheet(push = true))); assertEquals(84, p(Sheet(spark = true))); assertEquals("no spark left", 60, p(Sheet(spark = true, sparks = 0))) }
    @Test fun friendsPlayByTheBookToo() { val r = Roll("Kraft", 9, 9, 14); val put = Party.Put(spark = true, push = true, card = true); val line = Party.mark(Checks.line("Ich stemme das Tor hoch.", r), put)
        assertEquals("Ich stemme das Tor hoch." to r, Checks.lineOf(line)); assertEquals(put, Party.split(line).second); assertEquals("only with the book", null, Checks.lineOf(Checks.line("Ich stemme.", r)).second); assertEquals("Hallo", Checks.shared(Party.mark("Hallo", Party.Put())))
        val room = app.velthar.ai.Multiplayer.Room("a1", "adventure", "T", members = listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay"), app.velthar.ai.Multiplayer.Member("ben", "Ben")))
        fun m(n: Int, who: String, t: String) = app.velthar.ai.Multiplayer.Msg(n, who.ifEmpty { "x" }, if (who.isEmpty()) "narrator" else "player", t)
        fun fail(t: String, p: Party.Put = Party.Put()) = Party.mark(Checks.line(t, Roll("Kraft", 2, 0, 12)), p)
        val a = listOf(m(1, "", "Ihr steht vor dem Tor."), m(2, "tay", fail("Ich ziehe.", Party.Put(push = true))), m(3, "ben", Checks.line("Ich drücke.", Roll("Kraft", 2, 0, 12)))); val one = Party.table("a1", a)
        assertEquals("only who plays by it has a sheet", setOf("tay"), one.sheets.keys); assertEquals(2, one.of("tay").strain); assertEquals(1, one.of("tay").marks.size); assertEquals(1, one.doom); assertEquals(1, one.of("ben").doom)
        val told = Party.told(room, a); assertTrue(told, "- Tay: REGELBOGEN" in told && "- Ben" !in told); assertEquals("told once", "", Party.told(room, a + m(4, "", "Es knarrt.")))
        val b = Party.table("a1", a + m(4, "", "Es knarrt.") + m(5, "ben", fail("Ich trete zu."))); assertEquals("one doom for all", 2, b.of("tay").doom); assertEquals(setOf("tay", "ben"), b.sheets.keys)
        val c = Party.table("a1", a + m(4, "", "Kapitel 2 · Der Hof\n\nDahinter liegt ein Hof.")); assertTrue("a new chapter, a fresh sheet", c.sheets.isEmpty() && c.doom == 0)
        val card = Party.with(Sheet(), Party.Put(card = true), "a1", "tay", 0); assertTrue(card.card.isNotBlank()); val d = Party.table("a1", listOf(m(1, "tay", Party.mark("Ich warte.", Party.Put(card = true))))); assertEquals(listOf(card.card), d.of("tay").seen); assertEquals(4, d.of("tay").sparks); assertTrue("SCHICKSALSKARTE" in d.notes.single().second) }
    @Test fun closenessIsNeverThrownFor() { assertEquals("Ich küsse Dagny.", Checks.unrolled("[Diplomatie schwer] Ich küsse Dagny.")); assertEquals("[Diplomatie schwer] Ich überrede die Wache.", Checks.unrolled("[Diplomatie schwer] Ich überrede die Wache."))
        val s = Sheet(strain = 3, doom = 7, card = "gast", marks = listOf("HURT", "SPENT"), spark = true, vow = "Heim"); val a = PenPaper.close(s)
        assertEquals(listOf("SPENT"), a.sheet.marks); assertEquals(1, a.sheet.strain); assertEquals("no doom for it", 7, a.sheet.doom); assertEquals("the card waits", "gast", a.sheet.card); assertTrue(a.sheet.spark); assertTrue("SCHICKSALSKARTE" !in a.note && "SCHWUR" !in a.note && "WAS NACHLÄSST" in a.note)
        val b = PenPaper.close(a.sheet); assertEquals("only once an evening", listOf("SPENT"), b.sheet.marks); assertTrue(b.news.isEmpty())
        val c = PenPaper.play(b.sheet, "Ich gehe zum Tor.", null, "s", 8); assertFalse(c.sheet.held); assertTrue("SCHICKSALSKARTE" in c.note); assertEquals("", c.sheet.card) }
    @Test fun aPageMovesTheSheet() { fun play(s: Sheet, r: Roll?, a: String = "Ich stemme das Tor hoch.") = PenPaper.play(s, a, r, "s", 4)
        val fail = play(Sheet(), die(3)); assertEquals(listOf("HURT"), fail.sheet.marks); assertEquals(1, fail.sheet.doom); assertTrue("REGELBOGEN" in fail.note); assertEquals("the same page plays the same", fail.sheet, play(Sheet(), die(3)).sheet)
        val worse = play(fail.sheet, die(3)); assertEquals("the same wound is not there twice", listOf("HURT"), worse.sheet.marks); assertEquals(1, worse.sheet.strain)
        assertEquals(4, play(Sheet(doom = 3), die(20)).sheet.sparks); assertEquals(2, play(Sheet(doom = 3), die(20)).sheet.doom); assertEquals("a fumble consoles", 4, play(Sheet(), die(1)).sheet.sparks)
        val spent = play(Sheet(spark = true, push = true), die(15)).sheet; assertEquals(listOf(2, 1), listOf(spent.sparks, spent.strain)); assertTrue(!spent.spark && !spent.push)
        assertEquals("nothing is spent without a throw", Sheet(), play(Sheet(spark = true, push = true), null).sheet); assertEquals("a quiet page says nothing", "", play(Sheet(), null).note)
        val snap = play(Sheet(strain = 5, push = true), die(15)); assertEquals(2, snap.sheet.strain); assertTrue("NERVEN REISSEN" in snap.note && "AFRAID" in snap.sheet.marks)
        val doom = play(Sheet(doom = 7), die(3)); assertEquals(listOf(0, 1), listOf(doom.sheet.doom, doom.sheet.struck)); assertTrue("UNHEIL SCHLÄGT ZU" in doom.note); assertTrue("VORZEICHEN" in play(Sheet(doom = 3), die(3)).note)
        val rest = play(Sheet(marks = listOf("HURT", "SPENT"), strain = 3), null, "Ich raste am Feuer."); assertEquals(listOf("SPENT"), rest.sheet.marks); assertEquals(listOf(1, 1), listOf(rest.sheet.strain, rest.sheet.doom)); assertTrue("RAST" in rest.note)
        assertTrue("UNTERWEGS" in play(Sheet(), null, "Ich breche nach Norden auf und wandere los.").note); assertTrue("collapse", play(Sheet(marks = PenPaper.Mark.entries.map { it.name } - "HURT"), die(3)).sheet.marks.size == 3) }
    @Test fun vowsAndCards() { val s = PenPaper.vow(Sheet(sparks = 1, strain = 4), "Ich finde Hedda"); val on = PenPaper.play(s.copy(way = 8), "x", die(20), "s", 2); assertEquals(Sheet(sparks = 5, kept = 1), on.sheet.copy(news = emptyList())); assertTrue("DER SCHWUR »Ich finde Hedda«" in on.note)
        assertTrue("SCHWUR der Spielerfigur" in PenPaper.play(s, "x", null, "s", 2).note); val d = PenPaper.draw(Sheet(), "s", 3); assertEquals(4, d.sparks); assertNotNull(PenPaper.card(d.card)); assertEquals("one at a time", d, PenPaper.draw(d, "s", 9))
        val told = PenPaper.play(d, "x", null, "s", 3); assertTrue("SCHICKSALSKARTE" in told.note); assertEquals("", told.sheet.card); assertFalse(PenPaper.ready(told.sheet, 5)); assertTrue(PenPaper.ready(told.sheet, 9))
        var all = Sheet(); val seen = (0 until PenPaper.CARDS.size).map { i -> all = PenPaper.draw(all.copy(card = ""), "s", i * 6); all.card }; assertEquals("no card twice before the deck is through", PenPaper.CARDS.size - 1, seen.dropLast(1).distinct().size) }
    @Test fun everyoneMeetsTheWideWorld() { fun s(pages: Int, w: String = "velthar") = Story(id = "a", worldId = w, messages = List(pages) { ChatMessage("assistant", "x") })
        assertEquals("", Wonders.note(s(1))); assertEquals("", Wonders.note(s(4))); assertEquals("", Wonders.note(s(3, "halvern")))
        val met = (0 until 30).map { Wonders.note(s(3 + it * Wonders.EVERY)) }; assertTrue(met.all { "WELTFUND" in it }); assertEquals("nothing twice", 30, met.distinct().size) }
}
