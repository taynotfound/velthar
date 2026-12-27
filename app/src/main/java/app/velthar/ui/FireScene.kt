package app.velthar.ui

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.data.*
import kotlin.math.*
import kotlin.random.Random

private val EMBER = Color(0xFFFF9A3C)
/** Seconds that run on while the scene is on screen; read only while drawing, so nothing else is redone. */
@Composable
private fun rememberSeconds(): State<Float> { val t = remember { mutableFloatStateOf(0f) }; LaunchedEffect(Unit) { val from = withInfiniteAnimationFrameNanos { it }; while (true) withInfiniteAnimationFrameNanos { t.floatValue = (it - from) / 1e9f } }; return t }
/** How bright the fire burns right now, around 1. */
private fun flicker(t: Float) = 1f + 0.07f * sin(t * 7.3f) + 0.05f * sin(t * 12.7f + 1f) + 0.04f * sin(t * 3.1f + 2f)

/** The clearing at night: everyone sits in the light of the fire, and whoever spoke last leans into it. */
@Composable
internal fun FireScene(members: List<Character>, speaker: String?, modifier: Modifier = Modifier) {
    val time = rememberSeconds(); val stars = remember { val r = Random(7); List(46) { floatArrayOf(r.nextFloat(), r.nextFloat() * 0.55f, 0.5f + r.nextFloat(), r.nextFloat() * 6f) }.filter { abs(it[0] - 0.83f) > 0.06f || abs(it[1] - 0.17f) > 0.12f } }
    val sitting = members.take(4); val names = sitting.joinToString(", ") { shortName(it) }
    Box(modifier.clip(MaterialTheme.shapes.extraLarge).semantics { contentDescription = tr("$names am Lagerfeuer", "$names at the campfire") }) {
        Canvas(Modifier.matchParentSize()) { val t = time.value; val f = flicker(t); night(stars, t); woods(); ground(f); fire(Offset(size.width / 2, size.height * 0.80f), size.height * 0.40f, t, f) }
        // Seats to both sides of the fire, the outer ones a little further back.
        sitting.forEachIndexed { i, c -> val left = i % 2 == 0; val outer = i >= 2; val x = (if (outer) 0.12f else 0.29f).let { if (left) it else 1 - it }; val y = if (outer) 0.50f else 0.60f; val on = c.name == speaker
            Column(Modifier.layout { m, box -> val p = m.measure(box.copy(minWidth = 0, minHeight = 0)); layout(box.maxWidth, box.maxHeight) { p.place((box.maxWidth * x - p.width / 2).roundToInt(), (box.maxHeight * y - p.height / 2f).roundToInt()) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clip(CircleShape).drawWithContent { drawContent(); val f = flicker(time.value); val warm = size.width * if (left) 1.05f else -0.05f
                    drawRect(Color(0xFF070B18).copy(alpha = if (on) 0.12f else 0.34f)); drawRect(Brush.radialGradient(listOf(EMBER.copy(alpha = 0.55f * f.coerceAtMost(1.2f)), Color.Transparent), Offset(warm, size.height * 0.85f), size.width * 0.95f), blendMode = BlendMode.Plus) }
                    .border(if (on) 2.dp else 1.dp, if (on) Gilt else EMBER.copy(alpha = 0.35f), CircleShape)) { CharacterAvatar(c, if (outer) 48.dp else 58.dp) }
                Text(shortName(c), Modifier.padding(top = 3.dp).widthIn(max = 84.dp), style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) Gilt else OnImage.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis) } }
    }
}

private fun DrawScope.night(stars: List<FloatArray>, t: Float) { drawRect(Brush.verticalGradient(0f to Color(0xFF070B1C), 0.55f to Color(0xFF18233F), 0.8f to Color(0xFF3A2C3A), 1f to Color(0xFF241A18)))
    stars.forEach { (x, y, s, p) -> drawCircle(Color.White.copy(alpha = (0.45f + 0.35f * sin(t * 0.9f * s + p)).coerceIn(0.05f, 0.9f)), s * 0.9.dp.toPx(), Offset(x * size.width, y * size.height)) }
    val m = Offset(size.width * 0.83f, size.height * 0.17f); drawCircle(Brush.radialGradient(listOf(Color(0x44DCE6FF), Color.Transparent), m, 46.dp.toPx()), 46.dp.toPx(), m); val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(m, 13.dp.toPx())) }; val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(m + Offset(6.dp.toPx(), -3.dp.toPx()), 11.dp.toPx())) }
    drawPath(Path.combine(PathOperation.Difference, moon, bite), Color(0xFFEFF2FF)) }
/** Two rows of firs, the back one lost in the haze. */
private fun DrawScope.woods() { fun row(base: Float, tall: Float, n: Int, seed: Int, c: Color) { val r = Random(seed); val w = size.width / n
        for (i in -1..n) { val x = (i + 0.5f) * w + (r.nextFloat() - 0.5f) * w * 0.7f; val mid = abs(x / size.width - 0.5f) * 2; val h = size.height * tall * (0.55f + 0.45f * r.nextFloat()) * (0.55f + 0.6f * mid); val y = size.height * base; val half = h * 0.24f
            drawPath(Path().apply { moveTo(x, y - h); for (k in 1..4) { val yy = y - h + h * k / 4f; val ww = half * k / 4f; lineTo(x + ww, yy); if (k < 4) lineTo(x + ww * 0.45f, yy - h * 0.03f) }; for (k in 4 downTo 1) { val yy = y - h + h * k / 4f; val ww = half * k / 4f; if (k < 4) lineTo(x - ww * 0.45f, yy - h * 0.03f); lineTo(x - ww, yy) }; close() }, c) } }
    row(0.70f, 0.46f, 15, 3, Color(0xFF1B2745)); row(0.74f, 0.52f, 10, 11, Color(0xFF0C1322)) }
