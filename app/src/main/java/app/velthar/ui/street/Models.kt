package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import app.velthar.ui.Look
import app.velthar.ui.street.Mesh.Companion.p3
import kotlin.math.cos
import kotlin.math.sin

/* The buildings in three dimensions: the same looks as on the map (ui/Town.kt), front to +z, the middle at 0. */

internal val TILE = listOf(0xFFB5533C, 0xFF5E7184, 0xFFC08A3E, 0xFF7A4B6B, 0xFF4F7A5B, 0xFF9A6A4A).map { Color(it) }
internal val DYE = listOf(0xFFC0473A, 0xFF3E7CB1, 0xFFE0B03C, 0xFF4C9A6A).map { Color(it) }
internal val LIME = Color(0xFFEBDDC0); internal val ASHLAR = Color(0xFFCFC6B4); internal val OAK = Color(0xFF5E4029); internal val BOARD = Color(0xFF9A7148); internal val IRON = Color(0xFF34322F); internal val GILT = Color(0xFFD8AE4C)

/** Footprint (width, depth) and height; null: nothing to bump into as a whole. */
internal fun sizeOf(l: Look): FloatArray = when (l) {
    Look.COTTAGE -> floatArrayOf(6.4f, 7.4f, 6.8f); Look.STONE -> floatArrayOf(6.2f, 7.2f, 8.6f); Look.HUT -> floatArrayOf(5.6f, 6.4f, 5.4f); Look.SHOP -> floatArrayOf(7f, 7.2f, 6.8f)
    Look.MANOR -> floatArrayOf(11f, 8.4f, 11f); Look.INN -> floatArrayOf(11f, 8f, 9.6f); Look.TOWNHALL -> floatArrayOf(14f, 8f, 17f); Look.BLOCK -> floatArrayOf(8.4f, 7.6f, 15f)
    Look.TOWER -> floatArrayOf(5.6f, 5.6f, 14f); Look.DOME -> floatArrayOf(7.4f, 7.4f, 10f); Look.SPIRE -> floatArrayOf(7f, 13f, 19f); Look.HALL, Look.THEATRE -> floatArrayOf(11.5f, 10f, 9.4f)
    Look.BARN -> floatArrayOf(9.6f, 8.6f, 7.6f); Look.STAGE -> floatArrayOf(9f, 5.4f, 6.6f); Look.BATH -> floatArrayOf(6f, 6f, 6f); Look.BUNKER -> floatArrayOf(9f, 7f, 4f); Look.TREEHOUSE -> floatArrayOf(2.6f, 2.6f, 9f)
    Look.LOOKOUT -> floatArrayOf(4.2f, 4.2f, 12f); Look.WINDMILL -> floatArrayOf(5.6f, 5.6f, 11f); Look.RUINS -> floatArrayOf(8f, 3f, 5f)
    else -> floatArrayOf(0f, 0f, 0f)
}

/** Builds one thing. [glow]: the colour of its windows · [sprite] adds halos, smoke and flames at a place of this model. */
internal class Builder(val m: Mesh, val sprite: (kind: Float, x: Float, y: Float, z: Float, size: Float, color: Color) -> Unit, val glow: (Int) -> Color, val leaf: Color, val leafLight: Color) {

    // A house has four sides: 0 front, 1 back, 2 right, 3 left. u runs to the right along a side, y up, o out from the wall.
    private fun on(side: Int, w: Float, d: Float, u: Float, y: Float, o: Float) = when (side) { 0 -> p3(u, y, d / 2 + o); 1 -> p3(-u, y, -d / 2 - o); 2 -> p3(w / 2 + o, y, -u); else -> p3(-w / 2 - o, y, u) }
    private fun pane(side: Int, w: Float, d: Float, u: Float, y: Float, pw: Float, ph: Float, o: Float, c: Color, mat: Float, uw: Float = pw, uh: Float = ph) =
        m.quad(on(side, w, d, u - pw / 2, y, o), on(side, w, d, u + pw / 2, y, o), on(side, w, d, u + pw / 2, y + ph, o), on(side, w, d, u - pw / 2, y + ph, o), c, mat, uw, uh)
    /** A board or block that stands out from a wall by [o]. */
    private fun slab(side: Int, w: Float, d: Float, u0: Float, y0: Float, u1: Float, y1: Float, o: Float, c: Color, mat: Float = 0f) {
        val a = on(side, w, d, u0, y0, o); val b = on(side, w, d, u1, y0, o); val e = on(side, w, d, u1, y1, o); val f = on(side, w, d, u0, y1, o)
        val a0 = on(side, w, d, u0, y0, 0f); val b0 = on(side, w, d, u1, y0, 0f); val e0 = on(side, w, d, u1, y1, 0f); val f0 = on(side, w, d, u0, y1, 0f)
        m.quad(a, b, e, f, c, mat); m.quad(f, e, e0, f0, c, mat); m.quad(a0, b0, b, a, c, mat); m.quad(b, b0, e0, e, c, mat); m.quad(a0, a, f, f0, c, mat)
    }
    private fun beam(side: Int, w: Float, d: Float, u0: Float, y0: Float, u1: Float, y1: Float, t: Float = 0.2f) {   // a slanting timber
        val l = kotlin.math.hypot(u1 - u0, y1 - y0); val nx = -(y1 - y0) / l * t / 2; val ny = (u1 - u0) / l * t / 2
        m.quad(on(side, w, d, u0 - nx, y0 - ny, 0.05f), on(side, w, d, u1 - nx, y1 - ny, 0.05f), on(side, w, d, u1 + nx, y1 + ny, 0.05f), on(side, w, d, u0 + nx, y0 + ny, 0.05f), OAK)
    }
    fun window(side: Int, w: Float, d: Float, u: Float, y: Float, lit: Boolean, seed: Int, shutters: Color? = null, ww: Float = 1.0f, wh: Float = 1.25f, flowers: Boolean = false) {
        slab(side, w, d, u - ww / 2 - 0.1f, y - 0.1f, u + ww / 2 + 0.1f, y + wh + 0.1f, 0.06f, pale(OAK, 0.12f)); pane(side, w, d, u, y, ww, wh, 0.075f, glow(seed), if (lit) Mat.LIT else Mat.GLASS, 1f, 1f)
        slab(side, w, d, u - ww / 2 - 0.18f, y - 0.2f, u + ww / 2 + 0.18f, y - 0.08f, 0.2f, pale(OAK, 0.2f))
        slab(side, w, d, u - ww / 2 - 0.2f, y + wh + 0.1f, u + ww / 2 + 0.2f, y + wh + 0.2f, 0.13f, pale(OAK, 0.06f))
        shutters?.let { for (s in listOf(-1f, 1f)) slab(side, w, d, u + s * (ww / 2 + 0.36f) - 0.24f, y - 0.05f, u + s * (ww / 2 + 0.36f) + 0.24f, y + wh + 0.05f, 0.09f, it, Mat.PLANKS) }
        if (flowers) { slab(side, w, d, u - ww / 2, y - 0.34f, u + ww / 2, y - 0.08f, 0.32f, OAK); for (i in 0..3) { val p = on(side, w, d, u - ww / 2 + 0.14f + i * (ww - 0.28f) / 3, y + 0.02f, 0.2f); m.lump(p[0], p[1], p[2], 0.17f, if (i % 2 == 0) DYE[(seed + i) and 3] else leafLight, Mat.LEAF, seed + i) } }
    }
    fun door(side: Int, w: Float, d: Float, u: Float, dw: Float, dh: Float, c: Color, stone: Boolean = true) {
        slab(side, w, d, u - dw / 2 - 0.22f, 0f, u + dw / 2 + 0.22f, dh + 0.24f, 0.1f, if (stone) pale(ASHLAR) else OAK, if (stone) Mat.PLASTER else 0f); slab(side, w, d, u - dw / 2, 0f, u + dw / 2, dh, 0.14f, c, Mat.PLANKS)
        for (q in listOf(0.22f, 0.78f)) slab(side, w, d, u - dw / 2 + 0.05f, dh * q, u + dw / 2 - 0.2f, dh * q + 0.08f, 0.17f, IRON); val p = on(side, w, d, u + dw / 2 - 0.2f, dh * 0.48f, 0.2f); m.ball(p[0], p[1], p[2], 0.07f, 0.07f, 0.07f, GILT, n = 6)
        slab(side, w, d, u - dw / 2 - 0.4f, 0f, u + dw / 2 + 0.4f, 0.14f, 0.75f, pale(ASHLAR), Mat.PLASTER)
        val l = on(side, w, d, u + dw / 2 + 0.52f, dh * 0.92f, 0.28f); m.at(l[0], l[2], y = l[1]) { lantern(-1) }
    }
    /** A small lantern on a wall or post. */
    fun lantern(seed: Int) { m.block(0f, 0f, 0.2f, 0.2f, -0.16f, 0.16f, if (seed < 0) Color(0xFFFFC873) else glow(seed), Mat.GLOW); m.round(0f, 0f, 0.16f, 0.2f, 0.34f, 0f, 4, IRON); m.block(0f, 0f, 0.24f, 0.24f, -0.22f, -0.16f, IRON, floor = true) }

