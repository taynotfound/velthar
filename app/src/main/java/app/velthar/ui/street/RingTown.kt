package app.velthar.ui.street

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.velthar.ui.Look
import app.velthar.ui.Site
import app.velthar.ui.landOf
import app.velthar.ui.street.Mesh.Companion.p3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The garden ring of the Morning Glow: a strip of land rolled up into a wheel. It climbs before you and behind you, and the
 * fields overhead are the same ones, seen from below. Everything is built flat along z and rolled up at the end ([roll]).
 */
internal class RingTown(val seed: Int, exit: String) : Ground {
    override val world = "sternfahrt"
    private val land = landOf("velthar"); private val white = Color(0xFFDDE3E8); private val steel = Color(0xFF8E9BAE)
    override val stands = mutableListOf<Stand>(); override val solids = mutableListOf<Solid>(); override val lamps = mutableListOf<Lamp>(); override val mills = emptyList<FloatArray>()
    override val ways = emptyList<Pair<Offset, Offset>>(); override val bounds = Rect(-R, -R, R, R); override val spots = mutableListOf<Spot>(); override val crowns get() = b.crowns
    override val mesh: FloatArray; override val tiles: List<Tile>; override val sprites: FloatArray
    override val wet get() = 0.25f
    override val haze get() = 0.8f
    val start = Offset(0f, R - 4.5f)
    val beasts = mutableListOf<Critter>()

    private val m = Mesh(); private val light = Mesh(); private val b = Builder(m, { _, _, _, _, _, _ -> }, { WARM }, land.leaf, land.leafLight)
    private fun glow(kind: Float, x: Float, y: Float, z: Float, size: Float, c: Color) = light.halo(kind, x, y, z, size, c, Mesh.hash(x * 3f + z * 7f))
    private fun solid(x: Float, z: Float, hw: Float, hd: Float, h: Float, yaw: Float = 0f, round: Boolean = false) { solids += Solid(x, z, hw, hd, yaw, h, round) }

    init {
        ground(); walls(); near(); far()
        stands += Stand(Site(RoomTown.EXIT, 0f, 0f, Look.LOT, exit, 0), 0f, R, PI.toFloat(), Offset(0f, R - 1.2f), 2.6f, false)
        roll(m.data, m.size, true); roll(light.data, light.size, false)
        axis(); space()
        m.tiled().let { mesh = it.first; tiles = it.second }; sprites = light.trimmed()
    }

    /** What lies further along the strip than [FLAT] goes up the wheel. Its light comes from the middle, so it stays lit as if it lay flat. */
    private fun roll(d: FloatArray, size: Int, solid: Boolean) { val n = Mesh.STRIDE
        if (solid) for (t in 0 until size step n * 3) { val z = (d[t + 2] + d[t + n + 2] + d[t + 2 * n + 2]) / 3; if (abs(z) > FAR) for (k in 0..2) if (d[t + k * n + 11] != Mat.GLOW) d[t + k * n + 11] = Mat.FAR }
        for (i in 0 until size step n) { val (y, z) = rolled(d[i + 1], d[i + 2]); d[i + 1] = y; d[i + 2] = z } }

