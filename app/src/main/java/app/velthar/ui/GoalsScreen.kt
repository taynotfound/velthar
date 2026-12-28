package app.velthar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.Goal
import app.velthar.data.tr
import app.velthar.game.Goals

/** Goals in the life book: say what you want, get small steps from the companion who keeps the book, tick them off. */
@Composable
fun GoalsScreen(vm: AppViewModel, back: () -> Unit) {
    val book = vm.profile.lifeBook; val keeper = book?.let { vm.character(it.keeper) }; val cs = MaterialTheme.colorScheme
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }; var edit by remember { mutableStateOf<Triple<String, Int, String>?>(null) }; var wipe by remember { mutableStateOf<Goal?>(null) }
    Scaffolded(tr("Ziele", "Goals"), back, titleIcon = keeper?.let { k -> { CharacterAvatar(k, 38.dp) } }) { pad ->
        if (book == null) { Text(tr("Ziele gehören ins Lebensbuch. Such dir dort zuerst aus, wer es führt.", "Goals are part of the life book. First choose there who keeps it."), Modifier.padding(pad).padding(Gap.page), style = StoryText); return@Scaffolded }
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = Gap.l), contentPadding = PaddingValues(bottom = Gap.xxl), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            item(key = "new") {
                Text(if (keeper != null) tr("Was möchtest du schaffen? ${shortName(keeper)} macht kleine Schritte daraus.", "What would you like to do? ${shortName(keeper)} turns it into small steps.") else tr("Was möchtest du schaffen?", "What would you like to do?"), Modifier.padding(vertical = Gap.s), style = StoryText)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(text, { text = it.take(160) }, Modifier.weight(1f), placeholder = { Text(tr("Mehr lesen, Führerschein, Balkon …", "Read more, driving licence, balcony …")) }, maxLines = 3, shape = MaterialTheme.shapes.extraLarge); Spacer(Modifier.width(Gap.s))
                    FilledIconButton({ vm.setGoal(text); text = "" }, Modifier.size(56.dp), enabled = text.trim().length > 2 && !vm.lifeBookBusy) { if (vm.lifeBookBusy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) else Icon(Icons.AutoMirrored.Filled.Send, tr("Plan machen", "Make a plan")) }
                }
                vm.lifeBookSays?.let { Text(it, Modifier.padding(top = Gap.s), style = MaterialTheme.typography.bodyMedium, color = cs.secondary) }
            }
            items(book.goals.sortedWith(compareBy({ Goals.reached(it) }, { -it.since })), key = { it.id }) { g -> val done = g.steps.count { it.done > 0 }
                BookPanel {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text((if (Goals.reached(g)) "🏁 " else "🎯 ") + g.what, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); IconButton({ wipe = g }) { Icon(Icons.Default.Delete, tr("Ziel löschen", "Delete the goal"), tint = cs.onSurfaceVariant) } }
                    if (g.say.isNotBlank()) Text(tr("„${g.say}“", "“${g.say}”"), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = cs.onSurfaceVariant)
                    LinearProgressIndicator({ if (g.steps.isEmpty()) 0f else done.toFloat() / g.steps.size }, Modifier.fillMaxWidth().padding(vertical = Gap.s))
                    g.steps.forEachIndexed { i, s -> val next = s === Goals.next(g)
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.tickStep(g.id, i) }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(s.done > 0, { vm.tickStep(g.id, i) })
                            Column(Modifier.weight(1f)) { Text(s.text, style = MaterialTheme.typography.bodyLarge, textDecoration = if (s.done > 0) TextDecoration.LineThrough else null, color = if (s.done > 0) cs.onSurfaceVariant else cs.onSurface)
                                if (s.done > 0) Text(dayName(s.done), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) else if (next) Text(tr("als Nächstes", "next"), style = MaterialTheme.typography.labelSmall, color = cs.primary) }
                            if (s.done == 0L) IconButton({ edit = Triple(g.id, i, s.text) }) { Icon(Icons.Default.Edit, tr("Schritt ändern", "Change the step"), Modifier.size(18.dp), tint = cs.onSurfaceVariant) }
                        }
                    }
                    if (g.steps.size < Goals.STEPS) TextButton({ edit = Triple(g.id, g.steps.size, "") }) { Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Eigener Schritt", "Your own step")) }
                }
            }
        }
    }
    edit?.let { (id, i, was) -> var t by remember(id, i) { mutableStateOf(was) }
        AlertDialog({ edit = null }, title = { Text(if (was.isEmpty()) tr("Eigener Schritt", "Your own step") else tr("Schritt ändern", "Change the step")) }, text = { OutlinedTextField(t, { t = it.take(160) }, Modifier.fillMaxWidth(), maxLines = 4) },
            confirmButton = { TextButton({ vm.writeStep(id, i, t); edit = null }, enabled = t.isNotBlank()) { Text(tr("Speichern", "Save")) } }, dismissButton = { Row { if (was.isNotEmpty()) TextButton({ vm.writeStep(id, i, ""); edit = null }) { Text(tr("Streichen", "Remove"), color = cs.error) }; TextButton({ edit = null }) { Text(tr("Abbrechen", "Cancel")) } } }) }
    wipe?.let { g -> AlertDialog({ wipe = null }, title = { Text(tr("Ziel löschen?", "Delete the goal?")) }, text = { Text(g.what) }, confirmButton = { TextButton({ vm.deleteGoal(g.id); wipe = null }) { Text(tr("Löschen", "Delete"), color = cs.error) } }, dismissButton = { TextButton({ wipe = null }) { Text(tr("Abbrechen", "Cancel")) } }) }
}
