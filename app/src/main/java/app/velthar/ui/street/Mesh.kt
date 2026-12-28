package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The third-person view (CONCEPT.md 4f): shapes. Everything is made of triangles with a colour and a material; the
 * shader draws bricks, tiles, planks and window bars from the material, so there is not a single picture file.
 * Units are metres, y is up, +z is south (towards the viewer on the map).
 */

/** What a surface is made of; the numbers are the same in [Shaders]. */
object Mat {
    const val PLAIN = 0f; const val TILES = 1f; const val PLASTER = 2f; const val STONE = 3f; const val PLANKS = 4f; const val GRASS = 5f; const val COBBLE = 6f
    const val LIT = 7f; const val GLASS = 8f; const val LEAF = 9f; const val WATER = 10f; const val GLOW = 11f; const val ROCK = 12f; const val THATCH = 13f
    const val GOLD = 14f; const val IRON = 15f
    /** A single leaf or twig, uv from -1 to 1. */
    const val TWIG = 16f; const val TIMBER = 17f
    /** An opening to the outside, seen from within. */
    const val OUTSIDE = 18f
    const val CLOTH = 20f; const val HAIR = 21f; const val SKIN = 22f; const val CLOTH_DARK = 23f
    /** Coloured by hand at every corner, no texture over it: what a modeller made. */
    const val PAINTED = 24f
    /** Dunes and shores: plaster in the ripples the wind leaves. */
    const val SAND = 25f
    /** [PAINTED], but it throws no shadow: walls and ceilings far away, with their own light behind them. */
    const val FAR = 26f
}

internal fun dark(c: Color, k: Float = 0.15f) = lerp(c, Color.Black, k)
internal fun pale(c: Color, k: Float = 0.12f) = lerp(c, Color.White, k)

/** Collects triangles. Vertex: position 3, normal 3, colour 3, uv 2 (metres), material 1. */
class Mesh {
    var data = FloatArray(1 shl 16); private set
    var size = 0; private set
    val vertices get() = size / STRIDE
    fun trimmed(): FloatArray = data.copyOf(size)
    /** Everything sorted into [Tiles]; what was collected is let go, for a town is large and a phone is not. */
    fun tiled(): Pair<FloatArray, List<Tile>> = Tiles.of(data, size).also { data = FloatArray(0); size = 0 }

    // Where the next piece goes: moved, turned about the vertical axis, scaled.
    private var ox = 0f; private var oy = 0f; private var oz = 0f; private var co = 1f; private var si = 0f; private var sc = 1f
    fun at(x: Float, z: Float, yaw: Float = 0f, y: Float = 0f, scale: Float = 1f, block: Mesh.() -> Unit) {
        val keep = floatArrayOf(ox, oy, oz, co, si, sc)
        val nx = ox + (co * x + si * z) * sc; val nz = oz + (-si * x + co * z) * sc
        val c2 = cos(yaw); val s2 = sin(yaw)
        ox = nx; oz = nz; oy += y * sc; val c = co * c2 - si * s2; val s = si * c2 + co * s2; co = c; si = s; sc *= scale
        block()
        ox = keep[0]; oy = keep[1]; oz = keep[2]; co = keep[3]; si = keep[4]; sc = keep[5]
    }

    // Gilding, iron and bare timber are known by their colour, so nothing that is built has to say so.
    private var lastColour = Color.Unspecified; private var lastMat = 0f
    private fun known(c: Color): Float { if (c != lastColour) { lastColour = c; lastMat = METALS[c] ?: 0f }; return lastMat }

    private fun put(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, c: Color, u: Float, v: Float, mat0: Float) {
        val mat = if (mat0 == Mat.PLAIN) known(c) else mat0
        if (size + STRIDE > data.size) data = data.copyOf(maxOf(1 shl 16, if (data.size < (1 shl 21)) data.size * 2 else data.size + data.size / 3))
        val d = data; var i = size
        d[i++] = ox + (co * x + si * z) * sc; d[i++] = oy + y * sc; d[i++] = oz + (-si * x + co * z) * sc
        d[i++] = co * nx + si * nz; d[i++] = ny; d[i++] = -si * nx + co * nz
        d[i++] = c.red; d[i++] = c.green; d[i++] = c.blue; d[i++] = u; d[i++] = v; d[i++] = mat
        size = i
    }

    /** One corner as it is, for the sprites. */
    fun raw(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, c: Color, u: Float, v: Float, mat: Float) = put(x, y, z, nx, ny, nz, c, u, v, mat)

