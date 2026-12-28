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
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * The house of the giants, seen by somebody as tall as a thumb: the kitchen floor under a table like a cathedral, or the
 * garden, where the grass is a wood. A metre here is three and a half centimetres out there. The cat is as large as you fear.
 */
internal class TinyTown(val garden: Boolean, val seed: Int, exit: String) : Ground {
    override val world = "winzig"
    private val land = landOf("velthar")
    override val stands = mutableListOf<Stand>(); override val solids = mutableListOf<Solid>(); override val lamps = mutableListOf<Lamp>(); override val mills = emptyList<FloatArray>()
    override val ways = emptyList<Pair<Offset, Offset>>(); override val bounds = Rect(-R, -R, R, R); override val spots = mutableListOf<Spot>(); override val crowns = mutableListOf<FloatArray>()
    override val mesh: FloatArray; override val tiles: List<Tile>; override val sprites: FloatArray
    override val sheltered get() = !garden
    override val wet get() = 0f
    override val haze get() = if (garden) 1.2f else 0.7f
    val start = Offset(0f, R - 4.5f)
    val beasts = mutableListOf<Critter>()

    private val m = Mesh(); private val light = Mesh(); private val b = Builder(m, { _, _, _, _, _, _ -> }, { WARM }, land.leaf, land.leafLight)
    private fun glow(kind: Float, x: Float, y: Float, z: Float, size: Float, c: Color = WARM) = light.halo(kind, x, y, z, size, c, Mesh.hash(x * 3f + z * 7f))
    private fun solid(x: Float, z: Float, hw: Float, hd: Float, h: Float, yaw: Float = 0f, round: Boolean = false) { solids += Solid(x, z, hw, hd, yaw, h, round) }
    private fun seat(x: Float, z: Float) { spots += Spot(Offset(x, z), atan2(-x, -z), null) }

    init {
        if (garden) garden() else kitchen()
        stands += Stand(Site(RoomTown.EXIT, 0f, 0f, Look.LOT, exit, 0), 0f, R, PI.toFloat(), Offset(0f, R - 1.2f), 2.6f, false)
        m.tiled().let { mesh = it.first; tiles = it.second }; sprites = light.trimmed()
    }

