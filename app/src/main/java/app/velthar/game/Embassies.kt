package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import kotlin.random.Random

/**
 * Two places have fallen out, and you go between them. You talk to either side alone or to both at the table; whoever trusts you
 * tells you what they could do without, what they really want, and in the end why. The model plays the people and says how well you
 * listened; what they want, and whether they sign, is settled here, so a treaty is a riddle one solves by talking.
 */
object Embassies {
    const val TALKS = 8; const val OFFERS = 3; const val LONGEST = 600; const val KEY = "parley"; const val ME = "me"; const val MATE = "mate"; const val NOTE = "note"; const val ALL = "all"
    const val TRUST = 4; const val POINTS = 4; const val THIRD = 3
    /** How a talk went. [leaked]: you passed on what the other side had told you in confidence. */
    data class Mark(val force: Int, val leaked: Boolean)
    data class Letter(val quarrel: String, val a: Envoy, val b: Envoy, val seed: Long)

    fun quarrel(g: Parley) = Quarrels.of(g.quarrel) ?: Quarrels.ALL.first()
    fun fill(t: String, a: String, b: String) = t.replace("{A}", a).replace("{B}", b)
    fun fill(g: Parley, t: String) = fill(t, g.a.town, g.b.town)
    fun side(g: Parley, id: String) = if (id == "a") g.a else g.b
    fun other(id: String) = if (id == "a") "b" else "a"

    // ---- who writes to you
    private val SPEAKS = Regex("bürgermeist|mayor|diplomat|rat(?:smitglied|sfrau|sherr)|council|vorsteh|ältest|elder|richter|judge|schulz|vogt", RegexOption.IGNORE_CASE)
    /** Whoever speaks for a place: somebody in office if there is one. */
    fun envoy(d: Destination, seed: Long, now: Long): Envoy? { val folk = d.staysAt(now).map { it.who }.filter { it.talk && it.line.any(Char::isLetter) }.distinctBy { it.id }.sortedBy { it.id }; val who = folk.filter { SPEAKS.containsMatchIn(it.job) }.ifEmpty { folk }.randomOrNull(Random(seed)) ?: return null
        return Envoy(d.id, d.name, who.name, who.face, who.job, who.brief.ifBlank { "${who.job}, erwachsen" }) }
    /** Three letters a day, from places that exist for you. */
    fun letters(places: List<Destination>, day: Long, now: Long): List<Letter> { val q = Quarrels.ALL.shuffled(Random(day / 2)).let { l -> List(3) { l[(it + (day % 2).toInt() * 3) % l.size] } }; if (places.size < 2) return emptyList()
        return q.mapIndexedNotNull { i, x -> val seed = day * 31 + i * 7 + 1; val two = places.shuffled(Random(seed)).take(2); val a = envoy(two[0], seed, now); val b = envoy(two[1], seed + 1, now); if (a == null || b == null || a.name.callName() == b.name.callName()) null else Letter(x.id, a, b, seed) } }
    fun open(l: Letter, mate: String) = Parley(l.quarrel, l.seed, l.a, l.b, mate)

    // ---- what they want
    /** How much each point matters to a side: the first is dear to both (3), the others 2, 1, 0, and to the other side just the other way round. */
    fun weights(g: Parley, id: String): List<Int> { val l = listOf(2, 1, 0).shuffled(Random(g.seed * 17 + 3)); return listOf(3) + if (id == "a") l else l.map { 2 - it } }
    private fun share(id: String, choice: Int) = when (choice) { THIRD -> 2; 1 -> 1; 0 -> if (id == "a") 2 else 0; else -> if (id == "a") 0 else 2 }
    /** 0 to 12: what a treaty is worth to them. */
    fun worth(g: Parley, id: String, deal: List<Int> = g.deal) = weights(g, id).withIndex().sumOf { (i, w) -> w * share(id, deal[i]) }
    /** What they need in order to sign. Splitting everything is worth 6: only good friends sign that. */
    fun needs(g: Parley, id: String) = 9 - side(g, id).trust
    fun signs(g: Parley, id: String) = worth(g, id) >= needs(g, id)
    /** The point that hurts a side the most in the treaty as it stands. */
    fun sore(g: Parley, id: String): Int = weights(g, id).withIndex().maxByOrNull { (i, w) -> w * (2 - share(id, g.deal[i])) }!!.index
    fun mayThird(g: Parley) = g.a.open >= 3 && g.b.open >= 3
    fun choices(g: Parley, point: Int) = if (point == 0 && mayThird(g)) listOf(0, 1, 2, THIRD) else listOf(0, 1, 2)
    fun clause(g: Parley, i: Int, choice: Int = g.deal[i]): String { val q = quarrel(g); val p = q.points[i]; return fill(g, when (choice) { THIRD -> q.third; 0 -> p.a; 1 -> p.half; else -> p.b }) }
    /** The same with what it is about, for reading it on its own. */
    fun article(g: Parley, i: Int) = fill(g, quarrel(g).points[i].name) + ": " + clause(g, i)
    fun grade(g: Parley) = listOf("a", "b").map { worth(g, it) }.let { w -> if (w.all { it >= 10 }) 3 else if (w.all { it >= 8 }) 2 else 1 }
    fun gradeName(n: Int) = when (n) { 0 -> tr("Kein Vertrag", "No treaty"); 1 -> tr("Ein wackliger Frieden", "A shaky peace"); 2 -> tr("Ein guter Frieden", "A good peace"); else -> tr("Freundschaft", "Friendship") }

