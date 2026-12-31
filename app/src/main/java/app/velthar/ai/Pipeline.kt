package app.velthar.ai

import app.velthar.data.callName
import app.velthar.data.tr

import app.velthar.data.ChatMessage
import app.velthar.data.GameState
import app.velthar.data.Items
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
            // The caller's label stays ("Pim schreibt …"), so it's clear whose reply is running.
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

private val ORDER = Regex("^(Frag|Sag|Flüster|Erzähl)e? (ihn|ihm|sie|ihr)(?=[ ,])(.*)$", RegexOption.IGNORE_CASE)
private val ORDER_EN = Regex("^(Ask|Tell) ((?:him|her)(?=[ ,]).*)$", RegexOption.IGNORE_CASE)
private val THIRD = Regex("(?<!\\p{L})(?:er|sie|ihn|ihm|ihr|sein|ihre|seine)[nmrs]?(?!\\p{L})", RegexOption.IGNORE_CASE)
/** "Ask him whether …" is an order to the player, not something to say to somebody: it becomes what the player does. */
internal fun toThem(idea: String): String { val said = idea.trim('*').trim(); ORDER_EN.find(said)?.destructured?.let { (verb, rest) -> return "*I ${verb.lowercase()} ${rest.trimEnd('.')}.*" }
    val m = ORDER.find(said) ?: return idea; val (verb, who, rest) = m.destructured
    val them = if (THIRD.containsMatchIn(rest)) who.lowercase() else if (verb.equals("frag", true)) "dich" else "dir"
    return "*Ich ${verb.lowercase()}e $them${rest.trimEnd().trimEnd('.')}.*" }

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
    val later: String? = null,                                        // companion chat: line to send if the player is away
    val sources: List<String> = emptyList(),                          // story: section titles the narrator claims to have used
    val rep: Map<String, Int> = emptyMap(),                           // story: reputation changes
    val ideas: List<String> = emptyList(),                            // companion chat: quick replies for the player
    val lived: String? = null,                                        // companion chat: what they did while the player was away
    val song: app.velthar.data.Song? = null,                          // companion chat: a song the musician just wrote
    val outfit: String? = null,                                       // companion chat: what the character wears now (changed in this scene)
    val where: String? = null,                                        // companion chat: where the scene moved to ("getrennt" = parted ways)
    val words: List<Pair<String, String>> = emptyList(),              // live lesson: new words the reply taught (word to meaning)
    val react: String? = null,                                        // companion chat: the emoji they pin to your message
    val fix: String? = null,                                          // live lesson: raw "wrong → right = why", checked by Lessons.parseFix
    val paper: app.velthar.data.Written? = null,                       // story: something written that was found
    val echo: String? = null,                                         // story: which old move came back (game/Echoes.kt)
)

object OutputParser {
    /** The words of a field, also where a model sends a list or an object instead: one odd field must not cost the whole state. */
    private fun JsonElement.words(): String? = when (this) { is JsonPrimitive -> contentOrNull; is JsonArray -> mapNotNull { it.words() }.joinToString(", "); is JsonObject -> values.mapNotNull { it.words() }.joinToString(" · ") }
    /** "14" and "14 Gold" are the new total; "-3" and "+5 Gold" are what changed. */
    internal fun purse(said: String?, had: Int): Int {
        val m = Regex("([+\\-−–]?)\\s*(\\d{1,3}(?:[.,]\\d{3})+(?!\\d)|\\d+)").find(said ?: return had) ?: return had
        val n = m.groupValues[2].filter { it.isDigit() }.toLongOrNull() ?: return had
        return (when (m.groupValues[1]) { "" -> n; "+" -> had + n; else -> had - n }).coerceIn(0, 1_000_000_000).toInt()
    }
    /** `{"title":…, "mood":…, "tempo":…, "minor":…, "motif":[…], "lyrics":…}` – lenient: anything missing is filled in. */
    fun songOf(body: String): app.velthar.data.Song? = runCatching {
        val o = json.parseToJsonElement(body.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()).jsonObject
        fun str(k: String) = o[k]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val title = str("title").trim('"', '„', '“').take(60).ifBlank { return@runCatching null }
        app.velthar.data.Song(title = title, byName = str("by").take(60), mood = str("mood").uppercase(), tempo = str("tempo").toIntOrNull() ?: 0,
            minor = str("minor").equals("true", true), lyrics = str("lyrics").replace("\\n", "\n").take(800), situation = str("about").take(200),
            motif = (o["motif"] as? kotlinx.serialization.json.JsonArray)?.map { it.jsonPrimitive.contentOrNull?.toIntOrNull()?.coerceIn(-7, 14) }?.take(16).orEmpty())
    }.getOrNull()

