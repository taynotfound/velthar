package app.velthar.ai

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** The moods a scene can have; each one is a little piece of generative ambient music. */
enum class Mood(val de: String, val en: String) {
    CALM("Ruhig", "Calm"), TAVERN("Taverne", "Tavern"), FOREST("Wald", "Forest"), MYSTERY("Geheimnis", "Mystery"),
    DANGER("Gefahr", "Danger"), BATTLE("Kampf", "Battle"), SAD("Trauer", "Sorrow"), ROMANCE("Romantik", "Romance"),
    NIGHT("Nacht", "Night"), CAMPFIRE("Lagerfeuer", "Campfire"),
}

/**
 * Pure-Kotlin generative music: soft chord pads, a bass, an optional plucked arpeggio and
 * nature noise (wind, rain, fire crackle). No samples, no licences, no download – just math.
 * Mood changes crossfade; everything runs through a gentle low-pass and soft limiter.
 */
class MusicSynth(private val sampleRate: Int = 22_050, seed: Int = 7) {
    private data class Style(
        val root: Double,                // Hz of the tonic (around A2–D3)
        val scale: IntArray,             // semitone steps of the scale
        val progression: IntArray,       // scale degrees of the chord roots
        val chordSeconds: Double,        // how long one chord lasts
        val arpEvery: Double,            // seconds between plucks (0 = no arpeggio)
        val bassPulse: Double,           // seconds between bass hits (0 = held bass)
        val pad: Double, val arp: Double, val bass: Double,
        val wind: Double, val rain: Double, val crackle: Double,
        val brightness: Double,          // low-pass amount 0..1
        val melody: Double = 0.0,        // a sung/played line over the chords (0 = none)
        val flute: Boolean = true,       // melody timbre: breathy flute, else plucked string
        val drums: Double = 0.0,         // soft frame drum + brush (tavern, battle)
        val drumEvery: Double = 0.0,     // seconds per drum step
        val reverb: Double = 0.35,       // room size feel 0..1
    )

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val MINOR = intArrayOf(0, 2, 3, 5, 7, 8, 10)
    private val DORIAN = intArrayOf(0, 2, 3, 5, 7, 9, 10)
    private val PHRYGIAN = intArrayOf(0, 1, 3, 5, 7, 8, 10)

    private fun styleOf(m: Mood) = when (m) {
        Mood.CALM -> Style(146.8, MAJOR, intArrayOf(0, 5, 3, 4), 6.0, 0.0, 0.0, .32, .0, .18, .05, .0, .0, .35, melody = .16, reverb = .55)
        Mood.TAVERN -> Style(196.0, MAJOR, intArrayOf(0, 3, 4, 0, 5, 3, 4, 4), 2.4, .3, 1.2, .2, .34, .22, .0, .0, .0, .6, melody = .14, flute = false, drums = .5, drumEvery = .4, reverb = .25)
        Mood.FOREST -> Style(164.8, DORIAN, intArrayOf(0, 6, 3, 0), 5.0, 1.1, 0.0, .28, .2, .14, .16, .0, .0, .4, melody = .12, reverb = .6)
        Mood.MYSTERY -> Style(130.8, PHRYGIAN, intArrayOf(0, 1, 0, 6), 7.0, 1.7, 0.0, .3, .14, .22, .08, .0, .0, .25, melody = .1, reverb = .75)
        Mood.DANGER -> Style(110.0, MINOR, intArrayOf(0, 5, 1, 0), 3.0, .0, .45, .28, .0, .3, .06, .0, .0, .3, drums = .3, drumEvery = .75, reverb = .5)
        Mood.BATTLE -> Style(110.0, MINOR, intArrayOf(0, 5, 6, 4), 1.6, .14, .27, .2, .24, .34, .0, .0, .0, .55, drums = .7, drumEvery = .2, reverb = .3)
        Mood.SAD -> Style(130.8, MINOR, intArrayOf(0, 5, 2, 6), 7.5, 1.6, 0.0, .32, .1, .16, .0, .08, .0, .28, melody = .17, reverb = .7)
        Mood.ROMANCE -> Style(174.6, MAJOR, intArrayOf(0, 5, 1, 4), 5.5, .55, 0.0, .3, .18, .14, .0, .0, .0, .45, melody = .17, reverb = .6)
        Mood.NIGHT -> Style(123.5, MINOR, intArrayOf(0, 3, 5, 0), 8.0, 2.4, 0.0, .26, .12, .14, .14, .0, .0, .2, melody = .1, reverb = .8)
        Mood.CAMPFIRE -> Style(146.8, MAJOR, intArrayOf(0, 4, 5, 3), 5.0, 1.3, 0.0, .24, .2, .14, .03, .0, .12, .35, melody = .12, flute = false, reverb = .35)
    }

