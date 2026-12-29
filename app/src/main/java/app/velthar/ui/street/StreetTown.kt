package app.velthar.ui.street

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.velthar.game.Build
import app.velthar.ui.Look
import app.velthar.ui.Site
import app.velthar.ui.landOf
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** Something you cannot walk through: a box turned by [yaw], or a round thing when [round]. */
class Solid(val x: Float, val z: Float, val hw: Float, val hd: Float, val yaw: Float, val h: Float, val round: Boolean = false) {
    private val c = cos(yaw); private val s = sin(yaw)
    fun localX(px: Float, pz: Float) = c * (px - x) - s * (pz - z)
    fun localZ(px: Float, pz: Float) = s * (px - x) + c * (pz - z)
    fun holds(px: Float, pz: Float, r: Float) = if (round) hypot(px - x, pz - z) < hw + r else abs(localX(px, pz)) < hw + r && abs(localZ(px, pz)) < hd + r
    /** The nearest way out for someone [r] wide, or null when they do not touch. */
    fun out(px: Float, pz: Float, r: Float): Offset? {
        if (!holds(px, pz, r)) return null
        if (round) { val d = hypot(px - x, pz - z); return if (d < 1e-3f) Offset(x, z + hw + r) else Offset(x + (px - x) / d * (hw + r), z + (pz - z) / d * (hw + r)) }
        var lx = localX(px, pz); var lz = localZ(px, pz)
        if (hw + r - abs(lx) < hd + r - abs(lz)) lx = (hw + r) * (if (lx < 0) -1 else 1) else lz = (hd + r) * (if (lz < 0) -1 else 1)
        return Offset(x + c * lx + s * lz, z - s * lx + c * lz)
    }
}
class Lamp(val x: Float, val y: Float, val z: Float, val color: Color, val reach: Float = 13f)
/** Where a site stands: its middle, which way it faces, the spot in front of its door, how tall it is. */
class Stand(val site: Site, val x: Float, val z: Float, val yaw: Float, val front: Offset, val h: Float, val open: Boolean)

/** Somewhere to walk about in: a town, or the inside of a house ([RoomTown]). */
internal interface Ground {
    val world: String
    val stands: List<Stand>
    val solids: List<Solid>
    val lamps: List<Lamp>
    val mills: List<FloatArray>          // x, y, z, yaw of the sails
    val ways: List<Pair<Offset, Offset>>
    val bounds: Rect
    val mesh: FloatArray
    val sprites: FloatArray
    /** [mesh] is sorted by place; empty: always draw all of it. */
    val tiles: List<Tile> get() = emptyList()
    /** The height of the ceiling; 0 under the open sky. */
    val ceiling: Float get() = 0f
    /** Crowns a camera could end up in: x, z, size. */
    val crowns: List<FloatArray> get() = emptyList()
    val indoors get() = ceiling > 0f
    /** Where people stand in a room, and which way they look. */
    val spots: List<Spot> get() = emptyList()
    /** Where the passers-by sit who have nothing else to do. */
    val seats: List<Spot> get() = emptyList()
    /** Still water: x, z, how high it stands, how far it reaches. The nearest one is a mirror. */
    val waters: List<FloatArray> get() = emptyList()
    /** Some places have a weather of their own: how much thicker the air is there, and how much less the sun gets through (0..1). */
    val haze: Float get() = 1f
    val gloom: Float get() = 0f
    /** Large as the open air, yet under a roof: no rain, no season. */
    val sheltered: Boolean get() = false
    /** How wet the stones are, 0..1. */
    val wet: Float get() = when (world) { "neonia" -> 0.95f; "aschezeit" -> 0f; else -> 0.5f }
    /** Where the house cat sits and which way it looks, if there is one. */
    val cat: Pair<Offset, Float>? get() = null

    fun stand(id: String) = stands.firstOrNull { it.site.id == id }
    fun free(o: Offset, r: Float) = solids.none { it.holds(o.x, o.y, r) }
    /** Pushes someone out of everything they stand in, and keeps them inside. */
    fun push(o: Offset, r: Float = 0.38f): Offset {
        var p = o
        repeat(3) { for (s in solids) s.out(p.x, p.y, r)?.let { p = it } }
        return Offset(p.x.coerceIn(bounds.left, bounds.right), p.y.coerceIn(bounds.top, bounds.bottom))
    }
}

