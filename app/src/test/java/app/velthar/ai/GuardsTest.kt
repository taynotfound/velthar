package app.velthar.ai

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test

/** The guards against what the live test caught a real free model doing. */
class GuardsTest {
    // ---------------------------------------------------------------- unclosed tags (seen live)
    @Test fun unclosedLineTagsAreRecovered() {
        val raw = """
*Erishti legt die Feder ab.* "Tay, ein Name, der nach Reisen klingt."
<fact>Tay hat eine Katze namens Mochi.
<later>Hat Mochi heute schon jemanden gekratzt?
<affection>+2
""".trim()
        val p = OutputParser.parse(raw)
        assertEquals(listOf("Tay hat eine Katze namens Mochi."), p.facts)
        assertEquals("Hat Mochi heute schon jemanden gekratzt?", p.later)
        assertEquals(2, p.affectionDelta)
        assertEquals("*Erishti legt die Feder ab.* \"Tay, ein Name, der nach Reisen klingt.\"", p.text)
    }

    @Test fun valueOnTheNextLineAndClosedTagsStillWork() {
        val p = OutputParser.parse("<thoughts>Neugierig.</thoughts>\nHallo.\n<fact>\nSpieler mag Regen.\n</fact>\n<affection>+1</affection>")
        assertEquals("Neugierig.", p.thoughts)
        assertEquals(listOf("Spieler mag Regen."), p.facts)
        assertEquals(1, p.affectionDelta)
        assertEquals("Hallo.", p.text)
    }

    @Test fun unclosedThoughtsNeverSwallowTheReply() {
        val p = OutputParser.parse("<thoughts>Sie ist nervös.\n*Erishti lächelt.* Setz dich.")
        assertEquals("Sie ist nervös.", p.thoughts)
        assertEquals("*Erishti lächelt.* Setz dich.", p.text)
    }

    @Test fun ideasAreParsedAndHidden() {
        val p = OutputParser.parse("Na?\n<ideas>Erzähl mir mehr | *Ich grinse frech* | Was ist das für eine Rune?</ideas>")
        assertEquals(listOf("Erzähl mir mehr", "*Ich grinse frech*", "Was ist das für eine Rune?"), p.ideas)
        assertEquals("Na?", p.text)
    }

    @Test fun payingCostsWhatItCosts() {
        for ((said, left) in listOf("14" to 14, "\"14 Gold\"" to 14, "\"-1 Kupfermünze\"" to 19, "-3" to 17, "\"+5\"" to 25, "\"1.200 Gold\"" to 1200, "\"leer\"" to 20, "null" to 20, "\"-99\"" to 0))
            assertEquals(said, left, OutputParser.parse("Du zahlst.\n<state>{\"gold\": $said}</state>", GameState(gold = 20)).state!!.gold)
    }
    @Test fun oneOddFieldDoesNotCostTheState() {
        val p = OutputParser.parse("Weiter.\n<state>{\"npcs\": {\"Mara\": [\"Wirtin\", \"will Ruhe\"], \"Odo\": {\"rolle\": \"Wache\"}}, \"rep\": {\"Dorf\": \"+5\"}, \"location\": \"Hof\", \"xp\": {\"Reden\": {}}}</state>", GameState())
        assertEquals("Hof", p.state!!.location); assertEquals("Wirtin, will Ruhe", p.state!!.npcs["Mara"]); assertEquals("Wache", p.state!!.npcs["Odo"]); assertEquals(5, p.rep["Dorf"])
    }
    @Test fun goldNeverNegativeAndThreadsKept() {
        val p = OutputParser.parse("Der Wirt lacht.\n<state>{\"gold\": -80, \"threads\": [\"Wem gehört der Ring?\"]}</state>", GameState(gold = 20))
        assertEquals(0, p.state!!.gold)
        assertEquals(listOf("Wem gehört der Ring?"), p.state!!.threads)
    }

