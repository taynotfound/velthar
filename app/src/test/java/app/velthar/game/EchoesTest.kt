package app.velthar.game

import app.velthar.ai.OutputParser
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class EchoesTest {
    private fun tale(n: Int) = Story(messages = (0 until n).flatMap { i -> listOf(ChatMessage("user", if (i == 0) "(Starte die erste Szene.)" else if (i == 2) "Ich lasse den Dieb laufen." else "Ich sehe mich um."), ChatMessage("assistant", "Seite $i.", place = Where("Markt $i"))) })
    private fun asked(s: Story) = s.copy(messages = s.messages + ChatMessage("user", "Ich gehe weiter."))
    @Test fun notTooEarly() { assertNull(Echoes.due(asked(tale(5)))); assertEquals("", Echoes.note(asked(tale(5)))) }
    @Test fun theWeightyMoveReturns() { val s = asked(tale(10)); assertEquals(4, Echoes.due(s)); val n = Echoes.note(s); assertTrue(n, "Ich lasse den Dieb laufen." in n && "Markt 2" in n && "Vor 9 Zügen" in n) }
    @Test fun smallThingsDoNot() = assertNull(Echoes.due(asked(tale(10).let { t -> t.copy(messages = t.messages.map { if (it.role == "user") it.copy(text = "Ich sehe mich um.") else it }) })))
    @Test fun onceIsEnough() { val s = asked(tale(10)); val e = Echoes.of(s, "Der Dieb steht wieder da")!!; assertEquals(4, Echoes.page(s, e)); val on = s.copy(messages = s.messages + ChatMessage("assistant", "Er grinst.", echo = e) + (1..10).flatMap { listOf(ChatMessage("user", "Ich sehe mich um."), ChatMessage("assistant", "Gut.")) }); assertNull(Echoes.due(asked(on))); assertNull(Echoes.page(s.copy(messages = s.messages.drop(1)), e)) }
    @Test fun withoutTheTagNothingIsClaimed() = assertNull(Echoes.of(asked(tale(10)), null))
    @Test fun lessonsAndVisitsStayAsTheyAre() { assertNull(Echoes.due(asked(tale(10)).copy(learn = "Italienisch"))); assertNull(Echoes.due(asked(tale(10)).copy(tags = listOf(Travel.tag("dorf"))))) }
    @Test fun theTagIsRead() { val p = OutputParser.parse("Der Dieb nickt dir zu.\n\n<echo>der Dieb zahlt zurück</echo>\nOPTION: Ich nicke.\nOPTION: Ich gehe.\nOPTION: Ich frage ihn.", GameState()); assertEquals("der Dieb zahlt zurück", p.echo); assertEquals("Der Dieb nickt dir zu.", p.text); assertEquals(3, p.options.size)
        val open = OutputParser.parse("Er nickt.\n<echo>der Dieb\nOPTION: Ich nicke.", GameState()); assertNull(open.echo); assertEquals("Er nickt.", open.text) }
    @Test fun withFriendsAnOldDeedReturns() { val mp = app.velthar.ai.Multiplayer; val room = app.velthar.ai.Multiplayer.Room("r", "adventure", "Der Fluss", members = listOf(app.velthar.ai.Multiplayer.Member("ben", "Ben")))
        fun msgs(n: Int) = (0 until n).flatMap { i -> listOf(app.velthar.ai.Multiplayer.Msg(i * 2 + 1, "ben", text = if (i == 1) "Ich lasse die Fährfrau gehen." else "Ich sehe mich um."), app.velthar.ai.Multiplayer.Msg(i * 2 + 2, "", "narrator", "Seite $i.")) }
        assertEquals("", Echoes.together(room, msgs(7))); assertTrue(Echoes.together(room, msgs(8)).let { "Ben did this" in it && "Fährfrau" in it }); assertEquals("", Echoes.together(room, msgs(9))); assertEquals("", Echoes.together(room, msgs(8).map { if (it.seq == 3) it.copy(removed = true) else it })) }
}
