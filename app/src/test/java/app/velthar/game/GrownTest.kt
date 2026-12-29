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
    @Test fun explicitOnlyWhereItIsAllowed() { val c = Templates.companion("ysolde")!!.toCharacter(); val p = Profile(grownUp = 1, filters = all.copy(romance = Filters.EXPLICIT)); val s = Prompts.companionSystem(c, p, null)
        assertTrue("explizite Szenen gewählt" in s && "nie mit oder über Minderjährige" in s && "Grenze: nicht explizit" !in s); assertTrue("explizite Szenen gewählt" !in Prompts.companionSystem(c, p.copy(filters = all), null))
        for (x in listOf("velthar", "anthropic", "gemini", "free", "groq")) assertFalse(x, Grown.allows(x, "mistralai/mistral-nemo")); for (m in listOf("anthropic/claude-haiku-5.5", "google/gemini-3-flash", "deepseek/deepseek-v4", "openai/gpt-5", "openrouter/free", "google/gemma-4-31b-it", "")) assertFalse(m, Grown.allows("openrouter", m)); assertTrue(Grown.allows("openrouter", "mistralai/mistral-nemo")); assertTrue(Grown.allows("local", "gemma-4-E2B-it.litertlm")); assertFalse(Grown.allows("local", "gemma3-1b-it.litertlm"))
        assertEquals(1, Grown.kept(p.copy(grownUp = 0)).filters.romance); val pet = Character(name = "Rex", kind = Kind.PET); assertEquals(0, Grown.cast(p, listOf(pet)).filters.romance); assertEquals(1, Grown.cast(p, listOf(Templates.companion("pim")!!.toCharacter())).filters.romance) }
    @Test fun whatWasWrittenStaysThere() = kotlinx.coroutines.runBlocking<Unit> { val on = Profile(grownUp = 1, filters = all.copy(romance = Filters.EXPLICIT)); try { Grown.follow(listOf(on), on); assertTrue(Grown.on); val m = ChatMessage("assistant", "Das hier bleibt ganz unter uns beiden. Und das hier ebenso, versprochen."); assertTrue(m.adult)
        val off = on.copy(filters = all, chats = listOf(PrivateChat("c", messages = listOf(m)))); Grown.follow(listOf(off), off); assertFalse(Grown.on); assertFalse(ChatMessage("user", "x").adult)
        var got = ""; val spy = object : app.velthar.ai.LlmProvider { override val id = "x"; override val label = "x"; override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String { got = system + history.joinToString { it.text } + dynamicContext; return "gut" } }
        val sys = "Fasse zusammen: Und das hier ebenso, versprochen. Draußen regnet es."
        app.velthar.ai.ProviderRouter(listOf(spy), true).complete(sys, listOf(m, ChatMessage("user", "Hallo")), dynamicContext = "Früher: Das hier bleibt ganz unter uns beiden."); assertTrue("Draußen regnet es." in got && "Hallo" in got); assertTrue(got, "unter uns" !in got && "versprochen" !in got)
        app.velthar.ai.ProviderRouter(listOf(spy), true, trusted = true).complete(sys, listOf(m)); assertTrue("unter uns" in got) } finally { Grown.follow(listOf(Profile()), Profile()) } }
    @Test fun theMorningAfter() { val c = Templates.companion("ysolde")!!.toCharacter().copy(affection = 80); val p = Profile(grownUp = 1, filters = all); val night = listOf(ChatMessage("user", "*Ich küsse dich.*"), ChatMessage("assistant", "*Sie zieht dich an sich.* Bleib."))
        assertTrue("sehr nah" in Grown.afterglow(p, c, night)); assertEquals("", Grown.afterglow(p, c.copy(affection = 10), night)); assertEquals("", Grown.afterglow(p, c, night + ChatMessage("user", "rot"))); assertEquals("", Grown.afterglow(Profile(), c, night)); assertEquals("", Grown.afterglow(p, c, night.take(1))) }
    @Test fun theShelfAndTheSheet() { val p = Profile(grownUp = 1, filters = all); assertTrue(Grown.shelf(p).any { it.adult }); assertTrue(Grown.shelf(p.copy(grownUp = 0)).none { it.adult }); assertTrue(Grown.shelf(p.copy(filters = Filters())).none { it.adult })
        val c = Character(name = "Runa", categories = mapOf(CLOSE_KEY to "mag es langsam")); try { Grown.follow(listOf(p), p); assertTrue("mag es langsam" in Prompts.characterSheet(c)) } finally { Grown.follow(listOf(Profile()), Profile()) }; assertTrue("mag es langsam" !in Prompts.characterSheet(c)) }
}
