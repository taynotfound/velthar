package app.velthar.game

import app.velthar.data.TruthPhase
import app.velthar.data.TruthSet
import app.velthar.game.Truths.now
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class TruthsTest {
    private fun set(n: Int) = "<set><wahr1>A$n</wahr1>\n<wahr2>„B$n“</wahr2><gelogen>C$n</gelogen><erwischt>Mist!</erwischt><getaeuscht>Ha!</getaeuscht></set>"
    @Test fun theLieIsMixedInAndStillKnown() { val at = (0L..40L).map { seed -> val s = Truths.read("Gern!\n" + set(1) + "\n" + set(2), Random(seed)); assertEquals(2, s.size); s.forEachIndexed { i, q -> assertEquals("C${i + 1}", q.lines[q.lie]); assertEquals(setOf("A${i + 1}", "B${i + 1}", "C${i + 1}"), q.lines.toSet()) }; s[0].lie }; assertEquals(setOf(0, 1, 2), at.toSet()) }
    @Test fun brokenAnswersAreNoGame() { assertTrue(Truths.read("Ich heiße Ulf.", Random(1)).isEmpty()); assertTrue(Truths.read("<set><wahr1>A</wahr1><wahr2>A</wahr2><gelogen>C</gelogen></set>", Random(1)).isEmpty()); assertEquals("cut off at the end", 1, Truths.read(set(1) + "<set><wahr1>A2</wahr1><wahr2>B", Random(1)).size)
        assertNull(Truths.guess("Hm, die zweite?")); assertEquals(1 to "Die zweite!", Truths.guess("<luege> 2 </luege><sagt>Die zweite!</sagt>")) }
    @Test fun aWholeGame() { val sets = listOf(TruthSet(listOf("a", "b", "c"), 1, "x", "y"), TruthSet(listOf("d", "e", "f"), 0, "x", "y")); var g = Truths.ready(Truths.start("ulf", "Ulf", 3), sets); assertEquals(TruthPhase.GUESS, g.phase); assertTrue("nothing given away yet", Truths.learned(g).isEmpty())
        g = Truths.pick(g, 1); assertEquals(1, g.mine); assertEquals("only once", g, Truths.pick(g, 1)); assertEquals(listOf("a", "c"), Truths.learned(g)); g = Truths.next(g); assertEquals(TruthPhase.TELL, g.phase)
        assertEquals("needs a lie", g, Truths.tell(g, listOf("1", "2", "3"), -1)); assertEquals("three different ones", g, Truths.tell(g, listOf("1", "1 ", "3"), 0)); g = Truths.guessed(Truths.tell(g, listOf("1", "2", "3"), 2), 0, "Die erste."); assertEquals(0, g.theirs); assertEquals(listOf("1", "2"), g.told)
        g = Truths.next(g); assertEquals(2, g.round); assertEquals("d", g.now()!!.lines[0]); g = Truths.next(Truths.pick(g, 2)); g = Truths.guessed(Truths.tell(g, listOf("4", "5", "6"), 1), 1, ""); assertEquals(1, g.theirs); g = Truths.next(g)
        assertEquals(TruthPhase.OVER, g.phase); assertFalse(Truths.won(g)); assertEquals(listOf("a", "c", "e", "f"), Truths.learned(g)); assertEquals(listOf("1", "2", "4", "6"), g.told); assertTrue(Truths.memory(g).endsWith("a | c | e | f")) }
    @Test fun theSecondRoundMayComeLater() { val a = TruthSet(listOf("a", "b", "c"), 1); val b = TruthSet(listOf("d", "e", "f"), 0); val g = Truths.ready(Truths.start("ulf", "Ulf", 3), listOf(a)); assertEquals(listOf(a, b), Truths.more(g, listOf(b)).sets); assertEquals("no third", 2, Truths.more(Truths.more(g, listOf(b)), listOf(a)).sets.size)
        val short = Truths.next(Truths.guessed(Truths.tell(Truths.next(Truths.pick(g, 1)), listOf("1", "2", "3"), 0), 1, "")); assertEquals("it never came", TruthPhase.OVER, short.phase); assertEquals(short, Truths.more(short, listOf(b))) }
    @Test fun theLieIsNotGivenAway() { val ask = Truths.ask(listOf("Ich <luege>3</luege>", "b", "c")); assertFalse("<" in ask); assertEquals(3, ask.lines().size); assertTrue(ask.startsWith("1. ")) }
}