    private val rnd = Random(seed)
    private var style = styleOf(Mood.CALM)
    private var next: Style? = null
    private var gain = 0.0                 // master fade (crossfades moods and start/stop)
    private var targetGain = 0.0
    private var t = 0.0                    // seconds since start
    private val padPhases = DoubleArray(8)
    private var bassPhase = 0.0
    private var arpPhase = 0.0; private var arpFreq = 0.0; private var arpEnv = 0.0; private var nextArp = 0.0; private var arpStep = 0
    private var bassEnv = 1.0; private var nextBass = 0.0
    private var lp = 0.0; private var windLp = 0.0; private var rainHp = 0.0; private var lastNoise = 0.0; private var crackleEnv = 0.0

    /** Karplus-Strong string: noise in a short delay line that damps itself – sounds like a real pluck. */
    private inner class Pluck {
        private val line = DoubleArray(sampleRate / 40)
        private var n = 2; private var k = 0; private var prev = 0.0; private var damp = 0.996
        fun hit(f: Double, d: Double = 0.996) {
            n = (sampleRate / f).toInt().coerceIn(2, line.size); damp = d
            for (i in 0 until n) line[i] = rnd.nextDouble() * 2 - 1
            k = 0; prev = 0.0
        }
        fun next(): Double {
            val v = line[k]; line[k] = damp * 0.5 * (v + prev); prev = v
            k = (k + 1) % n
            return v
        }
    }
    private val arpString = Pluck()
    private val melString = Pluck()

    // Melody: a short phrase of 3–6 notes walking the scale, landing on chord tones, then a breath.
    private var melDeg = 4; private var melFreq = 0.0; private var melEnv = 0.0; private var melTarget = 0.0
    private var melPhase = 0.0; private var nextMel = 2.0; private var phraseLeft = 0

    // Drums: a soft frame drum (pitch-dropping sine) and a brush (short noise).
    private var drumStep = 0; private var nextDrum = 0.0; private var kickEnv = 0.0; private var kickPhase = 0.0; private var brushEnv = 0.0

    // Reverb (Schroeder): four damped combs into two all-passes. Gives the room the music lacked.
    private val combs = intArrayOf(1116, 1188, 1277, 1356).map { DoubleArray(it * sampleRate / 44_100) }
    private val combIdx = IntArray(4); private val combLp = DoubleArray(4)
    private val alls = intArrayOf(556, 441).map { DoubleArray(it * sampleRate / 44_100) }
    private val allIdx = IntArray(2)
    private fun reverb(x: Double): Double {
        var sum = 0.0
        for (c in 0 until 4) {
            val buf = combs[c]; val i = combIdx[c]
            val y = buf[i]
            combLp[c] = y * 0.7 + combLp[c] * 0.3
            buf[i] = x + combLp[c] * 0.8
            combIdx[c] = (i + 1) % buf.size
            sum += y
        }
        var y = sum * 0.25
        for (a in 0 until 2) {
            val buf = alls[a]; val i = allIdx[a]
            val b = buf[i]
            buf[i] = y + b * 0.5
            y = b - y * 0.5
            allIdx[a] = (i + 1) % buf.size
        }
        return y
    }

    var mood: Mood = Mood.CALM
        private set

    fun setMood(m: Mood) { if (m != mood || targetGain == 0.0) { mood = m; next = styleOf(m); targetGain = 0.0 } }
    fun fadeOut() { next = null; targetGain = 0.0 }
    val silent: Boolean get() = gain < 1e-4 && targetGain == 0.0 && next == null

    private fun freq(s: Style, degree: Int, octave: Int = 0): Double {
        val n = s.scale.size
        val d = ((degree % n) + n) % n
        val semis = s.scale[d] + 12 * (octave + Math.floorDiv(degree, n))
        return s.root * 2.0.pow(semis / 12.0)
    }

