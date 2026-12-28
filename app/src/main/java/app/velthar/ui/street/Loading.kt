package app.velthar.ui.street

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.data.tr
import app.velthar.ui.Gap
import app.velthar.ui.OnImage
import app.velthar.ui.Room
import app.velthar.ui.ScenePainting
import app.velthar.ui.View
import kotlinx.coroutines.delay

/** What is being done, by how far it is. */
internal fun stepOf(done: Float) = when {
    done < 0.18f -> tr("Häuser werden gebaut …", "Raising the houses …")
    done < 0.45f -> tr("Farben werden angerührt …", "Mixing the colours …")
    done < 0.80f -> tr("Steine, Holz und Stoffe werden ausgelegt …", "Laying out stone, wood and cloth …")
    else -> tr("Die Leute kommen heraus …", "People are coming out …")
}
private fun hints() = listOf(
    tr("Geh nah an jemanden heran: Dann kannst du mit ihm sprechen.", "Walk up to someone and you can talk to them."),
    tr("Der Daumen links läuft. Ganz nach außen geschoben rennst du.", "Your left thumb walks. Push it all the way out to run."),
    tr("Zwei Finger holen die Kamera heran oder schieben sie weg.", "Two fingers bring the camera closer or push it away."),
    tr("Vor einer Tür erscheint ein Knopf: Fast jedes Haus lässt sich betreten.", "A button appears at a door: you can enter almost every house."),
    tr("Mit der Kamera rechts unten hältst du fest, was du gerade siehst.", "The camera at the lower right keeps what you see."),
    tr("Wer hier lebt, merkt sich, was ihr miteinander erlebt habt.", "Those who live here remember what you went through together."),
)

/**
 * Until the first picture of the world is there: the place as a painting, slowly coming closer, and how far the work has got.
 * [plain]: only the painting and the bar, for a call.
 */
@Composable
internal fun Loading(shown: Boolean, room: Room?, seed: Int, world: String, night: Float, title: String, plain: Boolean, modifier: Modifier = Modifier, progress: () -> Float) {
    AnimatedVisibility(shown, modifier, enter = EnterTransition.None, exit = fadeOut(tween(550))) {
        var done by remember { mutableFloatStateOf(progress()) }; var near by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) { var last = 0L; while (true) withFrameNanos { now -> val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.1f); last = now; done += (progress() - done) * (dt * 7f).coerceAtMost(1f); near += dt } }
        val all = remember { hints() }; var hint by remember { mutableIntStateOf(Math.floorMod(seed, all.size)) }
        LaunchedEffect(Unit) { while (true) { delay(4200); hint = (hint + 1) % all.size } }
        Box(Modifier.fillMaxSize().background(Color(0xFF101626)).clipToBounds().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }.semantics { progressBarRangeInfo = ProgressBarRangeInfo(done.coerceIn(0f, 1f), 0f..1f) }) {
            val closer = Modifier.fillMaxSize().graphicsLayer { val k = 1.04f + 0.02f * near.coerceAtMost(8f); scaleX = k; scaleY = k }
            if (room == null && world != "neonia") androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(app.velthar.R.drawable.load_town), null, closer, contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            else ScenePainting(remember(room, seed, world) { View(room ?: Room.NEON, night, app.velthar.ui.Weather.CLEAR, world, seed) }, closer)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x33101626), 0.25f to Color.Transparent, 0.52f to Color(0x14101626), 0.72f to Color(0xCC101626), 1f to Color(0xFA101626))))
            Column(Modifier.align(Alignment.BottomCenter).widthIn(max = 460.dp).fillMaxWidth().navigationBarsPadding().padding(horizontal = 32.dp).padding(bottom = if (plain) 150.dp else 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!plain) { Text(title, style = MaterialTheme.typography.headlineMedium, color = OnImage, textAlign = TextAlign.Center); Spacer(Modifier.height(Gap.m)) }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(done.coerceIn(0.02f, 1f)).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFE0893A), Color(0xFFFFD98A)))))
                }
                Text(stepOf(done), Modifier.padding(top = Gap.s), style = MaterialTheme.typography.labelLarge, color = OnImage)
                if (!plain) { Spacer(Modifier.height(28.dp)); Crossfade(hint, Modifier.heightIn(min = 44.dp), tween(500), label = "hint") { Text(all[it], Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = OnImage.copy(alpha = 0.82f), textAlign = TextAlign.Center) } }
            }
        }
    }
}
