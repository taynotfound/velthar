package app.velthar.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import app.velthar.data.Character
import app.velthar.data.tr
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
/** Keeps somebody you are still working on, also when Android closes the app in the background. */
internal val DraftSaver = Saver<MutableState<Character>, String>({ json.encodeToString(Character.serializer(), it.value) }, { mutableStateOf(json.decodeFromString(Character.serializer(), it)) })

/** Before work is thrown away. [onSave]: null if it can't be saved yet. */
@Composable
internal fun LeaveDialog(onSave: (() -> Unit)?, onDiscard: () -> Unit, onStay: () -> Unit) = AlertDialog(onStay, title = { Text(tr("Noch nicht gespeichert", "Not saved yet")) },
    text = { Text(tr("Was du geändert hast, geht sonst verloren.", "Otherwise your changes will be lost.")) },
    confirmButton = { if (onSave != null) Button(onSave) { Text(tr("Speichern", "Save")) } else Button(onStay) { Text(tr("Hierbleiben", "Stay here")) } },
    dismissButton = { TextButton(onDiscard) { Text(tr("Verwerfen", "Discard"), color = MaterialTheme.colorScheme.error) } })