    // ---- the land
    private fun ground() {
        val crops = listOf(Color(0xFF7FA34A), Color(0xFFC9B14E), Color(0xFF5C8F4E), Color(0xFF9DB85C), Color(0xFFB98A4A), Color(0xFF6FA06A), Color(0xFFA9809C)); val step = HALF / STEPS
        fun strip(x0: Float, x1: Float, z0: Float, z1: Float, c: Color, mat: Float, y: Float = 0f) = m.quad(p3(x0, y, z1), p3(x1, y, z1), p3(x1, y, z0), p3(x0, y, z0), c, mat)
        for (side in listOf(-1f, 1f)) for (i in 0 until STEPS) { val a = side * i * step; val e = side * (i + 1) * step; val z0 = minOf(a, e); val z1 = maxOf(a, e); val mid = abs(a + e) / 2; val field = (mid / 7.2f).toInt()
            val grass = lerp(land.near, Color(0xFF86A856), (mid / 60f).coerceAtMost(1f)); val near = mid < FAR
            strip(-W, W, z0, z1, grass, if (near) Mat.GRASS else Mat.FAR)
            strip(-1.75f, 1.75f, z0, z1, Color(0xFFB9A88C), if (near) Mat.COBBLE else Mat.FAR, 0.03f); strip(-1.4f, 1.4f, z0, z1, Color(0xFFD9C9A8), if (near) Mat.COBBLE else Mat.FAR, 0.05f)
            // The brook goes all the way round and meets itself again.
            strip(BROOK - 1.35f, BROOK + 1.35f, z0, z1, Color(0xFFC9B98E), if (near) Mat.SAND else Mat.FAR, 0.02f); strip(BROOK - 1f, BROOK + 1f, z0, z1, Color(0xFF4F9DB8), if (near) Mat.WATER else Mat.FAR, 0.045f)
            if (mid > R + 6f) for ((k, x) in listOf(-15.6f to -8.6f, -8f to -2.4f, 2.4f to BROOK - 2f, BROOK + 2f to 15.6f).withIndex()) { val c = crops[Math.floorMod(field * 3 + k * 2 + seed + (if (side > 0) 4 else 0), crops.size)]; if (mid % 7.2f < 0.9f) continue
                val rows = 5; for (r in 0 until rows) { val w = (x.second - x.first) / rows; val h = 0.12f + 0.3f * Mesh.hash(field * 1.7f + k); m.box(x.first + r * w + 0.12f, 0f, z0, x.first + (r + 1) * w - 0.12f, h, z1, if (r % 2 == 0) c else dark(c, 0.14f), Mat.PAINTED, pale(c, 0.1f)) } } }
    }

    // ---- both sides: a low wall of steel, above it glass as high as the wheel
    private fun walls() { val step = HALF / STEPS
        for (q in listOf(-1f, 1f)) { val x = q * W
            for (side in listOf(-1f, 1f)) for (i in 0 until STEPS) { val a = side * i * step; val e = side * (i + 1) * step; val z0 = minOf(a, e); val z1 = maxOf(a, e)
                fun face(y0: Float, y1: Float, o: Float, c: Color, mat: Float = Mat.FAR) { val u = x - q * o; if (q < 0) m.quad(p3(u, y0, z1), p3(u, y0, z0), p3(u, y1, z0), p3(u, y1, z1), c, mat) else m.quad(p3(u, y0, z0), p3(u, y0, z1), p3(u, y1, z1), p3(u, y1, z0), c, mat) }
                face(0f, 2.6f, 0f, white); face(2.6f, 3.1f, 0.12f, steel); face(2.05f, 2.2f, 0.06f, Color(0xFFFFD79A), Mat.GLOW); face(12.6f, 13f, 0.1f, steel); face(24f, TOP - 5f, 0f, steel)
                if (i % 4 == 0) m.box(x - 0.35f, 2.6f, z0 - 0.22f, x + 0.35f, 24.2f, z0 + 0.22f, white, Mat.FAR) }
            // Ivy and shrubs where the wall meets the lawn.
            for (k in -7..7) { val z = k * 1.9f + Mesh.hash(k * 2.1f + q) * 0.7f; b.bush(x - q * 0.9f, z, 0.6f + Mesh.hash(k * 3.7f + q) * 0.35f, k + 20) } }
    }

