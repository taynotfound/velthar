package app.velthar.ai

import app.velthar.data.Song
import org.junit.Assert.*
import org.junit.Test

class NotationTest {
    @Test fun notesAreNamedLikeAMusicianReadsThem() {
        assertEquals("C4", Notation.noteName(60))
        assertEquals("E4", Notation.noteName(64))
        assertEquals("A4", Notation.noteName(69))
        assertEquals("F♯4", Notation.noteName(66))
    }

    @Test fun theStaffGrowsByDiatonicSteps() {
        // E4 is the bottom line, F4 the space above it, E5 an octave (seven steps) higher.
        assertEquals(0, Notation.diatonic(64) - Notation.BOTTOM_LINE)
        assertEquals(1, Notation.diatonic(65) - Notation.BOTTOM_LINE)
        assertEquals(7, Notation.diatonic(76) - Notation.BOTTOM_LINE)
        assertEquals(-2, Notation.diatonic(60) - Notation.BOTTOM_LINE)   // middle C: first ledger line below
        assertTrue(Notation.isSharp(66))                                  // F♯ stays on F's line
        assertFalse(Notation.isSharp(65))
    }

    @Test fun chordsComeFromTheKeyAndScale() {
        val cMajor = Song(title = "C", mood = "TAVERN", root = 0, minor = false)
        assertEquals("C", Notation.chordName(cMajor, 0))
        assertEquals("Am", Notation.chordName(cMajor, 5))
        assertEquals("F", Notation.chordName(cMajor, 3))
        val aMinor = Song(title = "A", mood = "SAD", root = 9, minor = true)
        assertEquals("Am", Notation.chordName(aMinor, 0))
        assertEquals("F", Notation.chordName(aMinor, 5))
        assertEquals("Dm", Notation.chordName(aMinor, 3))
        assertEquals("Am", Notation.keyName(aMinor))
        assertEquals("C", Notation.keyName(cMajor))
    }

    @Test fun theBookShowsVerseAndChorusOfTheSongItself() {
        val song = Chiptune.normalize(Song(title = "Am Tor", byName = "Liadan", mood = "TAVERN"))
        val phrases = Notation.phrases(song)
        assertEquals(listOf(Chiptune.Part.VERSE, Chiptune.Part.CHORUS), phrases.map { it.part })
        phrases.forEach { p ->
            assertEquals(p.part.bars, p.chords.size)              // one chord above every bar
            assertEquals(p.part.bars * 8, p.eighths)
            assertTrue("${p.part} has notes", p.notes.isNotEmpty())
            assertTrue(p.notes.all { it.at >= 0 && it.at < p.eighths })
            assertTrue(p.chords.all { it.isNotBlank() })
        }
        assertEquals(phrases, Notation.phrases(song))             // the sheet is the song, not a new take
    }
}
