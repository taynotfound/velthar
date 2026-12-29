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
    @Test fun insideOneBigPlaceTheRoomsAreTheRoad() { val r = Journey.drawn(told("Krone, im Boot", "Krone, Torhalle", "Krone, Schatzkammer", "Krone, Torhalle")); assertTrue(r.inside); assertEquals(listOf("Im Boot", "Torhalle", "Schatzkammer"), r.stops.map { r.name(it) }); assertEquals(1, r.now); assertTrue(Journey.last(r, 2).inside)
        val far = Journey.drawn(told("Hafen, Pier 3", "Wald", "Höhle, Eingang", "Höhle, See")); assertEquals(false, far.inside); assertEquals(listOf("Hafen", "Wald", "Höhle"), far.stops.map { far.name(it) }); assertEquals(1, Journey.drawn(told("Hafen", "Hafen, Pier 3")).stops.size) }
    @Test fun nothingKnownNothingDrawn() { val r = Journey.of(told(null, null)); assertTrue(r.stops.isEmpty()); assertEquals(-1, r.now) }
    @Test fun aTaleMovesOn() { fun s(n: Int, act: Int, open: Int = 0) = app.velthar.data.Story(state = app.velthar.data.GameState(act = act, threads = List(open) { "Frage $it?" }), messages = List(n) { app.velthar.data.ChatMessage("user", "Ich gehe.") })
        org.junit.Assert.assertEquals("", Journey.pace(s(4, 1, 2))); org.junit.Assert.assertTrue("\"act\": 2" in Journey.pace(s(8, 1))); org.junit.Assert.assertTrue("\"act\": 3" in Journey.pace(s(18, 2))); org.junit.Assert.assertEquals("", Journey.pace(s(10, 2))); org.junit.Assert.assertEquals("", Journey.pace(s(30, 3))); org.junit.Assert.assertTrue("Frage 0?" in Journey.pace(s(2, 1, 4))) }
    @Test fun theLastActAnswersOneQuestionAPage() { fun s(open: Int, act: Int = 3) = Story(state = GameState(act = act, threads = List(open) { "Frage $it?" }), messages = List(4) { ChatMessage("user", "Ich gehe.") })
        for (n in 1..3) assertTrue("ERNTE" in Journey.pace(s(n)) && "»Frage 0?«" in Journey.pace(s(n))); assertEquals("", Journey.pace(s(0))); assertEquals("", Journey.pace(s(3, 2))); assertTrue("ERNTE" !in Journey.pace(s(4)) && "»Frage 0?«" in Journey.pace(s(4))) }
    @Test fun aTaleDoesNotStandStill() {
        fun s(places: List<String>, words: Int = 60, act: Int = 1) = Story(title = "x", state = GameState(act = act), messages = places.flatMap { listOf(ChatMessage("user", "Ich gehe."), ChatMessage("assistant", List(words) { "Wort" }.joinToString(" "), place = Where(it, "Tag 1, 21:00", ""))) })
        val steg = List(5) { "Steg, am Wasser" }; org.junit.Assert.assertEquals(5, Journey.lingering(s(steg))); org.junit.Assert.assertEquals(1, Journey.lingering(s(steg + "Turm"))); org.junit.Assert.assertEquals("another corner of it", 1, Journey.lingering(s(steg + "Steg, unter den Brettern"))); org.junit.Assert.assertEquals(0, Journey.lingering(Story(title = "y")))
        org.junit.Assert.assertFalse("AUFBRUCH" in Journey.pace(s(steg.take(3)))); assertTrue("zwei der drei OPTIONEN" in Journey.pace(s(steg))); assertTrue("JETZT" in Journey.pace(s(steg + steg))); org.junit.Assert.assertFalse("AUFBRUCH" in Journey.pace(s(steg + "Turm")))
        org.junit.Assert.assertFalse("LÄNGE" in Journey.pace(s(listOf("A", "B")))); assertTrue("rund 180" in Journey.pace(s(listOf("A", "B"), 180)))
        org.junit.Assert.assertEquals(1, Journey.act(s(steg), 1)); org.junit.Assert.assertEquals(2, Journey.act(s(steg + steg), 1)); org.junit.Assert.assertEquals(2, Journey.act(s(steg + steg), 2)); org.junit.Assert.assertEquals(3, Journey.act(s(steg + steg + steg + steg), 2)); org.junit.Assert.assertEquals(3, Journey.act(s(steg), 3)) }
    @org.junit.Test fun anActOpensOnce() { val a = app.velthar.data.Story(id = "a", title = "A", state = app.velthar.data.GameState(act = 1, beat = "Der Zoll")); val o = Journey.opening(a, 2, "Die Maske fällt.")
        org.junit.Assert.assertEquals(app.velthar.data.ActOpening(2, "Die Maske fällt"), o); org.junit.Assert.assertNull(Journey.opening(a, 1, "x")); org.junit.Assert.assertEquals("", Journey.opening(a, 2, "Der Zoll")!!.beat)
        org.junit.Assert.assertNull("not again after a turn back", Journey.opening(a.copy(messages = listOf(app.velthar.data.ChatMessage("assistant", "…", opens = o))), 2, "Neu")) }
    @org.junit.Test fun aTaleNeverGoesBackAnAct() { val a = app.velthar.data.Story(id = "a", title = "A", state = app.velthar.data.GameState(act = 3)); org.junit.Assert.assertEquals(3, Journey.act(a, 1)); org.junit.Assert.assertEquals(3, Journey.act(a, 2)); org.junit.Assert.assertEquals(2, Journey.act(a.copy(state = a.state.copy(act = 1)), 2)) }

    @Test fun nobodyIsSentOnWhileTwoAreClose() { val steg = Story(title = "x", messages = (1..9).flatMap { listOf(ChatMessage("user", "Hm."), ChatMessage("assistant", "Es regnet.", place = Where("Hütte", "Tag 1"))) }, state = GameState(threads = List(5) { "Frage $it?" }))
        assertTrue("AUFBRUCH" in Journey.pace(steg) && "WENDEPUNKT" in Journey.pace(steg)); val near = Journey.pace(steg, Embers.At.NEARING); org.junit.Assert.assertFalse(near, "AUFBRUCH" in near || "WENDEPUNKT" in near || "FÄDEN" in near); assertTrue("ZU ZWEIT" in near); assertTrue("Morgen" in Journey.pace(steg, Embers.At.AFTER))
        for (t in listOf("*Ich lehne mich an ihn und schließe die Augen.*", "*Ich nehme seine Hand und lege sie an meine Wange.*", "Ich mag es, wenn du mir die Schultern wärmst.", "*Ich ziehe die Decke über uns beide.*", "*I lean against him.*")) assertTrue(t, Embers.near(t))
        for (t in listOf("Ich lehne mich an die Wand.", "Ich lege sie auf den Tisch.", "Ich wärme mir die Suppe auf.", "Er lehnt die Leiter an die Mauer.")) org.junit.Assert.assertFalse(t, Embers.near(t)) }
    @Test fun nobodyStaresStarely() { org.junit.Assert.assertEquals("*lächelt*", app.velthar.ai.OutputParser.tidy("*lächelt*  ||"))
        org.junit.Assert.assertEquals("Er starrt in die Glut, starr vor Kälte.", app.velthar.ai.OutputParser.tidy("Er starrt starr in die Glut, starr vor Kälte.")) }
}
