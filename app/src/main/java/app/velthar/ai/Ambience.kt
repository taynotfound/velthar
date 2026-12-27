package app.velthar.ai

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** What you walk on: decides how a step sounds. */
enum class Floor { STONE, SNOW, WOOD, GRASS }

/** What there is to hear at a place, each from 0 (nothing) to 1. */
data class Scape(
    val wind: Float = 0f, val rain: Float = 0f, val voices: Float = 0f, val fire: Float = 0f, val water: Float = 0f,
    val birds: Float = 0f, val crickets: Float = 0f, val hum: Float = 0f,
    /** A town at work: hammer, hooves, a shop door, somebody laughing. */
    val bustle: Float = 0f, val drip: Float = 0f, val thunder: Float = 0f, val inside: Boolean = false, val floor: Floor = Floor.STONE,
)

/**
 * The sound of a place, made on the phone like the music: noise through filters for wind, rain and water, a babble without
 * words for people, crackle for a fire, whistles for birds. Everything glides, so that walking through a door is no cut.
 */
class AmbienceSynth(private val rate: Int = 22_050, seed: Int = 7) {
    private val rnd = Random(seed)
    @Volatile private var want = Scape()
    private val now = FloatArray(11)
    /** How loud the whole place is: under a voice that reads aloud it steps back. */
    @Volatile var level = 1f
    private var levelNow = 1f
    private var t = 0L
    private var ping = 0.0; private var pingFreq = 0.0; private var pingPhase = 0.0; private val hall = DoubleArray(rate * 23 / 100); private var hallAt = 0
    private var roll = 0.0; private var rollUp = 0.0; private var rollLow = 0.0; private var rollLow2 = 0.0; private var nextRoll = 5.0
    private var windLow = 0.0; private var windLow2 = 0.0; private var rainLow = 0.0; private var rainDull = 0.0; private var waterLow = 0.0; private var waterLow2 = 0.0; private var rumble = 0.0
    private var drop = 0.0; private var dropFreq = 0.0; private var dropPhase = 0.0
    private var crackle = 0.0; private var crackleLow = 0.0
    private var chirp = -1.0; private var chirpFrom = 0.0; private var chirpTo = 0.0; private var chirpPhase = 0.0; private var chirpsLeft = 0; private var pause = 0.6
    /** People chatting somewhere: light, breathy voices that rise and fall in phrases and stop for breath, never one long low note. */
    private inner class Mouth(val pitch: Double, val pace: Double) {
        var phase = 0.0; var beat = rnd.nextDouble(); var loud = 0.0; var aim = 0.0; var f1 = 500.0; var f2 = 1600.0; var left = rnd.nextInt(8); var rest = 0; var tune = 1.0; var glide = 1.0
        val a = DoubleArray(2); val b = DoubleArray(2)
        fun next(): Double {
            beat += pace / rate
            if (beat >= 1) {
                beat = 0.0
                if (rest > 0) { rest--; aim = 0.0; if (rest == 0) { left = 4 + rnd.nextInt(8); tune = 1.12 + 0.12 * rnd.nextDouble() } }
                else if (--left <= 0) { rest = 3 + rnd.nextInt(9); aim = 0.0 }
                else { aim = 0.45 + 0.55 * rnd.nextDouble(); f1 = 380 + 420 * rnd.nextDouble(); f2 = 1300 + 1200 * rnd.nextDouble(); tune = (tune * 0.965).coerceAtLeast(0.88) * (0.95 + 0.1 * rnd.nextDouble()); if (left == 1 && rnd.nextInt(3) == 0) tune *= 1.25 }
            }
            loud += (aim * sin(PI * beat) - loud) * 0.012; glide += (tune - glide) * 0.0009
            phase += pitch * glide / rate; if (phase >= 1) phase -= 1
            val throat = (sin(2 * PI * phase) + 0.5 * sin(4 * PI * phase) + 0.3 * sin(6 * PI * phase) + 0.2 * sin(10 * PI * phase)) * 0.3 + (rnd.nextDouble() - 0.5) * 0.7
            return (0.6 * ring(a, throat, f1) + ring(b, throat, f2)) * loud
        }
        private fun ring(s: DoubleArray, x: Double, f: Double): Double { val w = 2 * sin(PI * f / rate); s[0] += w * s[1]; val high = x - s[0] - 0.3 * s[1]; s[1] += w * high; return s[1] * 0.3 }
    }
    private val mouths = listOf(168.0 to 5.6, 232.0 to 6.3, 205.0 to 5.9, 262.0 to 6.8, 149.0 to 5.2, 288.0 to 6.1, 190.0 to 6.6).map { (p, v) -> Mouth(p, v) }
    private var nextLife = 1.4
    private class Step(val sound: FloatArray, val gain: Float) { var at = 0 }
    private val steps = ArrayList<Step>()

