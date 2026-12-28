package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.*

class ReadingTest {
    private fun zip(vararg f: Pair<String, String>) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> f.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } } }.toByteArray().inputStream()
    private fun page(h: String, t: String) = "<html><head><title>x</title><style>p{color:red}</style></head><body><h1>$h</h1><p>$t</p><script>alert(1)</script></body></html>"
    private val opf = """<package><metadata><dc:title>Die Insel &amp; das Meer</dc:title><dc:creator opf:role="aut">A. Sturm</dc:creator></metadata><manifest><item href="t/zwei.xhtml" id="b"/><item id="a" href="t/eins%20a.xhtml"/><item id="c" href="bild.png"/></manifest><spine><itemref idref="a"/><itemref idref="b"/><itemref idref="weg"/></spine></package>"""
    @Test fun anEpubIsReadInItsOrder() { val b = Reading.epub(zip("META-INF/container.xml" to "<rootfile full-path=\"OPS/buch.opf\"/>", "OPS/t/zwei.xhtml" to page("Zwei", "Der Leuchtturm fiel. ".repeat(60)), "OPS/buch.opf" to opf, "OPS/t/eins a.xhtml" to page("Eins", "M&ouml;wen &#8222;schrien&#x201C;. ".repeat(60))))!!
        assertEquals("Die Insel & das Meer", b.title); assertEquals("A. Sturm", b.author); assertTrue(b.text.startsWith("# Eins\n\nMöwen „schrien“.")); assertTrue(b.text.indexOf("# Zwei") > b.text.indexOf("Möwen")); assertFalse(b.text.contains("alert") || b.text.contains("color") || b.text.contains("<")) }
    @Test fun whatIsNoBook() { assertNull(Reading.epub(zip("a.txt" to "hallo"))); assertNull(Reading.epub("kein zip".byteInputStream())); assertNull(Reading.text("zu kurz".toByteArray(), "a.txt")); assertNull(Reading.text(ByteArray(5000) { (it % 7).toByte() }, "a.bin")) }
    @Test fun oldLettersAreRead() { val t = "Über den Fluß. ".repeat(200); assertEquals(t.trim(), Reading.text(t.toByteArray(charset("windows-1252")), "x/Mein_Buch.txt")!!.text); assertEquals("Mein Buch", Reading.text(t.toByteArray(), "x/Mein_Buch.txt")!!.title) }

    private val day = 86_400_000L
    private val book = (0 until 200).joinToString("\n\n") { i -> if (i == 20) "Kapitän Brandt vergräbt den silbernen Kompass unter der Mole." else if (i == 190) "Am Schluss ist Brandt der Mörder." else "Absatz $i: Der Wind ging über die Dünen und niemand sprach davon, dass wieder ein Boot fehlte, obwohl es alle wussten." }
    private val lent = Lent(who = "a", title = "Die Mole", length = book.length, since = 0, days = 10)
    @Test fun theyReadOnDayByDay() { assertTrue(Reading.at(lent, 0) in 1..2000); val on = (0..10).map { Reading.at(lent, it * day) }; assertEquals(on.sorted(), on); assertEquals(book.length, Reading.at(lent, 11 * day)); assertTrue(Reading.done(lent, 10 * day)); assertFalse(Reading.done(lent, 5 * day)); assertEquals(100, Reading.percent(lent, 99 * day))
        assertTrue(Reading.at(lent, -day) <= 2000); assertEquals(1, Reading.days(Character(name = "A"), 5000)); assertEquals(14, Reading.days(Character(name = "A"), 3_000_000)); assertTrue(Reading.days(Character(name = "A", tagline = "liest alles"), 600_000) < Reading.days(Character(name = "A"), 600_000)) }
    /** The heart of it: nobody gives away what they have not read. */
    @Test fun nothingBeyondWhereTheyAre() { val n = Reading.note(lent, book, "Wie findest du das Buch? Was ist mit dem Kompass?", "", 5 * day); assertTrue(n.contains("silbernen Kompass")); assertFalse(n.contains("Mörder")); assertTrue(n.contains("kennst nur"))
        assertTrue(Reading.note(lent, book, "Wer war der Mörder im Buch?", "", 12 * day).contains("Brandt der Mörder")); assertTrue("stays small", n.length < 3600) }
    @Test fun onlyWhenItComesUp() { val n = Reading.note(lent, book, "Magst du Kaffee?", "", 5 * day); assertFalse(n.contains("ZULETZT")); assertTrue(n.length < 330); assertTrue(Reading.note(lent, book, "Und die Mole?", "", 5 * day).contains("ZULETZT")); assertFalse(Reading.note(lent, null, "Wie ist das Buch?", "", day).contains("ZULETZT")) }
}
