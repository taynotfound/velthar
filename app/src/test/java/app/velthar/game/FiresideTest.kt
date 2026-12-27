package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class FiresideTest {
    @Test fun othersEveryEveningAndNoneTwice() { val g = GroupChat(id = "g"); val a = Fireside.offered(g, 5); assertEquals(5, a.distinct().size); assertNotEquals(a, Fireside.offered(g, 6)); assertEquals(a, Fireside.offered(g, 5))
        val played = g.copy(messages = listOf(ChatMessage("user", a[0].say))); assertFalse(a[0] in (0L..9L).flatMap { Fireside.offered(played, it) }); assertTrue(Fireside.offered(g.copy(id = "zz"), -3).isNotEmpty())
        assertTrue(Fireside.offered(g.copy(messages = Fireside.ROUNDS.map { ChatMessage("user", it.say) }), 1).isEmpty()) }
    @Test fun aRiddleStaysTheSameUntilItIsOver() { val ask = ChatMessage("user", Fireside.ROUNDS.first { it.emoji == "🧩" }.say, time = 7_000); val m = listOf(ask, ChatMessage("assistant", "Es fällt …"), ChatMessage("user", "Ein Fisch?", time = 99_000)); assertEquals(Fireside.riddle(listOf(ask)), Fireside.riddle(m)); assertTrue(Fireside.riddle(m)!!.answer in Fireside.note(m))
        val won = m + ChatMessage("user", "Na klar, " + Fireside.riddle(m)!!.answer.uppercase() + "!"); assertTrue("GELÖST" in Fireside.note(won)); assertEquals("", Fireside.note(won + ChatMessage("user", "Danke!"))); assertFalse("GELÖST" in Fireside.note(m))
        assertEquals("", Fireside.note(m + List(7) { ChatMessage("user", "Hm") })); assertEquals("", Fireside.note(m.drop(1))) }
    @Test fun oneSpeakerInPiecesIsOneBubble() { val r = app.velthar.ai.GroupParser.parse("<say who=\"Brann\">*schnitzt*</say><say who=\"Brann\">Nein.</say>\n<say who=\"Pim\">Doch!</say><say who=\"Brann\">Hm.</say>", listOf("Brann Asche", "Pim"), "Pim"); assertEquals(listOf("*schnitzt* Nein.", "Doch!", "Hm."), r.lines.map { it.text }) }
}
