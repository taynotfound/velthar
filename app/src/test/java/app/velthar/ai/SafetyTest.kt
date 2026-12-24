package app.velthar.ai

import app.velthar.data.Character
import app.velthar.data.ChatMessage
import app.velthar.game.Life
import org.junit.Assert.*
import org.junit.Test

/** Traffic light, safeword, and a map that knows you're on a ship together. */
class SafetyTest {
    @Test fun trafficLightAndSafeword() {
        assertEquals(3, Prompts.signal("🔴"))
        assertEquals(3, Prompts.signal("Rot!"))
        assertEquals(2, Prompts.signal("gelb"))
        assertEquals(1, Prompts.signal("🟢"))
        assertEquals(0, Prompts.signal("Ich trage ein rotes Kleid"))      // only the bare word counts
        assertEquals(3, Prompts.signal("warte, Ananas, bitte", "Ananas"))  // the own word works mid-sentence
        assertEquals(0, Prompts.signal("Ananassaft", "Ananas"))
    }

    @Test fun theModelReadsTheOwnWordAsAStop() {
        val sent = listOf(ChatMessage("user", "Warte, ananas, bitte"), ChatMessage("assistant", "Ananas?"), ChatMessage("user", "Ananassaft"))
        assertEquals(listOf("Warte, 🔴 STOPP, bitte", "Ananas?", "Ananassaft"), Prompts.plainStops(sent, " Ananas ").map { it.text })
        assertEquals("a word with regex signs", "🔴 STOPP", Prompts.plainStops(listOf(ChatMessage("user", "stop(now)\$1")), "stop(now)\$1").first().text)
        assertSame(sent, Prompts.plainStops(sent, ""))
    }

    @Test fun redStopsEverything() {
        val n = Prompts.safetyNote("🔴")
        assertTrue(n.contains("SOFORT"))
        assertTrue(n.contains("Vorrang"))
        assertTrue(Prompts.safetyNote("gelb").contains("Stufe zurück"))
        assertEquals("", Prompts.safetyNote("hallo"))
    }

    @Test fun aSharedSceneHoldsTheDayPlan() {
        val now = System.currentTimeMillis()
        val ys = Character(name = "Ysolde", scene = "auf dem Schiff", sceneAt = now - 2 * 3_600_000L)
        assertTrue(Life.inScene(ys, now))
        assertFalse(Life.inScene(ys.copy(sceneAt = now - 13 * 3_600_000L), now))
        val p = Life.pause(ys, now - 2 * 3_600_000L, now)
        assertTrue(p.note.contains("auf dem Schiff"))
        assertNull(p.now)
        assertTrue(Prompts.selfReminder(ys).contains("auf dem Schiff"))
        // An adventure shows on the map but doesn't follow you into the private chat.
        assertFalse(Life.pause(ys.copy(scene = "in »Jahrmarkt« · am Kai"), now - 2 * 3_600_000L, now).note.contains("Jahrmarkt"))
    }

    @Test fun replyCanMoveOrEndTheScene() {
        assertEquals("an Deck", OutputParser.parse("<thoughts>x</thoughts>*geht hoch* Komm. <where>an Deck</where>").where)
        assertFalse(OutputParser.parse("<thoughts>x</thoughts>Komm. <where>an Deck</where>").text.contains("where"))
    }
}
