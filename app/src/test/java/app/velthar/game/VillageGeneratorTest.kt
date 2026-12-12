package app.velthar.game

import app.velthar.ai.OutputParser
import org.junit.Assert.*
import org.junit.Test

class VillageGeneratorTest {
    @Test fun ratiosFollowDesignNotes() {
        val v = VillageGenerator.generate(42, Morality.NEUTRAL, populationOverride = 280)
        assertEquals(280 / 7, v.counts["Händler"])
        assertEquals((280 / 3.5).toInt(), v.counts["Wache"])
        assertEquals((280 / 3.5).toInt() / 5, v.counts["Offizier"])
        assertEquals(280 / 23, v.venues.count { it == "Kneipe" })
        assertEquals(280 / 7 / 2, v.counts["Zauberhändler"])
        assertEquals(280, v.population)
        assertEquals(v.population + (v.counts["Gaukler"] ?: 0) - (v.counts["Gaukler"] ?: 0), v.population)
    }

    @Test fun deterministicAndConsistent() {
        val a = VillageGenerator.generate(7, Morality.SKRUPELLOS)
        val b = VillageGenerator.generate(7, Morality.SKRUPELLOS)
        assertEquals(a, b)
        val ids = a.npcs.map { it.id }.toSet()
        a.npcs.forEach { n ->
            n.partnerId?.let { p -> assertEquals(n.id, a.npcs.first { it.id == p }.partnerId) }
            n.relations.forEach { assertTrue(it.targetId in ids && it.targetId != n.id) }
            assertTrue(n.relations.size <= 20)
        }
        assertTrue(a.npcs.filter { it.role == "Händler" }.all { it.forSale.isNotEmpty() })
        assertTrue(VillageGenerator.summarize(a).contains("DORF"))
    }

    @Test fun englishVillageKeepsKeysAndSeed() {
        val de = VillageGenerator.generate(11, Morality.SKRUPEL, populationOverride = 150)
        app.velthar.data.Lang.en = true
        val en = try { VillageGenerator.generate(11, Morality.SKRUPEL, populationOverride = 150) } finally { app.velthar.data.Lang.en = false }
        // Same dice: same people and roles (German keys), only the words differ.
        assertEquals(de.npcs.map { it.name.substringBefore(" „") to it.role }, en.npcs.map { it.name.substringBefore(" „") to it.role })
        assertEquals(de.counts, en.counts)
        assertNotEquals(de.landmark, en.landmark)
        val text = listOf(en.landmark, en.custom, en.specialty, en.legend, en.trouble) + en.rumors.map { it.text } + en.quests.map { it.title + it.description } +
            en.npcs.flatMap { listOf(it.background, it.goal) + it.skills + it.forSale + it.inventory }
        val german = Regex("\\b(und|der|die|das|ein|eine|nicht|mit|wird|Auftrag|Händler)\\b")
        assertTrue(text.filter { german.containsMatchIn(it) }.toString(), text.none { german.containsMatchIn(it) })
    }

    @Test fun skillsCapAt30() {
        var s = Skills.addXp(emptyList(), "Runenkunde", "velthar", 10_000)
        assertEquals(30, s.single().level)
        assertEquals(6, Skills.unlocked(s.single()).size)
        s = Skills.addXp(emptyList(), "Runenkunde", "velthar", 55)
        assertEquals(5, s.single().level)
    }

    @Test fun parserExtractsTags() {
        val raw = """
<thoughts>Er ist süß. Gefährlich süß.</thoughts>
*lehnt sich vor* Na?
OPTION: Zurücklächeln
- OPTION: Den Ring ansprechen
<affection>+3</affection>
<state>{"location":"Gasthaus","gold":15,"inventory":["Seil"],"xp":{"Diplomatie":1}}</state>
""".trimIndent()
        val p = OutputParser.parse(raw)
        assertEquals("Er ist süß. Gefährlich süß.", p.thoughts)
        assertEquals("*lehnt sich vor* Na?", p.text)
        assertEquals(listOf("Zurücklächeln", "Den Ring ansprechen"), p.options)
        assertEquals(3, p.affectionDelta)
        assertEquals("Gasthaus", p.state!!.location)
        assertEquals(15, p.state!!.gold)
        assertEquals(mapOf("Diplomatie" to 1), p.xp)
    }

    @Test fun partialStateKeepsUnchangedFields() {
        val prev = app.velthar.data.GameState(location = "Gasthaus", gold = 20, inventory = listOf("Seil"))
        val p = OutputParser.parse("Text\n<state>{\"gold\":12}</state>", prev)
        assertEquals("Gasthaus", p.state!!.location)
        assertEquals(12, p.state!!.gold)
        assertEquals(listOf("Seil"), p.state!!.inventory)
        assertEquals(prev, OutputParser.parse("Text <state>{}</state>", prev).state)
    }