    // ---- where you walk
    private fun near() {
        // Troughs, white as everything the first ones built, patched with wood by everybody since.
        val plants = listOf(Color(0xFFD9523E), Color(0xFFE8B64A), Color(0xFF9A5FB4), Color(0xFFF1EDE2))
        for ((i, p) in listOf(-4.6f to 4.4f, -4.6f to 1.2f, -4.6f to -5.4f, -4.6f to -8.6f, 4.2f to -7.4f, 4.2f to -10.2f).withIndex()) { trough(p.first, p.second, if (p.first < 0) 4.2f else 3f, plants[i % 4], i) }
        for ((i, z) in listOf(3.2f, -6.6f).withIndex()) house(-10.6f, z, i)
        // Over the brook.
        m.at(BROOK, -1.5f) { m.box(-1.7f, 0.1f, -0.9f, 1.7f, 0.22f, 0.9f, BOARD, Mat.PLANKS); for (z in listOf(-0.85f, 0.85f)) { for (x in listOf(-1.5f, 0f, 1.5f)) m.block(x, z, 0.1f, 0.1f, 0.1f, 0.95f, OAK); m.box(-1.6f, 0.9f, z - 0.05f, 1.6f, 1f, z + 0.05f, OAK) } }
        solid(BROOK, -1.5f - 0.95f - 6f, 0.95f, 6f, 0.3f); solid(BROOK, -1.5f + 0.95f + 7f, 0.95f, 7f, 0.3f)
        // Beehives, and the oldest apple tree aboard with a bench around the corner.
        for (i in 0..3) { val z = 3.4f + i * 1.5f; m.at(11.4f, z, -1.4f) { val c = listOf(Color(0xFFE9C46A), white, Color(0xFF8FB8C4), Color(0xFFE2A07C))[i]; m.block(0f, 0f, 0.8f, 0.7f, 0.25f, 0.85f, c, Mat.PAINTED); m.block(0f, 0f, 0.8f, 0.7f, 0.88f, 1.25f, pale(c, 0.2f), Mat.PAINTED); m.block(0f, 0f, 0.95f, 0.85f, 1.25f, 1.35f, steel, Mat.PAINTED); m.block(0f, 0.36f, 0.4f, 0.04f, 0.32f, 0.4f, Color(0xFF3A3029), Mat.PAINTED); for (q in listOf(-0.3f, 0.3f)) m.block(q, 0f, 0.08f, 0.5f, 0f, 0.25f, OAK) }; solid(11.4f, z, 0.45f, 0.5f, 1.4f) }
        for ((i, p) in listOf(11.6f to -6.8f, 10.4f to -12.6f, -2.9f to -12.4f, 11.8f to 11.4f, -11.6f to 11.2f).withIndex()) { b.tree(p.first, p.second, if (i == 0) 1.7f else 1.15f, i, false, if (i == 0) null else listOf(Color(0xFFF2B5C4), Color(0xFFF7E3E8))[i % 2]); solid(p.first, p.second, 0.45f, 0.45f, 2.4f, round = true) }
        for (i in 0..8) { val a = i * 0.7f; m.ball(11.6f + sin(a) * 1.5f, 2.6f + i % 3 * 0.45f, -6.8f + cos(a) * 1.5f, 0.11f, 0.11f, 0.11f, Color(0xFFD23B32), Mat.PAINTED, 8) }
        for ((x, z, yaw) in listOf(Triple(9.6f, -4f, -1.2f), Triple(-2.6f, -1.9f, 1.5708f))) { b.bench(x, z, yaw); solid(x, z, 0.95f, 0.3f, 0.9f, yaw); spots += Spot(Offset(x, z), yaw, Act.SIT) }
        for ((i, p) in listOf(-2.3f to 6.6f, 2.3f to -4.6f, 2.3f to 3.4f, -2.3f to -10.8f).withIndex()) { post(p.first, p.second, i) }
        spots.addAll(0, listOf(-1f to 2.6f, 1.7f to 0.4f, 9.8f to 1.8f, -2.4f to -3.4f, 0.8f to -6.6f, 3f to 5.6f).mapIndexed { i, (x, z) -> Spot(Offset(x, z), if (i % 2 == 0) 0.5f else -0.6f, null) })
        repeat(26) { k -> glow(3f, sin(k * 2.4f) * (3f + k * 0.4f), 1f + k % 4 * 0.4f, cos(k * 2.4f) * (3f + k * 0.4f), 0.12f, Color(0xFFF7D65A)) }
        for ((i, c) in listOf(Triple(-1.9f, 9.4f, Color(0xFFE5D3AA)), Triple(3.2f, 1.4f, Color(0xFFB9683A)), Triple(3.8f, 2.6f, Color(0xFFF1ECE0))).withIndex()) beasts += beast(Animals.Kind.CHICKEN, c.first, c.second, c.third, i)
        beasts += beast(Animals.Kind.CAT, 9.2f, -7.8f, Color(0xFF8A8580), 5); beasts += beast(Animals.Kind.GOAT, -7.4f, -11.4f, Color(0xFFE5D5AE), 6)
    }
    private fun beast(kind: Animals.Kind, x: Float, z: Float, coat: Color, i: Int) = Critter(Person("wild$i", x, z, i * 1.3f, null, coat, coat, kind.under(coat), 0f, true, 1f, beast = kind), Offset(x, z), 2f, kind == Animals.Kind.CHICKEN, Random(seed + i))
    private fun trough(x: Float, z: Float, w: Float, c: Color, i: Int) { m.at(x, z) {
            m.block(0f, 0f, w, 1.5f, 0.1f, 0.62f, white, Mat.PAINTED); m.block(0f, 0f, w + 0.12f, 1.62f, 0.56f, 0.66f, steel, Mat.PAINTED); m.block(0f, 0f, w - 0.16f, 1.34f, 0.62f, 0.69f, Color(0xFF5B3F2A), Mat.PAINTED); m.block(w * 0.2f, 0.76f, w * 0.34f, 0.04f, 0.14f, 0.54f, BOARD, Mat.PLANKS)
            val n = (w / 0.42f).toInt(); for (r in 0..2) for (k in 0 until n) { val fx = -w / 2 + 0.32f + k * 0.42f; val fz = (r - 1) * 0.42f; val g = Mesh.hash(k * 3f + r + i); m.lump(fx, 0.82f, fz, 0.2f, if (g > 0.5f) land.leaf else land.leafLight, Mat.LEAF, k + r, 0.9f); if (g > 0.3f) m.ball(fx + 0.05f, 0.98f + g * 0.08f, fz + 0.06f, 0.085f, 0.085f, 0.085f, c, Mat.PAINTED, 7) } }
        solid(x, z, w / 2 + 0.1f, 0.85f, 0.8f) }
    /** A greenhouse: bows of white tube, shelves of seedlings under violet light. */
    private fun house(x: Float, z: Float, i: Int) { m.at(x, z) { val r = 2.5f; val l = 5.2f; val violet = Color(0xFFD98BE8)
            for (k in 0..4) { val u = -l / 2 + k * l / 4; for (s in 0 until 14) { val a = s * PI.toFloat() / 14; val e = (s + 1) * PI.toFloat() / 14; for (d in listOf(-0.05f, 0.05f)) { val o = r + d; val p = { t: Float, v: Float -> p3(cos(t) * o, sin(t) * o + 0.35f, u + v) }; val f = if (d > 0) 0.05f else -0.05f; m.quad(p(a, f), p(a, -f), p(e, -f), p(e, f), white, Mat.PAINTED) }
                val p = { t: Float, o: Float, v: Float -> p3(cos(t) * o, sin(t) * o + 0.35f, u + v) }; m.quad(p(a, r - 0.05f, 0.05f), p(a, r + 0.05f, 0.05f), p(e, r + 0.05f, 0.05f), p(e, r - 0.05f, 0.05f), white, Mat.PAINTED); m.quad(p(a, r + 0.05f, -0.05f), p(a, r - 0.05f, -0.05f), p(e, r - 0.05f, -0.05f), p(e, r + 0.05f, -0.05f), white, Mat.PAINTED) } }
            for (a in listOf(0.35f, 1.0f, 1.5708f, 2.14f, 2.79f)) m.box(cos(a) * r - 0.04f, sin(a) * r + 0.31f, -l / 2, cos(a) * r + 0.04f, sin(a) * r + 0.39f, l / 2, white, Mat.PAINTED)
            for (q in listOf(-1f, 1f)) { m.block(q * r, 0f, 0.16f, l + 0.1f, 0f, 0.4f, steel, Mat.PAINTED)
                for (h in 0..1) { val y = 0.55f + h * 0.75f; val u = q * (1.55f - h * 0.1f); m.block(u, 0f, 0.8f, l - 0.6f, y, y + 0.08f, BOARD, Mat.PLANKS); for (k in 0..9) m.lump(u, y + 0.22f, -l / 2 + 0.6f + k * 0.44f, 0.19f, if ((k + h) % 3 == 0) land.leafLight else land.leaf, Mat.LEAF, k + h * 11 + i, 0.9f); m.block(u, 0f, 0.1f, l - 0.7f, y + 0.6f, y + 0.65f, violet, Mat.GLOW) } } }
        for (k in listOf(-1.4f, 1.4f)) glow(0f, x, 1.5f, z + k, 2.2f, Color(0xFFC77BD8)); lamps += Lamp(x + 2.2f, 1.6f, z, Color(0xFFD9A0E8), 7f); solid(x, z, 2.7f, 2.7f, 2.9f) }
    private fun post(x: Float, z: Float, i: Int) { m.round(x, z, 0f, 0.16f, 0.12f, 0.14f, 12, steel, Mat.PAINTED); m.round(x, z, 0.12f, 0.05f, 2.7f, 0.05f, 10, white, Mat.PAINTED); m.ball(x, 2.85f, z, 0.2f, 0.2f, 0.2f, Color(0xFFFFE6B8), Mat.GLOW, 12); glow(0f, x, 2.85f, z, 1.5f, WARM); lamps += Lamp(x, 2.8f, z, if (i % 2 == 0) WARM else Color(0xFFFFE0B8), 11f); solid(x, z, 0.18f, 0.18f, 2.8f, round = true) }

