package app.velthar.ai

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice as TtsVoice
import app.velthar.data.Character
import app.velthar.data.Lang
import app.velthar.data.tr
import java.util.Locale
import kotlin.math.abs

/**
 * Companions speak with the phone's text-to-speech engine.
 *
 * Lessons from the first version: big pitch shifts (+45 %) sound like a chipmunk, and picking any
 * listed voice can pick one that isn't downloaded – which stays silent. Now: only installed voices of
 * the best available quality, small per-character pitch/tempo nudges, and clear errors when the
 * phone has no voice for the language.
 */
object Voice {
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var initFailed = false
    private var pending: (() -> Unit)? = null

    fun init(ctx: Context) {
        if (tts != null) return
        tts = TextToSpeech(ctx.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            initFailed = !ready
            if (ready) { pending?.invoke() }
            pending = null
        }
    }

    /** "*nickt* Hallo! *grinst* Wie geht's?" → "Hallo! Wie geht's?" */
    fun spokenPart(text: String): String =
        text.replace(Regex("\\*[^*]*\\*"), " ").replace(Regex("\\s+"), " ").trim()

    data class Style(val pitch: Float, val rate: Float, val voiceSeed: Int)

    /** Gentle nudges only: ±12 % pitch, ±10 % tempo. Anything more sounds artificial. */
    fun styleFor(c: Character?): Style {
        if (c == null) return Style(1.0f, 0.95f, 0)   // narrator: calm, a little slower
        val seed = abs((c.fromTemplate ?: c.id).hashCode())
        val look = (c.categories["Aussehen"].orEmpty() + " " + c.tagline).lowercase()
        val small = Regex("klein|winzig|katzengroß|tiny|small|wicht|kobold|fee|fairy|gnom").containsMatchIn(look)
        val dominant = (c.traits["dominant"] ?: 0) / 10f            // 0..1
        val extro = (c.traits["extro"] ?: 0) / 25f                  // -1..1
        val impulsive = (c.traits["impulsiv"] ?: 0) / 10f           // 0..1
        val pitch = (1.0f + (if (small) 0.1f else 0f) - dominant * 0.08f + ((seed % 5) - 2) * 0.015f).coerceIn(0.88f, 1.12f)
        val rate = (1.0f + extro * 0.05f + impulsive * 0.05f - dominant * 0.04f).coerceIn(0.9f, 1.1f)
        return Style(pitch, rate, seed)
    }

    /** Installed voices for the language, best quality first; only the top quality tier is used. */
    private fun usableVoices(t: TextToSpeech, loc: Locale): List<TtsVoice> {
        val all = runCatching { t.voices.orEmpty() }.getOrDefault(emptySet())
            .filter { it.locale.language == loc.language && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
        val offline = all.filter { !it.isNetworkConnectionRequired }.ifEmpty { all }
        val best = offline.maxOfOrNull { it.quality } ?: return emptyList()
        return offline.filter { it.quality >= best - 100 }.sortedBy { it.name }
    }

    /** Speaks [text]; calls [onError] with a message the user can act on if the phone can't. */
    fun speak(c: Character?, text: String, onError: (String) -> Unit = {}) {
        val words = spokenPart(text).ifBlank { return }
        val t = tts ?: return onError(tr("Sprachausgabe nicht bereit.", "Text-to-speech isn't ready."))
        if (initFailed) return onError(tr("Dein Handy hat keine Sprachausgabe. Installiere z. B. „Sprachausgabe von Google“.", "Your phone has no text-to-speech engine. Install e.g. \"Speech Services by Google\"."))
        val run: () -> Unit = run@{
            val loc = if (Lang.en) Locale.US else Locale.GERMANY
            val res = t.setLanguage(loc)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                onError(tr("Keine deutsche Stimme installiert – Einstellungen → Klang → „Stimmen verwalten“.", "No English voice installed – Settings → Sound → \"Manage voices\"."))
                return@run
            }
            val style = styleFor(c)
            val voices = usableVoices(t, loc)
            if (voices.isNotEmpty()) t.voice = voices[style.voiceSeed % voices.size]
            t.setPitch(style.pitch)
            t.setSpeechRate(style.rate)
            val r = t.speak(words.take(TextToSpeech.getMaxSpeechInputLength() - 1), TextToSpeech.QUEUE_FLUSH, null, "velthar-${System.nanoTime()}")
            if (r != TextToSpeech.SUCCESS) onError(tr("Vorlesen fehlgeschlagen.", "Couldn't read aloud."))
        }
        if (ready) run() else pending = run
    }

    fun stop() { tts?.stop() }
}