    /** After tags are cut out: no lone "*" lines, no gaps of blank lines, balanced *actions*, no markdown. */
    fun tidy(text: String): String {
        var t = text
            .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")                           // **bold** → plain (single *…* are actions)
            .replace(Regex("(?m)^\\s*[*-]\\s+(?=\\S)"), "• ")                      // "* item" / "- item" bullets
            .replace(Regex("(?<!\\p{L})(starr(?:t|te|en|ten)) starr(?!\\p{L})"), "$1")          // "starrt starr in die Glut": every model's stutter
            .replace(Regex("(?m)^#{1,4}\\s*"), "")                               // headings
            .replace(Regex("(?<=\\p{Ll}{3}[.!?…])(?=\\p{Lu}\\p{Ll}*[ ,])"), " ")               // "…des Harzes.Ich zögere": the space after a sentence
            .lines().map { it.trimEnd() }.filterNot { it.trim() in setOf("*", "**", "_") }.joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n").trim().replace(Regex("\\s*\\|+$"), "")   // a stray "||" from the notes
        t = trimDangling(t)
        // An action that lost its closing star (it sat on a removed tag line) gets it back.
        if (t.count { it == '*' } % 2 == 1) t = if (t.endsWith("*")) t.dropLast(1).trimEnd() else "$t*"
        // "…Worte.\n*" → the star belongs to the sentence above.
        return t.replace(Regex("\n+\\*$"), "*")
    }

    private val SENTENCE_END = Regex("[.!?…]+[\"“”»«'’)\\]*]*(?=\\s|$)")

