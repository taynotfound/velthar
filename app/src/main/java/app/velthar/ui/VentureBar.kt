package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Dreams
import app.velthar.game.Venture
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Cloud

/** Between the talk and the text line: when the talk is itching for the road, the way out of the door; and back into an adventure that is still going. */
@Composable
internal fun VentureBar(vm: AppViewModel, c: Character, chat: PrivateChat, calm: Boolean, play: (String) -> Unit) {
    LaunchedEffect(vm.ventured) { vm.ventured?.let { id -> vm.ventured = null; if (vm.story(id)?.companionIds?.contains(c.id) == true) play(id) } }
    if (c.dead) { if (!calm) return; val on = app.velthar.game.Beyond.running(vm.profile, c.id)
        Way(Icons.Default.LocalFireDepartment, on?.title ?: tr("${shortName(c)} zurückholen", "Bring ${shortName(c)} back"), if (on != null) tr("Der Weg hinüber wartet", "The way across is waiting") else tr("Abenteuer bis auf die andere Seite · 1 Nachricht", "Adventure to the other side · 1 message")) { vm.startBeyond(c.id)?.let(play) }
        return }
    if (!c.canDm || vm.isWaiting(Venture.key(c.id)) || vm.isWaiting(c.id) || !calm) return   // while they pack, the busy line above says so
    if (remember(chat.messages, vm.profile.filters, c.affection) { app.velthar.game.Embers.scene(chat.messages, app.velthar.game.Grown.cast(vm.profile, listOf(c)), c) }) return   // nobody is setting out right now
    val running = Venture.running(vm.profile, c.id)
    val title: String; val line: String; val tap: () -> Unit
    if (running != null) { title = running.title; line = tr("Euer Abenteuer wartet", "Your adventure is waiting"); tap = { play(running.id) } }
    else if (Venture.calls(chat.messages)) { title = tr("Zusammen aufbrechen", "Set out together"); line = tr("Macht ein Abenteuer daraus · 1 Nachricht", "Turn it into an adventure · 1 message"); tap = { vm.startVenture(c.id) } }
    else { val dream = Dreams.running(vm.profile, c.id); val woke = remember(chat.messages, vm.profile.stories, vm.profile.filters) { Dreams.lately(app.velthar.game.Grown.cast(vm.profile, listOf(c), chat.messages), c)?.let { s -> Dreams.morning(s, chat.messages)?.let { s to it } } }
        if (dream != null) Way(Icons.Default.Bedtime, dream.title, tr("Der Traum wartet auf dich", "The dream is waiting for you")) { play(dream.id) }
        else if (woke != null && (woke.second == Dreams.Morning.SHY || woke.second == Dreams.Morning.ASKED)) { val asked = woke.second == Dreams.Morning.ASKED; val say = if (asked) Dreams.awake() else Dreams.ask()
            Way(Icons.Default.Bedtime, if (asked) tr("Den Traum weiterträumen, wach", "Go on dreaming, awake") else tr("Nach dem Traum fragen", "Ask about the dream"), "»" + woke.first.title + "« · " + tr("1 Nachricht", "1 message")) { vm.sendToCompanion(c.id, say) } }
        else if (Dreams.may(c, vm.profile) && Dreams.calls(chat.messages)) Way(Icons.Default.Bedtime, app.velthar.game.Eyes.whose(shortName(c)).let { tr("In $it Traum gehen", "Step into $it dream") }, tr("Kurz und seltsam · 1 Nachricht", "Short and strange · 1 message")) { vm.startDream(c.id)?.let(play) }
        else remember(chat.messages, vm.profile.filters, c.affection) { app.velthar.game.Daydreams.offer(c, app.velthar.game.Grown.cast(vm.profile, listOf(c), chat.messages), chat.messages) }?.let { o -> val d = app.velthar.game.Daydreams; val real = o == app.velthar.game.Daydreams.Offer.REAL
            Way(Icons.Default.Cloud, if (real) tr("Und wenn es wahr wird?", "What if it came true?") else tr("Nach einem Tagtraum fragen", "Ask for a daydream"), if (real) tr("Näher rücken · 1 Nachricht", "Move closer · 1 message") else tr("${shortName(c)} erzählt, du hörst zu · 1 Nachricht", "${shortName(c)} tells, you listen · 1 message")) { vm.sendToCompanion(c.id, if (real) d.real() else d.ask()) } }
        return }
    Way(Icons.Default.Explore, title, line, tap)
}

@Composable
private fun Way(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, line: String, tap: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(tap, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).heightIn(min = 52.dp), shape = MaterialTheme.shapes.large, color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(24.dp)); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(line, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}
