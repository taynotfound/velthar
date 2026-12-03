package app.velthar.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import app.velthar.data.Character
import app.velthar.data.tr
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

/**
 * Natural offline voices: Piper neural TTS run by sherpa-onnx on the phone.
 *
 * Chosen by measurement (2026-11-06): each candidate voice read the same sentence and Whisper
 * transcribed it. Thorsten 100 % of words right, Karlsson 89 %, Kerstin 84 %, Eva 76 %; the
 * 236-speaker MLS model scored 0–30 % (garbled) and is deliberately not offered.
 */
object NaturalVoice {
    private const val TAG = "VeltharVoice"
    private const val HF = "https://huggingface.co"

    data class Pack(val id: String, val de: String, val en: String, val female: Boolean, val repo: String, val file: String, val sizeMb: Int) {
        val label: String get() = tr(de, en)
    }

    val PACKS = listOf(
        Pack("thorsten", "Thorsten (männlich, klar)", "Thorsten (male, clear)", false, "csukuangfj/vits-piper-de_DE-thorsten-medium", "de_DE-thorsten-medium", 63),
        Pack("kerstin", "Kerstin (weiblich)", "Kerstin (female)", true, "csukuangfj/vits-piper-de_DE-kerstin-low", "de_DE-kerstin-low", 63),
        Pack("karlsson", "Karlsson (männlich, tief)", "Karlsson (male, deep)", false, "csukuangfj/vits-piper-de_DE-karlsson-low", "de_DE-karlsson-low", 63),
        Pack("eva", "Eva (weiblich, klein)", "Eva (female, small)", true, "csukuangfj/vits-piper-de_DE-eva_k-x_low", "de_DE-eva_k-x_low", 21),
    )
    fun pack(id: String?) = PACKS.firstOrNull { it.id == id }

    /** Template companions get a fitting voice; everyone else picks one by id among the installed packs. */
    private val TEMPLATE_VOICE = mapOf(
        "ysolde" to "kerstin", "brann" to "karlsson", "mirelle" to "eva", "kaelen" to "thorsten", "pim" to "eva",
        "dagny" to "kerstin", "sorrel" to "kerstin", "aurel" to "thorsten", "vex" to "eva", "juna" to "eva", "harrik" to "karlsson",
    )

    // ---------------------------------------------------------------- storage
    private fun root(ctx: Context) = File(ctx.filesDir, "voices")
    private fun dir(ctx: Context, p: Pack) = File(root(ctx), p.id)
    private fun espeak(ctx: Context) = File(root(ctx), "espeak-ng-data")
    fun installed(ctx: Context, p: Pack) = File(dir(ctx, p), ".complete").exists() && File(espeak(ctx), ".complete").exists()
    fun installedPacks(ctx: Context) = PACKS.filter { installed(ctx, it) }

    fun delete(ctx: Context, p: Pack) {
        release()
        dir(ctx, p).deleteRecursively()
        if (installedPacks(ctx).isEmpty()) espeak(ctx).deleteRecursively()
    }

    /** "voices/!v/Mr serious" → "voices/%21v/Mr%20serious": some espeak file names have spaces. */
    fun encodePath(path: String) = path.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    /** Downloads a voice (and the shared pronunciation data once) from Hugging Face. */
    suspend fun install(ctx: Context, p: Pack, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val tree = Json.parseToJsonElement(get("$HF/api/models/${p.repo}/tree/main?recursive=true")).jsonArray.map { it.jsonObject }
        val needEspeak = !File(espeak(ctx), ".complete").exists()
        val files = tree.filter { it["type"]?.jsonPrimitive?.content == "file" }.mapNotNull { o ->
            val path = o["path"]!!.jsonPrimitive.content
            val size = o["size"]?.jsonPrimitive?.longOrNull ?: 0L
            when {
                path == "${p.file}.onnx" -> Triple(path, File(dir(ctx, p), "model.onnx"), size)
                path == "tokens.txt" -> Triple(path, File(dir(ctx, p), "tokens.txt"), size)
                needEspeak && path.startsWith("espeak-ng-data/") -> Triple(path, File(root(ctx), path), size)
                else -> null
            }
        }
        require(files.any { it.second.name == "model.onnx" }) { tr("Stimme nicht gefunden", "Voice not found") }
        val total = files.sumOf { it.third }.coerceAtLeast(1)
        var done = 0L
        for ((path, target, size) in files) {
            if (target.exists() && target.length() == size) { done += size; continue }
            target.parentFile?.mkdirs()
            val part = File(target.path + ".part")
            val c = (URL("$HF/${p.repo}/resolve/main/${encodePath(path)}").openConnection() as HttpURLConnection).apply { connectTimeout = 20_000; readTimeout = 60_000 }
            try {
                check(c.responseCode in 200..299) { "HTTP ${c.responseCode}: $path" }
                c.inputStream.use { input -> part.outputStream().use { out ->
                    val buf = ByteArray(1 shl 16)
                    while (true) { val n = input.read(buf); if (n < 0) break; out.write(buf, 0, n); done += n; onProgress(done.toFloat() / total) }
                } }
            } finally { c.disconnect() }
            check(part.renameTo(target)) { "rename $path" }
        }
        if (needEspeak) File(espeak(ctx), ".complete").writeText("ok")
        File(dir(ctx, p), ".complete").writeText("ok")
        onProgress(1f)
    }

