package app.velthar.ai

import app.velthar.data.GameState
import app.velthar.data.Items
import org.junit.Assert.*
import org.junit.Test

/** Bugs from the tester round on 30.11.–02.12.2026. */
class FeedbackFixesTest {
    private val bag = listOf("Brot und Käse", "Ein Messingknopf", "Kleines Taschenmesser", "Honigkuchen", "Kleine Kerze")
    private val ysolde = listOf("Tintenfass mit Rabenfeder", "Notizbuch voller halber Formeln")

    @Test fun twoChoicesInOneLine() { fun o(t: String) = OutputParser.parse("Der Korb hängt.\n\n$t\nOPTION: Ich gehe.", GameState()).options
        assertEquals(listOf("Ich frage Oda, was das bedeutet.", "[Runenkunde leicht] Ich prüfe die Schrift.", "Ich gehe."), o("OPTION: Ich frage Oda, was das bedeutet. [Runenkunde leicht] Ich prüfe die Schrift.")); assertEquals(listOf("Ich warte.", "Ich rufe.", "Ich gehe."), o("OPTION: Ich warte. OPTION: Ich rufe."))
        assertEquals("one is one", listOf("[Kraft schwer] Ich halte das Tor (es ist schwer) zu.", "Ich gehe."), o("OPTION: [Kraft schwer] Ich halte das Tor (es ist schwer) zu.")) }
    @Test fun aChoiceThatBreaksOffIsLeftOut() { fun o(last: String) = OutputParser.parse("Der Korb hängt noch am Haken.\n\nOPTION: Ich trinke aus der Tasse.\nOPTION: Ich lese den Zettel.\nOPTION: $last").options
        org.junit.Assert.assertEquals(2, o("Ich frage Brandt, ob er den Zettel schon einmal geseh").size); org.junit.Assert.assertEquals(3, o("Ich frage Brandt.").size) }
    @Test fun aDotDoesNotEmptyThePlayersBag() {
        // Reply to "." where the model copied the whole player bag into Erishti's list and emptied the player's.
        val (theirs, mine) = Items.reconcile(ysolde, ysolde + bag, bag, emptyList(), ".", "*Sie blättert in ihrem Notizbuch.* Ein Spitzname ist ein Schlüssel.")
        assertEquals(ysolde, theirs)
        assertEquals(bag.toSet(), mine!!.toSet())
    }

    @Test fun aRealGiftStillMoves() {
        val (theirs, mine) = Items.reconcile(ysolde, ysolde + "Brot und Käse", bag, bag - "Brot und Käse",
            "-ich schenke dir etwas brot und käse-", "*Sie bricht ein Stück vom Brot ab.* Danke.")
        assertTrue(theirs!!.contains("Brot und Käse")); assertFalse(mine!!.contains("Brot und Käse"))
        assertTrue(mine.contains("Honigkuchen"))
    }

    @Test fun placeholderAndBrokenItemNamesAreDropped() {
        val p = OutputParser.parse("Text.\n<inventory>[\"Gegenstand\", …|Runenkreide (✦ Wahrschrift: kann nicht lügen, drei Striche übrig)]</inventory>")
        assertEquals(listOf("Runenkreide (✦ Wahrschrift: kann nicht lügen, drei Striche übrig)"), p.inventory)
        assertEquals(listOf("Runenkreide"), Items.cleanList(listOf("Gegenstand", "…", "Runenkreide", "drei Striche übrig)")))
    }

    @Test fun bareOptionHeaderWithAListBecomesOptions() {
        val raw = "Pim summt.\n\nOPTION:\n- Ich tausche die Kräuter.\n- Liadan singt eine Ballade.\n- Ich beobachte Pim.\n<state>{}</state>"
        val p = OutputParser.parse(raw, GameState())
        assertEquals(3, p.options.size)
        assertFalse(p.text.contains("OPTION"))
    }

    @Test fun danglingOptionLineIsHidden() {
        val p = OutputParser.parse("Pim summt ein unruhiges Lied.\n\nOPTION:", GameState())
        assertEquals("Pim summt ein unruhiges Lied.", p.text)
        assertTrue(p.options.isEmpty())
    }

    @Test fun numberedOptionVariants() {
        val p = OutputParser.parse("Szene.\n**Option 1:** Ich kaufe die Kräuter.\nOption 2: Ich gehe.\nOPTION: Ich rede mit Liadan.", GameState())
        assertEquals(listOf("Ich kaufe die Kräuter.", "Ich gehe.", "Ich rede mit Liadan."), p.options)
    }

    @Test fun whatThePlayerBuysGoesToThePlayer() {
        val pim = listOf("Tasche voller Knöpfe")
        assertEquals(listOf("Leuchtende Kräuter"), Items.boughtByPlayer("ich kaufe alle kräuter und packe sie in mein inventar", pim, pim + "Leuchtende Kräuter", "Pim"))
        assertTrue(Items.boughtByPlayer("ich kaufe Kräuter für Pim", pim, pim + "Leuchtende Kräuter", "Pim").isEmpty())
    }

    @Test fun learningRuleComesWithLanguageQuestions() {
        val h = listOf(app.velthar.data.ChatMessage("user", "Kannst du mir Russisch beibringen?"))
        assertTrue(Prompts.learningHint(h, emptyList()).contains("echte Sprache"))
        assertEquals("", Prompts.learningHint(listOf(app.velthar.data.ChatMessage("user", "Wie war dein Tag?")), emptyList()))
    }
}

/** Tester round 12.12.2026: pinned favourite moments reach the character's prompt. */
class MomentsTest {
    @Test fun pinnedMomentsReachThePromptNewestFive() {
        val c = app.velthar.data.Character(name = "Erishti Rabenhain", moments = (1..7).map { "Spieler: Moment $it" })
        val sheet = Prompts.characterSheet(c)
        assertTrue(sheet.contains("Lieblingsmomente"))
        assertTrue(sheet.contains("Moment 7") && sheet.contains("Moment 3"))
        assertFalse(sheet.contains("Moment 2 "))
        assertFalse(Prompts.characterSheet(c.copy(moments = emptyList())).contains("Lieblingsmomente"))
    }
}
