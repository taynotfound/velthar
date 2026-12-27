package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.Find
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The found place shines for a moment. */
@Composable
internal fun Modifier.found(lit: Boolean): Modifier { if (!lit) return this; val glow = remember { androidx.compose.animation.core.Animatable(0.3f) }; LaunchedEffect(Unit) { delay(900); glow.animateTo(0f, androidx.compose.animation.core.tween(1600)) }
    return background(MaterialTheme.colorScheme.primary.copy(alpha = glow.value), MaterialTheme.shapes.large) }

/** The way in: looks like a search field and opens the search. */
@Composable
internal fun FindPill(modifier: Modifier = Modifier, onClick: () -> Unit) = Surface(onClick, modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Search, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(10.dp))
        Text(tr("Wer hat was gesagt?", "Who said what?"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } }

/** Searches everything that was ever said: chats, campfires and adventures. A tap goes right to that place. */
@Composable
fun FindScreen(vm: AppViewModel, go: (Screen) -> Unit, back: () -> Unit) {
    var q by remember { mutableStateOf(vm.lastFind) }; var hits by remember { mutableStateOf(if (q.trim().length < Find.LEAST) null else Find.search(vm.profile, q, tr("Du", "You"))) }   // back from a place: the list is there at once
    val focus = remember { FocusRequester() }; val keys = LocalSoftwareKeyboardController.current; val cs = MaterialTheme.colorScheme
    LaunchedEffect(q) { vm.lastFind = q; if (q.trim().length < Find.LEAST) { hits = null; return@LaunchedEffect }; delay(180); val p = vm.profile; hits = withContext(Dispatchers.Default) { Find.search(p, q, tr("Du", "You")) } }
    LaunchedEffect(Unit) { if (q.isBlank()) runCatching { focus.requestFocus() } }
    Scaffolded(tr("Suchen", "Search"), back) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = Gap.page, vertical = Gap.s).focusRequester(focus), placeholder = { Text(tr("Ein Wort, ein Name, ein Ort …", "A word, a name, a place …")) }, singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                leadingIcon = { Icon(Icons.Default.Search, null) }, trailingIcon = { if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Default.Close, tr("Leeren", "Clear")) } }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keys?.hide() }))
            val found = hits
            if (found.isNullOrEmpty()) Column(Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = Gap.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (found == null) Icons.Default.ManageSearch else Icons.Default.SearchOff, null, Modifier.size(44.dp), tint = cs.primary.copy(alpha = 0.7f)); Spacer(Modifier.height(Gap.m))
                Text(if (found == null) tr("Durchsucht alles, was in Chats, am Lagerfeuer und in Abenteuern gesagt wurde. Nur auf deinem Handy.", "Looks through everything said in chats, at campfires and in adventures. Only on your phone.") else tr("Davon hat noch niemand gesprochen.", "Nobody has spoken of that yet."), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) }
            else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Gap.page, end = Gap.page, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                item { Text(if (found.size >= Find.MOST) tr("Die neuesten ${Find.MOST} Stellen", "The latest ${Find.MOST} places") else if (found.size == 1) tr("1 Stelle", "1 place") else tr("${found.size} Stellen", "${found.size} places"), Modifier.padding(vertical = Gap.xs), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant) }
                items(found) { h -> HitRow(vm, h) { keys?.hide(); vm.jump = if (h.at >= 0 && h.where != Find.Where.FIRE) h.id to h.at else null; go(when (h.where) { Find.Where.CHAT -> Screen.Chat(h.id); Find.Where.FIRE -> Screen.Group(h.id); Find.Where.STORY -> Screen.Play(h.id) }) } }
            }
        }
    }
}

@Composable
private fun HitRow(vm: AppViewModel, h: Find.Hit, onOpen: () -> Unit) { val cs = MaterialTheme.colorScheme; val c = if (h.where == Find.Where.CHAT) vm.character(h.id) else null
    Surface(onOpen, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Row(Modifier.padding(Gap.m)) {
            if (c != null) CharacterAvatar(c, 40.dp) else Surface(Modifier.size(40.dp), shape = androidx.compose.foundation.shape.CircleShape, color = cs.secondaryContainer) { Box(contentAlignment = Alignment.Center) { Icon(if (h.where == Find.Where.STORY) Icons.Default.AutoStories else Icons.Default.LocalFireDepartment, null, Modifier.size(20.dp), tint = cs.onSecondaryContainer) } }
            Column(Modifier.weight(1f).padding(start = Gap.m)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(h.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis); if (h.time > 0) Text(remember(h.time) { java.text.SimpleDateFormat("d.M.yy", java.util.Locale.GERMANY).format(java.util.Date(h.time)) }, Modifier.padding(start = Gap.s), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant) }
                Text(buildAnnotatedString { pushStyle(SpanStyle(color = cs.onSurfaceVariant)); append(h.who + ": "); pop(); val from = length; append(h.text); h.marks.forEach { addStyle(SpanStyle(color = cs.primary, fontWeight = FontWeight.SemiBold), from + it.first, from + it.last + 1) } },
                    Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis) } } } }
