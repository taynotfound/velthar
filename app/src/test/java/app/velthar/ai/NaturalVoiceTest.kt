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

    private fun fakeInstall(vararg ids: String) {
        val root = File(ctx.filesDir, "voices")
        File(root, "espeak-ng-data").mkdirs(); File(root, "espeak-ng-data/.complete").writeText("ok")
        ids.forEach { File(root, it).mkdirs(); File(root, "$it/.complete").writeText("ok") }
    }

    @Test fun pathsWithSpacesAreEncoded() {
        assertEquals("espeak-ng-data/voices/%21v/Mr%20serious", NaturalVoice.encodePath("espeak-ng-data/voices/!v/Mr serious"))
        assertEquals("de_DE-thorsten-medium.onnx", NaturalVoice.encodePath("de_DE-thorsten-medium.onnx"))
    }

    @Test fun textIsSpokenSentenceBySentence() {
        assertEquals(listOf("Hallo!", "Pim hat einen Knopf.", "Willst du ihn sehen?"), NaturalVoice.sentences("Hallo! Pim hat einen Knopf. Willst du ihn sehen?"))
        assertEquals(emptyList<String>(), NaturalVoice.sentences(" … "))
    }

    @Test fun voicesAreChosenSensibly() {
        assertNull("nothing installed", NaturalVoice.voiceFor(ctx, null))
        fakeInstall("thorsten", "kerstin")
        assertEquals("thorsten", NaturalVoice.voiceFor(ctx, null)?.id)                                       // narrator
        val ysolde = Character(id = "y", fromTemplate = "ysolde")
        assertEquals("kerstin", NaturalVoice.voiceFor(ctx, ysolde)?.id)                                     // template voice
        val pim = Character(id = "p", fromTemplate = "pim")                                                  // wants eva (not installed) → a female voice
        assertEquals("kerstin", NaturalVoice.voiceFor(ctx, pim)?.id)
        assertEquals("thorsten", NaturalVoice.voiceFor(ctx, pim.copy(voice = "thorsten"))?.id)              // explicit choice wins
        val own = Character(id = "custom-123")
        assertEquals(NaturalVoice.voiceFor(ctx, own), NaturalVoice.voiceFor(ctx, own))                      // stable
    }

    /** Real download from Hugging Face with the app's own code. Opt-in: -Dvelthar.netTests=true */
    @Test fun realDownloadOfSmallestVoice() {
        assumeTrue(System.getProperty("velthar.netTests") == "true")
        val eva = NaturalVoice.pack("eva")!!
        runBlocking { NaturalVoice.install(ctx, eva) { } }
        val root = File(ctx.filesDir, "voices")
        assertTrue(File(root, "eva/model.onnx").length() > 10_000_000)
        assertTrue(File(root, "eva/tokens.txt").length() > 100)
        assertTrue(File(root, "espeak-ng-data/de_dict").exists())
        assertTrue(File(root, "espeak-ng-data/voices/!v/Mr serious").exists())
        assertTrue(NaturalVoice.installed(ctx, eva))
        // Copy out for an end-to-end synthesis check outside the JVM.
        System.getProperty("velthar.voiceOut")?.let { out -> root.copyRecursively(File(out), overwrite = true) }
    }
}
