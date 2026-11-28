package app.velthar.ui

import app.velthar.data.label
import app.velthar.data.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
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
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.CompanionTemplate
import app.velthar.data.StoryTemplate
import app.velthar.data.Templates

/** Text fades out as a carousel item gets squeezed, so cut-off words never show. */
private fun androidx.compose.material3.carousel.CarouselItemScope.carouselTextAlpha(): Float {
    val i = carouselItemDrawInfo
    if (i.maxSize <= i.minSize) return 1f
    return (((i.size - i.minSize) / (i.maxSize - i.minSize)) * 2.5f - 1.5f).coerceIn(0f, 1f)
}

@Composable
private fun TabHeader(title: String, subtitle: String, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displaySmallEmphasized)
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        action()
    }
}

// =================================================================== companions

@Composable
fun CompanionsScreen(vm: AppViewModel, go: (Screen) -> Unit, back: (() -> Unit)?) {
    val mine = vm.profile.characters.filter { !it.isPlayer }
    var preview by remember { mutableStateOf<CompanionTemplate?>(null) }
    var newFire by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            TabHeader(tr("Begleiter", "Companions"), if (mine.isEmpty()) tr("Noch niemand an deiner Seite.", "No one at your side yet.") else tr("${mine.size} an deiner Seite", "${mine.size} at your side")) {
                FilledTonalIconButton({ go(Screen.Community) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.Public, tr("Community", "Community"))
                }
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ go(Screen.CompanionWizard()) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.PersonAdd, tr("Neuer Begleiter", "New companion"))
                }
            }
        }
        if (mine.isEmpty()) item {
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
            // Campfires: the group chats, plus a button to light a new one.
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                vm.profile.groups.forEach { g ->
                    AssistChip({ go(Screen.Group(g.id)) }, label = { Text("🔥 " + g.title, maxLines = 1) })
                }
                FilledTonalButton({ newFire = true }, shapes = ButtonDefaults.shapes()) { Text(tr("🔥 Lagerfeuer", "🔥 Campfire")) }
            }
        }
        items(mine, key = { it.id }) { c ->
            val chat = vm.chatFor(c.id)
            Card(onClick = { go(Screen.Chat(c.id)) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
                shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    CharacterAvatar(c, 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
                            if (c.isPartner) Icon(Icons.Default.Favorite, "Partner", Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                            if (c.dead) Text("  ✝", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(chat.messages.lastOrNull()?.text?.replace("*", "") ?: c.tagline, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        AffectionBar(c.affection)
                    }
                    IconButton({ go(Screen.EditCharacter(c.id)) }) { Icon(Icons.Default.Edit, tr("Bearbeiten", "Edit")) }
                }
            }
        }
        item {
            SectionHeader(tr("Vorlagen", "Templates"), tr("Fertige Figuren aus Velthar – zählen nicht zum Limit", "Ready-made characters from Velthar – don't count toward the limit"))
            HorizontalMultiBrowseCarousel(
                state = rememberCarouselState { Templates.COMPANIONS.size },
                preferredItemWidth = 180.dp, itemSpacing = 8.dp,
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier.fillMaxWidth().height(240.dp),
            ) { i ->
                val t = Templates.COMPANIONS[i]
                val adopted = vm.profile.characters.any { it.fromTemplate == t.id }
                Box(Modifier.fillMaxSize().maskClip(MaterialTheme.shapes.extraLarge).background(artBrush(visualSeed(t.id)))
                    .then(Modifier.padding(0.dp))) {
                    // The portrait fills the card; a dark fade at the bottom keeps the name readable.
                    rememberStoredImage(app.velthar.ai.Portraits.forTemplate(t.id), 400)?.let { img ->
                        androidx.compose.foundation.Image(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                            0.35f to androidx.compose.ui.graphics.Color.Transparent, 1f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.85f))))
                    }
                    Card(onClick = { preview = t }, modifier = Modifier.fillMaxSize(), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface)) {
                        Column(Modifier.fillMaxSize().padding(16.dp).graphicsLayer { alpha = carouselTextAlpha() }) {
                            if (app.velthar.ai.Portraits.forTemplate(t.id) == null) Text(t.emoji, fontSize = 44.sp)
                            Spacer(Modifier.weight(1f))
                            Text(t.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, color = androidx.compose.ui.graphics.Color.White)
                            Text(t.tagline, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f))
                            if (adopted) Text(tr("✓ an deiner Seite", "✓ at your side"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
    preview?.let { t -> CompanionTemplateSheet(vm, t, onDismiss = { preview = null },
        onAdopt = { preview = null; val c = vm.adoptTemplate(t); go(Screen.Chat(c.id)) },
        onCustomize = { preview = null; go(Screen.CompanionWizard(t.id)) }) }
    if (newFire) NewCampfireDialog(vm, { newFire = false }) { id -> newFire = false; go(Screen.Group(id)) }
}

/** World name without the "(eingebaut)" suffix the worlds list uses. */
private fun worldName(vm: AppViewModel, id: String) = vm.worlds.firstOrNull { it.id == id }?.name?.substringBefore(" (")?.substringBefore(" –")?.trim() ?: id

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp)) {
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.primary)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AffectionBar(value: Int) {
    val frac = ((value + 100) / 200f).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Icon(Icons.Default.Favorite, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.width(6.dp))
        LinearProgressIndicator(progress = { frac }, modifier = Modifier.width(90.dp).height(4.dp),
            color = MaterialTheme.colorScheme.tertiary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
    }
}

@Composable
private fun CompanionTemplateSheet(vm: AppViewModel, t: CompanionTemplate, onDismiss: () -> Unit, onAdopt: () -> Unit, onCustomize: () -> Unit) {
    val adopted = vm.profile.characters.any { it.fromTemplate == t.id }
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
            listOf("Aussehen", "Sprechstil & Attitüde", "Job", "Backstory").forEach { k ->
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            TabHeader(tr("Storys", "Stories"), tr("Wähle ein Abenteuer oder schreib dein eigenes.", "Pick an adventure or write your own."))
            // Labelled buttons: the bare globe icon was too hard to find.
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        item {
            // Each card names its world, so it's clear which scenario plays in Velthar and which in Carmesin.
            val worldNames = Templates.STORIES.map { t -> worldName(vm, t.worldId) }.distinct()
            SectionHeader(tr("Neue Abenteuer", "New adventures"), tr("${Templates.STORIES.size} Szenarien in ${worldNames.joinToString(" und ")}", "${Templates.STORIES.size} scenarios in ${worldNames.joinToString(" and ")}"))
            HorizontalMultiBrowseCarousel(
                state = rememberCarouselState { Templates.STORIES.size },
                preferredItemWidth = 260.dp, itemSpacing = 8.dp,
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier.fillMaxWidth().height(300.dp),
            ) { i ->
                val t = Templates.STORIES[i]
                Box(Modifier.fillMaxSize().maskClip(MaterialTheme.shapes.extraLarge).background(artBrush(visualSeed(t.id)))) {
                    Card(onClick = { preview = t }, modifier = Modifier.fillMaxSize(), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface)) {
                        Column(Modifier.fillMaxSize().padding(18.dp).graphicsLayer { alpha = carouselTextAlpha() }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(t.emoji, fontSize = 48.sp)
                                Spacer(Modifier.weight(1f))
                                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)) {
                                    Text(t.genre, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Text(t.title, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 2)
                            Text(t.mood, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text("🌍 " + worldName(vm, t.worldId), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(t.hook, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        item { SectionHeader(tr("Deine Storys", "Your stories"), if (mine.isEmpty()) tr("Noch keine – starte oben ein Abenteuer.", "None yet – start an adventure above.") else tr("Nicht gespielte eigene Storys löschen sich nach 4 Monaten.", "Your own stories delete themselves after 4 months without play.")) }
        items(mine, key = { it.id }) { s ->
            val tpl = Templates.STORIES.firstOrNull { it.title == s.title }
            Card(onClick = { go(Screen.Play(s.id)) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
                shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(s.id, tpl?.emoji ?: "📖", s.title, 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
                        Text(listOf(s.genre, s.state.location).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        val comps = s.companionIds.mapNotNull { vm.character(it) }
                        if (comps.isNotEmpty()) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                            comps.take(4).forEach { CharacterAvatar(it, 24.dp) }
                        }
                    }
                    IconButton({ vm.deleteStory(s.id) }) { Icon(Icons.Default.DeleteOutline, tr("Löschen", "Delete")) }
                }
            }
        }
    }
    preview?.let { t -> StoryTemplateSheet(vm, t, onDismiss = { preview = null }) { tpl, own, village ->
        preview = null
        go(Screen.Play(vm.startStoryFromTemplate(t, tpl, own, village)))
    } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryTemplateSheet(vm: AppViewModel, t: StoryTemplate, onDismiss: () -> Unit, onStart: (List<String>, List<String>, Boolean) -> Unit) {
    var village by remember { mutableStateOf(t.village != null) }
    // Who comes along: the scenario's suggestions (pre-selected) plus every companion you already have.
    val own = vm.profile.characters.filter { !it.isPlayer && !it.dead }
    val suggested = t.companions.mapNotNull { Templates.companion(it) }.filter { tc -> own.none { it.fromTemplate == tc.id } }
    var pickedTpl by remember { mutableStateOf(suggested.map { it.id }.toSet()) }
    var pickedOwn by remember { mutableStateOf(own.filter { it.fromTemplate in t.companions }.map { it.id }.toSet()) }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(140.dp).clip(MaterialTheme.shapes.extraLarge).background(artBrush(visualSeed(t.id))),
                contentAlignment = Alignment.Center) { Text(t.emoji, fontSize = 64.sp) }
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
                            label = { Text(c.name.substringBefore(' ')) }, leadingIcon = { Avatar(c.id, c.emoji, c.name, 24.dp) }, shape = MaterialTheme.shapes.medium)
                    }
                    own.forEach { c ->
                        FilterChip(pickedOwn.contains(c.id), { pickedOwn = if (c.id in pickedOwn) pickedOwn - c.id else pickedOwn + c.id },
                            label = { Text(c.name.substringBefore(' ')) }, leadingIcon = { CharacterAvatar(c, 24.dp) }, shape = MaterialTheme.shapes.medium)
                    }
                }
            }
            if (t.village != null) SwitchRow(tr("Passendes Dorf erzeugen (feste Einwohner, Händler, Quests)", "Generate a matching village (fixed residents, merchants, quests)"), village) { village = it }
            if (!vm.anyProviderReady) Text(tr("Hinweis: Noch keine KI eingerichtet – die erste Szene startet, sobald eine KI verfügbar ist.", "Note: no AI set up yet – the first scene starts as soon as an AI is available."),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            Button({ onStart(pickedTpl.toList(), pickedOwn.toList(), village) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 56.dp)) {
                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp))
                Text(tr("Abenteuer starten", "Start adventure"), style = MaterialTheme.typography.titleMediumEmphasized)
            }
        }
    }
}
