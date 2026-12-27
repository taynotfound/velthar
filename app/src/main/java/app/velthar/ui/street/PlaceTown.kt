package app.velthar.ui.street

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.velthar.ui.Look
import app.velthar.ui.Room
import app.velthar.ui.Site
import app.velthar.ui.landOf
import app.velthar.ui.street.Mesh.Companion.p3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A place under the open sky, seen from close by: the market with all its stalls, the lake with a jetty to walk out on, the
 * gate from in front. You come in from the south (+z) and look north, as in [RoomTown]; the middle is at 0.
 */
internal class PlaceTown(val room: Room, val seed: Int, override val world: String, exit: String, feast: Boolean = false) : Ground {
    private val land = landOf(world); private val city = world == "neonia"; private val dust = world == "aschezeit"
    override val stands = mutableListOf<Stand>(); override val solids = mutableListOf<Solid>(); override val lamps = mutableListOf<Lamp>(); override val mills = emptyList<FloatArray>()
    override val ways = emptyList<Pair<Offset, Offset>>(); override val bounds = Rect(-R, -R, R, R)
    override val spots = mutableListOf<Spot>(); private val sit = mutableListOf<Spot>(); override val waters = mutableListOf<FloatArray>()
    override val mesh: FloatArray; override val tiles: List<Tile>; override val sprites: FloatArray
    /** Where you stand when you come. */
    val start = Offset(0f, if (room == Room.LOOKOUT) -8.2f else R - 5.5f)

    private val m = Mesh(); private val light = Mesh(); private var ox = 0f; private var oz = 0f; private var oy = 0f; private var oyaw = 0f
    private val b = Builder(m, { kind, x, y, z, size, c -> val co = cos(oyaw); val si = sin(oyaw); light.halo(kind, ox + co * x + si * z, oy + y, oz - si * x + co * z, size, c, Mesh.hash(x * 3f + z * 7f + ox + oz)) }, { land.glow[Math.floorMod(it, land.glow.size)] }, land.leaf, land.leafLight)
    private val warm = Color(0xFFFFC27A)
    private val paved = room in setOf(Room.MARKET, Room.PLAZA, Room.STAGE)
    /** Patches where nothing grows: middle and radius. */
    private val bare = mutableListOf<Triple<Float, Float, Float>>()

    init {
        terrain()
        when (room) {
            Room.MARKET -> market(); Room.WOODS -> woods(); Room.WATERSIDE -> lake(); Room.GARDEN -> garden(); Room.GATEWAY -> gateway()
            Room.PLAZA -> plaza(); Room.CAMP -> camp(); Room.RUINS -> ruins(); Room.STAGE -> stage(); else -> lookout()
        }
        if (feast) feast()
        wayOut(exit)
        green()
        Tiles.of(m.trimmed()).let { mesh = it.first; tiles = it.second }; sprites = light.trimmed()
    }

    // ---- the ground
    /** Flat where you walk; a basin for the lake, a valley all round for the lookout, hills behind everything else. */
    private fun height(x: Float, z: Float): Float {
        val r = hypot(x, z)
        if (room == Room.LOOKOUT) { val k = ((r - R - 1f) / 26f).coerceIn(0f, 1f); val fall = -13f * k * k * (3f - 2f * k); val out = ((r - 165f) / 110f).coerceIn(0f, 1.8f); return fall + out * out * (20f + 9f * sin(x * 0.03f) + 7f * cos(z * 0.026f)) }
        val out = ((r - 48f) / 90f).coerceIn(0f, 1.6f); val hills = out * out * (13f + 7f * sin(x * 0.031f + seed) + 6f * cos(z * 0.027f))
        if (room == Room.WATERSIDE) { val q = shore(x, z); if (q < 1f) return -1.3f * ((1f - q) * 5f).coerceAtMost(1f) }
        return hills
    }
    /** Below 1 inside the lake. */
    private fun shore(x: Float, z: Float) = hypot(x / 27f, (z + 24.5f) / 20f) + 0.02f * sin(x * 0.7f)
    private fun terrain() {
        val rings = List(27) { it * 1.5f } + listOf(42f, 46f, 51f, 57f, 64f, 73f, 84f, 97f, 112f, 130f, 152f, 178f, 210f, 250f, 300f, 380f); val n = 80
        fun p(r: Float, i: Int): FloatArray { val a = Mesh.TAU * i / n; val x = sin(a) * r; val z = cos(a) * r; return p3(x, height(x, z), z) }
        for (k in 0 until rings.size - 1) for (i in 0 until n) {
            val a = p(rings[k], i); val b = p(rings[k + 1], i); val d = p(rings[k + 1], i + 1); val e = p(rings[k], i + 1)
            val sand = room == Room.WATERSIDE && shore((a[0] + d[0]) / 2, (a[2] + d[2]) / 2) < 1.09f
            val c = if (sand) Color(0xFFD8C698) else lerp(land.near, land.far, (rings[k] / 200f).coerceAtMost(1f)); val mat = if (sand) Mat.PLASTER else Mat.GRASS
            m.tri(a, b, d, c, mat); if (k > 0) m.tri(a, d, e, c, mat)
        }
        if (paved) { m.disc(0f, 0f, 0.02f, R + 1.6f, R + 1.6f, dark(land.edge, 0.06f), Mat.COBBLE, 64); m.disc(0f, 0f, 0.04f, R + 0.9f, R + 0.9f, if (city) land.pave else dark(land.path, 0.1f), Mat.COBBLE, 64); bare += Triple(0f, 0f, R + 1.6f) }
        mountains(m, land.far)
    }
    /** A trodden path along [points]. */
    private fun path(w: Float, vararg points: Pair<Float, Float>) {
        val c = dark(land.path, 0.12f); val edge = dark(land.edge, 0.06f)
        points.toList().zipWithNext().forEachIndexed { i, (p, q) -> val l = hypot(q.first - p.first, q.second - p.second); val nx = -(q.second - p.second) / l; val nz = (q.first - p.first) / l
            for ((k, half) in listOf(w + 0.35f, w).withIndex()) { val y = 0.02f + k * 0.022f + i * 0.0008f; val col = if (k == 0) edge else c; m.quad(p3(p.first + nx * half, y, p.second + nz * half), p3(q.first + nx * half, y, q.second + nz * half), p3(q.first - nx * half, y, q.second - nz * half), p3(p.first - nx * half, y, p.second - nz * half), col, Mat.COBBLE); m.disc(q.first, q.second, y + 0.0004f, half, half, col, Mat.COBBLE, 20) }
            val steps = (l / 1.4f).toInt().coerceAtLeast(1); for (s in 0..steps) bare += Triple(p.first + (q.first - p.first) * s / steps, p.second + (q.second - p.second) * s / steps, w + 0.5f) }
    }

