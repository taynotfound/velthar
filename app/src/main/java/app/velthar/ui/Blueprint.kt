package app.velthar.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.tr
import app.velthar.game.CoupTargets
import app.velthar.game.Coups
import kotlin.math.abs
import kotlin.math.min

private val PAPER = Color(0xFF173A5E); private val PAPER_DEEP = Color(0xFF0F2742); private val INK = Color(0xFFDCEBFA); private val PEN = Color(0xFFFF8A5B); private val DONE = Color(0xFF8FD9A8); private val GOLD = Color(0xFFF3C877)

/** The plan of the house, white on blue, with the way you mean to take in red pencil. [stand]: how far you are, null while you are still planning. */
@Composable
internal fun Blueprint(t: CoupTargets.Target, modifier: Modifier = Modifier, stand: Coups.Stand? = null) {
    val was = LocalDensity.current; val d = remember(was) { Density(was.density, was.fontScale.coerceAtMost(1.12f)) }; val measure = rememberTextMeasurer(); val pulse by rememberInfiniteTransition(label = "here").animateFloat(0f, 1f, infiniteRepeatable(tween(1600)), label = "here")
    val said = t.stages.mapIndexed { i, s -> "${i + 1}. ${s.place}" }.joinToString(". ") + (stand?.let { ". " + tr("Ihr seid bei ${it.stage + 1}.", "You are at ${it.stage + 1}.") }.orEmpty())
    CompositionLocalProvider(LocalDensity provides d) { Canvas(modifier.fillMaxWidth().aspectRatio(1.28f).clip(RoundedCornerShape(10.dp)).clearAndSetSemantics { contentDescription = said }) {
        val alarm = stand?.alarm ?: 0
        drawRect(Brush.radialGradient(listOf(lerp(PAPER, Color(0xFF6A2030), alarm * 0.12f), lerp(PAPER_DEEP, Color(0xFF3A1020), alarm * 0.12f)), Offset(size.width * 0.45f, size.height * 0.4f), size.width * 0.8f))
        // Squared paper, folded twice.
        val step = 14.dp.toPx(); var x = 0f; var n = 0; while (x < size.width) { drawLine(INK.copy(alpha = if (n % 5 == 0) 0.10f else 0.045f), Offset(x, 0f), Offset(x, size.height)); x += step; n++ }
        var y = 0f; n = 0; while (y < size.height) { drawLine(INK.copy(alpha = if (n % 5 == 0) 0.10f else 0.045f), Offset(0f, y), Offset(size.width, y)); y += step; n++ }
        listOf(1 / 3f, 2 / 3f).forEach { f -> val fx = size.width * f; drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f), Color.White.copy(alpha = 0.06f), Color.Transparent), fx - 7.dp.toPx(), fx + 7.dp.toPx()), Offset(fx - 7.dp.toPx(), 0f), Size(14.dp.toPx(), size.height)) }
        // A cup stood here for half the night.
        drawCircle(Color(0xFF8A6A48).copy(alpha = 0.20f), 26.dp.toPx(), Offset(size.width * 0.86f, size.height * 0.86f), style = Stroke(3.dp.toPx())); drawArc(Color(0xFF8A6A48).copy(alpha = 0.16f), 20f, 140f, false, Offset(size.width * 0.86f - 27.dp.toPx(), size.height * 0.86f - 25.dp.toPx()), Size(54.dp.toPx(), 52.dp.toPx()), style = Stroke(5.dp.toPx()))
        val m = 9.dp.toPx(); fun at(s: CoupTargets.Stage) = Rect(m + (size.width - 2 * m) * s.x / 100f, m + (size.height - 2 * m) * s.y / 100f, m + (size.width - 2 * m) * (s.x + s.w) / 100f, m + (size.height - 2 * m) * (s.y + s.h) / 100f)
        val rooms = t.stages.map(::at)
        rooms.forEachIndexed { i, r -> val past = stand != null && (i < stand.stage || stand.done); val here = stand != null && i == stand.stage && !stand.done
            drawRect(if (here) GOLD.copy(alpha = 0.16f + 0.10f * abs(1 - 2 * pulse)) else if (past) DONE.copy(alpha = 0.12f) else INK.copy(alpha = 0.05f), r.topLeft, r.size); wall(r) }
        // Doors where the way goes through, then the way itself.
        val spots = rooms.mapIndexed { i, r -> if (i == Coups.VAULT) r.center + Offset(0f, r.height * 0.16f) else r.center + Offset(0f, r.height * 0.20f) }
        for (i in 0 until spots.size - 1) { door(rooms[i], spots[i], spots[i + 1]); door(rooms[i + 1], spots[i + 1], spots[i]) }
        for (i in 0 until spots.size - 1) { val gone = stand != null && i < stand.stage; val a = spots[i]; val b = spots[i + 1]; val mid = (a + b) / 2f; val bow = Offset(-(b - a).y, (b - a).x) * 0.10f
            val p = Path().apply { moveTo(a.x, a.y); quadraticTo(mid.x + bow.x, mid.y + bow.y, b.x, b.y) }
            drawPath(p, if (gone) DONE else PEN, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, pathEffect = if (gone) null else PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx())))) }
        rooms.forEachIndexed { i, r -> val s = t.stages[i]; val c = spots[i]; val here = stand != null && i == stand.stage && !stand.done; val past = stand != null && (i < stand.stage || stand.done); val ink = if (past) DONE else if (here) GOLD else PEN
            if (here) drawCircle(GOLD.copy(alpha = 0.5f * (1 - pulse)), 11.dp.toPx() + 15.dp.toPx() * pulse, c, style = Stroke(2.dp.toPx()))
            drawCircle(PAPER_DEEP, 11.dp.toPx(), c); drawCircle(ink, 11.dp.toPx(), c, style = Stroke(1.8.dp.toPx()))
            val mark = measure.measure(if (past) "✓" else "${i + 1}", TextStyle(color = ink, fontFamily = HandFont, fontSize = 17.sp)); drawText(mark, topLeft = c - Offset(mark.size.width / 2f, mark.size.height / 2f))
            val wide = (r.width - 8.dp.toPx()).toInt().coerceAtLeast(1); val name = s.place.substringBefore(','); var big = 17f; var l = measure.measure(name, TextStyle(color = INK, fontFamily = HandFont, fontSize = big.sp, lineHeight = (big * 0.95f).sp, textAlign = TextAlign.Center), TextOverflow.Ellipsis, maxLines = 3, constraints = Constraints(minWidth = wide, maxWidth = wide))
            // Long names in narrow rooms are written smaller, as one does.
            while (big > 11f && (l.hasVisualOverflow || l.size.height > c.y - 12.dp.toPx() - r.top || (0 until l.lineCount).any { k -> val e = l.getLineEnd(k); e < name.length && e > 0 && !name[e - 1].isWhitespace() && name[e - 1] != '-' })) { big -= 1f; l = measure.measure(name, TextStyle(color = INK, fontFamily = HandFont, fontSize = big.sp, lineHeight = (big * 0.95f).sp, textAlign = TextAlign.Center), TextOverflow.Ellipsis, maxLines = 3, constraints = Constraints(minWidth = wide, maxWidth = wide)) }
            drawText(l, topLeft = Offset(r.left + 4.dp.toPx(), r.top + 3.dp.toPx()))
            if (i == Coups.VAULT) { val e = measure.measure(shown(t.emoji), TextStyle(fontSize = 17.sp)); drawText(e, topLeft = c + Offset(12.dp.toPx(), -e.size.height / 2f), alpha = if (stand?.got == true) 0.35f else 1f) } }
    } }
}