    // ---- the kitchen
    private fun kitchen() {
        val cream = Color(0xFFEFE4CC); val blue = Color(0xFF8FB0B8); val grout = Color(0xFF9C9384); val s = 8f
        m.quad(p3(-W - 2, -0.12f, 72f), p3(72f, -0.12f, 72f), p3(72f, -0.12f, -N - 2), p3(-W - 2, -0.12f, -N - 2), grout, Mat.PAINTED)
        for (i in -4..8) for (j in -6..8) { val x = i * s; val z = j * s; val c = lerp(if ((i + j) % 2 == 0) cream else blue, Color(0xFFB9A98C), Mesh.hash(i * 3.1f + j * 7.7f) * 0.16f); val h = s / 2 - 0.16f
            m.box(maxOf(x - h, -W), -0.2f, maxOf(z - h, -N), x + h, 0f, z + h, c, Mat.PAINTED) }
        walls(); table(); counter()
        // What fell down and was never swept up.
        cup(6.8f, -7.6f, -0.7f); biscuit(-6.2f, -1.2f); candle(1.1f, -3.4f); spool(4.9f, 0.9f, Color(0xFFB8392F)); spool(-3.2f, 5.6f, Color(0xFF3E7CB1), lying = true); spoon(-1.6f, -11.6f)
        m.at(8.6f, 3.8f, 1.9f, scale = 0.62f) { b.giantPencil() }; solid(8.6f, 3.8f, 4.6f, 0.45f, 0.75f, 1.9f); m.at(-9.8f, -8.2f, 0.5f, scale = 0.62f) { b.giantDie() }; solid(-9.8f, -8.2f, 0.95f, 0.95f, 1.9f, 0.5f)
        for ((k, p) in listOf(Triple(3.3f, -9.6f, 0.3f), Triple(4.4f, -9.9f, 1.1f), Triple(3.8f, -10.7f, 0.7f)).withIndex()) { m.at(p.first, p.second, p.third) { m.block(0f, 0f, 0.95f, 0.95f, 0f, 0.95f, pale(SUGAR, k * 0.2f), Mat.PAINTED) }; solid(p.first, p.second, 0.5f, 0.5f, 0.95f, p.third) }
        m.at(3.85f, -10.05f, 0.2f, 0.95f) { m.block(0f, 0f, 0.95f, 0.95f, 0f, 0.95f, SUGAR, Mat.PAINTED) }
        for ((k, p) in listOf(-10.6f to 1.4f, -9.3f to 0.4f, 10.9f to -3.4f).withIndex()) match(p.first, p.second, k * 1.3f + 0.4f)
        button(-4.6f, 3.2f, Color(0xFF3E8A66)); button(2.9f, 3.9f, Color(0xFFD8A23C)); button(9.9f, 8.4f, Color(0xFF8A55C2)); marble(-9.6f, 7.4f, Color(0xFF4FA3A0)); marble(11.6f, -8.8f, Color(0xFFD9694F))
        for (i in 0..46) { val a = Mesh.hash(i * 2.3f) * Mesh.TAU; val r = 2.5f + Mesh.hash(i * 4.1f) * 15f; val x = sin(a) * r; val z = cos(a) * r; if (abs(x) < 1.6f && z > 0f || !free(Offset(x, z), 0.3f)) continue; m.lump(x, 0.05f, z, 0.07f + Mesh.hash(i * 5.7f) * 0.17f, lerp(Color(0xFFD9A860), Color(0xFF9A6A38), Mesh.hash(i * 1.9f)), Mat.PAINTED, i, 0.8f, 0.3f) }
        for (i in 0..5) { val x = listOf(-13.4f, -12.6f, 12.8f, 13.2f, -13.2f, 5f)[i]; val z = listOf(-11f, 10.6f, 11.5f, 0.6f, 4.4f, -13.4f)[i]; for (k in 0..26) { val a = Mesh.hash(k * 1.7f + i) * Mesh.TAU; val h = Mesh.hash(k * 2.9f + i); rod(x + cos(a) * 0.5f, 0.1f + h * 0.5f, z + sin(a) * 0.4f, x + cos(a + 1.6f) * 0.55f, 0.1f + Mesh.hash(k * 3.3f) * 0.6f, z + sin(a + 1.6f) * 0.45f, 0.016f, Color(0xFFA7A39C)) } }
        for ((x, z) in listOf(-2.6f to -2.4f, 2.9f to -1.6f, -1.2f to 0.6f, 5.6f to -4.4f, -8.4f to 2.6f, 8.2f to -1.2f, -7.4f to -6.2f, 0.6f to -8.6f)) seat(x, z)
        val fur = Color(0xFFD08A48); beasts += beast(Animals.Kind.CAT, -3.6f, -26f, 0.12f, 18f, fur); beasts += beast(Animals.Kind.RAT, -12.6f, -4.6f, 1.2f, 2.6f, Color(0xFF9A8E84)); beasts += beast(Animals.Kind.RAT, -13.1f, -7.4f, 1.7f, 1.6f, Color(0xFFB3A598))
    }
    private fun beast(kind: Animals.Kind, x: Float, z: Float, yaw: Float, tall: Float, coat: Color) = Critter(Person("wild${kind.name}$tall", x, z, yaw, null, coat, coat, kind.under(coat), 0f, true, tall, beast = kind), Offset(x, z), 0f, false, Random(seed))
    /** Seen from within only, and they throw no shadow: the giants have their lamp on. */
    private fun far(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, col: Color) = m.quad(a, b, c, d, col, Mat.FAR)
    private fun walls() {
        val wall = Color(0xFFE9D3A2); val tile = Color(0xFFDCE8E4); val white = Color(0xFFF4EFE4); val top = H; val e = 70f
        // North, with the window over the sink; the sky in it is the real one.
        val x0 = -14f; val x1 = 22f; val y0 = 36f; val y1 = 62f; val z = -N
        far(p3(-W, 0f, z), p3(x0, 0f, z), p3(x0, top, z), p3(-W, top, z), wall); far(p3(x1, 0f, z), p3(e, 0f, z), p3(e, top, z), p3(x1, top, z), wall); far(p3(x0, 0f, z), p3(x1, 0f, z), p3(x1, y0, z), p3(x0, y0, z), wall); far(p3(x0, y1, z), p3(x1, y1, z), p3(x1, top, z), p3(x0, top, z), wall)
        for ((a, c) in listOf(floatArrayOf(x0 - 1.4f, y0 - 1.6f, x1 + 1.4f, y0) to white, floatArrayOf(x0 - 1.4f, y1, x1 + 1.4f, y1 + 1.6f) to white, floatArrayOf(x0 - 1.4f, y0, x0, y1) to white, floatArrayOf(x1, y0, x1 + 1.4f, y1) to white, floatArrayOf(3.4f, y0, 4.6f, y1) to white, floatArrayOf(x0, 48.6f, x1, 49.6f) to white)) m.box(a[0], a[1], z - 0.4f, a[2], a[3], z + 0.9f, c, Mat.FAR, floor = true)
        // Checked curtains, gathered at the sides.
        for (q in listOf(-1f, 1f)) for (i in 0 until 9) for (j in 0 until 12) { fun p(u: Int, v: Int): FloatArray { val t = v / 12f; val w = 9f * (1f - 0.45f * sin(t * PI.toFloat() * 0.9f)); return p3(4f + q * (19.6f - u / 9f * w), 63f - t * 25f, z + 1.6f + sin(u * 1.9f) * 0.5f) }
            val c = if ((i + j) % 2 == 0) Color(0xFFC9473C) else Color(0xFFF5E6DA); far(p(i, j + 1), p(i + 1, j + 1), p(i + 1, j), p(i, j), c) }
        far(p3(e, 0f, z), p3(e, 0f, e), p3(e, top, e), p3(e, top, z), wall); far(p3(e, 0f, e), p3(-W, 0f, e), p3(-W, top, e), p3(e, top, e), wall); far(p3(-W, top, z), p3(e, top, z), p3(e, top, e), p3(-W, top, e), white)
        for (i in 0..15) for (j in 0..2) if (i * 5.6f - W < e) m.box(-W + i * 5.6f + 0.1f, 28.1f + j * 2.6f, z, -W + i * 5.6f + 5.5f, 30.5f + j * 2.6f, z + 0.2f, if ((i + j) % 3 == 0) Color(0xFF9CC0BE) else tile, Mat.FAR)
        // West, close by: the skirting board with the door of the mice in it.
        val hole = -6f; val r = 1.55f; val sk = 5.2f; val x = -W; far(p3(x, sk, e), p3(x, sk, z), p3(x, top, z), p3(x, top, e), wall); val f = x + 0.55f; val wood = Color(0xFFF1E9DA)
        fun board(za: Float, zb: Float, ya: Float, yb: Float) = m.quad(p3(f, ya, zb), p3(f, ya, za), p3(f, yb, za), p3(f, yb, zb), wood, Mat.FAR)
        board(z, hole - r, 0f, sk); board(hole + r, e, 0f, sk); val n = 14
        for (i in 0 until n) { val a = PI.toFloat() * i / n; val c = PI.toFloat() * (i + 1) / n; val za = hole - cos(a) * r; val zc = hole - cos(c) * r; val ya = 1.3f + sin(a) * r; val yc = 1.3f + sin(c) * r; m.quad(p3(f, yc, zc), p3(f, ya, za), p3(f, sk, za), p3(f, sk, zc), wood, Mat.FAR)
            m.quad(p3(f, ya, za), p3(f, yc, zc), p3(f - 2.4f, yc, zc), p3(f - 2.4f, ya, za), Color(0xFFB08A5C), Mat.PAINTED); ball(f + 0.05f, (ya + yc) / 2 + 0.06f, (za + zc) / 2, 0.17f, Color(0xFF9A6B3E)) }
        for (q in listOf(-1f, 1f)) { m.box(f - 2.4f, 0f, hole + q * r - 0.05f, f, 1.35f, hole + q * r + 0.05f, Color(0xFFB08A5C), Mat.PAINTED); m.box(f, 0f, hole + q * (r + 0.02f) - 0.16f, f + 0.2f, 1.35f, hole + q * (r + 0.02f) + 0.16f, Color(0xFF9A6B3E), Mat.PAINTED) }
        m.box(f - 2.5f, 0f, hole - r, f - 2.4f, 3.2f, hole + r, dark(Color(0xFFE9A95A), 0.5f), Mat.GLOW); m.box(f - 0.1f, sk - 0.35f, z, f + 0.35f, sk, e, pale(wood, 0.4f), Mat.FAR, floor = true)
        // A mat of felt, a bottle top as a lamp, and what the toll costs.
        m.box(f + 0.2f, 0f, hole - 1.1f, f + 2f, 0.09f, hole + 1.1f, Color(0xFF8E3036), Mat.PAINTED); m.at(f + 1.2f, hole + 2.8f) { m.round(0f, 0f, 0f, 0.07f, 2.1f, 0.05f, 8, Color(0xFF8E9298), Mat.PAINTED); m.box(-0.55f, 1.35f, -0.05f, 0.6f, 2.05f, 0.05f, Color(0xFFE8CF9A), Mat.PAINTED); m.round(0f, 0f, 2.1f, 0.28f, 2.3f, 0.2f, 12, Color(0xFFB8392F), Mat.PAINTED) }
        m.at(f + 1.2f, hole + 2.8f, 1.5708f) { ball(0f, 1.72f, 0.1f, 0.2f, 0.2f, 0.05f, Color(0xFFE0B040), Mat.PAINTED, 12); ball(-0.3f, 1.72f, 0.1f, 0.1f, 0.1f, 0.04f, Color(0xFFE0B040), Mat.PAINTED, 10) }
        solid(f + 1.2f, hole + 2.8f, 0.4f, 0.4f, 2.2f, round = true); solid(-W - 1f, 0f, 1.6f, 80f, H); lamps += Lamp(f + 0.6f, 2.2f, hole, WARM, 12f); glow(0f, f - 0.6f, 1.7f, hole, 3.2f)
    }
    /** Four legs like towers, and the light falls down beside it. */
    private fun table() { val wood = Color(0xFFB07A48); val x0 = -13f; val x1 = 27f; val z0 = -27f; val z1 = -5.5f
        for (x in listOf(x0 + 2f, x1 - 2f)) for (z in listOf(z0 + 2f, z1 - 1.6f)) { for (k in 0..4) { val a = listOf(1.35f, 1.15f, 1.6f, 1.2f, 1.45f)[k]; val c = listOf(1.15f, 1.6f, 1.2f, 1.45f, 1.7f)[k]; m.round(x, z, k * 4.4f, a, k * 4.4f + 4.4f, c, 18, dark(wood, k % 2 * 0.06f), Mat.PAINTED, cap = false) }; m.round(x, z, 0f, 1.7f, 0.5f, 1.7f, 18, dark(wood, 0.3f), Mat.PAINTED); solid(x, z, 1.7f, 1.7f, 22f, round = true) }
        m.box(x0 + 1.2f, 18.6f, z0 + 1.2f, x1 - 1.2f, 22f, z1 - 0.9f, dark(wood, 0.18f), Mat.PAINTED, floor = true); val n = 6; for (i in 0 until n) { val a = z0 + (z1 - z0) * i / n; m.box(x0, 22f, a + 0.05f, x1, 23.4f, a + (z1 - z0) / n - 0.05f, dark(wood, i % 2 * 0.07f), Mat.PAINTED, floor = true) }
        // A cloth hangs over the edge, and somebody's chair stands half drawn out.
        for (i in 0 until 14) for (j in 0 until 3) { fun p(u: Int, v: Int) = p3(-1f + u * 1.25f, 23.6f - v * 1.7f - (if (v == 3) abs(sin(u * 0.9f)) * 0.5f else 0f), z1 + 0.15f + sin(u * 1.4f) * 0.12f * v)
            m.quad(p(i, j + 1), p(i + 1, j + 1), p(i + 1, j), p(i, j), if ((i + j) % 2 == 0) Color(0xFF6F97A8) else Color(0xFFF2ECDD), Mat.PAINTED); m.quad(p(i + 1, j + 1), p(i, j + 1), p(i, j), p(i + 1, j), Color(0xFFB9C6C6), Mat.PAINTED) }
        val c = Color(0xFF7E5231); m.at(24f, 4f, 0.5f) { for (x in listOf(-5.2f, 5.2f)) for (z in listOf(-5.2f, 5.2f)) { m.round(x, z, 0f, 0.75f, 13f, 0.9f, 12, c, Mat.PAINTED); if (z > 0) m.round(x, z, 13f, 0.85f, 29f, 0.7f, 12, c, Mat.PAINTED) }; m.box(-6.6f, 13f, -6.6f, 6.6f, 14.2f, 6.6f, pale(c, 0.1f), Mat.PAINTED, floor = true); for (y in listOf(18f, 23f, 27f)) m.box(-5.2f, y, 4.9f, 5.2f, y + 1.8f, 5.6f, c, Mat.PAINTED, floor = true); for (z in listOf(-5.2f, 5.2f)) m.box(-5f, 5f, z - 0.35f, 5f, 5.8f, z + 0.35f, c, Mat.PAINTED, floor = true) }
    }
    private fun counter() { val door = Color(0xFF7FA08E); val z = -N + 17f; val dark = Color(0xFF3B3A36)
        m.box(-W + 0.6f, 0f, -N, 70f, 3f, z - 1.8f, dark, Mat.PAINTED); m.box(-W + 0.6f, 25.6f, -N, 34f, 27.4f, z + 0.8f, Color(0xFFC79A66), Mat.PAINTED, floor = true)
        for (i in 0..3) { val x = -W + 1f + i * 13f; if (i == 2) stove(x, z) else { m.box(x, 3f, -N, x + 12.8f, 25.6f, z, dark(door, 0.12f), Mat.PAINTED, floor = true); for (k in 0..1) { val a = x + 0.4f + k * 6.1f; m.box(a, 3.5f, z, a + 5.8f, 25f, z + 0.35f, door, Mat.PAINTED, floor = true); m.box(a + 0.9f, 4.6f, z + 0.35f, a + 4.9f, 23.8f, z + 0.5f, pale(door, 0.14f), Mat.PAINTED, floor = true); m.ball(a + if (k == 0) 5f else 0.8f, 19f, z + 0.95f, 0.5f, 0.5f, 0.5f, Color(0xFFD9B25A), Mat.PAINTED, 12) } } }
        // The fridge hums in the corner; what the giants must not forget hangs on it.
        val fx = 35f; m.box(fx, 1.2f, -N, fx + 19f, 54f, z + 1.5f, Color(0xFFE6ECEA), Mat.PAINTED, floor = true); m.box(fx, 36f, z + 1.5f, fx + 19f, 36.3f, z + 1.62f, Color(0xFF7A8480), Mat.PAINTED); for (y in listOf(20f to 34f, 38f to 46f)) m.box(fx + 1f, y.first, z + 1.5f, fx + 1.8f, y.second, z + 3f, Color(0xFFAFB8B5), Mat.PAINTED)
        for ((i, c) in listOf(Color(0xFFF6E27A), Color(0xFFF2A7B5), Color(0xFFFFFFFF)).withIndex()) { m.box(fx + 5f + i * 4f, 26f + i % 2 * 3f, z + 1.5f, fx + 8.4f + i * 4f, 29.6f + i % 2 * 3f, z + 1.6f, c, Mat.PAINTED); m.ball(fx + 6.7f + i * 4f, 29.4f + i % 2 * 3f, z + 1.7f, 0.35f, 0.35f, 0.2f, Color(0xFFB8392F), Mat.PAINTED, 9) }
        solid(20f, z - 8f, 50f, 9f, 27f)
    }
    private fun stove(x: Float, z: Float) { val c = Color(0xFFE9E2D2); m.box(x, 3f, -N, x + 12.8f, 25.6f, z + 0.3f, c, Mat.PAINTED, floor = true); m.box(x + 1.4f, 6.5f, z + 0.3f, x + 11.4f, 17f, z + 0.55f, Color(0xFF2B2623), Mat.PAINTED); m.box(x + 2.2f, 7.4f, z + 0.55f, x + 10.6f, 16f, z + 0.62f, dark(Color(0xFFE0702A), 0.45f), Mat.GLOW); m.box(x + 1.4f, 18.2f, z + 0.4f, x + 11.4f, 18.9f, z + 1.4f, Color(0xFF9DA3A6), Mat.PAINTED, floor = true)
        for (i in 0..4) { m.at(x + 2f + i * 2.2f, z + 0.3f) { m.ball(0f, 22.4f, 0.35f, 0.72f, 0.72f, 0.5f, Color(0xFF2E3336), Mat.PAINTED, 14) } }
        lamps += Lamp(x + 6.4f, 10f, z + 5f, Color(0xFFFF9A4A), 26f)
        m.round(x + 6.4f, z - 7f, 27.4f, 4.4f, 34f, 4.6f, 24, Color(0xFFB8392F), Mat.PAINTED); m.round(x + 6.4f, z - 7f, 34f, 4.8f, 35f, 3.6f, 24, Color(0xFF9A2C24), Mat.PAINTED); m.ball(x + 6.4f, 35.8f, z - 7f, 0.8f, 0.8f, 0.8f, Color(0xFF2B2623), Mat.PAINTED, 12); for (k in 0..2) glow(1f, x + 5f + k * 1.4f, 37f + k, z - 7f, 5f, Color(0xFFEDE8E0)) }

