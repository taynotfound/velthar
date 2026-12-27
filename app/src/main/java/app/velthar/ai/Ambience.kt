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
    val birds: Float = 0f, val crickets: Float = 0f, val hum: Float = 0f, val inside: Boolean = false, val floor: Floor = Floor.STONE,
)

/**
 * The sound of a place, made on the phone like the music: noise through filters for wind, rain and water, a babble without
 * words for people, crackle for a fire, whistles for birds. Everything glides, so that walking through a door is no cut.
 */
class AmbienceSynth(private val rate: Int = 22_050, seed: Int = 7) {
    private val rnd = Random(seed)
    @Volatile private var want = Scape()
    private val now = FloatArray(8)
    private var t = 0L
    private var windLow = 0.0; private var windLow2 = 0.0; private var rainLow = 0.0; private var rainDull = 0.0; private var waterLow = 0.0; private var waterLow2 = 0.0; private var rumble = 0.0
    private var drop = 0.0; private var dropFreq = 0.0; private var dropPhase = 0.0
    private var crackle = 0.0; private var crackleLow = 0.0
    private var chirp = -1.0; private var chirpFrom = 0.0; private var chirpTo = 0.0; private var chirpPhase = 0.0; private var chirpsLeft = 0; private var pause = 0.6
    /** People talking somewhere: each has a pitch, a throat (two resonances) and a rhythm of syllables. */
    private inner class Mouth(val pitch: Double, val pace: Double) {
        var phase = 0.0; var beat = rnd.nextDouble(); var loud = 0.0; var aim = 0.0; var f1 = 500.0; var f2 = 1400.0
        val a = DoubleArray(2); val b = DoubleArray(2); var bend = 1.0
        fun next(): Double {
            beat += pace / rate
            if (beat >= 1) { beat = 0.0; aim = if (rnd.nextInt(5) == 0) 0.0 else 0.4 + 0.6 * rnd.nextDouble(); f1 = 320 + 430 * rnd.nextDouble(); f2 = 950 + 1100 * rnd.nextDouble(); bend = 0.9 + 0.25 * rnd.nextDouble() }
            loud += (aim * sin(PI * beat) - loud) * 0.004
            phase += pitch * bend / rate; if (phase >= 1) phase -= 1
            val throat = (1 - 2 * phase) * 0.5 + (rnd.nextDouble() - 0.5) * 0.12
            return (ring(a, throat, f1) + 0.55 * ring(b, throat, f2)) * loud
        }
        private fun ring(s: DoubleArray, x: Double, f: Double): Double { val w = 2 * sin(PI * f / rate); s[0] += w * s[1]; val high = x - s[0] - 0.22 * s[1]; s[1] += w * high; return s[1] * 0.22 }
    }
    private val mouths = listOf(98.0 to 3.6, 124.0 to 4.4, 187.0 to 4.9, 214.0 to 4.1, 151.0 to 5.3).map { (p, v) -> Mouth(p, v) }
    private class Step(val sound: FloatArray, val gain: Float) { var at = 0 }
    private val steps = ArrayList<Step>()

    fun set(s: Scape) { want = s }
    fun fadeOut() { want = Scape(inside = want.inside, floor = want.floor) }
    val silent get() = now.all { it < 0.004f } && synchronized(steps) { steps.isEmpty() } && want.run { wind + rain + voices + fire + water + birds + crickets + hum } == 0f
    /** A foot comes down. */
    fun step(run: Boolean) { val s = Step(footfall(want.floor, rnd.nextInt(4), rate), if (run) 0.5f else 0.34f); synchronized(steps) { if (steps.size < 4) steps += s } }

