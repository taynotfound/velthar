package app.velthar.ui

import android.graphics.*
import androidx.test.core.app.ApplicationProvider
import app.velthar.data.*
import app.velthar.game.StoryBook
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35])
class StoryBookTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
    private fun u(t: String, r: Roll? = null) = ChatMessage("user", t, roll = r, time = 1_790_000_000_000)
    private fun a(t: String) = ChatMessage("assistant", t, time = 1_790_000_000_000)
    private val scene = "Der Nebel liegt so dicht über der Furt, dass die Brücke in der Mitte einfach aufhört. Davor steht ein Schlagbaum, und vor dem Schlagbaum stehen sechs Gänse. Sie sehen dich an, als hätten sie dich erwartet, und zwar früher.\n\n»Zoll«, sagt eine Stimme aus dem Dunst. *Eine Messingmaske schiebt sich ins Licht der Laterne.* »Drei Silber. Oder eine Geschichte, die ich noch nicht kenne.«\n\nYsolde beugt sich zu dir. »Die Maske ist neu«, flüstert sie. »Der Mann darunter nicht.«"
    private fun story(plate: String? = null, end: Boolean = true, turns: Int = 5) = Story(id = "s", title = "Die Brücke von Rabenfurt", genre = "Mystery", messages = listOf(u("(Starte die erste Szene.)"), a(scene)) + (if (plate == null) emptyList() else listOf(ChatMessage("image", "PROMPT", image = plate))) +
        (1..turns).flatMap { listOf(u("Ich erzähle von dem Fuchs, der sich selbst verhaftet hat.", Roll("Diplomatie", 14, 3, 12)), a("Die Maske neigt sich ein Stück. Unter dem Messing zuckt etwas, das ein Lächeln sein könnte.\n\n»Und dann?«, fragt sie.\n\nEine der Gänse setzt sich. Es ist, wie du später erfährst, das höchste Lob, das an dieser Brücke je vergeben wurde.")) },
        ending = if (end) Ending("Die Gänse schweigen", "Als der Nebel sich hob, stand die Schranke offen, und niemand wollte sie je wieder schließen.\n\nDie sechs Gänse blieben. Sie haben jetzt Namen, einen Stall und mehr Autorität, als der Wache je zustand.", "Zollschreck", "", 1_790_400_000_000) else null)
    private fun plate(): String { val b = Bitmap.createBitmap(640, 420, Bitmap.Config.ARGB_8888); Canvas(b).drawRect(0f, 0f, 640f, 420f, Paint().apply { shader = LinearGradient(0f, 0f, 640f, 420f, 0xFF35506B.toInt(), 0xFFD79A5B.toInt(), Shader.TileMode.CLAMP) })
        val d = File(ctx.filesDir, "images").apply { mkdirs() }; File(d, "plate.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; return "plate.png" }
    private fun proof(s: Story) = BookPrint.Proof(2f).also { BookPrint(ctx, s, "Tay", listOf("Ysolde", "Pim", "Brann"), "Velthar").print(it) }.pages

    @Test fun quietWordsStandWhereTheyWereSaid() { val b = story(); val s = b.copy(asides = listOf(Aside("y", "Ysolde", "Traust du den Gänsen?", "*zupft an deinem Ärmel* Nein. Gänse schweigen nie ohne Grund.", 2))); val p = StoryBook.parts(s); assertEquals(StoryBook.parts(b).size + 1, p.size); assertTrue(p[1] is StoryBook.Whisper)
        val pages = proof(s); File("build/outputs/roborazzi/book_aside.png").outputStream().use { pages[1].compress(Bitmap.CompressFormat.PNG, 100, it) } }
    @Test fun aBookHoldsOnlyWhatWasPlayed() { val p = StoryBook.parts(story("x.png")); assertTrue(p[0] is StoryBook.Told); assertTrue(p[1] is StoryBook.Plate); assertFalse(p.any { it is StoryBook.Move && it.text.startsWith("(") })
        assertEquals("Ich gebe das Signal.", (StoryBook.parts(Story(messages = listOf(u("*Ich gebe das Signal.* (Jeder Begleiter entscheidet selbst nach Bindung, Laune und Lage, ob er folgt.)")))).single() as StoryBook.Move).text)
        assertEquals("Ein leises Nein." to listOf(4..8), StoryBook.italics("Ein *leise*s Nein.").let { it.first to it.second.map { r -> r.first..r.last } }); assertEquals("die-bruecke-ii.pdf", StoryBook.fileName("Die Brücke: II!")); assertEquals("a, b und c", StoryBook.people(listOf("a", "b", "c"))); assertFalse(StoryBook.may(Story())) }
    @Test fun itIsPrintedPageByPage() { val pages = proof(story(plate())); assertTrue("${pages.size}", pages.size in 4..8)
        val dir = File("build/outputs/roborazzi").apply { mkdirs() }; pages.forEachIndexed { i, b -> File(dir, "book_$i.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    @Test fun aLongTaleKeepsEveryLine() { val one = proof(story(end = false, turns = 2)).size; val long = proof(story(end = false, turns = 40)).size; assertTrue("$one $long", long > one + 9); assertTrue(proof(story(end = false).copy(messages = listOf(a("Wort ".repeat(4000))))).size > 10) }
}