    /** A gable roof whose ridge runs from front to back; [w] and [d] are the walls under it. The gables are filled with [wall]. */
    fun gable(w: Float, d: Float, y: Float, h: Float, c: Color, mat: Float, wall: Color, wallMat: Float, over: Float = 0.55f, thick: Float = 0.2f) {
        val e = w / 2 + over; val drop = h * over / (w / 2); val z = d / 2 + over
        for (s in listOf(-1f, 1f)) {
            val lo = y - drop
            val a = p3(s * e, lo + thick, z * s * -1f); val b = p3(s * e, lo + thick, z * s); val t1 = p3(0f, y + h + thick, z * s); val t0 = p3(0f, y + h + thick, z * s * -1f)
            // Seen from outside: right slope runs from front to back, the left one the other way round.
            m.quad(b, a, t0, t1, c, mat)
            val a2 = p3(s * e, lo, -z * s); val b2 = p3(s * e, lo, z * s); m.quad(a2, b2, p3(0f, y + h, z * s), p3(0f, y + h, -z * s), dark(OAK, 0.2f), Mat.PLANKS); m.quad(b2, a2, a, b, dark(c, 0.3f))
        }
        for (s in listOf(1f, -1f)) {   // gable walls and the boards along their edge
            m.tri(p3(-w / 2 * s, y, d / 2 * s), p3(w / 2 * s, y, d / 2 * s), p3(0f, y + h, d / 2 * s), wall, wallMat, floatArrayOf(0f, 0f), floatArrayOf(w, 0f), floatArrayOf(w / 2, h))
            for (q in listOf(-1f, 1f)) { val lo = y - drop; val zz = z * s; val p = p3(q * e, lo - 0.1f, zz + 0.03f * s); val r = p3(0f, y + h - 0.12f, zz + 0.03f * s); val r2 = p3(0f, y + h + thick + 0.06f, zz + 0.03f * s); val p2 = p3(q * e, lo + thick + 0.06f, zz + 0.03f * s); if (q * s < 0) m.quad(p, r, r2, p2, pale(OAK, 0.14f)) else m.quad(r, p, p2, r2, pale(OAK, 0.14f)) }
        }
        m.box(-0.16f, y + h + thick - 0.06f, -z, 0.16f, y + h + thick + 0.12f, z, dark(c, 0.2f))
    }
    fun chimney(x: Float, z: Float, y0: Float, y1: Float, smoke: Boolean, seed: Int) {
        m.block(x, z, 0.8f, 0.8f, y0, y1, dark(ASHLAR, 0.12f), Mat.STONE); m.block(x, z, 1.0f, 1.0f, y1, y1 + 0.18f, dark(ASHLAR, 0.25f)); m.block(x, z, 0.5f, 0.5f, y1 + 0.18f, y1 + 0.42f, Color(0xFF9A5A42))
        if (smoke) for (i in 0..3) sprite(1f, x, y1 + 0.5f, z, 0.9f, Color(0xFFD9D6D0))
    }
    fun barrel(x: Float, z: Float, s: Float = 1f, y: Float = 0f) { m.round(x, z, y, 0.32f * s, y + 0.45f * s, 0.4f * s, 10, BOARD, Mat.PLANKS, cap = false); m.round(x, z, y + 0.45f * s, 0.4f * s, y + 0.9f * s, 0.32f * s, 10, BOARD, Mat.PLANKS); for (h in listOf(0.18f, 0.66f)) m.round(x, z, y + h * s, 0.4f * s, y + (h + 0.07f) * s, 0.4f * s, 10, IRON, cap = false) }
    fun crate(x: Float, z: Float, s: Float, yaw: Float = 0.2f, goods: Int = -1) = m.at(x, z, yaw) { block(0f, 0f, s, s, 0f, s * 0.8f, pale(BOARD), Mat.PLANKS); for (q in listOf(-1f, 1f)) for (r in listOf(-1f, 1f)) block(q * s * 0.48f, r * s * 0.48f, 0.08f, 0.08f, 0f, s * 0.86f, OAK); if (goods >= 0) for (i in 0..5) ball((i % 3 - 1) * s * 0.27f, s * 0.84f, (i / 3 - 0.5f) * s * 0.4f, s * 0.15f, s * 0.14f, s * 0.15f, DYE[(goods + i / 3) and 3], n = 6) }
    fun bush(x: Float, z: Float, r: Float, seed: Int) { m.lump(x, r * 0.55f, z, r, leaf, Mat.LEAF, seed, 0.8f); m.lump(x + r * 0.7f, r * 0.4f, z + r * 0.2f, r * 0.65f, leafLight, Mat.LEAF, seed + 1, 0.8f); m.twigs(x, r * 0.55f, z, r, leaf, seed, 15, 0.21f, 0.8f); m.twigs(x + r * 0.7f, r * 0.4f, z + r * 0.2f, r * 0.65f, leafLight, seed, 8, 0.18f, 0.8f) }

    fun house(w: Float, d: Float, floors: Int, wall: Color, wallMat: Float, roof: Color, roofMat: Float, lit: Boolean, seed: Int, timber: Boolean, pitch: Float = 0.95f, chimney: Boolean = true, doorColor: Color = OAK) {
        val fh = 2.75f; val y = 0.35f + floors * fh; val h = w / 2 * pitch; val shut = if (seed % 3 == 0) null else DYE[Math.floorMod(seed / 3, 4)].let { dark(it, 0.25f) }
        m.block(0f, 0f, w + 0.2f, d + 0.2f, 0f, 0.4f, dark(ASHLAR, 0.15f), Mat.STONE); m.block(0f, 0f, w, d, 0.4f, y, wall, wallMat)
        gable(w, d, y, h, roof, roofMat, wall, wallMat)
        // Rafters under the eaves, caps along the ridge, cut stones at the corners, ivy on some.
        val e = w / 2 + 0.5f; val low = y - h * 0.5f / (w / 2)
        for (q in listOf(-1f, 1f)) { var z = -d / 2 - 0.3f; while (z < d / 2 + 0.35f) { m.box(minOf(q * e, q * (w / 2 - 0.1f)), low - 0.06f, z - 0.05f, maxOf(q * e, q * (w / 2 - 0.1f)), low + 0.08f, z + 0.05f, dark(OAK, 0.1f), floor = true); z += 0.75f }
            m.box(q * (e + 0.1f) - 0.06f, low - 0.03f, -d / 2 - 0.55f, q * (e + 0.1f) + 0.06f, low + 0.07f, d / 2 + 0.55f, IRON, floor = true) }
        run { var z = -d / 2 - 0.5f; var i = 0; while (z < d / 2 + 0.3f) { m.box(-0.2f, y + h + 0.16f, z, 0.2f, y + h + 0.34f + i % 2 * 0.03f, z + 0.36f, dark(roof, 0.12f + i % 3 * 0.06f), if (roofMat == Mat.TILES) Mat.PLASTER else roofMat); z += 0.38f; i++ } }
        if (!timber) for (q in listOf(-1f, 1f)) for (v in listOf(-1f, 1f)) { var u = 0.42f; var i = 0; while (u < y - 0.3f) { val a = if (i % 2 == 0) 0.52f else 0.32f; val c = if (i % 2 == 0) 0.32f else 0.52f; m.box(minOf(q * (w / 2 + 0.05f), q * (w / 2 - a)), u, minOf(v * (d / 2 + 0.05f), v * (d / 2 - c)), maxOf(q * (w / 2 + 0.05f), q * (w / 2 - a)), u + 0.3f, maxOf(v * (d / 2 + 0.05f), v * (d / 2 - c)), dark(ASHLAR, 0.05f + (i * 7 + seed) % 4 * 0.03f), Mat.PLASTER); u += 0.33f; i++ } }
        if (seed % 3 == 1) { val q = if (seed % 2 == 0) 1f else -1f; for (i in 0..8) { val u = 0.2f + i * (y - 0.4f) / 9f; val k = 0.62f - i * 0.045f; val z = d / 2 - 0.35f - Mesh.hash(i * 1.9f + seed) * 0.5f; m.twigs(q * (w / 2 + 0.02f), u, z, k * 0.75f, if (i % 2 == 0) leaf else leafLight, seed + i, 20, 0.15f); if (i < 5) m.twigs(q * (w / 2 - 0.5f), u, d / 2 + 0.02f, k * 0.55f, leaf, seed + i * 3, 14, 0.14f) } }
        for (f in 0 until floors) {
            val wy = 0.35f + f * fh + 0.95f
            for (side in 0..3) {
                val len = if (side < 2) w else d; val n = if (len > 9f) 4 else if (len > 6.8f) 3 else 2
                for (i in 0 until n) { val u = (i - (n - 1) / 2f) * len / n; if (f == 0 && side == 0 && kotlin.math.abs(u - (if (w > 9f) 0f else -w * 0.24f)) < 1.35f) continue; window(side, w, d, u, wy, lit && (seed + i * 3 + side + f) % 4 != 0, seed + i + side, if (side == 0 || n < 4) shut else null, flowers = side == 0 && (seed + i + f) % 2 == 0) }
                if (timber) {
                    val y0 = 0.4f + f * fh; val y1 = 0.35f + (f + 1) * fh
                    slab(side, w, d, -len / 2 - 0.05f, y1 - 0.22f, len / 2 + 0.05f, y1, 0.07f, OAK); if (f == 0) slab(side, w, d, -len / 2 - 0.05f, y0, len / 2 + 0.05f, y0 + 0.2f, 0.07f, OAK)
                    for (q in listOf(-1f, 1f)) slab(side, w, d, q * (len / 2 - 0.1f) - 0.13f, y0, q * (len / 2 - 0.1f) + 0.13f, y1, 0.08f, OAK)
                    for (i in 1 until n) { val u = (i - n / 2f) * len / n; slab(side, w, d, u - 0.1f, y0, u + 0.1f, y1, 0.06f, OAK) }
                    if (side > 1) for (q in listOf(-1f, 1f)) beam(side, w, d, q * len / 2 * 0.98f, y0 + 0.2f, q * len / 2 * 0.66f, y0 + 1.0f)
                }
            }
        }
        if (timber) for (side in 0..1) { slab(side, w, d, -0.1f, y, 0.1f, y + h - 0.2f, 0.06f, OAK); slab(side, w, d, -w * 0.27f, y + h * 0.44f, w * 0.27f, y + h * 0.44f + 0.18f, 0.06f, OAK); for (q in listOf(-1f, 1f)) beam(side, w, d, q * w * 0.36f, y + 0.05f, q * 0.1f, y + h * 0.44f) }
        else window(0, w, d, 0f, y + h * 0.22f, lit, seed, null, 0.8f, 0.9f)
        if (floors > 1 && w > 9f) door(0, w, d, 0f, 1.5f, 2.35f, doorColor) else door(0, w, d, -w * 0.24f, 1.15f, 2.15f, doorColor)
        if (chimney) chimney(w * 0.24f, -d * 0.2f, y + h * 0.3f, y + h + 0.75f, lit, seed)
    }
    /** Ridge from left to right: the same roof, turned. */
    private fun long(w: Float, d: Float, y: Float, h: Float, c: Color, wall: Color) = m.at(0f, 0f, (Math.PI / 2).toFloat()) { gable(d, w, y, h, c, Mat.TILES, wall, Mat.PLASTER) }
    fun turret(x: Float, z: Float, r: Float, h: Float, roof: Color, lit: Boolean, seed: Int, wall: Color = ASHLAR, spire: Float = 1.9f, flag: Boolean = true) = m.at(x, z) {
        round(0f, 0f, 0f, r * 1.12f, 0.5f, r * 1.06f, 14, dark(wall, 0.15f), Mat.STONE, cap = false); round(0f, 0f, 0.5f, r * 1.02f, h, r * 0.94f, 14, wall, Mat.STONE); round(0f, 0f, h - 0.3f, r * 0.96f, h + 0.1f, r * 1.2f, 14, dark(wall, 0.1f), 0f)
        round(0f, 0f, h + 0.05f, r * 1.36f, h + r * spire * 0.45f, r * 0.7f, 14, roof, Mat.TILES, cap = false); round(0f, 0f, h + r * spire * 0.45f, r * 0.7f, h + r * spire * 1.25f, 0.02f, 14, roof, Mat.TILES, cap = false); ball(0f, h + r * spire * 1.25f, 0f, 0.14f, 0.14f, 0.14f, GILT, n = 6)
        var y = 2.6f; var i = 0; while (y < h - 1.4f) { for (a in 0..1) at(0f, 0f, a * 3.1416f + (i % 2) * 0.9f) { window(0, r * 1.96f, r * 1.96f, 0f, y, lit && (seed + i + a) % 3 != 0, seed + i, ww = 0.75f, wh = 1.15f) }; y += 2.9f; i++ }
        if (flag) { val t = h + r * spire * 1.25f; block(0f, 0f, 0.07f, 0.07f, t, t + 1.5f, IRON); tri(p3(0.04f, t + 0.85f, 0f), p3(1.2f, t + 1.15f, 0.1f), p3(0.04f, t + 1.45f, 0f), DYE[Math.floorMod(seed, 4)]); tri(p3(0.04f, t + 1.45f, 0f), p3(1.2f, t + 1.15f, 0.1f), p3(0.04f, t + 0.85f, 0f), DYE[Math.floorMod(seed, 4)]) }
    }
    fun column(x: Float, z: Float, h: Float, r: Float = 0.36f, y: Float = 0f) { m.block(x, z, r * 2.7f, r * 2.7f, y, y + 0.22f, pale(ASHLAR)); m.round(x, z, y + 0.22f, r * 1.08f, y + h - 0.3f, r * 0.88f, 12, pale(ASHLAR, 0.25f), Mat.PLASTER, cap = false); m.round(x, z, y + h - 0.42f, r * 0.88f, y + h - 0.2f, r * 1.25f, 12, pale(ASHLAR)); m.block(x, z, r * 2.7f, r * 2.7f, y + h - 0.2f, y + h, pale(ASHLAR), floor = true) }

