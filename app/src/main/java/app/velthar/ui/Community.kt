package app.velthar.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.ai.Portraits
import app.velthar.ai.VeltharApi
import app.velthar.data.Character
import app.velthar.data.label
import app.velthar.data.tr
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------- portrait picker

/**
 * One place to choose a face: ready-made portraits, an own photo from the gallery, or a painting by the AI.
 * [onPick] gets (file or "preset:id", source).
 */
@Composable
fun PortraitPickerSheet(vm: AppViewModel, canPaint: Boolean, onPaint: () -> Unit, onPick: (String?, String?) -> Unit, onDismiss: () -> Unit) {
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importPhoto(uri) { name -> onPick(name, "upload"); onDismiss() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(tr("Porträt wählen", "Choose a portrait"), style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f), shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(8.dp)); Text(tr("Eigenes Bild", "Own picture"))
                }
                FilledTonalButton({ onPaint(); onDismiss() }, modifier = Modifier.weight(1f), enabled = canPaint, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Default.Brush, null); Spacer(Modifier.width(8.dp)); Text(tr("KI malt", "AI paints"))
                }
            }
            Text(tr("Eigene Bilder bleiben auf deinem Handy und werden nie in der Community geteilt.", "Own pictures stay on your phone and are never shared with the community."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SectionTitle(tr("Vorlagen", "Presets"))
            LazyVerticalGrid(GridCells.Adaptive(92.dp), Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(Portraits.GENERIC + Portraits.TEMPLATES.map { Portraits.Preset(it, it.replaceFirstChar(Char::uppercase), it.replaceFirstChar(Char::uppercase)) }) { p ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onPick(Portraits.PREFIX + p.id, "preset"); onDismiss() }) {
                        val img = rememberStoredImage(Portraits.PREFIX + p.id, 256)
                        Box(Modifier.size(88.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                            img?.let { Image(it, p.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        }
                        Text(p.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            TextButton({ onPick(null, null); onDismiss() }) { Text(tr("Kein Bild (Symbol zeigen)", "No picture (show emoji)")) }
        }
    }
}

// ---------------------------------------------------------------------------------------------- sharing

@Composable
fun ShareCharacterDialog(vm: AppViewModel, c: Character, onDismiss: () -> Unit) {
    var author by remember { mutableStateOf(vm.data.settings.communityName.ifBlank { vm.playerName.orEmpty() }) }
    var tags by remember { mutableStateOf(listOf<String>()) }
    var mature by remember { mutableStateOf(vm.profile.filters.fsk >= 18 && vm.profile.filters.romance >= 2) }
    var agreed by remember { mutableStateOf(false) }
    val options = listOf("Romantik", "Abenteuer", "Freundschaft", "Horror", "Intrige", "Humor", "Kreatur", "Mentor")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("🌍 ${c.name} teilen", "🌍 Share ${c.name}")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("Andere können die Figur dann übernehmen. Geteilt werden nur Name, Beschreibung, Wesenszüge, Charakterbogen und ein Vorlagen- oder KI-Porträt – nie eure Chats, eure Erinnerungen oder was die Figur über dich weiß.",
                    "Others can then adopt the character. Only name, description, traits, character sheet and a preset or AI portrait are shared – never your chats, memories or what the character knows about you."),
                    style = MaterialTheme.typography.bodySmall)
                if (c.portraitSource == "upload") Text(tr("Dein eigenes Foto wird nicht mitgeschickt.", "Your own photo is not sent."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(top = 4.dp))
                OutlinedTextField(author, { author = it.take(40) }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, label = { Text(tr("Dein Name in der Community", "Your community name")) })
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { t -> FilterChip(t in tags, { tags = if (t in tags) tags - t else (tags + t).take(4) }, label = { Text(label(t)) }) }
                }
                SwitchRow(tr("18+ (Flirt, Dunkles, Erotik angedeutet)", "18+ (flirting, dark themes, implied intimacy)"), mature) { mature = it }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { agreed = !agreed }) {
                    Checkbox(agreed, { agreed = it })
                    Text(tr("Alle Figuren sind erwachsen, es ist keine reale Person und ich habe die Rechte am Inhalt.",
                        "All characters are adults, it's not a real person and I own the content."), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button({ vm.shareCharacter(c, author.trim(), tags, mature) { onDismiss() } }, enabled = agreed && vm.busy == null, shapes = ButtonDefaults.shapes()) {
                Text(if (vm.busy != null) tr("Prüfe …", "Checking …") else tr("Teilen", "Share"))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("Abbrechen", "Cancel")) } },
    )
}

// ---------------------------------------------------------------------------------------------- browsing

@Composable
fun CommunityScreen(vm: AppViewModel, back: () -> Unit, openChat: (String) -> Unit) {
    var sort by remember { mutableStateOf("hot") }
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<VeltharApi.Card>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val mature = vm.data.settings.showMature && vm.profile.filters.fsk >= 18

    fun load(reset: Boolean) = scope.launch {
        loading = true; failed = null
        try {
            val p = VeltharApi.list(sort, query.trim(), if (reset) 0 else page + 1, mature)
            items = if (reset) p.items else items + p.items; page = p.page; total = p.total
        } catch (e: Exception) { failed = e.message }
        loading = false
    }
    LaunchedEffect(sort, mature) { load(true) }
    LaunchedEffect(query) { kotlinx.coroutines.delay(450); load(true) }

    Scaffolded(tr("Community", "Community"), back) { pad ->
        LazyVerticalGrid(GridCells.Adaptive(160.dp), Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                        leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text(tr("Suchen: Name, Vampir, Pirat …", "Search: name, vampire, pirate …")) })
                    ChoiceGroup(listOf("hot" to tr("🔥 Angesagt", "🔥 Hot"), "top" to tr("⭐ Beliebt", "⭐ Top"), "new" to tr("✨ Neu", "✨ New")), sort, { sort = it },
                        Modifier.padding(top = 8.dp))
                    if (vm.profile.filters.fsk >= 18) SwitchRow(tr("Auch 18+-Figuren zeigen", "Also show 18+ characters"), vm.data.settings.showMature) { v -> vm.updateSettings { it.copy(showMature = v) } }
                    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                    TextButton({ clipboard.getText()?.text?.let { t -> vm.importCharacter(t)?.let(openChat) } }) {
                        Icon(Icons.Default.ContentPaste, null); Spacer(Modifier.width(6.dp)); Text(tr("Kopierte Figur einfügen", "Paste a copied character"))
                    }
                }
            }
            if (failed != null) item(span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                    Text("📡", fontSize = 40.sp)
                    Text(failed!!, style = MaterialTheme.typography.bodyMedium)
                    TextButton({ load(true) }) { Text(tr("Nochmal", "Retry")) }
                }
            }
            if (!loading && failed == null && items.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(tr("Noch nichts gefunden. Teile deine eigene Figur: im Editor oben ⋮ → Teilen.", "Nothing here yet. Share your own: in the editor, ⋮ → Share."),
                    Modifier.padding(24.dp), style = MaterialTheme.typography.bodyMedium)
            }
            items(items, key = { it.id }) { card -> CommunityCard(card) { open = card.id } }
            if (loading) item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingIndicator() } }
            else if (items.size < total) item(span = { GridItemSpan(maxLineSpan) }) { TextButton({ load(false) }) { Text(tr("Mehr laden", "Load more")) } }
        }
    }
    open?.let { id -> CommunityDetail(vm, id, onDismiss = { open = null }, openChat = openChat) }
}

