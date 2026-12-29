package app.velthar.game

import app.velthar.data.*

/** A jar full of folded wishes: yours, and theirs, read from what they like. One is drawn, and it is a suggestion, never an order. */
object Jar {
    const val ID = "jar"; const val MOST = 20
    /** [mine]: whose hand it is in. */
    data class Slip(val text: String, val mine: Boolean)
    private val THEIRS: Map<String, List<Pair<String, String>>> = mapOf(
        "langsames Necken" to listOf("Heute kein einziger Kuss, bevor ich dreimal darum gebeten habe." to "Not a single kiss tonight until I've asked for it three times.", "Fang an und hör auf, wenn es gerade schön wird. Und dann noch einmal." to "Start, and stop just when it gets good. And then again."),
        "umworben werden" to listOf("Tu so, als hättest du mich noch nicht." to "Act as if you didn't have me yet.", "Sag mir, was du an mir zuerst bemerkt hast. Und was danach." to "Tell me what you noticed about me first. And what after that."),
        "selbst führen" to listOf("Eine Stunde lang entscheide ich. Du sagst nur Ja, Nein oder Langsamer." to "For one hour I decide. You only say yes, no or slower.", "Ich möchte dir sagen, wo du deine Hände lassen sollst." to "I want to tell you where to keep your hands."),
        "geführt werden" to listOf("Nimm mir heute jede Entscheidung ab. Ich sage dir, wenn es zu viel wird." to "Take every decision off me tonight. I'll tell you if it gets too much.", "Sag mir, was ich tun soll, und sieh mir dabei zu." to "Tell me what to do, and watch me do it."),
        "Kosenamen" to listOf("Gib mir einen Namen, den nur du benutzen darfst, und nur, wenn die Tür zu ist." to "Give me a name only you may use, and only when the door is shut."),
        "Flüstern" to listOf("Heute wird nur geflüstert. Je näher am Ohr, desto besser." to "Only whispering tonight. The closer to the ear, the better."),
        "Lob" to listOf("Sag es mir, wenn ich etwas richtig mache. Jedes Mal." to "Tell me when I do something right. Every time."),
        "freches Mundwerk" to listOf("Wer dem anderen die schönere Unverschämtheit sagt, darf sich etwas wünschen." to "Whoever says the prettier impertinence gets a wish."),
        "Kräftemessen" to listOf("Ein Ringkampf auf dem Bett. Ich habe nicht vor, fair zu bleiben." to "A wrestling match on the bed. I don't intend to stay fair."),
        "gespielte Eifersucht" to listOf("Mach mich eifersüchtig, nur im Spiel, und lass es mich danach vergessen." to "Make me jealous, only in play, and then make me forget it."),
        "verbundene Augen" to listOf("Ein Tuch über meine Augen, und du sagst nicht, was als Nächstes kommt." to "A scarf over my eyes, and you don't say what comes next."),
        "Fesselspiele" to listOf("Ein Seidenband, ein lockerer Knoten, und du fragst mich vorher." to "A silk ribbon, a loose knot, and you ask me first."),
        "Rollenspiel" to listOf("Heute heiße ich anders. Finde heraus, wie." to "Tonight I go by another name. Find out which."),
        "fast ertappt werden" to listOf("Irgendwo, wo wir leise sein müssen, falls draußen jemand vorbeigeht." to "Somewhere we have to be quiet in case somebody walks past outside."),
        "Grobheit" to listOf("Heute nicht so vorsichtig. Ich sage dir, wenn es reicht." to "Not so careful tonight. I'll tell you when it's enough."),
        "Kuscheln danach" to listOf("Ganz egal, wie es anfängt: Es hört damit auf, dass keiner von uns aufsteht." to "No matter how it begins: it ends with neither of us getting up."))
    /** Everything in the jar. Theirs only as far as neither of the two rules it out. */
    fun slips(own: List<String>, f: Filters, c: Character): List<Slip> { val never = Embers.never(f, c)
        return own.filterNot(Grown::youngWords).map { Slip(it, true) } + Embers.hers(c).filter { (k, v) -> v && k !in never }.keys.flatMap { THEIRS[it].orEmpty() }.map { (de, en) -> Slip(tr(de, en), false) } }
    /** Not the one that was drawn just now, unless it is the only one. */
    fun draw(all: List<Slip>, last: String?, r: kotlin.random.Random): Slip? = (all.filter { it.text != last }.ifEmpty { all }).randomOrNull(r)
    fun said(s: Slip, name: String) = if (s.mine) tr("*Ich schüttle den Krug und ziehe einen Zettel.* „${s.text}“ Den habe ich geschrieben.", "*I shake the jar and draw a slip.* “${s.text}” I wrote that one.")
        else tr("*Ich schüttle den Krug und ziehe einen Zettel.* „${s.text}“ Das ist deine Handschrift, $name.", "*I shake the jar and draw a slip.* “${s.text}” That's your handwriting, $name.")
    /** With one more slip in it; null if it may not go in. */
    fun with(own: List<String>, text: String): List<String>? { val t = text.trim().replace(Regex("\\s+"), " ").take(160); return if (t.length < 3 || Grown.youngWords(t)) null else (own - t + t).takeLast(MOST) }
}
