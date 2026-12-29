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
    fun start(): Pos
    fun moves(p: Pos): List<Draw>
    fun play(p: Pos, m: Draw): Pos
    /** Good for side 0 above 0. */
    fun worth(p: Pos): Int
    /** Null: goes on. 0 or 1: that side has won. 2: nobody. [moves] is what the side to move could do. */
    fun over(p: Pos, moves: List<Draw>): Int? = if (moves.isEmpty()) 1 - p.turn else null
    /** Moves that change much: worth a second look before judging. */
    fun loud(p: Pos, m: Draw) = m.gone.isNotEmpty()
}

/**
 * Board games against a companion. All of it is worked out on the phone: no message is spent and no net is needed.
 * A game is only the list of its moves; the board is played again from the start whenever somebody looks.
 */
object Boards {
    const val COINS = 5; const val WINNER = 12
    val KINDS = listOf("chess", "draughts", "mill", "four")
    fun rules(kind: String): Rules = when (kind) { "draughts" -> Draughts; "mill" -> Mill; "four" -> Four; else -> Chess }
    fun emoji(kind: String) = when (kind) { "draughts" -> "⛀"; "mill" -> "⚪"; "four" -> "🔴"; else -> "♞" }
    fun name(kind: String) = when (kind) { "draughts" -> tr("Dame", "Draughts"); "mill" -> tr("Mühle", "Nine men’s morris"); "four" -> tr("Vier gewinnt", "Four in a row"); else -> tr("Schach", "Chess") }
    fun how(kind: String) = when (kind) {
        "draughts" -> tr("Steine ziehen schräg nach vorn und schlagen nach vorn, auch mehrere hintereinander. Wer schlagen kann, muss. Am anderen Ende wird ein Stein zur Dame: Die zieht schräg so weit sie will, in alle Richtungen, und landet beim Schlagen direkt hinter dem Stein.", "Men move and capture diagonally forward, several in a row if they can. If you can capture, you must. At the far end a man becomes a king: it moves diagonally as far as it likes, any way, and lands right behind what it captures.")
        "mill" -> tr("Erst setzt jeder neun Steine, dann wird entlang der Linien gezogen. Drei in einer Reihe sind eine Mühle, und du nimmst einen Stein weg, der in keiner Mühle steht. Mit nur noch drei Steinen darfst du springen. Wer weniger hat oder nicht mehr ziehen kann, verliert.", "First each side places nine men, then they move along the lines. Three in a row are a mill, and you take a man that is in no mill itself. With only three left you may jump. Whoever has fewer, or cannot move, loses.")
        "four" -> tr("Wirf deine Steine in die Spalten. Wer zuerst vier in einer Reihe hat, gerade oder schräg, gewinnt.", "Drop your pieces into the columns. Whoever has four in a line first, straight or diagonal, wins.")
        else -> tr("Wie immer: Setz den König matt. Mit Rochade und Schlagen im Vorbeigehen; ein Bauer am anderen Ende wird zur Dame. Dreimal dieselbe Stellung ist remis.", "As ever: mate the king. With castling and en passant; a pawn at the far end becomes a queen. The same position three times is a draw.")
    }
    fun level(n: Int) = when (n) { 0 -> tr("Locker", "Easy-going"); 2 -> tr("Ehrgeizig", "Ambitious"); else -> tr("Ordentlich", "Decent") }

    fun start(kind: String, who: String, name: String, level: Int, mine: Int, seed: Long) = BoardGame(kind, who, name, level, mine, seed)
    /** The board after the first [n] moves. */
    fun at(g: BoardGame, n: Int = g.moves.size): Pos { val r = rules(g.kind); return g.moves.take(n).fold(r.start()) { p, m -> r.play(p, Draw(m.taps, m.gone)) } }
    /** Every position there has been, oldest first. */
    private fun past(g: BoardGame): List<Int> { val r = rules(g.kind); var p = r.start(); return listOf(p.key) + g.moves.map { p = r.play(p, Draw(it.taps, it.gone)); p.key } }
    fun over(g: BoardGame): Int? { val r = rules(g.kind); val p = at(g); r.over(p, r.moves(p))?.let { return it }; val all = past(g); return if (all.count { it == all.last() } >= 3) 2 else null }
    fun put(g: BoardGame, m: Draw): BoardGame { val n = g.copy(moves = g.moves + BoardMove(m.taps, m.gone), line = ""); return n.copy(winner = over(n)) }
    /** Back to when it was your turn last. */
    fun back(g: BoardGame): BoardGame { val turn = at(g).turn; val n = if (turn == g.mine) 2 else 1; return if (g.moves.size < n || g.winner != null) g else g.copy(moves = g.moves.dropLast(n), line = "", takenBack = g.takenBack + 1) }

