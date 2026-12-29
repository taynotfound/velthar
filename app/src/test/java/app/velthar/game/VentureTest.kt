package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class VentureTest {
    private val c = Character(id = "y", name = "Erishti Rabenhain", affection = 20, traits = mapOf("abenteuer" to -9))
    private fun u(t: String) = ChatMessage("user", t); private fun a(t: String) = ChatMessage("assistant", t)
    private val talk = listOf(u("Was ist das für eine Karte?"), a("*faltet sie auf* Eine Schatzkarte. Vielleicht."), u("Dann lass uns zur Ruine!"), a("Zur Ruine? Bei dem Regen?"))
    private val hook = "Ihr folgt der Karte zur Ruine am Fluss, solange das Wasser noch niedrig steht. Jemand war vor euch da."
    private fun json(tags: String = "[\"Erkundung\",\"mystery\",\"Quatsch\"]", h: String = hook) = "Gern!\n```json\n{\"title\":\"„Die nasse Karte“\",\"hook\":\"$h\",\"genre\":\"Mystery\",\"place\":\"Ruine am Fluss\",\"tags\":$tags}\n```"
    @Test fun onlyRealTalkCalls() { assertTrue(Venture.calls(talk)); assertFalse(Venture.calls(talk.take(3))); assertFalse(Venture.calls(listOf(u("Hi"), a("Hallo."), u("Tee?"), a("Gern.")))); assertFalse(Venture.may(talk.take(2))) }
    @Test fun aPlanIsRead() { val p = Venture.read(json())!!; assertEquals("Die nasse Karte", p.title); assertEquals(listOf("Erkundung", "Mystery"), p.tags); assertNull(Venture.read("nein")); assertNull(Venture.read(json(h = "Kurz."))); assertNull(Venture.read("{\"title\":3")) ; assertEquals(emptyList<String>(), Venture.read(json("\"x\""))!!.tags) }
    @Test fun theStoryPicksUpTheTalk() { val s = Venture.story(Venture.read(json())!!, c, "velthar", listOf("Die nasse Karte"), talk); assertEquals("Die nasse Karte II", s.title); assertEquals(listOf("y"), s.companionIds); assertTrue("Regen" in s.hook)
        assertFalse("Erkundung" in s.tags); assertEquals("Ruine am Fluss", s.state.location)
        val p = Profile(stories = listOf(s)); assertEquals(s.id, Venture.running(p, "y")?.id); assertNull(Venture.running(p, "z")); assertNull(Venture.running(p.copy(stories = listOf(s.copy(ending = Ending("Schluss")))), "y")) }
    @Test fun theAskHoldsTheTalk() { val q = Venture.asked(c, PrivateChat("y", talk), Profile()); assertTrue("Schatzkarte" in q); assertTrue("Spieler: Dann lass uns" in q) }
}
