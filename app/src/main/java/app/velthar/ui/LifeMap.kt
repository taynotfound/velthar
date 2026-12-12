package app.velthar.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.font.FontStyle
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

/** Where a companion is right now: with you in the chat, or somewhere on their map living their day. */
data class Spot(val c: Character, val place: Place?, val doing: String, val until: Long?, val company: List<Character> = emptyList())

fun AppViewModel.spotOf(c: Character, now: Long = System.currentTimeMillis()): Spot {
    val last = chatFor(c.id).messages.lastOrNull { it.role != "image" }?.time
    if (Life.inScene(c, now)) return Spot(c, null, tr("ist bei dir · ${c.scene}", "is with you · ${c.scene}"), null)
    if (Life.together(last, now)) return Spot(c, null, tr("ist bei dir im Chat", "is with you in the chat"), null)
    val w = Life.at(c, now)
    // Someone who's in a chat with you right now isn't out on the map.
    val company = Life.company(c, lifeMates, now).filter { o -> !Life.inScene(o, now) && !Life.together(chatFor(o.id).messages.lastOrNull { it.role != "image" }?.time, now) }
    return Spot(c, w.place, w.doing, w.until, company)
}

private fun firstName(c: Character) = c.name.substringBefore(' ')

/** "📚 in der Bibliothek · liest … · mit Brann" */
fun Spot.line(): String = (place?.let { "${it.emoji} ${it.at} · " } ?: "💬 ") + doing +
    (company.takeIf { it.isNotEmpty() }?.joinToString(", ", tr(" · mit ", " · with ")) { firstName(it) } ?: "")

/** Ticks twice a minute so positions move while the screen is open. */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    return now
}

