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
import com.anthropic.models.messages.CacheControlEphemeral
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.TextBlockParam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration

/** Thin wrapper around the official Anthropic Java SDK. The user's own API key binds the app to their Claude account. */
class ClaudeClient(private val apiKey: String, private val model: String) : LlmProvider {
    override val id = "anthropic"
    override val label = "Claude"


    private val client: AnthropicClient by lazy {
        AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            .timeout(Duration.ofMinutes(5))
            .build()
    }

    override suspend fun complete(
        system: String,
        history: List<ChatMessage>,
        effort: String,
        maxTokens: Long,
        dynamicContext: String?,
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw LlmException("Claude: kein API-Schlüssel", retryable = true)
        val builder = MessageCreateParams.builder()
            .model(model)
            .maxTokens(maxTokens)
            // The system prompt is kept byte-stable so it can be served from the prompt cache
            // (cache reads cost a fraction of normal input). Changing data goes into dynamicContext.
            .systemOfTextBlockParams(listOf(
                TextBlockParam.builder().text(system)
                    .cacheControl(CacheControlEphemeral.builder().build())
                    .build()
            ))
            .outputConfig(OutputConfig.builder().effort(effortOf(effort)).build())
        if (model.startsWith("claude-opus") || model.startsWith("claude-sonnet")) {
            // Server-side refusal fallback (not available for Haiku).
            builder.putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
                .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
        }

        val merged = normalizeTurns(history, dynamicContext)
        for ((role, text) in merged) {
            if (role == "user") builder.addUserMessage(text) else builder.addAssistantMessage(text)
        }

        try {
            val resp = client.messages().create(builder.build())
            val stop = resp.stopReason().map { it.asString() }.orElse("")
            val text = resp.content().mapNotNull { b -> b.text().map { it.text() }.orElse(null) }.joinToString("")
            if (stop == "refusal" && text.isBlank()) {
                throw LlmException("Claude hat diese Szene abgelehnt.", retryable = true)
            }
            text.trim()
        } catch (e: UnauthorizedException) {
            throw LlmException("Claude: API-Schlüssel ungültig", retryable = true, cooldownMs = cooldownFor(401))
        } catch (e: RateLimitException) {
            throw LlmException("Claude: Rate-Limit erreicht", retryable = true, cooldownMs = cooldownFor(429))
        } catch (e: AnthropicServiceException) {
            // 400 "credit balance too low" etc. → let the next provider try
            throw LlmException("Claude ${e.statusCode()}: ${e.message}", retryable = true,
                cooldownMs = if (e.statusCode() == 400) cooldownFor(402) else cooldownFor(e.statusCode()))
        } catch (e: AnthropicIoException) {
            throw LlmException("Claude: Netzwerkfehler (${e.message})", retryable = true)
        }
    }

    private fun effortOf(e: String) = when (e) {
        "low" -> OutputConfig.Effort.LOW
        "high" -> OutputConfig.Effort.HIGH
        else -> OutputConfig.Effort.MEDIUM
    }

    companion object {
        const val CHEAP_MODEL = "claude-haiku-5-5"
        val MODELS = listOf(
            "claude-haiku-5-5" to "Claude Haiku 5.5 – am günstigsten (Standard)",
            "claude-sonnet-5-5" to "Claude Sonnet 5.5 – ca. 20× teurer",
            "claude-opus-5-5" to "Claude Opus 5.5 – ca. 40× teurer",
        )
    }
}