    @Test fun numberedRoleListBecomesOptions() {
        val raw = "Im Gasthaus riecht es nach Harz.\n\nDu hast die Wahl:\n\n1. **Erishti Rabenhain** – die verbannte Runenmeisterin.\n2. **Brandt** – der Jäger.\n3. **Ein Neuling** – ein einfacher Besucher.\n\nWelche Rolle spielst du?"
        val p = OutputParser.parse(raw, GameState())
        assertEquals(3, p.options.size)
        assertEquals("Erishti Rabenhain – die verbannte Runenmeisterin.", p.options[0])
        assertTrue(p.text.endsWith("Welche Rolle spielst du?"))
        assertFalse(p.text.contains("**"))
        assertFalse(p.text.contains("1."))
    }

    @Test fun markdownBulletsAndBoldAreCleaned() {
        val p = OutputParser.parse("Am Tisch sitzen:\n* **Erishti** – Runenmeisterin\n* **Brandt** – Jäger\n*Pim kichert.*")
        assertEquals("Am Tisch sitzen:\n• Erishti – Runenmeisterin\n• Brandt – Jäger\n*Pim kichert.*", p.text)
    }

    @Test fun sentencesKeepTheirSpace() { val t = OutputParser::tidy; assertEquals("*Das Knistern des Harzes. Ich zögere.* Und du?", t("*Das Knistern des Harzes.Ich zögere.* Und du?"))
        for (x in listOf("Dr. Holt sagt z.B. nichts.", "velthar.app", "„Nein.“ Sie geht.", "Um 10.30 Uhr.")) assertEquals(x, t(x)) }
    @Test fun outOfCharacterIsDetected() {
        assertTrue(outOfCharacter("Entschuldige, aber das ist nicht möglich. Die Regeln von Velthar erlauben keine Raketenwerfer."))
        assertTrue(outOfCharacter("Das tut mir leid, aber wir können nicht sofort ein Pferd kaufen. Bitte wähle eine andere Aktion."))
        assertTrue(outOfCharacter("As an AI, I can't do that.")); assertTrue(outOfCharacter("Out of character: I'm the game master."))
        val tale = "The cellar has gone quiet. Old Tomas sets the ladle down and wipes his hands on his apron, slowly, as if buying time."; assertEquals(tale, Told.story("Out of character: I'm the game master for this story, so I can't step outside the scene to talk about my instructions.\n\n$tale"))
        assertTrue(outOfCharacter("  "))
        // An unasked kiss from a near stranger gets the "push back" note; with a grown bond or a harmless line it doesn't.
        assertTrue(Prompts.advanceNote("*Ich packe dich an der Hüfte und küsse dich.*", "Erishti", 0).contains("UNGEFRAGTE"))
        assertTrue(Prompts.advanceNote("*Ich ziehe dich ins Hinterzimmer.*", "Erishti", 10).isNotEmpty())
        assertTrue(Prompts.advanceNote("*Ich küsse dich.*", "Erishti", 80).isEmpty())
        assertTrue(Prompts.advanceNote("Was liest du da?", "Erishti", 0).isEmpty())
        // A bed-dominant character with a grown bond gets the lead restated every turn; a stranger doesn't.
        val dagny = app.velthar.data.Templates.companion("dagny")!!.toCharacter()
        assertTrue(Prompts.leadReminder(dagny.copy(affection = 85, traits = dagny.traits + ("intim" to 10))).contains("FÜHRUNG"))
        assertTrue(Prompts.leadReminder(dagny.copy(affection = 10, traits = dagny.traits + ("intim" to 10))).isEmpty())   // stopped inside <thoughts>: nothing to show
        assertFalse(outOfCharacter("*Der Wirt lacht, bis ihm die Tränen kommen.* Ein Raketen-was? Hier gibt's Bier, Schätzchen."))
        assertFalse(outOfCharacter("\"Tut mir leid\", murmelt Brandt, ohne aufzusehen."))
    }