    // ---- small helpers
    private fun put(x: Float, z: Float, yaw: Float = 0f, y: Float = 0f, scale: Float = 1f, block: Builder.() -> Unit) { ox = x; oz = z; oy = y; oyaw = yaw; m.at(x, z, yaw, y, scale) { b.block() }; ox = 0f; oz = 0f; oy = 0f; oyaw = 0f }
    private fun solid(x: Float, z: Float, hw: Float, hd: Float, h: Float, yaw: Float = 0f, round: Boolean = false) { solids += Solid(x, z, hw, hd, yaw, h, round); bare += Triple(x, z, if (round) hw + 0.2f else hypot(hw, hd) * 0.9f + 0.2f) }
    private fun shine(x: Float, y: Float, z: Float, reach: Float, c: Color = land.glow[0]) { lamps += Lamp(x, y, z, c, reach) }
    private fun lamp(x: Float, z: Float, i: Int, yaw: Float = atan2(z, -x)) { put(x, z, yaw) { lamppost(0f, 0f, i, 0f) }; solid(x, z, 0.16f, 0.16f, 1.1f, round = true); shine(x + cos(yaw) * 0.7f, 2.8f, z - sin(yaw) * 0.7f, 12f, land.glow[Math.floorMod(i, land.glow.size)]) }
    private fun tree(x: Float, z: Float, s: Float, i: Int, pine: Boolean = land.pines && i % 3 == 0) { b.tree(x, z, s, i, pine, land.blossom?.takeIf { i % 5 == 0 }, height(x, z) - 0.05f, fine = hypot(x, z) < 23f); if (abs(x) < R + 1 && abs(z) < R + 1) solid(x, z, 0.32f * s, 0.32f * s, 2.4f, round = true) }
    private fun bush(x: Float, z: Float, r: Float, i: Int) { b.bush(x, z, r, i); if (abs(x) < R && abs(z) < R) solid(x, z, r, r, 0.9f, round = true) }
    private fun house(x: Float, z: Float, look: Look, i: Int) { val yaw = atan2(-x, -z); put(x, z, yaw, height(x, z)) { build(if (city) Look.BLOCK else look, Math.floorMod(seed + i * 7, 97), true) }; val d = sizeOf(if (city) Look.BLOCK else look); solid(x, z, d[0] / 2, d[1] / 2, d[2], yaw); shine(x + sin(yaw) * (d[1] / 2 + 1f), 2.3f, z + cos(yaw) * (d[1] / 2 + 1f), 9f, land.glow[Math.floorMod(i, land.glow.size)]) }
    /** Houses in a half circle round the place, with their doors towards it; none in the way you came. */
    private fun row(r: Float, vararg looks: Look) { looks.forEachIndexed { i, l -> val a = PI.toFloat() + (i - (looks.size - 1) / 2f) * (4.5f / looks.size); house(sin(a) * r, cos(a) * r, l, i) } }
    private fun barrels(x: Float, z: Float) { b.barrel(x, z); b.barrel(x + 0.85f, z + 0.15f); b.barrel(x + 0.42f, z + 0.05f, y = 0.9f); solid(x + 0.42f, z + 0.1f, 0.9f, 0.5f, 1.8f) }
    private fun crate(x: Float, z: Float, i: Int) { b.crate(x, z, 0.9f, i * 0.6f, i % 4); solid(x, z, 0.5f, 0.5f, 0.8f, i * 0.6f) }
    private fun bench(x: Float, z: Float, yaw: Float) { b.bench(x, z, yaw); solid(x, z, 0.95f, 0.3f, 0.9f, yaw); for (q in listOf(-0.42f, 0.42f)) sit += Spot(Offset(x + cos(yaw) * q, z - sin(yaw) * q), yaw, Act.SIT) }
    private fun log(x: Float, z: Float, yaw: Float, l: Float = 1.8f) { put(x, z, yaw) { m.box(-l / 2, 0.08f, -0.2f, l / 2, 0.42f, 0.2f, OAK, Mat.PLANKS); for (q in listOf(-l / 2, l / 2)) m.box(q - 0.02f, 0.12f, -0.16f, q + 0.02f, 0.38f, 0.16f, pale(BOARD, 0.2f)) }; solid(x, z, l / 2, 0.24f, 0.5f, yaw); val n = Offset(sin(yaw), cos(yaw)); val to = if (n.x * -x + n.y * (-3.5f - z) > 0) yaw else yaw + PI.toFloat(); for (q in listOf(-0.45f, 0.45f)) sit += Spot(Offset(x + cos(yaw) * q, z - sin(yaw) * q), to, Act.SIT) }
    private fun fire(x: Float, z: Float, s: Float = 1f) { put(x, z) { for (i in 0..8) m.lump(sin(i * 0.698f) * 0.72f * s, 0.1f, cos(i * 0.698f) * 0.72f * s, 0.2f * s, ASHLAR, Mat.ROCK, i, 0.8f); for (i in 0..3) m.at(0f, 0f, i * 0.785f, 0.1f) { box(-0.5f * s, 0f, -0.07f, 0.5f * s, 0.14f, 0.07f, OAK, Mat.PLANKS) }; for (i in 0..2) sprite(2f, (i - 1) * 0.16f * s, 0.62f * s + i % 2 * 0.16f, 0.05f * i, 0.62f * s, Color(0xFFFF8A35)); sprite(0f, 0f, 0.7f, 0f, 2.4f * s, warm); sprite(1f, 0f, 1.2f, 0f, 0.7f, Color(0xFFB9B4AC)) }; solid(x, z, 0.85f * s, 0.85f * s, 0.6f, round = true); shine(x, 1.1f, z, 13f, Color(0xFFFF9A4A)) }
    private fun rock(x: Float, z: Float, r: Float, i: Int) { m.lump(x, r * 0.35f, z, r, ASHLAR, Mat.ROCK, i, 0.8f); if (r > 0.45f) solid(x, z, r * 0.85f, r * 0.85f, r, round = true) }
    private fun pole(x: Float, z: Float, h: Float) { m.round(x, z, 0f, 0.08f, h, 0.05f, 7, OAK, Mat.PLANKS); m.ball(x, h + 0.06f, z, 0.09f, 0.09f, 0.09f, GILT, n = 7); solid(x, z, 0.12f, 0.12f, 1.1f, round = true) }
    private fun string(x0: Float, z0: Float, x1: Float, z1: Float, h: Float, lit: Boolean = false) = garland(m, light, land, x0, z0, x1, z1, h, lit, seed, city)
    private fun spots(vararg p: Pair<Float, Float>, towards: Offset? = null, warmth: Offset? = null) { p.forEachIndexed { i, (x, z) -> spots += Spot(Offset(x, z), if (towards != null) atan2(towards.x - x, towards.y - z) else if (i % 2 == 0) 0.5f else -0.6f, if (warmth != null && hypot(warmth.x - x, warmth.y - z) < 3.4f && i % 2 == 0) Act.WARM else null) }
        // Every other one has found a seat.
        sit.filterIndexed { i, _ -> i % 2 == 0 }.take(4).forEachIndexed { i, s -> spots.add((1 + i * 2).coerceAtMost(spots.size), s) } }

