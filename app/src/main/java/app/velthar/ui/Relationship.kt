package app.velthar.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.data.*

private data class Stage(val emoji: String, val de: String, val en: String, val from: Int)

private val STAGES = listOf(
    Stage("🧊", "Misstrauisch", "Wary", -100),
    Stage("🌫️", "Fremd", "Strangers", -30),
    Stage("🌱", "Vertraut", "Familiar", 10),
    Stage("🔥", "Eng", "Close", 40),
    Stage("💞", "Tief verbunden", "Deeply bonded", 70),
)

private fun stageIndex(affection: Int) = STAGES.indexOfLast { affection >= it.from }.coerceAtLeast(0)

/** The relationship at a glance: stage, a five-step arc, milestones and what the character knows about you. */
@Composable
fun RelationshipCard(c: Character, romance: Int, modifier: Modifier = Modifier, details: Boolean = true, letters: List<Written> = emptyList(), forget: ((String) -> Unit)? = null, drop: ((Plan) -> Unit)? = null, words: List<app.velthar.game.OurWords.Word> = emptyList(), visitPet: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val idx = stageIndex(c.affection)
    val stage = STAGES[idx]
    val name = if (idx == 4 && romance == 0) tr("Unzertrennlich", "Inseparable") else tr(stage.de, stage.en)
    val fill = remember { Animatable(0f) }
    LaunchedEffect(c.affection) { fill.animateTo((c.affection + 100) / 200f, tween(900, easing = FastOutSlowInEasing)) }

    Surface(modifier, shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow.copy(alpha = 0.92f), border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(MaterialShapes.Heart.toShape()).background(Heart.container), contentAlignment = Alignment.Center) {
                    Text(stage.emoji, fontSize = 20.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(tr("Zuneigung ${c.affection}", "Affection ${c.affection}") + " · " + Kind.emoji(c.kindOf) + " " + Kind.one(c.kindOf),
                        style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
            }
            // A joke instead of another number: what this stage actually looks like.
            Text(app.velthar.data.quoted(BondHumor.line(c)), style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
            Spacer(Modifier.height(12.dp))
            // Five segments; the current one fills with a gradient.
            Row(Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                STAGES.forEachIndexed { i, s ->
                    val start = (s.from + 100) / 200f
                    val end = STAGES.getOrNull(i + 1)?.let { (it.from + 100) / 200f } ?: 1f
                    val part = ((fill.value - start) / (end - start)).coerceIn(0f, 1f)
                    Box(Modifier.weight(end - start).fillMaxHeight().clip(RoundedCornerShape(50)).background(cs.surfaceContainerHighest)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(part).clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Heart.color.copy(alpha = 0.6f), Heart.color))))
                    }
                }
            }
            if (c.dmLocked && c.kindOf == Kind.HUMAN) Text(
                tr("🌫️ Schreibt dir erst ab Zuneigung $DM_UNLOCK_AFFECTION. Nimm ${c.name.callName()} auf Abenteuer mit.",
                    "🌫️ Texts you only from affection $DM_UNLOCK_AFFECTION. Take ${c.name.callName()} on adventures."),
                style = MaterialTheme.typography.labelMedium, color = cs.primary, modifier = Modifier.padding(top = 10.dp))
            c.metIn?.let { Text(tr("Kennengelernt in »$it«", "Met in \"$it\""), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
            if (details) c.petOf?.let { p ->
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(20.dp), color = cs.secondaryContainer) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.emoji, fontSize = 26.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Haustier: ", "Pet: ") + p.name + (if (p.species.isNotBlank()) " · ${p.species}" else ""), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            if (p.quirk.isNotBlank()) Text(p.quirk, style = MaterialTheme.typography.bodySmall)
                        }
                        visitPet?.let { FilledTonalButton(it, Modifier.padding(start = 8.dp).heightIn(min = 48.dp)) { Text(tr("Besuchen", "Visit")) } }
                    }
                }
            }
            if (details) (c.categories["Humor & Running Gag"] ?: c.template?.categories?.get("Humor & Running Gag"))?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(10.dp))
                Text("😂 " + label("Humor & Running Gag"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            if (details && c.milestones.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(tr("Meilensteine", "Milestones"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    c.milestones.forEach { m ->
                        val secret = app.velthar.game.Bonds.secret(m)
                        Surface(shape = RoundedCornerShape(50), color = if (secret) cs.tertiaryContainer else cs.secondaryContainer) {
                            Text((if (secret) "🔓 " else "✦ ") + m, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            if (details && words.isNotEmpty()) { Spacer(Modifier.height(14.dp)); OurWordsRow(c, words) }
            if (details && letters.isNotEmpty()) { var full by remember(c.id) { mutableStateOf<Written?>(null) }; var every by remember(c.id) { mutableStateOf(false) }
                Spacer(Modifier.height(14.dp)); Text(tr("Von ${c.name.callName()} geschrieben", "Written by ${c.name.callName()}"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant); Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { (if (every) letters else letters.takeLast(3)).asReversed().forEach { p -> PaperCard(p, small = p != full, label = if (p == full) tr("Zusammenfalten", "Fold it up") else tr("Ganz lesen", "Read it all")) { full = if (p == full) null else p } } }
                if (letters.size > 3) TextButton({ every = !every }) { Text(if (every) tr("Weniger", "Less") else tr("Alle ${letters.size} zeigen", "Show all ${letters.size}")) } }
            val today = localDay(); val ahead = c.plans.filter { it.day >= today || !it.asked }
            if (details && ahead.isNotEmpty()) { Spacer(Modifier.height(14.dp)); Text(tr("Was bei dir ansteht", "What you have ahead"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant); Spacer(Modifier.height(4.dp))
                ahead.forEach { p -> val d = java.time.LocalDate.ofEpochDay(p.day)
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { DayLeaf(d); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { Text(app.velthar.game.Plans.day(p, today).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge, color = cs.primary); Text(app.velthar.game.Plans.quoted(p, today), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                        if (drop != null) IconButton({ drop(p) }) { Icon(Icons.Default.Close, tr("Vergessen lassen: ${p.what}", "Make them forget: ${p.what}"), Modifier.size(18.dp), tint = cs.onSurfaceVariant) } } } }
            if (details && c.playerFacts.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(tr("Weiß über dich", "Knows about you"), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                var all by remember(c.id) { mutableStateOf(false) }; var sure by remember(c.id) { mutableStateOf<String?>(null) }
                (if (all) c.playerFacts else c.playerFacts.takeLast(6)).asReversed().forEach { f -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("• $f", Modifier.weight(1f).padding(vertical = 4.dp), style = MaterialTheme.typography.bodyMedium)
                    if (forget != null) IconButton({ sure = f }) { Icon(Icons.Default.Close, tr("Vergessen lassen: $f", "Make them forget: $f"), Modifier.size(18.dp), tint = cs.onSurfaceVariant) } } }
                if (c.playerFacts.size > 6) TextButton({ all = !all }) { Text(if (all) tr("Weniger", "Less") else tr("Alle ${c.playerFacts.size} zeigen", "Show all ${c.playerFacts.size}")) }
                sure?.let { f -> SureDialog(tr("Vergessen lassen?", "Make them forget?"), tr("${c.name.callName()} weiß dann nicht mehr: „$f“", "${c.name.callName()} will no longer know: “$f”"), tr("Vergessen", "Forget"), { sure = null }) { forget?.invoke(f) } }
            }
        }
    }
}

/** A small celebration under a reply that reached a milestone. */
@Composable
fun MilestoneBanner(text: String) {
    val cs = MaterialTheme.colorScheme
    val pop = remember { Animatable(0.5f) }
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { pop.animateTo(1f, spring) }
    val t = rememberInfiniteTransition(label = "ms")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9_000, easing = LinearEasing)), label = "spin")
    val secret = app.velthar.game.Bonds.secret(text)
    Surface(
        Modifier.padding(top = 8.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        shape = RoundedCornerShape(22.dp),
        color = if (secret) cs.tertiaryContainer else cs.primaryContainer,
        contentColor = if (secret) cs.onTertiaryContainer else cs.onPrimaryContainer,
    ) {
        Row(Modifier.padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.matchParentSize().graphicsLayer { rotationZ = spin }.clip(MaterialShapes.SoftBurst.toShape())
                    .background(if (secret) cs.tertiary.copy(alpha = 0.25f) else cs.primary.copy(alpha = 0.25f)))
                Text(if (secret) "🔓" else "✨", fontSize = 14.sp)
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(if (secret) tr("Geheimnis gelüftet", "Secret revealed") else tr("Meilenstein", "Milestone"), style = MaterialTheme.typography.labelSmall)
                Text(if (secret) text.substringAfter(':', text).trim() else text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** A leaf torn off a calendar: the month on its red band, the day below. */
@Composable
private fun DayLeaf(d: java.time.LocalDate) { val month = d.month.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, if (app.velthar.data.Lang.en) java.util.Locale.ENGLISH else java.util.Locale.GERMAN).trimEnd('.').uppercase()
    Column(Modifier.size(46.dp, 50.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(androidx.compose.ui.graphics.Color(0xFFF6EBD3)), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(17.dp).background(androidx.compose.ui.graphics.Color(0xFFA83232)), contentAlignment = Alignment.Center) { Text(month, color = androidx.compose.ui.graphics.Color(0xFFFFF3E0), fontSize = 10.sp, lineHeight = 11.sp, letterSpacing = 1.sp, maxLines = 1, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("${d.dayOfMonth}", color = androidx.compose.ui.graphics.Color(0xFF33241A), fontFamily = DisplayFont, fontSize = 20.sp, lineHeight = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) } } }

/** What the two of you keep saying; a tap shows where it began. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OurWordsRow(c: Character, words: List<app.velthar.game.OurWords.Word>) {
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; var open by remember(c.id) { mutableStateOf<String?>(null) }
    Text(tr("Eure Wörter", "Your words"), style = type.labelLarge, color = cs.onSurfaceVariant); Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        words.forEach { w -> FilterChip(open == w.word, { open = if (open == w.word) null else w.word }, { Text(w.word + "  " + w.times + "×") }) } }
    words.firstOrNull { it.word == open }?.let { w ->
        val day = java.time.Instant.ofEpochMilli(w.time).atZone(java.time.ZoneId.systemDefault()).toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern(tr("d. MMMM yyyy", "MMMM d, yyyy"), java.util.Locale.forLanguageTag(tr("de", "en"))))
        Text(app.velthar.data.quoted(w.line), Modifier.padding(top = 4.dp), style = StoryText.copy(fontSize = 15.sp, lineHeight = 22.sp))
        Text(if (w.mine) tr("Von dir, am $day", "From you, on $day") else tr("Von ${c.name.callName()}, am $day", "From ${c.name.callName()}, on $day"), Modifier.padding(top = 2.dp), style = type.labelMedium, color = cs.onSurfaceVariant) }
}
