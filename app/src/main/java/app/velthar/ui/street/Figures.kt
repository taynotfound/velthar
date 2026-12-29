package app.velthar.ui.street

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The people themselves: models built by hand (KayKit Adventurers by Kay Lousberg, CC0), cut into bodies, heads, beards, headwear
 * and cloaks that all fit each other, with one skeleton and the clips that move it. The file comes from tools/figures/build.py.
 * No Android in here.
 */
internal object Figures {
    /** One model unit in metres, before how tall somebody is. */
    const val SIZE = 0.8f
    /** Bones the shader knows: the skeleton, and six more for eyes, brows (left, right), what is inside the mouth, the head for hats, and the corners of the mouth. */
    const val REAL = 23; const val BONES = 29; private const val CORNERS = 28; private const val EYES = 23; private const val BROW_L = 24; private const val BROW_R = 25; private const val MOUTH = 26
    private const val HIPS = 1; private const val SPINE = 2; private const val CHEST = 3; private const val ARM_L = 4; private const val FORE_L = 5; private const val ARM_R = 9; private const val FORE_R = 10; private const val HEAD = 14
    /** Where the head's own things sit, in the model at rest. */
    private const val EYE_Y = 1.608f; private const val BROW_Y = 1.745f; private const val BROW_X = 0.205f

