package app.velthar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.data.*
import app.velthar.game.Journey
import kotlin.math.hypot
import kotlin.random.Random

/** A place of a story as a picture, at its own hour and under its own sky. */
internal fun viewOf(w: Where, world: String): View? = roomFor(w.place, world)?.let { View(it, nightFor(w.time) ?: 0.3f, weatherFor(w.weather), world, Math.floorMod(w.place.hashCode(), 10_000)) }

private val INK = Color(0xFF5B4128)

/** The way of an adventure, drawn on parchment: every place a small painting, footprints between them, gold where you stand. Tap one to read what happened there. */
@Composable
internal fun JourneyMap(s: Story, modifier: Modifier = Modifier, onPage: ((Int) -> Unit)? = null) {
    val road = remember(s.messages) { Journey.last(Journey.of(s), 12) }; if (road.stops.size < 2) return
    BoxWithConstraints(modifier.fillMaxWidth().height(mapHeight(road).dp).shadow(3.dp, MaterialTheme.shapes.large).clip(MaterialTheme.shapes.large)) {
        val cell = maxWidth / 3; val at = remember(road, maxWidth) { spots(road, s.id, maxWidth.value) }
        Canvas(Modifier.matchParentSize()) { ground(road, s.id, at) }
        road.stops.forEachIndexed { i, stop -> val here = i == road.now; val v = remember(stop.where) { viewOf(stop.where, s.worldId) }; val name = Journey.name(stop.where).replaceFirstChar { it.uppercase() }
            Column(Modifier.offset(at[i].x.dp - cell / 2, at[i].y.dp - 36.dp).width(cell).semantics(mergeDescendants = true) { contentDescription = name + if (here) tr(", hier seid ihr", ", you are here") else "" }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).shadow(if (here) 6.dp else 2.dp, CircleShape).clip(CircleShape).border(if (here) 3.dp else 2.dp, if (here) Color(0xFFD9962B) else INK, CircleShape).then(if (onPage == null) Modifier else Modifier.clickable { onPage(stop.page) })) {
                    ScenePainting(v ?: View(Room.LOOKOUT, 0.3f, Weather.CLEAR, s.worldId, i), Modifier.requiredWidth(150.dp).fillMaxHeight()) }
                Text(name, Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp).background(Color(0xFFEEDDB6).copy(alpha = 0.88f), MaterialTheme.shapes.small).padding(horizontal = 4.dp), style = MaterialTheme.typography.labelMedium, color = if (here) Color(0xFF8A4B12) else INK, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) } }
    }
}

private const val ROW = 128f
private fun mapHeight(r: Journey.Road) = ROW * ((r.stops.size + 2) / 3) + 20f
/** Where each place stands, in dp. The road winds: left to right, then back again. */
private fun spots(r: Journey.Road, id: String, width: Float): List<Offset> { val rnd = Random(id.hashCode()); return r.stops.indices.map { i -> val dx = rnd.nextFloat() - 0.5f; val dy = rnd.nextFloat() - 0.5f
    Offset(width / 3 * ((if (i / 3 % 2 == 0) i % 3 else 2 - i % 3) + 0.5f) + 10 * dx, ROW * (i / 3) + 50 + 14 * dy) } }
/** The parchment, the way, and the small drawings where nothing else is. */
private fun DrawScope.ground(road: Journey.Road, id: String, at: List<Offset>) { parchment(id.hashCode()); val u = 1.dp.toPx(); val rows = (road.stops.size + 2) / 3
    road.steps.forEach { (a, b) -> trail(at[a] * u, at[b] * u, back = b < a) }
    val r = Random(id.hashCode() + 5); repeat(rows * 9) { val o = Offset(24 + r.nextFloat() * (size.width / u - 72), 20 + r.nextFloat() * (size.height / u - 44)); if (at.none { hypot(it.x - o.x, (it.y + 14 - o.y) * 0.9f) < 66 }) sketch(o * u, r.nextInt(3)) } }

/** The whole map as a picture for the printed book; the names are set by the printer: each with the middle of its line and how wide it may be. */
internal class MapPrint(s: Story, val road: Journey.Road, w: Int) { private val wide = 360f; val scale = w / wide; private val at = spots(road, s.id, wide)
    val names = road.stops.mapIndexed { i, x -> Journey.name(x.where).replaceFirstChar { it.uppercase() } to Offset(at[i].x, at[i].y + 40) }; val cell = wide / 3 - 6
    val picture: android.graphics.Bitmap = ImageBitmap(w, (mapHeight(road) * scale).toInt()).also { img -> androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(androidx.compose.ui.unit.Density(scale), androidx.compose.ui.unit.LayoutDirection.Ltr, Canvas(img), Size(img.width.toFloat(), img.height.toFloat())) {
        ground(road, s.id, at); road.stops.forEachIndexed { i, x -> val c = at[i] * scale; val r = 36.dp.toPx(); val half = 75.dp.toPx()
            clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }) { inset(c.x - half, c.y - r, size.width - c.x - half, size.height - c.y - r) { paintView(viewOf(x.where, s.worldId) ?: View(Room.LOOKOUT, 0.3f, Weather.CLEAR, s.worldId, i)) } }
            drawCircle(INK, r, c, style = Stroke(2.dp.toPx())) } } }.asAndroidBitmap() }

