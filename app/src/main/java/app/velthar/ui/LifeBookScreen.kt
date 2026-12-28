package app.velthar.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.Kind
import app.velthar.data.LifeBook
import app.velthar.data.BookEntry
import app.velthar.data.canDm
import app.velthar.data.kindOf
import app.velthar.data.localDay
import app.velthar.data.tr
import app.velthar.game.LifeBooks
import app.velthar.game.LifeMonth
import app.velthar.game.Spent
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Readable on night as well as on paper. */
private val GOOD @Composable get() = if (isDarkScheme()) Color(0xFF7FC59A) else Color(0xFF2B6E47); private val HARD @Composable get() = if (isDarkScheme()) Color(0xFFE08A7B) else Color(0xFFA83A2A)

/** The player's life book: what they noted, added up by the month, told by the companion who keeps it. */
@Composable
fun LifeBookScreen(vm: AppViewModel, back: () -> Unit, go: (Screen) -> Unit, first: YearMonth = YearMonth.now()) {
    val book = vm.profile.lifeBook
    var wipe by remember { mutableStateOf(false) }; var menu by remember { mutableStateOf(false) }; var edit by remember { mutableStateOf<BookEntry?>(null) }; var choose by remember { mutableStateOf(false) }
    val keeper = book?.let { vm.character(it.keeper) }
    Scaffolded(tr("Lebensbuch", "Life book"), back, actions = {
        if (book != null) {
            keeper?.let { k -> IconButton({ vm.lifeBookListens(true); go(Screen.Chat(k.id)) }) { Icon(Icons.AutoMirrored.Filled.Chat, tr("Im Chat erzählen", "Tell it in the chat")) } }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, tr("Mehr", "More")) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text(tr("Wer führt das Buch?", "Who keeps the book?")) }, { menu = false; choose = true }, leadingIcon = { Icon(Icons.Default.Face, null) })
                    DropdownMenuItem({ Text(tr("Ganzes Buch löschen", "Delete the whole book"), color = MaterialTheme.colorScheme.error) }, { menu = false; wipe = true }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) })
                }
            }
        }
    }, titleIcon = keeper?.let { k -> { CharacterAvatar(k, 38.dp) } }) { pad ->
        if (book == null || keeper == null || choose) Welcome(vm, Modifier.padding(pad), again = book != null) { choose = false } else Pages(vm, book, first, Modifier.padding(pad), go) { edit = it }
    }
    edit?.let { e -> EntryDialog(e, onSave = { vm.saveLifeEntry(it); edit = null }, onDismiss = { edit = null }) }
    if (wipe) AlertDialog({ wipe = false }, title = { Text(tr("Ganzes Lebensbuch löschen?", "Delete the whole life book?")) },
        text = { Text(tr("Alle Einträge, Bons und Kapitel sind dann weg, für immer. Was du im Chat geschrieben hast, bleibt im Chat.", "Every entry, receipt and chapter will be gone for good. What you wrote in a chat stays in that chat.")) },
        confirmButton = { TextButton({ wipe = false; vm.deleteLifeBook() }) { Text(tr("Löschen", "Delete"), color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton({ wipe = false }) { Text(tr("Abbrechen", "Cancel")) } })
}

@Composable
private fun Welcome(vm: AppViewModel, modifier: Modifier, again: Boolean, done: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val able = vm.profile.characters.filter { !it.isPlayer && !it.dead && it.canDm && it.kindOf != Kind.PET }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = Gap.page), contentPadding = PaddingValues(bottom = Gap.xxl)) {
        if (!again) item {
            Text("📒", style = MaterialTheme.typography.displayMedium, modifier = Modifier.fillMaxWidth().padding(top = Gap.l), textAlign = TextAlign.Center)
            Text(tr("Dein Leben ist auch eine Geschichte", "Your life is a story, too"), style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = Gap.s))
            Text(tr("Erzähl einem Begleiter in Stichpunkten von deinem Tag: wen du getroffen hast, was du gelesen, verdient und ausgegeben hast. Kassenbons kannst du fotografieren. Daraus wird ein Haushaltsbuch, eine Karte deiner Menschen und am Monatsende ein eigenes Kapitel.",
                "Tell a companion about your day in a few words: who you met, what you read, earned and spent. You can take photos of receipts. It becomes a household book, a map of your people and, at the end of the month, a chapter of its own."), style = StoryText)
            Surface(Modifier.fillMaxWidth().padding(top = Gap.l), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) {
                Column(Modifier.padding(Gap.l), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                    Text(tr("🔒 Was mit deinen Angaben passiert", "🔒 What happens to what you write"), style = MaterialTheme.typography.titleMedium)
                    listOf(tr("Das Buch liegt nur in diesem Spielstand auf deinem Handy. Wenn du selbst eine Sicherung speicherst, ist es darin enthalten.", "The book lives only in this save on your phone. If you save a backup yourself, it is part of it."),
                        tr("Zum Lesen gehen deine Stichpunkte, Bonfotos und die Monatszahlen an die KI, die du in den Einstellungen gewählt hast; Fotos immer über den Velthar-Server an Claude (Anthropic).", "To be read, your notes, receipt photos and monthly numbers go to the AI you chose in the settings; photos always through the Velthar server to Claude (Anthropic)."),
                        tr("Deine Freunde wurden nicht gefragt: Nimm für sie lieber Spitznamen.", "Your friends haven't been asked: better use nicknames for them."),
                        tr("Nichts wird ohne dein Häkchen eingetragen, und du kannst alles löschen.", "Nothing is entered without your OK, and you can delete everything.")).forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
                }
            }
        }
        item { SectionTitle(tr("Wer soll es führen?", "Who should keep it?")); if (able.isEmpty()) Text(tr("Dafür brauchst du zuerst einen Begleiter, der dir schreibt.", "You need a companion who writes to you first."), color = cs.onSurfaceVariant) }
        items(able, key = { it.id }) { c ->
            Surface(onClick = { vm.startLifeBook(c.id); done() }, modifier = Modifier.fillMaxWidth().padding(vertical = Gap.xs), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
                Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { CharacterAvatar(c, 48.dp); Spacer(Modifier.width(Gap.m)); Column(Modifier.weight(1f)) { Text(c.name, style = MaterialTheme.typography.titleMedium); if (c.tagline.isNotBlank()) Text(c.tagline, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) } }
            }
        }
    }
}

