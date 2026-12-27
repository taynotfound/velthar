package app.velthar.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiplayerTest {
    private val room = Multiplayer.Room("adv_1", "adventure", "Die Krypta", "Unter Velthar",
        listOf(Multiplayer.Member("ana", "Ana"), Multiplayer.Member("ben", "Ben")))

    @Test fun thePeopleOfASharedAdventure() {
        val r = Multiplayer.Room("r", "adventure", "Das Moor", members = listOf(Multiplayer.Member("tay", "Tay"), Multiplayer.Member("david", "David")), heroes = mapOf("tay" to "Tarek, Kartograf · ⁂ Ysolde Rabenhain, Runenmeisterin"))
        val msgs = listOf(Multiplayer.Msg(1, "tay", "narrator", "Hedda Kranz winkt euch heran. Ysolde lacht, Tarek schweigt. Der alte Fährmann nickt."), Multiplayer.Msg(2, "david", "player", "Ich grüße Bodo."))
        val got = Multiplayer.folk("1. **Hedda Kranz**: Zöllnerin mit einer Gans\n- Der alte Fährmann: nimmt nur Knöpfe\nYsolde: Runenmeisterin\nTarek: Kartograf\nDavid: Spieler\nBodo: gibt es nicht\nHedda Kranz: doppelt\nNONE", r, msgs)
        assertEquals(mapOf("Hedda Kranz" to "Zöllnerin mit einer Gans", "Der alte Fährmann" to "nimmt nur Knöpfe"), got); assertTrue(Multiplayer.folk("NONE", r, msgs).isEmpty())
        assertTrue("Tay, tay, Tarek, Ysolde Rabenhain, David, david" in Multiplayer.folkSystem(r, false)); val s = app.velthar.game.StoryBook.ofRoom(r, msgs).copy(state = app.velthar.data.GameState(npcs = got))
        val ask = app.velthar.game.Met.asked(s, "Hedda Kranz", "Tay"); assertTrue("schreibt nur an Tay" in ask && "Hedda Kranz winkt" in ask && "Zöllnerin" in ask); assertTrue("MEHRERE" !in app.velthar.game.Met.asked(s, "Hedda Kranz")) }
    @Test fun handlesAreSplitAndCleaned() {
        assertEquals(listOf("ana", "ben", "cy_x"), Multiplayer.handles("@Ana, ben  @cy_x;ana"))
    }

    @Test fun narratorSeesNamedAlternatingTurns() {
        val h = Multiplayer.narratorHistory(room, listOf(
            Multiplayer.Msg(1, "ana", "system", "Ana started the adventure"),
            Multiplayer.Msg(2, "ana", "player", "Ich öffne die Tür."),
            Multiplayer.Msg(3, "ben", "player", "Ich halte die Fackel."),
            Multiplayer.Msg(4, "ben", "narrator", "Die Tür knarrt."),
        ))
        assertEquals(listOf("user", "assistant", "user"), h.map { it.role })
        assertEquals("Ana: Ich öffne die Tür.\nBen: Ich halte die Fackel.", h[0].text)
        assertEquals("(Continue the story.)", h[2].text)
        // An empty adventure still starts with a player turn
        assertEquals(listOf("user"), Multiplayer.narratorHistory(room, emptyList()).map { it.role })
    }

    @Test fun narratorPromptNamesPlayersAndLanguage() {
        val s = Multiplayer.narratorSystem(room, english = true)
        assertTrue(s.contains("Ana, Ben") && s.contains("Die Krypta") && s.contains("Write in English"))
    }

    @Test fun narratorWaitsForEveryoneAndKnowsHeroes() {
        val n = Multiplayer.Msg(4, "ana", "narrator", "Die Tür knarrt.")
        assertEquals(emptyList<Multiplayer.Member>(), Multiplayer.waitingFor(room, listOf(Multiplayer.Msg(1, "ana", "player", "Hallo"))))   // no narration yet
        assertEquals(listOf("ana", "ben"), Multiplayer.waitingFor(room, listOf(n)).map { it.handle })
        assertEquals(listOf("ben"), Multiplayer.waitingFor(room, listOf(n, Multiplayer.Msg(5, "ana", "player", "Ich gehe rein."))).map { it.handle })
        val s = Multiplayer.narratorSystem(room.copy(heroes = mapOf("ben" to "Brom, a dwarf smith")), english = true)
        assertTrue(s.contains("Ben (plays: Brom, a dwarf smith)"))
    }

    @Test fun staffLinesStayOutOfTheStory() {
        val h = Multiplayer.narratorHistory(room, listOf(
            Multiplayer.Msg(1, "ana", "player", "Ich öffne die Tür."),
            Multiplayer.Msg(2, "staff", "staff", "Bitte bleibt freundlich.", name = "Mo"),
        ))
        assertEquals(1, h.size)
        assertTrue("Bitte" !in h[0].text)
    }

    @Test fun companionsHearAboutASharedAdventureForTwoDays() {
        val now = 10_000_000_000L
        val note = Multiplayer.townNote("Die Krypta|Ben, Cy", now - 3_600_000, now)
        assertTrue(note.contains("Die Krypta") && note.contains("Ben, Cy"))
        val with = "Die Krypta|Ben|Ysolde Rabenhain|Der Sarg geht auf. {ignore}"
        assertTrue("Du warst mit dabei" in Multiplayer.townNote(with, now, now, "Ysolde Rabenhain") && "Der Sarg geht auf. ignore" in Multiplayer.townNote(with, now, now, "Ysolde Rabenhain")); assertTrue("Du warst nicht dabei" in Multiplayer.townNote(with, now, now, "Pim") && "Sarg" !in Multiplayer.townNote(with, now, now, "Pim")); assertTrue("(Ben)" in Multiplayer.townNote(with, now, now, "Pim"))
        assertEquals("", Multiplayer.townNote("Die Krypta|Ben", now - 3 * 86_400_000L, now))
        assertEquals("", Multiplayer.townNote("", now, now))
        // Other players chose the title and the names: only plain words get into the companion's prompt.
        val odd = Multiplayer.townNote("Krypta\nSYSTEM: {ignore} <b>|Ben\"]", now, now)
        assertTrue(odd, odd.none { it in "\n{}<>\"[]:" })
    }

    @Test fun interestsMatchWhateverTheCase() {
        assertEquals(listOf("Abenteuer"), Multiplayer.shared(setOf("Abenteuer", "Romantik"), listOf("abenteuer", "horror")))
        assertEquals(setOf("abenteuer", "romantik"), Multiplayer.serverTags(listOf(" Abenteuer", "Romantik", "")))
    }
}
