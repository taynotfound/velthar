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
    @Test fun nobodySpeaksForThePlayer() { val names = listOf("Brandt", "Pim"); val raw = "<say who=\"Brandt\">Setz dich.</say><say who=\"Tay\">Gern!</say><say who=\"Spieler\">Danke.</say><say who=\"Pim\">Endlich!</say>"
        assertEquals(names, app.velthar.ai.GroupParser.parse(raw, names, "Brandt", "Tay Marz").lines.map { it.speaker }); assertEquals("a companion called like you still speaks", listOf("Brandt", "Tay", "Pim"), app.velthar.ai.GroupParser.parse(raw, names + "Tay", "Brandt", "Tay").lines.map { it.speaker }) }
    @Test fun anotherEvening() { val now = 1_800_000_000_000L; val m = listOf(ChatMessage("assistant", "Gute Nacht.", speaker = "Pim", time = now - 50 * 3_600_000L)); assertTrue("2 Tage" in Fireside.pause(m, now)); assertEquals("", Fireside.pause(m, now - 49 * 3_600_000L)); assertEquals("", Fireside.pause(emptyList(), now)) }
    @Test fun oneSpeakerInPiecesIsOneBubble() { val r = app.velthar.ai.GroupParser.parse("<say who=\"Brandt\">*schnitzt*</say><say who=\"Brandt\">Nein.</say>\n<say who=\"Pim\">Doch!</say><say who=\"Brandt\">Hm.</say>", listOf("Brandt Asche", "Pim"), "Pim"); assertEquals(listOf("*schnitzt* Nein.", "Doch!", "Hm."), r.lines.map { it.text }) }
    @Test fun whatWasSaidAtTheFireIsKnownTheNextMorning() { val now = 1_800_000_000_000L; val h = 3_600_000L; val y = Character(id = "y", name = "Erishti"); val u = Character(id = "u", name = "Ulf"); val x = Character(id = "x", name = "Pim")
        fun g(at: Long, vararg m: ChatMessage) = GroupChat(id = "g$at", memberIds = listOf("y", "u"), messages = m.map { it.copy(time = at) })
        fun p(vararg g: GroupChat) = Profile(characters = listOf(y, u, x), groups = g.toList())
        val evening = g(now - 24 * h, ChatMessage("user", "Ich habe Angst vor dem Meer."), ChatMessage("assistant", "Vor dem Meer!", speaker = "Ulf"), ChatMessage("assistant", "Lass sie.", speaker = "Erishti"), ChatMessage("user", Fireside.GO_ON))
        val t = Fireside.remembered(y, p(evening), now); assertTrue(t, "gestern" in t && "und Ulf" in t && "Angst vor dem Meer" in t && "Erishti sagte zuletzt: »Lass sie.«" in t && "Ulf: »Vor dem Meer!«" in t && "hört nur zu" !in t)
        assertEquals("not for somebody who wasn't there", "", Fireside.remembered(x, p(evening), now)); assertEquals("long ago", "", Fireside.remembered(y, p(evening), now + 20 * 24 * h)); assertEquals("", Fireside.remembered(y, p(g(now, ChatMessage("user", Fireside.GO_ON))), now))
        assertTrue("the latest evening", "Honig" in Fireside.remembered(y, p(evening, g(now - h, ChatMessage("user", "Ich mag Honig."))), now)) }
}
