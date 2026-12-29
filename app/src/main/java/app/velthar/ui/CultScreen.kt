package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Cults

private val ROBES = listOf(Color(0xFF3A1430) to Color(0xFF8C2F4B), Color(0xFF10302E) to Color(0xFF2E7A66), Color(0xFF1C1B45) to Color(0xFF5A4AA8))
private val CANDLE = Color(0xFFF6E3B8)

/** The three cults of this Velthar (game/Cults.kt): what one hears of them, joining, the rite of the day, and what is behind it. */
@Composable
fun CultScreen(vm: AppViewModel, play: (String) -> Unit, back: () -> Unit) = Scaffolded(tr("Kulte", "Cults"), back) { pad -> val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val p = vm.profile; val mine = Cults.mine(p)
    var open by rememberSaveable { mutableIntStateOf(mine?.id ?: -1) }
    Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(tr("Alles ausgedacht und ausgewürfelt. In deinem Velthar gibt es genau diese drei, und manche deiner Leute sind heimlich dabei.", "All made up and rolled by dice. Your Velthar has exactly these three, and some of your people secretly belong."), style = type.bodyMedium, color = cs.onSurfaceVariant)
        Cults.all(p).sortedBy { it.id != mine?.id }.forEach { c -> CultCard(vm, c, open == c.id, { open = if (open == c.id) -1 else c.id }, play) }
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(tr("Figuren dürfen Mitglied sein und werben", "Characters may belong and recruit"), style = type.titleSmall); Text(tr("Aus heißt: Keiner spricht dich darauf an.", "Off means nobody brings it up."), style = type.bodySmall, color = cs.onSurfaceVariant) }
            Switch(p.cults, { on -> vm.updateProfile { it.copy(cults = on) } }) }
        Spacer(Modifier.height(Gap.xl)) } }

@Composable
private fun CultCard(vm: AppViewModel, c: Cults.Cult, open: Boolean, onOpen: () -> Unit, play: (String) -> Unit) { val type = MaterialTheme.typography; val p = vm.profile; val m = p.cult?.takeIf { it.id == c.id }; val (dark, light) = ROBES[c.id % ROBES.size]; val members = remember(p.characters, p.cults) { p.characters.filter { Cults.of(it, p)?.id == c.id } }
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp), color = dark, contentColor = CANDLE, modifier = Modifier.fillMaxWidth()) { Column(Modifier.background(Brush.verticalGradient(listOf(light, dark))).padding(Gap.l), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) { Text(shown(c.sign), fontSize = 34.sp) }
            Column(Modifier.weight(1f).padding(start = Gap.m)) { Text(c.name, style = type.titleLarge, color = CANDLE); Text(tr("verehrt: ", "adores: ") + c.core, style = type.bodyMedium, color = CANDLE.copy(alpha = 0.85f)); if (m != null) Text("✦ " + c.ranks[m.rank.coerceIn(0, 2)], style = type.labelLarge, color = Color(0xFFFFC861)) } }
        if (open) { Text(c.tale + ".", style = type.bodyLarge, fontStyle = FontStyle.Italic, color = CANDLE)
            c.rows.forEach { (k, de, en) -> Column { Text(tr(k.first, k.second), style = type.labelMedium, color = Color(0xFFFFC861)); Text(tr(de, en), style = type.bodyMedium, color = CANDLE) } }
            Column { Text(tr("Gruß", "Greeting"), style = type.labelMedium, color = Color(0xFFFFC861)); Text("»${c.hello}«", style = type.bodyMedium, color = CANDLE) }
            if (m != null) { Text(tr("Deine Stufen: ", "Your steps: ") + c.ranks.mapIndexed { i, r -> if (i == m.rank) "[$r]" else r }.joinToString(" → "), style = type.bodyMedium, color = CANDLE)
                if (m.rank < 2) LinearProgressIndicator({ (m.done % Cults.STEPS) / Cults.STEPS.toFloat() }, Modifier.fillMaxWidth(), color = Color(0xFFFFC861), trackColor = Color.Black.copy(alpha = 0.35f))
                else Surface(shape = RoundedCornerShape(14.dp), color = Color.Black.copy(alpha = 0.45f), contentColor = CANDLE) { Column(Modifier.padding(Gap.m)) { Text(tr("Was dahintersteckt", "What is behind it"), style = type.labelLarge, color = Color(0xFFFFC861)); Text(c.truth + ".", style = type.bodyMedium) } }
                if (members.isNotEmpty()) Text(tr("Auch dabei: ", "Also in it: ") + members.joinToString { shortName(it) }, style = type.bodyMedium, color = CANDLE) }
            else if (members.isNotEmpty()) Text(if (members.size == 1) tr("Jemand, den du kennst, gehört dazu.", "Somebody you know belongs to it.") else tr("${members.size} Leute, die du kennst, gehören dazu.", "${members.size} people you know belong to it."), style = type.bodyMedium, color = CANDLE)
            val ink = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFC861), contentColor = Color(0xFF2A1A05), disabledContainerColor = Color.Black.copy(alpha = 0.35f), disabledContentColor = CANDLE.copy(alpha = 0.8f))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { val may = Cults.may(p, java.time.LocalDate.now().toEpochDay())
                if (m != null) Button({ vm.cultRite() }, enabled = may, colors = ink) { Text(if (may) tr("Ritual vollziehen (+${Cults.PAY} Münzen)", "Perform the rite (+${Cults.PAY} coins)") else tr("Heute schon getan", "Done for today")) } else Button({ vm.joinCult(c.id) }, colors = ink) { Text(if (p.cult == null) tr("Beitreten", "Join") else tr("Überlaufen", "Switch sides")) }
                OutlinedButton({ play(vm.cultStory(c, listOfNotNull(vm.partner?.id))) }, colors = ButtonDefaults.outlinedButtonColors(contentColor = CANDLE)) { Text(if (m != null) tr("Hinuntergehen", "Go down there") else tr("Der Sache nachgehen", "Look into it")) }
                if (m != null) TextButton({ vm.leaveCult() }, colors = ButtonDefaults.textButtonColors(contentColor = CANDLE)) { Text(tr("Austreten", "Leave")) } } } } } }
