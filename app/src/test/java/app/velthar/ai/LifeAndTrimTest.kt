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

    private val ysolde = Character(id = "y1", name = "Ysolde Rabenhain", fromTemplate = "ysolde", traits = mapOf("extro" to 12, "stratege" to 8, "intuitiv" to 6))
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
        assertTrue(long, long.contains("4 Stunden") && long.contains("Gerade ist Ysolde"))
    }
}
