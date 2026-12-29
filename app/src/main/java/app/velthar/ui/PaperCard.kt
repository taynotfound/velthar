package app.velthar.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.material3.Text
import app.velthar.data.*
import app.velthar.game.Finds
import app.velthar.game.Finds.Kind
import java.util.Random
import androidx.compose.ui.graphics.layer.drawLayer
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent

private val BROWN = Color(0xFF3B2A1A); private val SEAL = Color(0xFF9E2B2B); private val SOOT = Color(0xFF6B5132)

/** A sheet with an uneven edge; [rough] 0 is cut with a knife, 1 is torn. */
private class Torn(private val seed: Int, private val rough: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline { val r = Random(seed.toLong()); val d = rough * 5f * density.density; val step = 9f * density.density
        val p = Path(); fun jag() = r.nextFloat() * d
        p.moveTo(jag(), jag()); var x = step; while (x < size.width) { p.lineTo(x, jag()); x += step }; p.lineTo(size.width - jag(), jag()); var y = step; while (y < size.height) { p.lineTo(size.width - jag(), y); y += step }
        p.lineTo(size.width - jag(), size.height - jag()); x = size.width - step; while (x > 0) { p.lineTo(x, size.height - jag()); x -= step }; p.lineTo(jag(), size.height - jag()); y = size.height - step; while (y > 0) { p.lineTo(jag(), y); y -= step }; p.close(); return Outline.Generic(p) } }

/** Old paper: warm, blotched, darker towards its edge. */
private fun DrawScope.paper(seed: Int, light: Color, deep: Color) { val r = Random(seed.toLong()); drawRect(Brush.linearGradient(listOf(light, lerp(light, deep, 0.45f), light)))
    repeat(7) { val o = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height); val k = (24 + r.nextInt(60)).dp.toPx(); drawCircle(Brush.radialGradient(listOf(deep.copy(alpha = 0.34f), Color.Transparent), o, k), k, o) }
    repeat(26) { val o = Offset(r.nextFloat() * size.width, r.nextFloat() * size.height); val l = (3 + r.nextInt(9)).dp.toPx(); val a = r.nextFloat() * 6.28f; drawLine(SOOT.copy(alpha = 0.10f), o, o + Offset(kotlin.math.cos(a) * l, kotlin.math.sin(a) * l), 0.8.dp.toPx()) }
    val e = 20.dp.toPx(); val edge = SOOT.copy(alpha = 0.32f); drawRect(Brush.verticalGradient(listOf(edge, Color.Transparent), 0f, e)); drawRect(Brush.verticalGradient(listOf(Color.Transparent, edge), size.height - e, size.height)); drawRect(Brush.horizontalGradient(listOf(edge, Color.Transparent), 0f, e)); drawRect(Brush.horizontalGradient(listOf(Color.Transparent, edge), size.width - e, size.width)) }
private fun DrawScope.fold(y: Float) { val h = 16.dp.toPx(); drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.38f)), y - h, y), Offset(0f, y - h), Size(size.width, h)); drawRect(Brush.verticalGradient(listOf(SOOT.copy(alpha = 0.17f), Color.Transparent), y, y + h), Offset(0f, y), Size(size.width, h)) }
private fun DrawScope.nail(o: Offset) { val r = 5.5.dp.toPx(); drawCircle(Color.Black.copy(alpha = 0.28f), r * 1.1f, o + Offset(r * 0.5f, r * 0.8f)); drawCircle(Brush.radialGradient(listOf(Color(0xFFD5D8DC), Color(0xFF5C6168)), o - Offset(r * 0.35f, r * 0.4f), r * 1.5f), r, o) }

