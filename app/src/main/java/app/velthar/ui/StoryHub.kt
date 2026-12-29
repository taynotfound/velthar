package app.velthar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.VeltharApi
import app.velthar.data.*
import app.velthar.game.Hub
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/** Adventures other players made up. [preset]: for the pictures in the tests, instead of asking the server. */
@Composable
fun StoryHubScreen(vm: AppViewModel, play: (String) -> Unit, back: () -> Unit, preset: List<VeltharApi.Tale>? = null) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val scope = rememberCoroutineScope(); val mature = vm.data.settings.showMature && vm.profile.filters.fsk >= 18
    var sort by remember { mutableStateOf("hot") }
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf(preset.orEmpty()) }
    var total by remember { mutableIntStateOf(preset?.size ?: 0) }
    var page by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(preset == null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<String?>(null) }
    fun load(reset: Boolean) = scope.launch { if (preset != null) return@launch; loading = true; failed = null
        try { val p = VeltharApi.tales(sort, query.trim(), if (reset) 0 else page + 1, mature); items = if (reset) p.items else (items + p.items).distinctBy { it.id }; page = p.page; total = p.total } catch (e: Exception) { failed = e.message }
        loading = false }
    LaunchedEffect(sort, mature, query) { if (query.isNotEmpty()) kotlinx.coroutines.delay(450); load(true) }
    Scaffolded(tr("Story-Hub", "Story hub"), back) { pad -> LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(horizontal = Gap.page, vertical = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        item { Column(verticalArrangement = Arrangement.spacedBy(Gap.s)) { Text(tr("Von Spielern erfunden. Du bekommst den Anfang und spielst deine eigene Fassung.", "Made up by players. You get the opening and play your own version."), style = type.bodyMedium, color = cs.onSurfaceVariant)
            OutlinedTextField(query, { query = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.extraLarge, leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text(tr("Suchen: Turm, Horror, Gasthaus …", "Search: tower, horror, inn …")) })
            ChoiceGroup(listOf("hot" to tr("🔥 Angesagt", "🔥 Hot"), "top" to tr("⭐ Beliebt", "⭐ Top"), "new" to tr("✨ Neu", "✨ New")), sort, { sort = it }) } }
        if (failed != null) item { Column(Modifier.fillMaxWidth().padding(Gap.l), horizontalAlignment = Alignment.CenterHorizontally) { Text(failed!!, style = type.bodyMedium); TextButton({ load(true) }) { Text(tr("Nochmal", "Retry")) } } }
        if (!loading && failed == null && items.isEmpty()) item { Text(tr("Hier ist noch Platz. Schreib dein eigenes Abenteuer, spiel es ein Stück und wähle im Menü ⋮ der Geschichte „Teilen & freigeben“.", "There is room here. Write your own adventure, play a bit of it and pick \"Share & release\" in the story's ⋮ menu."), Modifier.padding(vertical = Gap.l), style = type.bodyLarge) }
        items(items, key = { it.id }) { t -> TaleCardIn(t) { open = t.id } }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(Gap.l), contentAlignment = Alignment.Center) { LoadingIndicator() } } else if (items.size < total) item { TextButton({ load(false) }) { Text(tr("Mehr laden", "Load more")) } } } }
    open?.let { id -> TaleSheet(vm, id, { open = null }) { open = null; play(vm.playTale(it)) } } }

