package app.velthar.game

import app.velthar.data.*
import kotlin.random.Random

/**
 * Mäxchen, the old pub game: two dice under a cup, and you say what lies there, higher than the last one said. Whoever
 * comes next believes you or lifts the cup. All of it happens on the phone. Everybody has a habit that shows more often
 * when they lie than when they don't, always the same one: those you know well, you can read.
 */
object Liars {
    const val ME = "me"; const val LIVES = 3; const val MOST = 4; const val COINS = 5; const val WINNER = 12; const val MAX = 21
    /** All throws from the lowest to the highest: plain ones, pairs, and Mäxchen on top. */
    val RANKS = listOf(31, 32, 41, 42, 43, 51, 52, 53, 54, 61, 62, 63, 64, 65, 11, 22, 33, 44, 55, 66, MAX)
    fun rank(v: Int?) = if (v == null) -1 else RANKS.indexOf(v)
    private fun ways(v: Int) = if (v / 10 == v % 10) 1 else 2
    /** How likely a throw beats [v]. */
    fun beats(v: Int?): Float = RANKS.drop(rank(v) + 1).sumOf(::ways) / 36f
    fun said(v: Int) = when { v == MAX -> tr("Mäxchen", "Mäxchen"); v / 10 == v % 10 -> tr("${v % 10}er-Pasch", "a pair of ${v % 10}s"); else -> "$v" }
    fun higher(v: Int?) = RANKS.drop(rank(v) + 1)

    private fun rnd(g: DiceGame) = Random(g.seed * 31 + g.step * 7919L)
    fun roll(r: Random): Int { val a = 1 + r.nextInt(6); val b = 1 + r.nextInt(6); return maxOf(a, b) * 10 + minOf(a, b) }
    fun DiceGame.at(id: String?) = seats.firstOrNull { it.id == id }
    val DiceGame.living get() = seats.filter { it.lives > 0 }
    private fun DiceGame.after(id: String): String { val i = seats.indexOfFirst { it.id == id }; return (1..seats.size).map { seats[(i + it) % seats.size] }.first { it.lives > 0 }.id }
    fun start(people: List<DiceSeat>, seed: Long) = DiceGame(seats = people, turn = people[Math.floorMod(seed, people.size.toLong()).toInt()].id, seed = seed)

    /** The little thing somebody does, always the same one. */
    fun habit(id: String): String = listOf(tr("zupft am Ärmel", "tugs at a sleeve"), tr("schaut kurz zur Decke", "glances at the ceiling"), tr("dreht an einem Ring", "turns a ring"), tr("lächelt eine Spur zu breit", "smiles a touch too widely"), tr("trommelt auf den Tisch", "drums on the table"), tr("räuspert sich", "clears their throat"), tr("blinzelt zweimal", "blinks twice"), tr("greift zum Becher", "reaches for their mug"))[Math.floorMod(id.hashCode(), 8)]
    /** How boldly somebody plays, -1 to 1, always the same. */
    private fun bold(id: String) = Math.floorMod(id.hashCode() / 8, 21) / 10f - 1f

    /** You shake the cup: only you see what lies there. */
    fun shake(g: DiceGame): DiceGame { val n = g.copy(step = g.step + 1); return n.copy(dice = roll(rnd(n)), phase = DicePhase.SAY, line = "") }
    fun say(g: DiceGame, claim: Int, line: String = "", sign: Boolean = false) = g.copy(step = g.step + 1, before = g.claim, claim = claim, by = g.turn, turn = g.after(g.turn), phase = DicePhase.JUDGE, line = line, sign = sign, loser = null)
    /** [believe]: take the cup and throw yourself; a Mäxchen you believe costs a life and ends the round. */
    fun judge(g: DiceGame, believe: Boolean): DiceGame { val n = g.copy(step = g.step + 1); val claim = g.claim ?: return g
        if (believe) return if (claim == MAX) lose(n, g.turn, 1, seen = false) else n.copy(phase = DicePhase.ROLL, line = "", sign = false)
        val lied = rank(g.dice) < rank(claim); return lose(n, if (lied) g.by!! else g.turn, if (claim == MAX) 2 else 1, seen = true) }
    private fun lose(g: DiceGame, id: String, lives: Int, seen: Boolean): DiceGame { val s = g.seats.map { if (it.id == id) it.copy(lives = (it.lives - lives).coerceAtLeast(0)) else it }
        val n = g.copy(seats = s, loser = id, seen = seen, phase = DicePhase.SHOWN, sign = false); return if (n.living.size == 1) n.copy(phase = DicePhase.OVER, winner = n.living[0].id) else n }
    /** The next round begins with whoever lost, if they are still in. */
    fun again(g: DiceGame): DiceGame { val l = g.loser ?: g.turn; return g.copy(step = g.step + 1, round = g.round + 1, turn = if ((g.at(l)?.lives ?: 0) > 0) l else g.after(l), phase = DicePhase.ROLL, claim = null, before = null, by = null, loser = null, dice = 0, line = "", seen = false) }

    /** One of them does what is theirs to do. */
    fun move(g: DiceGame): DiceGame { if (g.turn == ME) return g; val me = g.turn; val b = bold(me)
        if (g.phase == DicePhase.JUDGE) { val r = rnd(g); return judge(g, r.nextFloat() >= doubt(g, b)) }
        if (g.phase != DicePhase.ROLL) return g
        val n = shake(g); val r = Random(g.seed * 17 + n.step * 104729L); val truth = rank(n.dice) > rank(g.claim)
        val claim = if (truth && r.nextFloat() > 0.1f + b * 0.08f) n.dice else higher(if (truth) n.dice else g.claim).let { if (it.isEmpty()) n.dice else it[minOf(it.lastIndex, (r.nextFloat() * r.nextFloat() * (4 + b * 2)).toInt())] }
        val lied = claim != n.dice; val sign = r.nextFloat() < if (lied) 0.6f else 0.15f
        return say(n, claim, (if (sign) "*${habit(me)}* " else "") + quip(claim, r), sign) }
    /** How much somebody doubts what was just said: was it hard to beat, is it a lot, did a hand twitch? */
    fun doubt(g: DiceGame, bold: Float): Float { val c = g.claim ?: return 0f; if (c == MAX) return 0.55f + bold * 0.15f
        return ((1 - beats(g.before)) * 0.45f + (1 - beats(c)) * 0.35f - 0.12f + bold * 0.08f + if (g.sign) 0.12f else 0f).coerceIn(0f, 0.9f) }
    private fun quip(v: Int, r: Random): String { val s = said(v); return (if (v == MAX) listOf(tr("Mäxchen! Und jetzt?", "Mäxchen! What now?"), tr("Ihr dürft euch verneigen: Mäxchen.", "You may bow: Mäxchen.")) else listOf(tr("$s. Glaub es oder lass es.", "$s. Take it or leave it."), tr("Oh, schön. $s.", "Oh, lovely. $s."), "$s.", tr("$s, bei meiner Ehre.", "$s, on my honour."), tr("Sagen wir … $s.", "Let's say … $s."), tr("$s! Dein Becher.", "$s! Your cup."))).random(r).replaceFirstChar { it.uppercase() } }
    fun memory(g: DiceGame) = tr("Hat mit dem Spieler in der Taverne Mäxchen (Lügenwürfeln) gespielt. Gewonnen hat ${if (g.winner == ME) "der Spieler" else g.at(g.winner)?.name}.", "Played Mäxchen (liar's dice) with the player in the tavern. ${if (g.winner == ME) "The player" else g.at(g.winner)?.name} won.")
}
