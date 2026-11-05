package app.velthar.ui

import androidx.compose.foundation.background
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            TabHeader("Begleiter", if (mine.isEmpty()) "Noch niemand an deiner Seite." else "${mine.size} an deiner Seite") {
                FilledIconButton({ go(Screen.CompanionWizard()) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.PersonAdd, "Neuer Begleiter")
                }
            }
        }
        if (mine.isEmpty()) item {
            ElevatedCard(onClick = { go(Screen.CompanionWizard()) }, modifier = Modifier.fillMaxWidth().padding(20.dp), shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.fillMaxWidth().background(artBrush(1)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(80.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center) { Icon(Icons.Default.PersonAdd, null, Modifier.size(36.dp)) }
                    Text("Erschaffe deinen ersten Begleiter", style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(top = 12.dp))
                    Text("Schritt für Schritt – oder nimm unten eine Vorlage.", style = MaterialTheme.typography.bodyMedium)
                }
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
                    IconButton({ go(Screen.EditCharacter(c.id)) }) { Icon(Icons.Default.Edit, "Bearbeiten") }
                }
            }
        }
        item {
            SectionHeader("Vorlagen", "Fertige Figuren aus Velthar – zählen nicht zum Limit")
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
                    Card(onClick = { preview = t }, modifier = Modifier.fillMaxSize(), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)) {
                        Column(Modifier.fillMaxSize().padding(16.dp).graphicsLayer { alpha = carouselTextAlpha() }) {
                            Text(t.emoji, fontSize = 44.sp)
                            Spacer(Modifier.weight(1f))
                            Text(t.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2)
                            Text(t.tagline, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            if (adopted) Text("✓ an deiner Seite", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
    preview?.let { t -> CompanionTemplateSheet(vm, t, onDismiss = { preview = null },
        onAdopt = { preview = null; val c = vm.adoptTemplate(t); go(Screen.Chat(c.id)) },
        onCustomize = { preview = null; go(Screen.CompanionWizard(t.id)) }) }
}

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
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(t.id, t.emoji, t.name, 96.dp)
            Text(t.name, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(top = 12.dp))
            Text(t.tagline, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                (traitWords(t.traits) + t.tags).distinct().forEach { AssistChip({}, label = { Text(it) }, shape = MaterialTheme.shapes.medium) }
            }
            listOf("Aussehen", "Sprechstil & Attitüde", "Job", "Backstory").forEach { k ->
                t.categories[k]?.let {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(k, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onCustomize, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Anpassen") }
                Button(onAdopt, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(if (adopted) "Chat öffnen" else "Mitnehmen")
                }
            }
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
            TabHeader("Storys", "Wähle ein Abenteuer oder schreib dein eigenes.") {
                FilledTonalIconButton({ go(Screen.NewStory) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.EditNote, "Eigenes Szenario")
                }
            }
        }
        item {
            SectionHeader("Neue Abenteuer", "${Templates.STORIES.size} Szenarien in Velthar")
            HorizontalMultiBrowseCarousel(
                state = rememberCarouselState { Templates.STORIES.size },
                preferredItemWidth = 260.dp, itemSpacing = 8.dp,
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier.fillMaxWidth().height(300.dp),
            ) { i ->
                val t = Templates.STORIES[i]
                Box(Modifier.fillMaxSize().maskClip(MaterialTheme.shapes.extraLarge).background(artBrush(visualSeed(t.id)))) {
                    Card(onClick = { preview = t }, modifier = Modifier.fillMaxSize(), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)) {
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
                            Text(t.hook, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        item { SectionHeader("Deine Storys", if (mine.isEmpty()) "Noch keine – starte oben ein Abenteuer." else "Nicht gespielte eigene Storys löschen sich nach 4 Monaten.") }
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
                    IconButton({ vm.deleteStory(s.id) }) { Icon(Icons.Default.DeleteOutline, "Löschen") }
                }
            }
        }
    }
    preview?.let { t -> StoryTemplateSheet(vm, t, onDismiss = { preview = null }) { bring, village ->
        preview = null
        go(Screen.Play(vm.startStoryFromTemplate(t, bring, village)))
    } }
}

@Composable
private fun StoryTemplateSheet(vm: AppViewModel, t: StoryTemplate, onDismiss: () -> Unit, onStart: (Boolean, Boolean) -> Unit) {
    var bring by remember { mutableStateOf(true) }
    var village by remember { mutableStateOf(t.village != null) }
    val companions = t.companions.mapNotNull { Templates.companion(it) }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(140.dp).clip(MaterialTheme.shapes.extraLarge).background(artBrush(visualSeed(t.id))),
                contentAlignment = Alignment.Center) { Text(t.emoji, fontSize = 64.sp) }
            Text(t.title, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(top = 14.dp))
            Text("${t.genre} · ${t.mood}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(t.hook, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp))
            if (companions.isNotEmpty()) {
                Text("Mit dabei", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    companions.forEach { c ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Avatar(c.id, c.emoji, c.name, 48.dp)
                            Text(c.name.substringBefore(' '), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                SwitchRow("Diese Begleiter mitnehmen", bring) { bring = it }
            }
            if (t.village != null) SwitchRow("Passendes Dorf erzeugen (feste Einwohner, Händler, Quests)", village) { village = it }
            if (!vm.anyProviderReady) Text("Hinweis: Noch keine KI eingerichtet – die erste Szene startet, sobald eine KI verfügbar ist.",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            Button({ onStart(bring, village) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 56.dp)) {
                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp))
                Text("Abenteuer starten", style = MaterialTheme.typography.titleMediumEmphasized)
            }
        }
    }
}
