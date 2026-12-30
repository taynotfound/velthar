package app.velthar.stickers

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import app.velthar.data.tr
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** What a sticker says: the face, the little signs around it, the emoji messengers find it by, and the words. */
enum class Mood(val emoji: String, private val de: List<String>, private val en: List<String>) {
    HAPPY("😊", listOf("Yay!", "Läuft!", "Juhu!", "Bestens"), listOf("Yay!", "Nice!", "Woohoo!", "All good")),
    LAUGH("😂", listOf("Hahaha!", "Brüller!", "Zu gut!"), listOf("Hahaha!", "I can't even", "Too good!")),
    LOVE("😍", listOf("Hab dich lieb", "Hach …", "Knuddel!", "Mein Herz!"), listOf("Love you", "Aww …", "Hugs!", "My heart!")),
    ANGRY("😡", listOf("Grrr!", "Na warte!", "Jetzt reicht's!"), listOf("Grrr!", "Just you wait!", "That's it!")),
    SAD("😢", listOf("Schnief …", "Oh nein", "Vermiss dich"), listOf("Sniff …", "Oh no", "Miss you")),
    SLEEPY("😴", listOf("Gute Nacht!", "Noch 5 Minuten", "Zzz …"), listOf("Good night!", "5 more minutes", "Zzz …")),
    SHOCK("😱", listOf("WAS?!", "Nicht dein Ernst", "Ups!"), listOf("WHAT?!", "You're kidding", "Oops!")),
    COOL("😎", listOf("Easy.", "Kein Problem", "Passt schon"), listOf("Easy.", "No problem", "I got this")),
    WINK("😉", listOf("Na, du?", "Vertrau mir", "Unter uns …"), listOf("Hey, you", "Trust me", "Between us …")),
    PARTY("🥳", listOf("Glückwunsch!", "Feiern!", "Level up!"), listOf("Congrats!", "Party!", "Level up!")),
    THINK("🤔", listOf("Hmm …", "Moment mal", "Interessant"), listOf("Hmm …", "Wait a sec", "Interesting")),
    GREET("👋", listOf("Hallo!", "Guten Morgen!", "Bis bald!"), listOf("Hello!", "Good morning!", "See you!"));

    val words get() = de.indices.map { tr(de[it], en[it]) }
}

/** Who or what is on it. */
enum class Motif { FIGURE, PORTRAIT, OWL, CAT, DRAGON, POTION, MUSHROOM, FLAME, DIE, WIGHT, GHOST, FOX, SLIME, CHEST, SKULL }

/** One of the player's people, as far as a sticker needs to know them. */
class Cast(val name: String, val cloth: Int?, val hair: Int?, val skin: Int?, val long: Boolean?, val portrait: String?)

/** Everything a sticker is made of. The same recipe always gives the same picture. */
@Serializable
data class Recipe(val motif: Motif, val mood: Mood, val text: String, val seed: Int, val who: String = "", val badge: String = "", val day: String = "")

object StickerArt {
    const val SIZE = 512
    private const val INK = 0xFF2B2130.toInt()

    /**
     * [count] stickers at random. No two in one roll share both motif and mood, no words come twice, and moods only
     * repeat once all have had a turn.
     */
    fun roll(count: Int, random: Random, motifs: Set<Motif>, cast: List<Cast>): List<Recipe> {
        val can = motifs.filter { it != Motif.PORTRAIT || cast.any { c -> c.portrait != null } }.ifEmpty { listOf(Motif.FIGURE) }
        val moods = generateSequence { Mood.entries.shuffled(random) }.flatten().iterator(); val kinds = generateSequence { can.shuffled(random) }.flatten().iterator()
        val said = HashSet<String>(); val seen = HashSet<Pair<Motif, Mood>>(); val people = generateSequence { cast.shuffled(random).ifEmpty { listOf(null) } }.flatten().iterator()
        return List(count) {
            var motif = kinds.next(); val mood = moods.next(); var tries = 0; while (!seen.add(motif to mood) && tries++ < 12) motif = kinds.next()
            val words = mood.words; val text = words.filter { it !in said }.ifEmpty { words }.random(random); said += text
            val who = when (motif) { Motif.PORTRAIT -> { var c = people.next(); while (c?.portrait == null) c = people.next(); c.name }; Motif.FIGURE -> if (random.nextInt(3) > 0) people.next()?.name.orEmpty() else ""; else -> "" }
            Recipe(motif, mood, if (motif == Motif.DIE && mood in setOf(Mood.PARTY, Mood.HAPPY)) tr("Kritischer Erfolg!", "Critical hit!") else if (motif == Motif.DIE && mood in setOf(Mood.SAD, Mood.SHOCK)) tr("Patzer …", "Natural 1 …") else text, random.nextInt(1 shl 20), who)
        }
    }

