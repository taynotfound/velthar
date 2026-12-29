package app.velthar.game

import app.velthar.data.*
import kotlin.random.Random

/**
 * Lückenbüßer: a sentence with a gap, a hand of cards, and one of the table decides which of them fills it best. Everybody has a
 * sense of humour of their own, so it pays to know who is judging. Name, rules and every card are Velthar's own. All of it
 * happens on the phone; friends in the same room can play along by passing it round.
 */
object Gaps {
    const val ME = "me"; const val HAND = 6; const val LEAST = 4; const val MOST = 6; const val GOAL = 4; const val COINS = 5; const val WINNER = 12
    /** [level]: 0 for everybody, 1 from twelve, 2 for adults. [kind]: what sort of joke, one of [KINDS]. */
    class Card(val level: Int, val kind: Char, private val de: String, private val en: String) { val text get() = tr(de, en) }
    /** absurd, petty, cute, gross, dark, saucy */
    const val KINDS = "APCGDS"
    private fun cards(t: String) = t.trimIndent().lines().filter { it.isNotBlank() }.map { l -> l.split('|').let { Card(it[0][0].digitToInt(), it[0].getOrElse(1) { 'A' }, it[1], it[2]) } }

    val GAPS: List<Card> = cards("""
        0|Was hat der Bürgermeister unter seinem Hut versteckt? ____.|What is the mayor hiding under his hat? ____.
        0|Neu auf der Speisekarte der Taverne: ____.|New on the tavern's menu: ____.
        0|Die Prophezeiung war eindeutig: Am Ende wartet ____.|The prophecy was clear: at the end awaits ____.
        0|Was quietscht da nachts im Keller? ____.|What squeaks in the cellar at night? ____.
        0|Der Drache wollte kein Gold. Er wollte nur eins: ____.|The dragon did not want gold. It wanted only one thing: ____.
        0|Das Geheimnis einer langen Freundschaft: ____.|The secret of a long friendship: ____.
        0|Platz drei beim Dorfwettbewerb: ____.|Third place in the village contest: ____.
        0|Was liegt ganz unten in Pims Tasche? ____.|What lies at the very bottom of Pim's pouch? ____.
        0|Der Zauberspruch ging schief. Seitdem folgt mir überallhin: ____.|The spell went wrong. Ever since, one thing follows me everywhere: ____.
        0|Mein Wappentier? ____.|The beast on my coat of arms? ____.
        0|Heute im Museum der unnötigen Dinge: ____.|Today at the museum of needless things: ____.
        0|Zum Geburtstag bekam ich schon wieder nur eins: ____.|Once more I got only one thing for my birthday: ____.
        0|Der Wetterbericht für morgen: heiter, gelegentlich ____.|Tomorrow's weather: sunny, with a chance of ____.
        0|Warum kommt die Postkutsche zu spät? ____.|Why is the mail coach late? ____.
        0|Das Einzige, was zwischen uns und dem Sieg steht: ____.|The only thing between us and victory: ____.
        0|Oma hatte recht. Gegen Schnupfen hilft nur eins: ____.|Grandma was right. Only one thing helps against a cold: ____.
        0|Der wahre Schatz am Ende der Reise: ____.|The real treasure at the end of the journey: ____.
        0|Jetzt neu auf dem Markt, zwei zum Preis von einem: ____.|New at the market, two for the price of one: ____.
        1|Auf meinem Grabstein steht nur: ____.|My gravestone simply says: ____.
        1|Der Henker hat ein Hobby: ____.|The hangman has a hobby: ____.
        1|Der Vampir trinkt kein Blut mehr. Er ist umgestiegen auf ____.|The vampire has given up blood. He switched to ____.
        1|Woran ist der letzte Held gescheitert? ____.|What brought down the last hero? ____.
        1|Der Priester räusperte sich: „Lasset uns gedenken: ____.“|The priest cleared his throat: “Let us remember: ____.”
        1|Mein Therapeut nennt es Verdrängung. Ich nenne es ____.|My therapist calls it denial. I call it ____.
        1|Die Hölle hat einen neuen Kreis. Dort wartet ____.|Hell has a new circle. In it awaits ____.
        1|Was die Wache wirklich in der Nachtschicht macht: ____.|What the watch really does on the night shift: ____.
        1|Zwei Königreiche, hundert Jahre Krieg, ein Grund: ____.|Two kingdoms, a hundred years of war, one reason: ____.
        1|Der Beipackzettel des Heiltranks warnt vor: ____.|Side effects of the healing potion include: ____.
        1|Mein größter Fehler in drei Worten oder mehr: ____.|My greatest mistake in three words or more: ____.
        1|Das Letzte, was das Orakel vor der Kündigung sah: ____.|The last thing the oracle saw before quitting: ____.
        2|Was macht den Hofnarren im Bett so gefragt? ____.|What makes the jester so popular in bed? ____.
        2|Unser erstes Mal war unvergesslich wegen einer Sache: ____.|Our first time was unforgettable because of one thing: ____.
        2|Unter der Rüstung trägt der Ritter nur eins: ____.|Under the armour the knight wears only one thing: ____.
        2|Safeword vergessen. Stattdessen gerufen: ____.|Forgot the safeword. Shouted this instead: ____.
        2|Im Hinterzimmer des Badehauses kostet am meisten: ____.|The most expensive thing in the back room of the bathhouse: ____.
        2|Der Liebestrank wirkte. Nur leider verliebte ich mich in ____.|The love potion worked. Sadly I fell for ____.
        2|Meine Beichte dauerte vier Stunden. Hauptthema: ____.|My confession took four hours. Main subject: ____.
        2|Das steht in keinem Eheratgeber: ____.|No marriage guide mentions it: ____.
        2|Wir haben das Bett kaputt gemacht. Schuld war ____.|We broke the bed. To blame: ____.
        2|Der Dämon verlangte keine Seele. Er verlangte ____.|The demon did not ask for a soul. It asked for ____.
    """)
    val CARDS: List<Card> = cards("""
        0A|ein Huhn mit sehr festen Überzeugungen|a chicken with very firm beliefs
        0A|der Mond, aber beleidigt|the moon, but offended
        0A|drei Zwerge in einem Mantel|three dwarves in one coat
        0A|eine Treppe, die nur nach unten geht|a staircase that only goes down
        0A|das Geräusch, das Käse macht, wenn niemand hinsieht|the sound cheese makes when nobody looks
        0A|eine Gans mit Diplomatenpass|a goose with a diplomatic passport
        0A|der linke Schuh von jemand anderem|somebody else's left shoe
        0A|eine Suppe, die zurückschaut|a soup that looks back
        0A|ein Schrank voller Dienstage|a cupboard full of Tuesdays
        0A|ein Pferd, das nur rückwärts zählt|a horse that only counts backwards
        0A|der unsichtbare Hund, den alle höflich grüßen|the invisible dog everybody politely greets
        0A|eine sprechende Tür ohne Haus|a talking door without a house
        0A|sieben Enten und ein Plan|seven ducks and a plan
        0A|ein Kronleuchter mit Lampenfieber|a chandelier with stage fright
        0A|ein Echo, das widerspricht|an echo that disagrees
        0A|Nebel, der Miete zahlt|fog that pays rent
        0A|ein sehr langsames Katapult|a very slow catapult
        0A|die falsche Hälfte einer Schatzkarte|the wrong half of a treasure map
        0A|ein Kürbis mit Führungsqualitäten|a pumpkin with leadership qualities
        0A|ein Zauberstab, der nur Radieschen kann|a wand that only does radishes
        0P|ein Formular, das ein anderes Formular verlangt|a form that asks for another form
        0P|die Warteschlange vor der Warteschlange|the queue in front of the queue
        0P|passiv-aggressive Zettel am Brunnen|passive-aggressive notes on the well
        0P|eine Steuer auf Seufzen|a tax on sighing
        0P|jemand, der „eigentlich“ sagt|somebody who says “actually”
        0P|eine Besprechung über die nächste Besprechung|a meeting about the next meeting
        0P|der Schlüssel, der gestern noch hier lag|the key that was right here yesterday
        0P|eine Entschuldigung in dreifacher Ausfertigung|an apology in triplicate
        0P|zu enge Socken|socks that are too tight
        0P|ein halber Löffel Senf, ordentlich beschriftet|half a spoon of mustard, properly labelled
        0P|der Nachbar mit dem Horn|the neighbour with the horn
        0P|ein Stempel, der „Nein“ sagt|a stamp that says “no”
        0P|Kleingeld, sehr viel Kleingeld|small change, a great deal of it
        0P|die Hausordnung, laut vorgelesen|the house rules, read aloud
        0P|ein Stuhl, der wackelt, aber nur bei mir|a chair that wobbles, but only for me
        0P|die Mittagspause des Schicksals|destiny's lunch break
        0C|ein Igel mit einem winzigen Schal|a hedgehog in a tiny scarf
        0C|eine Umarmung, die zwei Sekunden zu lang dauert|a hug that lasts two seconds too long
        0C|warmes Brot und jemand, der teilt|warm bread and somebody who shares
        0C|ein Drachenbaby mit Schluckauf|a baby dragon with hiccups
        0C|der Ork, der heimlich Socken strickt|the orc who secretly knits socks
        0C|ein Welpe in Ritterrüstung|a puppy in armour
        0C|Omas Blick, wenn man keinen Nachschlag will|Grandma's look when you refuse seconds
        0C|ein Knopf, den Pim „leihweise“ hat|a button Pim has “on loan”
        0C|eine Eule mit Lesebrille|an owl with reading glasses
        0C|ein Liebesbrief an ein Butterbrot|a love letter to a sandwich
        0C|ein Eichhörnchen, das mich ausgesucht hat|a squirrel that chose me
        0C|das kleinste Boot der Welt|the smallest boat in the world
        0C|ein schüchternes Gespenst|a shy ghost
        0C|Kekse, die wie der Bürgermeister aussehen|biscuits that look like the mayor
        0C|ein Nickerchen mit Zuschauern|a nap with an audience
        0G|Suppe von vorgestern|soup from the day before yesterday
        0G|ein nasser Handschuh, innen|a wet glove, on the inside
        0G|der Eimer, über den niemand spricht|the bucket nobody talks about
        0G|etwas Klebriges ohne Erklärung|something sticky without explanation
        0G|ein Käse, der schon laufen kann|a cheese that can already walk
        0G|der Socken-Eintopf|the sock stew
        0G|ein Haar, wo keins sein sollte|a hair where no hair should be
        0G|ein Trollrülpser in Moll|a troll's burp in a minor key
        0G|lauwarmes Gurkenwasser|lukewarm pickle water
        0G|ein Zehennagel mit eigenem Namen|a toenail with a name of its own
        0G|der Geruch im Ritterhelm|the smell inside a knight's helmet
        0G|ein Schneckenrennen auf dem Kopfkissen|a snail race on the pillow
        1G|ein gebrauchtes Holzbein|a second-hand wooden leg
        1G|die Wurst, die der Metzger nicht erklären will|the sausage the butcher won't explain
        1G|ein sehr persönlicher Pilz|a very personal fungus
        1G|Blähungen von historischer Bedeutung|flatulence of historic importance
        1G|der Eiter der Götter|the pus of the gods
        1D|ein Sarg mit Aussicht|a coffin with a view
        1D|der freundliche Teil der Folterkammer|the friendly part of the torture chamber
        1D|eine Beerdigung mit Mitsing-Teil|a funeral with a sing-along
        1D|Erbschleicherei als Familientradition|legacy hunting as a family tradition
        1D|die Leere, in die auch die Leere starrt|the void the void itself stares into
        1D|ein Attentäter im Praktikum|an assassin on an internship
        1D|das Testament meines Goldfischs|my goldfish's last will
        1D|der Tod, aber er hat sich verlaufen|Death, but he got lost
        1D|eine Axt mit Gravur „Für Helga“|an axe engraved “For Helga”
        1D|Krähen, die meinen Namen kennen|crows that know my name
        1D|ein höflicher Fluch über sieben Generationen|a polite curse on seven generations
        1D|der Verdacht, dass es meine Schuld war|the suspicion that it was my fault
        1D|die zweite Leiche|the second body
        1D|ein Galgen mit Sitzheizung|a gallows with heated seats
        1D|Schreie, aber musikalisch|screams, but musical
        1D|ein Friedhof mit Tag der offenen Tür|a graveyard with an open day
        1D|Gift, liebevoll verpackt|poison, lovingly wrapped
        1D|die Stille nach meiner Rede|the silence after my speech
        1P|eine Mahnung aus dem Jenseits|a reminder from beyond the grave
        1P|der Ex, der jetzt Wahrsager ist|the ex who is now a fortune-teller
        1P|vier Bier und eine Grundsatzfrage|four beers and a question of principle
        1P|Rache, ordnungsgemäß angemeldet|revenge, properly registered
        1A|ein Skelett, das meine Kleidung trägt|a skeleton wearing my clothes
        1A|ein Dämon auf Bewährung|a demon on probation
        1A|Alkohol in Form eines Freundes|alcohol in the shape of a friend
        1A|ein Kult, aber nur wegen der Kekse|a cult, but only for the biscuits
        1S|ein viel zu langer Handkuss|a hand kiss that goes on far too long
        1S|ein Zwinkern mit Folgen|a wink with consequences
        1S|der Barde ohne Hemd|the bard without a shirt
        1S|das zweitbeste Nachthemd|the second-best nightgown
        1S|Flirten mit der falschen Statue|flirting with the wrong statue
        2S|Handschellen, aber der Schlüssel ist beim Schmied|handcuffs, but the blacksmith has the key
        2S|ein Dreier mit einem Terminproblem|a threesome with a scheduling conflict
        2S|Stöhnen, das die Nachbarn benoten|moans the neighbours rate
        2S|der nackte Teil der Verhandlung|the naked part of the negotiation
        2S|eine Orgie mit Garderobenmarken|an orgy with cloakroom tickets
        2S|Dirty Talk in Versform|dirty talk in verse
        2S|ein Knutschfleck in Form der Landkarte|a hickey in the shape of the map
        2S|die Peitsche von der Schwiegermutter|the mother-in-law's whip
        2S|Sex, unterbrochen von einer Ziege|sex, interrupted by a goat
        2S|ein Gleitmittel mit Rosmarin|lubricant with rosemary
        2S|der Höhepunkt, laut Protokoll um 21:14 Uhr|the climax, at 21:14 according to the minutes
        2S|ein Korsett, das nur der Schmied öffnen kann|a corset only the blacksmith can open
        2S|der nackte Nachtwächter|the naked night watchman
        2S|ein Kissen, das zu viel weiß|a pillow that knows too much
        2S|eine Erektion zum falschesten Zeitpunkt|an erection at the worst possible moment
        2S|der Strip der Steuerbehörde|the tax office's striptease
        2G|der Fleck, über den das Hotel schweigt|the stain the hotel keeps quiet about
        2G|ein Kondom aus Schafsdarm, vererbt|a sheepskin condom, inherited
        2G|Körperflüssigkeiten nach Hausrezept|bodily fluids, home recipe
        2G|der Whirlpool der Trolle|the trolls' hot tub
        2D|die Witwe, die schon wieder lächelt|the widow who is smiling again
        2D|Sex auf dem Friedhof, aber leise|sex in the graveyard, but quietly
        2D|ein Ehevertrag mit Todesklausel|a prenup with a death clause
        2D|der Henker, privat ganz zärtlich|the hangman, quite tender in private
        2P|„Bist du schon fertig?“|“Are you done already?”
        2P|ein Beischlaf mit Terminvereinbarung|intercourse by appointment
        2P|die Bewertung danach: drei von fünf|the review afterwards: three out of five
        2A|ein Dildo mit Adelstitel|a dildo with a noble title
        2A|der Mann, der nur „Ja, Herrin“ sagt, auch beim Bäcker|the man who only says “yes, mistress”, even at the baker's
        2A|ein nackter Druide mit guten Argumenten|a naked druid with good arguments
    """)