    fun set(s: Scape) { want = s }
    fun fadeOut() { want = Scape(inside = want.inside, floor = want.floor) }
    val silent get() = now.all { it < 0.004f } && synchronized(steps) { steps.isEmpty() } && want.run { wind + rain + voices + fire + water + birds + crickets + hum + bustle + drip + thunder } == 0f
    /** A foot comes down. */
    fun step(run: Boolean) { val s = Step(footfall(want.floor, rnd.nextInt(4), rate), if (run) 0.3f else 0.2f); synchronized(steps) { if (steps.size < 6) steps += s } }

    fun render(buf: FloatArray) {
        val w = want; val aim = floatArrayOf(w.wind, w.rain, w.voices, w.fire, w.water, w.birds, w.crickets, w.hum, w.bustle, w.drip, w.thunder)
        val walls = if (w.inside) 1 else 0
        for (i in buf.indices) {
            if (i % 32 == 0) for (k in now.indices) now[k] += (aim[k] - now[k]) * 0.0022f
            val s = t.toDouble() / rate; t++
            val noise = rnd.nextDouble() * 2 - 1
            var v = 0.0
            if (now[0] > 0.002f) {
                val gust = 0.55 + 0.3 * sin(2 * PI * 0.071 * s) + 0.15 * sin(2 * PI * 0.193 * s + 1)
                windLow += (noise - windLow) * (0.018 + 0.03 * gust); windLow2 += (windLow - windLow2) * 0.02
                // The deep part is what howls: only the airy rest is left.
                v += (windLow - windLow2) * gust * now[0] * if (walls == 1) 0.25 else 0.8
            }
            if (now[1] > 0.002f) {
                rainLow += (noise - rainLow) * 0.35; rainDull += (noise - rainDull) * 0.05
                v += (if (walls == 1) rainDull * 0.42 else (noise - rainLow) * 0.075 + rainDull * 0.2) * now[1]
                if (rnd.nextDouble() < 26.0 * now[1] / rate) { drop = 0.5 + rnd.nextDouble() * 0.5; dropFreq = 900 + rnd.nextDouble() * 1900 }
                drop *= 1 - 95.0 / rate; dropPhase += dropFreq / rate; v += sin(2 * PI * dropPhase) * drop * drop * 0.05 * now[1]
            }
            if (now[2] > 0.002f) { var people = 0.0; for (m in mouths) people += m.next(); v += people * 0.42 * now[2] }
            if (now[3] > 0.002f) {
                rumble += (noise - rumble) * 0.012; v += rumble * 0.12 * now[3]
                if (rnd.nextDouble() < 9.0 / rate) crackle = 0.25 + rnd.nextDouble() * rnd.nextDouble()
                crackle *= 1 - 420.0 / rate; crackleLow += (noise * crackle - crackleLow) * 0.5; v += crackleLow * 0.5 * now[3]
            }
            if (now[4] > 0.002f) {
                val swell = 0.5 + 0.35 * sin(2 * PI * 0.13 * s) + 0.15 * sin(2 * PI * 0.31 * s)
                waterLow += (noise - waterLow) * (0.05 + 0.1 * swell); waterLow2 += (waterLow - waterLow2) * 0.4; v += waterLow2 * (0.22 + 0.5 * swell) * now[4] * 0.62
            }
            if (now[5] > 0.002f || chirp >= 0) {
                if (chirp < 0) { pause -= 1.0 / rate; if (pause <= 0) {
                    if (chirpsLeft <= 0) { chirpsLeft = 2 + rnd.nextInt(5); chirpFrom = 2300 + rnd.nextDouble() * 1900; chirpTo = chirpFrom * (0.75 + rnd.nextDouble() * 0.6) }
                    chirp = 0.0; chirpsLeft--
                } } else {
                    chirp += 1 / (rate * 0.085); chirpPhase += (chirpFrom + (chirpTo - chirpFrom) * chirp) / rate
                    if (chirp >= 1) { chirp = -1.0; pause = if (chirpsLeft > 0) 0.05 + rnd.nextDouble() * 0.06 else 1.2 + rnd.nextDouble() * 5 } else v += sin(2 * PI * chirpPhase) * sin(PI * chirp) * 0.07 * now[5]
                }
            }
            if (now[6] > 0.002f) for (k in 0..1) {
                val beat = (s * (1.15 + k * 0.27) + k * 0.4) % 1.0; if (beat < 0.32) v += sin(2 * PI * (4150.0 + k * 340) * s) * (0.5 - 0.5 * sin(2 * PI * 34 * s)) * sin(PI * beat / 0.32) * 0.028 * now[6]
            }
            if (now[7] > 0.002f) v += (sin(2 * PI * 50 * s) + 0.5 * sin(2 * PI * 100.4 * s) + 0.22 * sin(2 * PI * 150.9 * s) * (0.6 + 0.4 * sin(2 * PI * 0.23 * s))) * 0.05 * now[7]
            if (now[8] > 0.05f) {
                nextLife -= 1.0 / rate
                if (nextLife <= 0) { nextLife = 1.6 + rnd.nextDouble() * 3.6; val what = if (w.inside) Life.LAUGH else Life.entries[rnd.nextInt(Life.entries.size)]; synchronized(steps) { if (steps.size < 6) steps += Step(sound(what, rnd.nextInt(3), rate), now[8] * (0.55f + 0.45f * rnd.nextFloat())) } }
            }
            if (now[9] > 0.002f) {   // water falls from the roof of a cave, and the cave answers
                if (rnd.nextDouble() < 0.8 / rate) { ping = 0.6 + rnd.nextDouble() * 0.4; pingFreq = 780 + rnd.nextDouble() * 900; pingPhase = 0.0 }
                ping *= 1 - 24.0 / rate; pingFreq *= 1 + 0.9 / rate; pingPhase += pingFreq / rate
                val far = hall[hallAt]; val here = sin(2 * PI * pingPhase) * ping * ping * 0.11; hall[hallAt] = here * 0.55 + far * 0.52; hallAt = (hallAt + 1) % hall.size; v += (here + far) * now[9]
            }
            if (now[10] > 0.002f) {   // thunder, a good way off
                nextRoll -= 1.0 / rate; if (nextRoll <= 0) { nextRoll = 11 + rnd.nextDouble() * 16; roll = 0.7 + rnd.nextDouble() * 0.3 }
                roll *= 1 - 0.75 / rate; rollUp += (roll - rollUp) * 0.0004; rollLow += (noise - rollLow) * 0.03; rollLow2 += (rollLow - rollLow2) * 0.05
                v += rollLow2 * rollUp * (0.75 + 0.25 * sin(2 * PI * 1.7 * s) * sin(2 * PI * 0.6 * s)) * 2.4 * now[10]
            }
            buf[i] = v.toFloat()
        }
        synchronized(steps) {
            val it = steps.iterator()
            while (it.hasNext()) { val f = it.next(); val n = minOf(buf.size, f.sound.size - f.at); for (i in 0 until n) buf[i] += f.sound[f.at + i] * f.gain; f.at += n; if (f.at >= f.sound.size) it.remove() }
        }
        for (i in buf.indices) { levelNow += (level - levelNow) * 0.0004f; buf[i] = tanh(buf[i] * 1.5f) * 0.8f * levelNow }
    }