    // ---- what lies about
    private fun rod(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float, c: Color, n: Int = 4) = b.rod(p3(x0, y0, z0), p3(x1, y1, z1), r, r, c, n = n)
    private fun ball(x: Float, y: Float, z: Float, r: Float, c: Color, n: Int = 9) = m.ball(x, y, z, r, r, r, c, Mat.PAINTED, n)
    private fun cup(x: Float, z: Float, yaw: Float) { m.at(x, z, yaw, scale = 0.62f) { b.giantCup(seed) }; solid(x, z, 3.1f, 3.1f, 4.7f, round = true); for (k in 0..2) glow(1f, x - 0.6f + k * 0.6f, 5.2f + k * 0.5f, z, 1.7f, Color(0xFFE8E4DE)) }
    /** Half a biscuit with chocolate in it leans against the other half. */
    private fun biscuit(x: Float, z: Float) { val c = Color(0xFFD6A05A); fun half(from: Float, to: Float) { val n = 16; m.round(0f, 0f, 0f, 2.35f, 0.32f, 2.5f, n, c, Mat.PAINTED, cap = false, from = from, to = to); m.round(0f, 0f, 0.32f, 2.5f, 0.75f, 2.2f, n, pale(c, 0.08f), Mat.PAINTED, from = from, to = to)
            for (e in listOf(from, to)) m.quad(p3(0f, 0f, 0f), p3(sin(e) * 2.4f, 0f, cos(e) * 2.4f), p3(sin(e) * 2.3f, 0.72f, cos(e) * 2.3f), p3(0f, 0.75f, 0f), pale(c, 0.3f), Mat.PAINTED)
            for (i in 0..8) { val a = from + (to - from) * (0.08f + 0.84f * Mesh.hash(i * 3.7f + from)); val r = 0.5f + 1.5f * Mesh.hash(i * 1.9f + from); m.lump(sin(a) * r, 0.76f, cos(a) * r, 0.25f, Color(0xFF4A2A1A), Mat.PAINTED, i, 0.6f, 0.2f) } }
        m.at(x, z, 0.4f) { half(0.5f, 5.3f) }; m.at(x + 2.5f, z + 2f, 2.3f) { half(1.1f, 2.4f) }; solid(x, z, 2.3f, 2.3f, 0.75f, round = true) }
    /** The stub of a birthday candle: the camp fire of small people. */
    private fun candle(x: Float, z: Float) { val pink = Color(0xFFE98FA8); m.round(x, z, 0f, 1.05f, 0.12f, 0.85f, 18, pale(pink, 0.5f), Mat.PAINTED); m.round(x, z, 0.1f, 0.36f, 2.1f, 0.34f, 14, Color(0xFFF7EFE6), Mat.PAINTED)
        for (k in 0..1) for (i in 0..15) { val a = i * 0.45f + k * PI.toFloat(); val c = a + 0.5f; val y = 0.2f + i * 0.115f; m.quad(p3(x + sin(a) * 0.375f, y, z + cos(a) * 0.375f), p3(x + sin(c) * 0.375f, y + 0.115f, z + cos(c) * 0.375f), p3(x + sin(c) * 0.37f, y + 0.4f, z + cos(c) * 0.37f), p3(x + sin(a) * 0.37f, y + 0.28f, z + cos(a) * 0.37f), pink, Mat.PAINTED) }
        for (i in 0..3) { val a = i * 1.7f; m.ball(x + sin(a) * 0.33f, 1.9f - i % 2 * 0.3f, z + cos(a) * 0.33f, 0.1f, 0.26f, 0.1f, Color(0xFFFBF5EC), Mat.PAINTED, 8) }; rod(x, 2.1f, z, x + 0.05f, 2.4f, z, 0.03f, Color(0xFF2B2623)); for (i in 0..1) glow(2f, x, 2.62f + i * 0.12f, z, 0.42f, Color(0xFFFF9A3A)); glow(0f, x, 2.7f, z, 2.6f)
        solid(x, z, 0.55f, 0.55f, 2.2f, round = true); lamps += Lamp(x, 3f, z, Color(0xFFFFB05A), 15f) }
    private fun spool(x: Float, z: Float, c: Color, lying: Boolean = false) { val w = Color(0xFFE2C08E); if (!lying) { m.round(x, z, 0f, 0.95f, 0.22f, 0.95f, 20, w, Mat.PAINTED); for (i in 0..9) m.round(x, z, 0.22f + i * 0.13f, 0.7f, 0.35f + i * 0.13f, 0.7f + i % 2 * 0.03f, 18, dark(c, i % 2 * 0.12f), Mat.PAINTED, cap = false); m.round(x, z, 1.5f, 0.95f, 1.72f, 0.95f, 20, w, Mat.PAINTED); m.round(x, z, 1.72f, 0.2f, 1.725f, 0.2f, 12, Color(0xFF5A4030), Mat.PAINTED); solid(x, z, 0.95f, 0.95f, 1.7f, round = true) }
        else { fun ring(u0: Float, u1: Float, r: Float, col: Color) { for (i in 0..17) { val a = i * 0.349f; val e = a + 0.349f
                fun p(u: Float, t: Float) = p3(x + u, 0.95f + sin(t) * r, z + cos(t) * r)
                m.quad(p(u0, a), p(u1, a), p(u1, e), p(u0, e), col, Mat.PAINTED); m.quad(p(u1, a), p(u0, a), p(u0, e), p(u1, e), col, Mat.PAINTED); m.tri(p(u1, a), p3(x + u1, 0.95f, z), p(u1, e), col, Mat.PAINTED); m.tri(p3(x + u0, 0.95f, z), p(u0, a), p(u0, e), col, Mat.PAINTED) } }
            ring(-0.86f, -0.64f, 0.95f, w); for (i in 0..9) ring(-0.64f + i * 0.128f, -0.512f + i * 0.128f, 0.7f, dark(c, i % 2 * 0.12f)); ring(0.64f, 0.86f, 0.95f, w); solid(x, z, 0.9f, 0.95f, 1.7f); for (i in 0..15) rod(x + 0.5f + i * 0.28f, 0.04f, z + 0.7f + sin(i * 0.8f) * 0.5f, x + 0.78f + i * 0.28f, 0.04f, z + 0.7f + sin((i + 1) * 0.8f) * 0.5f, 0.035f, c) } }
    private fun spoon(x: Float, z: Float) { val c = Color(0xFFC3C9CC); m.ball(x - 2.6f, 0.3f, z, 1.35f, 0.34f, 0.95f, c, Mat.PAINTED, 18); m.ball(x - 2.6f, 0.52f, z, 1.1f, 0.14f, 0.74f, dark(c, 0.25f), Mat.PAINTED, 18); for (i in 0..11) { val t = i / 12f; rod(x - 1.4f + t * 5.6f, 0.35f + sin(t * 3f) * 0.3f, z, x - 1.4f + (t + 1 / 12f) * 5.6f, 0.35f + sin((t + 1 / 12f) * 3f) * 0.3f, z, 0.14f + t * 0.16f, c, 8) }; solid(x, z, 4f, 0.8f, 0.6f) }
    private fun match(x: Float, z: Float, yaw: Float) { m.at(x, z, yaw) { m.box(-1f, 0.03f, -0.07f, 1f, 0.17f, 0.07f, Color(0xFFE8C98E), Mat.PAINTED); m.ball(1.06f, 0.12f, 0f, 0.17f, 0.12f, 0.12f, Color(0xFFB8392F), Mat.PAINTED, 9) } }
    private fun button(x: Float, z: Float, c: Color) { m.round(x, z, 0f, 0.62f, 0.12f, 0.66f, 20, c, Mat.PAINTED); m.round(x, z, 0.12f, 0.66f, 0.2f, 0.5f, 20, pale(c, 0.15f), Mat.PAINTED); for (i in 0..3) { val a = 0.785f + i * 1.571f; m.disc(x + sin(a) * 0.2f, z + cos(a) * 0.2f, 0.206f, 0.09f, 0.09f, dark(c, 0.6f), Mat.PAINTED, 10) } }
    private fun marble(x: Float, z: Float, c: Color) { ball(x, 0.75f, z, 0.75f, pale(c, 0.25f), 18); for (i in 0..12) { val a = i * 0.42f; ball(x + sin(a) * 0.5f, 0.75f + (i - 6) * 0.09f, z + cos(a) * 0.5f, 0.27f, c, 8) }; solid(x, z, 0.7f, 0.7f, 1.4f, round = true) }

