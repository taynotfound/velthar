package app.velthar.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import app.velthar.ui.street.indoors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * Places that look nothing like their name in other worlds: a kitchen seen by somebody as tall as a thumb, and a garden
 * rolled up into a wheel aboard the Morning Glow. The walkable ones are in street/TinyTown.kt and street/RingTown.kt.
 */

/** Paints [room] the way it is in [world]; false when it is a room like everywhere. */
internal fun Scene.elsewhere(room: Room, world: String): Boolean {
    when {
        world == "winzig" && room != Room.SHOP -> walkAs(room, world).let { if (it?.first == Room.GARDEN) giantsGarden() else giantsKitchen() }
        world == "sternfahrt" && room == Room.GARDEN -> gardenRing()
        world == "sternfahrt" && room.indoors && room !in setOf(Room.STARSHIP, Room.CORRIDOR, Room.CAVE, Room.DUNGEON) -> { aboard = true; return false }
        (world == "neonia" || world == "halvern") && room.indoors -> { city = true; return false }
        else -> return false
    }
    return true
}

private val WOOD = Color(0xFFB57B4A); private val CREAM = Color(0xFFF0E2C2); private val RED = Color(0xFFC2473B); private val STEEL = Color(0xFFDDE3E8)

// ---- the rooms aboard: what is wood and stone elsewhere is plate, pipe and glass here

/** Painted plates with rivets and patches, a stripe in the colour of the ring, pipes under the ceiling, a floor of steel. */
internal fun Scene.hull() { val wall = listOf(Color(0xFFDDD6C2), Color(0xFFB4C8BC), Color(0xFFBCC7D4), Color(0xFFD8BFA8))[Math.floorMod(seed, 4)]; val ring = listOf(Color(0xFFD98A3D), Color(0xFF4F9A8C), Color(0xFFC25B4A), Color(0xFF5E86B8))[Math.floorMod(seed / 5, 4)]; val rnd = Random(seed)
    rect(0f, 0f, w, fl, wall); val n = 7
    repeat(3) { val x = w * (0.06f + rnd.nextFloat() * 0.8f); val y = u * (1.5f + rnd.nextFloat() * 1.7f); val pw = u * (0.8f + rnd.nextFloat() * 0.6f); round(x, y, pw, u * 0.65f, u * 0.06f, listOf(ring, Color(0xFFA9B4C2), Color(0xFF9A7B5E))[it]); for (a in listOf(0.1f, 0.9f)) for (b in listOf(0.18f, 0.82f)) dot(x + pw * a, y + u * 0.65f * b, u * 0.035f, sh(wall, 0.45f)) }
    for (i in 0..n) { val x = w * i / n; line(x, u * 0.6f, x, fl, u * 0.05f, sh(wall, 0.18f)); for (k in 0..5) dot(x + u * 0.11f, u * 0.9f + k * (fl - u * 1.2f) / 5, u * 0.032f, sh(wall, 0.3f)) }
    rect(0f, fl - u * 1.45f, w, u * 1.45f, sh(wall, 0.24f)); rect(0f, fl - u * 1.6f, w, u * 0.18f, ring)
    rect(0f, 0f, w, u * 0.5f, Color(0xFF7C8AA0)); for (i in 0..8) { val x = w * (i + 0.5f) / 9f; val out = (x - w / 2) * 0.12f; poly(Color(0xFF66738A), x - u * 0.14f, u * 0.5f, x + u * 0.14f, u * 0.5f, x + out + u * 0.22f, 0f, x + out - u * 0.22f, 0f) }
    for ((y, r, c) in listOf(Triple(u * 0.75f, u * 0.13f, Color(0xFFB98A3A)), Triple(u * 1.03f, u * 0.08f, Color(0xFF8E9BAE)))) { rect(0f, y - r, w, r * 2, c); line(0f, y - r * 0.4f, w, y - r * 0.4f, r * 0.35f, li(c, 0.35f)); for (i in 0..4) round(w * (0.1f + i * 0.2f), y - r * 1.4f, u * 0.14f, r * 2.8f, u * 0.03f, sh(c, 0.3f)) }
    // The floor: plates running towards you.
    val floor = Color(0xFF737D8C); rect(0f, fl, w, h - fl, floor); for (i in -8..8) line(w / 2 + i * w * 0.1f, fl, w / 2 + i * w * 0.2f, h, u * 0.03f, sh(floor, 0.35f)); for (k in 1..3) { val y = fl + (h - fl) * k * k / 10f; line(0f, y, w, y, u * 0.03f, sh(floor, 0.35f)) }; rect(0f, fl, w, u * 0.09f, sh(floor, 0.45f)) }