/** A drop of wax with a letter pressed into it. */
@Composable private fun Wax(letter: String, modifier: Modifier = Modifier) = Box(modifier.size(46.dp).drawBehind { val c = center; val r = size.minDimension / 2; val p = Path(); val rnd = Random(letter.hashCode().toLong()); for (i in 0..23) { val a = i / 24f * 6.2832f; val k = r * (0.86f + rnd.nextFloat() * 0.14f); val q = c + Offset(kotlin.math.cos(a) * k, kotlin.math.sin(a) * k); if (i == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y) }; p.close()
        translate(1.5.dp.toPx(), 2.5.dp.toPx()) { drawPath(p, Color.Black.copy(alpha = 0.25f), style = Fill) }; drawPath(p, Brush.radialGradient(listOf(Color(0xFFC8473F), SEAL, Color(0xFF6E1A1C)), c - Offset(r * 0.35f, r * 0.4f), r * 1.7f)); drawPath(p, SEAL, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.cornerPathEffect(6.dp.toPx())))
        drawCircle(Color(0xFF6E1A1C).copy(alpha = 0.6f), r * 0.62f, c, style = Stroke(1.6.dp.toPx())); drawCircle(Color.White.copy(alpha = 0.16f), r * 0.62f, c + Offset(0.8.dp.toPx(), 1.dp.toPx()), style = Stroke(0.8.dp.toPx())) }, contentAlignment = Alignment.Center) {
    Text(letter, style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF5B1214), shadow = Shadow(Color.White.copy(alpha = 0.35f), Offset(1f, 1.5f), 0f))) }

/** The thing by itself, large, on a dark table: to read in peace, or to pass on as a picture. */
@Composable
internal fun PaperView(p: Written, share: (android.graphics.Bitmap) -> Unit, onPage: (() -> Unit)? = null, close: () -> Unit) = androidx.compose.ui.window.Dialog(close, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) { PaperTable(p, share, onPage, close) }
@Composable
internal fun PaperTable(p: Written, share: (android.graphics.Bitmap) -> Unit, onPage: (() -> Unit)? = null, close: () -> Unit) { val layer = androidx.compose.ui.graphics.rememberGraphicsLayer(); val scope = rememberCoroutineScope(); var from by remember { mutableIntStateOf(0) }; var high by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Color(0xFF140E09)).systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) { val tall = maxHeight
            Column(Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().heightIn(min = tall).drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }.drawBehind { clipRect { table() } }.padding(horizontal = Gap.page), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
              Column(Modifier.onPlaced { from = it.positionInParent().y.toInt(); high = it.size.height }.padding(vertical = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                PaperCard(p); Text("Velthar", Modifier.padding(top = 26.dp), style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = 1.sp, color = Color(0xFFF0C878))) } } }
        if (onPage != null) androidx.compose.material3.TextButton(onPage, Modifier.padding(top = Gap.s).heightIn(min = 48.dp)) { Text(tr("Zur Stelle im Abenteuer", "To where you found it"), color = Color(0xFFF0C878)) }
        Row(Modifier.fillMaxWidth().padding(Gap.page), horizontalArrangement = Arrangement.spacedBy(Gap.m)) {
            androidx.compose.material3.OutlinedButton(close, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Zurück", "Back"), color = Color(0xFFF3E6CC)) }
            androidx.compose.material3.Button({ if (layer.size.width > 0 && layer.size.height > 0) scope.launch { val all = layer.toImageBitmap().asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false); val y = from.coerceIn(0, all.height - 1); share(android.graphics.Bitmap.createBitmap(all, 0, y, all.width, high.coerceIn(1, all.height - y))) } }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Als Bild teilen", "Share as a picture")) } } } }
/** Dark boards with their grain, and lamplight in the middle. */
private fun DrawScope.table() { val r = Random(7); val board = 74.dp.toPx(); var y = 0f; while (y < size.height) { drawRect(lerp(Color(0xFF6A4528), Color(0xFF50331D), r.nextFloat()), Offset(0f, y), Size(size.width, board))
        repeat(9) { val o = y + r.nextFloat() * board; val a = r.nextFloat() * size.width; drawLine(Color.Black.copy(alpha = 0.16f), Offset(a, o), Offset(a + size.width * (0.2f + r.nextFloat() * 0.5f), o + 2.dp.toPx() * (r.nextFloat() - 0.5f)), 1.dp.toPx()) }
        drawLine(Color.Black.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx()); drawLine(Color(0xFF6B4A2E).copy(alpha = 0.35f), Offset(0f, y + 2.dp.toPx()), Offset(size.width, y + 2.dp.toPx()), 1.dp.toPx()); y += board }
    drawRect(Brush.radialGradient(listOf(Color(0xFFFFC36B).copy(alpha = 0.26f), Color.Transparent), center, size.maxDimension * 0.6f)); drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)), center, size.maxDimension * 0.62f)) }