private fun DrawScope.wall(r: Rect) { drawRect(INK.copy(alpha = 0.85f), r.topLeft, r.size, style = Stroke(2.6.dp.toPx())); val i = 3.dp.toPx(); drawRect(INK.copy(alpha = 0.28f), r.topLeft + Offset(i, i), Size(r.width - 2 * i, r.height - 2 * i), style = Stroke(0.8.dp.toPx())) }
/** Where the line from [from] to [to] leaves the room there is a gap in the wall. */
private fun DrawScope.door(r: Rect, from: Offset, to: Offset) { val v = to - from; val f = listOfNotNull(if (v.x > 0) (r.right - from.x) / v.x else if (v.x < 0) (r.left - from.x) / v.x else null, if (v.y > 0) (r.bottom - from.y) / v.y else if (v.y < 0) (r.top - from.y) / v.y else null).filter { it >= 0 }.minOrNull() ?: return
    val at = from + v * min(f, 1f); val flat = abs(at.y - r.top) < 1.5f || abs(at.y - r.bottom) < 1.5f; val h = 9.dp.toPx(); val a = if (flat) Offset(h, 0f) else Offset(0f, h); drawLine(PAPER, at - a, at + a, 5.5.dp.toPx()); val t = if (flat) Offset(0f, 3.5.dp.toPx()) else Offset(3.5.dp.toPx(), 0f)
    listOf(at - a, at + a).forEach { drawLine(INK.copy(alpha = 0.85f), it - t, it + t, 1.6.dp.toPx()) } }

/** Five little lamps: how much noise you have made so far. */
@Composable
internal fun AlarmLamps(alarm: Int, modifier: Modifier = Modifier, size: Int = 11) { val said = tr("Alarm $alarm von ${Coups.LOUD}", "Alarm $alarm of ${Coups.LOUD}"); val flash by rememberInfiniteTransition(label = "alarm").animateFloat(0.35f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "alarm"); val off = MaterialTheme.colorScheme.outline
    Row(modifier.clearAndSetSemantics { contentDescription = said }, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { repeat(Coups.LOUD) { i -> Canvas(Modifier.size(size.dp)) { val on = i < alarm; val c = if (i < 2) Color(0xFFE9B44C) else if (i < 4) Color(0xFFF07F3C) else Color(0xFFE5383B)
        if (on) { drawCircle(c.copy(alpha = 0.30f), this.size.minDimension * 0.85f); drawCircle(c.copy(alpha = if (alarm >= Coups.LOUD) flash else 1f)) } else drawCircle(off, this.size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.4.dp.toPx())) } } } }

/** A slip of paper with what was agreed, in handwriting. */
@Composable
internal fun Slip(text: String, modifier: Modifier = Modifier, spent: Boolean = false, tilt: Float = 0f) = Box(modifier.graphicsLayer { rotationZ = tilt }.background(if (spent) Color(0xFFCFC3A4) else Color(0xFFF4E7BE), RoundedCornerShape(3.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
    Text(text, style = TextStyle(fontFamily = HandFont, fontSize = 19.sp, lineHeight = 21.sp, color = Color(0xFF3B2B1A).copy(alpha = if (spent) 0.5f else 1f), textDecoration = if (spent) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)) }
