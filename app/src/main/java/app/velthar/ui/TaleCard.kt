package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.data.*
import app.velthar.game.Tales

/** Which of your adventures you want to tell them, and a few first words to go on from (game/Tales.kt). */
@Composable
internal fun TaleCard(p: Profile, c: Character, onStart: (String) -> Unit) { val all = remember(p.stories) { Tales.open(p) }; var open by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableStateOf(all.firstOrNull()?.id) }; val type = MaterialTheme.typography; val cs = MaterialTheme.colorScheme; val n = shortName(c)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Gap.l).padding(bottom = Gap.l), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Text(tr("$n erzählen, was war", "Tell $n what happened"), style = type.headlineSmall)
        Text(tr("Such dir einen Anfang aus und schreib in deinen Worten weiter. Du kannst auch einfach im Chat loserzählen: Nenn den Ort, das Abenteuer oder ein Fundstück, dann weiß $n, worum es geht.", "Pick a beginning and go on in your own words. You can also just start telling in the chat: name the place, the adventure or something you found there, and $n knows what it is about."), Modifier.padding(bottom = Gap.s), style = type.bodyMedium, color = cs.onSurfaceVariant)
        all.take(20).forEach { s -> val on = s.id == open; val got = remember(p, s) { Tales.finds(p, s) }
            Surface({ open = if (on) null else s.id }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = if (on) cs.surfaceContainerHigh else cs.surfaceContainer) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
                Text(s.title, style = type.titleMedium)
                Text(listOfNotNull(s.state.location.takeIf { it.isNotBlank() }, if (c.id in s.companionIds) tr("$n war dabei", "$n was there") else tr("$n weiß noch nichts davon", "$n knows nothing of it yet").takeIf { c.memories.none { m -> "»${s.title}«" in m || "\"${s.title}\"" in m } } ?: tr("$n hat schon davon gehört", "$n has heard of it")).joinToString(" · "), style = type.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (on) { if (got.isNotEmpty()) Text(tr("Von dort hast du: ", "You have from there: ") + got.take(4).joinToString(), style = type.bodySmall, color = cs.onSurfaceVariant)
                    Tales.starts(p, s, c).forEach { t -> OutlinedButton({ onStart(t) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium) { Text(t.trim().replace("*", "") + " …", Modifier.fillMaxWidth(), style = type.bodyMedium) } } } } } }
    } }
