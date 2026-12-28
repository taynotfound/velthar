package app.velthar.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Is something being read aloud right now, and is it paused? Both voice engines (the natural voices
 * and the phone's own TTS) report here, so the screens can show one pause / resume / stop bar.
 */
object Speech {
    var speaking by mutableStateOf(false)
        internal set
    var paused by mutableStateOf(false)
        internal set
    /** The text being read right now – so its speaker button can turn into a stop button. */
    var current by mutableStateOf<String?>(null)
    /** Whose line it is, in a page read with parts; null = the narrator, or a single voice. */
    var by by mutableStateOf<String?>(null)
        internal set
    /** A single voice: the companion it belongs to; null while the narrator reads. */
    var solo by mutableStateOf<String?>(null)
        internal set
    /** Several messages are read in a row: the screen turns the pages along. */
    var following by mutableStateOf(false)
        internal set
    /** Which engine is talking: "natural" or "phone". */
    @Volatile internal var engine: String? = null

    internal fun started(e: String, follow: Boolean = false) { engine = e; paused = false; by = null; following = follow; speaking = true }
    internal fun ended(e: String) { if (engine == e) { speaking = false; paused = false; engine = null; current = null; by = null; solo = null; following = false } }
    fun isReading(text: String) = speaking && current == text

    /** Stops whatever is talking, from anywhere (bar, bubble, leaving a screen). */
    fun stop() { Voice.stop(); NaturalVoice.stop(); speaking = false; paused = false; engine = null; current = null; by = null; solo = null; following = false }

    fun pause() { if (!speaking || paused) return; paused = true; if (engine == "natural") NaturalVoice.pause() else Voice.pause() }
    fun resume() { if (!paused) return; paused = false; if (engine == "natural") NaturalVoice.resume() else Voice.resume() }
}
