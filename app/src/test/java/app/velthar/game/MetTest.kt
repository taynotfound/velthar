package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class MetTest {
    private val s = Story(id = "s", title = "Die Brücke", companionIds = listOf("p"), state = GameState(npcs = mapOf("Pim" to "klein", "Der alte Fährmann" to "raucht Pfeife · will heim", "Hedda" to "Eier")),
        messages = listOf(ChatMessage("user", "Ich winke."), ChatMessage("assistant", "Der Fährmann nickt.", bond = mapOf("Der alte Fährmann" to 4)), ChatMessage("user", "Weiter."), ChatMessage("assistant", "Es regnet.")))
    private val p = Profile(stories = listOf(s), characters = listOf(Character(id = "p", name = "Pim Moos")))
    private fun sheet(age: String = "61", more: String = "") = "```json\n{\"name\":\"Orm Tidel\",\"age\":$age,\"kind\":\"mensch\"$more,\"emoji\":\"🚣\",\"tagline\":\"Fährmann mit Geduld\",\"traits\":{\"liebevoll\":99},\"categories\":{\"Kernkonzept\":\"Bringt alle hinüber.\",\"Aussehen\":\"Grauer Bart, blaue Jacke.\",\"Hasst\":\"Eile und Brücken.\",\"Fremd\":\"weg damit\"},\"items\":[\"Pfeife\",\"…\"],\"memory\":\"Der Spieler hat gewinkt.\",\"hello\":\"Das Boot ist wieder dicht. Kommst du noch einmal vorbei?\"}\n```"
    private fun ok(raw: String) = (Met.read(raw, s, "Der alte Fährmann") as Met.Read.Ok).person
    @Test fun companionsAreNotStrangers() { assertEquals(listOf("Hedda", "Der alte Fährmann"), Met.people(s, p).map { it.first }) }
    @Test fun aNameIsFoundHoweverItIsSaid() { assertEquals(listOf("Fährmann"), Met.calls("Der alte Fährmann")); assertTrue(Met.named("des Fährmanns Boot", "Der alte Fährmann")); assertFalse(Met.named("Ein alter Kahn", "Der alte Fährmann")); assertTrue(Met.scenes(s, "Der alte Fährmann").let { "winke" in it && "nickt" in it && "regnet" !in it }) }
    @Test fun aStrangerBecomesSomeone() { val g = ok(sheet()); val c = g.who; assertEquals("Orm Tidel", c.name); assertEquals("Die Brücke", c.metIn); assertEquals(13, c.affection); assertEquals(listOf("Pfeife"), c.inventory); assertFalse(c.dmLocked); assertFalse("Fremd" in c.categories); assertTrue(c.traits.getValue("liebevoll") <= TRAITS.first { it.key == "liebevoll" }.max); assertTrue(g.hello.endsWith("?"))
        val q = p.copy(characters = p.characters + c); assertEquals(c.id, Met.kept(s, q)["Der alte Fährmann"]?.id); assertEquals(p.createdCount, q.createdCount) }
    @Test fun childrenAndTheDeadStayInTheStory() { assertEquals(Met.Read.TooYoung, Met.read(sheet("12"), s, "x")); assertEquals(Met.Read.Gone, Met.read(sheet(more = ",\"alive\":false"), s, "x")); assertEquals(Met.Read.Unreadable, Met.read(sheet("0"), s, "x")); assertEquals(Met.Read.Unreadable, Met.read(sheet("\"unbekannt\""), s, "x")); assertEquals(Met.Read.Unreadable, Met.read("Tut mir leid", s, "x")) }
    @Test fun bothSidesRemember() { val c = ok(sheet()).who; val q = p.copy(characters = p.characters + c, chats = listOf(PrivateChat(c.id, listOf(ChatMessage("user", "Ich bringe Tabak mit.")))))
        assertTrue("Tabak" in app.velthar.ai.Prompts.narratorSystem(s, app.velthar.ai.Prompts.BUILTIN_WORLDS.first(), q, emptyList(), null, null)); assertTrue("nickt" in app.velthar.ai.Prompts.companionSystem(c, q, null)); assertEquals("", Met.storyNote(s, p)); assertEquals("", Met.chatNote(p.characters[0], p)) }
}
