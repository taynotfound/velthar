package app.velthar.ui

import app.velthar.data.*

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import app.velthar.AppViewModel
import app.velthar.Screen

/** Text fades out as a carousel item gets squeezed, so cut-off words never show. */
private fun androidx.compose.material3.carousel.CarouselItemScope.carouselTextAlpha(): Float {
    val i = carouselItemDrawInfo
    if (i.maxSize <= i.minSize) return 1f
    return (((i.size - i.minSize) / (i.maxSize - i.minSize)) * 2.5f - 1.5f).coerceIn(0f, 1f)
}

@Composable
private fun TabHeader(title: String, subtitle: String, action: @Composable () -> Unit = {}) = ScreenHeader(title, subtitle) { action() }

// =================================================================== companions

@Composable
fun CompanionsScreen(vm: AppViewModel, go: (Screen) -> Unit, back: (() -> Unit)?) {
    var kind by remember { mutableStateOf<String?>(null) }
    val all = vm.profile.characters.filter { !it.isPlayer }
    val mine = all.filter { kind == null || it.kindOf == kind }
    // Starting cast first; companions you meet in stories follow (locked ones as a teaser).
    val templates = Templates.COMPANIONS.filter { kind == null || it.kind == kind }.sortedBy { it.locked && Templates.unlockKey(it.id) !in vm.profile.unlocks }
    var preview by remember { mutableStateOf<CompanionTemplate?>(null) }
    var newFire by remember { mutableStateOf(false) }
    val now = rememberNow()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            TabHeader(tr("Begleiter", "Companions"), if (all.isEmpty()) tr("Noch niemand an deiner Seite.", "No one at your side yet.") else tr("${all.size} an deiner Seite", "${all.size} at your side")) {
                FilledTonalIconButton({ go(Screen.Community) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.Public, tr("Community", "Community"))
                }
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ go(Screen.CompanionWizard()) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.PersonAdd, tr("Neuer Begleiter", "New companion"))
                }
            }
        }
        item {
            // Humans, pets, creatures: one row of chips filters both your companions and the templates.
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(kind == null, { kind = null }, label = { Text(tr("Alle", "All")) }, shape = MaterialTheme.shapes.medium)
                Kind.ALL.forEach { k ->
                    val n = all.count { it.kindOf == k }
                    FilterChip(kind == k, { kind = if (kind == k) null else k }, label = { Text(Kind.emoji(k) + " " + Kind.label(k) + if (n > 0) " $n" else "") }, shape = MaterialTheme.shapes.medium)
                }
            }
        }
        if (all.isNotEmpty()) item {
            var hearts by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = Gap.s), verticalAlignment = Alignment.CenterVertically) {
                FindPill(Modifier.weight(1f)) { go(Screen.Find) }; Spacer(Modifier.width(Gap.s))
                FilledTonalIconButton({ hearts = true }, Modifier.size(48.dp)) { Icon(Icons.Default.Favorite, tr("Was bringen die Herzen?", "What do the hearts do?"), Modifier.size(20.dp), tint = Heart.color) }
            }
            if (hearts) PipExplainDialog(PipTopic.HEARTS) { hearts = false }
        }
        if (all.isEmpty()) item {
            ElevatedCard(onClick = { go(Screen.CompanionWizard()) }, modifier = Modifier.fillMaxWidth().padding(20.dp), shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.fillMaxWidth().background(artBrush(1)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(80.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center) { Icon(Icons.Default.PersonAdd, null, Modifier.size(36.dp)) }
                    Text(tr("Erschaffe deinen ersten Begleiter", "Create your first companion"), style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(top = 12.dp))
                    Text(tr("Schritt für Schritt – oder nimm unten eine Vorlage.", "Step by step – or pick a template below."), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (mine.count { !it.dead } >= 2) item {
            // One row to swipe, so your people stay in sight: talk to several at once, play, ask around.
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton({ newFire = true }, shapes = ButtonDefaults.shapes()) { Text(tr("💬 Gruppenchat", "💬 Group chat")) }
                FilledTonalButton({ go(Screen.Games()) }, shapes = ButtonDefaults.shapes()) { Text(tr("🎲 Spielen", "🎲 Play")) }
                FilledTonalButton({ go(Screen.AskAll) }, shapes = ButtonDefaults.shapes()) { Text(tr("🙋 Rundfrage", "🙋 Ask around")) }
            }
        }
        if (kind == null && vm.profile.groups.isNotEmpty()) item { var more by remember { mutableStateOf(false) }; val rounds = vm.profile.groups.sortedByDescending { it.messages.lastOrNull()?.time ?: it.created }
            Column(Modifier.fillMaxWidth().padding(horizontal = Gap.page, vertical = Gap.xs), verticalArrangement = Arrangement.spacedBy(Gap.xs)) { Text(tr("Gruppenchats", "Group chats"), style = MaterialTheme.typography.titleSmall)
                (if (more) rounds else rounds.take(2)).forEach { g -> GroupRow(vm, g) { go(Screen.Group(g.id)) } }
                if (rounds.size > 2 && !more) TextButton({ more = true }) { Text(tr("Alle ${rounds.size} zeigen", "Show all ${rounds.size}")) } } }
        item { Spacer(Modifier.height(Gap.s)) }
        items(mine, key = { it.id }) { c -> CompanionRow(vm, c, now, { go(Screen.Chat(c.id)) }) { go(Screen.EditCharacter(c.id)) } }
        item {
            val hidden = Templates.COMPANIONS.count { it.locked && Templates.unlockKey(it.id) !in vm.profile.unlocks }
            SectionHeader(tr("Vorlagen", "Templates"), tr("Fertige Figuren aus Velthar – zählen nicht zum Limit", "Ready-made characters from Velthar – don't count toward the limit") +
                if (hidden > 0) tr(" · 🔒 $hidden triffst du in Storys oder als Gast in deiner Stadt", " · 🔒 $hidden you meet in stories or as guests in your town") else "")
            if (templates.isNotEmpty()) key(kind) { HorizontalMultiBrowseCarousel(
                state = rememberCarouselState { templates.size },
                preferredItemWidth = 180.dp, itemSpacing = 8.dp,
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier.fillMaxWidth().height(240.dp),
            ) { i ->
                val t = templates[i]
                val adopted = vm.profile.characters.any { it.fromTemplate == t.id }
                val locked = t.locked && Templates.unlockKey(t.id) !in vm.profile.unlocks
                Box(Modifier.fillMaxSize().maskClip(MaterialTheme.shapes.large).background(artBrush(visualSeed(t.id)))) {
                    // The portrait fills the card; a dark fade at the bottom keeps the name readable.
                    if (!locked) rememberStoredImage(app.velthar.ai.Portraits.forTemplate(t.id), 400)?.let { img ->
                        androidx.compose.foundation.Image(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            alignment = androidx.compose.ui.BiasAlignment(0f, -0.5f))
                        Box(Modifier.fillMaxSize().background(ImageScrim))
                    }
                    Card(onClick = { preview = t }, modifier = Modifier.fillMaxSize(), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface)) {
                        Column(Modifier.fillMaxSize().padding(16.dp).graphicsLayer { alpha = carouselTextAlpha() }) {
                            if (locked) Text("🔒", fontSize = 44.sp) else if (app.velthar.ai.Portraits.forTemplate(t.id) == null) Text(t.emoji, fontSize = 44.sp)
                            Spacer(Modifier.weight(1f))
                            Text(Kind.emoji(t.kind) + " " + Kind.one(t.kind) + (t.pet?.let { " · " + it.emoji } ?: ""), style = MaterialTheme.typography.labelMedium,
                                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f))
                            Text(if (locked) "???" else t.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, color = androidx.compose.ui.graphics.Color.White)
                            Text(if (locked) (if (t.guest) tr("Kommt eines Tages als Gast in deine Stadt", "Will visit your town one day") else tr("Triffst du in »${storyTitle(t.unlockStory)}«", "You'll meet them in \"${storyTitle(t.unlockStory)}\"")) else t.tagline,
                                style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f))
                            if (adopted) Text(tr("✓ an deiner Seite", "✓ at your side"), style = MaterialTheme.typography.labelMedium, color = Gilt)
                        }
                    }
                }
            } }
        }
    }
    // Taking someone along first asks how you know each other (skippable: then you're strangers).
    var origin by remember { mutableStateOf<CompanionTemplate?>(null) }
    origin?.let { t -> OriginDialog(t.name.callName(), vm.profile.filters.romance, { origin = null }) { rel, ori ->
        origin = null; val c = vm.adoptTemplate(t, rel, ori); go(Screen.Chat(c.id))
    } }
    preview?.let { t -> CompanionTemplateSheet(vm, t, onDismiss = { preview = null },
        onAdopt = { preview = null; val have = vm.profile.characters.firstOrNull { it.fromTemplate == t.id }
            if (have != null) go(Screen.Chat(have.id)) else origin = t },
        onCustomize = { preview = null; go(Screen.CompanionWizard(t.id)) }) }
    if (newFire) NewCampfireDialog(vm, onDismiss = { newFire = false }) { id -> newFire = false; go(Screen.Group(id)) }
}

