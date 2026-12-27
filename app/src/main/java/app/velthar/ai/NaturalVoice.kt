package app.velthar.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.util.Log
import app.velthar.data.Character
import app.velthar.data.Lang
import app.velthar.data.tr
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsPocketModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import kotlin.math.abs

/**
 * Natural voices: ten speakers, each of whom can speak through any of the models on the phone ([VoicePacks]) or through a
 * voice service on the internet ([OnlineVoice]). This object chooses the speaker, makes the sound and plays it.
 */
object NaturalVoice {
    private const val TAG = "VeltharVoice"

    /**
     * One of the ten voices; [sid] is its number in every model, the words describe the pitch measured in the German models.
     * [gain] evens out recordings that were made quieter than the others.
     */
    data class Speaker(val id: String, val sid: Int, val name: String, val de: String, val en: String, val female: Boolean, val gain: Float = 1f) {
        val label: String get() = "$name (${tr(de, en)})"
    }
    val VOICES = listOf(
        Speaker("f1", 0, "Nora", "weiblich, mittel", "female, medium", true), Speaker("f2", 1, "Lina", "weiblich, hell", "female, bright", true),
        Speaker("f3", 2, "Vera", "weiblich, tief, ruhig", "female, low, calm", true), Speaker("f4", 3, "Mira", "weiblich, sehr hell", "female, very bright", true),
        Speaker("f5", 4, "Edda", "weiblich, tief", "female, low", true),
        Speaker("m1", 5, "Jonas", "männlich, hell", "male, bright", false, 2f), Speaker("m2", 6, "Bruno", "männlich, tief", "male, deep", false),
        Speaker("m3", 7, "Viktor", "männlich, tief, rau", "male, deep, rough", false, 1.7f), Speaker("m4", 8, "Emil", "männlich, mittel", "male, medium", false),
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

    /** Is there a model on the phone? */
    fun installed(ctx: Context) = VoicePacks.installed(ctx).isNotEmpty()

    /** The Piper voices up to 0.27 (up to 240 MB) can't be played any more: their files go. True if there were any. */
    fun dropOld(ctx: Context): Boolean =
        (OLD.keys + "espeak-ng-data").map { File(VoicePacks.root(ctx), it) }.filter { it.exists() }.onEach { it.deleteRecursively() }.isNotEmpty()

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

    // ---------------------------------------------------------------- the models
    private class Engine(val pack: VoicePacks.Pack, val tts: OfflineTts) { var spoke = false }
    /** Loaded models, the one used last at the end. */
    private val engines = LinkedHashMap<String, Engine>()
    private val lock = Any()

    private fun engine(ctx: Context, p: VoicePacks.Pack): Engine {
        engines.remove(p.id)?.let { engines[p.id] = it; return it }
        // A lesson switches between two languages: both stay loaded if they fit into a sixth of the phone's memory.
        val room = VoicePacks.Pace.ramMb(ctx) / 6
        while (engines.isNotEmpty() && engines.values.sumOf { it.pack.ramMb } + p.ramMb > room) engines.remove(engines.keys.first())!!.tts.release()
        fun f(n: String) = File(VoicePacks.dir(ctx, p), n).path
        val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
        val model = if (p.pocket) OfflineTtsModelConfig(pocket = OfflineTtsPocketModelConfig(lmFlow = f("lm_flow.int8.onnx"), lmMain = f("lm_main.int8.onnx"), encoder = f("encoder.onnx"),
            decoder = f("decoder.int8.onnx"), textConditioner = f("text_conditioner.onnx"), vocabJson = f("vocab.json"), tokenScoresJson = f("token_scores.json"), voiceEmbeddingCacheCapacity = 6), numThreads = threads)
        else OfflineTtsModelConfig(supertonic = OfflineTtsSupertonicModelConfig(f("duration_predictor.int8.onnx"), f("text_encoder.int8.onnx"), f("vector_estimator.int8.onnx"),
            f("vocoder.int8.onnx"), f("tts.json"), f("unicode_indexer.bin"), f("voice.bin")), numThreads = threads)
        return Engine(p, OfflineTts(config = OfflineTtsConfig(model = model))).also { engines[p.id] = it }
    }

    /** A piece of sound; [tempo] is how fast it is to be played (the pitch stays). */
    class Sound(val samples: FloatArray, val rate: Int, val tempo: Float = 1f, val by: String? = null, val page: String? = null)

    /** One sentence as sound, by the model [p]. [lang] matters: the same letters are read quite differently in French and in German. */
    internal fun sound(ctx: Context, p: VoicePacks.Pack, s: Speaker, text: String, lang: String, speed: Float): Sound = synchronized(lock) {
        val e = engine(ctx, p)
        if (!p.pocket) return@synchronized e.tts.generateWithConfig(text, GenerationConfig(sid = s.sid, speed = speed, numSteps = 5, extra = mapOf("lang" to lang))).let { Sound(it.samples, it.sampleRate) }
        val start = System.nanoTime()
        // The number of the voice is handed over as the "reference recording": tools/voices/build.py packed the voices that way.
        // Temperature 0.3 is what the makers use for these models; sherpa-onnx would take 0.7 and slur.
        val a = e.tts.generateWithConfig(sayable(text), GenerationConfig(referenceAudio = floatArrayOf(s.sid.toFloat()), referenceSampleRate = 24_000, numSteps = 1,
            extra = mapOf("temperature" to "0.3", "max_reference_audio_len" to "1000")))
        val secs = a.samples.size / a.sampleRate.toFloat()
        if (s.gain != 1f) for (i in a.samples.indices) a.samples[i] = (a.samples[i] * s.gain).coerceIn(-0.98f, 0.98f)
        // The first sentence warms the model up and says little about its pace.
        if (e.spoke && secs > 1.5f) VoicePacks.Pace.note(ctx, p.big, (System.nanoTime() - start) / 1e9f / secs)
        e.spoke = true
        Sound(a.samples, a.sampleRate, near(speed))
    }

    /** Stretching costs a little clarity, so it is only done where one hears the difference in tempo. */
    private fun near(speed: Float) = if (abs(speed - 1f) < 0.035f) 1f else speed

    /** Pocket TTS stumbles over quotation marks, brackets and dashes, and wants a proper end to a sentence. */
    internal fun sayable(text: String): String {
        val t = text.replace(Regex("[„“”\"»«()\\[\\]*_#~]"), " ").replace('’', '\'').replace(Regex("\\s[–—-]+\\s|[–—]"), ", ").replace(';', ',').replace("…", "...")
            .replace(Regex("\\s+([,.!?])"), "$1").replace(Regex(",\\s*(?=[,.!?])"), "").replace(Regex("\\s+"), " ").trim(' ', ',')
        if (t.isEmpty()) return "."
        return t.replaceFirstChar { it.uppercaseChar() } + if (t.last() in ".!?") "" else "."
    }

    // ---------------------------------------------------------------- speaking
    @Volatile private var worker: Thread? = null
    @Volatile private var track: AudioTrack? = null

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

    /** One line of a page read with parts, in somebody's voice; [by] is their name, null for the narrator. */
    data class Say(val text: String, val lang: String, val s: Speaker, val speed: Float, val by: String? = null, val page: String? = null)
    /** A page with its parts as something to speak. Tempos stay close together: a new tempo would need a new loudspeaker, and that takes a breath too long. */
    fun says(lines: List<RadioPlay.Line>, lang: String): List<Say> { val me = voiceFor(null)
        return lines.map { l -> val r = l.role; if (r == null) Say(l.text, lang, me, 1f, page = l.page) else Say(l.text, lang, r.voice ?: me, r.who?.let(::speedFor)?.coerceIn(0.97f, 1.03f) ?: 1f, r.name, l.page) } }
    internal fun cut(says: List<Say>): List<Say> = says.flatMapIndexed { i, y -> (if (i == 0) pieces(listOf(y.text to y.lang)).map { it.first } else sentences(y.text)).map { y.copy(text = it) } }

    /** What to use for a reading: the internet first if [online] is set, then the models on the phone in the wanted [size]. */
    class Plan(val online: OnlineVoice.Order? = null, val style: String = "", val size: String = "auto")

    /**
     * Reads [parts] (text to language code) aloud. False if there is nothing to read them with. [onSilent] is called when only
     * the internet could have spoken and didn't: then the phone's own voice may step in.
     */
    fun speak(ctx: Context, s: Speaker, parts: List<Pair<String, String>>, speed: Float, plan: Plan = Plan(), onError: (String) -> Unit, cast: List<Say>? = null, onSilent: () -> Unit = {}): Boolean {
        // Every part needs a model: its own language's, or at least the app language's (a German voice reading an Italian word).
        val spare = VoicePacks.best(ctx, if (Lang.en) "en" else "de", plan.size)
        val models = parts.associate { (_, l) -> l to (VoicePacks.best(ctx, l, plan.size) ?: spare) }
        val here = models.values.all { it != null }
        if (plan.online == null && !here) return false
        val todo = (cast?.let(::cut) ?: pieces(parts).map { Say(it.first, it.second, s, speed) }).ifEmpty { return true }
        stop()
        Speech.started("natural", cast?.any { it.page != null } == true)
        val run = ++runs
        // Each run checks it's still the current one: a stop (or a newer reply) makes an older run bow out quietly.
        fun live() = run == runs && !Thread.currentThread().isInterrupted
        worker = Thread({
            val out = Output(::live); var maker: Thread? = null
            // One thread makes the sound, this one plays it: no gaps, even though making it takes a while. A stream from the
            // internet is taken in as fast as it comes (two minutes at most), so pausing doesn't break the connection.
            val ready = LinkedBlockingQueue<Any>(if (plan.online == null) 3 else 600)
            try {
                maker = Thread({
                    try {
                        if (plan.online == null || !fromAfar(ctx, s, parts.joinToString(" ") { it.first.trim() }, speed, plan, { run == runs }) { ready.put(it) }) {
                            if (!here) throw Silent()
                            for (y in todo) {
                                if (run != runs) break
                                val a = sound(ctx, models[y.lang] ?: spare!!, y.s, y.text, y.lang, y.speed).let { Sound(it.samples, it.rate, it.tempo, y.by, y.page) }
                                ready.put(a); ready.put(Sound(FloatArray(a.rate / 5), a.rate, a.tempo, y.by))   // a breath between sentences
                            }
                        }
                        ready.put(Unit)
                    } catch (_: InterruptedException) {
                    } catch (e: Throwable) { runCatching { ready.put(e) } }
                }, "velthar-voice-maker").apply { isDaemon = true; start() }
                while (live()) {
                    val a = ready.take()
                    if (a is Throwable) throw a
                    if (a !is Sound || !live()) break
                    out.play(a)
                }
                out.finish()
                synchronized(this) { if (run == runs) Speech.ended("natural") }
            } catch (_: InterruptedException) {
            } catch (e: Throwable) {
                // Stopped from outside (track released mid-write): that's the stop button, not a failure.
                if (!live()) return@Thread
                stop()
                if (e is Silent) { onSilent(); return@Thread }
                Log.w(TAG, "natural voice failed", e)
                onError(tr("Natürliche Stimme fehlgeschlagen: ", "Natural voice failed: ") + (e.message ?: e.javaClass.simpleName))
            } finally { maker?.interrupt() }
        }, "velthar-voice").apply { isDaemon = true; start() }
        return true
    }
    private class Silent : Exception()

    /** Lets a voice on the internet read [text]. False if not a single piece of sound came: then the phone does it. */
    private fun fromAfar(ctx: Context, s: Speaker, text: String, speed: Float, plan: Plan, live: () -> Boolean, put: (Sound) -> Unit): Boolean {
        val order = plan.online!!; var heard = false
        try {
            // Services limit the length of one request; long story pages go in two or three.
            for (part in chunks(text)) {
                if (!live()) return true
                val name = OnlineVoice.name(s, part, plan.style, order)
                val known = OnlineVoice.remembered(ctx, name)
                (known ?: OnlineVoice.open(s, part, plan.style, order)).use { stream ->
                    val rec = if (known == null) OnlineVoice.Recorder(ctx, name, stream.rate) else null
                    try {
                        while (true) { if (!live()) { rec?.drop(); return true }; val a = stream.next() ?: break; rec?.add(a); put(Sound(a, stream.rate, if (speed < 0.85f) speed else 1f)); heard = true }
                        rec?.keep()
                    } catch (e: Throwable) { rec?.drop(); throw e }
                }
            }
            return heard
        } catch (e: InterruptedException) { throw e }
        catch (e: Exception) {
            Log.i(TAG, "online voice: ${e.message}")
            if (heard) throw LlmException(tr("Die Verbindung zur Online-Stimme ist abgebrochen.", "The connection to the online voice was lost."))
            return false
        }
    }
    internal fun chunks(text: String, max: Int = 3500): List<String> {
        val out = mutableListOf<String>(); val now = StringBuilder()
        for (t in text.split(Regex("(?<=[.!?…\n])\\s+")).flatMap { it.chunked(max) }) { if (now.isNotEmpty() && now.length + t.length >= max) { out += now.toString(); now.clear() }; if (now.isNotEmpty()) now.append(' '); now.append(t) }
        return (out + now.toString()).filter { it.isNotBlank() }
    }

    /** The loudspeaker of one reading. Models differ in sample rate and tempo, so it may change its track in between. */
    private class Output(private val live: () -> Boolean) {
        private var t: AudioTrack? = null; private var rate = 0; private var tempo = 1f; private var written = 0L
        fun play(a: Sound) {
            if (t == null || a.rate != rate || a.tempo != tempo) { finish(); open(a) }
            while (Speech.paused && live()) Thread.sleep(120)
            if (live() && Speech.by != a.by) Speech.by = a.by
            if (live() && a.page != null && Speech.current != a.page) Speech.current = a.page
            if (live()) written += maxOf(0, t!!.write(a.samples, 0, a.samples.size, AudioTrack.WRITE_BLOCKING))
        }
        private fun open(a: Sound) {
            val p = player(a.rate)
            if (a.tempo != 1f) runCatching { p.playbackParams = PlaybackParams().allowDefaults().setSpeed(a.tempo).setPitch(1f) }
            synchronized(NaturalVoice) { if (!live()) { p.release(); throw InterruptedException() }; track = p }
            t = p; rate = a.rate; tempo = a.tempo; written = 0
            while (Speech.paused && live()) Thread.sleep(120)
            p.play()
        }
        /**
         * Lets the track play to its end, then gives it back. A track only starts once its buffer is full and says "position 0" as
         * soon as it is stopped, so silence pushes the last words through and the position tells when they have been heard.
         */
        fun finish() {
            val p = t ?: return
            while (Speech.paused && live()) Thread.sleep(120)
            if (live()) runCatching { p.write(FloatArray(p.bufferSizeInFrames + rate / 4), 0, p.bufferSizeInFrames + rate / 4, AudioTrack.WRITE_BLOCKING) }
            var at = -1; var still = 0   // a second without moving on: it has nothing left to play (or never will)
            while (live() && still < 25) { val h = runCatching { p.playbackHeadPosition }.getOrDefault(0); if (h >= written + rate / 10) break; if (h == at && !Speech.paused) still++ else still = 0; at = h; Thread.sleep(40) }
            synchronized(NaturalVoice) { if (track === p) { runCatching { p.pause(); p.flush(); p.release() }; track = null } }
            t = null
        }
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

    /** Gives the models' memory back; they load again when someone speaks. */
    fun release() { stop(); synchronized(lock) { engines.values.forEach { it.tts.release() }; engines.clear() } }
}
