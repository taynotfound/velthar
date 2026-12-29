package app.velthar.data

import app.velthar.ai.Prompts
import org.junit.Assert.*
import org.junit.Test

class CompanionsTest {
    private fun tpl(id: String) = Templates.companion(id)!!.toCharacter()

    @Test fun everyHumanTemplateHasAPetAndHumour() {
        Templates.COMPANIONS.filter { it.kind == Kind.HUMAN }.forEach { t ->
            assertNotNull("${t.id} has no pet", t.pet)
            assertFalse("${t.id} has no humour", t.categories["Humor & Running Gag"].isNullOrBlank())
        }
        assertEquals(Kind.CREATURE, Templates.companion("pim")!!.kind)
    }

    @Test fun unlockablesBelongToRealStoriesAndAreHiddenAtFirst() {
        val stories = Templates.STORIES.map { it.id }.toSet()
        val locked = Templates.COMPANIONS.filter { it.locked && !it.guest }
        assertTrue(locked.size >= 5)
        locked.forEach { assertTrue("${it.id} → ${it.unlockStory}", it.unlockStory in stories) }
        assertTrue(Templates.available(emptySet()).none { it.locked })
        assertTrue(Templates.available(setOf(Templates.unlockKey("broesel"))).any { it.id == "broesel" })
        assertTrue(locked.any { it.kind == Kind.PET } && locked.any { it.kind == Kind.HUMAN })
    }

    @Test fun fearAndBondDecideWhoComesAlong() {
        val sorrel = tpl("sorrel")
        assertEquals(Willingness.Level.REFUSES, Willingness.of(sorrel, listOf("Horror")).level)
        // A deep bond drags her along anyway – complaining.
        assertEquals(Willingness.Level.HESITANT, Willingness.of(sorrel.copy(affection = 80), listOf("Horror")).level)
        assertEquals(Willingness.Level.GLAD, Willingness.of(tpl("brann"), listOf("Horror", "Survival")).level)
        // Written into the scenario: never refuses.
        assertNotEquals(Willingness.Level.REFUSES, Willingness.of(tpl("pim"), listOf("Horror"), cast = true).level)
        // A wary companion doesn't follow you into a neutral story.
        assertEquals(Willingness.Level.REFUSES, Willingness.of(tpl("juna").copy(affection = -50), listOf("Slice of Life")).level)
        // Refusals carry the companion's own joke.
        assertTrue(Willingness.of(sorrel, listOf("Horror")).reason.contains("Bohnen") || Willingness.of(sorrel, listOf("Horror")).reason.contains("beans"))
    }

    @Test fun ownCreationsGetFearsFromTheirSliders() {
        val couch = Character(name = "Bodo", traits = mapOf("abenteuer" to -9))
        assertEquals(Willingness.Level.REFUSES, Willingness.of(couch, listOf("Abenteuer")).level)
        val brawler = Character(name = "Grit", traits = mapOf("aggression" to 8))
        assertEquals(Willingness.Level.GLAD, Willingness.of(brawler, listOf("Krieg")).level)
    }

    @Test fun onlyStoryMetHumansAreLockedForTexting() {
        assertTrue(tpl("ysolde").canDm)
        assertFalse(Character(name = "Angharad", kind = Kind.HUMAN, dmLocked = true).canDm)
        assertTrue(Character(name = "Brösel", kind = Kind.PET, dmLocked = true).canDm)
    }

    @Test fun promptsCarryPetsHumourAndAnimalRules() {
        val p = Profile()
        val vex = Prompts.companionSystem(tpl("vex"), p, null)
        assertTrue(vex.contains("Krümel") || vex.contains("Crumb"))
        assertTrue(vex.contains("Humor & Running Gag"))
        val pet = Prompts.companionSystem(Templates.companion("broesel")!!.toCharacter().copy(kind = Kind.PET), p, null)
        assertTrue(pet.contains("SPRICHT NICHT"))
        val story = Story(title = "x", templateId = "jahrmarkt", tags = listOf("Horror"))
        val narr = Prompts.narratorSystem(story, Prompts.BUILTIN_WORLDS.first(), p, listOf(tpl("sorrel").copy(affection = 80)), null, null,
            Templates.cameos("jahrmarkt"))
        assertTrue(narr.contains("BEGEGNUNGEN"))
        assertTrue(narr.contains("widerwillig"))
    }

    @Test fun bondHumourDiffersForPets() {
        assertNotEquals(BondHumor.line(Character(affection = 50)), BondHumor.line(Character(affection = 50, kind = Kind.PET)))
    }
}
