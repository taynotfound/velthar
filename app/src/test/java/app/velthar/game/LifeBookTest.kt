package app.velthar.game

import app.velthar.data.BookEntry
import app.velthar.data.LifeBook
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LifeBookTest {
    private val today = LocalDate.of(2026, 12, 20).toEpochDay()
    @Test fun amountsAreReadToTheCent() {
        mapOf("23,40" to 2340L, "23.40" to 2340L, "1.234,50" to 123450L, "1,234.50" to 123450L, "12" to 1200L, "12,5" to 1250L, "1.200" to 120000L, "0,99 €" to 99L, "EUR 7.05" to 705L).forEach { (s, c) -> assertEquals(s, c, LifeBooks.cents(s)) }
        listOf("", "abc", "0", "-5,00", "99999999999999", null).forEach { assertNull("$it", LifeBooks.cents(it)) }
        assertEquals("1.234,50 €", LifeBooks.money(123450)); assertEquals("−0,05 €", LifeBooks.money(-5)); assertEquals("1.000.000,00 €", LifeBooks.money(100_000_000))
    }
    @Test fun whatTheAiReadIsChecked() {
        val e = LifeBooks.read("""Gern: {"e":[{"k":"spend","t":"Rewe","eur":"23.40","cat":"food","d":1},{"k":"meet","who":["Mia","mia","<b>Tom</b>"],"t":"Kaffee","min":90,"rest":true,"work":false,"d":0},
            {"k":"spend","t":"ohne Betrag"},{"k":"meet","who":[]},{"k":"do","t":"Momo","min":99999,"d":-4},{"k":"hack","t":"x"},{"k":"income","t":"Lohn","eur":1200,"d":9999}]}""", today)!!
        assertEquals(listOf("spend", "meet", "do", "income"), e.map { it.kind }); assertEquals(2340L, e[0].cents); assertEquals("FOOD", e[0].category); assertEquals(today - 1, e[0].day)
        assertEquals(listOf("Mia", "b Tom /b"), e[1].people); assertEquals(1, e[1].energy); assertEquals(false, e[1].productive); assertEquals(1440, e[2].minutes); assertEquals(today, e[2].day); assertEquals(120000L, e[3].cents); assertEquals(today - 60, e[3].day)
        assertNull(LifeBooks.read("Ich kann das nicht.", today)); assertTrue(LifeBooks.read("{\"e\":[]}", today)!!.isEmpty())
    }
    @Test fun aReceiptKeepsItsPrintedTotal() {
        val e = LifeBooks.receipt("""{"shop":"REWE","date":"2026-12-19","total":"5.18","cat":"FOOD","items":[{"n":"Milch","eur":"1.19"},{"n":"Brot","eur":"3.99"},{"n":"??"}]}""", today)!!
        assertEquals(518L, e.cents); assertEquals(today - 1, e.day); assertEquals(2, e.items.size); assertFalse(LifeBooks.looksOff(e)); assertTrue(LifeBooks.looksOff(e.copy(cents = 918)))
        assertNull(LifeBooks.receipt("NONE", today)); assertNull(LifeBooks.receipt("Ein Hund im Schnee.", today)); assertNull(LifeBooks.receipt("""{"shop":"REWE"}""", today))
        assertEquals(today, LifeBooks.receipt("""{"total":"3","date":"2031-01-01"}""", today)!!.day)
        val b = LifeBook(entries = listOf(e)); assertTrue(LifeBooks.twin(b, e.copy(id = "neu"))); assertFalse(LifeBooks.twin(b, e.copy(id = "neu", cents = 519)))
    }
    @Test fun aDiscountIsPartOfTheReceipt() {
        val e = LifeBooks.receipt("""{"shop":"REWE","date":"2026-12-19","total":"10.68","items":[{"n":"MILCH","eur":"1.19"},{"n":"ROGGENBROT","eur":"3.49"},{"n":"GOUDA","eur":"2.79"},{"n":"BANANEN","eur":"1.51"},{"n":"SPUELMITTEL","eur":"1.95"},{"n":"PFAND","eur":"0.25"},{"n":"RABATT","eur":"-0.50"}]}""", today)!!
        assertEquals(-50L, e.items.last().cents); assertEquals(e.cents, e.items.sumOf { it.cents }); assertFalse(LifeBooks.looksOff(e))
    }
    @Test fun notesWorkWithoutAnyAi() {
        val e = LifeBooks.byHand("- Rewe 23,40\nKaffee mit Mia und Tom 1,5 h, tat gut\ngelesen: Momo 40 min\nGehalt 1.850 €\ngestern Kino 12 Euro\nMorgen wird schön", today)
        assertEquals(listOf("spend", "meet", "do", "income", "spend"), e.map { it.kind }); assertEquals(listOf(2340L, 0L, 0L, 185000L, 1200L), e.map { it.cents }); assertEquals("FOOD", e[0].category)
        assertEquals(listOf("Mia", "Tom"), e[1].people); assertEquals(90, e[1].minutes); assertEquals(1, e[1].energy); assertEquals("Momo", e[2].what); assertEquals(40, e[2].minutes); assertEquals(today - 1, e[4].day); assertEquals("FUN", e[4].category)
        assertEquals(2, LifeBooks.byHand("Rewe 23,40, Aldi 5,10", today).size)
        assertEquals(-1, LifeBooks.byHand("Treffen mit Tom, nicht erholsam", today).single().energy)
    }
    @Test fun theMonthAddsUp() {
        val b = LifeBook(entries = listOf(BookEntry(kind = "income", day = today, what = "Lohn", cents = 100000), BookEntry(kind = "spend", day = today, what = "Rewe", cents = 2340, category = "FOOD"), BookEntry(kind = "spend", day = today - 2, what = "Aldi", cents = 60, category = "FOOD"),
            BookEntry(kind = "meet", day = today, what = "", people = listOf("Mia"), minutes = 90, energy = 1), BookEntry(kind = "meet", day = today - 9, people = listOf("mia", "Tom"), minutes = 30, energy = -1), BookEntry(kind = "spend", day = today - 30, what = "alt", cents = 999)))
        val m = LifeBooks.month(b, YearMonth.of(2026, 12)); assertEquals(5, m.entries.size); assertEquals(2400L, m.spent); assertEquals(97600L, m.left); assertEquals(Spent.FOOD to 2400L, m.byCategory.single())
        assertEquals("Mia", m.friends[0].name.replaceFirstChar { it.uppercase() }); assertEquals(120, m.friends[0].minutes); assertEquals(0, m.friends[0].energy); assertEquals(2, m.friends[0].times); assertEquals(3, m.days); assertTrue(m.worthTelling)
        val f = LifeBooks.facts(m); assertTrue(f, "976,00 €" in f && "2 h" in f && "Dezember 2026" in f)
        assertTrue(LifeBooks.invented("Im Dezember 2026 blieben dir 976,00 €, zweimal Mia, 2 h.", f).isEmpty()); assertEquals(listOf("500"), LifeBooks.invented("Du hast 500 € gespart.", f)); assertTrue("976,00 €" in LifeBooks.plain(m))
    }
}
