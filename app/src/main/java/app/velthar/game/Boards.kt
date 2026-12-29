package app.velthar.game

import app.velthar.data.*
import kotlin.math.abs
import kotlin.random.Random

/** How a board stands: what lies on each field (above 0: side 0, below 0: side 1), whose turn it is, and what a game keeps besides. */
class Pos(val c: IntArray, val turn: Int, val x: IntArray = IntArray(0)) { val key get() = (c.contentHashCode() * 31 + turn) * 31 + x.contentHashCode() }

/** One move: the fields you tap for it, in order, and which pieces leave the board. */
class Draw(val taps: List<Int>, val gone: List<Int> = emptyList())

/** What a game has to know about itself; everything else (thinking, taking back, drawing the pieces) is the same for all. */
interface Rules {
    /** [begins]: whose turn it is first; only games with dice care for [seed] and more than two [players]. */
    fun start(seed: Long = 0, players: Int = 2, begins: Int = 0): Pos
    fun moves(p: Pos): List<Draw>
    fun play(p: Pos, m: Draw): Pos
    /** Good for side 0 above 0. */
    fun worth(p: Pos): Int
    /** Null: goes on. A side: it has won. [Boards.DRAW]: nobody. [moves] is what the side to move could do. */
    fun over(p: Pos, moves: List<Draw>): Int? = if (moves.isEmpty()) 1 - p.turn else null
    /** Moves that change much: worth a second look before judging. */
    fun loud(p: Pos, m: Draw) = m.gone.isNotEmpty()
}

/**
 * Board games against a companion. All of it is worked out on the phone: no message is spent and no net is needed.
 * A game is only the list of its moves; the board is played again from the start whenever somebody looks.
 */
object Boards {
    const val COINS = 5; const val WINNER = 12; const val DRAW = 9; const val ROLL = -1; const val PASS = -2
    val KINDS = listOf("chess", "draughts", "ludo", "backgammon", "mill", "halma", "four")
    fun rules(kind: String): Rules = when (kind) { "draughts" -> Draughts; "mill" -> Mill; "four" -> Four; "halma" -> Halma; "ludo" -> Ludo; "backgammon" -> Backgammon; else -> Chess }
    fun emoji(kind: String) = when (kind) { "draughts" -> "⛀"; "mill" -> "⚪"; "four" -> "🔴"; "halma" -> "⭐"; "ludo", "backgammon" -> "🎲"; else -> "♞" }
    fun name(kind: String) = when (kind) { "draughts" -> tr("Dame", "Draughts"); "mill" -> tr("Mühle", "Nine men’s morris"); "four" -> tr("Vier gewinnt", "Four in a row"); "halma" -> tr("Halma", "Star halma"); "ludo" -> tr("Mensch ärgere dich nicht", "Ludo"); "backgammon" -> "Backgammon"; else -> tr("Schach", "Chess") }
    fun how(kind: String) = when (kind) {
        "draughts" -> tr("Steine ziehen schräg nach vorn und schlagen nach vorn, auch mehrere hintereinander. Wer schlagen kann, muss. Am anderen Ende wird ein Stein zur Dame: Die zieht schräg so weit sie will, in alle Richtungen, und landet beim Schlagen direkt hinter dem Stein.", "Men move and capture diagonally forward, several in a row if they can. If you can capture, you must. At the far end a man becomes a king: it moves diagonally as far as it likes, any way, and lands right behind what it captures.")
        "mill" -> tr("Erst setzt jeder neun Steine, dann wird entlang der Linien gezogen. Drei in einer Reihe sind eine Mühle, und du nimmst einen Stein weg, der in keiner Mühle steht. Mit nur noch drei Steinen darfst du springen. Wer weniger hat oder nicht mehr ziehen kann, verliert.", "First each side places nine men, then they move along the lines. Three in a row are a mill, and you take a man that is in no mill itself. With only three left you may jump. Whoever has fewer, or cannot move, loses.")
        "four" -> tr("Wirf deine Steine in die Spalten. Wer zuerst vier in einer Reihe hat, gerade oder schräg, gewinnt.", "Drop your pieces into the columns. Whoever has four in a line first, straight or diagonal, wins.")
        "halma" -> tr("Bring deine zehn Steine in die Spitze gegenüber. Ein Schritt auf ein freies Nachbarfeld, oder ein Sprung über einen Stein, egal wem er gehört, und gleich weiter, solange es geht. Geschlagen wird nicht.", "Bring your ten men into the point across from you. One step to a free field next door, or a jump over a man, no matter whose, and on again as long as you can. Nothing is captured.")
        "ludo" -> tr("Mit einer Sechs kommst du raus, und danach würfelst du noch einmal. Wer auf deinem Feld landet, wirft dich raus. Das Startfeld musst du freimachen, solange noch jemand wartet. Steht niemand von dir auf dem Weg, hast du drei Versuche. Im Ziel wird nicht übersprungen.", "A six brings you out, and then you throw again. Whoever lands on your field sends you home. Clear your starting field while somebody still waits. With nobody on the way you get three tries. No jumping in the goal.")
        "backgammon" -> tr("Du ziehst deine hellen Steine gegen den Uhrzeigersinn nach unten rechts, ein Zug je Würfel, beim Pasch vier. Wo zwei Dunkle stehen, kommst du nicht hin; einen einzelnen schlägst du, und er muss von vorn. Sind alle in deinem Feld unten rechts, trägst du sie ab. Ohne Verdopplungswürfel.", "You move your light men round to the bottom right, one move per die, four on a double. Where two dark ones stand you cannot land; a single one you hit, and it starts over. Once all are in your home at the bottom right, you bear them off. No doubling cube.")
        else -> tr("Wie immer: Setz den König matt. Mit Rochade und Schlagen im Vorbeigehen; ein Bauer am anderen Ende wird zur Dame. Dreimal dieselbe Stellung ist remis.", "As ever: mate the king. With castling and en passant; a pawn at the far end becomes a queen. The same position three times is a draw.")
    }
    fun level(n: Int) = when (n) { 0 -> tr("Locker", "Easy-going"); 2 -> tr("Ehrgeizig", "Ambitious"); else -> tr("Ordentlich", "Decent") }

