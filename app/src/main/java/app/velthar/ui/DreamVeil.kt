package app.velthar.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

private class Mote(val x: Float, val y: Float, val r: Float, val pace: Int, val at: Float, val warm: Boolean)

/** What lies over a place one only dreams (game/Dreams.kt): the edges run into violet, and small lights drift upwards. */
@Composable
internal fun DreamVeil(modifier: Modifier = Modifier.fillMaxSize()) {
    val motes = STILL
    val t by rememberInfiniteTransition(label = "dream").animateFloat(0f, 1f, infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Restart), label = "dream")
    Canvas(modifier) { veil(t, motes) }
}
private val STILL = motes()
private fun motes(): List<Mote> { val rnd = kotlin.random.Random(7); return List(26) { Mote(rnd.nextFloat(), rnd.nextFloat(), 1.2f + rnd.nextFloat() * 2.6f, 1 + rnd.nextInt(2), rnd.nextFloat(), rnd.nextInt(4) == 0) } }
/** The same as a still picture, for a cover; [t] goes from 0 to 1. */
internal fun DrawScope.veil(t: Float) = veil(t, STILL)
private fun DrawScope.veil(t: Float, motes: List<Mote>) {
        drawRect(Color(0xFF6E4FC4), alpha = 0.13f)
        drawRect(Brush.radialGradient(0.42f to Color.Transparent, 0.8f to Color(0xFF4A2F96).copy(alpha = 0.42f), 1f to Color(0xFF241352).copy(alpha = 0.78f), center = Offset(size.width / 2, size.height * 0.46f), radius = hypot(size.width, size.height) * 0.56f))
        motes.forEach { m -> val y = ((m.y - t * m.pace) % 1f + 1f) % 1f; val x = m.x * size.width + sin((t * m.pace * 3 + m.at) * 2 * PI.toFloat()) * 9.dp.toPx(); val glow = 0.35f + 0.65f * (0.5f + 0.5f * sin((t * 9 + m.at) * 2 * PI.toFloat())); val c = if (m.warm) Color(0xFFFFD9A0) else Color(0xFFD9CCFF); val at = Offset(x, y * size.height)
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.42f * glow), Color.Transparent), at, m.r.dp.toPx() * 4), m.r.dp.toPx() * 4, at); drawCircle(c, m.r.dp.toPx() * 0.7f, at, alpha = 0.85f * glow) }
}
