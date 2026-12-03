package app.velthar.ai

import app.velthar.data.tr

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import app.velthar.data.ChatMessage
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class LocalModelPreset(
    val label: String,
    val file: String,
    val url: String,
    val sizeGb: Double,
    val minRamGb: Double,
    val note: String,
    val kind: String = "llm",           // "llm" (.litertlm) or "image" (zip with Stable Diffusion weights)
)

/** Runs a .litertlm model fully on the phone via Google's LiteRT-LM runtime. */
class LocalProvider(private val context: Context, private val modelFile: String?, private val useGpu: Boolean) : LlmProvider {
    override val id = "local"
    override val label = ProviderDefs.LOCAL.label

    override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String =
        withContext(Dispatchers.Default) {
            val file = modelFile?.let { LocalModels.fileFor(context, it) }
                ?: throw LlmException("$label: " + tr("kein Modell geladen", "no model loaded"), retryable = true)
            lock.withLock {
                val engine = engineFor(file.absolutePath)
                // Small on-device context: only the most recent turns and a bounded system prompt.
                val turns = normalizeTurns(history.takeLast(6), dynamicContext)
                // Fit by sections: optional craft goes first, content rules and the format are never cut.
                val sys = PromptFit.fit(system, 6000) +
                    if (file.name.startsWith("Qwen", true)) "\n/no_think" else ""   // Qwen's switch to skip its thinking phase
                val initial = turns.dropLast(1).map { (role, text) -> if (role == "user") Message.user(text) else Message.model(text) }
                val conv = engine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(sys),
                        initialMessages = initial,
                        samplerConfig = SamplerConfig(40, 0.9, 0.7, 0),   // small models loop or smear words when sampled hotter
                        maxOutputToken = maxTokens.toInt().coerceAtMost(1024),
                    )
                )
                try {
                    val reply = conv.sendMessage(turns.last().second)
                    stripReasoning(reply.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text })
                        .ifBlank { throw LlmException("$label: " + tr("leere Antwort", "empty reply"), retryable = true) }
                } catch (e: LlmException) { throw e
                } catch (e: Exception) {
                    throw LlmException("$label: ${e.message}", retryable = true)
                } finally { conv.close() }
            }
        }

    /** Load the model into memory ahead of time so the first reply is not slow. */
    suspend fun warmUp() = withContext(Dispatchers.Default) {
        val file = modelFile?.let { LocalModels.fileFor(context, it) } ?: return@withContext
        lock.withLock { runCatching { engineFor(file.absolutePath) } }
    }

    private fun engineFor(path: String): Engine {
        val key = "$path|$useGpu"
        cached?.let { (k, e) -> if (k == key) return e; e.close() }
        cached = null
        val e = try {
            Engine(
                EngineConfig(
                    modelPath = path,
                    backend = if (useGpu) Backend.GPU() else Backend.CPU(),
                    maxNumTokens = 4096,
                    cacheDir = context.cacheDir.absolutePath,
                )
            ).also { it.initialize() }
        } catch (t: Throwable) {
            throw LlmException("$label: " + tr("Modell konnte nicht geladen werden (${t.message}). Versuche CPU statt GPU oder ein kleineres Modell.", "model couldn't be loaded (${t.message}). Try CPU instead of GPU or a smaller model."), retryable = true)
        }
        cached = key to e
        return e
    }

    companion object {
        private val lock = Mutex()
        @Volatile private var cached: Pair<String, Engine>? = null
        fun release() { cached?.second?.close(); cached = null }
    }
}

data class DownloadStatus(
    val file: String,
    val progress: Float,
    val waitingForWifi: Boolean,
    val done: Boolean,
    val failed: Boolean,
    val label: String = "",          // human-readable state
    val bytes: Long = 0,
)

object LocalModels {
    val PRESETS get() = listOf(
        LocalModelPreset(
            tr("Qwen 3.5 – 0,8B (klein)", "Qwen 3.5 – 0.8B (small)"), "Qwen3.5-0.8B_int8.litertlm",
            "https://huggingface.co/litert-community/Qwen3.5-0.8B/resolve/main/Qwen3.5-0.8B_int8.litertlm", 0.96, 3.3,
            tr("Schnell, auch auf älteren Handys. Nur Notlösung ohne Internet – zu klein für Gedächtnis und Rollenspiel.", "Fast, even on older phones. Only a fallback without internet – too small for memory and roleplay."),
        ),
        LocalModelPreset(
            tr("Qwen 3.5 – 2B (mittel)", "Qwen 3.5 – 2B (medium)"), "Qwen3.5-2B_int8.litertlm",
            "https://huggingface.co/litert-community/Qwen3.5-2B/resolve/main/Qwen3.5-2B_int8.litertlm", 2.12, 5.3,
            tr("Guter Kompromiss. Übernimmt Zusammenfassungen & Erinnerungen.", "Good compromise. Handles summaries & memories."),
        ),
        LocalModelPreset(
            tr("Gemma 4 E2B (beste Qualität)", "Gemma 4 E2B (best quality)"), "gemma-4-E2B-it.litertlm",
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm", 2.59, 7.0,
            tr("Bestes Deutsch & Rollenspiel, kann auch Hauptantworten übernehmen.", "Best language & roleplay quality, can also write main replies."),
        ),
    )

