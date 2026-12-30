package app.velthar.game

import app.velthar.data.*
import kotlin.random.Random

/**
 * "Don't blush", our own game for two adults: you look at each other and take turns saying something. Whoever goes red first loses. A
 * line hits by its kind, by what the other one likes, by how easily they blush, and a kind wears off when it is used again.
 */
object Blush {
    const val RED = 100; const val HAND = 4; const val COINS = 4; const val WINNER = 8
    enum class Kind(private val de: String, private val en: String, val emoji: String) { SWEET("lieb", "sweet", "🌷"), BOLD("frech", "cheeky", "😏"), ODD("absurd", "absurd", "🦆"), HOT("heiß", "hot", "🔥"); val label get() = tr(de, en) }
    class Line(val kind: Kind, private val de: String, private val en: String) { val text get() = tr(de, en) }
    val LINES = listOf(
        Line(Kind.SWEET, "Wenn du lachst, vergesse ich, was ich sagen wollte.", "When you laugh I forget what I was going to say."), Line(Kind.SWEET, "Ich habe heute den längeren Weg genommen, nur um an dir vorbeizukommen.", "I took the long way round today, just to walk past you."),
        Line(Kind.SWEET, "Du riechst nach einem Abend, an den ich mich erinnern will.", "You smell like an evening I want to remember."), Line(Kind.SWEET, "Ich weiß noch, was du beim ersten Mal anhattest.", "I still know what you wore the first time."), Line(Kind.SWEET, "Dein Name ist das einzige Wort, bei dem ich mich nie verspreche.", "Your name is the only word I never stumble over."), Line(Kind.SWEET, "Bleib so. Genau so. Ich will es mir merken.", "Stay like that. Just like that. I want to remember it."),
        Line(Kind.BOLD, "Dein Mund redet. Ich höre nicht zu. Ich sehe zu.", "Your mouth is talking. I'm not listening. I'm watching."), Line(Kind.BOLD, "Du darfst ruhig näher kommen. Ich beiße nur auf Nachfrage.", "You may come closer. I only bite on request."), Line(Kind.BOLD, "Der Stuhl hier ist frei. Er heißt Schoß.", "This seat is free. It is called my lap."),
        Line(Kind.BOLD, "Du bist angezogen. Das lässt sich klären.", "You are dressed. That can be dealt with."), Line(Kind.BOLD, "Ich habe gewettet, dass du gut küsst. Lass mich nicht arm werden.", "I bet that you are a good kisser. Don't make me poor."), Line(Kind.BOLD, "Schau mir in die Augen. Höher. Danke.", "Look me in the eyes. Higher. Thank you."),
        Line(Kind.ODD, "Meine Großmutter hat dich im Kaffeesatz gesehen. Nackt. Sie lässt grüßen.", "My grandmother saw you in the coffee grounds. Naked. She says hello."), Line(Kind.ODD, "Ich würde für dich eine Ente heiraten. Frag nicht, wie das hilft.", "I would marry a duck for you. Don't ask how that helps."), Line(Kind.ODD, "Wärst du ein Käse, ich würde dich nicht teilen.", "If you were a cheese, I would not share you."),
        Line(Kind.ODD, "Ich habe unsere Namen in eine Rübe geritzt. Sie ist jetzt trächtig.", "I carved our names into a turnip. It is pregnant now."), Line(Kind.ODD, "Dein Ellbogen verfolgt mich bis in den Beichtstuhl.", "Your elbow haunts me all the way into confession."), Line(Kind.ODD, "Der Drache hat gefragt, ob du noch zu haben bist. Ich habe gelogen.", "The dragon asked if you were still available. I lied."),
        Line(Kind.HOT, "Ich denke gerade an etwas, und du kommst darin sehr oft vor. Und laut.", "I'm thinking of something, and you are in it a lot. Loudly."), Line(Kind.HOT, "Sag mir, wo ich anfangen soll. Oben oder da, wo du gerade hinsiehst.", "Tell me where to start. At the top, or where you are looking."), Line(Kind.HOT, "Mein Bett quietscht. Ich würde gern wissen, in welcher Tonart.", "My bed squeaks. I'd love to know in which key."),
        Line(Kind.HOT, "Ich habe heute Nacht von dir geträumt. Das Laken musste gewechselt werden.", "I dreamt of you last night. The sheets had to be changed."), Line(Kind.HOT, "Wenn ich nur eine Hand frei hätte, wüsste ich trotzdem, wohin damit.", "Even with only one hand free, I'd know where to put it."), Line(Kind.HOT, "Ich will wissen, wie dein Name klingt, wenn ich ihn nicht mehr ganz aussprechen kann.", "I want to know what your name sounds like when I can no longer finish it."),
        Line(Kind.SWEET, "Ich habe eine Liste mit Gründen, dich anzusehen. Sie ist länger als der Winter.", "I keep a list of reasons to look at you. It is longer than the winter."),
        Line(Kind.SWEET, "Seit du hier sitzt, ist mir das Feuer egal.", "Since you sat down here I don't care about the fire."),
        Line(Kind.SWEET, "Ich übe seit Tagen, dir das nicht zu sagen: Du fehlst mir schon, wenn du nur Holz holst.", "I have been practising for days not to say this: I miss you when you only go to fetch wood."),
        Line(Kind.BOLD, "Ich kann schweigen. Ich kann auch anders beschäftigt werden.", "I can keep quiet. I can also be kept busy."),
        Line(Kind.BOLD, "Dein Hemd sitzt gut. Es würde auch gut über dem Stuhl sitzen.", "That shirt looks good on you. It would look good on the chair, too."),
        Line(Kind.BOLD, "Ich zähle bis drei. Danach zählst du, und zwar nicht mehr richtig.", "I'll count to three. After that you do the counting, and you'll lose track."),
        Line(Kind.ODD, "Ich habe dich gemalt. Es ist ein Pferd geworden, aber es hat deinen Blick.", "I painted you. It turned out a horse, but it has your eyes."),
        Line(Kind.ODD, "Für dich würde ich meine Steuern zahlen. Freiwillig. Zweimal.", "For you I would pay my taxes. Willingly. Twice."),
        Line(Kind.ODD, "Der Wirt führt Buch, wie oft ich zu dir hinübersehe. Er hat jetzt ein zweites Buch.", "The landlord keeps a book of how often I look over at you. He is on his second book."),
        Line(Kind.HOT, "Die Wände hier sind dünn. Ich habe den Nachbarn schon Kuchen gebracht. Als Entschuldigung. Für später.", "The walls are thin here. I have already brought the neighbours some cake. As an apology. For later."),
        Line(Kind.HOT, "Ich mag, wie du atmest. Ich hätte ein paar Ideen, wie es schneller geht.", "I like the way you breathe. I have some ideas for making it faster."),
        Line(Kind.HOT, "Lass die Kerze an. Ich will sehen, bei welchem Wort du die Augen zumachst.", "Leave the candle on. I want to see at which word you close your eyes."))

