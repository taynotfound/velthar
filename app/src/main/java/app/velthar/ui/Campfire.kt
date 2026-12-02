package app.velthar.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.Character
import app.velthar.data.canDm
import app.velthar.data.tr

/** A flickering campfire with the members' avatars around it – the group's title icon. */
@Composable
private fun FireAvatars(members: List<Character>) {
    val t = rememberInfiniteTransition(label = "fire")
    val flicker by t.animateFloat(0.9f, 1.1f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "flicker")
    Box(Modifier.width((38 + 18 * (members.size - 1).coerceAtLeast(0)).dp).height(38.dp)) {
        members.take(4).forEachIndexed { i, c -> Box(Modifier.offset(x = (18 * i).dp)) { CharacterAvatar(c, 38.dp) } }
        Text("🔥", fontSize = 16.sp, modifier = Modifier.align(Alignment.BottomEnd).graphicsLayer { scaleX = flicker; scaleY = flicker })
    }
}

@Composable
fun GroupChatScreen(vm: AppViewModel, id: String, back: () -> Unit, go: (Screen) -> Unit) {
    val g = vm.group(id) ?: run { back(); return }
    val members = g.memberIds.mapNotNull { vm.character(it) }
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { vm.warmUp() }
    LaunchedEffect(g.messages.size) { if (g.messages.isNotEmpty()) listState.animateScrollToItem(g.messages.lastIndex) }
    DisposableEffect(Unit) { onDispose { vm.stopSpeaking(); vm.scoreScene("fire:$id", null) } }
    LaunchedEffect(g.messages.size, vm.data.settings.music) {
        val recent = g.messages.takeLast(3).joinToString("\n") { it.text }
        vm.scoreScene("fire:$id", app.velthar.ai.MusicSynth.moodOf(recent).let { if (it == app.velthar.ai.Mood.CALM) app.velthar.ai.Mood.CAMPFIRE else it })
    }

    Scaffolded(g.title, back, titleIcon = { FireAvatars(members) }, actions = {
        Box {
            var menu by remember { mutableStateOf(false) }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(if (vm.data.settings.music) tr("Musik aus", "Music off") else tr("Musik an", "Music on")) },
                    { menu = false; vm.toggleMusic("fire:$id", app.velthar.ai.Mood.CAMPFIRE) }, leadingIcon = { Icon(if (vm.data.settings.music) Icons.Default.MusicOff else Icons.Default.MusicNote, null) })
                DropdownMenuItem({ Text(tr("Feuer neu entfachen (leeren)", "Rekindle (clear)")) }, { menu = false; vm.clearGroup(id) }, leadingIcon = { Icon(Icons.Default.DeleteSweep, null) })
                DropdownMenuItem({ Text(tr("Lagerfeuer löschen", "Delete campfire")) }, { menu = false; vm.deleteGroup(id); back() }, leadingIcon = { Icon(Icons.Default.Delete, null) })
            }
        }
    }, bottom = {
        Column {
            SpeechBar(vm)
            BusyBar(vm)
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(tr("Sag etwas in die Runde…", "Say something to the group…")) },
                    maxLines = 4, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { said -> input = (input.trimEnd() + " " + said).trim() } })
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ vm.sendToGroup(id, input.trim()); input = "" }, shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(56.dp), enabled = input.isNotBlank() && !vm.isWaiting("group:$id")) {
                    Icon(Icons.AutoMirrored.Filled.Send, tr("Senden", "Send"))
                }
            }
        }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp), state = listState) {
            if (g.messages.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🔥", fontSize = 56.sp)
                    Text(tr("Das Feuer knistert. ${members.joinToString(", ") { it.name.substringBefore(' ') }} sitzen schon da.",
                        "The fire crackles. ${members.joinToString(", ") { it.name.substringBefore(' ') }} are already sitting there."),
                        style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                    Text(tr("Erzähl etwas, stell eine Frage – oder lass sie streiten.", "Tell them something, ask a question – or let them argue."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(g.messages) { m ->
                val speaker = members.firstOrNull { it.name == m.speaker }
                Column {
                    if (m.role == "assistant" && speaker != null)
                        Text(speaker.name.substringBefore(' '), Modifier.padding(start = 46.dp, top = 6.dp), style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.tertiary)
                    MessageBubble(m, them = speaker, me = vm.playerCharacter, onSpeak = { vm.speak(speaker, it.text) })
                }
            }
        }
    }
}

/** Pick 2–4 companions for a new campfire. */
@Composable
fun NewCampfireDialog(vm: AppViewModel, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val all = vm.profile.characters.filter { !it.isPlayer && !it.dead && it.canDm }
    var picked by remember { mutableStateOf(setOf<String>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("🔥 Lagerfeuer", "🔥 Campfire")) },
        text = {
            Column {
                Text(tr("Wer setzt sich mit ans Feuer? (2–4)", "Who joins you at the fire? (2–4)"), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                all.forEach { c ->
                    val on = c.id in picked
                    Surface(onClick = { picked = if (on) picked - c.id else if (picked.size < 4) picked + c.id else picked },
                        shape = RoundedCornerShape(16.dp), color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CharacterAvatar(c, 36.dp); Spacer(Modifier.width(10.dp))
                            Text(c.name, Modifier.weight(1f))
                            if (on) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (all.size < 2) Text(tr("Du brauchst mindestens zwei Begleiter.", "You need at least two companions."), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton({ onCreated(vm.createGroup(picked.toList())) }, enabled = picked.size >= 2) { Text(tr("Ans Feuer", "To the fire")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Abbrechen", "Cancel")) } },
    )
}
