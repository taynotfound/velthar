package app.velthar.ai

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import app.velthar.data.Character
import app.velthar.data.Lang
import app.velthar.data.tr
import java.util.Locale
import kotlin.math.abs

/**
 * Companions speak with the phone's text-to-speech engine.
 *
 * Tested on an emulator with Google TTS (2026-11-05): overriding the voice with one picked from the
 * engine's list chose a server voice that couldn't be reached and the engine failed silently.
 * So: always the engine's default voice for the language (the one the user set up in Android, usually
 * the best they have), characters differ only by a small pitch/tempo nudge, and every failure is
 * reported through an utterance listener instead of disappearing.
 */
object Voice {
    private const val TAG = "VeltharVoice"
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var initFailed = false
    private var pending: (() -> Unit)? = null
    private var onErrorCb: (String) -> Unit = {}
    /** Also on tablets and PCs, so no "phone" here – and first the way out that needs no other app. */
    private val NO_ENGINE get() = tr("Dieses Gerät hat keine eigene Sprachausgabe. Lade die natürlichen Stimmen (System → Klang) oder installiere z. B. „Sprachausgabe von Google“.",
        "This device has no text-to-speech engine of its own. Download the natural voices (Settings → Sound) or install e.g. \"Speech Services by Google\".")
    private val main by lazy { Handler(Looper.getMainLooper()) }

