package app.velthar.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Lantern light drifting slowly behind the content: a few warm glows, like windows across the square at dusk. */
@Composable
fun LivingBackground(accent: Color, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "bg")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(18_000, easing = LinearEasing)), label = "phase")
    val color by animateColorAsState(accent, MaterialTheme.motionScheme.slowEffectsSpec(), label = "bgc")
    val lantern = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(modifier.fillMaxSize()) {
        val glows = listOf(Triple(0.18f, 0.12f, lantern), Triple(0.84f, 0.3f, color), Triple(0.3f, 0.62f, color), Triple(0.76f, 0.86f, lantern))
        glows.forEachIndexed { i, (x, y, c) ->
            val a = phase + i * 1.7f
            val center = androidx.compose.ui.geometry.Offset(size.width * x + 18.dp.toPx() * cos(a), size.height * y + 22.dp.toPx() * sin(a * 0.8f))
            val r = (120 + i * 30).dp.toPx()
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(c.copy(alpha = 0.16f), Color.Transparent), center, r), r, center)
        }
    }
}

/** The page's hero: a round lantern medallion that pops in and glows softly. [shape] is kept for callers but no longer drawn. */
@Composable
@Suppress("UNUSED_PARAMETER")
fun HeroShape(shape: RoundedPolygon, icon: ImageVector, container: Color, content: Color, key: Any, size: androidx.compose.ui.unit.Dp = 132.dp) {
    val t = rememberInfiniteTransition(label = "hero")
    val breathe by t.animateFloat(0.97f, 1.03f, infiniteRepeatable(tween(1_800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    val pop = remember(key) { Animatable(0.4f) }
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(key) { pop.animateTo(1f, spring) }
    val bg by animateColorAsState(container, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "heroColor")
    val glow = MaterialTheme.colorScheme.primary
    Box(Modifier.size(size).graphicsLayer { val s = pop.value * breathe; scaleX = s; scaleY = s }, contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(glow.copy(alpha = 0.28f), Color.Transparent))))
        Box(Modifier.size(size * 0.727f).clip(androidx.compose.foundation.shape.CircleShape).background(bg)
            .border(1.5.dp, glow.copy(alpha = 0.6f), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(size * 0.318f), tint = content)
        }
    }
}

/** Pip the owl talks: text appears letter by letter in a bubble. */
@Composable
fun PipBubble(text: String, modifier: Modifier = Modifier) {
    var shown by remember(text) { mutableIntStateOf(0) }
    LaunchedEffect(text) {
        shown = 0
        delay(250)
        while (shown < text.length) { shown++; delay(if (text[shown - 1] in ".!?…") 140 else 18) }
    }
    val t = rememberInfiniteTransition(label = "pip")
    val bob by t.animateFloat(-2f, 2f, infiniteRepeatable(tween(1_400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(44.dp).graphicsLayer { translationY = bob * density }.clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) { Text("🦉", fontSize = 22.sp) }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            // All of it is laid out from the start, so nothing below jumps while Pip is still talking.
            Text(androidx.compose.ui.text.buildAnnotatedString { append(text); addStyle(androidx.compose.ui.text.SpanStyle(color = Color.Transparent), shown.coerceAtMost(text.length), text.length) }, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp))
        }
    }
}

/** Content slides up and fades in shortly after the page appears. */
@Composable
fun StaggeredReveal(key: Any, delayMs: Long = 180, content: @Composable () -> Unit) {
    var visible by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { delay(delayMs); visible = true }
    AnimatedVisibility(
        visible,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
            slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 5 },
    ) { Column { content() } }
}

private data class Particle(val x: Float, val vx: Float, val vy: Float, val spin: Float, val size: Float, val color: Int, val round: Boolean)

/** Confetti burst for the final page. */
@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val palette = listOf(cs.primary, cs.secondary, cs.tertiary, cs.primaryContainer, cs.tertiaryContainer)
    val particles = remember {
        val r = Random(7)
        List(70) { Particle(r.nextFloat(), r.nextFloat() * 0.4f - 0.2f, 0.5f + r.nextFloat() * 0.8f, r.nextFloat() * 720 - 360, 6f + r.nextFloat() * 10, r.nextInt(5), r.nextBoolean()) }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(3_200, easing = LinearOutSlowInEasing)) }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        particles.forEach { q ->
            val x = (q.x + q.vx * p) * size.width
            val y = -40f + (q.vy * p + 0.9f * p * p) * size.height
            val alpha = (1f - p).coerceIn(0f, 1f)
            val c = palette[q.color].copy(alpha = alpha)
            rotate(q.spin * p, Offset(x, y)) {
                if (q.round) drawCircle(c, q.size / 1.6f * density / 2, Offset(x, y))
                else drawRect(c, Offset(x - q.size, y - q.size / 2), Size(q.size * 2 * density / 2, q.size * density / 2))
            }
        }
    }
}
