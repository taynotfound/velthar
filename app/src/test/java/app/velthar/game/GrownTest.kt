package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class GrownTest {
    private val all = Filters(fsk = 18, romance = Filters.SENSUAL)
    @Test fun withoutAnAnswerNothingOpens() { val p = Profile(filters = all); assertEquals(16 to 1, Grown.kept(p).filters.let { it.fsk to it.romance }); assertEquals(p.copy(grownUp = 1), Grown.kept(p.copy(grownUp = 1))); assertEquals(12, Grown.kept(p.copy(filters = Filters(fsk = 12, romance = 2))).filters.fsk); assertEquals(Profile(id = "x"), Grown.kept(Profile(id = "x"))) }
    @Test fun aNoStaysANoForAYear() { val day = 20_000L; assertTrue(Grown.ask(Profile(), day)); val no = Grown.told(Profile(), false, day); assertFalse(Grown.up(no)); assertFalse(Grown.ask(no, day + 1)); assertEquals("no second try", no, Grown.told(no, true, day + 1)); assertTrue(Grown.ask(no, day + 365))
        val yes = Grown.told(no, true, day + 400); assertTrue(Grown.up(yes)); assertFalse(Grown.ask(yes, day + 9000)); assertEquals(1, Grown.kept(no.copy(filters = all)).filters.romance) }
    @Test fun nobodyFlirtsWithTheYoung() { fun c(s: String) = Character(name = "X", categories = mapOf("Kernkonzept" to s))
        for (s in listOf("17 Jahre alt, frech", "eine 16-jährige Diebin", "Schülerin an der Akademie", "a 15 year old thief", "ein kleines Mädchen", "minderjährig")) assertTrue(s, Grown.young(c(s))); for (s in listOf("117 Jahre alt", "34 Jahre alt, hat zwei Kinder", "seit 12 Jahren Schmied", "a 25 year old knight", "1.400 Jahre alt")) assertFalse(s, Grown.young(c(s)))
        for (c in Templates.COMPANIONS.map { it.toCharacter() }) if (c.kindOf != Kind.PET) assertFalse(c.name, Grown.young(c)); val p = Profile(grownUp = 1, filters = all); assertEquals(0, Grown.cast(p, listOf(c("Ritterin"), c("14 Jahre alt"))).filters.romance)
        assertTrue("Keine Romantik" in Prompts.companionSystem(c("16 Jahre alt"), p, null)); assertTrue("Keine Romantik" in Prompts.companionSystem(c("Ritterin"), p, c("16 Jahre alt")))
        assertTrue("NICHT ERWACHSEN" in Prompts.compactSheet(c("16 Jahre alt"), p) && "NICHT ERWACHSEN" !in Prompts.compactSheet(c("Ritterin"), p)) }
    @Test fun sensualIsPlayedButOnlyWhereItBelongs() { val c = Templates.companion("ysolde")!!.toCharacter(); val p = Profile(grownUp = 1, filters = all, characters = listOf(c)); val s = Prompts.companionSystem(c, p, null); assertTrue("AUSGESPIELT" in s && "nicht explizit" in s && "Beim Ausblenden" !in s); assertTrue("AUSGESPIELT" !in Prompts.groupSystem(listOf(c), p, null) && "Fade-to-black" in Prompts.contentRules(all))
        assertTrue("AUSGESPIELT" !in Prompts.companionSystem(c, p.copy(filters = all.copy(romance = 2)), null)); assertTrue(Grown.sensual(p)); assertFalse(Grown.sensual(p.copy(grownUp = 0))) }
}