    /** Fills [out] with samples in -1..1. */
    fun render(out: FloatArray) {
        val dt = 1.0 / sampleRate
        val fade = dt / 1.8                                  // ~1.8 s fades
        for (i in out.indices) {
            // Fade out, swap style at silence, fade back in: smooth mood changes.
            if (next != null && gain <= 1e-3) { style = next!!; next = null; targetGain = 1.0; t = 0.0; nextArp = 0.0; nextBass = 0.0; nextMel = 2.0; phraseLeft = 0; nextDrum = 0.0; drumStep = 0 }
            gain += (targetGain - gain).coerceIn(-fade, fade)
            val s = style

            // Chord: root, third, fifth (+ seventh for richer moods) of the current degree, slow crossfade between chords.
            val pos = t / s.chordSeconds
            val idx = pos.toInt()
            val frac = pos - idx
            val deg = s.progression[idx % s.progression.size]
            val blend = ((frac - 0.85) / 0.15).coerceIn(0.0, 1.0)
            val nextDeg = s.progression[(idx + 1) % s.progression.size]
            var pad = 0.0
            val chordA = intArrayOf(deg, deg + 2, deg + 4, deg + 6)
            val chordB = intArrayOf(nextDeg, nextDeg + 2, nextDeg + 4, nextDeg + 6)
            for (v in 0 until 4) {
                val fA = freq(s, chordA[v], 1); val fB = freq(s, chordB[v], 1)
                val f = fA + (fB - fA) * blend
                padPhases[v] = (padPhases[v] + f * dt) % 1.0
                padPhases[v + 4] = (padPhases[v + 4] + f * 1.004 * dt) % 1.0   // slight detune = warmth
                val w = if (v == 3) 0.5 else 1.0
                pad += w * (sin(2 * PI * padPhases[v]) + 0.6 * sin(2 * PI * padPhases[v + 4]) + 0.15 * sin(4 * PI * padPhases[v]))
            }
            pad *= 0.12 * (0.85 + 0.15 * sin(2 * PI * t / 9.0))         // slow breathing

            // Bass: held or pulsing root.
            if (s.bassPulse > 0 && t >= nextBass) { bassEnv = 1.0; nextBass = t + s.bassPulse }
            bassEnv = if (s.bassPulse > 0) bassEnv * exp(-dt * 3.5) else 1.0
            bassPhase = (bassPhase + freq(s, deg, -1) * dt) % 1.0
            val bass = sin(2 * PI * bassPhase) * bassEnv * 0.5

            // Arpeggio: plucked notes walking up and down the chord, some skipped for a human feel.
            if (s.arpEvery > 0 && t >= nextArp) {
                val pattern = intArrayOf(0, 2, 4, 7, 4, 2)
                if (rnd.nextDouble() > 0.15) { arpFreq = freq(s, deg + pattern[arpStep % pattern.size], 2); arpEnv = 1.0; arpString.hit(arpFreq, 0.995) }
                arpStep++
                nextArp = t + s.arpEvery * (if (rnd.nextDouble() < 0.2) 2 else 1)
            }
            arpEnv *= exp(-dt * 4.0)
            arpPhase = (arpPhase + arpFreq * dt) % 1.0
            // Plucked string body plus a whisper of sine so low notes keep their pitch.
            val arp = (arpString.next() * 0.8 + 0.25 * sin(2 * PI * arpPhase) * arpEnv) * 0.4

            // Melody: phrases with rests; each note picks a nearby scale step, phrase ends land on the chord root.
            var mel = 0.0
            if (s.melody > 0) {
                if (t >= nextMel) {
                    if (phraseLeft <= 0) {
                        phraseLeft = 3 + rnd.nextInt(4)
                        nextMel = t + s.chordSeconds * (0.5 + rnd.nextDouble())       // breathe between phrases
                        melTarget = 0.0
                    } else {
                        phraseLeft--
                        val step = listOf(-2, -1, -1, 1, 1, 2, 0)[rnd.nextInt(7)]
                        melDeg = if (phraseLeft == 0) deg + 7 else (melDeg + step).coerceIn(deg + 2, deg + 11)
                        melFreq = freq(s, melDeg, 1)
                        melTarget = 1.0
                        if (!s.flute) melString.hit(melFreq, 0.997)
                        val beat = if (s.arpEvery > 0) s.arpEvery * 2 else s.chordSeconds / 4
                        nextMel = t + beat * (if (rnd.nextDouble() < 0.3) 2 else 1)
                    }
                }
                if (s.flute) {
                    // Slow attack, gentle vibrato, a little breath noise.
                    melEnv += (melTarget - melEnv) * (if (melTarget > melEnv) dt / 0.08 else dt / 0.5)
                    if (t > nextMel - 0.12) melTarget = 0.0
                    melPhase = (melPhase + melFreq * (1 + 0.004 * sin(2 * PI * 5.0 * t)) * dt) % 1.0
                    mel = (sin(2 * PI * melPhase) + 0.18 * sin(4 * PI * melPhase) + 0.05 * (rnd.nextDouble() - 0.5)) * melEnv * 0.5
                } else mel = melString.next() * 0.45
            }

            // Drums: boom on the first step of four, brush taps between, the odd ghost note skipped.
            var drum = 0.0
            if (s.drums > 0) {
                if (t >= nextDrum) {
                    if (drumStep % 4 == 0 || (s.drumEvery < 0.3 && drumStep % 4 == 2)) { kickEnv = 1.0; kickPhase = 0.0 }
                    else if (rnd.nextDouble() > 0.25) brushEnv = 0.5 + 0.3 * rnd.nextDouble()
                    drumStep++; nextDrum = t + s.drumEvery
                }
                kickEnv *= exp(-dt * 9.0); brushEnv *= exp(-dt * 35.0)
                val kf = 48.0 + 70.0 * kickEnv * kickEnv
                kickPhase = (kickPhase + kf * dt) % 1.0
                drum = sin(2 * PI * kickPhase) * kickEnv * 0.9 + (rnd.nextDouble() * 2 - 1) * brushEnv * 0.18
            }

            // Nature: wind = slowly swelling low-passed noise, rain = high-passed noise, fire = random crackles.
            val noise = rnd.nextDouble() * 2 - 1
            windLp += (noise - windLp) * 0.02
            val wind = windLp * (0.6 + 0.4 * sin(2 * PI * t / 7.3)) * 3.0
            rainHp = 0.97 * (rainHp + noise - lastNoise); lastNoise = noise
            if (s.crackle > 0 && rnd.nextDouble() < 0.0004) crackleEnv = 0.6 + 0.4 * rnd.nextDouble()
            crackleEnv *= exp(-dt * 60.0)
            val crackle = noise * crackleEnv

            val tonal = s.pad * pad + s.bass * bass + s.arp * arp + s.melody * mel
            var x = tonal + s.drums * drum + s.wind * wind + s.rain * rainHp * 0.5 + s.crackle * crackle * 2
            lp += (x - lp) * (0.05 + 0.5 * s.brightness)                 // warm low-pass
            val wet = reverb(lp) * s.reverb * 0.9
            x = tanh((lp + wet) * 2.2) * 0.9 * gain                       // soft limiter + master fade
            out[i] = x.toFloat()
            t += dt
        }
    }

