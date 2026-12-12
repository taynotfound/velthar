package app.velthar.ai

import app.velthar.data.Bond
import app.velthar.data.Character
import app.velthar.data.Filters
import app.velthar.data.TalkLine
import app.velthar.game.Bonds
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
    const val KEEP = 12

    private fun who(c: Character, bond: Bond) = buildString {
        append("■ ${c.name}")
        c.tagline.takeIf { it.isNotBlank() }?.let { append(" – $it") }
        Prompts.temperament(c.traits).take(2).filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { append(" (${it.joinToString(", ")})") }
        val knows = (c.playerFacts.takeLast(3) + bond.heard.takeLast(1)).distinct()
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
        fun find(n: String) = listOf(a, b).firstOrNull { it.name.equals(n.trim(), true) || it.name.substringBefore(' ').equals(n.trim().substringBefore(' '), true) }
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
}
