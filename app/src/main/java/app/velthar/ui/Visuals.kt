package app.velthar.ui

import app.velthar.data.tr

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import app.velthar.data.Character
import kotlin.math.abs

private val AVATAR_SHAPES get() = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.Puffy,
    MaterialShapes.Gem, MaterialShapes.Flower, MaterialShapes.SoftBurst, MaterialShapes.Cookie6Sided, MaterialShapes.Arch,
)

/** Stable visual identity from any string (id, title …). */
fun visualSeed(key: String) = abs(key.hashCode())

@Composable
fun accentPair(seed: Int): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    return listOf(
        cs.primaryContainer to cs.onPrimaryContainer,
        cs.secondaryContainer to cs.onSecondaryContainer,
        cs.tertiaryContainer to cs.onTertiaryContainer,
    )[seed % 3]
}

/** Soft diagonal gradient used as "card art". */
@Composable
fun artBrush(seed: Int): Brush {
    val cs = MaterialTheme.colorScheme
    val sets = listOf(
        listOf(cs.primaryContainer, cs.tertiaryContainer),
        listOf(cs.secondaryContainer, cs.primaryContainer),
        listOf(cs.tertiaryContainer, cs.secondaryContainer),
        listOf(cs.surfaceContainerHighest, cs.secondaryContainer),
    )
    return Brush.linearGradient(sets[seed % sets.size])
}

fun shapeFor(seed: Int): RoundedPolygon = AVATAR_SHAPES[seed % AVATAR_SHAPES.size]

@Composable
fun Avatar(key: String, emoji: String, fallback: String, size: Dp = 52.dp) {
    val seed = visualSeed(key)
    val (bg, fg) = accentPair(seed)
    Box(Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape).background(bg), contentAlignment = Alignment.Center) {
        if (emoji.isNotBlank()) Text(emoji, fontSize = (size.value * 0.44f).sp)
        else Text(fallback.take(1).uppercase(), style = MaterialTheme.typography.titleLargeEmphasized, color = fg)
    }
}

@Composable
fun CharacterAvatar(c: Character, size: Dp = 52.dp) =
    PortraitAvatar(c.fromTemplate ?: c.id, c.portrait ?: app.velthar.ai.Portraits.forTemplate(c.fromTemplate), c.emoji, c.name, size)

/** A page of a wizard. */
class WizPage(
    val key: String,
    val icon: ImageVector,
    val shape: RoundedPolygon,
    val title: String,
    val subtitle: String = "",
    val pip: String? = null,
    val content: @Composable () -> Unit,
)

/**
 * Shared step-by-step frame (same feel as the first-start tour): progress, living background,
 * popping hero shape, Pip's bubble, staggered content, back/next with haptics.
 */
@Composable
fun WizardFrame(
    pages: List<WizPage>,
    finishLabel: String,
    canFinish: Boolean,
    onClose: () -> Unit,
    onFinish: () -> Unit,
    startIndex: Int = 0,
    confettiOnLast: Boolean = true,
) {
    var index by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(startIndex) }
    var forward by remember { mutableStateOf(true) }
    val haptics = LocalHapticFeedback.current
    fun go(to: Int) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); forward = to > index; index = to.coerceIn(0, pages.lastIndex) }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val isLast = index == pages.lastIndex
    androidx.activity.compose.BackHandler { if (index > 0) go(index - 1) else onClose() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(Icons.Default.Close, tr("Schließen", "Close")) }
            LinearWavyProgressIndicator(progress = { (index + 1f) / pages.size }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text("${index + 1}/${pages.size}", style = MaterialTheme.typography.labelLargeEmphasized)
            Spacer(Modifier.width(8.dp))
        }
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                val d = if (forward) 1 else -1
                (slideInHorizontally(spatial) { it / 3 * d } + fadeIn(effects)) togetherWith (slideOutHorizontally(spatial) { -it / 3 * d } + fadeOut(effects))
            },
            modifier = Modifier.weight(1f), label = "wizard",
        ) { i ->
            val p = pages[i]
            val (container, onContainer) = accentPair(i)
            Box(Modifier.fillMaxSize()) {
                LivingBackground(container)
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(8.dp))
                    val low = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp < 700 || it.fontScale > 1.3f }
                    HeroShape(p.shape, p.icon, container, onContainer, key = p.key, size = if (low) 60.dp else 132.dp)
                    Spacer(Modifier.height(if (low) 8.dp else 16.dp))
                    Text(p.title, style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
                    if (p.subtitle.isNotBlank()) Text(p.subtitle, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    if (!low) p.pip?.let { PipBubble(it, Modifier.padding(top = 14.dp)) }
                    Spacer(Modifier.height(16.dp))
                    StaggeredReveal(p.key) { Column(Modifier.fillMaxWidth()) { p.content() } }
                    if (low) p.pip?.let { PipBubble(it, Modifier.padding(top = 14.dp)) }   // on a small phone the choice comes first
                    Spacer(Modifier.height(24.dp))
                }
                if (confettiOnLast && i == pages.lastIndex) Confetti()
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (index > 0) {
                FilledTonalIconButton({ go(index - 1) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Zurück", "Back"))
                }
                Spacer(Modifier.width(12.dp))
            }
            Button(
                onClick = { if (isLast) { haptics.performHapticFeedback(HapticFeedbackType.Confirm); onFinish() } else go(index + 1) },
                enabled = !isLast || canFinish,
                shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) {
                Text(if (isLast) finishLabel else tr("Weiter", "Next"), style = MaterialTheme.typography.titleMediumEmphasized)
                if (!isLast) { Spacer(Modifier.width(8.dp)); Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }
            }
        }
    }
}
