package app.velthar.game

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FeastsTest {
    private val villages = Morality.entries.flatMap { m -> (1L..8L).map { VillageGenerator.generate(it * 77, m) } }
    private val places = villages.map { VillageTown.of(it) } + Cities.ids(18).mapNotNull { Cities.of(it) }
    private fun at(day: LocalDate, hour: Int) = day.atTime(hour, 10).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val first = LocalDate.of(2027, 1, 1)
    @Test fun everyPlaceCelebratesOnceAWeek() {
        assertTrue(places.count { it.square != null } >= villages.size)
        for (d in places.filter { it.square != null }) { val days = (0L until 364).filter { d.feastOn(first.plusDays(it)) != null }; assertEquals(d.name, 52, days.size); assertTrue(days.zipWithNext().all { (a, b) -> b - a == 7L })
            val kinds = days.mapNotNull { d.feastOn(first.plusDays(it)) }.toSet(); assertTrue("${d.name} $kinds", if (d.worldId == "neonia" || d.worldId == "aschezeit") kinds.size == 1 else kinds.size >= 5 && Feast.SPARKS !in kinds) }
        for (d in places.filter { it.villageId != null }) for (x in 0L until 364) { val day = first.plusDays(x); val f = d.feastOn(day) ?: continue; assertFalse(f == Feast.BLOSSOM && day.monthValue !in 3..5); assertFalse(f == Feast.EMBERS && day.monthValue !in listOf(11, 12, 1, 2)) }
        assertTrue((0L until 7).count { x -> villages.any { VillageTown.of(it).feastOn(first.plusDays(x)) != null } } >= 5)   // not all on the same day
    }
    @Test fun peopleComeAndNobodyIsLost() {
        for (d in places.filter { it.square != null }) { val day = (0L..6).map { first.plusDays(it) }.first { d.feastOn(it) != null }
            for (h in listOf(11, 15, 20)) { val on = d.staysAt(at(day, h)); val off = d.staysAt(at(day.plusDays(1), h)); val n = on.count { it.site == d.square }
                assertEquals(d.name, on.size, on.map { it.who.id }.toSet().size); assertTrue("${d.name} $h: $n of ${on.size}", n >= 2 && (d.villageId == null || n * 10 >= on.size * 4)); assertTrue(on.all { it.doing.isNotBlank() }); assertTrue(off.isNotEmpty())
                if (d.villageId != null) assertTrue(d.name, on.any { it.site == "gate" || it.site == "market" || it.site == "tavern" }) }
            assertNull(d.feast(at(day, 3))); assertNull(d.feast(at(day.plusDays(1), 15))) }
    }
    /** Your own towns celebrate too, and it is part of the day plan: chats, meetings and the map all agree. */
    @Test fun yourTownCelebratesInTheDayPlan() {
        val folk = (1..12).map { app.velthar.data.Character(id = "c$it", name = "C$it") }
        for (m in Life.MAPS) { val people = folk.map { it.copy(homeWorld = m.id) }
            val days = (0L until 56).map { first.plusDays(it) }.filter { Life.feast(m, at(it, 18)) != null }; assertEquals(m.id, 8, days.size)
            val on = people.map { Life.at(it, at(days[0], 18)) }; val come = on.filter { "gefeiert" in it.doingPrompt }
            assertTrue("${m.id} ${come.size}", come.size >= 3); assertTrue(come.all { it.place.id == Life.square(m).id && it.doing.isNotBlank() })
            assertNull(Life.feast(m, at(days[0], 3))); assertTrue(people.none { "gefeiert" in Life.at(it, at(days[0].plusDays(1), 18)).doingPrompt })
            people.forEach { c -> assertEquals(Life.at(c, at(days[0], 18)), Life.at(c, at(days[0], 18))); assertTrue(Life.plan(c, at(days[0], 9)).isNotEmpty()) } }
    }
}