/** The houses across the street, their windows lit when it gets dark. */
internal fun Scene.skyline(l: Float, y: Float, ww: Float, wh: Float) { val rnd = Random(seed + l.toInt()); val far = lerp(Color(0xFF9AA6B8), Color(0xFF1A2238), t); val near = lerp(Color(0xFF8A6A60), Color(0xFF10162A), t)
    for ((k, c) in listOf(far, near).withIndex()) { var x = l - ww * 0.1f; while (x < l + ww) { val bw = ww * (0.2f + rnd.nextFloat() * 0.14f); val top = y + wh * (if (k == 0) 0.08f + rnd.nextFloat() * 0.3f else 0.42f + rnd.nextFloat() * 0.24f); val tone = lerp(c, Color.White, rnd.nextFloat() * 0.12f); d.drawRect(tone, Offset(x, top), Size(bw + 1f, y + wh - top))
        val cols = 3; val cw = bw / (cols * 2 + 1); var r = top + cw * 1.2f; while (r < y + wh) { for (i in 0 until cols) { val on = rnd.nextFloat() < 0.25f + t * 0.35f; d.drawRect(if (on && t > 0.35f) listOf(Color(0xFFFFD27A), Color(0xFFFFE9B8), Color(0xFF8FE3F0))[rnd.nextInt(3)] else lerp(tone, if (t > 0.5f) Color.Black else Color.White, 0.22f), Offset(x + cw * (1 + i * 2), r), Size(cw, cw * 1.3f)) }; r += cw * 2.5f }
        x += bw + (if (k == 1) ww * 0.05f else 0f) } } }
internal fun Scene.pendants(x: Float, y: Float, r: Float) { for (i in -1..1) { val px = x + i * r * 0.9f; val c = DYES[Math.floorMod(seed + i, DYES.size)]; line(px, 0f, px, y - u * 0.2f, u * 0.035f, Color(0xFF3A3A42)); poly(c, px - u * 0.1f, y - u * 0.24f, px + u * 0.1f, y - u * 0.24f, px + u * 0.36f, y + u * 0.1f, px - u * 0.36f, y + u * 0.1f); d.drawOval(Color(0xFFFFEBC0), Offset(px - u * 0.2f, y + u * 0.02f), Size(u * 0.4f, u * 0.18f)); light(px, y + u * 0.2f, u * 2.4f) } }
/** A round window with a steel rim, and behind it nothing but stars. */
internal fun Scene.porthole(x: Float, y: Float, r: Float) { val rim = Color(0xFF8D9AB2); dot(x, y, r * 1.24f, sh(rim, 0.3f)); dot(x, y, r * 1.18f, rim); d.drawCircle(Color(0xFF060A16), r, Offset(x, y)); val rnd = Random(seed + x.toInt())
    repeat(22) { val a = rnd.nextFloat() * 6.283f; val q = r * 0.92f * kotlin.math.sqrt(rnd.nextFloat()); d.drawCircle(if (it % 7 == 0) Color(0xFFFFD9A8) else Color.White.copy(alpha = 0.5f + 0.5f * rnd.nextFloat()), u * (0.015f + rnd.nextFloat() * 0.03f), Offset(x + cos(a) * q, y + sin(a) * q)) }
    d.drawArc(Color.White.copy(alpha = 0.22f), 195f, 70f, false, Offset(x - r * 0.84f, y - r * 0.84f), Size(r * 1.68f, r * 1.68f), style = Stroke(u * 0.09f, cap = StrokeCap.Round))
    for (i in 0..7) { val a = i * 0.7854f + 0.39f; dot(x + cos(a) * r * 1.1f, y + sin(a) * r * 1.1f, u * 0.05f, sh(rim, 0.45f)) } }