    /** In some games you always sit at the bottom, whoever begins. */
    fun fixed(kind: String) = kind in setOf("halma", "ludo", "backgammon")
    fun most(kind: String) = if (kind == "ludo") 3 else 1
    fun start(kind: String, who: String, name: String, level: Int, mine: Int, seed: Long, more: List<DiceSeat> = emptyList()) = BoardGame(kind, who, name, level, if (fixed(kind)) 0 else mine, seed, begins = if (fixed(kind)) mine else 0, more = more)
    private fun set(g: BoardGame) = rules(g.kind).start(g.seed, 2 + g.more.size, g.begins)
    /** Who sits on [side]; null is you. */
    fun seat(g: BoardGame, side: Int): DiceSeat? { val others = listOf(DiceSeat(g.who, g.name)) + g.more; return if (side == g.mine) null else others.getOrNull(if (side > g.mine) side - 1 else side) }
    /** The board after the first [n] moves. */
    fun at(g: BoardGame, n: Int = g.moves.size): Pos { val r = rules(g.kind); return g.moves.take(n).fold(set(g)) { p, m -> r.play(p, Draw(m.taps, m.gone)) } }
    /** Every position there has been, oldest first. */
    private fun past(g: BoardGame): List<Int> { val r = rules(g.kind); var p = set(g); return listOf(p.key) + g.moves.map { p = r.play(p, Draw(it.taps, it.gone)); p.key } }
    fun over(g: BoardGame): Int? { val r = rules(g.kind); val p = at(g); r.over(p, r.moves(p))?.let { return it }; if (r is Thrown) return null; val all = past(g); return if (all.count { it == all.last() } >= 3) DRAW else null }
    fun put(g: BoardGame, m: Draw): BoardGame { val n = g.copy(moves = g.moves + BoardMove(m.taps, m.gone), line = ""); return n.copy(winner = over(n)) }
    /** Back to when it was your turn last. */
    fun back(g: BoardGame): BoardGame { val turn = at(g).turn; val n = if (turn == g.mine) 2 else 1; return if (g.moves.size < n || g.winner != null || rules(g.kind) is Thrown) g else g.copy(moves = g.moves.dropLast(n), line = "", takenBack = g.takenBack + 1) }

    // ---- Thinking
    private const val BIG = 1_000_000
    private class Enough : RuntimeException(null, null, false, false)
    private class Mind(val r: Rules, var left: Int) {
        fun side(p: Pos) = r.worth(p).let { if (p.turn == 0) it else -it }
        fun deep(p: Pos, depth: Int, ply: Int, low: Int, high: Int): Int {
            if (left-- <= 0) throw Enough()
            val all = r.moves(p); r.over(p, all)?.let { return if (it == DRAW) 0 else if (it == p.turn) BIG - ply else ply - BIG }
            var a = low; val quiet = depth <= 0
            if (quiet) { val now = side(p); if (now >= high || ply > 24) return now; a = maxOf(a, now) }
            val look = if (quiet) all.filter { r.loud(p, it) } else all
            for (m in look.sortedByDescending { it.gone.sumOf { f -> abs(p.c[f]) } }) { val v = -deep(r.play(p, m), depth - 1, ply + 1, -high, -a); if (v >= high) return v; if (v > a) a = v }
            return a }
    }
    /** What somebody of that [level] would play. Always the same for the same [rnd]; [seen]: positions that would only go round in circles. */
    fun think(rules: Rules, p: Pos, level: Int, rnd: Random, seen: List<Int> = emptyList()): Draw? { val all = rules.moves(p).shuffled(rnd); if (all.size < 2) return all.firstOrNull()
        if (rules is Thrown) { val slack = when (level) { 0 -> 45; 1 -> 12; else -> 0 }; val by = all.map { it to rules.good(p, it) }; val top = by.maxOf { it.second }; return by.filter { it.second >= top - slack }.random(rnd).first }
        val slack = when (level) { 0 -> 60; 1 -> 18; else -> 4 }; val most = when (level) { 0 -> 1; 1 -> 3; else -> 12 }; val mind = Mind(rules, when (level) { 0 -> 8_000; 1 -> 25_000; else -> 90_000 })
        var order = all; var found = listOf(all[0])
        try { for (depth in 1..most) { var best = -BIG * 2; val got = order.map { m -> val n = rules.play(p, m); val v = -mind.deep(n, depth - 1, 1, -BIG * 2, if (best <= -BIG) BIG * 2 else -(best - slack - 1)) - 40 * seen.count { it == n.key }; best = maxOf(best, v); m to v }.sortedByDescending { it.second }
            order = got.map { it.first }; found = got.filter { it.second >= best - slack && (best < BIG / 2 || it.second == best) }.map { it.first }; if (abs(best) > BIG / 2) break } } catch (_: Enough) { }
        return found[rnd.nextInt(found.size)] }
    fun answer(g: BoardGame): BoardGame { val p = at(g); if (g.winner != null || p.turn == g.mine) return g; val rnd = Random(g.seed * 31 + g.moves.size * 7919L + g.takenBack); val m = think(rules(g.kind), p, g.level, rnd, past(g)) ?: return g; val n = put(g, m); return n.copy(line = quip(g, n, m, rnd), by = p.turn) }

