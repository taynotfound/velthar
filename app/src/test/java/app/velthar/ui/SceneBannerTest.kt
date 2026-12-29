package app.velthar.ui

import org.junit.Assert.*
import org.junit.Test

class SceneBannerTest {
    @Test fun placesFindTheirRoom() {
        assertEquals("the first word decides", Room.TAVERN, roomFor("Taverne am Hafen"))
        assertEquals(Room.HARBOUR, roomFor("Hafen von Graufurt")); assertEquals(Room.WOODS, roomFor("Flüsterwald")); assertEquals(Room.LIBRARY, roomFor("The old library"))
        assertEquals(Room.MARKET, roomFor("Marktplatz")); assertEquals(Room.LOOKOUT, roomFor("Glockenturm")); assertEquals(Room.CHAMBER, roomFor("Erishtis Haus"))
        assertEquals(Room.BRIDGE, roomFor("Brücke von Rabenfurt")); assertNull("a town by a ford is still a town", roomFor("Rabenfurt")); assertNull(roomFor("")); assertNull(roomFor("Irgendwo im Nichts"))
    }
    @Test fun farPlacesHaveTheirOwnPictures() {
        assertEquals(Room.CAVE, roomFor("Tropfsteinhöhle")); assertEquals(Room.CAVE, roomFor("An old mineshaft")); assertEquals(Room.SHIP, roomFor("Deck der Seeschwalbe")); assertEquals(Room.SHIP, roomFor("Aboard the Gull"))
        assertEquals(Room.CHAMBER, roomFor("Kajüte des Kapitäns")); assertEquals(Room.DESERT, roomFor("Die Glaswüste")); assertEquals(Room.PASS, roomFor("Auf dem Berg")); assertEquals(Room.PASS, roomFor("Bergpass im Norden"))
        assertEquals("no sails in space", Room.STARSHIP, roomFor("Raumschiff Aurora")); assertEquals(Room.GRAVEYARD, roomFor("Alter Friedhof")); assertEquals(Room.ALLEY, roomFor("Schwarze Gasse")); assertEquals(Room.WATERSIDE, roomFor("Seeufer")); assertEquals(Room.BUNKER, roomFor("Bunker 7")); assertNull("a vineyard has no snow", roomFor("Weinberg")); assertEquals(Room.DUNGEON, roomFor("Kerker unter der Burg"))
    }
    @Test fun placesOfOtherTimes() { for ((place, room) in listOf("Kommandobrücke der »Morgenröte«" to Room.STARSHIP, "Wartungsschacht hinter der Luftschleuse" to Room.CORRIDOR, "Neonpassage unter der Hochbahn" to Room.NEON, "Klassenzimmer 2b" to Room.CLASSROOM, "Krankenhausflur" to Room.WARD, "Supermarkt, Kasse drei" to Room.STORE, "Bahnsteig 4" to Room.PLATFORM,
        "Zug nach Hamburg" to Room.COMPARTMENT, "Nachtzug nach Süden, Wagen 7 (dunkel)" to Room.COMPARTMENT, "Kornkiste, Gang 6 und Kasse" to Room.STORE, "Schankraum, Fensterplatz" to Room.TAVERN, "Schulhof" to Room.PLAZA, "Autowerkstatt" to Room.WORKSHOP, "Kaffeehaus Ecke Bahnhofstraße" to Room.TAVERN, "Stadtpark" to Room.GARDEN, "Neonia" to null, "Waschsalon" to null, "Aufzug" to null)) assertEquals(place, room, roomFor(place)) }
    @Test fun theWorldDecidesWhatAWordMeans() { val at = { p: String -> roomFor(p, "sternfahrt") }; assertEquals(Room.STARSHIP, at("Brücke der Morgenröte")); assertEquals(Room.CORRIDOR, at("Kaltes Deck, Zugangsgang")); assertEquals(Room.CORRIDOR, at("Wohnring")); assertEquals(Room.GARDEN, at("Gartenring, Bienenstöcke")); assertEquals(Room.WARD, at("Krankenstation")); assertNull(at(""))
        assertEquals(Room.NEON, roomFor("Straße vor dem Bunker", "neonia")); assertEquals(Room.BRIDGE, roomFor("Alte Brücke", "velthar")); assertEquals(Room.PLAZA, roomFor("Kirchplatz", "halvern")) }
    @Test fun whatCanBeWalked() { assertEquals(Room.TAVERN to "velthar", walkAs(Room.TAVERN, "velthar")); assertEquals(Room.STARSHIP to "sternfahrt", walkAs(Room.STARSHIP, "sternfahrt")); assertEquals(Room.PLAZA to "neonia", walkAs(Room.NEON, "halvern")); assertTrue("every place has ground to stand on", Room.entries.all { walkAs(it, "velthar") != null }); assertNull(walkAs(null, "velthar"))
        for (r in Room.entries) walkAs(r, "velthar")?.let { (as3d, _) -> assertTrue("$r → $as3d", walkAs(as3d, "velthar")?.first == as3d) } }
    @Test fun theLastRoundIsWhatFollowedYourWords() { fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t)
        assertEquals(listOf("b", "c"), lastRound(listOf(m("assistant", "a"), m("user", "x"), m("assistant", "b"), m("assistant", "c"))).map { it.text }); assertTrue(lastRound(listOf(m("user", "x"))).isEmpty()) }
    @Test fun wordsAreAddressed() = assertEquals("Ich sage zu Hedda: »Was ist im Korb?«", spokenTo("Hedda", " „Was ist im Korb?“ "))
    @Test fun wordsHangOverTheirSpeaker() { val said = saidOn("»Da ist nichts«, sagt Erishti. Der Wind dreht. »Oder doch«, sagt Erishti.", listOf(app.velthar.ai.RadioPlay.Role("Erishti", app.velthar.ai.NaturalVoice.voiceFor(app.velthar.data.Character(name = "Erishti"))))); assertEquals(mapOf("Erishti" to "Oder doch"), said) }
    @Test fun behindTheInnIsOutside() { for ((place, room) in listOf("Hinter dem Gasthaus" to Room.PLAZA, "Anleger hinter dem Gasthaus" to Room.HARBOUR, "Vor der Höhle" to Room.WOODS, "Hinterzimmer des Pfandleihers" to Room.CHAMBER, "vor dem Kamin in der Taverne" to Room.TAVERN, "hinter dem Tresen" to Room.TAVERN, "Behind the old library" to Room.PLAZA, "Hafen, vor der letzten Laterne" to Room.HARBOUR)) assertEquals(place, room, roomFor(place)) }
    @Test fun aTalkHasAPlaceOnceItWentSomewhere() { val c = app.velthar.data.Character(name = "Erishti", scene = "am alten Hafen", sceneAt = 1_000L)
        assertEquals(Room.HARBOUR, meetingPlace(c, 2_000L)); assertNull("half a day later she is home", meetingPlace(c, 1_000L + 13 * 3_600_000L)); assertNull(meetingPlace(c.copy(scene = ""), 2_000L)); assertNull("that is the story's own", meetingPlace(c.copy(scene = "in »Der Hafen«"), 2_000L))
    }
    @Test fun hoursAndWeather() {
        assertEquals(1f, nightFor("Mitternacht")); assertEquals(0f, nightFor("Mittag")); assertEquals(0f, nightFor("Nachmittag")); assertEquals(1f, nightFor("tief in der Nacht")); assertEquals(0.5f, nightFor("Abenddämmerung"))
        assertEquals(1f, nightFor("Tag 3, 23:40")); assertEquals(0f, nightFor("Tag 2, 12:00")); assertNull(nightFor(""))
        assertEquals(Weather.STORM, weatherFor("Gewitter mit Regen")); assertEquals(Weather.SNOW, weatherFor("leichter Schneefall")); assertEquals(Weather.CLEAR, weatherFor("sonnig"))
    }
}