    fun tree(x: Float, z: Float, s: Float, seed: Int, pine: Boolean, crown: Color? = null, y: Float = 0f, fine: Boolean = true) = m.at(x, z, seed * 0.7f, y) {
        val c = crown ?: if (seed % 3 == 0) leafLight else leaf
        if (pine) { round(0f, 0f, 0f, 0.2f * s, 1.6f * s, 0.14f * s, 6, OAK, Mat.PLANKS); for (i in 0..3) round(0f, 0f, (1.0f + i * 1.05f) * s, (1.65f - i * 0.36f) * s, (2.75f + i * 1.05f) * s, 0.05f * s, 8, if (i % 2 == 0) dark(leaf, 0.22f) else dark(leaf, 0.1f), Mat.LEAF, cap = false); if (fine) for (i in 0..3) for (k in 0 until 16 - i * 3) { val a = k * Mesh.TAU / (16 - i * 3) + i; val rr = (1.62f - i * 0.36f) * s; twigs(sin(a) * rr * 0.93f, (1.06f + i * 1.05f) * s, cos(a) * rr * 0.93f, 0.05f, dark(leaf, 0.12f), seed + k, 2, 0.24f * s) } }
        else { round(0f, 0f, 0f, 0.34f * s, 0.22f * s, 0.22f * s, 9, OAK, Mat.PLANKS, cap = false); round(0f, 0f, 0.22f * s, 0.22f * s, 0.9f * s, 0.16f * s, 9, OAK, Mat.PLANKS, cap = false); round(0f, 0f, 0.9f * s, 0.16f * s, 2.6f * s, 0.11f * s, 8, OAK, Mat.PLANKS)
            if (fine) for (k in 0..3) { val a = k * 1.57f + 0.4f; m.at(sin(a) * 0.24f * s, cos(a) * 0.24f * s, a) { quad(p3(-0.07f * s, 0.3f * s, -0.1f * s), p3(0.07f * s, 0.3f * s, -0.1f * s), p3(0.05f * s, 0f, 0.22f * s), p3(-0.05f * s, 0f, 0.22f * s), OAK, Mat.PLANKS); quad(p3(-0.05f * s, 0f, 0.22f * s), p3(0.05f * s, 0f, 0.22f * s), p3(0.07f * s, 0.3f * s, -0.1f * s), p3(-0.07f * s, 0.3f * s, -0.1f * s), OAK, Mat.PLANKS) } }
            for ((k, q) in listOf(floatArrayOf(0f, 3.3f, 0f, 1.45f), floatArrayOf(0.95f, 2.8f, 0.35f, 0.95f), floatArrayOf(-0.85f, 2.95f, -0.4f, 1.02f), floatArrayOf(0.1f, 4.3f, -0.15f, 0.95f)).withIndex()) { if (!fine && k == 1 + seed % 2) continue; val cc = if (k == 3) pale(c, 0.08f) else if (k == 0) c else dark(c, 0.06f)
                lump(q[0] * s, q[1] * s, q[2] * s, q[3] * s, cc, Mat.LEAF, seed + k); if (fine) twigs(q[0] * s, q[1] * s, q[2] * s, q[3] * s, cc, seed + k, if (k == 0) 36 else 20, 0.36f * s) } }
    }
    fun lamppost(x: Float, z: Float, seed: Int, yaw: Float) = m.at(x, z, yaw) {
        round(0f, 0f, 0f, 0.2f, 0.4f, 0.11f, 8, IRON); round(0f, 0f, 0f, 0.26f, 0.12f, 0.24f, 10, IRON); round(0f, 0f, 0.4f, 0.07f, 3.2f, 0.055f, 8, IRON, cap = false); for (u in listOf(0.44f, 1.5f, 2.95f)) ball(0f, u, 0f, 0.1f, 0.06f, 0.1f, IRON, n = 8); ball(0f, 3.28f, 0f, 0.09f, 0.12f, 0.09f, IRON, n = 8); for (i in 0..5) { val a = i * 0.26f; val b = (i + 1) * 0.26f; box(0.5f - cos(a) * 0.46f, 2.62f + sin(a) * 0.46f, -0.02f, 0.5f - cos(b) * 0.46f + 0.03f, 2.66f + sin(b) * 0.46f, 0.02f, IRON, floor = true) }; box(0f, 3.1f, -0.04f, 0.75f, 3.18f, 0.04f, IRON, floor = true); at(0.7f, 0f, y = 2.78f, scale = 1.35f) { lantern(seed) }
        sprite(0f, 0.7f, 2.78f, 0f, 1.9f, glow(seed))
    }
    fun fence(x0: Float, z0: Float, x1: Float, z1: Float) {
        val l = kotlin.math.hypot(x1 - x0, z1 - z0); val n = (l / 1.5f).toInt().coerceAtLeast(1); val a = kotlin.math.atan2(-(z1 - z0), x1 - x0)
        m.at(x0, z0, a) { for (i in 0..n) block(l * i / n, 0f, 0.13f, 0.13f, 0f, 1.0f, OAK); for (h in listOf(0.38f, 0.76f)) box(0f, h, -0.04f, l, h + 0.1f, 0.04f, pale(OAK, 0.12f), floor = true) }
    }
    fun bench(x: Float, z: Float, yaw: Float) = m.at(x, z, yaw) { for (i in 0..2) box(-0.9f, 0.45f, -0.22f + i * 0.17f, 0.9f, 0.51f, -0.08f + i * 0.17f, BOARD, floor = true); for (q in listOf(-0.75f, 0.75f)) box(q - 0.05f, 0f, -0.22f, q + 0.05f, 0.45f, 0.26f, IRON); box(-0.9f, 0.66f, -0.28f, 0.9f, 0.9f, -0.22f, BOARD, floor = true) }
    fun stall(x: Float, z: Float, yaw: Float, i: Int) = m.at(x, z, yaw) {
        for (a in listOf(-1.4f, 1.4f)) { block(a, 0.7f, 0.12f, 0.12f, 0f, 2.3f, OAK); block(a, -0.8f, 0.12f, 0.12f, 0f, 2.8f, OAK) }
        block(0f, 0.55f, 3f, 1f, 0f, 0.95f, BOARD, Mat.PLANKS); block(0f, 0.55f, 3.2f, 1.15f, 0.95f, 1.03f, pale(BOARD, 0.2f), floor = true)
        for (g in 0..17) ball(-1.25f + (g % 9) * 0.31f, 1.12f, 0.36f + (g / 9) * 0.36f, 0.14f, 0.13f, 0.14f, DYE[(g / 3 + i) and 3], n = 6)
        for (j in 0..5) { val a = -1.65f + j * 0.55f; val c = if (j % 2 == 0) DYE[i and 3] else LIME; quad(p3(a, 2.25f, 1.25f), p3(a + 0.55f, 2.25f, 1.25f), p3(a + 0.55f, 2.95f, -0.9f), p3(a, 2.95f, -0.9f), c); quad(p3(a, 2.95f, -0.9f), p3(a + 0.55f, 2.95f, -0.9f), p3(a + 0.55f, 2.25f, 1.25f), p3(a, 2.25f, 1.25f), dark(c, 0.2f)); quad(p3(a, 1.95f, 1.27f), p3(a + 0.55f, 1.95f, 1.27f), p3(a + 0.55f, 2.25f, 1.25f), p3(a, 2.25f, 1.25f), dark(c, 0.08f)) }
    }
    fun fountain(statue: Boolean) {
        m.round(0f, 0f, 0f, 3.0f, 0.62f, 2.9f, 24, ASHLAR, Mat.STONE, cap = false); m.round(0f, 0f, 0.62f, 3.12f, 0.8f, 3.12f, 24, pale(ASHLAR), cap = false); for (i in 0 until 24) { val a = Mesh.TAU * i / 24; val b = Mesh.TAU * (i + 1) / 24; m.quad(p3(sin(a) * 3.12f, 0.8f, cos(a) * 3.12f), p3(sin(b) * 3.12f, 0.8f, cos(b) * 3.12f), p3(sin(b) * 2.6f, 0.8f, cos(b) * 2.6f), p3(sin(a) * 2.6f, 0.8f, cos(a) * 2.6f), pale(ASHLAR), Mat.PLASTER); m.quad(p3(sin(b) * 2.6f, 0.5f, cos(b) * 2.6f), p3(sin(a) * 2.6f, 0.5f, cos(a) * 2.6f), p3(sin(a) * 2.6f, 0.8f, cos(a) * 2.6f), p3(sin(b) * 2.6f, 0.8f, cos(b) * 2.6f), dark(ASHLAR)) }
        m.disc(0f, 0f, 0.56f, 2.6f, 2.6f, Color(0xFF3E7F9E), Mat.WATER)
        if (statue) { column(0f, 0f, 2.2f, 0.4f); m.round(0f, 0f, 2.0f, 0.3f, 2.3f, 1.25f, 18, pale(ASHLAR), Mat.PLASTER, cap = false); m.disc(0f, 0f, 2.26f, 1.2f, 1.2f, Color(0xFF5B9CBB), Mat.WATER); m.round(0f, 0f, 2.2f, 0.16f, 3.2f, 0.1f, 8, GILT); m.ball(0f, 3.35f, 0f, 0.26f, 0.26f, 0.26f, GILT, n = 10)
            for (i in 0..7) { val a = Mesh.TAU * i / 8; m.round(sin(a) * 1.3f, cos(a) * 1.3f, 0.56f, 0.035f, 2.28f, 0.03f, 5, Color(0xFFCBE6F2), Mat.WATER, cap = false) } }
    }

