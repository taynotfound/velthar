package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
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
    var reading by remember { mutableStateOf<Pair<Library.Book, List<Library.Passage>>?>(null) }
    LaunchedEffect(Unit) {
        runCatching { Library.books() }.onSuccess { books = it }.onFailure { error = tr("Die Bibliothek ist gerade nicht erreichbar.", "The library can't be reached right now.") }
    }
    fun search() { if (query.isNotBlank()) scope.launch { hits = runCatching { Library.search(query, 8, strict = false) }.getOrElse { emptyList() } } }
    reading?.let { (b, ps) ->
        AlertDialog({ reading = null }, confirmButton = {
            TextButton({ scope.launch { val from = (ps.lastOrNull()?.i ?: -1) + 1; runCatching { Library.read(b.id, from, 3) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { reading = b to it } } }) { Text(tr("Weiterlesen", "Read on")) }
        }, dismissButton = { TextButton({ reading = null }) { Text(tr("Schließen", "Close")) } },
            title = { Text(b.title) },
            text = { LazyColumn { items(ps) { p ->
                if (p.heading.isNotBlank()) Text(p.heading, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Text(p.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
            } } })
    }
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
            hits?.let { hs ->
                item { Text(if (hs.isEmpty()) tr("Nichts gefunden.", "Nothing found.") else tr("Fundstellen", "Passages"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(hs) { h ->
                    Card(onClick = { books?.firstOrNull { it.id == h.book }?.let { b -> scope.launch { runCatching { Library.read(b.id, h.passage, 3) }.getOrNull()?.let { reading = b to it } } } },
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
                error != null -> item { Text(error!!, color = cs.error) }
                books == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                books!!.isEmpty() -> item { Text(tr("Noch keine Bücher in der Bibliothek.", "No books in the library yet."), fontStyle = FontStyle.Italic, color = cs.onSurfaceVariant) }
                else -> items(books!!, key = { it.id }) { b ->
                    Card(onClick = { scope.launch { runCatching { Library.read(b.id, 0, 3) }.getOrNull()?.let { reading = b to it } } }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("📖 " + b.title, style = MaterialTheme.typography.titleSmall)
                            Text(listOf(b.author, b.year, tr("${b.passages} Abschnitte", "${b.passages} passages")).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            if (b.summary.isNotBlank()) Text(b.summary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                            if (b.license.isNotBlank()) Text(b.license, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
