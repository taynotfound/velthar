package app.velthar.game

import app.velthar.data.*
import kotlin.random.Random

/**
 * Werewolf round the fire. The phone runs the game and is the only one who knows the roles. Whoever lends the figures their
 * words is told what each of them says and wants to appear as, never who is a wolf, so nobody can give anything away.
 * What betrays a wolf is what betrays one at a real table: how they vote, whom they spare, a nervous hand.
 */
object Werewolf {
    const val ME = "me"; const val LEAST = 6; const val MOST = 9; const val WORDS = 4; const val COINS = 10; const val WINNER = 20
    class Place(val id: String, val emoji: String, private val de: String, private val en: String, private val atDe: String, private val atEn: String) { val name get() = tr(de, en); val at get() = tr(atDe, atEn) }
    val PLACES = listOf(Place("CAMP", "🔥", "Lagerfeuer", "Campfire", "am Lagerfeuer", "by the campfire"), Place("RUINS", "🏛️", "Alte Ruine", "Old ruin", "in der alten Ruine", "at the old ruin"), Place("PLAZA", "⛲", "Marktplatz", "Square", "auf dem Platz", "on the square"))
    fun place(id: String) = PLACES.firstOrNull { it.id == id } ?: PLACES[0]

    private fun rnd(g: WolfGame, salt: Int = 0) = Random(g.seed * 31 + g.step * 7919L + salt)
    private fun WolfGame.next() = copy(step = step + 1)
    fun WolfGame.seat(id: String?) = seats.firstOrNull { it.id == id }
    fun WolfGame.name(id: String?) = seat(id)?.name.orEmpty()
    val WolfGame.living get() = seats.filter { it.alive }
    val WolfGame.me get() = seats.first { it.id == ME }
    private fun WolfGame.log(who: String, text: String) = copy(log = log + WolfSay(who, text, day))
    private fun WolfGame.sus(a: String, b: String) = trust["$a>$b"] ?: 0f
    /** [a] finds [b] more ([d] > 0) or less suspicious. */
    private fun WolfGame.shift(a: String, b: String, d: Float) = if (a == b || a == ME) this else copy(trust = trust + ("$a>$b" to (sus(a, b) + d).coerceIn(-6f, 6f)))
    private fun WolfGame.all(b: String, d: Float) = living.fold(this) { g, a -> g.shift(a.id, b, d) }

    // ---------------------------------------------------------------- who plays
    /** Would they like to? Whoever cares for you nearly always does; who sleeps or can't stand you rarely. */
    fun wants(c: Character, asleep: Boolean, partner: Boolean, r: Random): Boolean = c.kindOf != Kind.PET && (partner && !asleep || r.nextFloat() < when { c.affection < -20 -> 0.1f; asleep -> 0.35f; c.affection > 30 -> 0.95f; else -> 0.8f })
    fun reply(c: Character, yes: Boolean, asleep: Boolean, r: Random): String = when {
        yes && asleep -> listOf(tr("*gähnt* Jetzt? … Na gut. Aber ich bringe eine Decke mit.", "*yawns* Now? … Fine. But I'm bringing a blanket."), tr("*reibt sich die Augen* Für Werwolf stehe ich auf.", "*rubs their eyes* For Werewolf I'll get up."))
        yes -> listOf(tr("*grinst* Bin dabei. Und falls ich lüge, merkst du es nicht.", "*grins* I'm in. And if I lie, you won't notice."), tr("Werwolf? Ich hole nur meinen Mantel.", "Werewolf? Let me get my coat."), tr("*nickt* Gern. Heute gewinne ich.", "*nods* Gladly. Tonight I'll win."), tr("Klar. Setz mich bloß nicht neben jemanden, der schnarcht.", "Sure. Just don't put me next to someone who snores."))
        asleep -> listOf(tr("*dreht sich um* Morgen. Nicht jetzt.", "*rolls over* Tomorrow. Not now."), tr("*murmelt etwas ins Kissen*", "*mumbles something into the pillow*"))
        c.affection < -20 -> listOf(tr("*verschränkt die Arme* Mit dir? Nein.", "*crosses their arms* With you? No."), tr("Ich habe Besseres vor.", "I have better things to do."))
        else -> listOf(tr("Heute nicht, ich habe noch zu tun. Beim nächsten Mal!", "Not today, I still have work to do. Next time!"), tr("*schüttelt den Kopf* Ich kann nicht lügen, man sieht es mir an. Spielt ohne mich.", "*shakes their head* I can't lie, it shows. Play without me."))
    }.random(r)

