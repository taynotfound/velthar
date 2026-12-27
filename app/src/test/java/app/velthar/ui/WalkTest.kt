package app.velthar.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.*
import org.junit.Test

class WalkTest {
    private val a = Offset(0f, 0f); private val b = Offset(400f, 0f); private val c = Offset(400f, 400f); private val d = Offset(0f, 400f)
    private val roads = listOf(a to b, b to c, c to d)

    @Test fun theWayFollowsTheRoads() {
        val way = Walker.route(Offset(0f, 10f), Offset(0f, 390f), roads)
        assertTrue("around, not through", b in way && c in way); assertEquals(Offset(0f, 390f), way.last())
        assertEquals("near: straight there", listOf(Offset(50f, 0f)), Walker.route(a, Offset(50f, 0f), roads))
        assertEquals("no way by road: straight there", listOf(Offset(900f, 900f)), Walker.route(a, Offset(900f, 900f), listOf(a to b, Offset(900f, 800f) to Offset(900f, 950f))))
    }
    @Test fun arrivingHappensOnceAndInTime() {
        val w = Walker().apply { at = a }; var there = 0
        w.go(d, roads, goal = "d", longest = 1.1f) { there++ }
        var t = 0f; while (w.moving && t < 5f) { w.step(0.05f, { false }, { it }); t += 0.05f }
        assertEquals(1, there); assertEquals(d, w.at); assertTrue("took $t s", t <= 1.3f); assertNull(w.goal)
        w.step(0.05f, { false }, { it }); assertEquals(1, there)
    }
    @Test fun theStickStopsAtWallsAndCancelsTheWay() {
        val w = Walker().apply { at = a }; var there = false
        w.go(b, roads) { there = true }; w.stick = Offset(1f, 0f)
        repeat(100) { w.step(0.05f, { it.x > 100f }, { it }) }
        assertTrue(w.at!!.x in 80f..100f); w.stick = Offset.Zero; w.step(0.05f, { false }, { it })
        assertFalse(there); assertFalse(w.moving)
    }
}
