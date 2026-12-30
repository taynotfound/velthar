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
    private val tone = Tone.of(world); private val DYE = tone.cloth; private val ASHLAR = tone.stone; private val TILE = tone.tiles
    /** Cranes of steel, ships of steel, towers behind the roofs. */ private val steel = city || tone.modern
    override val crowns: List<FloatArray> get() = b.crowns
    override val stands = mutableListOf<Stand>(); override val solids = mutableListOf<Solid>(); override val lamps = mutableListOf<Lamp>(); override val mills = emptyList<FloatArray>()
    override val ways = emptyList<Pair<Offset, Offset>>(); override val bounds = Rect(-R, -R, R, R)
    override val spots = mutableListOf<Spot>(); private val sit = mutableListOf<Spot>(); override val waters = mutableListOf<FloatArray>()
    override val mesh: FloatArray; override val tiles: List<Tile>; override val sprites: FloatArray
    override val haze get() = if (room == Room.GRAVEYARD) 6.5f else 1f
    override val gloom get() = if (room == Room.GRAVEYARD) 0.72f else 0f
    /** Where you stand when you come. */
    val start = Offset(if (room == Room.PLATFORM) -2.2f else 0f, if (room == Room.LOOKOUT) -8.2f else R - 5.5f)

    private val m = Mesh(); private val light = Mesh(); private var ox = 0f; private var oz = 0f; private var oy = 0f; private var oyaw = 0f
    private val b = Builder(m, { kind, x, y, z, size, c -> val co = cos(oyaw); val si = sin(oyaw); light.halo(kind, ox + co * x + si * z, oy + y, oz - si * x + co * z, size, c, Mesh.hash(x * 3f + z * 7f + ox + oz)) }, { land.glow[Math.floorMod(it, land.glow.size)] }, land.leaf, land.leafLight, tone)
    private val warm = Color(0xFFFFC27A)
    private val paved = room in setOf(Room.MARKET, Room.PLAZA, Room.STAGE, Room.ALLEY)
    /** Patches where nothing grows: middle and radius. */
    private val bare = mutableListOf<Triple<Float, Float, Float>>()

    init {
        terrain()
        when (room) {
            Room.MARKET -> market(); Room.WOODS -> woods(); Room.WATERSIDE -> lake(); Room.GARDEN -> garden(); Room.GATEWAY -> gateway()
            Room.PLAZA -> plaza(); Room.CAMP -> camp(); Room.RUINS -> ruins(); Room.STAGE -> stage(); Room.ALLEY -> alley(); Room.GRAVEYARD -> graves(); Room.BRIDGE -> bridge(); Room.SHIP -> deck(); Room.DESERT -> dunes(); Room.PLATFORM -> platform(); Room.HARBOUR -> harbour(); Room.PASS -> pass(); else -> lookout()
        }
        if (feast) feast(); airs()
        wayOut(exit)
        green()
        m.tiled().let { mesh = it.first; tiles = it.second }; sprites = light.trimmed()
    }

    // ---- the ground
    /** Flat where you walk; a basin for the lake, a valley all round for the lookout, hills behind everything else. */
    private fun height(x: Float, z: Float): Float {
        val r = hypot(x, z)
        if (room == Room.LOOKOUT) { val k = ((r - R - 1f) / 26f).coerceIn(0f, 1f); val fall = -13f * k * k * (3f - 2f * k); val out = ((r - 165f) / 110f).coerceIn(0f, 1.8f); return fall + out * out * (20f + 9f * sin(x * 0.03f) + 7f * cos(z * 0.026f)) }
        if (room == Room.SHIP || room == Room.HARBOUR) return if (room == Room.SHIP && land.aloft) -90f else -9f
        val out = ((r - 48f) / 90f).coerceIn(0f, 1.6f); val hills = out * out * (13f + 7f * sin(x * 0.031f + seed) + 6f * cos(z * 0.027f))
        if (room == Room.BRIDGE) { val q = abs(z - RIVER); return if (q < 6f) -3.4f else if (q < 9.5f) -3.4f * (9.5f - q) / 3.5f else hills * ((q - 9.5f) / 46f).coerceAtMost(1f) }
        if (room == Room.PLATFORM) return if (abs(x) < 60f || abs(z) < 60f) -1f + hills * ((abs(x) - 30f) / 60f).coerceIn(0f, 1f) else hills - 1f
        if (room == Room.DESERT) return ((r - 13f) / 16f).coerceIn(0f, 1f) * (2.6f + 2.4f * sin(x * 0.13f + seed) + 1.8f * cos(z * 0.11f + x * 0.05f)) + hills * 0.5f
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
            val c = if (room == Room.PASS) Color(0xFFEDF2F8) else if (room == Room.DESERT) lerp(SAND, Color(0xFFD9AE78), (rings[k] / 160f).coerceAtMost(1f)) else if (sand) Color(0xFFD8C698) else if (room == Room.PLATFORM && abs((a[0] + d[0]) / 2) < 13f) Color(0xFF8A8178) else lerp(land.near, land.far, (rings[k] / 200f).coerceAtMost(1f)); val mat = if (sand || room == Room.DESERT || room == Room.PASS) Mat.SAND else if (room == Room.PLATFORM && abs((a[0] + d[0]) / 2) < 13f) Mat.COBBLE else Mat.GRASS
            m.tri(a, b, d, c, mat); if (k > 0) m.tri(a, d, e, c, mat)
        }
        if (paved) { m.disc(0f, 0f, 0.02f, R + 1.6f, R + 1.6f, dark(land.edge, 0.06f), Mat.COBBLE, 64); m.disc(0f, 0f, 0.04f, R + 0.9f, R + 0.9f, if (city) land.pave else dark(land.path, 0.1f), Mat.COBBLE, 64); bare += Triple(0f, 0f, R + 1.6f) }
        if (room !in setOf(Room.SHIP, Room.HARBOUR, Room.PASS)) { if (steel) skyline(m, land.glow, 62f, seed) else mountains(m, if (room == Room.DESERT) Color(0xFFC39A6E) else land.far) }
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
    /** In the city a lamp is a bent mast with a tube of light. */
    private fun mast(x: Float, z: Float, i: Int) { val g = land.glow[Math.floorMod(i, land.glow.size)]; put(x, z, atan2(-x, -z)) { m.round(0f, 0f, 0f, 0.2f, 0.5f, 0.14f, 8, Color(0xFF2A2E3A)); m.round(0f, 0f, 0.5f, 0.07f, 3.7f, 0.055f, 8, Color(0xFF3A4050)); m.block(0f, 0.55f, 0.13f, 1.35f, 3.66f, 3.76f, Color(0xFF2A2E3A)); m.block(0f, 0.62f, 0.08f, 1.05f, 3.6f, 3.66f, g, Mat.GLOW); m.block(0f, 0.085f, 0.05f, 0.03f, 0.7f, 3.3f, g, Mat.GLOW); sprite(0f, 0f, 3.5f, 0.7f, 1.7f, g) } }
    private fun lamp(x: Float, z: Float, i: Int, yaw: Float = atan2(z, -x)) { if (city) mast(x, z, i) else put(x, z, yaw) { lamppost(0f, 0f, i, 0f) }; solid(x, z, 0.16f, 0.16f, 1.1f, round = true); shine(x, 2.95f, z, 12f, land.glow[Math.floorMod(i, land.glow.size)]) }
    private fun tree(x: Float, z: Float, s: Float, i: Int, pine: Boolean = land.pines && i % 3 == 0) { if (dust) m.at(x, z, i * 1.3f, height(x, z) - 0.05f, s) { b.deadwood(i) } else b.tree(x, z, s, i, pine, land.blossom?.takeIf { i % 5 == 0 }, height(x, z) - 0.05f, fine = hypot(x, z) < 23f); if (abs(x) < R + 1 && abs(z) < R + 1) solid(x, z, 0.32f * s, 0.32f * s, 2.4f, round = true) }
    private fun bush(x: Float, z: Float, r: Float, i: Int) { b.bush(x, z, r, i); if (abs(x) < R && abs(z) < R) solid(x, z, r, r, 0.9f, round = true) }
    private fun house(x: Float, z: Float, look: Look, i: Int) { val yaw = atan2(-x, -z); put(x, z, yaw, height(x, z)) { build(if (city) Look.BLOCK else look, Math.floorMod(seed + i * 7, 97), true) }; val d = sizeOf(if (city) Look.BLOCK else look); solid(x, z, d[0] / 2, d[1] / 2, d[2], yaw); shine(x + sin(yaw) * (d[1] / 2 + 1f), 2.3f, z + cos(yaw) * (d[1] / 2 + 1f), 9f, land.glow[Math.floorMod(i, land.glow.size)]) }
    /** Houses in a half circle round the place, with their doors towards it; none in the way you came. */
    private fun row(r: Float, vararg looks: Look) { looks.forEachIndexed { i, l -> val a = PI.toFloat() + (i - (looks.size - 1) / 2f) * (4.5f / looks.size); house(sin(a) * r, cos(a) * r, l, i) } }
    private fun barrels(x: Float, z: Float) { b.barrel(x, z); b.barrel(x + 0.85f, z + 0.15f); b.barrel(x + 0.42f, z + 0.05f, y = 0.9f); solid(x + 0.42f, z + 0.1f, 0.9f, 0.5f, 1.8f) }
    private fun crate(x: Float, z: Float, i: Int) { b.crate(x, z, 0.9f, i * 0.6f, i % 4); solid(x, z, 0.5f, 0.5f, 0.8f, i * 0.6f) }
    private fun bench(x: Float, z: Float, yaw: Float) { b.bench(x, z, yaw); solid(x, z, 0.95f, 0.3f, 0.9f, yaw); for (q in listOf(-0.42f, 0.42f)) sit += Spot(Offset(x + cos(yaw) * q, z - sin(yaw) * q), yaw, Act.SIT) }
    private fun log(x: Float, z: Float, yaw: Float, l: Float = 1.8f) { put(x, z, yaw) { m.box(-l / 2, 0.08f, -0.2f, l / 2, 0.42f, 0.2f, OAK, Mat.PLANKS); for (q in listOf(-l / 2, l / 2)) m.box(q - 0.02f, 0.12f, -0.16f, q + 0.02f, 0.38f, 0.16f, pale(BOARD, 0.2f)) }; solid(x, z, l / 2, 0.24f, 0.5f, yaw); val n = Offset(sin(yaw), cos(yaw)); val to = if (n.x * -x + n.y * (-3.5f - z) > 0) yaw else yaw + PI.toFloat(); for (q in listOf(-0.45f, 0.45f)) sit += Spot(Offset(x + cos(yaw) * q, z - sin(yaw) * q), to, Act.SIT) }
    private fun fire(x: Float, z: Float, s: Float = 1f) { put(x, z) { for (i in 0..8) m.lump(sin(i * 0.698f) * 0.72f * s, 0.1f, cos(i * 0.698f) * 0.72f * s, 0.2f * s, ASHLAR, Mat.ROCK, i, 0.8f); for (i in 0..3) m.at(0f, 0f, i * 0.785f, 0.1f) { box(-0.5f * s, 0f, -0.07f, 0.5f * s, 0.14f, 0.07f, OAK, Mat.PLANKS) }; for (i in 0..2) sprite(2f, (i - 1) * 0.16f * s, 0.62f * s + i % 2 * 0.16f, 0.05f * i, 0.62f * s, Color(0xFFFF8A35)); sprite(0f, 0f, 0.7f, 0f, 2.4f * s, warm); sprite(1f, 0f, 1.2f, 0f, 0.7f, Color(0xFFB9B4AC)) }; solid(x, z, 0.85f * s, 0.85f * s, 0.6f, round = true); shine(x, 1.1f, z, 13f, Color(0xFFFF9A4A)) }
    private fun rock(x: Float, z: Float, r: Float, i: Int) { with(Things) { m.boulder(x, z, r, i, ASHLAR) }; if (r > 0.45f) solid(x, z, r * 0.85f, r * 0.85f, r, round = true) }
    private fun pole(x: Float, z: Float, h: Float) { m.round(x, z, 0f, 0.08f, h, 0.05f, 7, OAK, Mat.PLANKS); m.ball(x, h + 0.06f, z, 0.09f, 0.09f, 0.09f, GILT, n = 7); solid(x, z, 0.12f, 0.12f, 1.1f, round = true) }
    private fun string(x0: Float, z0: Float, x1: Float, z1: Float, h: Float, lit: Boolean = false) = garland(m, light, land, x0, z0, x1, z1, h, lit, seed, city, DYE)
    private fun spots(vararg p: Pair<Float, Float>, towards: Offset? = null, warmth: Offset? = null) { p.forEachIndexed { i, (x, z) -> spots += Spot(Offset(x, z), if (towards != null) atan2(towards.x - x, towards.y - z) else if (i % 2 == 0) 0.5f else -0.6f, if (warmth != null && hypot(warmth.x - x, warmth.y - z) < 3.4f && i % 2 == 0) Act.WARM else null) }
        // Every other one has found a seat.
        sit.filterIndexed { i, _ -> i % 2 == 0 }.take(4).forEachIndexed { i, s -> spots.add((if (room == Room.CAMP) i else 1 + i * 2).coerceAtMost(spots.size), s) } }

    // ---- the places
    private fun market() {
        for ((i, z) in listOf(-8.6f, -3.8f, 1f).withIndex()) for (q in listOf(-1f, 1f)) { val yaw = -q * 1.5708f; put(q * 6.3f, z, yaw) { stall(0f, 0f, 0f, i * 2 + if (q > 0) 1 else 0) }; solid(q * 6.0f, z, 1.65f, 0.85f, 2.6f, yaw); shine(q * 5.2f, 2.1f, z, 6.5f, warm); if (i < 2) if ((i + q.toInt()) % 2 == 0) barrels(q * 6.6f - 0.4f, z + 2.4f) else crate(q * 6.4f, z + 2.4f, i) }
        put(0f, -10.6f) { stall(0f, 0f, 0f, seed) }; solid(0f, -10.3f, 1.65f, 0.85f, 2.6f); shine(0f, 2.1f, -9.4f, 7f, warm)
        put(0f, -3.6f) { if (!plinth()) build(Look.WELL, seed, true) }; solid(0f, -3.6f, 1.35f, 1.35f, 1.1f, round = true)
        for (z in listOf(-6.3f, 3.6f)) { pole(-9.4f, z, 5f); pole(9.4f, z, 5f); string(-9.4f, z, 9.4f, z, 4.9f) }; string(-9.4f, -6.3f, 9.4f, 3.6f, 4.8f, lit = true)
        lamp(-11.5f, 7f, 0); lamp(11.5f, 7f, 1); lamp(-12f, -9f, 2); lamp(12f, -9f, 3)
        row(23.5f, Look.INN, Look.COTTAGE, Look.SHOP, Look.TOWNHALL, Look.STONE, Look.COTTAGE, Look.MANOR)
        crate(-2.6f, 6.4f, 1); crate(-3.5f, 5.9f, 2); spots(-3.9f to -7.6f, 3.8f to -3f, -3.8f to 1.4f, 2.4f to -7.6f, 3.9f to 2f, -1.9f to -5.6f, 1.8f to 4.4f, -7.8f to 6f)
    }
    /** What only this world has standing about and hanging in the air. */
    private fun airs() { val open = room == Room.PLAZA || room == Room.MARKET || room == Room.STAGE; val q = room == Room.HARBOUR
        when (world) {
            "wahrstadt" -> if (room == Room.MARKET) for (s in listOf(-1f, 1f)) { put(s * 10.6f, 4.8f, -s * 1.9f) { mirror() }; solid(s * 10.6f, 4.8f, 0.75f, 0.35f, 2.9f, -s * 1.9f) } else if (room == Room.ALLEY) { put(2.75f, 1.6f, -1.5708f) { mirror() }; solid(2.75f, 1.6f, 0.75f, 0.35f, 2.9f, -1.5708f) } else if (q) { put(9.6f, 5.8f, -2.4f) { mirror() }; solid(9.6f, 5.8f, 0.75f, 0.35f, 2.9f, -2.4f) }
            "schleife" -> { if (open || q) { put(-11f, if (q) -31f else -17f, 0.3f, 10.5f) { balloon(0) }; put(if (q) 26f else 12f, if (q) -44f else -27f, 1f, 17f) { balloon(2) }; put(-34f, -50f, 2f, 24f) { balloon(1) } }
                if (room == Room.PLAZA || q) { val spots = if (q) listOf(4.2f to 9.4f) else listOf(-10.4f to 1.4f, 10.2f to -0.8f); for ((i, p) in spots.withIndex()) put(p.first, p.second, 0.5f + i * 2f) { picnic(i) } } }
            "liedmark" -> if (open || q || room == Room.ALLEY) for (i in 0..(if (room == Room.ALLEY) 6 else 11)) { val a = i * 2.4f; val r = if (room == Room.ALLEY) 1.6f else 3.4f + i % 4 * 2.3f; put(sin(a) * r, if (room == Room.ALLEY) 6f - i * 3f else cos(a) * r - 4f, sin(i * 1.9f) * 0.6f, 3.1f + i % 5 * 0.75f, 0.8f + i % 3 * 0.25f) { note(i) } }
            "aschezeit" -> { if (room == Room.MARKET || room == Room.PLAZA || q) { val x = if (q) -9.6f else 10.8f; val z = if (q) 14f else 3.4f; put(x, z, 0.7f) { car(DYE[0], true) }; solid(x, z, 0.95f, 2.1f, 1.4f, 0.7f) }
                val fires = when (room) { Room.MARKET -> listOf(-10.6f to 4.6f, 2.8f to -8.9f); Room.HARBOUR -> listOf(2.6f to 0.2f, -7.6f to 7.8f); Room.ALLEY -> listOf(2.5f to 1.4f); else -> emptyList() }; for ((x, z) in fires) { put(x, z) { drum() }; solid(x, z, 0.4f, 0.4f, 1f, round = true); shine(x, 1.5f, z, 7f, Color(0xFFFF9A4A)) } }
            "halvern", "neonia" -> if (open || q) { val at = if (q) listOf(Triple(-9.4f, 14.2f, 1.2f), Triple(12f, 14f, -0.9f)) else listOf(Triple(-15.4f, 1.4f, 0.15f), Triple(15.6f, -0.6f, 3.2f), Triple(-15f, -7.4f, 0.35f)); for ((i, p) in at.withIndex()) { put(p.first, p.second, p.third) { car(listOf(Color(0xFFE0B22E), Color(0xFF35607A), Color(0xFFB23A35))[i], taxi = if (i == 0) land.glow[0] else null) }; solid(p.first, p.second, 0.95f, 2.1f, 1.4f, p.third) } }
        } }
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
    private fun boat(x: Float, y: Float, z: Float, yaw: Float) = put(x, z, yaw, y - 0.16f) { with(Things) { m.thing("boat", sx = 5.6f) } }
    private fun garden() {
        path(1.5f, 0f to R + 26f, 0f to 6f, 0f to -10f); path(1.2f, -9f to -1.5f, 9f to -1.5f)
        put(-2.9f, 7f, 2.4f) { with(Things) { m.thing("wheelbarrow", sx = 4.4f) } }; solid(-2.9f, 7f, 0.6f, 0.6f, 0.8f, round = true)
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
    private fun cart(x: Float, z: Float, yaw: Float) { put(x, z, yaw) { with(Things) { m.thing(if (seed % 2 == 0) "cart" else "cart-merchant", sx = 2.7f) } }; solid(x, z, 0.95f, 1.35f, 1.7f, yaw) }
    private fun plaza() {
        val well = dust; put(0f, -3f) { if (well) scrapMill() else fountain(true) }; if (!well) waters += floatArrayOf(0f, -3f, 0.56f, 2.6f); solid(0f, -3f, if (well) 1.35f else 3.15f, if (well) 1.35f else 3.15f, 1f, round = true)
        for (i in 0..3) { val a = i * 1.5708f + 0.785f; bench(sin(a) * 5.8f, cos(a) * 5.8f - 3f, a + PI.toFloat()) }
        for (i in 0..5) { val a = i * 1.0472f + 0.52f; val x = sin(a) * 9.6f; val z = cos(a) * 9.6f - 2f; if (z < 6f || abs(x) > 3f) lamp(x, z, i) }
        for (i in 0..7) { val a = i * 0.785f + 0.2f; val x = sin(a) * 7.9f; val z = cos(a) * 7.9f - 3f; if (abs(x) < 2f && z > 0) continue; if (world == "wahrstadt" && i % 2 == 0) { put(x, z, a) { mirror() }; solid(x, z, 0.75f, 0.35f, 2.9f, a); continue }; if (dust) { if (i % 2 == 0) { put(x, z) { drum() }; solid(x, z, 0.4f, 0.4f, 1f, round = true); shine(x, 1.5f, z, 7f, Color(0xFFFF9A4A)) }; continue }; put(x, z) { m.round(0f, 0f, 0f, 0.5f, 0.55f, 0.62f, 12, ASHLAR, Mat.STONE); m.lump(0f, 0.75f, 0f, 0.55f, leaf, Mat.LEAF, i, 0.8f); for (k in 0..6) m.ball(sin(k * 0.9f) * 0.4f, 0.95f + k % 2 * 0.12f, cos(k * 0.9f) * 0.4f, 0.11f, 0.1f, 0.11f, listOf(Color(0xFFE77C95), Color(0xFFF2C64B), Color(0xFFF6F0E4))[(k + i) % 3], n = 6) }; solid(x, z, 0.6f, 0.6f, 1.1f, round = true) }
        for ((x, z) in listOf(-12.6f to -6f, 12.6f to -6f, -12.4f to 5.4f, 12.4f to 5.4f)) { m.round(x, z, 0f, 1.2f, 0.3f, 1.2f, 16, ASHLAR, Mat.STONE); tree(x, z, 1.25f, (x + z).toInt() + 40, false) }
        row(23.5f, Look.STONE, Look.INN, Look.COTTAGE, Look.SPIRE, Look.MANOR, Look.SHOP, Look.COTTAGE)
        spots(-4.6f to -1f, 4.4f to -5f, -2.4f to 2.4f, 5f to 0.4f, 2.4f to 3f, -5.4f to -6f, 7f to 4f, -7f to 5.4f, towards = Offset(0f, -2f)); if (city) neon()
    }
    /** What makes a square belong to the neon city: rings of light in the ground, a carp of light over the fountain, a noodle bar, machines that sell anything. */
    private fun neon() {
        val g = land.glow; val iron = Color(0xFF2A2E3A)
        for ((k, r) in listOf(3.45f, 11.2f).withIndex()) for (i in 0 until 64) { if (i % 8 == 7) continue; val a = Mesh.TAU * i / 64; val e = Mesh.TAU * (i + 1) / 64
            fun q(t: Float, o: Float) = p3(sin(t) * o, 0.05f, cos(t) * o - 3f * (1 - k))
            val h = if (k == 0) 0.05f else 0.028f; m.quad(q(a, r + h), q(e, r + h), q(e, r - h), q(a, r - h), if (k == 0) g[1] else dark(g[0], 0.35f), Mat.GLOW) }
        run { val body = dark(g[1], 0.62f); val fin = dark(g[0], 0.5f); val rad = 1.7f; fun at(t: Float, y: Float, o: Float = 0f): FloatArray { val a = -1.3f + t * 2.3f; return p3(sin(a) * (rad + o), 4.75f + sin(t * 5.6f) * 0.3f + y, cos(a) * (rad + o) - 3f) }
            for (i in 0..18) { val t = i / 18f; val r = 0.46f * sin((t * 0.8f + 0.12f) * PI.toFloat()).let { it * (0.55f + 0.45f * t) } + 0.05f; val c = at(t, 0f); m.ball(c[0], c[1], c[2], r * 0.7f, r, r * 0.7f, if (i in 5..6 || i in 11..13) fin else body, Mat.GLOW, 9) }
            fun both(a: FloatArray, b: FloatArray, c: FloatArray, col: Color) { m.tri(a, b, c, col, Mat.GLOW); m.tri(a, c, b, col, Mat.GLOW) }
            both(at(0.02f, 0f), at(-0.34f, 0.62f), at(-0.16f, 0.04f), fin); both(at(0.02f, 0f), at(-0.16f, 0.04f), at(-0.34f, -0.5f), fin); both(at(0.72f, 0.34f), at(0.34f, 0.72f), at(0.38f, 0.3f), fin)
            for (o in listOf(-1f, 1f)) { both(at(0.74f, -0.12f, o * 0.26f), at(0.5f, -0.5f, o * 0.75f), at(0.6f, -0.14f, o * 0.26f), fin); val e = at(0.93f, 0.1f, o * 0.27f); m.ball(e[0], e[1], e[2], 0.07f, 0.07f, 0.07f, Color(0xFF10141C), Mat.PAINTED, 7); both(at(0.99f, -0.06f, o * 0.1f), at(1.12f, -0.3f, o * 0.42f), at(1.0f, -0.12f, o * 0.1f), fin) } }
        light.halo(0f, 0.3f, 4.8f, -2.4f, 1.8f, dark(g[1], 0.5f), 0.3f); shine(0f, 4.4f, -3f, 10f, g[1])
        // the noodle bar
        val x = 11.6f; val z = -0.4f; put(x, z, -1.5708f) {
            m.block(0f, 0f, 3.6f, 2f, 0f, 1.05f, Color(0xFF7A2F3C), Mat.PLANKS); m.block(0f, 0.75f, 3.9f, 0.7f, 1.05f, 1.15f, Color(0xFFC79A5E), Mat.PLANKS); m.block(0f, -0.95f, 3.6f, 0.12f, 1.05f, 2.7f, iron); for (k in listOf(-1f, 1f)) m.block(k * 1.74f, 0f, 0.12f, 2f, 1.05f, 2.7f, iron)
            m.block(0f, 0.25f, 4.2f, 2.9f, 2.7f, 2.84f, iron, floor = true); for (i in 0..5) m.block((i - 2.5f) * 0.62f, 1.62f, 0.56f, 0.03f, 2.22f, 2.7f, if (i % 2 == 0) Color(0xFFB4374A) else Color(0xFFEDE2D0), Mat.CLOTH)
            m.block(0f, 1.7f, 4.2f, 0.06f, 2.72f, 2.8f, dark(g[2], 0.45f), Mat.GLOW); for (k in listOf(-1.7f, 1.7f)) { m.ball(k, 2.36f, 1.5f, 0.2f, 0.25f, 0.2f, Color(0xFFFF8A5C), Mat.GLOW, 8); sprite(0f, k, 2.36f, 1.5f, 1.1f, Color(0xFFFF8A5C)) }
            // the bowl on the roof, steaming, with two sticks
            m.round(0f, 0.3f, 2.84f, 0.5f, 3.7f, 1.1f, 18, Color(0xFF8E2F4A), Mat.PAINTED); m.round(0f, 0.3f, 3.66f, 1.14f, 3.76f, 1.14f, 18, dark(g[2], 0.5f), Mat.GLOW, cap = false); m.disc(0f, 0.3f, 3.68f, 1.05f, 1.05f, Color(0xFFE9C46A), Mat.PAINTED, 18); for (k in 0..4) m.ball(sin(k * 1.3f) * 0.6f, 3.72f, 0.3f + cos(k * 1.3f) * 0.6f, 0.2f, 0.1f, 0.2f, listOf(Color(0xFFF6F0E4), Color(0xFF6FA35A), Color(0xFFD9694A))[k % 3], Mat.PAINTED, 7)
            for (i in 0..2) { m.round((i - 1) * 1.15f, 1.75f, 0f, 0.05f, 0.62f, 0.05f, 6, iron); m.round((i - 1) * 1.15f, 1.75f, 0.62f, 0.24f, 0.72f, 0.24f, 12, g[1], Mat.PAINTED) }; for (i in 0..2) m.round((i - 1) * 0.9f, 0.7f, 1.15f, 0.1f, 1.29f, 0.19f, 10, listOf(g[1], g[0], g[3])[i], Mat.PAINTED) }
        solid(x, z, 2f, 1.2f, 2.8f, -1.5708f); shine(x - 1.8f, 2.2f, z, 8f, Color(0xFFFFB07A)); for (i in listOf(-1f, 1f)) spots += Spot(Offset(x - 2.35f, z + i * 1.15f), 1.5708f)
        // the machines
        for (i in 0..2) { val vz = -1.7f + i * 1.25f; val c = g[(i * 3 + 1) % 4]; put(-12f, vz, 1.5708f) { m.block(0f, 0f, 1.1f, 0.85f, 0f, 2.1f, dark(c, 0.5f), Mat.PAINTED); m.block(-0.14f, 0.43f, 0.7f, 0.03f, 0.75f, 1.95f, Color(0xFF3C4C66), Mat.GLOW); for (r in 0..2) for (k in 0..3) m.round(-0.4f + k * 0.175f, 0.47f, 0.8f + r * 0.38f, 0.055f, 1.04f + r * 0.38f, 0.055f, 6, listOf(Color(0xFFD9534F), Color(0xFF3E8E7E), Color(0xFFE0A63A), Color(0xFF5B62B8))[(k + r + i) % 4], Mat.PAINTED); m.block(0.4f, 0.44f, 0.16f, 0.03f, 1.1f, 1.5f, dark(c, 0.45f), Mat.GLOW); m.block(-0.05f, 0.44f, 0.7f, 0.03f, 0.25f, 0.5f, Color(0xFF14161C)); m.block(0f, 0f, 1.12f, 0.87f, 2.1f, 2.18f, dark(c, 0.45f), Mat.GLOW) }; solid(-12f, vz, 0.55f, 0.43f, 2.1f, 1.5708f) }
        shine(-10.8f, 1.6f, -0.4f, 7f, Color(0xFFBFD8FF))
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
        fire(0f, -3f, 1.15f); for ((x, z, yaw) in listOf(Triple(2.3f, -3.5f, 1.2f), Triple(-1.5f, -5.2f, 0.6f), Triple(-2.4f, -2.4f, 1.9f))) log(x, z, yaw)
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

    // ---- where only adventures lead
    private fun wall(x: Float, z: Float, hw: Float, hd: Float, h: Float = 0f) { solids += Solid(x, z, hw, hd, 0f, h) }
    /** Between the backs of the houses: washing overhead, barrels, one lamp and a wet gutter. */
    private fun alley() {
        val looks = listOf(Look.COTTAGE, Look.STONE, Look.HUT, Look.SHOP, Look.STONE, Look.COTTAGE)
        for (q in listOf(-1f, 1f)) { var z = -R - 4f; var i = if (q > 0) 3 else 0; while (z < R + 7f) { val l = if (city) Look.BLOCK else looks[(i + seed) % 6]; val d = sizeOf(l); val mid = z + d[0] / 2; val x = q * (3.1f + d[1] / 2)
            put(x, mid, -q * 1.5708f) { build(l, Math.floorMod(seed + i * 11, 97), true) }; shine(q * 2.7f, 2.4f, mid, 6f, land.glow[i % land.glow.size]); z += d[0] - 0.35f; i++ }; wall(q * 8f, 0f, 5f, 24f, 9f) }
        house(0f, -R - 4.4f, Look.INN, 5); wall(0f, -R - 1f, 4f, 0.8f, 7f)
        m.quad(p3(-0.22f, 0.055f, R + 2f), p3(0.22f, 0.055f, R + 2f), p3(0.22f, 0.055f, -R), p3(-0.22f, 0.055f, -R), dark(land.path, 0.3f), Mat.COBBLE)
        for ((i, z) in listOf(5.6f, 0.6f, -4.6f, -9.4f).withIndex()) { val y = 4.6f + i % 2 * 0.7f; fun at(t: Float) = p3(-3.1f + 6.2f * t, y - 1.2f * t * (1f - t), z + (t - 0.5f) * (if (i % 2 == 0) 1.4f else -1.2f))
            for (k in 0..11) { val a = at(k / 12f); val e = at((k + 1) / 12f); m.quad(p3(a[0], a[1] - 0.02f, a[2]), p3(e[0], e[1] - 0.02f, e[2]), p3(e[0], e[1] + 0.01f, e[2]), p3(a[0], a[1] + 0.01f, a[2]), IRON); m.quad(p3(e[0], e[1] - 0.02f, e[2]), p3(a[0], a[1] - 0.02f, a[2]), p3(a[0], a[1] + 0.01f, a[2]), p3(e[0], e[1] + 0.01f, e[2]), IRON) }
            for (k in 0..4) { val a = at(0.12f + k * 0.16f); val w = 0.5f + k % 2 * 0.22f; val l = 0.75f + Mesh.hash(k * 2.3f + i) * 0.5f; val c = listOf(Color(0xFFF3ECDD), DYE[0], Color(0xFFDDE4E8), DYE[2], DYE[1])[(k + i * 2) % 5]; m.block(a[0], a[2], w, 0.03f, a[1] - l, a[1], c, Mat.CLOTH); if (k % 2 == 1) for (s in listOf(-1f, 1f)) m.block(a[0] + s * w * 0.62f, a[2], 0.2f, 0.03f, a[1] - 0.32f, a[1], c, Mat.CLOTH) } }
        barrels(-2.7f, 3.4f); crate(2.4f, 6.2f, 1); crate(2.5f, -2.6f, 2); b.crate(2.45f, -2.6f, 0.65f, 0.5f, 3); barrels(1.6f, -8.2f); crate(-2.4f, -6.2f, 3); lamp(-2.5f, -1.4f, 0, 0f); lamp(2.6f, -11.6f, 1, PI.toFloat())
        spots(-1.7f to 0.8f, 1.7f to -0.6f, -1.6f to -4.1f, 1.8f to -5.4f, -1.1f to -8.6f, 0.6f to -11f, 1.5f to 3.4f, -1.4f to 6f)
    }
    private fun stone(x: Float, z: Float, i: Int) { val c = lerp(ASHLAR, Color(0xFF6F7A72), Mesh.hash(i * 1.3f) * 0.7f); val lean = (Mesh.hash(i * 2.7f) - 0.5f) * 0.3f; put(x, z, lean) { m.block(0f, 0f, 0.9f, 0.4f, 0f, 0.14f, dark(c, 0.1f), Mat.STONE)
        when (i % 4) { 0 -> { m.block(0f, 0f, 0.66f, 0.17f, 0.1f, 0.85f, c, Mat.STONE); m.round(0f, 0f, 0f, 0.01f, 0.01f, 0.01f, 3, c); for (k in 0 until 10) { val a = PI.toFloat() * k / 10; val e = PI.toFloat() * (k + 1) / 10; val f = { t: Float, o: Float -> p3(cos(t) * 0.33f, 0.85f + sin(t) * 0.33f, o) }; m.tri(p3(0f, 0.85f, 0.085f), f(a, 0.085f), f(e, 0.085f), c, Mat.STONE); m.tri(p3(0f, 0.85f, -0.085f), f(e, -0.085f), f(a, -0.085f), c, Mat.STONE); m.quad(f(a, 0.085f), f(a, -0.085f), f(e, -0.085f), f(e, 0.085f), c, Mat.STONE) } }
            1 -> { m.block(0f, 0f, 0.17f, 0.16f, 0.1f, 1.55f, c, Mat.STONE); m.block(0f, 0f, 0.78f, 0.16f, 1.02f, 1.19f, c, Mat.STONE) }
            2 -> { m.block(0f, 0f, 0.72f, 0.2f, 0.1f, 1.02f, c, Mat.STONE); m.block(0f, 0f, 0.86f, 0.3f, 1.02f, 1.12f, pale(c), Mat.STONE) }
            else -> m.lump(0f, 0.4f, 0f, 0.5f, c, Mat.ROCK, i, 0.95f) }
        for (k in 0..2) if (i % 4 == 0 || i % 4 == 2) m.block((k % 2) * 0.03f, if (i % 4 == 0) 0.088f else 0.102f, 0.42f - k * 0.08f, 0.01f, 0.78f - k * 0.14f, 0.82f - k * 0.14f, dark(c, 0.35f))
        m.ball(0f, 0.02f, 0.95f, 0.42f, 0.16f, 0.72f, dark(land.path, 0.45f), Mat.GRASS, 10)
        if (i % 3 == 0) { m.round(0.2f, 0.36f, 0.08f, 0.05f, 0.24f, 0.05f, 8, pale(LIME, 0.5f)); sprite(2f, 0.2f, 0.32f, 0.36f, 0.09f, Color(0xFFFFB04A)); sprite(0f, 0.2f, 0.32f, 0.36f, 0.7f, warm) } }; solid(x, z, 0.45f, 0.24f, 1f, lean) }
    private fun bareTree(x: Float, z: Float, s: Float, i: Int) { val c = Color(0xFF4A4038); fun limb(a: FloatArray, dx: Float, dy: Float, dz: Float, r: Float, left: Int, k: Int) { val e = p3(a[0] + dx, a[1] + dy, a[2] + dz); val r1 = r * 0.62f
            for (n in 0 until 6) { val p = n * 1.0472f; val q = p + 1.0472f; val f = { o: FloatArray, t: Float, w: Float -> p3(o[0] + cos(t) * w, o[1] - (dx * cos(t)) * w * 0.4f, o[2] + sin(t) * w) }; m.quad(f(a, q, r), f(a, p, r), f(e, p, r1), f(e, q, r1), c, Mat.PLANKS) }
            if (left > 0) for (n in 0..2) { val t = k * 1.9f + n * 2.3f + i; limb(e, sin(t) * dy * 0.62f, dy * (0.5f + Mesh.hash(t) * 0.25f), cos(t) * dy * 0.62f, r1, left - 1, k * 3 + n + 1) } }
        limb(p3(x, 0f, z), 0.2f * s, 1.9f * s, 0.1f * s, 0.24f * s, 3, 1); solid(x, z, 0.35f * s, 0.35f * s, 2.4f, round = true) }
    private fun graves() {
        path(1.4f, 0f to R + 26f, 0.3f to 6f, -0.3f to 0f, 0f to -8f); m.disc(0f, -8.6f, 0.075f, 3.4f, 2.6f, dark(land.path, 0.14f), Mat.COBBLE, 28); bare += Triple(0f, -8.6f, 3.4f)
        var i = seed; for ((r, z) in listOf(6.4f, 3.2f, 0f, -3.2f, -6.4f).withIndex()) for (x in listOf(-9.6f, -7.2f, -4.8f, -2.6f, 2.6f, 4.8f, 7.2f, 9.6f)) { i++; if (Mesh.hash(i * 3.3f) < 0.16f) continue; stone(x + (Mesh.hash(i * 1.1f) - 0.5f) * 0.5f, z + (Mesh.hash(i * 1.9f) - 0.5f) * 0.5f + (if (abs(x) > 9f) r % 2 * 0.4f else 0f), i) }
        // A crypt at the end of the path, with its door ajar and a light within.
        put(0f, -12f) { val c = pale(ASHLAR, 0.05f); m.block(0f, 0f, 4.6f, 3.6f, 0f, 0.3f, c, Mat.STONE, floor = true); m.block(0f, -0.2f, 3.8f, 2.8f, 0.3f, 3.1f, c, Mat.STONE); for (q in listOf(-1.5f, -0.75f, 0.75f, 1.5f)) m.round(q, 1.4f, 0.3f, 0.17f, 2.9f, 0.14f, 12, pale(c)); m.block(0f, 0f, 4.4f, 3.6f, 2.9f, 3.15f, pale(c), Mat.STONE, floor = true)
            for (s in listOf(1.8f, -1.8f)) { val a = p3(-2.2f, 3.15f, s); val e = p3(2.2f, 3.15f, s); val t = p3(0f, 4.3f, s); if (s > 0) m.tri(a, e, t, c, Mat.STONE) else m.tri(e, a, t, c, Mat.STONE) }; m.quad(p3(2.3f, 3.1f, 1.9f), p3(2.3f, 3.1f, -1.9f), p3(0f, 4.4f, -1.9f), p3(0f, 4.4f, 1.9f), dark(TILE[1], 0.3f), Mat.TILES); m.quad(p3(-2.3f, 3.1f, -1.9f), p3(-2.3f, 3.1f, 1.9f), p3(0f, 4.4f, 1.9f), p3(0f, 4.4f, -1.9f), dark(TILE[1], 0.3f), Mat.TILES)
            m.block(0f, 1.21f, 1.1f, 0.04f, 0.3f, 2.4f, Color(0xFF14181C)); m.block(0.12f, 1.24f, 0.2f, 0.02f, 0.3f, 2.3f, if (city) land.glow[1] else Color(0xFF7FE3D0), Mat.GLOW); m.block(-0.3f, 1.27f, 0.62f, 0.08f, 0.3f, 2.4f, dark(OAK, 0.2f), Mat.PLANKS); sprite(0f, 0.12f, 1.4f, 1.4f, 2.2f, if (city) land.glow[1] else Color(0xFF7FE3D0)) }; solid(0f, -12f, 2.3f, 1.8f, 4f); shine(0.2f, 1.4f, -9.6f, 6f, Color(0xFF7FE3D0))
        bareTree(-6f, -10.6f, 1.5f, 1); bareTree(7.4f, -9.4f, 1.25f, 4); bareTree(-12f, 4.6f, 1.35f, 7); bareTree(12.2f, 1.4f, 1.1f, 2); lamp(-2.2f, 8.4f, 0, 0f); lamp(2.2f, -5f, 1, PI.toFloat()); bench(-4.4f, 9.4f, 2.6f)
        // An iron fence all round.
        for (side in 0..3) for (k in -36..36) { val u = k * 0.4f; val o = R - 0.35f; if (side == 3 && abs(u) < 2.2f) continue; val x = when (side) { 1 -> -o; 2 -> o; else -> u }; val z = when (side) { 0 -> -o; 3 -> o; else -> u }; if (k % 9 == 0) { m.block(x, z, 0.4f, 0.4f, 0f, 1.7f, ASHLAR, Mat.STONE); m.block(x, z, 0.5f, 0.5f, 1.7f, 1.8f, pale(ASHLAR), Mat.STONE) } else { m.block(x, z, 0.04f, 0.04f, 0f, 1.45f, IRON); m.round(x, z, 1.45f, 0.05f, 1.62f, 0f, 4, IRON) }; if (k < 36) for (y in listOf(0.25f, 1.25f)) if (side == 0 || side == 3) { if (side == 0 || k !in -6..5) m.box(x, y, z - 0.02f, x + 0.4f, y + 0.05f, z + 0.02f, IRON) } else m.box(x - 0.02f, y, z, x + 0.02f, y + 0.05f, z + 0.4f, IRON) }
        repeat(22) { k -> light.halo(3f, sin(k * 2.4f) * (3f + k * 0.42f), 0.5f + k % 4 * 0.4f, cos(k * 2.4f) * (3f + k * 0.42f) - 2f, 0.15f, Color(0xFF9FE8DC), Mesh.hash(k * 1.9f)) }
        spots(-1.2f to 1.6f, 1.3f to -1.4f, -1.4f to -7.2f, 1.7f to -8f, 3.7f to 4.8f, -3.7f to 1.6f, 3.6f to -4.8f, -1f to 5f)
    }
    /** Stone arches over a river; you come from the south and the far bank is as walkable as this one. */
    private fun bridge() {
        path(1.7f, 0f to R + 26f, 0f to 5f); path(1.7f, 0f to -13f, 0.6f to -20f, -3f to -40f); m.quad(p3(-230f, -1.5f, RIVER + 9f), p3(230f, -1.5f, RIVER + 9f), p3(230f, -1.5f, RIVER - 9f), p3(-230f, -1.5f, RIVER - 9f), Color(0xFF2F6F8F), Mat.WATER); waters += floatArrayOf(0f, RIVER, -1.5f, 9f)
        val c = pale(ASHLAR, 0.05f); val z0 = RIVER - 10f; val z1 = RIVER + 10f; val hw = 2.5f
        m.box(-hw, -0.5f, z0, hw, 0.055f, z1, c, Mat.COBBLE, floor = true)
        for (q in listOf(-1f, 1f)) { m.box(q * hw - 0.2f, 0f, z0, q * hw + 0.2f, 0.95f, z1, c, Mat.STONE); m.box(q * hw - 0.28f, 0.95f, z0 - 0.1f, q * hw + 0.28f, 1.08f, z1 + 0.1f, pale(c), Mat.STONE, floor = true); wall(q * hw, RIVER, 0.3f, 10.1f, 1f)
            // Three arches, seen from the side.
            for (k in 0..2) { val mid = RIVER + (k - 1) * 6.2f; for (n in 0 until 12) { val a = PI.toFloat() * n / 12; val e = PI.toFloat() * (n + 1) / 12; val x = q * (hw + 0.02f); val pa = p3(x, -2.9f + sin(a) * 2.3f, mid + cos(a) * 2.5f); val pe = p3(x, -2.9f + sin(e) * 2.3f, mid + cos(e) * 2.5f); val ta = p3(x, 0f, pa[2]); val te = p3(x, 0f, pe[2]); if (q > 0) m.quad(pa, ta, te, pe, c, Mat.STONE) else m.quad(ta, pa, pe, te, c, Mat.STONE); if (q > 0) { val fa = p3(-x, pa[1], pa[2]); val fe = p3(-x, pe[1], pe[2]); m.quad(pe, fe, fa, pa, dark(c, 0.2f), Mat.STONE); m.quad(pa, fa, fe, pe, dark(c, 0.2f), Mat.STONE) } } }
            for (z in listOf(RIVER - 3.1f, RIVER + 3.1f)) { m.round(q * hw, z, -3.4f, 1.1f, -0.2f, 0.7f, 8, c, Mat.STONE); m.block(q * (hw + 0.35f), z, 0.9f, 1.3f, -0.2f, 1.08f, c, Mat.STONE, floor = true); put(q * (hw + 0.35f), z) { m.block(0f, 0f, 0.3f, 0.3f, 1.08f, 1.5f, IRON); m.at(0f, 0f, y = 1.8f) { lantern(if (z > RIVER) 0 else 1) }; sprite(0f, 0f, 1.8f, 0f, 1.8f, land.glow[0]) }; shine(q * hw, 2f, z, 9f) }
            // No way down into the water.
            wall(q * (hw + 8.2f), RIVER, 7.9f, 8.2f) }
        // A toll hut with its bar, reeds, a boat below.
        put(-4.6f, 8.4f, 1.2f) { m.block(0f, 0f, 1.7f, 1.5f, 0f, 2.5f, BOARD, Mat.PLANKS); m.block(0f, 0.76f, 0.95f, 0.05f, 0.1f, 2.1f, dark(OAK, 0.45f)); gable(1.7f, 1.5f, 2.5f, 0.8f, DYE[0], Mat.TILES, BOARD, Mat.PLANKS, 0.25f, 0.1f) }; solid(-4.6f, 8.4f, 0.85f, 0.75f, 3f, 1.2f); m.block(-2.3f, 7.4f, 0.2f, 0.2f, 0f, 1.2f, OAK); for (k in 0..7) { val f = { t: Int, o: Float, zz: Float -> p3(-2.3f + t * 0.14f + o, 1.05f + t * 0.42f, 7.4f + zz) }; val c = if (k % 2 == 0) Color(0xFFC8443C) else Color(0xFFF3ECDD); for ((x0, z0, x1, z1) in listOf(listOf(-0.07f, 0.06f, 0.07f, 0.06f), listOf(0.07f, 0.06f, 0.07f, -0.06f), listOf(0.07f, -0.06f, -0.07f, -0.06f), listOf(-0.07f, -0.06f, -0.07f, 0.06f))) m.quad(f(k, x0, z0), f(k, x1, z1), f(k + 1, x1, z1), f(k + 1, x0, z0), c) }; solid(-2.3f, 7.4f, 0.2f, 0.2f, 1.2f)
        boat(6.4f, -1.5f, RIVER + 1f, 1.2f); repeat(60) { k -> val x = (if (k % 2 == 0) 1 else -1) * (3.6f + Mesh.hash(k * 1.7f) * 22f); val z = RIVER + (if (k % 4 < 2) 1 else -1) * (7.1f + Mesh.hash(k * 2.3f) * 0.8f); m.round(x, z, -2.4f, 0.035f, -0.3f + Mesh.hash(k * 2.7f) * 0.7f, 0.02f, 4, land.leaf, Mat.LEAF) }
        for ((k, p) in listOf(-10f to 9f, 10.4f to 8.4f, 12.6f to 11.6f, -11.6f to -13f, 9f to -13.2f).withIndex()) tree(p.first, p.second, 1.3f + k % 3 * 0.2f, k); house(-20f, 16f, Look.COTTAGE, 1); house(17f, -26f, Look.TOWER, 2); house(-19f, -25f, Look.COTTAGE, 3)
        crate(4.6f, 8.6f, 1); barrels(5.6f, 7.6f); spots(-1.6f to 2.4f, 1.6f to -0.4f, -1.5f to -4.2f, 1.5f to -7f, 3.2f to 9f, -2.4f to 9.6f, 0.8f to -12.6f, 1.4f to 4f)
    }
    /** Hull, planks, masts and sails; with [walk] you stand on it. */
    private fun vessel(walk: Boolean) { val hull = Color(0xFF7A5232)
        fun half(z: Float) = if (z > -6f) 4.3f else 4.3f * kotlin.math.sqrt((1f - ((-6f - z) / 10.5f).let { it * it }).coerceAtLeast(0f))
        var z = -16.4f; val stern = if (walk) R + 1f else 9.2f; while (z < stern) { val a = half(z); val e = half(z + 0.4f); if (e > 0.15f) { val c = BOARD; m.quad(p3(-e, 0.05f, z + 0.4f), p3(e, 0.05f, z + 0.4f), p3(a, 0.05f, z), p3(-a, 0.05f, z), c, Mat.PLANKS)
                for (q in listOf(-1f, 1f)) { val g = { h: Float, y: Float, w: Float, zz: Float -> p3(q * h * w, y, zz) }; val r = { a0: FloatArray, b0: FloatArray, c0: FloatArray, d0: FloatArray, col: Color -> m.quad(a0, b0, c0, d0, col, Mat.PLANKS); m.quad(b0, a0, d0, c0, col, Mat.PLANKS) }
                    r(g(a, 0f, 1f, z), g(e, 0f, 1f, z + 0.4f), g(e, 0.95f, 1.02f, z + 0.4f), g(a, 0.95f, 1.02f, z), hull); r(g(a, -3f, 0.8f, z), g(e, -3f, 0.8f, z + 0.4f), g(e, 0f, 1f, z + 0.4f), g(a, 0f, 1f, z), dark(hull, 0.2f)); r(g(a, 0.95f, 0.98f, z), g(e, 0.95f, 0.98f, z + 0.4f), g(e, 0.98f, 1.07f, z + 0.4f), g(a, 0.98f, 1.07f, z), OAK)
                    if (walk) wall(q * (e + 5f), z + 0.2f, 5f, 0.3f) } }; z += 0.4f }
        if (walk) wall(0f, -16f, 4f, 1.2f); m.at(0f, -16.2f, 0f, 0.7f) { quad(p3(-0.14f, 0f, 0f), p3(0.14f, 0f, 0f), p3(0.05f, 2f, -5.6f), p3(-0.05f, 2f, -5.6f), OAK, Mat.PLANKS); quad(p3(0.14f, -0.24f, 0f), p3(-0.14f, -0.24f, 0f), p3(-0.05f, 1.9f, -5.6f), p3(0.05f, 1.9f, -5.6f), OAK, Mat.PLANKS) }
        // In the harbour one sees it from behind: a cabin with lit windows, a carved rail, a lantern on either side.
        if (!walk) { m.quad(p3(-3.44f, -3f, 9.62f), p3(3.44f, -3f, 9.62f), p3(4.3f, 0f, 9.62f), p3(-4.3f, 0f, 9.62f), dark(hull, 0.2f), Mat.PLANKS); m.block(0f, 7.7f, 8.5f, 3.9f, 0f, 2.7f, hull, Mat.PLANKS); m.block(0f, 7.7f, 8.9f, 4.3f, 2.7f, 2.86f, OAK, Mat.PLANKS, floor = true); for (y in listOf(0.05f, 1f)) m.box(-4.4f, y, 9.62f, 4.4f, y + 0.14f, 9.76f, Color(0xFFC79A4B), Mat.PAINTED)
            for (i in -1..1) { m.block(i * 2.2f, 9.66f, 1.3f, 0.08f, 1.32f, 2.4f, Color(0xFFC79A4B), Mat.PAINTED); m.block(i * 2.2f, 9.7f, 1.06f, 0.06f, 1.44f, 2.28f, land.glow[0], Mat.LIT); for (k in -1..1) m.block(i * 2.2f + k * 0.3f, 9.74f, 0.05f, 0.03f, 1.44f, 2.28f, OAK) }
            for (k in 0..14) m.block(-4.2f + k * 0.6f, 9.7f, 0.1f, 0.1f, 2.86f, 3.5f, OAK, Mat.PLANKS); m.box(-4.4f, 3.5f, 9.6f, 4.4f, 3.62f, 9.8f, OAK, Mat.PLANKS); for (q in listOf(-1f, 1f)) { m.block(q * 4.1f, 9.7f, 0.14f, 0.14f, 3.6f, 4.1f, OAK, Mat.PLANKS); m.at(q * 4.1f, 9.7f, y = 4.3f) { with(b) { lantern(0) } } } }
        // Two masts with their sails, shrouds, a lantern and the wheel behind you.
        for ((k, mz) in listOf(-5.4f, 3.4f).withIndex()) { val tall = 15f - k * 1.5f; m.round(0f, mz, 0f, 0.27f, tall, 0.12f, 12, OAK, Mat.PLANKS); if (walk) solid(0f, mz, 0.34f, 0.34f, 3f, round = true)
            for ((n, y) in listOf(5.2f, 10f).withIndex()) { val w = 4.6f - n * 1.1f; val hgt = 4f - n * 0.4f; for (yy in listOf(y, y + hgt)) m.box(-w - 0.2f, yy - 0.07f, mz - 0.07f - 0.28f, w + 0.2f, yy + 0.07f, mz + 0.07f - 0.28f, OAK, Mat.PLANKS)
                for (i in 0 until 20) for (j in 0 until 10) { fun f(u: Int, v: Int, o: Float = 0f): FloatArray { val s = u / 10f - 1f; val t = v / 10f; return p3(s * w, y + t * hgt, mz - 0.3f - (1f - s * s) * sin(t * PI.toFloat()) * 1.1f + o) }
                    val c = if (k == 0 && n == 0 && i in 6..13 && j in 2..7) DYE[Math.floorMod(seed, 4)] else if (tone.mark != null && j / 2 % 2 == 1) pale(DYE[if (world == "wahrstadt") 0 else 3], 0.25f) else Color(0xFFF1E8D4); m.quad(f(i, j), f(i + 1, j), f(i + 1, j + 1), f(i, j + 1), c, Mat.CLOTH); m.quad(f(i + 1, j, -0.09f), f(i, j, -0.09f), f(i, j + 1, -0.09f), f(i + 1, j + 1, -0.09f), dark(c, 0.06f), Mat.CLOTH) } }
            for (q in listOf(-1f, 1f)) for (s in 0..3) { val foot = p3(q * 4.2f, 0.95f, mz + 0.4f + s * 0.55f); val top = p3(q * 0.1f, 9.6f, mz + 0.1f); m.quad(foot, p3(foot[0], foot[1], foot[2] + 0.05f), p3(top[0], top[1], top[2] + 0.05f), top, Color(0xFF77684E)); m.quad(p3(foot[0], foot[1], foot[2] + 0.05f), foot, top, p3(top[0], top[1], top[2] + 0.05f), Color(0xFF77684E)) }
            m.tri(p3(0f, tall, mz), p3(0f, tall - 0.8f, mz), p3(-1.7f, tall - 0.4f, mz - 0.4f), DYE[1]); m.tri(p3(0f, tall, mz), p3(-1.7f, tall - 0.4f, mz - 0.4f), p3(0f, tall - 0.8f, mz), DYE[1]) }
    }
    /** The deck of a ship on the open sea, bow to the north. */
    /** Where ships fly: a floor of cloud far below, banks of it all round, and islands that hang in the air with their roots out. */
    private fun depths() { val white = Color(0xFFE9EEF6); m.disc(0f, 0f, -22f, 420f, 420f, Color(0xFFDCE5F0), Mat.PLASTER, 64)
        for (k in 0 until 110) { val a = k * 2.4f; val r = 24f + k * 1.7f; val s = 5f + Mesh.hash(k * 1.3f + seed) * 8f + r * 0.05f; for (q in 0..2) m.lump(sin(a) * r + (q - 1) * s * 0.9f, -18f + Mesh.hash(k * 0.7f) * 7f - q % 2 * 1.5f, cos(a) * r + q * 1.3f, s * (0.7f + 0.3f * (q % 2)), white, Mat.PLASTER, k + q * 31, 0.5f, 0.05f) }
        for (k in 0..6) { val a = -1.2f + k * 0.9f + Mesh.hash(k + seed * 0.1f) * 0.3f; val r = 46f + k * 17f; val s = 7f + k % 3 * 4f; val x = sin(a) * r; val z = -cos(a) * r; val y = -7f + k * 37 % 15
            m.lump(x, y, z, s, land.near, Mat.GRASS, k, 0.28f); m.lump(x, y - s * 0.42f, z, s * 0.82f, Color(0xFF8A7C70), Mat.ROCK, k + 9, 0.55f); m.round(x, z, y - s * 1.9f, 0.1f, y - s * 0.6f, s * 0.52f, 9, Color(0xFF7A6D62), Mat.ROCK)
            for (q in 0..3) { val e = q * 1.7f + k; val tx = x + sin(e) * s * 0.45f; val tz = z + cos(e) * s * 0.45f; m.round(tx, tz, y + s * 0.15f, 0.22f, y + s * 0.5f, 0.16f, 6, OAK); m.lump(tx, y + s * 0.55f, tz, s * 0.2f, land.leaf, Mat.LEAF, q + k) } }
        // The bell that keeps the ship up.
        put(-2.9f, 6.4f) { for (q in listOf(-0.5f, 0.5f)) m.block(q, 0f, 0.12f, 0.12f, 0f, 2f, OAK, Mat.PLANKS); m.block(0f, 0f, 1.24f, 0.14f, 1.95f, 2.08f, OAK, Mat.PLANKS); m.round(0f, 0f, 1.05f, 0.36f, 1.3f, 0.26f, 14, GILT, Mat.GOLD); m.round(0f, 0f, 1.3f, 0.26f, 1.78f, 0.17f, 14, GILT, Mat.GOLD); m.ball(0f, 1f, 0f, 0.07f, 0.09f, 0.07f, Color(0xFF4A4038), Mat.IRON, 8) }; solid(-2.9f, 6.4f, 0.65f, 0.2f, 2f) }
    private fun deck() {
        val sea = -2.6f; if (land.aloft) depths() else { m.disc(0f, 0f, sea, 420f, 420f, Color(0xFF24617F), Mat.WATER, 96); waters += floatArrayOf(0f, 0f, sea, 60f) }; val hull = Color(0xFF7A5232)
        vessel(true)
        put(0f, 3f) { m.at(0f, -0.42f, y = 2.3f) { lantern(0) }; sprite(0f, 0f, 2.3f, -0.42f, 2f, land.glow[0]) }; shine(0f, 2.3f, 2f, 10f); put(0f, -5.8f) { m.at(0f, -0.1f, y = 2.4f) { lantern(1) }; sprite(0f, 0f, 2.4f, -0.1f, 2f, land.glow[0]) }; shine(0f, 2.3f, -6.6f, 10f)
        put(0f, 6.4f) { m.block(0f, 0f, 0.4f, 0.4f, 0f, 0.9f, OAK, Mat.PLANKS); for (k in 0 until 16) { val a = Mesh.TAU * k / 16; val e = Mesh.TAU * (k + 1) / 16; val f = { t: Float, r: Float, o: Float -> p3(sin(t) * r, 1.15f + cos(t) * r, -0.3f + o) }; for (o in listOf(0.04f, -0.04f)) { m.quad(f(a, 0.44f, o), f(e, 0.44f, o), f(e, 0.54f, o), f(a, 0.54f, o), BOARD, Mat.PLANKS); m.quad(f(e, 0.44f, o), f(a, 0.44f, o), f(a, 0.54f, o), f(e, 0.54f, o), BOARD, Mat.PLANKS) }; if (k % 2 == 0) { m.quad(f(a - 0.05f, 0f, 0f), f(a + 0.05f, 0.7f, 0f), f(a - 0.05f, 0.7f, 0f), f(a - 0.1f, 0f, 0f), OAK); m.quad(f(a - 0.05f, 0.7f, 0f), f(a + 0.05f, 0.7f, 0f), f(a + 0.03f, 0f, 0f), f(a - 0.03f, 0f, 0f), OAK) } }; m.ball(0f, 1.15f, -0.3f, 0.1f, 0.1f, 0.1f, GILT, n = 10) }; solid(0f, 6.4f, 0.55f, 0.4f, 1.6f)
        barrels(2.6f, -1f); crate(-3.2f, 0.4f, 1); crate(-3.1f, 1.5f, 2); crate(3.2f, 8.4f, 3); m.block(0f, -1.1f, 1.7f, 1.7f, 0.05f, 0.3f, OAK, Mat.PLANKS); m.block(0f, -1.1f, 1.4f, 1.4f, 0.3f, 0.33f, Color(0xFF20262C)); for (k in -2..2) { m.block(k * 0.3f, -1.1f, 0.06f, 1.4f, 0.32f, 0.36f, BOARD); m.block(0f, -1.1f + k * 0.3f, 1.4f, 0.06f, 0.32f, 0.36f, BOARD) }; solid(0f, -1.1f, 0.9f, 0.9f, 0.4f)
        for (k in 0..4) for (n in 0 until 12) { val a = Mesh.TAU * n / 12; m.lump(-2.6f + sin(a) * 0.4f, 0.1f + k * 0.07f, -8.4f + cos(a) * 0.4f, 0.09f, Color(0xFFC9AE7C), Mat.ROCK, n + k, 0.7f) }; solid(-2.6f, -8.4f, 0.5f, 0.5f, 0.5f, round = true)
        // Cabin door at the way back; islands far off.
        put(0f, R + 1.4f, PI.toFloat()) { m.block(0f, 0f, 8.6f, 1.6f, 0f, 2.9f, hull, Mat.PLANKS); m.block(0f, 0.82f, 1.1f, 0.06f, 0f, 2.1f, dark(OAK, 0.3f), Mat.PLANKS); for (q in listOf(-2.6f, 2.6f)) { m.block(q, 0.82f, 1f, 0.05f, 1f, 1.9f, OAK); m.block(q, 0.85f, 0.84f, 0.03f, 1.08f, 1.82f, land.glow[0], Mat.LIT) }; m.block(0f, 0f, 9f, 2f, 2.9f, 3.05f, OAK, Mat.PLANKS, floor = true) }; shine(0f, 2f, R - 1f, 7f)
        if (!land.aloft) for (k in 0..4) { val a = -1.1f + k * 0.62f + Mesh.hash(k + seed * 0.1f) * 0.3f; val r = 170f + k * 22f; m.lump(sin(a) * r, sea - 4f, -cos(a) * r, 16f + k % 3 * 7f, land.far, Mat.GRASS, k, 0.8f) }
        spots(-2.4f to -2.6f, 2.6f to -3.4f, -2.9f to 3.6f, 1.8f to 4.6f, -1.4f to -10f, 1.5f to -9f, -2.4f to 7.6f, 2.2f to 1.2f)
    }
    /** A quay with a crane and warehouses; a ship lies alongside, others wait further out. */
    /** In the neon city goods come in boxes: a freighter with its load and a bridge full of light. */
    private fun freighter(i: Int) { val hull = if (dust) listOf(Color(0xFF7A4530), Color(0xFF6A4A38))[i % 2] else listOf(Color(0xFF27324A), Color(0xFF5A2A38), Color(0xFF214A4E), Color(0xFF3B3350))[i % 4]; val g = land.glow
        fun half(z: Float) = if (z > -8f) 4.3f else 4.3f * kotlin.math.sqrt((1f - ((-8f - z) / 8.5f).let { it * it }).coerceAtLeast(0f))
        var z = -16.4f; while (z < 9.6f) { val a = half(z); val e = half(z + 0.4f); if (e > 0.15f) { m.quad(p3(-e, 0.05f, z + 0.4f), p3(e, 0.05f, z + 0.4f), p3(a, 0.05f, z), p3(-a, 0.05f, z), Color(0xFF4A505E), Mat.PAINTED)
            for (q in listOf(-1f, 1f)) { fun band(y0: Float, w0: Float, y1: Float, w1: Float, c: Color, mat: Float) { val k = p3(q * a * w0, y0, z); val l = p3(q * e * w0, y0, z + 0.4f); val n = p3(q * e * w1, y1, z + 0.4f); val o = p3(q * a * w1, y1, z); m.quad(k, l, n, o, c, mat); m.quad(l, k, o, n, c, mat) }
                band(-3f, 0.8f, -0.9f, 0.94f, Color(0xFF7A3038), Mat.PAINTED); band(-0.9f, 0.94f, 0.95f, 1.02f, hull, Mat.PAINTED); if (!dust) band(0.52f, 1.012f, 0.62f, 1.016f, dark(g[i % g.size], 0.3f), Mat.GLOW); band(0.95f, 0.98f, 0.98f, 1.05f, pale(hull, 0.2f), Mat.PAINTED) } }; z += 0.4f }
        m.box(-3.44f, -3f, 9.5f, 3.44f, 0.05f, 9.62f, dark(hull, 0.1f), Mat.PAINTED); m.box(-4.35f, 0f, 9.5f, 4.35f, 0.97f, 9.62f, hull, Mat.PAINTED)
        for (row in 0..2) for (col in 0..2) for (h in 0..(Math.floorMod(seed + i * 5 + row * 3 + col * 7, 3))) box(-2.55f + col * 2.55f, -7.6f + row * 4.1f, 0.05f + h * 1.75f, i * 9 + row * 5 + col * 3 + h * 2)
        // The bridge: two storeys, a band of windows, a mast that blinks.
        m.block(0f, 7.1f, 6.8f, 3.2f, 0.05f, 4.2f, if (dust) Color(0xFF8F7C6C) else Color(0xFFC9D0DA), Mat.PAINTED); m.block(0f, 7f, 8.2f, 3f, 4.2f, 6.2f, if (dust) Color(0xFFA08C78) else Color(0xFFDDE3EA), Mat.PAINTED); m.block(0f, 7f, 8.5f, 3.3f, 6.2f, 6.36f, hull, Mat.PAINTED, floor = true)
        for (s in listOf(-1f, 1f)) { m.block(0f, 7f + s * 1.52f, 7.6f, 0.05f, 4.9f, 5.7f, g[1 % g.size], if (dust) Mat.GLASS else Mat.LIT); for (k in -2..2) { m.block(k * 1.25f, 7.1f + s * 1.62f, 0.6f, 0.05f, 2.5f, 3.2f, Color(0xFFFFDDA0), if (dust) Mat.GLASS else Mat.LIT); m.block(k * 1.5f, 7f + s * 1.55f, 0.07f, 0.05f, 4.9f, 5.7f, Color(0xFF39404E), Mat.PAINTED) } }
        m.round(0f, 7f, 6.3f, 0.09f, 9f, 0.05f, 6, IRON); m.ball(0f, 9.05f, 7f, 0.14f, 0.14f, 0.14f, DYE[0], Mat.GLOW, 6); m.round(2.4f, 7.6f, 6.3f, 0.5f, 8f, 0.45f, 12, hull, Mat.PAINTED); m.round(2.4f, 7.6f, 7.3f, 0.5f, 7.6f, 0.49f, 12, dark(g[i % g.size], 0.3f), Mat.GLOW) }
    /** A steel box with ribs. */
    private fun box(x: Float, z: Float, y: Float, i: Int) { val c = listOf(Color(0xFFB4453F), Color(0xFF2F7F86), Color(0xFFC98A34), Color(0xFF4A5FA0), Color(0xFF7D4A93), Color(0xFF8C939E))[Math.floorMod(i, 6)].let { if (dust) app.velthar.ui.street.dark(androidx.compose.ui.graphics.lerp(it, Color(0xFF8A5A40), 0.55f), 0.1f) else it }
        m.block(x, z, 2.3f, 3.7f, y, y + 1.7f, c, Mat.PAINTED); for (k in 0..6) { m.block(x, z - 1.62f + k * 0.54f, 2.36f, 0.16f, y + 0.12f, y + 1.58f, dark(c, 0.14f), Mat.PAINTED); if (k < 5) for (s in listOf(-1f, 1f)) m.block(x - 0.92f + k * 0.46f, z + s * 1.85f, 0.14f, 0.06f, y + 0.12f, y + 1.58f, dark(c, 0.14f), Mat.PAINTED) } }
    private fun harbour() {
        if (steel) skyline(m, land.glow, 100f, seed)
        val sea = -1.7f; val edge = -7f; m.quad(p3(-420f, sea, edge + 1f), p3(420f, sea, edge + 1f), p3(420f, sea, -420f), p3(-420f, sea, -420f), if (dust) Color(0xFFA98E68) else Color(0xFF24617F), if (dust) Mat.SAND else Mat.WATER); if (!dust) waters += floatArrayOf(0f, -24f, sea, 24f)
        m.box(-46f, -4f, edge, 46f, 0.05f, 30f, land.pave.let { if (city) it else Color(0xFFA2927B) }, Mat.COBBLE, floor = true); m.box(-46f, -4f, edge - 0.5f, 46f, 0.14f, edge + 0.1f, pale(ASHLAR, 0.08f), Mat.STONE, floor = true)
        // A pier runs out beside the ship.
        for (i in 0..24) { val z = edge - 0.6f - i * 0.29f; m.box(-1.9f, -0.12f, z - 0.13f, 1.3f, 0.055f, z + 0.13f, if (i % 3 == 0) dark(BOARD, 0.08f) else BOARD, Mat.PLANKS) }; for (z in listOf(-9f, -11.4f, -13.8f)) for (q in listOf(-1.8f, 1.2f)) m.round(q, z, -4f, 0.14f, 0.7f, 0.12f, 8, OAK, Mat.PLANKS)
        wall(-9f, -14f, 7.1f, 6.9f); wall(9f, -14f, 7.7f, 6.9f); wall(0f, -15.6f, 3f, 1.1f)
        m.at(8.6f, -16f, 0.06f, -0.3f, 0.92f) { if (steel || dust) freighter(0) else vessel(false) }; put(3.1f, -9.2f, 0f) { for (k in 0..7) m.at(k * 0.24f, 0f, 0f, 0.05f + k * 0.075f) { block(0f, 0f, 0.22f, 0.9f, 0f, 0.05f, BOARD, Mat.PLANKS, floor = true) } }
        for ((k, p) in listOf(-34f to -62f, 40f to -96f, -78f to -128f).withIndex()) m.at(p.first, p.second, 0.7f + k * 1.4f, -0.3f, 0.9f) { if (steel || dust) freighter(k + 1) else vessel(false) }; boat(-4.6f, sea, -9.4f, 0.4f); boat(-8.4f, sea, -11f, 1.9f)
        // The crane: a post, an arm, a crate on the hook. In the city it is steel.
        val beam = if (steel) Color(0xFFC98A34) else OAK; val post = if (steel) Color(0xFF39404E) else BOARD; val stuff = if (steel) Mat.PAINTED else Mat.PLANKS
        put(-7.2f, -4.4f, 0.5f) { m.block(0f, 0f, 2f, 2f, 0f, 0.5f, beam, stuff); m.block(0f, 0f, 0.42f, 0.42f, 0.5f, 6f, post, stuff); for ((x0, y0, x1, y1) in listOf(listOf(0f, 5.6f, 5f, 7.3f), listOf(0f, 3f, 2.6f, 6.4f), listOf(0f, 5.9f, -1.6f, 6.9f))) { val l = hypot(x1 - x0, y1 - y0); val nx = -(y1 - y0) / l * 0.14f; val ny = (x1 - x0) / l * 0.14f; for (o in listOf(0.14f, -0.14f)) { val q = listOf(p3(x0 - nx, y0 - ny, o), p3(x1 - nx, y1 - ny, o), p3(x1 + nx, y1 + ny, o), p3(x0 + nx, y0 + ny, o)); m.quad(q[0], q[1], q[2], q[3], beam, stuff); m.quad(q[1], q[0], q[3], q[2], beam, stuff) }; for (g in listOf(1f, -1f)) { val q = listOf(p3(x0 + nx * g, y0 + ny * g, 0.14f), p3(x1 + nx * g, y1 + ny * g, 0.14f), p3(x1 + nx * g, y1 + ny * g, -0.14f), p3(x0 + nx * g, y0 + ny * g, -0.14f)); m.quad(q[0], q[1], q[2], q[3], beam, stuff); m.quad(q[1], q[0], q[3], q[2], beam, stuff) } }
            m.block(4.8f, 0f, 0.04f, 0.04f, 3.1f, 7.2f, IRON); if (steel) box(4.8f, 0f, 1.9f, 1) else m.at(4.8f, 0f, 0.3f, 2.1f) { block(0f, 0f, 1.1f, 1.1f, 0f, 0.95f, BOARD, Mat.PLANKS); for (q in listOf(-0.42f, 0.42f)) block(q, 0f, 0.1f, 1.14f, -0.02f, 0.97f, OAK) } }; solid(-7.2f, -4.4f, 1.1f, 1.1f, 6f, 0.5f)
        for ((x, z) in listOf(-3.6f to -6.2f, 3.2f to -6.3f, 7f to -6.2f, 11f to -6.2f)) { m.round(x, z, 0f, 0.2f, 0.5f, 0.17f, 10, IRON); m.round(x, z, 0.5f, 0.27f, 0.62f, 0.24f, 10, IRON); solid(x, z, 0.3f, 0.3f, 0.6f, round = true) }
        for (k in 0..3) for (n in 0 until 12) { val a = Mesh.TAU * n / 12; m.lump(5.2f + sin(a) * 0.45f, 0.1f + k * 0.08f, -4.6f + cos(a) * 0.45f, 0.1f, Color(0xFFC9AE7C), Mat.ROCK, n + k, 0.7f) }; solid(5.2f, -4.6f, 0.55f, 0.55f, 0.5f, round = true)
        // Nets to dry, fish, barrels and crates.
        put(-10.4f, 1.4f, 1.3f) { for (q in listOf(-1.7f, 1.7f)) m.block(q, 0f, 0.12f, 0.12f, 0f, 2.3f, OAK); m.box(-1.8f, 2.2f, -0.05f, 1.8f, 2.3f, 0.05f, OAK); for (i in 0..17) for (o in listOf(0f)) { val u = -1.7f + i * 0.2f; m.box(u - 0.012f, 0.3f + sin(i * 0.37f).let { it * it } * 0.4f, -0.01f, u + 0.012f, 2.2f, 0.01f, Color(0xFF8FA49A)) }; for (i in 0..8) m.box(-1.7f, 0.6f + i * 0.19f, -0.01f, 1.7f, 0.624f + i * 0.19f, 0.01f, Color(0xFF8FA49A)); for (i in 0..5) m.ball(-1.5f + i * 0.6f, 0.55f, 0f, 0.09f, 0.09f, 0.09f, Color(0xFFD9534A), n = 7) }; solid(-10.4f, 1.4f, 1.8f, 0.2f, 1f, 1.3f)
        barrels(8.6f, -1.6f); barrels(-4.6f, -2.6f); for ((k, p) in listOf(6.6f to 1.8f, 7.7f to 2.1f, 11f to 1.4f, -6.2f to 3.2f, -11f to -2.6f).withIndex()) crate(p.first, p.second, k); m.at(7.1f, 1.95f, 0f, 0.74f) { b.crate(0f, 0f, 0.8f, 0.4f, 1) }
        lamp(-3.2f, 1.8f, 0, 0f); lamp(3.6f, -2.2f, 1, PI.toFloat()); lamp(12.4f, -4.4f, 2); lamp(-12.6f, -5f, 3); bench(4.4f, 5.4f, PI.toFloat() + 0.2f)
        put(-1.5f, -13.6f) { m.block(0f, 0f, 0.12f, 0.12f, 0f, 1.8f, OAK); m.at(0f, 0f, y = 2f) { lantern(0) }; sprite(0f, 0f, 2f, 0f, 1.9f, land.glow[0]) }; solid(-1.5f, -13.6f, 0.15f, 0.15f, 1.8f); shine(-1.4f, 2f, -13.4f, 10f)
        for ((k, p) in listOf(-20f to 8f, -13f to 21f, 13f to 21f, 20.5f to 9f, 27f to -1f, -27f to -1.4f, -37f to -1f, 37f to -1f).withIndex()) { val l = listOf(Look.INN, Look.STONE, Look.BARN, Look.SHOP, Look.STONE, Look.BARN, Look.COTTAGE, Look.INN)[k]; val yaw = if (abs(p.first) > 25f) PI.toFloat() else atan2(-p.first, -p.second); put(p.first, p.second, yaw) { build(if (city) Look.BLOCK else l, Math.floorMod(seed + k * 7, 97), true) } }
        // The town behind it: a closed row of houses with a street between them, trees and roofs further up, the fish market in front.
        m.box(-90f, -4f, 30f, 90f, 0.03f, 96f, land.near, Mat.GRASS, floor = true); for (q in listOf(-1f, 1f)) m.box(if (q < 0) -90f else 46f, -4f, 4f, if (q < 0) -46f else 90f, 0.02f, 30f, land.near, Mat.GRASS, floor = true)
        m.box(-2.6f, 0f, 29.9f, 2.6f, 0.06f, 92f, land.pave.let { if (city) it else pale(ASHLAR, 0.02f) }, Mat.COBBLE, floor = true)
        for ((k, p) in listOf(-6.4f to 26.5f, 6.4f to 26.5f, -23f to 18f, 24f to 18.5f, -7.4f to 38f, 7.4f to 38.5f, -19f to 34f, 19f to 34f, -31f to 27f, 32f to 27f, 0.4f to 62f).withIndex()) { val l = listOf(Look.COTTAGE, Look.SHOP, Look.INN, Look.COTTAGE, Look.STONE, Look.COTTAGE, Look.MANOR, Look.STONE, Look.COTTAGE, Look.BARN, Look.TOWNHALL)[k]
            val yaw = if (k in 4..5) (if (p.first < 0) 1.5708f else -1.5708f) else atan2(-p.first, -p.second); put(p.first, p.second, yaw) { build(if (city) Look.BLOCK else l, Math.floorMod(seed + 50 + k * 11, 97), true) } }
        if (!dust) for (k in 0..25) { val x = -62f + k * 5f + Mesh.hash(k * 1.9f) * 3f; val z = 47f + Mesh.hash(k * 3.7f + seed) * 26f; if (abs(x) > 8f) b.tree(x, z, 1.7f + Mesh.hash(k * 2.3f) * 0.9f, k, land.pines && k % 3 == 0, land.blossom?.takeIf { k % 5 == 0 }, 0f, fine = false) }
        for ((k, p) in listOf(Triple(-10.2f, 6.2f, 1.9f), Triple(-6.6f, 11.4f, 2.55f), Triple(10.6f, 7.4f, -1.95f)).withIndex()) { val (x, z, yaw) = p; put(x, z, yaw) { stall(0f, 0f, 0f, k + seed % 3) }; solid(x + sin(yaw) * 0.3f, z + cos(yaw) * 0.3f, 1.65f, 0.85f, 2.6f, yaw); shine(x + sin(yaw) * 1.1f, 2.1f, z + cos(yaw) * 1.1f, 6.5f, warm) }
        cart(7.2f, 11.8f, 2.3f); crate(-8.6f, 9.2f, 2); barrels(9.2f, 10.2f)
        pole(-12.2f, 3f, 5f); pole(-3.6f, 13.6f, 5f); pole(12.4f, 4.6f, 5f); pole(3.6f, 13.6f, 5f); string(-12.2f, 3f, -3.6f, 13.6f, 4.9f, lit = true); string(12.4f, 4.6f, 3.6f, 13.6f, 4.9f, lit = true); string(-3.6f, 13.6f, 3.6f, 13.6f, 4.9f)
        put(-60f, -48f, 0f, -2f, 1.3f) { m.lump(0f, 0f, 0f, 9f, ASHLAR, Mat.ROCK, 3, 0.5f); m.round(0f, 0f, 2f, 2.5f, 15f, 1.7f, 18, Color(0xFFF3ECDD), Mat.PLASTER); for (k in 0..2) m.round(0f, 0f, 4.4f + k * 3.6f, 2.37f - k * 0.22f, 6f + k * 3.6f, 2.26f - k * 0.22f, 18, Color(0xFFC8443C), Mat.PLASTER, cap = false); m.round(0f, 0f, 15f, 2.1f, 15.3f, 2.1f, 18, IRON); m.round(0f, 0f, 15.3f, 1.2f, 17f, 1.2f, 12, Color(0xFFFFE9B0), Mat.GLOW); m.round(0f, 0f, 17f, 1.7f, 18.4f, 0f, 12, Color(0xFFC8443C)); sprite(0f, 0f, 16.2f, 0f, 9f, warm) }
        spots(-1.5f to -4.4f, 1.8f to -3.4f, -0.9f to -11.6f, 5.6f to -1f, -5.8f to 0.6f, 1.9f to 3.6f, -8.6f to -1.4f, 9.6f to 3.8f)
    }
    /** Up where the trees end: a path between rocks, snow, a cairn with flags, and the hut of whoever keeps the pass. */
    private fun pass() {
        for (q in listOf(-1f, 1f)) for (k in 0..11) { val z = 16f - k * 3.6f; val r = 3f + Mesh.hash(k * 1.7f + q + seed) * 2.6f; val x = q * (10.4f + r * 0.6f + Mesh.hash(k * 2.3f + q) * 1.6f); m.lump(x, r * 0.35f, z, r, Color(0xFF858A93), Mat.ROCK, k, 1.35f, 0.2f); m.lump(x + q * 5f, r, z + 1f, r * 2f, Color(0xFF747A86), Mat.ROCK, k + 30, 1.5f, 0.2f); m.lump(x + q * 0.2f, r * 1.22f, z, r * 0.68f, Color(0xFFF4F7FB), Mat.PLASTER, k + 60, 0.55f); if (abs(z) < R + 3) solid(x, z, r * 0.92f, r * 0.92f, r * 1.4f, round = true) }
        for (k in 0..8) { val a = PI.toFloat() + (k - 4) * 0.3f; val r = 74f + k % 3 * 17f; val h = 34f + Mesh.hash(k * 3.1f + seed) * 26f; val x = sin(a) * r; val z = cos(a) * r; m.lump(x, 2f, z, h * 0.62f, Color(0xFF7D8698), Mat.ROCK, k + 90, 1.25f, 0.22f); m.lump(x, h * 0.34f, z, h * 0.46f, Color(0xFFF1F5FA), Mat.PLASTER, k + 120, 1.1f, 0.2f) }
        put(-3.6f, -5.6f) { var y = 0f; for (k in 0..6) { val r = 0.72f - k * 0.085f; m.lump(Mesh.hash(k * 1.3f) * 0.08f, y + r * 0.45f, 0f, r, Color(0xFF7C818B), Mat.ROCK, k, 0.6f); y += r * 0.62f }; m.block(0f, 0f, 0.08f, 0.08f, 1.6f, 4f, OAK) }; solid(-3.6f, -5.6f, 0.75f, 0.75f, 2.4f, round = true); pole(5.6f, -7.6f, 3.6f); string(-3.6f, -5.6f, 5.6f, -7.6f, 3.8f); pole(-7f, 2f, 3.2f); string(-3.6f, -5.6f, -7f, 2f, 3.7f)
        put(5.4f, -1f, -1.1f) { build(Look.HUT, seed % 90, true) }; solid(5.4f, -1f, 2.9f, 3.3f, 5.4f, -1.1f); shine(2f, 2.2f, 0.4f, 8f); fire(-2.6f, 3.4f, 0.8f); log(-4.4f, 2.8f, 1.2f); barrels(2.2f, 5.4f); for (k in 0..6) rock(-7f + k * 2.2f, -9.6f - k % 3, 0.35f + k % 3 * 0.2f, k)
        for (z in listOf(9f, 4f, -2f, -8f, -14f)) for (q in listOf(-1f, 1f)) { m.block(q * 1.9f, z, 0.1f, 0.1f, 0f, 1.5f, OAK); m.block(q * 1.9f, z, 0.12f, 0.12f, 1.1f, 1.3f, Color(0xFFC8443C)) }
        for (k in 0..9) b.tree((if (k % 2 == 0) -1 else 1) * (6.4f + k % 3 * 1.1f), 9f - k * 2.6f, 0.55f + k % 3 * 0.14f, k, true, null, 0f)
        // Somebody has walked here before you: a trodden way between the poles, and steps that leave it.
        fun step(x: Float, z: Float, yaw: Float, side: Float) { val c = cos(yaw); val s = sin(yaw); m.disc(x + c * side, z - s * side, 0.03f, 0.10f + 0.07f * abs(s), 0.17f - 0.07f * abs(s), Color(0xFFB9C9E2), Mat.SAND, 10) }
        for (k in 0..70) { val z = 34f - k * 0.62f; step(0.3f * sin(z * 0.35f), z, 0f, if (k % 2 == 0) 0.16f else -0.16f); if (k % 3 != 0) step(0.75f + 0.25f * sin(z * 0.5f + 1f), z + 0.2f, 0f, if (k % 2 == 0) 0.15f else -0.15f) }
        for (k in 0..11) step(-0.4f - k * 0.52f * 0.42f, 4.6f - k * 0.1f, 1.45f, if (k % 2 == 0) 0.15f else -0.15f)
        // Down the way you came: pines to both sides, and in the valley the village whose smoke you still see.
        for (k in 0..45) { val z = 17f + Mesh.hash(k * 1.3f + seed) * 44f; val x = (if (k % 2 == 0) -1f else 1f) * (4.4f + Mesh.hash(k * 2.9f) * 15f + (z - 17f) * 0.16f); b.tree(x, z, 0.8f + Mesh.hash(k * 3.7f) * 0.9f, k, true, null, 0f, fine = false) }
        for ((k, p) in listOf(-8f to 58f, 3.4f to 66f, 11f to 56f, -2.6f to 49f).withIndex()) put(p.first, p.second, atan2(-p.first, -p.second), 0f, 0.95f) { build(listOf(Look.HUT, Look.STONE, Look.COTTAGE, Look.HUT)[k], (seed + k * 13) % 97, true) }
        for (k in 0..8) { val q = if (k % 2 == 0) -1f else 1f; val r = 0.5f + Mesh.hash(k * 5.1f) * 0.9f; val z = 11f + k * 2.6f; val x = q * (3.6f + r + k % 3 * 0.8f); rock(x, z, r, k); m.ball(x, r * 0.95f, z, r * 0.7f, r * 0.3f, r * 0.7f, Color(0xFFF4F7FB), Mat.PLASTER, n = 10) }
        put(-3.4f, 7.2f, 0.5f) { for (q in listOf(-0.34f, 0.34f)) { m.box(q - 0.04f, 0.04f, -0.9f, q + 0.04f, 0.12f, 0.9f, OAK, Mat.PLANKS); m.box(q - 0.04f, 0.12f, 0.82f, q + 0.04f, 0.42f, 0.9f, OAK, Mat.PLANKS) }; for (n in 0..4) m.box(-0.42f, 0.24f, -0.8f + n * 0.32f, 0.42f, 0.29f, -0.56f + n * 0.32f, BOARD, Mat.PLANKS); m.lump(0f, 0.42f, -0.1f, 0.34f, DYE[1], Mat.CLOTH, seed, 0.7f) }; solid(-3.4f, 7.2f, 0.5f, 0.95f, 0.8f, 0.5f)
        spots(-1.6f to 2f, -2.4f to 5f, 0.9f to -2.6f, -1.2f to -8f, 1.4f to -10.4f, 0.4f to 4f, towards = Offset(-2.6f, 3.4f), warmth = Offset(-2.6f, 3.4f))
    }
    /** Sand to all sides: a spring with two palms, old bones, columns someone forgot here. */
    private fun dunes() {
        val water = 0.075f; m.disc(5.4f, -6f, 0.04f, 4.1f, 3.3f, dark(SAND, 0.18f), Mat.PLASTER, 36); m.disc(5.4f, -6f, water, 3.3f, 2.5f, Color(0xFF3C8E9A), Mat.WATER, 36); waters += floatArrayOf(5.4f, -6f, water, 2.8f); solid(5.4f, -6f, 2.7f, 2f, 0.1f)
        fun palm(x: Float, z: Float, s: Float, lean: Float) { for (k in 0..8) { val t = k / 9f; val u = (k + 1) / 9f; m.round(x + lean * t * t, z, t * 5f * s, 0.2f * s, u * 5f * s + 0.04f, 0.15f * s, 9, if (k % 2 == 0) Color(0xFF8D6B45) else Color(0xFF7B5B39), Mat.PLANKS) }; val cx = x + lean; val cy = 5f * s
            for (k in 0..10) { val a = k * 0.571f; val dx = sin(a); val dz = cos(a); val droop = 0.9f + k % 3 * 0.4f; for (n in 0..4) { val f = { v: Int, side: Float -> val t = v / 5f; val w = 0.32f * sin((0.12f + t * 0.88f) * PI.toFloat()) * s + 0.02f; p3(cx + dx * t * 2.5f * s + dz * w * side, cy + (0.55f * t - droop * t * t * 1.5f) * s - abs(side) * 0.12f, z + dz * t * 2.5f * s - dx * w * side) }; val c = if (k % 2 == 0) Color(0xFF5E8A3C) else Color(0xFF7BA24A); for (side in listOf(-1f, 1f)) { m.quad(f(n, 0f), f(n + 1, 0f), f(n + 1, side), f(n, side), c, Mat.LEAF); m.quad(f(n, side), f(n + 1, side), f(n + 1, 0f), f(n, 0f), c, Mat.LEAF) } } }
            for (k in 0..3) m.ball(cx + sin(k * 1.6f) * 0.2f, cy - 0.15f, z + cos(k * 1.6f) * 0.2f, 0.13f, 0.15f, 0.13f, Color(0xFF6B4A2C), n = 8); solid(x, z, 0.25f, 0.25f, 2.4f, round = true) }
        palm(2.2f, -8.6f, 1.1f, -0.9f); palm(8.9f, -4f, 0.95f, 0.8f); palm(7.6f, -9.4f, 1.25f, 0.5f)
        for (k in 0..26) { val a = k * 2.4f; val x = 5.4f + sin(a) * 3.5f; val z = -6f + cos(a) * 2.7f; val h = 0.4f + Mesh.hash(k * 1.7f) * 0.5f; for (n in 0..2) m.round(x + n * 0.07f, z + n % 2 * 0.08f, 0f, 0.025f, h + n * 0.1f, 0.01f, 4, Color(0xFF7E9A4C), Mat.LEAF) }
        // The bones of something very large.
        val bone = Color(0xFFEDE3CC); put(-7f, -5.4f, 0.5f) { for (k in 0..5) { val z = -3.2f + k * 1.3f; val r = 1.75f - abs(k - 2.2f) * 0.24f; for (q in listOf(-1f, 1f)) for (n in 0 until 12) { val f = { t: Int, o: Float, zz: Float -> val w = 0.6f + t * 0.17f; val rr = r + o * (1f - t / 15f); p3(q * sin(w) * rr, -0.35f + (1f - cos(w)) * r + (r - rr) * cos(w), z + zz * (1f - t / 15f) - t * 0.03f) }; for ((o0, z0, o1, z1) in listOf(listOf(0.09f, 0.08f, 0.09f, -0.08f), listOf(0.09f, -0.08f, -0.09f, -0.08f), listOf(-0.09f, -0.08f, -0.09f, 0.08f), listOf(-0.09f, 0.08f, 0.09f, 0.08f))) { m.quad(f(n, o0, z0), f(n, o1, z1), f(n + 1, o1, z1), f(n + 1, o0, z0), bone); m.quad(f(n, o1, z1), f(n, o0, z0), f(n + 1, o0, z0), f(n + 1, o1, z1), bone) } } }; for (k in 0..11) m.ball(0f, 0.12f, -3.8f + k * 0.62f, 0.17f, 0.2f, 0.22f, bone, n = 8); m.ball(0f, 0.45f, 4.6f, 0.7f, 0.55f, 1f, bone, n = 14); for (q in listOf(-1f, 1f)) { m.ball(q * 0.36f, 0.62f, 5.2f, 0.17f, 0.17f, 0.2f, Color(0xFF4A4034), n = 9); m.round(q * 0.5f, 4.4f, 0.75f, 0.13f, 1.6f, 0.02f, 8, bone) } }; solid(-7f, -5.4f, 1.6f, 4.6f, 2f, 0.5f)
        for ((k, p) in listOf(-3.4f to -11.4f, -1f to -12.4f, 1.6f to -12.8f, -10.8f to 3.4f).withIndex()) { val h = listOf(4.4f, 2f, 3.6f, 1.2f)[k]; m.block(p.first, p.second, 1.4f, 1.4f, 0f, 0.35f, pale(SAND, 0.15f), Mat.STONE); m.round(p.first, p.second, 0.35f, 0.52f, h, 0.44f, 14, pale(SAND, 0.1f), Mat.STONE); if (k % 2 == 0) m.block(p.first, p.second, 1.3f, 1.3f, h, h + 0.35f, pale(SAND, 0.2f), Mat.STONE); solid(p.first, p.second, 0.75f, 0.75f, h, round = true) }
        for (k in 0..13) { val a = k * 2.4f + 0.7f; val r = 8f + k * 0.55f; val x = sin(a) * r; val z = cos(a) * r; if (abs(x) > 2f && solids.none { it.holds(x, z, 0.8f) }) if (k % 3 == 0) put(x, z, k * 1f) { val g = Color(0xFF5F8A56); m.round(0f, 0f, 0f, 0.2f, 1.7f, 0.17f, 10, g); m.ball(0f, 1.7f, 0f, 0.17f, 0.17f, 0.17f, g, n = 10); for (q in listOf(-1f, 1f)) { m.ball(q * 0.35f, 0.8f + q * 0.15f, 0f, 0.3f, 0.11f, 0.11f, g, n = 9); m.round(q * 0.55f, 0f, 0.8f + q * 0.15f, 0.11f, 1.35f + q * 0.2f, 0.1f, 9, g) } }.also { solid(x, z, 0.3f, 0.3f, 1.8f, round = true) } else rock(x, z, 0.25f + Mesh.hash(k * 1.7f) * 0.4f, k) }
        // What the sand has not swallowed yet: a broken gate, and rocks the wind has worn round.
        val worn = pale(SAND, 0.1f); for (q in listOf(-1f, 1f)) { val h = if (q < 0) 6.4f else 4.2f; m.block(q * 3.4f, 25f, 2f, 2f, 0f, 0.6f, pale(SAND, 0.16f), Mat.STONE); m.block(q * 3.4f, 25f, 1.5f, 1.5f, 0.6f, h, worn, Mat.STONE); if (q < 0) m.block(q * 3.4f, 25f, 1.9f, 1.9f, h, h + 0.5f, pale(SAND, 0.2f), Mat.STONE) }
        m.block(-1.9f, 25f, 1.7f, 1.3f, 5.7f, 6.4f, worn, Mat.STONE); put(2.4f, 21.4f, 0.7f) { m.box(-1.6f, -0.1f, -0.6f, 1.6f, 0.75f, 0.6f, worn, Mat.STONE) }
        for ((k, x) in listOf(-15f, -10.4f, 10.4f, 15.4f).withIndex()) { val h = listOf(2.2f, 4.6f, 3.4f, 1.6f)[k]; val z = 27f + k % 2 * 1.4f; m.block(x, z, 1.5f, 1.5f, 0f, 0.35f, pale(SAND, 0.15f), Mat.STONE); m.round(x, z, 0.35f, 0.56f, h, 0.46f, 14, worn, Mat.STONE) }
        for (k in 0..15) { val a = -1.5f + k * 0.2f + Mesh.hash(k * 1.9f) * 0.12f; if (abs(a) < 0.18f) continue; val r = 30f + Mesh.hash(k * 2.7f + seed) * 26f; val s = 2f + Mesh.hash(k * 4.1f) * 3.4f; for (n in 0..1) m.lump(sin(a) * r + n * s * 0.7f, s * (0.25f + n * 0.12f), cos(a) * r, s * (1f - n * 0.3f), if (k % 2 == 0) Color(0xFFC79A66) else Color(0xFFB98655), Mat.ROCK, k + n * 20, 0.8f, 0.2f) }
        tent(-8.6f, 9.4f, 2.3f, 1); tent(8.8f, 10.6f, -2.4f, 2); barrels(5.4f, 11.6f)
        cart(-3.6f, 5.6f, 0.9f); fire(1.4f, -1.2f, 0.7f); log(-0.6f, -2.4f, 0.8f); spots(3f to -0.4f, 0.2f to 0.8f, 2.6f to -3f, -2.6f to -2.8f, -3.4f to 1.6f, 4.4f to 2.6f, -1.4f to -8.6f, 6.2f to -1.4f, towards = Offset(1.4f, -1.2f), warmth = Offset(1.4f, -1.2f))
    }
    /** A platform between two tracks: a train on the left with its doors open, nothing yet on the right. */
    private fun platform() {
        val e = 4.4f; val stone = Color(0xFFB9B3A8); m.box(-e, -1f, -70f, e, 0.05f, 24f, stone, Mat.COBBLE, floor = true); for (q in listOf(-1f, 1f)) { m.box(q * (e - 0.55f) - 0.12f, 0.05f, -70f, q * (e - 0.55f) + 0.12f, 0.056f, 24f, Color(0xFFF2EFE6), floor = true); m.box(q * e - 0.14f, -1f, -70f, q * e + 0.14f, 0.07f, 24f, pale(stone), Mat.STONE, floor = true); wall(q * (e + 5.1f), 0f, 5.2f, 30f, if (q < 0) 3.4f else 0f)
            for (s in listOf(-0.72f, 0.72f)) m.block(q * 6.4f + s, -26f, 0.09f, 100f, -0.85f, -0.7f, Color(0xFF8E9296), floor = true); for (k in 0..90) m.block(q * 6.4f, 22f - k * 0.8f, 2.5f, 0.26f, -0.98f, -0.84f, OAK, Mat.PLANKS, floor = true) }
        // The train.
        val body = listOf(Color(0xFF8E3B46), Color(0xFF35607A), Color(0xFF4F7A58))[seed % 3]; for (c in 0..3) { val mid = 6f - c * 15.4f; put(-6.4f, mid, 1.5708f) { m.block(0f, 0f, 14.8f, 2.9f, -0.25f, 0.75f, body); m.block(0f, 0f, 14.8f, 2.9f, 0.75f, 0.85f, Color(0xFFE8D9B0)); m.block(0f, 0f, 14.8f, 2.9f, 1.85f, 2.6f, Color(0xFFEDE3CC)); m.block(0f, 0f, 14.7f, 2.7f, 0.85f, 1.85f, Color(0xFF2B3440)); m.block(0f, 0f, 14.9f, 3f, 2.6f, 2.72f, dark(body, 0.3f)); m.block(0f, 0f, 14.6f, 2.2f, 2.72f, 2.95f, Color(0xFF6A6F74))
                for (k in 0..8) { val u = -5.6f + k * 1.4f; val door = k == 1 || k == 7; for (s in listOf(-1f, 1f)) { if (door) { m.block(u, s * 1.46f, 1.05f, 0.06f, 0.02f, 2.3f, if (c == 0) Color(0xFFFFDDA0) else dark(body, 0.15f), if (c == 0) Mat.LIT else Mat.PLAIN); m.block(u - 0.6f, s * 1.48f, 0.1f, 0.06f, 0f, 2.35f, Color(0xFFE8D9B0)); m.block(u + 0.6f, s * 1.48f, 0.1f, 0.06f, 0f, 2.35f, Color(0xFFE8D9B0)) } else { m.block(u, s * 1.41f, 1.08f, 0.06f, 0.95f, 1.78f, land.glow[0], Mat.LIT) }; m.block(u + 0.7f, s * 1.42f, 0.2f, 0.08f, 0.85f, 1.85f, body) } }
                for (u in listOf(-5f, -3.8f, 3.8f, 5f)) for (s in listOf(-0.72f, 0.72f)) m.at(u, s, 0f, -0.42f) { for (n in 0 until 12) { val a = Mesh.TAU * n / 12; val q = Mesh.TAU * (n + 1) / 12; for (o in listOf(0.06f, -0.06f)) { tri(p3(0f, 0f, o), p3(cos(a) * 0.42f, sin(a) * 0.42f, o), p3(cos(q) * 0.42f, sin(q) * 0.42f, o), Color(0xFF3A3F44)); tri(p3(0f, 0f, o), p3(cos(q) * 0.42f, sin(q) * 0.42f, o), p3(cos(a) * 0.42f, sin(a) * 0.42f, o), Color(0xFF3A3F44)) } } } }; if (c < 2) for (k in listOf(-4.2f, 4.2f)) shine(-4.6f, 1.6f, mid + k, 6f) }
        // A roof on iron posts, lamps, a clock, the name board and benches back to back.
        for (z in listOf(9.6f, 4.2f, -1.2f, -6.6f, -12f, -17.4f)) { m.round(0f, z, 0f, 0.2f, 0.4f, 0.13f, 10, Color(0xFF3E5A50)); m.round(0f, z, 0.4f, 0.1f, 4f, 0.09f, 10, Color(0xFF3E5A50), cap = false); for (q in listOf(-1f, 1f)) for (k in 0..5) { val a = k * 0.26f; val f = a + 0.26f; val g = { t: Float, r: Float -> p3(q * (1.5f - cos(t) * r), 2.7f + sin(t) * r, z) }; m.quad(g(a, 1.4f), g(f, 1.4f), g(f, 1.52f), g(a, 1.52f), Color(0xFF3E5A50)); m.quad(g(f, 1.4f), g(a, 1.4f), g(a, 1.52f), g(f, 1.52f), Color(0xFF3E5A50)) }; m.block(0f, z, 6.6f, 0.14f, 4f, 4.2f, Color(0xFF3E5A50)); solid(0f, z, 0.24f, 0.24f, 2.4f, round = true) }
        for (q in listOf(-1f, 1f)) { m.quad(p3(0f, 4.2f, 12.4f), p3(q * 3.7f, 4.75f, 12.4f), p3(q * 3.7f, 4.75f, -20f), p3(0f, 4.2f, -20f), Color(0xFFB8C6C0), Mat.PLANKS); m.quad(p3(q * 3.7f, 4.75f, 12.4f), p3(0f, 4.2f, 12.4f), p3(0f, 4.2f, -20f), p3(q * 3.7f, 4.75f, -20f), Color(0xFFB8C6C0), Mat.PLANKS); for (k in 0..80) m.block(q * 3.72f, 12.2f - k * 0.4f, 0.04f, 0.3f, 4.5f - k % 2 * 0.1f, 4.8f, Color(0xFFF2EFE6)) }
        for (z in listOf(6.9f, 1.5f, -3.9f, -9.3f)) { m.block(0f, z, 0.5f, 1.4f, 3.7f, 3.78f, Color(0xFFFFE9BC), Mat.GLOW, floor = true); m.block(0f, z, 0.6f, 1.5f, 3.78f, 3.86f, IRON); shine(0f, 3.4f, z, 9f, warm) }
        for (z in listOf(4.2f, -6.6f)) { bench(0.62f, z - 1.6f, 1.5708f); bench(-0.62f, z - 1.6f, -1.5708f) }; m.at(0f, 1.6f, 0f, 3f) { block(0f, 0f, 0.05f, 0.05f, 0.4f, 1.1f, IRON); for (s in listOf(1f, -1f)) for (k in 0 until 24) { val a = Mesh.TAU * k / 24; val f = Mesh.TAU * (k + 1) / 24; for ((r, o, c) in listOf(Triple(0.44f, 0.08f, IRON), Triple(0.38f, 0.1f, Color(0xFFFFF6DE)))) { val p = p3(s * sin(a) * r, cos(a) * r, s * o); val q = p3(s * sin(f) * r, cos(f) * r, s * o); tri(p3(0f, 0f, s * o), q, p, c, if (r < 0.4f) Mat.GLOW else 0f) } }; for (s in listOf(1f, -1f)) { block(0f, s * 0.11f, 0.03f, 0.01f, 0f, 0.3f, IRON); block(s * 0.1f, s * 0.11f, 0.2f, 0.01f, -0.015f, 0.015f, IRON) } }
        for (z in listOf(-2.6f, 9f)) { for (q in listOf(-1.1f, 1.1f)) m.block(q + 2.1f, z, 0.08f, 0.08f, 0f, 2.3f, IRON); m.block(2.1f, z, 2.6f, 0.08f, 1.6f, 2.25f, Color(0xFF2F4E7C)); for (o in listOf(0.045f, -0.045f)) { m.block(2.1f, z + o, 1.9f, 0.01f, 1.88f, 1.98f, Color.White); m.block(2.1f, z + o, 1.2f, 0.01f, 1.74f, 1.79f, Color(0xFFC9D6EA)) }; solid(2.1f, z, 1.3f, 0.12f, 2.3f) }
        for ((k, p) in listOf(-1.4f to 6.8f, 1.6f to -4.6f, 1.2f to 0.9f).withIndex()) put(p.first, p.second, k * 0.8f) { val c = listOf(Color(0xFFA0653C), Color(0xFF4F6E8C), Color(0xFF6B7A4A))[k]; m.block(0f, 0f, 0.75f, 0.26f, 0.05f, 0.6f, c, Mat.CLOTH); m.block(0f, 0f, 0.24f, 0.05f, 0.6f, 0.68f, OAK); for (q in listOf(-0.22f, 0.22f)) m.block(q, 0f, 0.05f, 0.28f, 0.05f, 0.61f, GILT) }.also { solid(p.first, p.second, 0.36f, 0.18f, 0.6f, k * 0.8f) }
        for (k in 0..7) house(21f + k % 2 * 3f, 16f - k * 11f, listOf(Look.STONE, Look.COTTAGE, Look.INN)[k % 3], k); for (k in 0..18) { val x = 14f + k % 3 * 2f; val z = 20f - k * 4.4f; b.tree(x, z, 1f + k % 4 * 0.15f, k, false, null, height(x, z) - 0.1f, fine = false); b.tree(-14f - k % 3 * 2.4f, z, 1.1f + k % 3 * 0.2f, k + 20, false, null, height(-x, z) - 0.1f, fine = false) }
        spots(-2.6f to 3.4f, 2.7f to 2.2f, -2.7f to -1.6f, 2.8f to -7f, -2.4f to -5.6f, 2.4f to 5.8f, -2.8f to 7.6f, 1.6f to -11f)
    }

    /** The signpost at the path back. */
    private fun wayOut(name: String) {
        if (paved || room == Room.LOOKOUT) path(1.7f, 0f to R + (if (paved) 26f else 3f), 0f to R - 2f)
        if (room != Room.SHIP && room != Room.PLATFORM && room != Room.ALLEY) put(2.5f, R - 1.6f, -0.35f) { m.block(0f, 0f, 0.14f, 0.14f, 0f, 2.2f, OAK); m.box(-0.75f, 1.65f, -0.06f, 0.75f, 2.05f, 0.06f, BOARD, Mat.PLANKS); m.tri(p3(-0.75f, 1.65f, 0.06f), p3(-0.75f, 2.05f, 0.06f), p3(-1.02f, 1.85f, 0f), BOARD) }; solid(2.5f, R - 1.6f, 0.15f, 0.15f, 2f, round = true)
        stands += Stand(Site(RoomTown.EXIT, 0f, 0f, Look.LOT, name, 0), 0f, R, PI.toFloat(), Offset(0f, R - 1.2f), 2.6f, false)
    }
    /** Trees and bushes just past where you can walk, so that the edge looks like one; grass and flowers everywhere else. */
    private fun green() {
        if (room == Room.SHIP || room == Room.DESERT || room == Room.PLATFORM || room == Room.HARBOUR || room == Room.PASS) return
        fun open(x: Float, z: Float, r: Float) = !(room == Room.BRIDGE && abs(z - RIVER) < 9.6f + r) && !(room == Room.ALLEY && hypot(x, z) < 26f) && bare.none { hypot(it.first - x, it.second - z) < it.third + r } && !(room == Room.WATERSIDE && shore(x, z) < 1.12f)
        if (room != Room.LOOKOUT) for (i in 0 until 90) { val a = i * 2.4f; val r = 40f + i * 0.9f; val x = sin(a) * r; val z = cos(a) * r; if (open(x, z, 2f) && (abs(x) > 5f || room != Room.GATEWAY)) b.tree(x, z, 1.2f + i % 5 * 0.16f, i, land.pines && i % 2 == 0, land.blossom?.takeIf { i % 9 == 0 }, height(x, z) - 0.1f, fine = false) }
        if (!paved && room !in setOf(Room.GARDEN, Room.LOOKOUT, Room.WOODS)) for (side in 1..3) for (i in -8..8) { val u = i * 2f + Mesh.hash(i * 3f + side) * 0.8f; val o = R + 0.9f; val x = if (side == 1) -o else if (side == 2) o else u; val z = if (side == 3) o else u; if (abs(x) > 3f && open(x, z, 0.4f)) b.bush(x, z, 0.75f + i.mod(3) * 0.14f, i + side * 31) }
        val blades = if (dust) 260 else if (paved) 500 else 1500
        for (k in 0 until blades) { val a = Mesh.hash(k * 1.37f) * Mesh.TAU; val r = 2f + Mesh.hash(k * 2.11f) * 27f; val x = sin(a) * r; val z = cos(a) * r; if (!open(x, z, 0.05f) || room == Room.LOOKOUT && r > R) continue
            val h = 0.2f + Mesh.hash(k * 3.7f) * 0.26f; val g = if (k % 2 == 0) land.tuft else land.leafLight; m.at(x, z, k * 1.1f) { for (q in 0..2) { val p = p3(q * 0.09f - 0.15f, 0f, q % 2 * 0.06f); val s = p3(q * 0.09f - 0.07f, 0f, q % 2 * 0.06f); val t = p3(q * 0.13f - 0.17f, h * (1f - q * 0.14f), q % 2 * 0.08f); tri(p, s, t, g, Mat.LEAF); tri(s, p, t, g, Mat.LEAF) }
                if (land.flowers && k % 6 == 0) { round(0.1f, 0f, 0f, 0.012f, h, 0.01f, 3, g); ball(0.1f, h + 0.04f, 0f, 0.07f, 0.055f, 0.07f, if (k % 4 == 0) Color(0xFFF7F0DA) else DYE[k / 6 % 4], n = 6) } } }
    }

    companion object { const val R = 14.5f; const val RIVER = -4f; private val SAND = Color(0xFFE2C08A) }
}

/** Little coloured flags on a line that hangs through, or lanterns when [lit]. */
internal fun garland(m: Mesh, light: Mesh, land: app.velthar.ui.Land, x0: Float, z0: Float, x1: Float, z1: Float, h: Float, lit: Boolean, seed: Int, city: Boolean, cloth: List<Color> = DYE) {
    val l = hypot(x1 - x0, z1 - z0); val n = (l / if (lit) 1.3f else 0.62f).toInt(); val ux = (x1 - x0) / l; val uz = (z1 - z0) / l
    fun at(t: Float) = p3(x0 + (x1 - x0) * t, h - 4f * t * (1f - t) * l * 0.055f, z0 + (z1 - z0) * t)
    for (i in 0 until n) { val a = at(i / n.toFloat()); val e = at((i + 1f) / n); val w = 0.02f; for (s in listOf(1f, -1f)) { val p = p3(a[0], a[1] - w, a[2]); val q = p3(e[0], e[1] - w, e[2]); if (s > 0) m.quad(p, q, e, a, IRON) else m.quad(q, p, a, e, IRON) }
        val c = at((i + 0.5f) / n)
        if (lit) { val g = land.glow[i % land.glow.size]; m.ball(c[0], c[1] - 0.16f, c[2], 0.12f, 0.15f, 0.12f, if (city) g else Color(0xFFFFCF86), Mat.GLOW, 7); light.halo(0f, c[0], c[1] - 0.16f, c[2], 0.8f, g, Mesh.hash(i * 1.7f + x0)) }
        else { val k = cloth[Math.floorMod(i + seed, 4)]; val p = p3(c[0] - ux * 0.2f, c[1], c[2] - uz * 0.2f); val q = p3(c[0] + ux * 0.2f, c[1], c[2] + uz * 0.2f); val d = p3(c[0], c[1] - 0.44f, c[2]); m.tri(p, d, q, k); m.tri(q, d, p, dark(k, 0.1f)) } }
}

/** Rockets over ([x], [z]) that go up one after the other once it is dark (kind 2.8 in the shader). */
internal fun Mesh.fireworks(x: Float, z: Float, seed: Int) { val dyes = listOf(Color(0xFFFFC45E), Color(0xFFFF6B7D), Color(0xFF7FD6FF), Color(0xFFB79BFF), Color(0xFF8DF0A8))
    for (k in 0..4) { val h = Mesh.hash(seed * 0.13f + k * 5.1f); val cx = x + (k - 2) * 14f + h * 6f; val cz = z - k % 2 * 14f; val top = 21f + (k * 7 % 5) * 3f
        for (i in 0 until 130) { val s = Mesh.hash(i * 1.31f + k * 17f); for ((u, v) in listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to -1f, 1f to 1f, -1f to 1f)) raw(cx, top, cz, s, 0.55f, k * 0.2f + 0.03f, if (i % 5 == 0) Color(0xFFFFF3D0) else dyes[(k + seed and 0xff) % 5], u, v, 2.8f) } } }