internal fun Scene.tubeLight(x: Float, r: Float) { round(x - r, u * 1.18f, r * 2, u * 0.2f, u * 0.08f, Color(0xFF8E9BAE)); d.drawRoundRect(Color(0xFFFFF0D0), Offset(x - r * 0.92f, u * 1.32f), Size(r * 1.84f, u * 0.13f), androidx.compose.ui.geometry.CornerRadius(u * 0.06f)); light(x, u * 1.5f, u * 3.4f) }
/** The boiler that keeps the room warm; larger, it melts metal. */
internal fun Scene.boiler(x: Float, k: Float = 1f) { val c = Color(0xFFC9703F); val rim = Color(0xFFB9C2CE); val bw = u * 2f * k; val top = fl - u * 2.9f * k; for (q in listOf(-0.34f, 0.34f)) { d.drawRect(across(Color(0xFFB98A3A), x + bw * q - u * 0.13f, x + bw * q + u * 0.13f), Offset(x + bw * q - u * 0.13f, u * 0.75f), Size(u * 0.26f, top - u * 0.75f)); round(x + bw * q - u * 0.19f, top - u * 0.5f, u * 0.38f, u * 0.16f, u * 0.03f, rim) }
    round(x - bw / 2, top, bw, fl - top, u * 0.14f, c); round(x - bw * 0.56f, top - u * 0.1f, bw * 1.12f, u * 0.24f, u * 0.05f, rim); rect(x - bw * 0.54f, fl - u * 0.2f, bw * 1.08f, u * 0.24f, sh(rim, 0.45f))
    val cy = (top + fl) / 2 + u * 0.12f; val r = bw * 0.33f; dot(x, cy, r * 1.2f, rim); d.drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE7A0), Color(0xFFFF8A34), Color(0xFFB4401A)), Offset(x, cy + r * 0.3f), r * 1.2f), r, Offset(x, cy)); for (i in -1..1) line(x + i * r * 0.5f, cy - r * 0.86f, x + i * r * 0.5f, cy + r * 0.86f, u * 0.07f, sh(rim, 0.5f))
    dot(x + bw * 0.36f, top + u * 0.42f, u * 0.17f, Color(0xFFF3EFE2)); line(x + bw * 0.36f, top + u * 0.42f, x + bw * 0.36f + u * 0.09f, top + u * 0.34f, u * 0.03f, RED); light(x, cy, u * 3.8f, 1.1f) }