    fun build(look: Look, seed: Int, lit: Boolean) {
        val s = sizeOf(look); val w = s[0]; val d = s[1]; val roof = TILE[Math.floorMod(seed, TILE.size)]
        when (look) {
            Look.COTTAGE -> { house(w, d, 1, LIME, Mat.PLASTER, roof, Mat.TILES, lit, seed, true, 1.05f, doorColor = dark(DYE[seed and 3], 0.3f)); bush(w / 2 - 0.4f, d / 2 + 0.6f, 0.6f, seed) }
            Look.STONE -> { house(w, d, 2, pale(ASHLAR, 0.2f), if (seed % 2 == 0) Mat.PLASTER else Mat.STONE, roof, Mat.TILES, lit, seed, seed % 3 == 0, 0.95f); bush(-w / 2 + 0.2f, d / 2 + 0.6f, 0.55f, seed) }
            Look.HUT -> { house(w, d, 1, Color(0xFFCDB592), Mat.PLASTER, Color(0xFFC9A86A), Mat.THATCH, lit, seed, false, 1.15f); barrel(w / 2 + 0.5f, d / 2 - 0.4f) }
            Look.SHOP -> { house(w, d, 1, LIME, Mat.PLASTER, roof, Mat.TILES, lit, seed, true); for (j in 0..7) { val a = -w / 2 + j * w / 8; val c = if (j % 2 == 0) DYE[seed and 3] else LIME; m.quad(p3(a, 2.35f, d / 2 + 1.5f), p3(a + w / 8, 2.35f, d / 2 + 1.5f), p3(a + w / 8, 2.95f, d / 2), p3(a, 2.95f, d / 2), c); m.quad(p3(a, 2.95f, d / 2), p3(a + w / 8, 2.95f, d / 2), p3(a + w / 8, 2.35f, d / 2 + 1.5f), p3(a, 2.35f, d / 2 + 1.5f), dark(c)); m.quad(p3(a, 2.1f, d / 2 + 1.5f), p3(a + w / 8, 2.1f, d / 2 + 1.5f), p3(a + w / 8, 2.35f, d / 2 + 1.5f), p3(a, 2.35f, d / 2 + 1.5f), c) }; crate(w * 0.2f, d / 2 + 0.7f, 0.9f, 0.1f, 0); crate(w * 0.38f, d / 2 + 0.8f, 0.8f, -0.2f, 2) }
            Look.INN -> { house(w, d, 2, LIME, Mat.PLASTER, roof, Mat.TILES, lit, seed, true, 0.7f, doorColor = Color(0xFF7A2F28)); barrel(w / 2 - 0.7f, d / 2 + 0.6f); barrel(w / 2 - 1.6f, d / 2 + 0.55f); barrel(w / 2 - 1.1f, d / 2 + 0.6f, y = 0.9f); bench(-w * 0.3f, d / 2 + 0.7f, 0f)
                m.box(-2.4f, 3.3f, d / 2, -2.3f, 3.4f, d / 2 + 1.5f, IRON, floor = true); m.block(-2.35f, d / 2 + 1f, 0.1f, 1f, 2.35f, 3.15f, GILT, floor = true); m.block(-2.35f, d / 2 + 1f, 0.14f, 0.5f, 2.55f, 2.95f, OAK, floor = true) }
            Look.MANOR -> { house(w, d, 2, LIME, Mat.PLASTER, roof, Mat.TILES, lit, seed, true, 0.75f, doorColor = Color(0xFF7A2F28)); turret(w / 2 - 0.2f, d / 2 - 1.4f, 1.6f, 9.2f, roof, lit, seed); bush(-w / 2 + 0.6f, d / 2 + 0.7f, 0.7f, seed) }
            Look.TOWNHALL -> {
                m.block(0f, 0f, w + 0.3f, d + 0.3f, 0f, 0.5f, dark(ASHLAR), Mat.STONE); m.block(0f, 0f, w, d, 0.5f, 6.2f, LIME, Mat.PLASTER); long(w, d, 6.2f, 3.6f, TILE[0], LIME)
                for (side in 0..1) for (f in 0..1) for (q in listOf(-0.42f, -0.28f, 0.28f, 0.42f)) window(side, w, d, q * w, 1.3f + f * 2.7f, lit, seed + f, dark(DYE[1], 0.3f), flowers = f == 1 && side == 0)
                for (side in 0..3) { val l = if (side < 2) w else d; slab(side, w, d, -l / 2, 3.3f, l / 2, 3.55f, 0.09f, OAK); slab(side, w, d, -l / 2, 5.95f, l / 2, 6.2f, 0.09f, OAK); for (i in 0..4) { val u = (i / 4f - 0.5f) * (l - 0.24f); slab(side, w, d, u - 0.13f, 0.5f, u + 0.13f, 6.2f, 0.08f, OAK) } }
                m.at(0f, d / 2 - 0.4f) { block(0f, 0f, 4f, 4f, 0f, 12f, ASHLAR, Mat.STONE); for (y in listOf(4.6f, 8.2f)) block(0f, 0f, 4.3f, 4.3f, y, y + 0.25f, pale(ASHLAR), floor = true); block(0f, 0f, 4.7f, 4.7f, 12f, 12.4f, pale(ASHLAR), floor = true); round(0f, 0f, 12.4f, 3.3f, 14f, 1.7f, 4, TILE[0], Mat.TILES, cap = false, from = 0.785f, to = Mesh.TAU + 0.785f); round(0f, 0f, 14f, 1.7f, 18.6f, 0.03f, 4, TILE[0], Mat.TILES, cap = false, from = 0.785f, to = Mesh.TAU + 0.785f); ball(0f, 18.7f, 0f, 0.25f, 0.25f, 0.25f, GILT, n = 8)
                    door(0, 4f, 4f, 0f, 1.9f, 2.9f, Color(0xFF7A2F28)); window(0, 4f, 4f, 0f, 5.4f, lit, seed, ww = 1.3f, wh = 1.9f)
                    for (side in 0..3) at(0f, 0f, side * 1.5708f) { for (i in 0 until 20) { val a = Mesh.TAU * i / 20; val b = Mesh.TAU * (i + 1) / 20; tri(p3(0f, 10.2f, 2.06f), p3(sin(b) * 1.35f, 10.2f - cos(b) * 1.35f, 2.06f), p3(sin(a) * 1.35f, 10.2f - cos(a) * 1.35f, 2.06f), OAK); tri(p3(0f, 10.2f, 2.1f), p3(sin(a) * -1.15f, 10.2f - cos(a) * 1.15f, 2.1f), p3(sin(b) * -1.15f, 10.2f - cos(b) * 1.15f, 2.1f), Color(0xFFFFE7B0), Mat.PLAIN); tri(p3(0f, 10.2f, 2.08f), p3(sin(a) * 1.15f, 10.2f - cos(a) * 1.15f, 2.08f), p3(sin(b) * 1.15f, 10.2f - cos(b) * 1.15f, 2.08f), Color(0xFFFFE7B0)) }; box(-0.06f, 10.1f, 2.1f, 0.06f, 11.1f, 2.16f, IRON); box(0f, 10.14f, 2.1f, 0.7f, 10.26f, 2.16f, IRON) } }
                for (q in listOf(-4.6f, 4.6f)) m.at(q, d / 2 - 1.1f) { box(-0.8f, 6.2f, -1.4f, 0.8f, 8f, 0.3f, LIME, Mat.PLASTER); at(0f, -0.5f, y = 0f) { gable(1.6f, 1.7f, 8f, 1f, TILE[0], Mat.TILES, LIME, Mat.PLASTER, 0.25f, 0.12f) }; at(0f, 0f) { window(0, 1.6f, 0.6f, 0f, 6.7f, lit, seed, ww = 0.8f, wh = 1f) } }
                m.at(-w / 2 + 1.4f, d / 2 + 2.2f) { for (q in listOf(-1f, 1f)) block(q, 0f, 0.13f, 0.13f, 0f, 2.3f, OAK); box(-1f, 1f, -0.05f, 1f, 2.2f, 0.05f, BOARD, Mat.PLANKS); for (i in 0..3) box(-0.85f + i * 0.45f, 1.3f + (i % 2) * 0.25f, 0.05f, -0.5f + i * 0.45f, 1.8f + (i % 2) * 0.25f, 0.07f, LIME) }
            }
            Look.BLOCK -> {
                val n = 4 + seed % 3; val h = n * 2.9f + 1f; val c = listOf(Color(0xFF6D7382), Color(0xFF7E7484), Color(0xFF5F6F7C))[seed % 3]
                m.block(0f, 0f, w, d, 0f, h, c, Mat.PLASTER); m.block(0f, 0f, w + 0.4f, d + 0.4f, h, h + 0.35f, dark(c, 0.3f), floor = true); for (f in 1..n) m.block(0f, 0f, w + 0.14f, d + 0.14f, f * 2.9f + 0.2f, f * 2.9f + 0.36f, dark(c, 0.25f), floor = true)
                for (f in 0 until n) for (side in 0..3) for (i in 0..2) if (!(f == 0 && side == 0 && i == 1)) window(side, w, d, (i - 1) * 2.5f, f * 2.9f + 1.15f, (seed + f * 5 + side * 3 + i * 7) % 5 < 3, seed + f + i, ww = 1.5f, wh = 1.4f)
                door(0, w, d, 0f, 1.5f, 2.3f, dark(c, 0.55f), false)
                for (i in 0 until n - 1) { val g = glow(seed + 1); slab(0, w, d, w / 2 - 0.5f, 3.6f + i * 2.4f, w / 2 - 0.05f, 5.5f + i * 2.4f, 0.55f, g, Mat.GLOW) }; slab(0, w, d, -2.2f, 2.75f, 2.2f, 3.35f, 0.5f, glow(seed), Mat.GLOW); slab(0, w, d, -1.8f, 2.92f, 1.8f, 3.18f, 0.56f, dark(c, 0.7f))
                sprite(0f, w / 2 - 0.2f, 6f, d / 2 + 0.8f, 4.2f, glow(seed + 1)); sprite(0f, 0f, 3f, d / 2 + 0.9f, 3.2f, glow(seed)); m.block(1.6f, -1.2f, 2f, 1.8f, h + 0.35f, h + 1.8f, dark(c, 0.2f)); m.block(-2.2f, 0.6f, 0.1f, 0.1f, h, h + 3.6f, IRON); m.ball(-2.2f, h + 3.7f, 0.6f, 0.13f, 0.13f, 0.13f, DYE[0], Mat.GLOW, 6)
            }
            Look.TOWER -> { turret(0f, 0f, 2.5f, 9.5f, roof, lit, seed); m.at(0f, 0f) { door(0, 5.1f, 5.1f, 0f, 1.3f, 2.3f, OAK) } }
            Look.SPIRE -> {
                m.at(0f, -2.2f) { block(0f, 0f, 7f, 8.6f, 0f, 5.2f, pale(ASHLAR), Mat.STONE); gable(7f, 8.6f, 5.2f, 4.4f, TILE[1], Mat.TILES, pale(ASHLAR), Mat.STONE); for (side in 2..3) for (i in -1..1) { window(side, 7f, 8.6f, i * 2.6f, 1.7f, true, seed + i, ww = 1f, wh = 2.6f); slab(side, 7f, 8.6f, i * 2.6f + 1.1f, 0f, i * 2.6f + 1.55f, 4.4f, 0.5f, ASHLAR, Mat.STONE) } }
                m.at(0f, 4f) { block(0f, 0f, 4.4f, 4.4f, 0f, 10.5f, pale(ASHLAR), Mat.STONE); block(0f, 0f, 4.8f, 4.8f, 10.5f, 10.9f, ASHLAR, floor = true); round(0f, 0f, 10.9f, 3.2f, 19f, 0.03f, 4, TILE[1], Mat.TILES, cap = false, from = 0.785f, to = Mesh.TAU + 0.785f); ball(0f, 19.2f, 0f, 0.3f, 0.3f, 0.3f, GILT, n = 8); door(0, 4.4f, 4.4f, 0f, 1.7f, 2.9f, OAK); for (side in 0..3) window(side, 4.4f, 4.4f, 0f, 7.6f, true, seed, ww = 1.1f, wh = 2f); window(0, 4.4f, 4.4f, 0f, 4.2f, true, seed + 1, ww = 1.5f, wh = 1.7f) }
            }
            Look.HALL, Look.THEATRE -> {
                val c = pale(ASHLAR, 0.15f); for (i in 0..2) m.block(0f, 0.4f, w + 1.6f - i * 0.6f, d + 2.4f - i * 0.6f, i * 0.2f, i * 0.2f + 0.2f, pale(ASHLAR)); m.at(0f, -0.9f, y = 0.6f) { block(0f, 0f, w - 0.8f, d - 1.8f, 0f, 5f, c, Mat.STONE); for (side in 1..3) for (i in -1..1) window(side, w - 0.8f, d - 1.8f, i * 2.7f, 1.4f, lit, seed + i, ww = 1.2f, wh = 2.4f); door(0, w - 0.8f, d - 1.8f, 0f, 2f, 3.2f, if (look == Look.THEATRE) Color(0xFF7A2F28) else OAK); for (q in listOf(-1f, 1f)) window(0, w - 0.8f, d - 1.8f, q * 3.3f, 1.4f, lit, seed, ww = 1.3f, wh = 2.4f) }
                for (i in 0..5) column((i - 2.5f) * (w - 1f) / 5f, d / 2 + 0.2f, 5f, y = 0.6f); m.block(0f, 0f, w + 0.5f, d + 1.3f, 5.6f, 6.3f, pale(ASHLAR), Mat.PLASTER, floor = true); m.at(0f, 0f) { gable(w + 0.2f, d + 1f, 6.3f, 2.6f, roof, Mat.TILES, c, Mat.PLASTER, 0.35f) }
                if (look == Look.THEATRE) { m.ball(-0.8f, 7.3f, d / 2 + 0.6f, 0.55f, 0.65f, 0.2f, GILT); m.ball(0.8f, 7.1f, d / 2 + 0.6f, 0.55f, 0.65f, 0.2f, LIME); for (q in listOf(-1f, 1f)) slab(0, w, d + 1f, q * 4.6f - 0.5f, 1.6f, q * 4.6f + 0.5f, 5f, 0.1f, DYE[0]) } else m.round(0f, d / 2 + 0.5f, 0f, 0f, 0.01f, 0f, 3, GILT)
            }
            Look.BARN -> { house(w, d, 1, BOARD, Mat.PLANKS, TILE[5], Mat.TILES, lit, seed, true, 0.85f); slab(0, w, d, 0.6f, 0f, 3.8f, 2.7f, 0.16f, dark(BOARD, 0.25f), Mat.PLANKS); m.round(w / 2 + 1.1f, d / 2 - 0.6f, 0f, 0.8f, 1.1f, 0.8f, 14, Color(0xFFD4B25A), Mat.THATCH); crate(-w / 2 - 0.8f, d / 2 - 0.7f, 1f, 0.3f); for (i in 0..3) m.round(-w / 2 - 0.7f, -1.5f + i * 0.34f, 0f, 0.17f, 0.9f, 0.17f, 7, OAK) }
            Look.TREEHOUSE -> {
                m.round(0f, 0f, 0f, 1.5f, 0.9f, 0.95f, 10, OAK, Mat.PLANKS, cap = false); m.round(0f, 0f, 0.9f, 0.95f, 5.6f, 0.7f, 10, OAK, Mat.PLANKS); m.at(0f, 0f) { door(0, 2f, 1.9f, 0f, 0.9f, 1.5f, dark(OAK, 0.3f), false) }
                m.round(0f, 0f, 4.7f, 2.6f, 4.9f, 2.6f, 12, BOARD, Mat.PLANKS); m.round(0f, 0f, 4.6f, 1f, 4.7f, 2.6f, 12, dark(BOARD, 0.3f), cap = false); m.at(0f, 0.3f, y = 4.9f) { block(0f, 0f, 3f, 2.8f, 0f, 2.1f, LIME, Mat.PLASTER); window(0, 3f, 2.8f, 0.6f, 0.6f, true, seed, ww = 0.8f, wh = 0.9f); window(2, 3f, 2.8f, 0f, 0.6f, true, seed, ww = 0.8f, wh = 0.9f); slab(0, 3f, 2.8f, -1f, 0f, -0.3f, 1.5f, 0.08f, Color(0xFF7A4B8B), Mat.PLANKS); round(0f, 0f, 2.1f, 2.5f, 4.3f, 0.05f, 6, Color(0xFF7A4B8B), Mat.TILES, cap = false) }
                for (i in 0..7) { val a = i * 0.785f + 0.3f; m.lump(sin(a) * 2.7f, 6.9f + (i % 3) * 0.7f, cos(a) * 2.5f - 1f, 1.35f, if (i % 2 == 0) leaf else leafLight, Mat.LEAF, seed + i) }; m.lump(0f, 9.3f, -1.2f, 2f, leaf, Mat.LEAF, seed + 20)
                for (i in 0..8) m.box(1.0f, 0.4f + i * 0.5f, 1.15f, 1.6f, 0.47f + i * 0.5f, 1.23f, BOARD, floor = true); for (x in listOf(1.0f, 1.6f)) m.box(x - 0.04f, 0f, 1.14f, x + 0.04f, 4.9f, 1.24f, OAK)
            }
            Look.LOOKOUT -> { for (a in listOf(-1f, 1f)) for (b in listOf(-1f, 1f)) m.quad(p3(a * 1.9f - 0.13f, 0f, b * 1.9f), p3(a * 1.9f + 0.13f, 0f, b * 1.9f), p3(a * 1.3f + 0.13f, 8f, b * 1.3f), p3(a * 1.3f - 0.13f, 8f, b * 1.3f), OAK).also { m.block(a * 1.6f, b * 1.6f, 0.28f, 0.28f, 0f, 8f, OAK) }; m.block(0f, 0f, 4f, 4f, 8f, 8.25f, BOARD, Mat.PLANKS, floor = true); for (a in 0..3) m.at(0f, 0f, a * 1.5708f) { box(-2f, 9.1f, 1.9f, 2f, 9.2f, 2f, OAK, floor = true); for (i in 0..4) block(-1.9f + i * 0.95f, 1.95f, 0.09f, 0.09f, 8.25f, 9.1f, OAK); quad(p3(-1.6f, 1f, 1.6f), p3(-1.4f, 1f, 1.6f), p3(1.6f, 6f, 1.6f), p3(1.4f, 6f, 1.6f), OAK) }; m.block(0f, 0f, 2.6f, 2.6f, 8.25f, 10.4f, BOARD, Mat.PLANKS); m.round(0f, 0f, 10.3f, 2.9f, 12.3f, 0.05f, 4, roof, Mat.TILES, cap = false, from = 0.785f, to = Mesh.TAU + 0.785f); for (i in 0..15) m.box(-0.35f, 0.3f + i * 0.5f, 1.86f, 0.35f, 0.36f + i * 0.5f, 1.94f, BOARD, floor = true); m.at(0f, 0f, y = 8.25f) { window(0, 2.6f, 2.6f, 0f, 0.7f, lit, seed) } }
            Look.DOME -> { m.round(0f, 0f, 0f, 3.6f, 5f, 3.4f, 20, ASHLAR, Mat.STONE); m.round(0f, 0f, 5f, 3.7f, 5.4f, 3.7f, 20, pale(ASHLAR)); m.ball(0f, 5.4f, 0f, 3.4f, 3.4f, 3.4f, Color(0xFF7C95A3), n = 20, low = 0.5f); m.at(0f, 0f) { door(0, 7f, 6.9f, 0f, 1.4f, 2.4f, OAK); for (a in listOf(1.2f, -1.2f, 2.5f)) at(0f, 0f, a) { window(0, 7f, 6.8f, 0f, 2f, lit, seed) } }; m.block(0f, 0.9f, 0.9f, 3.4f, 6.4f, 8.75f, dark(IRON), 0f); m.quad(p3(-0.2f, 7.5f, 1f), p3(0.2f, 7.5f, 1f), p3(0.2f, 10f, 4.4f), p3(-0.2f, 10f, 4.4f), GILT); m.quad(p3(-0.2f, 8f, 0.8f), p3(-0.2f, 10.5f, 4.2f), p3(0.2f, 10.5f, 4.2f), p3(0.2f, 8f, 0.8f), GILT); m.quad(p3(0.2f, 7.5f, 1f), p3(0.2f, 8f, 0.8f), p3(0.2f, 10.5f, 4.2f), p3(0.2f, 10f, 4.4f), dark(GILT)); m.quad(p3(-0.2f, 8f, 0.8f), p3(-0.2f, 7.5f, 1f), p3(-0.2f, 10f, 4.4f), p3(-0.2f, 10.5f, 4.2f), dark(GILT)) }
            Look.STAGE -> { m.block(0f, 0f, w, d, 0f, 1f, BOARD, Mat.PLANKS); m.box(-w / 2, 1f, -d / 2, w / 2, 5f, -d / 2 + 0.2f, Color(0xFF3B3558)); for (x in listOf(-1f, 1f)) { m.block(x * (w / 2 - 0.2f), d / 2 - 0.3f, 0.3f, 0.3f, 1f, 5.2f, OAK); for (i in 0..4) m.round(x * (w / 2 - 0.5f - i * 0.28f), d / 2 - 0.5f, 1f, 0.2f, 5f, 0.16f, 6, if (i % 2 == 0) DYE[0] else dark(DYE[0]), cap = false) }
                for (j in 0..9) { val a = -w / 2 - 0.4f + j * (w + 0.8f) / 10; val b = a + (w + 0.8f) / 10; val c = if (j % 2 == 0) DYE[0] else LIME; val e = { x: Float -> 5.2f + 1.9f * (1f - kotlin.math.abs(x) / (w / 2 + 0.4f)) }; m.quad(p3(a, 5f, d / 2 + 0.5f), p3(b, 5f, d / 2 + 0.5f), p3(b, e(b), -0.2f), p3(a, e(a), -0.2f), c); m.quad(p3(b, 5f, -d / 2 - 0.4f), p3(a, 5f, -d / 2 - 0.4f), p3(a, e(a), -0.2f), p3(b, e(b), -0.2f), dark(c)); m.quad(p3(a, 4.55f, d / 2 + 0.52f), p3(b, 4.55f, d / 2 + 0.52f), p3(b, 5f, d / 2 + 0.5f), p3(a, 5f, d / 2 + 0.5f), c) }
                for (i in 0..8) { m.ball(-4f + i, 1.1f, d / 2 - 0.1f, 0.12f, 0.12f, 0.12f, Color(0xFFFFC873), Mat.GLOW, 6) }; sprite(0f, 0f, 2f, d / 2, 4f, Color(0xFFFFC873)); bench(-2f, d / 2 + 3.5f, 3.14f); bench(2f, d / 2 + 3.5f, 3.14f) }
            Look.BATH -> { m.at(-1f, -1.5f) { house(6f, 6f, 1, pale(ASHLAR), Mat.PLASTER, TILE[2], Mat.TILES, lit, seed, false, 0.8f, chimney = false) }; m.at(5.6f, 0f) { round(0f, 0f, 0f, 2.9f, 0.4f, 2.9f, 22, ASHLAR, Mat.STONE); disc(0f, 0f, 0.43f, 2.45f, 2.45f, Color(0xFF5FB4C4), Mat.WATER); for (i in 0..5) { val a = i * 1.047f; column(sin(a) * 2.75f, cos(a) * 2.75f, 2.9f, 0.2f) } }; for (i in 0..3) sprite(1f, 5f + i * 0.5f, 0.5f, i * 0.4f - 0.6f, 1.2f, Color(0xFFEFF6F8)) }
            Look.BUNKER -> { m.ball(0f, 0f, -0.6f, 5.6f, 3.6f, 4.2f, leaf, Mat.GRASS, 18, 0.5f); m.block(0f, 1.2f, 6.4f, 4.6f, 0f, 3f, Color(0xFF8D918F), Mat.PLASTER); m.block(0f, 1.2f, 6.9f, 5f, 3f, 3.4f, Color(0xFFA5A9A7), floor = true); m.at(0f, 3.5f) { for ((r, o, c) in listOf(Triple(1.35f, 0.08f, 0xFF4A4F52), Triple(1.15f, 0.2f, 0xFF7C898F), Triple(0.5f, 0.3f, 0xFF4A4F52))) for (i in 0 until 20) { val a = Mesh.TAU * i / 20; val b = Mesh.TAU * (i + 1) / 20; tri(p3(0f, 1.45f, o), p3(sin(b) * -r, 1.45f + cos(b) * r, o), p3(sin(a) * -r, 1.45f + cos(a) * r, o), Color(c)).also { tri(p3(0f, 1.45f, o), p3(sin(a) * -r, 1.45f + cos(a) * r, o), p3(sin(b) * -r, 1.45f + cos(b) * r, o), Color(c)) } } }; m.block(2f, 0f, 0.1f, 0.1f, 3.4f, 7.5f, IRON); m.ball(2f, 7.6f, 0f, 0.13f, 0.13f, 0.13f, DYE[0], Mat.GLOW, 6); m.round(-2f, 0f, 3.4f, 0.3f, 4.6f, 0.3f, 8, IRON) }
            Look.WINDMILL -> { m.round(0f, 0f, 0f, 2.9f, 0.6f, 2.8f, 16, dark(ASHLAR), Mat.STONE); m.round(0f, 0f, 0.6f, 2.7f, 8f, 1.7f, 16, LIME, Mat.PLASTER); m.round(0f, 0f, 3.2f, 3.4f, 3.4f, 3.4f, 16, BOARD, Mat.PLANKS); m.round(0f, 0f, 8f, 2.1f, 10.4f, 0.05f, 16, TILE[1], Mat.TILES, cap = false); for (i in 0..15) { val a = i * 0.3927f; m.block(sin(a) * 3.3f, cos(a) * 3.3f, 0.09f, 0.09f, 3.4f, 4.3f, OAK) }; m.round(0f, 0f, 4.25f, 3.36f, 4.35f, 3.36f, 16, OAK, cap = false); m.at(0f, 0f) { door(0, 5f, 5.3f, 0f, 1.2f, 2.2f, OAK); window(0, 4f, 4.1f, 0f, 5.2f, lit, seed) }; m.box(-0.2f, 7.4f, 0f, 0.2f, 7.8f, 2.5f, OAK, floor = true) }
            Look.RUINS -> { m.box(-4f, 0f, -1f, -3.2f, 4.6f, 0f, ASHLAR, Mat.STONE); m.box(-3.2f, 0f, -1f, -2.2f, 1.4f, 0f, ASHLAR, Mat.STONE); m.box(-2.2f, 0f, -1f, -0.8f, 3.4f, 0f, ASHLAR, Mat.STONE); m.box(-3.2f, 3f, -1f, -2.2f, 3.8f, 0f, ASHLAR, Mat.STONE, floor = true); for ((x, h) in listOf(1f to 3.2f, 2.8f to 1.4f, 4.4f to 4.4f)) { m.block(x, 0f, 1.1f, 1.1f, 0f, 0.3f, ASHLAR); m.round(x, 0f, 0.3f, 0.42f, h, 0.36f, 12, pale(ASHLAR), Mat.PLASTER) }; for (i in 0..6) m.lump(-3f + i * 1.2f, 0.1f, 1.2f + (i % 3) * 0.6f, 0.3f + (i % 2) * 0.2f, ASHLAR, Mat.ROCK, seed + i); for (i in 0..5) m.lump(-3.8f + (i % 2) * 0.4f, 0.5f + i * 0.7f, 0.05f, 0.35f, leaf, Mat.LEAF, seed + i) }
            Look.FOUNTAIN -> { fountain(true); for (i in 0..3) { val a = i * 1.5708f + 0.785f; bench(sin(a) * 6f, cos(a) * 6f, a + 3.1416f) } }
            Look.WELL -> { m.round(0f, 0f, 0f, 1.25f, 0.9f, 1.2f, 16, ASHLAR, Mat.STONE); m.disc(0f, 0f, 0.92f, 0.95f, 0.95f, Color(0xFF1E3F52), Mat.WATER); for (q in listOf(-1.1f, 1.1f)) m.block(q, 0f, 0.16f, 0.16f, 0f, 2.7f, OAK); m.round(0f, 0f, 2.6f, 2f, 3.7f, 0.05f, 4, roof, Mat.TILES, cap = false, from = 0.785f, to = Mesh.TAU + 0.785f); m.box(-1.1f, 2.1f, -0.07f, 1.1f, 2.24f, 0.07f, OAK, floor = true); m.block(0f, 0f, 0.03f, 0.03f, 1.4f, 2.1f, LIME); m.round(0f, 0f, 1.15f, 0.16f, 1.45f, 0.2f, 8, BOARD) }
            Look.STALLS -> { for (i in 0..4) { val a = i * 1.2566f + 0.63f; stall(sin(a) * 5.6f, cos(a) * 5.6f, a + 3.1416f, i) }; crate(0.8f, 0.2f, 0.9f, 0.3f, 1); crate(-0.4f, -0.4f, 0.8f, -0.2f, 3); barrel(0.2f, 1.1f) }
            Look.TENTS -> { for (i in 0..2) { val a = i * 2.0944f; m.at(sin(a) * 4.4f, cos(a) * 4.4f - 1f, a + 3.1416f) { val c = DYE[(i + seed) and 3]; for (j in 0..9) { val p = Mesh.TAU * j / 10; val q = Mesh.TAU * (j + 1) / 10; if (j == 0 || j == 9) continue; tri(p3(sin(p) * 2f, 0f, cos(p) * 2f), p3(sin(q) * 2f, 0f, cos(q) * 2f), p3(0f, 3.2f, 0f), if (j % 2 == 0) c else LIME); tri(p3(sin(q) * 2f, 0f, cos(q) * 2f), p3(sin(p) * 2f, 0f, cos(p) * 2f), p3(0f, 3.2f, 0f), dark(c, 0.5f)) }; block(0f, 0f, 0.1f, 0.1f, 0f, 3.9f, OAK) } }; m.at(0f, -1f) { for (i in 0..7) { val a = i * 0.785f; lump(sin(a) * 0.75f, 0.08f, cos(a) * 0.75f, 0.2f, ASHLAR, Mat.ROCK, i) }; for (i in 0..2) at(0f, 0f, i * 1.05f) { box(-0.6f, 0.05f, -0.09f, 0.6f, 0.22f, 0.09f, OAK) } }; for (i in 0..3) sprite(2f, (i - 1.5f) * 0.2f, 0.65f, -1f, 0.75f, Color(0xFFFF7A28)); sprite(0f, 0f, 0.8f, -1f, 4.5f, Color(0xFFFF9A48)); for (i in 0..1) sprite(1f, 0f, 1f, -1f, 0.7f, Color(0xFFBDB8B0)) }
            Look.LOT -> { m.disc(0f, 0f, 0.05f, 4f, 3.6f, Color(0xFFA88B62), Mat.PLASTER); fence(-3.6f, -3.2f, 3.6f, -3.2f); fence(-3.6f, -3.2f, -3.6f, 3.2f); fence(3.6f, -3.2f, 3.6f, 3.2f); for (i in 0..4) m.box(-1.6f, 0.08f + i * 0.13f, -1f + (i % 2) * 0.1f, 1.8f, 0.2f + i * 0.13f, 0.2f + (i % 2) * 0.1f, pale(BOARD, 0.2f), Mat.PLANKS, floor = true); m.block(-2.4f, 2.6f, 0.13f, 0.13f, 0f, 2f, OAK); m.box(-3.2f, 1.2f, 2.66f, -1.6f, 2.1f, 2.74f, LIME, Mat.PLANKS) }
            Look.FIELD -> { m.box(-5.5f, 0f, -4.6f, 5.5f, 0.08f, 4.6f, Color(0xFF8A6A44), Mat.PLASTER); val c = listOf(Color(0xFFE0B94F), Color(0xFF7FA84A), Color(0xFFB98BC4))[seed % 3]; for (r in 0..11) for (i in 0..21) { val x = -5.2f + i * 0.49f + Mesh.hash(i * 3f + r) * 0.2f; val z = -4.2f + r * 0.76f; val h = 0.8f + Mesh.hash(r * 5f + i) * 0.35f; m.tri(p3(x - 0.16f, 0f, z), p3(x + 0.16f, 0f, z), p3(x, h, z + 0.05f), c, Mat.LEAF); m.tri(p3(x, 0f, z - 0.16f), p3(x, 0f, z + 0.16f), p3(x + 0.05f, h, z), dark(c), Mat.LEAF) }; fence(-5.7f, 4.9f, -1f, 4.9f); fence(1f, 4.9f, 5.7f, 4.9f); fence(-5.7f, -4.9f, 5.7f, -4.9f); fence(-5.7f, -4.9f, -5.7f, 4.9f); fence(5.7f, -4.9f, 5.7f, 4.9f); m.at(2f, 1f) { block(0f, 0f, 0.1f, 0.1f, 0f, 2f, OAK); box(-0.8f, 1.4f, -0.05f, 0.8f, 1.5f, 0.05f, OAK); round(0f, 0f, 1f, 0.35f, 1.6f, 0.2f, 7, DYE[0]); ball(0f, 1.85f, 0f, 0.2f, 0.22f, 0.2f, Color(0xFFE0C890), n = 8); round(0f, 0f, 1.95f, 0.4f, 2.3f, 0.05f, 8, Color(0xFFB08A44)) } }
            Look.GARDEN -> { for (sx in listOf(-1f, 1f)) for (r in 0..2) { val x = sx * 2.9f; val z = -2.6f + r * 2.2f; m.block(x, z, 4f, 1.2f, 0f, 0.35f, Color(0xFF6B4A30), Mat.PLASTER); for (i in 0..7) { val fx = x - 1.75f + i * 0.5f; m.lump(fx, 0.45f, z + (i % 2) * 0.3f - 0.15f, 0.26f, leafLight, Mat.LEAF, i); m.ball(fx, 0.78f, z + (i % 2) * 0.3f - 0.15f, 0.14f, 0.12f, 0.14f, DYE[(r + (if (sx > 0) 2 else 0)) and 3], n = 6) } }; for (q in listOf(-1f, 1f)) { m.block(q * 0.95f, 4f, 0.16f, 0.16f, 0f, 2.4f, LIME); }; for (i in 0..8) { val a = 3.1416f * i / 8; m.lump(cos(a) * 1f, 2.3f + sin(a) * 0.8f, 4f, 0.3f, if (i % 3 == 0) DYE[0] else leaf, Mat.LEAF, i) }; for (i in 0..11) { m.lump(-5.4f + i * 0.98f, 0.5f, -4.2f, 0.62f, leaf, Mat.LEAF, i, 0.95f) }; bench(0f, -3.2f, 0f) }
            Look.WATERSIDE -> { m.disc(0f, 0f, 0.035f, 7.6f, 6f, Color(0xFFCDB98C), Mat.PLASTER, 36); m.disc(0f, 0f, 0.06f, 6.9f, 5.3f, Color(0xFF2F6F8F), Mat.WATER, 36); m.box(-0.8f, 0.32f, 1.6f, 0.8f, 0.44f, 6.4f, BOARD, Mat.PLANKS, floor = true); for (i in 0..3) for (q in listOf(-0.7f, 0.7f)) m.round(q, 1.8f + i * 1.5f, 0f, 0.1f, 0.75f, 0.1f, 6, OAK)
                m.at(2.6f, 1.2f, 0.5f) { for (q in listOf(-1f, 1f)) quad(p3(q * 0.35f, 0.02f, q * 1.1f), p3(q * 0.35f, 0.02f, -q * 1.1f), p3(q * 0.62f, 0.55f, -q * 1.4f), p3(q * 0.62f, 0.55f, q * 1.4f), OAK, Mat.PLANKS); for (q in listOf(-1f, 1f)) { tri(p3(-0.62f * q, 0.55f, 1.4f * q), p3(0.62f * q, 0.55f, 1.4f * q), p3(0f, 0.6f, 2f * q), OAK); tri(p3(-0.35f * q, 0.02f, 1.1f * q), p3(0.35f * q, 0.02f, 1.1f * q), p3(0f, 0.6f, 2f * q), OAK) }; box(-0.55f, 0.36f, -0.2f, 0.55f, 0.42f, 0.2f, BOARD, floor = true) }
                for (i in 0..22) { val a = 1.9f + Mesh.hash(i * 1.3f) * 2.6f; val x = sin(a) * 6.4f; val z = cos(a) * 4.9f; val h = 1f + Mesh.hash(i * 2.7f) * 0.7f; m.round(x, z, 0f, 0.035f, h, 0.02f, 4, leaf, Mat.LEAF); m.round(x, z, h - 0.1f, 0.07f, h + 0.25f, 0.06f, 5, OAK) }; for (i in 0..6) { val a = i * 0.9f + 3.4f; m.disc(sin(a) * 4f, cos(a) * 3f, 0.08f, 0.4f, 0.4f, leafLight, Mat.PLAIN, 9); if (i % 2 == 0) m.lump(sin(a) * 4f, 0.16f, cos(a) * 3f, 0.14f, Color(0xFFF2A9C4), 0f, i) } }
            Look.CRATER -> { for (i in 0 until 26) { val a = Mesh.TAU * i / 26; m.lump(sin(a) * 6f, 0.2f, cos(a) * 5f, 0.9f + Mesh.hash(i * 1.7f) * 0.5f, Color(0xFF7B6A55), Mat.ROCK, i, 0.8f) }; m.disc(0f, 0f, 0.05f, 5.6f, 4.7f, Color(0xFF2F5A38), Mat.PLASTER); m.disc(0f, 0f, 0.08f, 3f, 2.4f, Color(0xFF6FE07A), Mat.GLOW); for (i in 0..8) { val a = i * 2.4f; val r = 1f + i * 0.35f; val h = 1.2f + Mesh.hash(i * 3.1f) * 2.6f; m.at(sin(a) * r, cos(a) * r, a) { round(0f, 0f, 0f, 0.36f, h * 0.7f, 0.42f, 6, Color(0xFF63D89A), Mat.GLOW, cap = false); round(0f, 0f, h * 0.7f, 0.42f, h, 0.02f, 6, Color(0xFF8BF0B8), Mat.GLOW, cap = false) } }; sprite(0f, 0f, 1.4f, 0f, 7f, Color(0xFF63F0A0)) }
            Look.GROVE -> for (i in 0..9) { val a = i * 2.4f; val r = 2f + i * 0.62f; tree(sin(a) * r, cos(a) * r - 1f, 0.95f + (i % 3) * 0.2f, seed + i, i % 2 == 0 && leaf.green > leaf.red * 1.3f) }
            Look.GATE -> gate(true)
        }
    }