/** Two ranges of mountains round the edge of the world. */
internal fun mountains(m: Mesh, far: Color) {
    val stone = lerp(Color(0xFF6E7C8A), far, 0.2f)
    for (range in 0..1) { val base = 330f + range * 90f; val hs = FloatArray(61) { i -> (if (range == 0) 34f else 70f) * (0.6f + Mesh.hash((i % 60) * 1.37f + range * 5f) * 0.6f) }
        for (i in 0 until 60) { val a = Mesh.TAU * i / 60; val b = Mesh.TAU * (i + 1) / 60; val mid = (a + b) / 2; fun q(t: Float, r: Float, y: Float) = Mesh.p3(sin(t) * r, y, cos(t) * r)
            val peak = q(mid, base + 16f, hs[i]); val l = q(a, base, 8f); val r = q(b, base, 8f); val s0 = q(a, base + 26f, (hs[i] + hs[(i + 59) % 60]) * 0.33f); val s1 = q(b, base + 26f, (hs[i] + hs[(i + 1) % 60]) * 0.33f)
            m.tri(r, l, peak, stone, Mat.ROCK); m.tri(l, s0, peak, dark(stone, 0.12f), Mat.ROCK); m.tri(s1, r, peak, pale(stone, 0.05f), Mat.ROCK); m.tri(q(b, base - 20f, -2f), q(a, base - 20f, -2f), l, stone, Mat.ROCK); m.tri(q(b, base - 20f, -2f), l, r, stone, Mat.ROCK) } }
}

/** The rest of a city that never sleeps: towers all round, far enough away to be only outline and lights. */
internal fun skyline(m: Mesh, glow: List<Color>, near: Float, seed: Int) {
    for (row in 0..2) { val n = 26 + row * 6; for (i in 0 until n) { val k = seed + row * 100 + i; val h = Mesh.hash(k * 1.31f); if (row == 0 && h < 0.25f) continue
        val a = Mesh.TAU * (i + Mesh.hash(k * 0.77f) * 0.6f) / n; val r = near * (1f + row * 0.38f + Mesh.hash(k * 2.1f) * 0.16f); val u = near / 60f
        val w = (7f + h * 6f) * u; val tall = (15f + row * 9f + Mesh.hash(k * 3.7f) * (16f + row * 12f)) * u; val c = listOf(Color(0xFF4B5268), Color(0xFF565068), Color(0xFF414E60))[k % 3]
        m.at(sin(a) * r, cos(a) * r, a + 3.1416f, -4f) {
            block(0f, 0f, w, w, 0f, tall, c, Mat.PLASTER); if (k % 3 == 0) block(0f, 0f, w * 0.62f, w * 0.62f, tall, tall * 1.22f, dark(c, 0.1f), Mat.PLASTER); if (k % 4 == 0) block(0f, 0f, 0.25f * u, 0.25f * u, tall, tall * 1.5f, dark(c, 0.4f))
            val floors = (tall / (3.4f * u)).toInt(); for (f in 1 until floors) { val g = glow[(k + f * 3) % glow.size]; for (x in 0..3) if (Mesh.hash(k * 0.9f + f * 7.3f + x * 3.1f) > 0.52f) block((x - 1.5f) * w * 0.22f, w / 2 + 0.03f, w * 0.14f, 0.05f, f * 3.4f * u, (f * 3.4f + 1.3f) * u, g, Mat.LIT) }
            if (k % 5 == 1) block(w * 0.42f, w / 2 + 0.12f * u, w * 0.07f, 0.2f * u, tall * 0.35f, tall * 0.92f, glow[k % glow.size], Mat.GLOW)
        } } }
}

/** A square made of one point six times; the shader pulls it apart towards the camera. The normal carries seed and size. */
internal fun Mesh.halo(kind: Float, x: Float, y: Float, z: Float, size: Float, c: Color, seed: Float) { for ((u, v) in listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to -1f, 1f to 1f, -1f to 1f)) raw(x, y, z, seed, size, 0f, c, u, v, kind) }

/**
 * A whole town in three dimensions, made from the same plan the map is painted from. A place on the map in dp is [M] times
 * as large as here in metres; the middle of the map is the origin.
 */
internal class StreetTown(sites: List<Site>, roads: List<Pair<Offset, Offset>>, override val world: String, walls: Rect?) : Ground {
    val land = landOf(world)
    override val stands = mutableListOf<Stand>()
    override val solids = mutableListOf<Solid>()
    override val lamps = mutableListOf<Lamp>()
    override val mills = mutableListOf<FloatArray>()      // x, y, z, yaw of the sails
    override val ways = roads.map { (a, b) -> metres(a) to metres(b) }
    override val bounds = if (walls == null) Rect(-HX - 10f, -HZ - 10f, HX + 10f, HZ + 10f) else Rect(-HX - 14f, -HZ - 8f, HX + 14f, HZ + 22f)
    override val seats = mutableListOf<Spot>()
    override val tiles: List<Tile>
    override val waters = mutableListOf<FloatArray>()
    override val mesh: FloatArray
    override val sprites: FloatArray
    private val spriteMesh = Mesh()
    private val sitesOpen = walls == null
    /** Paved from wall to wall, or dust: hardly anything grows. Everywhere else there are lawns and gardens between the streets. */
    private val stony = world == "neonia" || world == "aschezeit"
    private val street = dark(land.path, 0.16f)

