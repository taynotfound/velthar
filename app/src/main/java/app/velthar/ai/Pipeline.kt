package app.velthar.ai

import app.velthar.data.ChatMessage
import app.velthar.data.GameState
import kotlinx.serialization.json.*

/**
 * "KI schreibt andere KI an": Drehbuch → Autor → Stil → Abgleich.
 * With pipeline disabled, only the author call runs (faster, cheaper).
 */
class Pipeline(private val claude: ClaudeClient, private val usePipeline: Boolean, private val effort: String) {

    var onStage: (String) -> Unit = {}

    suspend fun run(system: String, history: List<ChatMessage>, maxTokens: Long): String {
        if (!usePipeline) {
            onStage("Antwort wird geschrieben…")
            return claude.complete(system, history, effort, maxTokens)
        }
        val transcript = history.takeLast(12).joinToString("\n") { "${if (it.role == "user") "SPIELER" else "FIGUR/ERZÄHLER"}: ${it.text}" }

        onStage("Drehbuch-KI plant die Szene…")
        val plan = claude.complete(
            Prompts.directorSystem(system),
            listOf(ChatMessage("user", "Verlauf:\n$transcript\n\nPlane die nächste Antwort.")),
            "low", 800,
        )

        onStage("Autoren-KI schreibt…")
        val draft = claude.complete(Prompts.writerSystem(system, plan), history, effort, maxTokens)

        onStage("Stil-KI verfeinert…")
        val styled = claude.complete(
            Prompts.stylistSystem(system),
            listOf(ChatMessage("user", "Entwurf:\n$draft")),
            "low", maxTokens,
        )

        onStage("Abgleich-KI prüft Charakter & Welt…")
        return claude.complete(
            Prompts.overseerSystem(system),
            listOf(ChatMessage("user", "Verlauf:\n$transcript\n\nEntwurf:\n$styled")),
            "low", maxTokens,
        )
    }
}

/** Parsed model output. */
data class Parsed(
    val text: String,
    val thoughts: String?,
    val options: List<String>,
    val affectionDelta: Int,
    val state: GameState?,
    val xp: Map<String, Int>,
)

object OutputParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(raw: String, previous: GameState? = null): Parsed {
        var s = raw
        val thoughts = Regex("<thoughts>(.*?)</thoughts>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()
        s = s.replace(Regex("<thoughts>.*?</thoughts>", RegexOption.DOT_MATCHES_ALL), "")

        val aff = Regex("<affection>\\s*([+-]?\\d+)\\s*</affection>").find(s)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        s = s.replace(Regex("<affection>.*?</affection>", RegexOption.DOT_MATCHES_ALL), "")

        var state: GameState? = null
        val xp = mutableMapOf<String, Int>()
        Regex("<state>(.*?)</state>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.let { body ->
            try {
                val o = json.parseToJsonElement(body.trim()).jsonObject
                val base = previous ?: GameState()
                fun str(k: String, d: String) = o[k]?.jsonPrimitive?.contentOrNull ?: d
                fun list(k: String, d: List<String>) = (o[k] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: d
                state = base.copy(
                    location = str("location", base.location),
                    time = str("time", base.time),
                    weather = str("weather", base.weather),
                    health = str("health", base.health),
                    gold = o["gold"]?.jsonPrimitive?.intOrNull ?: base.gold,
                    inventory = list("inventory", base.inventory),
                    relations = (o["relations"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.content } ?: base.relations,
                    quests = list("quests", base.quests),
                    knowledge = list("knowledge", base.knowledge),
                    obligations = list("obligations", base.obligations),
                )
                (o["xp"] as? JsonObject)?.forEach { (k, v) -> v.jsonPrimitive.intOrNull?.let { xp[k] = it.coerceIn(0, 2) } }
            } catch (_: Exception) { }
        }
        s = s.replace(Regex("<state>.*?</state>", RegexOption.DOT_MATCHES_ALL), "")

        val options = mutableListOf<String>()
        val lines = s.lines().filter { line ->
            val m = Regex("^\\s*(?:[-*\\d.)]*\\s*)?OPTION:\\s*(.+)$", RegexOption.IGNORE_CASE).find(line)
            if (m != null) { options += m.groupValues[1].trim(); false } else true
        }
        return Parsed(lines.joinToString("\n").trim(), thoughts, options, aff.coerceIn(-5, 5), state, xp)
    }
}
