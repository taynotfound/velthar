package app.velthar.game

import app.velthar.data.ChatMessage
import org.junit.Assert.*
import org.junit.Test

class OurWordsTest {
    private fun talk(vararg t: String) = t.mapIndexed { i, s -> ChatMessage(if (i % 2 == 0) "user" else "assistant", s, time = 1000L + i) }
    private val goose = talk("Da steht eine Gans vor der Tür. Und ich hab nur einen Löffel dabei.", "*lacht* Wer nimmt bitte einen Löffel mit?", "Ich nehme den Löffel überall hin, Erishti.", "Dann pass auf, dass die Zeit deines Löffels nicht abläuft, Erishti hat Zeit.", "Ich hab Zeit.")
    @Test fun whatBothOfYouSay() { val w = OurWords.of(goose, listOf("Erishti Rabenhain")); assertEquals(listOf("Löffel"), w.map { it.word })
        assertEquals(4, w[0].times); assertTrue(w[0].mine); assertEquals("Und ich hab nur einen Löffel dabei.", w[0].line) }
    @Test fun notWhatOnlyOneSays() = assertTrue(OurWords.of(talk("Ich mag den Regen.", "Aha.", "Ja, den Regen.", "So.", "Immer nur der Regen.")).isEmpty())
    @Test fun notFromAHardHour() = assertTrue(OurWords.of(goose, serious = { "Löffel" in it }).isEmpty())
    @Test fun aLongSentenceIsCut() { val long = "Ich " + "gehe und ".repeat(20) + "sehe den Kompass " + "und gehe ".repeat(20); val w = OurWords.of(talk(long, "Nimm den Kompass.", "Mein Kompass, ja, der Kompass.")).single(); assertTrue(w.line, w.line.length < 190 && "Kompass" in w.line && w.line.startsWith("…")) }
}
