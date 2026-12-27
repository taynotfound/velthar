package app.velthar.ui.street

import kotlin.math.floor
import kotlin.math.sqrt

/** A piece of a [Ground]'s mesh: corners [first] to [first] + [count], all inside a ball. */
class Tile(val first: Int, val count: Int, val x: Float, val y: Float, val z: Float, val r: Float) {
    /** Could any of it be in the picture that [vp] makes? */
    fun seen(vp: FloatArray): Boolean {
        for (axis in 0..2) for (side in 0..1) {
            val s = if (side == 0) 1f else -1f; if (axis == 2 && side == 1) continue            // nothing is too far away
            val a = vp[3] + s * vp[axis]; val b = vp[7] + s * vp[4 + axis]; val c = vp[11] + s * vp[8 + axis]; val d = vp[15] + s * vp[12 + axis]
            if (a * x + b * y + c * z + d < -r * sqrt(a * a + b * b + c * c)) return false
        }
        return true
    }
}

/** Sorts a mesh by place, in squares of [SIDE] metres, so that what lies behind you need not be drawn. */
internal object Tiles {
    private const val SIDE = 14f; private const val WIDE = 64
    fun of(mesh: FloatArray): Pair<FloatArray, List<Tile>> {
        val n = Mesh.STRIDE; val t = n * 3; val all = mesh.size / t; if (all == 0) return mesh to emptyList()
        val cell = IntArray(all) { i -> val o = i * t; val x = (mesh[o] + mesh[o + n] + mesh[o + 2 * n]) / 3; val z = (mesh[o + 2] + mesh[o + n + 2] + mesh[o + 2 * n + 2]) / 3
            (floor(x / SIDE).toInt() + WIDE / 2).coerceIn(0, WIDE - 1) * WIDE + (floor(z / SIDE).toInt() + WIDE / 2).coerceIn(0, WIDE - 1) }
        val start = IntArray(WIDE * WIDE + 1); cell.forEach { start[it + 1]++ }; for (i in 0 until WIDE * WIDE) start[i + 1] += start[i]
        val next = start.copyOf(); val out = FloatArray(mesh.size); for (i in 0 until all) mesh.copyInto(out, next[cell[i]]++ * t, i * t, i * t + t)
        val tiles = (0 until WIDE * WIDE).filter { start[it + 1] > start[it] }.map { k ->
            val lo = FloatArray(3) { Float.MAX_VALUE }; val hi = FloatArray(3) { -Float.MAX_VALUE }
            for (c in start[k] * 3 until start[k + 1] * 3) for (j in 0..2) { val v = out[c * n + j]; if (v < lo[j]) lo[j] = v; if (v > hi[j]) hi[j] = v }
            val a = hi[0] - lo[0]; val b = hi[1] - lo[1]; val c = hi[2] - lo[2]; Tile(start[k] * 3, (start[k + 1] - start[k]) * 3, (lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2, sqrt(a * a + b * b + c * c) / 2 + 0.3f)
        }
        return out to tiles
    }
}
