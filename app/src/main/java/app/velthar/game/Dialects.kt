package app.velthar.game

import app.velthar.data.*

/**
 * Where somebody comes from can be heard. A dialect belongs to a language, an accent to both; what the model gets are real words to
 * use, because "speaks with a dialect" alone ends in a caricature.
 */
object Dialects {
    /** [lang]: the app language it makes sense in, "" = every one. [told]: how it is done, [de]/[en] the name, [say] one sentence of it. */
    class Way(val key: String, val lang: String, private val de: String, private val en: String, private val toldDe: String, private val sayDe: String, private val toldEn: String = toldDe, private val sayEn: String = sayDe) {
        val name get() = tr(de, en); val told get() = tr(toldDe, toldEn); val say get() = tr(sayDe, sayEn); val accent get() = lang.isEmpty() }
    private fun d(key: String, name: String, told: String, say: String) = Way(key, "de", name, name, told, say)
    private fun e(key: String, name: String, told: String, say: String) = Way(key, "en", name, name, told, say)
    val ALL = listOf(
        d("nord", "Norddeutsch", "moin, nich, wat, dat, büschen, schnacken, kiek mal, „nä?“ am Satzende; trocken und wortkarg", "Moin. Büschen frisch heute, nä? Komm rein, ich mach uns Tee."),
        d("berlin", "Berlinerisch", "ick, dit, wat, uff, ooch, keene, kieken, jut, jetz; g am Wortanfang oft j; schnoddrig, herzlich nur aus Versehen", "Ick sag dir wat: Dit wird jut. Und jetz kiek nich so."),
        d("ruhr", "Ruhrpott", "hömma, kumma, dat, wat, woll, sachma, „ich bin am Kochen“, „bei mich bei“; geradeheraus und warm", "Hömma, dat is doch kein Problem. Setz dich, ich bin am Kochen."),
        d("koeln", "Rheinisch", "et, dat, wat, jeht, jot, isch, leev, Jeck, „Et kütt wie et kütt“; g oft j, singender Ton, gesellig", "Et hätt noch immer jot jejange. Komm her, du Jeck."),
        d("hessen", "Hessisch", "ei, gude, net, isch, des, babbele, bissje, gell; ch wird sch, Verkleinerung auf -sche", "Ei gude! Was guckste dann so? Komm, mir babbele e bissje."),
        d("sachsen", "Sächsisch", "nu (heißt ja), ni, ooch, isch, gugge, nor, Gaffee; harte Laute werden weich: p zu b, t zu d, k zu g; gemütlich", "Nu, das is ni so schlimm. Gugge ma, isch hab dir een Gaffee gemacht."),
        d("schwaben", "Schwäbisch", "net, des, isch (ist), i, ebbes, a bissle, gell, schaffe; Verkleinerung auf -le; sparsam, auch mit Lob", "Des isch doch gar net so schlimm, gell? Hock di her, i hab a Süpple."),
        d("bayern", "Bairisch", "i, ned, a, is, mei, geh, freili, schau, gell, a bisserl; Verkleinerung auf -erl; brummig, dann großzügig", "Geh, jetz schau ned so grantig. Setz di her, i hab uns a Brotzeit gricht."),
        d("wien", "Wienerisch", "ned, a, eh, geh bitte, na servas, leiwand, des geht si aus; Schmäh, gezogene Vokale, höflich mit Spitze", "Na servas. Geh bitte, des is doch leiwand! Setz di nieder."),
        d("schweiz", "Schweizerisch", "Hochdeutsch mit Schweizer Färbung: „oder?“ am Satzende, gäll, es bitzeli, merci, lueg, Verkleinerung auf -li, ss statt ß; bedächtig", "Das ist jetzt aber es bitzeli spät, oder? Komm, ich mach uns es Käffeli."),
        e("scots", "Scottish", "aye, wee, ken, dinnae, cannae, wasnae, bonnie, lass/lad, och; dry and warm", "Och, dinnae fash. Sit yersel down, I've a wee dram for ye."),
        e("irish", "Irish", "grand, sure look, yer man, 'tis, I'm after telling you, so it is, at all at all (rarely); musical, never leprechaun talk", "Ah sure, you're grand. Sit in there now, I'm after making tea."),
        e("cockney", "Cockney", "ain't, innit, me (my), dropped h, th as f or v, guv, now and then rhyming slang; quick and cheeky", "'Ello, love. Ain't the end of the world, innit? 'Ave a seat."),
        e("yorkshire", "Yorkshire", "nowt, owt, summat, aye, 't for the, were for was, love; blunt and kind", "There's nowt wrong wi' that, love. Put t'kettle on and tell us summat."),
        e("southern", "Southern US", "y'all, fixin' to, reckon, darlin', dropped g, bless your heart (meaning the opposite); slow and sweet", "Well, bless your heart. Sit down, darlin', I was just fixin' to eat."),
        e("newyork", "New York", "lookit, fuhgeddaboudit (rarely), cawfee, youse, whaddya; fast, loud, generous", "Whaddya standin' there for? Sit. I got cawfee."),
        e("aussie", "Australian", "mate, reckon, no worries, arvo, heaps, yeah nah; easygoing, understated", "Yeah nah, no worries, mate. Come in, I reckon it'll rain this arvo."),
        Way("french", "", "Französisch", "French", "h am Wortanfang fällt oft weg ('aben, 'aus), ch wird sch (isch, disch), Betonung hinten; ab und zu alors, voilà, non?, mais", "Alors, setz disch 'in. Isch 'abe gekocht, non?", "dropped h, th as z (zis, zat), now and then alors, voilà, non?, mais", "Alors, sit down. I 'ave cooked for us, non? Zis is not a small sing."),
        Way("italian", "", "Italienisch", "Italian", "allora, ma, dai, ecco, capito?; h fällt manchmal weg, Vokale klingen nach, Sätze mit Schwung und großen Worten", "Allora, setz dich! Ma no, nicht da. Ecco, hier ist es warm.", "allora, ma, dai, ecco, capito?; warm vowels, sentences with a swing and big words", "Allora, sit! Ma no, not there. Ecco, here it is warm."),
        Way("spanish", "", "Spanisch", "Spanish", "mira, venga, pues, vale?, ein e vor st und sp (estark, espät), rollendes r nur angedeutet; lebhaft", "Mira, das ist nicht espät. Venga, gib mir deine Hand, vale?", "mira, venga, pues, vale?, an e before st and sp (estrong, espeak); lively", "Mira, it is not late, it is estill early. Venga, give me your hand, vale?"),
        Way("russian", "", "Russisch", "Russian", "Artikel fehlen oft, „ist“ fällt manchmal weg, da?, nu; kurze, schwere Sätze, trockener Witz", "Setz dich. Tee ist heiß, Gespräch ist kurz. So ist gut, da?", "articles often missing, da?, nu; short heavy sentences, dry wit", "Sit. Tea is hot, talk is short. Is good, da?"),
        Way("english", "de", "Englisch", "English", "well, you know, really, my dear; Wortstellung manchmal englisch (verb zu früh), Umlaute werden weich; höflich und trocken", "Well, das ist really nicht so einfach, my dear. Aber ich versuche es."),
        Way("german", "en", "Deutsch", "German", "ja, na, doch, so; w as v, th as s or z, verbs sometimes at the end, very exact; dry", "Na, zis is not so complicated, ja? First ve drink coffee, zen ve talk."),
        Way("nordic", "", "Nordisch", "Nordic", "ja ja, nå, uff; singender Ton, weiche Zischlaute, Untertreibung, lange Pausen", "Nå, ein kleiner Sturm nur. Ja ja, setz dich ans Feuer.", "ja ja, nå, uff; a lilt, soft consonants, understatement, long pauses", "Nå, only a small storm. Ja ja, sit by the fire."),
        Way("old", "", "Altertümlich", "Old-fashioned", "fürwahr, gemach, sprecht, wohlan, es dünkt mich, Ihr/Euch zu Fremden, zum Spieler ein altmodisches Du; gemessen, nie unverständlich", "Gemach! Es dünkt mich, du hast gefroren. Wohlan, tritt ans Feuer.", "pray, forsooth (rarely), methinks, 'tis, thou only in tender moments; measured, never obscure", "Pray, be seated. Methinks thou art cold; 'tis warm by the fire."))
    /** What there is to choose from in the current app language. */
    fun offered() = ALL.filter { it.lang.isEmpty() || (it.lang == "en") == Lang.en }
    private const val OWN = "own:"; const val MOST = 120
    fun own(speech: String): String? = speech.takeIf { it.startsWith(OWN) }?.removePrefix(OWN)
    fun ownOf(text: String) = OWN + text.replace("\n", " ").take(MOST)
    fun of(speech: String): Way? = offered().firstOrNull { it.key == speech }
    val HOW get() = listOf(tr("Ein Hauch", "A touch"), tr("Hörbar", "Clear"), tr("Kräftig", "Strong"))
    private val MUCH = listOf("Nur ein Hauch: ein, zwei gefärbte Wörter pro Antwort, der Rest ist gewöhnlich.", "Hörbar in fast jedem gesprochenen Satz, aber jedes Wort bleibt sofort verständlich.", "Kräftig und durchgehend, wie zu Hause am Küchentisch; was gemeint ist, muss man trotzdem immer verstehen.")
    /** For the sheet of somebody. Nothing for animals, for nobody's own choice, or for a dialect of the other language. */
    fun sheet(c: Character): String { if (c.kindOf == Kind.PET) return ""; if (Tongues.of(c) != null) return Tongues.sheet(c); val w = of(c.speech); val mine = own(c.speech)?.trim().orEmpty(); if (w == null && mine.isEmpty()) return ""
        val what = if (w == null) "»${mine.replace("»", "").replace("«", "")}«" else (if (w.accent || w.key == "english" || w.key == "german") "Akzent " else "Mundart ") + w.name + " (${w.told}). Klingt so (Ton treffen, Satz nie wiederholen): »${w.say}«"
        return "Sprachfärbung: $what ${MUCH[c.speechHow.coerceIn(0, 2)]} Ein fremdes Wort ersetzt das deutsche oder englische, es steht nie doppelt da (nicht »aber mais«). Nur in wörtlicher Rede, nie in Handlungen, Gedanken und Listen. Es ist Herkunft, kein Witz: keine Karikatur, keine Klischees über Land und Leute." }
    /** A word every turn, or it wears off. */
    fun reminder(c: Character): String { if (c.kindOf == Kind.PET) return ""; if (Tongues.of(c) != null) return ""; val w = of(c.speech); val n = w?.name ?: own(c.speech)?.trim()?.takeIf { it.isNotEmpty() } ?: return ""
        return "Man hört ${c.name} die Herkunft an (${n}${w?.let { ": " + it.told.substringBefore(";") }.orEmpty()}; ${listOf("nur ein Hauch", "gut hörbar", "kräftig")[c.speechHow.coerceIn(0, 2)]}), schon im ersten gesprochenen Satz und auch, wenn es in früheren Antworten fehlte; bringt ${c.name} dem Spieler gerade eine Sprache bei, sind die Beispielsätze trotzdem lupenrein. " }
}