    init {
        val m = Mesh(); val rnd = Random(world.hashCode())
        var ox = 0f; var oz = 0f; var oy = 0f; var oyaw = 0f; val tone = Tone.of(world)
        val b = Builder(m, { kind, x, y, z, size, color ->
            val c = cos(oyaw); val s = sin(oyaw); spriteMesh.halo(kind, ox + c * x + s * z, oy + y, oz - s * x + c * z, size, color, rnd.nextFloat())
        }, { land.glow[Math.floorMod(it, land.glow.size)] }, land.leaf, land.leafLight, tone)
        fun put(x: Float, z: Float, yaw: Float, y: Float = 0f, block: Builder.() -> Unit) { ox = x; oz = z; oy = y; oyaw = yaw; m.at(x, z, yaw, y) { b.block() }; oy = 0f }
        val rect = walls?.let { Rect(metres(Offset(it.left, it.top)), metres(Offset(it.right, it.bottom))) }

        layout(sites)
        terrain(m, rect)
        // ---- streets
        if (rect != null && stony) m.quad(Mesh.p3(rect.left, 0.012f, rect.bottom), Mesh.p3(rect.right, 0.012f, rect.bottom), Mesh.p3(rect.right, 0.012f, rect.top), Mesh.p3(rect.left, 0.012f, rect.top), dark(land.pave, 0.08f), Mat.COBBLE)
        val all = if (rect == null) ways else ways + sites.filter { it.look == Look.GATE }.map { metres(Offset(it.x, it.y)).let { g -> g to g + Offset(0f, 70f) } }
        all.forEachIndexed { i, (p, q) -> strip(m, p, q, 2.7f, 0.02f + i * 0.0006f, dark(land.edge, 0.06f)) }
        all.forEachIndexed { i, (p, q) -> strip(m, p, q, 2.15f, 0.05f + i * 0.0006f, street); for (e in listOf(p, q)) m.disc(e.x, e.y, 0.05f + i * 0.0006f + 0.0003f, 2.5f, 2.5f, street, Mat.COBBLE, 18) }
        stands.filter { it.site.name.isNotBlank() && it.site.look !in setOf(Look.GATE, Look.GROVE, Look.WATERSIDE, Look.FIELD) }.forEachIndexed { i, s -> val r = if (s.open) 8.4f else if (s.site.look.wide) 6f else 3f
            if (s.site.look.wide || s.open) { val o = if (s.open) Offset(s.x, s.z) else s.front; m.disc(o.x, o.y, 0.016f + i * 0.0002f, r + 0.45f, r + 0.45f, dark(land.edge, 0.06f), Mat.COBBLE, 48); m.disc(o.x, o.y, 0.09f + i * 0.0006f, r, r, dark(land.path, 0.1f), Mat.COBBLE, 48) } }
        // ---- buildings
        stands.forEach { s ->
            if (s.site.look == Look.GATE) put(s.x, s.z, s.yaw) { gate(rect == null) } else put(s.x, s.z, s.yaw) { build(s.site.look, Math.floorMod(s.site.seed, 9973), s.site.lit) }
            when (s.site.look) { Look.FOUNTAIN -> waters += floatArrayOf(s.x, s.z, 0.56f, 2.6f); Look.WATERSIDE -> waters += floatArrayOf(s.x, s.z, 0.06f, 6.9f); Look.BATH -> waters += floatArrayOf(s.x + cos(s.yaw) * 5.6f, s.z - sin(s.yaw) * 5.6f, 0.43f, 2.5f); else -> Unit }
            if (s.site.look == Look.WINDMILL) mills += floatArrayOf(s.x + sin(s.yaw) * 2.6f, 7.6f, s.z + cos(s.yaw) * 2.6f, s.yaw)
            block(s)
            if (!s.open && s.site.look !in setOf(Look.RUINS, Look.FIELD)) { val d = sizeOf(s.site.look); lamps += Lamp(s.x + sin(s.yaw) * (d[1] / 2 + 1.1f), 2.3f, s.z + cos(s.yaw) * (d[1] / 2 + 1.1f), land.glow[Math.floorMod(s.site.seed, land.glow.size)], if (s.site.look.wide) 11f else 8f) }
        }
        rect?.let { r -> val gate = stands.firstOrNull { it.site.look == Look.GATE }
            fun run(x0: Float, z0: Float, x1: Float, z1: Float) { val l = hypot(x1 - x0, z1 - z0); if (l < 1f) return; val yaw = atan2(-(z1 - z0), x1 - x0); put((x0 + x1) / 2, (z0 + z1) / 2, yaw) { rampart(l, 5f) }; solids += Solid((x0 + x1) / 2, (z0 + z1) / 2, l / 2, 0.9f, yaw, 6f) }
            fun tower(x: Float, z: Float, i: Int) { put(x, z, 0f) { turret(0f, 0f, 2.5f, 8.5f, tone.tiles[1], true, i, flag = i % 2 == 0) }; solids += Solid(x, z, 2.7f, 2.7f, 0f, 12f, true) }
            run(r.left, r.top, r.right, r.top); run(r.left, r.top, r.left, r.bottom); run(r.right, r.top, r.right, r.bottom); val gx = gate?.x ?: 0f; run(r.left, r.bottom, gx - 5.4f, r.bottom); run(gx + 5.4f, r.bottom, r.right, r.bottom)
            var i = 0; for (x in listOf(r.left, r.left / 2, 0f, r.right / 2, r.right)) for (z in listOf(r.top, r.bottom)) if (z == r.top || abs(x - gx) > 12f) tower(x, z, i++); for (z in listOf(r.top / 2, r.bottom / 3)) for (x in listOf(r.left, r.right)) tower(x, z, i++) }
        // ---- lanterns along the streets, first on one side, then on the other
        var n = 0; val posts = mutableListOf<Offset>()
        ways.forEach { (p, q) -> val l = dist(p, q); val k = (l / 15f).toInt(); val u = (q - p) / l.coerceAtLeast(0.1f)
            for (i in 0 until k) { val side = if (n % 2 == 0) 1f else -1f; val o = p + u * (l * (i + 0.5f) / k) + Offset(-u.y, u.x) * (3.0f * side)
                if (free(o, 0.6f) && ways.all { toWay(o, it) > 2.6f } && posts.none { dist(it, o) < 9f }) { val yaw = atan2(-u.x * side, u.y * side); posts += o; put(o.x, o.y, yaw) { lamppost(0f, 0f, n, 0f) }; lamps += Lamp(o.x, 2.95f, o.y, land.glow[n % land.glow.size]); solids += Solid(o.x, o.y, 0.16f, 0.16f, 0f, 3f, true) }; n++ } }
        // ---- what only this world has: its landmark by the first house if there is no square, mirrors, balloons, songs in the air
        stands.firstOrNull { it.site.name.isNotBlank() && it.site.look != Look.GATE }?.let { s -> val at = if (s.open) Offset(s.x, s.z) else s.front
            fun near(from: Float, to: Float, r: Float, turn: Float = 0f): Offset? { var d = from; while (d <= to) { for (k in 0..15) { val a = turn + (if (k % 2 == 0) 1 else -1) * (k + 1) / 2 * 0.39f; val o = at + Offset(sin(a), cos(a)) * d; if (free(o, r) && ways.all { toWay(o, it) > r + 2.3f }) return o }; d += 1.2f }; return null }
            if (!s.open && tone.mark != null) near(5f, 16f, 1.5f)?.let { o -> put(o.x, o.y, atan2(at.x - o.x, at.y - o.y)) { plinth() }; solids += Solid(o.x, o.y, 1.35f, 1.35f, 0f, 3f, true) }
            when (world) {
                "wahrstadt" -> for (k in 0..3) near(7f, 20f, 0.9f, k * 1.57f + 0.4f)?.let { o -> val yaw = atan2(at.x - o.x, at.y - o.y); put(o.x, o.y, yaw) { mirror() }; solids += Solid(o.x, o.y, 0.75f, 0.35f, yaw, 2.9f) }
                "schleife" -> for ((k, p) in listOf(Triple(-13f, -14f, 15f), Triple(24f, -30f, 24f), Triple(-40f, 6f, 29f), Triple(30f, 24f, 20f)).withIndex()) put(at.x + p.first, at.y + p.second, k * 1.3f, p.third) { balloon(k) }
                "liedmark" -> stands.filter { it.site.name.isNotBlank() && it.site.look != Look.GATE }.forEachIndexed { j, t -> val c = if (t.open) Offset(t.x, t.z) else t.front; for (k in 0..5) { val a = k * 2.4f + j; put(c.x + sin(a) * (1.5f + k * 0.8f), c.y + cos(a) * (1.5f + k * 0.8f), sin(k * 1.9f) * 0.6f, 3.4f + (k + j) % 5 * 0.7f) { note(k + j) } } }
            } }
        stands.filter { it.site.feast }.forEach { s -> feast(m, s) }
        green(m, b, rnd, rect)
        m.tiled().let { mesh = it.first; tiles = it.second }; sprites = spriteMesh.trimmed()
    }

