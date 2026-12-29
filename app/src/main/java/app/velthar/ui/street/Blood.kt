package app.velthar.ui.street

import app.velthar.game.Wounds
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * What bleeding looks like among toy figures (game/Wounds.kt). One mesh lies in the skin of the face; the other one holds the pool,
 * twenty drops and what comes out of the belly, each on a bone of its own, so that they fall, bounce, climb or circle ([bones]).
 */
internal object Blood {
    private const val DROPS = 20; private const val FIRST = 1; private const val HEART = 21; private const val GUTS = 22; private const val EXTRA = 23
    val COUNT = Wounds.Look.entries.size * 2
    fun skin(l: Wounds.Look) = l.ordinal * 2
    fun free(l: Wounds.Look) = l.ordinal * 2 + 1
    fun mesh(i: Int): FloatArray = Wounds.Look.entries[i / 2].let { if (i % 2 == 0) face(it) else loose(it) }

    private fun p(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z)
    private val RED = p(0.72f, 0.05f, 0.07f); private val DARK = p(0.24f, 0.012f, 0.025f); private val PINK = p(1f, 0.42f, 0.58f); private val ROSE = p(0.98f, 0.62f, 0.72f); private val JAM = p(0.80f, 0.07f, 0.13f); private val WHITE = p(0.95f, 0.93f, 0.88f); private val BLACK = p(0.03f, 0.03f, 0.04f)
    private val SWEETS = listOf(p(0.95f, 0.25f, 0.25f), p(0.98f, 0.70f, 0.15f), p(0.30f, 0.80f, 0.35f), p(0.25f, 0.60f, 0.98f), p(0.80f, 0.40f, 0.95f))
    private fun hash(a: Int, b: Int) = Math.floorMod(a * 73856093 xor b * 19349663, 1000) / 1000f

    // ---- in the skin
    private fun face(l: Wounds.Look): FloatArray { val out = ArrayList<Float>(); fun on(c: FloatArray, mat: Float = Mat.PAINTED, lift: Float = 0.007f, f: (Float, Float) -> Float) = Marks.drawn(out, c, mat, lift, f)
        /** A trickle: it wanders a little and ends in a drop. */
        fun run(x: Float, y: Float, x0: Float, top: Float, low: Float, w: Float): Float { val u = ((top - y) / (top - low)); val mid = x0 + sin(y * 21f + x0 * 40f) * 0.012f; return min(if (u in 0f..1f) abs(x - mid) - w * (0.75f + 0.25f * sin(y * 33f)) else 9f, hypot(x - x0 - sin(low * 21f + x0 * 40f) * 0.012f, (y - low) * 0.8f) - w * 1.7f) }
        when (l) {
            Wounds.Look.CUTE -> { on(PINK) { x, y -> min(run(x, y, 0.20f, 1.86f, 1.76f, 0.013f), run(x, y, 0.045f, 1.44f, 1.33f, 0.013f)) }
                // A plaster on the cheek, with a heart.
                val a = 0.5f; fun turn(x: Float, y: Float) = ((x + 0.29f) * cos(a) + (y - 1.475f) * sin(a)) to (-(x + 0.29f) * sin(a) + (y - 1.475f) * cos(a))
                on(p(0.96f, 0.80f, 0.60f), lift = 0.013f) { x, y -> val (u, v) = turn(x, y); hypot(max(abs(u) - 0.095f, 0f), max(abs(v) - 0.022f, 0f)) - 0.026f }; on(PINK, lift = 0.017f) { x, y -> val (u, v) = turn(x, y); min(min(hypot(u - 0.011f, v - 0.007f) - 0.0135f, hypot(u + 0.011f, v - 0.007f) - 0.0135f), abs(u) + abs(v + 0.004f) - 0.021f) }
                on(ROSE) { x, y -> hypot(x - 0.31f, (y - 1.47f) * 1.4f) - 0.042f } }
            Wounds.Look.ABSURD -> { on(JAM, lift = 0.012f) { x, y -> min(1.84f + sin(x * 26f) * 0.035f - y, (0..4).minOf { i -> val q = -0.34f + i * 0.17f; run(x, y, q, 1.88f, 1.72f - hash(i, 5) * 0.26f, 0.020f) }) }; on(p(0.98f, 0.82f, 0.45f), lift = 0.016f) { x, y -> (0..13).minOf { i -> hypot(x + 0.38f - hash(i, 1) * 0.76f, (y - 1.80f - hash(i, 2) * 0.09f) * 0.7f) - 0.0065f } } }
            Wounds.Look.HORROR -> { on(DARK) { x, y -> val a = abs(x); (0..2).minOf { i -> run(a, y, 0.165f + i * 0.045f, 1.57f, 1.40f - hash(i, if (x > 0) 7 else 9) * 0.16f, 0.011f) } }; on(DARK) { x, y -> min(hypot(abs(x) - 0.205f, (y - 1.60f) * 0.85f) - 0.093f, (0..2).minOf { i -> run(x, y, -0.09f + i * 0.085f, 1.40f, 1.33f - hash(i, 3) * 0.07f, 0.012f) }) } }
            // Every cell of a grid is there or not.
            Wounds.Look.ODD -> for ((n, c) in listOf(RED, BLACK).withIndex()) on(c, if (n == 0) Mat.GLOW else Mat.PAINTED, 0.008f + n * 0.004f) { x, y -> val g = 0.048f; val i = floor(x / g).toInt(); val j = floor(y / g).toInt(); val far = (x + 0.10f) / 0.5f; if (hash(i, j + n * 50) < far * (if (n == 0) 0.85f else 0.45f)) max(abs(x / g - i - 0.5f), abs(y / g - j - 0.5f)) * g - g * 0.44f else 9f } }
        return out.toFloatArray() }