    /** How many wolves hunt among [n]. */
    fun wolves(n: Int) = if (n <= 6) 1 else 2
    /** Everybody has come: the cards are dealt. */
    fun deal(place: String, people: List<WolfSeat>, seed: Long): WolfGame { val n = people.size; val r = Random(seed)
        val cards = (List(wolves(n)) { WolfRole.WOLF } + WolfRole.SEER + WolfRole.WITCH + (if (n >= 7) listOf(WolfRole.HUNTER) else emptyList())).let { it + List(n - it.size) { WolfRole.VILLAGER } }.shuffled(r)
        val g = WolfGame(place = place, seats = people.mapIndexed { i, s -> s.copy(role = cards[i], alive = true) }, phase = WolfPhase.ROLE, seed = seed)
        // Nobody starts with a blank mind.
        return g.seats.fold(g) { x, a -> g.seats.fold(x) { y, b -> y.shift(a.id, b.id, r.nextFloat() * 0.8f - 0.4f) } } }

    // ---------------------------------------------------------------- night
    fun nightfall(g0: WolfGame): WolfGame { var g = g0.next().copy(phase = WolfPhase.NIGHT, votes = emptyMap(), talks = 0, saw = null, spoken = emptySet()); val r = rnd(g)
        // The one who sees looks at whoever they trust least and does not know yet.
        g.living.firstOrNull { it.role == WolfRole.SEER && it.id != ME }?.let { s -> g.living.filter { it.id != s.id && it.id !in g.known }.maxByOrNull { g.sus(s.id, it.id) + r.nextFloat() }?.let { t -> val wolf = t.role == WolfRole.WOLF
            g = g.copy(known = g.known + (t.id to wolf)).shift(s.id, t.id, if (wolf) 9f else -9f) } }
        if (g.me.role != WolfRole.WOLF || !g.me.alive) g = g.copy(victim = prey(g))
        return g }
    /** Whom the pack takes: a seer who has shown themselves, else whoever is on their trail. In the first night you are left alone. */
    fun prey(g: WolfGame): String? { val r = rnd(g, 1); val pack = g.living.filter { it.role == WolfRole.WOLF }; return g.living.filter { it.role != WolfRole.WOLF && !(it.id == ME && g.day == 1) }
        .maxByOrNull { t -> (if (t.id == g.claimed) 4f else 0f) + pack.sumOf { g.sus(t.id, it.id).toDouble() }.toFloat() + r.nextFloat() * 2.2f }?.id }