    // ---- What they say
    fun hello(kind: String, r: Random) = listOf(tr("*stellt die Steine auf* Du fängst an, sobald du dich traust.", "*sets up the pieces* You start as soon as you dare."), tr("*reibt sich die Hände* ${name(kind)}? Endlich jemand mit Geschmack.", "*rubs their hands* ${name(kind)}? Somebody with taste at last."), tr("Ich warne dich, ich schaue beim Denken grimmig.", "I warn you, I look grim when I think.")).random(r)
    private fun quip(was: BoardGame, now: BoardGame, m: Draw, r: Random): String { val won = now.winner; val his = was.moves.lastOrNull()?.gone?.isNotEmpty() == true; return when {
        m.taps[0] == ROLL -> if (now.kind == "ludo" && Ludo.dice(at(now)) == listOf(6) && r.nextFloat() < 0.4f) listOf(tr("Sechs! *haut auf den Tisch*", "Six! *slaps the table*"), tr("Sechs. Man muss die Würfel nur nett bitten.", "Six. You just have to ask the dice nicely.")).random(r) else ""
        m.taps[0] == PASS -> if (r.nextFloat() < 0.35f) listOf(tr("*starrt den Würfel an* Ernsthaft?", "*stares at the die* Seriously?"), tr("Der Würfel ist kaputt. Eindeutig.", "This die is broken. Clearly.")).random(r) else ""
        won == DRAW -> tr("Unentschieden. Damit kann ich leben. Gerade so.", "A draw. I can live with that. Barely.")
        won != null -> listOf(tr("*lehnt sich zurück* Das war es. Noch eine Runde, bevor du schmollst?", "*leans back* That is that. Another round before you sulk?"), tr("Gewonnen! *tut so, als wäre nichts dabei*", "Won! *pretends it was nothing*")).random(r)
        now.kind == "chess" && Chess.check(at(now)) -> listOf(tr("Schach.", "Check."), tr("*tippt auf deinen König* Schach.", "*taps your king* Check.")).random(r)
        m.gone.isNotEmpty() && r.nextFloat() < 0.7f -> listOf(tr("Den nehme ich mit.", "I'll take that one."), tr("*nimmt den Stein vom Brett* Der stand da so allein.", "*lifts it off the board* It looked so lonely there."), tr("Oh. War der wichtig?", "Oh. Was that one important?"), tr("*lächelt* Danke.", "*smiles* Thank you.")).random(r)
        his && r.nextFloat() < 0.6f -> listOf(tr("Autsch. Das habe ich kommen sehen. Fast.", "Ouch. I saw that coming. Almost."), tr("*verzieht das Gesicht* Den mochte ich.", "*winces* I liked that one."), tr("Gut gesehen. Das kriegst du zurück.", "Well spotted. You'll get that back.")).random(r)
        r.nextFloat() < 0.22f -> listOf(tr("*trommelt auf den Tisch* Hm.", "*drums on the table* Hm."), tr("Lass dir Zeit. Ich habe noch Tee.", "Take your time. I still have tea."), tr("Bist du sicher? Ich frage nur.", "Are you sure? Just asking."), tr("*beugt sich über das Brett* Interessant.", "*leans over the board* Interesting.")).random(r)
        else -> "" } }
    /** What they say when you ended it. */
    fun beaten(won: Int?, r: Random) = if (won == DRAW) tr("Unentschieden. Revanche?", "A draw. Rematch?") else listOf(tr("*starrt auf das Brett* … Na gut. Du hast gewonnen.", "*stares at the board* … Fine. You win."), tr("Das zähle ich nicht. Doch, tue ich. Glückwunsch.", "That doesn't count. All right, it does. Well played."), tr("*legt den Kopf auf den Tisch* Wie konnte ich das übersehen?", "*lays their head on the table* How did I miss that?")).random(r)
    fun memory(g: BoardGame): String { val n = name(g.kind); return tr("Hat mit dem Spieler $n gespielt. ", "Played $n with the player. ") + when (g.winner) { DRAW -> tr("Es ging unentschieden aus.", "It ended in a draw."); g.mine -> tr("Der Spieler hat gewonnen.", "The player won."); else -> (g.winner?.let { seat(g, it)?.name } ?: g.name).let { tr("$it hat gewonnen.", "$it won.") } } }
}

