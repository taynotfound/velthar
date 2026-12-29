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
        val stale = chess("7k/5Q2/6K1/8/8/8/8/8", 1, 0); assertEquals(2, Chess.over(stale, Chess.moves(stale)))
        val bare = chess("7k/8/6K1/8/8/8/8/6N1", 0, 0); assertEquals(2, Chess.over(bare, Chess.moves(bare)))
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
    @Test fun wholeGames() { for (kind in Boards.KINDS) { var won = 0; repeat(3) { n -> val rnd = Random(n + 5L); var g = Boards.start(kind, "x", "Vex", 1, 0, n.toLong()); val r = Boards.rules(kind)
        while (g.winner == null && g.moves.size < 400) { val p = Boards.at(g); val all = r.moves(p); g = if (p.turn == 0) Boards.put(g, all.random(rnd)) else Boards.answer(g).also { a -> assertEquals(kind, g.moves.size + 1, a.moves.size); assertTrue(all.any { it.taps == a.moves.last().taps }) } }
        assertNotNull("$kind ends", g.winner); if (g.winner == 1) won++ }; assertTrue("$kind won $won", won >= 2) } }
    @Test fun takingBack() { var g = Boards.start("chess", "x", "Vex", 0, 0, 1); assertEquals(g, Boards.back(g)); g = Boards.put(g, Chess.moves(Chess.start())[0]); g = Boards.answer(g); assertEquals(2, g.moves.size); assertEquals(0, Boards.back(g).moves.size) }
    /** The strongest one must not keep you waiting. */
    @Test fun thinkingIsQuick() { for (kind in Boards.KINDS) { val r = Boards.rules(kind); var p = r.start(); repeat(8) { p = r.play(p, Boards.think(r, p, 0, Random(it))!!) }; val t = System.nanoTime(); Boards.think(r, p, 2, Random(1)); val ms = (System.nanoTime() - t) / 1_000_000; println("thinks $kind $ms ms"); assertTrue("$kind $ms ms", ms < 6000) } }
}