private fun DrawScope.parchment(seed: Int) { val r = Random(seed)
    drawRect(Brush.linearGradient(listOf(Color(0xFFF2E3C0), Color(0xFFE9D4A6), Color(0xFFEEDDB6))))
    repeat(9) { val o = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height); val k = (30 + r.nextInt(60)).dp.toPx(); drawCircle(Brush.radialGradient(listOf(Color(0xFFB98D4E).copy(alpha = 0.16f), Color.Transparent), o, k), k, o) }
    val e = 26.dp.toPx(); val edge = Color(0xFF8A5E2A).copy(alpha = 0.34f)   // darker towards the edge, as old paper is
    drawRect(Brush.verticalGradient(listOf(edge, Color.Transparent), 0f, e), size = Size(size.width, e)); drawRect(Brush.verticalGradient(listOf(Color.Transparent, edge), size.height - e, size.height), Offset(0f, size.height - e), Size(size.width, e))
    drawRect(Brush.horizontalGradient(listOf(edge, Color.Transparent), 0f, e), size = Size(e, size.height)); drawRect(Brush.horizontalGradient(listOf(Color.Transparent, edge), size.width - e, size.width), Offset(size.width - e, 0f), Size(e, size.height)) }

/** A dashed way with a bend in it; the way back runs beside the way there. */
private fun DrawScope.trail(a: Offset, b: Offset, back: Boolean) { val d = b - a; val len = hypot(d.x, d.y).coerceAtLeast(1f); val side = Offset(-d.y / len, d.x / len) * (if (back) 34 else 16).dp.toPx() * (if (back) -1f else 1f)
    val p = Path().apply { moveTo(a.x, a.y); quadraticTo(a.x + d.x / 2 + side.x, a.y + d.y / 2 + side.y, b.x, b.y) }
    drawPath(p, INK.copy(alpha = if (back) 0.45f else 0.85f), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 7.dp.toPx())))) }

/** Small drawings in ink where nothing is: hills, a fir, birds. */
private fun DrawScope.sketch(o: Offset, what: Int) { val u = 1.dp.toPx(); val ink = INK.copy(alpha = 0.32f); val st = Stroke(1.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (what) {
        0 -> drawPath(Path().apply { moveTo(o.x - 13 * u, o.y + 6 * u); lineTo(o.x - 4 * u, o.y - 8 * u); lineTo(o.x + 2 * u, o.y + 2 * u); lineTo(o.x + 6 * u, o.y - 4 * u); lineTo(o.x + 14 * u, o.y + 6 * u) }, ink, style = st)
        1 -> for (k in 0..1) { val x = o.x + k * 11 * u; val y = o.y + k * 4 * u; drawPath(Path().apply { moveTo(x - 4 * u, y + 5 * u); lineTo(x, y - 7 * u); lineTo(x + 4 * u, y + 5 * u); close(); moveTo(x, y + 5 * u); lineTo(x, y + 9 * u) }, ink, style = st) }
        else -> for (k in 0..2) { val x = o.x + k * 9 * u; val y = o.y - (k % 2) * 5 * u; drawPath(Path().apply { moveTo(x - 4 * u, y - 2 * u); quadraticTo(x - 1.5f * u, y - 3 * u, x, y); quadraticTo(x + 1.5f * u, y - 3 * u, x + 4 * u, y - 2 * u) }, ink, style = st) } } }

/** Where the two of you have been, as a row of small pictures; tap one to read it again. */
@Composable
internal fun PlacesTogether(vm: app.velthar.AppViewModel, c: Character, modifier: Modifier = Modifier, open: (Journey.Been) -> Unit) { val chat = vm.chatFor(c.id).messages; val stories = vm.profile.stories
    val been = remember(chat, stories) { Journey.together(c, chat, stories).take(30) }; if (been.isEmpty()) return; val cs = MaterialTheme.colorScheme
    val day = remember { java.text.SimpleDateFormat(tr("d. MMMM", "MMMM d"), if (Lang.en) java.util.Locale.ENGLISH else java.util.Locale.GERMAN) }
    Column(modifier) { Text(tr("Eure Orte", "Your places"), style = MaterialTheme.typography.titleLargeEmphasized)
        LazyRow(Modifier.fillMaxWidth().padding(top = Gap.s), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { items(been) { b -> val v = remember(b) { viewOf(b.where, b.world) ?: View(Room.LOOKOUT, nightFor(b.where.time) ?: 0.3f, Weather.CLEAR, b.world, b.at) }
            Surface({ open(b) }, Modifier.width(168.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Column {
                ScenePainting(v, Modifier.fillMaxWidth().height(96.dp))
                Column(Modifier.padding(horizontal = Gap.m, vertical = Gap.s)) { Text(b.where.place.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(b.story?.let { "»$it«" } ?: day.format(java.util.Date(b.time)), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } } } } } } }
/** Back to the page where that was. */
internal fun reread(vm: app.velthar.AppViewModel, b: Journey.Been, go: (app.velthar.Screen) -> Unit) { vm.jump = b.id to b.at; go(if (b.story == null) app.velthar.Screen.Chat(b.id) else app.velthar.Screen.Play(b.id)) }

/** Over a page that plays somewhere new: the name of the place, and – once you have moved on – a picture of it. */
@Composable
internal fun Arrival(w: Where, world: String, picture: Boolean, modifier: Modifier = Modifier) { val v = remember(w) { viewOf(w, world) }
    Column(modifier.fillMaxWidth().padding(top = Gap.m), horizontalAlignment = Alignment.CenterHorizontally) {
        if (picture && v != null) ScenePainting(v, Modifier.fillMaxWidth().height(112.dp).clip(MaterialTheme.shapes.large))
        Text(w.place.replaceFirstChar { it.uppercase() }, Modifier.padding(top = Gap.s), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
        listOf(w.time, w.weather).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) } } }