/** Chess. 1 pawn, 2 knight, 3 bishop, 4 rook, 5 queen, 6 king; side 0 is white and sits at the bottom. x: castling rights, field to take en passant, quiet moves. */
object Chess : Rules {
    private val HOP = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
    private val STAR = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1)
    private val PRICE = intArrayOf(0, 100, 320, 330, 500, 900, 0)
    override fun start(seed: Long, players: Int, begins: Int): Pos { val back = intArrayOf(4, 2, 3, 5, 6, 3, 2, 4); return Pos(IntArray(64) { when (it / 8) { 0 -> -back[it % 8]; 1 -> -1; 6 -> 1; 7 -> back[it % 8]; else -> 0 } }, 0, intArrayOf(15, -1, 0)) }
    private fun on(r: Int, f: Int) = r in 0..7 && f in 0..7
    /** Does side [by] reach field [at]? */
    fun hit(c: IntArray, at: Int, by: Int): Boolean { val s = if (by == 0) 1 else -1; val r = at / 8; val f = at % 8
        for (d in intArrayOf(-1, 1)) if (on(r + s, f + d) && c[(r + s) * 8 + f + d] == s) return true
        for ((a, b) in HOP) if (on(r + a, f + b) && c[(r + a) * 8 + f + b] == 2 * s) return true
        for (i in 0..7) { val (a, b) = STAR[i]; var y = r + a; var x = f + b; var n = 1
            while (on(y, x)) { val q = c[y * 8 + x] * s; if (q != 0) { if (q == 5 || q == (if (i < 4) 3 else 4) || n == 1 && q == 6) return true; break }; y += a; x += b; n++ } }
        return false }
    private fun king(c: IntArray, side: Int) = c.indexOf(if (side == 0) 6 else -6)
    fun check(p: Pos) = king(p.c, p.turn).let { it >= 0 && hit(p.c, it, 1 - p.turn) }
    override fun moves(p: Pos): List<Draw> { val out = ArrayList<Draw>(40); val c = p.c; val s = if (p.turn == 0) 1 else -1
        fun add(a: Int, b: Int, gone: Int = if (c[b] != 0) b else -1) { val m = Draw(listOf(a, b), if (gone >= 0) listOf(gone) else emptyList()); val n = play(p, m); if (!hit(n.c, king(n.c, p.turn), 1 - p.turn)) out += m }
        for (i in 0..63) { val q = c[i] * s; if (q <= 0) continue; val r = i / 8; val f = i % 8
            when (q) {
                1 -> { val y = r - s; if (y in 0..7) { if (c[y * 8 + f] == 0) { add(i, y * 8 + f); if (r == (if (s == 1) 6 else 1) && c[(y - s) * 8 + f] == 0) add(i, (y - s) * 8 + f) }
                    for (d in intArrayOf(-1, 1)) if (f + d in 0..7) { val t = y * 8 + f + d; if (c[t] * s < 0) add(i, t) else if (t == p.x[1]) add(i, t, r * 8 + f + d) } } }
                2 -> for ((a, b) in HOP) if (on(r + a, f + b) && c[(r + a) * 8 + f + b] * s <= 0) add(i, (r + a) * 8 + f + b)
                else -> for (k in (if (q == 3) 0..3 else if (q == 4) 4..7 else 0..7)) { val (a, b) = STAR[k]; var y = r + a; var x = f + b
                    while (on(y, x)) { val t = y * 8 + x; if (c[t] * s > 0) break; add(i, t); if (c[t] != 0 || q == 6) break; y += a; x += b } } }
            if (q == 6 && i == (if (s == 1) 60 else 4) && !hit(c, i, 1 - p.turn)) { val own = if (s == 1) p.x[0] else p.x[0] shr 2
                if (own and 1 != 0 && c[i + 1] == 0 && c[i + 2] == 0 && !hit(c, i + 1, 1 - p.turn)) add(i, i + 2)
                if (own and 2 != 0 && c[i - 1] == 0 && c[i - 2] == 0 && c[i - 3] == 0 && !hit(c, i - 1, 1 - p.turn)) add(i, i - 2) } }
        return out }
    override fun play(p: Pos, m: Draw): Pos { val (a, b) = m.taps; val c = p.c.copyOf(); val q = c[a]; m.gone.forEach { c[it] = 0 }; c[a] = 0; c[b] = if (abs(q) == 1 && (b < 8 || b > 55)) q * 5 else q
        if (abs(q) == 6 && abs(a - b) == 2) { val rook = if (b > a) a + 3 else a - 4; c[(a + b) / 2] = c[rook]; c[rook] = 0 }
        var may = p.x[0]; for (t in intArrayOf(a, b)) may = may and when (t) { 60 -> 12; 4 -> 3; 63 -> 14; 56 -> 13; 7 -> 11; 0 -> 7; else -> 15 }
        return Pos(c, 1 - p.turn, intArrayOf(may, if (abs(q) == 1 && abs(a - b) == 16) (a + b) / 2 else -1, if (abs(q) == 1 || m.gone.isNotEmpty()) 0 else p.x[2] + 1)) }
    override fun over(p: Pos, moves: List<Draw>): Int? = if (moves.isEmpty()) { if (check(p)) 1 - p.turn else Boards.DRAW } else if (p.x[2] >= 100 || bare(p.c)) Boards.DRAW else null
    /** Nobody could mate with what is left. */
    private fun bare(c: IntArray): Boolean { var light = 0; for (q in c) when (abs(q)) { 1, 4, 5 -> return false; 2, 3 -> light++ }; return light <= 1 }
    override fun worth(p: Pos): Int { var v = 0; val big = p.c.sumOf { if (abs(it) in 2..5) PRICE[abs(it)] else 0 }; val late = big < 2600
        for (i in 0..63) { val q = p.c[i]; if (q == 0) continue; val s = if (q > 0) 1 else -1; val r = if (s == 1) 7 - i / 8 else i / 8; val f = i % 8; val mid = 3 - maxOf(abs(2 * f - 7), abs(2 * r - 7)) / 2
            v += s * (PRICE[abs(q)] + when (abs(q)) { 1 -> (if (late) r * 12 else r * 4) + if (f in 2..5) mid * 7 else 0; 2 -> mid * 12 - 10; 3 -> mid * 6 + if (r == 0) -8 else 0; 4 -> if (r == 6) 18 else if (f in 3..4) 6 else 0; 5 -> mid * 2; else -> if (late) mid * 10 else (if (r == 0 && (f == 6 || f == 2 || f == 1)) 28 else 0) - r * 14 }) }
        return v }
}

