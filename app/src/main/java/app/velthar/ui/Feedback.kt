package app.velthar.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.Character
import app.velthar.data.tr
import kotlinx.coroutines.delay

/** Good news slides in from the top, pops, and leaves by itself. Tap to dismiss early. */
@Composable
fun CelebrationToast(vm: AppViewModel) {
    val t = vm.toast
    var shown by remember { mutableStateOf<AppViewModel.Toast?>(null) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(t?.id) {
        if (t == null) return@LaunchedEffect
        shown = t
        if (vm.data.settings.haptics) haptic.performHapticFeedback(if (t.big) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        delay(if (t.big) 3200 else 2200)
        if (vm.toast?.id == t.id) vm.toast = null
    }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = t != null,
            enter = slideInVertically(spring(dampingRatio = 0.55f, stiffness = 380f)) { -it * 2 } + fadeIn(),
            exit = slideOutVertically(tween(260)) { -it * 2 } + fadeOut(tween(200)),
        ) {
            val s = shown ?: return@AnimatedVisibility
            val cs = MaterialTheme.colorScheme
            val pop = remember(s.id) { Animatable(0.6f) }
            LaunchedEffect(s.id) { pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 300f)) }
            Surface(
                onClick = { vm.toast = null },
                shape = RoundedCornerShape(28.dp),
                color = if (s.big) cs.primaryContainer else cs.inverseSurface,
                contentColor = if (s.big) cs.onPrimaryContainer else cs.inverseOnSurface,
                shadowElevation = 8.dp,
                modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 420.dp),
            ) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = if (s.big) 14.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.emoji, fontSize = if (s.big) 30.sp else 20.sp, modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value })
                    Spacer(Modifier.width(12.dp))
                    Text(s.text, style = if (s.big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (s.big) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** "Erishti schreibt …" with three breathing dots – the reply feels like it comes from someone. */
@Composable
fun TypingBubble(c: Character?, label: String) {
    val cs = MaterialTheme.colorScheme
    val inf = rememberInfiniteTransition(label = "typing")
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Bottom) {
        if (c != null) { CharacterAvatar(c, 34.dp); Spacer(Modifier.width(8.dp)) }
        Column {
            Surface(shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.9f), modifier = Modifier.hairline(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i ->
                        val y by inf.animateFloat(0f, 1f, infiniteRepeatable(keyframes {
                            durationMillis = 1200
                            0f at (i * 150) using FastOutSlowInEasing
                            1f at (i * 150 + 300) using FastOutSlowInEasing
                            0f at (i * 150 + 600)
                        }), label = "dot$i")
                        Box(Modifier.size(8.dp).graphicsLayer { translationY = -y * 6.dp.toPx(); alpha = 0.4f + 0.6f * y }.clip(CircleShape).background(cs.onSurfaceVariant))
                    }
                }
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(cs.surface.copy(alpha = 0.86f)).padding(horizontal = 8.dp, vertical = 2.dp))
        }
    }
}

/**
 * Reply ideas above the input. They wrap instead of being cut off, so long ones stay readable. Tapping one puts
 * it into the text field to adjust before sending; the little arrow sends it as it is.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdeaChips(ideas: List<String>, enabled: Boolean, onSend: (String) -> Unit, onEdit: (String) -> Unit) {
    if (ideas.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ideas.forEach { idea ->
            Surface(onClick = { onEdit(idea) }, enabled = enabled, shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHigh.copy(alpha = 0.9f),
                border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
                Row(Modifier.padding(start = 12.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(renderEmphasis(idea, MaterialTheme.colorScheme.onSurfaceVariant), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f, fill = false).padding(vertical = 8.dp))
                    IconButton({ onSend(idea) }, Modifier.size(40.dp), enabled = enabled) {
                        Icon(Icons.AutoMirrored.Filled.Send, tr("So senden", "Send as is"), Modifier.size(16.dp), tint = cs.primary)
                    }
                }
            }
        }
    }
    Text(tr("Antippen zum Anpassen · ➤ sendet direkt", "Tap to adjust · ➤ sends right away"), style = MaterialTheme.typography.labelSmall,
        color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 2.dp))
}

/** "♥ +2" / "💔 −3" under a reply: every change of heart is visible the moment it happens. */
@Composable
fun AffectionChip(delta: Int) {
    if (delta == 0) return
    val cs = MaterialTheme.colorScheme
    val up = delta > 0
    val scale = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 350f)) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (up) Heart.container else cs.surfaceContainerHighest,
        contentColor = if (up) Heart.onContainer else cs.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value },
    ) {
        Text((if (up) "♥ +" else "💔 −") + kotlin.math.abs(delta), Modifier.padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium)
    }
}
