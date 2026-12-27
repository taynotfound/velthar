package app.velthar.ai

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** Little sounds that make the app feel alive. Each one answers something the player did or earned. */
enum class Sfx {
    SEND,          // your message leaves: soft upward breath
    RECEIVE,       // a companion answers: two-note wooden chime
    PAGE,          // the narrator turns the page
    CHOICE,        // a story choice is picked: plucked string
    WARMER,        // affection rose: rising harp
    COOLER,        // affection fell: low falling notes
    COIN,          // coins: bright double ping
    ITEM,          // an item changed hands: pop and sparkle
    MILESTONE,     // relationship milestone / new stage: harp arpeggio with shimmer
    SECRET,        // a secret is revealed: inharmonic bell
    LEVEL_UP,      // level / skill up: little fanfare
    DICE,          // a die rattles over the table and comes to rest
}

/**
 * Pure-Kotlin sound design: Karplus-Strong plucks, bell partials and filtered noise, rendered once
 * into small buffers and cached. No samples, no licences, nothing to download.
 */
object SfxSynth {
    const val RATE = 22_050

    private fun hz(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)

    /** Karplus-Strong plucked string: a burst of noise in a short delay line that damps itself. */
    private fun pluck(out: DoubleArray, start: Int, midi: Int, gain: Double, damp: Double = 0.996, rnd: Random) {
        val n = (RATE / hz(midi)).toInt().coerceAtLeast(2)
        val line = DoubleArray(n) { rnd.nextDouble() * 2 - 1 }
        var i = 0; var prev = 0.0
        while (start + i < out.size) {
            val k = i % n
            val v = line[k]
            line[k] = damp * 0.5 * (v + prev); prev = v
            out[start + i] += v * gain
            i++
            if (i > RATE * 2) break
        }
    }

    /** Soft sine "marimba/bell" note with an exponential decay; [partials] = (ratio, level). */
    private fun tone(out: DoubleArray, start: Int, freq: Double, gain: Double, decay: Double, partials: List<Pair<Double, Double>> = listOf(1.0 to 1.0, 4.0 to 0.15)) {
        val len = (RATE * (5.0 / decay)).toInt()
        for (i in 0 until len) {
            val j = start + i; if (j >= out.size) break
            val t = i.toDouble() / RATE
            val attack = (t / 0.004).coerceAtMost(1.0)
            var v = 0.0
            for ((r, l) in partials) v += l * sin(2 * PI * freq * r * t) * exp(-t * decay * (1 + (r - 1) * 0.35))
            out[j] += v * gain * attack
        }
    }

    private fun noise(out: DoubleArray, start: Int, seconds: Double, gain: Double, from: Double, to: Double, rnd: Random) {
        val len = (RATE * seconds).toInt()
        var lp = 0.0; var hpPrev = 0.0; var hp = 0.0
        for (i in 0 until len) {
            val j = start + i; if (j >= out.size) break
            val p = i.toDouble() / len
            val cut = from + (to - from) * p                    // sweeping band = "whoosh"
            val x = rnd.nextDouble() * 2 - 1
            lp += (x - lp) * cut
            hp = 0.9 * (hp + lp - hpPrev); hpPrev = lp
            val env = sin(PI * p).pow(1.5)
            out[j] += hp * env * gain
        }
    }

