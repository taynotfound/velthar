package app.velthar.ui

import org.junit.Assert.*
import org.junit.Test

class SceneBannerTest {
    @Test fun placesFindTheirRoom() {
        assertEquals("the first word decides", Room.TAVERN, roomFor("Taverne am Hafen"))
        assertEquals(Room.WATERSIDE, roomFor("Hafen von Graufurt")); assertEquals(Room.WOODS, roomFor("Flüsterwald")); assertEquals(Room.LIBRARY, roomFor("The old library"))
        assertEquals(Room.MARKET, roomFor("Marktplatz")); assertEquals(Room.LOOKOUT, roomFor("Glockenturm")); assertEquals(Room.CHAMBER, roomFor("Ysoldes Haus"))
        assertEquals(Room.WATERSIDE, roomFor("Brücke von Rabenfurt")); assertNull("a town by a ford is still a town", roomFor("Rabenfurt")); assertNull(roomFor("")); assertNull(roomFor("Irgendwo im Nichts"))
    }
    @Test fun hoursAndWeather() {
        assertEquals(1f, nightFor("Mitternacht")); assertEquals(0f, nightFor("Mittag")); assertEquals(0f, nightFor("Nachmittag")); assertEquals(1f, nightFor("tief in der Nacht")); assertEquals(0.5f, nightFor("Abenddämmerung"))
        assertEquals(1f, nightFor("Tag 3, 23:40")); assertEquals(0f, nightFor("Tag 2, 12:00")); assertNull(nightFor(""))
        assertEquals(Weather.STORM, weatherFor("Gewitter mit Regen")); assertEquals(Weather.SNOW, weatherFor("leichter Schneefall")); assertEquals(Weather.CLEAR, weatherFor("sonnig"))
    }
}
