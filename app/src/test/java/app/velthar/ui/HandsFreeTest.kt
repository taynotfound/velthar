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
    @Test fun itEndsWhenYouDo() { for (t in listOf(null, " ", "Stopp", "stop.", "Schluss!", "Tschüss", "Sto", "Tschü", "Tschüß bis morgen")) { val h = HandsFree(); h.listen(); h.heard(t, 1L, say); assertFalse("$t", h.on) }; assertTrue(sent.isEmpty())
        val h = HandsFree(); h.listen(); h.heard("Stopp den Wagen!", 1L, say); assertTrue("a sentence is not the end", h.on); h.wait(6f, last = 1L); assertFalse("no answer came", h.on)
        val full = HandsFree(); full.listen(); full.heard("Hallo", 1L) { false }; assertFalse("nothing left to send", full.on) }
    /** Velthar's own ear: when a turn begins and when it is over. */
    @Test fun theEarWaitsForYou() { fun ends(vararg parts: Pair<Float, Float>): Pair<app.velthar.ai.Ear.Turn.Say, Float> { val turn = app.velthar.ai.Ear.Turn(); var t = 0f; val dt = 0.032f
            for ((p, sec) in parts) repeat((sec / dt).toInt()) { t += dt; val s = turn.feed(p, dt); if (s == app.velthar.ai.Ear.Turn.Say.DONE || s == app.velthar.ai.Ear.Turn.Say.NOBODY) return s to t }; return app.velthar.ai.Ear.Turn.Say.GOES_ON to t }
        assertEquals("nobody there", app.velthar.ai.Ear.Turn.Say.NOBODY, ends(0f to 30f).first); assertEquals("a door slams", app.velthar.ai.Ear.Turn.Say.NOBODY, ends(0f to 2f, 0.9f to 0.07f, 0f to 30f).first)
        val short = ends(0f to 3f, 0.9f to 1f, 0f to 10f); assertEquals(app.velthar.ai.Ear.Turn.Say.DONE, short.first); assertEquals(5.1f, short.second, 0.15f)
        assertEquals("a breath in between is not the end", app.velthar.ai.Ear.Turn.Say.GOES_ON, ends(0.9f to 5f, 0f to 1.3f, 0.9f to 2f).first); assertEquals("nobody talks for ever", 60f, ends(0.9f to 90f).second, 0.2f) }
    @Test fun whatWasHeardIsWrittenWell() { assertEquals("Tschüß, bis morgen", app.velthar.ai.Ear.tidy(" tschüß , bis  morgen ")); assertEquals("", app.velthar.ai.Ear.tidy(" "))
        val s = app.velthar.ai.Ear.Sound(); val w = app.velthar.ai.Ear.WINDOW; repeat(100) { i -> s.add(FloatArray(w) { i.toFloat() }, false) }; repeat(400) { i -> s.add(FloatArray(w) { 100f + i }, true) }; val a = s.take()
        assertEquals("half a second before the first word", w * (16 + 400), a.size); assertEquals(84f, a[0], 0f); assertEquals(99f, a[w * 16 - 1], 0f); assertEquals(100f, a[w * 16], 0f); assertEquals(499f, a.last(), 0f) }
    @Test fun aSilentAnswerDoesNotHangIt() { val h = HandsFree(); h.tell(); assertEquals(1, h.wait(0.2f, last = 1L)); h.wait(HandsFree.WAIT_FOR_VOICE + 1f, last = 1L); assertEquals(HandsFree.At.LISTEN, h.at) }
    @Test fun numbersAreMoves() { for ((t, n) in listOf("zwei" to 1, "Die zweite." to 1, "Option 3" to 2, "eins" to 0, "ich nehme die erste" to 0, "two" to 1, "the second one" to 1, "one" to 0)) assertEquals(t, n, HandsFree.choice(t, 3))
        for (t in listOf("vier", "Ich gehe zwei Schritte zurück", "Hallo", "")) assertNull(t, HandsFree.choice(t, 3)); assertEquals("", HandsFree.offers(emptyList())); assertTrue(HandsFree.offers(listOf("Ich klopfe.", "Ich warte")).endsWith("Ich klopfe. Zwei: Ich warte.")) }
}
