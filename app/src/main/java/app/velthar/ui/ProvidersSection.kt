package app.velthar.ui

import app.velthar.data.tr

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.ClaudeClient
import app.velthar.ai.DeviceCheck
import app.velthar.ai.Role
import app.velthar.ai.Tier
import app.velthar.ai.LocalModels
import app.velthar.ai.ProviderDef
import app.velthar.ai.ProviderDefs
import kotlinx.coroutines.launch

/** Setup for all AI providers: enable, order (= fallback priority), keys, models, on-device models. */
@Composable
fun ProvidersSection(vm: AppViewModel) {
    SectionTitle(tr("KI-Anbieter", "AI providers"))
    Text(tr("Reihenfolge = Priorität. Ist ein Anbieter nicht erreichbar oder sein Gratis-Limit voll, antwortet automatisch der nächste.", "Order = priority. If a provider is unreachable or its free limit is used up, the next one answers automatically."), style = MaterialTheme.typography.bodySmall)
    SwitchRow(tr("Automatisch auf nächsten Anbieter ausweichen", "Automatically fall back to the next provider"), vm.data.settings.fallback) { v -> vm.updateSettings { it.copy(fallback = v) } }
    val order = vm.providerOrder
    order.forEachIndexed { i, id ->
        ProviderCard(vm, ProviderDefs.byId(id), i, order.size)
    }
}

/**
 * The honest small print. On the phone: battery, heat and patience. On the server: needs internet, and the
 * messages leave the phone (not stored by us, but processed by the model provider).
 */