@Composable
private fun Pages(vm: AppViewModel, book: LifeBook, first: YearMonth, modifier: Modifier, go: (Screen) -> Unit, onEdit: (BookEntry) -> Unit) {
    val cs = MaterialTheme.colorScheme; var month by remember { mutableStateOf(first) }; val m = remember(book.entries, month) { LifeBooks.month(book, month) }; val today = localDay()
    LazyColumn(modifier.fillMaxSize().padding(horizontal = Gap.l), contentPadding = PaddingValues(bottom = Gap.xxl)) {
        item(key = "note") { NoteLine(vm, onHand = { onEdit(BookEntry(day = today)) }) }
        if (book.drafts.isNotEmpty()) item(key = "drafts") { DraftList(vm, book, onEdit, Modifier.padding(top = Gap.m)) }
        item(key = "training") { TrainingCard(book, today) { go(Screen.Training) }
            val goal = book.goals.firstOrNull { !app.velthar.game.Goals.reached(it) }
            BookCard("🎯", tr("Ziele", "Goals"), goal?.let { g -> app.velthar.game.Goals.next(g)?.let { tr("Als Nächstes: ", "Next: ") + it.text } ?: g.what } ?: if (book.goals.isEmpty()) tr("Aus einem Wunsch werden kleine Schritte", "A wish becomes small steps") else tr("Alles geschafft!", "All done!")) { go(Screen.Goals) }
            val open = book.kitchen?.list?.count { !it.done } ?: 0
            BookCard("🍳", tr("Küche", "Kitchen"), if (book.kitchen == null) tr("Kochen mit dem, was da ist", "Cooking with what is there") else app.velthar.game.Kitchens.ideas(book, today, 1).firstOrNull()?.let { tr("Heute vielleicht: ", "Maybe today: ") + it.name }.orEmpty() + if (open > 0) tr(" · $open auf dem Zettel", " · $open on the list") else "") { go(Screen.Kitchen) } }
        item(key = "month") {
            Row(Modifier.fillMaxWidth().padding(top = Gap.m), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ month = month.minusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Monat davor", "Previous month")) }
                Text(LifeBooks.title(month), Modifier.weight(1f), style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
                IconButton({ month = month.plusMonths(1) }, enabled = month < YearMonth.now()) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Monat danach", "Next month")) }
            }
        }
        if (m.entries.isEmpty()) item(key = "empty") { Text(tr("Noch nichts in diesem Monat. Schreib oben zum Beispiel: „Rewe 23,40, Kaffee mit Mia 2 h, tat gut“.", "Nothing this month yet. Write something like: \"Groceries 23.40 €, coffee with Mia 2 h, relaxing\"."), Modifier.padding(Gap.l), style = StoryText, color = cs.onSurfaceVariant) }
        else {
            if (m.income + m.spent > 0) item(key = "money") { Money(m) }
            if (m.friends.isNotEmpty()) item(key = "people") { SectionTitle(tr("Deine Menschen", "Your people")); PeopleMap(m, today) }
            if (m.interests.isNotEmpty()) item(key = "own") { SectionTitle(tr("Zeit für dich", "Time for you")); BookPanel { m.interests.take(6).forEach { (t, n, min) -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Text(t, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); Text(if (min > 0) LifeBooks.span(min) else "$n×", color = cs.primary, style = MaterialTheme.typography.labelLarge) } } } }
            item(key = "chapter") { Chapter(vm, book, m) }
            item(key = "all") { SectionTitle(tr("Einträge", "Entries")) }
            items(m.entries, key = { it.id }) { e -> EntryRow(e, onClick = { onEdit(e) }) { vm.deleteLifeEntry(e.id) } }
        }
    }
}

