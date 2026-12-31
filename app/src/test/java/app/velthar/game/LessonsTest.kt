package app.velthar.game

import app.velthar.ai.OutputParser
import app.velthar.data.Changelog
import app.velthar.data.Filters
import app.velthar.data.Lesson
import app.velthar.data.Profile
import app.velthar.data.Vocab
import org.junit.Assert.*
import org.junit.Test

/** Live lessons after Birkenbihl, new topics, the wardrobe – and the changelog that announces them. */
class LessonsTest {
    @Test fun aReplyReportsItsNewWordsAndTheTagsStayOutOfTheText() {
        val p = OutputParser.parse("*Mirlande hebt den Becher.* »Salute!« (Gesundheit!)\n<word>salute = Gesundheit, Prost</word>\n<word>il vino = der Wein</word>")
        assertEquals(listOf("salute" to "Gesundheit, Prost", "il vino" to "der Wein"), p.words)
        assertFalse("<word>" in p.text || "il vino" in p.text)
        assertNull(Lessons.parseWord("kein Gleichheitszeichen"))
    }

    @Test fun newWordsPayCoinsOnceAndTheFirstOfTheDayPaysTheBonus() {
        val start = Profile(coins = 0)
        val (a, earned) = Lessons.learn(start, "Italienisch", listOf("ciao" to "hallo", "grazie" to "danke", "prego" to "bitte"), today = 100)
        assertEquals(listOf("ciao", "grazie"), a.vocab.map { it.word })                       // two a reply
        assertEquals(Lessons.dailyBonus(1) + 2 * Lessons.WORD_COINS, earned)
        assertEquals(earned, a.coins)
        assertEquals(1, a.learnStreak)
        assertTrue(a.skills.any { it.skill == "Sprachkenntnisse" })
        val (b, again) = Lessons.learn(a, "Italienisch", listOf("Ciao" to "hallo"), today = 100)   // known already
        assertEquals(0, again); assertSame(a, b)
        val (c, more) = Lessons.learn(a, "Italienisch", listOf("prego" to "bitte"), today = 100)   // same day: no second bonus
        assertEquals(Lessons.WORD_COINS, more); assertEquals(3, c.learnWords)
    }

    @Test fun onlyTheFirstTenWordsADayPay() {
        var p = Profile(coins = 0)
        repeat(8) { i -> p = Lessons.learn(p, "Spanisch", listOf("a$i" to "x", "b$i" to "y"), today = 7).first }
        assertEquals(16, p.vocab.size)
        assertEquals(Lessons.dailyBonus(1) + Lessons.PAID_WORDS_A_DAY * Lessons.WORD_COINS, p.coins)
    }

    @Test fun theStreakGrowsDayByDayAndStartsAgainAfterAGap() {
        val one = Lessons.countDay(Profile(), 10).first
        val two = Lessons.countDay(one, 11)
        assertEquals(2, two.first.learnStreak); assertEquals(Lessons.dailyBonus(2), two.second)
        assertEquals(0, Lessons.countDay(two.first, 11).second)                                // counted once a day
        assertEquals(1, Lessons.countDay(two.first, 14).first.learnStreak)
        assertEquals(Lessons.dailyBonus(10), Lessons.dailyBonus(50))                           // the bonus stops growing
    }

    @Test fun theFiltersDecideWhichMoodsAndTopicsExist() {
        assertEquals(listOf(Lessons.FRIENDLY), Lessons.tones(Filters(fsk = 18, romance = 0)))
        assertEquals(listOf(Lessons.FRIENDLY, Lessons.ROMANTIC), Lessons.tones(Filters(fsk = 16, romance = 2)))
        assertTrue(Lessons.EROTIC in Lessons.tones(Filters(fsk = 18, romance = 2)))
        assertTrue(Lessons.topics(Filters(fsk = 16)).none { it.adult })
        assertTrue(Lessons.topics(Filters(fsk = 18)).any { it.de == "BDSM-Grundlagen" })
        for (t in listOf("Konsens", "Mathe", "Chemie", "Statik", "Zeichnen", "Technisches Zeichnen", "Kochen")) assertTrue(t, Lessons.TOPICS.any { it.de == t })
    }

    @Test fun aLanguageIsTaughtWordForWordAndKnownWordsReplaceGermanOnes() {
        val vocab = listOf(Vocab("Italienisch", "ciao", "hallo"), Vocab("Kochen", "blanchieren", "kurz kochen"))
        val note = Lessons.note(Lesson("c1", "Italienisch", Lessons.EROTIC), vocab, "Mirlande", Filters(fsk = 16, romance = 1))
        assertTrue("ciao (hallo)" in note && "<word>" in note)
        assertFalse("blanchieren" in note)                       // another topic's words stay out
        assertTrue("TON: freundschaftlich" in note)               // the filters don't allow the mood that was asked for
        assertTrue("TON: erotisch" in Lessons.note(Lesson("c1", "Italienisch", Lessons.EROTIC), vocab, "Mirlande", Filters(fsk = 18, romance = 2)))
        val cooking = Lessons.note(Lesson("c1", "Kochen"), vocab, "Brandt", Filters())
        assertFalse("DE-KODIEREN" in cooking); assertTrue("blanchieren" in cooking)
        assertEquals("Sprachkenntnisse", Lessons.skillFor("Italian – vocabulary")); assertEquals("Allgemeinwissen", Lessons.skillFor("Statik"))
        assertTrue("SPRACHABENTEUER" in Lessons.storyNote("Spanisch", emptyList()))
    }

    @Test fun aPictureCostsMoreForMoreWordsAndForMoreRevealingOutfits() {
        val plain = Wardrobe.cost("grüner Mantel")
        val wordy = Wardrobe.cost("ein langer dunkelgrüner Samtmantel mit silbernen Knöpfen, dazu hohe schwarze Stiefel und ein breiter Gürtel aus Leder")
        val daring = Wardrobe.cost("durchsichtiges Negligé, Strapse")
        assertEquals(4, plain)
        assertTrue(wordy > plain && daring > plain)
        assertEquals(3, Wardrobe.revealing("Bikini, bauchfrei, Korsett, Latex, Tanga"))   // capped
        assertTrue(Wardrobe.cost("wort ".repeat(500)) <= 4 + 10 + 12)
    }

    @Test fun theChangelogKnowsThisVersion() {
        val e = Changelog.entry("v0.30.0-debug")!!
        assertEquals("0.30.0", e.version)
        assertTrue(Changelog.ENTRIES.all { v -> v.sections.isNotEmpty() && v.notes.isNotEmpty() && v.sections.all { it.points.isNotEmpty() } })
        assertTrue(Changelog.entry("0.27.0")!!.sections.size >= 4)
        assertNull(Changelog.entry("0.1.0"))
        // Whoever skipped a version reads about it too; whoever is up to date reads nothing twice.
        assertEquals(listOf("0.33.0", "0.32.0", "0.31.0", "0.30.0", "0.29.0", "0.28.2", "0.28.1", "0.28.0", "0.27.1", "0.27.0"), Changelog.since("0.26.5").map { it.version })
        assertEquals(listOf("0.33.0", "0.32.0", "0.31.0", "0.30.0", "0.29.0", "0.28.2", "0.28.1", "0.28.0", "0.27.1"), Changelog.since("v0.27.0").map { it.version })
        assertEquals(Changelog.ENTRIES.size, Changelog.since("").size)
        assertTrue(Changelog.since("0.33.0").isEmpty() && Changelog.since("0.33.10").isEmpty())
    }
}
