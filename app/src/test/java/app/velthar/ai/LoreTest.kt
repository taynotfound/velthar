package app.velthar.ai

import app.velthar.game.Skills
import org.junit.Assert.*
import org.junit.Test

class LoreTest {
    /** A long world bible like a user would paste: many sections, far over the prompt budget. */
    private val bible = buildString {
        appendLine(Prompts.VELTHAR_LORE)
        appendLine("# Gastrecht")
        appendLine("Wer unter einem Dach Brot und Salz angenommen hat, darf drei Nächte lang nicht angegriffen werden. Wer das Gastrecht bricht, verliert seinen Namen vor den Glocken; jede Glockenfestung verweigert ihm danach Einlass. Gastgeber müssen Waffen am Eingang verwahren.")
        appendLine("# Glasheiden")
        appendLine("Die Glasheiden sind eine Ebene aus dunklem Gras und scharfen Mineralen. Wer barfuß geht, blutet. Glasige Seen spiegeln den Himmel so perfekt, dass Vögel hineinstürzen. Händler tragen Sohlen aus Schlangenleder. Nachts singen die Splitter im Wind.")
        repeat(30) { i -> appendLine("# Chronik Band $i"); appendLine("Im Jahr ${400 + i} nach dem Fall der Krone geschah wenig Bemerkenswertes in den Mondfrostmarken. Schnee fiel, Händler kamen und gingen, ein Brückenzoll wurde um ${i} Kupfer erhöht. ".repeat(4)) }
        appendLine("# Laternenmarder")
        appendLine("Laternenmarder haben reflektierendes Fell und folgen Reisenden durch die Nacht, um ihre Nester zu verraten. Ihr Biss betäubt. Sie fürchten Glockenklang.")
    }

    @Test fun longBibleIsSplitIntoTitledSections() {
        val s = Lore.split(bible)
        assertTrue("sections: ${s.size}", s.size > 30)
        assertTrue(s.any { it.title == "Gastrecht" })
        assertTrue(s.any { it.title == "Laternenmarder" })
        assertTrue("sections stay small", s.all { it.text.length <= 1400 })
    }

    @Test fun relevantSectionsAreFoundInFull() {
        val s = Lore.split(bible)
        val picked = Lore.select(s, "Ich laufe barfuß über die Glasheiden, als mir ein Marder mit leuchtendem Fell folgt.", 3500)
        val titles = picked.map { it.title }
        assertTrue(titles.toString(), "Glasheiden" in titles)
        assertTrue(titles.toString(), "Laternenmarder" in titles)
        assertTrue("no filler chronicle", titles.none { it.startsWith("Chronik") })
        assertTrue(picked.sumOf { it.text.length } <= 3500)
        // Full text, not ten keywords.
        assertTrue(picked.first { it.title == "Glasheiden" }.text.contains("Sohlen aus Schlangenleder"))

        val guest = Lore.select(s, "Der Wirt bietet mir Brot und Salz an. Darf ich ihn heute Nacht angreifen?", 3500).map { it.title }
        assertTrue(guest.toString(), "Gastrecht" in guest)
    }

    @Test fun onlyRealSourcesAreShown() {
        val given = Lore.split(bible).filter { it.title in setOf("Gastrecht", "Glasheiden") }
        assertEquals(listOf("Gastrecht", "Glasheiden"), Lore.validSources(listOf("gastrecht", "Glasheiden", "Drachenkunde"), given))
    }

    @Test fun narratorReportsSourcesAndReputation() {
        val p = OutputParser.parse("Der Wirt erstarrt.\nOPTION: a\nOPTION: b\nOPTION: c\n<src>Gastrecht, Glasheiden</src>\n<state>{\"rep\":{\"Gasthaus zum Eber\":-15}}</state>", app.velthar.data.GameState())
        assertEquals(listOf("Gastrecht", "Glasheiden"), p.sources)
        assertEquals(-15, p.state!!.reputation["Gasthaus zum Eber"])
        assertEquals("Der Wirt erstarrt.", p.text)
    }

    @Test fun grindingTheSameSkillStopsPaying() {
        val (g1, _) = Skills.damp(mapOf("Klingenkampf" to 2), emptyList())
        assertEquals(2, g1["Klingenkampf"])
        val (g2, _) = Skills.damp(mapOf("Klingenkampf" to 2), listOf("Klingenkampf", "Klingenkampf"))
        assertEquals(1, g2["Klingenkampf"])
        val (g3, stale) = Skills.damp(mapOf("Klingenkampf" to 2, "Diplomatie" to 1), listOf("Klingenkampf", "Klingenkampf", "Klingenkampf"))
        assertNull(g3["Klingenkampf"])
        assertEquals(listOf("Klingenkampf"), stale)
        assertEquals(1, g3["Diplomatie"])                       // doing something different still pays
    }

    @Test fun carmesinIsAnAdultWorldTheNarratorCanCite() {
        val w = Prompts.BUILTIN_WORLDS.first { it.id == "carmesin" }
        val titles = Lore.split(w.lore).map { it.title }
        assertTrue(titles.toString(), listOf("Grundsatz", "Das Gesetz der Maske", "Die Rote Schuld", "Der Regent").all { it in titles })
        assertTrue(w.lore.contains("Erwachsene"))
        assertTrue(Prompts.loreForSystem(w).contains("[Das Gesetz der Maske]"))    // small enough for the cached system prompt
        val t = app.velthar.data.Templates.STORIES.first { it.id == "carmesin" }
        assertEquals("carmesin", t.worldId)
    }
}
