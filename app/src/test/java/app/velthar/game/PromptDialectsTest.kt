package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

class PromptDialectsTest {
    private val c = Character(name = "Runa", speech = "berlin", speechHow = 2)
    @Test fun everyLanguageHasItsOwn() { try { Lang.en = false; val de = Dialects.offered(); assertTrue(de.any { it.key == "nord" } && de.none { it.key == "scots" }); assertTrue("Berlinerisch" in Dialects.sheet(c)); Lang.en = true; val en = Dialects.offered(); assertTrue(en.any { it.key == "scots" } && en.none { it.key == "nord" }); assertTrue(en.any { it.key == "french" } && de.any { it.key == "french" }); assertEquals("", Dialects.sheet(c)); assertEquals("", Dialects.reminder(c)) } finally { Lang.en = false }
        assertEquals(Dialects.ALL.size, Dialects.ALL.map { it.key }.toSet().size) }
    @Test fun itIsInEveryPrompt() { val p = Profile(characters = listOf(c)); assertTrue("Berlinerisch" in Prompts.characterSheet(c)); assertTrue("Berlinerisch" in Prompts.compactSheet(c, p)); assertTrue("Berlinerisch" in Prompts.selfReminder(c)); assertTrue("Kräftig" in Dialects.sheet(c)); assertFalse("Sprachfärbung" in Prompts.characterSheet(c.copy(speech = ""))) }
    @Test fun inYourOwnWords() { val s = Dialects.ownOf("wie ein Kutscher\naus dem Moor"); assertEquals("wie ein Kutscher aus dem Moor", Dialects.own(s)); assertTrue("Kutscher" in Dialects.sheet(c.copy(speech = s))); assertEquals("", Dialects.sheet(c.copy(speech = "own: "))); assertEquals("", Dialects.sheet(c.copy(kind = Kind.PET))) }
    @Test fun oldAndOddSaves() { assertEquals("", Dialects.sheet(c.copy(speech = "gibtsnicht"))); assertTrue(Dialects.sheet(c.copy(speechHow = 9)).isNotEmpty()) }
}