    // ---- what you see climbing the wheel: trees between the fields, the round houses of the gardeners
    private fun far() { val rnd = Random(seed)
        for (side in listOf(-1f, 1f)) { var s = R + 5f; var i = 0
            while (s < HALF - 3f) { val x = (if (i % 2 == 0) -1f else 1f) * (2.3f + rnd.nextFloat() * 0.4f); b.tree(x * (if (i % 3 == 0) 1f else 1.1f), side * s, 1f + rnd.nextFloat() * 0.5f, i + 3, i % 7 == 0, if (i % 4 == 1) Color(0xFFF2B5C4) else null, fine = s < 34f)
                if (i % 2 == 0) b.tree((if (rnd.nextBoolean()) -8.3f else BROOK + 1.9f), side * (s + 2f), 1.1f + rnd.nextFloat() * 0.6f, i + 11, false, fine = s < 34f)
                if (i % 3 == 1) dome((if (i % 2 == 0) 12.4f else -12.2f), side * (s + 1.5f), 1.7f + rnd.nextFloat() * 0.6f, i)
                s += 6.4f; i++ } } }
    private fun dome(x: Float, z: Float, r: Float, i: Int) { val roof = listOf(Color(0xFFE2A07C), Color(0xFF8FB8C4), Color(0xFFE9C46A))[i % 3]; m.round(x, z, 0f, r, 1.5f, r, 16, white, Mat.PAINTED, cap = false); m.ball(x, 1.5f, z, r * 1.06f, r * 0.75f, r * 1.06f, roof, Mat.PAINTED, 16, low = 0.5f)
        for (k in 0..4) { val a = k * 1.2566f; m.at(x + sin(a) * r * 0.99f, z + cos(a) * r * 0.99f, a) { m.block(0f, 0f, 0.5f, 0.08f, 0.65f, 1.2f, Color(0xFFFFD08A), Mat.GLOW) } } }

