package app.velthar.game

import app.velthar.ai.OutputParser
import app.velthar.data.ChatMessage
import org.junit.Assert.*
import org.junit.Test

class ReactsTest {
    @Test fun oneEmojiOrNothing() { assertEquals("😂", Reacts.clean(" 😂😂 ")); assertEquals("❤️", Reacts.clean("❤️")); assertNull(Reacts.clean("lacht")); assertNull(Reacts.clean("")); assertNull(Reacts.clean("...")); assertNull(Reacts.clean("😂 haha")) }
    @Test fun theTagNeverShows() { val p = OutputParser.parse("<thoughts>Frech.</thoughts>Na warte.\n<react>👀</react>\n<ideas>Was denn?|Ich war's nicht.</ideas>"); assertEquals("👀", p.react); assertEquals("Na warte.", p.text)
        assertEquals("Hm.", OutputParser.parse("<thoughts>x</thoughts>Hm.\n<react>😂").text); assertNull(OutputParser.parse("Hm. <react>lacht laut</react>").react) }
    @Test fun aMarkIsNoticedOnce() { val a = ChatMessage("assistant", "*lacht* Kein Herz.", time = 10); val m = listOf(a.copy(mark = "😂", markedAt = 20), ChatMessage("user", "Doch.", time = 30)); assertTrue("„Kein Herz.“ ein 😂" in Reacts.note(m)); assertFalse("NEUE REAKTION" in Reacts.note(m + ChatMessage("assistant", "Nein.", time = 40))); assertEquals("", Reacts.note(listOf(ChatMessage("user", "Hi")))) }
    @Test fun aQuoteGoesAlong() { assertEquals("Kein Herz.", Reacts.quoteOf(ChatMessage("assistant", "*klappt zu* Kein Herz."))); assertEquals("nickt", Reacts.quoteOf(ChatMessage("assistant", "*nickt*"))); assertTrue(Reacts.quoteOf(ChatMessage("assistant", "wort ".repeat(80))).length <= 163)
        val t = ChatMessage("user", "Doch!", quote = "Kein Herz.").told(); assertEquals("[Antwort auf „Kein Herz.“] Doch!", t.text); assertNull(t.quote); assertTrue("FOTO" in ChatMessage("user", "Da", quote = "x", photo = "p").told().text) }
}