    // ---- what they tell
    fun secret(g: Parley, id: String) = fill(g, quarrel(g).let { if (id == "a") it.whyA else it.whyB })
    /** What somebody lets out when they trust you with [level]. */
    fun fact(g: Parley, id: String, level: Int): String? { val w = weights(g, id); fun p(x: Int) = fill(g, quarrel(g).points[w.indexOf(x)].name)
        return when (level) { 1 -> tr("„${p(0)}“ ist ${side(g, id).town} im Grunde egal.", "“${p(0)}” hardly matters to ${side(g, id).town}."); 2 -> tr("„${p(2)}“ ist ${side(g, id).town} viel wichtiger, als es klingt.", "“${p(2)}” matters to ${side(g, id).town} far more than it sounds."); 3 -> tr("Was ${side(g, id).town} verschweigt: ${secret(g, id)}", "What ${side(g, id).town} keeps quiet about: ${secret(g, id)}"); else -> null } }
    fun facts(g: Parley, id: String) = (1..side(g, id).open.coerceAtMost(3)).mapNotNull { fact(g, id, it) }

    // ---- a talk and what it does
    private val MARK = Regex("<(?:wertung|mark)\\b([^>]*)>", RegexOption.IGNORE_CASE)
    fun mark(raw: String): Mark { val a = MARK.findAll(raw).lastOrNull()?.groupValues?.get(1).orEmpty(); return Mark(Regex("kraft\\s*=\\s*[\"'„“]?\\s*(\\d)", RegexOption.IGNORE_CASE).find(a)?.groupValues?.get(1)?.toInt()?.coerceIn(0, 3) ?: 1, Regex("verraten\\s*=\\s*[\"'„“]?\\s*(?:ja|yes|true)", RegexOption.IGNORE_CASE).containsMatchIn(a)) }
    private fun step(force: Int) = when (force) { 0 -> -1; 1 -> 0; 2 -> 1; else -> 2 }
    /** At the table a good word reaches whoever trusts you less, a very good one both; a bad one annoys both. */
    fun moves(g: Parley, m: Mark): Pair<Int, Int> { var (a, b) = when (g.room) { "a" -> step(m.force) to 0; "b" -> 0 to step(m.force); else -> when (m.force) { 0 -> -1 to -1; 1 -> 0 to 0; 2 -> if (g.a.trust <= g.b.trust) 1 to 0 else 0 to 1; else -> 1 to 1 } }
        // Passing on a secret always gets back to where it came from.
        if (m.leaked) { if (g.room != "a" && g.a.open > 0) a = -2; if (g.room != "b" && g.b.open > 0) b = -2 }; return a to b }
    fun talked(g: Parley, m: Mark, words: String, answer: List<ParleySaid>): Parley { val (x, y) = moves(g, m); fun next(e: Envoy, by: Int) = (e.trust + by).coerceIn(0, TRUST).let { e.copy(trust = it, open = maxOf(e.open, it)) }
        val n = g.copy(a = next(g.a, x), b = next(g.b, y)); val notes = listOf("a", "b").flatMap { id -> (side(g, id).open + 1..side(n, id).open).mapNotNull { fact(n, id, it) } }
        return n.copy(talks = g.talks + 1, said = g.said + ParleySaid(g.room, ME, words) + answer + notes.map { ParleySaid(g.room, NOTE, it) } + (if (m.leaked && (x == -2 || y == -2)) listOf(ParleySaid(g.room, NOTE, tr("Du hast Vertrauliches weitergesagt. Das spricht sich herum.", "You passed on something told in confidence. Word gets round."))) else emptyList())) }
    fun mayTalk(g: Parley) = g.grade == null && g.talks < TALKS
    /** A refusal costs an offer; after the last one they go home. */
    fun offered(g: Parley): Parley = if (signs(g, "a") && signs(g, "b")) g.copy(offers = g.offers + 1, grade = grade(g)) else g.copy(offers = g.offers + 1, grade = if (g.offers + 1 >= OFFERS) 0 else null)