private fun Scene.giantsKitchen() {
    fl = h * 0.56f; dim = 0.5f
    rect(0f, 0f, w, fl, Color(0xFFE6CF9E))
    // Far away, like mountains: the cupboards and the stove with its little window.
    rect(0f, h * 0.1f, w * 0.34f, fl - h * 0.1f, Color(0xFF7FA39B)); for (i in 0..2) { round(w * (0.015f + i * 0.108f), h * 0.15f, w * 0.095f, fl - h * 0.24f, u * 0.12f, Color(0xFF93B5AC)); dot(w * (0.098f + i * 0.108f), h * 0.33f, u * 0.13f, Color(0xFFD9B45A)) }
    rect(w * 0.62f, h * 0.06f, w * 0.38f, fl - h * 0.06f, Color(0xFFE9E3D6)); round(w * 0.69f, h * 0.2f, w * 0.22f, h * 0.2f, u * 0.15f, Color(0xFF3A2A24)); d.drawRoundRect(Brush.radialGradient(listOf(Color(0xFFFFB65A), Color(0xFFB4501E).copy(alpha = 0.5f)), Offset(w * 0.8f, h * 0.32f), w * 0.13f), Offset(w * 0.705f, h * 0.22f), Size(w * 0.19f, h * 0.16f), androidx.compose.ui.geometry.CornerRadius(u * 0.1f)); rect(w * 0.68f, h * 0.15f, w * 0.24f, u * 0.14f, Color(0xFFB9BEC4))
    rect(0f, fl - h * 0.05f, w, h * 0.05f, Color(0xFF6B4F3A))
    // Tiles as large as fields.
    val rows = 6
    fun row(i: Int) = fl + (h - fl) * (i / rows.toFloat()).let { it * it * 0.75f + it * 0.25f }
    fun col(k: Int, y: Float) = w / 2 + (k * w * 0.2f) * (0.42f + 1.5f * (y - fl) / (h - fl))
    rect(0f, fl, w, h - fl, Color(0xFF9C9384))
    for (r in 0 until rows) for (k in -7..6) { val y0 = row(r) + u * 0.015f; val y1 = row(r + 1) - u * 0.03f; val g = u * 0.03f; poly(if ((r + k).mod(2) == 0) CREAM else Color(0xFF8FB0B8), col(k, y0) + g, y0, col(k + 1, y0) - g, y0, col(k + 1, y1) - g, y1, col(k, y1) + g, y1) }
    // The cat. It has seen you, of course.
    val c0 = u * 0.78f; val cx = w * 0.4f; val fur = Color(0xFFC98A4B); val cy = fl - h * 0.02f; shadow(cx, fl + c0 * 0.15f, c0 * 1.7f)
    oval(cx - c0 * 1.35f, cy - c0 * 2.1f, c0 * 2.7f, c0 * 2.3f, fur); oval(cx - c0 * 0.95f, cy - c0 * 3.5f, c0 * 1.9f, c0 * 1.65f, li(fur, 0.05f))
    for (q in listOf(-1f, 1f)) { poly(fur, cx + q * c0 * 0.88f, cy - c0 * 2.95f, cx + q * c0 * 0.8f, cy - c0 * 4f, cx + q * c0 * 0.2f, cy - c0 * 3.4f); poly(Color(0xFFE8B7A0), cx + q * c0 * 0.74f, cy - c0 * 3.1f, cx + q * c0 * 0.7f, cy - c0 * 3.72f, cx + q * c0 * 0.36f, cy - c0 * 3.36f)
        val o = Offset(cx + q * c0 * 0.4f, cy - c0 * 2.75f); if (clock % 6f > 0.16f) { d.drawCircle(Color(0xFFCBE06A), c0 * 0.22f, o); d.drawOval(Color(0xFF1C1A16), Offset(o.x - c0 * 0.06f, o.y - c0 * 0.19f), Size(c0 * 0.12f, c0 * 0.38f)) } else line(o.x - c0 * 0.2f, o.y, o.x + c0 * 0.2f, o.y, c0 * 0.05f, sh(fur, 0.5f))
        for (i in 0..1) line(cx + q * c0 * 0.2f, cy - c0 * (2.36f - i * 0.1f), cx + q * c0 * 1.25f, cy - c0 * (2.5f - i * 0.28f), c0 * 0.025f, CREAM); oval(cx + q * c0 * 0.65f - c0 * 0.36f, cy - c0 * 0.28f, c0 * 0.72f, c0 * 0.42f, li(fur, 0.12f)) }
    poly(Color(0xFFD9776C), cx - c0 * 0.11f, cy - c0 * 2.5f, cx + c0 * 0.11f, cy - c0 * 2.5f, cx, cy - c0 * 2.36f)
    // Legs of the table like towers, and the cloth hanging down like a cloud with a hem.
    for ((x, k) in listOf(w * 0.2f to 1.15f, w * 0.79f to 1f)) { val b = fl + (h - fl) * 0.24f * k; shadow(x, b, u * 1.5f); d.drawRect(across(WOOD, x - u * 0.62f * k, x + u * 0.62f * k), Offset(x - u * 0.62f * k, 0f), Size(u * 1.24f * k, b)); round(x - u * 0.8f * k, b - u * 0.55f, u * 1.6f * k, u * 0.62f, u * 0.25f, WOOD); round(x - u * 0.76f * k, h * 0.24f, u * 1.52f * k, u * 0.36f, u * 0.18f, li(WOOD, 0.08f)) }
    val hem = h * 0.17f; d.drawPath(Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, hem); val n = 12; for (i in n - 1 downTo 0) quadraticTo(w * (i + 0.5f) / n, hem + u * 0.42f, w * i / n, hem); close() }, down(LINEN, 0f, hem))
    var x = 0f; while (x < w) { d.drawRect(c(RED).copy(alpha = 0.5f), Offset(x, 0f), Size(u * 0.42f, hem)); x += u * 0.95f }; for (i in 0..1) d.drawRect(c(RED).copy(alpha = 0.5f), Offset(0f, hem * (0.18f + i * 0.46f)), Size(w, u * 0.34f))
    // What fell down and was never swept up.
    val sy = h * 0.8f; val sx = w * 0.075f; shadow(sx, sy, u * 0.9f); round(sx - u * 0.75f, sy - u * 0.3f, u * 1.5f, u * 0.32f, u * 0.14f, WOOD); rect(sx - u * 0.56f, sy - u * 1.35f, u * 1.12f, u * 1.1f, Color(0xFF3E7CB1)); for (i in 0..4) line(sx - u * 0.55f, sy - u * (0.42f + i * 0.2f), sx + u * 0.55f, sy - u * (0.48f + i * 0.2f), u * 0.035f, Color(0xFF2C5C86)); round(sx - u * 0.75f, sy - u * 1.6f, u * 1.5f, u * 0.32f, u * 0.14f, li(WOOD, 0.1f))
    val bx = w * 0.93f; val by = h * 0.86f; shadow(bx, by + u * 0.1f, u * 0.8f); oval(bx - u * 0.75f, by - u * 0.32f, u * 1.5f, u * 0.5f, Color(0xFF2E6E50)); oval(bx - u * 0.7f, by - u * 0.4f, u * 1.4f, u * 0.46f, Color(0xFF3E8A66)); for (q in listOf(-0.2f, 0.2f)) for (r in listOf(-0.05f, 0.05f)) oval(bx + u * (q - 0.07f), by - u * (0.21f + r), u * 0.14f, u * 0.06f, Color(0xFF1F4A37))
    line(w * 0.6f, h * 0.74f, w * 0.73f, h * 0.7f, u * 0.3f, Color(0xFFE2B23C)); line(w * 0.595f, h * 0.742f, w * 0.57f, h * 0.75f, u * 0.2f, CREAM); line(w * 0.565f, h * 0.752f, w * 0.558f, h * 0.754f, u * 0.09f, Color(0xFF3A3436)); line(w * 0.735f, h * 0.698f, w * 0.75f, h * 0.693f, u * 0.3f, Color(0xFFE39AA6))
    val rnd = Random(seed + 5); repeat(12) { dot(w * rnd.nextFloat(), fl + (h - fl) * (0.3f + 0.65f * rnd.nextFloat()), u * (0.05f + 0.07f * rnd.nextFloat()), Color(0xFFD9A566)) }
    light(w * 0.8f, h * 0.32f, u * 3f)
}