@Composable
fun AiTradeoffNote(which: String, modifier: Modifier = Modifier) {
    val local = which == "local"
    Surface(modifier.fillMaxWidth().padding(vertical = 6.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Column(Modifier.padding(12.dp)) {
            if (local) {
                Text(tr("🔋 Akku & Tempo", "🔋 Battery & speed"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(tr("Die Handy-KI rechnet auf deinem Prozessor: Das zieht spürbar Akku, das Handy wird warm, und Antworten dauern deutlich länger als in der Cloud (je nach Handy 10–60 Sekunden, auf älteren Geräten mehr). Lange Sitzungen am besten am Ladekabel. Das Modell belegt außerdem 1–4 GB Speicher.",
                    "The on-phone AI runs on your processor: it drains the battery noticeably, the phone gets warm, and replies take much longer than in the cloud (10–60 seconds depending on the phone, more on older ones). Long sessions are best on the charger. The model also takes 1–4 GB of storage."),
                    style = MaterialTheme.typography.bodySmall)
                Text(tr("🔒 Dafür: offline, gratis, und nichts verlässt dein Handy.", "🔒 In return: offline, free, and nothing leaves your phone."),
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            } else {
                Text(tr("🌐 Internet & 🔒 Privatsphäre", "🌐 Internet & 🔒 Privacy"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(tr("Braucht eine Internetverbindung (WLAN oder mobile Daten). Deine Nachrichten gehen verschlüsselt an den Velthar-Server und von dort an Claude (Anthropic), ersatzweise an ein Gratis-KI-Modell (OpenRouter, Google Gemini). Fotos, die du im Chat zeigst, sieht sich nur Claude an.",
                    "Needs an internet connection (Wi-Fi or mobile data). Your messages go encrypted to the Velthar server and from there to Claude (Anthropic), or to a free AI model as backup (OpenRouter, Google Gemini). Photos you show in a chat are only looked at by Claude."),
                    style = MaterialTheme.typography.bodySmall)
                Text(tr("Wir speichern und lesen keine Chats – der Modellanbieter verarbeitet sie aber, und Gratis-Anbieter dürfen Eingaben teils zur Verbesserung nutzen. Für sehr Privates: die Handy-KI.",
                    "We don't store or read chats – but the model provider processes them, and free providers may partly use inputs to improve their models. For very private things: the on-phone AI."),
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun ProviderCard(vm: AppViewModel, def: ProviderDef, index: Int, count: Int) {
    val cfg = vm.providerConfig(def.id)
    var expanded by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (cfg.enabled) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}.", color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(6.dp))
                Text(def.label, Modifier.weight(1f).clickable { expanded = !expanded }, fontWeight = FontWeight.SemiBold)
                IconButton({ vm.moveProvider(def.id, -1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, tr("Hoch", "Up")) }
                IconButton({ vm.moveProvider(def.id, 1) }, enabled = index < count - 1) { Icon(Icons.Default.KeyboardArrowDown, tr("Runter", "Down")) }
                Switch(cfg.enabled, { v -> vm.setProviderConfig(def.id, cfg.copy(enabled = v)); if (v) expanded = true })
            }
            if (expanded || (cfg.enabled && def.needsKey && cfg.apiKey.isBlank())) {
                Text(def.note, style = MaterialTheme.typography.bodySmall)
                if (def.id == "local" || def.id == "velthar") AiTradeoffNote(def.id)
                when (def.id) {
                    "local" -> LocalModelSetup(vm)
                    "anthropic" -> ClaudeSetup(vm, def)
                    else -> ApiSetup(vm, def)
                }
            }
        }
    }
}

@Composable
private fun KeyField(vm: AppViewModel, def: ProviderDef) {
    val cfg = vm.providerConfig(def.id)
    var key by remember(def.id) { mutableStateOf(cfg.apiKey) }
    val uri = LocalUriHandler.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(key, { key = it }, Modifier.weight(1f), label = { Text(tr("API-Schlüssel", "API key")) }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        TextButton({ vm.setProviderConfig(def.id, vm.providerConfig(def.id).copy(apiKey = key.trim(), enabled = key.isNotBlank())) }) { Text("OK") }
    }
    if (def.keyUrl.isNotBlank()) TextButton({ uri.openUri(def.keyUrl) }) { Text(tr("Kostenlosen Schlüssel holen ↗", "Get a free key ↗")) }
}

@Composable
private fun ApiSetup(vm: AppViewModel, def: ProviderDef) {
    val cfg = vm.providerConfig(def.id)
    val scope = rememberCoroutineScope()
    var models by remember(def.id) { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var model by remember(def.id) { mutableStateOf(cfg.model.ifBlank { def.defaultModel }) }
    var base by remember(def.id) { mutableStateOf(cfg.baseUrl.ifBlank { def.baseUrl }) }

    if (def.id == "custom") {
        OutlinedTextField(base, { base = it }, Modifier.fillMaxWidth(), label = { Text(tr("Server-Adresse (…/v1)", "Server address (…/v1)")) }, singleLine = true)
    }
    if (def.needsKey) KeyField(vm, def)
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(model, { model = it }, Modifier.weight(1f), label = { Text(tr("Modell", "Model")) }, singleLine = true)
        TextButton({ vm.setProviderConfig(def.id, vm.providerConfig(def.id).copy(model = model.trim(), baseUrl = if (def.id == "custom") base.trim() else "")) }) { Text("OK") }
    }
    TextButton({
        loading = true
        scope.launch {
            vm.setProviderConfig(def.id, vm.providerConfig(def.id).copy(baseUrl = if (def.id == "custom") base.trim() else ""))
            models = try { vm.fetchModels(def.id) } catch (e: Exception) { vm.error = e.message; emptyList() }
            loading = false
        }
    }, enabled = !loading) { Text(if (def.id == "openrouter") tr("Kostenlose Modelle laden", "Load free models") else tr("Verfügbare Modelle laden", "Load available models")) }
    if (loading) LoadingIndicator(Modifier.size(40.dp))
    models.take(40).forEach { m ->
        Row(Modifier.fillMaxWidth().clickable { model = m; vm.setProviderConfig(def.id, vm.providerConfig(def.id).copy(model = m)) }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(cfg.model == m, null); Text(m, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ClaudeSetup(vm: AppViewModel, def: ProviderDef) {
    KeyField(vm, def)
    val cfg = vm.providerConfig(def.id)
    ClaudeClient.MODELS.forEach { (id, label) ->
        Row(Modifier.clickable { vm.setProviderConfig(def.id, cfg.copy(model = id)) }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(cfg.model == id, null); Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Result of the phone check: what it can run and which jobs it takes over. */
@Composable
fun DeviceCheckCard(vm: AppViewModel) {
    val d = vm.deviceInfo
    val tier = vm.deviceTier
    val rec = DeviceCheck.recommended(d)
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (tier == Tier.NONE) "📵" else "📱", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Geräte-Check: ${tier.label}", "Device check: ${tier.label}"), style = MaterialTheme.typography.titleMediumEmphasized)
                    Text(DeviceCheck.summary(d), style = MaterialTheme.typography.labelSmall)
                }
                IconButton({ vm.refreshDevice(); vm.refreshModels() }) { Icon(Icons.Default.Refresh, tr("Neu prüfen", "Check again")) }
            }
            if (tier == Tier.NONE) {
                Text(tr("Dieses Handy ist zu schwach für eine KI auf dem Gerät. Die App nutzt nur Cloud-Anbieter (OpenRouter, Gemini, Groq …).", "This phone is too weak for on-device AI. The app only uses cloud providers (OpenRouter, Gemini, Groq …)."), style = MaterialTheme.typography.bodySmall)
            } else {
                Text(tr("Übernimmt auf dem Handy (kostenlos, offline):", "Handled on the phone (free, offline):"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                Role.entries.forEach { r ->
                    val on = r in vm.localRoles
                    Text((if (on) "✓ " else "– ") + r.label, style = MaterialTheme.typography.labelSmall,
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                }
                Text((if (vm.imageCapable) "✓ " else "– ") + tr("Bilder malen (Porträts & Szenen)", "Painting pictures (portraits & scenes)"), style = MaterialTheme.typography.labelSmall,
                    color = if (vm.imageCapable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                rec?.let { Text(tr("Empfohlenes Modell: ${it.label} (${"%.1f".format(it.sizeGb)} GB)", "Recommended model: ${it.label} (${"%.1f".format(it.sizeGb)} GB)"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                    ?: Text(tr("Zu wenig freier Speicher für ein Modell. Mach Platz und prüfe erneut.", "Not enough free storage for a model. Free up space and check again."), style = MaterialTheme.typography.bodySmall)
                vm.downloads.firstOrNull { it.waitingForWifi }?.let { w ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Download wartet auf WLAN.", "Download is waiting for Wi-Fi."), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        TextButton({ vm.downloadNowOverMobile(w.file) }) { Text(tr("Jetzt mobil laden", "Download on mobile now")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalModelSetup(vm: AppViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: "model.litertlm"
            vm.importModel(uri, name)
        }
    }
    DeviceCheckCard(vm)
    LocalModels.PRESETS.forEach { p ->
        val installed = p.file in vm.installedModels
        val dl = vm.downloads.firstOrNull { it.file == p.file }
        val fits = DeviceCheck.fits(p, vm.deviceInfo, installed)
        Column(Modifier.padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (installed) RadioButton(vm.data.settings.localModel == p.file, { vm.selectLocalModel(p.file) })
                Column(Modifier.weight(1f)) {
                    Text("${p.label} · ${"%.1f".format(p.sizeGb)} GB", style = MaterialTheme.typography.bodyMedium)
                    Text(if (fits) p.note else tr("Passt nicht zu diesem Handy (braucht ~${"%.0f".format(p.minRamGb + 0.7)} GB RAM / ${"%.1f".format(p.sizeGb + 0.5)} GB frei)", "Doesn't fit this phone (needs ~${"%.0f".format(p.minRamGb + 0.7)} GB RAM / ${"%.1f".format(p.sizeGb + 0.5)} GB free)"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (fits) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                }
                when {
                    installed -> IconButton({ vm.deleteModel(p.file) }) { Icon(Icons.Default.Delete, tr("Löschen", "Delete")) }
                    dl != null -> TextButton({ vm.cancelDownload(p.file) }) { Text(tr("Abbrechen", "Cancel")) }
                    else -> TextButton({ vm.requestDownload(p) }, enabled = fits) { Text(tr("Laden", "Download")) }
                }
            }
            dl?.let {
                WavyProgress(it.progress)
                Text(if (it.waitingForWifi) tr("Wartet auf WLAN …", "Waiting for Wi-Fi …") else tr("${(it.progress * 100).toInt()} % – läuft auch im Hintergrund weiter", "${(it.progress * 100).toInt()} % – keeps running in the background"),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    vm.installedModels.filter { f -> LocalModels.PRESETS.none { it.file == f } }.forEach { f ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(vm.data.settings.localModel == f, { vm.selectLocalModel(f) })
            Text(f, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            IconButton({ vm.deleteModel(f) }) { Icon(Icons.Default.Delete, tr("Löschen", "Delete")) }
        }
    }
    TextButton({ picker.launch(arrayOf("*/*")) }) { Text(tr("Eigene .litertlm-Datei importieren", "Import your own .litertlm file")) }
    SwitchRow(tr("Grafikchip (GPU) nutzen – schneller, nicht auf jedem Handy", "Use graphics chip (GPU) – faster, not on every phone"), vm.data.settings.localGpu) { vm.setLocalGpu(it) }
    ImageModelSetup(vm)
    if (vm.canLocalMain)
        SwitchRow(tr("Offline-Modus: Hauptantworten auf dem Handy (gratis, aber deutlich schwächer als Cloud)", "Offline mode: main replies on the phone (free, but clearly weaker than cloud)"), vm.data.settings.localMain) { v -> vm.updateSettings { it.copy(localMain = v) } }
    else if (vm.deviceTier != Tier.NONE)
        Text(tr("Hauptantworten auf dem Handy gehen nur mit Gemma 4 E2B auf Handys mit ca. 8 GB RAM – kleinere Modelle verlieren den Faden.", "Main replies on the phone need Gemma 4 E2B on a phone with about 8 GB RAM – smaller models lose the plot."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
