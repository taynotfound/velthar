package app.velthar.game

import app.velthar.data.*
import kotlin.random.Random

/**
 * Strip poker for adults, five cards each, one exchange. All of it is told in words: whoever loses a round takes something off, and
 * how they do that depends on how easily they blush. Everybody may stop at any time, and nobody is asked why.
 */
object Strip {
    const val ME = "me"; const val MOST = 3; const val COINS = 4; const val WINNER = 8
    /** What everybody wears, from the outside in; the last thing is the end of the game. */
    val LAYERS get() = listOf(tr("Mantel", "coat"), tr("Stiefel", "boots"), tr("Gürtel", "belt"), tr("Hemd", "shirt"), tr("Hose", "trousers"), tr("letzter Rest Würde", "last shred of dignity"))
    private const val RANKS = "23456789TJQKA"; private const val SUITS = "♠♥♦♣"
    fun card(c: Int) = (if (RANKS[c / 4] == 'T') "10" else RANKS[c / 4].toString().let { if (Lang.en) it else when (it) { "J" -> "B"; "Q" -> "D"; else -> it } }) + SUITS[c % 4]
    fun red(c: Int) = c % 4 in 1..2

    /** Higher is better: the kind of hand first, then the cards that count. */
    fun worth(h: List<Int>): Int { val r = h.map { it / 4 }.sortedDescending(); val g = r.groupBy { it }.map { (k, v) -> v.size to k }.sortedWith(compareByDescending<Pair<Int, Int>> { it.first }.thenByDescending { it.second })
        val flush = h.map { it % 4 }.distinct().size == 1; val wheel = r == listOf(12, 3, 2, 1, 0); val run = r.distinct().size == 5 && (r[0] - r[4] == 4 || wheel)
        val kind = when { run && flush -> 8; g[0].first == 4 -> 7; g[0].first == 3 && g[1].first == 2 -> 6; flush -> 5; run -> 4; g[0].first == 3 -> 3; g[0].first == 2 && g[1].first == 2 -> 2; g[0].first == 2 -> 1; else -> 0 }
        return (if (wheel) listOf(3, 2, 1, 0, 0) else g.flatMap { (n, k) -> List(n) { k } }).fold(kind) { a, k -> a * 13 + k } }
    fun hand(h: List<Int>) = when (worth(h) / 371_293) { 8 -> tr("Straight Flush", "a straight flush"); 7 -> tr("Vierling", "four of a kind"); 6 -> tr("Full House", "a full house"); 5 -> tr("Flush", "a flush"); 4 -> tr("Straße", "a straight"); 3 -> tr("Drilling", "three of a kind"); 2 -> tr("zwei Paare", "two pairs"); 1 -> tr("ein Paar", "a pair"); else -> tr("nur eine hohe Karte", "just a high card") }

    private fun rnd(g: StripGame, salt: Int) = Random(g.seed * 31 + g.round * 7919L + salt)
    fun start(seats: List<StripSeat>, seed: Long) = deal(StripGame(seats.map { it.copy(on = LAYERS.size) }, seed = seed))
    private fun deal(g: StripGame): StripGame { val d = (0..51).shuffled(rnd(g, 1)); return g.copy(hands = g.seats.mapIndexed { i, s -> s.id to d.subList(i * 5, i * 5 + 5).sortedDescending() }.toMap(), deck = d.drop(g.seats.size * 5), phase = StripPhase.SWAP, loser = null, line = "") }
    /** Whom the phone plays for: keeps what belongs together, and the highest one otherwise. */
    fun keeps(h: List<Int>): List<Int> { if (worth(h) / 371_293 >= 4) return h; val pairs = h.filter { c -> h.count { it / 4 == c / 4 } > 1 }; return pairs.ifEmpty { h.groupBy { it % 4 }.values.firstOrNull { it.size == 4 } ?: h.sortedDescending().take(2) } }
    /** The player puts [away] up to three cards; the others swap too, everybody shows, and the worst hand loses something. */
    fun swap(g: StripGame, away: Set<Int>): StripGame { if (g.phase != StripPhase.SWAP || away.size > 3) return g; var deck = g.deck
        val hands = g.seats.associate { s -> val h = g.hands.getValue(s.id); val keep = if (s.id == ME) h.filter { it !in away } else keeps(h); val new = deck.take(5 - keep.size); deck = deck.drop(new.size); s.id to (keep + new).sortedDescending() }
        val worst = g.seats.minBy { worth(hands.getValue(it.id)) }; val on = worst.on - 1; val item = LAYERS[LAYERS.size - worst.on]
        val seats = g.seats.map { if (it.id == worst.id) it.copy(on = on) else it }
        return g.copy(seats = seats, hands = hands, deck = deck, loser = worst.id, item = item, phase = if (on == 0) StripPhase.OVER else StripPhase.SHOWN, line = takesOff(worst, on, item, rnd(g, 2))) }
    fun again(g: StripGame) = if (g.phase == StripPhase.SHOWN) deal(g.copy(round = g.round + 1)) else g
    /** Who has the most on; at the end that is who wins. */
    fun winner(g: StripGame) = if (g.phase == StripPhase.OVER) g.seats.filter { it.id != g.loser }.maxWith(compareBy<StripSeat> { it.on }.thenBy { worth(g.hands.getValue(it.id)) }) else null
    /** Somebody very bashful gets up before the last things go: that is their right, and the game ends friendly. */
    fun leaves(g: StripGame): StripSeat? = if (g.phase != StripPhase.SHOWN) null else g.seats.firstOrNull { it.id == g.loser && it.id != ME && it.shame >= 65 && it.on <= 2 }

