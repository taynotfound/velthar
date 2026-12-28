package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class BothTest {
    private val pim = Character(id = "p", name = "Pim"); private val card = Both.CARDS[2]
    private fun drawn(c: Both.Card = card) = ChatMessage("user", "Auf mein Brot.", quote = c.ask)

    @Test fun theCardIsAnsweredByBoth() { val n = Both.note(pim, drawn()); assertTrue(card.ask in n && "DIESELBE" in n); assertEquals("", Both.note(pim, ChatMessage("user", "Hallo", quote = "Einer fehlt.")))
        val s = Both.kept(emptyList(), drawn(), "*grinst* Auf meine Kiesel. Alle siebzehn.", 7); assertEquals(listOf(Shared(card.id, "Auf mein Brot.", "Auf meine Kiesel. Alle siebzehn.", 7)), s)
        assertTrue("Kiesel" in Both.note(pim.copy(shared = s), ChatMessage("user", "Hallo"))); assertEquals(s, Both.kept(s, ChatMessage("user", "Hallo"), "Hm.")); assertEquals(1, Both.kept(s, drawn(), "Doch auf den Knopf.").size)
        assertEquals(emptyList<Shared>(), Both.without(s, listOf(drawn()))); assertEquals(s, Both.without(s, listOf(ChatMessage("user", "Hallo")))) }

    @Test fun newCardsComeFirst() { val done = Both.CARDS.take(5).map { Shared(it.id, "a", "b", 1) }
        for (d in 0L..40L) { val deck = Both.deck(pim.copy(shared = done), d); assertEquals(Both.CARDS.size, deck.toSet().size); assertTrue(deck.takeLast(5).map { it.id } == done.map { it.card }) }
        assertEquals(Both.CARDS.size, Both.deck(pim.copy(shared = Both.CARDS.map { Shared(it.id, "a", "b", 1) }), 3).size); assertEquals(Both.CARDS.size, Both.CARDS.map { it.id }.toSet().size) }

    @Test fun aCardIsKnownInBothLanguages() { val was = Lang.en; try { Lang.en = true; val m = drawn(); Lang.en = false; assertEquals(card.id, Both.of(m)?.id); assertNull(Both.of(m.copy(role = "assistant"))) } finally { Lang.en = was } }
}
