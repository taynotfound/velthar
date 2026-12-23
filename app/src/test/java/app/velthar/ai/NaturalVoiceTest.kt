package app.velthar.ai

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.velthar.data.Character
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NaturalVoiceTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun textIsSpokenSentenceBySentence() {
        assertEquals(listOf("Hallo!", "Pim hat einen Knopf.", "Willst du ihn sehen?"), NaturalVoice.sentences("Hallo! Pim hat einen Knopf. Willst du ihn sehen?"))
        assertEquals(emptyList<String>(), NaturalVoice.sentences(" … "))
        val long = "Der Rabe hüpft auf die Lehne deines Stuhls, legt den Kopf schief und stiehlt dir einen Krümel vom Brot."
        assertEquals("a long start is cut, so the voice begins sooner", listOf("Der Rabe hüpft auf die Lehne deines Stuhls,", "legt den Kopf schief und stiehlt dir einen Krümel vom Brot."), NaturalVoice.pieces(listOf(long to "de")).map { it.first })
        assertEquals(listOf("Ciao!" to "it", "Setz dich." to "de"), NaturalVoice.pieces(listOf("Ciao!" to "it", " Setz dich." to "de")))
    }

    @Test fun voicesAreChosenSensibly() {
        assertEquals("f3", NaturalVoice.voiceFor(Character(id = "y", fromTemplate = "ysolde")).id)
        val pim = Character(id = "p", fromTemplate = "pim")
        assertEquals("m1", NaturalVoice.voiceFor(pim.copy(voice = "m1")).id)                                // explicit choice wins
        assertEquals("a voice chosen among the old ones keeps its kind", "f1", NaturalVoice.voiceFor(pim.copy(voice = "kerstin")).id)
        val own = Character(id = "custom-123")
        assertEquals(NaturalVoice.voiceFor(own), NaturalVoice.voiceFor(own))                                  // steady
        assertEquals(NaturalVoice.VOICES.size, NaturalVoice.VOICES.map { it.sid }.toSet().size)
        assertNotNull(NaturalVoice.voiceFor(null))
    }

    @Test fun theOldVoicesMakeRoom() {
        val root = File(ctx.filesDir, "voices")
        listOf("thorsten", "espeak-ng-data", "supertonic3").forEach { File(root, it).mkdirs(); File(root, "$it/.complete").writeText("ok") }
        assertTrue(NaturalVoice.dropOld(ctx)); assertFalse(NaturalVoice.dropOld(ctx))
        assertEquals(listOf("supertonic3"), root.list()!!.toList()); assertTrue(NaturalVoice.installed(ctx))
        assertFalse("nothing to play without the voices", File(root, "supertonic3").deleteRecursively().let { NaturalVoice.installed(ctx) })
    }

    /**
     * The real thing: the app's own download from Hugging Face (interrupted once), then the real model through the real native
     * interface. Opt-in: -Pvelthar.netTests -Pvelthar.voiceOut=<folder>, -Pvelthar.sherpaLinux=<folder of the Linux JNI library>.
     */
    @Test fun realDownloadAndRealSpeech() {
        assumeTrue(System.getProperty("velthar.netTests") == "true")
        val dir = File(ctx.filesDir, "voices/supertonic3")
        runBlocking { runCatching { NaturalVoice.install(ctx) { f -> if (f > 0.1f) error("connection lost") } } }
        assertFalse(NaturalVoice.installed(ctx))
        assertTrue("what came is kept", dir.listFiles()!!.any { it.name.endsWith(".part") && it.length() > 1_000_000 })
        runBlocking { NaturalVoice.install(ctx) { } }
        assertTrue(NaturalVoice.installed(ctx))
        val out = System.getProperty("velthar.voiceOut").orEmpty().ifEmpty { return }
        val fr = NaturalVoice.sound(ctx, NaturalVoice.voice("f3")!!, "J'ai vingt ans.", "fr", 0.95f)
        val de = NaturalVoice.sound(ctx, NaturalVoice.voice("m2")!!, "Der Rabe hüpft auf die Lehne und stiehlt dir einen Krümel vom Brot.", "de", 1f)
        val slow = NaturalVoice.sound(ctx, NaturalVoice.voice("f3")!!, "J'ai vingt ans.", "fr", 0.75f)
        assertTrue(slow.samples.size > fr.samples.size)
        fr.save("$out/app_fr.wav"); de.save("$out/app_de.wav"); slow.save("$out/app_fr_slow.wav")
        NaturalVoice.release()
    }
}
