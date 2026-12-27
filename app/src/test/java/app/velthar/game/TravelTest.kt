package app.velthar.game

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class TravelTest {
    private fun at(hour: Int) = Calendar.getInstance().apply { set(2026, Calendar.OCTOBER, 14, hour, 10, 0) }.timeInMillis
    private val villages = Morality.entries.flatMap { m -> (1L..12L).map { VillageGenerator.generate(it * 77, m) } } + VillageGenerator.generate(5, Morality.NEUTRAL, populationOverride = 80)

    @Test fun everyVillageAndCityCanBeWalked() {
        val all = villages.map { VillageTown.of(it) } + Cities.ids(18).map { Cities.of(it)!! }
        for (d in all) {
            val ids = d.plan.places.map { it.id } + d.homes.map { it.id }
            assertEquals(d.name, ids.size, ids.toSet().size)
            assertTrue(d.plan.places.all { it.x in 0.05f..0.95f && it.y in 0.05f..0.95f })
            // Every place can be reached from the gate.
            val seen = mutableSetOf("gate")
            repeat(ids.size) { d.plan.roads.forEach { (a, b) -> if (a.id in seen || b.id in seen) seen += listOf(a.id, b.id) } }
            assertEquals(d.name, d.plan.places.map { it.id }.toSet(), seen)
            // Buildings don't stand on each other.
            val spots = d.plan.places.map { it.x to it.y } + d.homes.map { it.x to it.y }
            for (i in spots.indices) for (j in 0 until i)
                assertTrue("${d.name} ${ids[i]} ${ids[j]}", Math.hypot(((spots[i].first - spots[j].first) * Build.W).toDouble(), ((spots[i].second - spots[j].second) * Build.H).toDouble()) > 60)
            // Whoever is somewhere stands at a site that exists.
            for (h in 0..23) d.staysAt(at(h)).forEach { assertTrue("${d.name} ${it.site}", it.site in ids) }
        }
    }

    @Test fun aVillageHasADay() {
        for (v in villages) {
            val d = VillageTown.of(v)
            val noon = d.staysAt(at(11)).groupBy { it.site }; val evening = d.staysAt(at(20)).groupBy { it.site }; val night = d.staysAt(at(3)).groupBy { it.site }
            assertTrue(v.name, noon["market"].orEmpty().isNotEmpty() && noon["gate"].orEmpty().isNotEmpty())
            assertTrue(v.name, evening["tavern"].orEmpty().size > noon["tavern"].orEmpty().size)
            assertTrue(v.name, night["market"].isNullOrEmpty())
            assertEquals(d.staysAt(at(11)).map { it.who.id to it.site }, d.staysAt(at(11)).map { it.who.id to it.site })
        }
    }

    @Test fun strangersDontLearnSecretsAndChildrenAreNotApproached() {
        for (v in villages) {
            val byId = v.npcs.associateBy { it.id }
            val shady = setOf("Taschendieb", "Hehler", "Schmuggler", "Einbrecher", "Dunkler Alchemist", "Dunkler Magier", "Schwarzkäufer", "Wilderer", "Wegelagerer")
            (6..23).flatMap { VillageTown.of(v).staysAt(at(it)) }.map { it.who }.distinctBy { it.id }.forEach { w ->
                val n = byId.getValue(w.id)
                assertEquals(n.age >= 18, w.talk)
                n.secret?.let { s -> assertFalse(w.brief.contains(s) || w.about.any { s in it.second }) }
                if (n.role in shady && n.id != v.leaderId) assertFalse(n.role in w.brief || n.role in w.job)
            }
        }
    }

    @Test fun theNoticeBoardKeepsQuietAboutCrooks() {
        for (v in villages) VillageTown.of(v).notesAt("townhall").forEach { n -> assertFalse(n.title, listOf("Taschendieb", "Hehler", "Schmuggler", "Schwarzkäufer", "Unfreie").any { it in n.title }) }
    }

    @Test fun romanceIsForAdults() {
        for (v in villages) {
            val kids = v.npcs.filter { it.age < 18 }
            val names = kids.map { it.name }; val ids = kids.map { it.id }.toSet()
            v.npcs.forEach { n ->
                assertTrue(n.relations.none { it.kind in setOf("Schwarm", "Ex") && (n.id in ids || it.targetId in ids) })
                assertTrue(names.none { n.secret?.contains(it) == true })
            }
            assertTrue(v.quests.filter { it.secret }.none { q -> names.any { it in q.description } })
        }
        // A village saved before this rule is cleaned when it is loaded.
        val v = villages.first { it.npcs.any { n -> n.age < 18 } }
        val kid = v.npcs.first { it.age < 18 }; val grown = v.npcs.first { it.age >= 18 }
        val old = v.copy(npcs = v.npcs.map { if (it.id == grown.id) it.copy(secret = "Schwarm: ${kid.name}", relations = listOf(Relation(kid.id, "Schwarm"))) else it }, quests = v.quests + VQuest("Geheime Gefühle", grown.id, kid.name, secret = true))
        val clean = VillageGenerator.adultsOnly(old)
        assertNull(clean.npcs.first { it.id == grown.id }.secret)
        assertEquals("Nachbar", clean.npcs.first { it.id == grown.id }.relations.single().kind)
        assertTrue(clean.quests.none { it.secret && it.giverId == grown.id })
    }

    @Test fun everyTownOfYoursHasATownHall() {
        for (m in Life.MAPS) {
            val l = Build.layout(m); val hall = l.hall
            assertNotNull(m.id, hall)
            assertFalse(m.id, hall in l.buildings || hall == l.pip || hall in Build.houses(m, l.buildings.size, 99))
        }
    }

    @Test fun carmesinOnlyOpensToAdults() {
        assertFalse("carmesin" in Cities.ids(16)); assertTrue("carmesin" in Cities.ids(18))
    }

    @Test fun everyLandmarkIsOnTheMap() {
        val seen = (1L..60L).map { VillageGenerator.generate(it, Morality.NEUTRAL, populationOverride = 80) }
        assertTrue(seen.all { VillageGenerator.landmarkIndex(it.landmark) >= 0 && VillageTown.of(it).plan.places.any { p -> p.id == "landmark" } })
        assertEquals(-1, VillageGenerator.landmarkIndex(""))
    }
}