/** Draughts on 64 fields, as played at home: men go and capture forward, flying kings, capturing is a duty. 1 man, 2 king. x: moves without a capture or a man moving. */
object Draughts : Rules {
    override fun start(seed: Long, players: Int, begins: Int) = Pos(IntArray(64) { val dark = (it / 8 + it % 8) % 2 == 1; if (!dark) 0 else if (it < 24) -1 else if (it >= 40) 1 else 0 }, 0, intArrayOf(0))
    private fun go(i: Int, a: Int, b: Int): Int { val r = i / 8 + a; val f = i % 8 + b; return if (r in 0..7 && f in 0..7) r * 8 + f else -1 }
    override fun moves(p: Pos): List<Draw> { val s = if (p.turn == 0) 1 else -1; val c = p.c; val takes = ArrayList<Draw>(); val quiet = ArrayList<Draw>()
        for (i in 0..63) { val q = c[i] * s; if (q <= 0) continue; val king = q == 2; val free = c.copyOf().also { it[i] = 0 }
            fun ways() = if (king) listOf(-1, 1) else listOf(-s)
            fun jump(at: Int, gone: List<Int>) { var more = false
                for (a in ways()) for (b in intArrayOf(-1, 1)) { var t = go(at, a, b); if (king) while (t >= 0 && free[t] == 0) t = go(t, a, b)
                    if (t < 0 || free[t] * s >= 0 || t in gone) continue; val land = go(t, a, b); if (land < 0 || free[land] != 0) continue; more = true; jump(land, gone + t) }
                if (!more && gone.isNotEmpty() && takes.none { it.taps[0] == i && it.taps[1] == at && it.gone.toSet() == gone.toSet() }) takes += Draw(listOf(i, at), gone) }
            jump(i, emptyList())
            if (takes.isEmpty()) for (a in ways()) for (b in intArrayOf(-1, 1)) { var t = go(i, a, b); while (t >= 0 && c[t] == 0) { quiet += Draw(listOf(i, t)); if (!king) break; t = go(t, a, b) } } }
        return takes.ifEmpty { quiet } }
    override fun play(p: Pos, m: Draw): Pos { val c = p.c.copyOf(); val a = m.taps[0]; val b = m.taps[1]; val q = c[a]; c[a] = 0; m.gone.forEach { c[it] = 0 }; c[b] = if (q == 1 && b < 8) 2 else if (q == -1 && b > 55) -2 else q; return Pos(c, 1 - p.turn, intArrayOf(if (abs(q) == 1 || m.gone.isNotEmpty()) 0 else p.x[0] + 1)) }
    override fun over(p: Pos, moves: List<Draw>): Int? = if (moves.isEmpty()) 1 - p.turn else if (p.x[0] >= 40) Boards.DRAW else null
    override fun worth(p: Pos): Int { var v = 0; for (i in 0..63) when (p.c[i]) { 1 -> v += 100 + (7 - i / 8) * 4 + if (i / 8 == 7) 10 else 0; -1 -> v -= 100 + i / 8 * 4 + if (i / 8 == 0) 10 else 0; 2 -> v += 320; -2 -> v -= 320 }; return v }
}

/** Nine men's morris. Fields 0..23: three rings of eight from the outside in, each clockwise from its top left corner. x: men still to place, each side. */
object Mill : Rules {
    /** Where each field lies, in steps of a 7 by 7 grid. */
    val SPOT: List<Pair<Int, Int>> = (0..2).flatMap { k -> val a = k; val b = 6 - k; listOf(a to a, 3 to a, b to a, b to 3, b to b, 3 to b, a to b, a to 3) }
    val NEXT: List<List<Int>> = (0..23).map { i -> val k = i / 8; val j = i % 8; listOf(k * 8 + (j + 1) % 8, k * 8 + (j + 7) % 8) + if (j % 2 == 1) listOf(i - 8, i + 8).filter { it in 0..23 } else emptyList() }
    val LINES: List<List<Int>> = (0..2).flatMap { k -> listOf(0, 2, 4, 6).map { j -> listOf(k * 8 + j, k * 8 + j + 1, k * 8 + (j + 2) % 8) } } + listOf(1, 3, 5, 7).map { listOf(it, it + 8, it + 16) }
    private val OF = (0..23).map { i -> LINES.filter { i in it } }
    fun closed(c: IntArray, i: Int) = c[i] != 0 && OF[i].any { l -> l.all { c[it] == c[i] } }
    override fun start(seed: Long, players: Int, begins: Int) = Pos(IntArray(24), 0, intArrayOf(9, 9))
    override fun moves(p: Pos): List<Draw> { val s = if (p.turn == 0) 1 else -1; val out = ArrayList<Draw>(); val c = p.c
        fun add(taps: List<Int>) { val n = c.copyOf(); if (taps.size == 2) n[taps[0]] = 0; val to = taps.last(); n[to] = s
            if (!closed(n, to)) { out += Draw(taps); return }; val his = (0..23).filter { n[it] == -s }; val open = his.filter { !closed(n, it) }.ifEmpty { his }; if (open.isEmpty()) out += Draw(taps) else open.forEach { out += Draw(taps + it, listOf(it)) } }
        if (p.x[p.turn] > 0) { for (i in 0..23) if (c[i] == 0) add(listOf(i)); return out }
        val mine = (0..23).filter { c[it] == s }; if (mine.size < 3) return out
        for (i in mine) for (t in (if (mine.size == 3) (0..23).toList() else NEXT[i])) if (c[t] == 0) add(listOf(i, t)); return out }
    override fun play(p: Pos, m: Draw): Pos { val s = if (p.turn == 0) 1 else -1; val c = p.c.copyOf(); val x = p.x.copyOf(); val own = m.taps.size - m.gone.size; if (own == 2) c[m.taps[0]] = 0 else x[p.turn]--; c[m.taps[own - 1]] = s; m.gone.forEach { c[it] = 0 }; return Pos(c, 1 - p.turn, x) }
    override fun worth(p: Pos): Int { var v = (p.x[0] - p.x[1]) * 100; for (i in 0..23) if (p.c[i] != 0) v += p.c[i] * (100 + NEXT[i].count { p.c[it] == 0 } * 5 + NEXT[i].size)
        for (l in LINES) { val n = l.sumOf { p.c[it] }; if (n == 3) v += 22 else if (n == -3) v -= 22 else if (abs(n) == 2) v += n * 7 }; return v }
}