    private enum class Life { HAMMER, HOOVES, SHOP, LAUGH }

    companion object {
        private val life = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
        /** A moment of town life some houses away; three of each. */
        private fun sound(l: Life, which: Int, rate: Int): FloatArray = life.getOrPut((rate * 4 + l.ordinal) * 4 + which) {
            val r = Random(l.ordinal * 17 + which + 3); val out = DoubleArray((rate * if (l == Life.HOOVES) 2.4 else 1.5).toInt())
            fun ping(at: Double, f: Double, gain: Double, decay: Double, parts: List<Pair<Double, Double>>) { val from = (at * rate).toInt(); for (i in from until out.size) { val s = (i - from).toDouble() / rate; if (s * decay > 9) break; for ((k, g) in parts) out[i] += sin(2 * PI * f * k * s) * exp(-s * decay * (0.6 + 0.4 * k)) * g * gain * minOf(1.0, s * 900) } }
            when (l) {
                Life.HAMMER -> { val f = 1180.0 + which * 90; for (k in 0..2 + which % 2) ping(k * 0.34 + r.nextDouble() * 0.02, f, if (k % 2 == 0) 0.075 else 0.045, 11.0, listOf(1.0 to 1.0, 2.41 to 0.6, 3.9 to 0.3)) }
                Life.HOOVES -> { var at = 0.05; var k = 0; while (at < 2.1) { ping(at, if (k % 2 == 0) 640.0 else 520.0, 0.11 * sin(PI * at / 2.2), 55.0, listOf(1.0 to 1.0, 1.7 to 0.5)); at += if (k % 2 == 0) 0.16 else 0.2; k++ } }
                Life.SHOP -> for (k in 0..3) ping(k * 0.11 + r.nextDouble() * 0.03, 2093.0 * listOf(1.0, 1.26, 1.5, 1.26)[k], 0.032, 7.0, listOf(1.0 to 1.0, 2.0 to 0.2))
                Life.LAUGH -> { val p = 230.0 + which * 45; var a0 = 0.0; var a1 = 0.0; var ph = 0.0
                    for (i in out.indices) { val s = i.toDouble() / rate; val k = (s / 0.17).toInt(); if (k > 4) break; val q = (s % 0.17) / 0.17; ph += p * (1.25 - 0.06 * k) / rate
                        val x = (sin(2 * PI * ph) + 0.6 * sin(4 * PI * ph) + 0.4 * sin(6 * PI * ph)) * 0.35 + (r.nextDouble() - 0.5) * 0.5; val w = 2 * sin(PI * 820 / rate); a0 += w * a1; a1 += w * (x - a0 - 0.35 * a1); out[i] = a1 * sin(PI * minOf(1.0, q / 0.65)) * (1 - 0.15 * k) * 0.06 } }
            }
            val d = (0.09 * rate).toInt(); for (i in d until out.size) out[i] += out[i - d] * 0.25      // the houses answer
            FloatArray(out.size) { (out[it] * 2.2 * minOf(1.0, (out.size - 1 - it) / 400.0)).toFloat() }
        }
        private val feet = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
        /** One step on [floor]; four of each, so that a walk does not sound like a machine. */
        fun footfall(floor: Floor, which: Int, rate: Int = 22_050): FloatArray = feet.getOrPut((rate * 4 + floor.ordinal) * 4 + which) {
            val r = Random(floor.ordinal * 31 + which); val out = FloatArray((rate * if (floor == Floor.SNOW) 0.2 else 0.13).toInt()); var low = 0.0; var lower = 0.0
            val cut = when (floor) { Floor.STONE -> 0.30; Floor.SNOW -> 0.22; Floor.WOOD -> 0.13; Floor.GRASS -> 0.16 } * (0.9 + 0.2 * r.nextDouble()); val thud = (if (floor == Floor.WOOD) 172.0 else 140.0) * (0.92 + 0.16 * r.nextDouble())
            for (i in out.indices) {
                val s = i.toDouble() / rate; val p = i.toDouble() / out.size
                // Snow gives way grain by grain instead of answering with a click.
                val x = if (floor == Floor.SNOW) (if (r.nextInt(5) == 0) r.nextDouble() * 4 - 2 else 0.0) else r.nextDouble() * 2 - 1
                low += (x - low) * cut; lower += (low - lower) * 0.03
                val shape = when (floor) { Floor.SNOW -> sin(PI * p); Floor.GRASS -> sin(PI * p) * 0.6; else -> exp(-s * 48) }
                val body = when (floor) { Floor.WOOD -> 0.34; Floor.STONE -> 0.12; else -> 0.03 }
                out[i] = (((low - lower) * shape * 0.9 + sin(2 * PI * thud * s) * exp(-s * 34) * body) * minOf(1.0, i / 24.0) * minOf(1.0, (out.size - 1 - i) / 60.0)).toFloat()
            }
            out
        }
    }
}

