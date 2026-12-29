package app.velthar.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.velthar.ai.Ear
import app.velthar.data.Lang
import app.velthar.data.tr
import kotlinx.coroutines.launch

/**
 * Mic button: speak instead of typing. Velthar's own ear if it is on the phone, else Android's speech recognition
 * screen (no extra permission needed); hides itself if there is neither.
 */
@Composable
fun VoiceInputButton(onText: (String) -> Unit) {
    var available by remember { mutableStateOf(true) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK)
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onText)
    }
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); var mine by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { if (mine) Thread { Ear.release() }.start() } }
    fun ear() { mine = true; scope.launch { try { Ear.listen(ctx)?.let(onText) } catch (_: Ear.Deaf) { } finally { mine = false; Thread { Ear.release() }.start() } } }
    val permit = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) ear() }
    val own = Ear.ready(ctx)
    if (!available && !own) return
    if (mine) { IconButton({ Ear.finish() }) { if (Ear.open) Icon(Icons.Default.Mic, tr("Fertig gesprochen", "I have finished"), Modifier.loud(), tint = MaterialTheme.colorScheme.primary) else CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }; return }
    IconButton({
        app.velthar.ai.Speech.stop()   // don't talk over the player's own dictation
        if (own) { if (Ear.allowed(ctx)) ear() else permit.launch(android.Manifest.permission.RECORD_AUDIO); return@IconButton }
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en-US" else "de-DE")
            putExtra(RecognizerIntent.EXTRA_PROMPT, tr("Sprich …", "Speak …"))
        }
        try { launcher.launch(i) } catch (_: ActivityNotFoundException) { available = false }
    }) { Icon(Icons.Default.Mic, tr("Spracheingabe", "Voice input")) }
}

/**
 * Speech recognition in a foreign language, for speaking exercises. Returns the function that starts listening;
 * [onHeard] gets everything the phone thinks it heard, [onMissing] is called if it can't listen at all.
 */
@Composable
fun rememberListener(locale: String, prompt: String, onMissing: () -> Unit, onHeard: (List<String>) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.let(onHeard)
    }
    return {
        app.velthar.ai.Speech.stop()
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        }
        try { launcher.launch(i) } catch (_: ActivityNotFoundException) { onMissing() }
    }
}