/** Four in a row: seven columns, six rows, field 0 is top left. One tap: where the piece comes to lie. */
object Four : Rules {
    val LINES: List<IntArray> = (0..41).flatMap { i -> val r = i / 7; val f = i % 7; listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1).filter { (a, b) -> r + 3 * a <= 5 && f + 3 * b in 0..6 }.map { (a, b) -> IntArray(4) { k -> (r + a * k) * 7 + f + b * k } } }
    override fun start(seed: Long, players: Int, begins: Int) = Pos(IntArray(42), 0)
    override fun moves(p: Pos): List<Draw> = listOf(3, 2, 4, 1, 5, 0, 6).mapNotNull { f -> (5 downTo 0).firstOrNull { p.c[it * 7 + f] == 0 }?.let { Draw(listOf(it * 7 + f)) } }
    override fun play(p: Pos, m: Draw) = Pos(p.c.copyOf().also { it[m.taps[0]] = if (p.turn == 0) 1 else -1 }, 1 - p.turn)
    fun row(c: IntArray) = LINES.firstOrNull { l -> c[l[0]] != 0 && l.all { c[it] == c[l[0]] } }
    override fun over(p: Pos, moves: List<Draw>): Int? = row(p.c)?.let { if (p.c[it[0]] > 0) 0 else 1 } ?: if (moves.isEmpty()) Boards.DRAW else null
    override fun worth(p: Pos): Int { var v = 0; for (l in LINES) { var a = 0; var b = 0; for (i in l) if (p.c[i] > 0) a++ else if (p.c[i] < 0) b++; if (b == 0) v += a * a * a * 2 else if (a == 0) v -= b * b * b * 2 }; return v }
}

/** A game that throws dice: a throw is a move, too ([ROLL]), and so is having none ([PASS]). Nobody looks ahead past the next throw. */
interface Thrown : Rules {
    /** What lies on the table and is still to be used. */
    fun dice(p: Pos): List<Int>
    /** How good this move is for the one who makes it. */
    fun good(p: Pos, m: Draw): Int
}
private const val ROLL = Boards.ROLL; private const val PASS = Boards.PASS
/** The next number of a row that is the same whenever the game is played again from the start. */
private fun next(s: Int): Int { var x = if (s == 0) 0x5bd1e995 else s; x = x xor (x shl 13); x = x xor (x ushr 17); return x xor (x shl 5) }
private fun face(s: Int) = 1 + Math.floorMod(s ushr 3, 6)
private fun seedOf(seed: Long): Int { var s = (seed xor (seed ushr 32)).toInt() xor 0x2545F491; repeat(6) { s = next(s) }; return s }

/** Star halma for two: ten men each go from one point of the star to the other, by a step or by jumps over anybody. */
object Halma : Rules {
    private val WIDE = intArrayOf(1, 2, 3, 4, 13, 12, 11, 10, 9, 10, 11, 12, 13, 4, 3, 2, 1)
    /** Row and place across, the latter in half steps from the middle. */
    val SPOT: List<Pair<Int, Int>> = WIDE.flatMapIndexed { r, w -> (0 until w).map { r to 2 * it - (w - 1) } }
    private val AT = SPOT.withIndex().associate { it.value to it.index }
    private val WAYS = listOf(0 to 2, 0 to -2, 1 to 1, 1 to -1, -1 to 1, -1 to -1)
    private val STEP = SPOT.map { (r, x) -> WAYS.map { (a, b) -> AT[r + a to x + b] ?: -1 }.toIntArray() }
    private val LEAP = SPOT.map { (r, x) -> WAYS.map { (a, b) -> AT[r + 2 * a to x + 2 * b] ?: -1 }.toIntArray() }
    /** The point side [s] starts from. */
    fun home(s: Int) = if (s == 0) 111..120 else 0..9
    private val FAR = (0..1).map { s -> SPOT.map { (r, x) -> val dy = if (s == 0) r else 16 - r; maxOf(dy, (abs(x) + dy) / 2) }.toIntArray() }
    override fun start(seed: Long, players: Int, begins: Int) = Pos(IntArray(121) { if (it in home(0)) 1 else if (it in home(1)) -1 else 0 }, begins)
    override fun moves(p: Pos): List<Draw> { val s = if (p.turn == 0) 1 else -1; val out = ArrayList<Draw>(60); val goal = home(1 - p.turn)
        for (i in 0..120) { if (p.c[i] != s) continue; val inside = i in goal; fun add(t: Int) { if (!inside || t in goal) out += Draw(listOf(i, t)) }
            for (t in STEP[i]) if (t >= 0 && p.c[t] == 0) add(t)
            val seen = hashSetOf(i); val open = ArrayDeque(listOf(i)); while (open.isNotEmpty()) { val a = open.removeFirst(); for (k in 0..5) { val over = STEP[a][k]; val t = LEAP[a][k]; if (over >= 0 && t >= 0 && over != i && p.c[over] != 0 && p.c[t] == 0 && seen.add(t)) { open += t; if (t !in STEP[i]) add(t) } } } }
        return out }
    override fun play(p: Pos, m: Draw) = Pos(p.c.copyOf().also { it[m.taps[1]] = it[m.taps[0]]; it[m.taps[0]] = 0 }, 1 - p.turn)
    /** In: the far point is full and at least one there is yours, so nobody can win by sitting at home. */
    private fun there(c: IntArray, s: Int) = home(1 - s).let { h -> h.all { c[it] != 0 } && h.count { c[it] == (if (s == 0) 1 else -1) } >= 6 }
    override fun over(p: Pos, moves: List<Draw>): Int? = if (there(p.c, 1 - p.turn)) 1 - p.turn else if (there(p.c, p.turn)) p.turn else if (moves.isEmpty()) Boards.DRAW else null
    override fun worth(p: Pos): Int { var v = 0; for (i in 0..120) { if (p.c[i] == 0) continue; val s = if (p.c[i] > 0) 0 else 1; val f = FAR[s][i]; val w = f * 24 + f * f + abs(SPOT[i].second) * 2; if (s == 0) v -= w else v += w }; return v }
}

