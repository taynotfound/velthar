package app.velthar.ai

import app.velthar.data.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Common interface for every AI backend (cloud APIs and the on-device model). */
interface LlmProvider {
    val id: String
    val label: String
    suspend fun complete(
        system: String,
        history: List<ChatMessage>,
        effort: String = "low",
        maxTokens: Long = 1000,
        dynamicContext: String? = null,
    ): String
}

/** retryable = another provider may succeed (rate limit, outage, missing setup). */
class LlmException(msg: String, val retryable: Boolean = false) : Exception(msg)

@Serializable
data class ProviderConfig(
    val enabled: Boolean = false,
    val apiKey: String = "",
    val model: String = "",
    val baseUrl: String = "",
)

data class ProviderDef(
    val id: String,
    val label: String,
    val note: String,
    val baseUrl: String = "",
    val defaultModel: String = "",
    val keyUrl: String = "",
    val needsKey: Boolean = true,
)

object ProviderDefs {
    val OPENROUTER = ProviderDef(
        "openrouter", "OpenRouter", "Kostenlose Modelle (Endung :free) mit Tageslimit. \"openrouter/free\" wählt automatisch ein freies Modell.",
        "https://openrouter.ai/api/v1", "openrouter/free", "https://openrouter.ai/keys",
    )
    val GEMINI = ProviderDef(
        "gemini", "Google Gemini", "Kostenloser Tarif mit Tageslimit. Achtung: Im Gratis-Tarif darf Google Eingaben zur Verbesserung nutzen.",
        "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-flash-lite-latest", "https://aistudio.google.com/apikey",
    )
    val GROQ = ProviderDef(
        "groq", "Groq", "Sehr schnell, kostenloser Tarif mit Limits.",
        "https://api.groq.com/openai/v1", "llama-3.1-8b-instant", "https://console.groq.com/keys",
    )
    val CUSTOM = ProviderDef(
        "custom", "Eigener Server", "Jeder OpenAI-kompatible Server, z. B. Ollama oder LM Studio auf deinem PC (http://192.168.x.x:11434/v1).",
        "http://192.168.0.10:11434/v1", "llama3.2", needsKey = false,
    )
    val LOCAL = ProviderDef("local", "Auf dem Handy", "Läuft komplett offline auf dem Gerät. Kostenlos, privat, kein Datenverbrauch. Schwächer als Cloud-Modelle.", needsKey = false)
    val ANTHROPIC = ProviderDef("anthropic", "Claude (Anthropic)", "Beste Qualität, kostet API-Guthaben (Haiku 5.5 ≈ 0,05 ct pro Nachricht).", keyUrl = "https://console.anthropic.com")

    val ALL = listOf(OPENROUTER, GEMINI, GROQ, LOCAL, CUSTOM, ANTHROPIC)
    fun byId(id: String) = ALL.first { it.id == id }
    val DEFAULT_ORDER = ALL.map { it.id }
}

