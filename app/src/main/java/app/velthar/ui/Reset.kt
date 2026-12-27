package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.tr

/** One plain question before something is gone for good. */
@Composable
fun SureDialog(title: String, text: String, yes: String, onDismiss: () -> Unit, onYes: () -> Unit) = AlertDialog(onDismiss, title = { Text(title) }, text = { Text(text) },
    confirmButton = { TextButton({ onDismiss(); onYes() }) { Text(yes, color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton(onDismiss) { Text(tr("Abbrechen", "Cancel")) } })

/** An optional extra in a reset dialog ("also take back the gifts"). */
data class ResetOption(val label: String, val default: Boolean)

/**
 * "Von vorn": says plainly what goes and what stays, lets the player pick the optional parts, and only then resets.
 * [onConfirm] gets the chosen options in the order given.
 */
@Composable
fun ResetDialog(title: String, goes: List<String>, stays: List<String>, options: List<ResetOption> = emptyList(),
                onDismiss: () -> Unit, onConfirm: (List<Boolean>) -> Unit) {
    val picked = remember { options.map { it.default }.toMutableStateList() }
    val cs = MaterialTheme.colorScheme
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("Wird vergessen:", "Will be forgotten:"), style = MaterialTheme.typography.labelLarge, color = cs.error)
                goes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                if (stays.isNotEmpty()) {
                    Text(tr("Bleibt:", "Stays:"), style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.padding(top = 10.dp))
                    stays.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
                }
                options.forEachIndexed { i, o ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(picked[i], { picked[i] = it })
                        Text(o.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(picked.toList()); onDismiss() }) { Text(tr("Von vorn beginnen", "Start over"), color = cs.error) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Abbrechen", "Cancel")) } })
}

@Composable
fun ResetCompanionDialog(vm: AppViewModel, charId: String, onDismiss: () -> Unit) {
    val c = vm.character(charId) ?: return onDismiss()
    val first = shortName(c)
    ResetDialog(
        tr("Mit $first ganz von vorn?", "Start over with $first?"),
        goes = listOf(
            tr("der ganze Chat", "the whole chat"),
            tr("Zuneigung (zurück auf den Anfang)", "affection (back to the start)"),
            tr("Meilensteine & Erinnerungen", "milestones & memories"),
            tr("was $first über dich weiß", "what $first knows about you"),
            tr("was $first erlebt hat – auch, was andere davon wissen", "what $first lived through – and what others heard of it"),
        ),
        stays = listOf(tr("$first selbst mit Aussehen, Persönlichkeit und Porträt", "$first themself, with look, personality and portrait"),
            tr("gemeinsame Storys", "stories together")),
        options = listOf(
            ResetOption(tr("${first}s Tasche zurück auf die Startsachen", "$first's bag back to the starting items"), true),
            ResetOption(tr("Geschenke von $first auch aus deiner Tasche nehmen", "Also take $first's gifts out of your bag"), false),
        ),
        onDismiss = onDismiss,
    ) { (bag, gifts) -> vm.resetCompanion(charId, resetBag = bag, dropGifts = gifts) }
}

@Composable
fun RestartStoryDialog(vm: AppViewModel, storyId: String, onDismiss: () -> Unit) {
    val s = vm.story(storyId) ?: return onDismiss()
    val met = vm.profile.characters.filter { it.metIn == s.title }
    ResetDialog(
        tr("»${s.title}« von vorn?", "Restart \"${s.title}\"?"),
        goes = listOf(
            tr("alle Szenen und Entscheidungen", "all scenes and choices"),
            tr("Ort, Gold, Quests, Wissen, Ruf in dieser Story", "place, gold, quests, knowledge, reputation in this story"),
            tr("was die Story bei deinen Begleitern verändert hat (Herzen, Meilensteine)", "what the story changed in your companions (hearts, milestones)"),
        ),
        stays = listOf(tr("Titel, Welt, Begleiter und Dorf", "title, world, companions and village"), tr("deine Skill-Stufen", "your skill levels")),
        options = if (met.isEmpty()) emptyList() else listOf(ResetOption(
            tr("Auch ${met.joinToString { shortName(it) }} vergessen (hier kennengelernt)", "Also forget ${met.joinToString { shortName(it) }} (met here)"), false)),
        onDismiss = onDismiss,
    ) { opts -> vm.restartStory(storyId, forgetMet = opts.firstOrNull() == true) }
}

@Composable
fun ResetAllDialog(vm: AppViewModel, onDismiss: () -> Unit) = ResetDialog(
    tr("Alles auf Anfang?", "Everything back to the start?"),
    goes = listOf(
        tr("alle Chats mit allen Begleitern, samt Zuneigung, Erinnerungen und Eigenleben", "all chats with all companions, with affection, memories and their own lives"),
        tr("der Fortschritt in allen Storys (sie beginnen von vorn)", "progress in every story (they start over)"),
        tr("alle Lagerfeuer-Gespräche", "all campfire talks"),
    ),
    stays = listOf(tr("deine Begleiter, Storys, Welten und Dörfer", "your companions, stories, worlds and villages"),
        tr("Münzen, Skills, Einstellungen und KI-Schlüssel", "coins, skills, settings and AI keys")),
    onDismiss = onDismiss,
) { vm.resetAllProgress() }