    /** What makes somebody laugh, by kind; out of who they are, so it stays the same. */
    fun taste(c: Character?): List<Float> { val t = c?.traits.orEmpty(); fun v(k: String) = (t[k] ?: 0) / 10f
        val h = (c?.fromTemplate ?: c?.id ?: "").hashCode()
        return listOf(v("intuitiv") + v("humor") * 0.5f, v("stratege") + v("dominant") * 0.4f, v("liebevoll") + v("fuersorge") * 0.4f, v("impulsiv") + v("abenteuer") * 0.4f, v("aggression") + 0.5f - v("liebevoll") * 0.3f, v("extro") * 0.6f + v("dominant") * 0.4f)
            .mapIndexed { i, x -> x.coerceIn(-1f, 1.6f) + Math.floorMod(h / (i + 3), 9) / 10f } }
    /** How high the cards may go for this player. */
    fun level(p: Profile, bold: Boolean) = if (p.filters.fsk < 12) 0 else if (bold && Grown.up(p) && p.filters.fsk >= 18) 2 else 1
    fun deck(all: List<Card>, level: Int) = all.indices.filter { all[it].level <= level }

    private fun rnd(g: GapGame, salt: Int) = Random(g.seed * 31 + g.round * 7919L + salt)
    fun start(seats: List<GapSeat>, level: Int, seed: Long): GapGame { val r = Random(seed); return deal(GapGame(seats, level = level, seed = seed, judge = seats[r.nextInt(seats.size)].id, gaps = deck(GAPS, level).shuffled(r), pile = deck(CARDS, level).shuffled(r))) }
    /** Everybody up to a full hand, a new sentence, and those the phone plays for have chosen at once. */
    private fun deal(g: GapGame): GapGame { var pile = g.pile; val used = g.hands.values.flatten().toMutableSet()
        if (pile.size < g.seats.size * HAND) pile = pile + deck(CARDS, g.level).filter { it !in used && it !in pile }.shuffled(rnd(g, 1))
        val hands = g.seats.associate { s -> val had = g.hands[s.id].orEmpty(); val new = pile.take(HAND - had.size); pile = pile.drop(new.size); s.id to had + new }
        val gaps = g.gaps.ifEmpty { deck(GAPS, g.level).shuffled(rnd(g, 2)) }; val n = g.copy(hands = hands, pile = pile, gap = gaps.first(), gaps = gaps.drop(1), laid = emptyMap(), phase = GapPhase.LAY, best = null, line = "", passed = false)
        return done(n.seats.filter { !it.human && it.id != n.judge }.fold(n) { a, s -> put(a, s.id, best(a, s, hands.getValue(s.id))) }) }
    private fun put(g: GapGame, who: String, card: Int) = g.copy(laid = g.laid + (who to card), hands = g.hands + (who to g.hands.getValue(who) - card))
    private fun done(g: GapGame) = if (g.laid.size == g.seats.size - 1) g.copy(phase = GapPhase.JUDGE, passed = false) else g
    /** Whoever plays knows who is judging, more or less; and everybody thinks their own joke is the best one. */
    private fun best(g: GapGame, s: GapSeat, hand: List<Int>): Int { val r = rnd(g, s.id.hashCode()); val judge = g.seats.first { it.id == g.judge }
        return hand.maxBy { c -> val k = KINDS.indexOf(CARDS[c].kind); (if (judge.human) 0.4f else judge.taste.getOrElse(k) { 0f } * 0.6f) + s.taste.getOrElse(k) { 0f } * 0.6f + r.nextFloat() * 1.4f } }
    /** Whose turn it is at the phone: whoever still has to lay a card, or the one who judges; null when the phone does it. */
    fun hand(g: GapGame): GapSeat? = when (g.phase) { GapPhase.LAY -> g.seats.firstOrNull { it.human && it.id != g.judge && it.id !in g.laid }; GapPhase.JUDGE -> g.seats.firstOrNull { it.id == g.judge && it.human }; else -> null }
    /** More than one at this phone: it is handed over with its face down. */
    fun covered(g: GapGame) = g.seats.count { it.human } > 1 && hand(g) != null && !g.passed && g.phase == GapPhase.LAY
    fun lay(g: GapGame, card: Int): GapGame { val s = hand(g) ?: return g; if (g.phase != GapPhase.LAY || covered(g) || card !in g.hands[s.id].orEmpty()) return g; return done(put(g, s.id, card).copy(passed = false)) }
    /** The cards on the table, so that nobody can tell whose is whose. */
    fun table(g: GapGame): List<Int> = g.laid.values.sorted().shuffled(rnd(g, 3))
    fun choose(g: GapGame, card: Int): GapGame { if (g.phase != GapPhase.JUDGE) return g; val who = g.laid.entries.firstOrNull { it.value == card }?.key ?: return g; val s = g.seats.map { if (it.id == who) it.copy(points = it.points + 1) else it }
        val judge = g.seats.first { it.id == g.judge }; return g.copy(seats = s, best = who, phase = if (s.any { it.points >= GOAL }) GapPhase.OVER else GapPhase.SHOWN, line = if (judge.human) "" else said(CARDS[card].kind, rnd(g, 5))) }
    /** One of them judges, by their own sense of humour. */
    fun judge(g: GapGame): GapGame { val j = g.seats.first { it.id == g.judge }; if (g.phase != GapPhase.JUDGE || j.human) return g; val r = rnd(g, 4); return choose(g, table(g).maxBy { c -> j.taste.getOrElse(KINDS.indexOf(CARDS[c].kind)) { 0f } + r.nextFloat() * 0.9f }) }
    fun again(g: GapGame): GapGame { if (g.phase != GapPhase.SHOWN) return g; val i = g.seats.indexOfFirst { it.id == g.judge }; return deal(g.copy(round = g.round + 1, judge = g.seats[(i + 1) % g.seats.size].id)) }
    fun winner(g: GapGame) = if (g.phase == GapPhase.OVER) g.seats.first { it.id == g.best } else null
    /** The sentence with the card in it. */
    fun filled(gap: Int, card: Int?): Pair<String, String> { val t = GAPS[gap].text; val at = t.indexOf("____"); val c = card?.let { CARDS[it].text.trimEnd('.') } ?: "____"
        val start = Regex("[?.!:“”]\\s*$").containsMatchIn(t.take(at)) && !t.take(at).trimEnd().endsWith(":"); return t.take(at) + (if (start) c.replaceFirstChar { it.uppercase() } else c) to c }
    fun whole(gap: Int, card: Int?) = GAPS[gap].text.let { t -> filled(gap, card).first + t.substring(t.indexOf("____") + 4).let { rest -> if (card != null && CARDS[card].text.last() in "?!”“" && CARDS[card].text.dropLast(1).lastOrNull() in listOf('?', '!') && rest == ".") "" else rest } }

