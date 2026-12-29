package app.velthar.ai

import app.velthar.data.Character
import app.velthar.data.Filters
import org.junit.Assert.*
import org.junit.Test

/** Away for days: companions go adventuring (max three), may dislike you, and don't forget what they wear or who they are. */
class AwayTest {
    private val juna = Character(id = "j", name = "Liadan Kessel", tagline = "Bardin, eine junge Frau mit Laute")
    private val brann = Character(id = "b", name = "Brandt", tagline = "Jäger, ein wortkarger Mann")

    @Test fun adventuresGrowWithTheDaysButStopAtThree() {
        assertEquals(0, Away.adventuresFor(1))
        assertEquals(1, Away.adventuresFor(2))
        assertEquals(2, Away.adventuresFor(3))
        assertEquals(3, Away.adventuresFor(4))
        assertEquals(3, Away.adventuresFor(40))
    }

    @Test fun parserMatchesNamesAndKeepsTheCap() {
        val raw = """Klar! [{"who":"Liadan","text":"Hat im Rathaus ein Spottlied gesungen und wurde rausgeworfen.","with":["Brandt"],"item":"Ein Bürgermeisterhut"},
            {"who":"Liadan","text":"Hat eine Wette um ein Schwein verloren.","with":[]},
            {"who":"Liadan","text":"Ein drittes Mal, zu viel.","item":null},
            {"who":"Niemand","text":"Gibt es nicht und zählt nicht."}]"""
        val a = Away.parse(raw, listOf(juna, brann), 2)
        assertEquals(2, a.size)
        assertEquals(listOf("Brandt"), a.first().with)
        assertEquals("Ein Bürgermeisterhut", a.first().item)
        assertNull(a[1].item)
        assertTrue(Away.parse("kein json", listOf(juna), 1).isEmpty())
    }

    @Test fun systemAsksForChaosWithinTheRules() {
        val sys = Away.system(listOf(juna, brann), 2, Filters())
        assertTrue(sys.contains("GENAU 2"))
        assertTrue(sys.contains("chaotisch"))
        assertTrue(sys.contains("INHALTSREGELN"))
    }

    @Test fun charactersKnowTheirOwnGenderAndClothes() {
        assertEquals("weiblich (sie/ihr)", Prompts.genderOf(juna))
        assertEquals("männlich (er/ihm)", Prompts.genderOf(brann))
        assertNull(Prompts.genderOf(Character(name = "Nebel", tagline = "man sagt, es lebt im Moor")))
        val r = Prompts.selfReminder(juna.copy(outfit = "nichts mehr an"))
        assertTrue(r.contains("nichts mehr an"))
        assertTrue(r.contains("<outfit>"))
        assertEquals("ein nasses Hemd", OutputParser.parse("<thoughts>kalt</thoughts>*zittert* Brr. <outfit>ein nasses Hemd</outfit>").outfit)
    }

    @Test fun companionsMayOpenlyDislikeYou() {
        assertTrue(Prompts.relationshipStage(-80, 1).startsWith("ABNEIGUNG"))
        assertTrue(Prompts.chatReminder("Liadan", null).contains("nicht gefallen"))
    }
}
