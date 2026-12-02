package app.velthar.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Is something being read aloud right now, and is it paused? Both voice engines (natural Piper voices
 * and the phone's own TTS) report here, so the screens can show one pause / resume / stop bar.
 */
object Speech {
    var speaking by mutableStateOf(false)
        internal set
    var paused by mutableStateOf(false)
        internal set
    /** Which engine is talking: "natural" or "phone". */
    @Volatile internal var engine: String? = null

    internal fun started(e: String) { engine = e; paused = false; speaking = true }
    internal fun ended(e: String) { if (engine == e) { speaking = false; paused = false; engine = null } }

    fun pause() { if (!speaking || paused) return; paused = true; if (engine == "natural") NaturalVoice.pause() else Voice.pause() }
    fun resume() { if (!paused) return; paused = false; if (engine == "natural") NaturalVoice.resume() else Voice.resume() }
}