    private fun takesOff(s: StripSeat, on: Int, item: String, r: Random): String = if (s.id == ME) (if (on == 0) listOf(tr("Alle Augen auf dir. Du verbeugst dich. Applaus.", "All eyes on you. You take a bow. Applause."), tr("Das war's. Irgendwer reicht dir taktvoll ein Tablett.", "That was it. Somebody tactfully hands you a tray."))
        else listOf(tr("Du legst ab: $item. Mit so viel Würde, wie dabei möglich ist.", "Off comes: your $item. With as much dignity as possible."), tr("Weg damit: $item. Jemand pfeift. Es war der Teekessel. Vermutlich.", "Off with it: your $item. Somebody whistles. It was the kettle. Probably."), tr("Im hohen Bogen über die Stuhllehne: $item. Getroffen: die Katze. Sie ist beleidigt.", "Your $item flies over the chair and hits the cat. The cat is offended."))).random(r)
        else (when {
            on == 0 && s.shame < 35 -> listOf(tr("*lässt alles fallen, was noch übrig war, und mischt in aller Ruhe weiter* Was? Es zieht hier nicht.", "*drops everything that was left and calmly keeps shuffling* What? There's no draught."), tr("*verbeugt sich, trägt nur noch ein Grinsen* Noch jemand ein Getränk?", "*takes a bow, wearing nothing but a grin* Anybody want a drink?"))
            on == 0 -> listOf(tr("*verschwindet mit hochrotem Kopf hinter dem Tischtuch* Niemand sieht her. NIEMAND.", "*disappears behind the tablecloth, bright red* Nobody look. NOBODY."), tr("*hält sich zwei Spielkarten vor und merkt, dass zwei nicht reichen*", "*holds up two playing cards and realises that two are not enough*"))
            s.shame < 20 -> listOf(tr("*$item ist weg, bevor jemand „verloren“ sagen kann* Hoppla.", "*the $item is gone before anybody can say “lost”* Oops."), tr("*zieht es in die Länge, viel zu sehr, und wirft es dir zu: $item* Festhalten.", "*draws it out, far too much, and throws you the $item* Hold this."))
            s.shame < 45 -> listOf(tr("*zuckt mit den Schultern, legt ab: $item* Mir war sowieso warm.", "*shrugs, off comes the $item* I was warm anyway."), tr("*faltet es ordentlich zusammen: $item* Ich verliere mit Stil.", "*folds it neatly: the $item* I lose with style."))
            s.shame < 70 -> listOf(tr("*wird rot, sieht zur Decke, legt ab: $item* Hübsche Balken habt ihr hier.", "*blushes, looks at the ceiling, off comes the $item* Lovely beams you have here."), tr("*räuspert sich dreimal* $item. Na schön. Weiter. Karten. Los.", "*clears their throat three times* The $item. Fine. Go on. Cards. Now."))
            else -> listOf(tr("*braucht eine halbe Ewigkeit: $item* Dreht euch um! … Danke.", "*takes half an eternity: the $item* Turn around! … Thank you."), tr("*die Ohren glühen so, dass man die Kerze löschen könnte* $item. Ich hasse Karten.", "*ears glowing so brightly you could blow out the candle* The $item. I hate cards.")) }).random(r)
    fun state(s: StripSeat) = if (s.on <= 0) tr("nur noch ein Grinsen", "only a grin") else tr("noch ${s.on} Teile", "${s.on} left on")
    fun detail(g: StripGame): String { val w = winner(g); val l = g.seats.firstOrNull { it.id == g.loser }; fun n(s: StripSeat?) = if (s?.id == ME) "Der Spieler" else s?.name ?: "Jemand"
        return if (w != null && !g.friendly) "${n(l)} hat dabei alles verloren, ${n(w)} hatte am Ende noch ${w.on} Teile an." else "${n(l)} ist rechtzeitig ausgestiegen, und alle fanden das in Ordnung." }
}
