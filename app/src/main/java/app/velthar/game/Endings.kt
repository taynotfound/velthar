package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import kotlinx.serialization.json.*

/** An adventure can end: an epilogue, a name for the ending, what each companion keeps from it, and a door to a sequel. */
object Endings {
    /** Turns before a story may be closed, and before the page offers it in the last act. */
    const val LEAST = 6; const val COINS = 25
    data class Told(val title: String, val text: String, val epithet: String, val next: String, val memories: Map<String, String>, val verdicts: List<Verdict> = emptyList(), val settled: List<String> = emptyList())

    fun turns(s: Story) = s.messages.count { it.role == "user" && !it.text.startsWith("(") }
    /** The language adventures go on with their course and have no last page. */
    fun may(s: Story) = if (s.coup != null) s.ending == null && Coups.may(s) else s.ending == null && s.learn.isBlank() && turns(s) >= (if (Dreams.isDream(s)) Dreams.LEAST else LEAST)
    fun ripe(s: Story) = may(s) && (s.state.act >= 3 || s.coup != null)

    /** [back]: somebody who was dead and returns on this page (game/Beyond.kt). */
    fun prompt(s: Story, world: World, companions: List<Character>, back: Character? = null, dreamer: Character? = null) = """
Du schreibst die letzte Seite eines Text-Abenteuers in der Welt ${world.name}. Schreibe auf ${Prompts.LANG}.
${companions.joinToString("\n") { "BEGLEITER ${it.name}: ${it.tagline}" + if (it.dead) " (tot)" else "" }}
Antworte NUR mit JSON: {"title":"…","epilogue":"…","settled":["…","…"],"epithet":"…","memories":{${(companions.filter { !it.dead } + listOfNotNull(back)).joinToString(",") { "\"${it.name}\":\"…\"" }}},"next":"…"}
title: Name dieses Endes, 2 bis 5 Wörter, kein Doppelpunkt.
epilogue: 110 bis 170 Wörter, an den Spieler in der Du-Form, bildhaft, in 2 oder 3 Absätzen. Löse den zentralen Konflikt so auf, wie es aus dem Erlebten folgt, gib auf jede Frage unter OFFENE FÄDEN eine klare Antwort, wenigstens in einem Halbsatz (höchstens eine darf für "next" offen bleiben), und zeig, was aus den Leuten wurde. Der letzte Satz bleibt hängen. Kein billiges Happy End, keine Moral, keine neuen Hauptfiguren.
epithet: Beiname, den die Leute dem Spieler nach diesen Taten geben, 2 bis 5 Wörter, gern augenzwinkernd, ohne Geschlecht (nicht "Der Mann, der …", nicht "Der mit …"). Er muss aus einer Tat genau dieses Abenteuers kommen und darf für kein anderes passen.
memories: jeden der Namen oben ausfüllen, je genau ein Satz, höchstens 25 Wörter, was er oder sie von diesem Abenteuer mit dem Spieler behält (der Spieler heißt darin "der Spieler" oder beim Namen, nie "der Mann" oder "die Frau").
next: ein Satz, höchstens 30 Wörter: der Funke für eine Fortsetzung aus dem, was offen blieb. Er weckt keine Toten und kein gelöstes Problem wieder auf.
settled: 2 bis 6 kurze Sätze mit Namen und Ort, was nach diesem Ende für immer feststeht: wer tot ist, was zerstört wurde, welches Problem gelöst ist, wer jetzt wo das Sagen hat. Nur wirklich Geschehenes.
REGELN: Nur, was wirklich geschah, steht fest; widersprich dem Verlauf nicht. In der Hand oder im Gepäck hat der Spieler nur, was unter DER SPIELER TRÄGT BEI SICH steht; was dort fehlt, ist fort. Keine Würfel, Zahlen oder Spielbegriffe.${back?.let(Beyond::ending).orEmpty()}${dreamer?.let(Dreams::ending).orEmpty()}${Coups.ending(s)}${Hunches.asked(s)}
""".trim()