    /** Masts round the square, garlands from one to the next and across, more over the streets that lead there, fireworks behind. */
    private fun feast(m: Mesh, s: Stand) {
        fun ok(o: Offset) = free(o, 0.4f) && ways.all { toWay(o, it) > 2.5f } && stands.all { it === s || dist(it.front, o) > 1.6f }
        fun mast(o: Offset) { m.round(o.x, o.y, 0f, 0.09f, 5.8f, 0.05f, 7, OAK, Mat.PLANKS); m.ball(o.x, 5.88f, o.y, 0.1f, 0.1f, 0.1f, GILT, n = 7); solids += Solid(o.x, o.y, 0.14f, 0.14f, 0f, 1.2f, true) }
        val masts = (0..7).mapNotNull { i -> (0..7).map { k -> i * 0.785f + 0.2f + (if (k % 2 == 0) 1 else -1) * (k + 1) / 2 * 0.1f }.map { a -> Offset(s.x + sin(a) * 8.6f, s.z + cos(a) * 8.6f) }.firstOrNull(::ok) }
        masts.forEach(::mast)
        masts.forEachIndexed { i, p -> val q = masts[(i + 1) % masts.size]; if (masts.size > 1) garland(m, spriteMesh, land, p.x, p.y, q.x, q.y, 5.6f, i % 2 == 0, i, stony, Tone.of(world).cloth); masts.getOrNull(i + masts.size / 2)?.let { o -> garland(m, spriteMesh, land, p.x, p.y, o.x, o.y, 5.7f, i % 2 == 1, i + 3, stony, Tone.of(world).cloth) }
            if (i % 2 == 0) lamps += Lamp(s.x + (p.x - s.x) * 0.7f, 4f, s.z + (p.y - s.z) * 0.7f, land.glow[i % land.glow.size], 10f) }
        ways.filter { (p, q) -> dist(p, Offset(s.x, s.z)) < 2f || dist(q, Offset(s.x, s.z)) < 2f }.forEachIndexed { i, (p, q) -> val near = if (dist(p, Offset(s.x, s.z)) < 2f) p else q; val far = if (near == p) q else p; val l = dist(p, q); val u = (far - near) / l.coerceAtLeast(0.1f); val n = Offset(-u.y, u.x)
            for (at in listOf(13f, 20f, 27f)) if (at < l - 6f) { val a = near + u * at + n * 3.1f; val b = near + u * at - n * 3.1f; if (ok(a) && ok(b)) { mast(a); mast(b); garland(m, spriteMesh, land, a.x, a.y, b.x, b.y, 5.6f, (i + at.toInt()) % 2 == 0, i, stony, Tone.of(world).cloth) } } }
        spriteMesh.fireworks(s.x, s.z - 46f, s.site.seed and 0xff)
    }