    /** Morning. [pick]: whom you chose as wolf or looked at; [save], [poison]: the witch's. */
    fun dawn(g0: WolfGame, pick: String? = null, save: Boolean = false, poison: String? = null): WolfGame { var g = g0.next(); val r = rnd(g); val mine = g.me.alive
        if (mine && g.me.role == WolfRole.WOLF) g = g.copy(victim = pick ?: prey(g))
        var hit = g.victim; var venom: String? = null; val witch = g.living.firstOrNull { it.role == WolfRole.WITCH }
        if (witch?.id == ME) { if (save && g.heal) { hit = null; g = g.copy(heal = false) }; if (poison != null && g.poison) { venom = poison; g = g.copy(poison = false) } }
        else if (witch != null) {
            if (g.heal && hit != null && r.nextFloat() < (if (hit == witch.id) 0.95f else 0.5f)) { hit = null; g = g.copy(heal = false) }
            if (g.poison && g.day > 1) g.living.filter { it.id != witch.id }.maxByOrNull { g.sus(witch.id, it.id) }?.takeIf { g.sus(witch.id, it.id) > 2.2f && r.nextFloat() < 0.6f }?.let { venom = it.id; g = g.copy(poison = false) } }
        val dead = listOfNotNull(hit, venom).distinct()
        g = g.copy(day = g.day + 1, phase = WolfPhase.DAY, fallen = emptyList())
        g = g.log("", if (dead.isEmpty()) tr("Die Sonne geht auf. Alle leben noch.", "The sun rises. Everybody is alive.") else tr("Die Sonne geht auf. ${people(g, dead)} ${if (dead.size == 1) "wacht" else "wachen"} nicht mehr auf.", "The sun rises. ${people(g, dead)} ${if (dead.size == 1) "does" else "do"} not wake up."))
        return after(dead.fold(g) { x, d -> fall(x, d) }, hints = true) }
    private fun people(g: WolfGame, ids: List<String>) = StoryBook.people(ids.map { if (it == ME) tr("Du", "You") else g.name(it) })

    /** Somebody is out and shows their card; a hunter takes one along. */
    private fun fall(g0: WolfGame, id: String): WolfGame { val s = g0.seat(id)?.takeIf { it.alive } ?: return g0
        var g = g0.copy(seats = g0.seats.map { if (it.id == id) it.copy(alive = false) else it }, fallen = g0.fallen + id).log("", (if (id == ME) tr("Deine Karte: ", "Your card: ") else tr("Die Karte von ${s.name}: ", "${s.name}'s card: ")) + "${s.role.emoji} ${s.role.title}.")
        if (s.role == WolfRole.WOLF) g.seats.filter { it.id != id }.forEach { o -> val spared = g.votes[o.id]; if (spared != null) g = g.all(o.id, if (spared == id) -0.9f else 0.7f) }      // who voted against the wolf, and who did not
        if (s.role == WolfRole.HUNTER) { if (id == ME) return g.copy(hunt = true); val t = g.living.maxByOrNull { g.sus(id, it.id) } ?: return g; return fall(g.log("", tr("${s.name} spannt mit letzter Kraft den Bogen und trifft ${if (t.id == ME) "dich" else t.name}.", "With their last strength ${s.name} draws the bow and hits ${if (t.id == ME) "you" else t.name}.")), t.id) }
        return g }
    /** You were the hunter: [target] falls with you. */
    fun shoot(g: WolfGame, target: String): WolfGame = after(fall(g.next().copy(hunt = false).log("", tr("Du triffst ${g.name(target)}.", "You hit ${g.name(target)}.")), target), hints = false)

    fun winner(g: WolfGame): WolfRole? { val w = g.living.count { it.role == WolfRole.WOLF }; return if (w == 0) WolfRole.VILLAGER else if (w * 2 >= g.living.size) WolfRole.WOLF else null }
    private fun after(g: WolfGame, hints: Boolean): WolfGame { if (g.hunt) return g; val w = winner(g); if (w != null) return g.copy(phase = WolfPhase.OVER, won = w).log("", if (w == WolfRole.WOLF) tr("Die Werwölfe haben das Dorf übernommen.", "The werewolves have taken the village.") else tr("Das Dorf ist gerettet: kein Werwolf ist übrig.", "The village is saved: no werewolf is left."))
        if (!hints) return g
        // A new day: what a careful eye may have noticed.
        val r = rnd(g, 2); var x = g; g.living.filter { it.role != WolfRole.WOLF }.forEach { a -> g.living.forEach { b -> x = x.shift(a.id, b.id, (if (b.role == WolfRole.WOLF) 0.15f else 0f) + r.nextFloat() * 1.4f - 0.7f) } }
        // Who has seen a wolf says so; the others mostly believe it.
        val seer = x.living.firstOrNull { it.role == WolfRole.SEER && it.id != ME }; val seen = seer?.let { x.living.firstOrNull { x.known[it.id] == true } }
        if (seer != null && seen != null) x = x.copy(claimed = seer.id, accused = seen.id).all(seen.id, 1.3f).all(seer.id, -0.8f) else x = x.copy(accused = null)
        return x }
    fun won(g: WolfGame) = g.won != null && (g.won == WolfRole.WOLF) == (g.me.role == WolfRole.WOLF)

