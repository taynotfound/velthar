package app.velthar.game

import app.velthar.data.Errand
import app.velthar.data.Profile
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ErrandsTest {
    private val now = Calendar.getInstance().apply { set(2026, Calendar.OCTOBER, 14, 11, 10, 0) }.timeInMillis
    private val day = 20_740L
    private val places = (1L..12L).map { VillageTown.of(VillageGenerator.generate(it * 77, Morality.NEUTRAL)) } + Cities.ids(18).map { Cities.of(it)!! }
    private val offers = places.flatMap { d -> d.staysAt(now).mapNotNull { s -> Errands.offer(d, s.who, now, day)?.let { d to it } } }

    @Test fun everyErrandCanBeDone() {
        assertEquals(setOf(Errand.BRING, Errand.ASK, Errand.FETCH), offers.map { it.second.kind }.toSet())
        for ((d, e) in offers) {
            var p = Errands.take(Profile(coins = 200, inventory = emptyList()), e, day)!!
            assertNull("one at a time", Errands.take(p, e, day))
            if (e.kind == Errand.FETCH) {
                assertNull(Errands.next(e, p)); assertTrue(d.staysAt(now).any { e.item in it.who.wares && it.who.id != e.giver })
                p = Shop.buy(p, e.item, "")!!
            }
            assertNull("not for strangers", Errands.step(p, "nobody", day))
            var steps = 0
            while (p.errand != null) {
                val who = Errands.next(p.errand!!, p)!!.first
                assertTrue("${d.name} $who", d.staysAt(now).any { it.who.id == who && it.who.talk })
                val s = Errands.step(p, who, day)!!; p = s.profile; assertTrue(s.reply.isNotBlank() && ++steps <= 2)
            }
            assertTrue("worth it", p.coins > 200); assertTrue("nothing left in the bag", e.item.isEmpty() || e.item !in p.bag)
            assertNull("once a week", Errands.take(p, e, day)); assertNotNull(Errands.take(p, e, day + 7))
        }
    }

    @Test fun threeADayAndGivingUp() {
        var p = Profile(coins = 500)
        offers.map { it.second }.filter { it.kind == Errand.BRING }.distinctBy { it.giver }.take(3).forEach { e -> p = Errands.step(Errands.take(p, e, day)!!, e.target, day)!!.profile }
        val more = offers.map { it.second }.first { it.kind == Errand.BRING && !Errands.helped(p, it.giver, day) }
        assertEquals(0, Errands.left(p, day)); assertNull(Errands.take(p, more, day))
        val q = Errands.take(p, more, day + 1)!!; assertTrue(more.item in q.bag)
        Errands.giveUp(q).let { assertNull(it.errand); assertTrue(more.item !in it.bag); assertEquals(p.coins, it.coins) }
    }
}
