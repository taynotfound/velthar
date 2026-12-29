package app.velthar.ui.street

import app.velthar.data.items
import app.velthar.game.BodyMod
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Tattoos, scars, rings and metal arms. What lies in the skin is cut out of the skin itself: the triangles of the model, a hair's
 * breadth further out, clipped along the drawing, so that it moves with the face or the arm. Rings and patches hang on the head.
 */
internal object Marks {
    private val FACE = listOf(BodyMod.FACE_INK, BodyMod.RUNES, BodyMod.WARPAINT, BodyMod.SCAR, BodyMod.STITCHES, BodyMod.BRAND, BodyMod.CIRCUIT)
    private val HUNG = listOf(BodyMod.EARRINGS, BodyMod.NOSE_RING, BodyMod.LIP_RING, BodyMod.BROW_RING, BodyMod.BUMPS, BodyMod.EYEPATCH)
    /** Bodies with bare skin at the arms, and all there are. */
    private val BARE = listOf("ranger", "rogue", "mage"); private val BODIES = listOf("ranger", "rogue", "mage", "engineer", "knight")
    /** What is worn out of the bag; [fitted] follows the body, the rest is the same for everybody. */
    enum class Kit(val fitted: Boolean = false) { SWORD, DAGGER, AXE, BOW, SPEAR, STAFF, SHIELD, CHAIN(true), GLOVES(true), BOOTS(true) }
    private val LOOSE = Kit.entries.filter { !it.fitted }; private val FITTED = Kit.entries.filter { it.fitted }
    private val SKIN_END = FACE.size + HUNG.size + BARE.size + BODIES.size; private val LOOSE_END = SKIN_END + LOOSE.size
    val COUNT = LOOSE_END + FITTED.size * BODIES.size
    private fun has(s: String, r: String) = Regex(r, RegexOption.IGNORE_CASE).containsMatchIn(s)
    /** What of [c]'s gear is to be seen on them; helmets, hats and armour go through the clothes ([wornOf]). */
    fun kit(c: app.velthar.data.Character): Set<Kit> = app.velthar.game.Gear.on(c, if (c.isPlayer) c.gear.values.toList() else c.items).mapNotNull { (s, i) -> when (s) {
        app.velthar.game.Gear.Slot.WEAPON -> when { has(i, "bogen|armbrust|\\bbow|crossbow") -> Kit.BOW; has(i, "axt|\\baxe|beil|hatchet|hammer|keule|mace|club") -> Kit.AXE; has(i, "speer|lanze|hellebarde|spear|halberd|lance") -> Kit.SPEAR; has(i, "stab\\b|stecken|staff|wand\\b") -> Kit.STAFF; has(i, "dolch|messer|dagger|knife") -> Kit.DAGGER; else -> Kit.SWORD }
        app.velthar.game.Gear.Slot.SHIELD -> Kit.SHIELD; app.velthar.game.Gear.Slot.HANDS -> Kit.GLOVES; app.velthar.game.Gear.Slot.FEET -> Kit.BOOTS
        app.velthar.game.Gear.Slot.JEWEL -> if (has(i, "\\bring\\b|\\w+ring\\b|arm|bracelet")) null else Kit.CHAIN; else -> null } }.toSet()
    /** The meshes for [mods] on somebody with this [body]; [face]: is there a human one to see? */
    fun of(mods: Set<BodyMod>, kit: Set<Kit>, body: String, face: Boolean): List<Int> { val b = if (body == "gown") "mage" else body; return (if (face) FACE.indices.filter { FACE[it] in mods } + HUNG.indices.filter { HUNG[it] in mods }.map { it + FACE.size } else emptyList()) +
        listOfNotNull(BARE.indexOf(b).takeIf { it >= 0 && BodyMod.ARM_INK in mods }?.let { it + FACE.size + HUNG.size }, BODIES.indexOf(b).takeIf { it >= 0 && BodyMod.METAL_ARM in mods }?.let { it + FACE.size + HUNG.size + BARE.size }) +
        LOOSE.indices.filter { LOOSE[it] in kit }.map { it + SKIN_END } + (BODIES.indexOf(b).takeIf { it >= 0 }?.let { n -> FITTED.indices.filter { FITTED[it] in kit && !(body == "gown" && FITTED[it] == Kit.BOOTS) }.map { LOOSE_END + it * BODIES.size + n } }.orEmpty()) }
    fun mesh(i: Int): FloatArray { var k = i; if (i >= LOOSE_END) return (i - LOOSE_END).let { fitted(FITTED[it / BODIES.size], BODIES[it % BODIES.size]) }; if (i >= SKIN_END) return loose(LOOSE[i - SKIN_END]); if (k < FACE.size) return face(FACE[k]); k -= FACE.size; if (k < HUNG.size) return hung(HUNG[k]); k -= HUNG.size; return if (k < BARE.size) arms(BARE[k]) else metal(BODIES[k - BARE.size]) }

