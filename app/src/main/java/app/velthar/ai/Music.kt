package app.velthar.ai

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/**
 * Plays [MusicSynth] in the background. One thread, one stream; it parks itself when the
 * music has faded to silence, and pauses with the app.
 */
object Music {
    private const val RATE = 22_050
    private val synth = MusicSynth(RATE)
    @Volatile private var thread: Thread? = null
    @Volatile private var volume = 0.6f
    @Volatile private var paused = false
    @Volatile var current: Mood? = null
        private set

    fun setVolume(v: Float) { volume = v.coerceIn(0f, 1f) }

    /** True while the audio thread is running (for tests and the settings preview). */
    val playing: Boolean get() = thread?.isAlive == true
    /** Last reason the audio stream could not start or died; null when fine. */
    @Volatile var lastError: String? = null
        private set
    /** Samples written since start (tests: proves audio actually flows). */
    @Volatile var written = 0L
        private set

    private var owner: String? = null

    /**
     * [who] (a screen) wants [mood]. A screen leaving only silences the music if it still owns it –
     * so going from a chat into a story doesn't cut the story's music when the chat disposes.
     */
    @Synchronized fun play(who: String, mood: Mood?) {
        if (mood == null && owner != who) return
        owner = if (mood == null) null else who
        current = mood
        if (mood == null) { synth.fadeOut(); return }
        synth.setMood(mood)
        if (thread == null && !paused) start()
    }

    /** Music switched off in settings. */
    @Synchronized fun stopAll() { owner = null; current = null; synth.fadeOut() }

    /** App went to the background: stop the stream but remember the mood. */
    @Synchronized fun pause() { paused = true; thread?.interrupt(); thread = null }
    @Synchronized fun resume() { paused = false; current?.let { synth.setMood(it); if (thread == null) start() } }

    private fun start() {
        val minBuf = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                // ~0.25 s, rounded up to whole 4-byte float frames: Android rejects any other size
                // ("Invalid audio buffer size") – 22050 bytes was exactly that, so music never started.
                .setBufferSizeInBytes((maxOf(minBuf, RATE) + 3) / 4 * 4)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.onFailure { lastError = "AudioTrack: ${it.message}" }.getOrNull() ?: return
        thread = Thread({
            val buf = FloatArray(RATE / 10)
            try {
                track.play()
                while (!Thread.currentThread().isInterrupted) {
                    synth.render(buf)
                    val v = volume
                    for (i in buf.indices) buf[i] *= v
                    val n = track.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING)
                    if (n < 0) { lastError = "write failed ($n)"; break }
                    written += buf.size
                    if (synth.silent) break                                // faded out: free the audio device
                }
            } catch (e: Exception) {
                lastError = e.javaClass.simpleName + ": " + e.message      // was swallowed silently before
            } finally {
                runCatching { track.stop() }; track.release()
                synchronized(this) {
                    if (thread === Thread.currentThread()) thread = null
                    // A new mood arrived just as the old one faded out: keep playing.
                    if (thread == null && !paused && current != null && !synth.silent) start()
                }
            }
        }, "velthar-music").apply { priority = Thread.NORM_PRIORITY - 1; isDaemon = true; start() }
    }
}
