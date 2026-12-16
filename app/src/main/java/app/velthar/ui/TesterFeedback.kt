package app.velthar.ui

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.ai.VeltharApi
import app.velthar.data.Lang
import app.velthar.data.tr
import kotlinx.coroutines.launch

/** Closed testing: a small feedback button on the right edge of every screen; the text goes to our server, then Discord. */
@Composable
fun FeedbackButton(vm: AppViewModel) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.CenterEnd) {
        SmallFloatingActionButton({ open = true }, Modifier.padding(end = 4.dp).alpha(0.75f),
            containerColor = MaterialTheme.colorScheme.secondaryContainer) {
            Icon(Icons.Default.Feedback, tr("Feedback senden", "Send feedback"))
        }
    }
    if (open) FeedbackDialog(vm) { open = false }
}

@Composable
private fun FeedbackDialog(vm: AppViewModel, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val kinds = listOf("Bug" to tr("Fehler", "Bug"), "Idea" to tr("Idee", "Idea"), "Other" to tr("Sonstiges", "Other"))
    var kind by rememberSaveable { mutableStateOf("Bug") }
    var text by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val screen = remember { vm.screenName }
    AlertDialog(
        onDismissRequest = { if (!sending) close() },
        icon = { Icon(Icons.Default.Feedback, null) },
        title = { Text(tr("Feedback an das Team", "Feedback to the team")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kinds.forEach { (k, label) -> FilterChip(kind == k, { kind = k }, { Text(label) }) }
                }
                // No page limit. The watermark behind the field says so.
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(tr("(Nein, sie können nicht nur acht Seiten Feedback geben.)", "(No, you can't give only eight pages of feedback.)"),
                        Modifier.padding(horizontal = 12.dp).rotate(-12f).alpha(0.13f),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface)
                    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp),
                        placeholder = { Text(tr("Was ist passiert, was wünschst du dir?", "What happened, what would you like?")) })
                }
                Text(tr("Mitgeschickt: Bildschirm, App-Version, Gerät. Keine Chats.", "Sent along: screen, app version, device. No chats."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button({
                sending = true; problem = null
                scope.launch {
                    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
                    runCatching {
                        VeltharApi.feedback(mapOf("kind" to kind, "text" to text, "screen" to screen, "app" to version,
                            "device" to "${Build.MANUFACTURER} ${Build.MODEL}", "android" to "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                            "lang" to if (Lang.en) "en" else "de"))
                    }.onSuccess { close(); vm.error = tr("Danke! Dein Feedback ist angekommen.", "Thanks! Your feedback arrived.") }
                        .onFailure { problem = it.message }
                    sending = false
                }
            }, enabled = text.isNotBlank() && !sending, shapes = ButtonDefaults.shapes()) {
                Text(if (sending) tr("Sende …", "Sending …") else tr("Senden", "Send"))
            }
        },
        dismissButton = { TextButton(close, enabled = !sending) { Text(tr("Abbrechen", "Cancel")) } },
    )
}