/** Moods to browse scenarios by (German keys like the template tags; [label] translates). */
private val STORY_MOODS = listOf("Horror" to "👻", "Romantik" to "💞", "Humor" to "😂", "Mystery" to "🔍", "Abenteuer" to "🗺️", "Intrige" to "🎭", "Gemütlich" to "🍵", "Strategie" to "⚔️")
private val MOOD_ALIASES = mapOf("Romantik" to listOf("Flirt"), "Abenteuer" to listOf("Erkundung", "Survival"), "Strategie" to listOf("Krieg"), "Humor" to listOf("Humour", "Schwarzer Humor", "Dark humour"))
private fun storyMoodMatches(t: StoryTemplate, mood: String): Boolean {
    val keys = listOf(mood) + MOOD_ALIASES[mood].orEmpty()
    return (t.tags + t.genre).any { tag -> keys.any { tag.contains(it, true) } }
}

private fun storyTitle(id: String?) = Templates.STORIES.firstOrNull { it.id == id }?.title ?: "?"

/** World name without the "(eingebaut)" suffix the worlds list uses. */
internal fun worldName(vm: AppViewModel, id: String) = vm.worlds.firstOrNull { it.id == id }?.name?.substringBefore(" (")?.substringBefore(" –")?.trim() ?: id

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(Modifier.padding(start = Gap.page, end = Gap.page, top = Gap.xl, bottom = Gap.m)) {
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AffectionBar(value: Int) {
    val frac = ((value + 100) / 200f).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Default.Favorite, null, Modifier.size(12.dp), tint = Heart.color)
        Spacer(Modifier.width(6.dp))
        LinearProgressIndicator(progress = { frac }, modifier = Modifier.width(90.dp).height(4.dp), drawStopIndicator = {},
            color = Heart.color, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
    }
}

