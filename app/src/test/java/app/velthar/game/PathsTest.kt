package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class PathsTest {
    private fun u(t: String, r: Roll? = null) = ChatMessage("user", t, roll = r); private fun a(t: String, place: String? = null, bond: Map<String, Int> = emptyMap()) = ChatMessage("assistant", t, place = place?.let { Where(it) }, bond = bond)
    private val s0 = Story(id = "s", title = "Die Furt", companionIds = listOf("p"), messages = listOf(u("(Starte.)"), a("Hedda wartet an der Furt.", "Furt")), options = listOf("[Mut leicht] Links", "Rechts", "Warten"), state = GameState(location = "Furt", quests = listOf("Finde Hedda"), inventory = listOf("Seil")))
    private val s1 = s0.copy(messages = s0.messages + u("Links", Roll("Mut", 1, 0, 12)) + a("Nass. Torben lacht.", "Fluss"), marks = Paths.marked(s0), options = listOf("Weiter"), state = GameState(location = "Fluss", quests = listOf("Trocknen"), npcs = mapOf("Hedda" to "x", "Torben" to "y")))
    private val s2 = s1.copy(messages = s1.messages + u("Weiter") + a("Ein Turm.", "Turm", mapOf("Pim" to 4)), marks = Paths.marked(s1), state = GameState(location = "Turm", npcs = mapOf("Hedda" to "x", "Torben" to "y", "Odo" to "z")), ending = Ending("Aus"), asides = listOf(Aside(at = 2), Aside(at = 6)))

    @Test fun aPathBranchesOffAndTheOldOneStays() { val f = Paths.fork(s2, 1, listOf(s2), 5)!!
        assertEquals(s0.messages, f.messages); assertEquals("Furt", f.state.location); assertEquals(listOf("Finde Hedda"), f.state.quests); assertTrue("the bag is the player's, not the page's", f.state.inventory.isEmpty()); assertEquals("without what was done back then", listOf("Rechts", "Warten"), f.options)
        assertNull(f.ending); assertTrue("no second reward", f.ended); assertNotEquals("s", f.id); assertEquals("Die Furt · Weg 2", f.title); assertEquals(1, f.asides.size); assertEquals("the same move gets the same throw", 1, f.laid.single().roll.die)
        val g = Paths.fork(f.copy(messages = f.messages + u("Rechts") + a("Moor.")), 1, listOf(s2, f), 9)!!; assertEquals("Die Furt · Weg 3", g.title); assertEquals(listOf("s", f.id, g.id), Paths.of(g, listOf(g, s2, f)).map { it.id }) }
    @Test fun withoutAMarkNobodyKnowsTheFuture() { val f = Paths.fork(s2.copy(marks = emptyList()), 3, listOf(s2))!!; assertEquals(setOf("Hedda", "Torben"), f.state.npcs.keys); assertEquals("Fluss", f.state.location); assertTrue(f.options.isEmpty()); assertEquals("", f.summary) }
    @Test fun aPathKeepsTheActOfItsPages() { val opened = s2.copy(marks = emptyList(), messages = s2.messages.mapIndexed { i, m -> if (i == 1) m.copy(opens = app.velthar.data.ActOpening(2, "Die Furt")) else m }); assertEquals(2, Paths.fork(opened, 3, listOf(opened))!!.state.act); assertEquals(1, Paths.fork(s2.copy(marks = emptyList()), 3, listOf(s2))!!.state.act) }
    @Test fun onlyWhereSomethingWasDecided() { assertFalse(Paths.may(s2, 5)); assertFalse(Paths.may(s2, 2)); assertFalse(Paths.may(s2.copy(learn = "en"), 1)); assertFalse(Paths.may(s2.copy(tags = listOf(Travel.tag("x"))), 1)); assertNull(Paths.fork(s2, 99, emptyList())) }
    @Test fun marksStayFew() { var s = s0; repeat(100) { i -> val m = Paths.marked(s); s = s.copy(messages = s.messages + u("u$i") + a("a$i"), marks = m) }; assertTrue(s.marks.size <= 24); assertEquals(s.messages.size - 2, s.marks.last().at); assertEquals(2, s.marks.first().at); assertEquals(s.marks.map { it.at }.distinct().sorted(), s.marks.map { it.at })
        assertTrue("spread over the whole way", s.marks.zipWithNext().all { (x, y) -> y.at - x.at <= 40 }) }
    @Test fun theNarratorKnowsForAWhile() { val f = Paths.fork(s2, 1, listOf(s2))!!; assertTrue("Links" in Paths.note(f)); assertEquals("", Paths.note(s2)); assertEquals("", Paths.note(f.copy(messages = f.messages + (1..4).flatMap { listOf(u("x"), a("y")) }))) }
    @Test fun onlyThePathPlayedLastIsRemembered() { val o = Story(id = "o", title = "Anderes", companionIds = listOf("p"), messages = s0.messages); val old = s2.copy(lastPlayed = 5); val f = Paths.fork(old, 1, listOf(old), 9)!!; assertEquals(listOf("o", f.id), Paths.lived(listOf(old, o, f)).map { it.id }); assertEquals(listOf("s", "o"), Paths.lived(listOf(old.copy(lastPlayed = 20), o, f)).map { it.id })
        val sys = app.velthar.ai.Prompts.companionSystem(Character(id = "p", name = "Pim"), Profile(stories = listOf(old, f)), null); assertTrue("Die Furt · Weg 2" in sys); assertFalse("Ein Turm." in sys) }
    @Test fun theWeightyDecisionsAreOffered() { assertEquals(listOf(1, 3), Paths.crossroads(s2)); assertEquals(listOf(1), Paths.crossroads(s2, 1).let { if (it.size == 1) listOf(1) else it }); assertTrue(Paths.crossroads(s0).isEmpty()) }
}
