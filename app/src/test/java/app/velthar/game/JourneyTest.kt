package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class JourneyTest {
    private fun told(vararg p: String?) = Story(title = "x", messages = p.flatMap { listOf(ChatMessage("user", "weiter"), ChatMessage("assistant", "…", place = it?.let { n -> Where(n) })) })
    @Test fun everyPlaceOnceAndTheWayBetween() { val r = Journey.of(told("Taverne", null, "Im Hafen, Pier 3", "Hafen, vor der Laterne", "Die Höhle", "Hafen"))
        assertEquals(listOf("Taverne", "Im Hafen", "Die Höhle"), r.stops.map { Journey.name(it.where) }); assertEquals(listOf(0 to 1, 1 to 2, 2 to 1), r.steps); assertEquals("back at the harbour", 1, r.now); assertEquals(5, r.stops[1].page) }
    @Test fun aShorterNameIsTheSamePlace() { val same = { a: String, b: String -> Journey.same(Where(a), Where(b)) }; assertTrue(same("Brückengasthaus »Zum Lauschenden Pfeiler«, Schankraum", "Schankraum des Brückengasthauses „Zum Lauschenden Pfeiler“")); assertTrue(same("Hafen", "Hafen von Graufurt")); assertTrue(same("Der Hafen Schwarzwasser, Kai", "Im Hafen, Pier 3")); assertFalse(same("Brücke", "Gasthaus an der Brücke")); assertFalse(same("Hafen von Graufurt", "Hafen von Rabenfurt")); assertFalse(same("Höhle", "Hafen"))
        assertEquals("", Journey.known(told(null))); assertTrue(Journey.known(told("Taverne, Schankraum", "Hafen")).endsWith("): Taverne, Schankraum; Hafen")) }
    @Test fun aHeadingOnlyWhereThePlaceIsNew() { val s = told("Taverne", "Taverne", "Hafen, Pier 3", "Hafen", "Taverne"); assertEquals(listOf("Hafen, Pier 3", "Taverne"), s.messages.mapNotNull { Journey.arrivals(s)[it]?.place }) }
    @Test fun aLongWayKeepsItsEndAndWhereYouAre() { val r = Journey.last(Journey.of(told(*(1..20).map { "Ort $it" }.toTypedArray(), "Ort 2")), 12)
        assertEquals(12, r.stops.size); assertEquals("Ort 2", r.stops[r.now].where.place); assertEquals("Ort 20", r.stops.last().where.place); assertTrue(r.steps.all { it.first in r.stops.indices && it.second in r.stops.indices }) }
    @Test fun aClockThatStandsStillIsNudged() { val at = { t: String -> ChatMessage("assistant", "…", place = Where("Taverne", t)) }; val s = Story(title = "x", messages = listOf(at("20:00"), at("22:04"), at("22:04")), state = GameState(time = "22:04"))
        assertTrue(Journey.clock(s).contains("2 Runden auf »22:04«")); assertEquals("", Journey.clock(s.copy(messages = s.messages.take(2)))); assertTrue("no hour yet", Journey.clock(Story(title = "y")).contains("Noch keine Zeit")) }
    @Test fun nothingKnownNothingDrawn() { val r = Journey.of(told(null, null)); assertTrue(r.stops.isEmpty()); assertEquals(-1, r.now) }
    @Test fun aTaleMovesOn() { fun s(n: Int, act: Int, open: Int = 0) = app.velthar.data.Story(state = app.velthar.data.GameState(act = act, threads = List(open) { "Frage $it?" }), messages = List(n) { app.velthar.data.ChatMessage("user", "Ich gehe.") })
        org.junit.Assert.assertEquals("", Journey.pace(s(4, 1, 2))); org.junit.Assert.assertTrue("\"act\": 2" in Journey.pace(s(8, 1))); org.junit.Assert.assertTrue("\"act\": 3" in Journey.pace(s(18, 2))); org.junit.Assert.assertEquals("", Journey.pace(s(10, 2))); org.junit.Assert.assertEquals("", Journey.pace(s(30, 3))); org.junit.Assert.assertTrue("Frage 0?" in Journey.pace(s(2, 1, 4))) }
}
