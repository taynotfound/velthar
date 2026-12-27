package app.velthar.game

import app.velthar.data.*

/** The way an adventure has taken: every page knows where it plays, so the places in a row are the road. */
object Journey {
    /** A place on the road. [page]: the message you first came there with. */
    data class Stop(val where: Where, val page: Int)
    /** [stops]: every place once, in the order you came to them. [steps]: from which to which, also back again. */
    data class Road(val stops: List<Stop>, val steps: List<Pair<Int, Int>>, val now: Int)

    /** "Hafen, Pier 3" and "Hafen, vor der Laterne" are one place. */
    fun name(w: Where) = w.place.substringBefore(",").substringBefore(" (").substringBefore(" – ").trim().ifEmpty { w.place.trim() }
    private fun key(w: Where) = name(w).lowercase().replace(Regex("^(im|in|am|an|auf|vor|bei|beim|unter|der|die|das|dem|den|the|at|on)\\s+|^(in|an|auf|vor|bei|unter|at|on)\\s+(der|dem|den|die|das|the)\\s+"), "").replace(Regex("^(der|die|das|dem|den|the)\\s+"), "")

    fun of(s: Story): Road { val stops = mutableListOf<Stop>(); val steps = mutableListOf<Pair<Int, Int>>(); var at = -1
        s.messages.forEachIndexed { i, m -> val w = m.place?.takeIf { it.place.isNotBlank() } ?: return@forEachIndexed
            var k = stops.indexOfFirst { key(it.where) == key(w) }; if (k < 0) { stops += Stop(w, i); k = stops.lastIndex }
            if (at >= 0 && k != at && (at to k) !in steps) steps += at to k; at = k }
        return Road(stops, steps, at) }

    /** The message that brings you to a new place, for a heading over that page; not over the very first. */
    fun arrivals(s: Story): Map<ChatMessage, Where> { var last: String? = null; val out = java.util.IdentityHashMap<ChatMessage, Where>()
        s.messages.forEach { m -> val w = m.place?.takeIf { it.place.isNotBlank() } ?: return@forEach; if (last != null && key(w) != last) out[m] = w; last = key(w) }
        return out }

    /** In a talk: the reply with which you both arrive somewhere. After a goodbye the same place counts anew. */
    fun meetings(all: List<ChatMessage>): Map<ChatMessage, Where> { var last: String? = null; val out = java.util.IdentityHashMap<ChatMessage, Where>()
        all.filter { it.role == "assistant" }.forEach { m -> val w = m.place?.takeIf { it.place.isNotBlank() }; if (w != null && key(w) != last) out[m] = w; last = w?.let(::key) }
        return out }
    /** Somewhere the two of you have been: in a talk, or on the adventure called [story]. [id] and [at] lead back to the page. */
    data class Been(val where: Where, val time: Long, val id: String, val at: Int, val story: String? = null, val world: String = "velthar")
    /** Every place you shared with [c], the latest first, each once. */
    fun together(c: Character, chat: List<ChatMessage>, stories: List<Story>): List<Been> { val met = meetings(chat)
        val talks = chat.mapIndexedNotNull { i, m -> met[m]?.let { Been(it, m.time, c.id, i, world = Life.mapOf(c).id) } }
        val roads = stories.filter { c.id in it.companionIds }.flatMap { s -> of(s).stops.map { Been(it.where, s.messages[it.page].time, s.id, it.page, s.title, s.worldId) } }
        return (talks + roads).sortedByDescending { it.time }.distinctBy { key(it.where) } }

    /** The last [n] places when the way got long; the steps between them stay. */
    fun last(r: Road, n: Int): Road { if (r.stops.size <= n) return r; val keep = r.stops.indices.sortedByDescending { if (it == r.now) Int.MAX_VALUE else it }.take(n).sorted(); val to = keep.withIndex().associate { it.value to it.index }
        return Road(keep.map { r.stops[it] }, r.steps.mapNotNull { (a, b) -> (to[a] ?: return@mapNotNull null) to (to[b] ?: return@mapNotNull null) }, to.getValue(r.now)) }
}