    private fun get(url: String): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 20_000; readTimeout = 60_000 }
        try { check(c.responseCode in 200..299) { "HTTP ${c.responseCode}" }; return c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    // ---------------------------------------------------------------- choosing
    /** The voice for a character (null = narrator), or null if no voice is installed. */
    fun voiceFor(ctx: Context, c: Character?): Pack? {
        val have = installedPacks(ctx).ifEmpty { return null }
        pack(c?.voice)?.takeIf { it in have }?.let { return it }
        if (c == null) return have.firstOrNull { it.id == "thorsten" } ?: have.first()
        val wanted = pack(TEMPLATE_VOICE[c.fromTemplate])
        if (wanted != null && wanted in have) return wanted
        // Same kind of voice as the template wanted, if one is installed; otherwise any, stable per character.
        val pool = wanted?.let { w -> have.filter { it.female == w.female } }.orEmpty().ifEmpty { have }
        return pool[abs((c.fromTemplate ?: c.id).hashCode()) % pool.size]
    }

    /** Small tempo differences keep characters sharing a voice apart (Piper can't shift pitch). */
    fun speedFor(c: Character?): Float {
        if (c == null) return 0.95f
        val extro = (c.traits["extro"] ?: 0) / 25f
        val dominant = (c.traits["dominant"] ?: 0) / 10f
        return (1.0f + extro * 0.06f - dominant * 0.05f).coerceIn(0.9f, 1.1f)
    }

    // ---------------------------------------------------------------- speaking
    private val engines = LinkedHashMap<String, OfflineTts>()
    @Volatile private var worker: Thread? = null
    @Volatile private var track: AudioTrack? = null

    private fun engine(ctx: Context, p: Pack): OfflineTts = synchronized(engines) {
        engines[p.id]?.let { return it }
        // Keep at most two voices in memory (~70 MB each).
        while (engines.size >= 2) engines.remove(engines.keys.first())?.release()
        val d = dir(ctx, p)
        OfflineTts(config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(model = File(d, "model.onnx").path, tokens = File(d, "tokens.txt").path, dataDir = espeak(ctx).path),
                numThreads = 2,
            ),
            maxNumSentences = 1,
        )).also { engines[p.id] = it }
    }

    /** Sentences, so the first one plays while the next is being made. */
    fun sentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?…])\\s+")).map { it.trim() }.filter { it.any(Char::isLetterOrDigit) }

    fun speak(ctx: Context, c: Character?, text: String, narrator: Boolean, onError: (String) -> Unit): Boolean {
        val p = voiceFor(ctx, c) ?: return false
        val words = if (narrator) text.replace("*", "") else Voice.spokenPart(text)
        val parts = sentences(words).ifEmpty { return true }
        stop()
        val speed = speedFor(c)
        Speech.started("natural")
        val run = ++runs
        // Each run checks it's still the current one: a stop (or a newer reply) makes an older run bow out quietly.
        fun live() = run == runs && !Thread.currentThread().isInterrupted
        worker = Thread({
            var t: AudioTrack? = null
            try {
                val tts = engine(ctx, p)
                if (!live()) return@Thread
                val rate = tts.sampleRate()
                t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT), rate * 2))
                    .setTransferMode(AudioTrack.MODE_STREAM).build()
                synchronized(this) { if (!live()) { t.release(); return@Thread }; track = t }
                t.play()
                Log.i(TAG, "natural voice ${p.id}, ${parts.size} sentences")
                for (s in parts) {
                    // Paused: wait before making the next sentence (the track itself is paused too).
                    while (Speech.paused && live()) Thread.sleep(120)
                    if (!live()) break
                    // One model, one generation at a time (a second tap must not run the same native engine in parallel).
                    val audio = synchronized(engines) { tts.generate(s, sid = 0, speed = speed) }
                    if (!live()) break   // stopped while this sentence was being made
                    t.write(audio.samples, 0, audio.samples.size, AudioTrack.WRITE_BLOCKING)
                }
                // Let the last sentence finish before releasing the track.
                if (live()) Thread.sleep(400)
                synchronized(this) {
                    if (track === t) { runCatching { t.stop(); t.release() }; track = null }
                    if (run == runs) Speech.ended("natural")
                }
            } catch (_: InterruptedException) {
            } catch (e: Throwable) {
                // Stopped from outside (track released mid-write): that's the stop button, not a failure.
                if (!live()) return@Thread
                Log.w(TAG, "natural voice failed", e)
                Speech.ended("natural")
                onError(tr("Natürliche Stimme fehlgeschlagen: ", "Natural voice failed: ") + (e.message ?: e.javaClass.simpleName))
            }
        }, "velthar-voice").apply { isDaemon = true; start() }
        return true
    }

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

    fun release() { stop(); synchronized(engines) { engines.values.forEach { it.release() }; engines.clear() } }
}