    /** A flat triangle, seen from the side where a, b, c run anticlockwise. */
    fun tri(a: FloatArray, b: FloatArray, c: FloatArray, col: Color, mat: Float = 0f, ua: FloatArray = ZERO, ub: FloatArray = ZERO, uc: FloatArray = ZERO) {
        val ax = b[0] - a[0]; val ay = b[1] - a[1]; val az = b[2] - a[2]; val bx = c[0] - a[0]; val by = c[1] - a[1]; val bz = c[2] - a[2]
        var nx = ay * bz - az * by; var ny = az * bx - ax * bz; var nz = ax * by - ay * bx; val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-9f); nx /= l; ny /= l; nz /= l
        put(a[0], a[1], a[2], nx, ny, nz, col, ua[0], ua[1], mat); put(b[0], b[1], b[2], nx, ny, nz, col, ub[0], ub[1], mat); put(c[0], c[1], c[2], nx, ny, nz, col, uc[0], uc[1], mat)
    }
    /** Four corners, anticlockwise from the lower left; [w] × [h]: how large the pattern on it is. */
    fun quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, col: Color, mat: Float = 0f, w: Float = len(a, b), h: Float = len(b, c), u0: Float = 0f, v0: Float = 0f) {
        val p = floatArrayOf(u0, v0); val q = floatArrayOf(u0 + w, v0); val r = floatArrayOf(u0 + w, v0 + h); val s = floatArrayOf(u0, v0 + h)
        tri(a, b, c, col, mat, p, q, r); tri(a, c, d, col, mat, p, r, s)
    }

    fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, c: Color, mat: Float = 0f, top: Color = c, floor: Boolean = false) {
        val a = p3(x0, y0, z1); val b = p3(x1, y0, z1); val e = p3(x1, y1, z1); val f = p3(x0, y1, z1); val g = p3(x0, y0, z0); val h = p3(x1, y0, z0); val i = p3(x1, y1, z0); val j = p3(x0, y1, z0)
        quad(a, b, e, f, c, mat); quad(b, h, i, e, c, mat); quad(h, g, j, i, c, mat); quad(g, a, f, j, c, mat); quad(f, e, i, j, top, mat); if (floor) quad(g, h, b, a, c, mat)
    }
    /** A box about a point on the ground. */
    fun block(x: Float, z: Float, w: Float, d: Float, y0: Float, y1: Float, c: Color, mat: Float = 0f, floor: Boolean = false) = box(x - w / 2, y0, z - d / 2, x + w / 2, y1, z + d / 2, c, mat, floor = floor)

    /** Columns, cones, trunks: [n] sides, smooth round. [from]..[to]: only a part of the way round, in radians. */
    fun round(x: Float, z: Float, y0: Float, r0: Float, y1: Float, r1: Float, n: Int, c: Color, mat: Float = 0f, cap: Boolean = true, from: Float = 0f, to: Float = TAU, part: Float = -1f) {
        val slope = (r0 - r1) / (y1 - y0).let { if (it == 0f) 1e-3f else it }; val k = 1f / sqrt(1f + slope * slope)
        for (i in 0 until n) {
            val a = from + (to - from) * i / n; val b = from + (to - from) * (i + 1) / n
            val sa = sin(a); val ca = cos(a); val sb = sin(b); val cb = cos(b); val ny = slope * k; val rm = maxOf(r0, r1)
            fun p(s: Float, co: Float, r: Float, y: Float, u: Float) = put(x + s * r, y, z + co * r, s * k, ny, co * k, c, if (part >= 0f) part else u, y - y0, mat)
            val ua = a * rm; val ub = b * rm
            p(sa, ca, r0, y0, ua); p(sb, cb, r0, y0, ub); p(sb, cb, r1, y1, ub); p(sa, ca, r0, y0, ua); p(sb, cb, r1, y1, ub); p(sa, ca, r1, y1, ua)
            if (cap && r1 > 0.01f) { val u = floatArrayOf(part.coerceAtLeast(0f), 0f); tri(p3(x, y1, z), p3(x + sa * r1, y1, z + ca * r1), p3(x + sb * r1, y1, z + cb * r1), c, mat, if (part >= 0f) u else floatArrayOf(x, z), if (part >= 0f) u else floatArrayOf(x + sa * r1, z + ca * r1), if (part >= 0f) u else floatArrayOf(x + sb * r1, z + cb * r1)) }
        }
    }

    /** A smooth ball, or a slice of one: rows from [low] to [high] (0 bottom … 1 top). */
    fun ball(x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, c: Color, mat: Float = 0f, n: Int = 12, low: Float = 0f, high: Float = 1f, part: Float = -1f) {
        val rows = n / 2
        for (r in 0 until rows) {
            val p0 = (low + (high - low) * r / rows) * PI.toFloat(); val p1 = (low + (high - low) * (r + 1) / rows) * PI.toFloat()
            for (i in 0 until n) {
                val a = TAU * i / n; val b = TAU * (i + 1) / n
                fun p(t: Float, q: Float) { val nx = sin(t) * sin(q); val ny = -cos(t); val nz = sin(t) * cos(q); put(x + nx * rx, y + ny * ry, z + nz * rz, nx, ny, nz, c, if (part >= 0f) part else a * rx, 0f, mat) }
                p(p0, a); p(p0, b); p(p1, b); p(p0, a); p(p1, b); p(p1, a)
            }
        }
    }

    /** A faceted lump: tree crowns, bushes, rocks. No two seeds are alike. */
    fun lump(x: Float, y: Float, z: Float, r: Float, c: Color, mat: Float, seed: Int, flat: Float = 1f, rough: Float = 0.14f) {
        for (f in ICO.indices step 3) {
            val t = Array(3) { i -> val v = ICO[f + i]; val h = 1f + (hash(v[0] * 7.1f + v[1] * 13.7f + v[2] * 5.3f + seed * 0.731f) - 0.5f) * 2f * rough; p3(x + v[0] * r * h, y + v[1] * r * h * flat, z + v[2] * r * h) }
            val shade = (hash(f * 0.37f + seed) - 0.5f) * 0.12f + ICO[f][1] * 0.1f
            val k = if (shade > 0) pale(c, shade) else dark(c, -shade)
            // Leaves catch the light like one soft crown, stones keep their edges.
            if (mat == Mat.LEAF) for (p in t) { var nx = p[0] - x; var ny = (p[1] - y) / flat + r * 0.25f; var nz = p[2] - z; val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f); nx /= l; ny /= l; nz /= l; put(p[0], p[1], p[2], nx, ny, nz, dark(k, 0.18f), x, z, mat) }
            else tri(t[0], t[1], t[2], k, mat, floatArrayOf(x, z), floatArrayOf(x, z), floatArrayOf(x, z))
        }
    }
    /** [n] bunches of leaves on the skin of a [lump], so that its outline is a tree's and not a stone's. */
    fun twigs(x: Float, y: Float, z: Float, r: Float, c: Color, seed: Int, n: Int, size: Float = 0.3f, flat: Float = 1f) {
        for (i in 0 until n) {
            val h = 1f - 1.75f * (i + 0.5f) / n; val a = i * 2.39996f + seed; val q = sqrt(1f - h * h); val nx = sin(a) * q; val nz = cos(a) * q; val far = r * (0.98f + 0.12f * hash(i * 1.7f + seed))
            val px = x + nx * far; val py = y + h * far * flat; val pz = z + nz * far; val s = size * (0.7f + 0.6f * hash(i * 3.1f + seed)); val t = hash(i * 5.3f + seed) * TAU
            // Two axes across the direction outwards, tilted a little, turned by chance.
            val l = sqrt(nx * nx + nz * nz).coerceAtLeast(1e-3f); val ux = nz / l; val uz = -nx / l; val vx = -h * nx / l; val vz = -h * nz / l; val vy = l; val lean = 0.5f * (hash(i * 2.3f + seed) - 0.3f); val co = cos(t); val si = sin(t)
            fun p(u: Float, v: Float) { val e = (co * u - si * v) * s; val f = (si * u + co * v) * s; put(px + ux * e + vx * f + nx * f * lean, py + vy * f + h * f * lean, pz + uz * e + vz * f + nz * f * lean, nx, h * 0.8f + 0.2f, nz, if (hash(i * 7.7f + seed) > 0.5f) pale(c, 0.1f) else c, u, v, Mat.TWIG) }
            p(-1f, -1f); p(1f, -1f); p(1f, 1f); p(-1f, -1f); p(1f, 1f); p(-1f, 1f)
        }
    }

    /** A flat round place on the ground. */
    fun disc(x: Float, z: Float, y: Float, rx: Float, rz: Float, c: Color, mat: Float, n: Int = 28) {
        for (i in 0 until n) { val a = TAU * i / n; val b = TAU * (i + 1) / n; val p = p3(x + sin(a) * rx, y, z + cos(a) * rz); val q = p3(x + sin(b) * rx, y, z + cos(b) * rz); tri(p3(x, y, z), p, q, c, mat, floatArrayOf(x, z), floatArrayOf(p[0], p[2]), floatArrayOf(q[0], q[2])) }
    }

    companion object {
        const val STRIDE = 12
        private val METALS = buildMap { put(GILT, Mat.GOLD); put(IRON, Mat.IRON); for (w in listOf(OAK, BOARD)) { put(w, Mat.TIMBER); for (k in 4..40) { put(pale(w, k / 100f), Mat.TIMBER); put(dark(w, k / 100f), Mat.TIMBER) } } }
        val TAU = (2 * PI).toFloat()
        private val ZERO = floatArrayOf(0f, 0f)
        fun p3(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z)
        fun len(a: FloatArray, b: FloatArray) = sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]))
        fun hash(x: Float): Float { val s = sin(x * 12.9898f) * 43758.547f; return s - kotlin.math.floor(s) }

        /** An icosahedron, every side split in four: 80 faces, three corners each. */
        private val ICO: List<FloatArray> = run {
            val g = 1.618034f
            fun u(x: Float, y: Float, z: Float): FloatArray { val l = sqrt(x * x + y * y + z * z); return p3(x / l, y / l, z / l) }
            val v = listOf(u(-1f, g, 0f), u(1f, g, 0f), u(-1f, -g, 0f), u(1f, -g, 0f), u(0f, -1f, g), u(0f, 1f, g), u(0f, -1f, -g), u(0f, 1f, -g), u(g, 0f, -1f), u(g, 0f, 1f), u(-g, 0f, -1f), u(-g, 0f, 1f))
            val f = intArrayOf(0, 11, 5, 0, 5, 1, 0, 1, 7, 0, 7, 10, 0, 10, 11, 1, 5, 9, 5, 11, 4, 11, 10, 2, 10, 7, 6, 7, 1, 8, 3, 9, 4, 3, 4, 2, 3, 2, 6, 3, 6, 8, 3, 8, 9, 4, 9, 5, 2, 4, 11, 6, 2, 10, 8, 6, 7, 9, 8, 1)
            fun m(a: FloatArray, b: FloatArray) = u(a[0] + b[0], a[1] + b[1], a[2] + b[2])
            buildList { for (i in f.indices step 3) { val a = v[f[i]]; val b = v[f[i + 1]]; val c = v[f[i + 2]]; val d = m(a, b); val e = m(b, c); val h = m(c, a); addAll(listOf(a, d, h, d, b, e, h, e, c, d, e, h)) } }
        }
    }
}

