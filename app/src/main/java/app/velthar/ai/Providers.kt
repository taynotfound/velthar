package app.velthar.ai

import app.velthar.data.tr

import app.velthar.data.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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

/**
 * retryable = another provider may succeed (rate limit, outage, missing setup).
 * cooldownMs > 0 = skip this provider for a while instead of hitting it again on every message.
 */
/** waitMs > 0 = a short per-minute limit: worth waiting that long and trying again instead of failing. */
class LlmException(msg: String, val retryable: Boolean = false, val cooldownMs: Long = 0, val waitMs: Long = 0) : Exception(msg)

/** Cooldown for a failed HTTP status. */
fun cooldownFor(code: Int): Long = when (code) {
    429 -> 5 * 60_000L                 // rate / free-tier limit
    401, 402, 403 -> 60 * 60_000L      // bad key, no credits, forbidden
    in 500..599 -> 2 * 60_000L         // outage
    else -> 0L
}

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
    /** Our server: no key, no account. The OpenRouter key lives on the server (server/ in this repo). */
    val VELTHAR get() = ProviderDef(
        "velthar", tr("Velthar-Server", "Velthar server"),
        tr("Läuft sofort, ohne Konto und ohne Schlüssel. Faire Tageslimits pro Gerät; Chats werden nicht gespeichert oder mitgelesen.",
            "Works right away, no account, no key. Fair daily limits per device; chats are neither stored nor logged."),
        VeltharApi.V1, "velthar", needsKey = false,
    )
    val OPENROUTER get() = ProviderDef(
        "openrouter", "OpenRouter", tr("Kostenlose Modelle (Endung :free) mit Tageslimit. \"openrouter/free\" wählt automatisch ein freies Modell.", "Free models (ending in :free) with a daily limit. \"openrouter/free\" picks a free model automatically."),
        "https://openrouter.ai/api/v1", "openrouter/free", "https://openrouter.ai/keys",
    )
    /** Keyless free cloud (Pollinations): lets a new player start in seconds. Weaker model, public service – said plainly. */
    val FREE get() = ProviderDef(
        "free", tr("Gratis-Cloud (ohne Konto)", "Free cloud (no account)"),
        tr("Sofort loslegen ohne Schlüssel über Pollinations. Schwächeres Modell, Tageslimits möglich, und deine Nachrichten gehen an einen öffentlichen Gratis-Dienst – für Privates lieber OpenRouter oder die Handy-KI.",
            "Start right away without a key via Pollinations. Weaker model, possible limits, and your messages go to a public free service – for private chats prefer OpenRouter or the on-phone AI."),
        "https://text.pollinations.ai/openai", "openai-fast", needsKey = false,
    )
    val GEMINI get() = ProviderDef(
        "gemini", "Google Gemini", tr("Kostenloser Tarif mit Tageslimit. Achtung: Im Gratis-Tarif darf Google Eingaben zur Verbesserung nutzen.", "Free tier with a daily limit. Note: on the free tier Google may use your inputs to improve its models."),
        "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-flash-lite-latest", "https://aistudio.google.com/apikey",
    )
    val GROQ get() = ProviderDef(
        "groq", "Groq", tr("Sehr schnell, kostenloser Tarif mit Limits.", "Very fast, free tier with limits."),
        "https://api.groq.com/openai/v1", "llama-3.1-8b-instant", "https://console.groq.com/keys",
    )
    val CUSTOM get() = ProviderDef(
        "custom", tr("Eigener Server", "Own server"), tr("Jeder OpenAI-kompatible Server, z. B. Ollama oder LM Studio auf deinem PC (http://192.168.x.x:11434/v1).", "Any OpenAI-compatible server, e.g. Ollama or LM Studio on your PC (http://192.168.x.x:11434/v1)."),
        "http://192.168.0.10:11434/v1", "llama3.2", needsKey = false,
    )
    val LOCAL get() = ProviderDef("local", tr("Auf dem Handy", "On the phone"), tr("Läuft komplett offline auf dem Gerät. Kostenlos, privat, kein Datenverbrauch. Schwächer als Cloud-Modelle.", "Runs fully offline on the device. Free, private, no data usage. Weaker than cloud models."), needsKey = false)
    val ANTHROPIC get() = ProviderDef("anthropic", "Claude (Anthropic)", tr("Beste Qualität, kostet API-Guthaben (Haiku 5.5 ≈ 0,05 ct pro Nachricht).", "Best quality, costs API credit (Haiku 5.5 ≈ 0.05 ct per message)."), keyUrl = "https://console.anthropic.com")

    val ALL get() = listOf(VELTHAR, OPENROUTER, FREE, GEMINI, GROQ, LOCAL, CUSTOM, ANTHROPIC)
    fun byId(id: String) = ALL.first { it.id == id }
    val DEFAULT_ORDER = ALL.map { it.id }
}

