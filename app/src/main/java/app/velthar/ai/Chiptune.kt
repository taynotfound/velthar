package app.velthar.ai

import app.velthar.data.Song
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Liadan's songs in 8 bit: a tiny composer and a NES-style sound chip in pure Kotlin.
 *
 * The AI only picks title, mood, tempo, major/minor, an 8-note motif and the lyrics; the composer turns that
 * into a whole song (intro, verse, chorus, verse, chorus, bridge, last chorus a step higher, outro – about two
 * minutes) so every song is musical, whatever the model sends. The chip: two pulse waves (lead and arpeggio),
 * a 4-bit stepped triangle bass and LFSR noise drums – the sound of an old console.
 */
object Chiptune {
    const val RATE = 22_050

    /** One section of the form. */
    enum class Part(val bars: Int) { INTRO(4), VERSE(8), CHORUS(8), BRIDGE(8), OUTRO(4) }
    val FORM = listOf(Part.INTRO, Part.VERSE, Part.CHORUS, Part.VERSE, Part.CHORUS, Part.BRIDGE, Part.CHORUS, Part.OUTRO)

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 10)

    /** Per mood: tempo, minor, drum drive 0..1, lead duty, arpeggio speed (notes per eighth). */
    private data class Feel(val tempo: Int, val minor: Boolean, val drums: Double, val duty: Double, val arp: Int)
    private fun feel(m: Mood) = when (m) {
        Mood.CALM -> Feel(96, false, .35, .25, 1)
        Mood.TAVERN -> Feel(138, false, .9, .5, 2)
        Mood.FOREST -> Feel(108, false, .45, .25, 1)
        Mood.MYSTERY -> Feel(92, true, .4, .125, 2)
        Mood.DANGER -> Feel(126, true, .8, .25, 2)
        Mood.BATTLE -> Feel(156, true, 1.0, .5, 2)
        Mood.SAD -> Feel(78, true, .25, .25, 1)
        Mood.ROMANCE -> Feel(88, false, .3, .125, 1)
        Mood.NIGHT -> Feel(84, true, .3, .125, 1)
        Mood.CAMPFIRE -> Feel(112, false, .55, .25, 1)
    }

    fun moodOf(s: Song): Mood = runCatching { Mood.valueOf(s.mood.uppercase()) }.getOrElse { MusicSynth.moodOf(s.title + " " + s.lyrics + " " + s.mood) }

    /** Fills gaps in what the model sent (or builds a whole song from a mood alone). */
    fun normalize(s: Song): Song {
        val f = feel(moodOf(s))
        val rnd = Random(s.seed.takeIf { it != 0 } ?: (s.title + s.lyrics).hashCode())
        val motif = s.motif.take(8).map { it?.coerceIn(-3, 9) }.takeIf { m -> m.size == 8 && m.count { it != null } >= 4 } ?: inventMotif(rnd)
        return s.copy(
            mood = moodOf(s).name, tempo = s.tempo.takeIf { it in 60..180 } ?: f.tempo,
            root = Math.floorMod(s.root, 12), motif = motif, seed = s.seed.takeIf { it != 0 } ?: rnd.nextInt(1, Int.MAX_VALUE),
        )
    }

    /** A singable little line: chord tones on the strong beats, steps in between, one breath. */
    fun inventMotif(rnd: Random): List<Int?> {
        val out = mutableListOf<Int?>()
        var d = listOf(0, 2, 4).random(rnd)
        for (i in 0 until 8) {
            if (i == 7 && rnd.nextInt(3) == 0) { out += null; continue }
            if (i % 4 == 0) d = listOf(0, 2, 4, 7).minByOrNull { abs(it - d) + rnd.nextInt(3) }!!
            else d = (d + listOf(-2, -1, -1, 1, 1, 2).random(rnd)).coerceIn(-2, 8)
            out += d
        }
        return out
    }

    private fun barsOf(s: Song) = FORM.sumOf { it.bars }
    private fun eighthSec(s: Song) = 30.0 / s.tempo
    fun durationMs(song: Song): Long { val s = normalize(song); return (barsOf(s) * 8 * eighthSec(s) * 1000).toLong() + 1500 }

    /** Chord roots (scale degrees, one per bar) of a part – also what the Notenbuch prints above the staff. */
    fun progression(p: Part, minor: Boolean): IntArray = when (p) {
        Part.INTRO, Part.OUTRO -> if (minor) intArrayOf(0, 5, 6, 0) else intArrayOf(0, 3, 4, 0)
        Part.VERSE -> if (minor) intArrayOf(0, 5, 2, 6) else intArrayOf(0, 4, 5, 3)
        Part.CHORUS -> if (minor) intArrayOf(5, 6, 0, 0) else intArrayOf(3, 4, 0, 5)
        Part.BRIDGE -> if (minor) intArrayOf(3, 4, 5, 4) else intArrayOf(5, 3, 1, 4)
    }

    /** One note on a voice: start/length in eighths, MIDI pitch, volume 0..1. */
    data class Note(val at: Int, val len: Int, val midi: Int, val vol: Double)
    class Score(val lead: List<Note>, val arp: List<Note>, val bass: List<Note>, val drums: List<Pair<Int, Char>>, val eighths: Int, val chorusAt: List<Int>)

    /** The whole arrangement as notes – deterministic from the song. */
    fun compose(song: Song): Score {
        val s = normalize(song)
        val f = feel(moodOf(s))
        val scale = if (s.minor) MINOR else MAJOR
        val rnd = Random(s.seed)
        val tonic = 60 + s.root                          // middle C + key
        fun pitch(degree: Int, base: Int): Int {
            val o = Math.floorDiv(degree, 7); val i = Math.floorMod(degree, 7)
            return base + scale[i] + 12 * o
        }
        val lead = mutableListOf<Note>(); val arp = mutableListOf<Note>(); val bass = mutableListOf<Note>()
        val drums = mutableListOf<Pair<Int, Char>>(); val chorusAt = mutableListOf<Int>()
        var t = 0
        val lastChorus = FORM.lastIndexOf(Part.CHORUS)
        FORM.forEachIndexed { pi, part ->
            val key = if (pi == lastChorus || (pi > lastChorus && part == Part.OUTRO)) tonic + 2 else tonic   // last chorus a step up
            if (part == Part.CHORUS) chorusAt += t
            val prog = progression(part, s.minor)
            // The motif for this part: the verse as written, the chorus higher, the bridge turned upside down.
            val motif = when (part) {
                Part.CHORUS -> s.motif.map { it?.plus(2) }
                Part.BRIDGE -> s.motif.map { it?.let { d -> 4 - d } }
                else -> s.motif
            }
            for (bar in 0 until part.bars) {
                val chord = prog[bar % prog.size]
                val start = t + bar * 8
                val phraseEnd = bar % 4 == 3
                // ---- lead melody (not in the intro; the outro hums the motif once more, softly)
                if (part != Part.INTRO && !(part == Part.OUTRO && bar >= 2)) {
                    val vol = when (part) { Part.CHORUS -> .9; Part.OUTRO -> .5; else -> .75 }
                    var i = 0
                    while (i < 8) {
                        val d0 = motif[i]
                        if (d0 == null) { i++; continue }
                        // Strong beats land on the chord; a phrase ends on a long chord tone.
                        var d = d0 + chord
                        if (i % 4 == 0) d = listOf(chord, chord + 2, chord + 4, chord + 7).minByOrNull { abs(it - d) }!!
                        if (phraseEnd && i >= 4) { lead += Note(start + 4, 4, pitch(chord + (if (bar % 8 == 7) 0 else 2), key + 12), vol); break }
                        var len = 1
                        while (i + len < 8 && motif[i + len] == d0 && (i + len) % 4 != 0) len++
                        // Chorus: the second half breathes with longer notes.
                        if (part == Part.CHORUS && i >= 4 && len == 1 && i + 1 < 8 && motif[i + 1] != null && rnd.nextInt(3) == 0) len = 2
                        lead += Note(start + i, len, pitch(d, key + 12), vol)
                        i += len
                    }
                }
                // ---- arpeggio: broken chord (verse) or fast chip arpeggio (chorus/bridge)
                val tones = intArrayOf(chord, chord + 2, chord + 4)
                val arpVol = if (part == Part.INTRO || part == Part.OUTRO) .45 else .32
                for (e in 0 until 8) {
                    val sub = if (part == Part.CHORUS || part == Part.BRIDGE) f.arp else 1
                    for (k in 0 until sub) arp += Note((start + e) * 2 + k * (2 / sub), 2 / sub, pitch(tones[(e * sub + k) % 3], key), arpVol)   // arp in sixteenths
                }
                // ---- bass: root on beats, octave bounce in the chorus
                val root = pitch(chord, key - 24)
                if (part == Part.CHORUS || f.drums > .7) for (e in 0 until 8) bass += Note(start + e, 1, if (e % 2 == 1) root + 12 else root, .9)
                else for (q in 0 until 4) bass += Note(start + q * 2, 2, if (q == 3 && rnd.nextBoolean()) pitch(chord + 4, key - 24) else root, .9)
                // ---- drums
                if (part != Part.INTRO || bar >= 2) for (e in 0 until 8) {
                    val drive = f.drums * (if (part == Part.CHORUS) 1.0 else if (part == Part.OUTRO || part == Part.INTRO) .5 else .8)
                    if (e == 0 || (e == 5 && drive > .5)) drums += (start + e) to 'k'
                    if ((e == 2 || e == 6) && drive > .3) drums += (start + e) to 's'
                    if (drive > .15 && (e % 2 == 0 || drive > .6)) drums += (start + e) to 'h'
                    if (bar == part.bars - 1 && e >= 6 && drive > .5) drums += (start + e) to 's'   // fill into the next part
                }
            }
            t += part.bars * 8
        }
        return Score(lead, arp, bass, drums, t, chorusAt)
    }

    private fun hz(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)

    /** Renders the whole song to 16-bit mono PCM at [RATE]. */
    fun render(song: Song): ShortArray {
        val s = normalize(song)
        val f = feel(moodOf(s))
        val sc = compose(s)
        val eighth = eighthSec(s) * RATE
        val total = (sc.eighths * eighth).toInt() + RATE * 3 / 2
        val mix = FloatArray(total)
        fun at(e: Int) = (e * eighth).toInt()

        // Pulse: duty cycle square, 4-bit volume steps, short decay to a sustain, vibrato on long notes.
        fun pulse(n: Note, duty: Double, unit: Double, gain: Double, vibrato: Boolean) {
            val a = (n.at * unit).toInt(); val len = (n.len * unit).toInt(); val f0 = hz(n.midi)
            var ph = 0.0
            for (i in 0 until minOf(len, total - a)) {
                val tt = i.toDouble() / RATE
                val env = (if (tt < .02) 1.0 else maxOf(.55, 1.0 - (tt - .02) * 2.5)) * (if (i > len - 220) (len - i) / 220.0 else 1.0)
                val vib = if (vibrato && tt > .18) 1 + .006 * sin(2 * PI * 5.5 * tt) else 1.0
                ph += f0 * vib / RATE; ph -= ph.toLong()
                val v = (Math.round(env * n.vol * 15) / 15.0)
                mix[a + i] += ((if (ph < duty) 1.0 else -1.0) * v * gain).toFloat()
            }
        }
        val chorus = sc.chorusAt.flatMap { c -> c until c + 64 }.toSet()   // the chorus sounds fuller: wider duty
        sc.lead.forEach { n -> pulse(n, if (n.at in chorus) minOf(.5, f.duty * 2) else f.duty, eighth, .16, n.len >= 2) }
        sc.arp.forEach { n -> pulse(n, .125, eighth / 2, .07, false) }

        // Triangle bass: the NES's 4-bit stepped triangle (32 steps per cycle), no volume control – on or off.
        sc.bass.forEach { n ->
            val a = at(n.at); val len = (n.len * eighth * .9).toInt(); val f0 = hz(n.midi)
            var ph = 0.0
            for (i in 0 until minOf(len, total - a)) {
                ph += f0 / RATE; ph -= ph.toLong()
                val step = (ph * 32).toInt()
                val tri = (if (step < 16) step else 31 - step) / 7.5 - 1.0
                mix[a + i] += (tri * .2 * (if (i > len - 150) (len - i) / 150.0 else 1.0)).toFloat()
            }
        }

        // Noise: a 15-bit LFSR clocked at different rates (low = kick/snare body, high = hi-hat).
        var lfsr = 1
        fun noise(): Double { val b = (lfsr xor (lfsr shr 1)) and 1; lfsr = (lfsr shr 1) or (b shl 14); return if (lfsr and 1 == 0) 1.0 else -1.0 }
        sc.drums.forEach { (e, kind) ->
            val a = at(e)
            when (kind) {
                'k' -> { var ph = 0.0; val n = (RATE * .12).toInt()
                    for (i in 0 until minOf(n, total - a)) { val tt = i.toDouble() / RATE; ph += (150 * (1 - tt * 6).coerceAtLeast(.3)) / RATE
                        mix[a + i] += ((if (ph % 1 < .5) 1.0 else -1.0) * .2 * (1 - i.toDouble() / n)).toFloat() } }
                's' -> { val n = (RATE * .11).toInt(); var hold = 0.0
                    for (i in 0 until minOf(n, total - a)) { if (i % 3 == 0) hold = noise(); mix[a + i] += (hold * .13 * (1 - i.toDouble() / n).pow(2)).toFloat() } }
                'h' -> { val n = (RATE * .03).toInt()
                    for (i in 0 until minOf(n, total - a)) mix[a + i] += (noise() * .05 * (1 - i.toDouble() / n)).toFloat() }
            }
        }

        // Gentle fade in/out, a soft one-pole low-pass against harshness, and a soft clip.
        val out = ShortArray(total)
        var lp = 0.0
        val fadeIn = RATE / 2; val fadeOut = (eighth * 16).toInt()
        val end = (sc.eighths * eighth).toInt()
        for (i in 0 until total) {
            lp += (mix[i] - lp) * .55
            var v = lp
            if (i < fadeIn) v *= i.toDouble() / fadeIn
            if (i > end - fadeOut) v *= ((end + RATE / 2 - i).toDouble() / (fadeOut + RATE / 2)).coerceIn(0.0, 1.0)
            v = v / (1 + abs(v) * .6)
            out[i] = (v * 30000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    /** A standard 16-bit mono WAV file. */
    fun wav(pcm: ShortArray, rate: Int = RATE): ByteArray {
        val data = pcm.size * 2
        val b = java.nio.ByteBuffer.allocate(44 + data).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + data); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1); b.putInt(rate); b.putInt(rate * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(data)
        pcm.forEach { b.putShort(it) }
        return b.array()
    }

    /** Musicians compose: Liadan, and anyone whose job or hobby is music. */
    fun canCompose(c: app.velthar.data.Character): Boolean {
        if (c.fromTemplate == "juna") return true
        val cats = app.velthar.data.Templates.companion(c.fromTemplate)?.categories.orEmpty() + c.categories.filterValues { it.isNotBlank() }
        val t = (cats["Job"].orEmpty() + " " + cats["Hobbys"].orEmpty() + " " + c.tagline).lowercase()
        return Regex("bard|barde|musik|sänger|gesang|singer|komponist|composer|spielmann|lautenspiel|liedermach|songwrit|\\bdj\\b").containsMatchIn(t)
    }
}
