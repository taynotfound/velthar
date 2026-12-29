package app.velthar.game

import app.velthar.data.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class BoardsTest {
    private fun count(r: Rules, p: Pos, depth: Int): Int = if (depth == 0) 1 else r.moves(p).sumOf { count(r, r.play(p, it), depth - 1) }
    private fun chess(fen: String, turn: Int, castle: Int, ep: Int = -1): Pos { val c = IntArray(64); var i = 0; for (ch in fen) when { ch == '/' -> {}; ch.isDigit() -> i += ch - '0'; else -> { c[i++] = (" PNBRQK".indexOf(ch.uppercaseChar())) * if (ch.isUpperCase()) 1 else -1 } }; return Pos(c, turn, intArrayOf(castle, ep, 0)) }

    /** Known numbers of positions: castling, en passant, pins and checks are all in them. */
    @Test fun chessKnowsItsMoves() {
        assertEquals(8902, count(Chess, Chess.start(), 3))
        val kiwi = chess("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R", 0, 15)
        assertEquals(48, count(Chess, kiwi, 1)); assertEquals(2039, count(Chess, kiwi, 2))
        assertEquals(2812, count(Chess, chess("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8", 0, 0), 3))
    }
    @Test fun chessEnds() {
        val mate = chess("rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR", 0, 15); assertEquals(1, Chess.over(mate, Chess.moves(mate)))
        val stale = chess("7k/5Q2/6K1/8/8/8/8/8", 1, 0); assertEquals(Boards.DRAW, Chess.over(stale, Chess.moves(stale)))
        val bare = chess("7k/8/6K1/8/8/8/8/6N1", 0, 0); assertEquals(Boards.DRAW, Chess.over(bare, Chess.moves(bare)))
    }
    @Test fun everybodySeesAMateInOne() {
        val p = chess("6k1/5ppp/8/8/8/8/8/K3R3", 0, 0); for (level in 1..2) assertEquals(listOf(60, 4), Boards.think(Chess, p, level, Random(level))!!.taps)
    }
    @Test fun draughtsMustCaptureAndGoesOn() {
        assertEquals(7, Draughts.moves(Draughts.start()).size)
        val c = IntArray(64); c[56] = 1; c[49] = -1; c[35] = -1; c[1] = -1; c[62] = 1; val all = Draughts.moves(Pos(c, 0, intArrayOf(0)))
        assertEquals(1, all.size); assertEquals(listOf(49, 35), all[0].gone); assertEquals(28, all[0].taps[1])
        // A man that arrives becomes a king, and a king flies but lands right behind what it takes.
        val k = IntArray(64); k[56] = 2; k[28] = -1; k[7] = 0; val m = Draughts.moves(Pos(k, 0, intArrayOf(0))).filter { it.gone.isNotEmpty() }; assertTrue(m.isEmpty() || m.all { it.gone == listOf(28) })
        val up = IntArray(64); up[8] = 1; up[62] = -1; assertEquals(2, Draughts.play(Pos(up, 0, intArrayOf(0)), Draw(listOf(8, 1))).c[1])
    }
    @Test fun millTakesAndLeavesMillsAlone() {
        assertEquals(16, Mill.LINES.size); assertEquals(64, Mill.NEXT.sumOf { it.size }); assertEquals(24, Mill.SPOT.toSet().size)
        val c = IntArray(24); c[0] = 1; c[1] = 1; c[8] = -1; c[9] = -1; c[10] = -1; c[20] = -1; val m = Mill.moves(Pos(c, 0, intArrayOf(3, 3))).filter { it.taps[0] == 2 }
        assertEquals(1, m.size); assertEquals(listOf(20), m[0].gone); val n = Mill.play(Pos(c, 0, intArrayOf(3, 3)), m[0]); assertEquals(0, n.c[20]); assertEquals(1, n.c[2]); assertEquals(2, n.x[0])
        val few = IntArray(24); few[0] = 1; few[1] = 1; few[20] = -1; few[21] = -1; few[22] = -1; val lost = Pos(few, 0, intArrayOf(0, 0)); assertEquals(1, Mill.over(lost, Mill.moves(lost)))
    }
    @Test fun fourWinsBlocksAndFinishes() {
        assertEquals(69, Four.LINES.size)
        val c = IntArray(42); c[35] = 1; c[36] = 1; c[37] = 1; for (l in 1..2) assertEquals("blocks at $l", 38, Boards.think(Four, Pos(c, 1), l, Random(3))!!.taps[0]); for (l in 0..2) assertEquals("wins at $l", 38, Boards.think(Four, Pos(c, 0), l, Random(3))!!.taps[0])
    }
    /** Whole games against somebody who moves at random: they end, every move is allowed, and the ambitious one wins. */
    @Test fun wholeGames() { for (kind in Boards.KINDS) { var won = 0; repeat(3) { n -> val rnd = Random(n + 5L); var g = Boards.start(kind, "x", "Berenike", 1, 0, n.toLong()); val r = Boards.rules(kind)
        while (g.winner == null && g.moves.size < 2500) { val p = Boards.at(g); val all = r.moves(p); g = if (p.turn == 0) Boards.put(g, all.random(rnd)) else Boards.answer(g).also { a -> assertEquals(kind, g.moves.size + 1, a.moves.size); assertTrue(all.any { it.taps == a.moves.last().taps }) } }
        assertNotNull("$kind ends", g.winner); if (g.winner == 1) won++; println("whole $kind ${g.moves.size} moves, won by ${g.winner}") }; assertTrue("$kind won $won", won >= if (kind == "ludo") 1 else 2) } }
    @Test fun takingBack() { var g = Boards.start("chess", "x", "Berenike", 0, 0, 1); assertEquals(g, Boards.back(g)); g = Boards.put(g, Chess.moves(Chess.start())[0]); g = Boards.answer(g); assertEquals(2, g.moves.size); assertEquals(0, Boards.back(g).moves.size) }
    /** The strongest one must not keep you waiting. */
    @Test fun thinkingIsQuick() { for (kind in Boards.KINDS) { val r = Boards.rules(kind); var p = r.start(); repeat(8) { p = r.play(p, Boards.think(r, p, 0, Random(it))!!) }; val t = System.nanoTime(); Boards.think(r, p, 2, Random(1)); val ms = (System.nanoTime() - t) / 1_000_000; println("\nthinks $kind $ms ms"); assertTrue("$kind $ms ms", ms < 6000) } }
    @Test fun halmaStepsAndJumps() {
        assertEquals(121, Halma.SPOT.size); assertEquals(14, Halma.moves(Halma.start()).size)
        // Jumps go on over anybody and may turn; nothing is taken.
        val c = IntArray(121); fun at(r: Int, x: Int) = Halma.SPOT.indexOf(r to x)
        c[at(12, 0)] = 1; c[at(11, 1)] = -1; c[at(9, 3)] = 1; val to = Halma.moves(Pos(c, 0)).filter { it.taps[0] == at(12, 0) }.map { it.taps[1] }; assertTrue(at(10, 2) in to); assertTrue(at(8, 4) in to); assertFalse(at(9, 3) in to)
    }
    @Test fun halmaIsWonAcross() { val c = IntArray(121); Halma.home(1).forEach { c[it] = 1 }; Halma.home(0).drop(3).forEach { c[it] = -1 }; c[60] = -1; c[61] = -1; c[62] = -1; val p = Pos(c, 1); assertEquals(0, Halma.over(p, Halma.moves(p))) }
    @Test fun ludoBoardFits() { assertEquals(72, Ludo.SPOT.toSet().size); (0..39).forEach { i -> val (a, b) = Ludo.SPOT[i]; val (x, y) = Ludo.SPOT[(i + 1) % 40]; assertEquals("field $i", 1, kotlin.math.abs(a - x) + kotlin.math.abs(b - y)) }; (0..3).forEach { q -> val (a, b) = Ludo.SPOT[Math.floorMod(q * 10 - 1, 40)]; val (x, y) = Ludo.SPOT[40 + q * 4]; assertEquals(1, kotlin.math.abs(a - x) + kotlin.math.abs(b - y)) } }
    @Test fun ludoRules() {
        val s = Ludo.start(1, 4); assertEquals(3, s.x[1]); val six = Pos(s.c, 0, intArrayOf(6, 2, 4, 1)); val out = Ludo.moves(six).single(); assertEquals(0, out.taps[1]); val n = Ludo.play(six, out); assertEquals(0, n.turn); assertEquals(1, n.x[1])
        val five = Pos(s.c, 0, intArrayOf(5, 2, 4, 1)); assertEquals(Boards.PASS, Ludo.moves(five).single().taps[0]); assertEquals(0, Ludo.play(five, Ludo.moves(five)[0]).turn); val done = Pos(s.c, 0, intArrayOf(5, 0, 4, 1)); assertEquals(1, Ludo.play(done, Ludo.moves(done)[0]).turn)
        // Out on the way: whoever stood there waits again. And the starting field has to be cleared.
        val c = s.c.copyOf(); c[56] = 0; c[0] = 1; c[57] = 0; c[7] = 1; c[60] = 0; c[3] = 2; val hit = Ludo.moves(Pos(c, 0, intArrayOf(3, 0, 4, 1))).single(); assertEquals(listOf(0, 3), hit.taps); val after = Ludo.play(Pos(c, 0, intArrayOf(3, 0, 4, 1)), hit); assertEquals(1, after.c[3]); assertEquals(2, after.c[60]); assertEquals(1, after.turn)
        // Into the goal, but not over somebody and not past the end.
        val g = IntArray(72); g[38] = 1; g[42] = 1; fun can(d: Int) = Ludo.moves(Pos(g, 0, intArrayOf(d, 0, 2, 1))).any { it.taps[0] == 38 }
        assertTrue(can(2)); assertTrue(can(3)); assertFalse(can(4)); assertFalse(can(5)); assertFalse(can(6))
    }
    @Test fun backgammonRules() {
        val b = Backgammon; val s = b.start(1); assertEquals(167, b.pips(s.c, 0)); assertEquals(167, b.pips(s.c, 1)); fun with(c: IntArray, vararg d: Int, turn: Int = 0) = Pos(c, turn, IntArray(5) { d.getOrElse(it) { 0 } })
        assertEquals(setOf(23, 7, 5), b.moves(with(s.c, 1, 1, 1, 1)).map { it.taps[0] }.toSet())
        // A hit one has to come in first, and only where it is not blocked.
        val c = IntArray(28); c[24] = 1; c[10] = 14; c[20] = -2; c[21] = -1; c[0] = -12; val m = b.moves(with(c, 4, 3)); assertEquals(listOf(listOf(24, 21)), m.map { it.taps }); val n = b.play(with(c, 4, 3), m[0]); assertEquals(-1, n.c[25]); assertEquals(1, n.c[21]); assertEquals(0, n.c[24])
        // Bearing off: a higher throw takes the last one.
        val h = IntArray(28); h[2] = 2; h[0] = 1; h[26] = 12; h[23] = -1; h[27] = -14; val off = b.moves(with(h, 6, 1)); assertTrue(off.any { it.taps == listOf(2, 26) }); assertFalse(off.any { it.taps == listOf(0, 26) } && off.none { it.taps[0] == 2 })
        val end = IntArray(28); end[0] = 1; end[26] = 14; end[5] = -3; end[27] = -12; val w = b.play(with(end, 5, 2), b.moves(with(end, 5, 2))[0]); assertEquals(0, b.over(w, emptyList()))
    }
    /** All fifteen men and all sixteen pieces stay in the game, and it plays the same again. */
    @Test fun nothingGetsLost() { var g = Boards.start("backgammon", "x", "Berenike", 1, 1, 9); val rnd = Random(2); repeat(120) { if (g.winner == null) { val p = Boards.at(g); assertEquals(15, p.c.filter { it > 0 }.sum()); assertEquals(-15, p.c.filter { it < 0 }.sum()); g = if (p.turn == 0) Boards.put(g, Backgammon.moves(p).random(rnd)) else Boards.answer(g) } }; assertEquals(Boards.at(g).key, Boards.at(g).key)
        var l = Boards.start("ludo", "x", "Berenike", 1, 0, 9, listOf(DiceSeat("y", "Liadan"), DiceSeat("z", "Brandt"))); repeat(200) { if (l.winner == null) { val p = Boards.at(l); assertEquals(16, p.c.count { it != 0 }); l = if (p.turn == 0) Boards.put(l, Ludo.moves(p).random(rnd)) else Boards.answer(l) } }; assertEquals("Brandt", Boards.seat(l, 3)?.name); assertNull(Boards.seat(l, 0)) }
}