/** Notes in, by hand or by photo. */
@Composable
private fun NoteLine(vm: AppViewModel, onHand: () -> Unit) {
    var text by rememberDraft(vm, "lifebook:${vm.profile.id}")
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.importShown(uri) { vm.readReceipt(it) } }
    Column(Modifier.padding(top = Gap.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text(tr("Stichpunkte: Rewe 23,40 …", "Notes: groceries 23.40 € …")) }, maxLines = 5, shape = MaterialTheme.shapes.extraLarge, trailingIcon = { VoiceInputButton { said -> text = (text.trimEnd() + " " + said).trim() } })
            Spacer(Modifier.width(Gap.s))
            FilledIconButton({ val t = text; vm.noteDown(t) { if (text.isBlank()) text = t }; text = "" }, Modifier.size(56.dp), enabled = text.isNotBlank() && !vm.lifeBookBusy) { if (vm.lifeBookBusy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) else Icon(Icons.AutoMirrored.Filled.Send, tr("Eintragen", "Enter")) }
        }
        FlowRow(Modifier.padding(top = Gap.xs), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            if (vm.canShowPhotos) AssistChip({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, { Text(tr("Kassenbon · ${app.velthar.data.PHOTO_MESSAGES} Nachrichten", "Receipt · ${app.velthar.data.PHOTO_MESSAGES} messages")) }, enabled = !vm.lifeBookBusy, leadingIcon = { Icon(Icons.Default.Receipt, null, Modifier.size(18.dp)) })
            AssistChip(onHand, { Text(tr("Von Hand", "By hand")) }, leadingIcon = { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)) })
        }
        vm.lifeBookSays?.let { Text(it, Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
    }
}