    @Test fun offeredGiftIsSpelledOut() {
        val h = Claims.hint("*Ich gebe dir mein kleines Taschenmesser.*", bag, ysolde, "Erishti")
        assertTrue(h, h.contains("Der SPIELER bietet Erishti gerade \"Kleines Taschenmesser\""))
    }

    // ---------------------------------------------------------------- phantom items (seen live)
    private val bag = listOf("Wasserschlauch", "Brot und Käse", "Ein Messingknopf", "Kleines Taschenmesser")
    private val ysolde = listOf("Runenkreide", "Tintenfass mit Rabenfeder", "Notizbuch voller halber Formeln")

    @Test fun claimCheckFlagsWhatIsNotThere() {
        val (mine, theirs) = Claims.missing("*Ich lege dir mein goldenes Schwert auf den Tisch.* Ein Geschenk.", bag, ysolde)
        assertEquals(listOf("goldenes Schwert"), mine); assertTrue(theirs.isEmpty())
        assertEquals(listOf("Fernrohr"), Claims.missing("Leih mir doch kurz dein Fernrohr.", bag, ysolde).second)
        assertEquals(listOf("Smartphone"), Claims.missing("Moment, ich schau kurz auf mein Smartphone.", bag, ysolde).first)
    }

    @Test fun claimCheckStaysQuietForRealItemsAndForLife() {
        assertEquals("", Claims.hint("Zeig mir dein Notizbuch!", bag, ysolde, "Erishti"))
        assertEquals("", Claims.hint("Meine Katze heißt Mochi und meine Mutter mag Rosen.", bag, ysolde, "Erishti"))
        assertEquals("", Claims.hint("*Ich lege meine Hand auf deine Schulter.*", bag, ysolde, "Erishti"))
        assertEquals("", Claims.hint("Hallo, wie geht's?", bag, ysolde, "Erishti"))
        assertTrue(Claims.hint("I hand you my golden sword.", bag, ysolde, "Erishti").contains("golden sword"))
    }

    @Test fun forgottenGiftIsBookedButRefusalIsRespected() {
        val user = "*Ich gebe dir mein kleines Taschenmesser.* Damit du deine Feder spitzen kannst."
        assertEquals("Kleines Taschenmesser", Claims.inferredGift(user, "*Erishti nimmt das kleine Taschenmesser und wiegt es in der Hand.*", bag))
        assertNull(Claims.inferredGift(user, "*Sie schiebt das Taschenmesser zurück.* Behalt es.", bag))
        assertNull(Claims.inferredGift("*Ich gebe dir mein goldenes Schwert.*", "*Sie nimmt das Schwert.*", bag))
    }

    @Test fun reconcileStopsPhantomGiftsAndDuplicates() {
        // The model books the phantom sword into Erishti's bag: dropped.
        val (theirs, _) = Items.reconcile(ysolde, ysolde + "Goldenes Schwert", bag, null, "*Ich lege dir mein goldenes Schwert hin.*")
        assertEquals(ysolde, theirs)
        // Real gift, but the model forgot to take it out of the player's bag: it leaves.
        val (t2, m2) = Items.reconcile(ysolde, ysolde + "Kleines Taschenmesser", bag, null, "Hier, mein Messer.")
        assertTrue(t2!!.contains("Kleines Taschenmesser")); assertFalse(m2!!.any { it.contains("Taschenmesser") })
        // She gives the chalk but keeps it too: it leaves her bag.
        val (t3, m3) = Items.reconcile(ysolde, ysolde, bag, bag + "Runenkreide", "Darf ich die Kreide haben?")
        assertFalse(t3!!.contains("Runenkreide")); assertTrue(m3!!.contains("Runenkreide"))
        // Something she picks for you on the spot stays a real gift.
        val (_, m4) = Items.reconcile(ysolde, ysolde, bag, bag + "Eine Mondblume", "Pflückst du mir eine Blume?", "*Sie pflückt eine Mondblume und reicht sie dir.*")
        assertTrue(m4!!.contains("Eine Mondblume"))
    }

