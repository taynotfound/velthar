package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class RetellTest {
    private val roll = Roll("Mut", 3, 1, 12)
    private val s0 = Story(id = "s", companionIds = listOf("p"), options = listOf("Links", "Rechts"), state = GameState(location = "Furt", gold = 9), messages = listOf(ChatMessage("user", "(Starte.)"), ChatMessage("assistant", "Eine Furt.")))
    private val was = Profile(stories = listOf(s0), inventory = listOf("Seil", "Brot"), skills = listOf(SkillProgress("Mut", "velthar", 2, 10), SkillProgress("Kochen", "velthar", 1, 1)), characters = listOf(Character(id = "p", name = "Pim", affection = 10, inventory = listOf("Knochen"))))
    private val now0 = was.copy(inventory = listOf("Seil", "Münze"), skills = listOf(SkillProgress("Mut", "velthar", 2, 14), SkillProgress("Kochen", "velthar", 1, 1), SkillProgress("Takt", "velthar", 1, 2)),
        characters = listOf(was.characters[0].copy(affection = 13, inventory = emptyList(), milestones = listOf("Erster Sprung"))))
    private val s1 = s0.copy(messages = s0.messages + ChatMessage("user", "Links", roll = roll) + ChatMessage("assistant", "Nass.") + ChatMessage("image", "", image = "x.png"), options = listOf("Weiter"), state = GameState(location = "Fluss", gold = 2), turn = Retell.turn(was, now0, s0, "Links", roll))
    private val now = now0.copy(stories = listOf(s1))
    @Test fun oneStepBackUndoesTheTurn() { val p = Retell.undone(now, "s")!!; val s = p.stories[0]
        assertEquals(s0.messages, s.messages); assertEquals(s0.state, s.state); assertEquals(s0.options, s.options); assertEquals(listOf("Seil", "Brot"), p.bag); assertEquals(was.skills, p.skills); assertEquals(was.characters, p.characters); assertNull(s.turn); assertEquals(roll, s.laid.single().roll); assertFalse(Retell.mayRetell(s)); assertNull(Retell.undone(p, "s")) }
    @Test fun whatHappenedSinceStays() { val later = now.copy(inventory = now.bag + "Ring", skills = now.skills.map { if (it.skill == "Mut") it.copy(level = 3) else it }, characters = now.characters.map { it.copy(affection = 20, inventory = listOf("Hut")) }); val p = Retell.undone(later, "s")!!
        assertEquals(setOf("Seil", "Ring", "Brot"), p.bag.toSet()); assertEquals(3, p.skills.first { it.skill == "Mut" }.level); assertEquals(17, p.characters[0].affection); assertEquals(listOf("Hut"), p.characters[0].inventory) }
    @Test fun theNewTellingKnowsTheOld() { val open = s1.copy(messages = s1.messages.map { it.copy(text = it.text.replace("Nass.", "Das Wasser steht dir schnell bis zum Hals."), adult = false) }); Retell.another(open).let { assertTrue("„Das Wasser steht dir …“" in it && "Hals" !in it) }; assertFalse("Wasser" in Retell.another(open.copy(messages = open.messages.map { it.copy(adult = true) })))
        val w = Retell.staged(open.messages.take(3), Retell.another(open)); assertTrue(w.last().text.startsWith("Links") && "stehen fest" in w.last().text); assertEquals(open.messages, Retell.staged(open.messages, " | WIEDERSEHEN: x")); assertTrue("stehen fest" in Retell.another(s1)); assertEquals("", Retell.another(s0)); assertNotEquals(Retell.another(s1), Retell.another(s1, near = true)) }
    @Test fun bothPagesStay() { val before = Retell.all(s1); val back = Retell.undone(now, "s")!!; val sb = back.stories[0]
        val then = back.copy(inventory = back.bag + "Fackel", characters = back.characters.map { it.copy(affection = 5) }); val s2 = sb.copy(messages = sb.messages + ChatMessage("user", "Links", roll = roll) + ChatMessage("assistant", "Trocken."), options = listOf("Zurück"), state = GameState(location = "Ufer"), turn = Retell.turn(back, then, sb, "Links", roll))
        val two = then.copy(stories = listOf(Retell.joined(s2, before))); assertEquals(1, two.stories[0].telling); assertEquals(2, two.stories[0].tellings.size)
        val one = Retell.switched(two, "s", 0)!!; val o = one.stories[0]; assertEquals(s1.messages, o.messages); assertEquals(s1.state, o.state); assertEquals(s1.options, o.options); assertEquals(now.bag.toSet(), one.bag.toSet()); assertEquals(now.skills.toSet(), one.skills.toSet()); assertEquals(now.characters, one.characters)
        val again = Retell.switched(one, "s", 1)!!; assertEquals("Trocken.", again.stories[0].messages.last().text); assertEquals(then.bag.toSet(), again.bag.toSet()); assertEquals(back.skills.toSet(), again.skills.toSet()); assertEquals(5, again.characters[0].affection); assertNull(Retell.switched(again, "s", 1))
        // Taken back, nothing of either is left.
        val gone = Retell.undone(again, "s")!!; assertTrue(gone.stories[0].tellings.isEmpty()); assertEquals(sb.messages, gone.stories[0].messages) }
    @Test fun onlyTheLastTurnAndNothingBeforeTheFirst() { assertTrue(Retell.mayTakeBack(s1)); assertFalse(Retell.mayRetell(s1.copy(messages = s1.messages + ChatMessage("user", "Weiter")))); assertFalse(Retell.mayRetell(s1.copy(ending = Ending()))); assertFalse(Retell.mayRetell(s0))
        val first = s0.copy(turn = Retell.turn(was, was, s0.copy(messages = emptyList()), "(Starte.)", null)); assertTrue(Retell.mayRetell(first)); assertFalse(Retell.mayTakeBack(first)) }
}