/** A blank sheet, and your hand: what you write here they get as a letter. */
@Composable
internal fun LetterDesk(to: String, from: String, text: String, write: (String) -> Unit, openings: List<String> = emptyList(), send: () -> Unit) { val cs = androidx.compose.material3.MaterialTheme.colorScheme; val ink = TextStyle(fontFamily = HandFont, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp, color = Color(0xFF2B2A4A)); val shape = remember { Torn(to.hashCode(), 0.2f) }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(tr("Ein Brief an $to", "A letter to $to"), style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
        Column(Modifier.fillMaxWidth().shadow(8.dp, shape).clip(shape).drawBehind { paper(to.hashCode(), Color(0xFFF8EED6), Color(0xFFDDC08C)) }.padding(horizontal = 24.dp, vertical = 22.dp)) {
            Text(tr("An $to", "To $to"), style = ink.copy(fontSize = 25.sp))
            androidx.compose.foundation.text.BasicTextField(text, { write(it.take(Finds.MOST)) }, Modifier.fillMaxWidth().heightIn(min = 190.dp).padding(vertical = Gap.s), textStyle = ink, cursorBrush = SolidColor(SEAL),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences), decorationBox = { field -> if (text.isEmpty()) Text(tr("Was du laut nie sagen würdest …", "What you would never say out loud …"), style = ink.copy(color = ink.color.copy(alpha = 0.62f))); field() })
            if (from.isNotBlank()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Wax((from.firstOrNull { it.isLetter() } ?: '✦').uppercase()); Text(from, Modifier.weight(1f), textAlign = TextAlign.End, style = ink.copy(fontSize = 25.sp)) } }
        // Only for an empty sheet, or one that has nothing but such a sentence on it.
        if (openings.isNotEmpty() && (text.isBlank() || text in openings)) androidx.compose.material3.TextButton({ write(openings[(openings.indexOf(text) + 1) % openings.size]) }) { Text(if (text.isBlank()) tr("💋 Anfang für einen Liebesbrief", "💋 A first line for a love letter") else tr("💋 Anderer Anfang", "💋 Another first line")) }
        androidx.compose.material3.Button(send, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = text.isNotBlank()) { Text(tr("Versiegeln und geben · 1 Nachricht", "Seal and hand over · 1 message")) }
        if (text.length > Finds.MOST - 200) Text(tr("Noch ${Finds.MOST - text.length} Zeichen", "${Finds.MOST - text.length} characters left"), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    } }

/** A page and the thing that lies on it, in its place: the tale goes on beneath it. */
@Composable
internal fun PageWith(text: androidx.compose.ui.text.AnnotatedString, paper: Written?, style: TextStyle, color: Color, modifier: Modifier = Modifier, gap: Dp = Gap.l, onPaper: (() -> Unit)? = null) { val cut = remember(text, paper) { Finds.cut(text.text, paper) }; val rest = remember(text, cut) { text.text.drop(cut).let { it.length - it.trimStart().length } }
    Text(if (cut < text.length) text.subSequence(0, cut) else text, modifier, style = style, color = color)
    paper?.let { PaperCard(it, Modifier.padding(top = gap, bottom = if (cut < text.length) gap else Gap.s), onClick = onPaper) }
    if (cut + rest < text.length) Text(text.subSequence(cut + rest, text.length), modifier, style = style, color = color) }

