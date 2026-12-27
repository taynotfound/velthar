package app.velthar.ui

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35])
class PageCardTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private fun save(b: Bitmap, n: String) = File("build/outputs/roborazzi/$n.png").apply { parentFile!!.mkdirs() }.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    @Test fun aPageAsAPicture() { val m = ChatMessage("assistant", "Der Regen trommelt auf die Planken. Ysolde zieht dich hinter die Fässer, eine Hand auf deinem Mund.\n\n„Drei Laternen“, flüstert sie, „und keine davon gehört dem Hafenmeister.“\n\nDann geht die erste aus. Und jemand lacht, ganz nah, so wie man lacht, wenn man seit Stunden wartet.")
        val s = Story(title = "Die Schönheit hat Zähne", messages = listOf(ChatMessage("assistant", "Im Wald, mittags."), m), state = GameState(location = "Hafen, Pier 3", time = "22:10", weather = "Regen")); val b = PageCard.ofStory(ctx, s, m); save(b, "21n_page_card"); assertEquals(1080, b.width); assertTrue(b.height in 1080..1900)
        assertEquals(Room.WATERSIDE, PageCard.viewAt(s, m).room); assertEquals(Room.WOODS, PageCard.viewAt(s, s.messages[0]).room) }
    @Test fun wordsAsAPicture() { val c = Templates.companion("ysolde")!!.toCharacter(); val b = PageCard.ofWords(ctx, c, ChatMessage("assistant", "*wischt Tinte über die Stelle* T wie Tinte. Lach noch einmal, und du schreibst die Fußnoten.")); save(b, "29g_words_card"); assertTrue(b.height >= 1080); val d = PageCard.ofWords(ctx, c.copy(fromTemplate = null), ChatMessage("assistant", "Hm.")); assertTrue("her face takes more room than a painted place", b.getPixel(540, 700) != d.getPixel(540, 700)) }
    @Test fun aLongPageEndsAtASentence() { val t = "Es regnet noch immer. ".repeat(80); val x = PageCard.excerpt(t); assertTrue(x.length in 500..820); assertTrue(x.endsWith("immer.")); assertEquals("Kurz.", PageCard.excerpt(" Kurz. ")) }
}
