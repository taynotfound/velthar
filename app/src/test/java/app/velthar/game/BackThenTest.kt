package app.velthar.game

import app.velthar.data.ChatMessage
import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

class BackThenTest {
    private val now = Calendar.getInstance().apply { set(2026, 11, 28, 12, 0, 0) }.timeInMillis
    private fun ago(field: Int, n: Int) = Calendar.getInstance().apply { timeInMillis = now; add(field, -n) }.timeInMillis
    private fun day(t: Long, said: String, told: String) = listOf(ChatMessage("user", said, time = t), ChatMessage("assistant", told, time = t + 1))
    private val long = "*nickt* Dann stelle ich eine zweite Tasse hin, für alle Fälle."
    private fun of(m: List<ChatMessage>) = BackThen.of(m, { it == "🔴" }, now)

    @Test fun theOldestDayComesFirst() { val m = day(ago(Calendar.YEAR, 1), "Hallo", long) + day(ago(Calendar.DAY_OF_YEAR, 7), "Na", "Und noch ein langer Satz von letzter Woche."); val b = of(m)!!
        assertEquals(1, b.at); assertEquals("Dann stelle ich eine zweite Tasse hin, für alle Fälle.", BackThen.spoken(b.message.text)); assertEquals(3, of(m.drop(0).map { if (it.time < ago(Calendar.MONTH, 2)) it.copy(time = it.time - 5 * 86_400_000L) else it })!!.at) }
    @Test fun notOnOtherDaysAndNotOnceYouWrote() { assertNull(of(day(ago(Calendar.DAY_OF_YEAR, 8), "Hallo", long))); assertNull(of(emptyList())); assertNull(of(day(ago(Calendar.MONTH, 1), "Hallo", long) + ChatMessage("user", "Da bin ich.", time = now - 1000))) }
    @Test fun aHardDayIsLeftAlone() { val t = ago(Calendar.MONTH, 1); assertNull(of(day(t, "Hallo", long) + day(t + 10, "🔴", "Wir hören sofort auf. Ich bin da, solange du willst."))); assertNull("too short", of(day(t, "Hallo", "Hm."))) }
}
