package app.velthar.stickers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import app.velthar.data.tr
import kotlinx.serialization.Serializable
import java.io.ByteArrayOutputStream
import kotlin.math.*
import kotlin.random.Random

/** How a GIF moves. All of them come back to where they began, so the loop has no seam. */
enum class Move(private val de: String, private val en: String) { HOP("hüpft", "hops"), WOBBLE("wackelt", "wobbles"), SHAKE("zittert", "shivers"), PULSE("pocht", "throbs"), TUMBLE("purzelt", "tumbles"), FLOAT("schwebt", "floats"); val label get() = tr(de, en) }
/** How seldom it is. */
enum class Rare(private val de: String, private val en: String, val worth: Int) { COMMON("Gewöhnlich", "Common", 15), RARE("Selten", "Rare", 40), EPIC("Prächtig", "Splendid", 100), LEGEND("Legendär", "Legendary", 300); val label get() = tr(de, en) }

/** One of a kind: number, sticker, movement and rays all follow from it, and whoever holds it draws the very same picture. */
@Serializable
data class Gif(val nr: Long, val r: Recipe, val move: Move, val rare: Rare) {
    val name: String get() = "${tr(MOTIFS.getValue(r.motif).first, MOTIFS.getValue(r.motif).second)} Nr. ${Math.floorMod(nr, 1_000_000L)}"
    private companion object { val MOTIFS = mapOf(Motif.FIGURE to ("Gestalt" to "Figure"), Motif.PORTRAIT to ("Gestalt" to "Figure"), Motif.OWL to ("Eule" to "Owl"), Motif.CAT to ("Katze" to "Cat"), Motif.DRAGON to ("Drache" to "Dragon"), Motif.POTION to ("Trank" to "Potion"), Motif.MUSHROOM to ("Pilz" to "Mushroom"), Motif.FLAME to ("Flamme" to "Flame"), Motif.DIE to ("Würfel" to "Die"), Motif.WIGHT to ("Knabberwicht" to "Nibblewight"), Motif.GHOST to ("Geist" to "Ghost"), Motif.FOX to ("Fuchs" to "Fox"), Motif.SLIME to ("Schleim" to "Slime"), Motif.CHEST to ("Beißtruhe" to "Biting chest"), Motif.SKULL to ("Schädel" to "Skull")) }
}

/** Little moving pictures, drawn and packed on the phone. */
object Gifs {
    const val SIZE = 256; const val FRAMES = 16; const val DELAY = 7; const val PRICE = 25

    /** Never change this set or its order, nor the moods and the number of their words: a sold GIF would turn into another one. */
    private val DRAWN = linkedSetOf(Motif.FIGURE, Motif.OWL, Motif.CAT, Motif.DRAGON, Motif.POTION, Motif.MUSHROOM, Motif.FLAME, Motif.DIE, Motif.WIGHT, Motif.GHOST, Motif.FOX, Motif.SLIME, Motif.CHEST, Motif.SKULL)
    fun roll(nr: Long): Gif { val d = Random(nr); val luck = d.nextInt(100); val rare = if (luck < 3) Rare.LEGEND else if (luck < 14) Rare.EPIC else if (luck < 42) Rare.RARE else Rare.COMMON
        val r = StickerArt.roll(1, d, DRAWN, emptyList()).first(); return Gif(nr, r.copy(who = ""), Move.entries.random(d), rare) }

    private val RAYS = mapOf(Rare.COMMON to listOf(0xFF7FA8A3, 0xFF729B96), Rare.RARE to listOf(0xFF5B7FD6, 0xFF4C6DC0), Rare.EPIC to listOf(0xFF9A5BD0, 0xFF8347B8), Rare.LEGEND to listOf(0xFFF2B233, 0xFFE39A1C))
    private const val TAU = 2 * PI.toFloat()

