package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.data.*
import app.velthar.game.Dates

/** Where to tonight: a picture of the place, an invitation to change as you like, and off it goes. */
@Composable
internal fun DateCard(c: Character, me: Character?, myName: String, plans: List<Dates.Plan>, plays: List<Dates.Plan> = emptyList(), start: Int = Math.floorMod(localDay() + c.id.hashCode(), plans.size.toLong()).toInt(), playing: Boolean = false, onAsk: (Dates.Plan, String) -> Unit) {
    var at by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableIntStateOf(start) }; var play by androidx.compose.runtime.saveable.rememberSaveable(c.id) { mutableStateOf(playing && plays.isNotEmpty()) }; val deck = if (play) plays else plans; val plan = deck[at % deck.size]; var mine by androidx.compose.runtime.saveable.rememberSaveable(plan.id) { mutableStateOf(plan.ask) }; val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        if (plays.isNotEmpty()) ChoiceGroup(listOf(false to tr("Ausgehen", "Go out"), true to tr("Rollenspiel", "Role play")), play, { play = it })
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh, border = BorderStroke(1.dp, Gilt.copy(alpha = 0.6f))) { Column {
            val both = listOf(Figure("me", myName, "", Figure.Kind.ME, character = me), Figure(c.id, shortName(c), "", Figure.Kind.COMPANION, character = c))
            RoomScene(roomFor(plan.place) ?: Room.LOOKOUT, both, Modifier.fillMaxWidth().height(190.dp).clip(MaterialTheme.shapes.extraLarge), seed = visualSeed(plan.id), world = app.velthar.game.Life.mapOf(c).id, night = if (plan.id == "kitchen") 0.5f else 0.9f, names = false)
            Column(Modifier.fillMaxWidth().padding(Gap.m)) {
                Text("${plan.emoji} ${plan.title}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
                Text(tr("Mit ${shortName(c)}", "With ${shortName(c)}"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = cs.primary, textAlign = TextAlign.Center) } } }
        OutlinedTextField(mine, { mine = it.take(600) }, Modifier.fillMaxWidth(), label = { Text(tr("Deine Einladung", "Your invitation")) }, minLines = 2, maxLines = 6, shape = MaterialTheme.shapes.large)
        Text(if (play) tr("Ihr spielt beide eine Rolle. Aussteigen geht jederzeit: 🔴 oder dein Safeword.", "You both play a part. You can stop any time: 🔴 or your safeword.") else tr("${shortName(c)} darf auch Nein sagen. Unterwegs passiert etwas, das keiner geplant hat.", "${shortName(c)} may also say no. On the way something happens that nobody planned."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            FilledTonalButton({ at++ }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { FitText(if (play) tr("Etwas anderes", "Something else") else tr("Woandershin", "Elsewhere"), LocalTextStyle.current) }
            Button({ onAsk(plan, mine.trim()) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp), enabled = mine.isNotBlank()) { FitText(if (play) tr("Vorschlagen", "Suggest") else tr("Einladen", "Invite"), LocalTextStyle.current) }
        }
    }
}