    // ---- in the middle
    /** The tube of light down the axis, held by struts from both walls. Already in its place, not rolled. */
    private fun axis() { val y = RADIUS
        for (k in 0 until 14) { val a = k * Mesh.TAU / 14; val e = (k + 1) * Mesh.TAU / 14; val p = { t: Float, x: Float, r: Float -> p3(x, y + cos(t) * r, sin(t) * r) }
            m.quad(p(a, -W, 1.1f), p(a, W, 1.1f), p(e, W, 1.1f), p(e, -W, 1.1f), Color(0xFFFFF0CC), Mat.GLOW); m.quad(p(e, -W, 1.1f), p(e, W, 1.1f), p(a, W, 1.1f), p(a, -W, 1.1f), Color(0xFFFFF0CC), Mat.GLOW)
            for (q in listOf(-1f, 1f)) { val x = q * (W - 0.05f); val c = if (k % 2 == 0) white else steel; if (q < 0) m.quad(p(e, x, 1f), p(a, x, 1f), p(a, x, 11f), p(e, x, 11f), c, Mat.FAR) else m.quad(p(a, x, 1f), p(e, x, 1f), p(e, x, 11f), p(a, x, 11f), c, Mat.FAR) } }
        for (x in listOf(-W * 0.6f, 0f, W * 0.6f)) glow(0f, x, y, 0f, 13f, Color(0xFFFFE9B8)) }
    /** Outside the glass: night, stars, and on one side the world they drew their ice from. */
    private fun space() { for (q in listOf(-1f, 1f)) { val x = q * (W + 34f); val c = Color(0xFF070A16); if (q < 0) m.quad(p3(x, -160f, 420f), p3(x, -160f, -420f), p3(x, 400f, -420f), p3(x, 400f, 420f), c, Mat.GLOW) else m.quad(p3(x, -160f, -420f), p3(x, -160f, 420f), p3(x, 400f, 420f), p3(x, 400f, -420f), c, Mat.GLOW)
            for (i in 0 until 420) { val z = (Mesh.hash(i * 1.37f + q) - 0.5f) * 210f; val y = Mesh.hash(i * 2.91f + q) * 170f - 55f; val s = 0.14f + Mesh.hash(i * 4.3f) * 0.34f; val u = x - q * 0.6f; val a = p3(u, y, z - s); val e = p3(u, y - s, z); val f = p3(u, y, z + s); val g = p3(u, y + s, z); val col = if (i % 9 == 0) Color(0xFFFFD9A8) else Color.White; if (q < 0) m.quad(f, e, a, g, col, Mat.GLOW) else m.quad(a, e, f, g, col, Mat.GLOW) } }
        val ice = listOf(Color(0xFF7FB6D8), Color(0xFFD8A27F), Color(0xFF9FCDB0))[Math.floorMod(seed, 3)]; val r = 12f; val cx = W + 20f; val cy = 21f; val cz = -26f
        for (i in 0 until 20) for (k in 0 until 32) { val p = { a: Int, e: Int -> val t = a * PI.toFloat() / 20; val u = e * Mesh.TAU / 32; p3(sin(t) * sin(u) * r, -cos(t) * r, sin(t) * cos(u) * r) }; val n = p(i, k); if (n[0] > 3f) continue; val lit = ((-n[0] * 0.6f + n[1] * 0.45f + n[2] * 0.6f) / r).coerceIn(0f, 1f); fun at(v: FloatArray) = p3(cx + v[0], cy + v[1], cz + v[2])
            m.quad(at(p(i, k)), at(p(i, k + 1)), at(p(i + 1, k + 1)), at(p(i + 1, k)), lerp(Color(0xFF0A0F1E), dark(pale(ice, 0.1f + 0.3f * Mesh.hash(i * 1.7f)), 0.12f), lit), Mat.GLOW) } }