    // ---- the garden
    private fun garden() {
        val earth = Color(0xFF7A5C3E); val n = 72; val rings = List(12) { it * 2f } + listOf(26f, 31f, 38f, 47f, 60f, 80f, 110f)
        fun p(r: Float, i: Int): FloatArray { val a = Mesh.TAU * i / n; val x = sin(a) * r; val z = cos(a) * r; return p3(x, if (r > R) (r - R) * 0.05f * (1f + sin(x * 0.4f) * cos(z * 0.35f)) else 0f, z) }
        for (k in 0 until rings.size - 1) for (i in 0 until n) { val c = lerp(earth, land.near, (rings[k] / 34f).coerceAtMost(1f)); m.tri(p(rings[k], i), p(rings[k + 1], i), p(rings[k + 1], i + 1), c, if (rings[k] < 24f) Mat.SAND else Mat.GRASS); if (k > 0) m.tri(p(rings[k], i), p(rings[k + 1], i + 1), p(rings[k], i + 1), c, if (rings[k] < 24f) Mat.SAND else Mat.GRASS) }
        for ((x, z) in listOf(-2.6f to -2.2f, 2.6f to 0.6f, -1.1f to -4.6f, 1.6f to -5.6f, 4.9f to -1.4f, -4.6f to 0.4f, 0.4f to -8.4f, -7.6f to 0.6f)) seat(x, z)
        toadstool(-5.4f, -5.6f, 4.6f, 2.5f); toadstool(-8.2f, -3.2f, 2.6f, 1.4f); toadstool(-6.9f, -8.6f, 1.7f, 0.95f); pot(12.5f, -13f); daisy(4.6f, -9.4f, 9f, 0); daisy(8.8f, -3.8f, 7f, 1); daisy(-11.2f, 3.6f, 8f, 2); daisy(-2.2f, -13f, 10.5f, 3); clock(6.8f, 5.6f, 6.4f); strawberry(9.6f, 1.4f); strawberry(11.2f, 2.6f)
        snail(-3.4f, 3.4f, 0.8f); ladybird(3.1f, -3.6f, -0.5f); ladybird(-1.9f, -6.8f, 2.1f)
        for (i in 0..17) { val a = i * 2.4f; val r = 4f + i * 0.65f; val x = sin(a) * r; val z = cos(a) * r; if (abs(x) < 2.4f && z > 2f || !free(Offset(x, z), 0.9f) || spots.any { hypot(it.at.x - x, it.at.y - z) < 1.7f }) continue; val s = 0.35f + Mesh.hash(i * 3.1f) * 0.75f; m.lump(x, s * 0.35f, z, s, lerp(Color(0xFFA8A296), Color(0xFF8A7768), Mesh.hash(i * 5.1f)), Mat.PAINTED, i, 0.65f, 0.1f); solid(x, z, s * 0.85f, s * 0.85f, s, round = true) }
        // Grass like a wood; you walk between the stalks.
        for (i in 180 until 900) { val a = Mesh.hash(i * 1.31f) * Mesh.TAU; val r = 5f + Mesh.hash(i * 2.17f) * (if (i < 300) 11f else 40f); val x = sin(a) * r; val z = cos(a) * r; if (abs(x) < 2.6f && z > -4f && z < 30f || hypot(x, z + 2f) < 6.2f || !free(Offset(x, z), 0.5f)) continue; blade(x, z, 4.5f + Mesh.hash(i * 3.9f) * 6.5f + (if (r > 22f) 3f else 0f), 0.16f + Mesh.hash(i * 4.7f) * 0.2f, i) }
        for (i in 0..16) { val x = -64f + i * 8f; val c = dark(Color(0xFFB58A5C), Mesh.hash(i * 2.7f) * 0.2f); val h = 44f + Mesh.hash(i * 1.3f) * 2f; m.box(x, 0f, -57f, x + 7.4f, h, -55.6f, c, Mat.FAR); m.tri(p3(x, h, -55.6f), p3(x + 7.4f, h, -55.6f), p3(x + 3.7f, h + 4.5f, -55.6f), c, Mat.FAR) }; for (y in listOf(10f, 32f)) m.box(-64f, y, -55.6f, 72f, y + 4f, -54.6f, Color(0xFF8E6A44), Mat.FAR, floor = true)
        mountains(m, land.far)
        for (i in 0..13) { val a = i * 2.4f; glow(0f, sin(a) * (4f + i), 1.6f + i % 4 * 1.1f, cos(a) * (4f + i) - 3f, 0.7f, Color(0xFFD9F27A)) }; lamps += Lamp(-6.2f, 2.6f, -4f, Color(0xFFD9F27A), 13f); lamps += Lamp(4f, 3f, -7f, Color(0xFFD9F27A), 12f)
        beasts += beast(Animals.Kind.CAT, -8f, -27f, 0.3f, 25f, Color(0xFFD08A48)); beasts += beast(Animals.Kind.RAT, 7.6f, -8.2f, -1f, 2.4f, Color(0xFF9A8E84))
    }
    private fun blade(x: Float, z: Float, h: Float, w: Float, i: Int) { val a = i * 2.1f; val lean = h * (0.18f + 0.28f * Mesh.hash(i * 6.1f)); val dx = sin(a); val dz = cos(a); val c = lerp(land.tuft, land.leafLight, Mesh.hash(i * 7.3f)); val n = if (hypot(x, z) < 20f) 5 else 3
        fun p(t: Float, q: Float): FloatArray { val s = w * (1f - t * t * 0.96f) * q; return p3(x + dx * lean * t * t + dz * s, h * (t - 0.12f * t * t), z + dz * lean * t * t - dx * s) }
        for (k in 0 until n) { val t = k.toFloat() / n; val e = (k + 1f) / n; val col = lerp(dark(c, 0.35f), pale(c, 0.1f), t); for ((l, r) in listOf(-1f to 0f, 0f to 1f)) { val g = if (l < 0f) col else dark(col, 0.12f); m.quad(p(t, l), p(t, r), p(e, r), p(e, l), g, Mat.PAINTED); m.quad(p(t, r), p(t, l), p(e, l), p(e, r), g, Mat.PAINTED) } }
        if (abs(x) < R && abs(z) < R) solid(x, z, 0.16f, 0.16f, 2f, round = true) }
    private fun toadstool(x: Float, z: Float, h: Float, r: Float) { val red = Color(0xFFC23A2E); m.round(x, z, 0f, r * 0.34f, h * 0.75f, r * 0.22f, 16, Color(0xFFF1E7D6), Mat.PAINTED); m.round(x, z, h * 0.52f, r * 0.42f, h * 0.58f, r * 0.24f, 16, Color(0xFFE6D8C2), Mat.PAINTED); m.round(x, z, h * 0.72f, r * 0.24f, h * 0.76f, r * 0.98f, 24, Color(0xFFE9DAC4), Mat.PAINTED, cap = false); m.ball(x, h * 0.74f, z, r, h * 0.36f, r, red, Mat.PAINTED, 26, low = 0.5f)
        for (i in 0..15) { val u = 0.12f + 0.82f * Mesh.hash(i * 3.3f + r); val a = i * 2.4f; val s = sin(u * 1.45f); m.ball(x + sin(a) * r * s, h * 0.74f + cos(u * 1.45f) * h * 0.36f, z + cos(a) * r * s, r * 0.11f, r * 0.06f, r * 0.11f, Color(0xFFF8F1E4), Mat.PAINTED, 9) }; solid(x, z, r * 0.36f, r * 0.36f, h, round = true); crowns += floatArrayOf(x, z, r) }
    private fun daisy(x: Float, z: Float, h: Float, i: Int) { val g = land.tuft; val dx = sin(i * 2f) * 0.8f; rod(x, 0f, z, x + dx * 0.4f, h * 0.55f, z, 0.17f, g, 8); rod(x + dx * 0.4f, h * 0.55f, z, x + dx, h, z + 0.5f, 0.14f, g, 8); val cx = x + dx; val cz = z + 0.5f
        for (k in 0..15) { val a = k * 0.3927f; for (q in 0..1) { val w = 0.3f; fun p(r: Float, s: Float, y: Float) = p3(cx + sin(a) * r + cos(a) * s, h + y, cz + cos(a) * r - sin(a) * s)
            val y = if (k % 2 == 0) 0f else 0.06f; val c = Color(0xFFFBF7F0); val t = listOf(p(0.4f, -w * 0.6f, y), p(0.4f, w * 0.6f, y), p(1.5f, w, y + 0.22f), p(2f, 0f, y + 0.1f), p(1.5f, -w, y + 0.22f)); if (q == 0) { m.quad(t[0], t[1], t[2], t[4], c, Mat.PAINTED); m.tri(t[4], t[2], t[3], c, Mat.PAINTED) } else { m.quad(t[1], t[0], t[4], t[2], Color(0xFFE9CFD6), Mat.PAINTED); m.tri(t[2], t[4], t[3], Color(0xFFE9A9BC), Mat.PAINTED) } } }
        m.ball(cx, h + 0.1f, cz, 0.62f, 0.36f, 0.62f, Color(0xFFF0B93A), Mat.PAINTED, 16); for (k in 0..3) { val a = k * 1.571f + 0.5f; for (j in 0..3) { val t = j / 4f; val e = (j + 1) / 4f; fun p(u: Float, s: Float) = p3(x + sin(a) * u * 3f + cos(a) * s * 0.55f * sin(u * 2.9f + 0.15f), 0.1f + sin(u * 2.6f) * 0.9f, z + cos(a) * u * 3f - sin(a) * s * 0.55f * sin(u * 2.9f + 0.15f))
            m.quad(p(t, -1f), p(t, 1f), p(e, 1f), p(e, -1f), land.leafLight, Mat.PAINTED); m.quad(p(t, 1f), p(t, -1f), p(e, -1f), p(e, 1f), dark(land.leafLight, 0.25f), Mat.PAINTED) } }; solid(x, z, 0.25f, 0.25f, h, round = true) }
    /** A dandelion that has only to be blown at. */
    private fun clock(x: Float, z: Float, h: Float) { rod(x, 0f, z, x + 0.2f, h, z, 0.13f, land.tuft, 8); ball(x + 0.2f, h, z, 0.24f, Color(0xFF8A7A58)); for (i in 0..69) { val v = 1f - 2f * (i + 0.5f) / 70; val a = i * 2.39996f; val q = kotlin.math.sqrt(1f - v * v); val dx = sin(a) * q; val dz = cos(a) * q; val e = 1.45f; val cx = x + 0.2f; rod(cx + dx * 0.2f, h + v * 0.2f, z + dz * 0.2f, cx + dx * e, h + v * e, z + dz * e, 0.012f, Color(0xFFE4DECE), 3)
            for (k in 0..4) { val t = k * 1.2566f; rod(cx + dx * e, h + v * e, z + dz * e, cx + dx * (e + 0.16f) + cos(t) * 0.24f * abs(dz).coerceAtLeast(0.4f), h + v * (e + 0.16f) + sin(t) * 0.24f, z + dz * (e + 0.16f) + sin(t + 1f) * 0.24f * abs(dx), 0.01f, Color(0xFFF9F6EE), 3) } }; solid(x, z, 0.2f, 0.2f, h, round = true) }
    private fun strawberry(x: Float, z: Float) { val c = Color(0xFFCF2F33); m.ball(x, 0.95f, z, 0.95f, 1.05f, 0.95f, c, Mat.PAINTED, 20); for (i in 0..39) { val v = 0.85f - 1.6f * (i + 0.5f) / 40; val a = i * 2.39996f; val q = kotlin.math.sqrt(1f - v * v); m.ball(x + sin(a) * q * 0.95f, 0.95f + v * 1.05f, z + cos(a) * q * 0.95f, 0.045f, 0.07f, 0.045f, Color(0xFFF2D27A), Mat.PAINTED, 5) }; for (k in 0..5) { val a = k * 1.047f; m.tri(p3(x, 2.05f, z), p3(x + sin(a) * 0.8f, 1.78f, z + cos(a) * 0.8f), p3(x + sin(a + 0.9f) * 0.35f, 1.98f, z + cos(a + 0.9f) * 0.35f), land.tuft, Mat.PAINTED) }; solid(x, z, 0.85f, 0.85f, 1.9f, round = true) }
    private fun snail(x: Float, z: Float, yaw: Float) { val c = Color(0xFFC79A6B); m.at(x, z, yaw) { for (i in 0..11) { val t = i / 11f; ball(0f, 0.18f + (if (t > 0.8f) (t - 0.8f) * 2.2f else 0f), -1f + t * 2.1f, 0.12f + 0.24f * sin(t * 2.6f + 0.3f), 0.22f, 0.24f, c, Mat.PAINTED, 10) }; for (i in 0..26) { val a = i * 0.42f; val r = 0.85f * (1f - i / 30f); ball(0f - i * 0.004f, 0.98f + sin(a) * r * 0.62f, -0.2f + cos(a) * r * 0.62f, 0.42f * (1f - i / 48f), 0.36f * (1f - i / 40f), 0.36f * (1f - i / 40f), if (i % 3 == 0) Color(0xFF7E4E2C) else Color(0xFFB0723E), Mat.PAINTED, 10) }
            for (q in listOf(-1f, 1f)) { round(q * 0.13f, 1.05f, 0.6f, 0.045f, 1.25f, 0.03f, 6, c, Mat.PAINTED); ball(q * 0.13f, 1.29f, 1.05f, 0.075f, 0.075f, 0.075f, Color(0xFF2B2320), Mat.PAINTED, 8) } }; solid(x, z, 0.8f, 0.8f, 1.7f, round = true) }
    private fun ladybird(x: Float, z: Float, yaw: Float) { m.at(x, z, yaw) { ball(0f, 0.12f, 0f, 0.48f, 0.46f, 0.6f, Color(0xFFCC2F2A), Mat.PAINTED, 16, low = 0.42f); ball(0f, 0.2f, 0.55f, 0.27f, 0.24f, 0.22f, Color(0xFF221E1E), Mat.PAINTED, 10); box(-0.012f, 0.3f, -0.45f, 0.012f, 0.587f, 0.3f, Color(0xFF221E1E), Mat.PAINTED); for ((a, e) in listOf(0.22f to 0.2f, 0.25f to -0.2f, 0.12f to -0.42f)) for (q in listOf(-1f, 1f)) { val y = 0.12f + 0.46f * kotlin.math.sqrt((1f - (a / 0.48f) * (a / 0.48f) - (e / 0.6f) * (e / 0.6f)).coerceAtLeast(0f)); ball(q * a, y, e, 0.085f, 0.035f, 0.085f, Color(0xFF221E1E), Mat.PAINTED, 8) }; for (q in listOf(-1f, 1f)) { ball(q * 0.12f, 0.3f, 0.7f, 0.055f, 0.055f, 0.05f, Color(0xFFF7F0E6), Mat.PAINTED, 7); for (k in -1..1) box(q * 0.5f - 0.14f, 0f, k * 0.3f - 0.03f, q * 0.5f + 0.14f, 0.1f, k * 0.3f + 0.03f, Color(0xFF221E1E), Mat.PAINTED) } }; solid(x, z, 0.6f, 0.6f, 0.6f, round = true) }
    private fun pot(x: Float, z: Float) { val c = Color(0xFFC4714A); m.round(x, z, 0f, 5.2f, 10f, 7f, 28, c, Mat.PAINTED, cap = false); m.round(x, z, 9.4f, 7.7f, 12f, 7.9f, 28, pale(c, 0.08f), Mat.PAINTED, cap = false); m.disc(x, z, 11.2f, 7.8f, 7.8f, Color(0xFF4A3628), Mat.PAINTED); for (i in 0..13) { val a = i * 2.4f; val r = 1f + i * 0.42f; val h = 17f + i % 4 * 2f; rod(x + sin(a) * r, 11f, z + cos(a) * r, x + sin(a) * r * 1.5f, h, z + cos(a) * r * 1.5f, 0.2f, land.tuft, 6); for (k in 0..5) { val e = k * 1.047f; m.ball(x + sin(a) * r * 1.5f + sin(e) * 0.95f, h, z + cos(a) * r * 1.5f + cos(e) * 0.95f, 0.75f, 0.3f, 0.75f, listOf(Color(0xFFD0568C), Color(0xFFE8705F), Color(0xFF8A55C2))[i % 3], Mat.PAINTED, 9) }; ball(x + sin(a) * r * 1.5f, h + 0.15f, z + cos(a) * r * 1.5f, 0.5f, Color(0xFFF3C24F)) }; solid(x, z, 5.4f, 5.4f, 12f, round = true) }

    companion object { const val R = 14.5f; private const val W = 17.5f; private const val N = 56f; private const val H = 74f; private val WARM = Color(0xFFFFC27A); private val SUGAR = Color(0xFFF7F4EE) }
}