/** What was understood, waiting for the player's OK: nothing gets into the book by itself. */
@Composable
fun DraftList(vm: AppViewModel, book: LifeBook, onEdit: (BookEntry) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.secondaryContainer) {
        Column(Modifier.padding(horizontal = Gap.m, vertical = Gap.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Stimmt das so?", "Is that right?"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = cs.onSecondaryContainer)
                TextButton({ vm.keepLifeDrafts() }) { Text(if (book.drafts.size == 1) tr("Eintragen", "Enter") else tr("Alle eintragen", "Enter all")) }
            }
            Column(Modifier.heightIn(max = 230.dp).let { if (book.drafts.size > 3) it.verticalScrollable() else it }) {
                book.drafts.forEach { e -> key(e.id) {
                    EntryRow(e, onClick = { onEdit(e) }) { vm.dropLifeDraft(e.id) }
                    val doubt = if (LifeBooks.twin(book, e)) tr("Steht genauso schon im Buch. Doppelt?", "The same is already in the book. A duplicate?") else if (LifeBooks.looksOff(e)) tr("Posten und Summe passen nicht ganz zusammen. Schau kurz auf den Bon.", "Items and total don't quite match. Have a look at the receipt.") else null
                    doubt?.let { Text("⚠️ $it", Modifier.padding(start = 4.dp, bottom = 4.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer) }
                } }
            }
        }
    }
}
@Composable private fun Modifier.verticalScrollable() = this.verticalScroll(rememberScrollState())

private fun face(e: BookEntry) = when (e.kind) { BookEntry.INCOME -> "💰"; BookEntry.MEET -> "👥"; BookEntry.DO -> "📖"; else -> Spent.of(e.category).emoji }
internal fun dayName(day: Long): String { val t = localDay(); return when (day) { t -> tr("heute", "today"); t - 1 -> tr("gestern", "yesterday"); else -> LocalDate.ofEpochDay(day).let { tr("${it.dayOfMonth}.${it.monthValue}.", "${it.monthValue}/${it.dayOfMonth}") } } }

@Composable
private fun EntryRow(e: BookEntry, onClick: () -> Unit, onRemove: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 5.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(face(e), style = MaterialTheme.typography.titleLarge); Spacer(Modifier.width(Gap.m))
        Column(Modifier.weight(1f)) {
            Text(if (e.kind == BookEntry.MEET) e.people.joinToString(" & ") else e.what, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(dayName(e.day), e.what.takeIf { e.kind == BookEntry.MEET && it.isNotBlank() }, if (e.kind == BookEntry.SPEND) Spent.of(e.category).label else null, e.items.size.takeIf { it > 0 }?.let { tr("$it Posten", "$it items") },
                e.minutes.takeIf { it > 0 }?.let(LifeBooks::span), when (e.productive) { true -> tr("produktiv", "productive"); false -> tr("Unterhaltung", "company"); null -> null }, when { e.energy > 0 -> tr("tat gut", "did good"); e.energy < 0 -> tr("anstrengend", "draining"); else -> null }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2)
        }
        if (e.cents > 0) Text((if (e.kind == BookEntry.INCOME) "+" else "") + LifeBooks.money(e.cents), style = MaterialTheme.typography.titleSmall, color = if (e.kind == BookEntry.INCOME) GOOD else cs.onSurface)
        IconButton(onRemove, Modifier.size(40.dp)) { Icon(Icons.Default.Close, tr("Entfernen", "Remove"), Modifier.size(18.dp), tint = cs.onSurfaceVariant) }
    }
}

@Composable
internal fun BookPanel(content: @Composable ColumnScope.() -> Unit) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { Column(Modifier.padding(Gap.l), content = content) }