    /** Two towers, an arch between them, the doors open. [arms]: short walls to both sides, where no city wall meets it. */
    fun gate(arms: Boolean) {
        for (q in listOf(-1f, 1f)) { turret(q * 4f, 0f, 1.7f, 7.6f, TILE[1], true, 1 + q.toInt()); if (arms) m.at(q * 8.6f, 0f) { rampart(5.8f, 4.2f) }
            m.at(q * 1.95f, 1f, q * 1.25f) { box(-0.9f, 0f, -0.08f, 0.9f, 3.3f, 0.08f, OAK, Mat.PLANKS); for (y in listOf(0.7f, 2.4f)) box(-0.9f, y, -0.11f, 0.9f, y + 0.12f, 0.11f, IRON) } }
        for (i in 0..9) { val a = 3.1416f * i / 10; val b = 3.1416f * (i + 1) / 10; val e = { t: Float -> 3f + sin(t) * 1.5f }; val x0 = cos(a) * 2.5f; val x1 = cos(b) * 2.5f; for (z in listOf(1f, -1f)) { val p = p3(x1, e(b), z); val r = p3(x0, e(a), z); val t = p3(x0, 6.2f, z); val v = p3(x1, 6.2f, z); if (z > 0) m.quad(p, r, t, v, ASHLAR, Mat.STONE, u0 = x1, v0 = e(b)) else m.quad(r, p, v, t, ASHLAR, Mat.STONE, u0 = x1, v0 = e(b)) }; m.quad(p3(x0, e(a), 1f), p3(x1, e(b), 1f), p3(x1, e(b), -1f), p3(x0, e(a), -1f), dark(ASHLAR), Mat.STONE) }
        m.box(-2.6f, 6.2f, -1.1f, 2.6f, 6.4f, 1.1f, pale(ASHLAR), Mat.STONE); for (i in 0..3) for (z in listOf(-0.9f, 0.9f)) m.block(-1.9f + i * 1.27f, z, 0.7f, 0.35f, 6.4f, 7.1f, ASHLAR, Mat.STONE); m.box(-0.8f, 4.1f, 1.02f, 0.8f, 6.1f, 1.08f, DYE[0]); m.ball(0f, 5.2f, 1.1f, 0.4f, 0.4f, 0.08f, GILT)
        for (q in listOf(-1f, 1f)) sprite(0f, q * 2.4f, 3.4f, 1.6f, 2.2f, glow(0))
    }
    /** A stretch of city wall along x, with battlements. */
    fun rampart(l: Float, h: Float) {
        m.box(-l / 2, 0f, -0.8f, l / 2, h, 0.8f, ASHLAR, Mat.STONE); m.box(-l / 2, 0f, -1f, l / 2, 0.7f, 1f, dark(ASHLAR), Mat.STONE); m.box(-l / 2, h, -1f, l / 2, h + 0.25f, 1f, pale(ASHLAR), floor = true)
        val n = (l / 1.7f).toInt().coerceAtLeast(1); for (i in 0 until n) for (z in listOf(-0.82f, 0.82f)) m.block(-l / 2 + (i + 0.5f) * l / n, z, 0.95f, 0.34f, h + 0.25f, h + 1.05f, ASHLAR, Mat.STONE)
    }