/**
 * Removes a reasoning model's thinking from a reply: <think>…</think>, a lone </think> whose opening tag
 * was in the prompt template, and an unclosed <think> when the token budget ran out mid-thought.
 */
fun stripReasoning(text: String): String {
    var s = text.replace(Regex("<think>.*?</think>", RegexOption.DOT_MATCHES_ALL), "")
    s.lastIndexOf("</think>").takeIf { it >= 0 }?.let { s = s.substring(it + "</think>".length) }
    s.indexOf("<think>").takeIf { it >= 0 }?.let { s = s.substring(0, it) }
    return s.trim()
}

/**
 * A provider's billing notice that arrives as a normal reply (Pollinations: "more than your balance … top up").
 * It is an outage, not story text: the next provider must answer instead.
 */
fun isProviderNotice(text: String): Boolean =
    // The billing link never belongs in a story, however long the reply around it is (hidden reasoning, tags).
    text.contains("enter.pollinations.ai", ignoreCase = true) ||
        text.length < 1500 && Regex("more than your balance|isn.t your Pollinations account", RegexOption.IGNORE_CASE).containsMatchIn(text)

/** The readable part of a failed HTTP body: the API's error message, or a proxy's HTML error page cut to its title. */
fun errorText(body: String): String =
    runCatching {
        Json.parseToJsonElement(body).jsonObject["error"]?.let { e ->
            (e as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull ?: e.toString()
        }
    }.getOrNull()
        ?: Regex("<title>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(body)?.groupValues?.get(1)?.trim()
        ?: body.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim().take(200)

/** Characters the keyless Pollinations API accepts per request (system + messages), with a margin. */
const val FREE_LIMIT = 15_000

/** OpenRouter, Gemini, Groq, Ollama, LM Studio … all speak the OpenAI chat-completions format. */
class OpenAiCompatProvider(
    private val def: ProviderDef,
    private val cfg: ProviderConfig,
    /** For our server: "no_claude" keeps love scenes away from Claude, whose rules don't allow them; "explicit" is only accepted from approved phones. */
    private val mark: String? = null,
) : LlmProvider {
    override val id = def.id
    override val label = def.label
    private val base get() = cfg.baseUrl.ifBlank { def.baseUrl }.trimEnd('/')
    // Pollinations broke its own "openai" alias (400 "Invalid model"); a saved "openai" means the default.
    private val model get() = cfg.model.ifBlank { def.defaultModel }.let { if (def.id == "free" && it == "openai") def.defaultModel else it }

    override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String =
        withContext(Dispatchers.IO) {
            if (def.needsKey && cfg.apiKey.isBlank()) throw LlmException("${def.label}: " + tr("kein API-Schlüssel", "no API key"), retryable = true)
            // The keyless cloud refuses requests over 16000 characters: fit the prompt by sections, keep the newest turns.
            val dyn = if (def.id == "free") dynamicContext?.take(3000) else dynamicContext
            val talk = if (def.id == "openrouter" && app.velthar.game.Grown.isClaude(model)) app.velthar.game.Grown.apart(history) else history
            val sort = mark ?: if (def.id == "velthar" && app.velthar.game.Grown.warm(history)) "no_claude" else null
            val (sys, hist) = if (def.id == "free") PromptFit.fitAll(system, history, FREE_LIMIT - (dyn?.length ?: 0)) else system to talk
            val msgs = buildJsonArray {
                add(buildJsonObject { put("role", "system"); put("content", sys) })
                normalizeTurns(hist, dyn).forEach { (role, text) ->
                    add(buildJsonObject { put("role", role); put("content", text) })
                }
            }
            val body = buildJsonObject {
                put("model", model)
                put("messages", msgs)
                put("max_tokens", maxTokens)
                put("temperature", 0.85)
                sort?.let { put(it, true) }
                // Free "auto" picks are often reasoning models that would spend the whole token budget thinking.
                if (def.id == "openrouter" || def.id == "velthar") putJsonObject("reasoning") { put("enabled", false); put("exclude", true) }
            }
            val resp = try { http("POST", "$base/chat/completions", body.toString()) } catch (e: LlmException) {
                // Some free models refuse "reasoning off": ask again with the thinking hidden and room for it.
                if (def.id != "openrouter" || !e.message.orEmpty().contains("reasoning is mandatory", true)) throw e
                http("POST", "$base/chat/completions", JsonObject(body + mapOf(
                    "reasoning" to buildJsonObject { put("exclude", true) },
                    "max_tokens" to JsonPrimitive(maxOf(maxTokens, 1500L)))).toString())
            }
            val o = Json.parseToJsonElement(resp).jsonObject
            val choice = o["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?: throw LlmException("${def.label}: " + tr("leere Antwort", "empty reply"), retryable = true)
            val content = choice["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (isProviderNotice(content)) throw LlmException("${def.label}: " + tr("Guthaben des Anbieters ist aufgebraucht", "the provider is out of credit"), retryable = true, cooldownMs = cooldownFor(402))
            stripReasoning(content)
                .ifBlank { throw LlmException("${def.label}: " + tr("leere Antwort", "empty reply"), retryable = true) }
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
        val c = (app.velthar.ai.Net.open(URL(url)) as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 180_000
            setRequestProperty("Content-Type", "application/json")
            if (cfg.apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
            if (def.id == "openrouter") setRequestProperty("X-Title", "Velthar")
            if (def.id == "velthar") setRequestProperty("X-Velthar-Device", VeltharApi.deviceId)
            if (def.id == "velthar") VeltharApi.testKey?.let { setRequestProperty("X-Velthar-Test", it) }
            doOutput = body != null
        }
        try {
            body?.let { c.outputStream.use { os -> os.write(it.toByteArray()) } }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = errorText(text)
                // 400 too: a model alias the service itself broke ("Invalid model") must not end the whole chain.
                val retry = code == 429 || code >= 500 || code in 400..404
                // The Velthar server's per-minute limit ("rate_minute") clears in seconds – not a 5-minute ban.
                val minute = code == 429 && "rate_minute" in text
                // The keyless cloud's "1 reply every 45 seconds" comes as 402: a short pause, not an hour without credit.
                val freeLimit = code == 402 && "FREE_LIMIT" in text
                val why = if (def.id != "velthar" || mark != "explicit") null else when { "not_approved" in text -> tr("Dein Handy ist für explizite Szenen nicht freigegeben. Frag unter System → Filter an oder stell auf „Sinnlich“.", "Your phone isn't approved for explicit scenes. Ask under System → Filters or switch to “Sensual”.")
                    code == 451 -> tr("Das gibt es hier nicht: niemand unter 18, nichts unter Zwang. Schreib deine Nachricht um.", "That doesn't exist here: nobody under 18, nothing by force. Rewrite your message.")
                    code == 402 -> tr("Das Guthaben des Servers für explizite Szenen ist leer.", "The server's credit for explicit scenes is empty."); "rate_day" in text -> tr("Für heute ist das Budget für explizite Szenen aufgebraucht. Morgen geht es weiter, „Sinnlich“ geht immer.", "Today's budget for explicit scenes is used up. It goes on tomorrow; “Sensual” always works."); else -> null }
                if (why != null) throw LlmException(why, retryable = true)
                throw LlmException("${def.label} ($code): $msg", retryable = retry, cooldownMs = if (minute) 20_000L else if (freeLimit) 45_000L else cooldownFor(code), waitMs = if (minute) 20_000L else 0L)
            }
            return text
        } catch (e: IOException) {
            throw LlmException("${def.label}: " + tr("Netzwerkfehler", "network error") + " (${e.message})", retryable = true)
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
 * Tries the providers in order. If one fails with a retryable error (free-tier limit,
 * offline, no key), the next one answers instead. Providers that just hit a limit are
 * put on a cooldown and skipped, so later messages don't waste a round-trip on them.
 */
class ProviderRouter(
    private val providers: List<LlmProvider>,
    private val fallback: Boolean,
    /** These providers may read what was written while explicit scenes were on; everybody else gets it blanked. */
    private val trusted: Boolean = false,
    private val none: String? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) : LlmProvider {
    override val id = "router"
    override val label = providers.joinToString(" → ") { it.label }
    var lastUsed: String? = null
        private set
    /** Called before each provider is tried (the busy bar says when the slow on-phone model takes over). */
    var onTry: (LlmProvider) -> Unit = {}

    override suspend fun complete(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?): String =
        app.velthar.game.Grown.let { g -> if (trusted) attempt(system, history, effort, maxTokens, dynamicContext, retried = false)
            else attempt(g.clean(system), g.clean(history).map { m -> m.copy(text = g.clean(m.text)) }, effort, maxTokens, dynamicContext?.let(g::clean), retried = false) }

    private suspend fun attempt(system: String, history: List<ChatMessage>, effort: String, maxTokens: Long, dynamicContext: String?, retried: Boolean): String {
        if (providers.isEmpty()) throw LlmException(none ?: tr("Kein KI-Anbieter eingerichtet. System → KI-Anbieter öffnen (kostenlos: OpenRouter oder Modell aufs Handy laden).", "No AI provider set up. Open System → AI providers (free: OpenRouter or download a model to the phone)."))
        val now = clock()
        // Cooling-down providers go last instead of being dropped: one 503 from the main server must not leave
        // only a weak fallback (Pollinations: one reply per 45 s) for the next minutes.
        val (ready, cooling) = providers.partition { (cooldowns[it.id] ?: 0) <= now }
        val ordered = ready + cooling
        val errors = mutableListOf<String>()
        var salvaged: String? = null
        var wait = 0L
        for (p in ordered) {
            try {
                onTry(p)
                // Detached, so a cancel or timeout returns at once even while a blocking call
                // (HTTP read, the on-device model) is still running; its late result is dropped.
                val r = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).async {
                    p.complete(system, history, effort, maxTokens, dynamicContext)
                }.await()
                // A reply that collapsed into a loop ("e ee eee …") counts as a failure: the next provider tries.
                if (Degenerate.isBroken(r)) {
                    salvaged = salvaged ?: Degenerate.salvage(r)
                    errors += "${p.label}: " + tr("Antwort war kaputt (Wiederholungsschleife)", "reply was broken (repetition loop)")
                    continue
                }
                cooldowns.remove(p.id)
                lastUsed = p.label
                return r
            } catch (e: LlmException) {
                errors += e.message.orEmpty()
                if (e.cooldownMs > 0) cooldowns[p.id] = clock() + e.cooldownMs
                if (e.waitMs > 0) wait = if (wait == 0L) e.waitMs else minOf(wait, e.waitMs)
                if (!fallback || !e.retryable) throw LlmException(errors.joinToString("\n"))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: Exception) {
                // Unexpected reply format (an HTML error page, broken JSON …): let the next provider try.
                errors += "${p.label}: ${e.message ?: e.javaClass.simpleName}"
                if (!fallback) throw LlmException(errors.joinToString("\n"))
            }
        }
        // Nothing clean came back: the readable start of a broken reply is better than an error.
        salvaged?.let { return it }
        // Only a short "slow down": wait it out once and try again, the player just sees a slower reply.
        if (wait > 0 && !retried) {
            kotlinx.coroutines.delay(wait); cooldowns.clear()
            return attempt(system, history, effort, maxTokens, dynamicContext, retried = true)
        }
        val head = if (wait > 0) tr("Gerade zu viele Nachrichten auf einmal – warte eine Minute und tipp dann auf ↻.\n\nDetails:\n", "Too many messages at once – wait a minute, then tap ↻.\n\nDetails:\n")
            else if (errors.any { Regex("\\(5\\d\\d\\)").containsMatchIn(it) }) tr("Die KI hat gerade einen Aussetzer, das liegt nicht an dir. Warte eine Minute und versuch es dann noch einmal.\n\nDetails:\n", "The AI is having a hiccup, it's not your fault. Wait a minute, then try again.\n\nDetails:\n")
            else tr("Alle Anbieter fehlgeschlagen:\n", "All providers failed:\n")
        throw LlmException(head + errors.joinToString("\n"))
    }

    companion object {
        /** Shared across routers: provider id → time until which it is skipped. */
        val cooldowns = java.util.concurrent.ConcurrentHashMap<String, Long>()
    }
}