@Composable
private fun Money(m: LifeMonth) = BookPanel {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth()) {
        listOf(Triple(tr("Einnahmen", "Income"), m.income, GOOD), Triple(tr("Ausgaben", "Spent"), m.spent, cs.onSurface), Triple(tr("Übrig", "Left"), m.left, if (m.left < 0) HARD else cs.primary)).filter { it.first != tr("Übrig", "Left") || m.income > 0 }.forEach { (l, v, c) ->
            Column(Modifier.weight(1f)) { Text(l, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant); CompositionLocalProvider(LocalContentColor provides c) { FitText(LifeBooks.money(v), MaterialTheme.typography.titleMediumEmphasized) } }
        }
    }
    val most = m.byCategory.firstOrNull()?.second ?: 0
    m.byCategory.take(6).forEach { (c, v) ->
        Row(Modifier.fillMaxWidth().padding(top = Gap.s), verticalAlignment = Alignment.CenterVertically) {
            FitText("${c.emoji} ${c.label}", MaterialTheme.typography.bodyMedium, Modifier.width(128.dp))
            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(cs.surfaceContainerHighest)) { Box(Modifier.fillMaxHeight().fillMaxWidth((v.toFloat() / most).coerceIn(0.02f, 1f)).clip(CircleShape).background(cs.primary)) }
            FitText(LifeBooks.money(v), MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.End), Modifier.width(88.dp))
        }
    }
}

