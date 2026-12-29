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
    private fun proof(s: Story) = BookPrint.Proof(2f).also { BookPrint(ctx, s, "Tay", listOf("Erishti", "Pim", "Brandt"), "Velthar").print(it) }.pages

    @Test fun quietWordsStandWhereTheyWereSaid() { val b = story(); val s = b.copy(asides = listOf(Aside("y", "Erishti", "Traust du den Gänsen?", "*zupft an deinem Ärmel* Nein. Gänse schweigen nie ohne Grund.", 2))); val p = StoryBook.parts(s); assertEquals(StoryBook.parts(b).size + 1, p.size); assertTrue(p[1] is StoryBook.Whisper)
        val pages = proof(s); File("build/outputs/roborazzi/book_aside.png").outputStream().use { pages[1].compress(Bitmap.CompressFormat.PNG, 100, it) } }
    @Test fun whatWasFoundIsPrintedToo() { val b = story(); val found = listOf(Written("Brief", "An den Lotsen", "Komm nicht zum Turm. Nicht vor Mitternacht, und nicht mit ihr. Sie hat die Karte zweimal verkauft.", "Odile"), Written("Steckbrief", "Gesucht", "Oda, Wirtin. Besondere Kennzeichen: neun Finger.\n40 Gold.", "Ein besorgter Freund"), Written("Inschrift", "", "Wer hier läutet, dem wird geantwortet")); var k = 0
        val s = b.copy(messages = b.messages.map { if (it.role == "assistant" && k < 3) it.copy(paper = found[k++]) else it }); assertEquals(found, StoryBook.parts(s).filterIsInstance<StoryBook.Found>().map { it.paper })
        proof(s).forEachIndexed { i, p -> File("build/outputs/roborazzi/book_found_$i.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    @Test fun aBookHoldsOnlyWhatWasPlayed() { val p = StoryBook.parts(story("x.png")); assertTrue(p[0] is StoryBook.Told); assertTrue(p[1] is StoryBook.Plate); assertFalse(p.any { it is StoryBook.Move && it.text.startsWith("(") })
        assertEquals("Ich gebe das Signal.", (StoryBook.parts(Story(messages = listOf(u("*Ich gebe das Signal.* (Jeder Begleiter entscheidet selbst nach Bindung, Laune und Lage, ob er folgt.)")))).single() as StoryBook.Move).text)
        assertEquals("Ein leises Nein." to listOf(4..8), StoryBook.italics("Ein *leise*s Nein.").let { it.first to it.second.map { r -> r.first..r.last } }); assertEquals("die-bruecke-ii.pdf", StoryBook.fileName("Die Brücke: II!")); assertEquals("a, b und c", StoryBook.people(listOf("a", "b", "c"))); assertFalse(StoryBook.may(Story())) }
    @Test fun itIsPrintedPageByPage() { val pages = proof(story(plate())); assertTrue("${pages.size}", pages.size in 4..8)
        val dir = File("build/outputs/roborazzi").apply { mkdirs() }; pages.forEachIndexed { i, b -> File(dir, "book_$i.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    @Test fun newPlacesAreChaptersAndTheWayIsAMap() { val b = story(turns = 6); val way = listOf(Where("Taverne »Zum Krummen Krug«", "Abend"), Where("Hafen, Pier 3", "Nacht", "Nebel"), Where("Hafen, vor der Laterne", "Nacht"), Where("An Deck der Seeschwalbe", "Morgen"), Where("Schmugglerhöhle"), Where("Irgendwo dazwischen"), Where("Brücke von Rabenfurt", "Abend", "Nebel")); var k = 0
        val s = b.copy(messages = b.messages.map { if (it.role == "assistant") it.copy(place = way[k++]) else it }); assertEquals(listOf(1 to "Taverne »Zum Krummen Krug«", 2 to "Hafen, Pier 3", 3 to "An Deck der Seeschwalbe", 4 to "Schmugglerhöhle", 5 to "Irgendwo dazwischen", 6 to "Brücke von Rabenfurt"), StoryBook.parts(s).filterIsInstance<StoryBook.Chapter>().map { it.n to it.where.place })
        assertTrue(StoryBook.parts(b).none { it is StoryBook.Chapter }); proof(s).forEachIndexed { i, p -> File("build/outputs/roborazzi/book_way_$i.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    @Test fun aNewActHasItsOwnLeaf() { val b = story(turns = 3); val last = b.messages.indexOfLast { it.role == "assistant" }; val s = b.copy(messages = b.messages.mapIndexed { i, m -> if (i == last) m.copy(opens = app.velthar.data.ActOpening(2, "Die Maske fällt")) else m })
        assertEquals("Die Maske fällt", StoryBook.parts(s).filterIsInstance<StoryBook.Act>().single().opens.beat); proof(s).forEachIndexed { i, p -> File("build/outputs/roborazzi/book_act_$i.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    @Test fun theHunchesAreInTheBook() { val b = story(turns = 1); val s = b.copy(ending = b.ending!!.copy(verdicts = listOf(Verdict("Hedda trägt die Messingmaske selbst.", 1, "Es war ihr Sohn, aber sie wusste davon."), Verdict("Die siebte Gans hat es nie gegeben.", 2, "Niemand hat je eine siebte gezählt."), Verdict("Der Fährmann lügt.", 0, ""))))
        proof(s).last().let { p -> File("build/outputs/roborazzi/book_hunch.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    @Test fun aLongTaleKeepsEveryLine() { val one = proof(story(end = false, turns = 2)).size; val long = proof(story(end = false, turns = 40)).size; assertTrue("$one $long", long > one + 9); assertTrue(proof(story(end = false).copy(messages = listOf(a("Wort ".repeat(4000))))).size > 10) }
    @Test fun anAdventureWithFriendsIsABookToo() { val M = app.velthar.ai.Multiplayer.Member("david", "David"); val r = app.velthar.ai.Multiplayer.Room("r1", "adventure", "Die Zugbrücke", "Eine Burg, die niemanden hineinlässt.", listOf(app.velthar.ai.Multiplayer.Member("tay", "Tay"), M))
        fun m(n: Int, who: String, role: String, t: String, gone: Boolean = false) = app.velthar.ai.Multiplayer.Msg(n, who, role, t, 1_790_000_000_000L + n, gone)
        val s = StoryBook.ofRoom(r, listOf(m(1, "tay", "system", "Tay joined"), m(2, "tay", "narrator", "Die Zugbrücke ächzt. Regen läuft über die Ketten.\n\n„Losung!“, ruft jemand von oben. Es klingt, als hätte er sie selbst vergessen."),
            m(3, "david", "player", app.velthar.game.Checks.line("Ich springe, bevor sie ganz oben ist!", Roll("Geschick", 20, 1, 12))), m(4, "tay", "player", "[removed by moderation]", true), m(5, "tay", "narrator", "David fliegt. Es sieht fast gewollt aus.")))
        val p = StoryBook.parts(s); assertEquals(listOf("Told", "Move", "Told"), p.map { it.javaClass.simpleName }); assertEquals("David: Ich springe, bevor sie ganz oben ist!", (p[1] as StoryBook.Move).text); assertEquals(20, (p[1] as StoryBook.Move).roll?.die)
        val pages = BookPrint.Proof(2f).also { BookPrint(androidx.test.core.app.ApplicationProvider.getApplicationContext(), s, "Tay", listOf("David"), "Velthar").print(it) }.pages; assertEquals(2, pages.size)
        pages.forEachIndexed { i, b -> File("build/outputs/roborazzi/book_friends_$i.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
}
