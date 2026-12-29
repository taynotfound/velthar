package app.velthar.game

import app.velthar.data.*

/** The way an adventure has taken: every page knows where it plays, so the places in a row are the road. */
object Journey {
    /** A place on the road. [page]: the message you first came there with. */
    data class Stop(val where: Where, val page: Int)
    /** [stops]: every place once, in the order you came to them. [steps]: from which to which, also back again. */
    data class Road(val stops: List<Stop>, val steps: List<Pair<Int, Int>>, val now: Int, val inside: Boolean = false) {
        /** What stands under a stop. Inside one big place it is the room: "Torhalle", not five times "Versunkene Krone". */
        fun name(x: Stop) = (if (inside) x.where.place.substringAfter(",").trim().ifEmpty { Journey.name(x.where) } else Journey.name(x.where)).replaceFirstChar { it.uppercase() } }

    /** "Hafen, Pier 3" and "Hafen, vor der Laterne" are one place. */
    fun name(w: Where) = w.place.substringBefore(",").substringBefore(" (").substringBefore(" – ").trim().ifEmpty { w.place.trim() }
    private fun key(w: Where) = name(w).lowercase().replace(Regex("^(im|in|am|an|auf|vor|bei|beim|unter|der|die|das|dem|den|the|at|on)\\s+|^(in|an|auf|vor|bei|unter|at|on)\\s+(der|dem|den|die|das|the)\\s+"), "").replace(Regex("^(der|die|das|dem|den|the)\\s+"), "")

    /** The name on the sign: »Zum Krummen Krug«. */
    private fun sign(t: String) = Regex("[»„“\"«]([^»„“”\"«]{4,})[«“”\"»]").find(t)?.groupValues?.get(1)?.lowercase()
    private val SMALL = setOf("der", "die", "das", "dem", "den", "des", "von", "vom", "zum", "zur", "am", "im", "an", "in", "the", "of", "at")
    /** "Hafen" and "Hafen von Graufurt" are one place, "Brücke" and "Gasthaus an der Brücke" are two. */
    fun same(a: Where, b: Where): Boolean { val x = key(a); val y = key(b); if (x == y) return true; val words = { t: String -> t.split(Regex("[^\\p{L}\\d]+")).filter { it.isNotEmpty() && it !in SMALL } }
        sign(a.place)?.let { if (it == sign(b.place)) return true }
        val p = words(x); val q = words(y); return p.isNotEmpty() && q.isNotEmpty() && p[0] == q[0] && (q.containsAll(p) || p.containsAll(q)) }
    /** For the narrator: what the places of this tale are called, so that coming back means the same name again. */
    fun known(s: Story): String = of(s).stops.takeLast(8).takeIf { it.isNotEmpty() }?.joinToString("; ", " | BEKANNTE ORTE (seid ihr dort oder kehrt ihr dorthin zurück, schreibe location wortgleich so; ein neuer Ort bekommt einen neuen Namen): ") { it.where.place }.orEmpty()

    /** For the narrator: the clock has stood still for some pages, so this turn it has to move on. */
    fun clock(s: Story): String { if (Dreams.isDream(s)) return ""; val now = s.state.time.trim(); if (now.isEmpty()) return " | UHR: Noch keine Zeit bekannt – setze in <state> \"time\" (z. B. \"Tag 1, 21:40\")."
        val still = s.messages.filter { it.role == "assistant" && it.place != null }.takeLastWhile { it.place?.time?.trim() == now }.size
        return if (still < 2) "" else " | UHR: steht seit $still Runden auf »$now«. Seitdem ist Zeit vergangen (ein Gespräch dauert Minuten, eine Suche oder ein Weg länger): setze in <state> eine passende spätere \"time\" im selben Format." }

