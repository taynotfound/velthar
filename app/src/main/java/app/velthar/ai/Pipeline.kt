package app.velthar.ai

import app.velthar.data.tr

import app.velthar.data.ChatMessage
import app.velthar.data.GameState
import kotlinx.serialization.json.*

/**
 * "KI schreibt andere KI an": Drehbuch → Autor → Stil & Abgleich.
 * Cost-optimised: helper stages run on the cheapest configured model at low effort with
 * small output limits and only a short transcript. With the pipeline off (default) only
 * the author call runs.
 */
class Pipeline(
    private val claude: LlmProvider,
    private val helper: LlmProvider,
    private val usePipeline: Boolean,
    private val effort: String,
) {

    var onStage: (String) -> Unit = {}

    suspend fun run(system: String, dynamic: String?, history: List<ChatMessage>, maxTokens: Long): String {
        if (!usePipeline) {
            onStage(tr("Antwort wird geschrieben…", "Writing reply…"))
            return claude.complete(system, history, effort, maxTokens, dynamic)
        }
        val transcript = history.takeLast(6).joinToString("\n") { "${if (it.role == "user") "SPIELER" else "FIGUR/ERZÄHLER"}: ${it.text.take(600)}" }
        val dyn = dynamic?.let { "\n[$it]" }.orEmpty()

        onStage(tr("Drehbuch-KI plant die Szene…", "Script AI plans the scene…"))
        val plan = helper.complete(
            Prompts.directorSystem(system),
            listOf(ChatMessage("user", "Verlauf:\n$transcript$dyn\n\nPlane die nächste Antwort in max. 5 kurzen Stichpunkten.")),
            "low", 250,
        )

        onStage(tr("Autoren-KI schreibt…", "Author AI writes…"))
        val draft = claude.complete(system, history, effort, maxTokens, listOfNotNull(dynamic, "DREHBUCH: $plan").joinToString("\n"))

        onStage(tr("Stil- & Abgleich-KI prüft…", "Style & review AI checks…"))
        return helper.complete(
            Prompts.overseerSystem(system),
            listOf(ChatMessage("user", "Verlauf:\n$transcript$dyn\n\nEntwurf:\n$draft")),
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
    val inventory: List<String>? = null,                              // companion chat: new complete item list
    val companionItems: Map<String, List<String>> = emptyMap(),       // story: companion name -> complete item list
    val playerInventory: List<String>? = null,                        // companion chat: player's new complete item list
    val milestone: String? = null,                                    // companion chat: relationship milestone reached
    val facts: List<String> = emptyList(),                            // companion chat: new facts about the player
    val bond: Map<String, Int> = emptyMap(),                          // story: companion name -> affection change
    val storyMilestones: Map<String, String> = emptyMap(),            // story: companion name -> milestone
)

object OutputParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(raw: String, previous: GameState? = null): Parsed {
        var s = raw
        val thoughts = Regex("<thoughts>(.*?)</thoughts>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()
        s = s.replace(Regex("<thoughts>.*?</thoughts>", RegexOption.DOT_MATCHES_ALL), "")

        val aff = Regex("<affection>\\s*([+-]?\\d+)\\s*</affection>").find(s)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        s = s.replace(Regex("<affection>.*?</affection>", RegexOption.DOT_MATCHES_ALL), "")

        fun itemList(tag: String): List<String>? {
            val body = Regex("<$tag>(.*?)</$tag>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim() ?: return null
            s = s.replace(Regex("<$tag>.*?</$tag>", RegexOption.DOT_MATCHES_ALL), "")
            return try {
                json.parseToJsonElement(body).jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
            } catch (_: Exception) {
                body.trim('[', ']').split(',', '\n').map { it.trim().trim('"', '-', ' ') }.filter { it.isNotEmpty() }
            }
        }
        val playerInventory = itemList("player_inventory")
        val milestone = Regex("<milestone>(.*?)</milestone>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        val facts = Regex("<fact>(.*?)</fact>", RegexOption.DOT_MATCHES_ALL).findAll(s).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.toList()
        s = s.replace(Regex("<(milestone|fact)>.*?</\\1>", RegexOption.DOT_MATCHES_ALL), "")
        val inventory = itemList("inventory")

        var state: GameState? = null
        val xp = mutableMapOf<String, Int>()
        val companionItems = mutableMapOf<String, List<String>>()
        val bond = mutableMapOf<String, Int>()
        val storyMilestones = mutableMapOf<String, String>()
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
                    conflict = str("conflict", base.conflict),
                    act = o["act"]?.jsonPrimitive?.intOrNull?.coerceIn(1, 3) ?: base.act,
                    beat = str("beat", base.beat),
                    // NPCs and factions are merged: the model only sends new or changed entries.
                    npcs = base.npcs + ((o["npcs"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.content }.orEmpty()),
                    factions = base.factions + ((o["factions"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.content }.orEmpty()),
                )
                (o["bond"] as? JsonObject)?.forEach { (n, v) -> v.jsonPrimitive.intOrNull?.let { bond[n] = it.coerceIn(-3, 3) } }
                (o["milestones"] as? JsonObject)?.forEach { (n, v) -> v.jsonPrimitive.contentOrNull?.takeIf { it.isNotBlank() }?.let { storyMilestones[n] = it } }
                (o["companions"] as? JsonObject)?.forEach { (name, v) ->
                    (v as? JsonArray)?.let { arr -> companionItems[name] = arr.mapNotNull { it.jsonPrimitive.contentOrNull } }
                }
                (o["xp"] as? JsonObject)?.forEach { (k, v) -> v.jsonPrimitive.intOrNull?.let { xp[k] = it.coerceIn(0, 2) } }
            } catch (_: Exception) { }
        }
        s = s.replace(Regex("<state>.*?</state>", RegexOption.DOT_MATCHES_ALL), "")

        val options = mutableListOf<String>()
        val lines = s.lines().filter { line ->
            val m = Regex("^\\s*(?:[-*\\d.)]*\\s*)?OPTION:\\s*(.+)$", RegexOption.IGNORE_CASE).find(line)
            if (m != null) { options += m.groupValues[1].trim(); false } else true
        }
        return Parsed(lines.joinToString("\n").trim(), thoughts, options, aff.coerceIn(-5, 5), state, xp, inventory, companionItems, playerInventory, milestone, facts, bond, storyMilestones)
    }
}