@Composable
private fun CompanionTemplateSheet(vm: AppViewModel, t: CompanionTemplate, onDismiss: () -> Unit, onAdopt: () -> Unit, onCustomize: () -> Unit) {
    val adopted = vm.profile.characters.any { it.fromTemplate == t.id }
    val locked = t.locked && Templates.unlockKey(t.id) !in vm.profile.unlocks
    if (locked) {
        // Not yet met: only a teaser, so meeting them in the story is still a surprise.
        ModalBottomSheet(onDismissRequest = onDismiss, shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🔒", fontSize = 64.sp)
                Text(Kind.emoji(t.kind) + " " + Kind.one(t.kind), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                Text(if (t.guest) tr("Jede Woche kommt jemand auf der Durchreise in deine Stadt. Sprich die Person an, bevor sie weiterzieht – dann bleibt sie.", "Every week somebody passes through your town. Speak to them before they move on – then they stay.")
                    else tr("Diese Figur triffst du in »${storyTitle(t.unlockStory)}«. Spiel ein paar Züge – dann schließt sie sich dir an." +
                    (if (t.kind == Kind.HUMAN) " Schreiben wird sie dir erst, wenn ihr euch näherkommt." else ""),
                    "You'll meet this one in \"${storyTitle(t.unlockStory)}\". Play a few turns – then they'll join you." +
                    (if (t.kind == Kind.HUMAN) " They'll only text you once you've grown closer." else "")),
                    style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                Text(tr("Hinweis: ${t.tagline}", "Hint: ${t.tagline}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
            }
        }
        return
    }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = MaterialTheme.shapes.extraLarge) {
        // Scrolls: long sheets used to squeeze the buttons into empty bars or push them off screen.
        Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PortraitAvatar(t.id, app.velthar.ai.Portraits.forTemplate(t.id), t.emoji, t.name, 120.dp)
            Text(t.name, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(top = 12.dp))
            Text(t.tagline, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                (traitWords(t.traits) + t.tags).distinct().forEach { AssistChip({}, label = { Text(label(it)) }, shape = MaterialTheme.shapes.medium) }
            }
            Text(Kind.emoji(t.kind) + " " + Kind.one(t.kind) + " – " + Kind.hint(t.kind), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            t.pet?.let { p ->
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.emoji, fontSize = 28.sp); Spacer(Modifier.width(10.dp))
                        Column {
                            Text(tr("Mit Haustier: ", "Comes with a pet: ") + p.name + " · " + p.species, style = MaterialTheme.typography.labelLarge)
                            Text(p.quirk, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (t.loves.isNotEmpty() || t.fears.isNotEmpty()) Text(
                listOfNotNull(t.loves.takeIf { it.isNotEmpty() }?.let { tr("Liebt: ", "Loves: ") + it.joinToString { l -> label(l) } },
                    t.fears.takeIf { it.isNotEmpty() }?.let { tr("Meidet: ", "Avoids: ") + it.joinToString { l -> label(l) } }).joinToString("  ·  "),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            listOf("Aussehen", "Sprechstil & Attitüde", "Humor & Running Gag", "Job", "Backstory").forEach { k ->
                t.categories[k]?.let {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(label(k), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onCustomize, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(tr("Anpassen", "Customize")) }
                Button(onAdopt, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(if (adopted) tr("Chat öffnen", "Open chat") else tr("Mitnehmen", "Take along"))
                }
            }
            if (!adopted) Text(tr("Du kannst beliebig viele Begleiter mitnehmen. In jeder Story wählst du, wer dabei ist.",
                "You can take along as many companions as you like. In each story you choose who comes."),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

// =================================================================== stories

@Composable
fun StoriesScreen(vm: AppViewModel, go: (Screen) -> Unit, back: (() -> Unit)?) {
    var preview by remember { mutableStateOf<StoryTemplate?>(null) }
    val mine = vm.profile.stories.sortedByDescending { it.lastPlayed }
    var wipe by remember { mutableStateOf<app.velthar.data.Story?>(null) }
    wipe?.let { s -> AlertDialog({ wipe = null }, title = { Text(tr("Geschichte löschen?", "Delete the story?")) }, text = { Text(tr("»${s.title}« verschwindet mit allem, was darin geschah.", "\"${s.title}\" disappears with everything that happened in it.")) },
        confirmButton = { TextButton({ vm.deleteStory(s.id); wipe = null }) { Text(tr("Löschen", "Delete"), color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton({ wipe = null }) { Text(tr("Abbrechen", "Cancel")) } }) }
    var mood by remember { mutableStateOf<String?>(null) }
    var world by remember { mutableStateOf<String?>(null) }
    val st = vm.data.settings
    var shared by remember { mutableStateOf<List<app.velthar.ai.Multiplayer.Room>>(emptyList()) }
    LaunchedEffect(st.mpToken) { if (st.mpToken.isNotBlank()) runCatching { shared = app.velthar.ai.Multiplayer.rooms().filter { it.adventure } } }
    // Filtered by mood; what fits the player's "I want to experience …" comes first.
    val wants = vm.profile.prefs.experiences
    val shelf = app.velthar.game.Grown.shelf(vm.profile)
    val shown = shelf.filter { t -> (mood == null || storyMoodMatches(t, mood!!)) && (world == null || t.worldId == world) }
        .sortedByDescending { t -> (t.tags + t.genre).count { it in wants } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            TabHeader(tr("Storys", "Stories"), tr("Wähle ein Abenteuer oder schreib dein eigenes.", "Pick an adventure or write your own."))
            // First of all: on with the one you are in the middle of.
            mine.filter { it.ending == null && it.messages.isNotEmpty() }.maxByOrNull { it.lastPlayed }?.let { s -> GoOn(vm, s, Modifier.padding(horizontal = Gap.page).padding(top = 12.dp)) { go(Screen.Play(s.id)) } }
            if (mine.any { it.messages.isNotEmpty() }) FindPill(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp)) { go(Screen.Find) }
            shared.take(3).forEach { r ->
                Box(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
                    RoomRow(r, unread = r.seq > (st.mpSeen[r.id] ?: 0) && r.last?.from != st.mpHandle, subtitle = tr("Gemeinsames Abenteuer · ", "Shared adventure · ") + r.members.joinToString { it.name }) { go(Screen.Room(r.id)) }
                }
            }
        }
        item {
            // Each card names its world, so it's clear which scenario plays in Velthar and which in Carmesin.
            val worldNames = shelf.map { t -> worldName(vm, t.worldId) }.distinct()
            SectionHeader(tr("Neue Abenteuer", "New adventures"), tr("${shelf.size} Szenarien in ${worldNames.size} Welten", "${shelf.size} scenarios in ${worldNames.size} worlds"))
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip({ go(Screen.StoryHub) }, label = { Text(tr("📚 Von Spielern", "📚 By players")) }, shape = MaterialTheme.shapes.medium)
                AssistChip({ go(Screen.Heist()) }, label = { Text(tr("🗝️ Der große Coup", "🗝️ The big job")) }, shape = MaterialTheme.shapes.medium)
                AssistChip({ go(Screen.Tell()) }, label = { Text(tr("🖋️ Du erzählst", "🖋️ You tell")) }, shape = MaterialTheme.shapes.medium)
                AssistChip({ preview = (shown.ifEmpty { shelf }).filter { t -> mine.none { it.title == t.title } }.ifEmpty { shelf }.random() }, label = { Text(tr("🎲 Überrasch mich", "🎲 Surprise me")) }, shape = MaterialTheme.shapes.medium)
                FilterChip(mood == null, { mood = null }, label = { Text(tr("Alle", "All")) }, shape = MaterialTheme.shapes.medium)
                STORY_MOODS.forEach { (k, emoji) ->
                    val n = shelf.count { storyMoodMatches(it, k) }
                    FilterChip(mood == k, { mood = if (mood == k) null else k }, label = { Text("$emoji ${label(k)} $n") }, shape = MaterialTheme.shapes.medium)
                }
            }
            // Which world: Velthar, Carmesin, a city today, after the fall, and the one-rule worlds.
            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(world == null, { world = null }, label = { Text(tr("🌍 Alle Welten", "🌍 All worlds")) }, shape = MaterialTheme.shapes.medium)
                shelf.map { it.worldId }.distinct().forEach { w ->
                    FilterChip(world == w, { world = if (world == w) null else w }, label = { Text(worldName(vm, w)) }, shape = MaterialTheme.shapes.medium)
                }
            }
            if (shown.isEmpty()) Text(tr("Keine Szenarien für diese Auswahl.", "No scenarios for this selection."), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            if (shown.isNotEmpty()) key(mood, world) { HorizontalMultiBrowseCarousel(
                state = rememberCarouselState { shown.size },
                preferredItemWidth = 230.dp, itemSpacing = 10.dp,
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier.fillMaxWidth().height(330.dp),
            ) { i ->
                val t = shown[i]
                // Each scenario is a book on the shelf: cloth cover, gilt frame, the title set in the middle.
                val v = remember(t.id) { viewOf(t) }
                BookCover(visualSeed(t.id), Modifier.fillMaxSize().maskClip(MaterialTheme.shapes.medium), onClick = { preview = t }, art = { CoverArt(v, 0.7f) }) {
                    Column(Modifier.fillMaxSize().graphicsLayer { alpha = carouselTextAlpha() }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t.genre.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.12.em), color = Gilt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.weight(1f))
                        Text(t.title, style = MaterialTheme.typography.headlineSmallEmphasized.copy(shadow = androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.8f), blurRadius = 14f)), color = OnImage, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Text(t.mood, style = StoryText.copy(fontSize = 13.sp, lineHeight = 18.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), color = OnImageDim,
                            maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = Gap.xs))
                        Text(t.hook, style = MaterialTheme.typography.bodySmall, color = OnImageDim, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = Gap.s))
                        Text(worldName(vm, t.worldId), style = MaterialTheme.typography.labelSmall, color = Gilt, modifier = Modifier.padding(top = Gap.s))
                    }
                }
            } }
        }
        // The adventures come first; the other ways in stand below them.
        item {
            // Stories with other players start in Velthar, the town of all players; the ones you're in stand on this shelf too.
            FilledTonalButton({ go(Screen.Together) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp).heightIn(min = 48.dp), shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Default.LocationCity, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text(tr("Mit anderen spielen", "Play with others"), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // Labelled buttons: the bare globe icon was too hard to find.
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f) 1 else 2) {
                FilledTonalButton({ go(Screen.World) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Public, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(tr("Welten & Dörfer", "Worlds & villages"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton({ go(Screen.NewStory) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Default.EditNote, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(tr("Eigene Story", "Own story"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item { SectionHeader(tr("Deine Storys", "Your stories"), if (mine.isEmpty()) tr("Noch keine – starte oben ein Abenteuer.", "None yet – start an adventure above.") else tr("Sie bleiben, bis du sie löschst.", "They stay until you delete them.")) }
        items(mine, key = { it.id }) { s ->
            val tpl = Templates.STORIES.firstOrNull { it.title == s.title }
            Surface(onClick = { go(Screen.Play(s.id)) }, modifier = Modifier.fillMaxWidth().padding(horizontal = Gap.page, vertical = Gap.xs),
                shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
                    SmallBook(tpl?.id ?: s.id, remember(s.state.location, s.state.time, s.state.weather) { viewOf(s) }, tpl?.emoji ?: if (app.velthar.game.Dreams.isDream(s)) "🌙" else "📖", 64.dp)
                    Spacer(Modifier.width(Gap.l))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        s.ending?.let { Text("❦ " + tr("Ende: ", "The end: ") + it.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        Text(listOf(s.genre, s.state.location).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val comps = s.companionIds.mapNotNull { vm.character(it) }
                        if (comps.isNotEmpty()) Box(Modifier.padding(top = Gap.xs)) { AvatarStack(comps, 26.dp, ring = MaterialTheme.colorScheme.surfaceContainerLow) }
                    }
                    IconButton({ wipe = s }) { Icon(Icons.Default.DeleteOutline, tr("Löschen", "Delete")) }
                }
            }
        }
    }
    preview?.let { t -> StoryTemplateSheet(vm, t, onDismiss = { preview = null }) { tpl, own, village ->
        preview = null
        go(Screen.Play(vm.startStoryFromTemplate(t, tpl, own, village)))
    } }
}

private fun moodEmoji(l: Willingness.Level) = when (l) { Willingness.Level.GLAD -> "😄"; Willingness.Level.HESITANT -> "😬"; Willingness.Level.REFUSES -> "🙅" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StoryTemplateSheet(vm: AppViewModel, t: StoryTemplate, onDismiss: () -> Unit, onStart: (List<String>, List<String>, Boolean) -> Unit) {
    var village by remember { mutableStateOf(t.village != null) }
    // Who comes along: the scenario's suggestions (pre-selected) plus every companion you already have.
    val own = vm.profile.characters.filter { !it.isPlayer && !it.dead }
    val suggested = t.companions.mapNotNull { Templates.companion(it) }.filter { tc -> own.none { it.fromTemplate == tc.id } }
    // Who wants to come: what they love or fear about this kind of story, and how well they know you.
    val tags = t.tags + t.genre
    val mood = own.associate { it.id to Willingness.of(it, tags, cast = it.fromTemplate in t.companions) }
    val tplMood = suggested.associate { it.id to Willingness.of(it.toCharacter(), tags, cast = true) }
    var pickedTpl by remember { mutableStateOf(suggested.map { it.id }.toSet()) }
    var pickedOwn by remember { mutableStateOf(own.filter { it.fromTemplate in t.companions && mood[it.id]?.level != Willingness.Level.REFUSES }.map { it.id }.toSet()) }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = MaterialTheme.shapes.extraLarge, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
      // The start button stays pinned below the scrolling details, so nobody has to hunt for it.
      Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
            // The place itself, and in it whoever you are taking along.
            val v = remember(t.id) { viewOf(t) }; val coming = own.filter { it.id in pickedOwn } + suggested.filter { it.id in pickedTpl }.map { it.toCharacter() }
            RoomScene(v.room, listOf(Figure("me", vm.myName, "", Figure.Kind.ME, character = vm.playerCharacter)) + coming.map { Figure(it.fromTemplate ?: it.id, shortName(it), "", Figure.Kind.COMPANION, character = it, pet = it.kindOf == app.velthar.data.Kind.PET) },
                Modifier.fillMaxWidth().height(180.dp), seed = v.seed, world = v.world, night = v.night, weather = v.weather)
            Text(t.title, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(top = 14.dp))
            Text("${label(t.genre)} · ${t.mood}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("🌍 " + worldName(vm, t.worldId), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(t.hook, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp))
            if (suggested.isNotEmpty() || own.isNotEmpty()) {
                Text(tr("Wer kommt mit?", "Who comes along?"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
                Text(tr("Antippen zum Mitnehmen oder Daheimlassen – so viele du willst.", "Tap to bring along or leave at home – as many as you like."),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    suggested.forEach { c ->
                        FilterChip(pickedTpl.contains(c.id), { pickedTpl = if (c.id in pickedTpl) pickedTpl - c.id else pickedTpl + c.id },
                            label = { Text(c.name.callName() + " " + moodEmoji(tplMood.getValue(c.id).level)) }, leadingIcon = { Avatar(c.id, c.emoji, c.name, 24.dp) }, shape = MaterialTheme.shapes.medium)
                    }
                    own.forEach { c ->
                        val m = mood.getValue(c.id)
                        FilterChip(pickedOwn.contains(c.id), { pickedOwn = if (c.id in pickedOwn) pickedOwn - c.id else pickedOwn + c.id },
                            enabled = m.level != Willingness.Level.REFUSES,
                            label = { Text(c.name.callName() + " " + moodEmoji(m.level)) }, leadingIcon = { CharacterAvatar(c, 24.dp) }, shape = MaterialTheme.shapes.medium)
                    }
                }
                // Why: one line per companion that isn't simply keen (refusals are jokes, not guilt trips).
                val notes = (suggested.map { tplMood.getValue(it.id) } + own.map { mood.getValue(it.id) })
                notes.filter { it.level != Willingness.Level.GLAD || it.tag != null }.take(6).forEach { m ->
                    Text(moodEmoji(m.level) + " " + m.reason, style = MaterialTheme.typography.labelMedium,
                        color = if (m.level == Willingness.Level.REFUSES) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
            PlayModeChoice(vm, Modifier.padding(top = 16.dp))
            if (t.village != null) SwitchRow(tr("Passendes Dorf erzeugen (feste Einwohner, Händler, Quests)", "Generate a matching village (fixed residents, merchants, quests)"), village) { village = it }
            if (!vm.anyProviderReady) Text(tr("Hinweis: Noch keine KI eingerichtet – die erste Szene startet, sobald eine KI verfügbar ist.", "Note: no AI set up yet – the first scene starts as soon as an AI is available."),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }
            Button({ onStart(pickedTpl.toList(), pickedOwn.filter { mood[it]?.level != Willingness.Level.REFUSES }, village) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 56.dp)) {
                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp))
                Text(tr("Abenteuer starten", "Start adventure"), style = MaterialTheme.typography.titleMediumEmphasized)
            }
      }
    }
}

/** One companion: their portrait as a window strip, where they are right now, the last line, the heart. */
/** A round of several: who sits in it, and what was said last. */
@Composable
private fun GroupRow(vm: AppViewModel, g: app.velthar.data.GroupChat, open: () -> Unit) { val cs = MaterialTheme.colorScheme; val last = g.messages.lastOrNull { it.role != "image" && it.text.isNotBlank() }
    Surface(open, Modifier.fillMaxWidth().heightIn(min = 64.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) { Row(Modifier.padding(horizontal = Gap.m, vertical = Gap.s), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) { g.memberIds.mapNotNull(vm::character).take(4).forEach { CharacterAvatar(it, 40.dp) } }; Spacer(Modifier.width(Gap.m))
        Column(Modifier.weight(1f)) { Text(g.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(last?.let { (if (it.role == "user") tr("Du", "You") else it.speaker.orEmpty().callName()) + ": " + it.text.replace("*", "").replace("\n", " ") } ?: tr("Noch hat niemand etwas gesagt", "Nobody has said anything yet"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } } } }

@Composable
private fun CompanionRow(vm: AppViewModel, c: Character, now: Long, onOpen: () -> Unit, onEdit: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val chat = vm.chatFor(c.id)
    val spot = remember(now, c) { if (c.dead) null else vm.spotOf(c, now) }; val big = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(horizontal = Gap.page, vertical = Gap.xs), shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, if (c.isPartner) Heart.color.copy(alpha = 0.5f) else cs.outlineVariant)) {
        // Fixed height: the portrait's own aspect would otherwise stretch the row.
        Row(Modifier.height(if (big) 168.dp else 116.dp)) {
            PortraitFill(c, Modifier.width(88.dp).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = Gap.l, top = Gap.m, bottom = Gap.m), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    c.petOf?.let { Text(" " + it.emoji, style = MaterialTheme.typography.titleSmall) }
                    if (!c.canDm) Text(" 🌫️", style = MaterialTheme.typography.titleSmall)
                    if (c.isPartner) Icon(Icons.Default.Favorite, "Partner", Modifier.padding(start = 6.dp).size(16.dp), tint = Heart.color)
                    if (c.dead) Text("  ✝", style = MaterialTheme.typography.titleMedium)
                }
                // Where they are now – the same live line as on the start page and the map.
                spot?.let { sp -> Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(sp.line(), style = MaterialTheme.typography.labelMedium, color = cs.tertiary, maxLines = if (big) 2 else 1, overflow = TextOverflow.Ellipsis)
                } }
                Text(chat.messages.lastOrNull()?.text?.replace("*", "") ?: if (!c.canDm) tr("Kennt dich noch kaum – nimm ${c.name.callName()} auf Abenteuer mit", "Barely knows you – take ${c.name.callName()} on adventures") else c.tagline,
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                AffectionBar(c.affection)
            }
            IconButton(onEdit, Modifier.align(Alignment.CenterVertically)) { Icon(Icons.Default.Edit, tr("Bearbeiten", "Edit")) }
        }
    }
}
