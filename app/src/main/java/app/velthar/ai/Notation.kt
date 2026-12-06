package app.velthar.ai

import app.velthar.data.Song

/**
 * Sheet music for a companion's song: the notes the lead voice really plays, the chord over each bar and the
 * lyrics. This is what the "Notenbuch" draws – the same notes Chiptune renders, just written down.
 */
object Notation {
    private val LETTERS = listOf("C", "D", "E", "F", "G", "A", "B")
    private val SEMITONES = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 10)

    /** One part of the song as a lead sheet: a chord per bar and the lead notes, counted in eighths from 0. */
    data class Phrase(val part: Chiptune.Part, val chords: List<String>, val notes: List<Chiptune.Note>, val eighths: Int)

    /** The staff step of the bottom line (E4) and of middle C, so the UI can place notes without music fonts. */
    val BOTTOM_LINE: Int get() = diatonic(64)

    /** The letter for a pitch class, plus whether the note is that letter sharpened (we write sharps, never flats). */
    private fun letter(pc: Int): Pair<Int, Boolean> {
        for (i in SEMITONES.indices) if (SEMITONES[i] == pc) return i to false
        for (i in SEMITONES.indices) if ((SEMITONES[i] + 1) % 12 == pc) return i to true
        return 0 to false
    }

    private fun pitchName(pc: Int): String {
        val (l, sharp) = letter(Math.floorMod(pc, 12))
        return LETTERS[l] + if (sharp) "♯" else ""
    }

    /** "C4", "F♯5" – scientific pitch, the way a musician reads it. */
    fun noteName(midi: Int): String = pitchName(midi) + (midi / 12 - 1)

    /** How many diatonic steps a note sits above C4 (sharps stay on their line: F♯ sits where F sits). */
    fun diatonic(midi: Int): Int = (midi / 12 - 1) * 7 + letter(Math.floorMod(midi, 12)).first

    fun isSharp(midi: Int): Boolean = letter(Math.floorMod(midi, 12)).second

    /** "C", "Am", "F♯m" – the key the song was written in. */
    fun keyName(song: Song): String {
        val s = Chiptune.normalize(song)
        return pitchName(60 + s.root) + if (s.minor) "m" else ""
    }

    /** The chord built on a scale degree: "C", "Am", "F", "G" … – derived the way the song is played. */
    fun chordName(song: Song, degree: Int): String {
        val s = Chiptune.normalize(song)
        val scale = if (s.minor) MINOR else MAJOR
        fun semi(d: Int) = 12 * Math.floorDiv(d, 7) + scale[Math.floorMod(d, 7)]
        val root = Math.floorMod(s.root + semi(degree), 12)
        val third = Math.floorMod(semi(degree + 2) - semi(degree), 12)
        return pitchName(root) + if (third == 3) "m" else ""
    }

    /**
     * The two parts a lead sheet shows: the first verse and the first chorus, in the song's written key.
     * (The last chorus is played a whole step up; the sheet stays in the key the song is written in.)
     */
    fun phrases(song: Song): List<Phrase> {
        val s = Chiptune.normalize(song)
        val score = Chiptune.compose(s)
        var start = 0
        val out = mutableListOf<Phrase>()
        Chiptune.FORM.forEach { part ->
            val eighths = part.bars * 8
            val wanted = part == Chiptune.Part.VERSE || part == Chiptune.Part.CHORUS
            if (wanted && out.none { it.part == part }) {
                val prog = Chiptune.progression(part, s.minor)
                out += Phrase(
                    part = part,
                    chords = (0 until part.bars).map { bar -> chordName(s, prog[bar % prog.size]) },
                    notes = score.lead.filter { it.at in start until start + eighths }.map { it.copy(at = it.at - start) },
                    eighths = eighths,
                )
            }
            start += eighths
        }
        return out
    }
}