    /** [bag]: what the player carries. In the app that lies in the profile, not in the tale. */
    fun asked(s: Story, bag: List<String> = s.state.inventory): String = "TITEL: ${s.title}\nANFANG: ${s.hook}\nKONFLIKT: ${s.state.conflict}\nSTAND: Akt ${s.state.act}, ${s.state.beat}\nORT: ${s.state.location}\nOFFENE FÄDEN: ${s.state.threads.joinToString(" | ")}\nDER SPIELER TRÄGT BEI SICH: ${bag.takeLast(30).joinToString().ifBlank { "nichts" }}\nFIGUREN: " +
        s.state.npcs.entries.toList().takeLast(8).joinToString(" | ") { "${it.key}: ${it.value}" } + "" + Echoes.all(s).takeLast(4).let { l -> if (l.isEmpty()) "" else "\nTATEN MIT FOLGEN: " + l.joinToString(" | ") { (_, e) -> "${e.did} → ${e.back}" } } + (if (s.state.settled.isEmpty()) "" else "\nSTEHT FEST: " + s.state.settled.joinToString(" | ")) + "\nBISHER: ${s.summary}\nZULETZT:\n" +
        s.messages.filter { it.role != "image" && !it.text.startsWith("(") }.takeLast(14).joinToString("\n") { (if (it.role == "user") "Spieler: " else "Erzähler: ") + it.text.take(700) }

    fun read(raw: String): Told? {
        val a = raw.indexOf('{'); val z = raw.lastIndexOf('}'); if (a < 0 || z <= a) return loose(raw)
        // Models like to put real line breaks into the epilogue; a strict reader would throw the whole page away.
        val o = runCatching { Json { isLenient = true }.parseToJsonElement(raw.substring(a, z + 1)) as? JsonObject }.getOrNull() ?: return loose(raw)
        fun words(e: JsonElement?, most: Int, lines: Boolean = false) = (e as? JsonPrimitive)?.contentOrNull.orEmpty().replace(Regex("[<>*]"), "").let { t -> if (lines) t.replace(Regex("[ \\t]+"), " ").replace(Regex("\\s*\\n\\s*"), "\n\n") else t.replace(Regex("\\s+"), " ") }.trim().take(most)
        val text = words(o["epilogue"], 2400, lines = true); val title = words(o["title"], 60).trim('"', '„', '“', '.'); if (text.length < 120 || title.isEmpty()) return null
        return Told(title, text, words(o["epithet"], 50).trim('"', '„', '“', '.'), words(o["next"], 300), (o["memories"] as? JsonObject).orEmpty().mapValues { words(it.value, 240) }.filterValues { it.length > 8 }, settled = (o["settled"] as? JsonArray).orEmpty().map { words(it, 160) }.filter { it.length >= 8 }.take(6))
    }

    /** A page whose JSON broke on a stray quote or was cut off: the fields one by one, as far as they came. */
    private fun loose(raw: String): Told? { fun f(k: String) = Regex("\"$k\"\\s*:\\s*\"(.*?)\"\\s*(?:,\\s*\"\\w+\"\\s*:|[}\\]]|$)", RegexOption.DOT_MATCHES_ALL).find(raw)?.groupValues?.get(1).orEmpty().replace("\\n", "\n").replace("\\\"", "\"").replace(Regex("[<>*]"), "").trim()
        val text = f("epilogue"); val title = f("title").trim('"', '„', '“', '.').take(60); return if (text.length < 120 || title.isEmpty()) null else Told(title, text.replace(Regex("\\s*\\n\\s*"), "\n\n").take(2400), f("epithet").trim('"', '„', '“', '.').take(50), f("next").take(300), emptyMap()) }
    /** The model likes "Der Mann, der …". Nobody told it so: the byname says the deed, not the sex. */
    fun unguessed(epithet: String, gender: String): String { if (gender == "m" || gender == "w") return epithet
        Regex("^(?:Der (?:Mann|Junge|Kerl)|Die (?:Frau|Dame)|The (?:man|woman|boy|girl)),? (?:der|die|who|that) (.+)$", RegexOption.IGNORE_CASE).find(epithet)?.let { return (if (epithet.startsWith("The", true)) "Who " else "Wer ") + it.groupValues[1] }
        Regex("^(?:Der|Die), (?:der|die) (.+)$", RegexOption.IGNORE_CASE).find(epithet)?.let { return "Wer " + it.groupValues[1] }
        return epithet.replace(Regex("^(?:Der|Die)(?= (?:mit|ohne|von|vom|aus|im|in|auf|unter|zwischen) )"), "Die Gestalt").replace(Regex("^(?:Der (?:Mann|Junge|Kerl)|Die (?:Frau|Dame))(?!\\p{L})"), "Die Gestalt").replace(Regex("^The (?:man|woman|boy|girl)\\b", RegexOption.IGNORE_CASE), "The stranger") }

