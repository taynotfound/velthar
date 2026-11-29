package app.velthar.data

import app.velthar.ai.Prompts
import app.velthar.ui.ItemSprite
import org.junit.Assert.*
import org.junit.Test

/** Tester notes: FSK vs romance, triggers, origins, more scenarios, item pictures, easter eggs. */
class NotesTest {
    @Test fun fskSetsDetailIndependentOfRomanceAndTriggersAreTaboo() {
        val r18 = Prompts.contentRules(Filters(fsk = 18, romance = 0, triggers = listOf("Spinnen", "Ertrinken")))
        assertTrue(r18.contains("volle Detailtiefe"))
        assertTrue(r18.contains("Keine Romantik"))
        assertTrue(r18.contains("TABU") && r18.contains("Spinnen, Ertrinken"))
        val r12 = Prompts.contentRules(Filters(fsk = 12, romance = 2))
        assertTrue(r12.contains("Spannung statt Schock") && r12.contains("Fade-to-black"))
        assertFalse(r12.contains("TABU"))
    }

    @Test fun originsSetStartingBondAndGoIntoTheSheet() {
        val t = Templates.companion("brann")!!
        val c = Origins.apply(t.toCharacter(), "Freund*in", "Kindheitsfreunde aus demselben Dorf")
        assertEquals(40, c.affection)
        assertEquals("Kindheitsfreunde aus demselben Dorf", c.categories[Origins.ORIGIN])
        assertTrue(Prompts.characterSheet(c).contains("Gemeinsame Vergangenheit"))
        assertEquals(-25, Origins.startAffection("Rivale/Rivalin", "Einer schuldet dem anderen Geld"))
        assertTrue(Origins.apply(t.toCharacter(), "Partner*in", "").isPartner)
        assertEquals(0, Origins.apply(t.toCharacter(), "", "").affection)
    }

    @Test fun everyMoodHasSeveralScenarios() {
        listOf("Horror", "Romantik", "Humor", "Mystery", "Abenteuer", "Gemütlich").forEach { m ->
            val n = Templates.STORIES.count { t -> (t.tags + t.genre).any { it.contains(m, true) } }
            assertTrue("$m: $n", n >= 2)
        }
        assertEquals(Templates.STORIES.size, Templates.STORIES.map { it.id }.distinct().size)
        Templates.STORIES.flatMap { it.companions }.forEach { assertNotNull(it, Templates.companion(it)) }
    }

    @Test fun itemSpritesAreStableAndDiffer() {
        val a = ItemSprite.cells("Namensliste der Ertrunkenen")
        assertArrayEquals(a, ItemSprite.cells("Namensliste der Ertrunkenen"))
        assertFalse(a.contentEquals(ItemSprite.cells("Fläschchen gegen eingebildete Leiden")))
        // Mirrored left/right, never empty.
        val n = ItemSprite.N
        for (y in 0 until n) for (x in 0 until n) assertEquals(a[y * n + x], a[y * n + (n - 1 - x)])
        assertTrue(a.any { it })
        assertEquals(ItemSprite.palette("Goldener Becher"), ItemSprite.palette("Goldene Krone"))
        // The enchantment doesn't change the picture.
        assertArrayEquals(ItemSprite.cells("Dolch"), ItemSprite.cells("Dolch (✦ Frostbiss: Wunden gefrieren)"))
    }

    @Test fun easterEggsFireOnceAndOnlyForTheRightCompanion() {
        val none = setOf(EasterEggs.key("midnight"))   // time-dependent; tests must not care what time it is
        val pim = Templates.companion("pim")!!.toCharacter()
        val brann = Templates.companion("brann")!!.toCharacter()
        assertEquals("spoon", EasterEggs.forChat(pim, "Hast du meinen Löffel?", none)?.id)
        assertNull(EasterEggs.forChat(brann, "Hast du meinen Löffel?", none))
        assertNull(EasterEggs.forChat(pim, "Hast du meinen Löffel?", none + EasterEggs.key("spoon")))
        assertEquals("fortytwo", EasterEggs.forChat(brann, "Die Antwort ist 42.", none)?.id)
        assertNull(EasterEggs.forChat(brann, "Ich habe 420 Münzen", none))
        assertEquals("abracadabra", EasterEggs.forStory("Ich rufe Hokuspokus!", none)?.id)
        assertEquals(EasterEggs.ALL.size, EasterEggs.ALL.map { it.id }.distinct().size)
    }
}
