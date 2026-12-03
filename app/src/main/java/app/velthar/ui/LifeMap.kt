package app.velthar.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.Character
import app.velthar.data.tr
import app.velthar.game.Life
import app.velthar.game.Place
import kotlinx.coroutines.delay

/** Where a companion is right now: with you in the chat, or somewhere on the map living their day. */
data class Spot(val c: Character, val place: Place?, val doing: String, val until: Long?)

fun AppViewModel.spotOf(c: Character, now: Long = System.currentTimeMillis()): Spot {
    val last = chatFor(c.id).messages.lastOrNull { it.role != "image" }?.time
    if (Life.together(last, now)) return Spot(c, null, tr("ist bei dir im Chat", "is with you in the chat"), null)
    val w = Life.at(c, now)
    return Spot(c, w.place, w.doing, w.until)
}

/** Ticks once a minute so positions move while the screen is open. */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    return now
}

/** One line under the last message after a pause: "📚 in der Bibliothek · liest in alten Büchern" – tap for the map. */
@Composable
fun WhereaboutsStrip(vm: AppViewModel, c: Character, onMap: () -> Unit) {
    val now = rememberNow()
    val s = vm.spotOf(c, now)
    if (s.place == null) return
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Surface(onClick = onMap, shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            (s.place?.let { "${it.emoji} ${it.at} · " } ?: "💬 ") + s.doing,
            style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    } }
}

@Composable
fun LifeMapScreen(vm: AppViewModel, focus: String?, back: () -> Unit, go: (Screen) -> Unit) {
    val now = rememberNow()
    val cs = MaterialTheme.colorScheme
    val people = vm.profile.characters.filter { !it.isPlayer && !it.dead }
    val spots = people.map { vm.spotOf(it, now) }
    var picked by remember { mutableStateOf(focus) }
    Scaffolded(tr("Karte", "Map"), back) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Text(tr("Deine Begleiter leben ihren eigenen Tag – auch wenn du nicht schreibst. Wer gerade mit dir chattet, ist bei dir.",
                "Your companions live their own day – even when you don't write. Whoever is chatting with you right now is with you."),
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(0.9f).clip(MaterialTheme.shapes.extraLarge).background(cs.surfaceContainerLow)) {
                val w = maxWidth; val h = maxHeight
                val road = cs.outlineVariant
                Canvas(Modifier.fillMaxSize()) {
                    Life.ROADS.forEach { (a, b) ->
                        drawLine(road, Offset(a.x * size.width, a.y * size.height), Offset(b.x * size.width, b.y * size.height),
                            strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
                    }
                }
                Life.PLACES.forEach { p ->
                    Column(Modifier.offset(w * p.x - 34.dp, h * p.y - 22.dp).width(68.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(cs.secondaryContainer), contentAlignment = Alignment.Center) { Text(p.emoji, fontSize = 20.sp) }
                        Text(p.name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
                // Companions stand next to their place (fanned out when several meet) and walk there when they move.
                val byPlace = spots.filter { it.place != null }.groupBy { it.place!! }
                byPlace.forEach { (p, here) ->
                    here.forEachIndexed { i, s ->
                        val side = if (p.x > 0.7f) -1 else 1   // near the right edge they fan out to the left
                        val x by animateDpAsState(w * p.x + (side * (14 + i * 22)).dp, spring(stiffness = 60f), label = "x")
                        val y by animateDpAsState(h * p.y - 40.dp + ((i % 2) * 10).dp, spring(stiffness = 60f), label = "y")
                        Box(Modifier.offset(x - 17.dp, y).size(34.dp).clip(CircleShape)
                            .border(2.dp, if (picked == s.c.id) cs.primary else cs.surface, CircleShape)
                            .clickable { picked = s.c.id }) { CharacterAvatar(s.c, 34.dp) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            spots.sortedByDescending { it.c.id == picked }.forEach { s ->
                Card(onClick = { picked = s.c.id }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = if (picked == s.c.id) cs.primaryContainer else cs.surfaceContainerLow)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CharacterAvatar(s.c, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.c.name, style = MaterialTheme.typography.titleSmall)
                            Text((s.place?.let { "${it.emoji} ${it.at} · " } ?: "💬 ") + s.doing, style = MaterialTheme.typography.bodySmall)
                            s.until?.let { u ->
                                val next = Life.at(s.c, u + 1)
                                if (next.place != s.place) Text(tr("ab ${Life.clock(u)}: ${next.place.emoji} ${next.place.at}", "from ${Life.clock(u)}: ${next.place.emoji} ${next.place.at}"),
                                    style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                        }
                        TextButton({ go(Screen.Chat(s.c.id)) }) { Text(tr("Schreiben", "Write")) }
                    }
                }
            }
            if (people.isEmpty()) Text(tr("Noch keine Begleiter – such dir unter „Begleiter“ jemanden aus.", "No companions yet – pick someone under \"Companions\"."),
                modifier = Modifier.padding(vertical = 16.dp))
            Spacer(Modifier.height(24.dp))
        }
    }
}
