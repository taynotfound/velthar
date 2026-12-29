package app.velthar.game

import app.velthar.data.*
import kotlin.random.Random

/** Every round you played together. They keep count, tease you with it, and ask for another one when they feel like it. */
object Rounds {
    private const val KEEP = 80; private const val DAY = 86_400_000L
    const val WOLF = "wolf"; const val DICE = "dice"; const val GAPS = "gaps"; const val TRUTHS = "truths"; const val GUESS = "guess"; const val STRIP = "strip"; const val BLUSH = "blush"
    fun name(game: String) = when (game) { WOLF -> tr("Werwolf", "Werewolf"); DICE -> "Mäxchen"; GAPS -> tr("Lückenbüßer", "Gap Fillers"); TRUTHS -> tr("Zwei Wahrheiten, eine Lüge", "Two truths and a lie"); GUESS -> tr("Zehn Gesichter", "Ten Faces"); STRIP -> tr("Strip-Poker", "Strip poker"); BLUSH -> tr("Nicht rot werden", "Don't blush"); else -> Boards.name(game) }
    fun emoji(game: String) = when (game) { WOLF -> "🐺"; DICE -> "🎲"; GAPS -> "🃏"; TRUTHS -> "🤥"; GUESS -> "🔎"; STRIP -> "♠️"; BLUSH -> "😳"; else -> Boards.emoji(game) }
    /** [won]: the player; [by]: who won, null for a draw. */
    fun kept(p: Profile, game: String, who: Collection<String>, by: String?, detail: String = "", now: Long = System.currentTimeMillis()) = p.copy(rounds = (p.rounds + PlayedRound(game, now, who.filter { id -> p.characters.any { it.id == id && !it.isPlayer } }, by, detail.take(160))).takeLast(KEEP))

    private fun ago(at: Long, now: Long) = when (val d = (now - at) / DAY) { 0L -> if (now - at < 3 * 3_600_000L) "gerade eben" else "heute"; 1L -> "gestern"; in 2..6 -> "vor $d Tagen"; in 7..13 -> "letzte Woche"; else -> "vor einer Weile" }
    private fun score(all: List<PlayedRound>, c: Character): Pair<Int, Int> = all.count { it.by == ME } to all.count { it.by == c.id }
    const val ME = "me"
    /** What they remember of it, for their prompt: the last round, the score and how they take it. */
    fun note(c: Character, p: Profile, now: Long = System.currentTimeMillis()): String { val all = p.rounds.filter { c.id in it.who }; val last = all.lastOrNull() ?: return ""; if (now - last.at > 30 * DAY) return ""
        val same = all.filter { it.game == last.game }; val (you, they) = score(same, c); val lost = last.by == ME; val won = last.by == c.id; fun t(k: String) = c.traits[k] ?: 0
        val takes = when { won && t("dominant") + t("extro") > 4 -> "gibt gern damit an"; won -> "freut sich still und lässt es höchstens beiläufig fallen"; lost && t("aggression") + t("impulsiv") > 4 -> "ist noch sauer darüber und will Revanche"; lost && t("stratege") > 3 -> "hat seitdem überlegt, wo der Fehler lag"; lost -> "nimmt es mit Humor und neckt den Spieler damit"; else -> "denkt gern daran zurück" }
        return "\nZUSAMMEN GESPIELT: ${ago(last.at, now)} ${name(last.game)}${if (last.who.size > 1) " in der Runde" else ""}; gewonnen hat ${when { lost -> "der Spieler"; won -> c.name.callName(); last.by == null -> "niemand"; else -> "jemand anderes" }}." +
            (if (last.detail.isNotEmpty()) " ${last.detail}" else "") + (if (same.size > 1) " Bisher ${same.size} Runden davon, Spieler $you, ${c.name.callName()} $they." else "") +
            (all.dropLast(1).map { it.game }.distinct().filter { it != last.game }.takeLast(3).takeIf { it.isNotEmpty() }?.let { l -> " Früher auch: ${l.joinToString { name(it) }}." } ?: "") +
            " ${c.name.callName()} $takes. Nur wenn es passt, und höchstens einmal im Gespräch, von selbst darauf kommen; nichts dazuerfinden." }

    /** What they feel like playing right now, or null: most of the time they don't. The same answer all day, so it is no slot machine. */
    fun wish(c: Character, p: Profile, day: Long, asleep: Boolean): String? { if (asleep || c.dead || c.kindOf == Kind.PET || c.affection < 5 || p.rounds.any { c.id in it.who && it.at / DAY == day }) return null
        val r = Random(day * 7919 + c.id.hashCode()); val mine = p.rounds.filter { c.id in it.who }; val sore = mine.lastOrNull()?.by == ME
        if (r.nextFloat() > 0.16f + (if (sore) 0.2f else 0f) + (c.traits["abenteuer"] ?: 0) * 0.012f + c.affection * 0.001f) return null
        if (sore && r.nextFloat() < 0.6f) return mine.last().game.takeIf { fits(it, c, p) }
        fun t(k: String) = c.traits[k] ?: 0
        val likes = buildList { add(DICE to 3 + t("impulsiv") + t("extro")); add(GAPS to 3 + t("extro") + t("abenteuer")); add("chess" to 1 + t("stratege") * 2); add("ludo" to 2 + t("impulsiv")); add("mill" to 1 + t("stratege")); add(TRUTHS to 2 + t("intuitiv") + t("liebevoll")); add(WOLF to 1 + t("extro") + t("stratege")); add(BLUSH to 2 + (100 - Shame.of(c)) / 12); add(STRIP to 1 + (100 - Shame.of(c)) / 12) }
            .filter { (g, w) -> w > 0 && fits(g, c, p) }; if (likes.isEmpty()) return null
        var n = r.nextInt(likes.sumOf { it.second }); return likes.first { n -= it.second; n < 0 }.first }
    /** Games for adults only come up between adults who like each other well enough, and never from somebody who would rather sink into the ground. */
    fun fits(game: String, c: Character, p: Profile) = when (game) { STRIP -> hot(p, c) && c.affection >= 25 && Shame.of(c) < 70; BLUSH -> hot(p, c) && c.affection >= 15; else -> true }
    /** May the two of them play what is for adults? */
    fun hot(p: Profile, c: Character) = Grown.up(p) && p.filters.fsk >= 18 && Grown.cast(p, listOf(c)).filters.romance >= 2 && c.kindOf != Kind.PET && !c.dead
    fun asks(c: Character, game: String, day: Long): String { val n = name(game); val shy = Shame.of(c); val r = Random(day + c.id.hashCode() * 31L)
        return when { game == STRIP && shy < 30 -> listOf(tr("Ich habe Karten. Und eindeutig zu viel an.", "I have cards. And clearly too much on."), tr("$n? Ich verliere sogar absichtlich, wenn du nett fragst.", "$n? I'll even lose on purpose if you ask nicely."))
            game == STRIP -> listOf(tr("Also … nur falls dir langweilig ist … $n? Vergiss es. Nein, vergiss es nicht.", "So … only if you're bored … $n? Forget it. No, don't forget it."))
            game == BLUSH -> listOf(tr("Ich wette, ich kriege dich rot, bevor du mich kriegst.", "I bet I can make you blush before you get me."), tr("Sieh mich an und versuch, nicht rot zu werden.", "Look at me and try not to blush."))
            else -> listOf(tr("Mir ist nach $n. Dir auch?", "I feel like $n. You too?"), tr("Eine Runde $n? Der Verlierer holt die Getränke.", "A round of $n? The loser fetches the drinks."), tr("$n. Du, ich, jetzt.", "$n. You, me, now.")) }.random(r) }
}