    /** Every building looks onto its street and stands beside it, never on it; of sixteen ways to stand, the best. */
    private fun layout(sites: List<Site>) {
        val at = sites.map { metres(Offset(it.x, it.y)) }
        // Squares and halls choose first, then the homes; houses nobody asks for take what is left.
        val placed = arrayOfNulls<Stand>(sites.size)
        for (i in sites.indices.sortedBy { n -> val s = sites[n]; when { sizeOf(s.look)[0] == 0f || s.look == Look.GATE -> 0; s.look.wide && s.name.isNotBlank() -> 1; s.name.isNotBlank() -> 2; else -> 3 } }) { val s = sites[i]
            val o = at[i]; val size = sizeOf(s.look); val open = size[0] == 0f
            if (s.look == Look.GATE) { placed[i] = Stand(s, o.x, o.y, 0f, o + Offset(0f, -4f), 9f, true); continue }
            if (open) { placed[i] = Stand(s, o.x, o.y, 0f, o + Offset(0f, 4.4f), 3.4f, true); continue }
            val hw = size[0] / 2; val hd = size[1] / 2; val r = hypot(hw, hd) * 0.86f
            val onStreet = ways.any { toWay(o, it) < hd + 1.5f }
            var best = Float.MAX_VALUE; var stand: Stand? = null
            for (k in 0 until 16) for (push in if (onStreet) listOf(hd + 2.9f, hd + 4.6f, hd + 7f, hd + 10f, hd + 13f) else listOf(0f, 2.5f, 5f, 8f)) {
                val yaw = k * Mesh.TAU / 16; val dir = Offset(sin(yaw), cos(yaw)); val c = o - dir * push
                var cost = (1f - dir.y) * 1.1f + push * 0.08f
                for (w in ways) { val gap = boxToWay(c, yaw, hw + 0.4f, hd + 0.4f, w); if (gap < 2.4f) cost += (2.4f - gap) * 9f }
                sites.forEachIndexed { j, t -> if (j != i) { val other = placed[j]; val p = other?.let { Offset(it.x, it.z) } ?: at[j]; val z = sizeOf(t.look); val q = if (z[0] == 0f) openRadius(t.look) else hypot(z[0], z[1]) / 2 * 0.86f; val gap = dist(c, p) - r - q; if (gap < 1f) cost += (1f - gap) * (if (other == null) 1.6f else if (gap < 0f) 9f else 4f) } }
                if (!onStreet) { val near = ways.minByOrNull { toWay(c, it) }; if (near != null) { val f = foot(c, near); val v = f - c; val l = v.getDistance(); if (l > 0.1f) cost += (1f - (v.x * dir.x + v.y * dir.y) / l) * 2.2f } }
                if (abs(c.x) > HX || abs(c.y) > HZ) cost += 12f
                // Nobody builds in front of a door, neither the neighbour's nor their own.
                val door = c + dir * (hd + 1.9f)
                for (t in placed) if (t != null && !t.open) { val z = sizeOf(t.site.look); if (inside(door, Offset(t.x, t.z), t.yaw, z[0] / 2 + 0.7f, z[1] / 2 + 0.7f) || inside(t.front, c, yaw, hw + 0.7f, hd + 0.7f)) cost += 9f
                    if (touch(c, yaw, hw, hd, Offset(t.x, t.z), t.yaw, z[0] / 2, z[1] / 2)) cost += 25f }
                if (cost < best) { best = cost; stand = Stand(s, c.x, c.y, yaw, c + dir * (hd + 1.9f), size[2], false) }
            }
            placed[i] = stand!!
        }
        placed.forEach { stands += it!! }
    }
    private fun inside(p: Offset, at: Offset, yaw: Float, hw: Float, hd: Float): Boolean { val v = p - at; return abs(v.x * cos(yaw) - v.y * sin(yaw)) < hw && abs(v.x * sin(yaw) + v.y * cos(yaw)) < hd }
    /** Do two boxes, each turned its own way, stand in each other? */
    private fun touch(a: Offset, ya: Float, wa: Float, da: Float, b: Offset, yb: Float, wb: Float, db: Float): Boolean { val v = b - a
        for (y in listOf(ya, ya + 1.5708f, yb, yb + 1.5708f)) { val ax = cos(y); val az = -sin(y); fun half(t: Float, w: Float, d: Float) = abs(cos(t) * ax - sin(t) * az) * w + abs(sin(t) * ax + cos(t) * az) * d
            if (abs(v.x * ax + v.y * az) > half(ya, wa, da) + half(yb, wb, db)) return false }
        return true }
    private fun openRadius(l: Look) = when (l) { Look.FOUNTAIN, Look.STALLS, Look.GROVE, Look.WATERSIDE -> 8f; Look.CRATER, Look.FIELD, Look.GARDEN, Look.TENTS -> 6.4f; else -> 4f }

