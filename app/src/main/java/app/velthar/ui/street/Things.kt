package app.velthar.ui.street

import androidx.compose.ui.graphics.Color
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/** Furniture and goods, built by hand by the same artist as the people (KayKit by Kay Lousberg, CC0). The file comes from tools/figures/things.py. */
internal object Things {
    private class Thing(val pos: FloatArray, val nor: FloatArray, val col: Array<Color>, val wooden: FloatArray, val leafy: FloatArray, val index: ShortArray, val low: Float)
    private val all: Map<String, Thing> by lazy {
        val b = ByteBuffer.wrap(Things::class.java.getResourceAsStream("/things.bin")!!.use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN); check(b.int == 0x31474854)
        buildMap { repeat(b.short.toInt()) {
            val name = ByteArray(b.get().toInt()).also { b.get(it) }.decodeToString(); val n = b.short.toInt() and 0xFFFF; val t = b.int
            val pos = FloatArray(n * 3) { b.short / 4096f }; val nor = FloatArray(n * 3) { b.get() / 127f }; val known = HashMap<Int, Color>()
            val col = Array(n) { val rgb = (b.get().toInt() and 0xFF shl 16) or (b.get().toInt() and 0xFF shl 8) or (b.get().toInt() and 0xFF); known.getOrPut(rgb) { Color(rgb or (0xFF shl 24)) } }
            // Every kit has the same reddish wood; how light it is there is kept, the colour comes from the room.
            val wooden = FloatArray(n) { val c = col[it]; val span = c.red - c.blue; if (c.red > c.green && span / c.red in 0.28f..0.68f && (c.green - c.blue) / span in 0.12f..0.46f) (c.red * 0.3f + c.green * 0.59f + c.blue * 0.11f) / 0.47f else 0f }
            if (name.startsWith("rock")) for (i in 0 until n) { val c = col[i]; wooden[i] = (c.red * 0.3f + c.green * 0.59f + c.blue * 0.11f) / 0.5f }      // stone takes the colour of the land
            // The same for leaves: light above, dark below, in the green (or pink, or red) of the place.
            val leafy = FloatArray(n) { val c = col[it]; if (c.green > c.red * 1.12f && c.green > c.blue * 1.2f) (c.red * 0.3f + c.green * 0.59f + c.blue * 0.11f) / 0.5f else 0f }
            if (name.startsWith("tree")) for (i in 0 until n) if (leafy[i] == 0f) { val c = col[i]; wooden[i] = (c.red * 0.3f + c.green * 0.59f + c.blue * 0.11f) / 0.36f }      // trunks are bark from top to bottom
            put(name, Thing(pos, nor, col, wooden, leafy, ShortArray(t) { b.short }, (0 until n).minOf { pos[it * 3 + 1] })) } } }
    val names get() = all.keys
    /** Puts [name] down on [y], stretched by [sx], [sy], [sz]; it was made in metres for people a quarter larger than ours. */
    fun Mesh.thing(name: String, x: Float = 0f, z: Float = 0f, yaw: Float = 0f, y: Float = 0f, sx: Float = 0.8f, sy: Float = sx, sz: Float = sx, wood: Color = BOARD, leaf: Color? = null, dress: Float = Mat.PAINTED, cloth: Boolean = false, glow: Color? = null) { val t = all.getValue(name); fun of(c: Color, w: Float) = Color((c.red * w).coerceAtMost(1f), (c.green * w).coerceAtMost(1f), (c.blue * w).coerceAtMost(1f))
        at(x, z, yaw, y) { for (i in t.index) { val k = (i.toInt() and 0xFFFF) * 3; val nx = t.nor[k] / sx; val ny = t.nor[k + 1] / sy; val nz = t.nor[k + 2] / sz; val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
            val lit = glow != null && t.col[k / 3].let { it.red > 0.7f && it.red > it.blue * 1.8f }
            raw(t.pos[k] * sx, (t.pos[k + 1] - t.low) * sy, t.pos[k + 2] * sz, nx / l, ny / l, nz / l, if (lit) glow!! else if (leaf != null && t.leafy[k / 3] > 0f) of(leaf, t.leafy[k / 3]) else t.wooden[k / 3].let { w -> if (w == 0f) t.col[k / 3] else of(wood, w) }, 0f, 0f, if (lit) Mat.GLOW else if (leaf != null && !cloth && t.leafy[k / 3] > 0f) Mat.LEAF else dress) } } }
    /** Open crates with something to eat, for a market. */
    val GOODS = listOf("crate-carrots", "crate-tomatoes", "crate-cheese", "crate-mushrooms", "crate-buns")
    val BOTTLES = listOf("bottle-a-brown", "bottle-b-green", "bottle-c-brown", "jar-a-medium", "jar-b-medium", "jar-c-medium", "bottle-a-brown")
    val POTIONS = listOf("potion-medium-blue", "potion-medium-red", "potion-large-green", "potion-small-orange", "jar-a-medium", "jar-c-medium")
    /** A boulder about [r] wide to each side, sunk into the ground a little. */
    fun Mesh.boulder(x: Float, z: Float, r: Float, i: Int, c: Color, y: Float = 0f) { val k = Math.floorMod(i, ROCKS.size); thing(ROCKS[k], x, z, i * 2.1f, y - r * 0.28f, r * ROCK[k], r * ROCK[k] * 0.85f, wood = c, dress = Mat.ROCK) }
    private val ROCKS = listOf("rock-3-k", "rock-3-c", "rock-3-r", "rock-5-c"); private val ROCK = floatArrayOf(0.8f, 2.5f, 0.42f, 2.2f)
    /** Trees for people of our size, the last two are firs, and how much each is stretched. */
    val TREES = listOf("tree-1-a", "tree-1-b", "tree-7-a", "tree-1-c", "tree-5-a", "tree-5-b"); val TREE = floatArrayOf(1.2f, 1.1f, 1.02f, 0.78f, 1.35f, 0.98f)
    val BUSHES = listOf("bush-1-d", "bush-3-b"); val BUSH = floatArrayOf(1.4f, 1.4f)
}
