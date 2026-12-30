package app.velthar.ui

import app.velthar.data.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import app.velthar.AppViewModel
import app.velthar.Screen

/** A big tappable row with a shaped icon – the building block of the hub tabs. */
@Composable
fun HubItem(shape: RoundedPolygon, icon: ImageVector, title: String, subtitle: String, bg: Color, fg: Color, onClick: () -> Unit) {
    // [shape] is kept for callers; every hub row now uses the same round icon so the list reads as one system.
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = Gap.xs), shape = MaterialTheme.shapes.large,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(horizontal = Gap.l, vertical = Gap.m), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = fg) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun WorldHubScreen(go: (Screen) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(Gap.xl))
        Text(tr("Welt", "World"), style = MaterialTheme.typography.displaySmallEmphasized)
        Text(tr("Alles rund um Velthar und deine Fortschritte.", "Everything about Velthar and your progress."), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp))
        HubItem(MaterialShapes.Clover4Leaf, Icons.Default.Groups, tr("Gemeinsam", "Together"), tr("Mit anderen Spielern schreiben und Abenteuer erleben", "Message other players and go on adventures together"), cs.primaryContainer, cs.onPrimaryContainer) { go(Screen.Together) }
        HubItem(MaterialShapes.Cookie9Sided, Icons.Default.Map, tr("Karte", "Map"), tr("Wo deine Begleiter gerade sind und was sie tun", "Where your companions are right now and what they're doing"), cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.LifeMap()) }
        HubItem(MaterialShapes.Square, Icons.Default.MenuBook, tr("Bibliothek", "Library"), tr("Bücher, aus denen Begleiter und Erzähler schöpfen", "Books companions and the narrator draw on"), cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.Library) }
        HubItem(MaterialShapes.Arch, Icons.Default.Castle, tr("Dörfer", "Villages"), tr("Einwohner, Händler, Geheimnisse, Quests", "Residents, merchants, secrets, quests"), cs.primaryContainer, cs.onPrimaryContainer) { go(Screen.Villages) }
        HubItem(MaterialShapes.Arch, Icons.Default.Storefront, tr("Markthalle", "Market hall"), tr("Funde und einmalige GIFs versteigern, zehn Tage lang", "Auction finds and one-of-a-kind GIFs for ten days"), cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Market) }
        HubItem(MaterialShapes.Flower, Icons.Default.AutoStories, tr("Story-Hub", "Story hub"), tr("Abenteuer, die andere Spieler erfunden haben", "Adventures other players made up"), cs.primaryContainer, cs.onPrimaryContainer) { go(Screen.StoryHub) }
        HubItem(MaterialShapes.Gem, Icons.Default.Visibility, tr("Kulte", "Cults"), tr("Drei erfundene Bünde, die um dich werben", "Three invented fellowships that want you"), cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.Cults) }
        HubItem(MaterialShapes.SoftBurst, Icons.Default.Public, tr("Welten & Quellen", "Worlds & sources"), tr("Velthar und eigene Welten mit Weltbibel", "Velthar and your own worlds with a world bible"), cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Worlds) }
        HubItem(MaterialShapes.Gem, Icons.Default.AccountTree, "Skills", tr("Skilltrees bis Stufe 30", "Skill trees up to level 30"), cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.SkillsScreen) }
        HubItem(MaterialShapes.Flower, Icons.Default.Brush, tr("Bilder & Erinnerungen", "Pictures & memories"), tr("Porträts und gemalte Szenen", "Portraits and painted scenes"), cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.Gallery) }
        HubItem(MaterialShapes.Cookie9Sided, Icons.Default.EmojiEmotions, tr("Sticker", "Stickers"), tr("Zufällige Sticker für Galerie, WhatsApp und Telegram", "Random stickers for your gallery, WhatsApp and Telegram"), cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Stickers) }
        HubItem(MaterialShapes.Sunny, Icons.Default.School, tr("Lernen", "Learn"), tr("Lerneinheiten für Skills und Münzen", "Lessons for skills and coins"), cs.primaryContainer, cs.onPrimaryContainer) { go(Screen.Learn) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun ProfileScreen(vm: AppViewModel, back: (() -> Unit)?, go: (Screen) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val p = vm.profile
    var showSaves by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                vm.playerCharacter?.let { CharacterAvatar(it, 64.dp) }
                    ?: Text(p.name.take(1), style = MaterialTheme.typography.headlineMediumEmphasized, color = cs.onPrimaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.headlineMediumEmphasized)
                Text(tr("Level ${p.level} · ${p.coins} Münzen", "Level ${p.level} · ${p.coins} coins"), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                app.velthar.game.Endings.renown(p).take(3).takeIf { it.isNotEmpty() }?.let { r -> Text(r.joinToString(" · ") { it.first }, style = MaterialTheme.typography.titleSmall, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = cs.primary) }
            }
        }
        Spacer(Modifier.height(12.dp))
        HubItem(MaterialShapes.Puffy, Icons.Default.Face, tr("Deine Spielfigur", "Your player character"), vm.playerCharacter?.name ?: tr("Noch nicht erstellt", "Not created yet"),
            cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.EditCharacter(vm.playerCharacter?.id, player = true)) }
        HubItem(MaterialShapes.Cookie9Sided, Icons.Default.Backpack, tr("Deine Tasche", "Your bag"),
            p.bag.take(3).joinToString("  ") { itemEmoji(it) + " " + it }.ifEmpty { tr("Leer", "Empty") } + if (p.bag.size > 3) "  +${p.bag.size - 3}" else "",
            cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Bag) }
        HubItem(MaterialShapes.Flower, Icons.Default.Timeline, tr("Chronik", "Chronicle"), tr("Eure gemeinsame Geschichte: Meilensteine, Geschenke, Abenteuer", "Your story together: milestones, gifts, adventures"),
            cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.Chronicle(null)) }
        HubItem(MaterialShapes.Square, Icons.Default.EditNote, tr("Lebensbuch", "Life book"), tr("Dein echter Monat: Menschen, Geld, Bücher, als Kapitel erzählt", "Your real month: people, money, books, told as a chapter"),
            cs.primaryContainer, cs.onPrimaryContainer) { go(Screen.LifeBook) }
        HubItem(MaterialShapes.Heart, Icons.Default.Tune, tr("Vorlieben & Fragen", "Preferences & questions"), tr("Was du erleben willst, Stil, Fragen über dich", "What you want to experience, style, questions about you"),
            cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Preferences) }
        HubItem(MaterialShapes.Cookie6Sided, Icons.Default.SwapHoriz, tr("Spielstände", "Saves"), tr("${vm.data.profiles.size} vorhanden – wechseln oder neu anlegen", "${vm.data.profiles.size} saved – switch or create new"),
            cs.primaryContainer, cs.onPrimaryContainer) { showSaves = !showSaves }
        if (showSaves) {
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(12.dp)) {
                    vm.data.profiles.forEach { pr ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(pr.id == p.id, { vm.switchProfile(pr.id) })
                            Text("${pr.name} · Lv ${pr.level}", Modifier.weight(1f))
                            // One tap used to wipe a whole save; ask first.
                            var ask by remember { mutableStateOf(false) }
                            if (vm.data.profiles.size > 1) IconButton({ ask = true }) { Icon(Icons.Default.Delete, tr("Löschen", "Delete")) }
                            if (ask) AlertDialog(onDismissRequest = { ask = false },
                                title = { Text(tr("„${pr.name}“ löschen?", "Delete “${pr.name}”?")) },
                                text = { Text(tr("Alle Begleiter, Chats und Storys dieses Spielstands sind dann weg. Das lässt sich nicht rückgängig machen.", "Every companion, chat and story in this save will be gone. This can't be undone.")) },
                                confirmButton = { TextButton({ ask = false; vm.deleteProfile(pr.id) }) { Text(tr("Löschen", "Delete"), color = MaterialTheme.colorScheme.error) } },
                                dismissButton = { TextButton({ ask = false }) { Text(tr("Abbrechen", "Cancel")) } })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(newName, { newName = it }, Modifier.weight(1f), placeholder = { Text(tr("Neuer Spielstand", "New save")) },
                            singleLine = true, shape = MaterialTheme.shapes.large)
                        TextButton({ vm.addProfile(newName); newName = "" }) { Text(tr("Anlegen", "Create")) }
                    }
                }
            }
        }
        var showEggs by remember { mutableStateOf(false) }
        val eggs = app.velthar.data.EasterEggs.found(p.unlocks)
        HubItem(MaterialShapes.Gem, Icons.Default.AutoAwesome, "Easter Eggs",
            tr("${eggs.size} von ${app.velthar.data.EasterEggs.ALL.size} gefunden", "${eggs.size} of ${app.velthar.data.EasterEggs.ALL.size} found"),
            cs.tertiaryContainer, cs.onTertiaryContainer) { showEggs = !showEggs }
        if (showEggs) Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(14.dp)) {
                // Found ones show their name; the rest only a vague hint.
                app.velthar.data.EasterEggs.ALL.forEach { e ->
                    val got = e in eggs
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (got) e.emoji else "🥚", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(if (got) e.title else "???", style = MaterialTheme.typography.titleSmall)
                            Text(e.hint, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        HubItem(MaterialShapes.Flower, Icons.Default.Settings, tr("Einstellungen", "Settings"), tr("KI-Anbieter, Handy-Modell, Filter, Benachrichtigungen, Design", "AI providers, phone model, filters, notifications, design"),
            cs.surfaceContainerHighest, cs.onSurface) { go(Screen.Settings) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun PreferencesScreen(vm: AppViewModel, back: () -> Unit) {
    Scaffolded(tr("Vorlieben & Fragen", "Preferences & questions"), back) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            PreferencesEditor(vm)
            Spacer(Modifier.height(40.dp))
        }
    }
}

/** Your own bag: what you carry into private chats. Trades with companions change it; you can also edit it. */
@Composable
fun BagScreen(vm: AppViewModel, back: () -> Unit) {
    val p = vm.profile
    var editing by remember { mutableStateOf(false) }
    var text by remember(editing) { mutableStateOf(p.bag.joinToString("\n")) }
    Scaffolded(tr("Deine Tasche", "Your bag"), back, actions = {
        IconButton({
            if (editing) vm.updateProfile { it.copy(inventory = text.lines().map(String::trim).filter(String::isNotEmpty)) }
            editing = !editing
        }) { Icon(if (editing) Icons.Default.Check else Icons.Default.Edit, if (editing) tr("Speichern", "Save") else tr("Bearbeiten", "Edit")) }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Text(tr("Was du in deine Chats mitnimmst. Tauschst du mit einem Begleiter, wandert der Gegenstand wirklich zu dir – oder weg.",
                "What you carry into your chats. Trade with a companion and the item really moves to you – or away."),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            if (editing) {
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(tr("Ein Gegenstand pro Zeile", "One item per line")) }, minLines = 6)
            } else {
                vm.playerCharacter?.let { me -> Mirror(vm, me, Modifier.fillMaxWidth().height(300.dp)); GearSlots(me, p.bag, Modifier.padding(vertical = 12.dp)) { vm.wear(me.id, it) }
                    Text(tr("Was du trägst, sieht man in 3D und im Abenteuer. Passt es zur Probe, bringt es einen Punkt: Stiefel beim Schleichen, ein Schwert im Kampf.", "What you wear shows in 3D and in adventures. If it fits the roll, it's worth a point: boots when sneaking, a sword in a fight."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } ?: Text(tr("Mit einer eigenen Spielfigur kannst du die Sachen auch anlegen.", "With a character of your own you can put things on, too."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                InventoryGrid(p.name, p.bag, Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