/** Plays [AmbienceSynth] while you stand in a place in third person, or a story is there. Belongs to whoever [enter]ed last. */
object Ambience {
    private const val RATE = 22_050
    private val synth = AmbienceSynth(RATE)
    @Volatile private var owner: Any? = null
    @Volatile private var thread: Thread? = null

    @Synchronized fun enter(who: Any, scape: Scape, level: Float = 1f) { owner = who; synth.level = level; synth.set(scape); if (thread == null) start() }
    @Synchronized fun leave(who: Any) { if (owner !== who) return; owner = null; synth.fadeOut() }
    fun step(run: Boolean) { if (owner != null && thread != null) synth.step(run) }

    private fun start() {
        val track = runCatching {
            val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                // Short, so that a step is heard when the foot is down; whole 4-byte frames.
                .setBufferSizeInBytes((maxOf(min, RATE / 12 * 4) + 3) / 4 * 4)
                .setTransferMode(AudioTrack.MODE_STREAM).build()
        }.getOrNull() ?: return
        thread = Thread({
            val buf = FloatArray(RATE / 50); var faded = false
            try {
                track.play()
                while (true) { synth.render(buf); if (track.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING) < 0) break; if (owner == null && synth.silent) { faded = true; break } }
            } catch (_: Exception) {
            } finally {
                runCatching { track.stop() }; track.release()
                // Somebody came in just as the last sound died away: go on.
                synchronized(this) { thread = null; if (faded && owner != null) start() }
            }
        }, "velthar-ambience").apply { isDaemon = true; start() }
    }
}