/** Something written that lies on the page of an adventure, as the thing it is. [small]: a few lines of it, for the journal. */
@Composable
internal fun PaperCard(p: Written, modifier: Modifier = Modifier, small: Boolean = false, label: String? = null, onClick: (() -> Unit)? = null) {
    val kind = Finds.kindOf(p.kind); val seed = (p.title + p.text).hashCode(); val lines = if (small) 3 else Int.MAX_VALUE; val title = p.title.ifBlank { if (kind == Kind.WANTED) tr("Gesucht", "Wanted") else "" }
    val hand = kind in setOf(Kind.LETTER, Kind.NOTE, Kind.BOOK); val tilt = if (small) 0f else when (kind) { Kind.NOTE -> -1.6f; Kind.WANTED -> 0.9f; Kind.LETTER -> -0.5f; else -> 0f }
    val body = when { hand -> TextStyle(fontFamily = HandFont, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 27.sp, color = Color(0xFF2B2A4A)); kind == Kind.SCREEN -> TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, lineHeight = 22.sp, color = Color(0xFF8CF5C8), shadow = Shadow(Color(0xFF2BD08E).copy(alpha = 0.7f), Offset.Zero, 10f))
        kind == Kind.STONE -> TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 27.sp, letterSpacing = 1.2.sp, color = Color(0xFF34373C), textAlign = TextAlign.Center, shadow = Shadow(Color.White.copy(alpha = 0.55f), Offset(1.5f, 2f), 0f)); else -> StoryText.copy(fontSize = 16.sp, lineHeight = 24.sp, color = BROWN) }
    val shape: Shape = remember(seed, kind) { when (kind) { Kind.NOTE -> Torn(seed, 1f); Kind.WANTED, Kind.NOTICE -> Torn(seed, 0.55f); Kind.LETTER, Kind.CONTRACT, Kind.BOOK -> Torn(seed, 0.2f); Kind.STONE -> Torn(seed, 0.8f); Kind.SCREEN -> androidx.compose.foundation.shape.RoundedCornerShape(12.dp) } }
    Box(modifier.fillMaxWidth().padding(horizontal = if (small) 0.dp else 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.then(if (kind == Kind.NOTE && !small) Modifier.fillMaxWidth(0.88f) else Modifier.fillMaxWidth()).rotate(tilt).shadow(if (small) 2.dp else 8.dp, shape).clip(shape).then(if (onClick == null) Modifier else Modifier.clickable(onClickLabel = label ?: if (small) tr("Dort nachlesen", "Read it there") else tr("Vorlesen", "Read aloud"), onClick = onClick))
            .drawBehind { when (kind) {
                Kind.STONE -> { val r = Random(seed.toLong()); drawRect(Brush.linearGradient(listOf(Color(0xFFB4B7BA), Color(0xFF94989E), Color(0xFFA9ACB0)))); repeat(90) { drawCircle((if (it % 2 == 0) Color.White else Color.Black).copy(alpha = 0.05f + r.nextFloat() * 0.07f), (1 + r.nextInt(5)).dp.toPx(), Offset(r.nextFloat() * size.width, r.nextFloat() * size.height)) }
                    repeat(3) { var o = Offset(r.nextFloat() * size.width, if (it % 2 == 0) 0f else size.height); val down = if (it % 2 == 0) 1 else -1; repeat(5) { val q = o + Offset((r.nextFloat() - 0.5f) * 26.dp.toPx(), down * r.nextFloat() * 14.dp.toPx()); drawLine(Color(0xFF4A4D52).copy(alpha = 0.5f), o, q, 1.4.dp.toPx(), StrokeCap.Round); o = q } }
                    if (seed % 2 == 0) repeat(9) { drawCircle(Color(0xFF6E8B4E).copy(alpha = 0.35f), (4 + r.nextInt(10)).dp.toPx(), Offset(r.nextFloat() * size.width * 0.3f, size.height - r.nextFloat() * 14.dp.toPx())) } }
                Kind.SCREEN -> { drawRect(Brush.radialGradient(listOf(Color(0xFF12352B), Color(0xFF071512)), center, size.maxDimension * 0.7f)); var y = 0f; while (y < size.height) { drawLine(Color.Black.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += 3.dp.toPx() }; drawRoundRect(Color(0xFF2BD08E).copy(alpha = 0.55f), cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(1.5.dp.toPx())) }
                Kind.LETTER -> { paper(seed, Color(0xFFF8EED6), Color(0xFFDDC08C)); if (!small) { fold(size.height * 0.36f); fold(size.height * 0.7f) } }
                Kind.NOTE -> paper(seed, Color(0xFFF6EFDC), Color(0xFFD9C79E))
                Kind.BOOK -> { paper(seed, Color(0xFFFAF3E2), Color(0xFFE0CCA0)); var y = 40.dp.toPx(); while (y < size.height - 12.dp.toPx()) { drawLine(Color(0xFF7C94B4).copy(alpha = 0.28f), Offset(16.dp.toPx(), y), Offset(size.width - 12.dp.toPx(), y), 1.dp.toPx()); y += 27.dp.toPx() }; drawRect(Brush.horizontalGradient(listOf(SOOT.copy(alpha = 0.45f), Color.Transparent), 0f, 26.dp.toPx())) }
                else -> { paper(seed, Color(0xFFF0DDB2), Color(0xFFC79E5E)); val i = 9.dp.toPx(); if (!small) { drawRect(BROWN.copy(alpha = 0.6f), Offset(i, i), Size(size.width - 2 * i, size.height - 2 * i), style = Stroke(1.6.dp.toPx())); drawRect(BROWN.copy(alpha = 0.35f), Offset(i * 1.45f, i * 1.45f), Size(size.width - 2.9f * i, size.height - 2.9f * i), style = Stroke(0.8.dp.toPx())) } } }
                if (!small && kind == Kind.WANTED) nail(Offset(size.width / 2, 15.dp.toPx())); if (!small && kind == Kind.NOTICE) { nail(Offset(20.dp.toPx(), 19.dp.toPx())); nail(Offset(size.width - 20.dp.toPx(), 19.dp.toPx())) } }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = if (small) Gap.l else 26.dp).padding(top = if (small) Gap.m else 26.dp, bottom = if (small) Gap.m else 24.dp), verticalArrangement = Arrangement.spacedBy(if (small) 4.dp else Gap.s)) {
                val centred = kind in setOf(Kind.WANTED, Kind.NOTICE, Kind.STONE, Kind.CONTRACT)
                if (title.isNotBlank() && !(small.not() && kind == Kind.STONE)) Text(if (kind == Kind.WANTED && !small) title.uppercase() else if (kind == Kind.SCREEN) "> $title" else title, Modifier.fillMaxWidth(), textAlign = if (centred && !small) TextAlign.Center else TextAlign.Start, maxLines = if (small) 1 else 3, overflow = TextOverflow.Ellipsis,
                    style = if (kind == Kind.SCREEN) body.copy(fontWeight = FontWeight.Bold) else if (hand && !small) body.copy(fontSize = 25.sp, lineHeight = 30.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline.takeIf { kind == Kind.NOTE }) else TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = if (small) 17.sp else if (kind == Kind.WANTED) 26.sp else 21.sp, lineHeight = if (small) 22.sp else 30.sp, letterSpacing = if (kind == Kind.WANTED && !small) 1.5.sp else 0.sp, color = if (kind == Kind.STONE) Color(0xFF34373C) else BROWN))
                Text(if (small) p.text.lines().filter { it.isNotBlank() }.joinToString(" · ") else p.text, Modifier.fillMaxWidth(), style = if (small) body.copy(fontSize = body.fontSize * 0.86f, lineHeight = body.lineHeight * 0.86f, textAlign = TextAlign.Start) else body.copy(textAlign = if (kind == Kind.WANTED || kind == Kind.STONE) TextAlign.Center else TextAlign.Start), maxLines = lines, overflow = TextOverflow.Ellipsis)
                if (!small && (p.by.isNotBlank() || kind == Kind.LETTER || kind == Kind.CONTRACT)) Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (kind == Kind.LETTER || kind == Kind.CONTRACT) Wax((p.by.ifBlank { p.title }.firstOrNull { it.isLetter() } ?: '✦').uppercase())
                    if (p.by.isNotBlank()) Text((if (hand || kind == Kind.CONTRACT) "" else "— ") + p.by, Modifier.weight(1f).padding(start = Gap.m), textAlign = TextAlign.End, style = if (kind == Kind.SCREEN || kind == Kind.STONE) body.copy(fontSize = 14.sp) else if (hand || kind == Kind.CONTRACT) TextStyle(fontFamily = HandFont, fontWeight = FontWeight.Medium, fontSize = 25.sp, color = Color(0xFF2B2A4A)) else body.copy(fontStyle = FontStyle.Italic, fontSize = 14.sp)) }
            } } }
}