    private class Clip(val name: String, val end: Float, val frames: Int, val turns: ShortArray, val movers: ByteArray, val moves: FloatArray)
    private class Part(val name: String, val pos: ShortArray, val nor: ByteArray, val col: ByteArray, val stuff: ByteArray, val bones: ByteArray, val weights: ByteArray, val index: ShortArray)
    private val parent = IntArray(REAL); private val restT = FloatArray(REAL * 3); private val restR = FloatArray(REAL * 4); private val inverse = Array(REAL) { FloatArray(16) }
    private val clips = ArrayList<Clip>(); private val parts = ArrayList<Part>()
    init {
        val b = ByteBuffer.wrap(Figures::class.java.getResourceAsStream("/figures.bin")!!.use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
        fun text() = ByteArray(b.get().toInt() and 0xFF).also { b.get(it) }.decodeToString()
        fun bytes(n: Int) = ByteArray(n).also { b.get(it) }
        fun shorts(n: Int) = ShortArray(n).also { b.asShortBuffer().get(it); b.position(b.position() + n * 2) }
        fun floats(n: Int) = FloatArray(n).also { b.asFloatBuffer().get(it); b.position(b.position() + n * 4) }
        check(bytes(4).decodeToString() == "FIG1"); check(b.get().toInt() == REAL)
        for (k in 0 until REAL) { text(); parent[k] = b.get().toInt(); floats(3).copyInto(restT, k * 3); floats(4).copyInto(restR, k * 4); inverse[k] = floats(16) }
        repeat(b.get().toInt()) { val name = text(); val end = b.float; val n = b.short.toInt(); val movers = bytes(b.get().toInt()); clips += Clip(name, end, n, shorts(n * REAL * 4), movers, floats(n * movers.size * 3)) }
        repeat(b.get().toInt()) { val name = text(); val n = b.short.toInt() and 0xFFFF; val i = b.int; parts += Part(name, shorts(n * 3), bytes(n * 3), bytes(n * 3), bytes(n), bytes(n * 3), bytes(n * 2), shorts(i)) }
    }
    val COUNT = parts.size; val names = parts.map { it.name }
    fun part(name: String) = names.indexOf(name).also { require(it >= 0) { name } }

    /** The part as the renderer wants it. Bones and their weights lie where other meshes keep their part numbers. */
    fun mesh(i: Int): FloatArray { val p = parts[i]; val s = Mesh.STRIDE; val out = FloatArray(p.stuff.size * s); var o = 0; val fine = p.name == "rogue:eyes" || p.name == "mage:eyes"; val head = p.name.endsWith(":head") && !p.name.startsWith("barbarian") && !p.name.startsWith("engineer")   // no beard moves   // the brows women get are not as heavy
        for (k in p.stuff.indices) { val m = p.stuff[k].toInt()
            for (a in 0..2) { out[o + a] = p.pos[k * 3 + a] / 8192f; if (a == 1 && m == 6 && fine) out[o + 1] = BROW_Y + (out[o + 1] - BROW_Y) * 0.55f; out[o + 3 + a] = p.nor[k * 3 + a] / 127f; val c = (p.col[k * 3 + a].toInt() and 0xFF) / 255f; out[o + 6 + a] = if (m in 1..4 || m == 6) c / 0.6f * DYED[a] else c }
            val j = when (m) { 5 -> EYES; 6 -> if (p.pos[k * 3] > 0) BROW_L else BROW_R; else -> if (head && kotlin.math.abs(out[o]) in 0.085f..0.156f && out[o + 1] in 1.383f..1.456f && out[o + 2] > 0.395f && p.bones[k * 3].toInt() == HEAD) CORNERS else p.bones[k * 3].toInt() }; val own = m == 5 || m == 6 || j == CORNERS
            out[o + 9] = j + if (own) 0f else 32f * p.bones[k * 3 + 1] + 1024f * p.bones[k * 3 + 2]
            out[o + 10] = if (own) 255f else (p.weights[k * 2].toInt() and 0xFF) + 256f * (p.weights[k * 2 + 1].toInt() and 0xFF)
            out[o + 11] = when (m) { 1 -> Mat.CLOTH; 2, 6 -> Mat.HAIR; 3 -> Mat.SKIN; 4 -> Mat.CLOTH_DARK; else -> 0f }; o += s }
        return out }
    /** The triangles of [mesh]. */
    fun index(i: Int): ShortArray = parts[i].index
    private val DYED = floatArrayOf(0.922f, 0.867f, 0.753f)
    /** What is seen of an open mouth: a dark hollow just before the lips. One mesh for everybody. */
    val mouth: FloatArray by lazy { val out = ArrayList<Float>(); val n = 14; fun put(x: Float, y: Float, z: Float, c: FloatArray) { out += listOf(x, y, z, 0f, 0f, 1f, c[0], c[1], c[2], MOUTH.toFloat(), 255f, 0f) }
        val inside = floatArrayOf(0.30f, 0.09f, 0.08f); val tongue = floatArrayOf(0.72f, 0.30f, 0.28f)
        fun disc(cx: Float, cy: Float, rx: Float, ry: Float, z: Float, c: FloatArray) { for (i in 0 until n) { val a = i * Mesh.TAU / n; val b = (i + 1) * Mesh.TAU / n; put(cx, cy, z + 0.006f, c); put(cx + cos(a) * rx, cy + sin(a) * ry, z, c); put(cx + cos(b) * rx, cy + sin(b) * ry, z, c) } }
        disc(0f, MOUTH_Y, 0.062f, 0.05f, 0.468f, inside); disc(0f, MOUTH_Y - 0.026f, 0.036f, 0.02f, 0.472f, tongue); out.toFloatArray() }
    private const val MOUTH_Y = 1.385f

    // ---- moving
    /** Everything that decides how a body stands in this moment. */
    class Move(val time: Float, val phase: Float, val stride: Float, val act: Act, val into: Float, val mien: Mien, val felt: Float, val speaks: Boolean, val seed: Float, /** Who is close to them ([Act.close]): 1 at their left, -1 at their right; 2 when the arm round the other is theirs. */ val side: Float = 0f, /** How much taller the other one is. */ val rise: Float = 0f)

    private val local = FloatArray(REAL * 4); private val shift = FloatArray(REAL * 3); private val a4 = FloatArray(4); private val world = Array(REAL) { FloatArray(16) }; private val turn = Array(REAL) { FloatArray(4) }
    private fun clip(name: String) = clips.first { it.name == name }
    private val IDLE = clip("Idle_A"); private val REST = clip("Idle_B"); private val WALK = clip("Walking_A"); private val RUN = clip("Running_A"); private val SIT = clip("Sit_Chair_Idle"); private val WAVE = clip("Waving"); private val CHEER = clip("Cheering"); private val PICK = clip("PickUp")

    /** Mixes [c] at [t] seconds into what is there; [k] 1 takes it over. */
    private fun mix(c: Clip, t: Float, k: Float) {
        if (k <= 0.001f) return; val f = ((t / c.end) % 1f + 1f) % 1f * (c.frames - 1); val i = f.toInt().coerceIn(0, c.frames - 2); val u = f - i
        for (j in 0 until REAL) { val p = (i * REAL + j) * 4; val q = p + REAL * 4; for (a in 0..3) a4[a] = (c.turns[p + a] * (1 - u) + c.turns[q + a] * u) / 32767f; blend(local, j * 4, a4, k) }
        for (j in 0 until REAL) { val m = c.movers.indexOf(j.toByte()); for (a in 0..2) { val v = if (m < 0) restT[j * 3 + a] else c.moves[(i * c.movers.size + m) * 3 + a].let { it + (c.moves[((i + 1) * c.movers.size + m) * 3 + a] - it) * u }; shift[j * 3 + a] += (v - shift[j * 3 + a]) * k } }
    }
    private fun blend(to: FloatArray, o: Int, q: FloatArray, k: Float) { var d = 0f; for (a in 0..3) d += to[o + a] * q[a]; val s = if (d < 0) -k else k; var l = 0f; for (a in 0..3) { to[o + a] = to[o + a] * (1 - k) + q[a] * s; l += to[o + a] * to[o + a] }; l = sqrt(l); if (l < 1e-5f) q.copyInto(to, o) else for (a in 0..3) to[o + a] /= l }
    private fun times(a: FloatArray, b: FloatArray) = floatArrayOf(a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1], a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0], a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3], a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2])
    private fun back(q: FloatArray) = floatArrayOf(-q[0], -q[1], -q[2], q[3])
    private fun turned(q: FloatArray, v: FloatArray): FloatArray { val r = times(times(q, floatArrayOf(v[0], v[1], v[2], 0f)), back(q)); return floatArrayOf(r[0], r[1], r[2]) }
    private fun about(x: Float, y: Float, z: Float, a: Float) = sin(a / 2).let { floatArrayOf(x * it, y * it, z * it, cos(a / 2)) }
    /** The shortest turn from one direction to another. */
    private fun arc(u: FloatArray, v: FloatArray): FloatArray { val d = u[0] * v[0] + u[1] * v[1] + u[2] * v[2]; if (d < -0.999f) return floatArrayOf(1f, 0f, 0f, 0f); val q = floatArrayOf(u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0], 1 + d); val l = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]); return FloatArray(4) { q[it] / l } }
    private fun unit(x: Float, y: Float, z: Float): FloatArray { val l = sqrt(x * x + y * y + z * z); return floatArrayOf(x / l, y / l, z / l) }
    private fun ease(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    /** The bones for one moment, each as three rows of four, ready for the shader. */
    @Synchronized fun bones(m: Move): FloatArray {
        val t = m.time + m.seed * 3.7f; restR.copyInto(local); restT.copyInto(shift)
        mix(IDLE, t, 1f); mix(REST, t * 0.9f, 0.5f + 0.5f * sin(t * 0.13f)); val k = m.into
        when (m.act) { Act.SIT -> mix(SIT, t, k); Act.WAVE -> { val was = local.copyOf(); mix(WAVE, t, k); for (j in intArrayOf(SPINE, CHEST, HEAD)) { val q = was.copyOfRange(j * 4, j * 4 + 4); blend(local, j * 4, q, 0.7f) } }; Act.LAUGH -> mix(CHEER, t * 0.8f, 0.25f * k); else -> {} }
        val going = ease(0f, 0.3f, m.stride); if (going > 0f) { val c = m.phase * 0.2f; mix(WALK, c * WALK.end, going); mix(RUN, c * RUN.end, ease(0.62f, 0.95f, m.stride)) }
        // What no clip has: where the arms point. x to their left, y up, z ahead; for the left arm, the right one mirrors it.
        val aim = arrayOfNulls<FloatArray>(REAL); val still = k * (1 - going)
        fun arm(q: Float, up: FloatArray, fore: FloatArray) { aim[if (q > 0) ARM_L else ARM_R] = unit(up[0] * q, up[1], up[2]); aim[if (q > 0) FORE_L else FORE_R] = unit(fore[0] * q, fore[1], fore[2]) }
        fun v(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z)
        var nod = 0f; var shake = 0f; var tilt = 0f; var bow = 0f; val s = m.time
        when (m.act) {
            Act.LEAN -> { for (q in SIDES) arm(q, v(0.45f, -0.6f, 0.75f), v(-0.25f, 0.05f, 1f)); bow = 0.12f }
            Act.CROSSED -> { arm(1f, v(0.55f, -0.75f, 0.55f), v(-1f, 0.12f, 0.55f)); arm(-1f, v(0.55f, -0.75f, 0.5f), v(-1f, 0.3f, 0.7f)); bow = -0.03f }
            Act.TALK -> { val w = sin(t * 2.1f); val z = sin(t * 1.3f + 1f); arm(-1f, v(0.6f, -0.7f, 0.45f + 0.12f * w), v(0.1f + 0.3f * z, 0.35f + 0.4f * w, 0.9f)); if (z > -0.2f) arm(1f, v(0.65f, -0.75f, 0.3f), v(0.25f - 0.2f * w, 0.1f - 0.3f * w, 0.9f)); nod = 0.05f * sin(t * 2.6f) }
            Act.WARM -> { for (q in SIDES) arm(q, v(0.4f, -0.6f, 0.75f), v(-0.15f, 0.1f + 0.05f * sin(t * 1.2f + q), 1f)); bow = 0.08f }
            Act.HIPS -> { for (q in SIDES) arm(q, v(1f, -0.45f, -0.25f), v(-0.35f, -0.8f, 0.5f)); bow = -0.05f }
            Act.NOD -> nod = 0.10f + 0.2f * sin(s * 8.5f)
            Act.SHAKE -> shake = 0.34f * sin(s * 8f)
            Act.LAUGH -> { nod = -0.2f + 0.06f * sin(s * 13f); bow = 0.04f + 0.035f * sin(s * 13f) }
            Act.BOW -> { bow = 0.55f; nod = 0.2f; arm(-1f, v(0.3f, -0.6f, 0.7f), v(-1f, 0.1f, 0.4f)); arm(1f, v(0.75f, -0.5f, -0.5f), v(0.5f, -0.4f, -0.6f)) }
            Act.POINT -> arm(-1f, v(0.25f, 0.05f, 1f), v(0.05f, 0.12f, 1f))
            Act.SHRUG -> { for (q in SIDES) arm(q, v(0.8f, -0.5f, 0.2f), v(0.75f, 0.45f + 0.08f * sin(s * 3f), 0.5f)); tilt = 0.12f }
            Act.STROKE -> { bow = 0.62f; nod = -0.12f; arm(-1f, v(0.2f, -0.75f, 0.6f), v(0.1f + 0.14f * sin(s * 4.2f), -0.55f, 0.8f + 0.12f * sin(s * 4.2f + 1f))); arm(1f, v(0.45f, -0.8f, -0.1f), v(0.1f, -0.7f, 0.5f)) }
            Act.THINK -> { arm(-1f, v(0.35f, -0.35f, 0.8f), v(-0.5f, 1f, 0.35f)); arm(1f, v(0.5f, -0.8f, 0.5f), v(-1f, 0.2f, 0.6f)); nod = 0.07f; tilt = 0.08f }
            // One arm goes over the other's shoulder and one under; the heads pass each other on the left.
            Act.HUG -> { val h = m.rise; arm(1f, v(0.42f, -0.62f + h, 0.85f), v(-0.55f, 0.12f + h, 0.85f)); arm(-1f, v(0.42f, -0.12f + h, 0.95f), v(-0.62f, 0.08f, 0.8f)); bow = 0.1f + 0.012f * sin(s * 1.5f); tilt = -0.16f; nod = 0.12f }
            Act.CUDDLE -> { val q = if (m.side < 0) -1f else 1f; tilt = -q * (if (abs(m.side) > 1.5f) 0.17f else 0.3f); bow = 0.02f + 0.01f * sin(s * 1.4f); if (abs(m.side) > 1.5f) { arm(q, v(0.95f, -0.12f + m.rise, -0.32f), v(0.75f, -0.25f, 0.5f)); arm(-q, v(0.35f, -0.9f, 0.3f), v(-0.5f, -0.3f, 0.8f)) } else { arm(q, v(0.3f, -0.95f, 0.05f), v(0.1f, -0.8f, 0.5f)); arm(-q, v(0.4f, -0.75f, 0.6f), v(-1f, 0.12f, 0.45f)) } }
            Act.HANDS -> { for (q in SIDES) arm(q, v(0.38f, -0.72f, 0.7f), v(-0.12f, -0.05f + 0.03f * sin(s * 1.6f), 1f)); nod = 0.05f; tilt = 0.05f }
            else -> {}
        }
        val calm = 1 - going; val look = (sin(t * 0.43f) + sin(t * 0.29f + 1.7f)) * 0.16f * calm * (1 - 0.6f * k); val roll = if (m.mien == Mien.SAD) 0.1f * m.felt else 0f
        for (j in 0 until REAL) {
            val up = parent[j]; val base = if (up < 0) ID else turn[up]; var q = local.copyOfRange(j * 4, j * 4 + 4)
            aim[j]?.let { to -> val now = turned(q, UP); val want = turned(back(base), to); val r = times(arc(now, want), q); val mixed = q.copyOf(); blend(mixed, 0, r, still); q = mixed }
            if (j == SPINE && bow != 0f) q = times(about(1f, 0f, 0f, bow * still), q)
            if (j == HEAD) q = times(times(about(0f, 1f, 0f, look + shake * still), times(about(1f, 0f, 0f, nod * still + roll + sin(t * 0.61f) * 0.03f * calm - bow * 0.3f * still), about(0f, 0f, 1f, tilt * still))), q)
            turn[j] = if (up < 0) q else times(base, q); val at = matrix(q, shift[j * 3], shift[j * 3 + 1], shift[j * 3 + 2]); world[j] = if (up < 0) at else M4.mul(world[up], at)
        }
        val out = FloatArray(BONES * 12); fun put(i: Int, b: FloatArray) { for (r in 0..2) for (c in 0..3) out[i * 12 + r * 4 + c] = b[c * 4 + r] }
        for (j in 0 until REAL) put(j, M4.mul(world[j], inverse[j]))
        // The face: eyes that blink, widen or squeeze, brows, and what one sees of a mouth that speaks.
        val head = M4.mul(world[HEAD], inverse[HEAD]); val f = m.felt; val b = (t / 3.7f) % 1f; val shut = (ease(0f, 0.016f, b) - ease(0.022f, 0.045f, b)).let { if ((m.act == Act.HUG || m.act == Act.CUDDLE) && !m.speaks) max(it, k) else it }
        val wide = 1f + f * when (m.mien) { Mien.GLAD -> -0.28f; Mien.SAD -> -0.15f; Mien.CROSS -> -0.18f; Mien.STARTLED -> 0.24f; else -> 0f }
        put(EYES, M4.mul(head, floatArrayOf(1f, 0f, 0f, 0f, 0f, wide * (1 - 0.92f * shut), 0f, 0f, 0f, 0f, 1f, 0f, 0f, EYE_Y * (1 - wide * (1 - 0.92f * shut)), 0f, 1f)))
        val lift = 0.010f + f * when (m.mien) { Mien.GLAD -> 0.022f; Mien.SAD -> 0.012f; Mien.CROSS -> -0.034f; Mien.STARTLED -> 0.055f; else -> 0f } - 0.02f * shut + if (m.speaks) 0.012f * sin(t * 3.1f) else 0f; val slant = -0.17f + f * when (m.mien) { Mien.GLAD -> -0.09f; Mien.SAD -> -0.34f; Mien.CROSS -> 0.40f; Mien.STARTLED -> -0.10f; else -> 0f }   // the models scowl by themselves
        for (q in SIDES) { val c = cos(slant * q); val n = sin(slant * q); val x = BROW_X * q; put(if (q > 0) BROW_L else BROW_R, M4.mul(head, floatArrayOf(c, n, 0f, 0f, -n, c, 0f, 0f, 0f, 0f, 1f, 0f, x - c * x + n * BROW_Y, BROW_Y - n * x - c * BROW_Y + lift, 0f, 1f))) }
        val open = max(if (m.speaks) (0.35f + 0.65f * sin(s * 10f) * sin(s * 3.7f + m.seed)).coerceIn(0f, 1f) else 0f, if (m.mien == Mien.STARTLED) 0.8f * f else if (m.act == Act.LAUGH) 0.9f * k else 0f)
        val w = if (open < 0.06f) 0f else 1f - 0.2f * open; val h = if (open < 0.06f) 0f else open
        put(MOUTH, M4.mul(head, floatArrayOf(w, 0f, 0f, 0f, 0f, h, 0f, 0f, 0f, 0f, 1f, 0f, 0f, MOUTH_Y * (1 - h), 0f, 1f))); put(27, head)
        // The corners of the mouth: the models sulk by themselves.
        val smile = 0.006f + f * when (m.mien) { Mien.GLAD -> 0.040f; Mien.SAD -> -0.020f; Mien.CROSS -> -0.014f; else -> 0f }; put(CORNERS, M4.mul(head, floatArrayOf(1f + if (m.mien == Mien.GLAD) 0.12f * f else 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, smile, 0f, 1f)))
        return out
    }
    /** Where the head is in the picture of [bones], as a matrix: for things worn on it that are no part of the models. */
    fun head(bones: FloatArray) = FloatArray(16) { val c = it / 4; val r = it % 4; if (r == 3) (if (c == 3) 1f else 0f) else bones[27 * 12 + r * 4 + c] }
    private fun matrix(q: FloatArray, x: Float, y: Float, z: Float): FloatArray { val (a, b, c, d) = q; return floatArrayOf(1 - 2 * (b * b + c * c), 2 * (a * b + c * d), 2 * (a * c - b * d), 0f, 2 * (a * b - c * d), 1 - 2 * (a * a + c * c), 2 * (b * c + a * d), 0f, 2 * (a * c + b * d), 2 * (b * c - a * d), 1 - 2 * (a * a + b * b), 0f, x, y, z, 1f) }
    private val SIDES = floatArrayOf(1f, -1f); private val UP = floatArrayOf(0f, 1f, 0f); private val ID = floatArrayOf(0f, 0f, 0f, 1f)
}
