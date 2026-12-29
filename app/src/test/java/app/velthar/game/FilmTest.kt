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
    @Test fun theFilmOfAStoryHasItsGreatMoments() { fun you(t: String, r: app.velthar.data.Roll? = null) = app.velthar.data.ChatMessage("user", t, roll = r)
        fun told(t: String, act: Int? = null) = app.velthar.data.ChatMessage("assistant", t.padEnd(50, '.'), opens = act?.let { app.velthar.data.ActOpening(it) })
        val s = app.velthar.data.Story(title = "x", messages = listOf(told("Anfang"), you("a"), told("Alltag")) + (1..8).flatMap { listOf(you("w"), told("Weg $it")) } + listOf(you("b", app.velthar.data.Roll("Mut", 1, 0, 12)), told("Patzer"), you("c"), told("Zweiter", 2), you("d"), told("Dritter", 3), you("e"), told("Schluss")))
        assertEquals(listOf("Anfang", "Patzer", "Zweiter", "Dritter", "Schluss"), Film.scenes(s).map { it.text.trim('.') }); assertTrue(Film.scenes(s.copy(messages = s.messages.take(1))).size == 1) }
    @Test fun aGreatMomentIsShort() { val f = Film.short(RadioPlay.cast(page, listOf(hedda, tay)), listOf("Hedda", "Tay")); assertEquals(4, f.size); assertTrue(f.any { it.who != null }); assertTrue(f.sumOf { it.seconds.toDouble() } < 20) }
    @Test fun theWordsAroundASentenceTellHowItIsSaid() { val p = "Osdred ballt die Faust und knurrt: „Raus hier!“ „Nein“, sagt Hedda und lacht laut. „Dann eben nicht.“ Der Regen weint."
        assertEquals("Osdred ballt die Faust und knurrt", Film.how(p, "Raus hier!")); assertEquals(", sagt Hedda und lacht laut", Film.how(p, "Nein")); assertEquals("", Film.how(p, "Dann eben nicht.")) }
    @Test fun aTalkIsAFilmToo() { fun m(r: String, t: String) = app.velthar.data.ChatMessage(r, t, time = 0)
        val all = listOf(m("user", "Alt ".repeat(80)), m("assistant", "Früher ".repeat(50)), m("user", "*nicke* Komm mit."), m("assistant", "*lacht leise* Wohin denn? *zeigt auf den See* Dahin?"))
        val part = Film.exchange(all, all.last(), 40); assertEquals(2, part.size)
        val l = Film.talk(part, { if (it.role == "user") tay else hedda }) { "Hedda" }
        assertEquals(listOf("Nicke.", "Komm mit.", "Hedda lacht leise.", "Wohin denn?", "Hedda zeigt auf den See.", "Dahin?"), l.map { it.first.text }); assertEquals(listOf("Tay", "Tay", "Hedda", "Hedda", "Hedda", "Hedda"), l.map { it.second })
        val f = Film.of(l.map { it.first }, listOf("Hedda", "Tay"), does = { x -> l.first { it.first === x }.second }); assertEquals("Tay", f[1].seen); assertTrue(f.drop(1).dropLast(1).all { it.seen != null }) }

    @Test fun wordsEndLikeASentence() { assertEquals("Then we swim.", RadioPlay.whole("Then we swim,")); assertEquals("“Then we swim.”", RadioPlay.whole("“Then we swim,”")); assertEquals("Na gut, dann eben", RadioPlay.whole("Na gut, dann eben"))
        app.velthar.data.Lang.en = true; try { for (k in Skills.trees.values.flatten().map { it.name } + listOf("Geschick", "Kraft", "Heimlichkeit", "Wahrnehmung", "Mut", "Wissen")) assertNotEquals("no English for $k", k, app.velthar.data.label(k)) } finally { app.velthar.data.Lang.en = false } }
}