/** Mensch ärgere dich nicht for two to four. Fields: 0..39 round the board, 40..55 the goals, 56..71 where they wait. x: throw, tries left, players, row of numbers. */
object Ludo : Thrown {
    private fun turned(at: Pair<Int, Int>, q: Int): Pair<Int, Int> { var a = at; repeat(q) { a = 10 - a.second to a.first }; return a }
    private val ARM = listOf(4 to 10, 4 to 9, 4 to 8, 4 to 7, 4 to 6, 3 to 6, 2 to 6, 1 to 6, 0 to 6, 0 to 5)
    /** Where each field lies on a board of 11 by 11. */
    val SPOT: List<Pair<Int, Int>> = (0..3).flatMap { q -> ARM.map { turned(it, q) } } + (0..3).flatMap { q -> (9 downTo 6).map { turned(5 to it, q) } } + (0..3).flatMap { q -> listOf(0 to 9, 1 to 9, 0 to 10, 1 to 10).map { turned(it, q) } }
    /** Which corner a side has: two sit across from each other. */
    fun corner(side: Int, players: Int) = if (players == 2) side * 2 else side
    fun goal(q: Int) = 40 + q * 4..43 + q * 4
    fun base(q: Int) = 56 + q * 4..59 + q * 4
    /** The field [n] steps from the start of corner [q]; the last four are the goal. */
    private fun field(q: Int, n: Int) = if (n < 40) (q * 10 + n) % 40 else 40 + q * 4 + n - 40
    private fun way(q: Int, i: Int) = if (i < 40) Math.floorMod(i - q * 10, 40) else i - 40 - q * 4 + 40
    private fun me(p: Pos) = corner(p.turn, p.x[2])
    /** Three tries when nothing of yours could go: nobody on the way, and those in the goal at its end. */
    private fun tries(c: IntArray, q: Int): Int { val way = (0..39).any { c[it] == q + 1 }; val g = goal(q).map { c[it] != 0 }; return if (way || g != g.sorted()) 1 else 3 }
    override fun start(seed: Long, players: Int, begins: Int): Pos { val c = IntArray(72); (0 until players).forEach { s -> base(corner(s, players)).forEach { c[it] = corner(s, players) + 1 } }; return Pos(c, begins, intArrayOf(0, 3, players, seedOf(seed))) }
    override fun dice(p: Pos) = if (p.x[0] == 0) emptyList() else listOf(p.x[0])
    override fun moves(p: Pos): List<Draw> { val d = p.x[0]; if (d == 0) return listOf(Draw(listOf(ROLL))); val q = me(p); val own = q + 1; val wait = base(q).filter { p.c[it] == own }
        fun to(i: Int, t: Int) = Draw(listOf(i, t), if (p.c[t] != 0) listOf(t) else emptyList())
        val first = q * 10
        if (d == 6 && wait.isNotEmpty() && p.c[first] != own) return listOf(to(wait.last(), first))
        val all = ((0..39) + goal(q)).filter { p.c[it] == own }.mapNotNull { i -> val n = way(q, i) + d; if (n > 43 || p.c[field(q, n)] == own || (maxOf(40, way(q, i) + 1) until n).any { p.c[field(q, it)] != 0 }) null else to(i, field(q, n)) }
        if (wait.isNotEmpty()) all.firstOrNull { it.taps[0] == first }?.let { return listOf(it) }
        return all.ifEmpty { listOf(Draw(listOf(PASS))) } }
    override fun play(p: Pos, m: Draw): Pos { val n = p.x[2]; val q = me(p); val t = m.taps[0]
        if (t == ROLL) { val s = next(p.x[3]); return Pos(p.c, p.turn, intArrayOf(face(s), p.x[1] - 1, n, s)) }
        val c = p.c.copyOf(); if (t != PASS) { val to = m.taps[1]; if (c[to] != 0) { val v = c[to]; c[base(v - 1).first { c[it] == 0 }] = v }; c[to] = c[t]; c[t] = 0 }
        if (p.x[0] == 6) return Pos(c, p.turn, intArrayOf(0, 1, n, p.x[3])); if (t == PASS && p.x[1] > 0) return Pos(c, p.turn, intArrayOf(0, p.x[1], n, p.x[3]))
        val nx = (p.turn + 1) % n; return Pos(c, nx, intArrayOf(0, tries(c, corner(nx, n)), n, p.x[3])) }
    override fun over(p: Pos, moves: List<Draw>): Int? = (0 until p.x[2]).firstOrNull { s -> goal(corner(s, p.x[2])).all { p.c[it] != 0 } }
    override fun worth(p: Pos) = 0
    /** How many of the others could throw somebody out on field [i]. */
    private fun danger(c: IntArray, q: Int, i: Int) = if (i > 39) 0 else (1..6).count { k -> val v = c[Math.floorMod(i - k, 40)]; v != 0 && v != q + 1 && way(v - 1, Math.floorMod(i - k, 40)) + k < 40 } + if (i % 10 == 0 && i / 10 != q && c[base(i / 10).first] != 0) 1 else 0
    override fun good(p: Pos, m: Draw): Int { val (a, b) = m.taps; val q = me(p); val n = play(p, m).c; return (if (m.gone.isNotEmpty()) 60 + way(p.c[b] - 1, b) * 2 else 0) + (if (b >= 40 && a < 40) 50 else 0) + (if (a >= 40) -10 else way(q, a) / 2) + danger(p.c, q, a) * (10 + way(q, a)) - danger(n, q, b) * (10 + (way(q, b))) }
}