    companion object {
        /** The figure of the first prototype, 1.75 m tall and without elbows; it lives on in the toy world ([Skin.TOY]). */
        fun toy(): FloatArray { val m = Mesh()
            for ((x, p) in listOf(0.12f to 1f, -0.12f to 2f)) { m.round(x, 0f, 0.1f, 0.09f, 0.66f, 0.12f, 8, IRON, Mat.CLOTH_DARK, part = p); m.ball(x, 0.1f, 0.05f, 0.1f, 0.1f, 0.17f, Color(0xFF3A2A1E), n = 8, part = p) }
            m.round(0f, 0f, 0.5f, 0.33f, 0.86f, 0.23f, 14, LIME, Mat.CLOTH, cap = false, part = 0f); m.round(0f, 0f, 0.5f, 0.345f, 0.56f, 0.33f, 14, GILT, cap = false, part = 0f); m.round(0f, 0f, 0.84f, 0.235f, 0.93f, 0.235f, 14, Color(0xFF4A3020), cap = false, part = 0f); m.ball(0f, 0.885f, 0.235f, 0.05f, 0.05f, 0.03f, GILT, n = 6, part = 0f)
            m.round(0f, 0f, 0.93f, 0.235f, 1.2f, 0.25f, 14, LIME, Mat.CLOTH, cap = false, part = 0f); m.round(0f, 0f, 1.2f, 0.25f, 1.32f, 0.09f, 14, LIME, Mat.CLOTH, part = 0f)
            m.round(0f, -0.05f, 0.34f, 0.42f, 1.24f, 0.27f, 12, LIME, Mat.CLOTH_DARK, cap = false, from = 1.75f, to = 4.53f, part = 0f); m.round(0f, -0.02f, 1.2f, 0.3f, 1.34f, 0.17f, 14, LIME, Mat.CLOTH_DARK, cap = false, part = 0f)   // cloak and collar
            for ((x, p) in listOf(0.31f to 3f, -0.31f to 4f)) { m.round(x, 0f, 0.74f, 0.085f, 1.2f, 0.1f, 8, LIME, Mat.CLOTH, part = p); m.ball(x, 1.2f, 0f, 0.11f, 0.1f, 0.11f, LIME, Mat.CLOTH, 8, part = p); m.ball(x, 0.68f, 0.01f, 0.075f, 0.085f, 0.075f, LIME, Mat.SKIN, 8, part = p) }
            m.round(0f, 0f, 1.28f, 0.08f, 1.38f, 0.08f, 8, LIME, Mat.SKIN, cap = false, part = 0f); m.ball(0f, 1.56f, 0f, 0.22f, 0.235f, 0.215f, LIME, Mat.SKIN, 16, part = 0f); m.ball(0f, 1.52f, 0.215f, 0.028f, 0.03f, 0.035f, LIME, Mat.SKIN, 6, part = 0f)
            for (x in listOf(-0.08f, 0.08f)) { m.ball(x, 1.575f, 0.193f, 0.032f, 0.042f, 0.018f, Color(0xFF241A14), n = 8, part = 0f); m.ball(x + 0.012f, 1.59f, 0.21f, 0.01f, 0.012f, 0.006f, Color.White, n = 6, part = 0f) }
            m.ball(0f, 1.6f, -0.035f, 0.245f, 0.245f, 0.235f, LIME, Mat.HAIR, 16, 0.42f, 1f, part = 0f); m.ball(0f, 1.52f, -0.09f, 0.22f, 0.25f, 0.18f, LIME, Mat.HAIR, 14, part = 0f)
            // Hats, of which the shader shows one: 11 a hood, 12 a wide hat, 13 a helmet, 14 long hair.
            m.ball(0f, 1.58f, -0.05f, 0.285f, 0.3f, 0.27f, LIME, Mat.CLOTH_DARK, 16, 0.38f, 1f, part = 11f); m.ball(0f, 1.62f, -0.24f, 0.13f, 0.13f, 0.17f, LIME, Mat.CLOTH_DARK, 10, part = 11f)
            m.round(0f, 0f, 1.7f, 0.42f, 1.72f, 0.42f, 18, Color(0xFF6B4A2C), part = 12f); m.round(0f, 0f, 1.72f, 0.24f, 1.96f, 0.16f, 14, Color(0xFF6B4A2C), part = 12f); m.round(0f, 0f, 1.72f, 0.25f, 1.78f, 0.24f, 14, DYE[0], cap = false, part = 12f)
            m.ball(0f, 1.62f, 0f, 0.265f, 0.27f, 0.265f, Color(0xFFA9B0B6), 0f, 16, 0.52f, 1f, part = 13f); m.round(0f, 0f, 1.6f, 0.275f, 1.66f, 0.275f, 16, GILT, cap = false, part = 13f); m.round(0f, 0f, 1.88f, 0.05f, 2.08f, 0.02f, 6, DYE[0], part = 13f)
            m.ball(0f, 1.36f, -0.13f, 0.21f, 0.34f, 0.12f, LIME, Mat.HAIR, 14, part = 14f)
            return m.trimmed() }
        /** Four legs, a tail, ears. */
        fun pet(): FloatArray { val m = Mesh()
            m.ball(0f, 0.5f, 0f, 0.2f, 0.2f, 0.42f, LIME, Mat.CLOTH, 14, part = 0f); m.ball(0f, 0.78f, 0.42f, 0.19f, 0.18f, 0.19f, LIME, Mat.CLOTH, 14, part = 0f); m.ball(0f, 0.72f, 0.6f, 0.08f, 0.07f, 0.09f, LIME, Mat.SKIN, 8, part = 0f); m.ball(0f, 0.75f, 0.69f, 0.03f, 0.025f, 0.02f, IRON, n = 6, part = 0f)
            for (x in listOf(-1f, 1f)) { m.round(x * 0.11f, 0.38f, 0.9f, 0.075f, 1.12f, 0.01f, 5, LIME, Mat.CLOTH_DARK, part = 0f); m.ball(x * 0.08f, 0.82f, 0.585f, 0.028f, 0.034f, 0.02f, Color(0xFF1C1512), n = 6, part = 0f); m.round(x * 0.11f, 0.26f, 0f, 0.05f, 0.45f, 0.07f, 7, LIME, Mat.CLOTH_DARK, part = if (x > 0) 1f else 2f); m.round(x * 0.11f, -0.26f, 0f, 0.05f, 0.45f, 0.07f, 7, LIME, Mat.CLOTH_DARK, part = if (x > 0) 2f else 1f) }
            for (i in 0..4) m.ball(0f, 0.6f + i * 0.09f, -0.42f - i * 0.05f, 0.05f, 0.07f, 0.05f, LIME, Mat.CLOTH_DARK, 6, part = 0f); return m.trimmed() }
        /** The four sails of a mill, turning about z. */
        fun sails(): FloatArray { val m = Mesh()
            for (i in 0..3) { val a = i * 1.5708f; val c = cos(a); val s = sin(a); fun p(x: Float, y: Float, z: Float) = p3(x * c - y * s, x * s + y * c, z)
                m.quad(p(-0.09f, 0f, 0f), p(0.09f, 0f, 0f), p(0.07f, 5.4f, 0f), p(-0.07f, 5.4f, 0f), OAK); m.quad(p(0.09f, 0f, -0.02f), p(-0.09f, 0f, -0.02f), p(-0.07f, 5.4f, -0.02f), p(0.07f, 5.4f, -0.02f), OAK); m.quad(p(0.09f, 1f, 0.01f), p(1.25f, 1f, 0.12f), p(1.25f, 5.3f, 0.12f), p(0.09f, 5.3f, 0.01f), LIME); m.quad(p(1.25f, 1f, 0.11f), p(0.09f, 1f, 0f), p(0.09f, 5.3f, 0f), p(1.25f, 5.3f, 0.11f), dark(LIME)); for (j in 0..4) m.quad(p(0f, 1f + j * 1.05f, 0.14f), p(1.28f, 1f + j * 1.05f, 0.14f), p(1.28f, 1.09f + j * 1.05f, 0.14f), p(0f, 1.09f + j * 1.05f, 0.14f), OAK) }
            m.ball(0f, 0f, 0.1f, 0.3f, 0.3f, 0.25f, IRON, n = 8); return m.trimmed() }
    }
}