    /** For the narrator: a tale that lingers in its beginning gets its turning point, and too many open questions get an answer. */
    private val MORNING = Regex("morgen(?!s? nie)|aufwach|wache? .{0,20}auf|tagesanbruch|morning|wake up", RegexOption.IGNORE_CASE)
    /** After such a night there is always a way into the next morning, also when the narrator forgets to offer one. */
    fun choices(options: List<String>, tender: Embers.At, said: String): List<String> = if (tender != Embers.At.AFTER || options.isEmpty() || MORNING.containsMatchIn(said) || options.any { MORNING.containsMatchIn(it) }) options
        else options.take(2) + app.velthar.data.tr("Ich schlafe ein und wache am nächsten Morgen neben dir auf.", "I fall asleep and wake up next to you in the morning.")
    /** [tender]: two of them are close right now; then nobody is sent on, and the choices stay with the two. */
    fun pace(s: Story, tender: Embers.At = Embers.At.NONE, said: String = ""): String { if (tender != Embers.At.NONE && s.learn.isBlank() && s.ending == null && s.coup == null && !Dreams.isDream(s)) return closing(s).orEmpty() + brief(s) +
            " | ZU ZWEIT: Diese Szene gehört den beiden. Kein Aufbruch, kein Überfall, kein Klopfen, kein neuer Auftrag, und das Gespräch springt nicht zu alten Plänen zurück. " + (if (tender == Embers.At.AFTER && MORNING.containsMatchIn(said)) "Die Nacht ist um: Erzähl den Morgen danach (Licht, Geräusche, wer zuerst wach war, was sich zwischen den beiden verändert hat) und setze in <state> die \"time\" auf den nächsten Tag. Danach darf der Tag beginnen." else if (tender == Embers.At.AFTER) "Sie kommt zur Ruhe und darf leise enden, mit einem kleinen Bild statt mit einem Haken; eine der drei OPTIONEN führt in den nächsten Morgen, die anderen bleiben noch kurz da."
                else "Die drei OPTIONEN bleiben alle in diesem Moment: eine kommt näher, eine fragt oder sagt etwas Persönliches, eine lässt sich Zeit oder bremst liebevoll. Keine führt weg.")
        if (s.coup != null) return if (s.ending != null) "" else brief(s); if (s.learn.isNotBlank() || s.ending != null || Dreams.isDream(s)) return ""; val n = Endings.turns(s); val open = s.state.threads
        val turn = when { s.state.act <= 1 && n >= 7 -> " | WENDEPUNKT: Die Ausgangslage dauert schon $n Züge. Jetzt geschieht etwas, hinter das niemand mehr zurück kann (Verrat, Fund, Verlust, Angriff), und es trifft den zentralen Konflikt. Setze in <state> \"act\": 2."
            s.state.act == 2 && n >= 16 -> " | WENDEPUNKT: Die Geschichte läuft seit $n Zügen. Führe sie auf ihren Tiefpunkt und in die Entscheidung über den zentralen Konflikt. Setze in <state> \"act\": 3."; else -> "" }
        return turn + (closing(s) ?: away(s)) + brief(s) + if (s.state.act >= 3 && open.size in 1..3) " | ERNTE: Die Geschichte läuft auf ihr Ende zu. Öffne keine neue Frage mehr${if (open.size > 1) ", auch nicht durch Zettel, Fremde oder Zeichen" else ""}. Beantworte in dieser Szene im Geschehen »${open.first()}« und nimm es in <state> aus \"threads\" heraus${if (open.size > 1) "; die übrigen folgen auf den nächsten Seiten" else ""}."
            else if (open.size < 4) "" else " | OFFENE FÄDEN: Es sind genug (${open.size}). Öffne keinen neuen. Beantworte jetzt im Geschehen, klar und mit Folgen: »${open.first()}«, und lass ihn in <state> aus \"threads\" weg." }

    /** For the narrator: the last act is not another middle. It decides the conflict, and then it lets go. */
    private fun closing(s: Story): String? { val from = s.messages.indexOfFirst { (it.opens?.act ?: 0) >= 3 }; if (from < 0 || s.state.act < 3) return null; val n = s.messages.drop(from).count { it.role == "user" }
        return when { n < 5 -> null
            n < 8 -> " | SCHLUSS NAHT: Der letzte Akt läuft seit $n Zügen. In dieser Szene fällt die Entscheidung über den zentralen Konflikt »${s.state.conflict}«, durch das, was der Spieler tut. Kein neues Hindernis, keine neue Figur, kein neuer Ort."
            else -> " | LETZTE SZENE: Der zentrale Konflikt »${s.state.conflict}« ist in dieser Szene entschieden und vorbei; schreib das Ergebnis in \"settled\". Zeig, was sich dadurch verändert hat, und lass es ausklingen. Diesmal KEIN Haken und keine neue Gefahr am Ende. Die drei OPTIONEN sind Arten, Abschied zu nehmen oder etwas zu Ende zu bringen." } }

    /** How many pages in a row have played in one and the same spot: from the gate of a castle to its cellar is a way, too. */
    fun lingering(s: Story): Int { val all = s.messages.mapNotNull { it.place?.takeIf { w -> it.role == "assistant" && w.place.isNotBlank() } }; val here = all.lastOrNull() ?: return 0; return all.takeLastWhile { it.place.trim().equals(here.place.trim(), true) }.size }
    /** For the narrator: the tale has stood in one spot for long, so it moves; a tale that can only play here changes the spot instead. */
    private fun away(s: Story): String { val n = lingering(s); if (n < 4) return ""; val here = s.messages.last { it.role == "assistant" && !it.place?.place.isNullOrBlank() }.place!!.place
        return " | AUFBRUCH: Seit $n Szenen spielt alles an »$here«. " + (if (n >= 6) "Das endet JETZT: Fass den Weg in einem Satz zusammen und lass diese Szene an einem neuen Ort ankommen, der zum Konflikt gehört; schreib ihn in <state> als \"location\", dazu einen neuen \"beat\" und eine spätere \"time\"."
            else "Bring das laufende Gespräch in dieser Szene zu einem Ergebnis. Mindestens zwei der drei OPTIONEN führen von hier weg zu einem konkreten neuen Ort.") +
            " Nur wenn die Geschichte ihrem Wesen nach hier festsitzt (Zelle, Schiff auf See, eingeschlossen), verändert stattdessen ein Ereignis den Ort unumkehrbar." }
    /** For the narrator: scenes grow with every one that was too long, so it is told in time. */
    private fun brief(s: Story): String { val last = s.messages.filter { it.role == "assistant" }.takeLast(2).map { it.text.split(Regex("\\s+")).size }; val n = if (last.size < 2) 0 else last.average().toInt()
        return if (n <= 145) "" else " | LÄNGE: Die letzten Szenen hatten rund $n Wörter, das ist zu lang. Diesmal höchstens 120: eine Wendung, höchstens zwei sprechende Figuren, keine Wiederholung von schon Gesagtem oder Beschriebenem." }
    /** The act after this turn. The narrator was asked for the turning point three times and forgot to write it down: then the book does. */
    fun act(s: Story, said: Int): Int { if (s.learn.isNotBlank() || s.ending != null) return said; val n = Endings.turns(s); if (Dreams.isDream(s)) return Dreams.act(n, s.state.act, said); if (s.coup != null) return maxOf(s.state.act, Coups.act(Coups.stand(s.messages))); return maxOf(s.state.act, when { said <= 1 && n >= 10 -> 2; said == 2 && n >= 19 -> 3; else -> said }) }   // a tale never goes back an act

