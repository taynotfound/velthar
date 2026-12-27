package app.velthar.game

import app.velthar.data.Profile

/** What traders ask for their goods. The same thing costs the same everywhere; what has a rune mark (✦) costs more. */
object Shop {
    fun price(item: String): Int { val h = Math.floorMod(item.hashCode() * 31 + 7, 1000); return if ('✦' in item) 30 + h % 5 * 5 else 5 + h % 4 * 5 }

    /** [item] moves into the bag for its price; null when the purse is too light or it is already there. */
    fun buy(p: Profile, item: String, note: String): Profile? { val cost = price(item); return if (item in p.bag || p.coins < cost) null else p.copy(coins = p.coins - cost, inventory = p.bag + item, itemNotes = p.itemNotes + (item to note)) }
}
