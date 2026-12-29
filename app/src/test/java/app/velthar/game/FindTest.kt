package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class FindTest {
    private fun m(role: String, t: String, at: Long) = ChatMessage(role, t, time = at)
    private val p = Profile(characters = listOf(Character(id = "y", name = "Erishti")), chats = listOf(PrivateChat("y", listOf(m("user", "Magst du Tee?", 1), m("assistant", "*nickt* Schwarztee. Mit Honig aus Sélune.", 2))), PrivateChat("weg", listOf(m("user", "Tee", 9)))),
        groups = listOf(GroupChat(id = "g", title = "Lagerfeuer", messages = listOf(m("assistant", "Tee gibt es keinen.", 4).copy(speaker = "Pim")))),
        stories = listOf(Story(id = "s", title = "Die Furt", messages = listOf(m("user", "(Starte: Tee)", 3), m("assistant", "Der Fährmann kocht Tee über dem Feuer.", 5), m("image", "Tee", 6)), ending = Ending("Schluss", "Der Tee war kalt.", time = 7))))
    @Test fun everythingSaidIsFoundNewestFirst() { val h = Find.search(p, "tee", "Du"); assertEquals(listOf(-1, 1, 0, 1, 0), h.map { it.at }); assertEquals(listOf("Die letzte Seite", "Erzähler", "Pim", "Erishti", "Du"), h.map { it.who }) }
    @Test fun accentsAndOrderDontMatter() { val h = Find.search(p, "SELUNE honig", "Du").single(); assertEquals("y", h.id); assertEquals(listOf("Honig", "Sélune"), h.marks.map { h.text.substring(it) }); assertEquals(1, Find.search(p, "fahrmann", "Du").size); assertTrue(Find.search(p, "t", "Du").isEmpty()); assertTrue(Find.search(p, "tee whisky", "Du").isEmpty()) }
    @Test fun longMessagesAreCutAroundTheWord() { val t = "Wort ".repeat(100) + "Schatzkarte " + "Ende ".repeat(100); val (s, r) = Find.cut(t, listOf("schatzkarte"))!!; assertTrue(s.length < 150); assertTrue(s.startsWith("… ") && s.endsWith(" …")); assertEquals("Schatzkarte", s.substring(r.single())); assertEquals(listOf(0..5), Find.cut("Teetee", listOf("tee", "teet"))!!.second) }
}
