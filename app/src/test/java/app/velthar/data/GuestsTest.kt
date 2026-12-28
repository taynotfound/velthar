package app.velthar.data

import org.junit.Assert.*
import org.junit.Test

class GuestsTest {
    private val monday = 20_815L   // 28 December 2026
    @Test fun aWeekIsAWeek() { assertEquals(7, Guests.daysLeft(monday)); assertEquals(1, Guests.daysLeft(monday + 6)); assertEquals(Guests.week(monday), Guests.week(monday + 6)); assertEquals(Guests.week(monday) + 1, Guests.week(monday + 7)) }
    @Test fun everyWeekSomebodyElse() {
        val seen = Guests.ALL.indices.map { Guests.on(monday + 7L * it, emptySet(), emptyList())!!.t.id }; assertEquals("everyone comes by once before anyone returns", Guests.ALL.size, seen.toSet().size)
        assertEquals(seen[0], Guests.on(monday + 6, emptySet(), emptyList())!!.t.id)
        assertNull("spoken to: nobody else this week", Guests.on(monday, setOf(Guests.weekKey(monday)), emptyList()))
        assertNotEquals("whoever stayed doesn't come again", seen[0], Guests.on(monday, setOf(Templates.unlockKey(seen[0])), emptyList())!!.t.id)
        assertNull(Guests.on(monday, Guests.ALL.map { Templates.unlockKey(it.t.id) }.toSet(), emptyList())) }
    @Test fun guestsAreWholePeople() { for (g in Guests.ALL) { val t = g.t; assertTrue(t.id, t.locked && t.pet != null && g.hello.startsWith("*") && t.categories.values.none { it.isBlank() } && t.look.isNotBlank())
        assertNotNull(t.id, app.velthar.ai.Portraits.forTemplate(t.id)); assertEquals("loves what they fear", emptyList<String>(), t.loves.filter { it in t.fears }) }
        assertEquals(Templates.COMPANIONS.size, Templates.COMPANIONS.map { it.id }.toSet().size); assertTrue(Templates.cameos("krone").none { it.guest }) }
}