    // ---- Thinking
    private const val BIG = 1_000_000
    private class Enough : RuntimeException(null, null, false, false)
    private class Mind(val r: Rules, var left: Int) {
        fun side(p: Pos) = r.worth(p).let { if (p.turn == 0) it else -it }
        fun deep(p: Pos, depth: Int, ply: Int, low: Int, high: Int): Int {
            if (left-- <= 0) throw Enough()
            val all = r.moves(p); r.over(p, all)?.let { return if (it == 2) 0 else if (it == p.turn) BIG - ply else ply - BIG }
            var a = low; val quiet = depth <= 0
            if (quiet) { val now = side(p); if (now >= high || ply > 24) return now; a = maxOf(a, now) }
            val look = if (quiet) all.filter { r.loud(p, it) } else all
            for (m in look.sortedByDescending { it.gone.sumOf { f -> abs(p.c[f]) } }) { val v = -deep(r.play(p, m), depth - 1, ply + 1, -high, -a); if (v >= high) return v; if (v > a) a = v }
            return a }
    }
    /** What somebody of that [level] would play. Always the same for the same [rnd]; [seen]: positions that would only go round in circles. */
    fun think(rules: Rules, p: Pos, level: Int, rnd: Random, seen: List<Int> = emptyList()): Draw? { val all = rules.moves(p).shuffled(rnd); if (all.size < 2) return all.firstOrNull()
        val slack = when (level) { 0 -> 60; 1 -> 18; else -> 4 }; val most = when (level) { 0 -> 1; 1 -> 3; else -> 12 }; val mind = Mind(rules, when (level) { 0 -> 8_000; 1 -> 25_000; else -> 90_000 })
        var order = all; var found = listOf(all[0])
        try { for (depth in 1..most) { var best = -BIG * 2; val got = order.map { m -> val n = rules.play(p, m); val v = -mind.deep(n, depth - 1, 1, -BIG * 2, if (best <= -BIG) BIG * 2 else -(best - slack - 1)) - 40 * seen.count { it == n.key }; best = maxOf(best, v); m to v }.sortedByDescending { it.second }
            order = got.map { it.first }; found = got.filter { it.second >= best - slack && (best < BIG / 2 || it.second == best) }.map { it.first }; if (abs(best) > BIG / 2) break } } catch (_: Enough) { }
        return found[rnd.nextInt(found.size)] }
    fun answer(g: BoardGame): BoardGame { val p = at(g); if (g.winner != null || p.turn == g.mine) return g; val rnd = Random(g.seed * 31 + g.moves.size * 7919L + g.takenBack); val m = think(rules(g.kind), p, g.level, rnd, past(g)) ?: return g; val n = put(g, m); return n.copy(line = quip(g, n, m, rnd)) }

    // ---- What they say
    fun hello(kind: String, r: Random) = listOf(tr("*stellt die Steine auf* Du fängst an, sobald du dich traust.", "*sets up the pieces* You start as soon as you dare."), tr("*reibt sich die Hände* ${name(kind)}? Endlich jemand mit Geschmack.", "*rubs their hands* ${name(kind)}? Somebody with taste at last."), tr("Ich warne dich, ich schaue beim Denken grimmig.", "I warn you, I look grim when I think.")).random(r)
    private fun quip(was: BoardGame, now: BoardGame, m: Draw, r: Random): String { val won = now.winner; val his = was.moves.lastOrNull()?.gone?.isNotEmpty() == true; return when {
        won == 2 -> tr("Unentschieden. Damit kann ich leben. Gerade so.", "A draw. I can live with that. Barely.")
        won != null -> listOf(tr("*lehnt sich zurück* Das war es. Noch eine Runde, bevor du schmollst?", "*leans back* That is that. Another round before you sulk?"), tr("Gewonnen! *tut so, als wäre nichts dabei*", "Won! *pretends it was nothing*")).random(r)
        now.kind == "chess" && Chess.check(at(now)) -> listOf(tr("Schach.", "Check."), tr("*tippt auf deinen König* Schach.", "*taps your king* Check.")).random(r)
        m.gone.isNotEmpty() && r.nextFloat() < 0.7f -> listOf(tr("Den nehme ich mit.", "I'll take that one."), tr("*nimmt den Stein vom Brett* Der stand da so allein.", "*lifts it off the board* It looked so lonely there."), tr("Oh. War der wichtig?", "Oh. Was that one important?"), tr("*lächelt* Danke.", "*smiles* Thank you.")).random(r)
        his && r.nextFloat() < 0.6f -> listOf(tr("Autsch. Das habe ich kommen sehen. Fast.", "Ouch. I saw that coming. Almost."), tr("*verzieht das Gesicht* Den mochte ich.", "*winces* I liked that one."), tr("Gut gesehen. Das kriegst du zurück.", "Well spotted. You'll get that back.")).random(r)
        r.nextFloat() < 0.22f -> listOf(tr("*trommelt auf den Tisch* Hm.", "*drums on the table* Hm."), tr("Lass dir Zeit. Ich habe noch Tee.", "Take your time. I still have tea."), tr("Bist du sicher? Ich frage nur.", "Are you sure? Just asking."), tr("*beugt sich über das Brett* Interessant.", "*leans over the board* Interesting.")).random(r)
        else -> "" } }
    /** What they say when you ended it. */
    fun beaten(won: Int?, r: Random) = if (won == 2) tr("Unentschieden. Revanche?", "A draw. Rematch?") else listOf(tr("*starrt auf das Brett* … Na gut. Du hast gewonnen.", "*stares at the board* … Fine. You win."), tr("Das zähle ich nicht. Doch, tue ich. Glückwunsch.", "That doesn't count. All right, it does. Well played."), tr("*legt den Kopf auf den Tisch* Wie konnte ich das übersehen?", "*lays their head on the table* How did I miss that?")).random(r)
    fun memory(g: BoardGame): String { val n = name(g.kind); return tr("Hat mit dem Spieler $n gespielt. ", "Played $n with the player. ") + when (g.winner) { 2 -> tr("Es ging unentschieden aus.", "It ended in a draw."); g.mine -> tr("Der Spieler hat gewonnen.", "The player won."); else -> tr("${g.name} hat gewonnen.", "${g.name} won.") } }
}

