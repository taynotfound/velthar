package app.velthar.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TownTest {
    @Test fun townsfolkSayTheSameToEveryoneAndPauseBetween() {
        val t = 8_000L * 1000
        val a = Town.speaking(t + 100)!!
        val b = Town.speaking(t + 5_000)!!
        assertEquals(a.first.id, b.first.id); assertEquals(a.second, b.second)
        assertNull(Town.speaking(t + 6_000))                               // a breath between two speakers
        assertNotEquals(a.first.id, Town.speaking(t + 8_000)!!.first.id)   // then the next one
        // Over time everyone gets a turn, and nobody says one line forever.
        val all = (0 until 200).mapNotNull { Town.speaking(it * 8_000L) }
        assertEquals(Town.FOLK.size, all.map { it.first.id }.toSet().size)
        assertTrue(all.filter { it.first.id == "marla" }.map { it.second }.toSet().size > 1)
    }

    @Test fun everyoneStandsAtARealPlace() {
        assertTrue(Town.FOLK.all { f -> Town.PLAN.places.any { it.id == f.place } })
        assertEquals("square", Town.place("nowhere").id)   // a place a newer server knows and this app doesn't
        assertEquals("square", Town.place(null).id)
        assertEquals("tavern", Town.place("tavern").id)
        assertTrue(Town.PLAN.places.all { Town.purpose(it.id).isNotBlank() })
        assertEquals(13, Town.PLAN.roads.size)             // every road joins two places that exist
    }

    @Test fun theCityGrowsWithItsPlayers() {
        assertEquals(listOf(0, 0, 1, 1), listOf(0, 19, 20, 500).map { Town.ring(it) })
        val sizes = Town.RINGS.indices.map { Town.city(it) }
        // Each ring keeps every place of the smaller city and adds its own; the map and the walls grow.
        assertEquals(listOf(7, 10), sizes.map { it.plan.places.size })
        assertTrue(sizes.zipWithNext().all { (a, b) -> b.w > a.w && b.h > a.h && a.plan.places.all { p -> b.plan.places.any { it.id == p.id } } })
        sizes.forEach { c ->
            assertTrue(c.plan.places.all { it.x in 0f..1f && it.y in 0f..1f })
            // Every open place stands inside the walls; only the way home lies outside the gate.
            assertTrue(c.plan.places.filter { it.id != "home" && it.id != "gate" }.all { it.x > c.left && it.x < c.right && it.y > c.top && it.y < c.bottom })
            assertTrue(c.plan.byId("home").y > c.bottom)
            // Every place can be reached from the gate.
            val seen = mutableSetOf("gate")
            repeat(c.plan.places.size) { c.plan.roads.forEach { (a, b) -> if (a.id in seen || b.id in seen) seen += listOf(a.id, b.id) } }
            assertEquals(c.plan.places.map { it.id }.toSet(), seen)
        }
    }

    @Test fun everyMapHasRoomForHousesAndEveryBuilding() {
        for (map in Life.MAPS) {
            val l = Build.layout(map)
            println("${map.id}: ${l.houses.size} spots, ${l.buildings.size} for buildings")
            assertEquals(map.id, Build.CATALOGUE.size, l.buildings.size)
            assertTrue(map.id + " " + l.houses.size, l.houses.size >= 16)
            // Nothing stands on a place or on another house.
            for ((x, y) in l.houses) assertTrue(map.places.none { Math.hypot(((it.x - x) * Build.W).toDouble(), ((it.y - y) * Build.H).toDouble()) < 90 })
            for (i in l.houses.indices) for (j in 0 until i) assertTrue(Math.hypot(((l.houses[i].first - l.houses[j].first) * Build.W).toDouble(), ((l.houses[i].second - l.houses[j].second) * Build.H).toDouble()) > 60)
            assertEquals(l, Build.layout(map))   // the same every time
        }
    }

    @Test fun housesKeepTheirSpotWhenTheTownGrows() {
        val map = Life.VELTHAR
        val three = Build.houses(map, 0, 3)
        assertEquals(4, three.size)                                // three houses and the free lot
        assertEquals(three.take(3), Build.houses(map, 0, 5).take(3))
        // A new building never takes a house's place among the first ones.
        assertEquals(three.take(3), Build.houses(map, 4, 3).take(3))
    }

    @Test fun whatYouBuildBecomesAPlaceCompanionsGoTo() {
        val before = Life.map("velthar").places.size
        Life.built = Build.places(listOf(app.velthar.data.Built("velthar", "bakery"), app.velthar.data.Built("velthar", "bath"), app.velthar.data.Built("halvern", "well")))
        try {
            val town = Life.map("velthar")
            assertEquals(before + 2, town.places.size)
            assertEquals(town.roads.size, Life.base("velthar").roads.size + 2)   // each joined to the town by a path
            assertTrue(town.places.any { it.id == "bakery" } && Life.map("halvern").places.any { it.id == "well" })
            assertEquals("home", town.home.id)
            // Someone sociable ends up in the new buildings sooner or later.
            val c = app.velthar.data.Character(id = "c1", name = "Lyra", traits = mapOf("extro" to 30))
            val seen = (0 until 600).map { Life.at(c, 1_700_000_000_000L + it * 3_600_000L).place.id }.toSet()
            assertTrue(seen.toString(), "bakery" in seen || "bath" in seen)
            assertEquals(null, Build.blueprint("castle"))
        } finally { Life.built = emptyMap() }
        assertEquals(before, Life.map("velthar").places.size)
    }

    @Test fun nightFallsInTheEveningAndLiftsInTheMorning() {
        assertEquals(1f, Town.night(2f), 0f)
        assertEquals(0.5f, Town.night(6.5f), 0.001f)
        assertEquals(0f, Town.night(12f), 0f)
        assertEquals(0.5f, Town.night(19f), 0.001f)
        assertEquals(1f, Town.night(23f), 0f)
    }
}