    // ---------------------------------------------------------------- day
    /** What somebody is about to say. [told] is for the one who lends them words, [plain] stands by itself. Neither names a card. */
    data class Turn(val id: String, val told: String, val plain: String)
    /** Whom they want out. A wolf spares the pack and joins whoever the others already mistrust. */
    fun suspect(g: WolfGame, a: String, r: Random): String? { val wolf = g.seat(a)?.role == WolfRole.WOLF; val there = g.living.filter { it.id != a }
        return there.maxByOrNull { b -> (if (!wolf) g.sus(a, b.id) else if (b.role == WolfRole.WOLF) (if (g.accused == b.id) 0.6f else -5f) else g.living.filter { it.id != a && it.role != WolfRole.WOLF }.map { g.sus(it.id, b.id) }.average().toFloat() + 0.4f) + r.nextFloat() * 0.7f }?.id }
    private fun why(g: WolfGame, b: String, r: Random, used: MutableSet<Int>): String { val n = who(g, b); val last = g.past.lastOrNull().orEmpty(); val wrong = last[b]?.let { g.seat(it) }?.takeIf { !it.alive && it.role != WolfRole.WOLF && it.id != b }; val spared = g.seats.firstOrNull { !it.alive && it.role == WolfRole.WOLF }?.takeIf { w -> g.past.any { p -> p.containsValue(w.id) && p[b] != null && p[b] != w.id } }
        return when { wrong != null -> tr("$n hat gegen ${who(g, wrong.id)} gestimmt, und das war niemand Böses", "$n voted against ${who(g, wrong.id)}, who was no wolf"); spared != null && r.nextBoolean() -> tr("$n hat nicht gegen ${who(g, spared.id)} gestimmt, und das war ein Werwolf", "$n did not vote against ${who(g, spared.id)}, who was a werewolf")
            g.day > 2 && b !in g.spoken && b != ME -> tr("$n ist auffällig still", "$n is remarkably quiet"); else -> { val all = listOf(tr("$n sieht heute niemandem in die Augen", "$n won't look anyone in the eye today"), tr("es ist nur ein Gefühl, aber $n wirkt zu ruhig", "it is only a feeling, but $n seems too calm"), tr("$n hat beim Kartenziehen kurz gezögert", "$n hesitated for a moment when the cards were dealt"), tr("$n lenkt gern von sich ab", "$n likes to point elsewhere"),
                tr("$n lacht heute an den falschen Stellen", "$n laughs in the wrong places today"), tr("$n dreht die Karte ständig in den Händen", "$n keeps turning the card over"), tr("$n sitzt genau da, wo man alle im Blick hat", "$n sits just where everybody can be watched"),
                tr("$n war heute Nacht wach, das Laub hat geraschelt", "$n was awake last night, the leaves were rustling"), tr("$n nickt zu allem, was die anderen sagen", "$n nods at everything the others say"), tr("$n hat Erde an den Schuhen, und es hat nicht geregnet", "$n has soil on both shoes, and there was no rain"))
                // Nobody repeats what was just said beside them.
                val i = (all.indices - used).ifEmpty { all.indices.toList() }.random(r); used += i; all[i] } } }
    private fun who(g: WolfGame, id: String) = if (id == ME) g.me.name else g.name(id)