    // ---- what the model is asked
    /** Their favourite sentence helps them find their voice once; after that they would only repeat it. */
    private fun about(g: Parley, id: String, fresh: Boolean) = side(g, id).brief.let { if (fresh) it else it.substringBefore("; typischer Satz") }.trimEnd('.')
    private fun person(g: Parley, id: String): String { val e = side(g, id); val w = weights(g, id); fun p(x: Int) = "»${fill(g, quarrel(g).points[w.indexOf(x)].name)}«"
        return "- ${e.name} spricht für ${e.town}. ${about(g, id, g.said.none { it.who == id })}.\n  Am liebsten hätte ${e.name}: ${quarrel(g).points.indices.joinToString("; ") { fill(g, quarrel(g).points[it].let { q -> if (id == "a") q.a else q.b }) }}." +
            "\n  GEHEIM: ${p(0)} ist eigentlich egal. ${p(2)} ist wichtiger, als es klingt. Wahrer Grund bei ${p(3)}: ${secret(g, id)}" +
            "\n  VERTRAUEN zum Vermittler: ${listOf("keins, kühl und förmlich", "ein wenig", "spürbar, wird offener", "groß", "voll und ganz")[e.trust]}. " + (if (e.open == 0) "Bisher nichts verraten." else "Hat dem Vermittler schon verraten: ${facts(g, id).joinToString(" ")}") }
    fun system(g: Parley, player: String, mate: Character?, sheet: (Character) -> String, rules: String): String { val at = if (g.room == ALL) listOf("a", "b") else listOf(g.room); val next = at.mapNotNull { id -> side(g, id).open.takeIf { it < 3 }?.let { id to fact(g, id, it + 1) } }
        return """
Ein Streit zwischen zwei Orten in Velthar, halb komisch, halb ernst. $player vermittelt. Schreibe auf ${Prompts.LANG}, wie auf die letzten Worte von $player geantwortet wird.
${Prompts.LANG_STYLE}
DER STREIT: ${fill(g, quarrel(g).hook)}
DIE STREITPUNKTE: ${quarrel(g).points.joinToString("; ") { fill(g, it.name) }}
WER DA IST${if (g.room == ALL) " (beide am runden Tisch)" else " (unter vier Augen, niemand sonst hört zu)"}:
${at.joinToString("\n") { person(g, it) }}${mate?.let { "\n" + sheet(it).trim() + "\n  ROLLE HIER: begleitet $player und flüstert nur mit $player" }.orEmpty()}
${if (g.room != ALL) other(g.room).let { o -> if (side(g, o).open == 0) "" else "WAS $player VON ${side(g, o).name} (${side(g, o).town}) IM VERTRAUEN WEISS (nur zum Prüfen, die Figur hier kennt es NICHT): ${facts(g, o).joinToString(" ")}" } else "Was eine Seite $player im Vertrauen gesagt hat, weiß die andere NICHT."}
$rules
REGELN:
- ${if (g.room == ALL) "Beide sprechen, je ein Beitrag, und reden dabei auch aneinander vorbei oder gegeneinander." else "${side(g, g.room).name} spricht, ein oder zwei Beiträge."} Je 15 bis 55 Wörter, mit eigener Stimme, einem greifbaren Detail aus dem eigenen Ort und höchstens einer Geste in *Sternchen*. Geh auf das ein, was $player wirklich gesagt hat.
- Wie offen jemand ist, folgt dem VERTRAUEN. Geheimes wird nicht ausgeplaudert und nicht als Rätsel vor sich hergetragen.${if (next.isEmpty()) "" else " Nur wenn die letzten Worte von $player kraft 2 oder 3 verdienen, ${if (g.room == ALL) "lässt die Seite mit weniger Vertrauen" else "lässt die Figur"} genau dies durchblicken, in eigenen Worten und wie nebenbei: ${next.minByOrNull { side(g, it.first).trust }!!.second}"}
- Ein typischer Satz zeigt nur den Tonfall: nicht wörtlich verwenden. Keine Wendung wiederholen, die im Gespräch schon vorkam.
- Sagt $player etwas weiter, das im Vertrauen gesagt wurde: Die Figur horcht auf, ist betroffen oder nutzt es aus und sagt offen, dass sie sich nun fragt, was über sie selbst weitererzählt wird.
- Niemand unterschreibt hier etwas oder sagt einen Vertrag zu. $player spricht nicht. Ob $player Mann oder Frau ist, bleibt offen, wenn es nirgends steht; also auch kein „Fremder“ oder „Freundin“ als Anrede.${mate?.let { "\n- Zum Schluss darf ${it.name} $player einen Satz zuflüstern: eine Beobachtung über die Leute hier, kein Lösungsweg." }.orEmpty()}
FORMAT: für jeden Beitrag <say who="NAME">Text</say>. Danach als letzte Zeile <wertung kraft="0-3" verraten="ja|nein"/>, ehrlich und streng, nur für die letzten Worte von $player:
- kraft: 0 = beleidigend, drängend oder leer; 1 = höflich, aber allgemein; 2 = hört wirklich zu: greift etwas Bestimmtes auf, fragt nach dem Warum oder bietet etwas Greifbares an; 3 = selten: trifft genau, was diese Person beschäftigt.
- verraten: ja nur, wenn $player der einen Seite etwas weitersagt, das die andere im Vertrauen gesagt hat (siehe oben).
""".trimEnd() }
    fun talk(g: Parley, words: String, names: Map<String, String>): List<ChatMessage> { val out = mutableListOf<ChatMessage>()
        for (s in g.said.filter { it.room == g.room && it.who != NOTE }.takeLast(14)) if (s.who == ME) out += ChatMessage("user", s.text) else { val line = "<say who=\"${names[s.who]}\">${s.text}</say>"; if (out.lastOrNull()?.role == "assistant") out[out.lastIndex] = out.last().copy(text = out.last().text + "\n" + line) else out += ChatMessage("assistant", line) }
        return out.dropWhile { it.role == "assistant" } + ChatMessage("user", words) }

