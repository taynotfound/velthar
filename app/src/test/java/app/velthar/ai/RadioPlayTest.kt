package app.velthar.ai

import app.velthar.ai.RadioPlay.Role
import org.junit.Assert.*
import org.junit.Test

class RadioPlayTest {
    private val v = NaturalVoice::voice
    private val folk = listOf(Role("Erishti Rabenhain", v("f3")), Role("Brandt Aschegrund", v("m2")), Role("Hedda Kranz", female = true), Role("Der alte Fährmann", female = false))
    private fun play(t: String, k: List<Role> = folk) = RadioPlay.cast(t, k).map { (it.role?.name?.substringBefore(' ') ?: "-") to it.text }

    @Test fun everybodySpeaksTheirOwnLines() {
        assertEquals(listOf("-" to "Regen. Hedda hebt den Kopf.", "Hedda" to "Drei Knöpfe.", "-" to "Die Gans zischt."), play("Regen. Hedda hebt den Kopf. »Drei Knöpfe.« Die Gans zischt."))
        assertEquals(listOf("Erishti" to "Das sind keine Schutzrunen", "-" to "Dann schweigt sie."), play("„Das sind keine Schutzrunen“, sagt Erishti. Dann schweigt sie."))
        // What tells more than "she says" stays with the narrator.
        assertEquals(listOf("Brandt" to "Runter!", "-" to "zischt Brandt und zieht dich ins Gras."), play("„Runter!“, zischt Brandt und zieht dich ins Gras."))
        assertEquals(listOf("-" to "Brandt dreht sich um:", "Brandt" to "Hörst du das?"), play("Brandt dreht sich um: »Hörst du das?«"))
        assertEquals(listOf("Der" to "Wer da?", "-" to "Der Fährmann blinzelt."), play("»Wer da?« Der Fährmann blinzelt."))
    }

    @Test fun pronounsAndSplitLinesFindTheirSpeaker() {
        assertEquals(listOf("-" to "Hedda nickt.", "Hedda" to "Na gut aber nur heute."), play("Hedda nickt. „Na gut“, sagt sie, „aber nur heute.“"))
        // Two people in one paragraph: each keeps their voice.
        val two = play("Erishti lacht. „Du zitterst.“ Brandt knurrt nur: „Das ist die Kälte.“ „Sicher“, flüstert sie.")
        assertEquals(listOf("Erishti", "Brandt", "Erishti"), two.filter { it.first != "-" }.map { it.first })
    }

    @Test fun strangersGetAFittingVoiceAndDoubtStaysWithTheNarrator() {
        val a = RadioPlay.cast("„Ein Bier?“, fragt die Wirtin freundlich. „Zwei“, ruft der Schmied von hinten.", folk).filter { it.role != null }
        assertEquals(listOf("Wirtin", "Schmied"), a.map { it.role!!.name }); assertTrue(a[0].role!!.voice!!.female); assertFalse(a[1].role!!.voice!!.female)
        assertTrue("nobody borrows a companion's voice", a.none { it.role!!.voice!!.id in setOf("f3", "m2", "m4") })
        assertEquals("the same voice on every page", a[0].role!!.voice, RadioPlay.cast("„Noch eins?“, fragt die Wirtin.", folk).first().role!!.voice)
        assertEquals(listOf("-"), play("„Ihr seid spät“, ruft eine Stimme aus dem Nebel.").map { it.first }.distinct())
        assertEquals(listOf("-"), play("An der Wand steht »Betreten verboten« in roter Farbe.").map { it.first })
        assertEquals(listOf("-" to "Nur Wind."), play("Nur Wind.")); assertTrue(play("").isEmpty())
    }

    @Test fun peopleWithoutANameSpeakToo() {
        val k = folk + Role("Osric", female = false, alias = RadioPlay.aliasOf("Torwächter, flucht beim Kurbeln")); assertEquals(listOf("Torwächter"), k.last().alias)
        val p = RadioPlay.cast("Kurz darauf schlurft ein hagerer Mann an euren Tisch. „Ihr seid die von der Furt“, murmelt er heiser. „Ich hab euch nicht verraten.“ Erishtis Hand schließt sich um den Stab.", k).filter { it.role != null }
        assertEquals(listOf("Mann"), p.map { it.role!!.name }.distinct()); assertFalse(p[0].role!!.voice!!.female)
        assertEquals(listOf("Osric"), play("Der Torwächter zuckt mit den Schultern. „Mir egal.“", k).map { it.first }.filter { it != "-" })
        assertEquals(listOf("-" to "Die Schenke Zum Lahmen Hecht riecht nach Met."), play("Die Schenke »Zum Lahmen Hecht« riecht nach Met."))
    }

    @Test fun thePartsBecomeSound() {
        val lines = RadioPlay.cast("Regen. Hedda hebt den Kopf. »Drei Knöpfe. Oder ein Geheimnis.« Erishti lacht: »Nimm die Knöpfe.«", folk); val says = NaturalVoice.cut(NaturalVoice.says(lines, "de"))
        assertEquals(listOf(null, null, "Hedda Kranz", "Hedda Kranz", null, "Erishti Rabenhain"), says.map { it.by }); assertEquals("f3", says.last().s.id); assertEquals("m4", says[0].s.id); assertTrue(says[2].s.female)
        assertTrue("one loudspeaker for all", says.all { it.speed in 0.965f..1.035f })
        val t = lines.map { Voice.toneOf(it.role) }; assertEquals("Android tells them apart by pitch", 3, t.map { it.pitch }.distinct().size); assertTrue(t.all { it.pitch in 0.85f..1.18f })
    }

    @Test fun whoIsSpokenToDoesNotSpeak() {
        assertEquals("-", play("„Zwei Krüge, Hedda.“ Hedda stellt sie auf den Tisch.")[0].first)
        assertEquals(listOf("Erishti", "Hedda"), play("Erishti winkt. „Zwei Krüge, Hedda.“ Hedda nickt. „Bezahlt wird im Voraus.“").map { it.first }.filter { it != "-" })
    }

    @Test fun englishPagesToo() {
        assertEquals(listOf("Hedda" to "Three buttons,", "-" to "The goose hisses."), play("\"Three buttons,\" says Hedda. The goose hisses."))
        assertEquals(listOf("Brandt", "Erishti"), play("\"Down!\" Brandt whispers. Erishti grins. \"Again?\"").map { it.first }.filter { it != "-" })
        assertEquals(true, RadioPlay.female("Hedda")); assertEquals(true, RadioPlay.female("Kranz", "Zöllnerin mit Gans")); assertEquals(false, RadioPlay.female("Osric", "ein Mann mit Bart")); assertNull(RadioPlay.female("Osric"))
    }

    @Test fun nothingOfAPageIsLost() {
        val page = "Der Wind dreht. „Komm“, sagt Hedda Kranz und winkt dich heran, „bevor sie zumachen.“\n\nBrann bleibt stehen. „Ich warte hier.“ Er meint es ernst."
        val all = RadioPlay.cast(page, folk).joinToString(" ") { it.text }
        for (w in listOf("Wind", "Komm", "winkt", "bevor sie zumachen", "bleibt stehen", "warte hier", "meint es ernst")) assertTrue(w, w in all)
    }
}