    /** Who speaks next, up to [n]; whoever [said] names answers first. */
    fun turns(g: WolfGame, said: String = "", n: Int = 3): List<Turn> { val r = rnd(g, 3); val there = g.living.filter { it.id != ME }; val used = mutableSetOf<Int>(); val asked = there.filter { named(it.name, said) }
        val first = listOfNotNull(g.claimed?.takeIf { g.accused != null && it !in g.spoken }?.let { g.seat(it) }, g.accused?.takeIf { it !in g.spoken && it != ME }?.let { g.seat(it) }).filter { it.alive }
        return (asked + first + there.filter { it.id !in g.spoken }.shuffled(r) + there.shuffled(r)).distinct().take(n).map { s -> val target = suspect(g, s.id, r); val nerves = r.nextFloat() < if (s.role == WolfRole.WOLF) 0.4f else 0.12f
            val (told, plain) = when {
                s.id == g.claimed && g.accused != null -> tr("sagt offen, die Karte zu haben, die nachts Rollen sieht, und habe ${who(g, g.accused)} nachts als Werwolf gesehen", "says openly: I am the seer and saw ${who(g, g.accused)} as a werewolf in the night").let { it to tr("Meine Karte sieht nachts die Wahrheit. Und ich habe ${who(g, g.accused)} gesehen. Werwolf.", "I am the one who sees at night here. And I saw ${who(g, g.accused)}. Werewolf.") }
                s.id == g.accused -> tr("streitet alles ab und behauptet, ${who(g, g.claimed.orEmpty())} lüge", "denies everything and claims ${who(g, g.claimed.orEmpty())} is lying").let { it to tr("Das ist gelogen! Fragt euch lieber, warum ${who(g, g.claimed.orEmpty())} das gerade jetzt sagt.", "That is a lie! Ask yourselves why ${who(g, g.claimed.orEmpty())} says it right now.") }
                target == null -> tr("ist ratlos", "is at a loss").let { it to tr("Ich weiß es wirklich nicht.", "I really don't know.") }
                else -> { val w = why(g, target, r, used); tr("verdächtigt ${who(g, target)}, Grund: $w", "suspects ${who(g, target)}, reason: $w") to listOf(tr("Ich sage: ${who(g, target)}. Denn $w.", "I say ${who(g, target)}. Because $w."), tr("Hm. Findet ihr nicht auch, $w?", "Hm. Don't you think, $w?"), tr("Mir gefällt das nicht: $w.", "I don't like it: $w.")).random(r).replace("Denn ${who(g, target)} hat", "${who(g, target)} hat") } }
            Turn(s.id, told + (if (s in asked) tr("; antwortet zuerst auf den Spieler", "; answers the player first") else "") + if (nerves) tr("; wirkt dabei für einen Augenblick nervös, zeig es mit einer kleinen Geste", "; seems nervous for a moment, show it in a small gesture") else "", (if (nerves) tr("*knetet die Finger* ", "*wrings their hands* ") else "") + plain) } }
    private fun named(name: String, said: String) = said.isNotBlank() && Regex("(?<!\\p{L})" + Regex.escape(name) + "s?(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(said)

    /** What you say counts even when nobody is there to weigh it: a name next to an accusing word. */
    private val ACCUSE = Regex("werwolf|wolf|lüg|verdächt|verdacht|gegen|raus|schuld|werewolf|lying|liar|suspect|suspicious|guilty|out\\b", RegexOption.IGNORE_CASE); private val SPARE = Regex("nicht|kein|unschuldig|vertrau|glaube|not\\b|n't|innocent|trust|believe", RegexOption.IGNORE_CASE)
    fun heard(g: WolfGame, said: String): WolfGame { val names = g.living.filter { it.id != ME && named(it.name, said) }; if (!ACCUSE.containsMatchIn(said) && !SPARE.containsMatchIn(said)) return g; val d = if (SPARE.containsMatchIn(said)) -0.5f else 0.7f; return names.fold(g) { x, s -> x.all(s.id, d) } }
    /** Whom your words turned the round against, as judged by the one who wrote their answers. */
    fun swayed(g: WolfGame, by: Map<String, Int>): WolfGame = by.entries.fold(g) { x, (n, d) -> val s = g.living.firstOrNull { it.name.equals(n.trim(), true) || n.trim().startsWith(it.name + " ", true) } ?: if (n.trim().equals("SPIELER", true)) g.me.takeIf { it.alive } else null; if (s == null) x else x.all(s.id, d.coerceIn(-2, 2) * 0.6f) }
    fun mine(g: WolfGame, text: String) = g.log(ME, text).copy(talks = g.talks + 1)
    fun answered(g: WolfGame, lines: List<Pair<String, String>>): WolfGame = lines.fold(g.next()) { x, (id, t) -> x.log(id, t).copy(spoken = x.spoken + id) }

    /** Everybody points at somebody; most fingers and they are out, a tie spares them all. */
    fun vote(g0: WolfGame, mine: String?): WolfGame { var g = g0.next(); val r = rnd(g); val v = g.living.mapNotNull { a -> (if (a.id == ME) mine else suspect(g, a.id, r))?.let { a.id to it } }.toMap()
        val count = v.values.groupingBy { it }.eachCount(); val top = count.values.maxOrNull() ?: 0; val out = count.filterValues { it == top }.keys.singleOrNull()
        g = g.copy(votes = v, past = g.past + v, phase = WolfPhase.VERDICT, fallen = emptyList()).log("", if (out == null) tr("Gleichstand. Niemand muss gehen.", "A tie. Nobody has to go.") else tr("$top von ${v.size} Fingern zeigen auf ${if (out == ME) "dich" else g.name(out)}.", "$top of ${v.size} fingers point at ${if (out == ME) "you" else g.name(out)}."))
        if (out != null) { val innocent = g.seat(out)!!.role != WolfRole.WOLF; g = fall(g, out); if (innocent) v.filterValues { it == out }.keys.forEach { a -> g = g.all(a, 0.25f) } }
        return after(g, hints = false) }

    // ---------------------------------------------------------------- words
    /** The rules for whoever writes what they say. No card is in here. */
    fun system(g: WolfGame, sheets: String, extra: String, lang: String): String = """
Einige Figuren und der Spieler (${g.me.name}) sitzen ${place(g.place).at} und spielen zum Spaß das Gesellschaftsspiel Werwolf. Es ist Tag ${g.day - 1} im Spiel, es wird diskutiert, wer ein Werwolf sein könnte. Du schreibst, was die Figuren sagen. Schreibe auf $lang.
FIGUREN, DIE JETZT SPRECHEN:
$sheets
$extra
REGELN:
- Du bekommst für jede Figur eine REGIE: was sie behauptet oder wen sie verdächtigt und warum. Halte dich genau daran, in ihrer eigenen Stimme. Du weißt nicht, wer Werwolf ist; deute es nie an und lass niemanden seine Karte verraten, wenn die Regie es nicht sagt.
- Pro Figur 1 bis 3 kurze, gesprochene Sätze, dazu höchstens eine kleine Geste in *Sternchen*. Mit Witz: necken, widersprechen, sich verteidigen, aufeinander eingehen. Es ist ein Spiel unter Freunden, niemand stirbt wirklich, niemand wird bedroht.
- Was eine Figur unter vier Augen über den Spieler erfahren hat, bleibt unter vier Augen: am Tisch kein Wort über seine Ängste, Sorgen, Liebe oder Geheimnisse.
- Sprich nie für den Spieler. Niemand scheidet aus, niemand stimmt ab, keine neue Nacht: das macht der Spielleiter. Ausgeschiedene reden nicht mit.
- Benutze nur Tatsachen aus der Regie und dem VERLAUF. Erfinde keine früheren Aussagen.
FORMAT: für jede Figur in der Reihenfolge der Regie ein Block <say who="NAME">Text</say>, sonst nichts. Danach <sus>{"NAME": Zahl}</sus>: Wie sehr machen die letzten Worte des Spielers jemanden aus der Runde verdächtiger (1 bis 2) oder unverdächtiger (-1 bis -2)? Wen er anklagt, der bekommt 1, mit gutem Grund 2; wen er überzeugend in Schutz nimmt, -1. Den Spieler selbst nenne SPIELER, aber nur, wenn er sich verplappert, widerspricht oder ausweicht (1 bis 2) oder sich glaubhaft verteidigt (-1); eine Frage oder Anklage allein macht ihn nicht verdächtig. Leer {}, wenn nichts davon zutrifft.
""".trim()
    fun scene(g: WolfGame, turns: List<Turn>, said: String): String = "NOCH DABEI: " + g.living.joinToString { it.name } + (g.seats.filter { !it.alive }.takeIf { it.isNotEmpty() }?.joinToString(prefix = "\nAUSGESCHIEDEN: ") { "${it.name} (${it.role.title})" }).orEmpty() +
        "\nVERLAUF:\n" + g.log.takeLast(16).joinToString("\n") { (if (it.who.isEmpty()) "Spielleiter" else who(g, it.who)) + ": " + it.text.replace('\n', ' ').take(300) } +
        "\nREGIE:\n" + turns.joinToString("\n") { "- ${g.name(it.id)}: ${it.told}" } + if (said.isBlank()) "\nDer Tag beginnt, die Figuren eröffnen das Gespräch." else "\nDER SPIELER SAGT GERADE: \"${said.take(500)}\""
    private val SUS = Regex("<sus>(.*?)(</sus>|$)", RegexOption.DOT_MATCHES_ALL)
    fun swaying(raw: String): Map<String, Int> = SUS.find(raw)?.groupValues?.get(1)?.let { b -> Regex("\"([^\"]+)\"\\s*:\\s*([+-]?\\d+)").findAll(b).associate { it.groupValues[1] to (it.groupValues[2].toIntOrNull() ?: 0) } }.orEmpty()
    fun withoutSway(raw: String) = raw.replace(SUS, "")

    /** What stays with them. */
    fun memory(g: WolfGame): String { val w = StoryBook.people(g.seats.filter { it.role == WolfRole.WOLF }.map { if (it.id == ME) tr("der Spieler", "the player") else it.name }); return tr("Hat mit dem Spieler Werwolf gespielt. Werwolf: $w. Gewonnen hat ${if (g.won == WolfRole.WOLF) "das Rudel" else "das Dorf"}.", "Played Werewolf with the player. Werewolf: $w. ${if (g.won == WolfRole.WOLF) "The pack" else "The village"} won.") }
}
val WolfRole.emoji get() = when (this) { WolfRole.WOLF -> "🐺"; WolfRole.SEER -> "🔮"; WolfRole.WITCH -> "🧪"; WolfRole.HUNTER -> "🏹"; WolfRole.VILLAGER -> "🌾" }
val WolfRole.title get() = when (this) { WolfRole.WOLF -> tr("Werwolf", "Werewolf"); WolfRole.SEER -> tr("Seherin", "Seer"); WolfRole.WITCH -> tr("Hexe", "Witch"); WolfRole.HUNTER -> tr("Jäger", "Hunter"); WolfRole.VILLAGER -> tr("Dorfbewohner", "Villager") }
val WolfRole.does get() = when (this) { WolfRole.WOLF -> tr("Nachts holst du mit deinem Rudel jemanden. Am Tag tust du unschuldig.", "By night you and your pack take someone. By day you play innocent."); WolfRole.SEER -> tr("Jede Nacht siehst du von einer Person, ob sie ein Werwolf ist.", "Every night you see of one person whether they are a werewolf."); WolfRole.WITCH -> tr("Du hast einen Heiltrank und einen Gifttrank, jeden nur einmal.", "You have one healing potion and one poison, each only once."); WolfRole.HUNTER -> tr("Musst du gehen, nimmst du jemanden mit.", "If you have to go, you take someone with you."); WolfRole.VILLAGER -> tr("Du hast nur deine Augen, deine Ohren und deine Stimme.", "You have only your eyes, your ears and your voice.") }
