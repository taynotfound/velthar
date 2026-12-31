package app.velthar.game

import app.velthar.data.*

/**
 * Closeness has a history: a first time is told differently from the tenth. What is kept is small (when, where, one sentence they said),
 * stays on the phone and only goes to a model together with a love scene.
 */
object Nights {
    private fun its(c: Character, n: Night, t: Long) = t - n.at in -8 * 3_600_000L..10 * 3_600_000L && c.nights.minByOrNull { kotlin.math.abs(it.at - t) }?.at == n.at
    /** What the player confessed on that evening, or last of all when no evening is meant. */
    fun confessed(c: Character, n: Night?) = Candor.told(if (n == null) c else c.copy(candid = c.candid.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true })).lastOrNull()
    /** What they granted for a first right guess on that evening, or last of all. */
    fun wish(c: Character, n: Night?) = Blind.granted(if (n == null) c else c.copy(blind = c.blind.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true })).lastOrNull()
    /** The last round of "whoever kisses first loses" on that evening: true when the player won it. */
    fun lastHold(c: Character, n: Night?): Boolean? = c.holds.lastOrNull { x -> n == null || x.substringBefore('/').toLongOrNull()?.let { its(c, n, it) } == true }?.let { '+' in it }
    /** The same for the AI, who won and what was confessed; blank when nothing was played. */
    private fun played(c: Character, n: Night): String { val who = c.name.callName(); val h = c.holds.filter { x -> x.substringBefore('/').toLongOrNull()?.let { its(c, n, it) } == true }; val won = h.count { '+' in it }
        val said = confessed(c, n); val shut = c.copy(blind = c.blind.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true }); val felt = Blind.players(shut).lastOrNull(); val read = Blind.theirs(shut).lastOrNull(); val wish = Blind.granted(shut).lastOrNull()
        return listOfNotNull(if (h.isEmpty()) null else "ihr habt gespielt, wer zuerst küsst, verliert; " + (if (h.size == 1) (if (won == 1) "$who hat es nicht ausgehalten und den Spieler zuerst geküsst, der Spieler hat also gewonnen" else "der Spieler hat es nicht ausgehalten und $who zuerst geküsst, $who hat also gewonnen") else "der Spieler hat $won Mal gewonnen und $who ${h.size - won} Mal"),
            Owe.all(c).lastOrNull { its(c, n, it.at) }?.let { (if (it.mine) "der SPIELER hat $who einen Schuldschein geschrieben" else "$who hat dem Spieler einen Schuldschein geschrieben") + ": »${it.what}«" + (if (it.done > 0) " (inzwischen eingelöst)" else " (noch nicht eingelöst)") }, Owe.all(c).lastOrNull { it.done > 0 && its(c, n, it.done) }?.let { (if (it.mine) "$who hat einen Schuldschein eingelöst, den der SPIELER geschrieben hatte" else "der Spieler hat einen Schuldschein von $who eingelöst") + ": »${it.what}«" },
            felt?.let { "der SPIELER hatte die Augen zu und hat erraten, dass $who den Spieler ${it.withDe} berührt hat" + (wish?.let { w -> ", gleich beim ersten Mal, und hat sich dafür von $who gewünscht: ${w.wasDe.replace("{N}", who)}" } ?: "") },
            read?.let { "$who hatte die Augen zu und hat erraten, dass der Spieler $who ${it.withDe} berührt hat" },
            Waltz.danced(c.danced.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true }).lastOrNull()?.let { (near, feet) -> "ihr habt ohne Musik getanzt" + (if (near >= Waltz.CLOSE) ", bis ihr nur noch Wange an Wange standet" else "") + (if (feet > 0) ", und der SPIELER ist $who dabei auf den Fuß getreten" else "") },
            hour(c, n)?.let { h -> (if (h.first) "der SPIELER durfte eine Stunde lang bestimmen, und $who hat gehorcht" else "$who durfte eine Stunde lang bestimmen, und der SPIELER hat gehorcht") + Reign.best(h).let { b -> if (b.isEmpty()) "" else "; ein Befehl war »$b«" } },
            Tumble.thrown(c.dice.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true }).lastOrNull()?.let { t -> "ihr habt mit zwei Würfeln gewürfelt, was ihr tut und wo; zuletzt fiel »${t.what.name}, ${t.spot.name}«" },
            said?.let { (q, a) -> "bei Wahrheit oder Kuss hat $who den Spieler gefragt »${q.text}«, und der SPIELER hat geantwortet »${a.take(160)}«" }).joinToString("; ") }
    private fun hour(c: Character, n: Night) = Reign.ruled(c.ruled.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true }).lastOrNull()
    /** What the two of them played on that evening, a line each; every game belongs to the evening nearest to it. */
    fun games(c: Character, n: Night): List<String> { val who = c.name.callName(); fun its(t: Long) = its(c, n, t)
        val holds = c.holds.filter { x -> x.substringBefore('/').toLongOrNull()?.let(::its) == true }; val won = holds.count { '+' in it }; val lost = holds.size - won; val told = c.candid.map { it.split('\t') }.filter { it.size == 3 && it[0].toLongOrNull()?.let(::its) == true }; val yours = told.count { it[1].startsWith("<") }; val theirs = told.size - yours
        val blind = c.blind.filter { x -> x.substringBefore('\t').toLongOrNull()?.let(::its) == true }; val seen = Blind.players(c.copy(blind = blind)) + Blind.theirs(c.copy(blind = blind)); val wish = Blind.granted(c.copy(blind = blind)).lastOrNull()
        val dice = c.dice.filter { x -> x.substringBefore('\t').toLongOrNull()?.let(::its) == true }
        val floor = Waltz.danced(c.danced.filter { x -> x.substringBefore('\t').toLongOrNull()?.let(::its) == true })
        return Owe.all(c).flatMap { o -> listOfNotNull(if (its(o.at)) (if (o.mine) tr("📜 Schuldschein für $who: ", "📜 A note of hand for $who: ") else tr("📜 Schuldschein von $who: ", "📜 A note of hand from $who: ")) + o.what else null, if (o.done > 0 && its(o.done)) tr("📜 Eingelöst: ", "📜 Called in: ") + o.what else null) } + listOfNotNull(hour(c, n)?.let { h -> (if (h.first) tr("👑 Eine Stunde hast du bestimmt", "👑 For an hour, you decided") else tr("👑 Eine Stunde hat $who bestimmt", "👑 For an hour, $who decided")) + Reign.best(h).let { b -> if (b.isEmpty()) "" else tr(": „$b“", ": “$b”") } }, if (floor.isEmpty()) null else tr("🎶 Getanzt, ohne Musik: ", "🎶 Danced, without music: ") + Waltz.room(floor.maxOf { it.first }) + floor.sumOf { it.second }.let { f -> if (f == 0) "" else if (f == 1) tr(". Einmal auf den Fuß getreten", ". One foot trodden on") else tr(". $f Mal auf den Fuß getreten", ". $f times on a foot") }, if (dice.isEmpty()) null else Tumble.thrown(dice).lastOrNull()?.let { t -> (if (dice.size == 1) tr("🎲 Ein Wurf mit zwei Würfeln: ", "🎲 One throw of two dice: ") else tr("🎲 ${dice.size} Würfe mit zwei Würfeln, zuletzt: ", "🎲 ${dice.size} throws of two dice, the last one: ")) + "${t.what.name}, ${t.spot.name}" }, if (seen.isEmpty()) null else tr("🙈 Mit geschlossenen Augen erraten: ", "🙈 Guessed with eyes shut: ") + seen.distinct().joinToString { it.name }, wish?.let { tr("🎁 Dein Wunsch: ", "🎁 Your wish: ") + tr(it.wasDe, it.wasEn).replace("{N}", who) }, if (holds.isEmpty()) null else if (holds.size > 1) tr("💋 Wer zuerst küsst, verliert: du $won, $who $lost", "💋 Whoever kisses first loses: you $won, $who $lost") else if (won == 1) tr("💋 $who hat zuerst geküsst und verloren.", "💋 $who kissed first and lost.") else tr("💋 Du hast zuerst geküsst und verloren.", "💋 You kissed first and lost."),
            if (told.isEmpty()) null else "🗝️ " + listOfNotNull(if (yours == 0) null else if (yours == 1) tr("eine Wahrheit von dir", "one truth of yours") else tr("$yours Wahrheiten von dir", "$yours truths of yours"), if (theirs == 0) null else if (theirs == 1) tr("eine von $who", "one of $who's") else tr("$theirs von $who", "$theirs of $who's")).joinToString(", ").replaceFirstChar { it.uppercase() }) }

    private const val HOURS = 10 * 3_600_000L; private const val DAY = 86_400_000L
    private val SAID = Regex("\\*[^*]*\\*")
    /** Something they said, short enough to remember: the words, not what happened. */
    private fun line(t: String, c: Character, tale: Boolean) = lines(t, c, tale).filter { it.length in 16..110 }.maxByOrNull { it.length }.orEmpty()
    /** The sentences [c] speaks in it. In an adventure a narrator writes: only what stands in quotes and is theirs counts there. */
    fun lines(t: String, c: Character, tale: Boolean = false): List<String> { val own = if (tale) app.velthar.ai.RadioPlay.cast(t, listOf(app.velthar.ai.RadioPlay.Role(c.name, app.velthar.ai.NaturalVoice.voiceFor(c), who = c))).filter { it.role?.name == c.name }.joinToString("\n") { it.text } else t.replace(SAID, "\n")
        return own.split(Regex("(?<=[.!?…])\\s+|\\n+")).map { it.trim().trim('"', '„', '“', '”', '»', '«', ',').trim() }.filter { it.length in 4..160 && it.any(Char::isLetter) }.distinct() }
    /** The player says which sentence an evening hangs on; it stands above it in the chronicle, and it is what they are reminded of. Only what was really said. */
    fun named(nights: List<Night>, at: Long, said: String, page: List<ChatMessage>, c: Character) = nights.map { n -> if (n.at == at && page.any { it.role == "assistant" && said in lines(it.text, c, n.why.startsWith("»")) }) n.copy(said = said) else n }

    /** One answer, short enough to keep: whole sentences, gestures and all. A long page is kept from where the two get close, not from the weather it opens with. */
    fun moment(t: String): String { val all = t.replace(Regex("\\s+"), " ").trim(); if (all.length <= MOMENT) return all
        val from = Regex("(?<=[.!?…*])\\s+").split(all).let { l -> l.indexOfFirst(Embers::near).let { i -> if (i <= 0) 0 else l.take(i).sumOf { it.length + 1 } } }; val s = all.drop(from).let { if (all.take(from).count { c -> c == '*' } % 2 == 1) "*$it" else it }; if (s.length <= MOMENT) return s
        val cut = s.take(MOMENT); val end = cut.indexOfLast { it in ".!?…" }; return (if (end > MOMENT / 3) cut.take(end + 1) else cut.substringBeforeLast(' ') + " …").let { if (it.count { c -> c == '*' } % 2 == 1) "$it*" else it } }
    private const val MOMENT = 420
    /** The evening these lines belong to, while it is still tonight: for the heart right where one has just read it. */
    fun tonight(c: Character, turns: List<ChatMessage>, book: String = "", now: Long = System.currentTimeMillis()): Night? = c.nights.lastOrNull()?.takeIf { !it.stopped && !it.quit && now - it.at < HOURS && lasts(it, turns, book, now) && (if (book.isEmpty()) !it.why.startsWith("»") else it.why == book) }
    /** A heart on one moment of an evening, or taken off again. Only what stands on that page, and only what they did or said. */
    fun loved(nights: List<Night>, at: Long, text: String, page: List<ChatMessage>) = nights.map { n -> val m = page.firstOrNull { it.role == "assistant" && it.text == text }; if (n.at != at || m == null) n else moment(text).let { if (n.best == it) n.copy(best = "", bestHot = false) else n.copy(best = it, bestHot = m.adult) } }

    private val SELF = Regex("(?<!\\p{L})(?:ich|mich|mir|mein\\p{L}*|i|me|my)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val NO_VERB = setOf("erst", "jetzt", "fast", "nicht", "dort", "zuletzt", "sanft", "leicht", "dicht", "fest", "selbst", "zuerst", "mit", "seit", "gut", "laut", "is", "as", "his", "its", "always", "perhaps")
    /** "*lifts the bottle*" is somebody's gesture: read aloud it needs to say whose. */
    fun gesture(t: String, name: String): String { val s = t.trim(); if (s.isEmpty()) return ""; val first = s.takeWhile { it.isLetter() }; val low = first.lowercase()
        val verb = low.length > 2 && low !in NO_VERB && (low.endsWith("t") || Lang.en && low.endsWith("s")) && !s.drop(first.length).startsWith(",")
        return (if (verb) "$name $low" + s.drop(first.length) else s.replaceFirstChar { it.uppercase() }).let { if (it.last() in ".!?…:") it else "$it." } }
    /** An evening as an audiobook: the words in their voices, the gestures from the narrator, and at the end their own view of it. */
    fun aloud(page: List<ChatMessage>, name: String, me: app.velthar.ai.RadioPlay.Role, her: app.velthar.ai.RadioPlay.Role, eyes: String = ""): List<app.velthar.ai.RadioPlay.Line> { val spoken = { s: String -> s.any(Char::isLetterOrDigit) }
        return page.filter { it.role != "image" }.flatMap { m -> val mine = m.role == "user"
            Regex("\\*([^*]+)\\*|([^*]+)").findAll(m.text).mapNotNull { x -> val does = x.groupValues[1]; val says = x.groupValues[2].trim()
                if (does.isEmpty()) says.takeIf(spoken)?.let { app.velthar.ai.RadioPlay.Line(it, if (mine) me else her, m.text) }
                else does.takeIf(spoken)?.let { g -> if (mine) app.velthar.ai.RadioPlay.Line(g.trim().replaceFirstChar { it.uppercase() }, me, m.text) else app.velthar.ai.RadioPlay.Line(gesture(g, name), if (SELF.containsMatchIn(g)) her else null, m.text) } }.toList() } +
            listOfNotNull(eyes.takeIf(spoken)?.let { app.velthar.ai.RadioPlay.Line(it, her, it) }) }

    private const val ARTICLE = "(?:der|die|das|den|dem|ein(?:e[nmrs]?)?|kein(?:e[nmrs]?)?|(?:m|d|s)ein(?:e[nmrs]?)?|jede[nmrs]?|the|an?|my|your|his|her|one|every)"
    /** Is somebody of that name being talked about? "Undo one button" is not about Button. */
    fun speaksOf(text: String, name: String) = name.isNotBlank() && Regex("(?<!\\p{L})(?:($ARTICLE)\\s+)?" + Regex.escape(name) + "(?!\\p{L})", RegexOption.IGNORE_CASE).findAll(text).any { it.groupValues[1].isEmpty() }
    /** The one companion a page is about; nobody if there are two or more in it. */
    fun withWhom(comps: List<Character>, page: String): Character? = comps.filter { it.kindOf == Kind.HUMAN && !it.dead && page.contains(it.name.callName(), true) }.singleOrNull()
    /** The one the last pages are about, whom the player is close with. [turns] may end with either side. */
    fun near(comps: List<Character>, turns: List<ChatMessage>): Character? = withWhom(comps.filter { !it.isPlayer }, turns.takeLast(3).joinToString(" ") { it.text })?.takeIf { it.affection >= 40 }
    /** So many pages without a touch, and a scene is over. */
    private const val PAGES = 6
    /** What came out this evening belongs to it, however late the evening began. */
    fun brought(nights: List<Night>, t: Plan?, now: Long = System.currentTimeMillis()): List<Night> { val last = nights.lastOrNull() ?: return nights
        return if (t == null || t.out.isEmpty() || last.why.startsWith("»") || now - last.at >= HOURS) nights else nights.dropLast(1) + last.copy(things = t.out) }
    /** What [Night.why] says of an evening in an adventure. */
    fun book(title: String) = "»$title«".take(80)
    /** A chat goes by the clock; a book is opened where it was closed, be it a day later. [book]: "" in a chat. */
    private fun scene(turns: List<ChatMessage>, book: String) = if (book.isEmpty()) Embers.sitting(turns) else turns
    private fun lasts(n: Night, turns: List<ChatMessage>, book: String, now: Long): Boolean { if (now - n.at < HOURS) return true; if (book.isEmpty() || n.why != book) return false
        val since = turns.filter { it.role != "image" && it.time >= n.at - BESIDE }; val near = since.indices.filter { Embers.near(since[it].text) }
        return near.isNotEmpty() && (near + since.size).zipWithNext().all { (a, b) -> b - a <= PAGES } }
    /** After an answer: is this a night to remember? One evening is one entry; its sentence may still get better. */
    fun kept(c: Character, turns: List<ChatMessage>, p: Profile, now: Long = System.currentTimeMillis(), place: String = c.scene, why: String = "", book: String = ""): List<Night> {
        if (!Grown.sensual(p) || c.affection < 40 || Embers.at(scene(turns, book), p.filters.safeword) != Embers.At.THERE) return c.nights
        val said = turns.lastOrNull { it.role == "assistant" }?.text?.let { line(it, c, book.isNotEmpty()) }.orEmpty(); val last = c.nights.lastOrNull(); val new = listOfNotNull(Embers.found(c, turns.lastOrNull { it.role == "user" }?.text.orEmpty(), turns.lastOrNull { it.role == "assistant" }?.text.orEmpty())); val here = scene(turns, book); val made = Amends.mended(here, c.name).let { it >= 0 && here.size - it <= 40 }
        return if (last != null && lasts(last, turns, book, now)) c.nights.dropLast(1) + last.copy(said = last.said.ifBlank { said }, why = last.why.ifBlank { why }, found = last.found + new, made = last.made || made) else room(c.nights + Night(now, place.take(60), said, why.take(80), found = new, made = made)) }
    const val MOST = 30
    /** The oldest make room, but never a favourite; what came to light on them, and that they were there at all, stays. */
    fun room(nights: List<Night>): List<Night> { var l = nights; while (l.size > MOST) { val i = l.dropLast(1).indexOfFirst { !it.dear && it.best.isEmpty() }; if (i < 0) return l; val gone = l[i]; val rest = l.filterIndexed { k, _ -> k != i }; l = listOf(rest[0].copy(found = (gone.found + rest[0].found).distinct(), older = rest[0].older + gone.older + 1)) + rest.drop(1) }; return l }
    /** How many evenings there have been, those no longer listed included. */
    fun many(nights: List<Night>) = nights.sumOf { 1 + it.older }
    /** "Vergessen" takes the evening, not the older ones it stands for. */
    fun without(nights: List<Night>, at: Long): List<Night> { val gone = nights.firstOrNull { it.at == at } ?: return nights; val rest = nights.filter { it.at != at }; return if (gone.older == 0 || rest.isEmpty()) rest else listOf(rest[0].copy(older = rest[0].older + gone.older)) + rest.drop(1) }

    private const val BESIDE = 10 * 60_000L
    /** Where that evening was told: the chat, or the adventure named in it. [stories]: title to pages. */
    private fun told(n: Night, chat: List<ChatMessage>, stories: List<Pair<String, List<ChatMessage>>>) = (if (!n.why.startsWith("»")) listOf(chat) else stories.filter { book(it.first) == n.why }.map { it.second }).firstOrNull { l -> l.any { kotlin.math.abs(it.time - n.at) <= BESIDE } }.orEmpty()
    fun readable(n: Night, chat: List<ChatMessage>, stories: List<Pair<String, List<ChatMessage>>>) = told(n, chat, stories).isNotEmpty()
    /** The evening itself, to read again: from shortly before it got close until shortly after, over a break if it was picked up later. */
    fun passage(n: Night, chat: List<ChatMessage>, stories: List<Pair<String, List<ChatMessage>>>): List<ChatMessage> {
        val t = Pickup.joined(told(n, chat, stories)).filter { it.role == "user" || it.role == "assistant" }; val at = t.indices.minByOrNull { kotlin.math.abs(t[it].time - n.at) } ?: return emptyList()
        if (n.why.startsWith("»")) { val near = t.indices.filter { Embers.near(t[it].text) }; val c = near.indices.minByOrNull { kotlin.math.abs(near[it] - at) } ?: return t.subList(maxOf(0, at - 2), minOf(t.size, at + 4)).filter { it.text.isNotBlank() }
            var a = c; while (a > 0 && near[a] - near[a - 1] <= PAGES) a--
            var b = c; while (b < near.lastIndex && near[b + 1] - near[b] <= PAGES) b++
            return t.subList(maxOf(0, near[a] - 2), minOf(t.size, near[b] + 4)).filter { it.text.isNotBlank() } }
        fun on(i: Int) = t[i].time - t[i - 1].time <= Pickup.APART || Pickup.isIt(t[i].text)
        var from = at; while (from > 0 && on(from)) from--
        var to = at; while (to < t.lastIndex && on(to + 1)) to++
        val s = t.subList(from, to + 1); val first = s.indexOfFirst { Embers.near(it.text) }; val last = s.indexOfLast { Embers.near(it.text) }
        return (if (first < 0) s else s.subList(maxOf(0, first - 2), minOf(s.size, last + 4))).filterNot { Pickup.isIt(it.text) || it.text.isBlank() } }

    fun eyesKey(charId: String) = "night:$charId"
    /** Seen through their eyes: only an evening both of them saw through to the end, and that is still there to read. */
    fun mayTell(n: Night, page: List<ChatMessage>, c: Character, p: Profile) = n.eyes.isEmpty() && !n.stopped && !n.quit && !c.dead && c.kindOf == Kind.HUMAN && Grown.sensual(p) && page.any { it.role == "assistant" }
    /** What they go by: that evening, word for word, and what each of them wished for afterwards. */
    fun eyes(n: Night, page: List<ChatMessage>, c: Character? = null): String { val tale = n.why.startsWith("»"); val from = maxOf(0, page.size - 16)
        // In a chat both say "I" and "you", and they mixed up who had done what. So it is taken apart: who does, who says.
        fun told(m: ChatMessage): String { val t = m.text.replace(Regex("\\s+"), " ").trim().take(500); if (tale) return (if (m.role == "user") "Spieler: " else "Erzähler: ") + t
            val mine = m.role == "user"; return PARTS.findAll(t).mapNotNull { p -> val does = p.groupValues[1].trim(); val says = p.groupValues[2].trim().trim('"', '„', '“', '”', '»', '«')
                if (does.isNotEmpty()) (if (mine) "Der SPIELER tut das: " + (app.velthar.ai.OnePerson.ofPlayer(does)?.takeIf { it != does || !Regex("\\bI\\b").containsMatchIn(does) } ?: "$does („ich“ und „I“ ist hier der Spieler, „dich“ und „you“ bist du)") else "DU tust das: " + does.replace(Regex("(?<!\\p{L})(dich|dir|dein\\p{L}*)(?!\\p{L})")) { w -> when (w.value) { "dich" -> "den Spieler"; "dir" -> "dem Spieler"; else -> w.value + " (des Spielers)" } } + if (Regex("\\byour?\\b").containsMatchIn(does)) " (“you” ist hier der Spieler)" else "")
                else if (says.any(Char::isLetter)) (if (mine) "Der SPIELER sagt: »$says«" else "DU sagst: »$says«") else null }.joinToString("\n") }
        return listOf("ORT" to n.place, "ANLASS" to n.why, "DAVOR" to (if (n.made) "Du warst gekränkt, der Spieler hat sich entschuldigt, und ihr habt euch vertragen" else ""), "DABEI WAR" to Tryst.told(n.things, "dir"), "GESPIELT" to (c?.let { played(it, n) } ?: "")).filter { it.second.isNotBlank() }.joinToString("") { "${it.first}: ${it.second}\n" } +
            "DIESER ABEND, der Reihe nach:\n" + (if (from > 4) page.take(4).joinToString("\n", postfix = "\n(…)\n", transform = ::told) else if (from > 0) page.take(from).joinToString("\n", postfix = "\n", transform = ::told) else "") + page.drop(from).joinToString("\n", transform = ::told) +
            (if (n.next.isBlank()) "" else "\nERST DANACH, für ein anderes Mal, sagte der SPIELER: »${n.next}« An diesem Abend war das noch nicht so.") + "\nIn deinem Text heißt der Spieler „du“, nie bei seinem Namen, nie „er“ oder „sie“; du selbst bist „ich“. Was du nur denkst, darf neu sein; was jemand tut, sagt oder mitbringt, steht oben, und mehr geschah nicht." }
    private val PARTS = Regex("\\*([^*]+)\\*|([^*]+)")

    /** Picked up where it broke off: still the same evening, so it moves along instead of becoming two. [turns]: the talk before that. */
    fun resumed(nights: List<Night>, turns: List<ChatMessage>, now: Long = System.currentTimeMillis()): List<Night> { val last = nights.lastOrNull() ?: return nights; val scene = Pickup.scene(turns); if (scene.isEmpty()) return nights
        return if (last.at >= scene.first().time && last.at <= scene.last().time + Pickup.APART) nights.dropLast(1) + last.copy(at = now) else nights }

    private val NEXT = Regex("(?:beim |das )?nächste[sn]? mal|next time|wenn wir (?:das )?wieder", RegexOption.IGNORE_CASE)
    private fun forNext(t: String) = t.replace(SAID, " ").split(Regex("(?<=[.!?…])\\s+|\\n+")).map { it.trim().trim('"', '„', '“', '”', '»', '«') }.lastOrNull { NEXT.containsMatchIn(it) && it.length in 16..160 && !it.endsWith("?") && !Grown.youngWords(it) }.orEmpty()
    /** "Next time slower": said by one of the two while it is still that evening, and kept with it. [turns]: the talk with the answer last. */
    fun wished(nights: List<Night>, turns: List<ChatMessage>, p: Profile, now: Long = System.currentTimeMillis(), book: String = ""): List<Night> { val last = nights.lastOrNull()?.takeIf { lasts(it, turns, book, now) } ?: return nights
        if (!Grown.sensual(p) || Embers.at(scene(turns.dropLastWhile { it.role == "assistant" }, book), p.filters.safeword) == Embers.At.NONE) return nights
        val mine = forNext(turns.lastOrNull { it.role == "user" }?.text.orEmpty()); val hers = forNext(turns.lastOrNull()?.takeIf { it.role == "assistant" }?.text.orEmpty())
        return if (mine.isEmpty() && hers.isEmpty()) nights else nights.dropLast(1) + last.copy(next = mine.ifEmpty { last.next }, hers = hers.ifEmpty { last.hers }) }

    private val WITHOUT = Regex("(?<!\\p{L})(?:nicht|kein\\p{L}*|nie|niemals|ohne|lieber kein\\p{L}*|weniger|not|no|never|without|don't|less)(?!\\p{L})(?! (?:eile|hast|so lange warten|aufhören|genug|hurry|stop))", RegexOption.IGNORE_CASE)
    /** Stopped in the middle of it: remembered without a word about it, so that nobody begins the next time as if nothing had been. [before]: the talk, with or without the stop itself. */
    fun halted(nights: List<Night>, before: List<ChatMessage>, p: Profile, now: Long = System.currentTimeMillis(), book: String = ""): List<Night> { val last = nights.lastOrNull()?.takeIf { lasts(it, before, book, now) } ?: return nights
        return if (Embers.at(scene(before.dropLastWhile { it.role == "user" && app.velthar.ai.Prompts.signal(it.text, p.filters.safeword) == 3 }, book), p.filters.safeword).let { it == Embers.At.THERE || it == Embers.At.NEARING }) nights.dropLast(1) + last.copy(stopped = true) else nights }

    /** They said the word themselves in the answer that is last in [turns]: kept, so that the next time is theirs to begin. */
    fun quit(nights: List<Night>, turns: List<ChatMessage>, p: Profile, hook: String = "", now: Long = System.currentTimeMillis(), book: String = ""): List<Night> { val last = nights.lastOrNull()?.takeIf { lasts(it, turns, book, now) && !it.quit } ?: return nights
        return if (Grown.sensual(p) && turns.lastOrNull()?.role == "assistant" && Agreed.hers(turns, hook, "").isNotEmpty()) nights.dropLast(1) + last.copy(quit = true) else nights }

    /** The first closeness after a stop, and nobody has asked yet. */
    fun mustAsk(c: Character, turns: List<ChatMessage>, safeword: String = "", book: Boolean = false): Boolean { val halt = c.nights.lastOrNull()?.takeIf { it.stopped } ?: return false
        val since = (if (book) turns.filter { it.time > halt.at } else Embers.sitting(turns)).let { t -> t.drop(t.indexOfLast { it.role == "user" && app.velthar.ai.Prompts.signal(it.text, safeword) == 3 } + 1) }; val first = since.indexOfFirst { it.role == "user" && Embers.near(it.text) }
        return first >= 0 && since.drop(first).none { it.role == "assistant" } }
    /** Instead of the whole scene: one honest question. */
    fun question(c: Character): String { val n = c.name.callName(); return " | ERST FRAGEN: Beim letzten Mal hat der Spieler gestoppt, und das war sein gutes Recht. $n erwidert die Nähe von eben, geht aber KEINEN Schritt weiter, sondern fragt schon im ERSTEN gesprochenen Satz, warm und auf die eigene Art, ob ihm das gerade recht ist und was er heute möchte. Eine echte Frage, auf die auch ein Nein eine gute Antwort ist; danach endet die Antwort, nichts anderes wird angefangen. " +
        "Kein Vorwurf, kein Spott, keine Prüfung und kein Wort darüber, dass er gegangen sei oder etwas verdorben habe. " }

    /** What tonight is: the game that is going on, or the evening the two had agreed on. */
    fun why(turns: List<ChatMessage>, t: Plan?, today: Long, hour: Int, safeword: String = ""): String = Dates.running(turns, safeword, 1)?.title ?: t?.takeIf { Tryst.due(it, today, hour) == Tryst.Due.NOW }?.let { tr("Verabredet", "A date") }.orEmpty()

    private val AGAIN = Regex("wei(?:ß|ss)t du noch|erinnerst du dich|denkst du (?:auch )?(?:noch|manchmal) an|do you remember|remember (?:when|that|the)|do you (?:still|ever) think (?:of|about)", RegexOption.IGNORE_CASE)
    /** What the chronicle puts into the text field: one evening, by its own words. */
    fun ask(n: Night): String { val where = n.place.trim(); val said = n.said.trim(); return (if (n.title.isNotBlank()) tr("Weißt du noch, unser Abend „${n.title}“?", "Do you remember our evening “${n.title}”?") else tr("Weißt du noch, unser Abend", "Do you remember our evening") + (if (where.isEmpty()) "" else " ($where)") + "?") + (if (said.isEmpty()) "" else tr(" Da hast du gesagt: »$said«", " You said: “$said”")) }
    const val TITLE_MOST = 40
    /** False for a name that [titled] would not take. */
    fun nameable(text: String) = text.replace(Regex("[„“”\"*]"), "").let { it.isBlank() || Embers.aboutMe(it) != null }
    /** What the two call an evening; blank takes the name away again, and what may not stand anywhere doesn't stand here. */
    fun titled(l: List<Night>, at: Long, text: String): List<Night> { val t = text.replace(Regex("[„“”\"*]"), "").let { if (it.isBlank()) "" else Embers.aboutMe(it)?.trim()?.take(TITLE_MOST)?.trim() ?: return l }; return l.map { if (it.at == at) it.copy(title = t) else it } }
    /** Asking for another evening like that one, in words [Tryst.read] understands. */
    fun again(n: Night, hour: Int): String { val where = n.place.trim().let { if (it.isEmpty()) "" else " ($it)" }; val late = hour >= 18 || hour < 5
        return tr((if (late) "Morgen Abend" else "Heute Abend") + " komme ich zu dir, so wie damals$where. Nur diesmal ohne Eile.", (if (late) "Tomorrow night" else "Tonight") + " I'll come to you, like back then$where. Only this time without any hurry.") }
    private val LAST = Regex("last time|letzte[sn]? mal", RegexOption.IGNORE_CASE)
    private val LIKE = Regex("wie damals|like back then|like last time|wie (?:beim )?letzte[sn]? mal", RegexOption.IGNORE_CASE)
    /** For an evening that is meant to be like an earlier one. */
    fun like(c: Character, word: String): String { if (!LIKE.containsMatchIn(word)) return ""; val n = c.nights.filterNot { it.stopped || it.quit }.asReversed().let { l -> l.firstOrNull { it.place.length > 3 && word.contains(it.place, true) } ?: l.firstOrNull { it.dear && !LAST.containsMatchIn(word) } ?: l.firstOrNull() } ?: return ""
        return "Er soll an einen früheren Abend anknüpfen" + (if (n.place.isBlank()) "" else " (${n.place})") + (if (n.said.isBlank()) "" else ", an dem ${c.name.callName()} sagte: »${n.said}«") + ". Eine Einzelheit von damals ist wieder da, und eine ist mit Absicht anders; die Überraschung gehört ${c.name.callName()}. " }

    /** Which of their evenings the player means; null when it is about something else. */
    fun meant(c: Character, text: String): Night? { if (!AGAIN.containsMatchIn(text)) return null; val told = c.nights.filterNot { it.stopped || it.quit }.asReversed()
        return told.firstOrNull { it.title.length > 2 && Regex("(?<!\\p{L})" + Regex.escape(it.title) + "(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(text) } ?: told.firstOrNull { it.said.isNotBlank() && it.said in text } ?: told.firstOrNull { it.place.length > 3 && text.contains(it.place, true) } ?: (told.firstOrNull { it.dear && !LAST.containsMatchIn(text) } ?: told.firstOrNull())?.takeIf { Regex("abend|nacht|\\bnight|evening", RegexOption.IGNORE_CASE).containsMatchIn(text) || Embers.near(text) } }
    private val AND_THEN = Regex("(?<!\\p{L})(?:damals|mitgebracht|mitgehabt|dabei(?:gehabt)?|an (?:dem|jenem) abend|in (?:der|jener) nacht|vorbereitet|hast du da|war da|bring|brought|that (?:evening|night)|back then)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** Asked on about the evening they have just remembered: what was there is known, and what isn't known is said to be forgotten instead of made up. */
    private fun further(c: Character, text: String, turns: List<ChatMessage>, now: Long): String { if (!AND_THEN.containsMatchIn(text)) return ""; val asked = turns.filter { it.role == "user" }.let { l -> if (l.lastOrNull()?.text == text) l.dropLast(1) else l }.takeLast(2)
        val n = asked.asReversed().firstNotNullOfOrNull { meant(c, it.text) }?.takeIf { now - it.at >= HOURS } ?: return ""; val name = c.name.callName()
        return " | NACHGEFRAGT: Es geht noch um euren Abend von eben" + (if (n.place.isBlank()) "" else " (${n.place})") + ". " + (if (n.things.isEmpty()) "" else "Dabei war genau das: ${Tryst.told(n.things, name)}. Sonst wurde nichts mitgebracht. ") + played(c, n).let { if (it.isEmpty()) "" else "Gespielt wurde auch: $it. " } + "Was dazu nicht im Gespräch steht, weiß $name nicht mehr genau und sagt das auf die eigene Art, statt es zu erfinden. " }
    /** Remembering together: the same evening from their side, and what they kept to themselves then. [p] already through [Grown.cast]. */
    fun recall(c: Character, text: String, p: Profile, now: Long = System.currentTimeMillis(), turns: List<ChatMessage> = emptyList()): String { if (!Grown.up(p) || p.filters.romance < 2 || c.affection < 40) return ""; val n = meant(c, text)?.takeIf { now - it.at >= HOURS } ?: return further(c, text, turns, now); val name = c.name.callName(); val days = (now - n.at) / DAY
        return " | WEISST DU NOCH: Der Spieler erinnert an einen eurer Abende (" + listOf(if (days < 1) "gestern" else if (days < 14) "vor $days Tagen" else "vor längerer Zeit", n.place, n.why).filter { it.isNotBlank() }.joinToString(", ") + (if (n.said.isBlank()) "" else "; $name sagte da: »${n.said}«") + "). " + (if (n.title.isBlank()) "" else "Unter euch heißt dieser Abend »${n.title}«; so nennt $name ihn auch. ") + (if (n.things.isEmpty()) "" else "Dabei war an dem Abend: ${Tryst.told(n.things, name)}. Darauf darf $name zurückkommen. ") + played(c, n).let { if (it.isEmpty()) "" else "An dem Abend war das: $it. Darauf kommt $name in dieser Antwort zurück, mit einem halben Satz und auf die eigene Art. " } + (if (n.made) "An dem Abend war $name zuerst gekränkt, und ihr habt euch wieder vertragen; das ist erledigt. " else "") + (if (n.dear) "Es ist der Abend, der dem Spieler am liebsten ist. " else "") + "$name erinnert sich genau und erzählt es von der eigenen Seite: EINE Einzelheit, die der Spieler nicht wissen kann (was $name in dem Augenblick dachte, fast gesagt hätte oder sich seitdem fragt), und was es heute noch auslöst. " +
            "Steht etwas dazu im Gespräch, bleib dabei; sonst nichts behaupten, was der Spieler getan oder gesagt haben soll. Es ist Erinnern, keine neue Szene; $name fragt zurück, was ihm davon geblieben ist, und lässt offen, ob man es wiederholt. " + (if (p.filters.romance >= Filters.EXPLICIT) "" else "Andeuten, nicht ausmalen. ") }

    /** What a game of that evening leaves behind, as something they do. No » « in it: [TRACE] reads up to those. */
    private fun lingers(c: Character, n: Night): List<String> { val name = c.name.callName(); val felt = Blind.players(c.copy(blind = c.blind.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true })).lastOrNull { Blind.held(it) }
        return listOfNotNull(lastHold(c, n)?.let { won -> if (won) "$name behauptet ungefragt, das Spiel „Wer zuerst küsst, verliert“ mit Absicht verloren zu haben, und will eine Revanche" else "$name erinnert den Spieler genüsslich daran, wer bei „Wer zuerst küsst, verliert“ nicht mehr warten konnte, nämlich der SPIELER" },
            confessed(c, n)?.let { (_, a) -> "$name spielt auf das an, was der SPIELER bei „Wahrheit oder Kuss“ gestanden hat („${a.replace(Regex("[»«„“”\"]"), "").trim().take(120)}“), und probiert mit einer kleinen Geste aus, ob es noch wirkt" },
            Waltz.danced(c.danced.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true }).lastOrNull()?.let { (near, feet) -> if (feet > 0) "$name zieht im Vorbeigehen betont langsam den Fuß weg, als könnte der Spieler gleich wieder darauftreten, und grinst" else "$name summt leise die Melodie von eurem Tanz und wiegt sich dabei einmal hin und her" },
            hour(c, n)?.let { h -> if (h.first) "$name steht für einen Augenblick übertrieben stramm vor dem Spieler, als käme gleich der nächste Befehl, und zwinkert" else "$name zeigt nur mit dem Finger auf den Platz neben sich, wie in der Stunde, in der $name befehlen durfte, und wartet, ob der Spieler noch gehorcht" },
            Tumble.thrown(c.dice.filter { x -> x.substringBefore('\t').toLongOrNull()?.let { its(c, n, it) } == true }).lastOrNull()?.let { t -> "$name dreht einen kleinen Würfel zwischen den Fingern, zeigt dem Spieler kurz die Seite »${t.what.name}« und steckt ihn wieder ein" },
            felt?.let { "$name spielt ganz nebenbei ${it.withDe} herum und sieht den Spieler dabei unschuldig an" }) }
    private val WANTS = Regex("revanche|rematch|(?:absicht\\p{L}*|on purpose)[^.!?]{0,40}(?:verloren|gewinnen|lost|lose|win)|(?:verloren|let you win|lost)[^.!?]{0,40}(?:absicht|on purpose)", RegexOption.IGNORE_CASE); private val TEASES = Regex("geduld|(?:eilig|stürz)[^.!?]{0,60}kuss|kuss[^.!?]{0,60}(?:eilig|stürz)|(?:rush|hurr)[^.!?]{0,60}kiss|warten konnt|zuerst geküsst|nachgegeben|patien|couldn['’]t wait|kissed (?:\\p{L}+ )?first|gave in", RegexOption.IGNORE_CASE)
    /** They have an evening ahead of them for exactly that. */
    fun rematchDue(c: Character, t: Plan? = c.tryst) = c.holds.isNotEmpty() && t?.what?.contains(Regex("revanche|rematch", RegexOption.IGNORE_CASE)) == true
    /** Which game is meant: left to themselves they fetched a pack of cards. [now]: the evening has come. */
    fun rematchNote(c: Character, t: Plan, now: Boolean): String { if (!rematchDue(c, t)) return ""; val n = c.name.callName(); val won = lastHold(c, null) == true
        return "Mit der Revanche ist »Wer zuerst küsst, verliert« gemeint: Ihr steht euch ganz nah gegenüber, Mund vor Mund, und wer dem anderen zuerst nachgibt und ihn küsst, hat verloren. Gebraucht wird dafür nichts als ihr zwei. Beim letzten Mal hat ${if (won) "$n zuerst geküsst und verloren" else "der SPIELER zuerst geküsst und verloren"}. " + (if (now) "$n öffnet, bleibt einen halben Schritt zu nah vor dem Spieler stehen und sagt schon an der Tür: „${tr("Wer zuerst küsst, verliert. Du erinnerst dich.", "Whoever kisses first loses. You remember.")}“ " else "") }
    /** The days after, they come back to "whoever kisses first loses": what stands above the answers, and the answers. Empty when it is about something else. */
    fun rematch(c: Character, turns: List<ChatMessage>, p: Profile, hour: Int, now: Long = System.currentTimeMillis()): Pair<String, List<Pair<String, String>>>? { val n = c.nights.lastOrNull() ?: return null; val m = turns.lastOrNull { it.role != "image" }?.takeIf { it.role == "assistant" } ?: return null
        if (!Hold.may(p, c) || n.stopped || n.quit || now - n.at !in HOURS..4 * DAY || Embers.at(Embers.sitting(turns), p.filters.safeword) != Embers.At.NONE) return null; val won = lastHold(c, n) ?: return null; val late = hour >= 18 || hour < 5
        val asked = WANTS.containsMatchIn(m.text); if (!asked && (won || !TEASES.containsMatchIn(m.text))) return null
        return says(c, asked) to listOf(tr("Hier und jetzt", "Right here, right now") to Hold.start(),
            *(if (c.tryst != null) emptyArray() else arrayOf((if (late) tr("Morgen Abend", "Tomorrow night") else tr("Heute Abend", "Tonight")) to (if (late) tr("Morgen Abend komme ich zu dir, und dann gibt es die Revanche.", "Tomorrow night I'll come to you, and then we'll have the rematch.") else tr("Heute Abend komme ich zu dir, und dann gibt es die Revanche.", "Tonight I'll come to you, and then we'll have the rematch.")))),
            cheek(won)) }
    /** How somebody is after an evening like that, by nature. */
    private fun moods(c: Character): List<String> { fun v(k: String) = c.traits[k] ?: 0
        val name = c.name.callName()
        val own = when { v("extro") <= -6 -> listOf("$name ist wortkarger als sonst und braucht Abstand, nicht aus Reue, sondern weil es viel war; das darf $name so sagen", "$name tut, als wäre nichts, und verrät sich an einer Kleinigkeit")
            v("aggression") >= 4 || v("dominant") >= 5 -> listOf("$name ist schroffer als sonst, damit niemand denkt, es hätte sich etwas geändert", "$name besteht auf einer Sache, die nichts damit zu tun hat, und meint doch genau das")
            v("humor") >= 4 -> listOf("$name macht einen Witz darüber, einen einzigen, und wird danach kurz still", "$name zieht den Spieler mit etwas auf, das nur ihr zwei versteht")
            else -> listOf("$name ist gelöster als sonst und merkt es selbst", "$name fragt sich, ob es dem Spieler genauso geht, und fragt nicht") }
        return own + listOf("Etwas vom Spieler ist bei $name liegen geblieben; $name erwähnt es und behauptet, noch nicht zum Wegräumen gekommen zu sein", "$name hat kaum geschlafen, sagt das auch und nennt dafür einen Grund, den niemand glaubt", "Ein Wort, das der Spieler ganz harmlos sagt, bringt $name aus dem Takt", "Jemand (oder das eigene Tier) hat $name heute angesehen, als wüsste er Bescheid, und das ärgert $name") }
    /** Pages without a touch since the last one, and all pages since that evening; null when it was not in this book. [turns]: without the page that is being looked at. */
    private fun quiet(n: Night, turns: List<ChatMessage>, title: String): Pair<Int, Int>? { if (n.why != book(title)) return null; val l = turns.filter { it.role != "image" }; val i = l.indexOfLast { Embers.near(it.text) }; if (i < 0) return null
        return l.drop(i + 1).count { it.role == "assistant" } to l.count { it.role == "assistant" && it.time >= n.at - BESIDE } }
    private val ECHOES = listOf(PAGES, PAGES + 5, PAGES + 11)
    /** The same in an adventure, where pages count and not the clock: once the road has gone on for a while, the evening by the fire comes up again. The game first, and never twice. */
    fun roadEcho(c: Character, turns: List<ChatMessage>, p: Profile, title: String): String { val n = c.nights.lastOrNull() ?: return ""; val (still, since) = quiet(n, turns, title) ?: return ""; val at = ECHOES.indexOf(still)
        if (at < 0 || since > 60 || !Grown.sensual(p) || c.affection < 40 || n.stopped || n.quit || Embers.sore(turns, c.name) || Backbone.low(turns.lastOrNull { it.role == "user" }?.text.orEmpty()) || Embers.at(turns, p.filters.safeword) != Embers.At.NONE) return ""
        val told = turns.any { it.role == "assistant" && it.time >= n.at - BESIDE && WANTS.containsMatchIn(it.text) }; val name = c.name.callName(); val pool = (if (at == 0 && !told) lingers(c, n) else emptyList()).ifEmpty { moods(c) }
        return " | NACHKLANG: Vor einer Weile wart ihr euch in diesem Abenteuer nah" + (if (n.place.isBlank()) "" else " (${n.place})") + ". Seitdem: »${pool[Math.floorMod((n.at / HOURS).toInt() + at + c.id.hashCode(), pool.size)]}«. Genau das kommt auf dieser Seite vor, in einem einzigen Satz, ganz nebenbei; was $name sagt, steht in Anführungszeichen. Alles andere auf der Seite gehört dem, was der Spieler gerade tut, und dem Abenteuer; keine neue Szene, keine Einzelheiten. " }
    /** The answers to it on the road. */
    fun roadRematch(c: Character, turns: List<ChatMessage>, p: Profile, title: String): Pair<String, List<Pair<String, String>>>? { val n = c.nights.lastOrNull() ?: return null; val l = turns.filter { it.role != "image" }; val m = l.lastOrNull()?.takeIf { it.role == "assistant" } ?: return null
        val (still, _) = quiet(n, l.dropLast(1), title) ?: return null; if (still != ECHOES[0] || !Hold.may(p, c) || n.stopped || n.quit) return null; val won = lastHold(c, n) ?: return null; val asked = WANTS.containsMatchIn(m.text); if (!asked && (won || !TEASES.containsMatchIn(m.text))) return null
        return says(c, asked) to listOf(tr("Hier und jetzt", "Right here, right now") to Hold.start(), tr("Am Feuer", "By the fire") to tr("Heute Abend, wenn das Feuer brennt. Dann gibt es die Revanche.", "Tonight, once the fire is lit. Then we'll have the rematch."), cheek(won)) }
    private fun cheek(won: Boolean) = if (won) tr("Mit Absicht?", "On purpose?") to tr("*Ich ziehe eine Augenbraue hoch.* Mit Absicht verloren. Natürlich. Und wer hat danach nicht mehr aufgehört?", "*I raise an eyebrow.* Lost on purpose. Of course. And who wouldn't stop afterwards?") else tr("Gern verloren", "Happy to lose") to tr("*Ich zucke mit den Schultern und grinse.* Ich würde jederzeit wieder verlieren.", "*I shrug and grin.* I'd lose again any time.")
    private fun says(c: Character, asked: Boolean) = c.name.callName().let { who -> if (asked) tr("💋 $who will eine Revanche.", "💋 $who wants a rematch.") else tr("💋 $who zieht dich auf.", "💋 $who is teasing you.") }
    /** The days after: an evening like that isn't over when the door closes. One small thing a day, in ordinary talk, fading. [p] already through [Grown.cast]. */
    fun echo(c: Character, turns: List<ChatMessage>, p: Profile, now: Long = System.currentTimeMillis()): String { val n = c.nights.lastOrNull() ?: return ""; val past = now - n.at; val turn = turns.count { it.role == "assistant" }
        if (!Grown.sensual(p) || c.affection < 40 || past < HOURS || past > 4 * DAY || n.stopped || n.quit || turn % 3 != 1 || Embers.sore(turns, c.name) || Backbone.low(turns.lastOrNull { it.role == "user" }?.text.orEmpty()) || Embers.at(Embers.sitting(turns), p.filters.safeword) != Embers.At.NONE) return ""
        val name = c.name.callName(); val day = (past / DAY).toInt(); val all = moods(c)
        // The first time after a game it is the game that comes up again; later on anything may.
        val pool = lingers(c, n).let { l -> if (l.isEmpty() || day > 1) all else if (day == 0) l else l + all }
        return " | NACHKLANG: Vor ${if (day < 1) "einer Nacht" else if (day == 1) "einem Tag" else "$day Tagen"} wart ihr euch nah" + listOf(n.place, tale(n)).filter { it.isNotBlank() }.joinToString(", ").let { if (it.isEmpty()) "" else " ($it)" } + ". Seitdem: »${pool[Math.floorMod((n.at / HOURS).toInt() + day * 3 + turn / 3 + c.id.hashCode(), pool.size)]}«. " +
            (if (day >= 2) "Nur noch ganz leise, ein halber Satz. " else "Genau das kommt in dieser Antwort vor, in einem einzigen Satz, der es nicht erklärt; der Spieler soll es merken und schmunzeln. ") + "Das Gespräch geht um das, was der Spieler sagt; keine neue Szene, keine Einzelheiten, kein Anspruch auf eine Wiederholung. Geht er nicht darauf ein, lässt $name es dabei. " }

    /** The days before anything happened: it builds up, and it may just as well stay like that. Also when the last evening is long ago. [p] already through [Grown.cast]. */
    fun spark(c: Character, turns: List<ChatMessage>, p: Profile, now: Long = System.currentTimeMillis()): String { val turn = turns.count { it.role == "assistant" }; val last = c.nights.lastOrNull()
        if (!Grown.sensual(p) || c.kindOf != Kind.HUMAN || c.affection < 50 || c.tryst != null || turn % 4 != 2 || last != null && (last.stopped || last.quit || now - last.at < 8 * DAY) || Embers.sore(turns, c.name) || Backbone.low(turns.lastOrNull { it.role == "user" }?.text.orEmpty()) || turns.takeLast(8).any { Embers.near(it.text) }) return ""
        val n = c.name.callName(); val seed = Math.floorMod((now / DAY).toInt() + c.id.hashCode(), 4)
        if (last != null) return " | SEHNSUCHT: Es ist eine Weile her, dass ihr euch nah wart. »" + listOf("$n vermisst es und würde sich eher die Zunge abbeißen, als das zu sagen; man merkt es an einer Kleinigkeit", "$n sagt es einmal geradeheraus, ohne etwas daraus zu machen", "$n sucht einen Vorwand, der so schlecht ist, dass er auffällt", "$n hat sich vorgenommen, diesmal nicht den ersten Schritt zu tun")[seed] + "«. Ein halber Satz genügt, dann geht es um das, was der Spieler sagt. "
        val step = if (c.affection < 62) listOf("$n bemerkt zum ersten Mal etwas am Spieler (Hände, Stimme, wie er lacht) und ist darüber selbst nicht begeistert", "$n steht einen Schritt näher als nötig und merkt es zu spät", "$n beendet einen Satz nicht, weil er anders geworden wäre als geplant", "$n ist heute einen Hauch zu förmlich")[seed]
            else if (c.affection < 78) listOf("Eine Berührung ganz nebenbei dauert einen Augenblick zu lang, und keiner von beiden sagt etwas dazu", "$n neckt den Spieler mit etwas, das eigentlich eine Frage ist", "$n fragt nach etwas, das nur jemand wissen will, dem es nicht egal ist, und tut dann gleichgültig", "$n sieht dem Spieler einen Augenblick zu lange zu, wird dabei ertappt und hat sofort eine schlechte Ausrede")[seed]
            else listOf("Es fehlt nur ein Wort, und beide wissen es. $n sagt etwas anderes", "$n fängt an, es auszusprechen, und bricht ab", "$n verlangt, dass der Spieler sagt, was das hier eigentlich ist", "$n kommt näher, bleibt stehen und überlässt den Rest ihm")[seed]
        return " | KNISTERN: Zwischen euch ist noch nichts geschehen, aber die Luft hat sich geändert. »$step«. Genau das geschieht in dieser Antwort, in deinen Worten, in einem einzigen Satz, mitten im normalen Gespräch; keine Annäherung darüber hinaus, kein Geständnis, keine Szene. Es gibt einen Grund, warum $n sich zurückhält (Stolz, Pflicht, eine alte Wunde), und der gilt weiter. Zeigt der Spieler, dass er das nicht will, ist es damit vorbei, ohne dass $n schmollt. " }

    /** Nights from an adventure carry its title in quotes. */
    private fun tale(n: Night) = if (n.why.startsWith("»")) "in eurem Abenteuer ${n.why}" else ""

    private val TRACE = Regex("(NACHKLANG|KNISTERN|SEHNSUCHT): [^»]*»([^«]+)«")
    /** The same trace, told by the narrator at the end of what the AI is sent, never in the chat itself: what has happened isn't overlooked. */
    fun staged(sent: List<ChatMessage>, note: String?, name: String = ""): List<ChatMessage> {
        val stays = if (" | ERST FRAGEN:" in note.orEmpty()) "$name hält still, sieht den Spieler an und will zuerst wissen, ob ihm das gerade recht ist" else if ("sagt NICHT einfach zu" in note.orEmpty()) "$name sagt noch nicht zu. Was der Spieler vorhin gesagt hat, tut noch weh, und das kommt zuerst zur Sprache" else ""
        if (stays.isNotEmpty() && name.isNotEmpty() && sent.lastOrNull()?.role == "user") return sent.dropLast(1) + sent.last().let { it.copy(text = it.text + "\n\n*${stays.replaceFirstChar(Char::uppercase)}.*") }
        val t = TRACE.find(note.orEmpty())?.groupValues ?: return sent; if (sent.lastOrNull()?.role != "user" || "ganz leise" in note.orEmpty()) return sent
        return sent.dropLast(1) + sent.last().let { it.copy(text = it.text + "\n\n*" + (if (t[1] == "NACHKLANG") "Seit eurem Abend: " else "") + t[2] + ".*") } }

    /** How far the two of them are. [turns]: the talk, for what was there before anybody kept count. */
    fun note(c: Character, turns: List<ChatMessage>, now: Long = System.currentTimeMillis()): String { val before = c.nights.filter { now - it.at >= HOURS }; val name = c.name.callName(); val last = before.lastOrNull()
        if (last == null) return if (turns.count { now - it.time > HOURS && Embers.near(it.text) } >= 3) "" else "Für euch beide ist es das erste Mal miteinander: $name ist aufmerksamer als sonst, fragt lieber einmal mehr, und etwas daran ist ungeschickt oder überraschend. "
        val away = (now - last.at) / DAY
        val wish = if (last.next.isBlank()) "" else if (WITHOUT.containsMatchIn(last.next)) "Der Spieler hat nach dem letzten Mal gesagt: »${last.next}«. Das ist eine GRENZE und gilt heute ohne Wenn und Aber; $name hält sich daran, ohne darüber zu reden oder es zu bedauern. "
            else "Der Spieler hat danach gesagt: »${last.next}«. $name hat sich das gemerkt und lässt es heute einfließen, ohne es anzukündigen, soweit $name es selbst auch will. "
        if (last.stopped) return "BEIM LETZTEN MAL HAT DER SPIELER GESTOPPT. $name hat heute schon gefragt und hält sich an die Antwort: langsamer als sonst, näher am Gesicht des Spielers als an irgendetwas anderem, und wird er still oder zögert er, wartet $name. Kein Vorwurf, keine Entschuldigungsrede, keine zweite Nachfrage nach damals; was zuletzt vor dem Stopp geschah, kommt nicht wieder. " + wish
        if (last.quit) return "BEIM LETZTEN MAL HAT $name SELBST GESTOPPT, mit eurem Stoppwort. Das war richtig so. Heute bestimmt $name, wann und wie weit, und sagt einmal in eigenen Worten, was damals zu viel war oder was es heute braucht; danach ist es kein Thema mehr. Keine Entschuldigung, keine Schuld beim Spieler. " + wish
        return (if (before.size <= 3) "Ihr wart euch schon nah, aber es ist noch neu: $name weiß inzwischen eine Kleinigkeit, die der Spieler mag, und traut sich etwas mehr. " else "Ihr kennt euch gut: ein Zeichen, das nur ihr versteht, Abkürzungen, Vertrautheit, über die man lachen kann. Gerade deshalb heute etwas, das ihr so noch nicht hattet. ") +
            (if (away >= 14) "Das letzte Mal ist lange her, und das merkt man $name an. " else "") +
            (if (last.said.isBlank() && last.place.isBlank()) "" else "Beim letzten Mal" + (if (last.place.isBlank()) "" else " (${last.place})") + (if (last.said.isBlank()) "" else " sagte $name: »${last.said}«") + ". Höchstens eine leise Anspielung darauf, nie wiederholen. ") +
            wish +
            (if (last.hers.isBlank()) "" else "$name hat danach selbst gesagt: »${last.hers}«. Das gilt noch, und $name besteht heute darauf. ") }
}
