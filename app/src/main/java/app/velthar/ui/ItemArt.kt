package app.velthar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import app.velthar.data.Enchant

/**
 * A tiny offline picture generator for items no emoji fits ("Namensliste der Ertrunkenen", "Fläschchen gegen
 * eingebildete Leiden"): a mirrored pixel-art sprite. The name decides the shape, words in it decide the
 * material colours – same name, same picture, on every phone, instantly, no AI needed.
 */
object ItemSprite {
    const val N = 9

    data class Palette(val base: Int, val light: Int, val dark: Int)

    private val MATERIALS = listOf(
        listOf("gold", "messing", "brass", "krone", "crown") to Palette(0xFFE2B33C.toInt(), 0xFFFFE08A.toInt(), 0xFF8A6215.toInt()),
        listOf("silber", "silver", "eisen", "iron", "stahl", "steel", "klinge", "blade") to Palette(0xFFB8C2CC.toInt(), 0xFFEEF3F7.toInt(), 0xFF5D6873.toInt()),
        listOf("holz", "wood", "stock", "stick", "zweig", "branch") to Palette(0xFF9C6A3C.toInt(), 0xFFC9945F.toInt(), 0xFF5A3A1E.toInt()),
        listOf("glas", "glass", "kristall", "crystal", "eis", "ice", "frost") to Palette(0xFF7FD6E8.toInt(), 0xFFD9F7FF.toInt(), 0xFF2F7F96.toInt()),
        listOf("blut", "blood", "rot", "red", "rubin", "ruby", "feuer", "fire", "glut", "ember") to Palette(0xFFD2423C.toInt(), 0xFFFF8E6E.toInt(), 0xFF6E1616.toInt()),
        listOf("gift", "poison", "grün", "green", "moos", "moss", "kraut", "herb") to Palette(0xFF5FB55A.toInt(), 0xFFAEE59A.toInt(), 0xFF285E2A.toInt()),
        listOf("schatten", "shadow", "schwarz", "black", "dämon", "demon", "fluch", "curse", "obsidian") to Palette(0xFF6B4D8F.toInt(), 0xFFA98BD1.toInt(), 0xFF2A1D3B.toInt()),
        listOf("papier", "paper", "liste", "list", "zettel", "note", "pergament") to Palette(0xFFE8D9B0.toInt(), 0xFFFFF6DC.toInt(), 0xFF8C7A52.toInt()),
        listOf("knochen", "bone", "tot", "dead", "ertrunk", "drowned", "grab", "grave") to Palette(0xFFD8D2C0.toInt(), 0xFFF7F3E6.toInt(), 0xFF6F6858.toInt()),
    )

    private fun hash(s: String): Long {
        var h = 1125899906842597L
        s.forEach { h = 31 * h + it.code }
        return h
    }

    fun palette(name: String): Palette {
        val n = Enchant.base(name).lowercase()
        MATERIALS.firstOrNull { (k, _) -> k.any { it in n } }?.let { return it.second }
        // No material word: a colour from the name itself.
        val hue = ((hash(n) ushr 8) % 360).toFloat()
        fun hsv(s: Float, v: Float): Int {
            val c = v * s; val h = hue / 60f; val x = c * (1 - kotlin.math.abs(h % 2 - 1)); val m = v - c
            val (r, g, b) = when (h.toInt()) { 0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x); 3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x) }
            fun ch(f: Float) = ((f + m) * 255).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
        }
        return Palette(hsv(0.55f, 0.85f), hsv(0.3f, 1f), hsv(0.7f, 0.4f))
    }

    /** N×N cells, mirrored left/right, denser towards the middle so it reads as one object. */
    fun cells(name: String): BooleanArray {
        val rnd = java.util.Random(hash(Enchant.base(name).lowercase()))
        val out = BooleanArray(N * N)
        val half = (N + 1) / 2
        val c = (N - 1) / 2f
        for (y in 1 until N - 1) for (x in 1 until half) {
            val d = kotlin.math.hypot(x - c, y - c)
            val on = rnd.nextFloat() < 0.95f - d * 0.17f
            out[y * N + x] = on; out[y * N + (N - 1 - x)] = on
        }
        out[(N / 2) * N + N / 2] = true   // never empty
        return out
    }
}

/** Draws [ItemSprite] with a dark outline, light top-left and dark bottom-right shading. */
@Composable
fun ItemSpriteView(name: String, size: Dp, modifier: Modifier = Modifier) {
    val cells = remember(name) { ItemSprite.cells(name) }
    val pal = remember(name) { ItemSprite.palette(name) }
    Canvas(modifier.size(size)) {
        val n = ItemSprite.N
        val px = this.size.minDimension / n
        fun on(x: Int, y: Int) = x in 0 until n && y in 0 until n && cells[y * n + x]
        val outline = Color(0xCC120A14)
        for (y in 0 until n) for (x in 0 until n) if (!on(x, y) && (on(x - 1, y) || on(x + 1, y) || on(x, y - 1) || on(x, y + 1)))
            drawRect(outline, Offset(x * px, y * px), Size(px, px))
        for (y in 0 until n) for (x in 0 until n) if (on(x, y)) {
            val col = when {
                !on(x, y - 1) || !on(x - 1, y) -> pal.light
                !on(x, y + 1) || !on(x + 1, y) -> pal.dark
                else -> pal.base
            }
            drawRect(Color(col), Offset(x * px, y * px), Size(px + 0.5f, px + 0.5f))
        }
    }
}

/** Painted item pictures and the "paint" action, provided once at the app root so every bag can use them. */
data class ItemArt(val images: Map<String, String> = emptyMap(), val onPaint: ((String) -> Unit)? = null) {
    fun imageFor(item: String) = images[key(item)]
    companion object { fun key(item: String) = Enchant.base(item).lowercase().trim() }
}

val LocalItemArt = compositionLocalOf { ItemArt() }