    /** What the last page counts: moves, dice, and how the dice fell. */
    fun numbers(s: Story): List<Pair<String, String>> { val rolls = s.messages.mapNotNull { it.roll }; val ends = rolls.map { Checks.end(it) }
        return listOfNotNull(turns(s).let { "$it" to if (it == 1) tr("Zug", "move") else tr("Züge", "moves") }, rolls.size.takeIf { it > 0 }?.let { "$it" to if (it == 1) tr("Wurf", "roll") else tr("Würfe", "rolls") },
            ends.count { it.good }.takeIf { rolls.isNotEmpty() }?.let { "$it" to tr("gelungen", "worked out") }, ends.count { it == Checks.End.FUMBLE }.takeIf { it > 0 }?.let { "$it" to if (it == 1) tr("Patzer", "fumble") else tr("Patzer", "fumbles") }) }

    /** What people call the player since their adventures, newest first: nickname to the story it comes from. */
    fun renown(p: Profile): List<Pair<String, String>> = p.stories.filter { !it.ending?.epithet.isNullOrBlank() && !Dreams.isDream(it) }.sortedByDescending { it.ending!!.time }.map { it.ending!!.epithet to it.title }.distinctBy { it.first.lowercase() }
    /** Everybody you talk to has heard of it, but nobody rubs it in. */
    fun renownNote(p: Profile): String = renown(p).take(2).takeIf { it.isNotEmpty() }?.joinToString(" und ", "\nRUF DES SPIELERS: Man erzählt sich von ", ". Wer davon gehört hat, darf den Beinamen selten und passend fallen lassen, bewundernd oder neckend, höchstens einmal im Gespräch.") { "»${it.second}« und nennt den Spieler seitdem „${it.first}“" }.orEmpty()

    private val ROMAN = listOf("II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
    fun nextTitle(title: String): String { val last = title.substringAfterLast(' '); val i = ROMAN.indexOf(last); return if (i < 0) "$title II" else title.substringBeforeLast(' ') + " " + (ROMAN.getOrNull(i + 1) ?: "${i + 3}") }
    /** The next book: the same people and the same standing, a new conflict. */
    fun sequel(s: Story): Story { val e = s.ending!!; val now = Settled.carried(s); return Story(title = nextTitle(s.title), worldId = s.worldId, genre = s.genre, companionIds = s.companionIds, villageId = s.villageId, tags = s.tags, sharedBag = true,
        hook = e.next.ifBlank { tr("Einige Zeit später holt dich ein loser Faden von damals ein.", "Some time later a loose thread from back then catches up with you.") },
        summary = "FORTSETZUNG von »${s.title}«. So ging es aus (${e.title}): ${e.text}" + if (e.epithet.isBlank()) "" else " Seitdem nennt man den Spieler: ${e.epithet}.",
        state = GameState(location = s.state.location, time = if (Dreams.isDream(s)) s.state.time else "", weather = if (Dreams.isDream(s)) s.state.weather else "", gold = s.state.gold, settled = now.settled, npcs = now.npcs, factions = s.state.factions, reputation = s.state.reputation, relations = now.relations, obligations = s.state.obligations, knowledge = s.state.knowledge)) }
}