/** Backgammon without the doubling cube. Fields 0..23, 24 and 25 the bar, 26 and 27 those already off. Side 0 goes down to field 0, side 1 up to 23. x: four dice, row of numbers. */
object Backgammon : Thrown {
    override fun start(seed: Long, players: Int, begins: Int): Pos { val c = IntArray(28); for ((i, n) in listOf(23 to 2, 12 to 5, 7 to 3, 5 to 5)) { c[i] = n; c[23 - i] = -n }; return Pos(c, begins, intArrayOf(0, 0, 0, 0, seedOf(seed))) }
    override fun dice(p: Pos) = p.x.take(4).filter { it > 0 }
    private fun far(side: Int, i: Int) = if (i == 24 || i == 25) 25 else if (side == 0) i + 1 else 24 - i
    private fun steps(p: Pos, d: Int): List<Draw> { val o = p.turn; val s = if (o == 0) 1 else -1; val c = p.c; val out = ArrayList<Draw>(); val from = if (c[24 + o] * s > 0) listOf(24 + o) else (0..23).filter { c[it] * s > 0 }
        val deepest = from.maxOfOrNull { far(o, it) } ?: return out
        for (i in from) { val n = far(o, i) - d; if (n > 0) { val t = if (o == 0) n - 1 else 24 - n; if (c[t] * s >= -1) out += Draw(listOf(i, t), if (c[t] * s == -1) listOf(t) else emptyList()) } else if (deepest <= 6 && (n == 0 || far(o, i) == deepest)) out += Draw(listOf(i, 26 + o)) }
        return out }
    private fun after(p: Pos, m: Draw, d: Int): Pos { val s = if (p.turn == 0) 1 else -1; val c = p.c.copyOf(); val (a, b) = m.taps; c[a] -= s; if (m.gone.isNotEmpty()) { c[b] = 0; c[25 - p.turn] -= s }; c[b] += s; val left = dice(p).toMutableList().also { it.remove(d) }; return Pos(c, p.turn, IntArray(5) { if (it < 4) left.getOrElse(it) { 0 } else p.x[4] }) }
    /** How many of the dice can be used at all. */
    private fun most(p: Pos): Int { val ds = dice(p); if (ds.isEmpty()) return 0; var best = 0; for (d in ds.distinct()) for (m in steps(p, d)) { best = maxOf(best, 1 + most(after(p, m, d))); if (best == ds.size) return best }; return best }
    override fun moves(p: Pos): List<Draw> { val ds = dice(p); if (ds.isEmpty()) return listOf(Draw(listOf(ROLL))); val all = ds.distinct().sortedDescending().flatMap { d -> steps(p, d).map { d to it } }; if (all.isEmpty()) return listOf(Draw(listOf(PASS)))
        // As many dice as can be used have to be; if only one of the two can, the higher one.
        val n = most(p); val ok = all.filter { (d, m) -> 1 + most(after(p, m, d)) >= n }; val use = if (n == 1 && ds.distinct().size == 2) ok.filter { it.first == ok.maxOf { x -> x.first } } else ok
        return use.map { it.second }.distinctBy { it.taps } }
    private fun used(p: Pos, m: Draw): Int { val f = far(p.turn, m.taps[0]); val ds = dice(p); val d = f - if (m.taps[1] >= 26) 0 else far(p.turn, m.taps[1]); return if (d in ds) d else ds.filter { it > d }.min() }
    private fun rest(p: Pos) = Pos(p.c, 1 - p.turn, intArrayOf(0, 0, 0, 0, p.x[4]))
    override fun play(p: Pos, m: Draw): Pos { if (m.taps[0] == ROLL) { val a = next(p.x[4]); val b = next(a); val x = face(a); val y = face(b); return Pos(p.c, p.turn, if (x == y) intArrayOf(x, x, x, x, b) else intArrayOf(x, y, 0, 0, b)) }
        if (m.taps[0] == PASS) return rest(p); val n = after(p, m, used(p, m)); return if (n.c[26 + n.turn] != 0 && abs(n.c[26 + n.turn]) == 15 || dice(n).none { steps(n, it).isNotEmpty() }) rest(n) else n }
    override fun over(p: Pos, moves: List<Draw>): Int? = if (p.c[26] == 15) 0 else if (p.c[27] == -15) 1 else null
    /** Steps still to go for a side. */
    fun pips(c: IntArray, side: Int) = ((0..23) + (24 + side)).sumOf { if (side == 0) maxOf(0, c[it]) * far(0, it) else maxOf(0, -c[it]) * far(1, it) }
    override fun worth(p: Pos): Int { var v = (pips(p.c, 1) - pips(p.c, 0)) * 3 + (p.c[26] + p.c[27]) * 12; val c = p.c
        val meet = (0..25).filter { c[it] > 0 }.maxOfOrNull { far(0, it) }.let { a -> val b = (0..25).filter { c[it] < 0 }.maxOfOrNull { far(1, it) }; a != null && b != null && a + b > 24 }
        if (meet) for (i in 0..23) { val n = c[i]; if (n == 0) continue; val side = if (n > 0) 0 else 1; val s = if (n > 0) 1 else -1; val f = far(side, i)
            if (abs(n) == 1) { val shots = (1..11).count { k -> val j = i - s * k; val e = if (j in 0..23) c[j] * s else if (f <= 6 && j == (if (s > 0) -1 else 24)) c[25 - side] * s else 0; e < 0 }; v -= s * (4 + shots * (25 - f) / 2) } else v += s * (if (f in 4..8) 16 else if (f <= 6 || f in 18..21) 10 else 4) - s * maxOf(0, abs(n) - 4) * 4 }
        return v }
    override fun good(p: Pos, m: Draw): Int { val s = if (p.turn == 0) 1 else -1; val me = p.turn; var left = 1500
        fun best(q: Pos): Int = if (q.turn != me || left-- <= 0) worth(q) * s else moves(q).maxOf { best(play(q, it)) }
        return best(play(p, m)) }
}
