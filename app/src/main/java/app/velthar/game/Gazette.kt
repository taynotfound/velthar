package app.velthar.game

import app.velthar.data.callName
import app.velthar.data.Character
import app.velthar.data.Talk
import app.velthar.data.tr

/**
 * "Der Velthar-Bote": the week in town, put together from what is already stored – new friendships and rivalries,
 * who was seen together, overheard talks, adventures, gossip about the player. No AI call, nothing to miss: it
 * is simply there when you look, and empty weeks print nothing.
 */
object Gazette {
    const val WEEK_MS = 7 * 86_400_000L

    data class Item(val emoji: String, val title: String, val text: String)

    fun week(people: List<Character>, talks: List<Talk>, now: Long = System.currentTimeMillis(), stories: List<app.velthar.data.Story> = emptyList(), cases: List<app.velthar.data.CaseDone> = emptyList(), trials: List<app.velthar.data.TrialDone> = emptyList(), treaties: List<app.velthar.data.Treaty> = emptyList()): List<Item> {
        val from = now - WEEK_MS
        val byId = people.associateBy { it.id }
        fun n(id: String) = byId[id]?.name?.callName() ?: "?"
        val pairs = people.flatMap { a -> a.bonds.filter { it.id in byId && a.id < it.id }.map { a to it } }
        val out = mutableListOf<Item>()
        stories.filter { it.coup != null && (it.ending?.time ?: 0) >= from }.sortedByDescending { it.ending!!.time }.take(2).mapNotNull(Coups::headline).let { out += it }
        cases.filter { it.time >= from }.takeLast(2).reversed().mapNotNull(Cases::headline).let { out += it }
        trials.filter { it.time >= from }.takeLast(2).reversed().mapNotNull(Trials::headline).let { out += it }
        treaties.filter { it.time >= from }.takeLast(2).reversed().mapNotNull(Embassies::headline).let { out += it }
        pairs.filter { it.second.friendsSince >= from }.forEach { (a, b) ->
            out += Item("🤝", tr("Neue Freundschaft: ${n(a.id)} & ${n(b.id)}", "New friendship: ${n(a.id)} & ${n(b.id)}"),
                tr("Zuletzt zusammen gesehen: ${b.place}.", "Last seen together: ${b.place}."))
        }
        pairs.filter { it.second.rivalsSince >= from }.forEach { (a, b) ->
            out += Item("⚡", tr("Zerwürfnis: ${n(a.id)} gegen ${n(b.id)}", "Falling-out: ${n(a.id)} vs ${n(b.id)}"),
                tr("Die beiden gehen sich neuerdings aus dem Weg.", "The two have been avoiding each other lately."))
        }
        pairs.filter { it.second.lastMet >= from && it.second.friendsSince < from && it.second.rivalsSince < from }.maxByOrNull { it.second.met }?.let { (a, b) ->
            out += Item("👀", tr("Oft zusammen gesehen", "Often seen together"),
                tr("${n(a.id)} und ${n(b.id)} – ${b.met}× getroffen, zuletzt ${b.place}.", "${n(a.id)} and ${n(b.id)} – met ${b.met}×, last at ${b.place}."))
        }
        talks.filter { it.time >= from && it.topic.isNotBlank() }.takeLast(2).forEach { t ->
            out += Item("👂", tr("Mitgehört: ${n(t.a)} & ${n(t.b)}", "Overheard: ${n(t.a)} & ${n(t.b)}"), "»${t.topic}« – ${t.place}")
        }
        people.flatMap { c -> c.lifeLog.filter { it.time >= from && it.with.size <= 1 && "geredet" !in it.text && "Talked with" !in it.text }.map { c to it } }
            .sortedByDescending { it.second.time }.take(3).forEach { (c, e) ->
                out += Item("🗺️", c.name.callName() + (e.place.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), e.text)
            }
        // What friends passed on about the player – the town talks about you too.
        pairs.flatMap { (a, b) -> listOfNotNull(app.velthar.ai.Facts.tellable(b.heard).lastOrNull()?.let { n(b.id) to (n(a.id) to it) }) }.firstOrNull()?.let { (teller, p) ->
            out += Item("🗞️", tr("Man spricht über dich", "People are talking about you"),
                tr("$teller hat ${p.first} erzählt: ${p.second}", "$teller told ${p.first}: ${p.second}"))
        }
        return out
    }

    /** The same week as a real article: written by the narrator once a day, from these notes and nothing else. */
    fun system(filters: app.velthar.data.Filters) = """
Du bist die Redaktion des „Velthar-Boten“, der kleinen Zeitung einer Grenzstadt (Dark Fantasy, Dampf und Runen). Schreibe auf ${app.velthar.ai.Prompts.LANG}.
Aus den NOTIZEN machst du den Leitartikel der Woche: trocken-komisch, mit Liebe zum Klatsch, wie ein Lokalreporter, der alle kennt.
- Erste Zeile: nur die Schlagzeile (höchstens 8 Wörter, ohne Anführungszeichen). Danach 2–3 kurze Absätze, zusammen höchstens 130 Wörter.
- Nur, was in den Notizen steht: keine neuen Namen, Ereignisse oder Beziehungen. Ausschmücken darfst du Tonfall und Wetter, nicht die Tatsachen.
- Der Spieler heißt in der Zeitung „eine stadtbekannte Person“, wenn er vorkommt. Kein Markdown, keine Sternchen, keine Tags.
${app.velthar.ai.Prompts.contentRules(filters)}
""".trim()

    fun notes(items: List<Item>) = "NOTIZEN:\n" + items.joinToString("\n") { "- ${it.title}: ${it.text}" }

    /** Headline and article, or null when what came back isn't one. */
    fun parse(raw: String, day: Long): app.velthar.data.Paper? {
        val lines = raw.replace("*", "").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val title = lines.firstOrNull()?.trimStart('#', ' ')?.trim('"', '„', '“', '”', '»', '«').orEmpty()
        val text = lines.drop(1).joinToString("\n\n")
        return if (title.length in 3..90 && text.length in 80..2000) app.velthar.data.Paper(day, title, text) else null
    }
}
