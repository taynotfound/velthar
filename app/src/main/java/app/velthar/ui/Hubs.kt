package app.velthar.ui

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
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(shape.toShape()).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg) }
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
        Spacer(Modifier.height(20.dp))
        Text("Welt", style = MaterialTheme.typography.displaySmallEmphasized)
        Text("Alles rund um Velthar und deine Fortschritte.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp))
        HubItem(MaterialShapes.Arch, Icons.Default.Castle, "Dörfer", "Einwohner, Händler, Geheimnisse, Quests", cs.primaryContainer, cs.onPrimaryContainer) { go(Screen.Villages) }
        HubItem(MaterialShapes.SoftBurst, Icons.Default.Public, "Welten & Quellen", "Velthar und eigene Welten mit Weltbibel", cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Worlds) }
        HubItem(MaterialShapes.Gem, Icons.Default.AccountTree, "Skills", "Skilltrees bis Stufe 30", cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.SkillsScreen) }
        HubItem(MaterialShapes.Flower, Icons.Default.Brush, "Bilder & Erinnerungen", "Porträts und gemalte Szenen", cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.Gallery) }
        HubItem(MaterialShapes.Sunny, Icons.Default.School, "Lernen", "Lerneinheiten für Skills und Münzen", cs.primaryContainer, cs.onPrimaryContainer) { go(Screen.Learn) }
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
            Box(Modifier.size(64.dp).clip(MaterialShapes.Cookie12Sided.toShape()).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                Text(p.name.take(1), style = MaterialTheme.typography.headlineMediumEmphasized, color = cs.onPrimaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.headlineMediumEmphasized)
                Text("Level ${p.level} · ${p.coins} Münzen", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        HubItem(MaterialShapes.Puffy, Icons.Default.Face, "Deine Spielfigur", vm.playerCharacter?.name ?: "Noch nicht erstellt",
            cs.tertiaryContainer, cs.onTertiaryContainer) { go(Screen.EditCharacter(vm.playerCharacter?.id, player = true)) }
        HubItem(MaterialShapes.Heart, Icons.Default.Tune, "Vorlieben & Fragen", "Was du erleben willst, Stil, Fragen über dich",
            cs.secondaryContainer, cs.onSecondaryContainer) { go(Screen.Preferences) }
        HubItem(MaterialShapes.Cookie6Sided, Icons.Default.SwapHoriz, "Spielstände", "${vm.data.profiles.size} vorhanden – wechseln oder neu anlegen",
            cs.primaryContainer, cs.onPrimaryContainer) { showSaves = !showSaves }
        if (showSaves) {
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(12.dp)) {
                    vm.data.profiles.forEach { pr ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(pr.id == p.id, { vm.switchProfile(pr.id) })
                            Text("${pr.name} · Lv ${pr.level}", Modifier.weight(1f))
                            if (vm.data.profiles.size > 1) IconButton({ vm.deleteProfile(pr.id) }) { Icon(Icons.Default.Delete, "Löschen") }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(newName, { newName = it }, Modifier.weight(1f), placeholder = { Text("Neuer Spielstand") },
                            singleLine = true, shape = MaterialTheme.shapes.large)
                        TextButton({ vm.addProfile(newName); newName = "" }) { Text("Anlegen") }
                    }
                }
            }
        }
        HubItem(MaterialShapes.Flower, Icons.Default.Settings, "Einstellungen", "KI-Anbieter, Handy-Modell, Filter, Benachrichtigungen, Design",
            cs.surfaceContainerHighest, cs.onSurface) { go(Screen.Settings) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun PreferencesScreen(vm: AppViewModel, back: () -> Unit) {
    Scaffolded("Vorlieben & Fragen", back) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            PreferencesEditor(vm)
            Spacer(Modifier.height(40.dp))
        }
    }
}
