package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class LawsTest {
    private fun sunday(time: String, vararg m: ChatMessage) = Story(id = "s", title = "Sankt Immer", worldId = "schleife", state = GameState(time = time), messages = m.toList())
    @Test fun theDayBeginsAgainWhenTheClockJumpsBack() {
        assertEquals(1300, Laws.minutes("Sonntag, 21:40")); assertNull(Laws.minutes("spät am Abend"))
        val o = Laws.opening(sunday("Sonntag, 23:58"), null, "Sonntag, 07:00"); assertEquals(ActOpening(0, sunday = 2), o)
        assertEquals("the third one after the second", 3, Laws.opening(sunday("Sonntag, 23:10", ChatMessage("assistant", "Glocken.", opens = o)), null, "Sonntag, 7:05")!!.sunday)
        assertNull("time goes on", Laws.opening(sunday("Sonntag, 07:00"), null, "Sonntag, 09:10")); assertNull("only a little back", Laws.opening(sunday("Sonntag, 09:20"), null, "Sonntag, 09:00"))
        assertNull("elsewhere a new day is a new day", Laws.opening(sunday("Tag 1, 23:58").copy(worldId = "velthar"), null, "Tag 2, 07:00"))
        val both = Laws.opening(sunday("Sonntag, 23:58"), ActOpening(2, "Das Versprechen"), "Sonntag, 07:00")!!; assertEquals(2, both.act); assertEquals(2, both.sunday) }
    @Test fun theNarratorHearsTheLaw() {
        assertTrue(Laws.note(sunday("Sonntag, 08:10"), "Ich gehe los.").contains("Korb Äpfel")); assertTrue(Laws.note(sunday("Sonntag, 23:58"), "x").contains("07:00")); assertTrue(Laws.note(sunday(""), "x").contains("Glocken"))
        val w = Story(id = "w", title = "W", worldId = "wahrstadt"); assertTrue(Laws.note(w, "Ich sage: „Ich war es nicht.“").contains("rutscht")); assertFalse(Laws.note(w, "Ich gehe zum Markt.").contains("rutscht"))
        val l = Story(id = "l", title = "L", worldId = "liedmark"); assertTrue(Laws.note(l, "x").contains("♪")); assertTrue(Laws.note(l.copy(messages = listOf(ChatMessage("assistant", "♪ Ach, mein Herz"))), "y").contains("Eben wurde gesungen"))
        assertEquals("", Laws.note(Story(id = "v", title = "V"), "Ich sage nichts.")); assertTrue(Laws.whisper(w).contains("nicht lügen")); assertTrue(Laws.whisper(l).contains("♪")); assertEquals("", Laws.whisper(Story(id = "v", title = "V"))); assertEquals("no riddles in a lesson", "", Laws.note(l.copy(learn = "Spanisch"), "x")) }
}
