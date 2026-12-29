package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class BeyondTest {
    private val gone = Character(id = "g", name = "Ivar Holm", tagline = "Fährtensucher mit Höhenangst", dead = true, affection = 95, memories = listOf("Hat mit dir am Fluss Steine gezählt."), scene = "am Fluss")
    private val guide = Character(id = "p", name = "Mirlande")
    @Test fun theWayAcross() { for (en in listOf(false, true)) { Lang.en = en; try { for (i in 0..12) { val s = Beyond.story(gone.copy(id = "g$i"), guide, "velthar", emptyList())
            assertFalse(s.hook, s.hook.contains("%s")); assertTrue(s.hook.contains("Ivar") && s.hook.contains("Steine gezählt")); assertEquals("g$i", Beyond.soughtIn(s)); assertEquals(listOf("p"), s.companionIds) } } finally { Lang.en = false } }
        val s = Beyond.story(gone, null, "velthar", emptyList()); assertNotEquals(s.title, Beyond.story(gone, null, "velthar", listOf(s.title)).title); val p = Profile(stories = listOf(s))
        assertEquals(s.id, Beyond.running(p, "g")?.id); assertNull(Beyond.running(p, "x")); assertNull(Beyond.running(p.copy(stories = listOf(s.copy(ending = Ending("Ende")))), "g")); assertNull(Beyond.soughtIn(Story())) }
    @Test fun theLastPageBringsThemBack() { val s = Beyond.story(gone, guide, "velthar", emptyList()); val sys = Endings.prompt(s, World(name = "Velthar"), listOf(guide), gone)
        assertTrue(sys.contains("\"Mirlande\":\"…\",\"Ivar Holm\":\"…\"") && sys.contains("RÜCKKEHR: Ivar Holm")); assertFalse(Endings.prompt(s, World(), listOf(guide)).contains("RÜCKKEHR"))
        val b = Beyond.back(gone, s, Ending("Zwei Ruder"), "Weiß noch, wie das Wasser schmeckte."); assertFalse(b.dead); assertEquals(100, b.affection); assertTrue(b.memories.last().contains("Wasser schmeckte") && b.nextNudge.isNotBlank() && b.scene.isBlank()) }
}