@Composable
private fun TaleCardIn(t: VeltharApi.Tale, onClick: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    Card(onClick, Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh)) { Column(Modifier.padding(Gap.l), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(t.title, style = type.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text((listOf(t.genre) + t.tags).filter { it.isNotBlank() }.distinct().take(4).joinToString(" · ") { label(it) } + if (t.nsfw) " · 18+" else "", style = type.labelMedium, color = cs.primary)
        Text(t.hook, style = type.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (t.made.isNotEmpty()) Text(tr("Daraus entstanden: ", "Made from it: ") + t.made.mapNotNull { m -> Hub.KINDS.firstOrNull { it.first == m.kind }?.let { "${it.second} ${tr(it.third.first, it.third.second)}" } }.joinToString(), style = type.labelLarge, color = cs.tertiary)
        Text(tr("von ${t.author} · ♥ ${t.likes} · ${t.plays}× gespielt", "by ${t.author} · ♥ ${t.likes} · played ${t.plays}×"), style = type.labelMedium, color = cs.onSurfaceVariant) } } }

@Composable
private fun TaleSheet(vm: AppViewModel, id: String, onDismiss: () -> Unit, play: (VeltharApi.Tale) -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val scope = rememberCoroutineScope(); val clip = LocalClipboardManager.current; val web = LocalUriHandler.current
    var t by remember { mutableStateOf<VeltharApi.Tale?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var end by remember { mutableStateOf(false) }
    var flag by remember { mutableStateOf(false) }
    LaunchedEffect(id) { try { t = VeltharApi.tale(id) } catch (e: Exception) { failed = e.message } }
    ModalBottomSheet(onDismiss) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(Gap.m)) { val x = t
        if (x == null) { if (failed != null) Text(failed!!) else LoadingIndicator(Modifier.align(Alignment.CenterHorizontally)); return@Column }
        Text(x.title, style = type.headlineSmall); Text(x.hook, style = type.bodyLarge, fontStyle = FontStyle.Italic)
        Row(horizontalArrangement = Arrangement.spacedBy(Gap.s), verticalAlignment = Alignment.CenterVertically) { Button({ play(x) }, Modifier.weight(1f)) { Text(tr("Selbst spielen", "Play it yourself")) }
            if (!x.mine) { FilledTonalIconButton({ scope.launch { runCatching { VeltharApi.taleDo(x.id, "like") }.onSuccess { o -> t = x.copy(liked = !x.liked, likes = (o["likes"] as? JsonPrimitive)?.content?.toIntOrNull() ?: x.likes) } } }) { Icon(if (x.liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, tr("Gefällt mir", "Like")) }
                IconButton({ flag = !flag }) { Icon(Icons.Default.Flag, tr("Melden", "Report")) } } }
        if (flag) FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { listOf(tr("Wirkt minderjährig", "Seems underage"), tr("Reale Person", "Real person"), tr("Hass", "Hate"), tr("Zu explizit", "Too explicit"), tr("Abgeschrieben", "Copied from elsewhere"), tr("Sonstiges", "Other")).forEach { r -> AssistChip({ scope.launch { runCatching { VeltharApi.taleDo(x.id, "report", buildJsonObject { put("reason", JsonPrimitive(r)) }) }; vm.celebrate("🚩", tr("Danke, wir sehen es uns an", "Thanks, we'll take a look")) }; onDismiss() }, label = { Text(r) }) } }
        x.made.forEach { m -> Hub.KINDS.firstOrNull { it.first == m.kind }?.let { k -> if (m.url.startsWith("https://")) FilledTonalButton({ runCatching { web.openUri(m.url) } }, Modifier.fillMaxWidth()) { Text("${k.second} " + tr("${k.third.first} dazu ansehen", "See the ${k.third.second.lowercase()}")) } } }
        TextButton({ end = !end }) { Text(if (end) tr("Ende wieder verbergen", "Hide the ending again") else tr("Was dort geschah (verrät das Ende)", "What happened there (spoils the ending)")) }
        if (end) Text(x.summary, style = type.bodyMedium)
        if (x.prompts.isNotEmpty()) { Text(tr("Mach etwas daraus", "Make something of it"), style = type.titleMedium); Text(tr("Kopiert eine fertige Anweisung für eine KI deiner Wahl.", "Copies a ready-made prompt for an AI of your choice."), style = type.bodySmall, color = cs.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Hub.KINDS.forEach { (k, e, n) -> x.prompts[k]?.let { p -> AssistChip({ clip.setText(AnnotatedString(p)); vm.celebrate(e, tr("Kopiert: ${n.first}", "Copied: ${n.second}")) }, label = { Text("$e ${tr(n.first, n.second)}") }) } } } } } } }

/** What goes out of a self-made adventure, and to whom. Nothing is sent before the button is pressed, and only what stands here. */
@Composable
fun ShareTaleScreen(vm: AppViewModel, id: String, back: () -> Unit) { val s = vm.story(id); if (s == null) { LaunchedEffect(Unit) { back() }; return }
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val out = s.shared
    var title by rememberSaveable { mutableStateOf(s.title) }
    var hook by rememberSaveable { mutableStateOf(Hub.nameless(s.hook, vm.playerName?.callName())) }
    var sum by rememberSaveable { mutableStateOf(Hub.first(s, vm.playerName?.callName())) }
    var author by rememberSaveable { mutableStateOf(vm.data.settings.communityName) }
    var listed by rememberSaveable { mutableStateOf(out?.listed ?: true) }
    var release by rememberSaveable { mutableStateOf(out?.release ?: false) }
    var mature by rememberSaveable { mutableStateOf(false) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    Scaffolded(tr("Teilen & freigeben", "Share & release"), back) { pad -> Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Surface(shape = RoundedCornerShape(22.dp), color = cs.surfaceContainerHigh) { Column(Modifier.padding(horizontal = Gap.l, vertical = Gap.s)) {
            SwitchRow(tr("Im Story-Hub zeigen: Andere können sie lesen und ihre eigene Fassung spielen", "Show it in the story hub: others can read it and play their own version"), listed) { listed = it; if (out != null) vm.consentTale(id, it, release) }
            SwitchRow(tr("Für das Velthar-Team freigeben: Wir dürfen daraus Lieder, Filme, Comics oder Romane machen und veröffentlichen", "Release it to the Velthar team: we may make songs, films, comics or novels from it and publish them"), release) { release = it; if (out != null) vm.consentTale(id, listed, it) } } }
        if (out != null) { Text(if (out.pending) tr("Angekommen und wird noch angesehen. Beide Schalter gelten sofort. Schaltest du beide aus, wird die Geschichte vom Server gelöscht.", "It arrived and is still being looked at. Both switches work at once. Turn both off and the story is deleted from the server.") else tr("Beide Schalter gelten sofort. Schaltest du beide aus, wird die Geschichte vom Server gelöscht. Was das Team schon veröffentlicht hat, bleibt bestehen.", "Both switches work at once. Turn both off and the story is deleted from the server. What the team has already published stays."), style = type.bodyMedium, color = cs.onSurfaceVariant); return@Column }
        Text(tr("Nur das hier wird verschickt, nie die gespielten Seiten. Ändere, was du willst.", "Only this is sent, never the pages you played. Change whatever you like."), style = type.bodyMedium, color = cs.onSurfaceVariant)
        OutlinedTextField(title, { title = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Titel", "Title")) })
        OutlinedTextField(hook, { hook = it.take(900) }, Modifier.fillMaxWidth(), minLines = 3, label = { Text(tr("So fängt es an", "How it begins")) })
        OutlinedTextField(sum, { sum = it.take(1600) }, Modifier.fillMaxWidth(), minLines = 5, label = { Text(tr("Was geschah", "What happened")) }, supportingText = { if (sum.trim().length < 40) Text(tr("Ein paar Sätze braucht es", "It needs a few sentences")) })
        FilledTonalButton({ vm.tellForHub(id) { sum = it } }, enabled = !vm.telling) { Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(Gap.s)); Text(if (vm.telling) tr("Schreibt …", "Writing …") else tr("Für mich zusammenfassen", "Sum it up for me")) }
        OutlinedTextField(author, { author = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Name dazu (leer = Anonym)", "Name with it (empty = anonymous)")) })
        if (vm.profile.filters.fsk >= 18) SwitchRow(tr("Nur für Erwachsene (Splatter, Dunkles). Explizite Szenen gehören nicht in den Hub.", "Adults only (splatter, dark themes). Explicit scenes don't belong in the hub."), mature) { mature = it }
        Row(Modifier.fillMaxWidth().clickable { agreed = !agreed }, verticalAlignment = Alignment.CenterVertically) { Checkbox(agreed, { agreed = it }); Text(tr("Die Geschichte ist von mir, niemand darin ist echt oder minderjährig in Gefahr, und es stehen keine privaten Dinge drin.", "The story is mine, nobody in it is real or a minor in danger, and there is nothing private in it."), style = type.bodySmall) }
        Button({ vm.shareTale(id, title.trim(), hook.trim(), sum.trim(), author.trim(), mature, listed, release, back) }, Modifier.fillMaxWidth(), enabled = agreed && (listed || release) && vm.busy == null && title.trim().length >= 2 && hook.trim().length >= 20 && sum.trim().length >= 40) { Text(vm.busy ?: if (listed) tr("Teilen", "Share") else tr("Freigeben", "Release")) }
        Spacer(Modifier.height(Gap.xl)) } } }