    // ---- everything that moves by itself
    private class Heap(val out: ArrayList<Float> = ArrayList()) { var bone = 0f
        fun put(p: FloatArray, n: FloatArray, c: FloatArray, mat: Float) { out += listOf(p[0], p[1], p[2], n[0], n[1], n[2], c[0], c[1], c[2], bone, 255f, mat) }
        fun shape(c: FloatArray, mat: Float, n: Int, m: Int, at: (Float, Float) -> FloatArray, mid: FloatArray) { fun v(i: Int, j: Int) = at(i.toFloat() / n, j.toFloat() / m)
            for (i in 0 until n) for (j in 0 until m) { val a = v(i, j); val b = v(i + 1, j); val d = v(i + 1, j + 1); val e = v(i, j + 1); for (q in listOf(a, b, d, a, d, e)) put(q, Marks.unit(p(q[0] - mid[0], q[1] - mid[1], q[2] - mid[2])), c, mat) } }
        fun ball(x: Float, y: Float, z: Float, r: Float, c: FloatArray, mat: Float = Mat.PAINTED, ry: Float = r, rz: Float = r, n: Int = 8) = shape(c, mat, n, n, { u, v -> val a = u * PI.toFloat(); val b = v * Mesh.TAU; p(x + sin(a) * sin(b) * r, y + cos(a) * ry, z + sin(a) * cos(b) * rz) }, p(x, y, z))
        fun box(x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, c: FloatArray, mat: Float = Mat.PAINTED) { for (axis in 0..2) for (s in listOf(-1f, 1f)) { val u = (axis + 1) % 3; val v = (axis + 2) % 3; val r = p(rx, ry, rz); val o = p(x, y, z); fun q(a: Float, b: Float) = FloatArray(3).also { it[axis] = o[axis] + s * r[axis]; it[u] = o[u] + a * r[u]; it[v] = o[v] + b * r[v] }
            val n = FloatArray(3).also { it[axis] = s }
            val f = listOf(q(-1f, -1f), q(1f, -1f), q(1f, 1f), q(-1f, -1f), q(1f, 1f), q(-1f, 1f)); for (w in if (s > 0) f else f.reversed()) put(w, n, c, mat) } }
        /** The heart of playing cards, [r] wide, puffed up. */
        fun heart(x: Float, y: Float, z: Float, r: Float, c: FloatArray, mat: Float = Mat.PAINTED, thick: Float = 0.45f, n: Int = 5) = shape(c, mat, n, n * 2 + 2, { u, v -> val t = v * Mesh.TAU; val a = u * PI.toFloat(); val k = sin(a); val s = sin(t); p(x + 16 * s * s * s / 16f * r * k, y + (13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)) / 16f * r * k, z + cos(a) * r * thick) }, p(x, y - 0.1f * r, z))
        /** A flat puddle whose edge is [r] of the way round. */
        fun pool(c: FloatArray, h: Float, mat: Float = Mat.PAINTED, n: Int = 36, r: (Float) -> FloatArray) { val up = p(0f, 1f, 0f); for (i in 0 until n) { val a = r(i * Mesh.TAU / n); val b = r((i + 1) * Mesh.TAU / n); put(p(0f, h, 0f), up, c, mat); put(p(b[0], h, b[1]), up, c, mat); put(p(a[0], h, a[1]), up, c, mat); val l = Marks.unit(p(a[0], 0.3f, a[1])); for (q in listOf(p(a[0], h, a[1]), p(b[0], h, b[1]), p(b[0] * 1.03f, 0f, b[1] * 1.03f), p(a[0], h, a[1]), p(b[0] * 1.03f, 0f, b[1] * 1.03f), p(a[0] * 1.03f, 0f, a[1] * 1.03f))) put(q, l, c, mat) } }
        fun hose(pts: List<FloatArray>, r: Float, c: FloatArray, n: Int = 7) { for (i in 0 until pts.size - 1) { val a = pts[i]; val b = pts[i + 1]; val m = Marks.Made(bone); m.rod(a, b, r, r, c, Mat.PAINTED, n = n); out += m.out; ball(b[0], b[1], b[2], r * 1.12f, c, n = 5) } } }
    /** The belly of the fattest: what hangs in front of it is in front of everybody. */
    private val front by lazy { listOf("ranger", "rogue", "mage", "engineer", "knight").maxOf { Marks.body(it, 0f, 0.72f) } }

    private fun loose(l: Wounds.Look): FloatArray { val h = Heap()
        val wavy = { k: Float, s: Int -> { a: Float -> val r = k * (1f + 0.16f * sin(a * 3 + s) + 0.10f * sin(a * 5 + s * 2) + 0.05f * sin(a * 9)); floatArrayOf(cos(a) * r, sin(a) * r) } }
        val card = { k: Float -> { a: Float -> val s = sin(a); floatArrayOf(s * s * s * k, -(13 * cos(a) - 5 * cos(2 * a) - 2 * cos(3 * a) - cos(4 * a)) / 16f * k) } }
        when (l) {
            Wounds.Look.CUTE -> { h.pool(PINK, 0.012f, r = card(0.78f)); h.pool(ROSE, 0.018f, r = card(0.55f)) }
            Wounds.Look.ABSURD -> { h.pool(JAM, 0.02f, r = wavy(0.74f, 1)); for (i in 0..15) { val a = hash(i, 11) * Mesh.TAU; val r = 0.15f + hash(i, 12) * 0.45f; h.ball(cos(a) * r, 0.022f, sin(a) * r, 0.013f, p(0.98f, 0.82f, 0.45f), n = 3) } }
            Wounds.Look.HORROR -> { h.pool(DARK, 0.012f, r = wavy(0.86f, 4)); for (i in 0..4) { val a = 0.5f + i * 1.25f; val r = 0.50f + hash(i, 4) * 0.17f; val k = 0.055f + hash(i, 8) * 0.03f; val x = cos(a) * r; val z = sin(a) * r; h.ball(x, 0.02f, z, k, WHITE, n = 7); h.ball(x * 0.985f, 0.02f + k * 0.62f, z + k * 0.60f, k * 0.52f, p(0.62f, 0.10f, 0.08f), n = 6); h.ball(x * 0.98f, 0.02f + k * 0.78f, z + k * 0.80f, k * 0.33f, BLACK, n = 5) } }
            Wounds.Look.ODD -> for (i in -5..5) for (j in -5..5) if (hypot(i.toFloat(), j.toFloat()) < 3.2f + hash(i + 9, j + 9) * 2.6f) h.box(i * 0.145f, 0.008f + hash(i, j) * 0.03f, j * 0.145f, 0.066f, 0.012f + hash(j, i) * 0.03f, 0.066f, if ((i + j) % 2 == 0) RED else BLACK, if (hash(i + 3, j) > 0.8f) Mat.GLOW else Mat.PAINTED) }
        for (i in 0 until DROPS) { h.bone = (FIRST + i).toFloat(); val k = 0.75f + hash(i, 21) * 0.5f; when (l) {
            Wounds.Look.CUTE -> h.heart(0f, 0f, 0f, 0.052f * k, if (i % 3 == 0) ROSE else if (i % 3 == 1) PINK else p(0.93f, 0.20f, 0.36f), n = 4)
            // Little bears of jelly.
            Wounds.Look.ABSURD -> { val c = SWEETS[i % SWEETS.size]; val r = 0.040f * k; h.ball(0f, 0f, 0f, r, c, ry = r * 1.2f, n = 5); h.ball(0f, r * 1.75f, 0f, r * 0.78f, c, n = 5); for (s in listOf(-1f, 1f)) { h.ball(s * r * 0.55f, r * 2.45f, 0f, r * 0.33f, c, n = 3); h.ball(s * r * 0.95f, r * 0.35f, r * 0.4f, r * 0.38f, c, n = 3); h.ball(s * r * 0.55f, -r * 1.1f, r * 0.45f, r * 0.45f, c, n = 3) } }
            Wounds.Look.HORROR -> { h.ball(0f, 0f, 0f, 0.021f * k, DARK, ry = 0.075f * k, n = 5); h.ball(0f, 0.055f * k, 0f, 0.028f * k, DARK, n = 5) }
            Wounds.Look.ODD -> h.box(0f, 0f, 0f, 0.034f * k, 0.034f * k, 0.034f * k, if (i % 4 == 0) WHITE else if (i % 4 == 1) BLACK else RED, if (i % 4 == 2) Mat.GLOW else Mat.PAINTED) } }
        h.bone = HEART.toFloat(); val c = when (l) { Wounds.Look.CUTE -> PINK; Wounds.Look.ABSURD -> JAM; Wounds.Look.HORROR -> p(0.42f, 0.03f, 0.05f); Wounds.Look.ODD -> BLACK }
        if (l == Wounds.Look.CUTE) { h.heart(0f, 0f, 0f, 0.15f, c, thick = 0.5f, n = 9); for (s in listOf(-1f, 1f)) { h.ball(s * 0.045f, 0.03f, 0.073f, 0.014f, BLACK); h.ball(s * 0.085f, -0.005f, 0.060f, 0.016f, ROSE, n = 6) }; h.ball(0f, 0f, 0.078f, 0.016f, p(0.75f, 0.12f, 0.25f), ry = 0.009f, n = 6) }
        else if (l == Wounds.Look.ODD) { for (i in 0..2) for (j in 0..2) for (k in 0..2) h.box((i - 1) * 0.072f, (j - 1) * 0.072f, (k - 1) * 0.072f, 0.032f, 0.032f, 0.032f, if ((i + j + k) % 2 == 0) BLACK else RED, if ((i + j + k) % 2 == 0) Mat.PAINTED else Mat.GLOW) }
        else { h.ball(0f, 0f, 0f, 0.115f, c, ry = 0.135f, rz = 0.095f, n = 12); h.ball(0.055f, 0.07f, 0f, 0.075f, c, n = 10); h.hose(listOf(p(-0.02f, 0.10f, 0f), p(-0.045f, 0.19f, 0f), p(-0.10f, 0.23f, -0.01f)), 0.030f, p(0.62f, 0.12f, 0.14f)); h.hose(listOf(p(0.05f, 0.12f, 0f), p(0.07f, 0.21f, 0f)), 0.024f, p(0.30f, 0.16f, 0.42f)) }
        // Out of the belly: loops of gut, of sausages, of ribbon, of boxes.
        h.bone = GUTS.toFloat(); val z = front + 0.045f; val loop = List(25) { i -> val t = i / 24f; p(sin(t * 15f) * (0.15f + 0.05f * t), 0.74f - t * 0.63f + cos(t * 30f) * 0.035f, z + 0.05f * sin(t * 9f) + t * 0.10f) }
        when (l) { Wounds.Look.CUTE -> { h.hose(loop, 0.028f, ROSE); h.heart(loop.last()[0], loop.last()[1], loop.last()[2] + 0.03f, 0.075f, PINK) }
            Wounds.Look.ABSURD -> { for (i in 0 until loop.size - 3 step 3) { val a = loop[i]; val b = loop[i + 3]; val m = FloatArray(3) { (a[it] + b[it]) / 2 }; val made = Marks.Made(GUTS.toFloat()); val s = p(0.72f, 0.33f, 0.20f); made.rod(FloatArray(3) { a[it] + (m[it] - a[it]) * 0.25f }, FloatArray(3) { b[it] + (m[it] - b[it]) * 0.25f }, 0.046f, 0.046f, s, Mat.PAINTED); h.out += made.out; for (e in listOf(a, b)) h.ball(e[0] + (m[0] - e[0]) * 0.25f, e[1] + (m[1] - e[1]) * 0.25f, e[2] + (m[2] - e[2]) * 0.25f, 0.045f, s, n = 6); h.ball(b[0], b[1], b[2], 0.013f, WHITE, n = 5) } }
            Wounds.Look.HORROR -> { h.ball(0f, 0.75f, front - 0.02f, 0.16f, DARK, rz = 0.05f, ry = 0.085f, n = 12); h.hose(loop, 0.040f, p(0.55f, 0.17f, 0.18f)) }
            Wounds.Look.ODD -> for ((i, q) in loop.withIndex()) if (i % 2 == 0) h.box(q[0], q[1], q[2], 0.036f, 0.036f, 0.036f, if (i % 4 == 0) RED else BLACK, if (i % 8 == 0) Mat.GLOW else Mat.PAINTED) }
        h.bone = EXTRA.toFloat(); when (l) {
            // A duck on the pool.
            Wounds.Look.ABSURD -> { val y = p(1f, 0.83f, 0.10f); h.ball(0f, 0.055f, 0f, 0.085f, y, ry = 0.062f, rz = 0.12f, n = 10); h.ball(0f, 0.155f, 0.065f, 0.060f, y, n = 10); h.ball(0f, 0.145f, 0.13f, 0.030f, p(0.98f, 0.45f, 0.08f), ry = 0.013f, n = 6); for (s in listOf(-1f, 1f)) h.ball(s * 0.035f, 0.17f, 0.112f, 0.010f, BLACK, n = 5); h.ball(0f, 0.085f, -0.12f, 0.030f, y, n = 6) }
            // Fingers feel their way out of the dark.
            Wounds.Look.HORROR -> for (i in 0..3) { val x = (i - 1.5f) * 0.052f; val t = 0.17f - abs(i - 1.4f) * 0.022f; h.hose(listOf(p(x, -0.06f, 0f), p(x * 1.1f, t * 0.6f, 0.015f), p(x * 1.15f, t, 0.055f)), 0.019f, DARK, n = 5) }
            Wounds.Look.CUTE -> h.heart(0f, 0.10f, 0f, 0.07f, WHITE)
            Wounds.Look.ODD -> { val r = 0.20f; for (i in 0 until 3) { val a = i * Mesh.TAU / 3; val b = a + Mesh.TAU / 3; val m = Marks.Made(EXTRA.toFloat()); m.rod(p(sin(a) * r, cos(a) * r, 0f), p(sin(b) * r, cos(b) * r, 0f), 0.013f, 0.013f, RED, Mat.GLOW); h.out += m.out }; h.ball(0f, 0f, 0f, 0.058f, WHITE, n = 10); h.ball(0f, 0f, 0.045f, 0.026f, BLACK) } }
        return h.out.toFloatArray() }

    /** Where everything is after [t] seconds, given how the figure itself stands ([body]: [Figures.bones]). */
    fun bones(w: Wounds.Wound, body: FloatArray, t: Float, seed: Float): FloatArray { val out = FloatArray(Figures.BONES * 12)
        fun at(i: Int, x: Float, y: Float, z: Float, s: Float, turn: Float = 0f, sy: Float = s) { val o = i * 12; val c = cos(turn); val n = sin(turn); out[o] = c * s; out[o + 2] = n * s; out[o + 3] = x; out[o + 5] = sy; out[o + 7] = y; out[o + 8] = -n * s; out[o + 10] = c * s; out[o + 11] = z }
        fun on(bone: Int, x: Float, y: Float, z: Float) = FloatArray(3) { r -> val o = bone * 12 + r * 4; body[o] * x + body[o + 1] * y + body[o + 2] * z + body[o + 3] }
        val size = when (w.level) { 1 -> 0.45f; 2 -> 0.8f; else -> 1f }; val breath = 1f + 0.02f * sin(t * 1.7f); at(0, 0f, 0.004f, 0.05f, size * breath, sy = 1f)
        val chin = on(27, 0f, 1.32f, 0.36f); val crown = on(27, 0f, 2.0f, 0f); val many = if (w.level == 1) 7 else DROPS
        for (i in 0 until DROPS) { val b = FIRST + i; if (i >= many) { at(b, 0f, -1f, 0f, 0f); continue }; val a = hash(i, 31); val q = hash(i, 32); val go = i / many.toFloat() + a * 0.05f
            when (w.look) {
                // They sail down like petals and melt away.
                Wounds.Look.CUTE -> { val u = (t * 0.26f + go) % 1f; val side = (a - 0.5f) * 0.55f; at(b, chin[0] + side + sin(t * 1.9f + i) * 0.07f, chin[1] + 0.12f - u * (chin[1] + 0.06f), chin[2] + 0.10f + q * 0.24f, min(1f, u * 8f) * min(1f, (1f - u) * 5f), sin(t * 1.3f + i) * 0.7f) }
                Wounds.Look.ABSURD -> { val u = (t * 0.62f + go) % 1f; val far = 0.18f + q * 0.62f; val dir = i * 2.4f + seed; at(b, crown[0] + cos(dir) * far * u, max(0.05f, crown[1] - 0.05f + 2.0f * u - 3.95f * u * u), crown[2] + sin(dir) * far * u, min(1f, u * 7f), t * 3f + i) }
                // The wrong way: out of the pool, up to the face.
                Wounds.Look.HORROR -> { val u = (t * 0.15f + go) % 1f; val e = u * u; val x = (a - 0.5f) * 0.9f; val z = 0.42f + q * 0.35f; at(b, x + (chin[0] + (a - 0.5f) * 0.35f - x) * e, u * (chin[1] + 0.10f), z + (chin[2] + 0.05f - z) * e, min(1f, u * 6f) * min(1f, (1f - u) * 6f), sy = min(1f, u * 6f) * (0.8f + 0.5f * u) * min(1f, (1f - u) * 6f)) }
                Wounds.Look.ODD -> { val ring = i % 3; val n = floor(t * 1.6f + ring * 0.33f); val f = ((t * 1.6f + ring * 0.33f) % 1f).let { v -> v * v * v }; val dir = (i / 3 + (n + f) * (if (ring == 1) -0.5f else 0.5f)) * Mesh.TAU / (many / 3 + 1); val r = 0.62f + ring * 0.09f; at(b, cos(dir) * r, 0.45f + ring * 0.55f + 0.05f * sin(t + i), sin(dir) * r, 1f, f * PI.toFloat() / 2) } } }
        if (w.level < 3) { at(HEART, 0f, -1f, 0f, 0f); at(GUTS, 0f, -1f, 0f, 0f) } else { val beat = ((t * 1.25f) % 1f).let { max(0f, 1f - abs(it - 0.10f) * 9f) + 0.6f * max(0f, 1f - abs(it - 0.32f) * 9f) }; val c = on(3, 0.20f, 1.0f, front + 0.06f); at(HEART, c[0], c[1] + 0.012f * sin(t * 2f), c[2], 0.92f + 0.16f * beat, 0.15f * sin(t * 0.7f)); body.copyInto(out, GUTS * 12, 12, 24) }
        when (w.look) { Wounds.Look.ABSURD -> at(EXTRA, cos(t * 0.35f) * 0.50f * size, 0.012f + 0.006f * sin(t * 3f), 0.05f + sin(t * 0.35f) * 0.50f * size, 0.6f + 0.4f * size, -t * 0.35f); Wounds.Look.HORROR -> at(EXTRA, -0.40f * size, 0.10f * sin(t * 0.8f) - 0.03f, 0.05f + 0.52f * size, if (w.level == 1) 0f else 1f, -0.3f); Wounds.Look.CUTE -> at(EXTRA, crown[0] + 0.30f, crown[1] + 0.10f + 0.05f * sin(t * 2f), crown[2], 0.8f + 0.2f * abs(sin(t * 2.4f)), sin(t) * 0.5f); else -> at(EXTRA, crown[0], crown[1] + 0.34f + 0.04f * sin(t), crown[2], if (w.level == 1) 0.7f else 1f, sin(t * 0.6f) * 0.5f) }
        return out }
}
