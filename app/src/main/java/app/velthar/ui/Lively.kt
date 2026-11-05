package app.velthar.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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

/** Soft Material shapes drifting slowly behind the content. */
@Composable
fun LivingBackground(accent: Color, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "bg")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(18_000, easing = LinearEasing)), label = "phase")
    val color by animateColorAsState(accent.copy(alpha = 0.16f), MaterialTheme.motionScheme.slowEffectsSpec(), label = "bgc")
    val shapes = listOf(MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.Puffy)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth; val h = maxHeight
        shapes.forEachIndexed { i, s ->
            val a = phase + i * 1.7f
            val size = (110 + i * 36).dp
            Box(
                Modifier
                    .offset(
                        x = w * (0.12f + 0.62f * ((i * 0.37f) % 1f)) + (18 * cos(a)).dp - size / 2,
                        y = h * (0.08f + 0.24f * i) + (22 * sin(a * 0.8f)).dp - size / 2,
                    )
                    .size(size)
                    .graphicsLayer { rotationZ = phase * 57.3f * (if (i % 2 == 0) 0.25f else -0.18f) }
                    .clip(s.toShape())
                    .background(color),
            )
        }
    }
}

/** The page's hero: a Material shape that pops in, breathes and slowly turns. */
@Composable
fun HeroShape(shape: RoundedPolygon, icon: ImageVector, container: Color, content: Color, key: Any) {
    val t = rememberInfiniteTransition(label = "hero")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "spin")
    val breathe by t.animateFloat(0.96f, 1.04f, infiniteRepeatable(tween(1_800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    val pop = remember(key) { Animatable(0.4f) }
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(key) { pop.animateTo(1f, spring) }
    val bg by animateColorAsState(container, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "heroColor")
    Box(Modifier.size(116.dp).graphicsLayer { val s = pop.value * breathe; scaleX = s; scaleY = s }, contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().graphicsLayer { rotationZ = spin }.clip(shape.toShape()).background(bg))
        Icon(icon, null, Modifier.size(46.dp), tint = content)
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
            Modifier.size(44.dp).graphicsLayer { translationY = bob * density }.clip(MaterialShapes.Ghostish.toShape())
                .background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) { Text("🦉", fontSize = 22.sp) }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp, 22.dp, 22.dp, 22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec()),
        ) {
            Text(text.take(shown).ifEmpty { " " }, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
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
