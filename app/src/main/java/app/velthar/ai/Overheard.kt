package app.velthar.ai

import app.velthar.data.callName
import app.velthar.data.Bond
import app.velthar.data.Character
import app.velthar.data.Filters
import app.velthar.data.ChatMessage
import app.velthar.data.Talk
import app.velthar.data.TalkLine
import app.velthar.game.Bonds
import app.velthar.game.Life
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Two companions met on the map without the player: one helper call writes what they said to each other, 4–6
 * lines, for the home screen ("Overheard at the tavern"). Friends tease and trust, rivals needle – and now and
 * then they talk about the player, but only with what they really know. At most one talk every few hours.
 */
object Overheard {
    const val MIN_GAP_MS = 6 * 3_600_000L
    const val KEEP = 30

    private fun who(c: Character, bond: Bond) = buildString {
        append("■ ${c.name}")
        c.tagline.takeIf { it.isNotBlank() }?.let { append(" – $it") }
        Prompts.temperament(c.traits).take(2).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { append(" (${it.joinToString(", ")})") }
        val knows = (Facts.tellable(c.playerFacts).takeLast(3) + Facts.tellable(bond.heard).takeLast(1)).distinct()
        if (knows.isNotEmpty()) append("\n  weiß über den Spieler: " + knows.joinToString(" | "))
        c.lifeLog.lastOrNull()?.let { append("\n  zuletzt erlebt: ${it.text}") }
    }

    fun system(a: Character, b: Character, bond: Bond, otherBond: Bond, place: String, player: String, filters: Filters) = """
Zwei Begleiter treffen sich ohne den Spieler ($player) – $place. Schreibe, was sie miteinander reden. Schreibe auf ${Prompts.LANG}.
${Prompts.LANG_STYLE}
FIGUREN:
${who(a, bond)}
${who(b, otherBond)}
BEZIEHUNG: ${Bonds.label(bond.score)} (${bond.met}× getroffen). ${when {
        bond.score <= -30 -> "Sie können sich nicht ausstehen: sticheln, Seitenhiebe, keiner gibt nach."
        bond.score < 0 -> "Kühl, misstrauisch, höflich mit Spitzen."
        bond.score < 25 -> "Noch vorsichtig, tasten sich ab."
        else -> "Vertraut: necken sich, erzählen sich Dinge, halten zusammen."
    }}
4–6 Zeilen, abwechselnd, jede Zeile EIN bis zwei Sätze wörtliche Rede, Gesten knapp in *Sternchen*. Jede Figur klingt wie sie selbst.
Worüber: ihr eigenes Leben, ihre Arbeit, Klatsch aus der Stadt – und manchmal der Spieler, dann NUR mit dem, was oben unter "weiß über den Spieler" steht, nichts erfinden, nichts Intimes ausplaudern.
${Prompts.contentRules(filters)}
Antworte NUR mit JSON: {"topic":"3–6 Wörter, worum es ging","lines":[{"who":"Name","text":"…"}]}
""".trim()

    /** (topic, lines) – or null if the reply is unusable. */
    fun parse(raw: String, a: Character, b: Character): Pair<String, List<TalkLine>>? {
        val start = raw.indexOf('{'); val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val o = runCatching { Json.parseToJsonElement(raw.substring(start, end + 1)).jsonObject }.getOrNull() ?: return null
        fun find(n: String) = listOf(a, b).firstOrNull { it.name.equals(n.trim(), true) || it.name.callName().equals(n.trim().callName(), true) }
        val lines = runCatching { o["lines"]!!.jsonArray }.getOrNull().orEmpty().mapNotNull { e ->
            val l = e as? JsonObject ?: return@mapNotNull null
            val c = l["who"]?.jsonPrimitive?.content?.let(::find) ?: return@mapNotNull null
            val t = l["text"]?.jsonPrimitive?.content?.trim().orEmpty().takeIf { it.length in 2..300 } ?: return@mapNotNull null
            TalkLine(c.id, t)
        }.take(6)
        // A monologue is not a conversation.
        if (lines.size < 3 || lines.map { it.who }.distinct().size < 2) return null
        val topic = o["topic"]?.jsonPrimitive?.content?.trim().orEmpty().take(60)
        return topic to lines
    }

    // ---------------------------------------------------------------- the player brings a talk up in a chat

    private const val LOOK_BACK = 4   // player messages: the talk stays the subject for a few turns after it was pasted
    private val LABEL = Regex("^[\\s\"„“»*•-]*([\\p{L}][\\p{L}'’-]*)[^:\\n]{0,30}:\\s*\\S")
    private val ASKS = Regex("belausch|mitgehört|mitbekommen|gelauscht|overheard|eavesdrop", RegexOption.IGNORE_CASE)

