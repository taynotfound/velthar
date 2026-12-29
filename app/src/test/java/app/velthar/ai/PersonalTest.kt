package app.velthar.ai

import app.velthar.data.Character
import app.velthar.data.Preferences
import app.velthar.data.Profile
import app.velthar.data.Story
import org.junit.Assert.*
import org.junit.Test

/** "Velthar knows you": the player's real life stays out of the fiction, the gossip about them does not. */
class PersonalTest {
    private fun c(id: String, name: String, facts: List<String> = emptyList(), dead: Boolean = false) =
        Character(id = id, name = name, playerFacts = facts, dead = dead)

    @Test fun lifeBlockIsEmptyUntilYouTellItSomething() {
        assertEquals("", Prompts.lifeBlock(Preferences()))
        assertTrue(Prompts.lifeBlock(Preferences(), "Tay").contains("Tay"))   // the name alone is already personal
    }

    @Test fun realLifeIsToneNotWorldKnowledge() {
        val block = Prompts.lifeBlock(Preferences(lifeNow = "Umzug nach Köln", lifeHeavy = "Prüfungsangst"), "Tay")
        assertTrue(block.contains("Umzug nach Köln"))
        assertTrue(block.contains("Prüfungsangst"))
        assertTrue(block.contains("KEIN Weltwissen"))
        assertTrue(block.contains("geduldiger"))       // heavy things make the game gentler
        assertFalse(Prompts.lifeBlock(Preferences(lifeLoves = "Baldurs Gate"), "Tay").contains("geduldiger"))
    }

    @Test fun companionsHearAboutYouFromEachOther() {
        val juna = c("1", "Liadan", listOf("hat eine Katze namens Bohne", "hat Prüfungsangst"))
        val kael = c("2", "Kael")
        val gone = c("3", "Ivar", listOf("sollte niemand wissen"), dead = true)
        val profile = Profile(name = "Tay", characters = listOf(juna, kael, gone))
        val heard = Prompts.gossipBlock(kael, profile)
        assertTrue(heard.contains("Bohne"))
        assertTrue(heard.contains("Liadan")); assertFalse("told in confidence", heard.contains("angst"))
        assertFalse(heard.contains("sollte niemand wissen"))
        assertEquals("", Prompts.gossipBlock(juna, profile))   // what you know yourself is not gossip
    }

    @Test fun chatCarriesYourLifeAndTheGossip() {
        val juna = c("1", "Liadan", listOf("hat eine Katze namens Bohne"))
        val kael = c("2", "Kael")
        val profile = Profile(name = "Tay", characters = listOf(juna, kael), prefs = Preferences(lifeNow = "Umzug nach Köln"))
        val sys = Prompts.companionSystem(kael, profile, null)
        assertTrue(sys.contains("Umzug nach Köln"))
        assertTrue(sys.contains("Bohne"))
    }

    @Test fun theNarratorKnowsYourLifeAndUsesItLightly() {
        val juna = c("1", "Liadan", listOf("hat eine Katze namens Bohne"))
        val profile = Profile(name = "Tay", characters = listOf(juna), prefs = Preferences(lifeHeavy = "Prüfungsangst"))
        val sys = Prompts.narratorSystem(Story(title = "Test", hook = "Ein Test."), Worlds.ALL.first(), profile, listOf(juna), null, null)
        assertTrue(sys.contains("Prüfungsangst"))
        assertTrue(sys.contains("Bohne"))          // what the companion knows still reaches the narrator
        assertTrue(sys.contains("PERSÖNLICH WERDEN"))
    }

    @Test fun campfireAndSongsKnowThePlayer() {
        val juna = c("1", "Liadan")
        val profile = Profile(name = "Tay", characters = listOf(juna), prefs = Preferences(lifeHeavy = "Prüfungsangst"))
        assertTrue(Prompts.groupSystem(listOf(juna), profile, null).contains("Prüfungsangst"))
        // They know it, but not in front of the others.
        assertTrue("VERSCHWIEGEN" in Prompts.groupSystem(listOf(juna), profile, null) && "unter vier Augen erfahren" in Prompts.compactSheet(juna.copy(playerFacts = listOf("Hat Angst")), profile))
        assertTrue(Prompts.SONG_RULE("Liadan", "Tay").contains("Tay"))
        assertTrue(Prompts.storySongRule("Liadan", "Tay").contains("Tay"))
    }

    @Test fun theDailyQuestionIsAboutYou() {
        val q = Prompts.dailyLifeQuestion(Profile(name = "Tay"), 0)
        assertTrue(q, q.startsWith("Tay, "))
        assertTrue(q, q.contains("?"))
    }
}
