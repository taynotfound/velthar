package app.velthar.ai

import app.velthar.data.GameState
import org.junit.Assert.*
import org.junit.Test

class ToldTest {
    @Test fun aStateCutOffKeepsWhatArrived() {
        val p = OutputParser.parse("Nebel steigt auf.\n\nOPTION: Ich gehe.\nOPTION: Ich bleibe.\n\n<state>{\"location\":\"Gasthaus, am Wald\",\"time\":\"Abend\",\"npcs\":{\"Ilse\":\"Wirtin, müde\"},\"inventory\":[\"Brot\",\"Ho", GameState(inventory = listOf("Brot", "Honig")))
        assertEquals("Gasthaus, am Wald", p.state!!.location); assertEquals("Abend", p.state!!.time); assertEquals(listOf("Ilse"), p.state!!.npcs.keys.toList()); assertEquals(listOf("Brot", "Honig"), p.state!!.inventory); assertEquals("Nebel steigt auf.", p.text); assertEquals(2, p.options.size)
        assertNull(OutputParser.parse("Nebel. <state>{\"loca", GameState()).state); assertNull(OutputParser.parse("Nebel.", GameState()).state)
    }
    @Test fun aBlockWithoutItsClosingTagIsWhole() = assertEquals("Brücke", OutputParser.parse("Nebel. <state>{\"location\":\"Brücke\"}", GameState()).state!!.location)
    @Test fun theWorksStayBehindTheTale() {
        val tale = "Die Wirtin nimmt die Münzen, wiegt sie kurz in der Hand und nickt. »Passt. Der Mantel gehört dir, auch wenn er nach Motten stinkt.«"
        assertEquals(tale, OutputParser.parse("Ich habe keinen Zustand mit Gold, Inventar oder Quests vor mir. Ich nehme an, du hast ein paar Münzen.\n\n$tale\n\nOPTION: Ich gehe.", GameState()).text)
        for (t in listOf("»Ich bin in keinem guten Zustand«, sagt Brandt.\n\n$tale", "Du bist müde. Dein Zustand ist schlecht.\n\n$tale", "Ich habe keinen Zustand vor mir.\n\nNebel.")) assertEquals(t, Told.story(t))
    }
    @Test fun goldOnlyGoesWhenItIsSeenGoing() {
        assertEquals(20, Told.gold(20, 0, "Ich kaufe ein Pferd.", "»Mehr habe ich nicht, und er kostet mehr als Gold.« Er schiebt dir ein Glas über die Theke."))
        assertEquals(16, Told.gold(20, 16, "Ich kaufe Brot.", "Du zählst vier Gold auf den Tisch.")); assertEquals(5, Told.gold(20, 5, "Ich kaufe den Mantel.", "Die Wirtin nimmt die Münzen und nickt.")); assertEquals(17, Told.gold(20, 17, "Ich zahle den Zoll.", "Torben nickt.")); assertEquals(30, Told.gold(20, 30, "Ich warte.", "Stille."))
        assertEquals(8, Told.gold(20, 8, "Ich schlafe.", "Am Morgen ist dein Beutel leichter."))
    }
    @Test fun aFindDoesNotWearSomebodyElsesMagic() {
        val chalk = "Runenkreide (✦ Wahrschrift: kann nicht lügen – drei Striche übrig)"; val ball = "Harzkugel (✦ Wahrschrift: kann nicht lügen – drei Striche übrig)"; val lamp = "Lampe (✦ Glimmen: leuchtet nie ganz aus)"
        assertEquals(listOf("Harzkugel", lamp), Told.ownMagic(listOf(ball, lamp), emptyList(), listOf(chalk))); assertEquals(listOf(chalk), Told.ownMagic(listOf(chalk), emptyList(), listOf(chalk))); assertEquals(listOf(ball), Told.ownMagic(listOf(ball), listOf(ball), listOf(chalk)))
    }
    @Test fun aFieldThatSlippedIntoTheTaleGoesHome() {
        val p = OutputParser.parse("Der Kahn schrammt über Kies.\n\nConflict: Mirlande will vor den Verfolgern da sein.\n\nOPTION: Ich rudere.\n<state>{\"location\":\"Sumpf\"}</state>", GameState())
        assertEquals("Der Kahn schrammt über Kies.", p.text); assertEquals("Mirlande will vor den Verfolgern da sein.", p.state!!.conflict); assertEquals("Sumpf", p.state!!.location)
        assertEquals("Alt.", OutputParser.parse("Kies.\n**Konflikt:** Etwas ganz anderes.", GameState(conflict = "Alt.")).let { it.state?.conflict ?: "Alt." })
    }
    @Test fun theirPackStaysTheirs() {
        val hers = listOf("Karte zur Schatzkammer", "Dietriche", "Fläschchen Rum")
        assertEquals(listOf("Münze"), Told.ownThings(hers + "Münze", emptyList(), hers, "Ich schnappe mir die Münze.", "Mirlande hält die Karte fest. Der Rum schwappt."))
        assertEquals(listOf("Dietriche"), Told.ownThings(listOf("Dietriche"), emptyList(), hers, "Ich warte.", "Mirlande drückt dir ihre Dietriche in die Hand.")); assertEquals(listOf("Dietriche"), Told.ownThings(listOf("Dietriche"), listOf("Dietriche"), hers, "Ich warte.", "Stille."))
    }
    @Test fun whatIsMissingIsAskedFor() { assertTrue("location" in Prompts.missing(GameState())); assertFalse("location" in Prompts.missing(GameState(location = "Hof"))); assertEquals("", Prompts.missing(GameState(location = "Hof", conflict = "x"))) }
}
