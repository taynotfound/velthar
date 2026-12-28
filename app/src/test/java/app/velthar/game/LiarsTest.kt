package app.velthar.game

import app.velthar.data.*
import app.velthar.game.Liars.at
import app.velthar.game.Liars.living
import org.junit.Assert.*
import org.junit.Test

class LiarsTest {
    private fun table(n: Int, s: Long) = Liars.start((0 until n).map { DiceSeat(if (it == 0) Liars.ME else "figure$it", "F$it") }, s)
    private fun play(n: Int, s: Long): DiceGame { var g = table(n, s); val r = kotlin.random.Random(s); var i = 0
        while (g.phase != DicePhase.OVER) { assertTrue("never ends", ++i < 600); val was = g
            g = if (g.phase == DicePhase.SHOWN) Liars.again(g) else if (g.turn != Liars.ME) Liars.move(g) else when (g.phase) { DicePhase.ROLL -> Liars.shake(g); DicePhase.SAY -> Liars.say(g, if (Liars.rank(g.dice) > Liars.rank(g.claim)) g.dice else Liars.higher(g.claim).first()); else -> Liars.judge(g, r.nextFloat() >= Liars.doubt(g, 0f)) }
            assertNotEquals("nothing happened", was, g); if (g.phase == DicePhase.JUDGE) { assertTrue("must be higher", Liars.rank(g.claim) > Liars.rank(g.before)); assertNotEquals(g.by, g.turn); assertTrue(g.at(g.turn)!!.lives > 0) } }
        assertEquals(1, g.living.size); return g }
    @Test fun theOrderIsRight() { assertEquals(21, Liars.RANKS.size); assertTrue(Liars.rank(65) < Liars.rank(11)); assertTrue(Liars.rank(66) < Liars.rank(21)); assertEquals(1f, Liars.beats(null), 0.001f); assertEquals(0f, Liars.beats(21), 0f); val r = kotlin.random.Random(1); repeat(500) { assertTrue(Liars.rank(Liars.roll(r)) >= 0) } }
    @Test fun nobodyHasItTooEasy() { for (n in 3..5) { val won = (1L..600L).count { play(n, it).winner == Liars.ME } / 6f; println("$n at the table: you win $won %"); assertTrue("$n: $won", won in 60f / n..170f / n) } }
    @Test fun liftingTheCupTells() { val g = DiceGame(seats = listOf(DiceSeat("me", "Du"), DiceSeat("a", "A")), turn = "me", by = "a", claim = 65, dice = 43, phase = DicePhase.JUDGE); assertEquals("a", Liars.judge(g, false).loser); assertEquals("me", Liars.judge(g.copy(dice = 65), false).loser); assertEquals("higher than said is no lie", "me", Liars.judge(g.copy(dice = 66), false).loser)
        assertEquals(1, Liars.judge(g.copy(claim = 21, dice = 21), false).at("me")!!.lives); assertEquals(2, Liars.judge(g.copy(claim = 21, dice = 21), true).at("me")!!.lives); assertEquals(DicePhase.ROLL, Liars.judge(g, true).phase) }
    /** The habit gives something away, but not everything. */
    @Test fun aHabitCanBeRead() { var lies = 0; var truths = 0; var liesSeen = 0; var truthsSeen = 0; for (s in 1L..3000L) { val g = Liars.move(DiceGame(seats = listOf(DiceSeat("a", "A"), DiceSeat("me", "Du")), turn = "a", claim = 54, seed = s)); if (Liars.rank(g.dice) < Liars.rank(g.claim)) { lies++; if (g.sign) liesSeen++ } else { truths++; if (g.sign) truthsSeen++ } }
        assertTrue(liesSeen * 100 / lies in 50..70); assertTrue(truthsSeen * 100 / truths in 8..25) }
}
