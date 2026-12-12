package app.velthar.ui

import app.velthar.data.Character
import app.velthar.game.Build
import app.velthar.game.Life
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTownTest {
    private val map = Life.base(Life.VELTHAR.id)
    private fun c(id: String) = Character(id = id, name = "$id Test")

    @Test fun everyoneStandsAtASiteThatIsOnTheMap() {
        val people = listOf(c("a"), c("b"), c("d"))
        val market = map.places.first { it.id == "market" }
        val spots = listOf(Spot(people[0], null, "", null), Spot(people[1], map.home, "", null), Spot(people[2], market, "", null))
        val town = HomeTown(map, people, spots, Build.houses(map, 0, people.size))
        val ids = town.sites().map { it.id }
        assertEquals(ids.size, ids.toSet().size)                         // no two sites share an id
        assertEquals(HomeTown.ME, town.siteOf(0))                        // in a chat with you: in your house
        assertEquals(HomeTown.HOUSE + "b", town.siteOf(1))               // at home: at their own door
        assertEquals("market", town.siteOf(2))
        people.indices.forEach { assertTrue(town.siteOf(it) in ids) }
        assertTrue(HomeTown.LOT in ids && map.home.id !in ids)           // one free lot; "home" on the map is your house
        assertEquals(listOf(1), town.at(HomeTown.HOUSE + "b"))
        assertEquals(1, town.sites().count { it.lit && it.id.startsWith(HomeTown.HOUSE) })   // only who is at home has a light on
    }

    @Test fun whoHasNoHouseStaysWithYouAndAFullTownHasNoLot() {
        val a = c("a")
        val town = HomeTown(map, listOf(a), listOf(Spot(a, map.home, "", null)), emptyList())
        assertEquals(HomeTown.ME, town.siteOf(0))
        assertNull(town.lot)
        assertTrue(town.sites().none { it.id == HomeTown.LOT || it.id.startsWith(HomeTown.HOUSE) })
    }

    @Test fun aHouseIsBuiltTheWayThePlayerChose() {
        assertEquals(Look.HUT, houseLook("velthar", c("a").copy(house = "HUT")))
        assertEquals(Look.HUT, houseLook("aschezeit", c("a")))                                             // not chosen: as their world builds
        assertEquals(houseLook("velthar", c("a")), houseLook("velthar", c("a").copy(house = "PALACE")))   // a style this version doesn't know
    }

    @Test fun everyPlaceOfEveryWorldHasAModelAndARoomOfItsOwn() {
        // A place that falls through to the plain stone house or the plain chamber was forgotten in lookOf/roomOf.
        val homes = setOf("home", "flat", "shelter")
        (Life.MAPS.flatMap { it.places } + Build.CATALOGUE.map { it.place(0f, 0f) }).filter { it.id !in homes }.forEach { p ->
            val look = lookOf(p)
            assertTrue("${p.id} has no model", look != Look.STONE && look != Look.COTTAGE)
            assertTrue("${p.id} has no room", roomOf(p.id, look) != Room.CHAMBER)
        }
    }
}
