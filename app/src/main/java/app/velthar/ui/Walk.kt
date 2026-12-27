package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.velthar.data.tr
import kotlin.math.abs
import kotlin.math.hypot

/*
 * Walking (CONCEPT.md 4e): you are a figure in the town. Tap the ground, a door or someone, and you go there along the
 * roads; the stick walks freely. Positions are in dp of the town, so nothing here depends on the screen.
 */

/** Where you are in one town, and where you are going. Kept by the view model, so you step out of a house where you went in. */
@Stable
class Walker {
    var at by mutableStateOf<Offset?>(null)
    /** Which way you last looked in third person. */
    var yaw: Float? = null
    var moving by mutableStateOf(false)
    /** The stick: which way, and how far it is pushed (0..1). */
    var stick by mutableStateOf(Offset.Zero)
    /** True when the last step went to the left. */
    var left by mutableStateOf(false)
    private var way: List<Offset> = emptyList()
    private var speed = SPEED
    private var then: (() -> Unit)? = null
    var goal: String? = null; private set
    val idle get() = way.isEmpty() && then == null

    /** Go to [to] along [roads]; [then] happens on arrival. [longest]: no way takes longer than this many seconds. */
    fun go(to: Offset, roads: List<Pair<Offset, Offset>>, goal: String? = null, longest: Float = 2.4f, then: (() -> Unit)? = null) {
        val from = at ?: to.also { at = it }
        way = route(from, to, roads)
        val length = way.fold(from to 0f) { (p, sum), q -> q to sum + dist(p, q) }.second
        speed = maxOf(SPEED, length / longest); this.goal = goal; this.then = then; moving = true
    }
    fun stop() { way = emptyList(); then = null; goal = null; moving = stick != Offset.Zero }

    /** One step of [dt] seconds. [blocked]: what the stick cannot walk through. */
    fun step(dt: Float, blocked: (Offset) -> Boolean, keep: (Offset) -> Offset) {
        val here = at ?: return
        if (stick != Offset.Zero) {
            way = emptyList(); then = null; goal = null; moving = true
            val v = stick * (SPEED * dt)
            // Along a wall you slide instead of sticking to it.
            val next = listOf(here + v, here + Offset(v.x, 0f), here + Offset(0f, v.y)).firstOrNull { !blocked(it) || blocked(here) } ?: here
            if (abs(v.x) > 0.01f) left = v.x < 0
            at = keep(next); return
        }
        var rest = speed * dt; var p = here
        while (rest > 0f && way.isNotEmpty()) {
            val q = way.first(); val d = dist(p, q)
            if (abs(q.x - p.x) > 1f) left = q.x < p.x
            if (d <= rest) { p = q; rest -= d; way = way.drop(1) } else { p += (q - p) * (rest / d); rest = 0f }
        }
        at = p
        if (way.isEmpty()) { moving = false; goal = null; val t = then; then = null; t?.invoke() }
    }

    companion object {
        const val SPEED = 170f   // dp a second

        fun dist(a: Offset, b: Offset) = hypot(a.x - b.x, a.y - b.y)
        private fun onto(p: Offset, a: Offset, b: Offset): Offset {
            val v = b - a; val k = (((p.x - a.x) * v.x + (p.y - a.y) * v.y) / (v.x * v.x + v.y * v.y).coerceAtLeast(1e-3f)).coerceIn(0f, 1f)
            return a + v * k
        }

        /** The way from [from] to [to]: across the grass when it is near, else to the nearest road, along the roads, and off again. */
        fun route(from: Offset, to: Offset, roads: List<Pair<Offset, Offset>>): List<Offset> {
            if (roads.isEmpty() || dist(from, to) < 120f) return listOf(to)
            val i = roads.indices.minBy { dist(from, onto(from, roads[it].first, roads[it].second)) }
            val j = roads.indices.minBy { dist(to, onto(to, roads[it].first, roads[it].second)) }
            val on = onto(from, roads[i].first, roads[i].second); val off = onto(to, roads[j].first, roads[j].second)
            if (i == j) return listOf(on, off, to)
            // Dijkstra over the crossings; towns have a few dozen roads at most.
            val best = mutableMapOf(roads[i].first to dist(on, roads[i].first), roads[i].second to dist(on, roads[i].second))
            val before = mutableMapOf<Offset, Offset>(); val done = mutableSetOf<Offset>()
            while (true) {
                val n = best.keys.filter { it !in done }.minByOrNull { best.getValue(it) } ?: break
                done += n
                for ((a, b) in roads) {
                    val m = if (a == n) b else if (b == n) a else continue
                    val d = best.getValue(n) + dist(n, m)
                    if (d < (best[m] ?: Float.MAX_VALUE)) { best[m] = d; before[m] = n }
                }
            }
            val last = listOf(roads[j].first, roads[j].second).filter { it in best }.minByOrNull { best.getValue(it) + dist(it, off) } ?: return listOf(to)
            val nodes = generateSequence(last) { before[it] }.toList().asReversed()
            return listOf(on) + nodes + off + to
        }
    }
}

/** A thumb stick for walking. */
@Composable
fun WalkStick(walker: Walker, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    var knob by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(walker) { onDispose { walker.stick = Offset.Zero } }
    Box(modifier.size(104.dp).semantics { contentDescription = tr("Steuerkreuz zum Laufen", "Stick for walking") }
        .background(cs.surface.copy(alpha = 0.45f), CircleShape).border(1.5.dp, cs.primary.copy(alpha = 0.5f), CircleShape)
        .pointerInput(walker) {
            awaitEachGesture {
                val down = awaitFirstDown(); down.consume()
                val r = size.width / 2f
                fun push(p: Offset) { val v = (p - Offset(r, r)) / r; val len = v.getDistance(); val o = if (len > 1f) v / len else v; knob = o; walker.stick = if (o.getDistance() < 0.15f) Offset.Zero else o; if (walker.stick != Offset.Zero) walker.moving = true }
                push(down.position)
                try { while (true) { val e = awaitPointerEvent(); val c = e.changes.firstOrNull { it.id == down.id } ?: break; c.consume(); if (!c.pressed) break; push(c.position) } }
                finally { knob = Offset.Zero; walker.stick = Offset.Zero }
            }
        }.drawBehind {
            val r = size.width / 2
            for (i in 0..3) { val a = i * 1.5708f; drawCircle(cs.primary.copy(alpha = 0.55f), r * 0.05f, center + Offset(kotlin.math.cos(a), kotlin.math.sin(a)) * (r * 0.8f)) }
            drawCircle(cs.primary.copy(alpha = 0.25f), r * 0.44f, center + knob * (r * 0.5f)); drawCircle(cs.primary, r * 0.36f, center + knob * (r * 0.5f))
        }, contentAlignment = Alignment.Center) {}
}