    // ---- cut out of the skin
    private const val S = Mesh.STRIDE
    private class V(val a: FloatArray, val d: Float)
    /** [inside] is below 0 within the drawing and grows about as fast as the distance. */
    private fun cut(part: String, takes: (Float) -> Boolean, out: ArrayList<Float>, r: Float, g: Float, b: Float, mat: Float, lift: Float = 0.0045f, where: (FloatArray, Int) -> Boolean = { _, _ -> true }, inside: (Float, Float, Float) -> Float) { val n = Figures.part(part); val m = Figures.mesh(n); val t = Figures.index(n)
        fun v(a: FloatArray) = V(a, inside(a[0], a[1], a[2]))
        fun mid(p: V, q: V, u: Float = 0.5f): V { val near = if (u < 0.5f) p.a else q.a; val a = FloatArray(S) { if (it < 9) p.a[it] + (q.a[it] - p.a[it]) * u else near[it] }; return v(a) }
        fun put(p: V) { val a = p.a; val l = sqrt(a[3] * a[3] + a[4] * a[4] + a[5] * a[5]).coerceAtLeast(1e-5f); for (k in 0..2) out += a[k] + a[k + 3] / l * lift; for (k in 3..5) out += a[k] / l; out += r; out += g; out += b; out += a[9]; out += a[10]; out += mat }
        fun tri(p: V, q: V, w: V, deep: Int) { val e = max(max(len(p, q), len(q, w)), len(w, p)); val low = min(p.d, min(q.d, w.d)); val high = max(p.d, max(q.d, w.d)); if (low > e) return
            if (high > -e && e > 0.02f && deep < 9) { // halve the longest side
                if (len(p, q) >= e) { val c = mid(p, q); tri(p, c, w, deep + 1); tri(c, q, w, deep + 1) } else if (len(q, w) >= e) { val c = mid(q, w); tri(p, q, c, deep + 1); tri(p, c, w, deep + 1) } else { val c = mid(w, p); tri(p, q, c, deep + 1); tri(c, q, w, deep + 1) }; return }
            if (low >= 0f) return; val poly = ArrayList<V>(); val c = listOf(p, q, w); for (i in 0..2) { val x = c[i]; val y = c[(i + 1) % 3]; if (x.d < 0f) poly += x; if ((x.d < 0f) != (y.d < 0f)) poly += mid(x, y, x.d / (x.d - y.d)) }
            for (i in 1 until poly.size - 1) { put(poly[0]); put(poly[i]); put(poly[i + 1]) } }
        for (k in t.indices step 3) { val o = IntArray(3) { (t[k + it].toInt() and 0xFFFF) * S }; if (o.all { takes(m[it + 11]) && where(m, it) }) { val c = o.map { v(m.copyOfRange(it, it + S)) }; tri(c[0], c[1], c[2], 0) } } }
    private fun len(p: V, q: V) = sqrt((p.a[0] - q.a[0]).let { it * it } + (p.a[1] - q.a[1]).let { it * it } + (p.a[2] - q.a[2]).let { it * it })
    /** The distance to a line from one point to the next, minus its half width; it thins out towards the ends when [thin]. */
    private fun line(x: Float, y: Float, w: Float, vararg q: Float, thin: Boolean = false): Float { var best = 9f; val n = q.size / 2 - 1; for (i in 0 until n) { val ax = q[i * 2]; val ay = q[i * 2 + 1]; val dx = q[i * 2 + 2] - ax; val dy = q[i * 2 + 3] - ay; val u = (((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
        val k = if (thin) sin(((i + u) / n).coerceIn(0.06f, 0.94f) * PI.toFloat()) else 1f; best = min(best, hypot(x - ax - dx * u, y - ay - dy * u) - w * k) }; return best }
    private fun curl(cx: Float, cy: Float, r: Float, from: Float, to: Float, grow: Float = 0f) = FloatArray(26) { val u = (it / 2) / 12f; val a = from + (to - from) * u; val q = r * (1f + grow * u); if (it % 2 == 0) cx + cos(a) * q else cy + sin(a) * q }
    private val skin = { m: Float -> m == Mat.SKIN }; private val front = { m: FloatArray, o: Int -> m[o + 2] > -0.3f }

    private fun face(b: BodyMod): FloatArray { val out = ArrayList<Float>(); fun on(r: Float, g: Float, bl: Float, mat: Float = Mat.PAINTED, lift: Float = 0.0045f, f: (Float, Float) -> Float) = cut("rogue:head", skin, out, r, g, bl, mat, lift, front) { x, y, z -> if (z < 0.05f) 9f else f(x, y) }
        when (b) {
            // One side only: a hook round the eye, a wave over the cheek, a thorn on the brow.
            BodyMod.FACE_INK -> { val low = curl(0.255f, 1.455f, 0.022f, 0.6f, 6.6f, 1.9f); val high = curl(0.255f, 1.822f, 0.018f, 2.6f, 8.2f, 1.9f); on(0.10f, 0.13f, 0.20f) { x, y -> min(min(line(x, y, 0.0125f, *low), line(x, y, 0.0125f, *high)), min(min(line(x, y, 0.013f, 0.31f, 1.475f, 0.385f, 1.53f, 0.415f, 1.62f, 0.40f, 1.71f, thin = true), line(x, y, 0.010f, 0.15f, 1.42f, 0.235f, 1.37f, 0.33f, 1.39f, thin = true)), min(hypot(x - 0.205f, y - 1.522f) - 0.012f, hypot(x - 0.17f, y - 1.505f) - 0.009f))) } }
            BodyMod.RUNES -> on(0.45f, 0.95f, 1.0f, Mat.GLOW) { x, y -> val a = abs(x); min(min(line(x, y, 0.011f, 0f, 1.755f, 0f, 1.865f), line(a, y, 0.011f, 0f, 1.835f, 0.05f, 1.795f)), min(min(line(a, y, 0.011f, 0.29f, 1.51f, 0.29f, 1.38f), line(a, y, 0.011f, 0.29f, 1.455f, 0.345f, 1.495f)), line(a, y, 0.011f, 0.29f, 1.41f, 0.345f, 1.45f))) }
            BodyMod.WARPAINT -> on(0.66f, 0.13f, 0.11f) { x, y -> val a = abs(x); min(line(a, y, 0.024f, 0.10f, 1.485f, 0.43f, 1.515f, thin = true), line(a, y, 0.018f, 0.15f, 1.425f, 0.41f, 1.45f, thin = true)) }
            BodyMod.SCAR -> { on(0.93f, 0.60f, 0.54f) { x, y -> line(x, y, 0.015f, -0.13f, 1.86f, -0.20f, 1.76f, -0.255f, 1.62f, -0.285f, 1.50f, -0.36f, 1.38f, thin = true) }; on(0.72f, 0.36f, 0.33f, lift = 0.0065f) { x, y -> min(min(line(x, y, 0.005f, -0.335f, 1.475f, -0.265f, 1.445f), line(x, y, 0.005f, -0.36f, 1.43f, -0.295f, 1.395f)), line(x, y, 0.005f, -0.19f, 1.84f, -0.12f, 1.79f)) } }
            // Grim: a red seam from the corners of the mouth to the ears, and thread across it.
            BodyMod.STITCHES -> { on(0.56f, 0.10f, 0.12f) { x, y -> line(abs(x), y, 0.009f, 0.125f, 1.41f, 0.22f, 1.425f, 0.33f, 1.47f, 0.43f, 1.54f, thin = true) }; on(0.12f, 0.09f, 0.10f, lift = 0.007f) { x, y -> val a = abs(x); (0..4).minOf { i -> val u = 0.16f + i * 0.058f; val h = 1.41f + (u - 0.12f) * (u - 0.12f) * 1.35f; line(a, y, 0.0055f, u - 0.012f, h + 0.036f, u + 0.012f, h - 0.03f) } } }
            BodyMod.BRAND -> on(0.50f, 0.17f, 0.12f) { x, y -> val a = x + 0.33f; val o = y - 1.44f; min(abs(hypot(a, o) - 0.062f) - 0.0095f, min(line(a, o, 0.0085f, 0f, -0.05f, 0f, 0.05f), line(abs(a), o, 0.0085f, 0f, 0.012f, 0.04f, -0.026f))) }
            else -> on(0.35f, 1.0f, 0.75f, Mat.GLOW) { x, y -> min(min(line(x, y, 0.008f, 0.50f, 1.70f, 0.40f, 1.70f, 0.33f, 1.81f, 0.20f, 1.81f), line(x, y, 0.008f, 0.50f, 1.63f, 0.37f, 1.63f, 0.31f, 1.53f, 0.31f, 1.43f)), min(hypot(x - 0.19f, y - 1.81f) - 0.019f, hypot(x - 0.31f, y - 1.42f) - 0.019f)) } }
        return out.toFloatArray() }

    /** Bands and points on whatever skin the sleeves leave free, down to the fingers. */
    private fun arms(body: String): FloatArray { val out = ArrayList<Float>(); cut("$body:body", skin, out, 0.10f, 0.13f, 0.20f, Mat.PAINTED, where = { m, o -> abs(m[o]) > 0.44f && m[o + 1] > 0.9f }) { x, y, z -> val a = abs(x); val r = kotlin.math.atan2(y - 1.1f, z); val wave = sin(r * 5f) * 0.012f
        min(min(abs(a - 0.555f - wave) - 0.009f, abs(a - 0.595f - wave) - 0.005f), min(abs(a - 0.905f) - 0.006f, abs(a - 0.94f - abs(sin(r * 3f)) * 0.016f) - 0.006f)) }; return out.toFloatArray() }
    /** The left forearm and hand in steel, with rings of brass at the joints. */
    private fun metal(body: String): FloatArray { val out = ArrayList<Float>(); val arm = { m: FloatArray, o: Int -> m[o] > 0.44f && m[o + 1] > 0.9f }; cut("$body:body", { true }, out, 0.60f, 0.63f, 0.68f, Mat.IRON, 0.011f, arm) { x, _, _ -> 0.50f - x }
        cut("$body:body", { true }, out, 0.86f, 0.64f, 0.27f, Mat.GOLD, 0.018f, arm) { x, _, _ -> min(abs(x - 0.515f) - 0.013f, abs(x - 0.775f) - 0.012f) }; return out.toFloatArray() }

    // ---- out of the bag
    private const val HIPS = 1f; private const val CHEST = 3f; private const val FORE_L = 5f
    internal class Made(val bone: Float) { val out = ArrayList<Float>()
        private fun put(p: FloatArray, n: FloatArray, c: FloatArray, mat: Float) { out += listOf(p[0], p[1], p[2], n[0], n[1], n[2], c[0], c[1], c[2], bone, 255f, mat) }
        /** A rod from [a] to [b], [r] thick at one end and [q] at the other; [flat] squeezes it into a blade across [side]. */
        fun rod(a: FloatArray, b: FloatArray, r: Float, q: Float, c: FloatArray, mat: Float, flat: Float = 1f, side: FloatArray = floatArrayOf(0f, 0f, 1f), n: Int = 8) { val d = unit(FloatArray(3) { b[it] - a[it] }); val u = unit(cross(d, side)); val v = cross(u, d)
            fun at(e: Int, i: Int): Pair<FloatArray, FloatArray> { val t = i * Mesh.TAU / n; val k = if (e == 0) r else q; val o = if (e == 0) a else b; val x = cos(t); val y = sin(t); return FloatArray(3) { o[it] + (u[it] * x + v[it] * y * flat) * k } to unit(FloatArray(3) { u[it] * x * flat + v[it] * y }) }
            for (i in 0 until n) { val p = at(0, i); val s = at(0, i + 1); val w = at(1, i + 1); val z = at(1, i); for (g in listOf(p, s, w, p, w, z)) put(g.first, g.second, c, mat); val back = FloatArray(3) { -d[it] }; put(a, back, c, mat); put(p.first, back, c, mat); put(s.first, back, c, mat); put(b, d, c, mat); put(z.first, d, c, mat); put(w.first, d, c, mat) } }
        /** A thin plate of corners round a middle, thick by [t] along [n]. */
        fun plate(mid: FloatArray, n: FloatArray, t: Float, c: FloatArray, mat: Float, rim: List<FloatArray>, bulge: Float = 0f) { fun off(p: FloatArray, k: Float) = FloatArray(3) { p[it] + n[it] * k }
            val back = FloatArray(3) { -n[it] }
            for (i in rim.indices) { val p = rim[i]; val q = rim[(i + 1) % rim.size]; put(off(mid, t + bulge), n, c, mat); put(off(p, t), unit(FloatArray(3) { n[it] + (p[it] - mid[it]) * bulge * 8 }), c, mat); put(off(q, t), unit(FloatArray(3) { n[it] + (q[it] - mid[it]) * bulge * 8 }), c, mat); put(off(mid, -t), back, c, mat); put(off(p, -t), back, c, mat); put(off(q, -t), back, c, mat)
                val o = unit(FloatArray(3) { (p[it] + q[it]) / 2 - mid[it] }); for (g in listOf(off(p, t), off(q, t), off(q, -t), off(p, t), off(q, -t), off(p, -t))) put(g, o, c, mat) } } }
    /** A drawing on the skin of the face, for [Blood]. */
    internal fun drawn(out: ArrayList<Float>, c: FloatArray, mat: Float, lift: Float, f: (Float, Float) -> Float) = cut("rogue:head", skin, out, c[0], c[1], c[2], mat, lift, front) { x, y, z -> if (z < 0.05f) 9f else f(x, y) }
    /** How far the front of a [body] reaches at ([x], [y]). */
    internal fun body(body: String, x: Float, y: Float): Float { val n = Figures.part("$body:body"); return hit(Figures.mesh(n), Figures.index(n), 2, x, y, false) }
    internal fun unit(v: FloatArray): FloatArray { val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-6f); return FloatArray(3) { v[it] / l } }
    private fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    private fun p(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z)
    private val STEEL = p(0.72f, 0.75f, 0.80f); private val BRASS = p(0.88f, 0.66f, 0.28f); private val HIDE = p(0.36f, 0.22f, 0.13f); private val WOOD = p(0.45f, 0.29f, 0.17f)
    /** Blades hang at the left hip, long things across the back, the shield sits on the left forearm. */
    private fun loose(k: Kit): FloatArray { val along = { a: FloatArray, b: FloatArray, t: Float -> FloatArray(3) { a[it] + (b[it] - a[it]) * t } }
        return when (k) {
            Kit.SWORD, Kit.DAGGER -> Made(HIPS).apply { val s = k == Kit.SWORD; val top = p(0.43f, 0.80f, 0.30f); val end = if (s) p(0.47f, 0.13f, -0.55f) else p(0.45f, 0.47f, -0.11f); val x = p(1f, 0f, 0f); val from = along(top, end, if (s) 0.24f else 0.42f)
                rod(top, from, 0.026f, 0.026f, HIDE, Mat.PAINTED); rod(along(top, end, if (s) -0.03f else -0.05f), top, 0.030f, 0.036f, BRASS, Mat.GOLD); val d = unit(FloatArray(3) { end[it] - top[it] }); val w = cross(d, x); val g = if (s) 0.13f else 0.075f
                rod(FloatArray(3) { from[it] - w[it] * g }, FloatArray(3) { from[it] + w[it] * g }, 0.022f, 0.022f, BRASS, Mat.GOLD, side = x); rod(from, end, if (s) 0.062f else 0.050f, if (s) 0.040f else 0.030f, HIDE, Mat.PAINTED, 0.42f, w); rod(along(from, end, 0.93f), along(from, end, 1.04f), if (s) 0.047f else 0.036f, 0.014f, BRASS, Mat.GOLD, 0.45f, w) }.out
            Kit.AXE -> Made(CHEST).apply { val a = p(-0.40f, 0.42f, -0.47f); val b = p(0.66f, 1.40f, -0.53f); rod(a, b, 0.027f, 0.027f, WOOD, Mat.PAINTED); val c = along(a, b, 0.92f); val d = unit(FloatArray(3) { b[it] - a[it] }); val n = p(0f, 0f, -1f); val o = cross(d, n)
                fun q(u: Float, v: Float) = FloatArray(3) { c[it] + d[it] * u + o[it] * v }
                for (s in listOf(1f, -1f)) plate(q(0f, s * 0.13f), n, 0.018f, STEEL, Mat.IRON, listOf(q(0.05f, s * 0.02f), q(0.10f, s * 0.14f), q(0.17f, s * 0.24f), q(0.06f, s * 0.285f), q(-0.06f, s * 0.285f), q(-0.17f, s * 0.24f), q(-0.10f, s * 0.14f), q(-0.05f, s * 0.02f))); rod(q(-0.06f, 0f), q(0.08f, 0f), 0.045f, 0.045f, BRASS, Mat.GOLD) }.out
            Kit.BOW -> Made(CHEST).apply { val n = 12; fun q(i: Int): FloatArray { val t = i / n.toFloat() * 2 - 1; val u = t * 0.78f; val v = 0.30f * (1 - t * t) - 0.12f; val c = 0.70f; return p(0.10f + u * c + v * c, 0.92f + u * c - v * c, -0.50f) }
                for (i in 0 until n) rod(q(i), q(i + 1), 0.018f + 0.014f * (1 - abs(i - n / 2f) / (n / 2f)), 0.018f + 0.014f * (1 - abs(i + 1 - n / 2f) / (n / 2f)), WOOD, Mat.PAINTED); rod(q(0), q(n), 0.005f, 0.005f, p(0.86f, 0.82f, 0.72f), Mat.PAINTED); rod(along(q(5), q(6), 0f), along(q(6), q(7), 1f), 0.040f, 0.040f, HIDE, Mat.PAINTED) }.out
            Kit.SPEAR, Kit.STAFF -> Made(CHEST).apply { val a = p(-0.44f, 0.16f, -0.50f); val b = p(0.80f, 1.86f, -0.52f); rod(a, b, 0.026f, 0.026f, WOOD, Mat.PAINTED); val d = unit(FloatArray(3) { b[it] - a[it] }); fun t(v: Float) = FloatArray(3) { b[it] + d[it] * v }
                if (k == Kit.SPEAR) { rod(t(-0.03f), t(0.05f), 0.038f, 0.038f, BRASS, Mat.GOLD); rod(t(0.04f), t(0.12f), 0.02f, 0.075f, STEEL, Mat.IRON, 0.3f); rod(t(0.12f), t(0.36f), 0.075f, 0.004f, STEEL, Mat.IRON, 0.3f) }
                else { for (i in 0..5) { val x = i * Mesh.TAU / 6; val s = cross(d, p(0f, 0f, 1f)); val e = cross(d, s); fun c(v: Float, r: Float) = FloatArray(3) { t(v)[it] + (s[it] * cos(x) + e[it] * sin(x)) * r }
                    rod(c(-0.02f, 0.02f), c(0.10f, 0.085f), 0.014f, 0.012f, WOOD, Mat.PAINTED); rod(c(0.10f, 0.085f), c(0.20f, 0.05f), 0.012f, 0.006f, WOOD, Mat.PAINTED) }
                    rod(t(0.02f), t(0.11f), 0.012f, 0.058f, p(0.45f, 0.9f, 1f), Mat.GLOW); rod(t(0.11f), t(0.20f), 0.058f, 0.008f, p(0.45f, 0.9f, 1f), Mat.GLOW) } }.out
            else -> Made(FORE_L).apply { val m = p(0.63f, 1.265f, 0f); val up = p(0f, 1f, 0f); fun ring(r: Float, y: Float) = List(24) { i -> val a = i * Mesh.TAU / 24; p(m[0] + cos(a) * r, m[1] + y, m[2] + sin(a) * r) }
                plate(m, up, 0.018f, STEEL, Mat.IRON, ring(0.36f, 0f)); plate(p(m[0], m[1] + 0.012f, m[2]), up, 0.018f, p(0.42f, 0.13f, 0.13f), Mat.PAINTED, ring(0.31f, 0.012f), 0.035f); plate(p(m[0], m[1] + 0.05f, m[2]), up, 0.02f, BRASS, Mat.GOLD, ring(0.085f, 0.05f), 0.03f) }.out
        }.toFloatArray() }
    private fun fitted(k: Kit, body: String): FloatArray { val out = ArrayList<Float>(); when (k) {
            Kit.BOOTS -> { val shin = { m: FloatArray, o: Int -> m[o + 1] < 0.45f }; cut("$body:body", { true }, out, HIDE[0], HIDE[1], HIDE[2], Mat.PAINTED, 0.014f, shin) { _, y, _ -> y - 0.27f }; cut("$body:body", { true }, out, 0.55f, 0.38f, 0.22f, Mat.PAINTED, 0.026f, shin) { _, y, _ -> abs(y - 0.262f) - 0.022f } }
            Kit.GLOVES -> { val hand = { m: FloatArray, o: Int -> abs(m[o]) > 0.6f && m[o + 1] > 0.9f }; cut("$body:body", { true }, out, HIDE[0], HIDE[1], HIDE[2], Mat.PAINTED, 0.012f, hand) { x, _, _ -> 0.72f - abs(x) }; cut("$body:body", { true }, out, 0.55f, 0.38f, 0.22f, Mat.PAINTED, 0.022f, hand) { x, _, _ -> abs(abs(x) - 0.735f) - 0.02f } }
            else -> { val n = Figures.part("$body:body"); val m = Figures.mesh(n); val t = Figures.index(n); val made = Made(CHEST); fun on(x: Float, y: Float) = hit(m, t, 2, x, y, false) + 0.018f
                val pts = List(15) { i -> val a = (i / 14f * 2 - 1); val x = a * 0.235f; val y = 0.965f + 0.215f * a * a; floatArrayOf(x, y, on(x, y)) }; for (i in 0 until 14) made.rod(pts[i], pts[i + 1], 0.0095f, 0.0095f, BRASS, Mat.GOLD, n = 6)
                val c = pts[7]; made.rod(p(c[0], c[1] + 0.005f, c[2] - 0.01f), p(c[0], c[1] - 0.06f, c[2] + 0.004f), 0.012f, 0.052f, BRASS, Mat.GOLD, 0.45f); made.rod(p(c[0], c[1] - 0.06f, c[2] + 0.004f), p(c[0], c[1] - 0.115f, c[2]), 0.052f, 0.010f, BRASS, Mat.GOLD, 0.45f); made.rod(p(c[0], c[1] - 0.030f, c[2] + 0.02f), p(c[0], c[1] - 0.085f, c[2] + 0.02f), 0.026f, 0.020f, p(0.30f, 0.75f, 0.85f), Mat.GLOW, 0.6f); out += made.out } }
        return out.toFloatArray() }

    // ---- hung on the head
    private const val HAT = 27f
    private val head by lazy { val n = Figures.part("rogue:head"); Figures.mesh(n) to Figures.index(n) }
    /** Where a ray along [axis] from outside meets the skin. */
    private fun hit(axis: Int, u: Float, v: Float) = hit(head.first, head.second, axis, u, v, true)
    private fun hit(m: FloatArray, t: ShortArray, axis: Int, u: Float, v: Float, bare: Boolean): Float { val a = (axis + 1) % 3; val b = (axis + 2) % 3; var best = 0f
        for (k in t.indices step 3) { val o = IntArray(3) { (t[k + it].toInt() and 0xFFFF) * S }; if (bare && o.any { m[it + 11] != Mat.SKIN }) continue; val x0 = m[o[0] + a]; val y0 = m[o[0] + b]; val x1 = m[o[1] + a] - x0; val y1 = m[o[1] + b] - y0; val x2 = m[o[2] + a] - x0; val y2 = m[o[2] + b] - y0; val d = x1 * y2 - x2 * y1; if (abs(d) < 1e-9f) continue
            val p = ((u - x0) * y2 - (v - y0) * x2) / d; val q = ((v - y0) * x1 - (u - x0) * y1) / d; if (p < 0 || q < 0 || p + q > 1) continue; best = max(best, m[o[0] + axis] * (1 - p - q) + m[o[1] + axis] * p + m[o[2] + axis] * q) }
        return best }
    private fun face(x: Float, y: Float) = hit(2, x, y)
    private fun hung(b: BodyMod): FloatArray { val out = ArrayList<Float>(); fun put(p: FloatArray, n: FloatArray, r: Float, g: Float, bl: Float, mat: Float) { out += listOf(p[0], p[1], p[2], n[0], n[1], n[2], r, g, bl, HAT, 255f, mat) }
        /** A ring round ([x], [y], [z]); [flat] turns with the face (0) or with the side of the head (1). [from]..[to] of it is there. */
        fun ring(x: Float, y: Float, z: Float, r: Float, w: Float, side: Float, from: Float = 0f, to: Float = Mesh.TAU, n: Int = 18) { fun at(i: Int, j: Int): Pair<FloatArray, FloatArray> { val a = from + (to - from) * i / n; val c = j * Mesh.TAU / 8; val k = cos(c); val h = sin(c); val ax = sin(a); val ay = -cos(a); val nx = ax * k; val ny = ay * k; val q = r + w * k
                val p = if (side == 0f) floatArrayOf(x + ax * q, y + ay * q, z + h * w) else floatArrayOf(x + h * w, y + ay * q, z + ax * q); return p to (if (side == 0f) floatArrayOf(nx, ny, h) else floatArrayOf(h, ny, nx)) }
            for (i in 0 until n) for (j in 0 until 8) { val a = at(i, j); val c = at(i + 1, j); val d = at(i + 1, j + 1); val e = at(i, j + 1); for (q in listOf(a, c, d, a, d, e)) put(q.first, q.second, 0.93f, 0.72f, 0.30f, Mat.GOLD) } }
        fun ball(x: Float, y: Float, z: Float, rx: Float, ry: Float = rx, rz: Float = rx, r: Float = 0.93f, g: Float = 0.72f, bl: Float = 0.30f, mat: Float = Mat.GOLD, n: Int = 10) { fun at(i: Int, j: Int): Pair<FloatArray, FloatArray> { val a = i * PI.toFloat() / n; val c = j * Mesh.TAU / n; val u = floatArrayOf(sin(a) * sin(c), cos(a), sin(a) * cos(c)); return floatArrayOf(x + u[0] * rx, y + u[1] * ry, z + u[2] * rz) to u }
            for (i in 0 until n) for (j in 0 until n) { val a = at(i, j); val c = at(i + 1, j); val d = at(i + 1, j + 1); val e = at(i, j + 1); for (q in listOf(a, c, d, a, d, e)) put(q.first, q.second, r, g, bl, mat) } }
        when (b) {
            BodyMod.EARRINGS -> for (s in listOf(-1f, 1f)) { val x = hit(0, 1.44f, 0.02f) + 0.014f; ball(s * x, 1.455f, 0.02f, 0.017f); ring(s * (x + 0.004f), 1.385f, 0.02f, 0.066f, 0.0115f, 1f) }
            BodyMod.NOSE_RING -> { val y = 1.475f; ring(0f, y - 0.028f, face(0f, y) + 0.004f, 0.036f, 0.0075f, 0f, 0.35f - PI.toFloat(), PI.toFloat() - 0.35f); for (s in listOf(-1f, 1f)) ball(s * 0.013f, y + 0.006f, face(0f, y) + 0.006f, 0.0125f) }
            BodyMod.LIP_RING -> { val z = face(0.075f, 1.35f); ring(0.075f, 1.355f, z + 0.004f, 0.034f, 0.0095f, 1f); ball(0.075f, 1.33f, z + 0.036f, 0.0155f) }
            BodyMod.BROW_RING -> { val z = face(0.27f, 1.79f) + 0.026f; ball(0.265f, 1.792f, z, 0.02f); ball(0.285f, 1.705f, face(0.285f, 1.705f) + 0.026f, 0.02f); val lo = face(0.285f, 1.705f) + 0.026f; for (i in 1..7) { val u = i / 8f; ball(0.265f + 0.02f * u, 1.792f - 0.087f * u, z + (lo - z) * u + 0.004f, 0.0085f, n = 6) } }
            BodyMod.BUMPS -> { val (m, _) = head; val c = m.indices.step(S).first { m[it + 11] == Mat.SKIN }; for (s in listOf(-1f, 1f)) for (i in 0..2) { val x = s * (0.10f + i * 0.075f); val y = 1.80f + i * 0.004f; val z = face(x, y); if (z > 0f) ball(x, y, z - 0.004f, 0.027f - i * 0.003f, 0.027f - i * 0.003f, 0.024f - i * 0.002f, m[c + 6], m[c + 7], m[c + 8], Mat.SKIN) } }
            else -> { val x = -0.205f; val y = 1.60f; val z = face(x, y); val n = 20; val c = floatArrayOf(0.09f, 0.075f, 0.075f)
                // The patch bulges over the eye, the strap runs up over the brow and down past the cheek.
                fun at(i: Int, k: Float): FloatArray { val a = i * Mesh.TAU / n; val px = x + cos(a) * 0.125f * k; val py = y + sin(a) * 0.125f * k - (if (sin(a) < 0) 0f else 0.012f); return floatArrayOf(px, py, z + 0.052f - 0.052f * k * k + min(0f, face(px, py) - z) * k + 0.014f) }
                for (i in 0 until n) for (q in 0..3) { val a = at(i, q / 4f); val d = at(i + 1, q / 4f); val e = at(i + 1, (q + 1) / 4f); val f = at(i, (q + 1) / 4f); for (p in listOf(a, d, e, a, e, f)) { val u = floatArrayOf((p[0] - x) * 5f, (p[1] - y) * 5f, 1f); val l = sqrt(u[0] * u[0] + u[1] * u[1] + 1f); put(p, FloatArray(3) { u[it] / l }, c[0], c[1], c[2], 0f) } }
                cut("rogue:head", skin, out, c[0], c[1], c[2], 0f, 0.008f, { m, o -> m[o + 2] > -0.05f }) { px, py, _ -> min(line(px, py, 0.013f, -0.30f, 1.55f, -0.56f, 1.40f), line(px, py, 0.013f, -0.13f, 1.68f, 0.16f, 1.98f)) } } }
        return out.toFloatArray() }
}