    /** Frame [k] of [g] on top of its painted [sticker]. */
    private fun frame(g: Gif, sticker: Bitmap, k: Int): Bitmap { val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); val c = Canvas(out); val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG); val t = k / FRAMES.toFloat(); val m = SIZE / 2f; val rays = RAYS.getValue(g.rare).map { it.toInt() }; val d = Random(g.nr xor 0x5EED)
        c.drawColor(rays[0]); p.color = rays[1]; val n = if (g.rare == Rare.COMMON) 8 else 12; val far = SIZE * 0.8f
        for (i in 0 until n) { val a = (i + t) * TAU / n; c.drawPath(Path().apply { moveTo(m, m); lineTo(m + cos(a) * far, m + sin(a) * far); lineTo(m + cos(a + TAU / n / 2) * far, m + sin(a + TAU / n / 2) * far); close() }, p) }
        val down = g.r.mood in setOf(Mood.SAD, Mood.SHOCK, Mood.ANGRY); class Bit(val x: Float, val y: Float, val s: Float, val sway: Float); val fly = List(5 + g.rare.ordinal * 3) { Bit(d.nextFloat(), d.nextFloat(), 5f + d.nextFloat() * 6f, d.nextFloat() * TAU) }
        fun bits(front: Int) = fly.forEachIndexed { i, b -> if (i % 2 == front) bit(c, p, g.r.mood, b.x * SIZE + sin(t * TAU + b.sway) * 7f, (((b.y + if (down) t else -t) % 1f + 1f) % 1f) * (SIZE + 40) - 20, b.s, i, t) }
        bits(0)
        c.save(); val s = sin(t * TAU)
        when (g.move) {
            Move.HOP -> { val h = abs(sin(t * TAU)); val squash = (1 - h).pow(4) * 0.10f; c.translate(0f, -h * 24f + 8f); c.scale(1 + squash, 1 - squash, m, SIZE * 0.92f) }
            Move.WOBBLE -> c.rotate(s * 10f, m, SIZE * 0.85f)
            Move.SHAKE -> c.translate(sin(t * TAU * 4) * 5f, cos(t * TAU * 3) * 2f)
            Move.PULSE -> { val q = 1 + 0.07f * (max(0f, s) + 0.6f * max(0f, sin(t * TAU + 2.2f))); c.scale(q, q, m, m) }
            Move.TUMBLE -> { val e = if (t < 0.5f) 0f else (t - 0.5f) * 2; val q = e * e * (3 - 2 * e); c.translate(0f, -sin(q * PI.toFloat()) * 22f); c.rotate(q * 360f, m, m) }
            Move.FLOAT -> { c.translate(0f, s * 11f); c.rotate(cos(t * TAU) * 3f, m, m) } }
        val k0 = SIZE * 0.84f / sticker.width; c.translate(SIZE * 0.08f, SIZE * 0.08f); c.scale(k0, k0); c.drawBitmap(sticker, 0f, 0f, p); c.restore()
        bits(1)
        if (g.rare >= Rare.EPIC) { p.style = Paint.Style.STROKE; p.strokeWidth = 6f; p.color = if (g.rare == Rare.LEGEND) 0xFFFFF0B8.toInt() else 0xFFE4C8FF.toInt(); c.drawRoundRect(5f, 5f, SIZE - 5f, SIZE - 5f, 18f, 18f, p); p.style = Paint.Style.FILL }
        return out }
    private fun bit(c: Canvas, p: Paint, mood: Mood, x: Float, y: Float, s: Float, i: Int, t: Float) { val party = longArrayOf(0xFFFFE066, 0xFFFF6B8A, 0xFF6BE3C2, 0xFF8AB4FF)
        val path = Path(); p.color = when (mood) { Mood.LOVE -> 0xFFFF5A82; Mood.SAD -> 0xFFBFE6FF; Mood.SHOCK, Mood.ANGRY -> 0xFFB3122B; Mood.PARTY -> party[i % 4]; else -> 0xFFFFF3C4 }.toInt()
        when (mood) { Mood.LOVE -> { path.moveTo(x, y + s); path.cubicTo(x - s * 1.7f, y - s * 0.1f, x - s * 0.8f, y - s * 1.3f, x, y - s * 0.4f); path.cubicTo(x + s * 0.8f, y - s * 1.3f, x + s * 1.7f, y - s * 0.1f, x, y + s) }
            Mood.SAD, Mood.SHOCK, Mood.ANGRY -> { path.moveTo(x, y - s * 1.5f); path.cubicTo(x + s * 1.3f, y + s * 0.2f, x + s * 0.8f, y + s, x, y + s); path.cubicTo(x - s * 0.8f, y + s, x - s * 1.3f, y + s * 0.2f, x, y - s * 1.5f) }
            Mood.PARTY -> { c.save(); c.rotate((t * 360f + i * 47f), x, y); c.drawRect(x - s * 0.8f, y - s * 0.4f, x + s * 0.8f, y + s * 0.4f, p); c.restore(); return }
            else -> for (q in 0 until 8) { val a = q * PI.toFloat() / 4; val l = if (q % 2 == 0) s * (1f + 0.35f * sin(t * TAU + i)) else s * 0.32f; if (q == 0) path.moveTo(x + cos(a) * l, y + sin(a) * l) else path.lineTo(x + cos(a) * l, y + sin(a) * l) } }
        path.close(); c.drawPath(path, p) }

    fun frames(g: Gif): List<Bitmap> { val s = StickerArt.paint(g.r, emptyList()); return List(FRAMES) { frame(g, s, it) }.also { s.recycle() } }
    fun file(g: Gif): ByteArray { val f = frames(g); return pack(f.map { b -> IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) } }, SIZE, SIZE).also { f.forEach(Bitmap::recycle) } }

    // ---- the file format
    /** 256 colours for all [frames] together: the box with the widest spread is halved until there are enough. */
    internal fun palette(frames: List<IntArray>): Pair<IntArray, ByteArray> { val count = IntArray(32768); for (f in frames) for (x in f) count[(x shr 9 and 0x7C00) or (x shr 6 and 0x3E0) or (x shr 3 and 0x1F)]++
        val used = count.indices.filter { count[it] > 0 }; fun ch(x: Int, k: Int) = x shr (10 - 5 * k) and 31
        class Box(val of: List<Int>) { val widest = (0..2).maxByOrNull { k -> of.maxOf { ch(it, k) } - of.minOf { ch(it, k) } }!!; val spread = of.maxOf { ch(it, widest) } - of.minOf { ch(it, widest) }; val sum = of.sumOf { count[it].toLong() }; val need = spread * ln(1.0 + sum) }
        val boxes = mutableListOf(Box(used)); while (boxes.size < 256) { val b = boxes.filter { it.of.size > 1 }.maxByOrNull { it.need } ?: break; val l = b.of.sortedBy { ch(it, b.widest) }; var half = 0L; var cut = 0; while (cut < l.size - 1 && half + count[l[cut]] <= b.sum / 2) half += count[l[cut++]]; cut = cut.coerceIn(1, l.size - 1); boxes.remove(b); boxes += Box(l.subList(0, cut)); boxes += Box(l.subList(cut, l.size)) }
        val colours = IntArray(256); val at = ByteArray(32768); boxes.forEachIndexed { i, b -> val v = IntArray(3) { k -> val mean = b.of.sumOf { ch(it, k).toLong() * count[it] } / b.sum.toDouble(); (mean * 255 / 31).roundToInt() }; colours[i] = (v[0] shl 16) or (v[1] shl 8) or v[2]; for (x in b.of) at[x] = i.toByte() }
        return colours to at }
    internal fun pack(frames: List<IntArray>, w: Int, h: Int, delay: Int = DELAY): ByteArray { val (colours, at) = palette(frames); val o = ByteArrayOutputStream(); fun two(x: Int) { o.write(x and 255); o.write(x shr 8 and 255) }
        o.write("GIF89a".toByteArray()); two(w); two(h); o.write(0xF7); o.write(0); o.write(0); for (x in colours) { o.write(x shr 16 and 255); o.write(x shr 8 and 255); o.write(x and 255) }
        o.write(byteArrayOf(0x21, 0xFF.toByte(), 11)); o.write("NETSCAPE2.0".toByteArray()); o.write(byteArrayOf(3, 1, 0, 0, 0))   // for ever
        for (f in frames) { o.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 4)); two(delay); o.write(0); o.write(0); o.write(0x2C); two(0); two(0); two(w); two(h); o.write(0); squeeze(ByteArray(f.size) { i -> val x = f[i]; at[(x shr 9 and 0x7C00) or (x shr 6 and 0x3E0) or (x shr 3 and 0x1F)] }, o) }
        o.write(0x3B); return o.toByteArray() }
    /** LZW as GIF wants it: codes grow from 9 to 12 bits, in blocks of up to 255 bytes. */
    private fun squeeze(px: ByteArray, o: ByteArrayOutputStream) { o.write(8); val block = ByteArray(255); var fill = 0; var bits = 0; var have = 0; var size = 9; var next = 258; val keys = IntArray(8192) { -1 }; val codes = IntArray(8192)
        fun byte(b: Int) { block[fill++] = b.toByte(); if (fill == 255) { o.write(255); o.write(block, 0, 255); fill = 0 } }
        fun put(code: Int) { bits = bits or (code shl have); have += size; while (have >= 8) { byte(bits and 255); bits = bits ushr 8; have -= 8 } }
        put(256); var was = px[0].toInt() and 255
        for (i in 1 until px.size) { val c = px[i].toInt() and 255; val key = (was shl 8) or c; var s = (key * -1640531535) ushr 19; while (keys[s] != -1 && keys[s] != key) s = (s + 1) and 8191
            if (keys[s] == key) { was = codes[s]; continue }
            put(was); was = c
            if (next < 4096) { if (next == 1 shl size) size++; keys[s] = key; codes[s] = next++ } else { put(256); keys.fill(-1); size = 9; next = 258 } }
        put(was); if (next == 1 shl size && size < 12) size++; put(257); if (have > 0) byte(bits and 255); if (fill > 0) { o.write(fill); o.write(block, 0, fill) }; o.write(0) }
}