private fun Scene.giantsGarden() {
    open(0.6f, hills = false)
    // A fence of planks up to the clouds, then stalk behind stalk.
    for (i in 0..13) { val x = w * i / 13f - w * 0.03f; round(x, h * 0.2f + (i % 3) * u * 0.12f, w * 0.066f, fl - h * 0.16f, u * 0.2f, lerp(Color(0xFFC9B79A), sky, 0.35f)) }
    val rnd = Random(seed + 11); fun blade(x: Float, y: Float, tall: Float, wide: Float, color: Color) { val bend = (rnd.nextFloat() - 0.5f) * tall * 0.6f + sin(clock * 0.8f + x) * u * 0.08f; d.drawPath(Path().apply { moveTo(x - wide / 2, y); quadraticTo(x - wide / 2 + bend * 0.2f, y - tall * 0.6f, x + bend, y - tall); quadraticTo(x + wide / 2 + bend * 0.3f, y - tall * 0.5f, x + wide / 2, y); close() }, down(color, y - tall, y)) }
    for (i in 0..34) blade(w * (i + rnd.nextFloat()) / 34f, fl + u * 0.5f, u * (3f + rnd.nextFloat() * 2f), u * 0.34f, lerp(land.leafLight, sky, 0.3f)); for (i in 0..22) blade(w * (i + rnd.nextFloat()) / 22f, fl + u * 1.1f, u * (3.2f + rnd.nextFloat() * 2.4f), u * 0.46f, land.leaf)
    fun daisy(x: Float, foot: Float, y: Float, r: Float, petal: Color) { line(x + r * 0.2f, foot, x, y, r * 0.2f, sh(land.leaf, 0.1f)); for (i in 0..11) { val a = i * PI.toFloat() / 6 + 0.1f; d.drawLine(c(if (i % 2 == 0) petal else sh(petal, 0.07f)), Offset(x + cos(a) * r * 0.3f, y + sin(a) * r * 0.22f), Offset(x + cos(a) * r, y + sin(a) * r * 0.72f), r * 0.38f, StrokeCap.Round) }; oval(x - r * 0.34f, y - r * 0.27f, r * 0.68f, r * 0.54f, Color(0xFFF0BE3E)) }
    daisy(w * 0.24f, fl + u * 1.6f, h * 0.24f, u * 1.35f, Color(0xFFFBF7EC)); daisy(w * 0.62f, fl + u * 1.3f, h * 0.16f, u * 1.1f, Color(0xFFE6A3BE)); daisy(w * 0.41f, fl + u * 1.1f, h * 0.38f, u * 0.8f, Color(0xFFFBF7EC))
    // The snail is the size of a carriage and in no hurry.
    val sx = w * 0.78f + sin(clock * 0.05f) * u * 0.6f; val sy = h * 0.82f; shadow(sx, sy, u * 2f); round(sx - u * 1.9f, sy - u * 0.5f, u * 3.6f, u * 0.55f, u * 0.27f, Color(0xFFCDB08C)); line(sx - u * 1.6f, sy - u * 0.4f, sx - u * 1.85f, sy - u * 1.35f, u * 0.4f, Color(0xFFCDB08C)); for (q in listOf(-0.3f, 0.12f)) { line(sx - u * 1.85f, sy - u * 1.4f, sx - u * (1.85f - q), sy - u * 2f, u * 0.09f, Color(0xFFCDB08C)); dot(sx - u * (1.85f - q), sy - u * 2.05f, u * 0.13f, Color(0xFF3A2F2A)) }
    dot(sx + u * 0.2f, sy - u * 1.35f, u * 1.2f, Color(0xFFB4713E)); for ((r, dx) in listOf(0.92f to 0.06f, 0.62f to 0.02f, 0.32f to 0f)) d.drawCircle(c(Color(0xFF7E4A26)), u * r, Offset(sx + u * (0.2f + dx), sy - u * 1.35f), style = Stroke(u * 0.13f))
    // A drop as large as your head, a ladybird the size of a dog.
    val o = Offset(w * 0.33f, h * 0.87f); d.drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color(0xFF9CD3EE).copy(alpha = 0.55f), Color(0xFF4F8FB4).copy(alpha = 0.7f)), o - Offset(u * 0.2f, u * 0.25f), u * 0.75f), u * 0.6f, o); d.drawCircle(Color.White.copy(alpha = 0.9f), u * 0.11f, o - Offset(u * 0.22f, u * 0.26f))
    val lx = w * 0.12f; val ly = h * 0.86f; shadow(lx, ly, u * 0.9f); dot(lx + u * 0.62f, ly - u * 0.32f, u * 0.3f, Color(0xFF2A2226)); d.drawArc(down(Color(0xFFD23B32), ly - u * 0.95f, ly), 180f, 180f, true, Offset(lx - u * 0.8f, ly - u * 0.95f), Size(u * 1.5f, u * 1.8f)); line(lx - u * 0.05f, ly - u * 0.93f, lx - u * 0.05f, ly - u * 0.05f, u * 0.05f, Color(0xFF2A2226)); for ((x, y) in listOf(-0.42f to 0.35f, 0.3f to 0.4f, -0.3f to 0.68f, 0.18f to 0.7f)) dot(lx + u * x, ly - u * y, u * 0.1f, Color(0xFF2A2226))
}

