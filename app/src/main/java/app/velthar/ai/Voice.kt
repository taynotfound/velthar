package app.velthar.ai

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice as TtsVoice
import app.velthar.data.Character
import app.velthar.data.Lang
import java.util.Locale
import kotlin.math.abs

/**
 * Companions speak with the phone's own text-to-speech: offline, free, no cloud.
 * Every character gets a stable voice (one of the installed voices for the language, picked by id)
 * and a pitch/tempo that fits them: small creatures higher and quicker, dominant characters lower and slower.
 * Only spoken words are read – *actions* stay silent.
 */
object Voice {
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    private var pending: (() -> Unit)? = null

    fun init(ctx: Context) {
        if (tts != null) return
        tts = TextToSpeech(ctx.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) { pending?.invoke(); pending = null }
        }
    }

    /** "*nickt* Hallo! *grinst* Wie geht's?" → "Hallo! Wie geht's?" */
    fun spokenPart(text: String): String =
        text.replace(Regex("\\*[^*]*\\*"), " ").replace(Regex("\\s+"), " ").trim()

    data class Style(val pitch: Float, val rate: Float, val voiceSeed: Int)

    fun styleFor(c: Character?): Style {
        if (c == null) return Style(0.95f, 1.0f, 0)   // narrator: calm, neutral
        val seed = abs((c.fromTemplate ?: c.id).hashCode())
        val look = (c.categories["Aussehen"].orEmpty() + " " + c.tagline).lowercase()
        val small = Regex("klein|winzig|katzengroß|tiny|small|wicht|kobold|fee|fairy|gnom").containsMatchIn(look)
        val dominant = (c.traits["dominant"] ?: 0) / 10f            // 0..1
        val extro = (c.traits["extro"] ?: 0) / 25f                  // -1..1
        val impulsive = (c.traits["impulsiv"] ?: 0) / 10f           // 0..1
        val pitch = (1.0f + (if (small) 0.45f else 0f) - dominant * 0.25f + ((seed % 7) - 3) * 0.03f).coerceIn(0.7f, 1.6f)
        val rate = (1.0f + extro * 0.12f + impulsive * 0.12f - dominant * 0.08f + (if (small) 0.1f else 0f)).coerceIn(0.8f, 1.35f)
        return Style(pitch, rate, seed)
    }

    fun speak(c: Character?, text: String) {
        val words = spokenPart(text).ifBlank { return }
        val t = tts ?: return
        val run: () -> Unit = {
            val loc = if (Lang.en) Locale.ENGLISH else Locale.GERMAN
            t.language = loc
            val style = styleFor(c)
            // Offline voices for the language, in a stable order; each character keeps "their" voice.
            val voices: List<TtsVoice> = runCatching {
                t.voices.orEmpty().filter { it.locale.language == loc.language && !it.isNetworkConnectionRequired }.sortedBy { it.name }
            }.getOrDefault(emptyList())
            if (voices.isNotEmpty()) t.voice = voices[style.voiceSeed % voices.size]
            t.setPitch(style.pitch)
            t.setSpeechRate(style.rate)
            t.speak(words, TextToSpeech.QUEUE_FLUSH, null, "velthar-${System.nanoTime()}")
            Unit
        }
        if (ready) run() else pending = run
    }

    fun stop() { tts?.stop() }
}