    /** Everybody reads the treaty. How it goes is settled in [g], which has been [offered]. */
    fun reading(g: Parley, player: String, mate: Character?, sheet: (Character) -> String, rules: String): String { val done = (g.grade ?: 0) > 0
        fun says(id: String) = "- ${side(g, id).name} (${side(g, id).town}) " + (if (signs(g, id)) "UNTERSCHREIBT" + (if (done) "" else " oder täte es") else "UNTERSCHREIBT NICHT") + ". Am meisten stört: »${clause(g, sore(g, id))}«" + if (g.deal[0] == THIRD) ". Der wahre Grund ist damit gut aufgehoben: ${secret(g, id)} (nicht vor der anderen Seite aussprechen, nur spüren lassen)" else ""
        return """
Ein Streit zwischen zwei Orten in Velthar, halb komisch, halb ernst. $player hat vermittelt und legt jetzt den Vertrag auf den Tisch. Schreibe auf ${Prompts.LANG}, was dann geschieht.
${Prompts.LANG_STYLE}
DER STREIT: ${fill(g, quarrel(g).hook)}
DER VERTRAG:
${quarrel(g).points.indices.joinToString("\n") { "${it + 1}. ${fill(g, quarrel(g).points[it].name)}: ${clause(g, it)}" }}
WER DA IST:
${listOf("a", "b").joinToString("\n") { val e = side(g, it); "- ${e.name} spricht für ${e.town}. ${about(g, it, false)}." }}${mate?.let { "\n" + sheet(it).trim() + "\n  ROLLE HIER: begleitet $player" }.orEmpty()}
DAS STEHT FEST:
${says("a")}
${says("b")}
DAS ERGEBNIS: ${if (done) gradeName(g.grade!!) + ". Beide unterschreiben." else if (g.grade == 0) "Die Verhandlungen sind gescheitert, alle reisen ab. Niemandem geschieht etwas, aber der Streit bleibt." else "Noch kein Vertrag. Man bleibt am Tisch."}
$rules
REGELN:
- Vier bis sechs Beiträge, abwechselnd, je 10 bis 35 Wörter. Sie lesen laut mit, stolpern über einen bestimmten Punkt und sagen, was er für ihren Ort bedeutet.${if (done) " Am Ende eine kleine, unerwartete Geste zwischen den beiden." else " Wer nicht unterschreibt, sagt klar, welcher Punkt fehlt."}
- Eigene Stimmen, höchstens eine Geste in *Sternchen* pro Beitrag. $player spricht nicht. Ob $player Mann oder Frau ist, bleibt offen, wenn es nirgends steht. Der Vertrag wird nicht verändert. Keine Wendung kommt zweimal vor.
FORMAT: für jeden Beitrag <say who="NAME">Text</say>, sonst nichts.
""".trim() }
    fun lays() = tr("Hier ist der Vertrag. Lest ihn in Ruhe.", "Here is the treaty. Take your time reading it.")
    /** When nobody can write it, it is read all the same. */
    fun plain(g: Parley): List<TalkLine> = listOf(TalkLine(ME, lays())) + listOf("a", "b").map { id -> TalkLine(id, article(g, sore(g, id)).let { c -> if (signs(g, id)) tr("*liest* $c. Daran werden wir uns gewöhnen. *unterschreibt*", "*reads* $c. We shall get used to that. *signs*") else tr("*liest* $c. Nein. Das unterschreibe ich so nicht.", "*reads* $c. No. I won't sign it like this.") }) }

