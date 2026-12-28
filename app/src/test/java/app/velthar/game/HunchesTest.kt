package app.velthar.game

import app.velthar.ai.ContextWindow
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class HunchesTest {
    private val s = Story(id = "s", title = "Die Furt", messages = listOf(ChatMessage("assistant", "Nebel.")))

    @Test fun threeAtMostAndNoneTwice() { val n = listOf("Der Müller  war es.", "der müller war es.", "x", "Der Hund lügt.", "Es gibt keinen Brief.", "Noch einer.").fold(s) { a, t -> Hunches.add(a, t) }
        assertEquals(listOf("Der Müller war es.", "Der Hund lügt.", "Es gibt keinen Brief."), n.hunches.map { it.text }); assertEquals(2, Hunches.drop(n, n.hunches[0]).hunches.size)
        assertEquals(0, Hunches.add(s.copy(ending = Ending("E")), "Zu spät.").hunches.size); assertEquals(0, Hunches.add(s.copy(learn = "en"), "Nicht hier.").hunches.size) }

    @Test fun onlyTheLastPageHearsOfIt() { val n = Hunches.add(s, "Der Müller war es."); assertTrue("Der Müller war es." in Endings.prompt(n, World(name = "Velthar"), emptyList())); assertFalse("VERDACHT" in Endings.prompt(s, World(name = "Velthar"), emptyList())); assertFalse("Müller" in Endings.asked(n)) }

    @Test fun theVerdictsAreRead() { val n = listOf("Der Müller war es.", "Der Hund lügt.", "Es gibt keinen Brief.").fold(s) { a, t -> Hunches.add(a, t) }; val long = "Du gehst. ".repeat(20)
        val raw = "{\"title\":\"Stille\",\"epilogue\":\"$long\",\"epithet\":\"\",\"memories\":{},\"next\":\"\",\"hunches\":[{\"hit\":\"ja\",\"why\":\"Sein *Mehl* lag am Ufer.\"},{\"hit\":\"halb\",\"why\":\"\"},{\"hit\":\"weiß nicht\"}]}"
        assertEquals(listOf(Verdict("Der Müller war es.", 2, "Sein Mehl lag am Ufer."), Verdict("Der Hund lügt.", 1, "")), Hunches.read(raw, n)); assertNotNull(Endings.read(raw)); assertEquals(0, Hunches.read(raw, s).size); assertEquals(0, Hunches.read("kaputt", n).size) }

    @Test fun whatIsGoneIsNotRemembered() { val then = (1..6).map { ChatMessage("user", "$it", time = it.toLong()) }
        assertTrue(ContextWindow.unchanged(then, then + ChatMessage("user", "neu", time = 9), 4)); assertFalse("cleared", ContextWindow.unchanged(then, emptyList(), 4)); assertFalse("taken back", ContextWindow.unchanged(then, then.take(3), 4))
        assertFalse("others in their place", ContextWindow.unchanged(then, (11..16).map { ChatMessage("user", "$it", time = it.toLong()) }, 4)) }
}
