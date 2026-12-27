package app.velthar.ui

import org.junit.Assert.*
import org.junit.Test

class SceneBannerTest {
    @Test fun placesFindTheirRoom() {
        assertEquals("the first word decides", Room.TAVERN, roomFor("Taverne am Hafen"))
        assertEquals(Room.HARBOUR, roomFor("Hafen von Graufurt")); assertEquals(Room.WOODS, roomFor("Flüsterwald")); assertEquals(Room.LIBRARY, roomFor("The old library"))
        assertEquals(Room.MARKET, roomFor("Marktplatz")); assertEquals(Room.LOOKOUT, roomFor("Glockenturm")); assertEquals(Room.CHAMBER, roomFor("Ysoldes Haus"))
        assertEquals(Room.BRIDGE, roomFor("Brücke von Rabenfurt")); assertNull("a town by a ford is still a town", roomFor("Rabenfurt")); assertNull(roomFor("")); assertNull(roomFor("Irgendwo im Nichts"))
    }
    @Test fun farPlacesHaveTheirOwnPictures() {
        assertEquals(Room.CAVE, roomFor("Tropfsteinhöhle")); assertEquals(Room.CAVE, roomFor("An old mineshaft")); assertEquals(Room.SHIP, roomFor("Deck der Seeschwalbe")); assertEquals(Room.SHIP, roomFor("Aboard the Gull"))
        assertEquals(Room.CHAMBER, roomFor("Kajüte des Kapitäns")); assertEquals(Room.DESERT, roomFor("Die Glaswüste")); assertEquals(Room.PASS, roomFor("Auf dem Berg")); assertEquals(Room.PASS, roomFor("Bergpass im Norden"))
        assertNull("no sails in space", roomFor("Raumschiff Aurora")); assertEquals(Room.GRAVEYARD, roomFor("Alter Friedhof")); assertEquals(Room.ALLEY, roomFor("Schwarze Gasse")); assertEquals(Room.WATERSIDE, roomFor("Seeufer")); assertEquals(Room.BUNKER, roomFor("Bunker 7")); assertNull("a vineyard has no snow", roomFor("Weinberg")); assertEquals(Room.DUNGEON, roomFor("Kerker unter der Burg"))
    }
    @Test fun aTalkHasAPlaceOnceItWentSomewhere() { val c = app.velthar.data.Character(name = "Ysolde", scene = "am alten Hafen", sceneAt = 1_000L)
        assertEquals(Room.HARBOUR, meetingPlace(c, 2_000L)); assertNull("half a day later she is home", meetingPlace(c, 1_000L + 13 * 3_600_000L)); assertNull(meetingPlace(c.copy(scene = ""), 2_000L)); assertNull("that is the story's own", meetingPlace(c.copy(scene = "in »Der Hafen«"), 2_000L))
    }
    @Test fun hoursAndWeather() {
        assertEquals(1f, nightFor("Mitternacht")); assertEquals(0f, nightFor("Mittag")); assertEquals(0f, nightFor("Nachmittag")); assertEquals(1f, nightFor("tief in der Nacht")); assertEquals(0.5f, nightFor("Abenddämmerung"))
        assertEquals(1f, nightFor("Tag 3, 23:40")); assertEquals(0f, nightFor("Tag 2, 12:00")); assertNull(nightFor(""))
        assertEquals(Weather.STORM, weatherFor("Gewitter mit Regen")); assertEquals(Weather.SNOW, weatherFor("leichter Schneefall")); assertEquals(Weather.CLEAR, weatherFor("sonnig"))
    }
}