    // ---- the places
    private fun market() {
        for ((i, z) in listOf(-8.6f, -3.8f, 1f).withIndex()) for (q in listOf(-1f, 1f)) { val yaw = -q * 1.5708f; put(q * 6.3f, z, yaw) { stall(0f, 0f, 0f, i * 2 + if (q > 0) 1 else 0) }; solid(q * 6.0f, z, 1.65f, 0.85f, 2.6f, yaw); shine(q * 5.2f, 2.1f, z, 6.5f, warm); if (i < 2) if ((i + q.toInt()) % 2 == 0) barrels(q * 6.6f - 0.4f, z + 2.4f) else crate(q * 6.4f, z + 2.4f, i) }
        put(0f, -10.6f) { stall(0f, 0f, 0f, seed) }; solid(0f, -10.3f, 1.65f, 0.85f, 2.6f); shine(0f, 2.1f, -9.4f, 7f, warm)
        put(0f, -3.6f) { build(Look.WELL, seed, true) }; solid(0f, -3.6f, 1.35f, 1.35f, 1.1f, round = true)
        for (z in listOf(-6.3f, 3.6f)) { pole(-9.4f, z, 5f); pole(9.4f, z, 5f); string(-9.4f, z, 9.4f, z, 4.9f) }; string(-9.4f, -6.3f, 9.4f, 3.6f, 4.8f, lit = true)
        lamp(-11.5f, 7f, 0); lamp(11.5f, 7f, 1); lamp(-12f, -9f, 2); lamp(12f, -9f, 3)
        row(23.5f, Look.INN, Look.COTTAGE, Look.SHOP, Look.TOWNHALL, Look.STONE, Look.COTTAGE, Look.MANOR)
        crate(-2.6f, 6.4f, 1); crate(-3.5f, 5.9f, 2); spots(-3.9f to -7.6f, 3.8f to -3f, -3.8f to 1.4f, 2.4f to -7.6f, 3.9f to 2f, -1.9f to -5.6f, 1.8f to 4.4f, -7.8f to 6f)
    }
    private fun woods() {
        path(1.3f, 0f to R + 26f, 0.6f to 8f, -0.8f to 2f, 0f to -3f)
        m.disc(0f, -4f, 0.075f, 4.6f, 4.2f, dark(land.path, 0.2f), Mat.PLASTER, 30); bare += Triple(0f, -4f, 4.6f)
        fire(0f, -4f, 0.8f); log(-2.5f, -4.4f, 1.5f); log(2.5f, -3.7f, 1.7f); log(0.4f, -6.6f, 0.1f)
        b.tree(-6.4f, -10.4f, 2.5f, seed, false); solid(-6.4f, -10.4f, 0.9f, 0.9f, 5f, round = true); put(7.4f, -8.6f, -0.5f) { m.box(-2.6f, 0.05f, -0.45f, 2.6f, 0.95f, 0.45f, dark(OAK, 0.1f), Mat.PLANKS); m.ball(-2.6f, 0.5f, 0f, 0.05f, 0.44f, 0.44f, pale(BOARD, 0.2f)); for (i in 0..5) m.lump(-2f + i * 0.8f, 0.95f, (i % 2) * 0.3f - 0.1f, 0.3f, land.leafLight, Mat.LEAF, i, 0.5f) }; solid(7.4f, -8.6f, 2.6f, 0.5f, 1f, -0.5f)
        for (i in 0..16) { val a = i * 2.4f; val r = 4.8f + (i % 5) * 1.5f; val x = sin(a) * r; val z = cos(a) * r - 3f; if (solids.none { it.holds(x, z, 0.4f) } && abs(x) > 1.8f) for (k in 0..2) { val mx = x + sin(k * 2.1f) * 0.24f; val mz = z + cos(k * 2.1f) * 0.24f; val h = 0.16f + k * 0.07f; m.round(mx, mz, 0f, 0.045f, h, 0.035f, 6, LIME); m.ball(mx, h, mz, 0.13f, 0.1f, 0.13f, if (i % 3 == 0) DYE[0] else Color(0xFFB98A5A), n = 8, low = 0.45f); if (i % 3 == 0) m.ball(mx + 0.04f, h + 0.085f, mz + 0.03f, 0.03f, 0.02f, 0.03f, LIME, n = 5) } }
        // Thick to all sides; the clearing and the path stay free.
        var i = 0; for (ring in 0..9) { val r = 9.4f + ring * 3.4f; val n = (r * 1.15f).toInt(); for (k in 0 until n) { val a = Mesh.TAU * (k + Mesh.hash(ring * 7f + k) * 0.7f) / n; val x = sin(a) * r; val z = cos(a) * r - 1f; i++; if (abs(x) < 4.6f && z > 0f || hypot(x + 6.4f, z + 10.4f) < 4f || hypot(x - 7.4f, z + 8.6f) < 3.4f) continue; tree(x, z, 1.05f + Mesh.hash(i * 3.1f) * 0.85f, i, land.pines && i % 2 == 0) } }
        repeat(26) { k -> val a = k * 2.4f; val r = 3f + k * 0.45f; light.halo(3f, sin(a) * r, 0.8f + k % 4 * 0.5f, cos(a) * r - 2f, 0.12f, Color(0xFFF4F08A), Mesh.hash(k * 1.9f)) }
        spots(-1.7f to -2.2f, 1.9f to -2f, -3.4f to -5.8f, 3.3f to -5.4f, -1.4f to -7.4f, 3.6f to 0.6f, -4f to 1.2f, 1.9f to 5f, towards = Offset(0f, -4f), warmth = Offset(0f, -4f))
    }
    private fun lake() {
        path(1.5f, 0f to R + 26f, 0f to 8f, 0f to 1f)
        val water = -0.34f; m.disc(0f, -24.5f, water, 28.5f, 21.4f, Color(0xFF2F6F8F), Mat.WATER, 72); waters += floatArrayOf(0f, -24.5f, water, 26f)
        // The jetty: a deck to walk on, on piles, with a head at the end.
        val z1 = -12.6f; for (i in 0 until 38) { val z = -1.6f - i * 0.29f; m.box(-1.1f, -0.02f, z - 0.13f, 1.1f, 0.055f, z + 0.13f, if (i % 3 == 0) dark(BOARD, 0.08f) else BOARD, Mat.PLANKS) }; for (i in 0 until 9) { val z = -12.4f - i * 0.29f; m.box(-2.6f, -0.02f, z - 0.13f, 2.6f, 0.055f, z + 0.13f, if (i % 3 == 1) dark(BOARD, 0.08f) else BOARD, Mat.PLANKS) }
        for (z in listOf(-3f, -5.6f, -8.2f, -10.8f)) for (q in listOf(-1.15f, 1.15f)) m.round(q, z, -1.4f, 0.11f, 0.85f, 0.1f, 7, OAK, Mat.PLANKS); for (z in listOf(-12.4f, -14.7f)) for (q in listOf(-2.6f, 2.6f)) m.round(q, z, -1.4f, 0.12f, 0.95f, 0.11f, 7, OAK, Mat.PLANKS)
        put(-2.6f, -14.7f) { m.at(0f, 0f, y = 1.3f) { lantern(0) }; m.round(0f, 0f, 0.9f, 0.04f, 1.15f, 0.04f, 6, IRON); sprite(0f, 0f, 1.3f, 0f, 2f, land.glow[0]) }; shine(-2.6f, 1.5f, -14.7f, 12f); put(1.15f, -3f) { m.at(0f, 0f, y = 1.2f) { lantern(1) }; sprite(0f, 0f, 1.2f, 0f, 1.7f, land.glow[0]) }; shine(1.1f, 1.4f, -3f, 10f)
        // Water on both sides of it. Boxes follow the curve of the shore.
        var x = -R - 1f; while (x < R + 1f) { val c = x + 0.5f; var z = 2f; while (shore(c, z) > 0.985f && z > -R - 2f) z -= 0.25f; val top = if (abs(c) < 1.3f) -99f else if (abs(c) < 2.9f) z1 + 0.2f else 99f
            if (top > 0f) solids += Solid(c, (z - 30f) / 2, 0.52f, (z + 30f) / 2, 0f, 0f) else if (top > -50f) { solids += Solid(c, (z + top) / 2, 0.52f, (z - top) / 2, 0f, 0f) }; x += 1f }
        solids += Solid(0f, -16.2f, 3.4f, 1.1f, 0f, 0f)
        for ((bx, bz, yaw) in listOf(Triple(3.6f, -8f, 0.25f), Triple(-9f, -13f, 1.1f))) boat(bx, water, bz, yaw)
        // Reeds, lily pads, a bench with a view, a fisher's hut.
        repeat(70) { i -> val a = 1.35f + Mesh.hash(i * 1.3f) * 3.6f; val rx = sin(a) * 26.4f; val rz = -24.5f - cos(a) * -19.6f; if (abs(rx) > 3.6f && rz > -30f) { val h = 1.1f + Mesh.hash(i * 2.7f) * 0.8f; m.round(rx, rz, -0.8f, 0.035f, h, 0.02f, 4, land.leaf, Mat.LEAF); if (i % 2 == 0) m.round(rx, rz, h - 0.1f, 0.065f, h + 0.25f, 0.05f, 6, OAK) } }
        repeat(26) { i -> val lx = (if (i % 2 == 0) -1 else 1) * (4.5f + Mesh.hash(i * 4.1f) * 9f); val lz = -7.5f - Mesh.hash(i * 2.9f) * 8f; if (shore(lx, lz) < 0.94f) { m.disc(lx, lz, water + 0.02f, 0.34f + i % 3 * 0.1f, 0.34f + i % 3 * 0.1f, land.leafLight, Mat.PLAIN, 10); if (i % 3 == 0) m.ball(lx, water + 0.12f, lz, 0.13f, 0.1f, 0.13f, Color(0xFFF5C6D4), n = 7) } }
        bench(5.6f, 0.6f, PI.toFloat()); lamp(-3f, 1.6f, 1); put(-10.4f, 5.6f, 1.2f) { build(Look.HUT, seed % 90, true) }; solid(-10.4f, 5.6f, 2.9f, 3.3f, 5.4f, 1.2f); shine(-6.6f, 2.3f, 7f, 8f); barrels(-5.4f, 3.4f); crate(-6.4f, 1.8f, 1)
        put(9.4f, 3.4f, 0.4f) { for (q in listOf(-1.3f, 1.3f)) m.block(q, 0f, 0.1f, 0.1f, 0f, 1.9f, OAK); m.box(-1.4f, 1.8f, -0.04f, 1.4f, 1.88f, 0.04f, OAK); for (i in 0..6) m.at(-1.05f + i * 0.35f, 0f, y = 1.5f) { ball(0f, 0f, 0f, 0.07f, 0.2f, 0.04f, Color(0xFF9FB4C0), n = 7); block(0f, 0f, 0.12f, 0.02f, -0.3f, -0.19f, Color(0xFF7F98A6)) } }; solid(9.4f, 3.4f, 1.4f, 0.15f, 1.9f, 0.4f)
        for ((i, p) in listOf(-13f to 0.5f, 13f to -0.6f, 12.4f to 8f, -5f to 12f, 6.5f to 12.4f).withIndex()) tree(p.first, p.second, 1.2f + i % 3 * 0.2f, i + seed % 7); for (i in 0..6) rock(-11f + i * 3.7f + (if (abs(-11f + i * 3.7f) < 2f) 3f else 0f), -2.6f + Mesh.hash(i * 3f), 0.24f + i % 3 * 0.1f, i)
        repeat(34) { i -> val a = 1.7f + i * 0.085f; val r = 30f + Mesh.hash(i * 1.1f) * 9f; val tx = sin(a) * r; val tz = -24.5f + cos(a) * r; b.tree(tx, tz, 1.3f + i % 4 * 0.2f, i, land.pines && i % 2 == 0, null, height(tx, tz) - 0.1f, fine = false) }
        spots(4.4f to 1.8f, -1.7f to -13.4f, -3.9f to 5.2f, 1.6f to -13.7f, 7.8f to 5f, -1.9f to 3.6f, 2.6f to 4.9f, 10.2f to 5.4f)
    }
    private fun boat(x: Float, y: Float, z: Float, yaw: Float) = put(x, z, yaw, y) {
        val n = 10; fun rib(i: Int, side: Float, up: Float): FloatArray { val t = i / n.toFloat() * 2f - 1f; val w = 0.72f * (1f - t * t * t * t) * (0.62f + 0.38f * up); return p3(side * w, -0.12f + up * (0.5f + 0.22f * t * t), t * 1.75f) }
        for (i in 0 until n) for (s in listOf(-1f, 1f)) { val a = rib(i, s, 0f); val c = rib(i + 1, s, 0f); val d = rib(i + 1, s, 1f); val e = rib(i, s, 1f); m.quad(a, c, d, e, DYE[Math.floorMod(seed, 4)], Mat.PLANKS); m.quad(c, a, e, d, BOARD, Mat.PLANKS) }
        for (i in 0 until n) m.quad(rib(i, -1f, 0.2f), rib(i, 1f, 0.2f), rib(i + 1, 1f, 0.2f), rib(i + 1, -1f, 0.2f), BOARD, Mat.PLANKS).also { m.quad(rib(i, 1f, 0.2f), rib(i, -1f, 0.2f), rib(i + 1, -1f, 0.2f), rib(i + 1, 1f, 0.2f), BOARD, Mat.PLANKS) }
        for (q in listOf(-0.6f, 0.6f)) m.block(0f, q, 1.1f, 0.26f, 0.24f, 0.3f, pale(BOARD, 0.15f), floor = true)
    }
    private fun garden() {
        path(1.5f, 0f to R + 26f, 0f to 6f, 0f to -10f); path(1.2f, -9f to -1.5f, 9f to -1.5f)
        for (z in listOf(5.2f, -8f)) put(0f, z) { arbor() }; for (z in listOf(5.2f, -8f)) for (q in listOf(-1f, 1f)) solid(q * 1.75f, z, 0.2f, 0.6f, 2.6f)
        for (q in listOf(-1f, 1f)) for ((i, z) in listOf(2.3f, -5.4f).withIndex()) { bed(q * 5.6f, z, 5.4f, 1.5f, i + if (q > 0) 2 else 0); bed(q * 5.6f, z + (if (i == 0) 2.6f else -2.6f), 5.4f, 1.5f, i + 1 + if (q > 0) 2 else 0) }
        put(0f, -1.5f) { fountain(false); m.round(0f, 0f, 0.5f, 0.25f, 1.5f, 0.12f, 10, pale(ASHLAR)); m.ball(0f, 1.65f, 0f, 0.24f, 0.24f, 0.24f, GILT, n = 10) }; solid(0f, -1.5f, 3.15f, 3.15f, 0.9f, round = true); waters += floatArrayOf(0f, -1.5f, 0.56f, 2.6f)
        path(1.2f, -4.4f to 0.6f, -3.4f to -3.6f); path(1.2f, 4.4f to 0.6f, 3.4f to -3.6f); m.disc(0f, -1.5f, 0.07f, 4.7f, 4.7f, dark(land.path, 0.12f), Mat.COBBLE, 40); bare += Triple(0f, -1.5f, 4.8f)
        for (i in 0..3) { put(-10.6f, -6f + i * 1.5f, 1.3f) { for (q in listOf(-0.2f, 0.2f)) m.block(q, 0f, 0.08f, 0.4f, 0f, 0.4f, OAK); m.round(0f, 0f, 0.4f, 0.4f, 0.7f, 0.42f, 12, Color(0xFFD9B565), Mat.THATCH); m.round(0f, 0f, 0.7f, 0.42f, 1.15f, 0.06f, 12, Color(0xFFD9B565), Mat.THATCH); m.block(0f, 0.41f, 0.16f, 0.04f, 0.46f, 0.56f, dark(OAK, 0.4f)) }; solid(-10.6f, -6f + i * 1.5f, 0.45f, 0.45f, 1.1f, round = true) }
        bench(-9.6f, 1.6f, 1.5708f); bench(9.6f, 1.6f, -1.5708f); lamp(-2.6f, 8.6f, 0); lamp(2.6f, -10.4f, 1); lamp(9.8f, -3.6f, 2)
        for ((i, p) in listOf(-11.6f to 6.8f, 11.4f to 6.4f, 10.9f to -8.6f, -7f to -11.4f, 6.6f to -12f).withIndex()) { b.tree(p.first, p.second, 1.15f, i, false, listOf(Color(0xFFF2B5C4), Color(0xFFF7E3E8))[i % 2]); solid(p.first, p.second, 0.4f, 0.4f, 2.4f, round = true) }
        hedge(); house(-22f, -15f, Look.COTTAGE, 1); house(20f, -20f, Look.MANOR, 2)
        repeat(18) { k -> light.halo(3f, sin(k * 2.4f) * (3f + k * 0.5f), 1.1f + k % 3 * 0.4f, cos(k * 2.4f) * (3f + k * 0.5f), 0.12f, Color(0xFFF4F08A), Mesh.hash(k * 1.9f)) }
        spots(-1.7f to 2.9f, 2.2f to 3f, -8.4f to -0.6f, 4.3f to -2.4f, -4.4f to -2.6f, 1.6f to -6.4f, 8.6f to -0.4f, -1.5f to 7.4f)
    }
    private fun Builder.arbor() { for (q in listOf(-1.75f, 1.75f)) for (z in listOf(-0.5f, 0.5f)) m.block(q, z, 0.13f, 0.13f, 0f, 2.5f, BOARD); for (i in 0..12) { val a = PI.toFloat() * i / 12; val x = cos(a) * 1.75f; val y = 2.3f + sin(a) * 1f; m.lump(x, y, (i % 2) * 0.4f - 0.2f, 0.44f, if (i % 2 == 0) leaf else leafLight, Mat.LEAF, i, 0.9f); m.ball(x * 1.03f, y + 0.1f, 0.46f - (i % 3) * 0.1f, 0.12f, 0.12f, 0.1f, if (i % 2 == 0) Color(0xFFE77C95) else Color(0xFFF6E7DA), n = 7); m.ball(x, y - 0.1f, -0.5f, 0.11f, 0.11f, 0.1f, Color(0xFFE77C95), n = 6) }; for (q in listOf(-1.75f, 1.75f)) for (i in 0..3) m.lump(q, 0.3f + i * 0.6f, 0f, 0.36f, if (i % 2 == 0) leafLight else leaf, Mat.LEAF, i + 20, 1f) }
    private fun bed(x: Float, z: Float, w: Float, d: Float, kind: Int) { put(x, z) {
        m.block(0f, 0f, w, d, 0f, 0.3f, BOARD, Mat.PLANKS); m.block(0f, 0f, w - 0.2f, d - 0.2f, 0.3f, 0.34f, Color(0xFF5B3F2A), Mat.PLASTER); val n = (w / 0.42f).toInt()
        for (r in 0..2) for (i in 0 until n) { val fx = -w / 2 + 0.3f + i * 0.42f + Mesh.hash(i + r * 9f) * 0.12f; val fz = (r - 1) * (d * 0.28f); val g = Mesh.hash(i * 3f + r + kind)
            if (kind % 5 == 2) { m.lump(fx, 0.45f, fz, 0.2f, leafLight, Mat.LEAF, i + r, 0.9f); if (g > 0.5f) m.ball(fx, 0.5f, fz + 0.12f, 0.1f, 0.1f, 0.1f, Color(0xFFE08A3A), n = 6) }
            else { val h = 0.62f + g * 0.3f; m.round(fx, fz, 0.32f, 0.025f, h, 0.02f, 4, leaf, Mat.LEAF); m.lump(fx, 0.42f, fz, 0.15f, leaf, Mat.LEAF, i + r); m.ball(fx, h + 0.05f, fz, 0.12f, 0.1f, 0.12f, listOf(Color(0xFFE77C95), Color(0xFFF2C64B), Color(0xFF9B7AD6), Color(0xFFF6F0E4), Color(0xFFD8533F))[(kind + r) % 5], n = 7) } } }; solid(x, z, w / 2, d / 2, 0.4f) }
    /** Along the edge of the garden, with a gap where you come in. */
    private fun hedge() { val c = land.leaf; for (side in 0..3) for (i in -9..9) { val u = i * 1.6f; val o = R - 0.4f; val (x, z) = when (side) { 0 -> u to -o; 1 -> -o to u; 2 -> o to u; else -> u to o }; if (side == 3 && abs(u) < 2.2f || abs(u) > o) continue; m.lump(x, 0.6f, z, 1.05f, if (i % 2 == 0) c else dark(c, 0.07f), Mat.LEAF, i + side * 20, 0.95f, 0.1f); solids += Solid(x, z, 0.95f, 0.95f, 0f, 1.1f, true); bare += Triple(x, z, 1f) } }
    private fun gateway() {
        path(2.3f, 0f to R + 26f, 0f to 0f, 0f to -20f, 6f to -40f, 2f to -62f)
        val z = -5.5f; put(0f, z) { gate(false) }; for (q in listOf(-1f, 1f)) { solid(q * 4f, z, 1.85f, 1.85f, 9f, round = true); solid(q * 2.45f, z, 0.25f, 1.2f, 6f); put(q * 16.5f, z) { rampart(21.6f, 5f) }; solid(q * 16.5f, z, 10.8f, 0.95f, 6f); put(q * 28f, z) { turret(0f, 0f, 2.5f, 8.5f, TILE[1], true, 3, flag = true) }; put(q * 28f + q * 13f, z) { rampart(22f, 5f) } }
        for (q in listOf(-1f, 1f)) { shine(q * 2.2f, 3.4f, z + 2.2f, 10f); shine(q * 2.2f, 3.4f, z - 2.4f, 8f)
            put(q * 6.6f, z + 3f) { m.round(0f, 0f, 0f, 0.3f, 0.12f, 0.12f, 8, IRON); m.round(0f, 0f, 0.1f, 0.06f, 1f, 0.06f, 6, IRON); m.round(0f, 0f, 1f, 0.2f, 1.3f, 0.36f, 10, IRON, cap = false); sprite(2f, 0f, 1.65f, 0f, 0.5f, Color(0xFFFF8A35)); sprite(0f, 0f, 1.6f, 0f, 2f, warm) }; solid(q * 6.6f, z + 3f, 0.36f, 0.36f, 1.3f, round = true); shine(q * 6.6f, 1.9f, z + 3f, 10f, Color(0xFFFF9A4A)) }
        cart(7.4f, 4.2f, 0.5f); put(-7.4f, 1.6f, 1.2f) { m.block(0f, 0f, 1.5f, 1.3f, 0f, 2.5f, BOARD, Mat.PLANKS); m.block(0f, 0.66f, 0.95f, 0.05f, 0.1f, 2.1f, dark(OAK, 0.45f)); gable(1.5f, 1.3f, 2.5f, 0.7f, DYE[0], Mat.TILES, BOARD, Mat.PLANKS, 0.25f, 0.1f) }; solid(-7.4f, 1.6f, 0.75f, 0.65f, 3f, 1.2f)
        barrels(-9.4f, 4.6f); crate(9.8f, 0.4f, 1); crate(10.7f, 0.1f, 2); bench(-5f, 7f, 1.9f); lamp(3.6f, 6.6f, 0, PI.toFloat()); lamp(-3.6f, 11.4f, 1, 0f); put(3.3f, -10f) { m.block(0f, 0f, 0.14f, 0.14f, 0f, 2.3f, OAK); for ((i, y) in listOf(1.9f, 1.5f).withIndex()) m.box(if (i == 0) -0.1f else -0.95f, y, -0.05f, if (i == 0) 0.95f else 0.1f, y + 0.28f, 0.05f, BOARD, Mat.PLANKS) }; solid(3.3f, -10f, 0.2f, 0.2f, 2f, round = true)
        house(-22f, 9f, Look.COTTAGE, 1); house(21f, 10f, Look.INN, 2); house(-19f, 24f, Look.STONE, 3); house(20f, 25f, Look.COTTAGE, 4)
        repeat(30) { i -> val a = 1.9f + i * 0.083f; val r = 17f + Mesh.hash(i * 1.9f) * 24f; val x = sin(a) * r; val zz = cos(a) * r - 5f; if (abs(x) > 8f && zz < -10f) tree(x, zz, 1.1f + i % 4 * 0.18f, i) }
        spots(-1.9f to -2.2f, 1.9f to -2f, 5.4f to 3.2f, -5.8f to 3.4f, 2.6f to 3.4f, -2.4f to 5.4f, 1.6f to -9f, 8.4f to 7f)
    }
    private fun cart(x: Float, z: Float, yaw: Float) { put(x, z, yaw) { m.block(0f, 0f, 1.5f, 2.6f, 0.62f, 0.74f, BOARD, Mat.PLANKS, floor = true); for (q in listOf(-0.75f, 0.75f)) m.block(q, 0f, 0.07f, 2.6f, 0.74f, 1.2f, BOARD, Mat.PLANKS); m.block(0f, -1.3f, 1.5f, 0.07f, 0.74f, 1.2f, BOARD, Mat.PLANKS); m.lump(0f, 1.05f, -0.1f, 0.85f, Color(0xFFD9B75E), Mat.THATCH, 3, 0.75f)
        for (q in listOf(-0.86f, 0.86f)) for (i in 0 until 14) { val a = Mesh.TAU * i / 14; val e = Mesh.TAU * (i + 1) / 14; val w = { t: Float, r: Float, o: Float -> p3(q + o, 0.58f + cos(t) * r, sin(t) * r) }; m.quad(w(a, 0.44f, 0.05f), w(e, 0.44f, 0.05f), w(e, 0.58f, 0.05f), w(a, 0.58f, 0.05f), OAK); m.quad(w(e, 0.44f, -0.05f), w(a, 0.44f, -0.05f), w(a, 0.58f, -0.05f), w(e, 0.58f, -0.05f), OAK); m.quad(w(a, 0.58f, -0.05f), w(a, 0.58f, 0.05f), w(e, 0.58f, 0.05f), w(e, 0.58f, -0.05f), IRON); if (i % 2 == 0) for (s in listOf(0.03f, -0.03f)) { val u = w(a, 0.05f, s); val v = w(a + 0.1f, 0.46f, s); val t = w(a - 0.1f, 0.46f, s); m.tri(u, v, t, OAK); m.tri(u, t, v, OAK) } }
        for (q in listOf(-0.5f, 0.5f)) m.box(q - 0.04f, 0.6f, 1.3f, q + 0.04f, 0.68f, 2.9f, OAK, floor = true) }; solid(x, z, 0.95f, 1.35f, 1.7f, yaw) }
    private fun plaza() {
        val well = dust; put(0f, -3f) { if (well) build(Look.WELL, seed, true) else fountain(true) }; if (!well) waters += floatArrayOf(0f, -3f, 0.56f, 2.6f); solid(0f, -3f, if (well) 1.35f else 3.15f, if (well) 1.35f else 3.15f, 1f, round = true)
        for (i in 0..3) { val a = i * 1.5708f + 0.785f; bench(sin(a) * 5.8f, cos(a) * 5.8f - 3f, a + PI.toFloat()) }
        for (i in 0..5) { val a = i * 1.0472f + 0.52f; val x = sin(a) * 9.6f; val z = cos(a) * 9.6f - 2f; if (z < 6f || abs(x) > 3f) lamp(x, z, i) }
        for (i in 0..7) { val a = i * 0.785f + 0.2f; val x = sin(a) * 7.9f; val z = cos(a) * 7.9f - 3f; if (abs(x) < 2f && z > 0) continue; put(x, z) { m.round(0f, 0f, 0f, 0.5f, 0.55f, 0.62f, 12, ASHLAR, Mat.STONE); m.lump(0f, 0.75f, 0f, 0.55f, leaf, Mat.LEAF, i, 0.8f); for (k in 0..6) m.ball(sin(k * 0.9f) * 0.4f, 0.95f + k % 2 * 0.12f, cos(k * 0.9f) * 0.4f, 0.11f, 0.1f, 0.11f, listOf(Color(0xFFE77C95), Color(0xFFF2C64B), Color(0xFFF6F0E4))[(k + i) % 3], n = 6) }; solid(x, z, 0.6f, 0.6f, 1.1f, round = true) }
        for ((x, z) in listOf(-12.6f to -6f, 12.6f to -6f, -12.4f to 5.4f, 12.4f to 5.4f)) { m.round(x, z, 0f, 1.2f, 0.3f, 1.2f, 16, ASHLAR, Mat.STONE); tree(x, z, 1.25f, (x + z).toInt() + 40, false) }
        row(23.5f, Look.STONE, Look.INN, Look.COTTAGE, Look.SPIRE, Look.MANOR, Look.SHOP, Look.COTTAGE)
        spots(-4.6f to -1f, 4.4f to -5f, -2.4f to 2.4f, 5f to 0.4f, 2.4f to 3f, -5.4f to -6f, 7f to 4f, -7f to 5.4f, towards = Offset(0f, -2f))
    }
    /** Dressed up: masts with garlands and lanterns all round, stalls in the gaps, room for a crowd, and fireworks after dark. */
    private fun feast() {
        fun free(x: Float, z: Float, r: Float) = solids.none { it.holds(x, z, r) } && !(abs(x) < 2.4f && z > 5f)
        val masts = (0..7).mapNotNull { i -> (0..5).map { k -> i * 0.785f + 0.39f + (if (k % 2 == 0) 1 else -1) * (k + 1) / 2 * 0.09f }.firstOrNull { a -> free(sin(a) * 11.4f, cos(a) * 11.4f, 0.4f) }?.let { a -> Offset(sin(a) * 11.4f, cos(a) * 11.4f) } }
        masts.forEach { pole(it.x, it.y, 5.6f) }
        masts.forEachIndexed { i, p -> val q = masts[(i + 1) % masts.size]; string(p.x, p.y, q.x, q.y, 5.4f, lit = i % 2 == 0); masts.getOrNull(i + masts.size / 2)?.let { o -> string(p.x, p.y, o.x, o.y, 5.5f, lit = i % 2 == 1) }; if (i % 2 == 0) shine(p.x * 0.8f, 3.9f, p.y * 0.8f, 9f, land.glow[i % land.glow.size]) }
        var n = 0; for (i in 0..23) { val a = i * 0.2618f; val x = sin(a) * 9.9f; val z = cos(a) * 9.9f; if (n < 3 && z < 7f && free(x, z, 1.9f)) { val yaw = atan2(-x, -z); put(x, z, yaw) { stall(0f, 0f, 0f, seed + i) }; solid(x, z, 1.65f, 0.85f, 2.6f, yaw); shine(x * 0.86f, 2.1f, z * 0.86f, 6f, warm); n++ } }
        for (i in 0..29) { val a = i * 2.4f; val r = 4.9f + i % 4 * 1.25f; val x = sin(a) * r; val z = cos(a) * r - 1f; if (spots.size < 14 && free(x, z, 0.6f) && spots.none { hypot(it.at.x - x, it.at.y - z) < 1.3f }) spots += Spot(Offset(x, z), atan2(-x, -3f - z) + if (i % 3 == 0) 2.4f else 0f, if (i % 4 == 1) Act.WAVE else if (i % 4 == 3) Act.TALK else null) }
        light.fireworks(0f, -38f, seed)
    }
    private fun camp() {
        path(1.3f, 0f to R + 26f, 0.4f to 7f, 0f to 1f); m.disc(0f, -3f, 0.075f, 6.4f, 5.8f, dark(land.path, 0.2f), Mat.PLASTER, 36); bare += Triple(0f, -3f, 6.2f)
        fire(0f, -3f, 1.15f); for ((x, z, yaw) in listOf(Triple(-2.7f, -3.2f, 1.6f), Triple(2.7f, -2.6f, 1.5f), Triple(-0.9f, -5.7f, 0.1f))) log(x, z, yaw)
        for ((i, p) in listOf(-6.6f to -6.4f, 6.4f to -7f, -0.4f to -10.8f, -8.4f to 0.8f).withIndex()) tent(p.first, p.second, atan2(-p.first, -3f - p.second), i)
        cart(8f, 0.6f, -0.7f); barrels(6.2f, 3.2f); crate(-5.8f, 3.6f, 1); crate(-6.7f, 3.9f, 2)
        put(0f, -3f) { for (q in listOf(-1.15f, 1.15f)) m.block(q, 0f, 0.09f, 0.09f, 0f, 1.75f, OAK); m.box(-1.2f, 1.7f, -0.04f, 1.2f, 1.78f, 0.04f, OAK); m.round(0f, 0f, 1.05f, 0.26f, 1.42f, 0.32f, 12, IRON); m.box(-0.01f, 1.4f, -0.01f, 0.01f, 1.72f, 0.01f, IRON) }
        pole(-4.4f, 3.2f, 4f); pole(4.4f, 3.6f, 4f); pole(3.4f, -8.8f, 4f); string(-4.4f, 3.2f, 4.4f, 3.6f, 3.9f); string(4.4f, 3.6f, 3.4f, -8.8f, 3.9f, lit = true); shine(4f, 2.9f, -2f, 8f, warm)
        for (i in 0 until 60) { val a = i * 2.4f; val r = 12.5f + i * 0.42f; val x = sin(a) * r; val z = cos(a) * r; if (abs(x) > 3f || z < 0) tree(x, z, 1.1f + i % 4 * 0.2f, i) }
        spots(-1.7f to -1f, 1.9f to -0.9f, -2.5f to -5f, 2.4f to -4.9f, 0.7f to -6.9f, 5f to -4.6f, -4.8f to -3.9f, 3.4f to 1.4f, towards = Offset(0f, -3f), warmth = Offset(0f, -3f))
    }
    private fun tent(x: Float, z: Float, yaw: Float, i: Int) { put(x, z, yaw) { val c = DYE[Math.floorMod(i + seed, 4)]; val n = 14
        for (j in 1 until n - 1) { val p = Mesh.TAU * j / n; val q = Mesh.TAU * (j + 1) / n; val r = 2.05f; val a = p3(sin(p) * r, 0f, cos(p) * r); val e = p3(sin(q) * r, 0f, cos(q) * r); val s = 0.86f; val f = p3(sin(q) * r * s, 1.5f, cos(q) * r * s); val g = p3(sin(p) * r * s, 1.5f, cos(p) * r * s); val top = p3(0f, 3.5f, 0f); val k = if (j % 2 == 0) c else LIME; m.quad(a, e, f, g, k); m.quad(e, a, g, f, dark(k, 0.25f)); m.tri(g, f, top, k); m.tri(f, g, top, dark(k, 0.25f)) }
        m.round(0f, 0f, 0f, 0.07f, 3.9f, 0.05f, 6, OAK); m.tri(p3(0f, 3.9f, 0f), p3(0f, 3.5f, 0f), p3(0.7f, 3.7f, 0f), c); m.tri(p3(0f, 3.9f, 0f), p3(0.7f, 3.7f, 0f), p3(0f, 3.5f, 0f), c); m.disc(0f, 0f, 0.09f, 1.7f, 1.7f, dark(c, 0.3f), Mat.PLAIN, 18); m.at(0f, 0.5f, y = 1.9f) { lantern(-1) }; sprite(0f, 0f, 1.9f, 0.5f, 1.5f, warm) }; solid(x, z, 1.9f, 1.9f, 3f, round = true); shine(x + sin(yaw) * 0.6f, 1.8f, z + cos(yaw) * 0.6f, 6f, warm) }
    private fun ruins() {
        path(1.2f, 0f to R + 26f, -0.4f to 7f, 0f to 3f); m.disc(0f, -3f, 0.075f, 6.6f, 6.6f, pale(ASHLAR, 0.05f), Mat.COBBLE, 40); bare += Triple(0f, -3f, 6.4f)
        for (i in 0..8) { val a = 0.62f + i * 0.63f; val x = sin(a) * 6.3f; val z = cos(a) * 6.3f - 3f; val h = listOf(4.2f, 1.6f, 4.2f, 3f, 4.2f, 4.2f, 0.9f, 3.6f, 2.2f)[(i + seed) % 9]; put(x, z, a) { m.block(0f, 0f, 1.2f, 1.2f, 0f, 0.3f, ASHLAR, Mat.STONE); m.round(0f, 0f, 0.3f, 0.45f, h, 0.4f, 12, pale(ASHLAR, 0.15f), Mat.PLASTER); if (h > 4f) m.block(0f, 0f, 1.1f, 1.1f, h, h + 0.3f, ASHLAR, floor = true) else m.lump(0f, h, 0f, 0.42f, ASHLAR, Mat.ROCK, i, 0.4f); if (i % 2 == 0) for (k in 0..4) m.lump(sin(k * 1.3f) * 0.4f, 0.4f + k * 0.5f, cos(k * 1.3f) * 0.4f, 0.3f, if (k % 2 == 0) leaf else leafLight, Mat.LEAF, i + k, 0.9f) }; solid(x, z, 0.62f, 0.62f, h, round = true) }
        put(0f, -11f) { build(Look.RUINS, seed, true) }; solid(-2.4f, -11.4f, 1.8f, 0.6f, 4f); for (x in listOf(1f, 2.8f, 4.4f)) solid(x, -11f, 0.6f, 0.6f, 3f, round = true)
        // In the middle a stone that still glows.
        val rune = if (city) land.glow[1] else Color(0xFF7FE3D0); put(0f, -3f) { for (i in 0..1) m.round(0f, 0f, i * 0.22f, 1.7f - i * 0.4f, i * 0.22f + 0.22f, 1.7f - i * 0.4f, 8, ASHLAR, Mat.STONE); m.block(0f, 0f, 1.05f, 0.5f, 0.44f, 2.5f, dark(ASHLAR, 0.2f), Mat.ROCK); for ((i, y) in listOf(0.9f, 1.4f, 1.9f).withIndex()) { m.block(0f, 0.26f, 0.5f - i * 0.1f, 0.04f, y, y + 0.09f, rune, Mat.GLOW); m.block((i - 1) * 0.16f, 0.26f, 0.08f, 0.04f, y - 0.14f, y + 0.24f, rune, Mat.GLOW) }; sprite(0f, 0f, 1.5f, 0.4f, 2.6f, rune) }; solid(0f, -3f, 1.7f, 1.7f, 2.5f, round = true); shine(0f, 1.6f, -1.6f, 11f, rune)
        for (i in 0..15) { val a = i * 2.4f; val r = 7.6f + i * 0.4f; val x = sin(a) * r; val z = cos(a) * r - 1f; if (abs(x) > 2.4f) rock(x, z, 0.3f + Mesh.hash(i * 1.7f) * 0.5f, i) }
        repeat(14) { k -> light.halo(3f, sin(k * 2.4f) * (2f + k * 0.4f), 0.9f + k % 5 * 0.5f, cos(k * 2.4f) * (2f + k * 0.4f) - 3f, 0.13f, rune, Mesh.hash(k * 1.9f)) }
        for (i in 0 until 54) { val a = i * 2.4f + 1f; val r = 13.5f + i * 0.45f; val x = sin(a) * r; val z = cos(a) * r; if (abs(x) > 3f || z < 0) tree(x, z, 1.1f + i % 4 * 0.22f, i) }
        spots(-2.6f to -0.6f, 2.7f to -1.2f, -3.4f to -4.4f, 3.3f to -5f, 0.6f to -6.4f, -2.2f to 4.4f, 2.8f to 5f, -5.8f to 6f, towards = Offset(0f, -3f))
    }
    private fun stage() {
        put(0f, -10f) { build(Look.STAGE, seed, true) }; solid(0f, -10f, 4.6f, 2.8f, 1f); solid(0f, -12.6f, 4.6f, 0.3f, 6f); shine(0f, 3.6f, -7.2f, 13f, warm); shine(-3f, 1.8f, -6.6f, 7f, warm); shine(3f, 1.8f, -6.6f, 7f, warm)
        for (z in listOf(-3.2f, -0.6f, 2f)) for (x in listOf(-5.6f, -2.8f, 2.8f, 5.6f)) bench(x, z, PI.toFloat())
        for (q in listOf(-1f, 1f)) { pole(q * 8.6f, -5.6f, 5.2f); pole(q * 8.6f, 4.6f, 5.2f); string(q * 8.6f, -5.6f, q * 8.6f, 4.6f, 5.1f, lit = true) }; string(-8.6f, 4.6f, 8.6f, 4.6f, 5.1f, lit = true); string(-8.6f, -5.6f, 8.6f, 4.6f, 5.1f); string(8.6f, -5.6f, -8.6f, 4.6f, 5.1f); shine(-8f, 4f, 0f, 9f, warm); shine(8f, 4f, 0f, 9f, warm)
        put(-9.8f, 7.4f, 2.1f) { stall(0f, 0f, 0f, 2) }; solid(-9.5f, 7.2f, 1.65f, 0.9f, 2.6f, 2.1f); barrels(9.4f, 7.6f); lamp(-3.4f, 9.6f, 0, 0f); lamp(11.8f, 9f, 1)
        row(23.5f, Look.COTTAGE, Look.INN, Look.STONE, Look.THEATRE, Look.COTTAGE, Look.SHOP, Look.STONE)
        spots(-4.2f to -1.9f, 4.2f to 0.7f, -1.3f to -4.6f, 1.6f to -5.2f, -4.2f to 3.4f, 4.4f to 3.6f, -7.4f to 6f, 7.4f to 6.2f, towards = Offset(0f, -9f))
    }
    private fun lookout() {
        path(1.3f, 0f to R + 3f, 0f to 5f, 0f to -8f); m.disc(0f, -9f, 0.075f, 4.6f, 4.6f, dark(land.path, 0.1f), Mat.COBBLE, 36); bare += Triple(0f, -9f, 4.6f)
        // A railing round the top, and behind it the whole valley.
        val n = 26; val f = R - 0.7f; for (i in 0 until n) { val a = Mesh.TAU * i / n; val e = Mesh.TAU * (i + 1) / n; if (abs(sin((a + e) / 2)) < 0.24f && cos((a + e) / 2) > 0) continue; b.fence(sin(a) * f, cos(a) * f, sin(e) * f, cos(e) * f); val c = (a + e) / 2; solid(sin(c) * f, cos(c) * f, f * PI.toFloat() / n + 0.1f, 0.12f, 1f, c) }
        put(-6.6f, 0.4f, 0.4f) { build(Look.LOOKOUT, seed, true) }; for (q in listOf(-1.6f, 1.6f)) for (w in listOf(-1.6f, 1.6f)) solid(-6.6f + cos(0.4f) * q + sin(0.4f) * w, 0.4f - sin(0.4f) * q + cos(0.4f) * w, 0.2f, 0.2f, 8f, round = true); shine(-6.6f, 6.4f, 0.4f, 12f)
        put(2.3f, -11.6f, PI.toFloat() - 0.2f) { for (i in 0..2) { val a = i * 2.094f; m.quad(p3(sin(a) * 0.6f - 0.05f, 0f, cos(a) * 0.6f), p3(sin(a) * 0.6f + 0.05f, 0f, cos(a) * 0.6f), p3(0.05f, 1.3f, 0f), p3(-0.05f, 1.3f, 0f), OAK); m.quad(p3(sin(a) * 0.6f + 0.05f, 0f, cos(a) * 0.6f), p3(sin(a) * 0.6f - 0.05f, 0f, cos(a) * 0.6f), p3(-0.05f, 1.3f, 0f), p3(0.05f, 1.3f, 0f), OAK) }; for (i in 0..11) m.ball(0f, 1.42f + i * 0.035f, -0.6f + i * 0.12f, 0.12f - i * 0.002f, 0.12f, 0.1f, if (i == 0 || i == 11 || i == 6) GILT else Color(0xFF6B4A6E), n = 9) }; solid(2.3f, -11.6f, 0.6f, 0.6f, 1.2f, round = true)
        bench(-3.4f, -11f, PI.toFloat() + 0.3f); bench(5.6f, -10f, PI.toFloat() - 0.5f); lamp(5.6f, -6.4f, 0); lamp(2.6f, 7.4f, 1); m.round(6.8f, 1.8f, 0f, 0.1f, 7f, 0.05f, 8, OAK, Mat.PLANKS); solid(6.8f, 1.8f, 0.14f, 0.14f, 2f, round = true)
        for (s in 0..5) { val x0 = 6.8f + s * 0.42f; val w = { k: Int, y: Float -> p3(6.8f + k * 0.42f, y + sin(k * 1.1f) * 0.1f, 1.8f + sin(k * 0.9f) * 0.22f) }; val c = if (s < 3) DYE[1] else DYE[2]; if (x0 < 9.4f) { m.quad(w(s, 5.5f), w(s + 1, 5.5f), w(s + 1, 6.8f), w(s, 6.8f), c); m.quad(w(s + 1, 5.5f), w(s, 5.5f), w(s, 6.8f), w(s + 1, 6.8f), c) } }
        // Down there: a river, fields, villages with lit windows.
        val river = List(26) { i -> val t = i / 25f; Offset(-190f + 380f * t, -98f - 20f * sin(t * 9f)) }; river.zipWithNext().forEach { (p, q) -> val y = -12.7f; val w = 7f; m.quad(p3(p.x, y, p.y + w), p3(q.x, y, q.y + w), p3(q.x, y, q.y - w), p3(p.x, y, p.y - w), Color(0xFF3E7F9E), Mat.WATER) }
        for (i in 0 until 44) { val a = PI.toFloat() + (Mesh.hash(i * 1.3f) - 0.5f) * 3.2f; val r = 70f + Mesh.hash(i * 2.9f) * 72f; val x = sin(a) * r; val z = cos(a) * r; if (river.any { hypot(it.x - x, it.y - z) < 13f }) continue; val y = height(x, z); if (i % 5 == 4) put(x, z, a, y + 0.1f, 1.7f) { build(Look.FIELD, i, true) } else put(x, z, a + PI.toFloat() + 0.4f, y) { build(if (i == 7) Look.SPIRE else if (i % 3 == 0) Look.STONE else Look.COTTAGE, i * 3, true); sprite(0f, 0f, 2.4f, 4.4f, 4f, land.glow[i % land.glow.size]) } }
        for (i in 0 until 210) { val a = i * 2.4f; val r = 24f + i * 0.62f; val x = sin(a) * r; val z = cos(a) * r; if (river.any { hypot(it.x - x, it.y - z) < 8f } || r < 40f && cos(a) < 0.2f) continue; b.tree(x, z, 1.2f + i % 4 * 0.25f, i, land.pines && i % 2 == 0, null, height(x, z) - 0.1f, fine = false) }
        for (i in 0..5) rock(-9f + i * 3.4f + (if (i == 3) 2f else 0f), 5f + Mesh.hash(i * 2f) * 4f, 0.3f + i % 3 * 0.16f, i); spots(-1.9f to -11.8f, 3.6f to -10.6f, -5f to -8.6f, 3.4f to -6.2f, 3.6f to -1.4f, -3f to 3f, 4f to 4.6f, -1.8f to -4.6f)
    }

