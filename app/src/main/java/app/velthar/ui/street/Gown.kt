package app.velthar.ui.street

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** A long gown, which the models have none of: the mage's tunic without its belt and bags, a laced bodice over it and a skirt to the floor that goes with the legs. */
internal object Gown {
    private const val SPINE = 2; private const val CHEST = 3; private const val HIPS = 1; private const val LEG_R = 15; private const val LEG_L = 19; private const val SHIN = 1; private const val KNEE = 0.3f
    /** The triangles of the tunic that are cloth, and its buttons. */
    val bodice: ShortArray by lazy { val i = Figures.part("mage:body"); val m = Figures.mesh(i); val s = Mesh.STRIDE; val t = Figures.index(i); val out = ArrayList<Short>()
        fun at(k: Int) = (t[k].toInt() and 0xFFFF) * s
        for (k in t.indices step 3) { val o = listOf(at(k), at(k + 1), at(k + 2)); val y = o.sumOf { m[it + 1].toDouble() } / 3; val x = o.sumOf { m[it].toDouble() } / 3; val plain = o.all { m[it + 11] == 0f }
            if (plain && y in 0.34..0.93 && !(y > 0.945 && x in -0.07..0.07)) continue; for (q in 0..2) out += t[k + q] }
        out.toShortArray() }
    val mesh: FloatArray by lazy { val out = ArrayList<Float>()
        // height, half width, half depth
        ring(out, 40, arrayOf(floatArrayOf(0.03f, 0.60f, 0.57f), floatArrayOf(0.09f, 0.585f, 0.56f), floatArrayOf(0.24f, 0.53f, 0.51f), floatArrayOf(0.38f, 0.47f, 0.455f), floatArrayOf(0.49f, 0.40f, 0.39f), floatArrayOf(0.555f, 0.345f, 0.345f)), true)
        ring(out, 24, arrayOf(floatArrayOf(0.52f, 0.385f, 0.38f), floatArrayOf(0.565f, 0.388f, 0.384f), floatArrayOf(0.60f, 0.352f, 0.352f), floatArrayOf(0.74f, 0.352f, 0.356f), floatArrayOf(0.86f, 0.365f, 0.362f), floatArrayOf(0.90f, 0.375f, 0.37f), floatArrayOf(0.93f, 0.345f, 0.335f)), false)
        out.toFloatArray() }

    private fun ring(out: ArrayList<Float>, n: Int, rows: Array<FloatArray>, skirt: Boolean) {
        fun point(r: Int, i: Float): FloatArray { val q = rows[r]; val a = i * Mesh.TAU / n; val low = if (skirt) 1f - r / (rows.size - 1f) else 0f; val k = 1f + 0.055f * low * cos(a * 8f); return floatArrayOf(sin(a) * q[1] * k, q[0], cos(a) * q[2] * k) }
        fun normal(r: Int, i: Int): FloatArray { val a = point(r, i - 0.5f); val b = point(r, i + 0.5f); val c = point(max(0, r - 1), i.toFloat()); val d = point(minOf(rows.size - 1, r + 1), i.toFloat()); val u = FloatArray(3) { b[it] - a[it] }; val v = FloatArray(3) { d[it] - c[it] }
            val w = floatArrayOf(u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]); val l = sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2]); return FloatArray(3) { w[it] / l } }
        fun put(r: Int, i: Int, band: Int) { val p = point(r, i.toFloat()); val m = normal(r, i); val a = i * Mesh.TAU / n; val trim = if (skirt) band == 0 else band == 0 || band >= 4; val shade = if (skirt) 0.90f + 0.10f * cos(a * 8f) else 0.9f
            out += p.asList(); out += m.asList(); out += if (trim) listOf(0.86f, 0.70f, 0.36f) else listOf(0.922f * shade, 0.867f * shade, 0.753f * shade)
            if (skirt) { val low = if (p[1] < KNEE) SHIN else 0; val leg = 0.7f * ((0.56f - p[1]) / 0.2f).coerceIn(0f, 1f); val left = 0.5f + 0.5f * (p[0] / 0.6f).coerceIn(-1f, 1f); out += HIPS + 32f * (LEG_L + low) + 1024f * (LEG_R + low);   // below the knee it hangs from the shins, so that it falls over a chair
                val h = ((1f - leg) * 255f).toInt(); out += h + 256f * (leg * left * 255f).toInt() } else { val up = ((p[1] - 0.6f) / 0.5f).coerceIn(0f, 1f); out += SPINE + 32f * CHEST; val k = ((1f - up) * 255f).toInt(); out += k + 256f * (255 - k) }
            out += if (trim) 0f else Mat.CLOTH }
        for (r in 0 until rows.size - 1) for (i in 0 until n) { put(r, i, r); put(r, i + 1, r); put(r + 1, i + 1, r); put(r, i, r); put(r + 1, i + 1, r); put(r + 1, i, r) }
    }
}
