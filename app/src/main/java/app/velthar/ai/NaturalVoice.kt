package app.velthar.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import app.velthar.data.Character
import app.velthar.data.tr
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ArrayBlockingQueue
import kotlin.math.abs

/**
 * Natural offline voices: Supertonic 3, one model with ten voices for 31 languages, run by sherpa-onnx on the phone.
 *
 * Chosen by measurement (2026-12-23, Whisper large-v3-turbo wrote down what it heard): 92–97 % of the words of three
 * hard German sentences, and 90–100 % of the course sentences in all seven languages. The Piper voices before it reached
 * 85–95 %, dropped the "ch" of "ich", sounded flat at 16 kHz and spoke German only. Five steps are as clear as eight.
 */
object NaturalVoice {
    private const val TAG = "VeltharVoice"
    // Pinned revision and checksums: what was measured is what players get.
    private const val BASE = "https://huggingface.co/csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11/resolve/cca5a0e6c96e1d2c720986bf7e75fcc81dee3ae4"
    internal class Part(val name: String, val size: Long, val sha: String)
    internal val PARTS = listOf(
        Part("duration_predictor.int8.onnx", 3_700_147, "c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db"),
        Part("text_encoder.int8.onnx", 36_416_150, "c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff"),
        Part("tts.json", 8_253, "42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09"),
        Part("unicode_indexer.bin", 262_144, "8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30"),
        Part("vector_estimator.int8.onnx", 78_400_833, "20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd"),
        Part("vocoder.int8.onnx", 25_991_073, "e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152"),
        Part("voice.bin", 517_168, "67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8"),
    )
    val SIZE_MB = (PARTS.sumOf { it.size } / 1_000_000).toInt()

    /** One of the ten voices; [sid] is its number in the model, the words describe the measured pitch. */
    data class Speaker(val id: String, val sid: Int, val name: String, val de: String, val en: String, val female: Boolean) {
        val label: String get() = "$name (${tr(de, en)})"
    }
    val VOICES = listOf(
        Speaker("f1", 0, "Nora", "weiblich, mittel", "female, medium", true), Speaker("f2", 1, "Lina", "weiblich, hell", "female, bright", true),
        Speaker("f3", 2, "Vera", "weiblich, tief, ruhig", "female, low, calm", true), Speaker("f4", 3, "Mira", "weiblich, hell, zügig", "female, bright, brisk", true),
        Speaker("f5", 4, "Edda", "weiblich, tief", "female, low", true),
        Speaker("m1", 5, "Jonas", "männlich, hell", "male, bright", false), Speaker("m2", 6, "Bruno", "männlich, tief", "male, deep", false),
        Speaker("m3", 7, "Viktor", "männlich, tief, zügig", "male, deep, brisk", false), Speaker("m4", 8, "Emil", "männlich, mittel", "male, medium", false),
        Speaker("m5", 9, "Aron", "männlich, sehr tief", "male, very deep", false),
    )
    private const val NARRATOR = "m4"
    /** What players chose among the old voices keeps its kind. */
    private val OLD = mapOf("kerstin" to "f1", "eva" to "f2", "thorsten" to "m1", "karlsson" to "m2")
    fun voice(id: String?) = VOICES.firstOrNull { it.id == (OLD[id] ?: id) }

    /** Template companions have a fitting voice; everyone else gets a steady one by id. */
    private val TEMPLATE_VOICE = mapOf(
        "ysolde" to "f3", "brann" to "m2", "mirelle" to "f5", "kaelen" to "m3", "pim" to "f2",
        "dagny" to "f1", "sorrel" to "f5", "aurel" to "m4", "vex" to "f4", "juna" to "f2", "harrik" to "m5",
    )

    // ---------------------------------------------------------------- storage
    private fun root(ctx: Context) = File(ctx.filesDir, "voices")
    private fun dir(ctx: Context) = File(root(ctx), "supertonic3")
    fun installed(ctx: Context) = File(dir(ctx), ".complete").exists()

    fun delete(ctx: Context) { release(); dir(ctx).deleteRecursively() }

