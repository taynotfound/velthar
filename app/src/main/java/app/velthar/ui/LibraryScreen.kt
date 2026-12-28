package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.Library
import app.velthar.data.tr
import kotlinx.coroutines.launch

/** The Velthar library: which books the companions and the narrator can draw on – search and read along. */
@Composable
fun LibraryScreen(vm: AppViewModel, back: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var books by remember { mutableStateOf<List<Library.Book>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Library.Hit>?>(null) }
    var reading by remember { mutableStateOf<Pair<Library.Book, Int>?>(null) }; var tries by remember { mutableIntStateOf(0) }; var looking by remember { mutableStateOf(false) }; var lost by remember { mutableStateOf(false) }
    LaunchedEffect(tries) { error = null
        runCatching { Library.books() }.onSuccess { books = it }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; error = tr("Die Bibliothek ist gerade nicht erreichbar.", "The library can't be reached right now.") }
    }
    fun search() { if (query.isNotBlank()) scope.launch { looking = true; hits = null; lost = false; runCatching { Library.search(query, 8, strict = false) }.onSuccess { hits = it }.onFailure { lost = true }; looking = false } }
    reading?.let { (b, from) -> ReadBook(b, from) { reading = null } }
    Scaffolded(tr("Bibliothek", "Library"), back) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(tr("Bücher, aus denen deine Begleiter und der Erzähler schöpfen. Passt eine Stelle zum Gespräch, fließt sie in ihre Antwort ein – in ihren eigenen Worten.",
                    "Books your companions and the narrator draw on. When a passage fits the conversation, it flows into their reply – in their own words."),
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                SwitchRow(tr("Begleiter dürfen nachschlagen", "Companions may look things up"), vm.data.settings.useLibrary) { v -> vm.updateSettings { it.copy(useLibrary = v) } }
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                    placeholder = { Text(tr("In allen Büchern suchen …", "Search all books …")) },
                    trailingIcon = { IconButton(::search) { Icon(Icons.Default.Search, tr("Suchen", "Search")) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }))
            }
            if (looking) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (lost) item { Text(tr("Die Suche kam nicht durch. Versuch es gleich noch einmal.", "The search didn't get through. Try again in a moment."), color = cs.error) }
            hits?.let { hs ->
                item { Text(if (hs.isEmpty()) tr("Nichts gefunden.", "Nothing found.") else tr("Fundstellen", "Passages"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(hs) { h ->
                    Card(onClick = { books?.firstOrNull { it.id == h.book }?.let { b -> reading = b to h.passage } },
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(h.title + (if (h.heading.isNotBlank()) " · ${h.heading}" else ""), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                            Text(h.text.take(320) + if (h.text.length > 320) " …" else "", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item { Text(tr("Bücher", "Books"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
            when {
                error != null -> item { Text(error!!, color = cs.error); FilledTonalButton({ tries++ }, Modifier.padding(top = 8.dp)) { Text(tr("Noch einmal versuchen", "Try again")) } }
                books == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                books!!.isEmpty() -> item { Text(tr("Noch keine Bücher in der Bibliothek.", "No books in the library yet."), fontStyle = FontStyle.Italic, color = cs.onSurfaceVariant) }
                else -> items(books!!, key = { it.id }) { b ->
                    BookRow(b) { reading = b to 0 }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
internal fun BookRow(b: Library.Book, onOpen: () -> Unit) { val cs = MaterialTheme.colorScheme
    Surface(onOpen, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Row(Modifier.height(IntrinsicSize.Min)) {
        // The spine: every book keeps its own colour.
        Box(Modifier.width(10.dp).fillMaxHeight().background(SPINES[Math.floorMod(b.id.hashCode(), SPINES.size)]))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(b.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if ((b.author + b.year).isNotBlank()) Text(listOf(b.author, b.year).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = cs.primary)
            if (b.summary.isNotBlank()) Text(b.summary, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(listOf(tr("${b.passages} Abschnitte", "${b.passages} passages"), b.license).filter { it.isNotBlank() }.joinToString(" · "), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) } } } }
private val SPINES = listOf(0xFF8C3B3B, 0xFF3E6B57, 0xFF41598C, 0xFF8A6A2F, 0xFF6B4A7E, 0xFF2F6F7A).map { androidx.compose.ui.graphics.Color(it) }

/** A book open on your knees: it reads on by itself as you come to the end of what is there. */
@Composable
private fun ReadBook(b: Library.Book, from: Int, onDismiss: () -> Unit) { val cs = MaterialTheme.colorScheme
    var pages by remember { mutableStateOf(emptyList<Library.Passage>()) }; var over by remember { mutableStateOf(false) }; var failed by remember { mutableStateOf(false) }; var tries by remember { mutableIntStateOf(0) }; val list = rememberLazyListState()
    val near by remember { derivedStateOf { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= pages.size - 1 } }
    LaunchedEffect(near, pages.size, tries) { if (near && !over && !failed) runCatching { Library.read(b.id, (pages.lastOrNull()?.i ?: (from - 1)) + 1, 3) }.onSuccess { new -> val more = new.filter { n -> pages.none { it.i == n.i } }; if (more.isEmpty()) over = true else pages = pages + more }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; failed = true } }
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 20.dp), state = list) {
        item { Text(b.title, style = MaterialTheme.typography.titleLargeEmphasized); if (b.author.isNotBlank()) Text(b.author, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodyMedium, color = cs.primary) }
        items(pages, key = { it.i }) { p -> Column { if (p.heading.isNotBlank()) Text(p.heading, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, color = cs.primary); Text(p.text, Modifier.padding(vertical = 6.dp), style = StoryText) } }
        item { when { failed -> TextButton({ failed = false; tries++ }) { Text(tr("Hier geht es gerade nicht weiter. Noch einmal versuchen", "It doesn't go on right now. Try again")) }
            over -> Text(if (pages.isEmpty()) tr("Dieses Buch ist noch leer.", "This book is still empty.") else tr("Ende", "The end"), Modifier.padding(vertical = 16.dp), color = cs.onSurfaceVariant); else -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 16.dp)) }; Spacer(Modifier.height(32.dp)) } } } }
