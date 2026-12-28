package app.velthar.game

import app.velthar.data.*

/** "Previously": the way back into an adventure after a break, from what you did yourself. Read from its pages, no AI needed. */
object Recap {
    const val AWAY = 12 * 3_600_000L; private const val MOMENTS = 3
    /** One of your moves that mattered. [page]: where it stands; [end]: how the dice fell, if they did. */
    data class Moment(val page: Int, val place: String, val did: String, val end: Checks.End?)
    /** [last]: the words the tale stopped at. [open]: the question that is still waiting. */
    data class Told(val moments: List<Moment>, val last: String, val open: String)

    fun due(s: Story, now: Long = System.currentTimeMillis()) = now - s.lastPlayed > AWAY && s.ending == null && Endings.turns(s) >= 2

    /** The same for an adventure with friends: due when your own last line is long ago and the tale has gone on or waits for you. */
    fun due(msgs: List<app.velthar.ai.Multiplayer.Msg>, me: String, now: Long = System.currentTimeMillis()): Boolean { val mine = msgs.lastOrNull { it.role == "player" && it.from == me } ?: return false
        return now - mine.at > AWAY && msgs.count { it.role == "narrator" && !it.removed } >= 2 }

    fun of(s: Story): Told { val m = s.messages; val end = m.indexOfLast { it.role == "assistant" }
        val moves = m.indices.filter { it < end && m[it].role == "user" && StoryBook.move(m[it]) != null }
        // The weighty ones, spread over the way: of two in a row only the heavier.
        val picked = mutableListOf<Int>()
        for (i in moves.dropLast(1).filter { Echoes.weight(s, it) > 0 }.sortedByDescending { Echoes.weight(s, it) }) if (picked.size < MOMENTS - 1 && picked.none { kotlin.math.abs(it - i) <= 2 }) picked += i
        moves.lastOrNull()?.let { picked += it }
        return Told(picked.sorted().map { i -> Moment(i, m.take(i).lastOrNull { it.place != null }?.place?.let { Journey.name(it).replaceFirstChar { c -> c.uppercase() } }.orEmpty(), short(StoryBook.move(m[i])!!), m[i].roll?.let(Checks::end)) },
            closing(m.getOrNull(end)?.text.orEmpty()), s.state.threads.lastOrNull { it.isNotBlank() }?.trim().orEmpty()) }

    private fun flat(t: String) = t.replace("*", "").replace(Regex("\\s+"), " ").trim()
    private fun short(t: String): String { val f = flat(t); return if (f.length <= 130) f else f.take(130).substringBeforeLast(' ').trimEnd(',', ';', ':') + " …" }
    /** Whole sentences from the end of the last page, as many as fit. */
    fun closing(page: String, most: Int = 240): String { val all = flat(page).split(Regex("(?<=[.!?…][»“”\"«]?)\\s+(?=[^\\p{Ll}])")).filter { it.isNotEmpty() }; var out = ""
        for (x in all.asReversed()) { if (out.isNotEmpty() && out.length + x.length + 1 > most) break; out = if (out.isEmpty()) x else "$x $out" }
        return if (out.length <= most + 80) out else "… " + out.takeLast(most).substringAfter(' ') }
}
