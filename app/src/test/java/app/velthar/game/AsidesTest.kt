package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class AsidesTest {
    private val ys = Templates.companion("ysolde")!!.toCharacter(); private val br = Templates.companion("brann")!!.toCharacter()
    private fun u(t: String) = ChatMessage("user", t); private fun a(t: String) = ChatMessage("assistant", t)
    private val s = Story(id = "s", title = "Die Brücke", companionIds = listOf(ys.id, br.id), messages = listOf(u("(Starte die erste Szene.)"), a("Hedda stellt den Korb ab.")), state = GameState(location = "Brücke", npcs = mapOf("Hedda" to "Eierhändlerin"), threads = listOf("Wer trägt die Maske?")))
    private val p = Profile(characters = listOf(ys, br), stories = listOf(s))

    @Test fun onlyBetweenTurnsAndWithTheLiving() { assertTrue(Asides.may(s, p)); assertFalse(Asides.may(s.copy(messages = s.messages + u("Ich gehe.")), p)); assertFalse(Asides.may(s.copy(ending = Ending("Ende")), p)); assertFalse(Asides.may(s, p.copy(characters = listOf(ys.copy(dead = true), br.copy(dead = true)))))
        assertEquals(listOf(br.id), Asides.mates(s, p.copy(characters = listOf(ys.copy(dead = true), br))).map { it.id }) }
    @Test fun onlyTheWordsStay() { assertEquals("*nickt* Ja.", Asides.clean("<say who=\"Erishti Rabenhain\">*nickt* Ja.</say><bond>{\"a\":1}</bond>", ys)); assertEquals("Vielleicht.", Asides.clean("**Erishti:** Vielleicht.", ys)); assertEquals("", Asides.clean("<state>{}</state>", ys)) }
    @Test fun theNarratorHearsOfItForAWhile() { val t = Asides.added(s, Aside(ys.id, ys.name.substringBefore(' '), "Traust du ihr?", "Nein. *flüstert* Der Korb klirrt.", 99)); assertEquals("never past the last page", 2, t.asides.single().at); val n = Asides.note(t, listOf(ys, br)); assertTrue(n, "gerade eben mit Erishti" in n && "Der Korb klirrt" in n)
        assertEquals("", Asides.note(s, listOf(ys))); val later = t.copy(messages = t.messages + (1..4).flatMap { listOf(u("x$it"), a("y$it")) }); assertEquals("", Asides.note(later, listOf(ys))); assertEquals("", Asides.note(t, emptyList())) }
    @Test fun takingBackATurnTakesItsWhispersBack() { val before = Asides.added(s, Aside(ys.id, ys.name.substringBefore(' '), "A", "B", 2)); val turned = before.copy(messages = before.messages + u("Ich gehe.") + a("Du gehst.")).let { x -> Asides.added(x.copy(turn = Turn(at = 2, action = "Ich gehe.")), Aside(ys.id, ys.name.substringBefore(' '), "C", "D", 4)) }
        val back = Retell.undone(p.copy(stories = listOf(turned)), "s")!!.stories.single(); assertEquals(listOf("A"), back.asides.map { it.asked }) }
    @Test fun eachWhispersForThemselves() { val t = Asides.added(Asides.added(s, Aside(ys.id, ys.name.substringBefore(' '), "A", "B", 2)), Aside(br.id, br.name.substringBefore(' '), "C", "D", 2)); assertEquals(listOf("C", "D", "E"), Asides.talk(t, br, "E").map { it.text }); assertTrue("Wer trägt die Maske?" in Asides.openers(s)); assertTrue("Hedda: trauen oder nicht?" in Asides.openers(s))
        val sys = Prompts.asideSystem(br, s, Prompts.BUILTIN_WORLDS.first(), p, null); assertTrue("Brandt" in sys && "Die Szene bleibt stehen" in sys); assertTrue("Hedda stellt den Korb ab" in Asides.scene(s) && "Starte die erste" !in Asides.scene(s)) }
}