    /**
     * A reply that hit the token limit stops mid-sentence ("…wartend, auf die"). Cut it back to the last
     * complete sentence. Endings that are fine (punctuation, a closing star or quote, an emoji) stay as
     * they are; a short casual line without a full stop ("hey du") stays too.
     */
    fun trimDangling(text: String): String {
        val t = text.trimEnd()
        if (t.isEmpty()) return t
        val last = t.last()
        if (!(last.isLetterOrDigit() || last in ",;:")) return t
        val cut = SENTENCE_END.findAll(t).lastOrNull()?.range?.last?.plus(1)
        return when {
            cut != null && cut >= t.length * 0.4 -> t.substring(0, cut).trimEnd()
            t.length > 280 -> t.trimEnd(',', ';', ':', ' ') + " …"
            else -> t
        }
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val LINE_TAGS = setOf("thoughts", "affection", "fact", "later", "milestone", "src", "ideas", "lived", "outfit", "where", "word", "fix", "react")   // thoughts: 1–2 sentences, never the whole reply
    private val BLOCK_TAGS = setOf("inventory", "player_inventory", "state", "song")
    private val ANY_OPEN = Regex("<(${(LINE_TAGS + BLOCK_TAGS).joinToString("|")})>", RegexOption.IGNORE_CASE)

    /**
     * Small and free models often open a tag and never close it ("<fact>Tay mag Katzen" and the reply ends).
     * Without the closing tag the fact, the heart change or the later-line was silently lost. Close it where
     * it obviously ends: one-line tags at the end of their line, block tags at a blank line or the next tag.
     */
    fun closeTags(raw: String): String {
        val sb = StringBuilder(raw)
        var from = 0
        while (true) {
            val m = ANY_OPEN.find(sb, from) ?: break
            val tag = m.groupValues[1].lowercase()
            val bodyStart = m.range.last + 1
            val nextOpen = ANY_OPEN.find(sb, bodyStart)?.range?.first ?: sb.length
            val close = sb.indexOf("</$tag>", bodyStart, ignoreCase = true)
            if (close in bodyStart until nextOpen) { from = close; continue }
            val end = if (tag in LINE_TAGS) {
                // The value may start on the next line ("<fact>\nTay …"): skip leading whitespace first.
                var i = bodyStart; while (i < nextOpen && sb[i].isWhitespace()) i++
                sb.indexOf("\n", i).let { if (it < 0 || it > nextOpen) nextOpen else it }
            } else {
                Regex("\n\\s*\n").find(sb, bodyStart)?.range?.first?.takeIf { it < nextOpen } ?: nextOpen
            }
            // Trailing spaces stay outside the tag.
            var e = end; while (e > bodyStart && sb[e - 1].isWhitespace()) e--
            sb.insert(e, "</$tag>")
            from = e + tag.length + 3
        }
        return sb.toString()
    }

    /** Marks round the whole choice go; those that belong to a part of it („Los, Komma!“ *Flieg voraus.*) stay, in pairs. */
    internal fun cleanOption(t: String): String { var s = t.replace("**", "").trim()
        while (s.length > 1 && (s.first() == '*' && s.last() == '*' && s.count { it == '*' } == 2 || s.first() in "\"„“" && s.last() in "\"“”" && s.count { it in "\"„“”" } == 2)) s = s.substring(1, s.length - 1).trim()
        s = s.take(140).trim(); if (s.count { it == '*' } % 2 == 1) s = if (s.endsWith("*") && s.count { it == '*' } == 1) s.dropLast(1).trim() else if (s.startsWith("*") && s.count { it == '*' } == 1) s.drop(1).trim() else if (Regex("^[^*]*[^\\s*]\\*\\s").containsMatchIn(s)) "*$s" else "$s*"   // "Ich nicke.* Gut.": it was the first one that got lost
        val open = s.count { it == '„' }; val shut = s.count { it == '“' || it == '”' }; if (open == 0 && shut == 1 && '"' !in s) s = s.filterNot { it == '“' || it == '”' } else if (open == 1 && shut == 0 && '"' !in s) s = s.replace("„", "")
        return s }

    fun parse(raw: String, previous: GameState? = null): Parsed { val p = read(raw, previous); if (p.text.isNotBlank()) return p
        // The whole answer sat inside a tag ("<thoughts>*smiles* Good to see you …"): from the first gesture or quotation on it is meant for the player.
        for (m in HOLDS_REPLY.findAll(closeTags(raw))) { val body = m.groupValues[2]; val at = SPOKEN.find(body)?.range?.first ?: continue; val told = body.substring(at).trim(); if (told.count { it == ' ' } < 3) continue
            val again = read(raw.replace(HOLDS_REPLY, "") + "\n\n" + told, previous); if (again.text.isNotBlank()) return again.copy(text = read(told).text.ifBlank { again.text }, thoughts = if (m.groupValues[1].equals("thoughts", true)) body.take(at).trim().ifEmpty { null } else p.thoughts, affectionDelta = p.affectionDelta) }
        return p }
    private val SPOKEN_THOUGHTS = Regex("^\\s*[*_(\\[]{0,3}(?:Thoughts?|Gedanken)[*_]{0,2}:[*_]{0,2}[ \\t]*([^\\n]+?)[*_)\\]]{0,3}[ \\t]*\\n\\s*\\n", RegexOption.IGNORE_CASE)
    private val HOLDS_REPLY = Regex("<(thoughts|outfit|later|fact|affection|song)>(.*?)</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val SPOKEN = Regex("\\*[^*\\n]{3,}\\*|[„“\"»][^„“”\"»«\\n]{8,}[“”\"«]")
    private fun read(raw: String, previous: GameState? = null): Parsed {
        val (told, echo) = app.velthar.game.Echoes.take(raw)
        val (bare, paper) = app.velthar.game.Finds.take(told)
        var s = closeTags(bare)
        // "*Thoughts: He dares. …*" as the first paragraph (measured 2026-12-30): meant for the bubble, not for the page.
        if (!s.contains("<thoughts>", true)) SPOKEN_THOUGHTS.find(s)?.let { m -> if (s.length - m.value.length > 20) s = "<thoughts>" + m.groupValues[1].trim(' ', '*', '_') + "</thoughts>\n" + s.substring(m.range.last + 1) }
        val thoughts = Regex("<thoughts>(.*?)</thoughts>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()
        s = s.replace(Regex("<thoughts>.*?</thoughts>", RegexOption.DOT_MATCHES_ALL), "")
        // Opened but never closed: treat the first paragraph as the thought, the rest as the reply.
        var openThoughts: String? = null
        Regex("^\\s*<thoughts>(.*?)\\n\\s*\\n", RegexOption.DOT_MATCHES_ALL).find(s)?.let { m ->
            if (thoughts == null) { openThoughts = m.groupValues[1].trim(); s = s.substring(m.range.last + 1) }
        }

        val aff = Regex("<affection>\\s*([+\\-−–]?)\\s*(\\d+)[^<]*</affection>").find(s)?.groupValues?.let { (_, sign, n) -> n.toIntOrNull()?.let { if (sign.isEmpty() || sign == "+") it else -it } } ?: 0
        s = s.replace(Regex("<affection>.*?</affection>", RegexOption.DOT_MATCHES_ALL), "")

        fun itemList(tag: String): List<String>? {
            val body = Regex("<$tag>(.*?)</$tag>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim() ?: return null
            s = s.replace(Regex("<$tag>.*?</$tag>", RegexOption.DOT_MATCHES_ALL), "")
            return Items.cleanList(try {
                json.parseToJsonElement(body).jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
            } catch (_: Exception) {
                Items.splitOutsideBrackets(body.trim().removePrefix("[").removeSuffix("]")).map { it.trim().trim('"', '-', ' ') }
            })
        }
        val playerInventory = itemList("player_inventory")
        val milestone = Regex("<milestone>(.*?)</milestone>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        val sources = Regex("<src>(.*?)</src>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)
            ?.split(',', ';', '|', '\n')?.map { it.trim().trim('[', ']', '"') }?.filter { it.isNotEmpty() }.orEmpty()
        s = s.replace(Regex("<src>.*?</src>", RegexOption.DOT_MATCHES_ALL), "")
        val later = Regex("<later>(.*?)</later>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        s = s.replace(Regex("<later>.*?</later>", RegexOption.DOT_MATCHES_ALL), "")
        val lived = Regex("<lived>(.*?)</lived>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()?.trim('"', '„', '“')?.takeIf { it.length in 8..300 }
        s = s.replace(Regex("<lived>.*?</lived>", RegexOption.DOT_MATCHES_ALL), "")
        val outfit = Regex("<outfit>(.*?)</outfit>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()?.trim('"', '„', '“')?.takeIf { it.length in 2..200 }
        s = s.replace(Regex("<outfit>.*?</outfit>", RegexOption.DOT_MATCHES_ALL), "")
        val where = Regex("<where>(.*?)</where>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()?.trim('"', '„', '“')?.takeIf { it.length in 2..120 }
        s = s.replace(Regex("<where>.*?</where>", RegexOption.DOT_MATCHES_ALL), "")
        val words = Regex("<word>(.*?)</word>", RegexOption.DOT_MATCHES_ALL).findAll(s).mapNotNull { app.velthar.game.Lessons.parseWord(it.groupValues[1]) }.toList()
        s = s.replace(Regex("<word>.*?</word>", RegexOption.DOT_MATCHES_ALL), "")
        val fix = Regex("<fix>(.*?)</fix>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        s = s.replace(Regex("<fix>.*?</fix>", RegexOption.DOT_MATCHES_ALL), "")
        val react = Regex("<react>(.*?)</react>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.let(app.velthar.game.Reacts::clean)
        s = s.replace(Regex("<react>.*?</react>", RegexOption.DOT_MATCHES_ALL), "")
        val song = Regex("<song>(.*?)</song>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.let(::songOf)
        s = s.replace(Regex("<song>.*?</song>", RegexOption.DOT_MATCHES_ALL), "")
        val ideas = Regex("<ideas>(.*?)</ideas>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)
            ?.split('|', '\n')?.map { it.trim().trim('-', '"', '„', '“', ' ').removePrefix("1.").removePrefix("2.").removePrefix("3.").trim() }
            ?.filter { it.isNotEmpty() && it.length <= 80 && (it.length >= 4 || it.any { c -> c in ".!?*…" }) }?.map(::toThem)?.distinct()?.take(3).orEmpty()   // "Ent": a cut-off fragment, not an idea
        s = s.replace(Regex("<ideas>.*?</ideas>", RegexOption.DOT_MATCHES_ALL), "")
        val facts = Regex("<fact>(.*?)</fact>", RegexOption.DOT_MATCHES_ALL).findAll(s).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.toList()
        s = s.replace(Regex("<(milestone|fact)>.*?</\\1>", RegexOption.DOT_MATCHES_ALL), "")
        val inventory = itemList("inventory")

        var state: GameState? = null
        val xp = mutableMapOf<String, Int>()
        val companionItems = mutableMapOf<String, List<String>>()
        val bond = mutableMapOf<String, Int>()
        val rep = mutableMapOf<String, Int>()
        val storyMilestones = mutableMapOf<String, String>()
        Regex("<state>(.*?)</state>", RegexOption.DOT_MATCHES_ALL).find(s)?.groupValues?.get(1)?.let { b -> Told.whole(b) ?: b }?.let { body ->
            try {
                val o = json.parseToJsonElement(body.trim()).jsonObject
                val base = previous ?: GameState()
                fun str(k: String, d: String) = o[k]?.words() ?: d
                fun list(k: String, d: List<String>) = (o[k] as? JsonArray)?.mapNotNull { it.words() } ?: d
                state = base.copy(
                    location = str("location", base.location),
                    time = str("time", base.time),
                    weather = str("weather", base.weather),
                    health = str("health", base.health),
                    gold = purse(o["gold"]?.words(), base.gold),   // debts are obligations, not negative gold
                    inventory = (o["inventory"] as? JsonArray)?.let { a -> Items.cleanList(a.mapNotNull { it.words() }) } ?: base.inventory,
                    relations = (o["relations"] as? JsonObject)?.mapValues { it.value.words().orEmpty() } ?: base.relations,
                    quests = list("quests", base.quests),
                    knowledge = list("knowledge", base.knowledge),
                    obligations = list("obligations", base.obligations),
                    conflict = str("conflict", base.conflict),
                    threads = list("threads", base.threads).take(6),
                    act = o["act"]?.words()?.toIntOrNull()?.coerceIn(1, 3) ?: base.act,
                    beat = str("beat", base.beat),
                    settled = app.velthar.game.Settled.merged(base.settled, list("settled", emptyList())),
                    // NPCs and factions are merged: the model only sends new or changed entries.
                    npcs = app.velthar.game.Known.merged(base.npcs, (o["npcs"] as? JsonObject)?.mapValues { it.value.words().orEmpty() }.orEmpty()),
                    factions = base.factions + ((o["factions"] as? JsonObject)?.mapValues { it.value.words().orEmpty() }.orEmpty()),
                    reputation = base.reputation + ((o["rep"] as? JsonObject)?.mapNotNull { (n, v) ->
                        v.words()?.toIntOrNull()?.let { d -> n to ((base.reputation[n] ?: 0) + d.coerceIn(-25, 25)).coerceIn(-100, 100) }
                    }?.toMap().orEmpty()),
                )
                (o["rep"] as? JsonObject)?.forEach { (n, v) -> v.words()?.toIntOrNull()?.let { rep[n] = it.coerceIn(-25, 25) } }
                (o["bond"] as? JsonObject)?.forEach { (n, v) -> v.words()?.toIntOrNull()?.let { bond[n] = it.coerceIn(-3, 3) } }
                (o["milestones"] as? JsonObject)?.forEach { (n, v) -> v.words()?.takeIf { it.isNotBlank() }?.let { storyMilestones[n] = it } }
                (o["companions"] as? JsonObject)?.forEach { (name, v) ->
                    (v as? JsonArray)?.let { arr -> companionItems[name] = Items.cleanList(arr.mapNotNull { it.words() }) }
                }
                (o["xp"] as? JsonObject)?.forEach { (k, v) -> v.words()?.toIntOrNull()?.let { xp[k] = it.coerceIn(0, 2) } }
            } catch (_: Exception) { }
        }
        s = s.replace(Regex("<state>.*?</state>", RegexOption.DOT_MATCHES_ALL), "")

        // Cut off by the token limit or sloppy small models: never show raw tags.
        s = s.replace(Regex("<thoughts>", RegexOption.IGNORE_CASE), "")                     // unclosed thoughts: keep the reply
        s = s.replace(Regex("<(affection|inventory|player_inventory|milestone|fact|later|state|src|ideas|lived|song|outfit|where)>.*$", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
        s = s.replace(Regex("<(mood|emotion|scene|action)>[^<]{0,200}</\\1>", RegexOption.IGNORE_CASE), "")  // tags small models invent
        s = s.replace(Regex("</?(thoughts|affection|inventory|player_inventory|milestone|fact|later|state|src|ideas|lived|song|outfit|where|reply|answer|response)>", RegexOption.IGNORE_CASE), "")  // stray known tags

        s = s.replace(Regex("\\s*</?[a-z_]*\\s*$", RegexOption.IGNORE_CASE), "")   // a tag that broke off right after it began

        if (previous != null) { s = Told.story(s)
            // A field of the state that slipped into the tale ("Conflict: …"): out of the text, and into the state if it is still blank there.
            s = Told.FIELD.replace(s) { m -> val v = m.groupValues[2].trim().trim('*'); val st = state ?: previous; if (m.groupValues[1].lowercase().let { it == "conflict" || it == "konflikt" } && st.conflict.isBlank() && v.length > 8) state = st.copy(conflict = v); "" } }

        val options = mutableListOf<String>()
        // "OPTION: …" lines – also "Option 1: …", "OPTIONEN:" headers and "**Option:**".
        val optLine = Regex("^\\s*(?:[-*•\\d.)]*\\s*)?\\**\\s*(?:OPTION(?:EN|S)?|WAHL|CHOICE)\\s*\\d*\\s*\\**\\s*[:)\\-–]\\s*\\**\\s*(.*)$", RegexOption.IGNORE_CASE)
        val listItem = Regex("^\\s*(?:[-–—•*]|\\d[.)]|[IVX]{1,4}[.)])\\s+(.+)$")
        var header = false
        // Two choices that ran together in one line: "Ich frage Oda. [Runenkunde leicht] Ich prüfe die Schrift."
        val joint = Regex("(?<=[.!?…“”\"«*])\\s+(?=(?:[\\[(]\\s*\\p{L}[\\p{L} \\-]{2,29}?\\s+(?:leicht|mittel|schwer|easy|medium|hard)\\s*[\\])]|OPTION\\s*\\d*\\s*:)\\s*\\S)", RegexOption.IGNORE_CASE)
        var lines = s.lines().flatMap { l -> if (optLine.find(l) == null) listOf(l) else l.split(joint).mapIndexed { i, o -> if (i == 0 || optLine.find(o) != null) o else "OPTION: $o" } }.filter { line ->
            val m = optLine.find(line)
            val li = if (header) listItem.find(line) else null
            when {
                m != null -> {
                    val t = cleanOption(m.groupValues[1])
                    // A bare "OPTION:" (or "Optionen:") introduces a list on the next lines.
                    if (t.isEmpty()) header = true else options += t
                    false
                }
                li != null -> { cleanOption(li.groupValues[1]).takeIf { it.isNotEmpty() }?.let { options += it }; false }
                header && line.isBlank() -> false
                else -> { header = false; true }
            }
        }
        // No OPTION lines, but the reply ends with a numbered list of choices ("1. **Erishti** – …"): those are the options.
        if (options.isEmpty() && previous != null) {
            val numbered = Regex("^\\s*(\\d)[.)]\\s+(.+)$")
            val tail = lines.dropLastWhile { it.isBlank() || numbered.find(it) == null && it.trim().endsWith("?") }
            val block = tail.takeLastWhile { numbered.find(it) != null }
            if (block.size in 2..4) {
                block.forEach { options += numbered.find(it)!!.groupValues[2].replace("**", "").trim().take(140) }
                lines = tail.dropLast(block.size) + lines.drop(tail.size)
            }
        }
        // The reply ran out of room in the middle of the last choice: the others end like sentences, this one just stops.
        fun ends(o: String) = o.lastOrNull()?.let { it in ".!?…“”\"»«)*" } == true
        if (options.size >= 2 && !ends(options.last()) && options.dropLast(1).all(::ends) && raw.trimEnd().trimEnd('*').endsWith(options.last())) options.removeAt(options.lastIndex)
        return Parsed(tidy(lines.joinToString("\n")), thoughts ?: openThoughts, options.distinct().take(4), aff.coerceIn(-5, 5), state, xp, inventory, companionItems, playerInventory, milestone, facts, bond, storyMilestones, later, sources, rep, ideas, lived, song, outfit, where, words, react, fix).copy(paper = paper, echo = echo)
    }
}

/**
 * The model stepped out of the fiction ("Entschuldige, das ist nicht möglich", "As an AI …") instead of
 * letting the impossible fail inside the story. Worth one quiet retry. Only the plain start counts:
 * a reply that opens with dialogue ("„Tut mir leid", murmelt Brandt") or an *action* is fiction.
 * An empty reply (the model stopped inside <thoughts>) gets the same retry: the player would see a blank bubble.
 */
fun outOfCharacter(text: String): Boolean = text.isBlank() || Regex(
    "^\\s*[(*]*(out of character|ooc|außerhalb der rolle)(?!\\p{L})|^\\s*(entschuldig|es tut mir leid|das tut mir leid|tut mir leid|leider kann ich|ich kann (das|dir) nicht|als (ki|künstliche)|sorry|i'm sorry|i am sorry|as an ai|i can(no|')t)" +
        "|die regeln (von|der|des) .{0,30}(erlauben|verbieten)|bitte wähle eine andere aktion|please choose another action",
    setOf(RegexOption.IGNORE_CASE),
).containsMatchIn(text.trim())

/** What a narrator's reply still holds when it was cut off, or when the narrator stepped out of the tale for a moment. */
object Told {
    /** A state block without its end: every entry that arrived whole. Half an inventory would lose things, so the last, broken entry goes. */
    fun whole(cut: String): String? {
        val s = cut.trim(); if (!s.startsWith("{")) return null
        var depth = 0; var text = false; var skip = false; var end = -1
        for ((i, c) in s.withIndex()) when {
            skip -> skip = false
            text -> if (c == '\\') skip = true else if (c == '"') text = false
            c == '"' -> text = true
            c == '{' || c == '[' -> depth++
            c == '}' || c == ']' -> { depth--; if (depth == 0) return s.substring(0, i + 1) }
            c == ',' && depth == 1 -> end = i
        }
        return if (end > 0) s.substring(0, end) + "}" else null
    }
    val FIELD = Regex("^[ \\t]*\\**(conflict|konflikt|location|beat|threads|state|weather|act)\\**[ \\t]*:\\**[ \\t]*(.*)$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
    private val PAID = Regex("(?<!\\p{L})(du |ihr |dir |dein\\p{L}* |you |your )[^.!?]{0,60}(zahl|bezahl|münz|gold|geld|börse|beutel|taler|spend|setzt|verlier|gestohlen|pay|paid|coin|purse|money|wallet|lose|lost|stolen|bet)|(?<!\\p{L})(nimmt|nehmen|steckt|streicht|zählt|klaut|stiehlt|takes|took|counts|pockets|steals)[^.!?]{0,40}(münz|gold|geld|börse|beutel|coin|money|purse)", RegexOption.IGNORE_CASE)
    private val PAYS = Regex("(?<!\\p{L})(zahl|bezahl|spende|setze|wette|gebe .{0,30}(gold|münz|geld)|werfe .{0,30}(gold|münz)|pay|donate|bet|give .{0,30}(gold|coin|money)|toss .{0,30}(gold|coin))", RegexOption.IGNORE_CASE)
    /** Nobody's purse empties in silence: gold only goes when the tale shows it going, or the player said they pay. */
    fun gold(had: Int, now: Int, action: String, tale: String): Int = if (now >= had || PAYS.containsMatchIn(action) || PAID.containsMatchIn(tale.replace(Regex("[„“»«\"”][^„“»«\"”]*[„“»«\"”]"), " "))) now else had
    private val CHARM = Regex("\\s*\\(✦\\s*([^:)]+)[^)]*\\)")
    /** A new find that wears the very enchantment of somebody else's thing: the narrator copied it. The find stays, the borrowed magic goes. */
    fun ownMagic(bag: List<String>, before: List<String>, theirs: List<String>): List<String> {
        val taken = theirs.mapNotNull { t -> CHARM.find(t)?.groupValues?.get(1)?.trim()?.lowercase()?.let { it to t.replace(CHARM, "").trim() } }.toMap(); if (taken.isEmpty()) return bag
        return bag.map { b -> val c = CHARM.find(b)?.groupValues?.get(1)?.trim()?.lowercase(); val of = c?.let { taken[it] }; if (of == null || b in before || b.replace(CHARM, "").trim().let { it.equals(of, true) || Items.same(it, of) }) b else b.replace(CHARM, "").trim() }
    }
    private val HANDED = Regex("(?<!\\p{L})(gib|gebe|gibt|geben|reich|drück|schieb|leih|überl|schenk|wirf|leg|nimm|nehme|steck|schnapp|greif|klau|stiehl|stehl|tausch|kauf|bekomm|erhält|erhalt|give|gave|hand|lend|take|took|grab|steal|stole|toss|trade|buy|bought|get|got)", RegexOption.IGNORE_CASE)
    /** The narrator read out a companion's pack as if it were yours. What nobody named and handed over is still theirs. */
    fun ownThings(bag: List<String>, before: List<String>, theirs: List<String>, action: String, tale: String): List<String> { if (theirs.isEmpty()) return bag; val all = "$action. $tale"
        return bag.filterNot { b -> before.none { Items.same(it, b) } && theirs.any { Items.same(it, b) } && all.split(Regex("(?<=[.!?…\\n])")).none { Items.mentioned(it, b) && HANDED.containsMatchIn(it) } } }
    private val I = Regex("(?<!\\p{L})(ich|i|mir|mich|me|my)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val WORKS = Regex("(?<!\\p{L})(zustand|state|json|inventar|inventory|quests?|prompt|spielregeln|game rules|format|tokens?|optionen|spieler|player|spielleiter\\p{L}*|außerhalb der rolle|out of character|game master|my instructions|meine anweisungen)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** "Ich habe keinen Zustand mit Gold vor mir …": a paragraph about the works behind the tale, with nobody speaking it. Gone, if a tale remains. */
    fun story(t: String): String {
        val parts = t.split(Regex("\\n\\s*\\n")); if (parts.size < 2) return t
        val kept = parts.filterNot { p -> "OPTION" !in p && p.none { it in "„“”\"»«" } && I.containsMatchIn(p) && WORKS.containsMatchIn(p) }
        return if (kept.size == parts.size || kept.filter { "OPTION" !in it }.sumOf { it.length } < 80) t else kept.joinToString("\n\n")
    }
}

/** Group replies: <say who="Pim">…</say> blocks → (speaker, text); a reply without tags is spoken by [fallback]. */
object GroupParser {
    data class Line(val speaker: String, val text: String)
    private val PLAYER = Regex("(?:der |die |the )?(?:spieler(?:in)?|player|du|you|user|ich|me)", RegexOption.IGNORE_CASE)
    data class Result(val lines: List<Line>, val bond: Map<String, Int>)

    /** [player]: nobody else speaks for them, whatever the model wrote. */
    fun parse(raw: String, names: List<String>, fallback: String, player: String? = null): Result {
        val bond = mutableMapOf<String, Int>()
        Regex("<bond>(.*?)</bond>", RegexOption.DOT_MATCHES_ALL).find(raw)?.groupValues?.get(1)?.let { body ->
            runCatching { Json.parseToJsonElement(body.trim()).jsonObject }.getOrNull()
                ?.forEach { (n, v) -> v.jsonPrimitive.intOrNull?.let { bond[n] = it.coerceIn(-2, 2) } }
        }
        val text = raw.replace(Regex("<bond>.*?</bond>", RegexOption.DOT_MATCHES_ALL), "")
        // Accept who="…", who='…' and who=… ; map the name to the closest member (first name is enough).
        val lines = Regex("<say\\s+who\\s*=\\s*[\"']?([^\"'>]+)[\"']?\\s*>(.*?)(?:</say>|$)", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(text).mapNotNull { m ->
                val who = m.groupValues[1].trim()
                val name = names.firstOrNull { it.equals(who, true) } ?: names.firstOrNull { it.callName().equals(who.callName(), true) } ?: who
                val said = OutputParser.tidy(m.groupValues[2].replace(Regex("<[^>]+>"), "").trim())
                if (said.isBlank() || name !in names && (PLAYER.matches(who) || player != null && who.callName().equals(player.callName(), true))) null else Line(name, said)
            }.toList()
        // One figure in a row of tiny blocks is still one person talking: one bubble.
        if (lines.isNotEmpty()) return Result(lines.fold(mutableListOf()) { l, x -> if (l.lastOrNull()?.speaker == x.speaker) l[l.lastIndex] = Line(x.speaker, l.last().text + " " + x.text) else l += x; l }, bond)
        // Model ignored the format: "Pim: …" lines, or one block for the first member.
        val colon = text.lines().mapNotNull { l ->
            val m = Regex("^\\s*\\**([^:*]{2,30})\\**\\s*:\\s*(.+)$").find(l) ?: return@mapNotNull null
            val n = names.firstOrNull { it.callName().equals(m.groupValues[1].trim().callName(), true) } ?: return@mapNotNull null
            Line(n, m.groupValues[2].trim())
        }
        if (colon.isNotEmpty()) return Result(colon, bond)
        return Result(listOfNotNull(OutputParser.tidy(text.replace(Regex("</?[a-z_]+[^>]*>"), "")).takeIf { it.isNotBlank() }?.let { Line(fallback, it) }), bond)
    }
}