    /** What gets under their skin, by kind: out of who they are, so it can be learned. */
    fun taste(c: Character): List<Float> { fun t(k: String) = (c.traits[k] ?: 0) / 10f
        val h = (c.fromTemplate ?: c.id).hashCode()
        return listOf(0.7f + t("liebevoll") * 0.5f + t("fuersorge") * 0.3f, 0.7f + t("dominant") * 0.3f + t("impulsiv") * 0.4f, 0.65f + t("intuitiv") * 0.4f + t("abenteuer") * 0.3f, 0.7f + t("abenteuer") * 0.3f + t("unterwuerfig") * 0.3f).mapIndexed { i, x -> (x + Math.floorMod(h / (i + 5), 7) / 14f).coerceIn(0.5f, 1.5f) } }
    private fun rnd(g: BlushGame, salt: Int) = Random(g.seed * 31 + g.turn * 7919L + salt)
    fun start(id: String, name: String, taste: List<Float>, shame: Int, seed: Long) = BlushGame(id, name, taste, shame, seed = seed, hand = LINES.indices.shuffled(Random(seed)).take(HAND))
    private fun worn(g: BlushGame, k: Kind, mine: Boolean) = g.said.filter { it.mine == mine }.takeLast(2).count { LINES[it.line].kind == k }
    /** How much redder it makes them: [r] is luck. */
    private fun hit(k: Kind, taste: Float, shame: Int, worn: Int, r: Random) = ((13 + shame * 0.16f) * taste * (if (k == Kind.HOT) 1.2f else 1f) * (1f - worn * 0.32f) + r.nextInt(-3, 6)).toInt().coerceAtLeast(2)
    /** You say something; they take it, and answer. Lines of the hot kind are a risk: whoever says one reddens a little too. */
    fun say(g: BlushGame, line: Int): BlushGame { if (g.over || line !in g.hand) return g; val r = rnd(g, 1); val k = LINES[line].kind
        val red = hit(k, g.taste.getOrElse(k.ordinal) { 1f }, g.shame, worn(g, k, true), r); val own = if (k == Kind.HOT) 5 else 0
        val left = g.hand - line; val used = g.said.map { it.line }.toSet() + g.hand; val new = LINES.indices.filter { it !in used }.ifEmpty { LINES.indices.filter { it !in g.hand } }.random(r)
        val n = g.copy(said = g.said + BlushSaid(line, true, red), theirs = (g.theirs + red).coerceAtMost(RED), mine = (g.mine + own).coerceAtMost(RED - 1), hand = left + new, turn = g.turn + 1)
        return if (n.theirs >= RED) n.copy(over = true, won = true) else answer(n) }
    private fun answer(g: BlushGame): BlushGame { val r = rnd(g, 2); val used = g.said.map { it.line }.toSet() + g.hand
        // They say what is their own way of talking, but notice when it has worn off; the bashful ones leave the hot lines alone.
        val may = LINES.indices.filter { it !in used && (LINES[it].kind != Kind.HOT || g.shame < 60) }.ifEmpty { LINES.indices.filter { LINES[it].kind != Kind.HOT } }
        val line = may.maxBy { g.taste.getOrElse(LINES[it].kind.ordinal) { 1f } - worn(g, LINES[it].kind, false) * 0.7f + r.nextFloat() * 0.9f }; val k = LINES[line].kind
        // Nobody knows how red the player really gets, so the player says so by holding still ([steady]) or not.
        val red = hit(k, 1.05f, 52, worn(g, k, false), r); return g.copy(said = g.said + BlushSaid(line, false, red), coming = red) }
    /** The needle on the bar, 0..1 through [phase]: stop it in the middle and half of what they said runs off you. */
    fun steady(g: BlushGame, at: Float): BlushGame { if (g.over || g.coming == 0) return g; val off = kotlin.math.abs(at.coerceIn(0f, 1f) - 0.5f) * 2f; val red = (g.coming * (0.6f + off * 0.7f)).toInt().coerceAtLeast(1); val n = g.copy(mine = (g.mine + red).coerceAtMost(RED), coming = 0)
        return if (n.mine >= RED) n.copy(over = true, won = false) else n }
    /** How they look now. */
    fun face(g: BlushGame): String { val r = Random(g.seed + g.said.size); val last = g.said.lastOrNull { it.mine } ?: return tr("*sieht dich an und hebt eine Braue*", "*looks at you and raises an eyebrow*"); return when {
        g.over && g.won -> tr("*glüht bis in die Haarspitzen* Schon gut! Gewonnen. Sieh woandershin.", "*glows to the tips of their hair* All right! You win. Look somewhere else.")
        g.over -> tr("*tippt dir an die heiße Wange* Da. Rot. Ich habe gewonnen.", "*taps your hot cheek* There. Red. I win.")
        last.red >= 24 -> listOf(tr("*verschluckt sich*", "*chokes*"), tr("*öffnet den Mund, schließt ihn wieder*", "*opens their mouth, closes it again*"), tr("*muss kurz ans Fenster*", "*needs to go to the window for a moment*")).random(r)
        last.red >= 14 -> listOf(tr("*die Ohren verraten alles*", "*the ears give everything away*"), tr("*sieht eine Sekunde zu lang auf den Boden*", "*looks at the floor a second too long*"), tr("*beißt sich auf die Lippe*", "*bites their lip*")).random(r)
        else -> listOf(tr("*gähnt*", "*yawns*"), tr("*verzieht keine Miene* Das kann meine Tante besser.", "*keeps a straight face* My aunt does that better."), tr("*lächelt müde*", "*smiles wearily*")).random(r) } }
    /** What was found out about them. */
    fun weak(g: BlushGame) = g.said.filter { it.mine }.maxByOrNull { it.red }?.let { LINES[it.line].kind }
    fun detail(g: BlushGame) = "Beide haben sich abwechselnd Sprüche gesagt, um den anderen rot zu machen. " + (weak(g)?.let { k -> "${g.name} hat am meisten auf ${when (k) { Kind.SWEET -> "liebe"; Kind.BOLD -> "freche"; Kind.ODD -> "absurde"; Kind.HOT -> "heiße" }} Sprüche reagiert." } ?: "")
}