/** You in the middle, your people around you: the closer, the more recent; the bigger, the more time; the colour says how it felt. */
@Composable
private fun PeopleMap(m: LifeMonth, today: Long) {
    val cs = MaterialTheme.colorScheme; val people = m.friends.take(8); val end = minOf(today, m.month.atEndOfMonth().toEpochDay()); val most = people.maxOf { it.minutes }.coerceAtLeast(1)
    val good = GOOD; val hard = HARD; fun color(e: Int) = if (e > 0) good else if (e < 0) hard else cs.outline
    BookPanel {
        BoxWithConstraints(Modifier.fillMaxWidth().height(290.dp)) {
            val w = maxWidth; val h = maxHeight
            val at = people.mapIndexed { i, f -> val a = -PI / 2 + 2 * PI * i / people.size + 0.35; val far = 0.8f + 0.2f * ((end - f.last).coerceIn(0, 28) / 28f); Offset((cos(a) * far).toFloat() * 0.40f + 0.5f, (sin(a) * far).toFloat() * 0.37f + 0.47f) }
            Canvas(Modifier.fillMaxSize()) {
                val mid = Offset(size.width / 2, size.height * 0.47f)
                listOf(0.8f, 1f).forEach { drawOval(cs.outlineVariant.copy(alpha = 0.35f), Offset(mid.x - size.width * 0.40f * it, mid.y - size.height * 0.37f * it), androidx.compose.ui.geometry.Size(size.width * 0.80f * it, size.height * 0.74f * it), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())) }
                people.forEachIndexed { i, f -> drawLine(color(f.energy).copy(alpha = 0.7f), mid, Offset(at[i].x * size.width, at[i].y * size.height), (1.5f + f.times.coerceAtMost(8) * 0.6f).dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round) }
            }
            Box(Modifier.offset(w / 2 - 27.dp, h * 0.47f - 27.dp).size(54.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) { Text(tr("Du", "You"), color = cs.onPrimary, style = MaterialTheme.typography.titleSmall) }
            people.forEachIndexed { i, f ->
                val d = 34.dp + 20.dp * (f.minutes.toFloat() / most)
                Column(Modifier.offset(w * at[i].x - 46.dp, h * at[i].y - d / 2).width(92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(d).clip(CircleShape).background(cs.surfaceContainerHighest).background(color(f.energy).copy(alpha = 0.45f)), contentAlignment = Alignment.Center) { Text(f.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium) }
                    Text(f.name + if (f.minutes > 0) " · ${LifeBooks.span(f.minutes)}" else " · ${f.times}×", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Text(tr("Nah: zuletzt gesehen. Groß: viel Zeit. Grün: tat gut, rot: hat Kraft gekostet.", "Close: seen lately. Big: much time. Green: did good, red: cost energy."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun Chapter(vm: AppViewModel, book: LifeBook, m: LifeMonth) {
    val cs = MaterialTheme.colorScheme; val text = book.chapters[m.month.toString()]; val keeper = vm.character(book.keeper); val name = keeper?.let(::shortName).orEmpty(); val over = m.month < YearMonth.now()
    SectionTitle(tr("Das Kapitel", "The chapter"))
    if (text != null) BookPanel {
        Text(text.lineSequence().first(), style = MaterialTheme.typography.titleLargeEmphasized, color = cs.primary)
        Text(text.substringAfter('\n', "").trim(), Modifier.padding(top = Gap.s), style = StoryText)
        Text("— $name", Modifier.fillMaxWidth().padding(top = Gap.s), textAlign = TextAlign.End, fontStyle = FontStyle.Italic, color = cs.onSurfaceVariant)
    }
    if (!m.worthTelling) Text(tr("Ab fünf Einträgen schreibt $name daraus ein Kapitel.", "From five entries on, $name turns them into a chapter."), color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    else FilledTonalButton({ vm.writeLifeChapter(m.month) }, Modifier.fillMaxWidth().padding(top = Gap.s), enabled = !vm.lifeBookBusy) {
        Text(when { vm.lifeBookBusy -> tr("$name schreibt …", "$name is writing …"); text != null -> tr("Neu schreiben lassen", "Have it rewritten"); over -> tr("$name das Kapitel schreiben lassen", "Let $name write the chapter"); else -> tr("Zwischenstand erzählen lassen", "Hear the story so far") })
    }
}

/** One entry to check, correct or write by hand. */
@Composable
fun EntryDialog(entry: BookEntry, onSave: (BookEntry) -> Unit, onDismiss: () -> Unit) {
    var e by remember(entry.id) { mutableStateOf(entry) }; var sum by remember(entry.id) { mutableStateOf(if (entry.cents > 0) "${entry.cents / 100}${tr(",", ".")}${"%02d".format(entry.cents % 100)}" else "") }
    var who by remember(entry.id) { mutableStateOf(entry.people.joinToString(", ")) }; var min by remember(entry.id) { mutableStateOf(if (entry.minutes > 0) "${entry.minutes}" else "") }
    val money = e.kind == BookEntry.SPEND || e.kind == BookEntry.INCOME; val cents = LifeBooks.cents(sum); val people = who.split(',').map { it.trim().take(30) }.filter { it.isNotBlank() }.take(8)
    val ok = when { money -> cents != null && e.what.isNotBlank(); e.kind == BookEntry.MEET -> people.isNotEmpty(); else -> e.what.isNotBlank() }
    AlertDialog(onDismiss, title = { Text(tr("Eintrag", "Entry")) }, text = {
        Column(Modifier.verticalScrollable(), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            Chips(listOf(BookEntry.SPEND to tr("Ausgabe", "Spent"), BookEntry.INCOME to tr("Einnahme", "Income"), BookEntry.MEET to tr("Treffen", "People"), BookEntry.DO to tr("Für mich", "For me")), e.kind) { e = e.copy(kind = it) }
            if (e.kind == BookEntry.MEET) OutlinedTextField(who, { who = it }, Modifier.fillMaxWidth(), label = { Text(tr("Mit wem? (Spitznamen, mit Komma)", "With whom? (nicknames, commas)")) }, singleLine = true)
            OutlinedTextField(e.what, { e = e.copy(what = it.take(60)) }, Modifier.fillMaxWidth(), label = { Text(when (e.kind) { BookEntry.SPEND -> tr("Wo oder wofür?", "Where or what for?"); BookEntry.INCOME -> tr("Woher?", "From where?"); BookEntry.MEET -> tr("Was habt ihr gemacht?", "What did you do?"); else -> tr("Buch, Hobby …", "Book, hobby …") }) }, singleLine = true)
            if (money) OutlinedTextField(sum, { sum = it.take(12) }, Modifier.fillMaxWidth(), label = { Text(tr("Betrag in €", "Amount in €")) }, singleLine = true, isError = sum.isNotBlank() && cents == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            else OutlinedTextField(min, { t -> min = t.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), label = { Text(tr("Minuten (wenn du magst)", "Minutes (if you like)")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            if (e.kind == BookEntry.SPEND) Chips(Spent.entries.map { it.name to "${it.emoji} ${it.label}" }, Spent.of(e.category).name) { e = e.copy(category = it) }
            if (!money) Chips(listOf("1" to tr("🌿 tat gut", "🌿 did good"), "0" to tr("neutral", "neutral"), "-1" to tr("🪫 anstrengend", "🪫 draining")), e.energy.toString()) { e = e.copy(energy = it.toInt()) }
            if (e.kind == BookEntry.MEET) Chips(listOf("true" to tr("produktiv", "productive"), "false" to tr("Unterhaltung", "company")), e.productive?.toString().orEmpty()) { v -> e = e.copy(productive = v.toBoolean().takeIf { it != e.productive }) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ e = e.copy(day = e.day - 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Tag davor", "Day before")) }
                Text(dayName(e.day), Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton({ e = e.copy(day = e.day + 1) }, enabled = e.day < localDay()) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Tag danach", "Day after")) }
            }
            if (e.items.isNotEmpty()) e.items.forEach { i -> Row(Modifier.fillMaxWidth()) { Text(i.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(LifeBooks.money(i.cents), style = MaterialTheme.typography.bodySmall) } }
        }
    }, confirmButton = { TextButton({ onSave(if (money) e.copy(cents = cents ?: 0, category = if (e.kind == BookEntry.SPEND) Spent.of(e.category).name else "", people = emptyList(), minutes = 0, energy = 0, productive = null) else e.copy(cents = 0, category = "", items = emptyList(), receipt = false, people = if (e.kind == BookEntry.MEET) people else emptyList(), minutes = (min.toIntOrNull() ?: 0).coerceIn(0, 1440), productive = e.productive.takeIf { e.kind == BookEntry.MEET })) }, enabled = ok) { Text(tr("Eintragen", "Enter")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Abbrechen", "Cancel")) } })
}
@Composable
private fun Chips(all: List<Pair<String, String>>, picked: String, onPick: (String) -> Unit) = LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(all) { (k, l) -> FilterChip(k == picked, { onPick(k) }, { Text(l) }) } }

/** Over the line in the keeper's chat: the book is open, what was understood, and the way to its pages. */
@Composable
fun LifeBookBar(vm: AppViewModel, charId: String, open: () -> Unit) {
    val book = vm.profile.lifeBook?.takeIf { it.keeper == charId && it.listening } ?: return; var edit by remember { mutableStateOf<BookEntry?>(null) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        if (book.drafts.isNotEmpty()) DraftList(vm, book, { edit = it })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (vm.lifeBookBusy) tr("📒 liest mit …", "📒 reading along …") else vm.lifeBookSays?.let { "📒 $it" } ?: tr("📒 Lebensbuch offen: erzähl in Stichpunkten", "📒 Life book open: tell it in a few words"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, maxLines = 2)
            TextButton(open) { Text(tr("Buch", "Book")) }; TextButton({ vm.lifeBookListens(false) }) { Text(tr("Zuklappen", "Close")) }
        }
    }
    edit?.let { e -> EntryDialog(e, onSave = { vm.saveLifeEntry(it); edit = null }, onDismiss = { edit = null }) }
}
