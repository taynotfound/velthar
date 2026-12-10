package app.velthar.ai

import app.velthar.data.Character
import app.velthar.data.Templates
import app.velthar.data.VICES_KEY
import org.junit.Assert.*
import org.junit.Test

/** Feedback round: everyday sins, dominance split into everyday life and intimacy, initiative regardless of gender. */
class TemperamentTest {
    @Test fun pimIsANicotineAddict() {
        val pim = Templates.companion("pim")!!
        assertTrue(pim.categories[VICES_KEY].orEmpty().contains("nikotinabhängig"))
        val sheet = Prompts.characterSheet(pim.toCharacter())
        assertTrue(sheet.contains("nikotinabhängig"))
        assertTrue(sheet.contains("nie moralisieren"))
    }

    @Test fun everyTemplateHasALittleSin() {
        Templates.COMPANIONS.filter { !it.locked }.forEach { assertTrue(it.id, it.categories[VICES_KEY].orEmpty().isNotBlank()) }
    }

    @Test fun everydayDominanceIsNotIntimateDominance() {
        val boss = Prompts.temperament(mapOf("dominant" to 10, "intim" to -6))
        assertTrue(boss.any { it.startsWith("IM ALLTAG: dominant") })
        assertTrue(boss.any { it.startsWith("BEI NÄHE/IM BETT") && it.contains("hingebungsvoll") })
        val both = Prompts.temperament(mapOf("dominant" to 10, "intim" to 10))
        assertTrue(both.any { it.startsWith("BEI NÄHE/IM BETT") && it.contains("dominant (stark)") })
    }

    @Test fun middleValuesArePlayfulNotExtreme() {
        val t = Prompts.temperament(mapOf("intim" to 5))
        assertTrue(t.first().contains("verspielt"))
        assertFalse(t.first().contains("(stark)"))
        assertTrue(t.last().contains("keine Schalter"))
    }

    @Test fun initiativeMeansMakingTheFirstMoveAlsoWhenFlirting() {
        val t = Prompts.temperament(mapOf("initiative" to 16))
        assertTrue(t.first().contains("ersten Schritt"))
        assertTrue(t.first().contains("Flirten"))
        assertTrue(Prompts.characterSheet(Character(name = "Mara", traits = mapOf("initiative" to 16))).contains("unabhängig vom Geschlecht"))
    }

    @Test fun nothingSetSaysNothing() {
        assertTrue(Prompts.temperament(emptyMap()).isEmpty())
        assertTrue(Prompts.temperament(mapOf("initiative" to 2, "dominant" to 1)).isEmpty())
    }
}