    // ---- what stays
    fun done(g: Parley, now: Long = System.currentTimeMillis()) = Treaty(g.quarrel, g.a.place, g.a.town, g.b.place, g.b.town, g.grade ?: 0, (0 until POINTS).map { article(g, it) }, now)
    fun of(place: String, all: List<Treaty>) = all.filter { it.a == place || it.b == place }
    private fun far(t: Treaty, place: String) = if (t.a == place) t.bName else t.aName
    /** Hangs in the town hall, or wherever the middle of the place is. */
    fun notes(d: Destination, site: String, all: List<Treaty>): List<Note> { val hall = d.plan.places.firstOrNull { d.kind(it.id) == "townhall" }?.id ?: d.plan.places.first().id; if (site != hall) return emptyList()
        return of(d.id, all).takeLast(3).reversed().mapNotNull { t -> val q = Quarrels.of(t.quarrel) ?: return@mapNotNull null
            Note((if (t.grade > 0) "📜 " else "🕯️ ") + fill(q.title, t.aName, t.bName), if (t.grade == 0) tr("Der Streit mit ${far(t, d.id)} dauert an. Jemand hat hier Platz für einen Vertrag gelassen.", "The quarrel with ${far(t, d.id)} goes on. Somebody has left room here for a treaty.") else tr("Vertrag mit ${far(t, d.id)}, ausgehandelt von dir: ", "Treaty with ${far(t, d.id)}, negotiated by you: ") + t.clauses.joinToString("; ") + ".") } }
    /** What everybody there knows about you, for the narrator. */
    fun known(place: String, all: List<Treaty>): String = of(place, all).lastOrNull()?.let { t -> val q = Quarrels.of(t.quarrel) ?: return ""; "; im Ort weiß jeder: Der Spieler hat im Streit mit ${far(t, place)} (»${fill(q.title, t.aName, t.bName)}«) vermittelt, " + (if (t.grade == 0) "vergeblich" else "seitdem gilt: ${t.clauses.first()}") }.orEmpty()
    fun board(place: String, all: List<Treaty>): String = of(place, all).lastOrNull { it.grade > 0 }?.let { tr("📜 Frieden mit ${far(it, place)}\n", "📜 At peace with ${far(it, place)}\n") }.orEmpty()
    fun headline(t: Treaty): Gazette.Item? { val q = Quarrels.of(t.quarrel) ?: return null; return if (t.grade == 0) Gazette.Item("🕯️", tr("Gespräche gescheitert: ${t.aName} und ${t.bName}", "Talks fail: ${t.aName} and ${t.bName}"), fill(q.hook, t.aName, t.bName))
        else Gazette.Item("📜", tr("${t.aName} und ${t.bName} schließen Frieden", "${t.aName} and ${t.bName} make peace"), t.clauses.first() + ".") }
}
