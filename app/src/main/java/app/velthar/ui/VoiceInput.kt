package app.velthar.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.velthar.data.Lang
import app.velthar.data.tr

/**
 * Mic button: speak instead of typing. Uses the phone's own speech recognition screen
 * (no extra permission needed); hides itself if the phone has none.
 */
@Composable
fun VoiceInputButton(onText: (String) -> Unit) {
    var available by remember { mutableStateOf(true) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK)
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onText)
    }
    if (!available) return
    IconButton({
        app.velthar.ai.Speech.stop()   // don't talk over the player's own dictation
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
