package app.velthar.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.velthar.data.Lang
import com.k2fsa.sherpa.onnx.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

/**
 * Velthar's own ear: understands what is said on the phone itself, without a window of its own and without sending the sound anywhere.
 *
 * German: NVIDIA's FastConformer for German (CC BY 4.0). English: Moonshine base (MIT). Whether somebody is speaking at all says
 * Silero VAD (MIT, assets/silero_vad.onnx). All three run in the same library as the natural voices. Measured on ten spoken
 * sentences, clean and noisy (2026-12-29): seven seconds of speech take 0.2 s on the test machine.
 */
object Ear {
    const val RATE = 16_000; /** One look of the voice detector. */ const val WINDOW = 512
    private const val HF = "https://huggingface.co/"
    private val DE = VoicePacks.Pack("ear-de", "de", false, HF + "csukuangfj/sherpa-onnx-nemo-stt_de_fastconformer_hybrid_large_pc-int8/resolve/e8069b7f76b407780f1aca3388ec2a53f57a2603/", listOf(
        VoicePacks.Part("model.int8.onnx", 131_652_945, "fcf42d4fd55b42b0b11fed368b04467f0a636a52f44bcacd3f4667697c26e259"), VoicePacks.Part("tokens.txt", 10_686, "abb1136142604d6d1766ad5060bd4f4b1048d7a096cd094b2d40eec3e666be9f")))
    private val EN = VoicePacks.Pack("ear-en", "en", false, HF + "csukuangfj2/sherpa-onnx-moonshine-base-en-quantized-2026-02-27/resolve/8f4d6c58c03d40bcea40043bb7120a878f2bbef6/", listOf(
        VoicePacks.Part("decoder_model_merged.ort", 109_424_400, "d9d7b333af34bc552580576ddcf248a1c6c839e0d3b43b09afb9376ed009899d"), VoicePacks.Part("encoder_model.ort", 31_326_816, "7c66495948d0d08ec1af454cd4b5514862ae6511e94712a60e6d83eaec8dc8cf"), VoicePacks.Part("tokens.txt", 549_350, "2870d843e14c1e187bf1913a521562a63b53933814bd7f2145120468f494a049")))
    /** The model for the language the app speaks. */
    fun pack(en: Boolean = Lang.en) = if (en) EN else DE
    fun ours(p: VoicePacks.Pack) = p === DE || p === EN