    /** The Piper voices up to 0.27 (up to 240 MB) can't be played any more: their files go. True if there were any. */
    fun dropOld(ctx: Context): Boolean =
        (OLD.keys + "espeak-ng-data").map { File(root(ctx), it) }.filter { it.exists() }.onEach { it.deleteRecursively() }.isNotEmpty()

    /** Downloads the voices; an interrupted download goes on where it stopped, and nothing unchecked is ever used. */
    suspend fun install(ctx: Context, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val total = PARTS.sumOf { it.size }
        var done = 0L
        dir(ctx).mkdirs()
        for (p in PARTS) {
            val target = File(dir(ctx), p.name); val part = File(target.path + ".part")
            if (target.length() == p.size) { done += p.size; continue }
            if (part.length() > p.size) part.delete()
            if (part.length() < p.size) {
                val c = (URL("$BASE/${p.name}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000; readTimeout = 60_000
                    if (part.length() > 0) setRequestProperty("Range", "bytes=${part.length()}-")
                }
                try {
                    check(c.responseCode in 200..299) { "HTTP ${c.responseCode}: ${p.name}" }
                    val goOn = c.responseCode == 206
                    var have = if (goOn) part.length() else 0L
                    c.inputStream.use { input -> java.io.FileOutputStream(part, goOn).use { out ->
                        val buf = ByteArray(1 shl 16); var shown = -1
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            ensureActive()
                            out.write(buf, 0, n); have += n
                            val pct = ((done + have) * 100 / total).toInt(); if (pct != shown) { shown = pct; onProgress(pct / 100f) }
                        }
                    } }
                } finally { c.disconnect() }
            }
            if (sha256(part) != p.sha) { part.delete(); error(tr("Download beschädigt, bitte noch einmal versuchen.", "The download was damaged, please try again.")) }
            check(part.renameTo(target)) { "rename ${p.name}" }
            done += p.size
        }
        File(dir(ctx), ".complete").writeText("ok")
        onProgress(1f)
    }
    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256"); val buf = ByteArray(1 shl 16)
        f.inputStream().use { i -> while (true) { val n = i.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    // ---------------------------------------------------------------- choosing
    /** The voice of a character (null = narrator): the player's choice, the template's, or a steady one by id. */
    fun voiceFor(c: Character?): Speaker = voice(c?.voice) ?: voice(if (c == null) NARRATOR else TEMPLATE_VOICE[c.fromTemplate])
        ?: VOICES[abs((c!!.fromTemplate ?: c.id).hashCode() % VOICES.size)]

    /** Small tempo differences keep characters sharing a voice apart. */
    fun speedFor(c: Character?): Float {
        if (c == null) return 0.97f
        val extro = (c.traits["extro"] ?: 0) / 25f
        val dominant = (c.traits["dominant"] ?: 0) / 10f
        return (1.0f + extro * 0.06f - dominant * 0.05f).coerceIn(0.9f, 1.1f)
    }

    // ---------------------------------------------------------------- speaking
    private var engine: OfflineTts? = null
    private val lock = Any()
    @Volatile private var worker: Thread? = null
    @Volatile private var track: AudioTrack? = null

    private fun engine(ctx: Context): OfflineTts = engine ?: dir(ctx).let { d ->
        fun f(n: String) = File(d, n).path
        OfflineTts(config = OfflineTtsConfig(model = OfflineTtsModelConfig(
            supertonic = OfflineTtsSupertonicModelConfig(f("duration_predictor.int8.onnx"), f("text_encoder.int8.onnx"), f("vector_estimator.int8.onnx"),
                f("vocoder.int8.onnx"), f("tts.json"), f("unicode_indexer.bin"), f("voice.bin")),
            numThreads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4),
        ))).also { engine = it }
    }

    /** One sentence as sound. [lang] matters: the same letters are read quite differently in French and in German. */
    internal fun sound(ctx: Context, s: Speaker, text: String, lang: String, speed: Float) = synchronized(lock) {
        engine(ctx).generateWithConfig(text, GenerationConfig(sid = s.sid, speed = speed, numSteps = STEPS, extra = mapOf("lang" to lang)))
    }
    private const val STEPS = 5

    /** Sentences, so the first one plays while the next is being made. */
    fun sentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?…])[\"»«“”']*\\s+|\\n+")).map { it.trim() }.filter { it.any(Char::isLetterOrDigit) }

    /** The pieces to make one after the other. A long first sentence is cut at a comma, so the voice starts sooner. */
    fun pieces(parts: List<Pair<String, String>>): List<Pair<String, String>> {
        val all = parts.flatMap { (t, l) -> sentences(t).map { it to l } }
        val (first, lang) = all.firstOrNull() ?: return all
        val cut = if (first.length < 90) -1 else Regex("[,;:–] ").findAll(first).map { it.range.first + 1 }.firstOrNull { it >= 30 && first.length - it >= 20 } ?: -1
        return if (cut < 0) all else listOf(first.take(cut) to lang, first.drop(cut).trim() to lang) + all.drop(1)
    }

    /** Reads [parts] (text to language code) aloud. False if the voices aren't on the phone. */
    fun speak(ctx: Context, s: Speaker, parts: List<Pair<String, String>>, speed: Float, onError: (String) -> Unit): Boolean {
        if (!installed(ctx)) return false
        val todo = pieces(parts).ifEmpty { return true }
        stop()
        Speech.started("natural")
        val run = ++runs
        // Each run checks it's still the current one: a stop (or a newer reply) makes an older run bow out quietly.
        fun live() = run == runs && !Thread.currentThread().isInterrupted
        worker = Thread({
            var t: AudioTrack? = null; var maker: Thread? = null
            try {
                // One thread makes the sentences, this one plays them: no gaps, even though making one takes a while.
                val ready = ArrayBlockingQueue<Any>(3)
                maker = Thread({
                    try {
                        for ((text, lang) in todo) { if (run != runs) break; sound(ctx, s, text, lang, speed).let { ready.put(it) } }
                        ready.put(Unit)
                    } catch (_: InterruptedException) {
                    } catch (e: Throwable) { runCatching { ready.put(e) } }
                }, "velthar-voice-maker").apply { isDaemon = true; start() }
                while (live()) {
                    val a = ready.take()
                    if (a is Throwable) throw a
                    if (a !is com.k2fsa.sherpa.onnx.GeneratedAudio) break
                    if (!live()) break
                    val out = t ?: player(a.sampleRate).also { p ->
                        t = p
                        synchronized(this) { if (!live()) { p.release(); return@Thread }; track = p }
                        while (Speech.paused && live()) Thread.sleep(120)
                        p.play()
                    }
                    while (Speech.paused && live()) Thread.sleep(120)
                    if (!live()) break
                    out.write(a.samples, 0, a.samples.size, AudioTrack.WRITE_BLOCKING)
                    val rest = FloatArray(a.sampleRate / 5)   // a breath between sentences
                    out.write(rest, 0, rest.size, AudioTrack.WRITE_BLOCKING)
                }
                // Let the last sentence finish before releasing the track.
                if (live()) Thread.sleep(500)
                synchronized(this) {
                    if (t != null && track === t) { runCatching { t!!.stop(); t!!.release() }; track = null }
                    if (run == runs) Speech.ended("natural")
                }
            } catch (_: InterruptedException) {
            } catch (e: Throwable) {
                // Stopped from outside (track released mid-write): that's the stop button, not a failure.
                if (!live()) return@Thread
                Log.w(TAG, "natural voice failed", e)
                stop()
                onError(tr("Natürliche Stimme fehlgeschlagen: ", "Natural voice failed: ") + (e.message ?: e.javaClass.simpleName))
            } finally { maker?.interrupt() }
        }, "velthar-voice").apply { isDaemon = true; start() }
        return true
    }
    private fun player(rate: Int) = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT), rate * 2))
        .setTransferMode(AudioTrack.MODE_STREAM).build()

    @Volatile private var runs = 0

    fun stop() {
        synchronized(this) {
            runs++   // any running sentence loop notices and ends without an error
            worker?.interrupt(); worker = null
            track?.let { runCatching { it.pause(); it.flush(); it.stop(); it.release() } }; track = null
        }
        Speech.ended("natural")
    }

    fun pause() { track?.let { runCatching { it.pause() } } }
    fun resume() { track?.let { runCatching { it.play() } } }

    /** Gives the model's memory back (about 250 MB); it loads again when someone speaks. */
    fun release() { stop(); synchronized(lock) { engine?.release(); engine = null } }
}