    /** Paints [r] on a transparent square with the white rim stickers have. [portrait]: the picture for [Motif.PORTRAIT]. */
    fun paint(r: Recipe, cast: List<Cast>, portrait: Bitmap? = null): Bitmap {
        val inner = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); val b = Brush(Canvas(inner).apply { scale(0.93f, 0.93f, 256f, 262f) }, Random(r.seed)); val who = cast.firstOrNull { it.name == r.who && r.who.isNotEmpty() }
        b.behind(r.mood)
        when (r.motif) {
            Motif.FIGURE -> b.figure(r.mood, who); Motif.PORTRAIT -> if (portrait != null) b.portrait(portrait) else b.figure(r.mood, who); Motif.OWL -> b.owl(r.mood); Motif.CAT -> b.cat(r.mood); Motif.DRAGON -> b.dragon(r.mood)
            Motif.POTION -> b.potion(r.mood); Motif.MUSHROOM -> b.mushroom(r.mood); Motif.FLAME -> b.flame(r.mood); Motif.DIE -> b.die(r.mood)
            Motif.WIGHT -> b.wight(r.mood); Motif.GHOST -> b.ghost(r.mood); Motif.FOX -> b.fox(r.mood); Motif.SLIME -> b.slime(r.mood); Motif.CHEST -> b.chest(r.mood); Motif.SKULL -> b.skull(r.mood)
        }
        b.signs(r.mood, r.motif == Motif.PORTRAIT); if (r.badge.isNotEmpty()) b.badge(r.badge, r.day); b.caption(r.text)
        // The rim: white around everything that is drawn, then a thin grey edge that shows on white chats.
        val px = IntArray(SIZE * SIZE); inner.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE); val far = distances(px)
        for (i in px.indices) { val d = far[i]; val a = (RIM + 0.5f - d).coerceIn(0f, 1f); val w = (RIM - 1.5f - d).coerceIn(0f, 1f); val q = { grey: Int -> (grey + (255 - grey) * w).toInt() }
            px[i] = ((a * 255).toInt() shl 24) or (q(0xC9) shl 16) or (q(0xC3) shl 8) or q(0xCF) }
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); out.setPixels(px, 0, SIZE, 0, 0, SIZE, SIZE); Canvas(out).drawBitmap(inner, 0f, 0f, null); inner.recycle(); return out
    }
    private const val RIM = 13f

    /** How far every pixel is from the nearest painted one: first along the columns, then the lower envelope of parabolas along each row. */
    private fun distances(px: IntArray): FloatArray {
        val n = SIZE; val far = 1e6f; val g = FloatArray(n * n)
        for (x in 0 until n) { var d = far; for (y in 0 until n) { d = if (px[y * n + x] ushr 24 > 127) 0f else d + 1; g[y * n + x] = d }; d = far; for (y in n - 1 downTo 0) { d = if (g[y * n + x] == 0f) 0f else d + 1; if (d < g[y * n + x]) g[y * n + x] = d } }
        val out = FloatArray(n * n); val v = IntArray(n); val z = FloatArray(n + 1)
        for (y in 0 until n) {
            val o = y * n; val h = { x: Int -> val k = minOf(g[o + x], 2f * n); k * k }; var k = 0; v[0] = 0; z[0] = -1e9f; z[1] = 1e9f
            for (x in 1 until n) { var s: Float; while (true) { val a = v[k]; s = ((h(x) + x * x) - (h(a) + a * a)) / (2f * (x - a)); if (s <= z[k] && k > 0) k-- else break }; k++; v[k] = x; z[k] = s; z[k + 1] = 1e9f }
            k = 0; for (x in 0 until n) { while (z[k + 1] < x) k++; val dx = x - v[k]; out[o + x] = kotlin.math.sqrt(dx * dx + h(v[k])) }
        }
        return out
    }

    private class Brush(val c: Canvas, val rnd: Random) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private fun fill(colour: Int) = p.apply { style = Paint.Style.FILL; shader = null; color = colour }
        private fun pen(colour: Int, w: Float) = p.apply { style = Paint.Style.STROKE; shader = null; color = colour; strokeWidth = w }
        private fun mix(a: Int, b: Int, k: Float): Int { val q = { s: Int -> ((a shr s and 255) * (1 - k) + (b shr s and 255) * k).toInt() shl s }; return (255 shl 24) or q(16) or q(8) or q(0) }
        private fun light(a: Int, k: Float = 0.25f) = mix(a, -1, k)
        private fun dark(a: Int, k: Float = 0.22f) = mix(a, 0xFF1A1230.toInt(), k)
        private fun one(vararg l: Long) = l[rnd.nextInt(l.size)].toInt()
        private fun shape(build: Path.() -> Unit) = Path().apply(build)
        /** A filled shape, lighter above, with an ink line around it. */
        private fun solid(path: Path, colour: Int, line: Float = 7f) { val r = RectF(); path.computeBounds(r, true); fill(colour).shader = LinearGradient(0f, r.top, 0f, r.bottom, light(colour, 0.18f), dark(colour, 0.12f), Shader.TileMode.CLAMP); c.drawPath(path, p); if (line > 0) c.drawPath(path, pen(INK, line)) }
        private fun ball(x: Float, y: Float, rx: Float, ry: Float, colour: Int, line: Float = 7f) = solid(shape { addOval(x - rx, y - ry, x + rx, y + ry, Path.Direction.CW) }, colour, line)
        private fun dot(x: Float, y: Float, r: Float, colour: Int) = c.drawCircle(x, y, r, fill(colour))
        private fun poly(vararg xy: Float) = shape { moveTo(xy[0], xy[1]); for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1]); close() }
        private fun arc(x: Float, y: Float, rx: Float, ry: Float, from: Float, sweep: Float, colour: Int, w: Float) = c.drawArc(x - rx, y - ry, x + rx, y + ry, from, sweep, false, pen(colour, w))
        private fun heart(x: Float, y: Float, s: Float, colour: Int, line: Float = 5f) = solid(shape { moveTo(x, y + s); cubicTo(x - s * 1.7f, y - s * 0.1f, x - s * 0.8f, y - s * 1.3f, x, y - s * 0.4f); cubicTo(x + s * 0.8f, y - s * 1.3f, x + s * 1.7f, y - s * 0.1f, x, y + s); close() }, colour, line)
        private fun star(x: Float, y: Float, s: Float, colour: Int, n: Int = 5, inner: Float = 0.46f, line: Float = 5f) = solid(shape { for (i in 0 until n * 2) { val a = i * PI / n - PI / 2; val r = if (i % 2 == 0) s else s * inner; val px = x + (cos(a) * r).toFloat(); val py = y + (sin(a) * r).toFloat(); if (i == 0) moveTo(px, py) else lineTo(px, py) }; close() }, colour, line)

        // ---- the face every one of them has; [s]: 1 for a head 120 wide to each side
        fun face(mood: Mood, x: Float, y: Float, s: Float, ink: Int = INK, cheeks: Boolean = true) {
            val e = 46 * s; val w = 9 * s
            fun open(q: Float, big: Float = 1f) { c.drawOval(x + q * e - 15 * s * big, y - 21 * s * big, x + q * e + 15 * s * big, y + 21 * s * big, fill(ink)); dot(x + q * e + 5 * s, y - 9 * s * big, 6.5f * s * big, -1); dot(x + q * e - 5 * s, y + 8 * s * big, 3.2f * s * big, -1) }
            fun smile(k: Float = 1f) = arc(x, y + 26 * s, 24 * s * k, 20 * s * k, 15f, 150f, ink, w)
            fun mouth(rx: Float, ry: Float, dy: Float = 40f) { val m = shape { moveTo(x - rx * s, y + (dy - ry * 0.5f) * s); quadTo(x, y + (dy - ry * 0.2f) * s, x + rx * s, y + (dy - ry * 0.5f) * s); cubicTo(x + rx * s, y + (dy + ry * 1.5f) * s, x - rx * s, y + (dy + ry * 1.5f) * s, x - rx * s, y + (dy - ry * 0.5f) * s); close() }; c.drawPath(m, fill(0xFF7A2438.toInt())); c.save(); c.clipPath(m); c.drawOval(x - rx * 0.7f * s, y + (dy + ry * 0.35f) * s, x + rx * 0.7f * s, y + (dy + ry * 1.8f) * s, fill(0xFFF0788C.toInt())); c.restore(); c.drawPath(m, pen(ink, w * 0.8f)) }
            fun brow(q: Float, inner: Float, outer: Float) = c.drawLine(x + q * (e - 18 * s), y + inner * s, x + q * (e + 20 * s), y + outer * s, pen(ink, w))
            if (cheeks) for (q in listOf(-1f, 1f)) c.drawOval(x + q * 78 * s - 18 * s, y + 18 * s, x + q * 78 * s + 18 * s, y + 38 * s, fill(0x66F0607A))
            when (mood) {
                Mood.HAPPY, Mood.GREET -> { open(-1f); open(1f); mouth(24f, 17f) }
                Mood.LAUGH -> { for (q in listOf(-1f, 1f)) { c.drawPath(shape { moveTo(x + q * (e + 18 * s), y - 14 * s); lineTo(x + q * (e - 14 * s), y); lineTo(x + q * (e + 18 * s), y + 14 * s) }, pen(ink, w)); drop(x + q * 92 * s, y + 6 * s, 11 * s) }; mouth(36f, 27f) }
                Mood.LOVE -> { for (q in listOf(-1f, 1f)) { heart(x + q * e, y - 3 * s, 26 * s, -1, 0f); heart(x + q * e, y - 2 * s, 19 * s, 0xFFE8425F.toInt(), 0f) }; mouth(22f, 16f) }
                Mood.ANGRY -> { open(-1f, 0.85f); open(1f, 0.85f); brow(-1f, -20f, -38f); brow(1f, -20f, -38f); arc(x, y + 56 * s, 24 * s, 18 * s, 200f, 140f, ink, w) }
                Mood.SAD -> { open(-1f); open(1f); brow(-1f, -42f, -28f); brow(1f, -42f, -28f); arc(x, y + 54 * s, 20 * s, 15 * s, 200f, 140f, ink, w); drop(x - e - 12 * s, y + 40 * s, 12 * s) }
                Mood.SLEEPY -> { for (q in listOf(-1f, 1f)) arc(x + q * e, y - 6 * s, 19 * s, 15 * s, 20f, 140f, ink, w); c.drawOval(x - 11 * s, y + 28 * s, x + 11 * s, y + 48 * s, fill(0xFF7A2438.toInt())) }
                Mood.SHOCK -> { for (q in listOf(-1f, 1f)) { dot(x + q * e, y - 2 * s, 25 * s, -1); c.drawCircle(x + q * e, y - 2 * s, 25 * s, pen(ink, w * 0.7f)); dot(x + q * e, y - 2 * s, 8 * s, ink) }; c.drawOval(x - 16 * s, y + 26 * s, x + 16 * s, y + 66 * s, fill(0xFF7A2438.toInt())); c.drawOval(x - 16 * s, y + 26 * s, x + 16 * s, y + 66 * s, pen(ink, w * 0.8f)) }
                Mood.COOL -> { for (q in listOf(-1f, 1f)) { c.drawPath(shape { addRoundRect(x + q * e - 34 * s, y - 24 * s, x + q * e + 34 * s, y + 18 * s, floatArrayOf(8 * s, 8 * s, 8 * s, 8 * s, 22 * s, 22 * s, 22 * s, 22 * s), Path.Direction.CW) }, fill(0xFF221B2B.toInt())); c.drawLine(x + q * e - 16 * s, y + 4 * s, x + q * e - 2 * s, y - 14 * s, pen(0xAAFFFFFF.toInt(), 6 * s)) }; c.drawLine(x - 80 * s, y - 20 * s, x + 80 * s, y - 20 * s, pen(0xFF221B2B.toInt(), 10 * s)); arc(x + 8 * s, y + 28 * s, 22 * s, 16 * s, 0f, 120f, ink, w) }
                Mood.WINK -> { open(-1f); arc(x + e, y + 6 * s, 19 * s, 15 * s, 200f, 140f, ink, w); smile(1.1f); c.drawOval(x + 2 * s, y + 42 * s, x + 22 * s, y + 64 * s, fill(0xFFF0788C.toInt())) }
                Mood.PARTY -> { for (q in listOf(-1f, 1f)) arc(x + q * e, y + 8 * s, 19 * s, 20 * s, 200f, 140f, ink, w); mouth(32f, 24f) }
                Mood.THINK -> { open(-1f); open(1f); brow(-1f, -30f, -34f); brow(1f, -44f, -48f); c.drawLine(x - 14 * s, y + 44 * s, x + 20 * s, y + 36 * s, pen(ink, w)) }
            }
        }
        private fun drop(x: Float, y: Float, s: Float) = solid(shape { moveTo(x, y - s * 1.7f); cubicTo(x + s * 1.5f, y + s * 0.2f, x + s, y + s * 1.2f, x, y + s * 1.2f); cubicTo(x - s, y + s * 1.2f, x - s * 1.5f, y + s * 0.2f, x, y - s * 1.7f); close() }, 0xFF67BDF0.toInt(), 4f)

        fun behind(mood: Mood) {
            if (mood == Mood.SHOCK) star(256f, 214f, 206f, one(0xFFFFD45E, 0xFFFF9D6C, 0xFF9BD8F5), 14, 0.8f, 0f)
            if (mood == Mood.LOVE) heart(256f, 226f, 176f, one(0xFFFFB3C4, 0xFFFFC9D2), 0f)
        }
        fun signs(mood: Mood, wide: Boolean) {
            val l = if (wide) 62f else 74f; val r = SIZE - l
            when (mood) {
                Mood.LOVE -> { heart(l, 130f, 24f, 0xFFE8425F.toInt()); heart(r, 96f, 32f, 0xFFF2647C.toInt()); heart(r + 6, 250f, 18f, 0xFFE8425F.toInt()) }
                Mood.SLEEPY -> for (i in 0..2) { val s = 26f + i * 13; val x = 388f + i * 26; val y = 150f - i * 46; val z = shape { moveTo(x, y - s); lineTo(x + s, y - s); lineTo(x, y); lineTo(x + s, y) }; c.drawPath(z, pen(INK, 17f)); c.drawPath(z, pen(0xFF7FA8F0.toInt(), 9f)) }
                Mood.ANGRY -> { val x = r - 8; val y = 96f; for (q in 0..3) { c.save(); c.rotate(q * 90f, x, y); arc(x + 24, y + 24, 17f, 17f, 180f, 90f, INK, 20f); arc(x + 24, y + 24, 17f, 17f, 180f, 90f, 0xFFE8423F.toInt(), 11f); c.restore() } }
                Mood.PARTY -> for (i in 0..15) { val a = rnd.nextFloat() * 6.28f; val q = 186f + rnd.nextFloat() * 34; val x = 256 + cos(a) * q; val y = 206 + sin(a) * q * 0.86f; if (y < 340) { c.save(); c.rotate(rnd.nextFloat() * 180, x, y); c.drawRoundRect(x - 12, y - 7, x + 12, y + 7, 4f, 4f, fill(one(0xFFF2647C, 0xFFFFC94A, 0xFF62C08B, 0xFF6AA8F0, 0xFFB387E8))); c.restore() } }
                Mood.THINK -> for ((i, q) in listOf(26f to 0f, 40f to 1f).withIndex()) { p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER; p.textSize = q.first * 2.4f; val x = r - 22 + i * 26; val y = 176f - i * 62; c.drawText("?", x, y, pen(INK, 12f)); c.drawText("?", x, y, fill(0xFFB387E8.toInt())) }
                Mood.HAPPY, Mood.COOL, Mood.WINK, Mood.GREET -> { star(l - 4, 120f, 26f, 0xFFFFD45E.toInt(), 4, 0.36f); star(r + 4, 92f, 34f, 0xFFFFD45E.toInt(), 4, 0.36f) }
                Mood.SAD -> { val x = 256f; for (q in listOf(-46f, 0f, 46f)) drop(x + q + 150, 118f + if (q == 0f) 14 else 0, 9f); solid(shape { addCircle(x + 112, 66f, 26f, Path.Direction.CW); addCircle(x + 150, 52f, 34f, Path.Direction.CW); addCircle(x + 190, 68f, 25f, Path.Direction.CW); addRoundRect(x + 90, 62f, x + 212, 94f, 16f, 16f, Path.Direction.CW) }, 0xFFB9C4D6.toInt(), 0f) }
                else -> Unit
            }
        }
        /** What a memory is about, as a medal on a ribbon, and the day it happened. */
        fun badge(emoji: String, day: String) {
            for (q in listOf(-1f, 1f)) { c.save(); c.rotate(q * 16, 412f, 100f); solid(poly(412f + q * 4, 130f, 412f + q * 40, 130f, 412f + q * 40, 222f, 412f + q * 22, 204f, 412f + q * 4, 222f), 0xFFD8495A.toInt(), 6f); c.restore() }
            ball(412f, 100f, 68f, 68f, 0xFFF2B93B.toInt(), 8f); dot(412f, 100f, 52f, 0xFFFFF6DE.toInt()); fill(INK); p.typeface = Typeface.DEFAULT; p.textAlign = Paint.Align.CENTER; p.textSize = 62f; c.drawText(emoji, 412f, 122f, p)
            if (day.isNotEmpty()) { c.save(); c.rotate(-9f, 104f, 74f); solid(shape { addRoundRect(18f, 46f, 196f, 100f, 27f, 27f, Path.Direction.CW) }, 0xFFFFF6DE.toInt(), 6f); fill(INK); p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER; p.textSize = 31f; c.drawText(day, 107f, 84f, p); c.restore() }
        }
        /** Big words over the lower edge, always wide enough to read in a chat. */
        fun caption(text: String) {
            p.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL).takeIf { it != Typeface.DEFAULT } ?: Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER; p.textSize = 82f; val colour = one(0xFFFFD84A, 0xFFFF9DB4, 0xFF8FE0AE, 0xFF8FC4FF, 0xFFD2A8FF)
            // Long sayings go on two lines instead of getting too small to read.
            val gaps = text.indices.filter { text[it] == ' ' && it < text.lastIndex - 1 }; val lines = if (p.measureText(text) > 600 && gaps.isNotEmpty()) gaps.minBy { kotlin.math.abs(it - text.length / 2) }.let { listOf(text.take(it), text.drop(it + 1)) } else listOf(text)
            val size = minOf(if (lines.size > 1) 62f else 82f, 82f * 440 / lines.maxOf { p.measureText(it) }); p.textSize = size; c.save(); c.rotate((rnd.nextFloat() - 0.5f) * 7, 256f, 460f)
            fun each(paint: Paint) = lines.forEachIndexed { i, l -> c.drawText(l, 256f, 468f - (lines.lastIndex - i) * size * 0.92f, paint) }
            each(pen(-1, 26f)); each(pen(INK, 15f)); lines.forEachIndexed { i, l -> val y = 468f - (lines.lastIndex - i) * size * 0.92f; fill(-1).shader = LinearGradient(0f, y - size * 0.6f, 0f, y + size * 0.15f, -1, colour, Shader.TileMode.CLAMP); c.drawText(l, 256f, y, p) }; p.shader = null; c.restore()
        }

        // ---- who is on it
        fun figure(mood: Mood, who: Cast?) {
            val skin = who?.skin ?: one(0xFFF6D3B8, 0xFFE9BC97, 0xFFC98F66, 0xFF8F5D40); val hair = who?.hair ?: one(0xFF3A2A2A, 0xFF7A4A28, 0xFFD9A24A, 0xFFB5462E, 0xFFB9C3D0, 0xFF7A5BC0, 0xFF3F8F8A); val cloth = who?.cloth ?: one(0xFFB84A4A, 0xFF4A78B8, 0xFF4E9A66, 0xFF8A5BB0, 0xFFD08A3A)
            val long = who?.long ?: rnd.nextBoolean(); val elf = rnd.nextInt(4) == 0; val hat = if (who != null) listOf(0, 0, 1, 4)[rnd.nextInt(4)] else rnd.nextInt(6); val x = 256f; val y = 196f
            if (long) solid(shape { moveTo(x - 128, y - 20); cubicTo(x - 150, y + 90, x - 130, y + 160, x - 92, y + 168); lineTo(x + 92, y + 168); cubicTo(x + 130, y + 160, x + 150, y + 90, x + 128, y - 20); close() }, dark(hair, 0.12f))
            solid(shape { moveTo(x - 62, 292f); cubicTo(x - 110, 330f, x - 124, 380f, x - 128, 424f); lineTo(x + 128, 424f); cubicTo(x + 124, 380f, x + 110, 330f, x + 62, 292f); close() }, dark(cloth, 0.3f)); solid(shape { moveTo(x - 52, 292f); lineTo(x - 74, 424f); lineTo(x + 74, 424f); lineTo(x + 52, 292f); close() }, cloth); c.drawRect(x - 70, 376f, x + 70, 394f, fill(0xFF5A3A28.toInt())); dot(x, 385f, 12f, 0xFFF0C04A.toInt())
            arms(mood, cloth, skin)
            if (elf) for (q in listOf(-1f, 1f)) solid(poly(x + q * 108, y - 6, x + q * 172, y - 46, x + q * 112, y + 34), skin)
            ball(x, y, 122f, 114f, skin); face(mood, x, y + 22, 1f)
            val fringe = when (rnd.nextInt(3)) { 0 -> shape { moveTo(x - 126, y + 14); cubicTo(x - 140, y - 150, x + 140, y - 150, x + 126, y + 14); cubicTo(x + 110, y - 36, x + 70, y - 54, x + 30, y - 58); cubicTo(x - 20, y - 26, x - 92, y - 40, x - 126, y + 14); close() }
                1 -> shape { moveTo(x - 126, y + 14); cubicTo(x - 140, y - 150, x + 140, y - 150, x + 126, y + 14); lineTo(x + 96, y - 40); lineTo(x + 62, y - 14); lineTo(x + 30, y - 52); lineTo(x - 6, y - 18); lineTo(x - 42, y - 52); lineTo(x - 74, y - 14); lineTo(x - 100, y - 42); close() }
                else -> shape { moveTo(x - 126, y + 14); cubicTo(x - 140, y - 150, x + 140, y - 150, x + 126, y + 14); cubicTo(x + 104, y - 20, x + 60, y - 60, x, y - 66); cubicTo(x - 60, y - 60, x - 104, y - 20, x - 126, y + 14); close() } }
            solid(fringe, hair); arc(x - 34, y - 62, 52f, 30f, 200f, 70f, light(hair, 0.45f), 9f)
            when (hat) {
                1 -> { solid(poly(x - 62, y - 88, x - 74, y - 148, x - 32, y - 118, x, y - 160, x + 32, y - 118, x + 74, y - 148, x + 62, y - 88), 0xFFF0C04A.toInt()); for (q in listOf(-40f, 0f, 40f)) dot(x + q, y - 102, 7f, 0xFFE8425F.toInt()) }
                2 -> { solid(shape { moveTo(x - 92, y - 78); lineTo(x + 16, y - 176); lineTo(x + 58, y - 154); lineTo(x + 40, y - 140); lineTo(x + 92, y - 78); close() }, dark(cloth, 0.1f)); ball(x, y - 74, 148f, 22f, cloth); star(x + 2, y - 112, 17f, 0xFFFFD45E.toInt(), line = 0f) }
                3 -> { solid(shape { moveTo(x - 118, y - 44); cubicTo(x - 116, y - 168, x + 116, y - 168, x + 118, y - 44); close() }, 0xFFB4BCC8.toInt()); c.drawLine(x, y - 132, x, y - 48, pen(INK, 6f)); for (q in listOf(-1f, 1f)) solid(shape { moveTo(x + q * 102, y - 92); quadTo(x + q * 158, y - 90, x + q * 150, y - 152); quadTo(x + q * 118, y - 122, x + q * 88, y - 122); close() }, 0xFFF1E4C6.toInt()) }
                4 -> for (i in -3..3) { val a = i * 0.36f; val fx = x + sin(a) * 118; val fy = y - cos(a) * 108 + 8; for (k in 0..4) dot(fx + cos(k * 1.257f) * 11, fy + sin(k * 1.257f) * 11, 9.5f, if (i % 2 == 0) 0xFFF6A0B8.toInt() else 0xFFFFE08A.toInt()); dot(fx, fy, 6.5f, 0xFFD08A3A.toInt()) }
            }
        }
        private fun arms(mood: Mood, cloth: Int, skin: Int) {
            fun arm(q: Float, hx: Float, hy: Float) { val s = shape { moveTo(256 + q * 74, 322f); quadTo(256 + q * (74 + hx) / 2 + q * 24, (322 + hy) / 2 + 20, 256 + q * hx, hy) }; c.drawPath(s, pen(INK, 46f)); c.drawPath(s, pen(cloth, 33f)); ball(256 + q * hx, hy, 22f, 22f, skin) }
            when (mood) { Mood.HAPPY, Mood.PARTY, Mood.SHOCK -> { arm(-1f, 172f, 262f); arm(1f, 172f, 262f) }; Mood.GREET -> { arm(-1f, 104f, 392f); arm(1f, 178f, 246f) }; Mood.LOVE, Mood.SLEEPY -> { arm(-1f, 34f, 352f); arm(1f, 34f, 352f) }; Mood.THINK -> { arm(-1f, 104f, 392f); arm(1f, 62f, 316f) }; else -> { arm(-1f, 112f, 388f); arm(1f, 112f, 388f) } }
        }
        /** One of the player's own pictures, cut out like a badge. */
        fun portrait(b: Bitmap) {
            val x = 256f; val y = 206f; val s = 166f; val cut = when (rnd.nextInt(3)) { 0 -> shape { addCircle(x, y, s, Path.Direction.CW) }; 1 -> shape { addRoundRect(x - s, y - s, x + s, y + s, 74f, 74f, Path.Direction.CW) }; else -> shape { for (i in 0 until 72) { val a = i * 2 * PI / 72; val r = s * (0.96 + 0.05 * cos(a * 12)); val px = x + (cos(a) * r).toFloat(); val py = y + (sin(a) * r).toFloat(); if (i == 0) moveTo(px, py) else lineTo(px, py) }; close() } }
            val k = 2 * s * 1.04f / minOf(b.width, b.height); fill(-1).shader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(Matrix().apply { setScale(k, k); postTranslate(x - b.width * k / 2, y - minOf(b.width, b.height) * k / 2) }) }; c.drawPath(cut, p); p.shader = null
            c.drawPath(cut, pen(INK, 18f)); c.drawPath(cut, pen(one(0xFFF0C04A, 0xFFF2647C, 0xFF62C08B, 0xFF6AA8F0), 9f))
        }
        fun owl(mood: Mood) {
            val f = one(0xFF8A6A4C, 0xFF6F7FA8, 0xFFA8794E, 0xFF7C6A9A); val x = 256f; val y = 220f
            for (q in listOf(-1f, 1f)) solid(poly(x + q * 52, y - 112, x + q * 122, y - 166, x + q * 126, y - 56), f)
            for (q in listOf(-1f, 1f)) { c.save(); if (mood in setOf(Mood.HAPPY, Mood.PARTY, Mood.GREET, Mood.SHOCK)) c.rotate(-q * 46, x + q * 128, y + 10); ball(x + q * 140, y + 62, 38f, 78f, dark(f)); c.restore() }
            ball(x, y + 26, 148f, 164f, f); ball(x, y + 98, 98f, 88f, light(f, 0.6f), 0f); for (r in 0..2) for (i in -r - 1..r + 1 step 2) arc(x + i * 21, y + 156 - r * 25, 13f, 11f, 20f, 140f, light(f, 0.12f), 6f)
            for (q in listOf(-1f, 1f)) ball(x + q * 58, y - 26, 66f, 66f, light(f, 0.75f), 5f); face(mood, x, y - 26, 1.18f, cheeks = false); solid(poly(x - 17, y - 14, x + 17, y - 14, x, y + 15), 0xFFF0A83A.toInt(), 5f)
            for (q in listOf(-1f, 1f)) for (i in -1..1) ball(x + q * 52 + i * 17, y + 190, 11f, 14f, 0xFFF0A83A.toInt(), 5f)
        }
        fun cat(mood: Mood) {
            val f = one(0xFFF0A45A, 0xFF8D94A6, 0xFF6C6684, 0xFFF2E6D4); val x = 256f; val y = 204f
            val tail = shape { moveTo(x + 92, 398f); cubicTo(x + 200, 410f, x + 196, 300f, x + 164, 268f) }; c.drawPath(tail, pen(INK, 46f)); c.drawPath(tail, pen(f, 32f)); ball(x, 356f, 112f, 76f, f)
            for (q in listOf(-1f, 1f)) { solid(poly(x + q * 40, y - 96, x + q * 118, y - 158, x + q * 128, y - 34), f); solid(poly(x + q * 68, y - 92, x + q * 108, y - 126, x + q * 112, y - 58), 0xFFF5A6B4.toInt(), 0f) }
            ball(x, y, 138f, 116f, f); for (i in -1..1) c.drawLine(x + i * 26, y - 106, x + i * 20, y - 74, pen(dark(f, 0.3f), 11f)); face(mood, x, y + 12, 1.1f); solid(poly(x - 11, y + 26, x + 11, y + 26, x, y + 38), 0xFFF0788C.toInt(), 0f)
            for (q in listOf(-1f, 1f)) for (i in 0..1) c.drawLine(x + q * 112, y + 34 + i * 18, x + q * 172, y + 26 + i * 30, pen(INK, 5f)); for (q in listOf(-1f, 1f)) ball(x + q * 44, 402f, 32f, 22f, light(f, 0.3f))
        }
        fun dragon(mood: Mood) {
            val f = one(0xFF5DB87A, 0xFFD9604E, 0xFF5B8FD6, 0xFF9A6AD0); val x = 256f; val y = 200f
            for (q in listOf(-1f, 1f)) solid(shape { moveTo(x + q * 84, 330f); lineTo(x + q * 206, 236f); quadTo(x + q * 190, 290f, x + q * 212, 326f); quadTo(x + q * 176, 326f, x + q * 172, 362f); quadTo(x + q * 130, 344f, x + q * 84, 376f); close() }, light(f, 0.3f))
            ball(x, 354f, 104f, 80f, f); ball(x, 368f, 64f, 60f, 0xFFFBE9B8.toInt(), 0f); for (i in 0..2) c.drawLine(x - 38, 348f + i * 20, x + 38, 348f + i * 20, pen(0xFFE8CF90.toInt(), 6f))
            for (q in listOf(-1f, 1f)) solid(shape { moveTo(x + q * 52, y - 94); quadTo(x + q * 78, y - 158, x + q * 122, y - 160); quadTo(x + q * 104, y - 118, x + q * 104, y - 62); close() }, 0xFFFBE9B8.toInt()); for (i in -1..1) solid(poly(x + i * 32 - 19, y - 98 + kotlin.math.abs(i) * 6, x + i * 32, y - 138, x + i * 32 + 19, y - 98 + kotlin.math.abs(i) * 6), dark(f))
            ball(x, y, 136f, 114f, f); face(mood, x, y + 4, 1.12f); for (q in listOf(-1f, 1f)) dot(x + q * 11, y + 26, 5f, dark(f, 0.5f)); if (mood == Mood.ANGRY) { fire(x + 160, y + 66, 38f) }
        }
        private fun fire(x: Float, y: Float, s: Float) { solid(shape { moveTo(x, y - s * 1.6f); cubicTo(x + s * 0.3f, y - s * 0.7f, x + s * 1.2f, y - s * 0.4f, x + s, y + s * 0.4f); cubicTo(x + s * 0.8f, y + s * 1.2f, x - s * 0.8f, y + s * 1.2f, x - s, y + s * 0.4f); cubicTo(x - s * 1.1f, y - s * 0.2f, x - s * 0.5f, y - s * 0.4f, x - s * 0.5f, y - s * 0.9f); cubicTo(x - s * 0.2f, y - s * 0.7f, x - s * 0.1f, y - s, x, y - s * 1.6f); close() }, 0xFFF58A33.toInt()) }
        fun flame(mood: Mood) { for (q in listOf(-1f, 1f)) { c.save(); c.rotate(q * 14, 256f, 392f); solid(shape { addRoundRect(130f, 374f, 382f, 412f, 18f, 18f, Path.Direction.CW) }, 0xFF8A5A38.toInt()); c.restore() }; fire(256f, 238f, 138f); val s = 88f; solid(shape { moveTo(262f, 146f); cubicTo(262f + s * 0.5f, 210f, 256f + s * 1.1f, 226f, 256f + s, 300f); cubicTo(256f + s * 0.8f, 380f, 256f - s * 0.8f, 380f, 256f - s, 300f); cubicTo(256f - s, 236f, 232f, 226f, 262f, 146f); close() }, 0xFFFFD45E.toInt(), 0f); face(mood, 256f, 292f, 0.95f) }
        fun potion(mood: Mood) {
            val f = one(0xFFE85A8A, 0xFF6BCB77, 0xFF6A9BF0, 0xFFB06AE8, 0xFFF0A03A); val glass = shape { moveTo(214f, 70f); lineTo(298f, 70f); lineTo(298f, 152f); cubicTo(420f, 184f, 432f, 404f, 316f, 416f); lineTo(196f, 416f); cubicTo(80f, 404f, 92f, 184f, 214f, 152f); close() }
            solid(glass, 0xFFE4F2F8.toInt(), 0f); c.save(); c.clipPath(glass); solid(shape { moveTo(60f, 214f); cubicTo(150f, 180f, 210f, 246f, 270f, 212f); cubicTo(330f, 182f, 390f, 226f, 450f, 204f); lineTo(450f, 430f); lineTo(60f, 430f); close() }, f, 0f); for (i in 0..8) dot(140f + rnd.nextFloat() * 230, 236f + rnd.nextFloat() * 160, 5f + rnd.nextFloat() * 9, light(f, 0.5f)); c.restore(); c.drawPath(glass, pen(INK, 9f))
            solid(shape { addRoundRect(202f, 34f, 310f, 82f, 14f, 14f, Path.Direction.CW) }, 0xFFB98A5A.toInt()); arc(170f, 290f, 40f, 78f, 150f, 80f, 0xCCFFFFFF.toInt(), 13f); face(mood, 256f, 300f, 1f)
        }
        fun mushroom(mood: Mood) {
            val f = one(0xFFE0483F, 0xFF8A5BC8, 0xFF3FA0A8, 0xFFE8873A); solid(shape { moveTo(172f, 220f); cubicTo(176f, 300f, 130f, 420f, 200f, 420f); lineTo(312f, 420f); cubicTo(382f, 420f, 336f, 300f, 340f, 220f); close() }, 0xFFFBEBD2.toInt())
            val cap = shape { moveTo(62f, 226f); cubicTo(66f, 20f, 446f, 20f, 450f, 226f); cubicTo(420f, 262f, 92f, 262f, 62f, 226f); close() }; solid(cap, f); c.save(); c.clipPath(cap); for ((x, y, r) in listOf(Triple(150f, 156f, 32f), Triple(256f, 104f, 38f), Triple(366f, 160f, 34f), Triple(222f, 206f, 20f), Triple(312f, 214f, 17f))) dot(x, y, r, 0xFFFFF6E4.toInt()); c.restore(); c.drawPath(cap, pen(INK, 7f)); face(mood, 256f, 318f, 0.92f)
        }
        /** A head with fur standing out all around it. */
        private fun shaggy(x: Float, y: Float, rx: Float, ry: Float, colour: Int, n: Int = 34, long: Float = 0.13f) = solid(shape { for (i in 0 until n * 2) { val a = i * PI / n; val k = if (i % 2 == 0) 1f + long * (0.7f + rnd.nextFloat() * 0.6f) else 0.97f; val px = x + (sin(a) * rx * k).toFloat(); val py = y - (cos(a) * ry * k).toFloat(); if (i == 0) moveTo(px, py) else lineTo(px, py) }; close() }, colour)
        /** Pim's kind: moss-green, bat ears, amber eyes, a pouch of buttons. */
        fun wight(mood: Mood) {
            val f = one(0xFF86AA48, 0xFF7E9E44, 0xFF97B352); val x = 256f; val y = 200f
            for (q in listOf(-1f, 1f)) { solid(shape { moveTo(x + q * 70, y - 72); quadTo(x + q * 128, y - 150, x + q * 204, y - 160); quadTo(x + q * 206, y - 60, x + q * 116, y - 4); close() }, f); solid(shape { moveTo(x + q * 98, y - 70); quadTo(x + q * 140, y - 122, x + q * 184, y - 138); quadTo(x + q * 180, y - 68, x + q * 122, y - 26); close() }, 0xFFE2A79A.toInt(), 0f) }
            shaggy(x, 360f, 96f, 66f, f, 26); ball(x, 372f, 56f, 44f, 0xFFCBD592.toInt(), 0f); c.drawPath(shape { moveTo(x - 70, 318f); quadTo(x, 392f, x + 74, 378f) }, pen(0xFF5A371D.toInt(), 11f)); ball(x + 84, 384f, 32f, 32f, 0xFF7A4E2A.toInt(), 6f); ball(x + 84, 384f, 14f, 14f, 0xFFF0C04A.toInt(), 4f); for (q in listOf(-4f, 4f)) dot(x + 84 + q, 384f, 2.6f, INK)
            shaggy(x, y, 134f, 108f, f); if (mood != Mood.COOL && mood != Mood.SHOCK && mood != Mood.LOVE) for (q in listOf(-1f, 1f)) ball(x + q * 52, y + 4, 38f, 38f, 0xFFF7B63A.toInt(), 5f)
            for (i in -1..1) solid(poly(x + i * 22 - 13, y - 98, x + i * 30, y - 146 + kotlin.math.abs(i) * 14, x + i * 22 + 13, y - 98), dark(f), 5f); face(mood, x, y + 6, 1.1f, cheeks = false); ball(x, y + 24, 10f, 7f, 0xFF4A3030.toInt(), 0f); for (q in listOf(-1f, 1f)) solid(poly(x + q * 14 - 6, y + 62, x + q * 14 + 6, y + 62, x + q * 14, y + 76), -1, 3f)
        }
        fun ghost(mood: Mood) {
            val f = one(0xFFF3F1FA, 0xFFDDEBFA, 0xFFE9E0FA); val x = 256f
            for (q in listOf(-1f, 1f)) { c.save(); c.rotate(if (mood in setOf(Mood.HAPPY, Mood.PARTY, Mood.GREET, Mood.SHOCK)) q * -52f else q * -14f, x + q * 120, 250f); ball(x + q * 142, 270f, 27f, 50f, f); c.restore() }
            solid(shape { moveTo(x - 136, 412f); cubicTo(x - 150, 200f, x - 134, 52f, x, 52f); cubicTo(x + 134, 52f, x + 150, 200f, x + 136, 412f); quadTo(x + 108, 372f, x + 76, 404f); quadTo(x + 38, 438f, x, 402f); quadTo(x - 38, 438f, x - 76, 404f); quadTo(x - 108, 372f, x - 136, 412f); close() }, f); arc(x - 74, 142f, 34f, 50f, 180f, 70f, -1, 13f); face(mood, x, 196f, 1.18f)
        }
        fun fox(mood: Mood) {
            val f = one(0xFFE8803A, 0xFFD96A2C, 0xFFB9C3D0); val x = 256f; val y = 206f; val tail = shape { moveTo(x + 70, 410f); cubicTo(x + 230, 420f, x + 236, 270f, x + 158, 246f); cubicTo(x + 176, 310f, x + 130, 330f, x + 70, 352f); close() }; solid(tail, f); c.save(); c.clipPath(tail); dot(x + 170, 254f, 44f, 0xFFFFF4E4.toInt()); c.restore(); c.drawPath(tail, pen(INK, 7f)); ball(x, 362f, 92f, 68f, f); ball(x, 376f, 50f, 46f, 0xFFFFF4E4.toInt(), 0f)
            for (q in listOf(-1f, 1f)) { solid(poly(x + q * 38, y - 92, x + q * 128, y - 170, x + q * 136, y - 30), f); solid(poly(x + q * 74, y - 92, x + q * 118, y - 136, x + q * 120, y - 58), dark(f, 0.65f), 0f) }
            val head = shape { moveTo(x, y + 112); cubicTo(x - 60, y + 110, x - 168, y + 60, x - 142, y - 26); cubicTo(x - 118, y - 122, x + 118, y - 122, x + 142, y - 26); cubicTo(x + 168, y + 60, x + 60, y + 110, x, y + 112); close() }; solid(head, f); c.save(); c.clipPath(head); for (q in listOf(-1f, 1f)) c.drawOval(x + q * 82 - 78, y + 18, x + q * 82 + 78, y + 138, fill(0xFFFFF4E4.toInt())); c.restore(); c.drawPath(head, pen(INK, 7f)); face(mood, x, y + 2, 1.12f); ball(x, y + 24, 13f, 9f, INK, 0f)
        }
        fun slime(mood: Mood) {
            val f = one(0xFF6FD08A, 0xFF66BDE8, 0xFFE886C0, 0xFFF0B04A); val x = 256f; for ((dx, dy, r) in listOf(Triple(-176f, 372f, 20f), Triple(182f, 388f, 15f), Triple(150f, 116f, 18f))) ball(x + dx, dy, r, r, f, 6f)
            solid(shape { moveTo(x - 178, 416f); cubicTo(x - 214, 330f, x - 150, 280f, x - 128, 200f); cubicTo(x - 100, 96f, x - 40, 116f, x - 18, 64f); cubicTo(x + 6, 116f, x + 104, 92f, x + 130, 204f); cubicTo(x + 150, 284f, x + 212, 330f, x + 178, 416f); close() }, f, 9f)
            for (i in 0..5) dot(x - 120 + rnd.nextFloat() * 240, 290f + rnd.nextFloat() * 100, 6f + rnd.nextFloat() * 11, light(f, 0.4f)); arc(x - 62, 206f, 42f, 72f, 170f, 74f, 0xDDFFFFFF.toInt(), 14f); face(mood, x, 250f, 1.24f)
        }
        /** A treasure chest that bites. */
        fun chest(mood: Mood) {
            val f = one(0xFF9A6238, 0xFF7E4A34, 0xFF4F6E8C); val gold = 0xFFF0C04A.toInt(); val x = 256f; for (i in -3..3) ball(x + i * 40, 184f + kotlin.math.abs(i) * 5, 28f, 26f, gold, 5f)
            solid(shape { moveTo(x - 176, 168f); cubicTo(x - 170, 40f, x + 170, 40f, x + 176, 168f); close() }, f, 9f); for (q in listOf(-1f, 1f)) solid(shape { moveTo(x + q * 96, 82f); lineTo(x + q * 128, 98f); lineTo(x + q * 134, 168f); lineTo(x + q * 98, 168f); close() }, gold, 5f)
            for (i in 0..7) solid(poly(x - 164 + i * 42, 166f, x - 130 + i * 42, 166f, x - 147 + i * 42, 196f), -1, 5f); solid(shape { addRoundRect(x - 172, 212f, x + 172, 416f, 20f, 20f, Path.Direction.CW) }, f, 9f); for (q in listOf(-1f, 1f)) c.drawRect(x + q * 134 - 16, 217f, x + q * 134 + 16, 411f, fill(gold)); c.drawRoundRect(x - 172, 212f, x + 172, 416f, 20f, 20f, pen(INK, 9f)); face(mood, x, 300f, 1.12f)
        }
        fun skull(mood: Mood) {
            val f = one(0xFFF4EDDC, 0xFFE8E2F2, 0xFFDFF0E2); val x = 256f; val y = 196f; for (q in listOf(-1f, 1f)) { c.save(); c.rotate(q * 32, x, 356f); solid(shape { addRoundRect(x - 176, 342f, x + 176, 370f, 14f, 14f, Path.Direction.CW) }, f, 7f); for (e in listOf(-1f, 1f)) for (d in listOf(-12f, 12f)) ball(x + e * 178, 356f + d, 16f, 16f, f, 6f); c.restore() }
            solid(shape { addRoundRect(x - 70, y + 60, x + 70, y + 164, 26f, 26f, Path.Direction.CW) }, f); for (i in -1..1) c.drawLine(x + i * 32, y + 128, x + i * 32, y + 162, pen(INK, 6f)); ball(x, y, 144f, 126f, f); if (mood != Mood.SHOCK && mood != Mood.LOVE && mood != Mood.COOL) for (q in listOf(-1f, 1f)) dot(x + q * 58, y + 10, 40f, dark(f, 0.24f)); face(mood, x, y + 14, 1.24f, cheeks = mood != Mood.ANGRY)
            for (k in 0..2) dot(x - 92 + k * 12, y - 78 + k * 4, 0.1f, INK); c.drawPath(shape { moveTo(x + 58, y - 116); lineTo(x + 46, y - 86); lineTo(x + 68, y - 70); lineTo(x + 56, y - 48) }, pen(dark(f, 0.5f), 6f))
        }
        fun die(mood: Mood) {
            val f = one(0xFF7A4FC0, 0xFFC0444E, 0xFF2F8A7A, 0xFF3D66B8); val x = 256f; val y = 220f; val o = List(6) { i -> val a = i * PI / 3 - PI / 2; x + (cos(a) * 186).toFloat() to y + (sin(a) * 186).toFloat() }; val t = listOf(x to y - 118, x + 118 to y + 80, x - 118 to y + 80)
            solid(poly(*o.flatMap { listOf(it.first, it.second) }.toFloatArray()), f, 10f); fun side(k: Float, vararg q: Pair<Float, Float>) { val s = poly(*q.flatMap { listOf(it.first, it.second) }.toFloatArray()); c.drawPath(s, fill(if (k > 0) light(f, k) else dark(f, -k))); c.drawPath(s, pen(INK, 6f)) }
            side(0.22f, o[0], o[1], t[0]); side(0.3f, o[5], o[0], t[0]); side(-0.1f, o[1], t[1], t[0]); side(0.1f, o[5], t[0], t[2]); side(-0.25f, o[1], o[2], t[1]); side(-0.12f, o[4], o[5], t[2]); side(-0.4f, o[2], o[3], t[1]); side(-0.32f, o[3], o[4], t[2]); side(-0.45f, o[3], t[2], t[1]); side(0.14f, t[0], t[1], t[2])
            p.typeface = Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER; p.textSize = 50f; c.drawText(if (mood in setOf(Mood.SAD, Mood.SHOCK)) "1" else "20", x, y - 44, fill(0xFFFFE9A0.toInt())); face(mood, x, y + 24, 0.86f, INK)
        }
    }
}
