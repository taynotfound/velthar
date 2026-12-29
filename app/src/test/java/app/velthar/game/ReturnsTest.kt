package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class ReturnsTest {
    private fun say(t: String) = ChatMessage("assistant", t, time = 0); private fun act(t: String) = ChatMessage("user", t, time = 0)
    private val old = Story(id = "old", title = "Die Brücke von Rabenfurt", messages = listOf(say("Hedda schließt die Zelle."), act("Ich nenne sie beim Namen."), say("Hedda lächelt schief."), say("Torben zählt Münzen."), say("Torben flucht.")), state = GameState(npcs = mapOf("Hedda" to "Kerkermeisterin · will fort", "Torben" to "Zöllner", "Der alte Fährmann" to "schweigt"), relations = mapOf("Hedda" to "schuldet dir einen Gefallen")), ending = Ending("Frei", "Die Brücke gehört wieder dem Tal.", time = 5))
    private fun now(moves: Int, id: String = "new") = Story(id = id, title = "Der Winterpass", state = GameState(location = "Pass"), messages = (1..moves).flatMap { listOf(act("Ich gehe weiter."), say("Schnee.")) }.dropLast(1))
    private fun with(vararg s: Story) = Profile(stories = s.toList())

    @Test fun whoMatteredComesBackOnce() { val s = now(5); val g = Returns.due(s, with(s, old))!!
        assertEquals("Hedda", g.name); assertTrue(Returns.note(g).let { "Kerkermeisterin" in it && "schuldet dir" in it && "lächelt schief" in it })
        assertNull(Returns.of(g, "Niemand da.")); val k = Returns.of(g, "Heddas Laterne schwankt im Schnee.")!!; assertEquals("old", k.story)
        val told = s.copy(messages = s.messages + say("Hedda!").copy(known = k)); assertNull(Returns.due(told, with(told, old)))      // once in a tale
        val third = now(5, "third"); assertEquals("Torben", Returns.due(third, with(third, told, old))!!.name) }                         // and nobody twice
    @Test fun onlyAtTheRightTime() { for (n in listOf(1, 3, 9)) { val s = now(n); assertNull("$n", Returns.due(s, with(s, old))) }; val end = now(5).let { it.copy(state = it.state.copy(act = 3)) }; assertNull(Returns.due(end, with(end, old))) }
    @Test fun notTheDeadNorStrangers() { val s = now(5); fun who(o: Story) = Returns.due(s, with(s, o))?.name
        assertEquals("Torben", who(old.copy(ending = Ending("Aus", "Hedda ist tot.")))); assertNull(who(old.copy(ending = null))); assertNull(who(old.copy(worldId = "neonia"))); assertNull(who(old.copy(learn = "en"))); assertNull(who(old.copy(messages = emptyList(), state = old.state.copy(relations = emptyMap()))))
        val here = s.copy(state = s.state.copy(npcs = mapOf("Hedda" to "x"))); assertEquals("Torben", Returns.due(here, with(here, old))!!.name) }
    @Test fun aCompanionRemembersWhatWasPlayedLast() { val c = Character(id = "y", name = "Erishti"); fun tale(n: Int, played: Long) = Story(id = "t$n", title = "Tale $n", companionIds = listOf("y"), messages = listOf(say("Seite $n.")), lastPlayed = played)
        val p = Profile(characters = listOf(c), stories = listOf(tale(1, 90), tale(2, 10), tale(3, 20), tale(4, 30), old.copy(companionIds = listOf("y"), lastPlayed = 80))); val t = Returns.shared(c, p)
        assertTrue(t, "Tale 1" in t && "Tale 4" in t && "Tale 2" !in t && "Tale 3" !in t && "VORBEI" in t && "gehört wieder dem Tal" in t && t.indexOf("Tale 1") > t.indexOf("Rabenfurt")); assertEquals("", Returns.shared(Character(id = "x", name = "X"), p))
        val s = now(5).copy(companionIds = listOf("y")); assertTrue("Erishti war damals dabei" in Returns.note(Returns.due(s, Profile(characters = listOf(c), stories = listOf(s, old.copy(companionIds = listOf("y"))))))) }
    @Test fun atTheTableTheyKnowWhoWasThere() { val y = Character(id = "y", name = "Erishti"); val u = Character(id = "u", name = "Ulf"); val p = Profile(characters = listOf(y, u), stories = listOf(old.copy(companionIds = listOf("y"), lastPlayed = 80)))
        val t = Returns.atTheTable(listOf(y, u), p); assertTrue(t, "DABEI: Erishti." in t && "VORBEI" in t); assertEquals("", Returns.atTheTable(listOf(u), p))
        assertTrue("DABEI: Erishti." in app.velthar.ai.Prompts.groupSystem(listOf(y, u), p, null)) }
}
