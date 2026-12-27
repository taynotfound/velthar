package app.velthar.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.tr
import kotlinx.coroutines.launch

/** The emoji someone pinned to a message: hangs over its lower edge. */
@Composable
internal fun PinnedMark(mark: String, mine: Boolean) { val pop = remember(mark) { Animatable(0.4f) }; LaunchedEffect(mark) { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f)) }
    Box(Modifier.padding(start = if (mine) 0.dp else 14.dp, end = if (mine) 14.dp else 0.dp).layoutUp().graphicsLayer { scaleX = pop.value; scaleY = pop.value }.background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape).border(1.dp, MaterialTheme.colorScheme.background, CircleShape).padding(horizontal = 7.dp, vertical = 3.dp)
        .semantics { contentDescription = tr("Reaktion $mark", "Reaction $mark") }) { Text(mark, fontSize = 15.sp, lineHeight = 18.sp) } }
/** Drawn 10 dp higher, and taking that much less room. */
private fun Modifier.layoutUp() = layout { m, c -> val p = m.measure(c); val up = 10.dp.roundToPx(); layout(p.width, (p.height - up).coerceAtLeast(0)) { p.place(IntOffset(0, -up)) } }

/** The six marks to choose from; the one that is set is lit and comes off with another tap. */
@Composable
internal fun MarkRow(set: String?, onMark: (String) -> Unit) = Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
    app.velthar.game.Reacts.MARKS.forEach { e -> val on = e == set
        Surface({ onMark(e) }, Modifier.size(50.dp).semantics { contentDescription = if (on) tr("$e wieder wegnehmen", "Take $e off") else tr("Mit $e reagieren", "React with $e") }, shape = CircleShape, color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest, border = if (on) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null) {
            Box(contentAlignment = Alignment.Center) { Text(e, fontSize = 24.sp) } } } }

/** Over the line you type in: whose words you are answering. */
@Composable
internal fun QuoteBar(who: String, words: String, onClose: () -> Unit) = Surface(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)) {
    Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.width(4.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) { Text(who, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary); Text(words, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        IconButton(onClose) { Icon(Icons.Default.Close, tr("Doch kein Zitat", "No quote after all"), Modifier.size(20.dp)) } } }

/** Inside a bubble: the words it answers. */
@Composable
internal fun QuotedWords(words: String, ink: Color) = Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp).height(IntrinsicSize.Min)) { Box(Modifier.width(3.dp).fillMaxHeight().background(Gilt, CircleShape))
    Text(words, Modifier.padding(start = 9.dp), style = StoryText.copy(fontSize = 13.sp, lineHeight = 18.sp, fontStyle = FontStyle.Italic), color = ink.copy(alpha = 0.72f), maxLines = 3, overflow = TextOverflow.Ellipsis) }

/** Pull a message to the right to answer exactly this one. */
@Composable
internal fun SwipeToQuote(enabled: Boolean, onQuote: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) { val x = remember { Animatable(0f) }; val scope = rememberCoroutineScope(); val haptic = LocalHapticFeedback.current; val now by rememberUpdatedState(onQuote)
    Box(modifier.then(if (!enabled) Modifier else Modifier.pointerInput(Unit) { val far = 64.dp.toPx(); var told = false; val back: () -> Unit = { scope.launch { x.animateTo(0f) } }
        detectHorizontalDragGestures(onDragStart = { told = false }, onDragEnd = { if (x.value >= far) now(); back() }, onDragCancel = back) { ch, d -> val to = (x.value + d * 0.6f).coerceIn(0f, far * 1.25f); if (to > 0f) ch.consume(); if (to >= far && !told) { told = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }; scope.launch { x.snapTo(to) } } })) {
        Icon(Icons.AutoMirrored.Filled.Reply, null, Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(24.dp).graphicsLayer { alpha = (x.value / 64.dp.toPx()).coerceIn(0f, 1f); scaleX = alpha; scaleY = alpha }, tint = MaterialTheme.colorScheme.primary)
        Box(Modifier.graphicsLayer { translationX = x.value }) { content() } } }
