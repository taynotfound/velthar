package app.velthar.game

import app.velthar.data.callName
import app.velthar.data.Story
import app.velthar.data.tr

/** What the text adventures leave behind in the streets: who knows you by now, what they last had to do with you, what is still open. */
object Known {
    private val THE = Regex("^(?:der|die|das|ein|eine|the|an?) (.+)$", RegexOption.IGNORE_CASE)
    /** What the narrator noted about people, added to what was known. "Die Schmiedin" is Schmiedin Hella, as long as there is only one. */
    fun merged(old: Map<String, String>, new: Map<String, String>): Map<String, String> { val out = LinkedHashMap(old)
        for ((k, v) in new) { val bare = THE.find(k)?.groupValues?.get(1); val named = if (bare == null || k in old) emptyList() else (old.keys + new.keys).filter { it != k && THE.find(it) == null && Regex("(?<!\\p{L})${Regex.escape(bare)}(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            val key = named.singleOrNull() ?: k; if (key == k || v.isNotBlank() && key !in new) out[key] = v }
        return out }

    private fun first(name: String) = name.callName()
    private fun names(name: String) = Regex("(?<![\\p{L}])" + Regex.escape(first(name)) + "s?(?![\\p{L}])")

    /** People of [d] who have turned up in what the narrator told of the visit. */
    fun people(s: Story?, all: List<Local>): Set<String> {
        val told = s?.messages?.filter { it.role == "assistant" }?.joinToString("\n") { it.text }.orEmpty()
        if (told.isEmpty()) return emptySet()
        val asked = s?.messages?.filter { it.role == "user" }?.joinToString("\n") { it.text }.orEmpty()   // walking up to someone names them in full
        // Two of the same first name: only the full name tells them apart.
        val twice = all.groupBy { first(it.name) }.filter { it.value.distinctBy { l -> l.id }.size > 1 }.keys
        return all.filter { if (first(it.name) in twice) it.name in told || it.name in asked else names(it.name).containsMatchIn(told) }.map { it.id }.toSet()
    }

    /** The last thing the story says about [who]: one or two whole sentences. */
    fun last(s: Story?, who: Local): String? {
        val rx = names(who.name)
        val text = s?.messages?.lastOrNull { it.role == "assistant" && rx.containsMatchIn(it.text) }?.text ?: return null
        val sentences = text.replace(Regex("[*_#]"), "").replace(Regex("\\s+"), " ").split(Regex("(?<=[.!?…][“\"«]?)\\s+(?=[\\p{Lu}„\"»])")).map { it.trim() }.filter { it.isNotEmpty() }
        val i = sentences.indexOfLast { rx.containsMatchIn(it) }.takeIf { it >= 0 } ?: return null
        val two = sentences[i] + (sentences.getOrNull(i + 1)?.let { " $it" } ?: "")
        val said = if (two.length <= 220) two else sentences[i]
        return if (said.length <= 220) said else said.take(219).substringBeforeLast(' ') + "…"
    }

    /** One talk with somebody of the place: what the player [said], how it [ended], and when. */
    class Talk(val with: String, val said: List<String>, val ended: String, val at: Long)
    private val ARRIVES = Regex("^\\*(?:Ich bin in|I'm in) "); private val TO = Regex("und spreche (.+?) an\\.|und biete (.+?) meine Hilfe an\\.|and walk up to (.+?)\\.|and offer (.+?) my help\\.")
    /** The talks of a visit, the oldest first. A talk lasts until the player steps up to somebody or something else. */
    fun talks(s: Story?): List<Talk> { val out = mutableListOf<Talk>(); val m = s?.messages.orEmpty().filter { it.role != "image" }; var i = 0
        while (i < m.size) { val with = m[i].takeIf { it.role == "user" && ARRIVES.containsMatchIn(it.text) }?.let { TO.find(it.text) }?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }; var j = i + 1
            while (j < m.size && !(m[j].role == "user" && ARRIVES.containsMatchIn(m[j].text))) j++
            if (with != null) { val part = m.subList(i + 1, j); val page = part.lastOrNull { it.role == "assistant" }
                if (page != null) out += Talk(with, part.filter { it.role == "user" && !it.text.startsWith("(") }.map { it.text.replace("*", "").trim() }.filter { it.isNotEmpty() }, page.text.replace(Regex("[*_#]"), "").replace(Regex("\\s+"), " ").trim().let { t -> if (t.length <= 240) t else "… " + t.takeLast(240).substringAfter(' ') }, page.time) }
            i = j }
        return out }

    private fun ago(at: Long, now: Long): String = when (val d = app.velthar.data.localDay(now) - app.velthar.data.localDay(at)) { 0L -> "heute, etwas früher"; 1L -> "gestern"; in 2L..13L -> "vor $d Tagen"; else -> "vor ${d / 7} Wochen" }
    /** For the narrator, when the player steps up to [who]: what the two of them already had, or what others passed on about it. */
    fun again(s: Story?, who: Local, now: Long): String { val all = talks(s); val mine = all.filter { it.with == who.name }
        mine.lastOrNull()?.let { t -> val before = mine.dropLast(1).flatMap { it.said }.takeLast(2)
            return " | WIEDERSEHEN: ${who.name} kennt den Spieler schon (${ago(t.at, now)}). " + (if (t.said.isEmpty()) "" else "Damals sagte oder tat er: ${t.said.takeLast(3).joinToString(" ") { "»${it.take(160)}«" }}. ") + "So endete es: »${t.ended}«. " + (word(s, who)?.let { "Der Spieler gab ${first(who.name)} sein Wort: »$it« ${first(who.name)} fragt danach, ohne zu drängen. " } ?: "") + (if (before.isEmpty()) "" else "Noch früher: ${before.joinToString(" ") { "»${it.take(120)}«" }}. ") +
                "Keine Vorstellung, kein Kennenlernen: ${first(who.name)} fängt selbst damit an, greift etwas Bestimmtes davon auf und hat seither darüber nachgedacht, etwas getan oder etwas gehört. Stell es nicht nach, führ es weiter." }
        val heard = all.lastOrNull { it.with != who.name && it.said.isNotEmpty() } ?: return ""
        return " | MAN REDET: ${heard.with} hat herumerzählt, was der Spieler ${ago(heard.at, now)} dort sagte oder tat: »${heard.said.last().take(160)}«. ${who.name} trifft ihn zum ersten Mal, hat davon aber gehört, nicht ganz richtig, und darf es beiläufig erwähnen." }

    /** The first thing they say when you stop at them again: your own last words, if they are short enough to be repeated. */
    fun greeting(s: Story?, who: Local, day: Long): String { word(s, who)?.let { w -> return listOf(tr("Du hast mir etwas versprochen: „$w“ Ich habe nicht nachgezählt, wie lange das her ist. Fast nicht.", "You promised me something: “$w” I haven't counted how long ago that was. Hardly."),
            tr("Ah. „$w“ Das waren deine Worte. Kommst du deswegen?", "Ah. “$w” Your words. Is that why you're here?")).let { it[Math.floorMod(who.id.hashCode() + day.toInt(), it.size)] } }
        val said = talks(s).lastOrNull { it.with == who.name }?.said?.lastOrNull()?.let(::quotable) ?: return hello(who, day)
        return listOf(tr("Da bist du ja wieder. „$said“, hast du gesagt. Das ging mir nicht aus dem Kopf.", "There you are again. “$said”, you said. I couldn't get it out of my head."),
            tr("Weißt du noch? „$said“ Ich schon. Und, stehst du dazu?", "Remember? “$said” I do. Well, do you stand by it?"),
            tr("Ich habe weitererzählt, was du gesagt hast: „$said“ Nicht jedem gefiel es.", "I passed on what you said: “$said” Not everybody liked it.")).let { it[Math.floorMod(who.id.hashCode() + day.toInt(), it.size)] } }
    /** The word the player gave [who] in their last talk, if they gave one. */
    fun word(s: Story?, who: Local): String? = talks(s).lastOrNull { it.with == who.name }?.said?.asReversed()?.firstNotNullOfOrNull { t -> Promises.read(Regex("[„“\"»]([^„“”\"«»]{6,160})[“”\"«]").find(t)?.groupValues?.get(1) ?: t) }?.takeIf { it.length <= 110 && it.none { c -> c in "„“”\"»«" } }

    /** Somebody you never spoke to has heard what you said to a neighbour, and got it from a third. Not everybody, and not for ever. */
    fun rumour(s: Story?, who: Local, day: Long, now: Long): String? { val t = talks(s).lastOrNull { it.said.isNotEmpty() } ?: return null
        if (t.with == who.name || now - t.at > 14 * 86_400_000L || Math.floorMod(who.id.hashCode() * 31 + day.toInt(), 5) > 1) return null
        val said = quotable(t.said.last()) ?: return null; val from = first(t.with)
        return listOf(tr("Du bist das also. $from erzählt jedem, du hättest gesagt: „$said“ Stimmt das?", "So that's you. $from tells everybody you said: “$said” Is that true?"),
            tr("„$said“ Das warst doch du? $from macht dich beim Erzählen übrigens größer.", "“$said” That was you, wasn't it? $from makes you taller when telling it, by the way."),
            tr("Bei uns kommt alles rum. „$said“ hast du zu $from gesagt. Bei mir kam zuerst etwas mit Ziegen an.", "Word gets round here. “$said” is what you said to $from. What reached me first had goats in it.")).let { it[Math.floorMod(who.id.hashCode() + day.toInt(), it.size)] } }

    /** Only what was said aloud can be quoted: the words in quotation marks, or a line that is no "I do this". */
    internal fun quotable(t: String): String? { val aloud = Regex("[„“\"»]([^„“”\"«»]{6,90})[“”\"«]").find(t)?.groupValues?.get(1)?.trim(); return aloud ?: t.takeIf { it.length in 6..90 && !Regex("^(ich|i|i'm|i’m|wir|we)(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(it) && it.none { c -> c in "„“”\"»«" } } }

    /** What is still to be done there, the newest first. */
    fun open(s: Story?): List<String> = s?.state?.quests.orEmpty().filter { it.isNotBlank() }.asReversed().take(3)

    /** A spoken line in quotation marks; what is quoted inside it gets the single ones. */
    fun inQuotes(line: String): String = tr("„${line.replace('„', '‚').replace('“', '‘')}“", "“${line.replace('“', '‘').replace('”', '’')}”")

    /** How someone who knows you says hello; the same all day. */
    fun hello(who: Local, day: Long): String = listOf(
        tr("Ach, du schon wieder. Ich hatte gehofft, dass du kommst.", "Oh, you again. I was hoping you'd come."),
        tr("Da bist du ja. Setz dich, wir waren noch nicht fertig.", "There you are. Sit down, we weren't finished."),
        tr("Dich kenne ich doch. Und du siehst aus, als hättest du Neuigkeiten.", "I know you. And you look like you have news."),
        tr("Man redet über dich. Keine Sorge, nur das Übliche.", "People talk about you. Don't worry, only the usual."),
    ).let { it[Math.floorMod(who.id.hashCode() + day.toInt(), it.size)] }
}
