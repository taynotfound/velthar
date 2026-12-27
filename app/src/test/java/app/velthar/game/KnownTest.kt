package app.velthar.game

import app.velthar.data.ChatMessage
import app.velthar.data.GameState
import app.velthar.data.Story
import org.junit.Assert.*
import org.junit.Test

class KnownTest {
    private fun who(id: String, name: String) = Local(id, name, "", "", "")
    private fun story(vararg told: String) = Story(title = "x", messages = told.map { ChatMessage("assistant", it) }, state = GameState(quests = listOf("alt", "neu")))

    @Test fun onlyWhoAppearedKnowsYou() {
        val all = listOf(who("a", "Lomo Schwarzhand"), who("b", "Siga Nebelfuß"), who("c", "Mal Birkenfuß"), who("d", "Siga Haselbiss"))
        assertEquals(setOf("a", "b"), Known.people(story("Lomos Stand ist leer. Siga Nebelfuß lauscht. Er malt."), all))   // "malt" is not Mal, the other Siga was not there
        assertEquals(emptySet<String>(), Known.people(null, all)); assertEquals(listOf("neu", "alt"), Known.open(story("x"))); assertNull(Known.last(story("Nichts."), all[0]))
    }
    @Test fun theLastSentencesAboutThem() {
        assertEquals("Lomo nickt. „Bis morgen.“", Known.last(story("Früher war Lomo hier.", "Es regnet. *Lomo* nickt. „Bis morgen.“ Die Glocke läutet."), who("a", "Lomo Schwarzhand")))
        assertTrue(Known.last(story("Lomo " + "geht weiter und ".repeat(40) + "Ende."), who("a", "Lomo Schwarzhand"))!!.length <= 220)
    }
}
