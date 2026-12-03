package app.velthar.ai

import app.velthar.data.WakeAlarm
import app.velthar.notify.Alarms
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class AlarmTest {
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = Calendar.getInstance().apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    @Test fun repeatingAlarmFindsNextPickedDay() {
        // 2026-12-03 is a Thursday
        val now = at(2026, 12, 3, 8, 0)
        val a = WakeAlarm(characterId = "c", hour = 7, minute = 30, days = setOf(Calendar.MONDAY, Calendar.FRIDAY))
        assertEquals(at(2026, 12, 4, 7, 30), Alarms.next(a, now))                 // Friday, not today (already past)
        assertEquals(at(2026, 12, 3, 9, 0), Alarms.next(a.copy(hour = 9, minute = 0, days = setOf(Calendar.THURSDAY)), now))  // later today
        assertEquals(at(2026, 12, 10, 7, 0), Alarms.next(a.copy(hour = 7, minute = 0, days = setOf(Calendar.THURSDAY)), now)) // next week
        assertNull(Alarms.next(a.copy(enabled = false), now))
    }

    @Test fun oneOffAlarmRingsOnceOnly() {
        val now = at(2026, 12, 3, 8, 0)
        assertEquals(at(2026, 12, 4, 6, 0), Alarms.onceAt(6, 0, now))   // passed today → tomorrow
        assertEquals(at(2026, 12, 3, 22, 15), Alarms.onceAt(22, 15, now))
        val a = WakeAlarm(characterId = "c", hour = 6, minute = 0, onceAt = Alarms.onceAt(6, 0, now))
        assertEquals(a.onceAt, Alarms.next(a, now))
        assertNull(Alarms.next(a, a.onceAt + 1))                         // after ringing: never again by itself
    }

    @Test fun parsesWakeUpLines() {
        val raw = "Hier sind drei:\n- *zieht die Decke weg* Aufstehen!\n- \"Guten Morgen, Schlafmütze.\"\n2) Raus aus den Federn, der Kaffee wird kalt.\n- x\n<thoughts>geheim</thoughts>"
        assertEquals(listOf("*zieht die Decke weg* Aufstehen!", "Guten Morgen, Schlafmütze.", "Raus aus den Federn, der Kaffee wird kalt."), Alarms.parseLines(raw))
        assertTrue(Alarms.parseLines("Ich kann das nicht.").isEmpty())
    }

    @Test fun preparedLinesRotateAndFallbackExists() {
        val c = app.velthar.data.Templates.companion("pim")!!.toCharacter()
        val a = WakeAlarm(characterId = c.id, hour = 7, minute = 0, lines = listOf("eins", "zwei", "drei"))
        assertEquals(setOf("eins", "zwei", "drei"), (0L..5L).map { Alarms.lineFor(a, c, "Tay", it) }.toSet())
        assertTrue(Alarms.lineFor(a.copy(lines = emptyList()), c, "Tay", 3).isNotBlank())
    }
}
