package app.velthar.ai

import app.velthar.data.ChatMessage
import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration

class ClaudeException(msg: String) : Exception(msg)

/** Thin wrapper around the official Anthropic Java SDK. The user's own API key binds the app to their Claude account. */
class ClaudeClient(private val apiKey: String, private val model: String) {

    private val client: AnthropicClient by lazy {
        AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            .timeout(Duration.ofMinutes(5))
            .build()
    }

    suspend fun complete(
        system: String,
        history: List<ChatMessage>,
        effort: String = "medium",
        maxTokens: Long = 4000,
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw ClaudeException("Kein API-Schlüssel hinterlegt. Bitte in den Einstellungen eintragen.")
        val builder = MessageCreateParams.builder()
            .model(model)
            .maxTokens(maxTokens)
            .system(system)
            .outputConfig(OutputConfig.builder().effort(effortOf(effort)).build())
            // Server-side refusal fallback: routes a declined request to a suitable model.
            .putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
            .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))

        // The API needs alternating turns that start with "user": merge neighbours with the same role.
        val merged = mutableListOf<Pair<String, String>>()
        for (m in history) {
            val text = m.speaker?.let { s -> if (m.role == "user") "[$s]: ${m.text}" else m.text } ?: m.text
            if (merged.isNotEmpty() && merged.last().first == m.role) {
                merged[merged.lastIndex] = m.role to (merged.last().second + "\n\n" + text)
            } else merged += m.role to text
        }
        if (merged.isEmpty() || merged.first().first != "user") merged.add(0, "user" to "(Beginne.)")
        if (merged.last().first != "user") merged += "user" to "(Fahre fort.)"
        for ((role, text) in merged) {
            if (role == "user") builder.addUserMessage(text) else builder.addAssistantMessage(text)
        }

        try {
            val resp = client.messages().create(builder.build())
            val stop = resp.stopReason().map { it.asString() }.orElse("")
            val text = resp.content().mapNotNull { b -> b.text().map { it.text() }.orElse(null) }.joinToString("")
            if (stop == "refusal" && text.isBlank()) {
                throw ClaudeException("Claude hat diese Szene abgelehnt. Formuliere sie anders oder passe die Filter an.")
            }
            text.trim()
        } catch (e: UnauthorizedException) {
            throw ClaudeException("API-Schlüssel ungültig.")
        } catch (e: RateLimitException) {
            throw ClaudeException("Rate-Limit erreicht – kurz warten und erneut versuchen.")
        } catch (e: AnthropicServiceException) {
            throw ClaudeException("API-Fehler ${e.statusCode()}: ${e.message}")
        } catch (e: AnthropicIoException) {
            throw ClaudeException("Netzwerkfehler: ${e.message}")
        }
    }

    private fun effortOf(e: String) = when (e) {
        "low" -> OutputConfig.Effort.LOW
        "high" -> OutputConfig.Effort.HIGH
        else -> OutputConfig.Effort.MEDIUM
    }

    companion object {
        val MODELS = listOf(
            "claude-opus-5-5" to "Claude Opus 5.5 (Standard)",
            "claude-sonnet-5-5" to "Claude Sonnet 5.5 (günstiger)",
            "claude-haiku-5-5" to "Claude Haiku 5.5 (am günstigsten)",
        )
    }
}
