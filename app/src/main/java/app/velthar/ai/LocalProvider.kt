package app.velthar.ai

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
import java.net.HttpURLConnection
import java.net.URL

data class LocalModelPreset(val label: String, val file: String, val url: String, val sizeGb: Double, val note: String)

/** Runs a .litertlm model fully on the phone via Google's LiteRT-LM runtime. */
class LocalProvider(private val context: Context, private val modelFile: String?, private val useGpu: Boolean) : LlmProvider {
    override val id = "local"
    override val label = "Auf dem Handy"

    override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String =
        withContext(Dispatchers.Default) {
            val file = modelFile?.let { File(LocalModels.dir(context), it) }
            if (file == null || !file.exists()) throw LlmException("Auf dem Handy: kein Modell geladen", retryable = true)
            lock.withLock {
                val engine = engineFor(file.absolutePath)
                // Small on-device context: keep only the most recent turns and trim a huge system prompt.
                val turns = normalizeTurns(history.takeLast(6), dynamicContext)
                val sys = if (system.length > 6000) system.take(6000) + "\n…" else system
                val initial = turns.dropLast(1).map { (role, text) -> if (role == "user") Message.user(text) else Message.model(text) }
                val conv = engine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(sys),
                        initialMessages = initial,
                        samplerConfig = SamplerConfig(40, 0.95, 0.85, 0),
                        maxOutputToken = maxTokens.toInt().coerceAtMost(1024),
                    )
                )
                try {
                    val reply = conv.sendMessage(turns.last().second)
                    reply.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
                        .replace(Regex("<think>.*?</think>", RegexOption.DOT_MATCHES_ALL), "").trim()
                        .ifBlank { throw LlmException("Auf dem Handy: leere Antwort", retryable = true) }
                } catch (e: LlmException) { throw e
                } catch (e: Exception) {
                    throw LlmException("Auf dem Handy: ${e.message}", retryable = true)
                } finally { conv.close() }
            }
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
            throw LlmException("Auf dem Handy: Modell konnte nicht geladen werden (${t.message}). Versuche CPU statt GPU oder ein kleineres Modell.", retryable = true)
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

object LocalModels {
    val PRESETS = listOf(
        LocalModelPreset(
            "Qwen 3.5 – 0,8B (klein)", "Qwen3.5-0.8B_int8.litertlm",
            "https://huggingface.co/litert-community/Qwen3.5-0.8B/resolve/main/Qwen3.5-0.8B_int8.litertlm", 0.96,
            "Schnell, auch auf älteren Handys. Einfache Antworten.",
        ),
        LocalModelPreset(
            "Qwen 3.5 – 2B (mittel)", "Qwen3.5-2B_int8.litertlm",
            "https://huggingface.co/litert-community/Qwen3.5-2B/resolve/main/Qwen3.5-2B_int8.litertlm", 2.12,
            "Guter Kompromiss, ab ca. 6 GB RAM.",
        ),
        LocalModelPreset(
            "Gemma 4 E2B (beste Qualität)", "gemma-4-E2B-it.litertlm",
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm", 2.59,
            "Bestes Deutsch & Rollenspiel, ab ca. 8 GB RAM.",
        ),
    )

    fun dir(context: Context) = File(context.filesDir, "models").apply { mkdirs() }
    fun installed(context: Context): List<String> = dir(context).listFiles()?.filter { it.name.endsWith(".litertlm") }?.map { it.name }.orEmpty()
    fun delete(context: Context, name: String) { LocalProvider.release(); File(dir(context), name).delete() }

    /** Resumable download (Range header) to models/<file>; reports progress 0..1. */
    suspend fun download(context: Context, preset: LocalModelPreset, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val target = File(dir(context), preset.file)
        val part = File(dir(context), preset.file + ".part")
        val have = if (part.exists()) part.length() else 0L
        val c = (URL(preset.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000; readTimeout = 60_000; instanceFollowRedirects = true
            if (have > 0) setRequestProperty("Range", "bytes=$have-")
        }
        try {
            val code = c.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val append = code == 206
            val total = (if (append) have else 0L) + c.contentLengthLong.coerceAtLeast(0)
            var done = if (append) have else 0L
            c.inputStream.use { input ->
                java.io.FileOutputStream(part, append).use { out ->
                    val buf = ByteArray(1 shl 16)
                    var lastReport = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done - lastReport > 4_000_000 && total > 0) { onProgress(done.toFloat() / total); lastReport = done }
                    }
                }
            }
            part.renameTo(target)
            onProgress(1f)
        } finally { c.disconnect() }
    }

    /** Import a .litertlm file the user already has (file picker). */
    suspend fun import(context: Context, uri: Uri, name: String) = withContext(Dispatchers.IO) {
        val safe = name.substringAfterLast('/').ifBlank { "model.litertlm" }.let { if (it.endsWith(".litertlm")) it else "$it.litertlm" }
        context.contentResolver.openInputStream(uri)?.use { input ->
            File(dir(context), safe).outputStream().use { input.copyTo(it, 1 shl 16) }
        } ?: throw IOException("Datei nicht lesbar")
        safe
    }
}
