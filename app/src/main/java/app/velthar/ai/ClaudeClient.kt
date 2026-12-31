package app.velthar.ai

import app.velthar.data.tr

import app.velthar.data.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Claude via the Messages API over plain HTTP. (The official Java SDK pulled in ~40 MB of
 * dependencies and made the APK slow to install; this app only needs one endpoint.)
 */
class ClaudeClient(private val apiKey: String, private val model: String) : LlmProvider {
    override val id = "anthropic"
    override val label = "Claude"

    override suspend fun complete(
        system: String,
        history: List<ChatMessage>,
        effort: String,
        maxTokens: Long,
        dynamicContext: String?,
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw LlmException("Claude: " + tr("kein API-Schlüssel", "no API key"), retryable = true)
        val withFallback = model.startsWith("claude-opus") || model.startsWith("claude-sonnet")
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", maxTokens)
            // Stable system prompt marked for prompt caching; changing data goes into the last user turn.
            putJsonArray("system") {
                addJsonObject {
                    put("type", "text"); put("text", system)
                    putJsonObject("cache_control") { put("type", "ephemeral") }
                }
            }
            putJsonObject("output_config") { put("effort", if (effort in setOf("low", "medium", "high")) effort else "low") }
            // Server-side refusal fallback (not offered for Haiku).
            if (withFallback) put("fallbacks", "default")
            putJsonArray("messages") {
                normalizeTurns(app.velthar.game.Grown.apart(history), dynamicContext).forEach { (role, text) ->
                    addJsonObject { put("role", role); put("content", text) }
                }
            }
        }

        val c = (app.velthar.ai.Net.open(URL("https://api.anthropic.com/v1/messages")) as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 300_000
            doOutput = true
            setRequestProperty("content-type", "application/json")
            setRequestProperty("x-api-key", apiKey)
            setRequestProperty("anthropic-version", "2026-10-21")
            if (withFallback) setRequestProperty("anthropic-beta", "server-side-fallback-2026-07-01")
        }
        try {
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching {
                    Json.parseToJsonElement(text).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                }.getOrNull() ?: text.take(200)
                // 400 is also returned for "credit balance too low": let the next provider answer.
                val cd = if (code == 400 && msg.contains("credit", true)) cooldownFor(402) else cooldownFor(code)
                throw LlmException("Claude ($code): $msg", retryable = code != 400 || cd > 0, cooldownMs = cd)
            }
            val o = Json.parseToJsonElement(text).jsonObject
            val out = o["content"]?.jsonArray.orEmpty()
                .filter { it.jsonObject["type"]?.jsonPrimitive?.content == "text" }
                .joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }.trim()
            val stop = o["stop_reason"]?.jsonPrimitive?.contentOrNull
            if (stop == "refusal" && out.isBlank()) throw LlmException(tr("Claude hat diese Szene abgelehnt.", "Claude declined this scene."), retryable = true)
            out.ifBlank { throw LlmException("Claude: " + tr("leere Antwort", "empty reply"), retryable = true) }
        } catch (e: IOException) {
            throw LlmException("Claude: " + tr("Netzwerkfehler", "network error") + " (${e.message})", retryable = true)
        } finally { c.disconnect() }
    }

    companion object {
        const val CHEAP_MODEL = "claude-haiku-5-5"
        val MODELS get() = listOf(
            "claude-haiku-5-5" to tr("Claude Haiku 5.5 – am günstigsten (Standard)", "Claude Haiku 5.5 – cheapest (default)"),
            "claude-sonnet-5-5" to tr("Claude Sonnet 5.5 – ca. 20× teurer", "Claude Sonnet 5.5 – about 20× pricier"),
            "claude-opus-5-5" to tr("Claude Opus 5.5 – ca. 40× teurer", "Claude Opus 5.5 – about 40× pricier"),
        )
    }
}