    fun render(buf: FloatArray) {
        val w = want; val aim = floatArrayOf(w.wind, w.rain, w.voices, w.fire, w.water, w.birds, w.crickets, w.hum)
        val walls = if (w.inside) 1 else 0
        for (i in buf.indices) {
            if (i % 32 == 0) for (k in now.indices) now[k] += (aim[k] - now[k]) * 0.0022f
            val s = t.toDouble() / rate; t++
            val noise = rnd.nextDouble() * 2 - 1
            var v = 0.0
            if (now[0] > 0.002f) {
                val gust = 0.55 + 0.3 * sin(2 * PI * 0.071 * s) + 0.15 * sin(2 * PI * 0.193 * s + 1)
                windLow += (noise - windLow) * (0.018 + 0.03 * gust); windLow2 += (windLow - windLow2) * 0.06
                v += windLow2 * gust * now[0] * if (walls == 1) 0.9 else 2.1
            }
            if (now[1] > 0.002f) {
                rainLow += (noise - rainLow) * 0.35; rainDull += (noise - rainDull) * 0.05
                v += (if (walls == 1) rainDull * 0.42 else (noise - rainLow) * 0.075 + rainDull * 0.2) * now[1]
                if (rnd.nextDouble() < 26.0 * now[1] / rate) { drop = 0.5 + rnd.nextDouble() * 0.5; dropFreq = 900 + rnd.nextDouble() * 1900 }
                drop *= 1 - 95.0 / rate; dropPhase += dropFreq / rate; v += sin(2 * PI * dropPhase) * drop * drop * 0.05 * now[1]
            }
            if (now[2] > 0.002f) { var people = 0.0; for (m in mouths) people += m.next(); v += people * 0.34 * now[2] }
            if (now[3] > 0.002f) {
                rumble += (noise - rumble) * 0.012; v += rumble * 0.5 * now[3]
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
            buf[i] = v.toFloat()
        }
        synchronized(steps) {
            val it = steps.iterator()
            while (it.hasNext()) { val f = it.next(); val n = minOf(buf.size, f.sound.size - f.at); for (i in 0 until n) buf[i] += f.sound[f.at + i] * f.gain; f.at += n; if (f.at >= f.sound.size) it.remove() }
        }
        for (i in buf.indices) buf[i] = tanh(buf[i] * 1.5f) * 0.8f
    }

    companion object {
        private val feet = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
        /** One step on [floor]; four of each, so that a walk does not sound like a machine. */
        fun footfall(floor: Floor, which: Int, rate: Int = 22_050): FloatArray = feet.getOrPut((rate * 4 + floor.ordinal) * 4 + which) {
            val r = Random(floor.ordinal * 31 + which); val out = FloatArray((rate * if (floor == Floor.SNOW) 0.2 else 0.13).toInt()); var low = 0.0; var lower = 0.0
            val cut = when (floor) { Floor.STONE -> 0.30; Floor.SNOW -> 0.22; Floor.WOOD -> 0.13; Floor.GRASS -> 0.16 } * (0.9 + 0.2 * r.nextDouble()); val thud = (if (floor == Floor.WOOD) 118.0 else 82.0) * (0.92 + 0.16 * r.nextDouble())
            for (i in out.indices) {
                val s = i.toDouble() / rate; val p = i.toDouble() / out.size
                // Snow gives way grain by grain instead of answering with a click.
                val x = if (floor == Floor.SNOW) (if (r.nextInt(5) == 0) r.nextDouble() * 4 - 2 else 0.0) else r.nextDouble() * 2 - 1
                low += (x - low) * cut; lower += (low - lower) * 0.03
                val shape = when (floor) { Floor.SNOW -> sin(PI * p); Floor.GRASS -> sin(PI * p) * 0.6; else -> exp(-s * 48) }
                val body = when (floor) { Floor.WOOD -> 0.75; Floor.STONE -> 0.4; else -> 0.16 }
                out[i] = (((low - lower) * shape * 0.9 + sin(2 * PI * thud * s) * exp(-s * 34) * body) * minOf(1.0, i / 24.0) * minOf(1.0, (out.size - 1 - i) / 60.0)).toFloat()
            }
            out
        }
    }
}

/** Plays [AmbienceSynth] while you stand in a place in third person. Belongs to whoever [enter]ed last. */
object Ambience {
    private const val RATE = 22_050
    private val synth = AmbienceSynth(RATE)
    @Volatile private var owner: Any? = null
    @Volatile private var thread: Thread? = null

    @Synchronized fun enter(who: Any, scape: Scape) { owner = who; synth.set(scape); if (thread == null) start() }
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
