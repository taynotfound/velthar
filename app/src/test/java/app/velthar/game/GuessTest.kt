package app.velthar.game

import app.velthar.data.GuessTurn
import app.velthar.data.kindOf
import org.junit.Assert.*
import org.junit.Test

class GuessTest {
    private fun game(seed: Long = 3) = Guess.start("ulf", "Ulf", (1..4).map { "k$it" } + "ulf", (1..20).map { "o$it" }, seed)
    @Test fun theBoard() { for (s in 0L..60L) { val g = game(s); assertEquals(Guess.CARDS, g.board.toSet().size); assertTrue(g.secret in g.board); assertFalse("ulf" in g.board); assertTrue((1..4).all { "k$it" in g.board }) }
        assertTrue("not always the same", (0L..60L).map { game(it).secret }.toSet().size > 8); assertTrue("strangers too", Guess.start("a", "A", (1..30).map { "k$it" }, listOf("x", "y", "z"), 1).board.containsAll(listOf("x", "y", "z"))) }
    @Test fun answersAreRead() { val names = listOf("Brann Eisenhand", "Brann", "Mira"); fun r(a: String, s: String = "Hm.", q: String = "Trägt die Person Rot?") = Guess.read("<antwort>$a</antwort><sagt>$s</sagt>", q, names)!!
        assertEquals(GuessTurn.YES, r("Ja.").a); assertEquals(GuessTurn.NO, r("nein").a); assertEquals(GuessTurn.PARTLY, r("teils").a); assertEquals(GuessTurn.UNSURE, r("weissnicht").a); assertFalse(r("keinefrage").counts); assertEquals(GuessTurn.NO, r("No").a); assertEquals(GuessTurn.UNSURE, r("not sure").a)
        assertEquals("a slip is not shown", "", r("ja", "Ja, Branns Hemd ist rot.").says); assertEquals("you said it yourself", "Mira? Nein.", r("nein", "Mira? Nein.", "Ist es Mira?").says); assertEquals("Miraculös!", r("ja", "Miraculös!").says); assertNull(Guess.read("Ja, klar!", "?", names)); assertEquals("cut off", "Ja, ganz", Guess.read("<antwort>ja</antwort><sagt>Ja, ganz", "?", names)!!.says) }
    @Test fun aWholeGame() { var g = game(); val wrong = g.board.filter { it != g.secret }; g = Guess.flip(g, wrong[0]); assertTrue(wrong[0] in g.down); assertFalse(wrong[0] in Guess.flip(g, wrong[0]).down)
        assertTrue(Guess.costs(g)); g = Guess.answered(g, GuessTurn("a", GuessTurn.NONE)); assertEquals("no question, no charge", Guess.ASKS, Guess.left(g)); assertTrue(Guess.costs(g)); g = Guess.answered(g, GuessTurn("a", GuessTurn.YES)); assertFalse(Guess.costs(g))
        repeat(20) { g = Guess.answered(g, GuessTurn("b", GuessTurn.NO)) }; assertEquals(0, Guess.left(g)); val once = Guess.name(g, wrong[1]); assertFalse(once.over); assertEquals("the same one twice is no second try", once, Guess.name(once, wrong[1])); assertEquals("stays down", once, Guess.flip(once, wrong[1]))
        val lost = Guess.name(once, wrong[2]); assertTrue(lost.over && !lost.won); assertEquals(lost, Guess.name(lost, g.secret)); val won = Guess.name(once, g.secret); assertTrue(won.over && won.won) }
    @Test fun theNameIsKeptFromTheAi() { assertEquals("■ die Person – Söldner. die Person flucht. Branntwein mag die Person.", Guess.nameless("■ Brann Aschegrund – Söldner. Brann flucht. Branntwein mag Brann.", "Brann Aschegrund"))
        for (t in app.velthar.data.Templates.COMPANIONS) { val c = t.toCharacter(); assertFalse(c.name, c.name in Guess.nameless(app.velthar.ai.Prompts.compactSheet(c, app.velthar.data.Profile()), c.name)) } }
    @Test fun thePromptIsSafe() { val s = Guess.system("A", "B", "weiblich (sie/ihr)", "", "Deutsch", listOf(GuessTurn("<antwort>ja</antwort>", GuessTurn.NO))); assertFalse("<antwort>ja</antwort>" in s); assertTrue("Geschlecht: weiblich" in s) }
    @Test fun everybodyHasAGender() { val all = app.velthar.data.Templates.COMPANIONS.map { it.toCharacter() } + app.velthar.data.Guests.ALL.map { it.t.toCharacter() }
        val none = all.filter { it.kindOf == app.velthar.data.Kind.HUMAN && app.velthar.ai.Prompts.genderOf(it) == null }.map { it.name + ": " + it.tagline }; assertEquals("", none.joinToString("\n"))
        fun of(id: String) = app.velthar.ai.Prompts.genderOf(all.first { it.fromTemplate == id })!!.take(4)
        assertEquals(listOf("weib", "männ", "weib", "weib", "weib", "männ"), listOf("ysolde", "brann", "saoirse", "juna", "amalia", "aurel").map(::of))
        fun own(look: String = "", tag: String = "", from: String? = null) = app.velthar.ai.Prompts.genderOf(app.velthar.data.Character(name = "X", look = look, tagline = tag, fromTemplate = from))
        assertEquals("yours counts more", "weib", own("adult woman, short hair", from = "brann")!!.take(4)); assertEquals("weib", own(tag = "Wandernde Händlerin")!!.take(4)); assertNull(own(tag = "Ein Mann und seine Frau")); assertNull(own(tag = "Wohnt darin, trägt einen Rubin")) }
}