    fun render(s: Sfx): FloatArray {
        val rnd = Random(s.ordinal + 11)
        val sec = when (s) { Sfx.MILESTONE, Sfx.SECRET, Sfx.LEVEL_UP -> 1.8; Sfx.WARMER, Sfx.COOLER -> 1.1; Sfx.DICE -> 0.75; else -> 0.6 }
        val o = DoubleArray((RATE * sec).toInt())
        fun at(t: Double) = (t * RATE).toInt()
        when (s) {
            Sfx.SEND -> { noise(o, 0, 0.16, 0.35, 0.05, 0.4, rnd); tone(o, at(0.05), hz(79), 0.18, 22.0) }
            Sfx.RECEIVE -> { tone(o, 0, hz(76), 0.30, 14.0); tone(o, at(0.09), hz(83), 0.26, 12.0) }
            Sfx.PAGE -> noise(o, 0, 0.28, 0.45, 0.02, 0.25, rnd)
            Sfx.CHOICE -> pluck(o, 0, 67, 0.45, 0.994, rnd)
            Sfx.WARMER -> listOf(72, 76, 79).forEachIndexed { i, m -> pluck(o, at(i * 0.085), m, 0.36, 0.997, rnd) }
            Sfx.COOLER -> listOf(64, 59).forEachIndexed { i, m -> tone(o, at(i * 0.16), hz(m), 0.26, 7.0, listOf(1.0 to 1.0, 2.0 to 0.1)) }
            Sfx.COIN -> { tone(o, 0, hz(83), 0.22, 18.0, listOf(1.0 to 1.0, 2.0 to 0.3, 3.0 to 0.12)); tone(o, at(0.07), hz(88), 0.24, 10.0, listOf(1.0 to 1.0, 2.0 to 0.3, 3.0 to 0.12)) }
            Sfx.ITEM -> { tone(o, 0, hz(60), 0.35, 40.0, listOf(1.0 to 1.0)); listOf(84, 88, 91).forEachIndexed { i, m -> tone(o, at(0.05 + i * 0.045), hz(m), 0.10, 16.0) } }
            Sfx.MILESTONE -> {
                listOf(60, 64, 67, 72, 76, 79, 84).forEachIndexed { i, m -> pluck(o, at(i * 0.07), m, 0.28, 0.998, rnd) }
                listOf(91, 96).forEachIndexed { i, m -> tone(o, at(0.5 + i * 0.12), hz(m), 0.06, 4.0) }
            }
            Sfx.SECRET -> listOf(0.0 to 69, 0.35 to 64).forEach { (t, m) ->
                tone(o, at(t), hz(m), 0.22, 2.6, listOf(1.0 to 1.0, 2.76 to 0.45, 5.4 to 0.25, 8.9 to 0.1))      // inharmonic = bell
            }
            Sfx.DICE -> listOf(0.0, 0.07, 0.13, 0.21, 0.31, 0.43, 0.5).forEachIndexed { i, t -> tone(o, at(t), 900.0 + rnd.nextDouble() * 900, 0.30 - i * 0.03, 75.0, listOf(1.0 to 1.0, 2.63 to 0.5)); noise(o, at(t), 0.02, 0.4 - i * 0.04, 0.5, 0.3, rnd) }
            Sfx.LEVEL_UP -> {
                listOf(0.0 to 67, 0.11 to 72, 0.22 to 76).forEach { (t, m) -> tone(o, at(t), hz(m), 0.2, 9.0, listOf(1.0 to 1.0, 2.0 to 0.35, 3.0 to 0.15)) }
                tone(o, at(0.36), hz(79), 0.22, 2.8, listOf(1.0 to 1.0, 2.0 to 0.35, 3.0 to 0.15))
                tone(o, at(0.36), hz(84), 0.12, 2.8)
            }
        }
        // Tiny room so nothing sounds bone-dry, then a soft limiter and a fade at the very end.
        val d = at(0.045)
        for (i in d until o.size) o[i] += o[i - d] * 0.22
        val fade = at(0.03)
        return FloatArray(o.size) { i ->
            val f = if (i > o.size - fade) (o.size - i).toDouble() / fade else 1.0
            (tanh(o[i] * 1.2) * 0.9 * f).toFloat()
        }
    }
}

/** Plays [SfxSynth] sounds. Short static buffers, cached after the first use; quiet failures. */
object SfxPlayer {
    @Volatile var enabled = true
    @Volatile var volume = 0.7f
    private val cache = java.util.concurrent.ConcurrentHashMap<Sfx, FloatArray>()
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "velthar-sfx").apply { isDaemon = true } }

    fun play(s: Sfx) {
        if (!enabled || volume <= 0f) return
        worker.execute {
            runCatching {
                val pcm = cache.getOrPut(s) { SfxSynth.render(s) }
                val v = volume
                val buf = FloatArray(pcm.size) { pcm[it] * v }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(SfxSynth.RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(buf.size * 4)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING)
                track.play()
                // Release once it has played; the worker stays free for the next sound.
                val ms = buf.size * 1000L / SfxSynth.RATE + 100
                Thread { Thread.sleep(ms); runCatching { track.stop() }; track.release() }.apply { isDaemon = true }.start()
            }
        }
    }
}
