package app.velthar.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.Roll
import app.velthar.data.SkillProgress
import app.velthar.data.tr
import app.velthar.data.label
import app.velthar.game.Checks
import app.velthar.game.Helpers
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Under a risky choice: what it takes and how likely it works. */
@Composable
internal fun Odds(plain: Checks.Check, skills: List<SkillProgress>, modifier: Modifier = Modifier) {
    val sheet = LocalSheet.current; val c = app.velthar.game.PenPaper.on(plain, sheet); val held = sheet?.let { app.velthar.game.PenPaper.hinders(it, c.skill) }.orEmpty()
    val cs = MaterialTheme.colorScheme; val worn = LocalWorn.current; val p = Checks.chance(c, skills, worn); val gear = remember(c.skill, worn) { app.velthar.game.Gear.helps(c.skill, worn) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) { D20(null, 18.dp, cs.primary); Spacer(Modifier.width(6.dp)); Text("${label(c.skill)} · ${c.hard.label} · $p\u00A0%" + (gear?.let { " · ${itemEmoji(it)} +1" } ?: "") + (if (held.isEmpty()) "" else " · " + held.joinToString("") { it.emoji } + " −${c.harder}"), style = MaterialTheme.typography.labelMedium, color = cs.primary) }
}

/** Somebody offers to help with a risky move; [on]: you have said yes. */
@Composable
internal fun HelpChip(h: Helpers.Helper, who: app.velthar.data.Character?, on: Boolean, enabled: Boolean, modifier: Modifier = Modifier, set: (Boolean) -> Unit) = FilterChip(on, { set(!on) }, { val n = h.name.substringBefore(' '); Text(if (on) tr("$n hilft dir · +${h.plus}", "$n helps you · +${h.plus}") else tr("$n um Hilfe bitten · +${h.plus}", "Ask $n for help · +${h.plus}")) }, modifier, enabled,
    leadingIcon = who?.let { c -> { CharacterAvatar(c, 22.dp) } })

/** The die under your move. [fresh]: it has only just been thrown and still tumbles. */
@Composable
internal fun RollCard(r: Roll, fresh: Boolean, modifier: Modifier = Modifier, on: Color = MaterialTheme.colorScheme.onSurface) {
    val cs = MaterialTheme.colorScheme; val end = Checks.end(r); val spin = remember { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(Unit) { if (spin.value < 1f) spin.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    val lies = spin.value > 0.96f; val shown = if (lies) r.die else (r.die * 7 + (spin.value * 14).toInt() * 11) % 20 + 1
    // On a coloured bubble the outcome borrows from the text colour, so that it stays readable.
    val c = if (!lies) on.copy(alpha = 0.7f) else when (end) { Checks.End.TRIUMPH -> cs.primary; Checks.End.SUCCESS, Checks.End.PRICE -> lerp(cs.primary, on, 0.25f); else -> cs.error }.let { if (on == cs.onSurface) it else lerp(it, on, 0.45f) }
    val said = "${label(r.skill)}: ${r.die} + ${r.bonus} ${tr("gegen", "against")} ${r.need}, ${end.label}"
    Row(modifier.clearAndSetSemantics { contentDescription = said }, verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.End) {
            Text(if (lies) end.label else "…", style = MaterialTheme.typography.titleSmall, color = c)
            Text(if (lies) "${label(r.skill)} ${r.die}${if (r.bonus > 0) " + ${r.bonus}" else ""} ${tr("gegen", "vs")} ${r.need}${if (r.helper.isBlank()) "" else tr(" · mit ", " · with ") + r.helper.substringBefore(' ')}" else label(r.skill), style = MaterialTheme.typography.labelSmall, color = on.copy(alpha = 0.75f))
        }
        Spacer(Modifier.width(10.dp))
        D20(shown, 46.dp, c, on = on, modifier = Modifier.rotate((1f - spin.value) * 720f).scale(1f + 0.25f * sin(spin.value * PI.toFloat())), full = lies && (end == Checks.End.TRIUMPH || end == Checks.End.FUMBLE))
    }
}

/** With friends nobody tells you what a move takes: you say it yourself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RollDialog(skills: List<SkillProgress>, onClose: () -> Unit, onPick: (Checks.Check) -> Unit) {
    val known = remember { Checks.known(skills) }; var skill by remember { mutableStateOf(known.first()) }; var hard by remember { mutableStateOf(Checks.Hard.MEDIUM) }
    AlertDialog(onClose, title = { Text(tr("Worauf würfelst du?", "What do you roll for?")) }, confirmButton = { TextButton({ onPick(Checks.Check(skill, hard)) }) { Text(tr("Würfel bereitlegen", "Ready the die")) } }, dismissButton = { TextButton(onClose) { Text(tr("Abbrechen", "Cancel")) } }, text = {
        Column { FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { known.forEach { FilterChip(it == skill, { skill = it }, { Text(label(it)) }) } }
            FlowRow(Modifier.padding(top = Gap.s), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Checks.Hard.entries.forEach { FilterChip(it == hard, { hard = it }, { Text(it.label) }) } }
            Odds(Checks.Check(skill, hard), skills, Modifier.padding(top = Gap.s)); Text(tr("Gewürfelt wird beim Senden. Alle sehen das Ergebnis, und der Erzähler hält sich daran.", "The die is thrown when you send. Everyone sees the result, and the narrator sticks to it."), Modifier.padding(top = Gap.s), style = MaterialTheme.typography.bodySmall) }
    })
}

/** A twenty-sided die from the front: a hexagon with the upturned face in the middle. */
@Composable
private fun D20(number: Int?, size: Dp, color: Color, modifier: Modifier = Modifier, full: Boolean = false, on: Color = MaterialTheme.colorScheme.onSurface) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val m = Offset(this.size.width / 2, this.size.height / 2); val r = this.size.minDimension / 2 * 0.95f
            fun at(deg: Int, k: Float) = m + Offset(cos(deg * PI / 180).toFloat() * r * k, sin(deg * PI / 180).toFloat() * r * k)
            fun shape(p: List<Offset>) = Path().apply { p.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }
            val rim = List(6) { at(-90 + it * 60, 1f) }; val face = List(3) { at(-90 + it * 120, 0.68f) }; val line = Stroke(maxOf(1.dp.toPx(), r * 0.045f), join = androidx.compose.ui.graphics.StrokeJoin.Round)
            rim.indices.forEach { i -> drawPath(shape(listOf(m, rim[i], rim[(i + 1) % 6])), color.copy(alpha = if (full) 0.75f else 0.10f + 0.05f * ((i + 1) % 4))) }
            drawPath(shape(face), color.copy(alpha = if (full) 1f else 0.28f))
            face.forEachIndexed { i, f -> listOf(-1, 0, 1).forEach { d -> drawLine(color.copy(alpha = 0.7f), f, rim[(i * 2 + d + 6) % 6], line.width * 0.7f) } }
            drawPath(shape(face), color, style = line); drawPath(shape(rim), color, style = line)
        }
        number?.let { Text("$it", Modifier.padding(top = size * 0.04f), fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.3f).sp, color = if (full) cs.surface else on) }
    }
}
