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
    @Test fun theNewTellingKnowsTheOld() { assertTrue("Nass." in Retell.another(s1)); assertEquals("", Retell.another(s0)) }
    @Test fun onlyTheLastTurnAndNothingBeforeTheFirst() { assertTrue(Retell.mayTakeBack(s1)); assertFalse(Retell.mayRetell(s1.copy(messages = s1.messages + ChatMessage("user", "Weiter")))); assertFalse(Retell.mayRetell(s1.copy(ending = Ending()))); assertFalse(Retell.mayRetell(s0))
        val first = s0.copy(turn = Retell.turn(was, was, s0.copy(messages = emptyList()), "(Starte.)", null)); assertTrue(Retell.mayRetell(first)); assertFalse(Retell.mayTakeBack(first)) }
}