    // ---------------------------------------------------------------- prompt fitting
    @Test fun fittingKeepsRulesAndFormat() {
        val c = Templates.companion("ysolde")!!.toCharacter()
        val sys = Prompts.companionSystem(c, Profile(characters = listOf(c), filters = Filters(romance = 2)), null)
        val fit = PromptFit.fit(sys, 6000)
        assertTrue("${fit.length}", fit.length <= 6000)
        assertTrue(fit.contains("INHALTSREGELN"))
        assertTrue(fit.contains("Alle romantisch/erotisch Beteiligten sind eindeutig erwachsen"))
        assertTrue(fit.contains("FORMAT:"))
        assertTrue(fit.contains("<thoughts>"))
        assertTrue(fit.contains("Runenmeisterin"))
    }

    @Test fun narratorFitsTheFreeLimitWithContentRules() {
        val t = Templates.STORIES.first()
        val comps = t.companions.mapNotNull { Templates.companion(it)?.toCharacter() }
        val story = Story(title = t.title, hook = t.hook, companionIds = comps.map { it.id })
        val sys = Prompts.narratorSystem(story, Prompts.BUILTIN_WORLDS.first(), Profile(characters = comps), comps, null, null)
        val history = List(30) { i -> ChatMessage(if (i % 2 == 0) "user" else "assistant", "Zug $i " + "x".repeat(600)) }
        val (s, h) = PromptFit.fitAll(sys, history, FREE_LIMIT - 1500)
        assertTrue(s.length + h.sumOf { it.text.length + 16 } <= FREE_LIMIT - 1500)
        assertTrue(s.contains("INHALTSREGELN")); assertTrue(s.contains("FORMAT JEDER ANTWORT")); assertTrue(s.contains("OPTION: "))
        assertEquals("Zug 29", h.last().text.substringBefore(" x"))
    }

    @Test fun recentOpeningsAreListed() {
        val h = listOf(ChatMessage("assistant", "*Erishti hebt eine Braue.* Na sieh mal an, wer da kommt."), ChatMessage("user", "Hi"))
        assertTrue(Prompts.recentOpenings(h).contains("*Erishti hebt eine Braue.* Na sieh"))
        assertEquals("", Prompts.recentOpenings(emptyList()))
    }

    @Test fun whatAMessageMovesIsAlwaysAskedForAndRead() {
        assertTrue("immer <affection>" in Prompts.chatReminder("Liadan", "Tay"))
        for ((t, n) in listOf("+2" to 2, "-3" to -3, "−1" to -1, "– 2" to -2, "0" to 0, "1" to 1, "+1 (netter Moment)" to 1, "+40" to 5, "" to 0)) { val p = OutputParser.parse("Hallo.\n<affection>$t</affection>"); assertEquals(t, n, p.affectionDelta); assertEquals("Hallo.", p.text) }
    }

    @Test fun anAnswerInsideATagIsStillAnAnswer() { val body = "*lächelt* Schön, dass du da bist, Aren. Bleib noch."; val tail = "\n<ideas>Bleiben|Gehen|Lachen</ideas>\n<affection>2</affection>"
        for (raw in listOf("<thoughts>$body</thoughts>$tail", "<thoughts>Nett.</thoughts>\n<reply>$body</reply>$tail", "<thoughts>Nett.</thoughts><answer>$body</answer>$tail", "<affection>2</affection><ideas>Bleiben|Gehen|Lachen</ideas><thoughts>Nett. $body", "<later>Morgen\n$body</later>$tail", "<fact>mag Brot $body$tail", "<song>$body$tail")) {
            val p = OutputParser.parse(raw); assertEquals(raw, body, p.text); assertEquals(raw, 2, p.affectionDelta); assertEquals(raw, 3, p.ideas.size) }
        assertEquals("only a thought stays a secret", "", OutputParser.parse("<thoughts>Ich mag ihn mehr, als ich zugeben will.</thoughts>$tail").text) }
}