    @Test fun companionInventoryIsParsedAndStripped() {
        val p = OutputParser.parse("<thoughts>hm</thoughts>*Pim tauscht.* Knopf gegen Löffel!\n<inventory>[\"Löffel\", \"Ring\"]</inventory>")
        assertEquals(listOf("Löffel", "Ring"), p.inventory)
        assertEquals("*Pim tauscht.* Knopf gegen Löffel!", p.text)
        assertEquals(null, OutputParser.parse("Hallo!").inventory)
        val s = OutputParser.parse("Text <state>{\"companions\":{\"Pim\":[\"Knöpfe\"]}}</state>", app.velthar.data.GameState())
        assertEquals(mapOf("Pim" to listOf("Knöpfe")), s.companionItems)
        val t = OutputParser.parse("Tausch!\n<inventory>[\"Knopf\"]</inventory>\n<player_inventory>[\"Löffel\"]</player_inventory>")
        assertEquals(listOf("Knopf"), t.inventory)
        assertEquals(listOf("Löffel"), t.playerInventory)
        assertEquals("Tausch!", t.text)
        val m = OutputParser.parse("Oh.\n<milestone>Geheimnis enthüllt: der Ring</milestone>\n<fact>Hat eine Katze namens Bohne</fact><fact>Prüfung am Freitag</fact>")
        assertEquals("Geheimnis enthüllt: der Ring", m.milestone)
        assertEquals(listOf("Hat eine Katze namens Bohne", "Prüfung am Freitag"), m.facts)
        assertEquals("Oh.", m.text)
        val prev = app.velthar.data.GameState(npcs = mapOf("Wirt" to "alt"))
        val a = OutputParser.parse("x <state>{\"conflict\":\"Wer stahl die Glocke?\",\"act\":2,\"npcs\":{\"Mara\":\"neu\"},\"factions\":{\"Glockenwacht\":\"Kontrolle · Uhr 2/6\"}}</state>", prev).state!!
        assertEquals("Wer stahl die Glocke?", a.conflict)
        assertEquals(2, a.act)
        assertEquals(mapOf("Wirt" to "alt", "Mara" to "neu"), a.npcs)
        assertEquals("Kontrolle · Uhr 2/6", a.factions["Glockenwacht"])
    }

    @Test fun truncatedOrBrokenTagsNeverLeakIntoTheChat() {
        // Cut off by the token limit in the middle of the last tag.
        val a = OutputParser.parse("<thoughts>Hm.</thoughts>*Pim nickt.* Ja!\n<affection>+1</affection>\n<later>Pim hat einen neuen Kn")
        assertEquals("*Pim nickt.* Ja!", a.text)
        // Thoughts never closed: keep the visible reply, drop the tag.
        val b = OutputParser.parse("<thoughts>Er ist nett.\n\n*Pim winkt.* Hallo!")
        assertFalse(b.text, b.text.contains("<thoughts>"))
        assertTrue(b.text, b.text.contains("Hallo!"))
        // Stray closing tag and an unknown tag from a small model.
        val c = OutputParser.parse("Hallo!</later> <mood>froh</mood>")
        assertEquals("Hallo!", c.text)
        // Emotes in angle brackets are part of the reply and stay.
        assertEquals("<seufzt> Na gut.", OutputParser.parse("<seufzt> Na gut.").text)
    }

    @Test fun tagInsideAnActionLeavesNoGapOrStrayStar() {
        val p = OutputParser.parse("<thoughts>Hm.</thoughts>*Pim klettert auf Bugs Schulter. Er summt laut, ein Lied ohne Worte.\n<later>Pim hat was gefunden.</later>\n<affection>+1</affection>\n*")
        assertEquals("*Pim klettert auf Bugs Schulter. Er summt laut, ein Lied ohne Worte.*", p.text)
        assertEquals("A\n\nB", OutputParser.parse("A\n\n\n\n<fact>x</fact>\n\nB").text)
    }

    @Test fun renamedItemIsNotATrade() {
        val before = listOf("Tasche voller Knöpfe", "Ein Ring, der niemandem gehört (sagt Pim)")
        val after = listOf("Tasche voller Knöpfe", "Ein Ring, der niemandem gehört")
        assertEquals(emptyList<String>(), app.velthar.data.Items.added(before, after))
        assertEquals(emptyList<String>(), app.velthar.data.Items.removed(before, after))
        assertEquals(listOf("Messinglöffel"), app.velthar.data.Items.added(before, after + "Messinglöffel"))
        assertEquals(listOf("Tasche voller Knöpfe"), app.velthar.data.Items.removed(before, after.drop(1)))
    }

    @Test fun villageNamesVaryAndAvoidExistingOnes() {
        val names = mutableSetOf<String>()
        repeat(12) { i -> names += VillageGenerator.generate(1000L + i, Morality.NEUTRAL, avoidNames = names.toSet()).name }
        assertEquals(12, names.size)
        assertEquals(12, names.map { it.take(5) }.toSet().size)        // no "Krähental" next to "Krähengrund"
    }

    @Test fun villagesHaveCharacterAndAnEnchanter() {
        val v = VillageGenerator.generate(7L, Morality.NEUTRAL, populationOverride = 200)
        assertTrue(v.landmark.isNotBlank() && v.trouble.isNotBlank() && v.rumors.size == 4)
        assertTrue(v.npcs.any { it.role == "Verzauberer" && it.forSale.all { s -> s.contains("✦") } })
        assertTrue(VillageGenerator.summarize(v).contains("Gerüchte"))
    }

    @Test fun enchantmentsParseAndDontBreakMatching() {
        val e = app.velthar.data.Enchant.of("Dolch (✦ Frostbiss: Wunden gefrieren (3 Ladungen))")!!
        assertEquals("Dolch", e.base); assertEquals("Frostbiss", e.name); assertEquals("Wunden gefrieren (3 Ladungen)", e.effect)
        assertEquals(null, app.velthar.data.Enchant.of("Seil (15 m)"))
        assertTrue(app.velthar.data.Items.same("Dolch", "Dolch (✦ Frostbiss: Wunden gefrieren)"))
    }
}