    /** The signpost at the path back. */
    private fun wayOut(name: String) {
        if (paved || room == Room.LOOKOUT) path(1.7f, 0f to R + (if (paved) 26f else 3f), 0f to R - 2f)
        put(2.5f, R - 1.6f, -0.35f) { m.block(0f, 0f, 0.14f, 0.14f, 0f, 2.2f, OAK); m.box(-0.75f, 1.65f, -0.06f, 0.75f, 2.05f, 0.06f, BOARD, Mat.PLANKS); m.tri(p3(-0.75f, 1.65f, 0.06f), p3(-0.75f, 2.05f, 0.06f), p3(-1.02f, 1.85f, 0f), BOARD) }; solid(2.5f, R - 1.6f, 0.15f, 0.15f, 2f, round = true)
        stands += Stand(Site(RoomTown.EXIT, 0f, 0f, Look.LOT, name, 0), 0f, R, PI.toFloat(), Offset(0f, R - 1.2f), 2.6f, false)
    }
    /** Trees and bushes just past where you can walk, so that the edge looks like one; grass and flowers everywhere else. */
    private fun green() {
        fun open(x: Float, z: Float, r: Float) = bare.none { hypot(it.first - x, it.second - z) < it.third + r } && !(room == Room.WATERSIDE && shore(x, z) < 1.12f)
        if (room != Room.LOOKOUT) for (i in 0 until 90) { val a = i * 2.4f; val r = 40f + i * 0.9f; val x = sin(a) * r; val z = cos(a) * r; if (open(x, z, 2f) && (abs(x) > 5f || room != Room.GATEWAY)) b.tree(x, z, 1.2f + i % 5 * 0.16f, i, land.pines && i % 2 == 0, land.blossom?.takeIf { i % 9 == 0 }, height(x, z) - 0.1f, fine = false) }
        if (!paved && room !in setOf(Room.GARDEN, Room.LOOKOUT, Room.WOODS)) for (side in 1..3) for (i in -8..8) { val u = i * 2f + Mesh.hash(i * 3f + side) * 0.8f; val o = R + 0.9f; val x = if (side == 1) -o else if (side == 2) o else u; val z = if (side == 3) o else u; if (abs(x) > 3f && open(x, z, 0.4f)) b.bush(x, z, 0.75f + i.mod(3) * 0.14f, i + side * 31) }
        val blades = if (dust) 260 else if (paved) 500 else 1500
        for (k in 0 until blades) { val a = Mesh.hash(k * 1.37f) * Mesh.TAU; val r = 2f + Mesh.hash(k * 2.11f) * 27f; val x = sin(a) * r; val z = cos(a) * r; if (!open(x, z, 0.05f) || room == Room.LOOKOUT && r > R) continue
            val h = 0.2f + Mesh.hash(k * 3.7f) * 0.26f; val g = if (k % 2 == 0) land.tuft else land.leafLight; m.at(x, z, k * 1.1f) { for (q in 0..2) { val p = p3(q * 0.09f - 0.15f, 0f, q % 2 * 0.06f); val s = p3(q * 0.09f - 0.07f, 0f, q % 2 * 0.06f); val t = p3(q * 0.13f - 0.17f, h * (1f - q * 0.14f), q % 2 * 0.08f); tri(p, s, t, g, Mat.LEAF); tri(s, p, t, g, Mat.LEAF) }
                if (land.flowers && k % 6 == 0) { round(0.1f, 0f, 0f, 0.012f, h, 0.01f, 3, g); ball(0.1f, h + 0.04f, 0f, 0.07f, 0.055f, 0.07f, if (k % 4 == 0) Color(0xFFF7F0DA) else DYE[k / 6 % 4], n = 6) } } }
    }

