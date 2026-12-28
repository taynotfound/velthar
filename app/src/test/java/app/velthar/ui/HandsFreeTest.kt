package app.velthar.ui

import org.junit.Assert.*
import org.junit.Test

class HandsFreeTest {
    private val sent = mutableListOf<String>(); private val say = { t: String -> sent.add(t) }
    private fun HandsFree.wait(sec: Float, busy: Boolean = false, last: Long? = null, speaking: Boolean = false): Int = (0 until (sec / 0.15f).toInt()).count { tick(0.15f, busy, last, speaking) }

    @Test fun theTurnsGoRound() { val h = HandsFree(); h.listen(); assertEquals(1, h.round)
        h.heard("Wie geht es dir?", 5L, say); assertEquals(HandsFree.At.WAIT, h.at); assertEquals(listOf("Wie geht es dir?"), sent)
        assertEquals("a long think is no failure", 0, h.wait(30f, busy = true, last = 5L)); assertEquals(1, h.wait(0.2f, last = 9L)); assertEquals(HandsFree.At.SPEAK, h.at)
        assertEquals("the voice may take a moment", 0, h.wait(3f, last = 9L)); assertEquals(HandsFree.At.SPEAK, h.at); h.wait(6f, last = 9L, speaking = true); assertEquals(HandsFree.At.SPEAK, h.at)
        h.wait(0.7f, last = 9L); assertEquals(HandsFree.At.LISTEN, h.at); assertEquals(2, h.round) }
    @Test fun itEndsWhenYouDo() { for (t in listOf(null, " ", "Stopp", "stop.", "Schluss!", "Tschüss")) { val h = HandsFree(); h.listen(); h.heard(t, 1L, say); assertFalse("$t", h.on) }; assertTrue(sent.isEmpty())
        val h = HandsFree(); h.listen(); h.heard("Stopp den Wagen!", 1L, say); assertTrue("a sentence is not the end", h.on); h.wait(6f, last = 1L); assertFalse("no answer came", h.on)
        val full = HandsFree(); full.listen(); full.heard("Hallo", 1L) { false }; assertFalse("nothing left to send", full.on) }
    @Test fun aSilentAnswerDoesNotHangIt() { val h = HandsFree(); h.tell(); assertEquals(1, h.wait(0.2f, last = 1L)); h.wait(HandsFree.WAIT_FOR_VOICE + 1f, last = 1L); assertEquals(HandsFree.At.LISTEN, h.at) }
    @Test fun numbersAreMoves() { for ((t, n) in listOf("zwei" to 1, "Die zweite." to 1, "Option 3" to 2, "eins" to 0, "ich nehme die erste" to 0, "two" to 1, "the second one" to 1, "one" to 0)) assertEquals(t, n, HandsFree.choice(t, 3))
        for (t in listOf("vier", "Ich gehe zwei Schritte zurück", "Hallo", "")) assertNull(t, HandsFree.choice(t, 3)); assertEquals("", HandsFree.offers(emptyList())); assertTrue(HandsFree.offers(listOf("Ich klopfe.", "Ich warte")).endsWith("Ich klopfe. Zwei: Ich warte.")) }
}
