package app.velthar.ai

import app.velthar.data.callName
import app.velthar.data.Character
import app.velthar.data.Filters
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Away for a few days: the companions didn't wait. Each goes on up to three little adventures (more days, more
 * adventures, never more than three), comes back a bit more experienced, and the world you return to is in mild
 * chaos because of them. Written by one helper call, kept in each companion's life log, so they talk about it.
 */
object Away {
    const val MAX_ADVENTURES = 3
    const val MAX_COMPANIONS = 4

    /** 2 days away → 1 adventure, 3 → 2, 4 or more → 3. Less than two days: nothing happened. */
    fun adventuresFor(daysAway: Long): Int = (daysAway - 1).coerceIn(0, MAX_ADVENTURES.toLong()).toInt()

    data class Adventure(val who: Character, val text: String, val with: List<String>, val item: String?)

    fun system(cast: List<Character>, perHead: Int, filters: Filters) = """
Du schreibst, was Begleiter erlebt haben, während der Spieler ${perHead + 1} Tage weg war. Schreibe auf ${Prompts.LANG}.
${Prompts.LANG_STYLE}
FIGUREN:
${cast.joinToString("\n") { c -> "■ ${c.name}" + (c.tagline.takeIf { it.isNotBlank() }?.let { " – $it" } ?: "") + Prompts.temperament(c.traits).firstOrNull().orEmpty().let { if (it.isBlank()) "" else " ($it)" } }}
Jede Figur erlebt GENAU $perHead kleine Abenteuer: Unfug, Missgeschicke, Mutproben, Streit, Handel, Begegnungen – chaotisch, komisch, mal ein bisschen gefährlich, passend zum Charakter. Gern zu zweit (dann "with"). Folgen bleiben sichtbar (etwas ist kaputt, jemand ist sauer, ein Gerücht geht um). Nichts davon betrifft den Spieler direkt.
${Prompts.contentRules(filters)}
Antworte NUR mit JSON: [{"who":"Name","text":"1–2 Sätze, dritte Person, Vergangenheit","with":["Name"],"item":"optional: ein Gegenstand, den die Figur mitgebracht hat"}]
""".trim()

    fun parse(raw: String, cast: List<Character>, perHead: Int): List<Adventure> {
        val start = raw.indexOf('['); val end = raw.lastIndexOf(']')
        if (start < 0 || end <= start) return emptyList()
        val arr = runCatching { Json.parseToJsonElement(raw.substring(start, end + 1)).jsonArray }.getOrNull() ?: return emptyList()
        fun find(n: String) = cast.firstOrNull { it.name.equals(n.trim(), true) || it.name.callName().equals(n.trim().callName(), true) }
        val out = arr.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            val who = o["who"]?.jsonPrimitive?.content?.let(::find) ?: return@mapNotNull null
            val text = o["text"]?.jsonPrimitive?.content?.trim().orEmpty().takeIf { it.length in 8..400 } ?: return@mapNotNull null
            val with = runCatching { o["with"]?.jsonArray?.mapNotNull { w -> find(w.jsonPrimitive.content)?.name } }.getOrNull().orEmpty().filter { it != who.name }
            val item = runCatching { o["item"]?.jsonPrimitive?.content?.trim() }.getOrNull()?.takeIf { it.length in 2..80 && it.lowercase() !in setOf("null", "nichts", "none", "") }
            Adventure(who, text, with, item)
        }
        // The cap holds even when the model gets carried away.
        return out.groupBy { it.who.id }.values.flatMap { it.take(perHead.coerceAtMost(MAX_ADVENTURES)) }
    }
}