private fun DrawScope.ground(f: Float) { val y = size.height * 0.70f; drawPath(Path().apply { moveTo(0f, y); quadraticTo(size.width / 2, y - size.height * 0.05f, size.width, y); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, Brush.verticalGradient(listOf(Color(0xFF1A1B1C), Color(0xFF0E0D10)), y, size.height))
    val c = Offset(size.width / 2, size.height * 0.84f); val r = size.width * 0.52f * f; scale(1f, 0.34f, c) { drawCircle(Brush.radialGradient(0f to EMBER.copy(alpha = 0.62f), 0.35f to Color(0xFFD9622B).copy(alpha = 0.30f), 1f to Color.Transparent, center = c, radius = r), r, c) }
    drawCircle(Brush.radialGradient(0f to EMBER.copy(alpha = 0.34f), 0.4f to EMBER.copy(alpha = 0.10f), 1f to Color.Transparent, center = c - Offset(0f, size.height * 0.18f), radius = r * 0.95f), r * 0.95f, c - Offset(0f, size.height * 0.18f)) }

/** Stones, logs, tongues of flame, and sparks that rise and go out. [at] is the middle of the embers, [h] how high it burns. */
private fun DrawScope.fire(at: Offset, h: Float, t: Float, f: Float) { val w = h * 0.62f
    for (k in 0..10) { val a = PI.toFloat() * k / 10f; stone(at + Offset(cos(a) * w * 0.98f, -sin(a) * w * 0.20f), w * 0.13f, k, 0.45f) }
    for (d in listOf(-24f, 24f, -7f)) rotate(d, at) { drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF7A4A2A), Color(0xFF2C1A12)), at.y - h * 0.06f, at.y + h * 0.06f), at - Offset(w * 0.72f, h * 0.045f), Size(w * 1.44f, h * 0.10f), androidx.compose.ui.geometry.CornerRadius(h * 0.05f)) }
    drawOval(Brush.radialGradient(listOf(Color(0xFFFFE08A), Color(0xFFFF7A26).copy(alpha = 0.8f), Color.Transparent), at, w * 0.6f), at - Offset(w * 0.6f, h * 0.12f), Size(w * 1.2f, h * 0.22f))
    fun tongue(dx: Float, wide: Float, tall: Float, speed: Float, c: List<Color>) { val sway = sin(t * speed + dx * 9f) * 0.10f + sin(t * speed * 1.9f + dx * 4f) * 0.05f; val hh = h * tall * (f + 0.10f * sin(t * speed * 1.3f + dx * 13f)); val x = at.x + dx * w; val ww = w * wide; val tip = Offset(x + sway * h, at.y - hh)
        drawPath(Path().apply { moveTo(x - ww, at.y); cubicTo(x - ww * 1.35f, at.y - hh * 0.38f, x - ww * 0.25f + sway * h * 0.4f, at.y - hh * 0.55f, tip.x, tip.y); cubicTo(x + ww * 0.35f + sway * h * 0.5f, at.y - hh * 0.62f, x + ww * 1.35f, at.y - hh * 0.32f, x + ww, at.y); cubicTo(x + ww * 0.6f, at.y + h * 0.07f, x - ww * 0.6f, at.y + h * 0.07f, x - ww, at.y); close() }, Brush.verticalGradient(c, tip.y, at.y + h * 0.05f)) }
    val outer = listOf(Color(0x00FF5A1F), Color(0xE6F2571E), Color(0xFFFF8A2A)); val middle = listOf(Color(0x33FF9A2E), Color(0xFFFFB03B), Color(0xFFFFD166)); val core = listOf(Color(0x66FFE9A8), Color(0xFFFFF0BE), Color(0xFFFFF8E1))
    tongue(-0.30f, 0.26f, 0.66f, 4.1f, outer); tongue(0.32f, 0.25f, 0.60f, 4.7f, outer); tongue(0f, 0.42f, 1.0f, 3.4f, outer); tongue(-0.13f, 0.25f, 0.66f, 5.0f, middle); tongue(0.13f, 0.24f, 0.60f, 5.6f, middle); tongue(0f, 0.17f, 0.40f, 6.3f, core)
    for (k in 0 until 16) { val life = 1.6f + (k * 37 % 11) * 0.16f; val u = ((t + k * 0.73f) / life) % 1f; val x = at.x + sin(k * 2.4f) * w * 0.35f + sin(u * 5f + k) * w * 0.28f * (0.3f + u); val y = at.y - h * (0.35f + u * 1.55f); drawCircle(Color(0xFFFFC46B).copy(alpha = (1f - u) * 0.9f), (1.7f - u) * 1.1.dp.toPx(), Offset(x, y)) }
    for (k in 0..8) { val a = PI.toFloat() * (k + 0.5f) / 9f; stone(at + Offset(cos(a) * w, sin(a) * w * 0.22f + h * 0.03f), w * 0.15f, k + 20, 1f) } }
private fun DrawScope.stone(c: Offset, r: Float, seed: Int, front: Float) { val k = 0.85f + (seed * 31 % 7) * 0.05f; val tone = lerp(Color(0xFF3B3A40), Color(0xFF57525A), (seed * 17 % 5) / 5f); drawOval(Brush.verticalGradient(listOf(lerp(tone, EMBER, if (front < 1f) 0.45f else 0.22f), lerp(tone, Color.Black, 0.45f)), c.y - r * 0.6f, c.y + r * 0.6f), c - Offset(r * k, r * 0.6f * k), Size(2 * r * k, 1.2f * r * k)) }