    private fun block(s: Stand) {
        val d = sizeOf(s.site.look); val c = cos(s.yaw); val n = sin(s.yaw)
        fun add(x: Float, z: Float, hw: Float, hd: Float, h: Float, round: Boolean = false, yaw: Float = 0f) { solids += Solid(s.x + c * x + n * z, s.z - n * x + c * z, hw, hd, s.yaw + yaw, h, round) }
        when (s.site.look) {
            Look.GATE -> { for (q in listOf(-1f, 1f)) { add(q * 4f, 0f, 1.85f, 1.85f, 9f, true); add(q * 2.35f, 0f, 0.25f, 1.2f, 6f); if (sitesOpen) add(q * 8.6f, 0f, 2.9f, 1f, 5f) } }
            Look.FOUNTAIN -> add(0f, 0f, 3.1f, 3.1f, 1f, true)
            Look.WELL -> add(0f, 0f, 1.3f, 1.3f, 1f, true)
            Look.WATERSIDE -> { add(0f, -1.2f, 4.9f, 4.9f, 0.1f, true); add(-3.4f, 0f, 2.4f, 4f, 0.1f); add(3.4f, 0f, 2.4f, 4f, 0.1f) }
            Look.STALLS -> { if (Tone.of(world).mark != null) add(0f, 0f, 1.35f, 1.35f, 1.1f, true); for (i in 0..4) { val a = i * 1.2566f + 0.63f; add(sin(a) * 5.6f, cos(a) * 5.6f, 1.55f, 0.7f, 2.6f, yaw = a + 3.1416f) } }
            Look.TENTS -> { for (i in 0..2) { val a = i * 2.0944f; add(sin(a) * 4.4f, cos(a) * 4.4f - 1f, 1.7f, 1.7f, 2f, true) }; add(0f, -1f, 0.8f, 0.8f, 0.5f, true) }
            Look.CRATER -> add(0f, 0f, 5.4f, 5.4f, 0.8f, true)
            Look.GARDEN -> for (q in listOf(-1f, 1f)) add(q * 2.9f, -0.4f, 2f, 2.8f, 0.4f)
            Look.FIELD -> add(0f, 0f, 5.7f, 4.9f, 1f)
            Look.LOT -> add(0f, -0.4f, 1.8f, 0.7f, 0.7f)
            Look.GROVE -> for (i in 0..9) { val a = i * 2.4f; val r = 2f + i * 0.62f; add(sin(a) * r, cos(a) * r - 1f, 0.35f, 0.35f, 2f, true) }
            Look.BATH -> { add(-1f, -1.5f, 3f, 3f, 5f); add(5.6f, 0f, 2.9f, 2.9f, 0.5f, true) }
            Look.TOWNHALL -> { add(0f, 0f, d[0] / 2, d[1] / 2, d[2]); add(0f, d[1] / 2 - 0.4f, 2f, 2f, 17f) }
            Look.HALL, Look.THEATRE -> add(0f, 0f, d[0] / 2 + 0.3f, d[1] / 2 + 0.6f, d[2])
            Look.TOWER, Look.DOME, Look.WINDMILL, Look.TREEHOUSE -> add(0f, 0f, d[0] / 2, d[0] / 2, d[2], true)
            else -> add(0f, 0f, d[0] / 2, d[1] / 2, d[2])
        }
    }
    private fun strip(m: Mesh, p: Offset, q: Offset, w: Float, y: Float, c: Color) { val l = dist(p, q); if (l < 0.1f) return; val n = Offset(-(q.y - p.y), q.x - p.x) / l * w; m.quad(Mesh.p3(p.x + n.x, y, p.y + n.y), Mesh.p3(q.x + n.x, y, q.y + n.y), Mesh.p3(q.x - n.x, y, q.y - n.y), Mesh.p3(p.x - n.x, y, p.y - n.y), c, Mat.COBBLE) }

