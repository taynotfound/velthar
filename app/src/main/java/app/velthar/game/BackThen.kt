package app.velthar.game

import app.velthar.data.*
import java.util.Calendar

/** "A month ago today": a line from an old talk, so that you can pick it up again. Read from the chat itself; nothing is asked or sent. */
object BackThen {
    /** [at]: where in the chat it was said. */
    data class Moment(val at: Int, val message: ChatMessage, val since: String)

    private fun before(now: Long, field: Int, n: Int) = localDay(Calendar.getInstance().apply { timeInMillis = now; add(field, -n) }.timeInMillis)
    private fun days(now: Long) = listOf(before(now, Calendar.YEAR, 2) to tr("Heute vor zwei Jahren", "Two years ago today"), before(now, Calendar.YEAR, 1) to tr("Heute vor einem Jahr", "A year ago today"),
        before(now, Calendar.MONTH, 6) to tr("Heute vor einem halben Jahr", "Half a year ago today"), before(now, Calendar.MONTH, 3) to tr("Heute vor drei Monaten", "Three months ago today"),
        before(now, Calendar.MONTH, 1) to tr("Heute vor einem Monat", "A month ago today"), before(now, Calendar.DAY_OF_YEAR, 7) to tr("Heute vor einer Woche", "A week ago today"))

    /**
     * The oldest anniversary with something worth reading, until you have written today. [serious]: a day on which it was used
     * is left alone altogether, nobody wants to be reminded of that by a card.
     */
    fun of(messages: List<ChatMessage>, serious: (String) -> Boolean, now: Long = System.currentTimeMillis()): Moment? {
        val today = localDay(now); if (messages.none { it.role == "user" } || messages.any { it.role == "user" && localDay(it.time) == today }) return null
        return days(now).firstNotNullOfOrNull { (day, since) -> val that = messages.withIndex().filter { localDay(it.value.time) == day && it.value.role != "image" }
            if (that.none { it.value.role == "user" } || that.any { it.value.role == "user" && serious(it.value.text) }) null
            else that.filter { it.value.role == "assistant" && spoken(it.value.text).length in 25..260 }.maxByOrNull { (if (it.value.markedAt > 0) 1000 else 0) + (if (it.value.milestone != null) 500 else 0) + it.value.affection * 40 + spoken(it.value.text).length.coerceAtMost(140) }
                ?.let { Moment(it.index, it.value, since) } }
    }
    /** Only what was said, without *gestures*, unless there is nothing else. */
    fun spoken(t: String): String { val flat = { s: String -> s.replace(Regex("\\s+"), " ").trim() }; return flat(t.replace(Regex("\\*[^*]*\\*"), " ")).ifBlank { flat(t.replace("*", "")) } }
}