    /** What stands over the page when the tale enters its second or third act; an act is never opened twice. */
    fun opening(s: Story, act: Int, beat: String): ActOpening? = if (act < 2 || act <= s.state.act || s.learn.isNotBlank() || s.messages.any { (it.opens?.act ?: 0) >= act }) null
        else ActOpening(act, beat.trim().trim('.').takeIf { it.length in 2..60 && !it.equals(s.state.beat.trim().trim('.'), true) }.orEmpty())

    /** The road to draw: from place to place, or from room to room when the whole tale plays in one or two big ones. */
    fun drawn(s: Story): Road { val r = of(s); if (r.stops.size > 2) return r; val rooms = road(s) { a, b -> a.place.trim().equals(b.place.trim(), true) }; return if (rooms.stops.size > maxOf(2, r.stops.size)) rooms.copy(inside = true) else r }
    fun of(s: Story): Road = road(s, ::same)
    private fun road(s: Story, same: (Where, Where) -> Boolean): Road { val stops = mutableListOf<Stop>(); val steps = mutableListOf<Pair<Int, Int>>(); var at = -1
        s.messages.forEachIndexed { i, m -> val w = m.place?.takeIf { it.place.isNotBlank() } ?: return@forEachIndexed
            var k = stops.indexOfFirst { same(it.where, w) }; if (k < 0) { stops += Stop(w, i); k = stops.lastIndex }
            if (at >= 0 && k != at && (at to k) !in steps) steps += at to k; at = k }
        return Road(stops, steps, at) }

    /** The message that brings you to a new place, for a heading over that page; not over the very first. */
    fun arrivals(s: Story): Map<ChatMessage, Where> { var last: Where? = null; val out = java.util.IdentityHashMap<ChatMessage, Where>()
        s.messages.forEach { m -> val w = m.place?.takeIf { it.place.isNotBlank() } ?: return@forEach; if (last?.let { same(it, w) } == false) out[m] = w; last = w }
        return out }

    /** In a talk: the reply with which you both arrive somewhere. After a goodbye the same place counts anew. */
    fun meetings(all: List<ChatMessage>): Map<ChatMessage, Where> { var last: Where? = null; val out = java.util.IdentityHashMap<ChatMessage, Where>()
        all.filter { it.role == "assistant" }.forEach { m -> val w = m.place?.takeIf { it.place.isNotBlank() }; if (w != null && last?.let { same(it, w) } != true) out[m] = w; last = w }
        return out }
    /** Somewhere the two of you have been: in a talk, or on the adventure called [story]. [id] and [at] lead back to the page. */
    data class Been(val where: Where, val time: Long, val id: String, val at: Int, val story: String? = null, val world: String = "velthar")
    /** Every place you shared with [c], the latest first, each once. */
    fun together(c: Character, chat: List<ChatMessage>, stories: List<Story>): List<Been> { val met = meetings(chat)
        val talks = chat.mapIndexedNotNull { i, m -> met[m]?.let { Been(it, m.time, c.id, i, world = Life.mapOf(c).id) } }
        val roads = Paths.lived(stories).filter { c.id in it.companionIds }.flatMap { s -> of(s).stops.map { Been(it.where, s.messages[it.page].time, s.id, it.page, s.title, s.worldId) } }
        val out = mutableListOf<Been>(); (talks + roads).sortedByDescending { it.time }.forEach { b -> if (out.none { same(it.where, b.where) }) out += b }; return out }

    /** The last [n] places when the way got long; the steps between them stay. */
    fun last(r: Road, n: Int): Road { if (r.stops.size <= n) return r; val keep = r.stops.indices.sortedByDescending { if (it == r.now) Int.MAX_VALUE else it }.take(n).sorted(); val to = keep.withIndex().associate { it.value to it.index }
        return Road(keep.map { r.stops[it] }, r.steps.mapNotNull { (a, b) -> (to[a] ?: return@mapNotNull null) to (to[b] ?: return@mapNotNull null) }, to.getValue(r.now), r.inside) }
}