    /** Flat where the town is, hills behind it, mountains behind those. */
    fun height(x: Float, z: Float): Float { val out = max(abs(x) - HX - 16f, abs(z) - HZ - 16f); if (out <= 0f) return 0f; val k = (out / 90f).coerceAtMost(1.6f); return k * k * (9f + 7f * sin(x * 0.031f + 1f) + 6f * cos(z * 0.027f) + 3f * sin((x + z) * 0.07f)) }
    private fun terrain(m: Mesh, rect: Rect?) {
        val rings = floatArrayOf(0f, 40f, 70f, 85f, 95f, 105f, 116f, 130f, 146f, 165f, 190f, 220f, 260f, 310f, 380f); val n = 72
        fun p(r: Float, i: Int): FloatArray { val a = Mesh.TAU * i / n; val x = sin(a) * r; val z = cos(a) * r; return Mesh.p3(x, height(x, z), z) }
        for (k in 0 until rings.size - 1) for (i in 0 until n) { val c = lerp(land.near, land.far, (rings[k] / 200f).coerceAtMost(1f)); val a = p(rings[k], i); val b = p(rings[k + 1], i); val d = p(rings[k + 1], i + 1); val e = p(rings[k], i + 1); m.tri(a, b, d, c, Mat.GRASS); if (k > 0) m.tri(a, d, e, c, Mat.GRASS) }
        if (world == "neonia") skyline(m, land.glow, 190f, 7) else mountains(m, land.far)
    }

