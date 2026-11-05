package app.velthar.ui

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
import app.velthar.ai.LocalModels
import app.velthar.ai.ProviderDef
import app.velthar.ai.ProviderDefs
import kotlinx.coroutines.launch

/** Setup for all AI providers: enable, order (= fallback priority), keys, models, on-device models. */
@Composable
fun ProvidersSection(vm: AppViewModel) {
    SectionTitle("KI-Anbieter")
    Text("Reihenfolge = Priorität. Ist ein Anbieter nicht erreichbar oder sein Gratis-Limit voll, antwortet automatisch der nächste.", style = MaterialTheme.typography.bodySmall)
    SwitchRow("Automatisch auf nächsten Anbieter ausweichen", vm.data.settings.fallback) { v -> vm.updateSettings { it.copy(fallback = v) } }
    val order = vm.providerOrder
    order.forEachIndexed { i, id ->
        ProviderCard(vm, ProviderDefs.byId(id), i, order.size)
    }
}

@Composable
private fun ProviderCard(vm: AppViewModel, def: ProviderDef, index: Int, count: Int) {
    val cfg = vm.providerConfig(def.id)
    var expanded by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}.", color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(6.dp))
                Text(def.label, Modifier.weight(1f).clickable { expanded = !expanded }, fontWeight = FontWeight.SemiBold)
                IconButton({ vm.moveProvider(def.id, -1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "Hoch") }
                IconButton({ vm.moveProvider(def.id, 1) }, enabled = index < count - 1) { Icon(Icons.Default.KeyboardArrowDown, "Runter") }
                Switch(cfg.enabled, { v -> vm.setProviderConfig(def.id, cfg.copy(enabled = v)); if (v) expanded = true })
            }
            if (expanded || (cfg.enabled && def.needsKey && cfg.apiKey.isBlank())) {
                Text(def.note, style = MaterialTheme.typography.bodySmall)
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
        OutlinedTextField(key, { key = it }, Modifier.weight(1f), label = { Text("API-Schlüssel") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        TextButton({ vm.setProviderConfig(def.id, vm.providerConfig(def.id).copy(apiKey = key.trim(), enabled = key.isNotBlank())) }) { Text("OK") }
    }
    if (def.keyUrl.isNotBlank()) TextButton({ uri.openUri(def.keyUrl) }) { Text("Kostenlosen Schlüssel holen ↗") }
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
        OutlinedTextField(base, { base = it }, Modifier.fillMaxWidth(), label = { Text("Server-Adresse (…/v1)") }, singleLine = true)
    }
    if (def.needsKey) KeyField(vm, def)
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(model, { model = it }, Modifier.weight(1f), label = { Text("Modell") }, singleLine = true)
        TextButton({ vm.setProviderConfig(def.id, vm.providerConfig(def.id).copy(model = model.trim(), baseUrl = if (def.id == "custom") base.trim() else "")) }) { Text("OK") }
    }
    TextButton({
        loading = true
        scope.launch {
            vm.setProviderConfig(def.id, vm.providerConfig(def.id).copy(baseUrl = if (def.id == "custom") base.trim() else ""))
            models = try { vm.fetchModels(def.id) } catch (e: Exception) { vm.error = e.message; emptyList() }
            loading = false
        }
    }, enabled = !loading) { Text(if (def.id == "openrouter") "Kostenlose Modelle laden" else "Verfügbare Modelle laden") }
    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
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
    Text("Einmaliger Download per WLAN empfohlen. Danach komplett offline.", style = MaterialTheme.typography.labelSmall)
    LocalModels.PRESETS.forEach { p ->
        val installed = p.file in vm.installedModels
        val dl = vm.downloadProgress?.takeIf { it.first == p.file }
        Column(Modifier.padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (installed) RadioButton(vm.data.settings.localModel == p.file, { vm.selectLocalModel(p.file) })
                Column(Modifier.weight(1f)) {
                    Text("${p.label} · ${"%.1f".format(p.sizeGb)} GB", style = MaterialTheme.typography.bodyMedium)
                    Text(p.note, style = MaterialTheme.typography.labelSmall)
                }
                if (installed) IconButton({ vm.deleteModel(p.file) }) { Icon(Icons.Default.Delete, "Löschen") }
                else TextButton({ vm.downloadModel(p) }, enabled = vm.downloadProgress == null) { Text("Laden") }
            }
            dl?.let { LinearProgressIndicator({ it.second }, Modifier.fillMaxWidth()); Text("${(it.second * 100).toInt()} %", style = MaterialTheme.typography.labelSmall) }
        }
    }
    vm.installedModels.filter { f -> LocalModels.PRESETS.none { it.file == f } }.forEach { f ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(vm.data.settings.localModel == f, { vm.selectLocalModel(f) })
            Text(f, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            IconButton({ vm.deleteModel(f) }) { Icon(Icons.Default.Delete, "Löschen") }
        }
    }
    TextButton({ picker.launch(arrayOf("*/*")) }) { Text("Eigene .litertlm-Datei importieren") }
    SwitchRow("Grafikchip (GPU) nutzen – schneller, nicht auf jedem Handy", vm.data.settings.localGpu) { vm.setLocalGpu(it) }
}