    fun init(ctx: Context) {
        if (tts != null) return
        tts = TextToSpeech(ctx.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            initFailed = !ready
            Log.i(TAG, "init status=$status")
            if (ready) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { Log.i(TAG, "speaking $id"); val p = id?.split('-').orEmpty(); if (p.size > 2 && p[1].toLongOrNull() == generation) p[2].toIntOrNull()?.let { i -> main.post { if (Speech.speaking) { Speech.by = tones.getOrNull(i)?.second; pages.getOrNull(i)?.let { Speech.current = it } } } } }
                    override fun onDone(id: String?) {
                        Log.i(TAG, "done $id")
                        // "velthar-<generation>-<sentence>": remember where we are, so pause/resume can continue there.
                        val parts = id?.split('-') ?: return
                        if (parts.size < 3 || parts[1].toLongOrNull() != generation) return
                        val i = parts[2].toIntOrNull() ?: return
                        next = i + 1
                        if (next >= sentences.size && !Speech.paused) main.post { Speech.ended("phone") }
                    }
                    @Deprecated("Deprecated in Java") override fun onError(id: String?) = onError(id, TextToSpeech.ERROR)
                    override fun onError(id: String?, errorCode: Int) {
                        Log.w(TAG, "error $id code=$errorCode")
                        val msg = when (errorCode) {
                            TextToSpeech.ERROR_NETWORK, TextToSpeech.ERROR_NETWORK_TIMEOUT ->
                                tr("Die Stimme braucht Internet. Lade in den Stimmen-Einstellungen eine Offline-Stimme herunter.", "This voice needs the internet. Download an offline voice in the voice settings.")
                            TextToSpeech.ERROR_NOT_INSTALLED_YET ->
                                tr("Die Stimme wird noch heruntergeladen. Gleich nochmal versuchen.", "The voice is still downloading. Try again in a moment.")
                            else -> tr("Vorlesen fehlgeschlagen (Fehler $errorCode).", "Couldn't read aloud (error $errorCode).")
                        }
                        main.post { Speech.ended("phone"); onErrorCb(msg) }
                    }
                })
                pending?.invoke()
            } else main.post { onErrorCb(NO_ENGINE) }
            pending = null
        }
    }

    /** "*nickt* Hallo! *grinst* Wie geht's?" → "Hallo! Wie geht's?" */
    fun spokenPart(text: String): String =
        text.replace(Regex("\\*[^*]*\\*"), " ").replace(Regex("\\s+"), " ").trim()

    data class Style(val pitch: Float, val rate: Float, val voiceSeed: Int)

    /** Gentle nudges only: at most ±10 % pitch, ±8 % tempo. More sounds artificial. */
    fun styleFor(c: Character?): Style {
        if (c == null) return Style(1.0f, 0.95f, 0)   // narrator: calm, a little slower
        val seed = abs((c.fromTemplate ?: c.id).hashCode())
        val look = (c.categories["Aussehen"].orEmpty() + " " + c.tagline).lowercase()
        val small = Regex("klein|winzig|katzengroß|tiny|small|wicht|kobold|fee|fairy|gnom").containsMatchIn(look)
        val dominant = (c.traits["dominant"] ?: 0) / 10f            // 0..1
        val extro = (c.traits["extro"] ?: 0) / 25f                  // -1..1
        val impulsive = (c.traits["impulsiv"] ?: 0) / 10f           // 0..1
        val pitch = (1.0f + (if (small) 0.08f else 0f) - dominant * 0.07f + ((seed % 5) - 2) * 0.012f).coerceIn(0.9f, 1.1f)
        val rate = (1.0f + extro * 0.04f + impulsive * 0.04f - dominant * 0.03f).coerceIn(0.92f, 1.08f)
        return Style(pitch, rate, seed)
    }

    /** How somebody in a page read with parts sounds: Android has one voice here, so pitch tells them apart. */
    internal fun toneOf(r: RadioPlay.Role?): Style = when { r == null -> styleFor(null); r.who != null -> styleFor(r.who).let { it.copy(pitch = (it.pitch + (if (r.female == true) 0.06f else -0.04f)).coerceIn(0.85f, 1.18f)) }
        else -> Style((if (r.female == true) 1.1f else if (r.female == false) 0.9f else 1.04f) + (abs(r.name.hashCode()) % 5 - 2) * 0.015f, 1f, abs(r.name.hashCode())) }

    /** Speaks [text]; [onError] gets a message the user can act on if the phone can't. */
    fun speak(c: Character?, text: String, cast: List<RadioPlay.Line>? = null, onError: (String) -> Unit = {}) {
        val words = spokenPart(text).ifBlank { return }
        onErrorCb = onError
        val t = tts ?: return onError(tr("Sprachausgabe nicht bereit.", "Text-to-speech isn't ready."))
        if (initFailed) return onError(NO_ENGINE)
        val run: () -> Unit = run@{
            val loc = if (Lang.en) Locale.US else Locale.GERMANY
            val res = t.setLanguage(loc)       // also selects the engine's default voice for that language
            Log.i(TAG, "setLanguage $loc -> $res, voice=${runCatching { t.voice?.name }.getOrNull()}")
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                onError(tr("Keine deutsche Stimme installiert – System → Klang → „Stimmen verwalten“.", "No English voice installed – Settings → Sound → \"Manage voices\"."))
                return@run
            }
            val style = styleFor(c)
            // Sentence by sentence, so a pause can resume where it stopped.
            val said = cast?.flatMap { l -> NaturalVoice.sentences(l.text).map { l.copy(text = it) } }?.ifEmpty { null } ?: NaturalVoice.sentences(words).ifEmpty { listOf(words) }.map { RadioPlay.Line(it, null) }
            sentences = said.map { it.text.take(TextToSpeech.getMaxSpeechInputLength() - 1) }; tones = said.map { (_, r) -> (if (cast == null) style else toneOf(r)) to r?.name }; pages = said.map { it.page }
            generation = System.nanoTime(); next = 0
            Speech.started("phone", pages.any { it != null })
            val r = speakFrom(0)
            Log.i(TAG, "speak -> $r (${words.length} chars, pitch=${style.pitch}, rate=${style.rate})")
            if (r != TextToSpeech.SUCCESS) { Speech.ended("phone"); onError(tr("Vorlesen fehlgeschlagen.", "Couldn't read aloud.")) }
        }
        if (ready) run() else pending = run
    }

    /** A foreign sentence in its own language, for language lessons: the phone's voice for [loc], unhurried or [slow]. */
    fun speakIn(text: String, loc: Locale, name: String, slow: Boolean, onError: (String) -> Unit = {}) {
        onErrorCb = onError
        val t = tts ?: return onError(tr("Sprachausgabe nicht bereit.", "Text-to-speech isn't ready."))
        if (initFailed) return onError(NO_ENGINE)
        val run: () -> Unit = run@{
            val res = t.setLanguage(loc)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                onError(tr("Auf deinem Handy fehlt die Stimme für $name. Lade die natürlichen Stimmen (System → Klang), die sprechen alle Lernsprachen.",
                    "Your phone has no voice for $name. Download the natural voices (Settings → Sound): they speak every language you can learn."))
                return@run
            }
            t.setPitch(1f); t.setSpeechRate(if (slow) 0.55f else 0.88f)
            tones = emptyList(); pages = emptyList(); sentences = listOf(text); generation = System.nanoTime(); next = 0
            Speech.started("phone"); Speech.current = text
            if (speakFrom(0) != TextToSpeech.SUCCESS) { Speech.ended("phone"); onError(tr("Vorlesen fehlgeschlagen.", "Couldn't read aloud.")) }
        }
        if (ready) run() else pending = run
    }

    @Volatile private var sentences: List<String> = emptyList()
    /** Pitch and tempo of each sentence and whose it is; empty = whatever is set. */
    @Volatile private var pages: List<String?> = emptyList()
    @Volatile private var tones: List<Pair<Style, String?>> = emptyList()
    @Volatile private var generation = 0L
    @Volatile private var next = 0

    private fun speakFrom(from: Int): Int {
        val t = tts ?: return TextToSpeech.ERROR
        var r = TextToSpeech.SUCCESS
        sentences.drop(from).forEachIndexed { k, s ->
            tones.getOrNull(from + k)?.first?.let { t.setPitch(it.pitch); t.setSpeechRate(it.rate) }   // taken along by the next speak()
            val res = t.speak(s, if (k == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "velthar-$generation-${from + k}")
            if (k == 0) r = res
        }
        return r
    }

    fun pause() { tts?.stop() }
    fun resume() {
        if (next >= sentences.size) { Speech.ended("phone"); return }
        speakFrom(next)
    }

    // Also drops a request still waiting for the engine to start, or it would begin talking after "stop".
    fun stop() { pending = null; tts?.stop(); sentences = emptyList(); Speech.ended("phone") }
}
