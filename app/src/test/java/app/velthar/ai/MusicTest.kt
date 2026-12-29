package app.velthar.ai

import org.junit.Assert.*
import org.junit.Test
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.sqrt

class MusicTest {
    private fun render(m: Mood, seconds: Int, rate: Int = 22_050): FloatArray {
        val s = MusicSynth(rate)
        s.setMood(m)
        val out = FloatArray(rate * seconds)
        val buf = FloatArray(rate / 10)
        var i = 0
        while (i < out.size) { s.render(buf); buf.copyInto(out, i, 0, minOf(buf.size, out.size - i)); i += buf.size }
        return out
    }

    @Test fun everyMoodIsCleanAndAudible() {
        Mood.entries.forEach { m ->
            val x = render(m, 8)
            assertTrue("$m has NaN", x.none { it.isNaN() })
            assertTrue("$m clips", x.all { abs(it) <= 1f })
            val rms = sqrt(x.drop(22_050 * 3).map { it * it }.average())   // after the fade-in
            assertTrue("$m too quiet: $rms", rms > 0.02)
            assertTrue("$m too loud: $rms", rms < 0.6)
        }
    }

    @Test fun everySoundEffectIsCleanShortAndAudible() {
        Sfx.entries.forEach { e ->
            val x = SfxSynth.render(e)
            assertTrue("$e has NaN", x.none { it.isNaN() })
            assertTrue("$e clips", x.all { abs(it) <= 1f })
            assertTrue("$e too long", x.size <= SfxSynth.RATE * 2)
            val peak = x.maxOf { abs(it) }
            assertTrue("$e too quiet: $peak", peak > 0.08)
            assertTrue("$e ends with a click", abs(x.last()) < 0.01)
        }
    }

    @Test fun moodsSoundDifferent() {
        val a = render(Mood.TAVERN, 6); val b = render(Mood.NIGHT, 6)
        val diff = a.indices.drop(22_050 * 3).sumOf { abs(a[it] - b[it]).toDouble() } / (a.size - 22_050 * 3)
        assertTrue(diff > 0.01)
    }

    @Test fun moodFromScene() {
        assertEquals(Mood.BATTLE, MusicSynth.moodOf("Der Troll greift an, Brandt zieht das Schwert.", "Gasthaus"))
        assertEquals(Mood.TAVERN, MusicSynth.moodOf("Die Wirtin stellt dir einen Krug hin.", "Gasthaus zum Eber"))
        assertEquals(Mood.FOREST, MusicSynth.moodOf("Pim summt.", "Flüsterwald, Lichtung"))
        assertEquals(Mood.MYSTERY, MusicSynth.moodOf("Die Rune unter dem Moos glüht.", ""))
        assertEquals(Mood.CALM, MusicSynth.moodOf("Ihr redet über das Wetter.", ""))
    }

    /** Writes 15-second previews to build/outputs/music so the moods can be listened to. */
    @Test fun writePreviews() {
        val dir = File("build/outputs/music").apply { mkdirs() }
        Mood.entries.forEach { m ->
            val x = render(m, 15)
            val pcm = ByteArray(x.size * 2)
            x.forEachIndexed { i, v -> val s = (v * 32767).toInt(); pcm[2 * i] = (s and 0xff).toByte(); pcm[2 * i + 1] = (s shr 8 and 0xff).toByte() }
            DataOutputStream(FileOutputStream(File(dir, "${m.name.lowercase()}.wav"))).use { o ->
                fun le32(v: Int) { o.write(v and 0xff); o.write(v shr 8 and 0xff); o.write(v shr 16 and 0xff); o.write(v shr 24 and 0xff) }
                fun le16(v: Int) { o.write(v and 0xff); o.write(v shr 8 and 0xff) }
                o.writeBytes("RIFF"); le32(36 + pcm.size); o.writeBytes("WAVEfmt "); le32(16); le16(1); le16(1); le32(22_050); le32(44_100); le16(2); le16(16)
                o.writeBytes("data"); le32(pcm.size); o.write(pcm)
            }
        }
        Sfx.entries.forEach { e -> wav(File(dir, "sfx_${e.name.lowercase()}.wav"), SfxSynth.render(e)) }
    }

    private fun wav(f: File, x: FloatArray) {
        val pcm = ByteArray(x.size * 2)
        x.forEachIndexed { i, v -> val s = (v * 32767).toInt(); pcm[2 * i] = (s and 0xff).toByte(); pcm[2 * i + 1] = (s shr 8 and 0xff).toByte() }
        DataOutputStream(FileOutputStream(f)).use { o ->
            fun le32(v: Int) { o.write(v and 0xff); o.write(v shr 8 and 0xff); o.write(v shr 16 and 0xff); o.write(v shr 24 and 0xff) }
            fun le16(v: Int) { o.write(v and 0xff); o.write(v shr 8 and 0xff) }
            o.writeBytes("RIFF"); le32(36 + pcm.size); o.writeBytes("WAVEfmt "); le32(16); le16(1); le16(1); le32(22_050); le32(44_100); le16(2); le16(16)
            o.writeBytes("data"); le32(pcm.size); o.write(pcm)
        }
    }
}
