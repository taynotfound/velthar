package app.velthar.game

import app.velthar.data.*

/**
 * "For an hour, I decide": what a note of hand (game/Owe.kt) with those words is worth, or a coin in the air. Whoever holds the note or wins the toss gives four orders, one after the other, and a candle burns down.
 * An order is a wish with a crown on: whoever gets it may strike it, that costs nothing, and then comes the next one.
 */
object Reign {
    /** One of the player's: what they do, and what they say to it. */
    class Order(private val de: String, private val en: String, val does: String, val saysDe: String, val saysEn: String) { val name get() = tr(de, en); internal val both get() = listOf(de, en) }
    /** One of theirs: what they say, what the player does then, and what becomes of it. */
    class Command(private val de: String, private val en: String, private val doesDe: String, private val doesEn: String, val then: String) { val says get() = tr(de, en); val does get() = tr(doesDe, doesEn) }
    const val ORDERS = 4
    val MINE = listOf(
        Order("Küss mich, aber ohne Hände", "Kiss me, but without your hands", "{N} verschränkt die Hände hinter dem Rücken, beugt sich vor und küsst den Spieler, und hält dabei nur knapp das Gleichgewicht", "Hände wären geschummelt. Ich weiß.", "Hands would be cheating. I know."),
        Order("Mach einen Knopf auf. Nur einen", "Undo one button. Only one", "{N} sieht den Spieler dabei an, öffnet ganz langsam genau einen Knopf oder eine Schnalle an der eigenen Kleidung und lässt die Finger auf der nächsten liegen", "Einen. So lautete der Befehl.", "One. That was the order."),
        Order("Setz dich auf meinen Schoß", "Come and sit in my lap", "{N} lässt sich viel Zeit mit dem Weg, setzt sich auf den Schoß des Spielers und rückt sich dort umständlich zurecht", "Beschwer dich nicht. Du wolltest es so.", "Don't complain. You asked for it."),
        Order("Flüstere mir ins Ohr, was du gerade willst", "Whisper in my ear what you want right now", "{N} beugt sich ans Ohr des Spielers, holt einmal Luft und sagt es in einem einzigen kurzen Satz; danach bleibt die Stirn an der Schläfe des Spielers liegen", "Und das bleibt unter uns.", "And that stays between us."),
        Order("Halt still, egal was ich tue", "Hold still, whatever I do", "{N} hält still, aber der Atem wird schneller, und ein Mundwinkel zuckt schon, bevor überhaupt etwas geschieht", "Ich bewege mich nicht. Ich beschwere mich nur.", "I'm not moving. I'm only complaining."),
        Order("Zieh mir die Schuhe aus", "Take off my shoes", "{N} geht vor dem Spieler auf ein Knie, zieht ihm einen Schuh nach dem anderen aus und lässt die Hand danach am Knöchel liegen", "Sonst noch etwas, Hoheit?", "Anything else, your highness?"),
        Order("Küss meine Hand wie am Hof", "Kiss my hand as they do at court", "{N} verbeugt sich formvollendet, führt die Hand des Spielers an den Mund, küsst erst die Knöchel und dann, ganz und gar nicht höfisch, die Innenseite des Handgelenks", "So macht man das. Jedenfalls bei mir.", "That's how it's done. By me, anyway."),
        Order("Sag etwas Nettes und mein es ernst", "Say something nice and mean it", "{N} macht den Mund auf, macht ihn wieder zu, wird ernst und sagt dem Spieler einen Satz, den {N} sonst für sich behält", "Lach jetzt bloß nicht.", "Don't you dare laugh."))
    val THEIRS = listOf(
        Command("Komm näher. Noch näher. Und da bleibst du.", "Come closer. Closer still. And there you stay.", "Ich rücke so nah heran, dass unsere Knie sich berühren, und bleibe dort", "I move so close that our knees touch, and stay there", "{N} sieht sich den Spieler in aller Ruhe an, vom Haaransatz bis zum Kinn, als wäre das allein schon der Befehl gewesen"),
        Command("Hände auf den Rücken. Die brauchst du jetzt nicht.", "Hands behind your back. You won't need them now.", "Ich lege die Hände auf den Rücken und halte still", "I put my hands behind my back and hold still", "{N} küsst den Spieler auf die Stirn, auf die Nase und auf den Mundwinkel und lässt den Mund mit Absicht aus"),
        Command("Zeig mir, was du an mir am liebsten ansiehst.", "Show me what you like looking at most.", "Ich sehe dich lange an und lege dir dann einen Finger auf die Lippen", "I look at you for a long time and then lay a finger on your lips", "{N} wollte gerade etwas Freches sagen und bringt es nicht mehr heraus; stattdessen küsst {N} den Finger"),
        Command("Zieh mir die Schuhe aus. Langsam.", "Take off my shoes. Slowly.", "Ich knie mich vor dich und ziehe dir die Schuhe aus, einen nach dem anderen", "I kneel down in front of you and take off your shoes, one after the other", "{N} lehnt sich zurück, genießt es schamlos und stupst den Spieler am Ende mit den Zehen an"),
        Command("Küss mich, als wäre ich ein Jahr fort gewesen.", "Kiss me as if I'd been gone for a year.", "Ich ziehe dich an mich und küsse dich, als wärst du ein Jahr fort gewesen", "I pull you to me and kiss you as if you'd been gone for a year", "{N} vergisst mitten im Kuss, wer hier eigentlich befiehlt, und braucht danach einen Augenblick, um wieder streng auszusehen"),
        Command("Einen Knopf. Deinen. Ich sehe zu.", "One button. Yours. I'm watching.", "Ich öffne den obersten Knopf an meinem Kragen und sehe dich dabei an", "I undo the top button of my collar, looking at you", "{N} sagt eine ganze Weile gar nichts und legt dann zwei Finger auf die Stelle, die der Kragen freigegeben hat"),
        Command("Mach die Augen zu und zähl bis fünf.", "Shut your eyes and count to five.", "Ich mache die Augen zu und zähle leise bis fünf", "I shut my eyes and quietly count to five", "{N} wartet bis vier und küsst den Spieler genau dann, sodass die Fünf nicht mehr zu hören ist"),
        Command("Gib mir deine Hände. Beide. Die gehören heute mir.", "Give me your hands. Both. They're mine tonight.", "Ich lege dir beide Hände hin, die Handflächen nach oben", "I lay both my hands in front of you, palms up", "{N} streicht mit den Daumen jede einzelne Linie nach und legt sich die Hände des Spielers dann um die eigene Taille"))
    private const val COIN_DE = "Wer gewinnt, bestimmt eine Stunde lang"; private const val COIN_EN = "Whoever wins decides for an hour"
    fun start() = tr("*Ich werfe eine Münze in die Luft.* $COIN_DE. Kopf für mich, Zahl für dich.", "*I toss a coin into the air.* $COIN_EN. Heads for me, tails for you.")
    private const val YIELD_DE = "Keine Münze. Heute bestimmst du"; private const val YIELD_EN = "No coin. Tonight you decide"
    private fun gave(t: String) = YIELD_DE in t || YIELD_EN in t
    // Theirs, on an evening when they are the one to ask.
    private const val OFFER_DE = "Wer gewinnt, gibt eine Stunde lang die Befehle"; private const val OFFER_EN = "Whoever wins gives the orders for an hour"
    fun offers(turns: List<ChatMessage>, p: Profile, c: Character, today: Long, n: String = "") = Hold.day(c, today) == 7 && "geführt werden" !in Embers.never(p.filters, c) && Candor.free(turns, p, c, n)
    fun offered(t: String) = t.contains(OFFER_DE, true) || t.contains(OFFER_EN, true)
    private fun asks() = tr("Kopf oder Zahl? $OFFER_DE", "Heads or tails? $OFFER_EN")
    fun offerNote(c: Character, book: Boolean = false) = c.name.callName().let { n -> " | $n SCHLÄGT EIN SPIEL VOR: Die Antwort BEGINNT damit, dass $n den Kuss unterbricht, eine Münze hervorholt und sie dem Spieler dicht vor die Augen hält. Dann sagt $n mit schmalen Augen und einem Lächeln, das nichts Gutes verspricht: „${asks()}.“ Mit diesen Worten von $n endet die Antwort; die Münze ist noch nicht geworfen. " + (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; der Satz steht in Anführungszeichen. Eine der drei Möglichkeiten für den Spieler wirft die Münze. " else "") }
    fun offer(text: String, n: String = "") = if (text.isBlank() || offered(text)) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) "${asks()}." else tr("„${asks()}“, sagt $n.", "“${asks()},” says $n."))
    fun replies() = listOf(tr("Münze werfen", "Toss the coin") to start(), tr("Bestimm du", "You decide") to tr("*Ich nehme dir die Münze aus der Hand und stecke sie ein.* $YIELD_DE.", "*I take the coin out of your hand and pocket it.* $YIELD_EN."),
        tr("Heute befiehlt niemand", "No orders tonight") to tr("*Ich schließe deine Finger um die Münze und behalte deine Hand gleich in meiner.* Heute befiehlt hier niemand.", "*I close your fingers over the coin and keep your hand in mine.* Nobody gives orders tonight."))
    /** After an answer: "when TAB +|- TAB orders", one entry for each hour; + where the player decided. */
    fun kept(c: Character, p: Profile, turns: List<ChatMessage>): List<String> { if (!Spot.may(p, c)) return c.ruled; val s = state(turns, p.filters.safeword, own(p, c))?.takeIf { it.fresh && it.given > 0 } ?: return c.ruled
        return (c.ruled.filterNot { it.startsWith("${s.since}\t") } + "${s.since}\t${if (s.mine) "+" else "-"}\t${(if (s.mine) s.done else s.done.take(s.given)).joinToString(",") { if (it >= OWN) "-1" else "$it" }}").takeLast(40) }
    /** Who decided, and the orders by number; -1 is one in the player's own words. */
    fun ruled(l: List<String>): List<Pair<Boolean, List<Int>>> = l.mapNotNull { x -> x.split('\t').takeIf { it.size == 3 }?.let { r -> (r[1] == "+") to r[2].split(',').mapNotNull { it.toIntOrNull() }.filter { it in -1 until (if (r[1] == "+") MINE else THEIRS).size } } }
    /** One order of that hour to remember it by. */
    fun best(h: Pair<Boolean, List<Int>>): String = h.second.lastOrNull { it >= 0 }?.let { if (h.first) MINE[it].name else THEIRS[it].says.trimEnd('.') } ?: ""
    private fun tossed(t: String) = COIN_DE in t || COIN_EN in t
    /** How the coin fell; the same however often the answer is fetched anew. */
    fun heads(at: Long) = Math.floorMod((at xor (at ushr 7) xor (at ushr 13)) * 2_654_435_761L ushr 9, 2L) == 0L
    private const val ORDER_DE = "Mein Befehl"; private const val ORDER_EN = "My order"
    private const val AYE_DE = "Zu Befehl"; private const val AYE_EN = "At your command"
    private const val NO_DE = "Den streichen wir. Der nächste, bitte"; private const val NO_EN = "We'll strike that one. Next, please"
    private const val OVER_DE = "Die Stunde ist um"; private const val OVER_EN = "The hour is over"
    fun order(i: Int) = "${free()}${MINE[i].name}."
    /** The beginning of an order in the player's own words. */
    fun free() = tr("*Ich zeige auf dich.* $ORDER_DE: ", "*I point at you.* $ORDER_EN: ")
    fun aye(i: Int) = tr("*${THEIRS[i].does}.* $AYE_DE.", "*${THEIRS[i].does}.* $AYE_EN.")
    fun strike() = tr("*Ich schüttle lachend den Kopf.* $NO_DE.", "*I shake my head, laughing.* $NO_EN.")
    fun ends() = listOf(tr("Bleib genau so", "Stay just like that") to tr("*Ich ziehe dich an mich, obwohl die Kerze aus ist.* Das hier hat niemand befohlen.", "*I pull you close, though the candle is out.* Nobody ordered this."),
        tr("Was war das für ein Befehl?", "What kind of order was that?") to tr("*Ich lehne die Stirn an deine.* Gib es zu: Einen davon hast du dir vorher überlegt.", "*I lean my forehead against yours.* Admit it: you had one of those planned."))
    /** "For an hour, you decide" in Owe.DEBTS and "for an hour, I decide" in Owe.FAVOURS; both lists only grow at the end. */
    private const val HOUR = 3; private const val RULE = 3
    private fun ordered(t: String): Int? = listOf("$ORDER_DE: ", "$ORDER_EN: ").firstOrNull { it in t }?.let { k -> t.substringAfter(k).let { r -> MINE.indexOfFirst { o -> o.both.any(r::startsWith) } } }
    private fun obeyed(t: String) = "$AYE_DE." in t || "$AYE_EN." in t
    private fun struck(t: String) = NO_DE in t || NO_EN in t
    fun part(t: String) = ordered(t) != null || obeyed(t) || struck(t) || tossed(t) || gave(t)