    private fun first(name: String) = name.trim().callName()
    private fun plain(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** The stored talk [text] was copied from: at least one of its lines (however it was formatted) is in there. */
    fun pasted(text: String, talks: List<Talk>): Talk? {
        val t = plain(text)
        return talks.map { talk -> talk to talk.lines.map { plain(it.text) }.count { it.length >= 12 && it in t } }
            .filter { it.second > 0 }.maxWithOrNull(compareBy({ it.second }, { it.first.time }))?.first
    }

    /** First names that speak in [text] written as a dialogue ("Liadan: …" / "Brandt: …"), or nothing if it isn't one. */
    fun speakers(text: String, names: List<String>): List<String> {
        val said = text.lines().mapNotNull { l -> LABEL.find(l)?.groupValues?.get(1)?.let { w -> names.map(::first).firstOrNull { it.equals(w, true) } } }
        return said.distinct().takeIf { it.size >= 2 }.orEmpty()
    }

    /** Marks a pasted talk in the chat the model reads: without it, "Liadan: …" from the player looks like a player called Liadan. */
    fun frame(m: ChatMessage, talks: List<Talk>, names: List<String>): ChatMessage =
        if (m.role != "user" || (pasted(m.text, talks) == null && speakers(m.text, names).isEmpty())) m
        else m.copy(text = "[Der Spieler zeigt dir ein Gespräch zwischen Begleitern, das er belauscht hat. Er ist keiner der Sprecher darin:]\n${m.text}")

    /**
     * What [c] knows about a talk the player overheard and now brings up: who said what, where and when – and above all
     * who is who. [people]: all companions; [player]: what the player is called.
     */
    fun note(c: Character, history: List<ChatMessage>, talks: List<Talk>, people: List<Character>, player: String?, now: Long = System.currentTimeMillis()): String {
        val texts = history.filter { it.role == "user" }.takeLast(LOOK_BACK).map { it.text }.reversed()
        val names = people.map { it.name }
        fun name(id: String) = people.firstOrNull { it.id == id }?.name?.let(::first) ?: "jemand"
        val me = first(c.name)
        val who = " WER IST WER: DU bist $me. Der Spieler${player?.let { " heißt $it und" } ?: ""} ist KEINER der Sprecher, er hat nur gelauscht: " +
            "Nenn ihn nie bei einem ihrer Namen. Es gibt nur EINE Person namens $me, und das bist du; sprich von dir als »ich«, nie in der dritten Person. " +
            "Das gilt auch für <ideas>: Dort spricht der Spieler mit dir, nicht als $me und nicht über $me als dritte Person."

        fun told(t: Talk): String {
            val mine = c.id == t.a || c.id == t.b
            val other = name(if (c.id == t.a) t.b else t.a)
            return (if (mine) "ein Gespräch zwischen DIR und $other" else "ein Gespräch zwischen ${name(t.a)} und ${name(t.b)}, bei dem du NICHT dabei warst") +
                " (vor ${Life.duration((now - t.time).coerceAtLeast(0))}, ${t.place}${if (t.topic.isBlank()) "" else ", Thema: ${t.topic}"}). Wortlaut: " +
                t.lines.joinToString(" / ") { l -> (if (l.who == c.id) "DU ($me)" else name(l.who)) + ": »${l.text}«" } + ". " +
                (if (mine) "Du erinnerst dich daran: Deine Zeilen hast du wirklich gesagt, die anderen hat $other zu dir gesagt. Verwechsle das nicht und erkläre es aus deiner Sicht. "
                else "Reagiere als jemand, der nicht dabei war, tu nicht so, als hättest du etwas davon gesagt. ")
        }

        texts.firstNotNullOfOrNull { pasted(it, talks) }?.let { return " | BELAUSCHT: Der Spieler zeigt dir " + told(it) + "Dass er gelauscht hat, darf dich überraschen, amüsieren oder ärgern." + who }
        // Copied, but no longer stored: the labels still say who spoke.
        texts.firstNotNullOfOrNull { speakers(it, names).ifEmpty { null } }?.let { said ->
            val mine = said.any { it.equals(me, true) }
            return " | BELAUSCHT: Der Spieler zeigt dir ein Gespräch zwischen ${said.joinToString(" und ") { if (it.equals(me, true)) "DIR ($me)" else it }}. " +
                (if (mine) "Die Zeilen mit »$me:« hast DU gesagt, du erinnerst dich daran; die übrigen hat dein Gegenüber zu dir gesagt." else "Du warst nicht dabei.") + who
        }
        // Not copied, only mentioned: "Was hast du mit Brandt besprochen?"
        val text = texts.firstOrNull() ?: return ""
        val words = text.split(Regex("[^\\p{L}'’-]+")).filter { it.isNotEmpty() }
        val talk = talks.filter { c.id == it.a || c.id == it.b }.sortedByDescending { it.time }.firstOrNull { t ->
            val other = name(if (c.id == t.a) t.b else t.a)
            ASKS.containsMatchIn(text) || words.any { it.equals(other, true) || it.equals(other + "s", true) }
        } ?: return ""
        return " | DARAN ERINNERST DU DICH (nur aufgreifen, wenn der Spieler danach fragt): " + told(talk).trim()
    }
}
