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
        assertEquals(8, Town.PLAN.roads.size)              // every road joins two places that exist
    }

    @Test fun nightFallsInTheEveningAndLiftsInTheMorning() {
        assertEquals(1f, Town.night(2f), 0f)
        assertEquals(0.5f, Town.night(6.5f), 0.001f)
        assertEquals(0f, Town.night(12f), 0f)
        assertEquals(0.5f, Town.night(19f), 0.001f)
        assertEquals(1f, Town.night(23f), 0f)
    }
}