    private fun said(kind: Char, r: Random): String = (when (kind) {
        'A' -> listOf(tr("*blinzelt* Das ergibt keinen Sinn. Es ist perfekt.", "*blinks* That makes no sense. It is perfect."), tr("*lacht, bevor der Satz zu Ende ist* Der hier. Fragt nicht.", "*laughs before the sentence is over* This one. Don't ask."), tr("Ich sehe es vor mir. Leider.", "I can picture it. Sadly."))
        'P' -> listOf(tr("*nickt grimmig* So ist es nämlich wirklich.", "*nods grimly* That is exactly how it is."), tr("Das ist mir letzte Woche passiert. Punkt.", "That happened to me last week. Point."), tr("*seufzt* Zu wahr. Gewonnen.", "*sighs* Too true. You win."))
        'C' -> listOf(tr("*legt eine Hand aufs Herz* Ach. Der gewinnt.", "*puts a hand on the heart* Oh. This one wins."), tr("Ich bin nicht gerührt. Ich habe etwas im Auge. Der hier.", "I am not touched. There is something in my eye. This one."), tr("*lächelt breit* Mehr davon.", "*beams* More of that."))
        'G' -> listOf(tr("*schiebt den Teller weg* Widerlich. Punkt.", "*pushes the plate away* Disgusting. Point."), tr("*hält sich die Nase zu und lacht* Der!", "*holds their nose and laughs* That one!"), tr("Ich wollte heute noch essen. Danke. Gewonnen.", "I was going to eat today. Thanks. You win."))
        'D' -> listOf(tr("*grinst langsam* Oh, das ist finster.", "*grins slowly* Oh, that is dark."), tr("*lacht und schämt sich sofort* Der hier.", "*laughs and is ashamed at once* This one."), tr("Dafür kommen wir alle in die Hölle. Punkt.", "We are all going to hell for this. Point."))
        else -> listOf(tr("*hebt eine Braue* Wer war das? Wir müssen reden.", "*raises an eyebrow* Who was that? We need to talk."), tr("*wird rot und schiebt die Karte schnell nach vorn*", "*blushes and quickly pushes the card forward*"), tr("Skandalös. Gewonnen.", "Scandalous. You win.")) }).random(r)
    fun memory(g: GapGame) = winner(g).let { w -> val n = if (w?.id == ME) tr("der Spieler", "the player") else w?.name.orEmpty(); tr("Hat mit dem Spieler am Tisch Lückenbüßer gespielt (Sätze mit unmöglichen Karten füllen). Gewonnen hat $n.", "Played Gap Fillers with the player (finishing sentences with impossible cards). The winner was $n.") }
}
