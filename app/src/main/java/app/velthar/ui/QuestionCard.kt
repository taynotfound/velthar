package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.Character
import app.velthar.data.localDay
import app.velthar.data.tr
import app.velthar.game.Both

/** Draws a card for two: the question, your answer, and off it goes. */
@Composable
internal fun QuestionCard(c: Character, onSend: (String, String) -> Unit) {
    val deck = remember(c.id, c.shared.size) { Both.deck(c, localDay()) }; var at by remember { mutableIntStateOf(0) }; var mine by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableStateOf("") }; val card = deck[at % deck.size]; val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, border = BorderStroke(1.dp, Gilt.copy(alpha = 0.6f))) {
            Column(Modifier.padding(horizontal = Gap.xl, vertical = Gap.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.m)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { CharacterAvatar(c, 36.dp); Text(tr("Für dich und ${shortName(c)}", "For you and ${shortName(c)}"), style = MaterialTheme.typography.labelLarge, color = cs.primary) }
                Text(card.ask, style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
                if (c.shared.any { it.card == card.id }) Text(tr("Habt ihr schon einmal beantwortet", "You two have answered this before"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
        OutlinedTextField(mine, { mine = it.take(600) }, Modifier.fillMaxWidth(), label = { Text(tr("Deine Antwort", "Your answer")) }, minLines = 2, maxLines = 6, shape = MaterialTheme.shapes.large)
        Text(tr("${shortName(c)} beantwortet danach dieselbe Frage. Beides steht dann in eurer Chronik.", "${shortName(c)} answers the same question next. Both answers go into your chronicle."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            FilledTonalButton({ at++ }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { FitText(tr("Andere Karte", "Other card"), LocalTextStyle.current) }
            Button({ onSend(card.ask, mine.trim()) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp), enabled = mine.isNotBlank()) { FitText(tr("Antworten", "Answer"), LocalTextStyle.current) }
        }
    }
}

/** In the chronicle: the questions you both answered, side by side. */
@Composable
internal fun WhatYouTold(c: Character, modifier: Modifier) { if (c.shared.isEmpty()) return; val cs = MaterialTheme.colorScheme; var all by remember { mutableStateOf(false) }
    Surface(modifier, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            Text(tr("Das wisst ihr voneinander", "What you know of each other"), style = MaterialTheme.typography.titleMedium)
            c.shared.asReversed().take(if (all) 99 else 2).forEach { s -> Both.of(s.card)?.let { q -> Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(q.ask, style = MaterialTheme.typography.labelLarge, color = cs.primary)
                for ((who, said) in listOf(tr("Du", "You") to s.mine, shortName(c) to s.theirs)) { Text(who, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp)); Text(said, style = StoryText.copy(fontSize = 16.sp, lineHeight = 23.sp)) } } } }
            if (c.shared.size > 2 && !all) TextButton({ all = true }) { Text(tr("Alle ${c.shared.size} zeigen", "Show all ${c.shared.size}")) }
        }
    } }
