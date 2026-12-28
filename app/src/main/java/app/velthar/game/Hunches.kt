package app.velthar.game

import app.velthar.data.*
import kotlinx.serialization.json.*

/**
 * What you think is behind it all, written down while the tale is still going. The narrator never hears of it; only whoever
 * writes the last page does, and says how close you were. It travels with the call for the last page and costs nothing extra.
 */
object Hunches {
    const val MOST = 3; const val LONG = 160
    fun may(s: Story) = s.ending == null && s.learn.isBlank() && s.messages.any { it.role == "assistant" }
    fun add(s: Story, text: String): Story { val t = text.replace(Regex("\\s+"), " ").trim().take(LONG); return if (!may(s) || t.length < 3 || s.hunches.size >= MOST || s.hunches.any { it.text.equals(t, true) }) s else s.copy(hunches = s.hunches + Hunch(t, s.messages.size)) }
    fun drop(s: Story, h: Hunch) = s.copy(hunches = s.hunches - h)

    /** For the last page only. */
    fun asked(s: Story): String = if (s.hunches.isEmpty()) "" else "\n" + """
VERDACHT: Unterwegs hat der Spieler heimlich notiert, was er vermutet:
${s.hunches.mapIndexed { i, h -> "${i + 1}. »${h.text.replace("»", "").replace("«", "")}«" }.joinToString("\n")}
Hänge an das JSON ein Feld "hunches" an, zu jedem Verdacht der Reihe nach: [{"hit":"ja" oder "halb" oder "nein","why":"ein Satz, höchstens 20 Wörter, woran man es sieht"}]. Urteile ehrlich nach dem, was wirklich geschah; biege das Ende nicht zurecht, damit ein Verdacht stimmt. Im epilogue erwähnst du die Notizen nicht.
""".trim()

    /** The verdicts, in the order the hunches were asked about. Nothing usable: no verdict, never a made-up one. */
    fun read(raw: String, s: Story): List<Verdict> { if (s.hunches.isEmpty()) return emptyList(); val a = raw.indexOf('{'); val z = raw.lastIndexOf('}'); if (a < 0 || z <= a) return emptyList()
        val list = runCatching { (Json { isLenient = true }.parseToJsonElement(raw.substring(a, z + 1)) as? JsonObject)?.get("hunches") as? JsonArray }.getOrNull() ?: return emptyList()
        return s.hunches.zip(list).mapNotNull { (h, e) -> val o = e as? JsonObject ?: return@mapNotNull null; fun f(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
            val hit = when { f("hit").startsWith("ja", true) || f("hit").startsWith("yes", true) -> 2; f("hit").startsWith("halb", true) || f("hit").startsWith("half", true) || f("hit").startsWith("part", true) -> 1; f("hit").startsWith("nein", true) || f("hit").equals("no", true) -> 0; else -> return@mapNotNull null }
            Verdict(h.text, hit, f("why").replace(Regex("[<>*]"), "").replace(Regex("\\s+"), " ").take(220)) } }

    fun word(hit: Int, me: Boolean = true) = when (hit) { 2 -> if (me) tr("Du hattest recht", "You were right") else tr("Es stimmte", "It was true"); 1 -> tr("Halb richtig", "Half right"); else -> tr("Daneben", "Wide of the mark") }
}