    companion object {
        private val CUES: List<Pair<Mood, Regex>> = listOf(
            Mood.BATTLE to "kampf|kämpf|angriff|greift an|schwert|klinge|pfeil|blut|schlacht|battle|fight|attack|sword|arrow",
            Mood.DANGER to "gefahr|bedroh|lauert|schatten bewegt|knurr|falle|flieh|verfolg|danger|threat|lurk|hunt|chase|trap",
            Mood.SAD to "trauer|weint|tränen|tod|tot\\b|verlor|abschied|grab|sad|cries|tears|death|grief|farewell",
            Mood.ROMANCE to "kuss|küss|zärtlich|verliebt|herz klopft|hand nimmt|lippen|romant|kiss|tender|in love|lips",
            Mood.CAMPFIRE to "lagerfeuer|feuerstelle|campfire",
            Mood.TAVERN to "gasthaus|taverne|schenke|wirtshaus|krug|bier|met\\b|tavern|\\binn\\b|ale|mead",
            Mood.MYSTERY to "rune|geheim|rätsel|nebel|ruine|höhle|magie|zauber|seltsam|mystery|secret|riddle|fog|ruins|cave|magic",
            Mood.FOREST to "wald|bäume|lichtung|moos|pilz|forest|trees|woods|clearing|moss",
            Mood.NIGHT to "nacht|mond|sterne|dunkel|night|moon|stars|dark",
        ).map { (m, r) -> m to Regex(r, RegexOption.IGNORE_CASE) }

        /** Reads the mood of a scene from its text (recent text first), its place and weather. */
        fun moodOf(recent: String, place: String = "", weather: String = ""): Mood {
            val all = "$recent\n$place\n$weather"
            // Urgent moods win if they appear in the latest text; otherwise the place sets the tone.
            CUES.take(4).firstOrNull { it.second.containsMatchIn(recent) }?.let { return it.first }
            CUES.drop(4).firstOrNull { it.second.containsMatchIn(all) }?.let { return it.first }
            return Mood.CALM
        }
    }
}