    companion object {
        const val R = 13f; private const val W = 17f; private const val FLAT = 13f; private const val RADIUS = 34f; private const val BROOK = 6.9f; private const val FAR = 27f
        /** Half the way round, and in how many pieces. */
        private const val HALF = 2 * FLAT + 3.14159f * RADIUS; private const val STEPS = 74; private const val TOP = RADIUS - 6f
        private val WARM = Color(0xFFFFC27A)
        /** Where a point [y] over the strip and [z] along it ends up: height, place. */
        fun rolled(y: Float, z: Float): Pair<Float, Float> { val s = abs(z) - FLAT; if (s <= 0f) return y to z; val q = if (z < 0) -1f else 1f; val a = s / RADIUS; val h = RADIUS - y
            return if (a < PI.toFloat()) (RADIUS - h * cos(a)) to q * (FLAT + h * sin(a)) else (RADIUS + h) to q * (FLAT - (s - PI.toFloat() * RADIUS)) }
        /** It only rains aboard when the gardeners let it: in the story, or on Tuesdays. */
        fun weather(told: Climate?, tuesday: Boolean) = if (told != null) (if (told.rain > 0.1f) Climate(rain = 0.7f) else Climate.CLEAR) else if (tuesday) Climate(rain = 0.7f) else Climate.CLEAR
    }
}