    /** Downloads live in app-specific external storage (DownloadManager can write there, no permission needed). */
    fun dir(context: Context): File =
        (context.getExternalFilesDir("models") ?: File(context.filesDir, "models")).apply { mkdirs() }
    private fun legacyDir(context: Context) = File(context.filesDir, "models")

    fun fileFor(context: Context, name: String): File? =
        listOf(dir(context), legacyDir(context)).map { File(it, name) }.firstOrNull { it.exists() && it.length() > 0 }

    fun installed(context: Context, pending: Collection<String> = emptyList()): List<String> =
        listOf(dir(context), legacyDir(context)).flatMap { d -> d.listFiles()?.toList().orEmpty() }
            .filter { it.name.endsWith(".litertlm") && it.name !in pending && it.length() > 0 }
            .map { it.name }.distinct()

    fun delete(context: Context, name: String) {
        LocalProvider.release()
        listOf(dir(context), legacyDir(context)).forEach { File(it, name).delete() }
    }

    /**
     * Hands the download to Android's DownloadManager: it keeps running when the app is closed,
     * resumes after interruptions, shows a notification and (by default) waits for Wi-Fi.
     */
    fun enqueue(context: Context, p: LocalModelPreset, allowMobileData: Boolean): Long {
        File(dir(context), p.file).delete()
        val req = DownloadManager.Request(Uri.parse(p.url))
            .setTitle("Velthar: ${p.label}")
            .setDescription(tr("KI-Modell für die Offline-Nutzung", "AI model for offline use"))
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, "models", p.file)
            .setAllowedOverMetered(allowMobileData)
            .setAllowedOverRoaming(false)
        return dm(context).enqueue(req)
    }

    fun cancel(context: Context, id: Long) { dm(context).remove(id) }

    fun status(context: Context, file: String, id: Long): DownloadStatus? {
        dm(context).query(DownloadManager.Query().setFilterById(id)).use { c ->
            if (!c.moveToFirst()) return null
            val st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val pct = if (total > 0) done.toFloat() / total else 0f
            val wifi = st == DownloadManager.STATUS_PAUSED &&
                (reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI || reason == DownloadManager.PAUSED_WAITING_FOR_NETWORK)
            val mb = "%.0f".format(done / 1e6) + (if (total > 0) " / %.0f MB".format(total / 1e6) else " MB")
            val label = when (st) {
                DownloadManager.STATUS_PENDING -> tr("In der Warteschlange …", "Queued …")
                DownloadManager.STATUS_RUNNING -> tr("Lädt", "Downloading") + " ${(pct * 100).toInt()} % · $mb"
                DownloadManager.STATUS_PAUSED -> when (reason) {
                    DownloadManager.PAUSED_QUEUED_FOR_WIFI, DownloadManager.PAUSED_WAITING_FOR_NETWORK -> tr("Wartet auf WLAN", "Waiting for Wi-Fi") + " · $mb"
                    DownloadManager.PAUSED_WAITING_TO_RETRY -> tr("Verbindung unterbrochen, versucht es gleich erneut", "Connection lost, retrying shortly") + " · $mb"
                    else -> tr("Pausiert", "Paused") + " · $mb"
                }
                DownloadManager.STATUS_SUCCESSFUL -> tr("Fertig", "Done")
                DownloadManager.STATUS_FAILED -> tr("Fehlgeschlagen", "Failed") + " (Code $reason)"
                else -> ""
            }
            return DownloadStatus(file, pct, wifi, st == DownloadManager.STATUS_SUCCESSFUL, st == DownloadManager.STATUS_FAILED, label, done)
        }
    }

    private fun dm(context: Context) = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    /** Import a .litertlm file the user already has (file picker). */
    suspend fun import(context: Context, uri: Uri, name: String) = withContext(Dispatchers.IO) {
        val safe = name.substringAfterLast('/').ifBlank { "model.litertlm" }.let { if (it.endsWith(".litertlm")) it else "$it.litertlm" }
        context.contentResolver.openInputStream(uri)?.use { input ->
            File(dir(context), safe).outputStream().use { input.copyTo(it, 1 shl 16) }
        } ?: throw IOException(tr("Datei nicht lesbar", "File not readable"))
        safe
    }
}
