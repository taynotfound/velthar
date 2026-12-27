package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Venture

/** Between the talk and the text line: when the talk is itching for the road, the way out of the door; and back into an adventure that is still going. */
@Composable
internal fun VentureBar(vm: AppViewModel, c: Character, chat: PrivateChat, calm: Boolean, play: (String) -> Unit) {
    LaunchedEffect(vm.ventured) { vm.ventured?.let { id -> vm.ventured = null; if (vm.story(id)?.companionIds?.contains(c.id) == true) play(id) } }
    if (!c.canDm || vm.isWaiting(Venture.key(c.id)) || vm.isWaiting(c.id) || !calm) return   // while they pack, the busy line above says so
    val running = Venture.running(vm.profile, c.id)
    val title: String; val line: String; val tap: () -> Unit
    if (running != null) { title = running.title; line = tr("Euer Abenteuer wartet", "Your adventure is waiting"); tap = { play(running.id) } }
    else if (Venture.calls(chat.messages)) { title = tr("Zusammen aufbrechen", "Set out together"); line = tr("Macht ein Abenteuer daraus · 1 Nachricht", "Turn it into an adventure · 1 message"); tap = { vm.startVenture(c.id) } }
    else return
    val cs = MaterialTheme.colorScheme
    Surface(tap, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).heightIn(min = 52.dp), shape = MaterialTheme.shapes.large, color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Explore, null, Modifier.size(24.dp)); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(line, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}