/** OpenRouter, Gemini, Groq, Ollama, LM Studio … all speak the OpenAI chat-completions format. */
class OpenAiCompatProvider(
    private val def: ProviderDef,
    private val cfg: ProviderConfig,
) : LlmProvider {
    override val id = def.id
    override val label = def.label
    private val base get() = cfg.baseUrl.ifBlank { def.baseUrl }.trimEnd('/')
    private val model get() = cfg.model.ifBlank { def.defaultModel }

    override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String =
        withContext(Dispatchers.IO) {
            if (def.needsKey && cfg.apiKey.isBlank()) throw LlmException("${def.label}: kein API-Schlüssel", retryable = true)
            val msgs = buildJsonArray {
                add(buildJsonObject { put("role", "system"); put("content", system) })
                normalizeTurns(history, dynamicContext).forEach { (role, text) ->
                    add(buildJsonObject { put("role", role); put("content", text) })
                }
            }
            val body = buildJsonObject {
                put("model", model)
                put("messages", msgs)
                put("max_tokens", maxTokens)
                put("temperature", 0.85)
            }
            val resp = http("POST", "$base/chat/completions", body.toString())
            val o = Json.parseToJsonElement(resp).jsonObject
            val choice = o["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?: throw LlmException("${def.label}: leere Antwort", retryable = true)
            val content = choice["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
            // Some reasoning models wrap thoughts in <think>…</think>; strip them.
            content.replace(Regex("<think>.*?</think>", RegexOption.DOT_MATCHES_ALL), "").trim()
                .ifBlank { throw LlmException("${def.label}: leere Antwort", retryable = true) }
        }

    /** Lists model ids; for OpenRouter only the free ones. */
    suspend fun listModels(): List<String> = withContext(Dispatchers.IO) {
        val o = Json.parseToJsonElement(http("GET", "$base/models", null)).jsonObject
        val data = o["data"]?.jsonArray.orEmpty()
        data.mapNotNull { m ->
            val obj = m.jsonObject
            val mid = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            if (def.id == "openrouter") {
                val p = obj["pricing"]?.jsonObject
                val free = p?.get("prompt")?.jsonPrimitive?.contentOrNull == "0" && p["completion"]?.jsonPrimitive?.contentOrNull == "0"
                val text = obj["architecture"]?.jsonObject?.get("output_modalities")?.jsonArray
                    ?.any { it.jsonPrimitive.contentOrNull == "text" } ?: true
                if (free && text) mid else null
            } else mid.removePrefix("models/")
        }.sorted()
    }

    private fun http(method: String, url: String, body: String?): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 180_000
            setRequestProperty("Content-Type", "application/json")
            if (cfg.apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
            if (def.id == "openrouter") setRequestProperty("X-Title", "Velthar")
            doOutput = body != null
        }
        try {
            body?.let { c.outputStream.use { os -> os.write(it.toByteArray()) } }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching {
                    Json.parseToJsonElement(text).jsonObject["error"]?.let { e ->
                        (e as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull ?: e.toString()
                    }
                }.getOrNull() ?: text.take(200)
                val retry = code == 429 || code >= 500 || code == 401 || code == 402 || code == 403 || code == 404
                throw LlmException("${def.label} ($code): $msg", retryable = retry)
            }
            return text
        } catch (e: IOException) {
            throw LlmException("${def.label}: Netzwerkfehler (${e.message})", retryable = true)
        } finally { c.disconnect() }
    }
}

/** The API needs alternating turns starting with "user"; merges neighbours, prepends dynamic context. */
fun normalizeTurns(history: List<ChatMessage>, dynamicContext: String?): List<Pair<String, String>> {
    val merged = mutableListOf<Pair<String, String>>()
    for (m in history) {
        val text = m.speaker?.let { s -> if (m.role == "user") "[$s]: ${m.text}" else m.text } ?: m.text
        if (merged.isNotEmpty() && merged.last().first == m.role) {
            merged[merged.lastIndex] = m.role to (merged.last().second + "\n\n" + text)
        } else merged += m.role to text
    }
    if (merged.isEmpty() || merged.first().first != "user") merged.add(0, "user" to "(Beginne.)")
    if (merged.last().first != "user") merged += "user" to "(Fahre fort.)"
    if (dynamicContext != null) merged[merged.lastIndex] = "user" to "[$dynamicContext]\n\n${merged.last().second}"
    return merged
}

/**
 * Tries the enabled providers in the user's order. If one fails with a retryable error
 * (free-tier limit reached, offline, no key), the next one answers instead.
 */
class ProviderRouter(private val providers: List<LlmProvider>, private val fallback: Boolean) : LlmProvider {
    override val id = "router"
    override val label = providers.joinToString(" → ") { it.label }
    var lastUsed: String? = null
        private set

    override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String {
        if (providers.isEmpty()) throw LlmException("Kein KI-Anbieter eingerichtet. System → KI-Anbieter öffnen (kostenlos: OpenRouter oder Modell aufs Handy laden).")
        val errors = mutableListOf<String>()
        for (p in providers) {
            try {
                val r = p.complete(system, history, effort, maxTokens, dynamicContext)
                lastUsed = p.label
                return r
            } catch (e: LlmException) {
                errors += e.message.orEmpty()
                if (!fallback || !e.retryable) throw LlmException(errors.joinToString("\n"))
            }
        }
        throw LlmException("Alle Anbieter fehlgeschlagen:\n" + errors.joinToString("\n"))
    }
}
