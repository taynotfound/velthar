package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Met

/** The people the narrator brought in: each of them can stay in touch, and then you write to them like to anyone else. */
@Composable
internal fun MetPeople(vm: AppViewModel, s: Story, most: Int, talk: (String) -> Unit, modifier: Modifier = Modifier, me: String? = null, title: Boolean = true) {
    val people = remember(s.state.npcs, s.companionIds, vm.profile.characters) { Met.people(s, vm.profile).let { if (me != null) it.reversed() else it }.take(most) }
    if (people.isEmpty()) return
    val kept = Met.kept(s, vm.profile); val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        if (title) Text(tr("Wen du getroffen hast", "Who you met"), style = MaterialTheme.typography.labelLarge)
        people.forEach { (name, _) -> val about = Met.about(s, name); val c = kept[name]; val asked = vm.isWaiting(Met.key(s.id, name))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (c != null) CharacterAvatar(c, 40.dp) else Avatar("${s.id}:$name", "", name, 40.dp)
                Column(Modifier.weight(1f).padding(horizontal = Gap.s)) {
                    Text(c?.name ?: name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (about.isNotBlank()) Text(about, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.75f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (c != null) FilledTonalButton({ talk(c.id) }, contentPadding = PaddingValues(horizontal = 14.dp)) { Icon(Icons.AutoMirrored.Filled.Chat, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Schreiben", "Write")) }
                else if (asked) CircularProgressIndicator(Modifier.padding(horizontal = 20.dp).size(22.dp), strokeWidth = 2.dp, color = cs.primary)
                else FilledTonalIconButton({ if (me != null) vm.keepInTouch(s, name, me) else vm.keepInTouch(s.id, name) }) { Icon(Icons.Default.PersonAdd, tr("Mit $name in Kontakt bleiben", "Stay in touch with $name")) }
            }
        }
        if (people.any { it.first !in kept }) Text(tr("Tippe auf das Zeichen, und ihr bleibt in Kontakt: Wer dich aus dem Abenteuer kennt, schreibt dir danach. Kostet eine Nachricht.", "Tap the sign to stay in touch: whoever knows you from the adventure writes to you afterwards. Costs one message."),
            style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.7f))
    }
}

/** The same for somebody of a village or city you have already talked to, right where you meet them. */
@Composable
internal fun StayInTouch(vm: AppViewModel, s: Story, name: String, talk: (String) -> Unit) {
    if (name !in s.state.npcs) return
    val c = Met.kept(s, vm.profile)[name]; val asked = vm.isWaiting(Met.key(s.id, name)); val size = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    if (c != null) OutlinedButton({ talk(c.id) }, size) { CharacterAvatar(c, 24.dp); Spacer(Modifier.width(8.dp)); Text(tr("Briefe an ${shortName(c)}", "Letters to ${shortName(c)}")) }
    else OutlinedButton({ vm.keepInTouch(s.id, name) }, size, enabled = !asked) {
        if (asked) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.PersonAdd, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp)); Text(if (asked) tr("Schreibt dir gerade …", "Writing to you …") else tr("In Kontakt bleiben · 1 Nachricht", "Stay in touch · 1 message")) }
}
