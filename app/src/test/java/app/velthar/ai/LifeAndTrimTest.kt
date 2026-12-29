package app.velthar.ai

import app.velthar.data.Character
import app.velthar.game.Life
import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class LifeAndTrimTest {
    // The real cut-off reply from the tester's screenshot (shortened).
    private val cut = "*Sie lässt ihre Hand langsam an seinem Arm hinunter, wobei sie die Spannung in seinen Muskeln unter dem Stoff seines Hemdes prüft. " +
        "Ihr Blick ist fest auf sein Profil gerichtet, wartend, auf die"

    @Test fun cutsBackToTheLastFullSentence() {
        val t = OutputParser.trimDangling(cut)
        assertTrue(t, t.endsWith("Hemdes prüft."))
    }

    @Test fun parsedReplyKeepsTheActionClosed() {
        val p = OutputParser.parse("<thoughts>Er gefällt mir.</thoughts>\n$cut")
        assertTrue(p.text, p.text.endsWith("prüft.*"))
        assertEquals(0, p.text.count { it == '*' } % 2)
    }

    @Test fun fineEndingsStay() = listOf(
        "*lächelt* Na, du?", "Bis morgen 😊", "\"Komm her.\"", "*zieht dich näher*", "hey du", "Warte …",
    ).forEach { assertEquals(it, OutputParser.trimDangling(it)) }

    @Test fun longReplyWithoutAnyStopGetsAnEllipsis() {
        val t = OutputParser.trimDangling("und dann ".repeat(40) + "ging sie")
        assertTrue(t.endsWith(" …"))
    }

    private val ysolde = Character(id = "y1", name = "Erishti Rabenhain", fromTemplate = "ysolde", traits = mapOf("extro" to 12, "stratege" to 8, "intuitiv" to 6))
    private val utc = TimeZone.getTimeZone("UTC")
    private val day = 1_765_000_000_000L - 1_765_000_000_000L % 86_400_000L   // a midnight, UTC

    @Test fun sameAnswerEveryLook() = assertEquals(Life.at(ysolde, day + 14 * 3_600_000L, utc), Life.at(ysolde, day + 14 * 3_600_000L, utc))

    @Test fun sleepsAtHomeAtNight() {
        val w = Life.at(ysolde, day + 3 * 3_600_000L, utc)
        assertEquals(Life.HOME, w.place)
    }

    @Test fun movesAroundDuringTheDayAndJobPulls() {
        val places = (0 until 30).flatMap { d -> (8..21).map { h -> Life.at(ysolde, day + d * 86_400_000L + h * 3_600_000L, utc).place } }
        assertTrue(places.toSet().size >= 4)
        // A rune mistress: the library is one of her most visited places.
        val top = places.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3).map { it.key }
        assertTrue(top.toString(), Life.LIBRARY in top)
    }

    @Test fun routeAfterAPauseIsOrderedAndBounded() {
        val r = Life.route(ysolde, day + 9 * 3_600_000L, day + 20 * 3_600_000L, utc)
        assertTrue(r.isNotEmpty() && r.size <= 6)
        assertEquals(r.map { it.from }.sorted(), r.map { it.from })
    }

    @Test fun gapNoteScalesWithTheWait() {
        val t = day + 15 * 3_600_000L
        assertEquals("", Life.gapNote(ysolde, t - 60_000L, t, utc))
        assertTrue(Life.gapNote(ysolde, t - 10 * 60_000L, t, utc).contains("nicht eingefroren"))
        val long = Life.gapNote(ysolde, t - 4 * 3_600_000L, t, utc)
        assertTrue(long, long.contains("4 Stunden") && long.contains("Gerade ist Erishti"))
    }

    // ---------------------------------------------------------------- worlds, work, meetings, life log
    private val hour = 3_600_000L
    private val monday = day + Math.floorMod(-(Math.floorDiv(day, 86_400_000L) + 3), 7L) * 86_400_000L   // first Monday on or after [day]

    @Test fun mapsFollowWhoTheyAre() {
        assertEquals("velthar", Life.mapOf(ysolde).id)
        val barista = Character(id = "b1", name = "Lina", categories = mapOf("Job" to "Barista in einem kleinen Café", "Hobbys" to "Serien, Instagram"))
        assertEquals("halvern", Life.mapOf(barista).id)
        val scav = Character(id = "s1", name = "Rost", categories = mapOf("Job" to "Plünderer in den Ruinen", "Backstory" to "Aufgewachsen in einem Bunker"))
        assertEquals("aschezeit", Life.mapOf(scav).id)
        assertEquals("aschezeit", Life.mapOf(barista.copy(homeWorld = "aschezeit")).id)   // the player's choice wins
        // Built-in companions land where they belong: a fantasy merchant who mentions ruins stays in Velthar.
        val home = app.velthar.data.Templates.COMPANIONS.associate { it.id to Life.mapOf(it.toCharacter().copy(id = it.id)).id }
        assertEquals("velthar", home["mirelle"]); assertEquals("velthar", home["ysolde"])
        assertEquals("velthar", home["harrik"])   // a dwarven smith
        assertTrue(home.toString(), home.values.count { it == "velthar" } >= home.size / 2)
    }

    @Test fun worksOnWeekdaysAtTheJobPlace() {
        val clerk = Character(id = "o1", name = "Jonas", categories = mapOf("Job" to "Programmierer in einer Agentur"))
        assertEquals("office", Life.jobPlace(clerk)?.id)
        val atWork = (0 until 5).count { d -> Life.at(clerk, monday + d * 86_400_000L + 11 * hour, utc).doing == "arbeitet" }
        assertTrue("worked on $atWork of 5 weekday mornings", atWork >= 3)
        val weekend = (5 until 7).count { d -> Life.at(clerk, monday + d * 86_400_000L + 11 * hour, utc).doing == "arbeitet" }
        assertEquals(0, weekend)
    }

    @Test fun meetingsAreRealOnBothSides() {
        val a = Character(id = "a1", name = "Arn Bücherwurm", categories = mapOf("Job" to "Archivar, Gelehrter für Runen und alte Bücher"))
        val b = Character(id = "b2", name = "Bela Tinte", categories = mapOf("Job" to "Gelehrte im Archiv, schreibt Bücher über Magie"))
        var found = 0
        for (d in 0 until 14) {
            val r = Life.route(a, monday + d * 86_400_000L + 8 * hour, monday + d * 86_400_000L + 22 * hour, utc)
            Life.meetings(a, listOf(a, b), r, utc).forEach { m ->
                found++
                assertEquals(b.id, m.other.id)
                assertEquals(m.place, Life.at(b, m.time, utc).place)   // B really was there
                assertNotEquals("home", m.place.id)
            }
        }
        assertTrue(found > 0)
    }

    @Test fun pauseNoteNamesWhoTheyMetAndAsksForTheLivedLine() {
        val a = Character(id = "a1", name = "Arn Bücherwurm", categories = mapOf("Job" to "Archivar, Gelehrter für Runen und alte Bücher"))
        val b = Character(id = "b2", name = "Bela Tinte", categories = mapOf("Job" to "Gelehrte im Archiv, schreibt Bücher über Magie"))
        val hit = (0 until 14).map { monday + it * 86_400_000L + 18 * hour }.map { Life.pause(a, it - 6 * hour, it, listOf(b), utc) }.firstOrNull { it.meetings.isNotEmpty() }
        assertNotNull(hit)
        assertTrue(hit!!.note, hit.note.contains("Unterwegs getroffen: Bela Tinte") && hit.note.contains("<lived>"))
    }

    @Test fun livedTagIsParsedAndHidden() {
        val p = OutputParser.parse("*winkt* Da bist du ja! Ich war in der Taverne.\n<lived>Erishti hat in der Taverne Brandt beim Kartenspiel drei Geheimnisse abgenommen.</lived>\n<ideas>a|b|c</ideas>")
        assertEquals("Erishti hat in der Taverne Brandt beim Kartenspiel drei Geheimnisse abgenommen.", p.lived)
        assertFalse(p.text, p.text.contains("lived") || p.text.contains("Geheimnisse abgenommen"))
    }

    @Test fun recentLifeGoesIntoThePrompt() {
        val now = day + 20 * hour
        val c = ysolde.copy(lifeLog = listOf(
            app.velthar.data.LifeEntry(now - 3 * hour, "🍺 Taverne", "Erishti hat Brandt beim Kartenspiel geschlagen.", "Erishti", listOf("Brandt Aschegrund")),
            app.velthar.data.LifeEntry(now - 30 * 24 * hour, "📚 Bibliothek", "Uralt.", "Erishti"),
        ))
        val r = Life.recent(c, now)
        assertTrue(r, r.contains("Kartenspiel") && r.contains("vor 3 Stunden"))
        assertFalse(r, r.contains("Uralt"))   // older than a week
        val told = Character(id = "br", name = "Brandt Aschegrund", lifeLog = listOf(app.velthar.data.LifeEntry(now - hour / 2, "🍺 Taverne", "Erishti hat Brandt geschlagen.", "Erishti", listOf("Erishti Rabenhain"))))
        assertTrue(Life.recent(told, now).contains("(laut Erishti)"))
    }
}
