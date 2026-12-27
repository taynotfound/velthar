package app.velthar.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.LifeBook
import app.velthar.data.Training
import app.velthar.data.Workout
import app.velthar.data.localDay
import app.velthar.data.tr
import app.velthar.game.Ache
import app.velthar.game.Aim
import app.velthar.game.Trainings
import java.time.DayOfWeek
import java.time.LocalDate

private fun weekday(n: Int, short: Boolean = true) = DayOfWeek.of(n).getDisplayName(if (short) java.time.format.TextStyle.SHORT_STANDALONE else java.time.format.TextStyle.FULL_STANDALONE, if (app.velthar.data.Lang.en) java.util.Locale.ENGLISH else java.util.Locale.GERMAN).trimEnd('.')

/** The training diary: it asks, you answer, and the next session follows from it. */
@Composable
fun TrainingScreen(vm: AppViewModel, back: () -> Unit, today: Long = localDay()) {
    val book = vm.profile.lifeBook; val t = book?.training; val keeper = book?.let { vm.character(it.keeper) }
    var change by remember { mutableStateOf(false) }; var menu by remember { mutableStateOf(false) }; var wipe by remember { mutableStateOf(false) }
    Scaffolded(tr("Trainingstagebuch", "Training diary"), back, actions = {
        if (t != null) Box {
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(tr("Plan ändern", "Change the plan")) }, { menu = false; change = true }, leadingIcon = { Icon(Icons.Default.Tune, null) })
                DropdownMenuItem({ Text(tr("Trainingstagebuch löschen", "Delete the training diary"), color = MaterialTheme.colorScheme.error) }, { menu = false; wipe = true }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) })
            }
        }
    }, titleIcon = keeper?.let { k -> { CharacterAvatar(k, 38.dp) } }) { pad ->
        when {
            book == null -> Text(tr("Das Trainingstagebuch steckt im Lebensbuch. Such dir dort zuerst aus, wer es führt.", "The training diary is part of the life book. First choose there who keeps it."), Modifier.padding(pad).padding(Gap.page), style = StoryText)
            t == null || change -> Setup(t ?: Training(), Modifier.padding(pad)) { vm.planTraining(it); change = false }
            else -> Diary(vm, t, today, Modifier.padding(pad))
        }
    }
    if (wipe) AlertDialog({ wipe = false }, title = { Text(tr("Trainingstagebuch löschen?", "Delete the training diary?")) }, text = { Text(tr("Plan und alle Seiten sind dann weg. Das Lebensbuch bleibt.", "The plan and all its pages will be gone. The life book stays.")) },
        confirmButton = { TextButton({ wipe = false; vm.deleteTraining() }) { Text(tr("Löschen", "Delete"), color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton({ wipe = false }) { Text(tr("Abbrechen", "Cancel")) } })
}

@Composable
private fun Setup(from: Training, modifier: Modifier, onDone: (Training) -> Unit) {
    var t by remember { mutableStateOf(from) }; val cs = MaterialTheme.colorScheme
    @Composable fun Ask(q: String, content: @Composable () -> Unit) { Text(q, Modifier.padding(top = Gap.l, bottom = Gap.xs), style = MaterialTheme.typography.titleMedium); content() }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = Gap.page), contentPadding = PaddingValues(bottom = Gap.xxl)) { item {
        Text(tr("Ein Plan, der fragt, statt zu befehlen. Er fängt sanft an und lernt aus deinen Antworten.", "A plan that asks instead of giving orders. It starts gently and learns from your answers."), style = StoryText)
        Ask(tr("Was wünschst du dir?", "What would you like?")) { Flow { Aim.entries.forEach { a -> FilterChip(t.aim == a.name, { t = t.copy(aim = a.name) }, { Text("${a.emoji} ${a.label}") }) } } }
        Ask(tr("An welchen Tagen?", "On which days?")) { Flow { (1..7).forEach { d -> FilterChip(d in t.days, { t = t.copy(days = if (d in t.days) t.days - d else t.days + d) }, { Text(weekday(d)) }) } }
            if (t.days.size > 5) Text(tr("Ein, zwei Tage Pause pro Woche tun gut.", "One or two days off a week do you good."), color = cs.secondary, style = MaterialTheme.typography.bodySmall) }
        Ask(tr("Wie lange?", "How long?")) { Flow { listOf(10, 20, 30, 45).forEach { m -> FilterChip(t.minutes == m, { t = t.copy(minutes = m) }, { Text("$m min") }) } } }
        Ask(tr("Wie vertraut ist dir das?", "How used to it are you?")) { Flow { listOf(tr("Ich fange an", "I'm starting"), tr("Ich mache schon was", "I do a bit already")).forEachIndexed { i, l -> FilterChip(t.level == i, { t = t.copy(level = i) }, { Text(l) }) } } }
        Ask(tr("Wo?", "Where?")) { Flow { listOf(false to tr("🏠 Zuhause & draußen", "🏠 Home & outside"), true to tr("🏋️ Im Studio", "🏋️ At a gym")).forEach { (g, l) -> FilterChip(t.gym == g, { t = t.copy(gym = g) }, { Text(l) }) } } }
        Ask(tr("Was sollen wir schonen?", "What should we go easy on?")) { Flow { Ache.entries.filter { it != Ache.OTHER }.forEach { a -> FilterChip(a.name in t.careful, { t = t.copy(careful = if (a.name in t.careful) t.careful - a.name else t.careful + a.name) }, { Text(a.label) }) } } }
        Surface(Modifier.fillMaxWidth().padding(top = Gap.l), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Text(tr("Die Übungen sind allgemeine Vorschläge und ersetzen keinen ärztlichen Rat. Bist du krank, schwanger, verletzt oder unsicher, frag vorher ärztlich nach. Bei Schmerzen, Schwindel oder Atemnot hör auf.\n\n🔒 Das Tagebuch liegt auf deinem Handy. Für die Antwort deines Begleiters gehen Übungen, Gefühl und dein Satz an die KI, aber nie, was dir wehtut (außer du schreibst es selbst in den Satz).",
            "The exercises are general suggestions and no substitute for medical advice. If you are ill, pregnant, injured or unsure, ask a doctor first. Stop if you feel pain, dizziness or shortness of breath.\n\n🔒 The diary stays on your phone. For your companion's reply, the exercises, how it felt and your sentence go to the AI, but never what hurts (unless you write it in the sentence yourself)."), Modifier.padding(Gap.l), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
        Button({ onDone(t) }, Modifier.fillMaxWidth().padding(top = Gap.l).heightIn(min = 52.dp), enabled = t.days.isNotEmpty()) { Text(if (from.since == 0L) tr("Tagebuch aufschlagen", "Open the diary") else tr("So machen wir weiter", "That's how we go on")) }
    } }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Flow(content: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }

@Composable
private fun Diary(vm: AppViewModel, t: Training, today: Long, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme; val asks = Trainings.asks(t, today); var extra by remember { mutableStateOf(false) }; val tasks = remember(t) { Trainings.session(t) }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = Gap.l), contentPadding = PaddingValues(bottom = Gap.xxl)) {
        item(key = "week") { Week(t, today) }
        val day = asks ?: today.takeIf { extra }
        if (day != null) {
            item(key = "do$day") { SectionTitle(if (day == today) tr("Heute", "Today") else tr("Gestern", "Yesterday")); Tasks(t, tasks) }
            item(key = "ask$day") { Questions(vm, day, today) { extra = false } }
        } else {
            // Nothing to ask: what is written last, and what comes next.
            item(key = "next") {
                val n = Trainings.next(t, today)
                Spacer(Modifier.height(Gap.m))
                BookPanel {
                    Text(if (n != null) tr("Nächstes Mal: ", "Next time: ") + (if (n == today + 1) tr("morgen", "tomorrow") else weekday(LocalDate.ofEpochDay(n).dayOfWeek.value, false)) else tr("Pause", "Rest"), style = MaterialTheme.typography.titleMediumEmphasized)
                    Text(tasks.joinToString(" · ") { it.move.name }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    if (t.log.none { it.day == today }) TextButton({ extra = true }) { Text(tr("Ich mache heute trotzdem was", "I'll do something today anyway")) }
                }
            }
        }
        if (t.log.isNotEmpty()) item(key = "pages") { SectionTitle(tr("Seiten", "Pages")) }
        items(t.log.reversed(), key = { it.day }) { w -> Page(vm, w) }
    }
}

@Composable
private fun Week(t: Training, today: Long) {
    val cs = MaterialTheme.colorScheme; val monday = today - (LocalDate.ofEpochDay(today).dayOfWeek.value - 1); val weeks = Trainings.weeks(t, today)
    Row(Modifier.fillMaxWidth().padding(top = Gap.m), horizontalArrangement = Arrangement.SpaceBetween) {
        (0..6).forEach { i -> val d = monday + i; val w = t.log.firstOrNull { it.day == d }; val planned = (i + 1) in t.days
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(when { w?.done == true -> cs.primary; planned -> cs.secondaryContainer; else -> cs.surfaceContainerLow }), contentAlignment = Alignment.Center) {
                    if (w?.done == true) Icon(Icons.Default.Check, tr("gemacht", "done"), tint = cs.onPrimary, modifier = Modifier.size(20.dp)) else Text(if (w != null) "–" else "", color = cs.onSurfaceVariant)
                }
                Text(weekday(i + 1), Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelMedium, color = if (d == today) cs.primary else cs.onSurfaceVariant)
            }
        }
    }
    val rest = Trainings.resting(t); val line = listOfNotNull(if (weeks > 1) tr("$weeks Wochen in Folge dabei", "$weeks weeks in a row") else null, rest.filter { it != Ache.OTHER }.takeIf { it.isNotEmpty() }?.let { l -> tr("geschont: ", "going easy on: ") + l.joinToString { it.label } }).joinToString(" · ")
    if (line.isNotEmpty()) Text(line, Modifier.padding(top = Gap.s), style = MaterialTheme.typography.labelLarge, color = cs.secondary)
}

