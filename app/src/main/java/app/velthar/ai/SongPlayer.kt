package app.velthar.ai

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.velthar.data.Song

/**
 * Plays one of Liadan's songs. The background music steps aside while a song plays and comes back after;
 * reading aloud stops (one voice at a time). Renders on its own thread – a song is ready in well under a second.
 */
object SongPlayer {
    var playing by mutableStateOf<String?>(null)      // song id
        private set
    var paused by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set

    @Volatile private var worker: Thread? = null
    @Volatile private var track: AudioTrack? = null
    @Volatile private var run = 0
    @Volatile private var seekTo = -1
    private var musicWasOn = false

    /** Rendered audio, newest few kept (a 2-minute song is ~5 MB). */
    private val cache = object : LinkedHashMap<String, ShortArray>(4, .75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, ShortArray>) = size > 3
    }
    fun pcm(song: Song): ShortArray = synchronized(cache) { cache.getOrPut(song.id + song.seed) { Chiptune.render(song) } }

    fun isPlaying(id: String) = playing == id && !paused

    /** Play, or pause/resume when it's the song already playing. */
    fun toggle(song: Song) = when {
        playing == song.id && !paused -> pause()
        playing == song.id && paused -> resume()
        else -> play(song)
    }

    @Synchronized fun play(song: Song, fromMs: Long = 0) {
        stop(restoreMusic = false)
        Speech.stop()
        if (!musicWasOn) musicWasOn = Music.current != null && Music.playing
        Music.pause()
        val my = ++run
        playing = song.id; paused = false; positionMs = fromMs; durationMs = Chiptune.durationMs(song)
        worker = Thread({
            var t: AudioTrack? = null
            try {
                val pcm = pcm(song)
                if (my != run) return@Thread
                durationMs = pcm.size * 1000L / Chiptune.RATE
                t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(Chiptune.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes((maxOf(AudioTrack.getMinBufferSize(Chiptune.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), Chiptune.RATE / 2) + 1) / 2 * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM).build()
                synchronized(this) { if (my != run) { t.release(); return@Thread }; track = t }
                t.play()
                var i = (fromMs * Chiptune.RATE / 1000).toInt().coerceIn(0, pcm.size)
                val chunk = Chiptune.RATE / 10
                while (i < pcm.size && my == run) {
                    if (seekTo >= 0) { i = seekTo.coerceIn(0, pcm.size); seekTo = -1; runCatching { t.pause(); t.flush(); if (!paused) t.play() } }
                    if (paused) { Thread.sleep(80); continue }
                    val n = minOf(chunk, pcm.size - i)
                    val w = t.write(pcm, i, n, AudioTrack.WRITE_BLOCKING)
                    if (w < 0) break
                    i += w
                    positionMs = i * 1000L / Chiptune.RATE
                }
                if (my == run) Thread.sleep(300)
            } catch (_: InterruptedException) {
            } catch (_: Throwable) {
            } finally {
                synchronized(this) {
                    if (track === t) { runCatching { t?.stop() }; t?.release(); track = null }
                    if (my == run) finished()
                }
            }
        }, "velthar-song").apply { isDaemon = true; start() }
    }

    fun pause() { if (playing == null) return; paused = true; track?.let { runCatching { it.pause() } } }
    fun resume() { if (playing == null) return; paused = false; track?.let { runCatching { it.play() } } }
    fun seek(ms: Long) { if (playing == null) return; seekTo = (ms * Chiptune.RATE / 1000).toInt(); positionMs = ms }

    @Synchronized fun stop(restoreMusic: Boolean = true) {
        run++
        worker?.interrupt(); worker = null
        track?.let { runCatching { it.pause(); it.flush(); it.stop(); it.release() } }; track = null
        if (playing != null) { playing = null; paused = false; positionMs = 0 }
        if (restoreMusic) bringMusicBack()
    }

    private fun finished() { playing = null; paused = false; positionMs = 0; bringMusicBack() }

    private fun bringMusicBack() {
        if (musicWasOn && app.velthar.notify.AppVisibility.foreground) Music.resume()
        musicWasOn = false
    }
}