@Composable
private fun CommunityCard(c: VeltharApi.Card, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh)) {
        val img = if (c.hasPortrait) rememberRemotePortrait(c.id) else null
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(artBrush(visualSeed(c.id))), contentAlignment = Alignment.Center) {
            if (img != null) Image(img, c.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(c.emoji.ifBlank { c.name.take(1) }, fontSize = 44.sp)
            if (c.nsfw) Surface(Modifier.align(Alignment.TopEnd).padding(6.dp), shape = RoundedCornerShape(8.dp), color = cs.errorContainer) {
                Text("18+", Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
        Column(Modifier.padding(10.dp)) {
            Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(c.tagline, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
            Text("♥ ${c.likes}  ·  ⤓ ${c.downloads}  ·  ${c.author}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun CommunityDetail(vm: AppViewModel, id: String, onDismiss: () -> Unit, openChat: (String) -> Unit) {
    var full by remember { mutableStateOf<VeltharApi.Full?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var reporting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(id) { try { full = VeltharApi.get(id) } catch (e: Exception) { failed = e.message } }
    val owned = vm.profile.characters.firstOrNull { it.fromCommunity == id }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
            val f = full
            if (f == null) { if (failed != null) Text(failed!!) else LoadingIndicator(Modifier.align(Alignment.CenterHorizontally)); return@Column }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val img = if (f.hasPortrait) rememberRemotePortrait(f.id) else null
                Box(Modifier.size(96.dp).clip(RoundedCornerShape(28.dp)).background(artBrush(visualSeed(f.id))), contentAlignment = Alignment.Center) {
                    if (img != null) Image(img, f.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text(f.emoji.ifBlank { "✨" }, fontSize = 40.sp)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.name, style = MaterialTheme.typography.headlineSmall)
                    Text(tr("von ${f.author}", "by ${f.author}"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("♥ ${f.likes}  ·  ⤓ ${f.downloads}", style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(f.tagline, fontStyle = FontStyle.Italic, modifier = Modifier.padding(vertical = 10.dp))
            listOf("Kernkonzept", "Aussehen", "Sprechstil & Attitüde", "Marotten & Gesten", "Backstory").forEach { k ->
                f.categories[k]?.takeIf { it.isNotBlank() }?.let {
                    Text(label(k), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 6.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ if (owned != null) { onDismiss(); openChat(owned.id) } else vm.adoptCommunity(f) { cid -> onDismiss(); openChat(cid) } },
                    modifier = Modifier.weight(1f), shapes = ButtonDefaults.shapes()) { Text(if (owned != null) tr("Chat öffnen", "Open chat") else tr("Übernehmen", "Adopt")) }
                FilledTonalIconButton({ scope.launch { runCatching { VeltharApi.like(f.id) }.onSuccess { (n, liked) -> full = f.copy(likes = n, liked = liked); if (liked) vm.sfx(app.velthar.ai.Sfx.WARMER) } } },
                    enabled = !f.mine) { Icon(if (f.liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, tr("Gefällt mir", "Like")) }
                if (!f.mine) IconButton({ reporting = true }) { Icon(Icons.Default.Flag, tr("Melden", "Report")) }
            }
            if (f.mine) Text(tr("Das ist deine Figur. Entfernen kannst du sie im Editor.", "This is yours. Remove it in the editor."), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (reporting) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { reporting = false }, title = { Text(tr("Figur melden", "Report character")) },
            text = {
                Column {
                    listOf(tr("Wirkt minderjährig", "Seems underage"), tr("Reale Person", "Real person"), tr("Hass oder Gewaltaufruf", "Hate or incitement"), tr("Spam", "Spam"), tr("Sonstiges", "Other")).forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { reason = r }) { RadioButton(reason == r, { reason = r }); Text(r) }
                    }
                }
            },
            confirmButton = { TextButton({ scope.launch { runCatching { VeltharApi.report(id, reason) }; vm.celebrate("🚩", tr("Danke – wir sehen es uns an", "Thanks – we'll take a look")) }; reporting = false; onDismiss() }, enabled = reason.isNotBlank()) { Text(tr("Melden", "Report")) } },
            dismissButton = { TextButton({ reporting = false }) { Text(tr("Abbrechen", "Cancel")) } })
    }
}
