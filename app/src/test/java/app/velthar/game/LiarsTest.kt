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

    // ---- Lückenbüßer (game/Gaps.kt)
    private fun seat(id: String, vararg t: Float, human: Boolean = false) = app.velthar.data.GapSeat(id, id, human, taste = t.toList())
    @Test fun gapsArePlayedToTheEnd() { for (seed in 1L..40L) { val l = Gaps; var g = l.start(listOf(seat("me", human = true), seat("a", 1f, 0f, 0f, 0f, 0f, 0f), seat("b", 0f, 0f, 1f, 0f, 0f, 0f), seat("c")), 1, seed); var n = 0
            while (g.phase != app.velthar.data.GapPhase.OVER && n++ < 200) { val held = g.hands.values.flatten() + g.laid.values; assertEquals("nobody has a card twice", held.size, held.toSet().size); assertTrue(held.all { l.CARDS[it].level <= 1 } && l.GAPS[g.gap].level <= 1); if (g.phase == app.velthar.data.GapPhase.LAY) assertEquals(6, g.hands.getValue("me").size)
                g = when (g.phase) { app.velthar.data.GapPhase.LAY -> l.lay(g, g.hands.getValue("me").first()); app.velthar.data.GapPhase.JUDGE -> if (l.hand(g) != null) l.choose(g, l.table(g).first()) else l.judge(g); else -> l.again(g) } }
            assertEquals(4, l.winner(g)!!.points); assertTrue(n < 200) } }
    @Test fun gapsWithFriendsPassThePhone() { val l = Gaps; var g = (1L..50L).map { l.start(listOf(seat("me", human = true), seat("friend0", human = true), seat("a")), 0, it) }.first { it.judge == "a" }; assertTrue(l.covered(g)); assertEquals("face down nobody plays", g, l.lay(g, g.hands.getValue("me")[0]))
        g = l.lay(g.copy(passed = true), g.hands.getValue("me")[0]); assertEquals("friend0", l.hand(g)!!.id); assertTrue(l.covered(g)); g = l.lay(g.copy(passed = true), g.hands.getValue("friend0")[0]); assertEquals(app.velthar.data.GapPhase.JUDGE, g.phase) }
    @Test fun theJudgeHasTaste() { val l = Gaps; val cute = l.taste(app.velthar.data.Character(id = "x", traits = mapOf("liebevoll" to 10, "fuersorge" to 10))); val dark = l.taste(app.velthar.data.Character(id = "x", traits = mapOf("aggression" to 10))); val c = l.KINDS.indexOf('C'); assertTrue(cute[c] > dark[c] + 0.8f); val d = l.KINDS.indexOf('D'); assertTrue(dark[d] > cute[d] + 0.8f) }
    @Test fun rudeCardsAreForAdults() { val l = Gaps; val f = app.velthar.data.Filters(fsk = 18); assertEquals(1, l.level(app.velthar.data.Profile(filters = f), true)); assertEquals(2, l.level(app.velthar.data.Profile(filters = f, grownUp = 1), true)); assertEquals(1, l.level(app.velthar.data.Profile(filters = f, grownUp = 1), false)); assertEquals(0, l.level(app.velthar.data.Profile(filters = f.copy(fsk = 6)), true))
        for (lv in 0..2) { assertTrue("$lv", l.deck(l.GAPS, lv).size >= 18); assertTrue("$lv", l.deck(l.CARDS, lv).size >= l.MOST * l.HAND + 12) }; assertTrue(l.CARDS.all { it.kind in l.KINDS }); assertEquals(l.CARDS.size, l.CARDS.map { it.text }.toSet().size); assertTrue(l.GAPS.all { "____" in it.text }); assertTrue(l.CARDS.filter { it.kind == 'S' }.none { it.level == 0 }) }
    @Test fun theSentenceReadsWell() { val l = Gaps; val soup = l.CARDS.indices.first { l.CARDS[it].text.startsWith("eine Suppe") }; val ask = l.GAPS.indices.first { "Bürgermeister" in l.GAPS[it].text }; assertEquals("Was hat der Bürgermeister unter seinem Hut versteckt? Eine Suppe, die zurückschaut.", l.whole(ask, soup)); assertTrue("____" in l.whole(ask, null))
        val menu = l.GAPS.indices.first { "Speisekarte" in l.GAPS[it].text }; assertEquals("Neu auf der Speisekarte der Taverne: eine Suppe, die zurückschaut.", l.whole(menu, soup)) }
}
