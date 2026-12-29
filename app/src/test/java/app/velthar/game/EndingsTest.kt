package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class EndingsTest {
    private val s = Story(title = "Die Brücke", messages = List(7) { listOf(ChatMessage("user", "Ich gehe.", roll = Roll("Mut", it * 3 + 1, 0, 12)), ChatMessage("assistant", "Gut.")) }.flatten(), state = GameState(gold = 33, act = 2, conflict = "Wer?"))
    @Test fun whenABookMayBeClosed() { assertTrue(Endings.may(s)); assertFalse(Endings.ripe(s)); assertTrue(Endings.ripe(s.copy(state = s.state.copy(act = 3)))); assertFalse(Endings.may(s.copy(learn = "es"))); assertFalse(Endings.may(s.copy(messages = s.messages.take(4)))); assertFalse(Endings.may(s.copy(ending = Ending()))); assertEquals(listOf("7", "7", "4", "1"), Endings.numbers(s).map { it.first }) }
    @Test fun theLastPageIsRead() { val long = "Du gehst. ".repeat(20); val t = Endings.read("```json\n{\"title\":\"Stille.\",\"epilogue\":\"$long\n\nUnd *dann* Ruhe.\",\"epithet\":\"„Gänsefreund“\",\"memories\":{\"Pim\":\"Pim hat den Käse nie vergessen.\"},\"next\":\"Eine Gans fehlt.\"}\n```")!!
        assertEquals("Stille", t.title); assertTrue(t.text.endsWith("Und dann Ruhe.")); assertTrue("\n\n" in t.text); assertEquals("Gänsefreund", t.epithet); assertEquals(1, t.memories.size); assertNull(Endings.read("{\"title\":\"X\",\"epilogue\":\"Kurz.\"}")); assertNull(Endings.read("Ende.")) }
    @Test fun peopleHaveHeardOfYou() { assertEquals("", Endings.renownNote(Profile(stories = listOf(s)))); val p = Profile(stories = listOf(s.copy(ending = Ending(epithet = "Gänsefreund", time = 1)), s.copy(id = "b", title = "Zwei", ending = Ending(epithet = "Nebelzunge", time = 2))))
        assertEquals(listOf("Nebelzunge", "Gänsefreund"), Endings.renown(p).map { it.first }); assertTrue("Nebelzunge" in app.velthar.ai.Prompts.companionSystem(Character(name = "Liadan"), p, null)) }
    @Test fun theSequelKeepsWhatWasThere() { val n = Endings.sequel(s.copy(ending = Ending("Stille", "Alles ruht.", "Gänsefreund", "Eine Gans fehlt."))); assertEquals("Die Brücke II", n.title); assertEquals("Die Brücke III", Endings.nextTitle(n.title)); assertEquals(33, n.state.gold); assertEquals(1, n.state.act); assertEquals("", n.state.conflict); assertEquals("Eine Gans fehlt.", n.hook); assertTrue("Gänsefreund" in n.summary); assertTrue(n.messages.isEmpty()) }
    @Test fun aBynameGuessesNothing() { for ((a, b) in listOf("Der Mann, der den Ring nahm" to "Wer den Ring nahm", "Der Mann mit dem Messingring" to "Die Gestalt mit dem Messingring", "The man who lied" to "Who lied", "Der mit der verliehenen Erinnerung" to "Die Gestalt mit der verliehenen Erinnerung", "Die, die Äpfel log" to "Wer Äpfel log", "Der Apfellügner" to "Der Apfellügner", "Schatten vom Turm" to "Schatten vom Turm")) org.junit.Assert.assertEquals(b, Endings.unguessed(a, "")); org.junit.Assert.assertEquals("Der Mann, der log", Endings.unguessed("Der Mann, der log", "m")) }
    @Test fun aBrokenPageIsStillRead() { val long = "Die Glocken schweigen. ".repeat(8); val t = Endings.read("{\"title\":\"Stille\",\"epilogue\":\"${long}Sie sagt \"nein\" und geht.\",\"epithet\":\"Glockenschreck\",\"memories\":{\"A\":\"x")!!; org.junit.Assert.assertEquals("Stille", t.title); org.junit.Assert.assertTrue(t.text.endsWith("und geht.")); org.junit.Assert.assertEquals("Glockenschreck", t.epithet) }

    /** The last page once put a carving back into the pack that had been thrown away pages before. */
    @Test fun theLastPageKnowsWhatIsStillInThePack() {
        val s = app.velthar.data.Story(id = "x", title = "Spur", state = app.velthar.data.GameState(inventory = listOf("Langbogen", "Glocke")))
        assertTrue("DER SPIELER TRÄGT BEI SICH: Langbogen, Glocke\n" in Endings.asked(s))
        assertTrue("TRÄGT BEI SICH: Seil\n" in Endings.asked(s, listOf("Seil")))
        assertTrue("TRÄGT BEI SICH: nichts\n" in Endings.asked(s.copy(state = app.velthar.data.GameState())))
    }
}