private fun Scene.gardenRing() {
    fl = h * 0.62f; dim = 0.6f; val mx = w / 2; val my = h * 0.02f; val rx = w * 0.56f; val ry = h * 0.6f
    fun at(a: Float, k: Float) = Offset(mx + cos(a) * rx * k, my + sin(a) * ry * k)
    // Outside: stars and the world of ice. The glass is as high as the wheel.
    d.drawRect(Color(0xFF080C1A), size = d.size); val rnd = Random(seed + 4); repeat(120) { d.drawCircle(Color.White.copy(alpha = 0.4f + 0.6f * rnd.nextFloat()), u * (0.02f + 0.035f * rnd.nextFloat()), Offset(rnd.nextFloat() * w, rnd.nextFloat() * fl)) }
    val o = Offset(w * 0.68f, h * 0.24f); d.drawCircle(Brush.radialGradient(listOf(Color(0xFFD6ECF6), Color(0xFF6FA6C8), Color(0xFF182742)), o - Offset(u * 0.6f, u * 0.6f), u * 2.2f), u * 1.5f, o)
    // The land climbs on both sides: fields between two arcs, each a little farther up the wheel.
    val crops = listOf(Color(0xFF7FA34A), Color(0xFFC9B14E), Color(0xFF5C8F4E), Color(0xFF9DB85C), Color(0xFFB98A4A), Color(0xFFA9809C)); val n = 26
    for ((ring, ks) in listOf(0.8f to 0.92f, 0.92f to 1.12f, 1.12f to 1.6f, 1.6f to 2.6f).withIndex()) for (i in -4 until n + 4) { val a = PI.toFloat() * i / n; val e = PI.toFloat() * (i + 1) / n + 0.004f; val p = at(a, ks.first); val q = at(e, ks.first); val r = at(e, ks.second); val s = at(a, ks.second)
        val base = if (ring == 3 || i in 11..14) land.near else crops[(i * 5 + ring * 2 + seed).mod(crops.size)]; val far = lerp(base, Color(0xFFDDE9D8), 0.32f - ring * 0.1f); poly(far, p.x, p.y, q.x, q.y, r.x, r.y, s.x, s.y)
        if (ring in 1..2 && i !in 11..14) for (f in 1..3) { val g = ks.first + (ks.second - ks.first) * f / 4f; val x = at(a + 0.012f, g); val y = at(e - 0.016f, g); line(x.x, x.y, y.x, y.y, u * 0.05f * ring, sh(far, 0.12f)) } }
    // The rim of the glass, its spokes, and the tube of light in the middle.
    for (i in 0..12) { val a = PI.toFloat() * i / 12; val p = at(a, 0.16f); val q = at(a, 0.8f); line(p.x, p.y, q.x, q.y, u * 0.09f, STEEL) }
    for ((k, lw) in listOf(0.8f to 0.2f, 0.5f to 0.08f)) d.drawArc(c(STEEL), 0f, 180f, false, Offset(mx - rx * k, my - ry * k), Size(rx * k * 2, ry * k * 2), style = Stroke(u * lw))
    d.drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3D0).copy(alpha = 0.95f - 0.45f * t), Color(0xFFFFE3A0).copy(alpha = 0.3f - 0.15f * t), Color.Transparent), Offset(mx, my), u * 5f), u * 5f, Offset(mx, my)); d.drawCircle(Color(0xFFFFFBEA), u * 0.75f, Offset(mx, my))
    // Trees stand on the wheel, so they lean towards the middle.
    fun tree(a: Float, k: Float, size: Float, crown: Color) { val p = at(a, k); val v = Offset(mx - p.x, (my - p.y) * (rx / ry) * 0.55f).let { it / it.getDistance() }; val top = p + v * (size * 1.5f); d.drawLine(c(Color(0xFF7A5638)), p, top, size * 0.22f, StrokeCap.Round); d.drawCircle(c(crown), size * 0.72f, top + v * (size * 0.3f)); d.drawCircle(c(li(crown, 0.12f)), size * 0.46f, top + v * (size * 0.52f) - Offset(size * 0.18f, 0f)) }
    for (i in 0..12) if (i !in 5..7) tree(PI.toFloat() * (i + 0.35f) / 13f + 0.03f, 0.93f + (i % 2) * 0.05f, u * (0.42f + i % 3 * 0.08f), if (i % 4 == 1) Color(0xFFEFB0C2) else if (i % 2 == 0) land.leaf else land.leafLight)
    // The path to you, the brook beside it, the houses of glass.
    val y0 = at(PI.toFloat() / 2, 0.8f).y; poly(Color(0xFFD9C9A8), mx - u * 0.3f, y0, mx + u * 0.3f, y0, mx + u * 2.4f, h, mx - u * 2.4f, h); poly(Color(0xFF5FAFC8), mx + u * 1.2f, y0 + u * 0.05f, mx + u * 1.55f, y0 + u * 0.05f, mx + u * 6.2f, h, mx + u * 4.6f, h)
    for (i in 0..5) { val q = (i / 6f + clock * 0.05f) % 1f; val y = y0 + (h - y0) * (0.1f + 0.85f * q); line(mx + u * (1.3f + 3.7f * q), y, mx + u * (1.45f + 4.2f * q), y, u * 0.035f, Color.White) }
    for ((x, k) in listOf(mx - w * 0.2f to 1f, mx - w * 0.36f to 1.35f)) { val by = h * (0.6f + 0.17f * k); val r = u * 1.15f * k; shadow(x, by, r * 1.2f); d.drawArc(Color(0xFFD98BE8).copy(alpha = 0.34f), 180f, 180f, true, Offset(x - r, by - r), Size(r * 2, r * 2)); for (i in 0..4) dot(x - r * 0.7f + i * r * 0.35f, by - r * 0.16f, r * 0.19f, if (i % 2 == 0) land.leaf else land.leafLight); for (s in listOf(1f, 0.62f, 0.22f)) d.drawArc(c(STEEL), 180f, 180f, false, Offset(x - r * s, by - r), Size(r * 2 * s, r * 2), style = Stroke(u * 0.09f)); line(x - r, by, x + r, by, u * 0.12f, STEEL); light(x, by - r * 0.4f, r * 1.8f) }
    for (i in 0..2) { val bx = w * (0.8f + i * 0.07f); val by = h * (0.84f + i * 0.03f); val col = listOf(Color(0xFFE9C46A), STEEL, Color(0xFFE2A07C))[i]; shadow(bx, by, u * 0.6f); round(bx - u * 0.42f, by - u * 0.9f, u * 0.84f, u * 0.88f, u * 0.07f, col); rect(bx - u * 0.48f, by - u * 1f, u * 0.96f, u * 0.13f, sh(col, 0.2f)); rect(bx - u * 0.2f, by - u * 0.2f, u * 0.4f, u * 0.07f, Color(0xFF3A3029)) }
    for (i in 0..8) { val x = w * 0.86f + sin(clock * 1.3f + i * 2.1f) * u * 1.8f; val y = h * 0.7f + cos(clock * 1.7f + i * 1.3f) * u * 0.9f; dot(x, y, u * 0.06f, Color(0xFFF7D65A)) }
}
