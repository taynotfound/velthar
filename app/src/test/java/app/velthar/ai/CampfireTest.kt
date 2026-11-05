package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test

class CampfireTest {
    private val names = listOf("Pim", "Ysolde Rabenhain", "Brann Aschegrund")

    @Test fun sayBlocksBecomeSpeakers() {
        val r = GroupParser.parse(
            "<say who=\"Pim\">*hüpft* Pim war's nicht!</say>\n<say who='Ysolde'>Natürlich nicht.</say>\n<bond>{\"Pim\": 1}</bond>", names, "Pim")
        assertEquals(listOf("Pim", "Ysolde Rabenhain"), r.lines.map { it.speaker })
        assertEquals("Natürlich nicht.", r.lines[1].text)
        assertEquals(mapOf("Pim" to 1), r.bond)
    }

    @Test fun colonLinesAndPlainTextStillWork() {
        val r = GroupParser.parse("Brann: Ruhe.\n**Pim**: Pim ist leise!", names, "Pim")
        assertEquals(listOf("Brann Aschegrund", "Pim"), r.lines.map { it.speaker })
        val plain = GroupParser.parse("Alle schweigen und starren ins Feuer.", names, "Pim")
        assertEquals(1, plain.lines.size)
        assertEquals("Pim", plain.lines[0].speaker)
    }

    @Test fun truncatedLastBlockIsKept() {
        val r = GroupParser.parse("<say who=\"Pim\">Hallo!</say><say who=\"Brann\">Wir sollten", names, "Pim")
        assertEquals(2, r.lines.size)
        assertEquals("Wir sollten", r.lines[1].text)
    }

    @Test fun voiceReadsOnlySpokenWordsAndFitsTheCharacter() {
        assertEquals("Hallo! Wie geht's?", Voice.spokenPart("*nickt* Hallo! *grinst breit* Wie geht's?"))
        val pim = app.velthar.data.Templates.companion("pim")!!.toCharacter()
        val dagny = app.velthar.data.Templates.companion("dagny")!!.toCharacter()
        assertTrue("small creature speaks higher", Voice.styleFor(pim).pitch > Voice.styleFor(dagny).pitch)
        assertEquals(Voice.styleFor(pim), Voice.styleFor(pim.copy(id = "other")))   // templates keep their voice
    }
}