    // In the player's own words, both ways. Theirs come every other time, so that they do turn up and are still a surprise.
    private const val OWN = 100; const val MOST = 12; const val LONG = 80
    /** With one more; null if it may not be there. */
    fun with(own: List<String>, text: String): List<String>? { val t = text.replace(Regex("[*\"„“”»«\\s]+"), " ").trim().take(LONG).trim(); return if (t.length < 3 || !Embers.directed(null, t).first) null else (own.filterNot { it.equals(t, true) } + t).takeLast(MOST) }
    /** What of it holds with [c]: whatever one of the two rules out isn't ordered. [p] already through [Grown.cast]. */
    fun own(p: Profile, c: Character): OwnOrders { val never = Embers.never(p.filters, c); val ok = { l: List<String> -> l.filter { s -> !Grown.youngWords(s) && never.none { s.contains(it, true) } } }; return p.filters.orders.let { OwnOrders(ok(it.mine), ok(it.theirs), NOT.filterValues { w -> w in never }.keys) } }
    /** Which orders are nothing for somebody who never wants that: < theirs, > the player's, by number. */
    private val NOT = mapOf("<1" to "Fesselspiele", "<5" to "langsames Ausziehen", ">1" to "langsames Ausziehen", ">3" to "Flüstern")
    enum class At { MINE, THEIRS, END }
    /** [given]: orders so far; [last]: the one just carried out, -1 for the player's own words; [next]: what they are ordering now; [struck]: the player would not; [coin]: it began with a toss. */
    class State(val at: At, val mine: Boolean, val given: Int, val last: Int?, val next: Int?, val struck: Boolean, val fresh: Boolean, val since: Long, val done: List<Int>, val coin: Boolean = false, private val own: OwnOrders = OwnOrders()) { val left get() = ORDERS - given
        private fun mine(i: Int) = own.theirs.getOrNull(i - OWN)
        /** What they say when they order it, what the player does then, and what becomes of it. */
        fun says(i: Int) = mine(i)?.let { if (it.last() in ".!?…") it else "$it." } ?: THEIRS[i % THEIRS.size].says
        fun aye(i: Int) = if (mine(i) == null) Reign.aye(i % THEIRS.size) else tr("*Ich tue genau, was du verlangst.* $AYE_DE.", "*I do exactly what you ask.* $AYE_EN.")
        internal fun then(i: Int) = mine(i)?.let { "{N} sieht genau zu, wie der Spieler tut, was {N} verlangt hat (»$it«), verliert dabei für einen Augenblick die strenge Miene und belohnt es mit einem langen Kuss" } ?: THEIRS[i % THEIRS.size].then
        /** The player's own orders that haven't been given yet, as they were written. */
        val ownOrders get() = own.mine
        internal fun fits(i: Int) = ">$i" !in own.no }
    private fun pick(since: Long, not: List<Int>, own: OwnOrders): Int { val l = own.theirs.indices.map { it + OWN }.filter { it !in not }.takeIf { not.size % 2 == 1 && it.isNotEmpty() } ?: THEIRS.indices.filter { it !in not && "<$it" !in own.no }; return l[Math.floorMod((since * 31 + not.size * 7_919L).let { it xor (it ushr 11) xor (it shl 7) }, l.size.toLong()).toInt()] }
    fun state(all: List<ChatMessage>, safeword: String = "", own: OwnOrders = OwnOrders()): State? { var s: State? = null; var idle = 0; var asked = emptyList<Int>()
        for (m in Embers.sitting(all).filter { it.role == "user" }) { val t = m.text; val o = s; val n = (o?.given ?: 0) + 1
            if (app.velthar.ai.Prompts.signal(t, safeword) > 1 || Hold.part(t) || Trace.part(t) || Candor.part(t) || Blind.part(t) || Tumble.part(t) || Waltz.part(t)) { s = null; continue }
            val coin = tossed(t); when { Owe.calls(t) == RULE || coin && heads(m.time) -> { idle = 0; s = State(At.MINE, true, 0, null, null, false, true, m.time, emptyList(), coin, own) }
                Owe.keeps(t) == HOUR || coin || gave(t) -> { idle = 0; asked = listOf(pick(m.time, emptyList(), own)); s = State(At.THEIRS, false, 0, null, asked.last(), false, true, m.time, asked, coin, own) }
                o == null -> {}
                o.at == At.MINE && ordered(t) != null -> { idle = 0; val i = ordered(t)!!; s = State(if (n == ORDERS) At.END else At.MINE, true, n, i, null, false, true, o.since, o.done + i, own = own) }
                o.at == At.THEIRS && (obeyed(t) || struck(t) || Agreed.no(t)) -> { idle = 0; val was = o.next; val end = n == ORDERS; if (!end) asked = asked + pick(o.since, asked, own); s = State(if (end) At.END else At.THEIRS, false, n, was, if (end) null else asked.last(), !obeyed(t), true, o.since, asked, own = own) }
                else -> { idle++; s = if (idle > 2 || o.at == At.END) null else State(o.at, o.mine, o.given, o.last, o.next, false, false, o.since, o.done, own = own) } } }
        return s }
    /** The orders not given yet, in an order of their own for every evening. */
    fun choices(s: State) = MINE.indices.filter { it !in s.done && s.fits(it) }.shuffled(kotlin.random.Random(s.since))
    /** The sentence it hangs on must be there: the next order, or that the hour is over. [n]: whose words, where a tale is told. */
    fun shown(text: String, turns: List<ChatMessage>, p: Profile, c: Character, n: String = ""): String { val s = (if (Spot.may(p, c)) state(turns, p.filters.safeword, own(p, c)) else null)?.takeIf { it.fresh } ?: return text; if (text.isBlank()) return text
        val must = s.next?.let { s.says(it) } ?: if (s.at == At.END) tr("$OVER_DE.", "$OVER_EN.") else return text
        fun bare(x: String) = x.lowercase().filter { it.isLetter() }
        return if (bare(must).take(24) in bare(text)) text else text.trimEnd() + "\n\n" + (if (n.isEmpty()) must else tr("„${must.trimEnd('.')}“, sagt $n.", "“${must.trimEnd('.')},” says $n.")) }
    private val STRUCK_DE = listOf("Gestrichen. Ich habe noch bessere.", "Gut so. Dann eben etwas anderes.", "Abgelehnt? Ich notiere mir das. Weiter."); private val STRUCK_EN = listOf("Struck. I've got better ones.", "Fair enough. Something else, then.", "Refused? I'm making a note of that. Next.")
    fun note(turns: List<ChatMessage>, p: Profile, c: Character, book: Boolean = false): String { if (!Spot.may(p, c) || turns.lastOrNull()?.role != "user") return ""; val n = c.name.callName(); val s = state(turns, p.filters.safeword, own(p, c))?.takeIf { it.fresh } ?: return ""; if (s.mine && s.given == 0 && !s.coin) return ""   // Owe tells how it begins
        fun says(de: String, en: String) = "„${tr(de, en)}“"
        val order = s.next?.let { "Dann gibt $n den ${if (s.given == 0) "ersten" else "nächsten"} Befehl, wörtlich: „${s.says(it)}“ Damit ENDET die Antwort; ob der Spieler gehorcht, entscheidet er selbst. " } ?: ""
        val over = "Damit war das der letzte Befehl. $n bläst die Kerze aus und sagt: ${says("$OVER_DE. Schade eigentlich.", "$OVER_EN. What a pity.")} Keiner von beiden rückt weg. "
        return " | EINE STUNDE BEFEHLE: " + when {
            s.mine && s.given == 0 -> "Der Spieler hat eine Münze geworfen, Kopf für den SPIELER, Zahl für $n. Die Antwort BEGINNT damit, dass $n die Münze aus der Luft fängt, sie sich auf den Handrücken klatscht, vorsichtig darunterschaut und das Gesicht verzieht: ${says("Kopf. Natürlich.", "Heads. Of course.")} Dann zündet $n eine Kerze an, stellt sie zwischen euch und sagt: ${says("Eine Stunde, dein Wort gilt. Was soll ich als Erstes tun?", "One hour, your word is law. What do I do first?")} "
            s.given == 0 && s.coin -> "Der Spieler hat eine Münze geworfen, Kopf für den SPIELER, Zahl für $n. Die Antwort BEGINNT damit, dass $n die Münze aus der Luft fängt, sie sich auf den Handrücken klatscht, darunterschaut und sehr langsam zu lächeln beginnt: ${says("Zahl. Oh, das wird schön.", "Tails. Oh, this will be lovely.")} Dann zündet $n eine Kerze an und stellt sie zwischen euch. $order"
            s.mine -> (if (s.last == -1) "Der SPIELER bestimmt und gibt $n einen eigenen Befehl; er steht in seiner Nachricht hinter »${tr(ORDER_DE, ORDER_EN)}«. Die Antwort BEGINNT damit, dass $n genau das tut, auf die eigene Art und mit einem frechen Kommentar. Geht $n der Befehl zu weit, sagt $n das offen und bietet lachend etwas anderes an, das $n gern tut. "
                else MINE[s.last!!].let { o -> "Der SPIELER bestimmt und befiehlt $n: »${o.name}«. Die Antwort BEGINNT damit, dass $n gehorcht: ${o.does}. Dazu sagt $n: ${says(o.saysDe, o.saysEn)} " }) + if (s.at == At.END) over else "Danach wartet $n auf den nächsten Befehl. "
            s.given == 0 && gave(turns.last().text) -> "Der Spieler hat die Münze eingesteckt und überlässt $n freiwillig eine Stunde lang das Kommando. Die Antwort BEGINNT damit, dass $n die Brauen hebt und leise pfeift: ${says("Freiwillig? Das merke ich mir.", "Of your own free will? I'll remember that.")} Dann zündet $n eine Kerze an und stellt sie zwischen euch. $order"
            s.given == 0 -> "Der Spieler hat verloren, und $n darf eine Stunde lang bestimmen. Die Antwort BEGINNT damit, dass $n den Zettel des Spielers zerreißt, eine Kerze anzündet und zwischen euch stellt. $order"
            s.struck -> "Der Spieler hat Nein gesagt zu »${s.says(s.last!!)}« Das gilt sofort: Dieser Befehl ist vom Tisch, $n tut nichts davon und holt es auch nicht auf anderem Weg nach. Die Antwort BEGINNT damit, dass $n lachend beide Hände hebt, ein kleines Stück zurückrückt und sagt: ${says(STRUCK_DE[s.given % 3], STRUCK_EN[s.given % 3])} Bis zum nächsten Satz fasst $n den Spieler nicht an. " + if (s.at == At.END) over else order
            else -> "$n bestimmt, und der Spieler hat gehorcht. Die Antwort BEGINNT mit dem, was $n daraus macht: ${s.then(s.last!!)}. " + if (s.at == At.END) over else order }.replace("{N}", n) +
            (if (book) "Erzählt wird das wie jede andere Seite des Abenteuers; was $n sagt, steht in Anführungszeichen. Niemand platzt herein. " else "") }
}
