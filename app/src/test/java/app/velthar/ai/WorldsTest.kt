package app.velthar.ai

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class WorldsTest {
    @Test fun newWorldsExistWithScenariosAndRetrievableLore() {
        val ids = Prompts.BUILTIN_WORLDS.map { it.id }
        listOf("halvern", "aschezeit", "wahrstadt", "schleife", "winzig", "liedmark", "neonia", "sternfahrt", "bruchkante", "schlund", "himmelsgrund").forEach { id ->
            assertTrue(id, id in ids)
            assertTrue("no scenario for $id", Templates.STORIES.any { it.worldId == id })
            val w = Prompts.BUILTIN_WORLDS.first { it.id == id }
            assertTrue(Lore.split(w.lore).size >= 4)
            assertTrue(w.lore.length <= Prompts.LORE_BUDGET)
        }
        assertEquals("velthar", ids.first())
        assertEquals("frei", ids.last())
        assertEquals(ids.size, ids.distinct().size)
        Templates.STORIES.forEach { assertTrue(it.worldId in ids) }
    }

    @Test fun companionsBecomeTheirAlterEgoInForeignWorlds() {
        val brann = Templates.companion("brann")!!.toCharacter()
        val p = Profile()
        val halvern = Prompts.BUILTIN_WORLDS.first { it.id == "halvern" }
        assertTrue(Prompts.narratorSystem(Story(worldId = "halvern"), halvern, p, listOf(brann), null, null).contains("BEGLEITER IN DIESER WELT"))
        val velthar = Prompts.BUILTIN_WORLDS.first()
        assertFalse(Prompts.narratorSystem(Story(), velthar, p, listOf(brann), null, null).contains("BEGLEITER IN DIESER WELT"))
        // With crossover on they stay who they are.
        assertFalse(Prompts.narratorSystem(Story(worldId = "halvern"), halvern, p.copy(filters = Filters(crossover = true)), listOf(brann), null, null).contains("BEGLEITER IN DIESER WELT"))
    }
}