    companion object { const val R = 14.5f }
}

/** Little coloured flags on a line that hangs through, or lanterns when [lit]. */
internal fun garland(m: Mesh, light: Mesh, land: app.velthar.ui.Land, x0: Float, z0: Float, x1: Float, z1: Float, h: Float, lit: Boolean, seed: Int, city: Boolean) {
    val l = hypot(x1 - x0, z1 - z0); val n = (l / if (lit) 1.3f else 0.62f).toInt(); val ux = (x1 - x0) / l; val uz = (z1 - z0) / l
    fun at(t: Float) = p3(x0 + (x1 - x0) * t, h - 4f * t * (1f - t) * l * 0.055f, z0 + (z1 - z0) * t)
    for (i in 0 until n) { val a = at(i / n.toFloat()); val e = at((i + 1f) / n); val w = 0.02f; for (s in listOf(1f, -1f)) { val p = p3(a[0], a[1] - w, a[2]); val q = p3(e[0], e[1] - w, e[2]); if (s > 0) m.quad(p, q, e, a, IRON) else m.quad(q, p, a, e, IRON) }
        val c = at((i + 0.5f) / n)
        if (lit) { val g = land.glow[i % land.glow.size]; m.ball(c[0], c[1] - 0.16f, c[2], 0.12f, 0.15f, 0.12f, if (city) g else Color(0xFFFFCF86), Mat.GLOW, 7); light.halo(0f, c[0], c[1] - 0.16f, c[2], 0.8f, g, Mesh.hash(i * 1.7f + x0)) }
        else { val k = DYE[Math.floorMod(i + seed, 4)]; val p = p3(c[0] - ux * 0.2f, c[1], c[2] - uz * 0.2f); val q = p3(c[0] + ux * 0.2f, c[1], c[2] + uz * 0.2f); val d = p3(c[0], c[1] - 0.44f, c[2]); m.tri(p, d, q, k); m.tri(q, d, p, dark(k, 0.1f)) } }
}

/** Rockets over ([x], [z]) that go up one after the other once it is dark (kind 2.8 in the shader). */
internal fun Mesh.fireworks(x: Float, z: Float, seed: Int) { val dyes = listOf(Color(0xFFFFC45E), Color(0xFFFF6B7D), Color(0xFF7FD6FF), Color(0xFFB79BFF), Color(0xFF8DF0A8))
    for (k in 0..4) { val h = Mesh.hash(seed * 0.13f + k * 5.1f); val cx = x + (k - 2) * 14f + h * 6f; val cz = z - k % 2 * 14f; val top = 21f + (k * 7 % 5) * 3f
        for (i in 0 until 130) { val s = Mesh.hash(i * 1.31f + k * 17f); for ((u, v) in listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to -1f, 1f to 1f, -1f to 1f)) raw(cx, top, cz, s, 0.55f, k * 0.2f + 0.03f, if (i % 5 == 0) Color(0xFFFFF3D0) else dyes[(k + seed and 0xff) % 5], u, v, 2.8f) } } }
