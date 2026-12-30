package app.velthar.game

import app.velthar.data.*
import kotlinx.serialization.Serializable
import kotlin.math.max

/**
 * The market hall (server/market.js): found things and one-of-a-kind GIFs, ten days each, for the ordinary coins. The server only knows the
 * highest bid of every lot. [square] makes the purse and the bag fit what it says, so a lost answer or a dead connection never costs anything:
 * while you lead, your bid lies aside; when you no longer lead it comes back by itself; what you won or did not sell is put into the bag.
 */
object Market {
    @Serializable data class Lot(val id: String, val kind: String = "item", val name: String = "", val note: String = "", val gif: Long = 0, val seller: String = "", val price: Int = 0, val next: Int = 0, val bids: Int = 0, val ends: Long = 0, val mine: Boolean = false, val leading: Boolean = false)
    @Serializable data class Mail(val id: String, val what: String = "", val lot: String = "", val coins: Int = 0, val kind: String = "item", val name: String = "", val gif: Long = 0)
    @Serializable data class Mine(val gifs: List<Long> = emptyList(), val selling: List<Lot> = emptyList(), val leading: List<Lot> = emptyList(), val mail: List<Mail> = emptyList())
    @Serializable data class Hall(val total: Int = 0, val page: Int = 0, val days: Int = 10, val items: List<Lot> = emptyList())
    class Squared(val p: Profile, val news: List<Mail>, val outbid: Int)

    fun square(p: Profile, m: Mine, note: String): Squared { val b = p.market; var coins = p.coins; var bag = p.bag; var notes = p.itemNotes; val held = b.held.toMutableMap(); val out = b.out.toMutableMap(); val fresh = m.mail.filter { it.id !in b.taken }
        for (x in m.selling) if (x.id !in out) { out[x.id] = x.name; if (x.kind == "item") { bag = bag - x.name; notes = notes - x.name } }
        for (x in fresh) when (x.what) { "won" -> { coins += (held.remove(x.lot) ?: 0) - x.coins; if (x.kind == "item") { bag = bag + x.name; notes = notes + (x.name to note) } }
            "sold" -> { coins += x.coins; if (x.kind == "item" && x.lot !in out) bag = bag - x.name; out.remove(x.lot) }
            "back" -> { if (x.kind == "item" && x.lot in out) bag = bag + x.name; out.remove(x.lot) } }
        for (x in m.leading) { coins -= x.price - (held[x.id] ?: 0); held[x.id] = x.price }
        val lead = m.leading.map { it.id }.toSet(); val gone = held.filterKeys { it !in lead }; coins += gone.values.sum(); gone.keys.forEach { held.remove(it) }
        val on = m.selling.map { it.id }.toSet(); out.keys.retainAll(on)
        return Squared(p.copy(coins = max(0, coins), inventory = if (bag == p.bag) p.inventory else bag, itemNotes = notes, market = b.copy(held = held, out = out, gifs = m.gifs, taken = (b.taken + fresh.map { it.id }).takeLast(300))), fresh, gone.values.sum()) }
    /** What a stand may ask to begin with. */
    fun starts(item: String): List<Int> { val v = Shop.price(item); return listOf(max(1, v / 2), v, v * 2, v * 5) }
    fun bids(l: Lot, coins: Int): List<Int> { val can = coins + if (l.leading) l.price else 0; return listOf(l.next, l.next + max(1, l.next / 10), l.next + max(2, l.next / 4), l.next * 2).distinct().filter { it <= can } }
    fun left(ends: Long, now: Long): String { val m = (ends - now) / 60_000; return when { m <= 0 -> tr("endet gerade", "ending now"); m < 60 -> tr("noch $m Min.", "$m min left"); m < 2880 -> tr("noch ${m / 60} Std.", "${m / 60} h left"); else -> tr("noch ${m / 1440} Tage", "${m / 1440} days left") } }
}
