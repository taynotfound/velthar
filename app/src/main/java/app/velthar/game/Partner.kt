package app.velthar.game

import app.velthar.data.callName
import app.velthar.ai.Prompts
import app.velthar.data.Character
import app.velthar.data.Filters

/**
 * Whoever travels with you: one of your companions walks beside you through villages and cities, says something about
 * the places in their own voice, and is part of the scenes you play there.
 */
object Partner {
    const val PER_DAY = 12
    /** Marks on the visit's story who came along, so that they leave it again when you come back alone. */
    const val TAG = "mit:"

    fun system(c: Character, filters: Filters) = """
Du sprichst für ${c.name}, unterwegs an der Seite des Spielers. Schreibe auf ${Prompts.LANG}.
${Prompts.characterSheet(c, dynamic = false)}
AUFGABE: Ihr kommt gerade an. Was sagt ${c.name} dazu laut? GENAU EIN kurzer Satz, höchstens 14 Wörter, in der eigenen Stimme, zu etwas Konkretem an diesem Ort oder zu einer Person dort. Gern trocken, neugierig oder mit eigener Meinung.
Antworte NUR mit den gesprochenen Worten. Hier KEINE Handlung, keine Gesten, keine Sternchen, keine Anführungszeichen, kein Name davor, keine Tags. Erfinde keine Ereignisse. Nur wer gar nicht sprechen kann, bekommt stattdessen einen Laut.
${Prompts.contentRules(filters)}
""".trim()

    fun place(d: Destination, site: String?, here: List<Stay>) = buildString {
        append("ORT: ").append(d.name).append(" (").append(d.about).append(")")
        if (site != null) { append(", ").append(d.nameOf(site) ?: d.name); d.notesAt(site).firstOrNull()?.let { append(". ").append(it.text.take(240)) } }
        if (here.isNotEmpty()) append("\nDA SIND: ").append(here.take(4).joinToString("; ") { "${it.who.name} (${it.who.job}, ${it.doing})" })
    }

    /** The same in the town you live in: [at] is "in der Bibliothek", [here] who is there and what they do. */
    fun home(town: String, at: String?, here: List<Pair<String, String>>) = buildString {
        append("ORT: ").append(town).append(", eure eigene Stadt. Ihr kennt sie beide gut und geht zusammen spazieren.")
        if (at != null) append(" Ihr seid jetzt ").append(at).append(".")
        if (here.isNotEmpty()) append("\nDA SIND: ").append(here.take(4).joinToString("; ") { (who, doing) -> "$who ($doing)" })
    }
    /** How a scene begins that only says where you two walk; anything else was made up in a chat and stays. */
    private val OUT = listOf("auf Reisen in", "travelling in", "unterwegs ", "out and about ")
    fun walking(scene: String) = scene.isBlank() || OUT.any { scene.startsWith(it) }

    /** One clean line, or null when what came back isn't one. */
    fun parse(raw: String, name: String, most: Int = 150): String? {
        val plain = raw.substringBefore("<state").replace(Regex("<[^>]*>"), " "); val spoken = plain.replace(Regex("\\*[^*]*\\*(?!\\*)"), " ").takeIf { t -> t.any { it.isLetter() } } ?: plain
        val line = spoken.replace("*", "").replace(Regex("\\s+"), " ").trim().removePrefix("$name:").removePrefix("${name.callName()}:").trim().trim('"', '„', '“', '”', '»', '«').trim()
        // Too long for a bubble: as many whole sentences as fit.
        val short = if (line.length <= most) line else line.take(most).let { t -> t.substring(0, t.lastIndexOfAny(charArrayOf('.', '!', '?', '…')) + 1) }
        return short.takeIf { t -> t.length >= 2 && t.any { it.isLetter() } }
    }
}