    /** This phone cannot run it (another processor, too little memory): Android's own recognition stays. */
    @Volatile private var broken = false
    fun ready(ctx: Context) = !broken && VoicePacks.installed(ctx, pack())
    fun allowed(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** The microphone is open right now. */
    var open by mutableStateOf(false)
        private set
    /** How loud it is, 0 to 1, for the picture of a listening microphone. */
    var level by mutableFloatStateOf(0f)
        private set
    @Volatile private var enough = false
    /** You are done, no need to wait for the pause. */
    fun finish() { enough = true }

    /** When somebody begins and when they have finished: fed with how likely each window is speech. */
    class Turn(private val nobody: Float = 12f, private val pause: Float = 1.1f, private val longest: Float = 60f) {
        enum class Say { WAIT, GOES_ON, DONE, NOBODY }
        private var t = 0f; private var spoken = 0f; private var still = 0f; private var run = 0f
        var began = false; private set
        fun feed(speech: Float, dt: Float): Say { t += dt
            // Once somebody speaks, a quieter syllable still counts.
            if (speech > (if (began) 0.35f else 0.5f)) { run += dt; spoken += dt; still = 0f } else { run = 0f; still += dt }
            if (!began) { if (run >= 0.12f) began = true; return if (began) Say.GOES_ON else if (t > nobody) Say.NOBODY else Say.WAIT }
            // Somebody who has said only a word may still be thinking; who has told a lot gets time to breathe.
            return if (t > longest || still > pause + (if (spoken > 4f) 0.4f else 0f)) Say.DONE else Say.GOES_ON }
    }

    private val lock = Any(); private var brain: Pair<String, OfflineRecognizer>? = null; private var vad: Vad? = null
    /** Loads the model, which takes a second or two; without it the first words would be waited for. */
    fun warm(ctx: Context) { if (ready(ctx)) synchronized(lock) { try { brain(ctx) } catch (_: Throwable) { broken = true } } }
    private fun brain(ctx: Context): OfflineRecognizer { val p = pack(); brain?.let { if (it.first == p.id) return it.second else release() }
        val r = OfflineRecognizer(null, config(VoicePacks.dir(ctx, p), p === EN)); brain = p.id to r; if (vad == null) vad = Vad(ctx.assets, VadModelConfig(SileroVadModelConfig(model = "silero_vad.onnx"))); return r }
    internal fun config(dir: File, en: Boolean): OfflineRecognizerConfig {
        fun f(n: String) = File(dir, n).path
        val cores = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
        return OfflineRecognizerConfig(modelConfig = if (en) OfflineModelConfig(moonshine = OfflineMoonshineModelConfig(encoder = f("encoder_model.ort"), mergedDecoder = f("decoder_model_merged.ort")), tokens = f("tokens.txt"), numThreads = cores)
            else OfflineModelConfig(nemo = OfflineNemoEncDecCtcModelConfig(model = f("model.int8.onnx")), tokens = f("tokens.txt"), numThreads = cores)) }
    /** Gives the memory back; the natural voices need it, too. */
    fun release() = synchronized(lock) { brain?.second?.release(); brain = null; vad?.release(); vad = null }

    internal fun read(r: OfflineRecognizer, sound: FloatArray): String { val s = r.createStream(); try { s.acceptWaveform(sound, RATE); r.decode(s); return tidy(r.getResult(s).text) } finally { s.release() } }
    /** "Tschüß , bis morgen" as one writes it. */
    fun tidy(t: String) = t.replace(Regex("\\s+([,.!?;:])"), "$1").replace(Regex("\\s+"), " ").trim().replaceFirstChar { it.uppercase() }

    class Deaf(why: Throwable? = null) : Exception(why)
    /** Listens until you have finished. Null: nobody said anything. [Deaf]: it does not work on this phone. */
    @SuppressLint("MissingPermission")
    suspend fun listen(ctx: Context): String? = withContext(Dispatchers.IO) {
        warm(ctx); if (broken || !allowed(ctx)) throw Deaf()
        val size = maxOf(AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), RATE)
        val mic = try { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size) } catch (e: Exception) { throw Deaf(e) }
        if (mic.state != AudioRecord.STATE_INITIALIZED) { mic.release(); throw Deaf() }
        try {
            mic.startRecording(); if (mic.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw Deaf()      // somebody is on the phone
            enough = false; open = true; val turn = Turn(); val all = Sound(); val raw = ShortArray(WINDOW); val x = FloatArray(WINDOW); synchronized(lock) { vad?.reset() }
            while (true) {
                ensureActive(); var n = 0; while (n < WINDOW) { val k = mic.read(raw, n, WINDOW - n); if (k <= 0) throw Deaf(); n += k }
                var loud = 0f; for (i in 0 until WINDOW) { x[i] = raw[i] / 32768f; loud += abs(x[i]) }; level += ((loud / WINDOW * 9f).coerceAtMost(1f) - level) * 0.4f
                val p = synchronized(lock) { (vad ?: throw Deaf()).compute(x) }; val say = turn.feed(p, WINDOW.toFloat() / RATE); all.add(x, turn.began)
                if (say == Turn.Say.NOBODY || enough && !turn.began) return@withContext null
                if (say == Turn.Say.DONE || enough) break }
            mic.stop(); open = false
            synchronized(lock) { read(brain(ctx), all.take()) }.ifBlank { null }
        } finally { open = false; level = 0f; try { mic.stop() } catch (_: IllegalStateException) { }; mic.release() }
    }

    /** What was heard, with the moment before the first word, which often swallows its beginning. */
    internal class Sound { private var a = FloatArray(RATE * 8); private var n = 0
        fun add(x: FloatArray, began: Boolean) {
            if (!began && n + x.size > BEFORE) { a.copyInto(a, 0, n + x.size - BEFORE, n); n = BEFORE - x.size }
            if (n + x.size > a.size) a = a.copyOf(a.size * 2); x.copyInto(a, n); n += x.size }
        fun take() = a.copyOf(n)
        companion object { /** Half a second. */ const val BEFORE = WINDOW * 16 } }
}
