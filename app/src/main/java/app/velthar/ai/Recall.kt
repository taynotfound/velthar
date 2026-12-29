package app.velthar.ai

import app.velthar.data.ChatMessage
import kotlin.math.ln

/**
 * Long-term memory by search instead of a longer prompt: only the summary and the last few messages are sent, so
 * what was said weeks ago lives on only as a line in the summary. Before each reply the player's message is
 * searched (BM25 over stemmed words, on the phone, offline, a few ms) against everything older – conversation
 * turns, memories, the life log – and the two or three best matches go into the turn as background.
 *
 * Word search runs offline; meaning search (Embeddings, via the Velthar server) adds paraphrases on top when the
 * server is switched on.
 */
object Recall {
    data class Doc(val text: String, val time: Long, val kind: String = "chat")

    private const val K1 = 1.2
    private const val B = 0.75
    private const val MAX_DOC = 420   // chars of one memory in the prompt

    private val STOP = (
        "aber alle allem allen aller alles also auch auf aus bei beim bin bis bist dann das dass dein deine dem den denn der des " +
        "dich die dies diese dieser dir doch dort du durch ein eine einem einen einer eines er es euch euer für gar gibt hab habe haben " +
        "hast hat hatte hier hin ich ihm ihn ihr ihre im in ins ist ja jetzt kann kannst kein keine mal man mein meine mich mir mit " +
        "nach nicht noch nur ob oder ohne schon sehr sein seine sich sie sind so soll über um und uns unser vom von vor war wäre " +
        "warum was weil wenn wer wie wieder wir wird wirst wo zu zum zur zwar etwas einfach gerade immer nie mehr viel wohl ganz " +
        "the and you your are was were have has had this that with for not but what when where who how can will just " +
        "morgen heute gestern abend gern gerne los okay wollen will willst machen mach geht gehen komm kommst sagen sagst weiss weiß " +
        "spieler erzähler"
        ).split(' ').map(::fold).toSet()

    private fun fold(s: String) = s.lowercase().replace('ä', 'a').replace('ö', 'o').replace('ü', 'u').replace("ß", "ss")

    private val SUFFIX = listOf("ungen", "heit", "keit", "lich", "isch", "chen", "ung", "end", "est", "ern", "ing", "es", "en", "er", "em", "st", "te", "e", "n", "s", "t")

    /** Lowercase, umlauts folded, stop words out, light German/English stemming ("Schiffes" → "schiff"). */
    fun terms(s: String): List<String> =
        fold(s).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 && it !in STOP }
            .map { w -> SUFFIX.firstOrNull { w.length - it.length >= 4 && w.endsWith(it) }?.let { w.dropLast(it.length) } ?: w }

    /** BM25 scores of [docs] for [query], best first; docs that share no word are left out. */
    fun score(query: String, docs: List<Doc>): List<Pair<Doc, Double>> {
        val q = terms(query).distinct()
        if (q.isEmpty() || docs.isEmpty()) return emptyList()
        val tf = docs.map { d -> terms(d.text).groupingBy { it }.eachCount() }
        val avg = tf.sumOf { it.values.sum() }.toDouble() / docs.size
        // Only distinctive words count: one that runs through a tenth of the chat ("Taverne") recalls nothing in particular.
        val df = q.associateWith { t -> tf.count { t in it } }.filterValues { it in 1..maxOf(1, docs.size / 10) }
        if (df.isEmpty()) return emptyList()
        return docs.indices.mapNotNull { i ->
            val len = tf[i].values.sum().toDouble()
            val s = df.keys.sumOf { t ->
                val f = tf[i][t] ?: return@sumOf 0.0
                val idf = ln(1 + (docs.size - df.getValue(t) + 0.5) / (df.getValue(t) + 0.5))
                idf * f * (K1 + 1) / (f + K1 * (1 - B + B * len / avg.coerceAtLeast(1.0)))
            }
            if (s > 0) docs[i] to s else null
        }.sortedByDescending { it.second }
    }

    /** The best [k] matches that clearly stand out (a single common word is not a memory). */
    fun best(query: String, docs: List<Doc>, k: Int = 3, minScore: Double = 0.5): List<Doc> {
        val hits = score(query, docs)
        val top = hits.firstOrNull()?.second ?: return emptyList()
        return hits.filter { it.second >= maxOf(minScore, top * 0.55) }.take(k).map { it.first }
    }

    /**
     * Old turns of a chat as searchable units: the player's line with the answer to it ("Spieler: … / Erishti: …"),
     * so a hit carries both sides. [upTo] = how many messages from the start count as old (the rest is sent anyway).
     */
    fun turns(messages: List<ChatMessage>, upTo: Int, nameOf: (ChatMessage) -> String): List<Doc> {
        val old = messages.take(upTo.coerceIn(0, messages.size)).filter { it.role != "image" && it.text.isNotBlank() }
        val out = mutableListOf<Doc>()
        var i = 0
        while (i < old.size) {
            val m = old[i]
            val next = old.getOrNull(i + 1)
            if (m.role == "user" && next != null && next.role != "user") {
                // "sagte: »…«" – with a bare "Spieler: Ich hasse Schiffe" the model took the "ich" for itself.
                out += Doc("der Spieler sagte: »" + clean(m.text, 160) + "« – " + nameOf(next) + " antwortete: »" + clean(next.text, 240) + "«", m.time); i += 2
            } else { out += Doc((if (m.role == "user") "der Spieler" else nameOf(m)) + " sagte: »" + clean(m.text, 300) + "«", m.time); i++ }
        }
        return out
    }

    private fun clean(s: String, max: Int) = s.replace("*", "").replace(Regex("\\s+"), " ").trim().let { if (it.length > max) it.take(max).substringBeforeLast(' ') + " …" else it }

    private fun ago(t: Long, now: Long): String {
        val d = ((now - t) / 86_400_000L).toInt()
        // The prompt speaks German whatever the reply language is.
        return when {
            t <= 0 -> "früher"
            d <= 0 -> "heute"
            d == 1 -> "gestern"
            d < 14 -> "vor $d Tagen"
            d < 60 -> "vor ${d / 7} Wochen"
            else -> "vor ${d / 30} Monaten"
        }
    }

    /** Prompt note with what fits the current message from long ago, or "". */
    fun note(query: String, docs: List<Doc>, now: Long = System.currentTimeMillis(), header: String = "FRÜHER ZWISCHEN EUCH", also: List<Doc> = emptyList()): String {
        if (docs.size < 3) return ""
        // Word hits first, then what the meaning search found (Embeddings) – "Boot" finds the turn about the ship.
        val hits = ((if (terms(query).isEmpty()) emptyList() else best(query, docs)) + also).distinct().take(3)
        if (hits.isEmpty()) return ""
        return " | $header (ältere Momente, die zum Thema passen – darauf darfst du dich beziehen, wenn es natürlich passt, " +
            "nicht wörtlich wiederholen, nichts dazuerfinden; was der Spieler über sich sagte, gilt für IHN, nicht für dich): " +
            hits.sortedBy { it.time }.joinToString(" ‖ ") { "[${ago(it.time, now)}] ${it.text.take(MAX_DOC)}" }
    }
}
