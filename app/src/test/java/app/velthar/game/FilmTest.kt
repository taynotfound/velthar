package app.velthar.game

import app.velthar.ai.RadioPlay
import org.junit.Assert.*
import org.junit.Test

class FilmTest {
    private val hedda = RadioPlay.Role("Hedda", female = true); private val tay = RadioPlay.Role("Tay")
    private val page = "Nebel liegt auf der Brücke. Hedda stellt den Eierkorb ab und verschränkt die Arme. „Zoll ist Zoll“, sagt Hedda. „Zwei Kupfer, oder du schwimmst.“ „Ich habe nur Knöpfe“, sagt Tay. Hinter euch schreien die Gänse."
    private fun film() = Film.of(RadioPlay.cast(page, listOf(hedda, tay)), listOf("Hedda", "Tay"))

    @Test fun aFilmOpensAndCloses() { val f = film(); assertEquals(Film.Cut.RISE, f.first().cut); assertEquals(Film.Cut.LEAVE, f.last().cut); assertTrue(f.sumOf { it.seconds.toDouble() } in 15.0..60.0) }
    @Test fun everyWordIsShown() { val shown = film().joinToString(" ") { it.text }.filter(Char::isLetterOrDigit); assertEquals(page.replace("sagt Hedda", "").replace("sagt Tay", "").filter(Char::isLetterOrDigit), shown) }
    @Test fun whoeverSpeaksIsSeen() { val f = film(); assertTrue(f.filter { it.who != null }.isNotEmpty()); f.filter { it.who != null }.forEach { assertEquals(it.who, it.seen) }
        val sides = f.filter { it.who != null }.groupBy { it.who }.mapValues { e -> e.value.map { it.side }.toSet() }; assertEquals("each has a side", 1, sides["Hedda"]!!.size); assertNotEquals(sides["Hedda"], sides["Tay"]) }
    @Test fun noCutLooksLikeTheOneBefore() = film().zipWithNext().forEach { (a, b) -> assertFalse("$a / $b", a.cut == b.cut && a.seen == b.seen) }
    @Test fun longSentencesBreakWhereOneBreathes() { val long = "Du gehst durch das Tor, vorbei an den Gänsen, die dich nicht aus den Augen lassen, und weiter hinab zum Fluss, wo das Wasser schwarz und still unter dem Eis steht, als hätte jemand die Zeit angehalten."
        val p = Film.pieces(long); assertTrue(p.size > 1); assertTrue(p.all { it.length <= 120 }); assertEquals(long, p.joinToString(" ")) }
}