    private fun green(m: Mesh, b: Builder, rnd: Random, rect: Rect?) {
        val doors = stands.map { it.front }
        fun open(o: Offset, r: Float) = free(o, r) && ways.all { toWay(o, it) > 2.8f + r } && doors.all { dist(it, o) > 3.4f + r } && stands.none { it.open && dist(Offset(it.x, it.z), o) < openRadius(it.site.look) + r + 0.6f }
        // What stands about beside the houses: barrels, crates, a bench, a hedge along the side.
        stands.filter { !it.open }.forEachIndexed { k, s -> val d = sizeOf(s.site.look); val c = cos(s.yaw); val n = sin(s.yaw)
            fun beside(u: Float, v: Float, r: Float, h: Float, block: Builder.(Float, Float) -> Unit) { val o = Offset(s.x + c * u + n * v, s.z - n * u + c * v); if (free(o, r) && ways.all { toWay(o, it) > 2.4f + r } && doors.all { dist(it, o) > 1.5f + r }) { b.block(o.x, o.y); solids += Solid(o.x, o.y, r, r, 0f, h, true) } }
            val side = if (k % 2 == 0) 1f else -1f; val u = d[0] / 2 + 0.65f
            beside(side * u, d[1] / 2 - 0.7f, 0.42f, 0.9f) { x, z -> barrel(x, z) }; if (k % 3 != 0) beside(side * u, d[1] / 2 - 1.7f, 0.45f, 0.8f) { x, z -> if (k % 4 == 1) with(Things) { m.thing("trunk-medium-a", x, z, s.yaw + 0.3f) } else crate(x, z, 0.75f, s.yaw + 0.3f) }
            for (q in 0..3) beside(-side * (u + 0.1f), d[1] / 2 - 0.6f - q * 1.05f, 0.5f, 0.9f) { x, z -> bush(x, z, 0.55f, k * 5 + q) }
            if (k % 2 == 1) beside(-side * (d[0] / 2 - 0.9f), d[1] / 2 + 0.75f, 0.6f, 0.6f) { x, z -> bench(x, z, s.yaw); if (k % 4 == 1) seats += Spot(Offset(x, z), s.yaw, Act.SIT) } }
        var i = 0; repeat(if (stony) 90 else if (rect != null) 260 else 180) { val o = Offset((rnd.nextFloat() - 0.5f) * 2 * HX, (rnd.nextFloat() - 0.5f) * 2 * HZ); if (open(o, 1.4f)) { i++; val r = rnd.nextInt(5)
            if (r < 2) { b.bush(o.x, o.y, 0.45f + rnd.nextFloat() * 0.4f, i) } else if (r < 4 || world == "aschezeit") { b.tree(o.x, o.y, 0.85f + rnd.nextFloat() * 0.5f, i, land.pines && i % 4 == 0, land.blossom?.takeIf { i % 5 == 0 }); solids += Solid(o.x, o.y, 0.3f, 0.3f, 0f, 2.4f, true) } else with(Things) { m.boulder(o.x, o.y, 0.4f + rnd.nextFloat() * 0.4f, i, ASHLAR) } } }
        repeat(230) { k -> val a = rnd.nextFloat() * Mesh.TAU; val far = 1f + rnd.nextFloat() * rnd.nextFloat() * 0.95f; val x = sin(a) * (HX + 18f) * far * 1.2f; val z = cos(a) * (HZ + 18f) * far * 1.12f
            if (max(abs(x) - HX, abs(z) - HZ) > 8f && all(x, z)) b.tree(x, z, 1.15f + rnd.nextFloat() * 0.9f, k, land.pines && k % 3 != 0, land.blossom?.takeIf { k % 11 == 0 }, height(x, z) - 0.1f, fine = false) }
        repeat(if (stony) 500 else 3200) { k -> val o = Offset((rnd.nextFloat() - 0.5f) * 2 * (HX + 12f), (rnd.nextFloat() - 0.5f) * 2 * (HZ + 12f)); if (rect != null && stony && rect.inflate(1.5f).contains(o)) return@repeat; if (free(o, 0.2f) && ways.all { toWay(o, it) > 2.9f } && stands.none { it.site.look.wide && dist(it.front, o) < 6.6f || it.open && dist(Offset(it.x, it.z), o) < 8.8f }) {
            val h = 0.22f + rnd.nextFloat() * 0.26f; val g = if (k % 2 == 0) land.tuft else land.leafLight; val y = rnd.nextFloat() * 3f; m.at(o.x, o.y, y) { for (q in 0..2) tri(Mesh.p3(q * 0.09f - 0.15f, 0f, (q % 2) * 0.06f), Mesh.p3(q * 0.09f - 0.07f, 0f, (q % 2) * 0.06f), Mesh.p3(q * 0.13f - 0.17f, h * (0.8f + q % 2 * 0.3f), 0.06f), g, Mat.LEAF)
                if (land.flowers && k % 6 == 0) { ball(0.1f, h + 0.05f, 0f, 0.055f, 0.045f, 0.055f, if (k % 4 == 0) Color(0xFFF7F0DA) else DYE[k / 6 and 3], n = 6) } } } }
        repeat(40) { val o = Offset((rnd.nextFloat() - 0.5f) * 2 * HX, (rnd.nextFloat() - 0.5f) * 2 * HZ); spriteMesh.halo(3f, o.x, 1.3f, o.y, 0.13f, Color(0xFFF4F08A), rnd.nextFloat()) }
    }
    private fun all(x: Float, z: Float) = !(sitesOpen.not() && abs(x - (stands.firstOrNull { it.site.look == Look.GATE }?.x ?: 0f)) < 7f && z > HZ)

    companion object {
        /** dp on the map per metre here. */
        const val M = 6f
        const val HX = Build.W / 2 / M; const val HZ = Build.H / 2 / M
        fun metres(o: Offset) = Offset((o.x - 0.5f) * 2 * HX, (o.y - 0.5f) * 2 * HZ)
        fun dist(a: Offset, b: Offset) = hypot(a.x - b.x, a.y - b.y)
        fun foot(o: Offset, w: Pair<Offset, Offset>): Offset { val v = w.second - w.first; val k = (((o.x - w.first.x) * v.x + (o.y - w.first.y) * v.y) / (v.x * v.x + v.y * v.y).coerceAtLeast(1e-3f)).coerceIn(0f, 1f); return w.first + v * k }
        fun toWay(o: Offset, w: Pair<Offset, Offset>) = dist(o, foot(o, w))
        /** How far a street passes from a house: 0 when it runs through. */
        fun boxToWay(c: Offset, yaw: Float, hw: Float, hd: Float, w: Pair<Offset, Offset>): Float { val n = (dist(w.first, w.second) / 1.2f).toInt().coerceAtLeast(1); val s = Solid(c.x, c.y, hw, hd, yaw, 1f); var best = Float.MAX_VALUE
            for (i in 0..n) { val p = w.first + (w.second - w.first) * (i / n.toFloat()); best = minOf(best, hypot(max(abs(s.localX(p.x, p.y)) - hw, 0f), max(abs(s.localZ(p.x, p.y)) - hd, 0f))) }; return best }
    }
}