/** 4×4 matrices, column by column, the way OpenGL wants them. */
object M4 {
    fun mul(a: FloatArray, b: FloatArray) = FloatArray(16) { i -> val c = i / 4; val r = i % 4; var s = 0f; for (k in 0..3) s += a[k * 4 + r] * b[c * 4 + k]; s }
    fun perspective(fovY: Float, aspect: Float, near: Float, far: Float): FloatArray { val f = 1f / kotlin.math.tan(fovY / 2); return floatArrayOf(f / aspect, 0f, 0f, 0f, 0f, f, 0f, 0f, 0f, 0f, (far + near) / (near - far), -1f, 0f, 0f, 2 * far * near / (near - far), 0f) }
    fun ortho(r: Float, near: Float, far: Float) = floatArrayOf(1 / r, 0f, 0f, 0f, 0f, 1 / r, 0f, 0f, 0f, 0f, -2 / (far - near), 0f, 0f, 0f, -(far + near) / (far - near), 1f)
    fun lookAt(ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float): FloatArray {
        var fx = cx - ex; var fy = cy - ey; var fz = cz - ez; val l = sqrt(fx * fx + fy * fy + fz * fz); fx /= l; fy /= l; fz /= l
        var sx = -fz; var sz = fx; val sl = sqrt(sx * sx + sz * sz).coerceAtLeast(1e-5f); sx /= sl; sz /= sl
        val ux = -sz * fy; val uy = sz * fx - sx * fz; val uz = sx * fy
        return floatArrayOf(sx, ux, -fx, 0f, 0f, uy, -fy, 0f, sz, uz, -fz, 0f, -(sx * ex + sz * ez), -(ux * ex + uy * ey + uz * ez), fx * ex + fy * ey + fz * ez, 1f)
    }
    /** Moved to a place, turned by [yaw], scaled; [roll] turns about the piece's own z axis first (a mill's sails). */
    fun place(x: Float, y: Float, z: Float, yaw: Float, s: Float = 1f, roll: Float = 0f): FloatArray {
        val c = cos(yaw); val n = sin(yaw); val cr = cos(roll); val sr = sin(roll)
        return floatArrayOf(c * cr * s, sr * s, -n * cr * s, 0f, -c * sr * s, cr * s, n * sr * s, 0f, n * s, 0f, c * s, 0f, x, y, z, 1f)
    }
    fun apply(m: FloatArray, x: Float, y: Float, z: Float) = FloatArray(4) { m[it] * x + m[4 + it] * y + m[8 + it] * z + m[12 + it] }
}