@Composable
private fun Tasks(t: Training, tasks: List<app.velthar.game.Task>) = BookPanel {
    val cs = MaterialTheme.colorScheme; var open by remember { mutableStateOf<String?>(null) }; val aim = Aim.of(t.aim)
    Text("${aim.emoji} ${aim.label} · ${t.minutes} min", style = MaterialTheme.typography.labelLarge, color = cs.primary)
    tasks.forEach { k ->
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { open = if (open == k.move.id) null else k.move.id }.padding(vertical = 7.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(k.move.emoji, style = MaterialTheme.typography.titleLarge); Spacer(Modifier.width(Gap.m)); Text(k.move.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); Text(k.text, style = MaterialTheme.typography.titleSmall, color = cs.primary) }
            if (open == k.move.id) Text(k.move.how, Modifier.padding(start = 40.dp, top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
    }
    Text(tr("Antippen zeigt, wie es geht. Zwischen den Runden eine halbe Minute Pause.", "Tap to see how it's done. Rest half a minute between rounds."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
}

/** One question after the other, like somebody who listens. */
@Composable
private fun Questions(vm: AppViewModel, day: Long, today: Long, onWritten: () -> Unit) {
    var done by remember(day) { mutableStateOf<Boolean?>(null) }; var effort by remember(day) { mutableStateOf<Int?>(null) }; var hurts by remember(day) { mutableStateOf<String?>(null) }; var reason by remember(day) { mutableStateOf<String?>(null) }; var note by remember(day) { mutableStateOf("") }
    val keeper = vm.profile.lifeBook?.let { vm.character(it.keeper) }
    @Composable fun Q(text: String, content: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().padding(top = Gap.m)) {
        if (keeper != null) CharacterAvatar(keeper, 34.dp); Spacer(Modifier.width(Gap.s)); Column(Modifier.weight(1f)) { Text(text, Modifier.padding(top = 5.dp, bottom = 2.dp), style = StoryText); content() }
    }
    Column(Modifier.fillMaxWidth().padding(top = Gap.s).animateContentSize()) {
        Q(if (day == today) tr("Hast du heute trainiert?", "Did you train today?") else tr("Hast du gestern trainiert?", "Did you train yesterday?")) { Flow { FilterChip(done == true, { done = true; reason = null }, { Text(tr("Ja", "Yes")) }); FilterChip(done == false, { done = false; effort = null; hurts = null }, { Text(if (day == today) tr("Heute nicht", "Not today") else tr("Nein", "No")) }) } }
        if (done == true) Q(tr("Wie hat es sich angefühlt?", "How did it feel?")) { Flow { listOf(-1 to tr("🍃 leicht", "🍃 easy"), 0 to tr("👌 genau richtig", "👌 just right"), 1 to tr("🥵 schwer", "🥵 hard")).forEach { (n, l) -> FilterChip(effort == n, { effort = n }, { Text(l) }) } } }
        if (effort != null) Q(tr("Tut dir etwas weh?", "Does anything hurt?")) { Flow { FilterChip(hurts == "", { hurts = "" }, { Text(tr("Nein", "No")) }); Ache.entries.forEach { a -> FilterChip(hurts == a.name, { hurts = a.name }, { Text(a.label) }) } } }
        if (done == false) Q(tr("Was kam dazwischen?", "What came up?")) { Flow { Trainings.REASONS.forEach { r -> FilterChip(reason == r, { reason = r }, { Text(Trainings.reason(r)) }) } } }
        if (hurts != null || reason != null) {
            Q(Trainings.question(day, done == true)) { OutlinedTextField(note, { note = it.take(400) }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Ein Satz, wenn du magst", "A sentence, if you like")) }, maxLines = 5, shape = MaterialTheme.shapes.large, trailingIcon = { VoiceInputButton { said -> note = (note.trimEnd() + " " + said).trim().take(400) } }) }
            Button({ vm.writeWorkout(Workout(day, done == true, effort ?: 0, hurts.orEmpty(), reason.orEmpty(), note)); onWritten() }, Modifier.fillMaxWidth().padding(top = Gap.m).heightIn(min = 52.dp)) { Text(tr("Ins Tagebuch schreiben", "Write it in the diary")) }
        }
    }
}

@Composable
private fun Page(vm: AppViewModel, w: Workout) {
    val cs = MaterialTheme.colorScheme; val keeper = vm.profile.lifeBook?.let { vm.character(it.keeper) }
    Column(Modifier.fillMaxWidth().padding(vertical = Gap.s)) {
        Text(LocalDate.ofEpochDay(w.day).let { weekday(it.dayOfWeek.value) + ", " + dayName(w.day) } + " · " + if (w.done) "${w.minutes} min · " + when { w.effort > 0 -> tr("schwer", "hard"); w.effort < 0 -> tr("leicht", "easy"); else -> tr("genau richtig", "just right") } + (Ache.of(w.hurts)?.let { " · " + it.label } ?: "") else tr("Pause: ", "Rest: ") + Trainings.reason(w.reason), style = MaterialTheme.typography.titleSmall, color = if (w.done) cs.primary else cs.onSurfaceVariant)
        if (w.note.isNotBlank()) { Text(Trainings.question(w.day, w.done), Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant); Text(w.note, style = StoryText) }
        if (w.reply.isNotBlank()) Row(Modifier.padding(top = Gap.xs)) { if (keeper != null) CharacterAvatar(keeper, 24.dp); Spacer(Modifier.width(Gap.s)); Text(w.reply, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = cs.onSurfaceVariant) }
        HorizontalDivider(Modifier.padding(top = Gap.s), color = cs.outlineVariant.copy(alpha = 0.5f))
    }
}

/** On the life book's first page. */
@Composable
internal fun TrainingCard(book: LifeBook, today: Long, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val t = book.training; val asks = t?.let { Trainings.asks(it, today) }
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(top = Gap.m), shape = MaterialTheme.shapes.large, color = if (asks != null) cs.secondaryContainer else cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Text("👟", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.width(Gap.m))
            Column(Modifier.weight(1f)) { Text(tr("Trainingstagebuch", "Training diary"), style = MaterialTheme.typography.titleSmall)
                Text(when { t == null -> tr("Ein sanfter Plan, der dich fragt, wie es war", "A gentle plan that asks how it went"); asks == today -> tr("Heute steht Training an", "There's training today"); asks != null -> tr("Wie war es gestern?", "How was yesterday?"); else -> Trainings.next(t, today)?.let { tr("Nächstes Mal: ", "Next time: ") + weekday(LocalDate.ofEpochDay(it).dayOfWeek.value, false) }.orEmpty() }, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}

/** The way from the life book to one of its parts. */
@Composable
internal fun BookCard(emoji: String, title: String, line: String, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(top = Gap.s), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, style = MaterialTheme.typography.titleLarge); Spacer(Modifier.width(Gap.m))
            Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleSmall); Text(line, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}

/** In the keeper's chat on a training day. */
@Composable
internal fun TrainingAsk(vm: AppViewModel, charId: String, onOpen: () -> Unit) {
    val b = vm.profile.lifeBook?.takeIf { it.keeper == charId } ?: return; val today = localDay(); val day = b.training?.let { Trainings.asks(it, today) } ?: return
    AssistChip(onOpen, { Text(if (day == today) tr("Heute Training: ins Tagebuch", "Training today: open the diary") else tr("Wie war das Training gestern?", "How was yesterday's training?")) }, Modifier.padding(horizontal = 12.dp), leadingIcon = { Text("👟") })
}