/** One line under the last message after a pause: where they are now – tap for the map. */
@Composable
fun WhereaboutsStrip(vm: AppViewModel, c: Character, onMap: () -> Unit) {
    val now = rememberNow()
    val s = vm.spotOf(c, now)
    if (s.place == null) return
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(onClick = onMap, shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, modifier = Modifier.padding(vertical = 4.dp)) {
            Text(s.line(), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

@Composable
fun LifeMapScreen(vm: AppViewModel, focus: String?, back: () -> Unit, go: (Screen) -> Unit) {
    val now = rememberNow()
    val cs = MaterialTheme.colorScheme
    val people = vm.lifeMates
    val homes = people.groupBy { Life.mapOf(it).id }
    var picked by remember { mutableStateOf(focus) }
    var mapId by remember { mutableStateOf(focus?.let { vm.character(it) }?.let { Life.mapOf(it).id } ?: homes.maxByOrNull { it.value.size }?.key ?: Life.VELTHAR.id) }
    val map = Life.map(mapId)
    // Not on every tap: each spot plays out the whole cast's day plan.
    val spots = remember(now, map.id, people) { homes[map.id].orEmpty().map { vm.spotOf(it, now) } }
    Scaffolded(tr("Karte", "Map"), back) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Text(tr("Deine Begleiter leben ihren eigenen Tag – auch wenn du nicht schreibst. Sie arbeiten, gehen aus, treffen sich und erzählen dir davon.",
                "Your companions live their own day – even when you don't write. They work, go out, run into each other and tell you about it."),
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Life.MAPS.forEach { m ->
                    val n = homes[m.id].orEmpty().size
                    FilterChip(m.id == map.id, { mapId = m.id }, label = { Text(if (n > 0) "${m.name} · $n" else m.name) })
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(0.9f).clip(MaterialTheme.shapes.extraLarge).background(cs.surfaceContainerLow)) {
                val w = maxWidth; val h = maxHeight
                val road = cs.outlineVariant
                Canvas(Modifier.fillMaxSize()) {
                    map.roads.forEach { (a, b) ->
                        drawLine(road, Offset(a.x * size.width, a.y * size.height), Offset(b.x * size.width, b.y * size.height),
                            strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
                    }
                }
                map.places.forEach { p ->
                    val busy = spots.count { it.place == p } >= 2
                    Column(Modifier.offset(w * p.x - 38.dp, h * p.y - 22.dp).width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (busy) cs.tertiaryContainer else cs.secondaryContainer), contentAlignment = Alignment.Center) { Text(p.emoji, fontSize = 20.sp) }
                        Text(p.name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
                // Companions stand next to their place (fanned out when several meet) and walk there when they move.
                spots.filter { it.place != null }.groupBy { it.place!! }.forEach { (p, here) ->
                    val side = if (p.x > 0.7f) -1 else 1   // near the right edge they fan out to the left
                    here.forEachIndexed { i, s -> key(s.c.id) {   // the animation follows the person, not the slot
                        val x by animateDpAsState(w * p.x + (side * (14 + i * 22)).dp, spring(stiffness = 60f), label = "x")
                        val y by animateDpAsState(h * p.y - 40.dp + ((i % 2) * 10).dp, spring(stiffness = 60f), label = "y")
                        Box(Modifier.offset(x - 17.dp, y).size(34.dp).clip(CircleShape)
                            .border(2.dp, if (picked == s.c.id) cs.primary else cs.surface, CircleShape)
                            .clickable { picked = s.c.id }) { CharacterAvatar(s.c, 34.dp) }
                    } }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (spots.isEmpty()) Text(
                if (people.isEmpty()) tr("Noch keine Begleiter – such dir unter „Begleiter“ jemanden aus.", "No companions yet – pick someone under \"Companions\".")
                else tr("Hier wohnt noch niemand. Im Charakter-Editor kannst du festlegen, wo jemand lebt.", "Nobody lives here yet. Set where someone lives in the character editor."),
                color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
            spots.sortedByDescending { it.c.id == picked }.forEach { s -> SpotCard(vm, s, picked == s.c.id, now, { picked = s.c.id }) { go(Screen.Chat(s.c.id)) } }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SpotCard(vm: AppViewModel, s: Spot, open: Boolean, now: Long, onPick: () -> Unit, onWrite: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(onClick = onPick, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = if (open) cs.primaryContainer else cs.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CharacterAvatar(s.c, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.c.name, style = MaterialTheme.typography.titleSmall)
                    Text(s.line(), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onWrite) { Text(tr("Schreiben", "Write")) }
            }
            if (!open) return@Column
            // The rest of their day.
            val plan = Life.plan(s.c, now).drop(1).take(4)
            if (plan.isNotEmpty()) {
                Text(tr("Später", "Later"), style = MaterialTheme.typography.labelMedium, color = cs.primary, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                plan.forEach { w -> Text("${Life.clock(w.from)}  ${w.place.emoji} ${w.place.name} · ${w.doing}", style = MaterialTheme.typography.bodySmall) }
            }
            val log = vm.character(s.c.id)?.lifeLog.orEmpty().takeLast(3).reversed()
            Text(tr("Zuletzt erlebt", "Lately"), style = MaterialTheme.typography.labelMedium, color = cs.primary, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
            if (log.isEmpty()) Text(tr("Noch nichts erzählt. Lass ${firstName(s.c)} eine Weile allein – beim nächsten Schreiben erfährst du, was passiert ist.",
                "Nothing told yet. Leave ${firstName(s.c)} alone for a while – next time you write, you'll hear what happened."),
                style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = cs.onSurfaceVariant)
            log.forEach { e ->
                Text("${e.place} · ${e.text}" + (e.with.takeIf { it.isNotEmpty() }?.joinToString(", ", tr(" (mit ", " (with "), ")") { it.substringBefore(' ') } ?: ""),
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

/** Character editor: which map they live their day on. */
@Composable
fun HomeWorldPicker(c: Character, onChange: (String) -> Unit) {
    val guess = Life.mapOf(c.copy(homeWorld = ""))
    Text(tr("Lebt in", "Lives in"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(c.homeWorld.isBlank(), { onChange("") }, label = { Text(tr("Automatisch (${guess.name.substringBefore(" –")})", "Automatic (${guess.name.substringBefore(" –")})")) })
        Life.MAPS.forEach { m -> FilterChip(c.homeWorld == m.id, { onChange(m.id) }, label = { Text(m.name.substringBefore(" –")) }) }
    }
}
