package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs the real playback thread (Robolectric's AudioTrack) – proves music starts, flows and stops. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MusicPlaybackTest {
    @Test fun startsFlowsAndFadesOut() {
        Music.resume()
        Music.play("test", Mood.TAVERN)
        Thread.sleep(1500)
        assertNull("error: ${Music.lastError}", Music.lastError)
        assertTrue("thread not running", Music.playing)
        assertTrue("no samples written: ${Music.written}", Music.written > 10_000)
        Music.play("other", null)                 // someone else's screen leaving: keeps playing
        Thread.sleep(300)
        assertTrue(Music.playing)
        Music.play("test", null)                  // owner leaves: fades out and frees the device
        Thread.sleep(4000)
        assertFalse("still playing after fade-out", Music.playing)
        Music.play("again", Mood.NIGHT)           // and starts again
        Thread.sleep(800)
        assertTrue("didn't restart", Music.playing)
        Music.stopAll()
    }
}