/** Chess. 1 pawn, 2 knight, 3 bishop, 4 rook, 5 queen, 6 king; side 0 is white and sits at the bottom. x: castling rights, field to take en passant, quiet moves. */
object Chess : Rules {
    private val HOP = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
    private val STAR = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1)
    private val PRICE = intArrayOf(0, 100, 320, 330, 500, 900, 0)
    override fun start(): Pos { val back = intArrayOf(4, 2, 3, 5, 6, 3, 2, 4); return Pos(IntArray(64) { when (it / 8) { 0 -> -back[it % 8]; 1 -> -1; 6 -> 1; 7 -> back[it % 8]; else -> 0 } }, 0, intArrayOf(15, -1, 0)) }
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
    override fun over(p: Pos, moves: List<Draw>): Int? = if (moves.isEmpty()) { if (check(p)) 1 - p.turn else 2 } else if (p.x[2] >= 100 || bare(p.c)) 2 else null
    /** Nobody could mate with what is left. */
    private fun bare(c: IntArray): Boolean { var light = 0; for (q in c) when (abs(q)) { 1, 4, 5 -> return false; 2, 3 -> light++ }; return light <= 1 }
    override fun worth(p: Pos): Int { var v = 0; val big = p.c.sumOf { if (abs(it) in 2..5) PRICE[abs(it)] else 0 }; val late = big < 2600
        for (i in 0..63) { val q = p.c[i]; if (q == 0) continue; val s = if (q > 0) 1 else -1; val r = if (s == 1) 7 - i / 8 else i / 8; val f = i % 8; val mid = 3 - maxOf(abs(2 * f - 7), abs(2 * r - 7)) / 2
            v += s * (PRICE[abs(q)] + when (abs(q)) { 1 -> (if (late) r * 12 else r * 4) + if (f in 2..5) mid * 7 else 0; 2 -> mid * 12 - 10; 3 -> mid * 6 + if (r == 0) -8 else 0; 4 -> if (r == 6) 18 else if (f in 3..4) 6 else 0; 5 -> mid * 2; else -> if (late) mid * 10 else (if (r == 0 && (f == 6 || f == 2 || f == 1)) 28 else 0) - r * 14 }) }
        return v }
}

/** Draughts on 64 fields, as played at home: men go and capture forward, flying kings, capturing is a duty. 1 man, 2 king. x: moves without a capture or a man moving. */
object Draughts : Rules {
    override fun start() = Pos(IntArray(64) { val dark = (it / 8 + it % 8) % 2 == 1; if (!dark) 0 else if (it < 24) -1 else if (it >= 40) 1 else 0 }, 0, intArrayOf(0))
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
    override fun over(p: Pos, moves: List<Draw>): Int? = if (moves.isEmpty()) 1 - p.turn else if (p.x[0] >= 40) 2 else null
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
    override fun start() = Pos(IntArray(24), 0, intArrayOf(9, 9))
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
    override fun start() = Pos(IntArray(42), 0)
    override fun moves(p: Pos): List<Draw> = listOf(3, 2, 4, 1, 5, 0, 6).mapNotNull { f -> (5 downTo 0).firstOrNull { p.c[it * 7 + f] == 0 }?.let { Draw(listOf(it * 7 + f)) } }
    override fun play(p: Pos, m: Draw) = Pos(p.c.copyOf().also { it[m.taps[0]] = if (p.turn == 0) 1 else -1 }, 1 - p.turn)
    fun row(c: IntArray) = LINES.firstOrNull { l -> c[l[0]] != 0 && l.all { c[it] == c[l[0]] } }
    override fun over(p: Pos, moves: List<Draw>): Int? = row(p.c)?.let { if (p.c[it[0]] > 0) 0 else 1 } ?: if (moves.isEmpty()) 2 else null
    override fun worth(p: Pos): Int { var v = 0; for (l in LINES) { var a = 0; var b = 0; for (i in l) if (p.c[i] > 0) a++ else if (p.c[i] < 0) b++; if (b == 0) v += a * a * a * 2 else if (a == 0) v -= b * b * b * 2 }; return v }
}
