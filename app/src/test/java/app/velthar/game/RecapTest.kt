package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class RecapTest {
    private fun u(t: String, r: Roll? = null) = ChatMessage("user", t, roll = r)
    private fun a(t: String, place: String = "") = ChatMessage("assistant", t, place = if (place.isEmpty()) null else Where(place))
    private val s = Story(messages = listOf(u("(Starte die erste Szene.)"), a("Nebel.", "Furt, am Zoll"), u("Ich verspreche Hedda, ihren Sohn zu finden.", Roll("Diplomatie", 20, 3, 12)), a("Sie nickt."), u("Ich gehe weiter."), a("Regen.", "Alte Mühle"), u("Ich sehe mich um."), a("Staub."),
        u("Ich stehle den Schlüssel.", Roll("Heimlichkeit", 1, 0, 12)), a("Ein Hund bellt."), u("Ich renne."), a("Du rennst. Hinter dir fällt eine Tür ins Schloss. »Bleib stehen!«, ruft jemand.")), state = GameState(threads = listOf("Wo ist der Sohn?")), lastPlayed = 0)

    @Test fun whatMatteredAndWhereItStopped() { val r = Recap.of(s); assertEquals(listOf("Ich verspreche Hedda, ihren Sohn zu finden.", "Ich stehle den Schlüssel.", "Ich renne."), r.moments.map { it.did })
        assertEquals(listOf("Furt", "Alte Mühle", "Alte Mühle"), r.moments.map { it.place }); assertEquals(Checks.End.FUMBLE, r.moments[1].end); assertTrue(r.last.endsWith("»Bleib stehen!«, ruft jemand.")); assertEquals("Wo ist der Sohn?", r.open); assertEquals("Ich renne.", s.messages[r.moments.last().page].text) }
    @Test fun onlyAfterABreak() { assertTrue(Recap.due(s)); assertFalse(Recap.due(s, now = Recap.AWAY / 2)); assertFalse(Recap.due(s.copy(ending = Ending("E")))); assertFalse(Recap.due(s.copy(messages = s.messages.take(2)))) }
    @Test fun withFriendsYourOwnLastLineCounts() { fun m(n: Int, who: String, at: Long) = app.velthar.ai.Multiplayer.Msg(n, who, if (who.isEmpty()) "narrator" else "player", "x", at)
        val h = 3_600_000L
        val l = listOf(m(1, "", 0), m(2, "tay", 0), m(3, "", 0), m(4, "david", 20 * h)); assertTrue(Recap.due(l, "tay", 21 * h)); assertFalse(Recap.due(l, "david", 21 * h)); assertFalse(Recap.due(l, "juna", 21 * h)); assertFalse(Recap.due(l.take(2), "tay", 21 * h)) }
    @Test fun wholeSentencesOnly() { assertEquals("Kurz.", Recap.closing("Lang ".repeat(60).trim() + ". Kurz.")); assertEquals("", Recap.closing("")); assertTrue(Recap.closing("Wort ".repeat(200)).startsWith("… ")) }
    @Test fun anEmptyStoryIsNoTrouble() { assertEquals(Recap.Told(emptyList(), "", ""), Recap.of(Story())) }
}
