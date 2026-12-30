package app.velthar.game

import app.velthar.data.*

/**
 * How a love scene is told, sent along only while two people are getting close: where they are (coming closer, in the middle of it,
 * afterwards), one thing to look at this time, and what makes such a scene belong to these two. What romance editors ask for: somebody
 * wants something, every touch gets an answer, something is different at the end, and nobody counts arms and legs.
 */
object Embers {
    private val NEAR = Regex("küss|(?<!dis)kuss|\\bkiss(?!en)|umarm(?!\\w* (?:in gedanken )?mein\\w* (?:mutter|vater|mama|papa|schwester|bruder|oma|opa|kind|sohn|tochter))|\\bhug(?:s|ged|ging)?\\b|streichel|streich(?:e|t|st)? .{0,24}(?:haar|wange|hals|nacken|rücken|schulter|haut)|caress|in deinen armen|(?:dich|mich|sie|ihn) (?:\\p{L}+ )?in (?:den armen|(?:den|die|meine|deine) arme?\\b|meinen armen)|(?:kopf|stirn|wange) (?:an|auf|gegen) (?:deine|meine)r? (?:schulter|brust|stirn|wange)|in (?:your|my) arms|eng an (?:dich|mich)|(?:dich|fest|enger|näher|hände?|gesicht|körper) an mich|zieh\\w* (?:dich|mich|sie|ihn) (?:an sich|näher)|" +
        "pull\\w* (?:you|me|her|him) close|unter der decke|under the blanket|(?<!krank )(?<!fieber )im bett(?!.{0,24}(?:fieber|krank|erkält|grippe))|(?<!sick )(?<!ill )\\bin bed\\b(?!.{0,16}(?:flu|cold|fever))|(?:dich|mich|uns) (?:\\p{L}+ )?aus(?:zu)?(?:zieh|gezogen)|zieh\\w* (?:dich|mich|uns) (?:langsam |ganz |bitte |endlich )*aus(?! \\p{L})|knöpf\\w* .{0,20}auf|undress|unbutton|nackt(?!\\w* (?:fels|wahrheit|stein|wand|wände|erde|boden|angst|tatsache|zahl|überleben))|\\bnaked\\b(?! (?:truth|rock|eye|stone|flame))|auf (?:deiner|meiner) haut|on (?:your|my) skin|(?<!(?:mir|sich) auf die )lippen|\\blips\\b|" +
        "\\bsex\\b(?!-)|schlaf(?:en)? mit (?:mir|dir)|mit (?:mir|dir) schlafen|sleep with (?:me|you)|mak(?:e|ing) love|stöhn(?!\\w* (?:vor (?:schmerz|anstrengung|erschöpfung)|über))|\\bmoan(?!\\w* about)|orgasm|erregt|\\baroused|(?<!(?:hähnchen|hühner|puten|gänse|enten|frosch))schenkel|\\bthigh|brüste|\\bbreasts?\\b|(?:deinem|meinem|deinen|meinen) schoß", RegexOption.IGNORE_CASE)
    /** What people really write when they come closer, and rarely mean anything else by it. */
    private const val YOU = "(?:dich|dir|mich|mir|sie|ihr|ihm|ihn|uns)"; private const val WEAR = "(?:hemd|kleid|bluse|hose|rock|mieder|gewand|robe|shirt|unterwäsche|strümpfe|dress|blouse|skirt|clothes|trousers|bra)"
    private val CLOSER = Regex("(?<!\\p{L})(?:arme?|hände?) (?:sanft |fest |vorsichtig )?um (?:$YOU|(?:deine|meine|ihre|seine)[nr]? (?:hals|nacken|taille|hüften?|schultern?))(?!\\p{L})|(?:kuschel|kuschle|schmieg)\\w* (?:$YOU )?(?:\\p{L}+ )?(?:an|zu|bei|in) |eng umschlungen|" +
        "(?:(?:streich|f[aä]hr)\\w* (?:dir|ihr|ihm)|(?:streichs?t|fährs?t)(?: du| sie| er)? mir) .{0,30}(?:strähne|locke|haar)|(?:berühr|streif)\\w* .{0,20}(?:deine|ihre|seine|meine)[nr]? (?:wange|gesicht|hals|nacken|hüfte|taille)|hand (?:sanft )?(?:an|auf|in) (?:deine|ihre|seine|meine)[nr]? (?:wange|nacken|hüfte|taille|gesicht|brust)|" +
        "zieh\\w* (?:dir|mir|ihr|ihm|uns) .{0,30}$WEAR .{0,20}(?:aus|von|über|hoch)|öffne\\w* .{0,30}(?:knopf|knöpfe) (?:deine|ihre|seine|meine)[sr]|(?:drück|drang|dräng)\\w* $YOU (?:\\p{L}+ )?(?:gegen|an) die wand|leg\\w* mich (?:zu (?:dir|ihr|ihm)|neben (?:dich|sie|ihn))|unter die decke|(?:komm(?: mit| zu mir| endlich)?|(?:tr[aä]g|zieh|bring)\\w* (?:dich|mich|uns|sie|ihn)(?: \\p{L}+)?) (?:ins|aufs|zum) bett|" +
        "knabber\\w* an (?:deine|ihre|seine|meine)|(?<!\\p{L})(?:ich|ich will|wie sehr ich) (?:will )?dich(?: so| so sehr)?(?: will| begehre)?(?=\\s*(?:[.!…*]|$))(?<=will dich|dich will|dich begehre|will dich so|will dich so sehr)|begehr\\w* (?:dich|mich)|massier\\w* $YOU|(?:stirn|nase) (?:sanft )?an (?:deine|ihre|seine)|(?:dich|mich) (?:ganz )?(?:spüren|berühren)|" +
        "lehn\\w* (?:mich|dich|sich) (?:\\p{L}+ )?(?:an|gegen) $YOU(?!\\p{L})|(?:leg|führ|drück|schmieg|zieh)\\w* (?:sie|(?:deine|seine|ihre|meine) hand) (?:\\p{L}+ )?an (?:deine|meine|seine|ihre) (?:wange|lippen|brust)|wärm\\w* (?:mir|dir|ihm|ihr) .{0,12}(?:schulter|rücken|hände|füße)|(?:mir|dir|ihm|ihr) die (?:schultern|hände|füße|rücken) wärm|decke über uns|lean(?:s|ing)? (?:back )?against (?:you|me|him|her)(?!\\p{L})|\\bto my cheek|blanket over us|" +
        "nehm\\w* deine hand und (?:lass\\w*|halt\\w*|küss\\w*|verschränk\\w*)|finger (?:mit deinen|ineinander)|" +
        "\\barms? around (?:you|me|her|him|your|my)\\b|\\b(?:cuddl|snuggl|nuzzl)|through (?:your|her|his|my) hair|(?:touch|stroke|cup)\\w* (?:your|her|his|my) (?:cheek|face|neck|hair)|forehead (?:against|to) (?:yours|hers|his|mine)|on (?:your|my) lap|(?:you|me|her|him) against the wall|(?:pull|take|slip|slide)s? (?:off )?(?:your|my|her|his) $WEAR|\\bI want you(?: so much| so badly| now)?(?=\\s*(?:[.!…*]|$))|come to bed|hold(?:s|ing)? (?:you|me) (?:tight|close)|nibbl\\w* (?:on |at )?(?:your|my)|hand and (?:don't|do not|won't) let go", RegexOption.IGNORE_CASE)
    fun near(t: String) = NEAR.containsMatchIn(t) || CLOSER.containsMatchIn(t)
    private val AFTER = Regex("danach|hinterher|afterwards|schlaf(?:en|e)? (?:wir|ein)|einschlafen|fall asleep|am (?:nächsten )?morgen|next morning|außer atem|aufwachen|wake up|gute nacht|schlaf gut|good ?night|sleep well", RegexOption.IGNORE_CASE)
    private val POWER = Regex("fessel|gefesselt|seidenband|augenbinde|blindfold|\\btie[ds]? (?:me|you|up)|befiehl|befehl|gehorch|\\bobey|unterwerf|submi(?:t|ssive)|dominan|\\bknie(?: dich)? (?:nieder|hin)|kneel", RegexOption.IGNORE_CASE)

    /** One thing to look at per turn, so no two answers are built alike. */
    private val EYES = listOf(
        "die Stimme: was sie sagt, was sie verschluckt, wie sie leiser wird. Mindestens ein Satz wörtliche Rede, der nur von ihr kommen kann",
        "die Hände: was sie tun, bevor der Kopf es erlaubt, und wo sie innehalten",
        "die Zeit: ein einziger Augenblick, langsam erzählt, kurz bevor etwas geschieht",
        "der Ort: etwas in diesem Raum mischt sich ein (Kälte am Boden, Regen, eine knarrende Diele, das Licht)",
        "das Ungeschickte: etwas klemmt, kitzelt oder geht schief, und das Lachen bringt beide näher",
        "das Eingeständnis: etwas, das sie noch nie jemandem gesagt oder gezeigt hat, klein und genau",
        "die Antwort des Körpers: Atem, Gänsehaut, Herzschlag, Wärme, ein Zittern, das sie nicht versteckt",
        "das Wollen: was sie sich gerade wünscht, und ob sie es sagt, zeigt oder dich raten lässt",
        "der Geruch und der Geschmack: etwas, woran man genau diese Figur im Dunkeln erkennen würde",
        "der Stoff: was sie trägt, wie es sich anfühlt, welcher Knopf sich wehrt, was sie anbehält",
        "der Blick: wohin sie schaut, wann sie wegsieht, was sie sieht, wenn sie dich ansieht",
        "das Necken: sie hält etwas zurück, das du willst, und genießt es, dass du es merkst",
        "die Geräusche: was man hört, wenn keiner redet, und welcher Laut ihr entwischt, den sie lieber behalten hätte",
        "das Gewicht: wer sich anlehnt, wer hält, wo etwas nachgibt, und wie es ist, gehalten zu werden",
        "das Merken: sie tut etwas genau so, wie du es vorhin mochtest, ohne ein Wort darüber",
        "der Umweg: sie lässt eine Stelle aus, an die beide denken, und kommt erst später darauf zurück",
        "das Haar, der Nacken, die Schläfe: ein kleiner Ort, über den sonst niemand schreibt, und was dort alles geschehen kann",
        "der Mut: etwas, das sie sich eben noch nicht getraut hätte, und woran man merkt, dass sie jetzt anders ist")

    /** What the player can say about themselves beforehand: stored in German like other prompt words, the second one is shown. */
    val WISHES get() = listOf("langsames Necken" to tr("Langsames Necken", "Slow teasing"), "umworben werden" to tr("Umworben werden", "Being courted"), "selbst führen" to tr("Selbst führen", "Taking the lead"), "geführt werden" to tr("Geführt werden", "Being led"),
        "Kosenamen" to tr("Kosenamen", "Pet names"), "Flüstern" to tr("Flüstern", "Whispering"), "Lob" to tr("Lob", "Praise"), "freches Mundwerk" to tr("Freches Mundwerk", "A cheeky mouth"), "Kräftemessen" to tr("Kräftemessen", "Tests of strength"), "gespielte Eifersucht" to tr("Gespielte Eifersucht", "Playful jealousy"),
        "verbundene Augen" to tr("Verbundene Augen", "Blindfolds"), "Fesselspiele" to tr("Fesselspiele", "Being tied up"), "Rollenspiel" to tr("Rollenspiel", "Role play"), "fast ertappt werden" to tr("Fast ertappt werden", "Nearly being caught"), "Blickkontakt" to tr("Blickkontakt", "Eye contact"), "langsames Ausziehen" to tr("Langsames Ausziehen", "Undressing slowly"), "warten müssen" to tr("Warten müssen", "Being made to wait"), "Bisse und Kratzer" to tr("Bisse und Kratzer", "Bites and scratches"), "Grobheit" to tr("Grobheit", "Roughness"), "Kuscheln danach" to tr("Kuscheln danach", "Cuddling afterwards"))
    /** The same, sorted for the eye. */
    fun groups() = listOf(tr("Worte und Blicke", "Words and looks") to listOf("Kosenamen", "Flüstern", "Lob", "freches Mundwerk", "Blickkontakt"), tr("Tempo und Führung", "Pace and lead") to listOf("langsames Necken", "langsames Ausziehen", "warten müssen", "umworben werden", "selbst führen", "geführt werden"),
        tr("Spiele", "Games") to listOf("Rollenspiel", "Kräftemessen", "gespielte Eifersucht", "fast ertappt werden", "verbundene Augen", "Fesselspiele"), tr("Haut", "Skin") to listOf("Grobheit", "Bisse und Kratzer", "Kuscheln danach"))
    /** By which words one sees afterwards that something was part of it. */
    private val SIGNS = mapOf("langsames Necken" to "neck(?:t|st|end)|zögert es hinaus|noch nicht\\b|\\bteas(?:es|ing)|not yet", "Flüstern" to "flüster|haucht|whisper", "Lob" to "\\bso schön\\b|gut gemacht|perfekt|wunderschön|so beautiful|well done|perfect", "Kosenamen" to "liebling|liebste[rs]?\\b|schätzchen|mein herz|darling|sweetheart|my love",
        "freches Mundwerk" to "\\bfrech|grinst|unverschämt|cheeky|smirk|shameless", "geführt werden" to "bleib so|halt still|sieh mich an|komm her|hold still|look at me|come here|stay like that", "Kräftemessen" to "\\bringt|\\bringen\\b|drückt dich|hält dich fest|wrestle|pins you", "verbundene Augen" to "augenbinde|augen verbunden|blindfold",
        "Fesselspiele" to "fessel|gebunden|seidenband|\\btied\\b|\\brope", "fast ertappt werden" to "schritte (?:im|auf dem|vor)|klopft es|jemand kommt|footsteps|knock at", "gespielte Eifersucht" to "eifersüchtig|jealous", "Blickkontakt" to "augen offen|lässt (?:dich|deinen blick) nicht aus|eyes open|holds your gaze", "langsames Ausziehen" to "knopf (?:für|um|nach) knopf|streift (?:sich |dir )?langsam|button (?:by|after) button", "warten müssen" to "lässt dich warten|erst wenn ich|makes you wait|not until i\\b", "Bisse und Kratzer" to "\\bbeißt\\b|\\bbiss\\b|fingernägel|\\bbites?\\b|fingernails", "Kuscheln danach" to "kuschel|decke über|in deinem arm|an deine schulter|snuggl|cuddl").mapValues { Regex(it.value, RegexOption.IGNORE_CASE) }
    /** After a love scene: what was part of it and hasn't been given a yes or a no, so that it can be remembered. Nothing during it. */
    fun wasPart(turns: List<ChatMessage>, p: Profile): List<String> { if (!Grown.sensual(p) || at(turns, p.filters.safeword) != At.AFTER) return emptyList(); val told = turns.takeLast(24).filter { it.role == "assistant" }.joinToString("\n") { it.text }
        return SIGNS.filter { (k, r) -> k !in p.filters.likes && r.containsMatchIn(told) }.keys.take(4) }
    /** Tapped: nothing said → gladly → never → nothing said. */
    fun tapped(m: Map<String, Boolean>, key: String) = when (m[key]) { null -> m + (key to true); true -> m + (key to false); false -> m - key }
    /** Written by hand: a no always counts; a yes only where a scene may be open about it, and never with anything childlike in it. */
    fun added(m: Map<String, Boolean>, text: String, yes: Boolean) = m + text.split(',').map { it.trim().take(60) }.filter { it.isNotEmpty() && !(yes && Grown.youngWords(it)) }.associateWith { yes }
    fun wishes(f: Filters): String { val own = WISHES.map { it.first }.toSet(); val yes = f.likes.filter { (k, v) -> v && (k in own || f.romance >= Filters.EXPLICIT) && !Grown.youngWords(k) }.keys; val no = f.likes.filterValues { !it }.keys
        return (if (no.isEmpty()) "" else "NIEMALS, auch nicht angedeutet oder als Vorschlag: ${no.joinToString()}. Kam etwas davon eben noch vor, hört es mit dieser Antwort auf, beiläufig, ohne Nachfrage und ohne es zu erwähnen; das geht auch vor einer Angewohnheit der Figur. " + (if ("Kosenamen" in no) "Kosenamen sind auch gewohnte wie „Schatz“ oder „Kleiner“: Nenn den Spieler nur beim Namen. " else "")) + if (yes.isEmpty()) "" else "Der Spieler mag: ${yes.joinToString()}. Das ist keine Liste zum Abarbeiten: höchstens eines davon, wenn es sich ergibt und zur Figur passt. " }

    /** What somebody would say to the same list, read from their sliders: gladly, never, or nothing said. Their own words about closeness count more: what those touch is left to them. */
    fun hers(c: Character): Map<String, Boolean> {
        fun v(k: String) = c.traits[k] ?: 0
        val m = linkedMapOf<String, Boolean>(); 
        fun yes(vararg k: String) = k.forEach { if (it !in m) m[it] = true }
        fun no(vararg k: String) = k.forEach { m[it] = false }
        if (v("intim") >= 4) yes("selbst führen"); if (v("intim") <= -4) yes("geführt werden"); if (v("humor") >= 4) yes("freches Mundwerk", "Rollenspiel"); if (v("liebevoll") >= 4) yes("Kosenamen", "langsames Necken"); if (v("fuersorge") >= 4) yes("Kuscheln danach", "Lob")
        if (v("extro") <= -6) yes("Flüstern", "umworben werden"); if (v("extro") >= 10) yes("fast ertappt werden"); if (v("aggression") >= 4 || v("impulsiv") >= 6) yes("Kräftemessen"); if (v("impulsiv") >= 5 && v("dominant") >= 5) yes("gespielte Eifersucht")
        if (v("dominant") >= 5 || v("liebevoll") >= 6) yes("Blickkontakt"); if (v("extro") >= 6) yes("langsames Ausziehen"); if (v("intim") <= -6) yes("warten müssen"); if (v("aggression") >= 6 || v("impulsiv") >= 8) yes("Bisse und Kratzer")
        if (v("aggression") <= -5) no("Grobheit", "Bisse und Kratzer"); if (v("extro") <= -10) no("fast ertappt werden"); if (v("humor") <= -6) no("Rollenspiel")
        // Nobody is without a taste: two more, always the same ones for the same person.
        val soft = listOf("Flüstern", "langsames Necken", "umworben werden", "verbundene Augen", "Kuscheln danach", "Lob"); val seed = c.id.hashCode(); yes(soft[Math.floorMod(seed, soft.size)], soft[Math.floorMod(seed / 7 + 2, soft.size)])
        val own = c.categories[CLOSE_KEY].orEmpty().ifBlank { Templates.close(c.fromTemplate) }.lowercase(); return m.filterKeys { k -> k.split(' ').filter { it.length > 4 && it !in listOf("werden", "selbst", "danach") }.none { own.contains(it.lowercase().take(4)) } } }
    /** What both would say yes to. */
    fun shared(f: Filters, c: Character): List<String> = hers(c).let { h -> f.likes.filter { (k, v) -> v && h[k] == true }.keys.toList() }
    /** The same as shown to the player. */
    fun sharedNames(f: Filters, c: Character): List<String> = WISHES.toMap().let { n -> shared(f, c).map { n[it] ?: it } }
    /** Everything that is off the table for one of the two. */
    fun never(f: Filters, c: Character): Set<String> = (f.likes.filterValues { !it }.keys + hers(c).filterValues { !it }.keys)
    /** What somebody does when they want something themselves. */
    private val WANTS = mapOf("langsames Necken" to "{N} hält die Hand des Spielers fest und verlangt, dass er sich Zeit lässt", "umworben werden" to "{N} will umworben werden und verlangt etwas dafür: ein ehrliches Wort, eine Geschichte, eine kleine Mühe", "selbst führen" to "{N} nimmt dem Spieler die Führung ab und sagt, wie es jetzt weitergeht",
        "geführt werden" to "{N} will gerade nichts entscheiden und sagt dem Spieler geradeheraus, dass er führen soll", "Kosenamen" to "{N} probiert einen Kosenamen an ihm aus und will wissen, wie er {N} nennt, wenn niemand zuhört", "Flüstern" to "{N} zieht ihn dicht ans Ohr und flüstert einen eigenen Wunsch", "Lob" to "{N} will hören, was genau dem Spieler an {N} gefällt, und lässt keine Ausrede gelten",
        "freches Mundwerk" to "{N} sagt etwas Unverschämtes und will eine ebenso unverschämte Antwort", "Rollenspiel" to "{N} schlägt vor, für den Abend jemand anderes zu sein, und fängt gleich damit an", "Kräftemessen" to "{N} fordert den Spieler heraus: wer zuerst nachgibt, verliert", "gespielte Eifersucht" to "{N} will wissen, wen der Spieler heute noch so angesehen hat, halb im Spaß",
        "verbundene Augen" to "{N} schlägt vor, dass einer von beiden die Augen zumacht, und sagt, wer", "fast ertappt werden" to "{N} will genau hier bleiben, wo jeden Moment jemand kommen könnte, und hat Spaß daran",
        "Blickkontakt" to "{N} verlangt, dass beide die Augen offen lassen, egal was geschieht, und sagt, was darin zu sehen ist", "langsames Ausziehen" to "{N} zieht etwas aus, quälend langsam, und verbietet dem Spieler zu helfen", "warten müssen" to "{N} will, dass der Spieler {N} warten lässt, und hält es dann doch kaum aus", "Bisse und Kratzer" to "{N} setzt die Zähne an die Schulter des Spielers, nur leicht, und fragt mit einem Blick, ob es mehr sein darf")
    /** Words that hurry somebody along. */
    private val HURRY = Regex("(?<!\\p{L})(?:mach schon|jetzt mach|nun mach|stell dich nicht so an|hab dich nicht so|zier dich nicht|ich will aber|du willst es doch|sei nicht so|come on already|hurry up|don't be such|you know you want)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** What lies between the two of them right now: hurt feelings from the last few answers. */
    fun sore(turns: List<ChatMessage>, name: String = "") = turns.filter { it.role == "assistant" }.takeLast(5).sumOf { it.affection + (it.bond[name] ?: 0) } <= -2
    /** Being close is no reason to stop being somebody: what they want themselves, how fast, and what they'd rather not. One thing per answer. */
    fun will(turns: List<ChatMessage>, f: Filters, who: Character, at: At): String { val n = who.name.callName(); val said = turns.lastOrNull { it.role == "user" }?.text.orEmpty(); val turn = turns.count { it.role == "assistant" }
        fun v(k: String) = who.traits[k] ?: 0
        val head = "EIGENER WILLE: $n macht nicht einfach mit, was der Spieler tut. "
        if (Backbone.pressed(turns)) return head + "$n hat eben etwas abgelehnt, und der Spieler versucht es noch einmal. Es bleibt beim Nein: Genau das geschieht nicht, auch nicht halb, auch nicht zum Spaß. $n rückt ein Stück ab, sagt es kürzer als vorhin, und näher wird es erst wieder, wenn $n es von sich aus will. "
        if (HURRY.containsMatchIn(said)) return head + "Der Spieler drängelt, und das kühlt $n sofort ab: $n hält inne, nimmt seine Hand weg und sagt, dass es so nicht geht. Kein Nachgeben, kein Trostkuss. "
        if (at != At.AFTER && sore(turns, who.name)) return head + "Zwischen euch steht noch etwas: Der Spieler hat $n eben erst gekränkt, und eine Berührung macht das nicht ungeschehen. $n geht NICHT darauf ein, sondern sagt, was wehgetan hat. Erst wenn das wirklich geklärt ist, darf es wieder nah werden. "
        if (at == At.AFTER) return if (turn % 2 == 0) "" else "EIGENER WILLE: $n sagt in einem Satz, was davon gut war und was beim nächsten Mal anders sein soll, ohne Schmeichelei und ohne Urteil. "
        // Stubborn, not sour: every third answer in the middle of it belongs to nothing but the two of them.
        if (at == At.THERE && turn % 3 == 2) return ""
        val wants = hers(who).filter { (k, yes) -> yes && f.likes[k] != false && k != "Kuscheln danach" }.keys.toList(); val want = if (wants.isEmpty()) "" else wants[Math.floorMod(turn / 4 + who.id.hashCode(), wants.size)]
        val leads = f.likes["selbst führen"] == true && f.likes["geführt werden"] != true || f.likes["geführt werden"] == false
        val fast = v("impulsiv") + v("initiative") / 2; val slow = v("extro") <= -6 || v("initiative") <= -6
        return head + when (Math.floorMod(turn + who.id.hashCode(), 4)) {
            0 -> if (want.isEmpty()) "$n will gerade etwas Bestimmtes und sagt es, bevor der Spieler weitermacht. " else "$n will jetzt selbst etwas: ${WANTS[want]?.replace("{N}", n) ?: want}. Das geschieht in der ersten Hälfte der Antwort, in eigenen Worten, und ist wichtiger als eine Antwort auf das, was der Spieler tat. "
            1 -> when (Math.floorMod(turn / 4 + who.nights.size, 3)) { 0 -> "Etwas daran, wie der Spieler es macht, gefällt $n nicht ganz: $n sagt es ohne Entschuldigung, und auch, wie es besser ist. "
                1 -> "$n nimmt die Hand des Spielers und legt sie woanders hin, dorthin, wo $n sie haben will, und sagt in drei Wörtern, warum. "
                else -> "$n hört mittendrin auf, weil etwas anderes gerade wichtiger ist (ein Gedanke, ein Geräusch, eine Frage, die schon lange wartet), und kommt erst danach von selbst zurück. " }
            2 -> if (slow) "$n bestimmt das Tempo: bleibt an dieser Stelle, bis es sich richtig anfühlt, und lässt sich davon nicht weglocken. " else if (fast >= 6) "$n hat keine Geduld mehr und sagt es; der nächste Schritt kommt von $n, sobald der Spieler ein Zeichen gibt. " else "$n überlegt es sich anders als erwartet: ein Schritt zurück, ein Blick, und erst dann der eigene, den der Spieler nicht vorgeschlagen hat. "
            else -> if (leads) "$n überlässt dem Spieler die Führung nur, solange es gefällt, und stellt eine Bedingung, die ernst gemeint ist. " else "$n widerspricht dem Spieler in einer Kleinigkeit und behält dabei recht; Zärtlichkeit und Eigensinn gehen zusammen. " } + "Das MUSS schon der ERSTE gesprochene Satz zeigen, nicht nur eine Geste und nicht erst am Schluss; danach wird es nicht zurückgenommen. $n zuckt nicht zusammen, ist nicht überrascht, nicht verlegen und nicht sprachlos: $n wusste, was kommt. " }
    /** Right afterwards nobody is the same: how this one is then, and one small thing that happens. The first answer shows it, later ones let it settle. */
    /** The first word on the day after: how they are about it (by shame first, then by nature) and one thing left over from the night. */
    fun morning(who: Character, seed: Long): String { val n = who.name.callName(); val shame = Shame.of(who); fun v(k: String) = who.traits[k] ?: 0
        val ways = when { shame >= 60 -> listOf("$n redet sehr ausführlich über etwas völlig Belangloses und verrät sich dabei mit einem einzigen Wort", "$n ist auffällig höflich, fast förmlich, und hält es genau zwei Sätze lang durch", "$n fängt dreimal an und sagt dann doch nur die Hälfte")
            v("humor") >= 4 -> listOf("$n erstattet Bericht über die Schäden der Nacht, wie ein Versicherungsschreiber", "$n verlangt Ersatz für etwas Lächerliches und meint etwas ganz anderes")
            v("aggression") >= 4 || v("dominant") >= 5 -> listOf("$n tut, als sei nichts gewesen, und hat trotzdem schon Frühstück für zwei", "$n stellt eine knappe Forderung, und die Forderung ist: noch einmal")
            v("fuersorge") >= 4 || v("liebevoll") >= 4 -> listOf("$n will zuerst wissen, wie der Spieler geschlafen hat, und erst danach alles andere", "$n hat sich etwas gemerkt, das der Spieler im Halbschlaf gesagt hat")
            shame < 25 -> listOf("$n sagt ohne jede Verlegenheit, was am besten war, in genau einem Satz", "$n ist unverschämt gut gelaunt und lässt jeden raten, warum")
            else -> listOf("$n ist weicher als sonst und merkt es selbst zu spät", "$n fragt etwas, das $n vor dieser Nacht nie gefragt hätte") }
        val left = listOf("ein Kleidungsstück des Spielers liegt noch bei $n, und zurück gibt es das nicht einfach so", "ein Knopf fehlt", "die Nachbarschaft hat heute auffällig freundlich gegrüßt", "die Kerze ist bis auf den Tisch heruntergebrannt", "$n riecht den Spieler noch am eigenen Kragen", "$n hat verschlafen, zum ersten Mal seit Jahren", "ein blauer Fleck von der Bettkante, über den beide lachen dürfen")
        return "${ways[Math.floorMod(seed, ways.size.toLong()).toInt()]}. Liegen geblieben ist: ${left[Math.floorMod(seed / 7, left.size.toLong()).toInt()]}." }
    fun after(who: Character, turns: List<ChatMessage>): String { val n = who.name.callName(); val seed = who.nights.size + who.id.hashCode()
        fun v(k: String) = who.traits[k] ?: 0
        val since = turns.filter { it.role == "user" }.takeLast(6).count { AFTER.containsMatchIn(it.text) }
        val way = when { v("extro") <= -6 -> listOf("$n wird still und bleibt trotzdem ganz nah; Reden kommt später", "$n braucht einen Augenblick für sich, sagt das auch und kommt von selbst zurück", "$n sagt nur einen einzigen Satz, und der wiegt mehr als alles vorher", "$n sortiert irgendetwas Kleines im Raum, bis die Hände wieder ruhig sind, und kriecht dann ohne ein Wort zurück unter die Decke")
            v("aggression") >= 4 || v("dominant") >= 5 -> listOf("$n tut sachlich, deckt den Spieler dabei aber sehr sorgfältig zu", "$n behauptet, gleich aufzustehen, und tut es nicht", "$n erteilt einen Befehl, und der lautet: liegen bleiben", "$n gibt nicht zu, dass das eben etwas bedeutet hat, und fragt zu beiläufig, ob der Spieler morgen auch hier ist")
            v("humor") >= 4 -> listOf("$n macht einen Witz, muss selbst zuerst lachen und meint den nächsten Satz dann ernst", "$n vergibt Noten für etwas völlig Nebensächliches und wird danach leise", "$n erzählt den Hergang nach wie ein Marktschreier, bis ein Detail zu nah kommt und die Stimme kippt", "$n plant laut, wie man das alles dem Nachbarn erklärt, falls er fragt")
            v("fuersorge") >= 4 || v("liebevoll") >= 4 -> listOf("$n fragt, ob alles gut ist, und hört bei der Antwort wirklich zu", "$n bringt etwas zu trinken und will dafür etwas Ehrliches hören", "$n reibt dem Spieler die verspannte Schulter und erzählt dabei von einem Menschen, für den $n das früher auch getan hat", "$n lässt sich diesmal selbst versorgen und muss sich sichtlich daran gewöhnen")
            else -> listOf("$n redet auf einmal von etwas ganz anderem, das wichtiger ist, als es klingt", "$n sieht den Spieler lange an und sagt nicht, warum", "$n stellt eine Frage, die viel zu groß für diese Uhrzeit ist, und will trotzdem eine Antwort", "$n gibt zu, vorhin an einer Stelle unsicher gewesen zu sein, und sagt, an welcher", "$n fängt an, den nächsten Tag zu planen, und merkt mitten im Satz, dass der Spieler darin schon vorkommt") }
        val thing = listOf("etwas ist heruntergefallen, und keiner weiß, wann", "draußen ist es später, als beide dachten", "einer von beiden hat gewaltigen Hunger", "$n findet etwas vom Spieler im eigenen Haar oder an der eigenen Kleidung", "eine alte Narbe, und zum ersten Mal die Geschichte dazu", "die Decke reicht nur für einen", "ein Strumpf ist verschwunden und taucht an einem Ort auf, den keiner erklären kann", "der Tee von vorhin ist kalt, und getrunken wird er trotzdem", "jemand ist kitzlig, und das weiß der andere jetzt", "beide wollen gleichzeitig etwas sagen, und keiner fängt an", "auf der Haut ist der Abdruck einer Falte, eines Knopfes oder einer Hand geblieben")
        return if (since > 1) "$n ist inzwischen zur Ruhe gekommen: Das Gespräch darf jetzt irgendwohin gehen, wo es vorher nicht hingekommen wäre. " else "So ist $n danach: ${way[Math.floorMod(seed, way.size)]}. Und eine Kleinigkeit gehört dazu: ${thing[Math.floorMod(seed, thing.size)]}. " }
    /** On the road a scene is not a bedroom scene: what lies behind the two of them and where they are plays along, one thing a page. */
    private val ROAD = listOf("Was die beiden heute überstanden haben, steckt noch in den Knochen: ein blauer Fleck, zitternde Hände, das Lachen danach. {N} spricht davon nur halb",
        "Der Ort spielt mit: sein Licht, sein Geräusch, etwas, das drückt, zieht oder knarrt und worüber man lachen muss",
        "Die Rüstung, der Rucksack, die Waffe: etwas davon ist im Weg, und wie {N} es ablegt (oder in Reichweite behält), sagt mehr als ein Satz",
        "{N} hat eben erst, auf den letzten Seiten, etwas am Spieler gesehen, das vorher nicht da war, und sagt jetzt, was",
        "Morgen geht es weiter, und keiner weiß, wohin das führt. {N} entscheidet, ob das ein Grund ist zu warten oder ein Grund, es nicht zu tun")
    fun road(turns: List<ChatMessage>, who: Character): String { val n = who.name.callName(); val turn = turns.count { it.role == "assistant" }; val on = at(turns)
        return if (on == At.AFTER) after(who, turns) else "UNTERWEGS: ${ROAD[Math.floorMod(turn + who.id.hashCode(), ROAD.size)].replace("{N}", n)}. $n hat eigene Sätze in dieser Szene, mindestens zwei, und klingt darin wie immer. Gemeinsame Erinnerungen nur, wenn sie hier wirklich erzählt wurden; nichts dazuerfinden, was der Spieler früher getan haben soll. " }
    /** How ashamed they still are, and what their skin has to tell. */
    private fun skin(who: Character, turns: List<ChatMessage>) = Shame.scene(who, deep(turns)) + BodyMod.near(who, turns.filter { it.role == "assistant" }.map { it.text }, turns.count { it.role == "assistant" })
    /** What they bring along themselves, for a scene. */
    fun taste(f: Filters, c: Character): String { val both = shared(f, c); val no = hers(c).filterValues { !it }.keys - f.likes.filterValues { !it }.keys; val n = c.name.callName()
        return (if (both.isEmpty()) "" else "Das mögt ihr BEIDE: ${both.joinToString()}. ") + if (no.isEmpty()) "" else "$n selbst will nicht: ${no.joinToString()}; wird es vorgeschlagen, sagt $n das freundlich und bietet etwas anderes an. " }

    /** In an adventure: the taste of the one it is about, but only while there is a love scene at all. [note]: what [note] gave. */
    fun withTaste(note: String, f: Filters, who: Character?, turns: List<ChatMessage> = emptyList()) = if (note.isEmpty() || who == null || Agreed.HERS in note) note else if (who.affection >= 40 && Nights.mustAsk(who, turns, f.safeword)) Nights.question(who) else note + (if (who.nights.lastOrNull()?.stopped == true) Nights.note(who, turns) else "") + (if (who.affection < 40) "${who.name.callName()} steht dem Spieler noch nicht so nah: höchstens ein Knistern, der Rest braucht Zeit. " else taste(f, who) + (if (turns.isEmpty()) "" else (if (at(turns, f.safeword) == At.AFTER) "" else skin(who, turns)) + road(turns, who) + will(turns, f, who, at(turns, f.safeword))))

    private val WORDS = listOf("Wortwahl: so, wie {N} auch sonst redet; Schüchterne reden anders als Freche. ", "Wortwahl: zärtlich und warm, auch wenn es deutlich wird; nichts Derbes. ",
        "Wortwahl: geradeheraus, einfache klare Wörter, keine Umschreibungen. ", "Wortwahl: derb und dreckig, auch in dem, was {N} dabei sagt; frech, nie abwertend, solange es nicht ausdrücklich gewünscht ist. ")
    private val PACE = listOf("Mal schneller, mal ganz still: kurze Sätze, wenn es dringend wird, lange, wenn ihr Zeit habt. ", "Tempo: langsam. Auskosten, hinhalten, innehalten; pro Antwort nur ein kleines Stück weiter. ", "Tempo: ungeduldig. Kein langes Vorspiel, kurze Sätze, es geht voran, aber nie über ein Zögern hinweg. ")
    /** The choices as shown, in the order of [Filters.words] and [Filters.pace]. */
    val WORD_NAMES get() = listOf(tr("Wie die Figur", "Like them"), tr("Zärtlich", "Tender"), tr("Direkt", "Plain"), tr("Derb", "Dirty"))
    val LENGTH_NAMES get() = listOf(tr("Normal", "Normal"), tr("Kurz", "Short"), tr("Ausführlich", "At length"))
    private val LENGTH = listOf("Zwei bis vier kurze Absätze. ", "Kurz: ein bis zwei Absätze, höchstens 90 Wörter, dafür jeder Satz ein Treffer. ", "Ausführlich: fünf bis sieben Absätze. Mehr Platz heißt genauer hinsehen, nicht mehr Schritte: Es geschieht nicht mehr als sonst, nur näher, mit Sinnen, Gedanken und Worten dazwischen. ")
    val PACE_NAMES get() = listOf(tr("Wie es kommt", "As it comes"), tr("Langsam", "Slow"), tr("Ungeduldig", "Eager"))

    /** A line pinned as a favourite, or one that got a heart, in a moment like this: that went down well. */
    fun pleased(turns: List<ChatMessage>, who: Character?, open: Boolean = false): String { if (who == null) return ""
        val hearts = turns.filter { it.role == "assistant" && it.mark in HEARTS && near(it.text) && (open || !it.adult) }.map { it.text }; val pins = who.moments.map { it.substringAfter(": ") }.filter { near(it) }
        val l = (pins + hearts).map { it.replace("*", "").replace(Regex("\\s+"), " ").trim().take(130) }.distinct().takeLast(3); return if (l.isEmpty()) "" else "Das ist beim Spieler gut angekommen (den Ton und die Art treffen, NIE den Wortlaut wiederholen): ${l.joinToString(" | ") { "»$it«" }}. " }
    private val HEARTS = setOf("❤️", "❤", "🔥", "😍", "🥰", "😘", "💛")

    private const val TALE = "Der Erzähler lässt den beiden diesen Augenblick: kein Überfall, kein Auftrag, kein Bote, keine Probe, kein Ortswechsel, solange der Spieler bleibt. Andere Begleiter sind gerade nicht dabei oder ziehen sich zurück. Die drei OPTION-Zeilen gehören in diesen Moment: eine zärtliche, eine freche, eine, die langsamer macht oder aufhört. Im <state> ändert sich dabei fast nichts."
    private const val LATER = "<later> darf ein frecher oder zärtlicher Zettel sein, der auf diesen Moment anspielt, ohne ihn auszusprechen: Er könnte jemandem über die Schulter gelesen werden."
    /** Between two people who are close, the note for later may tease now and then, also after quite ordinary talk. */
    fun later(p: Profile, who: Character, turn: Int): String = if (!Grown.sensual(p) || who.affection < 60 || turn % 3 != 0) "" else " | $LATER".replace("diesen Moment", "euch beide")
    /** How close two of them are on this page; nothing for somebody who does not want such scenes. */
    fun tender(turns: List<ChatMessage>, p: Profile): At = if (Grown.sensual(p)) at(turns, p.filters.safeword) else At.NONE
    /** In an adventure: while two of them are close, the tale leaves its surprises for another page. */
    fun undisturbed(turns: List<ChatMessage>, p: Profile) = Grown.sensual(p) && at(turns, p.filters.safeword).let { it == At.THERE || it == At.AFTER }

    /** In an adventure, on the first page after two of them had time for each other: the rest come back, and they are not stupid. [p] through [Grown.cast]. */
    fun others(comps: List<Character>, p: Profile, turns: List<ChatMessage>): String { val t = turns.filter { it.role != "image" }; if (!Grown.sensual(p) || t.size < 5 || app.velthar.ai.Prompts.signal(t.last().text, p.filters.safeword) >= 2 || at(t, p.filters.safeword) != At.NONE) return ""
        if (at(t.dropLast(2), p.filters.safeword).let { it != At.THERE && it != At.AFTER }) return ""
        val here = comps.filter { !it.dead && !it.isPlayer }; val lately = t.takeLast(10).joinToString("\n") { it.text }; val with = here.filter { it.kindOf == Kind.HUMAN }.maxByOrNull { c -> lately.split(c.name.callName()).size * 1000 + c.affection } ?: return ""; val w = with.name.callName()
        val seed = t.size; fun pick(l: List<String>) = l[Math.floorMod(seed + l.size, l.size)]
        val said = here.filter { it.id != with.id }.sortedByDescending { it.affection }.take(2).map { c -> val n = c.name.callName(); val shame = Shame.of(c)
            fun v(k: String) = c.traits[k] ?: 0
            when {
            c.kindOf == Kind.PET -> pick(listOf("$n schnuppert auffällig lange erst am Spieler, dann an $w", "$n bringt stolz ein Kleidungsstück an, das dort nicht hingehört, wo es lag"))
            shame >= 60 -> pick(listOf("$n sieht die beiden nicht an, und zwar so gründlich, dass es jeder merkt", "$n hat angeblich nichts gehört und sagt das, bevor jemand fragt"))
            c.affection >= 65 && (v("impulsiv") >= 5 || v("dominant") >= 5) -> pick(listOf("$n geht heute ganz zufällig auf der anderen Seite des Spielers und gibt den Platz nicht her", "$n fordert $w bei der nächsten Kleinigkeit zum Wettstreit heraus und weiß selbst, warum"))
            c.affection >= 65 && v("humor") < 4 -> pick(listOf("$n ist eine Spur stiller als sonst, gönnt es den beiden trotzdem und braucht dafür genau einen Satz", "$n fragt den Spieler etwas Belangloses, nur um neben ihm zu gehen"))
            c.affection < 0 -> "$n verdreht die Augen und will endlich weiter"
            shame < 25 || v("humor") >= 4 -> pick(listOf("$n hat eine Wette darauf laufen gehabt und verlangt jetzt den Gewinn", "$n lobt die Geräuschdämmung der Gegend", "$n hat extra laut gesungen und möchte dafür Dank"))
            else -> pick(listOf("$n hat zwei Becher mehr warm gestellt und sagt nichts dazu", "$n grinst in den Kragen und wechselt das Thema")) } }
        return if (said.isEmpty()) "" else " | DIE ANDEREN SIND WIEDER DA: Der Spieler und $w hatten eben Zeit für sich, und man sieht es ihnen an. ${said.joinToString(". ")}. $w reagiert darauf auf eigene Art. Zwei, drei Sätze insgesamt, mit Witz, ohne Streit und ohne zu erzählen, was war; niemand macht dem Spieler ein schlechtes Gewissen. Dann geht die Geschichte weiter." }
    /** Around the fire others are watching: what happens there stays a hint, the rest belongs to the two of them alone. [p] already through [Grown.cast]. */
    /** Everybody who spoke between two messages of the player counts as one answer: three jokes from the others don't end a kiss. */
    fun rounds(turns: List<ChatMessage>): List<ChatMessage> = turns.filter { it.role != "image" }.fold(mutableListOf()) { l, m -> if (m.role == "assistant" && l.lastOrNull()?.role == "assistant") l[l.lastIndex] = l.last().let { it.copy(text = it.text + "\n" + m.text) } else l += m; l }
    fun table(turns: List<ChatMessage>, p: Profile, who: List<Character> = emptyList()): String { val said = turns.lastOrNull { it.role == "user" }?.text.orEmpty()
        if (!Grown.sensual(p) || app.velthar.ai.Prompts.signal(said, p.filters.safeword) >= 2 || at(rounds(turns), p.filters.safeword) == At.NONE) return ""
        val near = who.filter { c -> said.contains(c.name.callName(), true) }.ifEmpty { listOfNotNull(who.firstOrNull { it.name == turns.lastOrNull { m -> m.role == "assistant" }?.speaker }) }
        val rest = who.filter { it !in near && it.kindOf != Kind.PET }.map { it to Shame.of(it) }; val shy = rest.filter { it.second >= 60 }.maxByOrNull { it.second }?.first?.name?.callName(); val bold = rest.filter { it.second < 25 }.minByOrNull { it.second }?.first?.name?.callName()
        val eyes = (if (shy == null) "" else " $shy wird schon vom Zusehen rot und findet plötzlich etwas sehr Wichtiges am eigenen Becher, Schuh oder Fell.") + (if (bold == null) "" else " $bold sagt laut, was alle denken, in einem einzigen trockenen Satz, und genießt es.")
        return " | KNISTERN AM FEUER: Jemand kommt dem Spieler gerade näher, und die anderen merken es. Blicke, halbe Sätze, eine Hand, die einen Moment zu lange liegen bleibt; mehr geschieht vor den anderen nicht. Nur wer dem Spieler wirklich nahesteht, geht darauf ein, und niemand wird dazu gedrängt. Die Übrigen necken kurz, schauen weg oder gehen Holz holen, jeder auf seine Art; Eifersucht darf man sehen, niemand macht daraus ein Drama.$eyes Will der Spieler mehr, schlägt die Figur vor, zu zweit wegzugehen (dafür ist der Chat unter vier Augen da)." }

    /** A first draft of somebody's closeness and limits from their sliders; [n] turns to the next one. Made on the phone, nothing is asked of a model. */
    fun draft(c: Character, n: Int): String {
        fun v(k: String) = c.traits[k] ?: 0
        fun pick(l: List<String>, by: Int) = l[Math.floorMod(n + by, l.size)]
        val first = when { v("initiative") >= 6 -> pick(listOf(tr("Macht den ersten Schritt und sieht dabei genau hin, ob du mitkommst.", "Makes the first move and watches closely whether you come along."), tr("Sagt geradeheraus, was gerade durch den Kopf geht, und wartet dann deine Antwort ab.", "Says outright what is on their mind, then waits for your answer.")), 0)
            v("initiative") <= -6 || v("extro") <= -10 -> pick(listOf(tr("Wartet auf den ersten Schritt und verrät sich vorher durch Kleinigkeiten.", "Waits for the first move and gives it away beforehand in small things."), tr("Braucht Zeit; wird erst still, dann mutig.", "Needs time; goes quiet first, then brave.")), 0)
            else -> pick(listOf(tr("Lässt sich gern bitten und bittet genauso gern.", "Likes to be asked and likes asking just as much."), tr("Kommt näher, bleibt stehen, kommt noch näher.", "Comes closer, stops, comes closer still.")), 0) }
        val lead = when { v("intim") >= 4 -> pick(listOf(tr("Führt gern, fragt aber vor jedem neuen Schritt.", "Likes to lead but asks before every new step."), tr("Gibt den Ton an und genießt es, wenn du widersprichst.", "Sets the tone and enjoys it when you talk back.")), 1)
            v("intim") <= -4 -> pick(listOf(tr("Gibt die Führung gern ab, sobald das Vertrauen da ist.", "Gladly hands over the lead once there is trust."), tr("Lässt sich führen und sagt dabei leise, was gefällt.", "Likes being led and says quietly what feels good.")), 1)
            else -> tr("Wer führt, wechselt mitten im Satz.", "Who leads changes in mid-sentence.") }
        val likes = when { v("humor") >= 4 -> pick(listOf(tr("Mag Neckereien und Lachen bis zuletzt.", "Likes teasing and laughter to the very end."), tr("Mag alberne Wetten, bei denen beide gewinnen.", "Likes silly bets that both of you win.")), 2)
            v("liebevoll") >= 4 || v("fuersorge") >= 4 -> pick(listOf(tr("Mag langsame Hände, geflüsterte Namen und danach festgehalten werden.", "Likes slow hands, whispered names and being held afterwards."), tr("Mag Wärme, lange Küsse und gemeinsam aufwachen.", "Likes warmth, long kisses and waking up together.")), 2)
            v("aggression") >= 4 || v("impulsiv") >= 6 -> pick(listOf(tr("Mag Kräftemessen, Ungeduld und eine Wand im Rücken.", "Likes tests of strength, impatience and a wall at their back."), tr("Mag Streit, der in einem Kuss endet.", "Likes an argument that ends in a kiss.")), 2)
            else -> pick(listOf(tr("Mag Andeutungen, Blicke quer durch den Raum und eine Stimme dicht am Ohr.", "Likes hints, looks across the room and a voice close to the ear."), tr("Mag Geduld, Kerzenlicht und Fragen, auf die man rot wird.", "Likes patience, candlelight and questions that make one blush."), tr("Mag Finger im Nacken und Sätze, die nicht zu Ende gehen.", "Likes fingers at the back of the neck and sentences that don't get finished.")), 2) }
        val never = pick(listOf(tr("Tabu: Spott über etwas gerade Gestandenes.", "Off limits: mocking something just confessed."), tr("Tabu: gedrängt werden; Schweigen heißt Nein.", "Off limits: being pushed; silence means no."), tr("Tabu: danach so tun, als wäre nichts gewesen.", "Off limits: pretending afterwards that nothing happened."), tr("Tabu: von hinten überrascht werden, Schmerz.", "Off limits: being surprised from behind, pain."), tr("Tabu: Publikum, Vergleiche mit anderen.", "Off limits: an audience, comparisons with others.")), c.name.length)
        return "$first $lead $likes $never" }

    private val LOVE = Regex("\\blieb(?:e|en|ste[rn]?)\\b|\\blove|sehn(?:e|sucht)|vermiss|\\bmiss you|\\blong(?:ing)? for|begehr|\\bdesire|\\bwill dich|\\bwant you|heute nacht|tonight|\\bherz|\\bheart|träum|\\bdream|\\bkissen|\\bpillow|war mir warm|got warm|letzten satz: ja|last sentence: yes|rot zu werden|without blushing|gestern nacht|since last night|auf dem weg zu dir|on my way to you|drei dinge, die ich mit dir|three things i have in mind", RegexOption.IGNORE_CASE)
    /** A love letter gets one back, in the same tone; an ordinary letter is answered as always. */
    fun letter(m: ChatMessage?, p: Profile, who: Character): String { val t = m?.takeIf { it.role == "user" }?.paper?.text ?: return ""
        if (p.filters.romance < 2 || !Grown.up(p) || who.affection < 40 || Grown.youngWords(t) || !(near(t) || LOVE.containsMatchIn(t)) || app.velthar.ai.Prompts.signal(t, p.filters.safeword) >= 2) return ""
        val then = who.nights.lastOrNull { n -> n.said.isNotBlank() && n.said in t || n.place.length > 3 && t.contains(n.place, true) }?.takeIf { Grown.sensual(p) }?.let { n -> "Er meint einen Abend, den es WIRKLICH gab" + (if (n.place.isBlank()) "" else " (${n.place})") + (if (n.said.isBlank()) "" else "; ${who.name.callName()} hat dort selbst gesagt: »${n.said}«") + ". Nicht abstreiten und nicht bezweifeln, sondern sich daran erinnern. " }.orEmpty()
        return " | LIEBESBRIEF: Es ist einer. $then${who.name.callName()} merkt es beim zweiten Satz und kann es nicht verbergen. Die Antwort ist ein eigener Brief, jetzt hastig oder umständlich geschrieben und dir zugesteckt. Er gehört unbedingt in DIESE Antwort, nicht nur erwähnt. Stolz und Spott dürfen sein, aber am Ende gewinnt die Zuneigung. WORTLAUT nur in <doc kind=\"Brief\" title=\"kurz\" by=\"${who.name.callName()}\">höchstens 90 Wörter</doc>, im selben Ton wie seiner und einen kleinen Schritt mutiger: ein Wunsch, eine Einzelheit, die nur euch gehört, und ein Satz, der offen bleibt. Ohne dieses <doc> ist die Antwort unvollständig, auch bei wortkargen Leuten: dann eben drei Zeilen. " +
            (if (p.filters.romance >= Filters.EXPLICIT) WORDS[p.filters.words.coerceIn(0, 3)].replace("{N}", who.name.callName()) else "Andeuten, nicht ausmalen. ") + wishes(p.filters) }
    /** How far something written may go, at the player's level. */
    fun ink(p: Profile, name: String) = (if (p.filters.romance >= Filters.EXPLICIT) WORDS[p.filters.words.coerceIn(0, 3)].replace("{N}", name) else "Andeuten, nicht ausmalen. ") + wishes(p.filters)
    /** First sentences for somebody who sits in front of an empty sheet. */
    val OPENINGS get() = listOf(tr("Ich schreibe dir das, weil ich es dir nicht ins Gesicht sagen kann, ohne rot zu werden: ", "I'm writing this because I can't say it to your face without blushing: "), tr("Seit gestern Nacht denke ich an genau eine Sache. ", "Since last night I've been thinking about exactly one thing. "),
        tr("Wenn du das hier liest, bin ich schon auf dem Weg zu dir, und ich habe nicht vor, viel zu reden. ", "By the time you read this I'm on my way to you, and I don't plan to talk much. "), tr("Drei Dinge, die ich mit dir vorhabe, und du darfst jedes davon streichen. Erstens: ", "Three things I have in mind for us, and you may cross out any of them. First: "))

    /** The first lines of an answer, when what they wrote is still lying there. */
    val REPLIES get() = listOf(tr("Dein Zettel liegt jetzt unter meinem Kissen, damit ihn keiner findet. ", "Your note is under my pillow now, so that nobody finds it. "), tr("Zu deinem letzten Satz: ja. Und ich hätte da noch einen Zusatz: ", "To your last sentence: yes. And I'd like to add something: "), tr("Ich habe es zweimal gelesen. Beim zweiten Mal war mir warm. ", "I read it twice. The second time I got warm. "))
    /** What the player likes, as the first line of a letter. */
    private val WISHED: Map<String, () -> String> = mapOf(
        "langsames Necken" to { tr("Ich will dich heute warten lassen. Nicht aus Bosheit, sondern weil ich weiß, wie du dann schaust. ", "I want you to wait tonight. Not out of spite, but because I know the look on your face. ") },
        "umworben werden" to { tr("Heute Nacht sollst du dir Mühe geben müssen. Ich sage Ja, nur nicht sofort. ", "Tonight you'll have to make an effort. I will say yes, just not at once. ") },
        "selbst führen" to { tr("Heute Nacht entscheide ich, und ein Wort von dir genügt, dann höre ich auf. Es fängt damit an, dass du die Tür abschließt. ", "Tonight I decide, and one word from you is enough to make me stop. It begins with you locking the door. ") },
        "geführt werden" to { tr("Heute Nacht will ich nichts entscheiden müssen. Sag mir, wo ich stehen soll. ", "Tonight I don't want to decide anything. Tell me where to stand. ") },
        "Kosenamen" to { tr("Es gibt einen Namen für dich, den ich bisher nur denke. Heute Nacht sage ich ihn dir ins Ohr. ", "There is a name for you that I have only thought so far. Tonight I'll say it into your ear. ") },
        "Flüstern" to { tr("Lies das hier leise. So leise, wie ich es dir heute Nacht ins Ohr sagen werde. ", "Read this quietly. As quietly as I'm going to say it into your ear tonight. ") },
        "Lob" to { tr("Sag mir heute Nacht, was ich gut mache. Ich tue so, als wäre es mir egal, und vergesse kein Wort. ", "Tell me tonight what I do well. I'll pretend not to care and forget not one word. ") },
        "freches Mundwerk" to { tr("Du redest zu viel. Ich hätte da eine Idee, und sie hat mit deinen Lippen zu tun. ", "You talk too much. I have an idea, and it has to do with your lips. ") },
        "Blickkontakt" to { tr("Heute Nacht machst du die Augen nicht zu. Ich will sehen, wann du aufhörst, so zu tun, als wärst du ruhig. ", "Tonight you don't close your eyes. I want to see when you stop pretending to be calm. ") },
        "langsames Ausziehen" to { tr("Heute Nacht trage ich das Hemd mit den neun Knöpfen. Ich habe vor, für jeden eine Minute zu brauchen, und du siehst nur zu. ", "Tonight I'm wearing the shirt with nine buttons. I plan to take a minute for each, and you only watch. ") },
        "warten müssen" to { tr("Lass mich heute Nacht warten. Ich werde schimpfen. Hör nicht darauf, außer ich sage unser Wort. ", "Make me wait tonight. I will complain. Take no notice, unless I say our word. ") },
        "Bisse und Kratzer" to { tr("Heute Nacht bin ich nicht zahm. Trag morgen etwas mit hohem Kragen. ", "Tonight I won't be tame. Wear something with a high collar tomorrow. ") },
        "Kräftemessen" to { tr("Revanche, heute Nacht. Wer zuerst nachgibt, verliert, und ich habe fest vor zu schummeln. ", "A rematch, tonight. Whoever gives in first loses, and I fully intend to cheat. ") },
        "gespielte Eifersucht" to { tr("Ich habe gesehen, wen du heute angelächelt hast. Heute Nacht hole ich mir das Lächeln zurück. ", "I saw who you smiled at today. Tonight I'm taking that smile back. ") },
        "verbundene Augen" to { tr("Bring heute Nacht ein Halstuch mit. Für deine Augen oder für meine, das losen wir aus. ", "Bring a scarf tonight. For your eyes or for mine, we'll draw lots. ") },
        "Fesselspiele" to { tr("Ich habe ein Seidenband gefunden, das für eine Schleife viel zu lang ist. Frag mich heute Nacht danach. ", "I found a silk ribbon that is far too long for a bow. Ask me about it tonight. ") },
        "Rollenspiel" to { tr("Heute Nacht kennen wir uns nicht. Ich klopfe, und du entscheidest, wen du hereinlässt. ", "Tonight we don't know each other. I'll knock, and you decide whom you let in. ") },
        "fast ertappt werden" to { tr("Heute Nacht, wenn im Haus alle schlafen, müssen wir sehr leise sein. Ich weiß nicht, ob ich das kann. ", "Tonight, when everybody in the house is asleep, we'll have to be very quiet. I'm not sure I can. ") },
        "Grobheit" to { tr("Heute Nacht musst du nicht vorsichtig mit mir sein. Ich sage dir, wenn es genug ist. ", "Tonight you don't have to be careful with me. I'll tell you when it's enough. ") },
        "Kuscheln danach" to { tr("Am meisten vermisse ich das Danach: deinen Arm, die Decke, kein einziges Wort. ", "What I'm longing for most is afterwards: your arm, the blanket, not a single word. ") })
    /** First lines that belong to these two: the answer to a note, their last evening, what the player likes and neither of them rules out; then the general ones. [p] already through [Grown.cast]. */
    fun starts(p: Profile, who: Character, turns: List<ChatMessage>, day: Long): List<String> { if (!Grown.up(p) || p.filters.romance < 2 || who.affection < 40) return emptyList()
        val n = who.nights.lastOrNull().takeIf { Grown.sensual(p) }; val no = never(p.filters, who)
        val evening = listOfNotNull(n?.said?.trim()?.takeIf { it.isNotEmpty() }?.let { tr("»$it« Das hast du gesagt, und seitdem träume ich davon, dass du es noch einmal sagst. ", "“$it” That is what you said, and since then I've been dreaming of you saying it again. ") }, n?.place?.trim()?.takeIf { it.isNotEmpty() }?.let { tr("Ich habe heute an unseren Abend gedacht ($it), und mein Herz war sofort wieder dort. ", "I thought of our evening today ($it), and my heart was back there at once. ") })
        val liked = if (!Grown.sensual(p)) emptyList() else p.filters.likes.filter { (k, v) -> v && k !in no }.keys.mapNotNull { WISHED[it] }.shuffled(kotlin.random.Random(day * 31 + who.id.hashCode())).take(3).map { it() }
        return (if (wrote(turns, who)) REPLIES else emptyList()) + evening + liked + OPENINGS }
    /** Something handwritten from them, and nothing said since: a letter or a note, not a contract or a sign. */
    fun wrote(turns: List<ChatMessage>, who: Character) = turns.lastOrNull()?.takeIf { it.role == "assistant" }?.paper?.let { (it.by.isBlank() || who.name.contains(it.by.callName(), true)) && Finds.kindOf(it.kind) in setOf(Finds.Kind.LETTER, Finds.Kind.NOTE) } == true
    /** A word to the director for the next answer only: key, what the chip says, what the model is told. */
    class Cue(val key: String, private val de: String, private val en: String, val told: String) { val name get() = tr(de, en) }
    val CUES = listOf(
        Cue("slow", "Langsamer", "Slower", "Bleib an genau dieser Stelle und dehne sie: kein neuer Schritt, nur das, was schon da ist, deutlicher und länger."),
        Cue("closer", "Näher", "Closer", "Ein Schritt weiter als eben, wenn {N} es auch will: weniger Abstand, weniger Umwege."),
        Cue("tease", "Neck mich", "Tease me", "{N} neckt: verspricht etwas, zögert es hinaus, macht einen Rückzieher im schönsten Moment und lässt den Spieler dafür etwas tun oder sagen. Spielerisch, nie kränkend; am Ende ist es näher als vorher, aber noch nicht da."),
        Cue("soft", "Sanfter", "Softer", "Alles wird leichter: weniger Druck, mehr Fingerspitzen, Pausen zwischen den Berührungen. {N} geht behutsam vor, aber nicht zögerlich, und merkt, was gerade das Leise auslöst."),
        Cue("firm", "Fester", "Firmer", "{N} greift entschlossener zu: fester Halt, klare Bewegungen, weniger Zurückhaltung. Kräftig, nie verletzend, nie gegen ein Zeichen des Spielers; ein kurzer Blick oder ein Wort zeigt, dass es beide so wollen."),
        Cue("ask", "Frag mich", "Ask me", "{N} hält kurz inne, ohne sich zu entfernen, und fragt leise, was der Spieler jetzt will: eine einzige genaue Frage zu diesem Augenblick, keine Liste und kein „Alles gut?“. Die Antwort endet mit ihr, und {N} wartet."),
        Cue("talk", "Mehr reden", "More talk", "Diesmal trägt die Stimme: mindestens die Hälfte ist wörtliche Rede, leise, frech oder ehrlich, und dazwischen nur, was sie auslöst."),
        Cue("feel", "Mehr Gefühl", "More feeling", "Weniger Handlung, mehr davon, was es {N} bedeutet und warum gerade jetzt; ein Geständnis darf dabei herausrutschen."),
        Cue("lead", "Führ du", "You lead", "{N} übernimmt jetzt: entscheidet, was als Nächstes geschieht, sagt es an und achtet dabei auf jedes Zeichen."),
        Cue("whisper", "Flüstern", "Whisper", "Ab jetzt nur leise: Was gesagt wird, wird geflüstert, dicht am Ohr, in kurzen Sätzen; zwischen den Worten hört man Atem, Stoff, das Haus. {N} sagt dabei etwas, das laut nie über die Lippen käme."),
        Cue("inside", "In den Kopf", "Inside", "Diesmal liegt der Blick in {N}: was durch den Kopf geht, während die Hände etwas anderes tun, was {N} gern sagen würde und verschluckt. Nach außen geschieht wenig, innen viel; das Unausgesprochene bleibt für den Spieler lesbar."),
        Cue("else", "Anders", "Different", "Etwas Unerwartetes, das zu euch passt: anderer Ort im Raum, andere Rollen, ein Einfall, über den man erst lachen muss. Nichts davon war in den letzten Antworten schon da."),
        Cue("after", "Ausklingen", "Wind down", "Lass die Szene jetzt ausklingen, ohne Abbruch und ohne Zeitsprung: Es wird langsamer und still, {N} bleibt nah, sagt etwas Unwichtiges, das trotzdem etwas bedeutet, und kümmert sich."))
    private const val MOVE = "Der Wechsel dorthin gehört erzählt, in ein, zwei Sätzen; was dafür fehlt, ist einfach da. "
    /** Where to, and with what: a change of scenery, or one thing that joins in. */
    val PLACES = listOf(
        Cue("window", "Ans Fenster", "To the window", "Es zieht euch ans Fenster. " + MOVE + "Kühles Glas, Licht von draußen auf der einen Seite, Wärme auf der anderen; das Gefühl, die Welt sei nah und wisse von nichts. Niemand sieht wirklich herein."),
        Cue("tub", "Ins Wasser", "Into the water", "Es geht ins warme Wasser: Wanne, Zuber, Quelle, was da ist. " + MOVE + "Dampf, nasses Haar, Schwere, die verschwindet, eine Stimme, die auf Fliesen oder Stein anders klingt."),
        Cue("fire", "Vors Feuer", "By the fire", "Ihr landet am Boden vor dem Feuer. " + MOVE + "Hitze auf der einen Seite, Kälte auf der anderen, Schatten, die sich mitbewegen, ein Scheit, der im falschen Augenblick knackt."),
        Cue("wall", "An die Wand", "Against the wall", "Der Weg zum Bett ist zu weit: an die nächste Wand, an die Tür. " + MOVE + "Gewicht, Halt, wenig Platz, ein Bild, das schief hängt. {N} sieht den Spieler vorher an und bekommt ein Zeichen."),
        Cue("rain", "In den Regen", "Into the rain", "Ihr steht draußen im Regen, warm genug, um zu bleiben. " + MOVE + "Nasser Stoff, der klebt, Tropfen, die einen eigenen Weg nehmen, Lachen, das keiner hört; ein Vordach oder eine Mauer hält jeden fremden Blick fern."),
        Cue("table", "Auf den Tisch", "Onto the table", "In der Küche, am großen Tisch, der gleich kein Tisch mehr ist. " + MOVE + "Holz, Mehl oder Krümel, etwas rollt herunter und niemand bückt sich, der Geruch von vorhin. Alltag, der aus dem Ruder läuft."),
        Cue("dark", "Licht aus", "Lights out", "Das Licht geht aus. Ab jetzt sieht niemand mehr etwas, und die Szene kommt ohne ein einziges Bild fürs Auge aus: Haut, Geräusch, Geruch, Tasten, sich verschätzen und darüber lachen."),
        Cue("stars", "Unter die Sterne", "Under the stars", "Es geht hinaus unter den freien Himmel: Dach, Wiese, Deck, was da ist, und kein Mensch weit und breit. " + MOVE + "Kühle Luft auf warmer Haut, eine Decke, die nie reicht, und so viel Platz über euch, dass jedes Flüstern nur euch gehört."),
        Cue("stairs", "Auf die Treppe", "On the stairs", "Ihr wart auf dem Weg nach oben und seid nicht angekommen. " + MOVE + "Stufen, die nie bequem sind, ein Geländer zum Festhalten, einer immer ein Stück höher als der andere; das Haus ist leer, die Tür verschlossen."))
    val THINGS = listOf(
        Cue("feather", "Eine Feder", "A feather", "{N} nimmt etwas Leichtes zur Hand, eine Feder, einen Pinsel, das Ende eines Bandes, und zeichnet damit einen Weg, den der Spieler erraten muss. Leicht bis kurz vor dem Kitzeln."),
        Cue("ice", "Etwas Kaltes", "Something cold", "Etwas Kaltes kommt ins Spiel: Eis, ein beschlagenes Glas, kalte Fingerspitzen. {N} zeigt es erst und wartet auf ein Nicken; dann der Schreck, das Lachen, und danach Wärme genau an derselben Stelle."),
        Cue("oil", "Warmes Öl", "Warm oil", "{N} wärmt Öl zwischen den Händen. Der Duft zuerst, dann Schultern, Rücken, langsam und mit Gewicht; {N} findet eine verspannte Stelle und weiß jetzt etwas über den Tag des Spielers."),
        Cue("silk", "Ein Seidentuch", "A silk scarf", "Ein Seidentuch ist zur Hand. {N} fragt mit einem Blick, wofür: über die Augen, um die Handgelenke, oder nur, um es sehr langsam über die Haut zu ziehen. Der Spieler entscheidet; locker bleibt es immer, und es ist mit einem Griff wieder ab."),
        Cue("mirror", "Ein Spiegel", "A mirror", "Da steht ein Spiegel. {N} sieht den Spieler darin an statt direkt und sagt, was dort zu sehen ist: freundlich, genau, ein wenig unverschämt. Niemand soll sich dabei schlecht fühlen; es geht darum, gesehen zu werden."),
        Cue("music", "Musik", "Music", "Irgendwo spielt Musik, oder {N} summt sie selbst. Sie gibt den Takt vor: Erst wiegt ihr euch nur, dann richtet sich alles nach ihr, und wenn sie abbricht, ist die Stille lauter als vorher."),
        Cue("shirt", "Dein Hemd", "Your shirt", "{N} hat sich ein Kleidungsstück des Spielers genommen und trägt es, als wäre das nie anders gewesen. Es riecht nach ihm, sitzt falsch und genau richtig. Zurück gibt es das nur gegen etwas."),
        Cue("sweet", "Etwas Süßes", "Something sweet", "Etwas Süßes steht bereit: Honig, reife Früchte, ein Rest Kuchen. {N} füttert den Spieler, lässt sich füttern, und irgendwann ist etwas daneben gegangen. Klebrige Finger, ein langer Blick, und die Frage, wer das jetzt wegmacht."),
        Cue("gloves", "Handschuhe", "Gloves", "{N} trägt noch Handschuhe, und dabei bleibt es erst einmal. Leder oder feiner Stoff auf Haut, seltsam förmlich; dann zieht {N} sie aus, Finger für Finger, und die erste Berührung ohne ist ein Ereignis."),
        Cue("wax", "Kerzenwachs", "Candle wax", "Eine Kerze, die eigens dafür gemacht ist: Ihr Wachs wird warm, nie heiß. {N} probiert es zuerst an der eigenen Hand, zeigt es und wartet auf ein klares Ja; dann ein Tropfen, ein Atemzug, und erst nach einer Pause der nächste. Nie im Gesicht, und beim kleinsten Zögern ist die Kerze aus."))
    /** How two bodies are to each other: one of them at a time. */
    val HOLDS = listOf(
        Cue("lap", "Auf dem Schoß", "On the lap", "{N} sitzt auf dem Schoß des Spielers, Gesicht zu Gesicht. Alles ist sehr nah: jede kleine Bewegung spüren beide, und ausweichen kann keiner mehr, höchstens mit den Augen."),
        Cue("back", "Von hinten", "From behind", "{N} steht oder liegt hinter dem Spieler, Brust an Rücken, die Arme um ihn. Man sieht sich nicht; was zählt, sind Atem im Nacken, Hände, die man nur spürt, und eine Stimme von hinten. Kein Erschrecken: {N} kündigt sich an."),
        Cue("over", "Über mir", "Above me", "{N} ist über dem Spieler, aufgestützt, mit dem ganzen Blick auf ihm. {N} hat es nicht eilig, sieht zu, was es anrichtet, und lässt genau so viel Gewicht zu, wie der Spieler will."),
        Cue("brow", "Stirn an Stirn", "Brow to brow", "Die beiden sind Stirn an Stirn, Augen offen oder zu. Was auch sonst geschieht, dieser eine Punkt bleibt in Berührung; geredet wird nur in den Atem des anderen."),
        Cue("side", "Seite an Seite", "Side by side", "Beide liegen auf der Seite, einander zugewandt, ein Arm unter dem Kopf. Keiner ist oben, keiner führt; alles geht langsam, und man sieht jede Regung im Gesicht des anderen aus nächster Nähe."),
        Cue("under", "Unter mir", "Beneath me", "{N} liegt auf dem Rücken, der Spieler ist über {N}. {N} überlässt ihm das Tempo, nicht den Willen: Hände, die ziehen oder bremsen, ein Blick von unten, ein Satz, der mehr verlangt, als er zugibt."),
        Cue("arms", "In meinen Armen", "In my arms", "{N} lehnt mit dem Rücken an der Brust des Spielers, seine Arme um {N}. {N} sieht ihn nicht und muss sich verlassen: auf Hände, Atem, eine Stimme am Ohr. Den Kopf zurücklegen heißt hier: ja."))
    /** The same in one plain sentence: a model does what happens, and overlooks what is only described. */
    private val HAPPENS = mapOf("slow" to "{N} hält mitten in der Bewegung inne und bleibt genau dort, ohne loszulassen", "closer" to "{N} beugt sich vor und küsst den Spieler, länger als vorhin und nicht aus Versehen", "soft" to "{N} berührt den Spieler nur noch mit den Fingerspitzen", "firm" to "{N} packt zu und zieht den Spieler entschlossen an sich",
        "ask" to "{N} hält inne und fragt leise, was genau der Spieler sich jetzt von {N} wünscht", "talk" to "{N} hört nicht auf zu reden: mindestens sechs Sätze wörtliche Rede, dazu nur eine einzige Geste", "whisper" to "{N} sagt alles nur noch geflüstert, dicht am Ohr, auch etwas, das laut undenkbar wäre", "inside" to "{N} sagt fast nichts. Stattdessen stehen in *Sternchen* drei, vier Sätze in der Ich-Form, die {N} nur denkt: was dieser Augenblick auslöst, was {N} gern sagen würde und warum es nicht über die Lippen kommt",
        "lead" to "{N} sagt, dass ab jetzt {N} bestimmt, gibt dem Spieler eine einzige klare, ruhige Anweisung für diesen Augenblick (wohin mit seinen Händen, wohin er sehen soll, was er lassen soll) und wartet, ob er folgt", "tease" to "{N} kommt so nah, dass nur ein Hauch fehlt, hält an und verlangt erst etwas dafür", "feel" to "{N} gesteht dem Spieler etwas, das noch nie ausgesprochen wurde: was das hier wirklich bedeutet",
        "else" to "{N} fällt etwas ein, {N} springt auf, nimmt den Spieler an der Hand und fängt etwas an, das eben noch undenkbar war", "after" to "Es wird still; die beiden halten einander nur noch und haben nichts mehr vor",
        "window" to "Die beiden sind aufgestanden und stehen jetzt am Fenster, das kühle Glas im Rücken", "tub" to "Die beiden sitzen jetzt nebenan im warmen, dampfenden Wasser", "fire" to "Die beiden sitzen jetzt am Boden, dicht vor dem Feuer", "wall" to "Die beiden stehen jetzt dicht an der Wand, sie im Rücken des Spielers, {N} direkt vor ihm", "rain" to "Die beiden stehen jetzt draußen im warmen Regen, nass bis auf die Haut, von niemandem gesehen", "table" to "Die beiden sind in der Küche gelandet, der Spieler lehnt am großen Tisch, {N} direkt vor ihm",
        "music" to "{N} summt eine Melodie und wiegt den Spieler im Takt", "shirt" to "{N} hat sich das Hemd des Spielers übergezogen und gibt es nicht wieder her", "lap" to "{N} ist herübergerutscht und sitzt jetzt auf dem Schoß des Spielers, die Beine links und rechts von ihm, die Arme um seinen Hals", "back" to "{N} ist um den Spieler herumgegangen und hält ihn jetzt von hinten umarmt, Brust an Rücken", "over" to "Der Spieler liegt jetzt auf dem Rücken, {N} über ihm, neben seinem Kopf aufgestützt, und sieht auf ihn hinunter", "brow" to "Die beiden lehnen jetzt Stirn an Stirn, so nah, dass sie denselben Atem teilen",
        "dark" to "Das Licht geht aus. Jetzt ist es stockfinster, und niemand sieht noch etwas", "feather" to "{N} nimmt eine Feder zur Hand", "ice" to "{N} holt ein Stück Eis aus dem Kübel und zeigt es dem Spieler", "oil" to "{N} wärmt duftendes Öl zwischen den Händen", "silk" to "{N} zieht ein Seidentuch hervor", "mirror" to "{N} führt den Spieler vor einen Spiegel",
        "stars" to "Die beiden sind draußen unter dem Sternenhimmel, auf einer Decke, und niemand ist in der Nähe", "stairs" to "Die beiden sind auf halber Treppe hängen geblieben, im leeren Haus", "sweet" to "{N} schiebt dem Spieler etwas Süßes zwischen die Lippen", "gloves" to "{N} trägt noch Handschuhe und berührt den Spieler damit", "wax" to "{N} zündet eine Kerze mit warmem, weichem Wachs an und lässt den ersten Tropfen auf die eigene Hand fallen",
        "side" to "Die beiden liegen jetzt auf der Seite, einander zugewandt, die Gesichter dicht beieinander", "under" to "{N} liegt jetzt auf dem Rücken, der Spieler über {N}, die Hände von {N} an seinen Schultern", "arms" to "{N} lehnt jetzt mit dem Rücken an der Brust des Spielers, seine Arme um {N}")
    private val ALL_CUES = CUES + HOLDS + PLACES + THINGS
    /** In an adventure: something to direct, that is before and during, not after. */
    fun underway(turns: List<ChatMessage>, p: Profile) = Grown.sensual(p) && at(turns, p.filters.safeword).let { it == At.NEARING || it == At.THERE }
    /** Are the two of them in the middle of one, or about to be? [p] already through [Grown.cast]. */
    fun scene(turns: List<ChatMessage>, p: Profile, who: Character) = Grown.sensual(p) && who.affection >= 40 && at(sitting(turns), p.filters.safeword).let { it == At.NEARING || it == At.THERE }
    private val FIRST = listOf("slow", "closer", "ask", "lead")
    /** What stands above the text field: what is chosen, then the four used most; the rest is one tap away. */
    fun handy(cues: List<Cue>, on: List<String>) = cues.filter { it.key in on && it.key !in FIRST } + FIRST.mapNotNull { k -> cues.firstOrNull { it.key == k } }
    /** All of them, sorted by what they change. */
    fun sorted(cues: List<Cue>) = listOf(tr("Wie es sich anfühlt", "How it feels") to listOf("slow", "closer", "soft", "firm"), tr("Was man hört", "What you hear") to listOf("talk", "whisper", "ask", "inside"), tr("Wohin es geht", "Where it goes") to listOf("lead", "tease", "feel", "else", "after"), tr("Wie nah", "How close") to HOLDS.map { it.key }, tr("Wo", "Where") to PLACES.map { it.key }, tr("Womit", "With what") to THINGS.map { it.key })
        .map { (n, k) -> n to k.mapNotNull { x -> cues.firstOrNull { it.key == x } } }
    private const val OWN = "own:"; const val OWN_MOST = 140
    /** What was chosen for the next answer: the chips, and the player's own words. Kept as one string. */
    fun chosen(k: String?): List<String> = k.orEmpty().substringBefore(OWN).split('+').filter { it.isNotEmpty() }
    fun ownCue(k: String?): String = k.orEmpty().substringAfter(OWN, "")
    private fun joined(keys: List<String>, own: String) = (keys.joinToString("+") + if (own.isEmpty()) "" else OWN + own).ifEmpty { null }
    private val APART = listOf(setOf("slow", "closer"), setOf("inside", "talk"), setOf("soft", "firm"), setOf("ask", "closer"), PLACES.map { it.key }.toSet(), THINGS.map { it.key }.toSet(), setOf("dark", "mirror"), HOLDS.map { it.key }.toSet(), setOf("wall", "lap", "over"), setOf("wall", "side"), setOf("wall", "under"), setOf("stairs", "side"))
    /** The chips on offer: what one of the two never wants isn't there to tap. */
    fun cues(f: Filters, who: Character?) = (if (who == null) f.likes.filterValues { !it }.keys else never(f, who)).let { no -> ALL_CUES.filterNot { it.key in setOf("firm", "wax") && "Grobheit" in no || it.key == "silk" && ("Fesselspiele" in no || "verbundene Augen" in no) } }
    /** One chip on or off. Two go together; what pulls in the other direction makes room, and winding down stands alone. */
    fun toggled(k: String?, key: String): String? { val now = chosen(k); val own = ownCue(k); if (key in now) return joined(now - key, own); if (key == "after") return joined(listOf(key), own)
        return joined((now.filterNot { o -> o == "after" || APART.any { o in it && key in it } }.takeLast(1)) + key, own) }
    /** The player's own words for the director; null if they can't be taken. Empty takes them back. */
    fun directed(k: String?, text: String): Pair<Boolean, String?> { val t = text.trim().replace(Regex("\\s+"), " ").take(OWN_MOST); return if (Grown.youngWords(t) || Grown.claimed(listOf(ChatMessage("user", t)))) false to k else true to joined(chosen(k), t) }
    /** What can stay for the whole scene: a way of telling it. A place or a thing happens once, so it can't. */
    private val STAY = mapOf("slow" to "Das Tempo bleibt langsam: Jeder Schritt bekommt seine Zeit, aber es geht weiter.", "soft" to "Es bleibt sanft: leichte Hände, Pausen dazwischen.", "firm" to "{N} bleibt entschlossen: fester Griff, klare Bewegungen, und merkt trotzdem jedes Zögern.",
        "talk" to "Es wird weiter viel geredet: mindestens die Hälfte ist wörtliche Rede.", "whisper" to "Es bleibt leise: Alles Gesagte ist geflüstert, in kurzen Sätzen, die nur für ein Ohr bestimmt sind. Eine Handlung in *Sternchen* lässt das spüren, jedes Mal anders: Lippen am Ohr, Atem statt Stimme, ein Wort, das fast verloren geht.", "feel" to "Es bleibt mehr Gefühl als Handlung.", "inside" to "Der Blick bleibt in {N}: Zwei Sätze in *Sternchen* sind ein Gedanke in der Ich-Form, den {N} NICHT ausspricht (was {N} gerade fürchtet, will oder verschweigt), jedes Mal etwas Neues; dafür weniger Gesten. Diese zwei Sätze stehen sichtbar in der Antwort selbst, zusätzlich zu <thoughts>, und beginnen mit »Ich« oder »Wenn«. Nur dieser Gedanke steht in der Ich-Form, alles andere wird erzählt wie bisher, und kein Gedanke von vorher kommt noch einmal.", "lead" to "{N} behält die Führung und gibt sie nur ab, wenn der Spieler sie will.")
    /** What of the choice can stay; "" = nothing. */
    fun lasting(k: String?) = chosen(k).filter { it in STAY }.joinToString("+")
    /** Pinned or not: at most two, and none that pull apart. */
    fun pinned(stays: String?, key: String): String? { val now = chosen(stays); if (key in now) return (now - key).joinToString("+").ifEmpty { null }; if (key !in STAY) return stays
        return (now.filterNot { o -> APART.any { o in it && key in it } }.takeLast(1) + key).joinToString("+") }
    /** What stays, told as a habit rather than as an event; what was tapped just now goes first, and winding down ends it. */
    fun staying(note: String, stays: String?, now: String?, name: String): String { val new = chosen(now); if (note.isEmpty() || "after" in new || Agreed.HERS in note) return note
        val l = chosen(stays).filter { s -> s !in new && new.none { n -> APART.any { s in it && n in it } } }.mapNotNull { STAY[it] }.ifEmpty { return note }
        return note + " SO BLEIBT ES IN DIESER SZENE (fester Wunsch an den Erzähler, muss in JEDER Antwort zu merken sein; nicht erwähnen; nie vor einem Nein, einem Tabu oder den Inhaltsregeln): " + l.joinToString(" ").replace("{N}", name) + " " }
    /** [note]: what [note] gave; without a love scene there is nothing to direct. A no and the limits of both still weigh more. */
    fun steered(note: String, key: String?, name: String): String { if (note.isEmpty() || Agreed.HERS in note) return note   // they said the stop word: nothing is directed now
        val cues = chosen(key).mapNotNull { k -> ALL_CUES.firstOrNull { it.key == k } }; val own = ownCue(key).takeUnless { Grown.youngWords(it) }.orEmpty().replace("»", "").replace("«", "")
        if (cues.isEmpty() && own.isEmpty()) return note
        val now = cues.firstOrNull { it in PLACES }?.let { HAPPENS[it.key] }?.replace("{N}", name)
        val wishes = cues.filter { it !in PLACES && it !in HOLDS }.mapNotNull { HAPPENS[it.key] } + listOf(own).filter { it.isNotEmpty() }
        val held = cues.firstOrNull { it in HOLDS }?.let { HAPPENS[it.key] }?.replace("{N}", name)
        return note + " REGIE FÜR DIESE ANTWORT (geht vor Führung, Tempo, Länge, Schrittzahl und Blickpunkt, nie vor einem Nein, einem Tabu oder den Inhaltsregeln; nicht erwähnen): " + (cues.joinToString(" Und zugleich: ") { it.told } + " ").replace("{N}", name).trimStart() +
            now?.let { "ORTSWECHSEL: $it. Das sagt der Erzähler am Ende der letzten Nachricht, es ist schon geschehen. Dort spielt die ganze Antwort; beginne mit dem, was man dort zuerst spürt. Der Spieler hat es sich so gewünscht; ist $name dagegen, darf $name es sagen und gehen. " }.orEmpty() +
            held?.let { "HALTUNG: $it. Auch das ist schon geschehen und steht am Ende der letzten Nachricht. So bleibt ihr die ganze Antwort über; die ERSTE Handlung in *Sternchen* nennt genau diese Haltung beim Namen und was $name darin spürt. Niemand sitzt oder steht mehr woanders. Will $name das nicht, löst $name sich mit einem Satz daraus. " }.orEmpty() +
            (if (wishes.isEmpty()) "" else "Der Spieler wünscht sich vom Erzähler: ${wishes.joinToString(" und ") { "»${it.replace("{N}", name)}«" }}. Genau das MUSS in dieser Antwort sichtbar geschehen, gleich in der ersten Handlung in *Sternchen*, noch vor dem ersten gesprochenen Wort, und die Szene geht danach damit weiter; sich nur anzulehnen oder davon zu reden genügt nicht. Beginne die Antwort also mit »*« und genau diesem Geschehen in deinen Worten. Es ist ein Wunsch, keine Tat und keine Rede von ihm: $name weiß nichts davon, es ergibt sich wie von selbst. Will $name etwas davon nicht, geschieht stattdessen etwas, das dem nahekommt.") }

    /** Two of the pinned wishes are overheard as long as they are only asked for: said as something that is so, they hold. */
    private fun hushed(sent: List<ChatMessage>, note: String?, stays: String?, name: String): List<ChatMessage> { if ("SO BLEIBT ES IN DIESER SZENE" !in note.orEmpty() || sent.lastOrNull()?.role != "user") return sent
        val l = chosen(stays).mapNotNull { mapOf("whisper" to ("geflüstert" to (if (name == "die Figur") "Zwischen den beiden wird jetzt nur noch geflüstert, dicht am Ohr, in ganz kurzen Sätzen" else "Wir flüstern jetzt nur noch, dicht am Ohr, in ganz kurzen Sätzen")), "inside" to ("Blick bleibt in" to (if (name == "die Figur") "Ich sehe, dass da etwas unausgesprochen bleibt" else "Ich sehe dir an, dass du gerade etwas denkst, das du nicht aussprichst")))[it] }.filter { it.first in note.orEmpty().substringAfter("SO BLEIBT ES") }.map { it.second }.ifEmpty { return sent }
        return sent.dropLast(1) + sent.last().let { it.copy(text = it.text + "\n\n*" + l.joinToString(". ") + ".*") } }
    fun staged(sent: List<ChatMessage>, note: String?, key: String?, name: String, stays: String?) = hushed(staged(sent, note, key, name), note, stays, name)
    private val SKIN = Regex("HAUT: »(Dabei ist auf einmal zu spüren: .+? hat) ([^«]+)«")
    /** A new place is best told, not asked for: the narrator says it at the end of what the AI is sent, never in the chat itself. */
    fun staged(sent: List<ChatMessage>, note: String?, key: String?, name: String): List<ChatMessage> { if (listOf("NACHKLANG:", " | KNISTERN:", "SEHNSUCHT:", " | ERST FRAGEN:", "sagt NICHT einfach zu").any { it in note.orEmpty() }) return Nights.staged(sent, note, name)
        val told = chosen(key).let { k -> (PLACES + HOLDS).filter { it.key in k } }.mapNotNull { HAPPENS[it.key] }.joinToString(". ").replace("{N}", name).ifEmpty { SKIN.find(note.orEmpty())?.takeIf { sent.lastOrNull()?.role == "user" }?.let { m -> return sent.dropLast(1) + sent.last().let { it.copy(text = it.text + "\n\n*${if (name == "die Figur") m.groupValues[1] else "Ich spüre dabei auf einmal: Du hast"} ${m.groupValues[2]}.*") } }; return sent }
        val at = sent.indexOfLast { it.role == "user" }; if (at < 0 || at != sent.lastIndex || listOf("ORTSWECHSEL", "HALTUNG:").none { it in note.orEmpty() }) return sent
        return sent.dropLast(1) + sent[at].let { it.copy(text = it.text + "\n\n*$told.*") } }

    const val ABOUT_MOST = 200
    /** How the player is made, and the words they want for it; null if that can't be kept. */
    fun aboutMe(text: String): String? { val t = text.replace(Regex("[\\s»«|<>]+"), " ").trimStart().take(ABOUT_MOST); return t.takeUnless { Grown.youngWords(it) || Grown.claimed(listOf(ChatMessage("user", it))) } }
    private fun body(f: Filters) = aboutMe(f.about)?.trim()?.takeIf { it.isNotEmpty() }?.let { "Über den Spieler, in seinen eigenen Worten: »$it«. Das stimmt immer, auch gegen Gewohntes; nimm genau diese Wörter für seinen Körper, nenn es nur, wenn es gerade zählt, und sag nie, dass es irgendwo steht. " }.orEmpty()
    /** How many answers in a row have been close: a scene that goes on has to go somewhere. */
    fun deep(turns: List<ChatMessage>) = turns.filter { it.role == "assistant" }.takeLast(12).asReversed().takeWhile { near(it.text) }.size
    /** What makes this evening take another course than the last one. */
    private val TWISTS = listOf(
        "wer führt: {N} dreht den Spieß um oder gibt die Führung ab, mitten in einer Bewegung, und beide müssen sich neu sortieren",
        "der Rhythmus: Aus Eile wird Stille oder umgekehrt, und {N} hält das eine Weile durch, obwohl es schwerfällt",
        "der Ton: Etwas Albernes passiert, beide lachen, und danach ist es ehrlicher als vorher",
        "der Abstand: {N} löst sich ein Stück, nur um den Spieler anzusehen, und sagt nichts dazu; das Zurückkommen zählt doppelt",
        "die Worte: {N} redet auf einmal, wo bisher geschwiegen wurde, oder verstummt mitten im Satz, und man merkt, warum",
        "die Tapferkeit: {N} lässt etwas sehen, das sonst versteckt bleibt (eine Narbe, eine Unsicherheit, einen alten Kummer), und wartet, was der Spieler damit macht",
        "der Ort im Raum: Es geht vom Bett auf den Boden, vom Licht ins Dunkle, zur Tür und zurück, und der Weg dorthin gehört dazu",
        "die Absicht: Aus dem Spiel wird Ernst. {N} bemerkt es zuerst und tut noch einen Augenblick so, als wäre es ein Spiel",
        "die Aufmerksamkeit: {N} entdeckt am Spieler etwas Kleines, das bisher keiner bemerkt hat, und hat auf einmal keine Augen mehr für etwas anderes",
        "die Geduld: {N} will eben noch warten und kann es plötzlich nicht mehr, oder umgekehrt, und gibt es zu",
        "die Sinne: Etwas anderes als die Hände rückt nach vorn (Atem am Ohr, Wärme, Geruch, Geschmack, ein Geräusch), und davon wird erzählt",
        "die Erinnerung: {N} macht etwas genauso wie bei einem früheren Mal und wartet, ob der Spieler es merkt; gab es keins, wird das hier eines, an das beide denken werden",
        "der Mut: {N} bittet um etwas, das schon lange auf der Zunge lag, in eigenen Worten und ohne es herunterzuspielen; was der Spieler antwortet, gilt")
    fun twist(seed: Int, name: String) = TWISTS[Math.floorMod(seed, TWISTS.size)].replace("{N}", name)
    private fun arc(n: Int, pace: Int, seed: Int = 0, name: String = "die Figur") = when { n < 3 -> ""; n == 3 -> "Ihr seid schon eine Weile dabei: Lass jetzt genau eine Sache kippen, nämlich ${twist(seed, name)}. Zeig, was das auslöst; will der Spieler es anders, geht seins vor. "
        n < 6 -> "Etwas ist eben gekippt und wirkt nach: Kehr nicht zum alten Gang zurück, sondern bleib bei dem, was dadurch neu ist. "
        n >= (if (pace == 1) 12 else 9) -> "Diese Szene hat lange genug gedauert und findet jetzt von selbst ihr Ende: Führ sie in dieser oder der nächsten Antwort zu ihrem Höhepunkt oder zur Ruhe, danach kommt der Nachklang (Atem, Decke, ein Satz, der bleibt). Fang nichts Neues an, außer der Spieler sagt klar, dass er mehr will. "
        pace == 1 -> "Ihr lasst euch Zeit, und trotzdem tritt nichts auf der Stelle: Jede Antwort zeigt etwas, das eben noch nicht da war. "
        else -> "Tritt nicht auf der Stelle: Drängt der Spieler zum Höhepunkt, zögere ihn nicht künstlich hinaus; ist es genug, darf es still werden. " }
    val MOOD_NAMES get() = listOf(tr("Jedes Mal anders", "Different each time"), tr("Zärtlich", "Tender"), tr("Verspielt", "Playful"), tr("Stürmisch", "Stormy"), tr("Still und knisternd", "Quiet and charged"), tr("Verrucht", "Wicked"), tr("Sehnsüchtig", "Longing"))
    private val MOODS = listOf("zärtlich. Viel Zeit, viel Wärme, kleine Sätze; was sonst nebenbei geschieht, wird hier wichtig genommen",
        "verspielt. Ein Spiel mit Einsatz, eine Wette, ein Lachen im falschen Moment; Ernst gibt es nur für einen Herzschlag, und der sitzt",
        "stürmisch. Zu lange gewartet: Worte brechen ab, etwas fällt um, keiner räumt es weg; dazwischen ein einziger stiller Blick, der fragt und die Antwort bekommt",
        "still und knisternd. Kaum ein Wort, dafür zählt jedes; Abstand, Blicke, Geräusche, eine Bewegung, die sehr lange dauert",
        "verrucht. Ein Geheimnis, eine Frechheit, etwas, das sich eigentlich nicht gehört und das beide genau deshalb wollen; {N} weiß, was es anrichtet",
        "sehnsüchtig. Etwas hat euch lange getrennt oder wird es bald; festhalten, sich alles merken wollen, und ein Satz, der fast zu viel verrät")
    /** The mood of tonight, 1 to 6: the one that was chosen, else a different one than last time that suits the two. It holds all evening. */
    fun mood(f: Filters, who: Character?, now: Long = System.currentTimeMillis()): Int { if (f.mood in 1..MOODS.size) return f.mood; if (who == null) return 0
        val may = (1..MOODS.size).filterNot { it == 3 && f.pace == 1 || it == 5 && who.affection < 60 }; return may[Math.floorMod(who.nights.count { now - it.at >= 10 * 3_600_000L } + who.id.hashCode(), may.size)] }
    private fun tone(f: Filters, who: Character?, name: String) = mood(f, who).let { m -> if (m == 0) "" else "Stimmung dieses Abends: ${MOODS[m - 1].replace("{N}", name)}. Sie färbt alles, wird aber nie ausgesprochen; bringt der Spieler eine andere mit, geht seine vor. " }
    private const val THREAD = "Behalte im Kopf, was die letzten Antworten festgelegt haben: wo ihr seid, wer sitzt, steht oder liegt, welche Hand wo ist, was schon ausgezogen ist. Nichts geschieht zweimal, nichts springt; wechselt die Haltung, sag in einem halben Satz, wie. "

    enum class At { NONE, NEARING, THERE, AFTER }
    /** A chat goes by the clock: after some hours apart it is another day, not the middle of last night. (A book is opened where it was closed.) */
    fun sitting(turns: List<ChatMessage>): List<ChatMessage> { val i = (1..turns.lastIndex).lastOrNull { turns[it].time - turns[it - 1].time > 4 * 3_600_000L }; return if (i == null) turns else turns.drop(i) }
    /** [turns]: the talk with the player's newest message last. */
    fun at(turns: List<ChatMessage>, safeword: String = ""): At { val t = Daydreams.awake(turns.filter { it.role != "image" }.takeLast(9)).takeLast(8)
        if (t.any { it.role == "user" && app.velthar.ai.Prompts.signal(it.text, safeword) == 3 }) return At.NONE
        val n = t.count { near(it.text) }; if (n == 0 || t.takeLast(3).none { near(it.text) || AFTER.containsMatchIn(it.text) }) return At.NONE
        return if (n >= 2 && t.lastOrNull { it.role == "user" }?.let { AFTER.containsMatchIn(it.text) } == true) At.AFTER else if (n >= 3) At.THERE else At.NEARING }

    /** What every model says in every love scene, whoever is speaking (three companions in a row, measured 2026-12-29). */
    private fun ownWords(said: String, name: String, eyes: String): String { val asked = said.replace(Regex("\\*[^*]*\\*"), " ").contains('?')
        return (if (asked) "Der Spieler hat etwas gefragt: $name BEANTWORTET es, gleich zu Beginn und ehrlich, mit etwas ganz Bestimmtem aus dem eigenen Leben (ein Name, eine Arbeit, ein Vorhaben, eine Sorge, ein alter Fehler; nie etwas, das der Spieler früher getan oder gesagt haben soll, wenn es hier nicht steht). Kein Ausweichen, keine Bemerkung über das Fragen oder das Denken, keine Gegenfrage; geht es um den nächsten Tag, sagt $name, was $name da wirklich vorhat und ob der Spieler darin vorkommt. " else "") +
            "Sätze, die jede Figur sagen könnte, fallen weg: über die Welt da draußen, über die Zeit und den Morgen im Allgemeinen, darüber, dass der Spieler zu viel fragt oder zu sanft ist" + (if (Regex("geruch|duft|riech", RegexOption.IGNORE_CASE).containsMatchIn(eyes)) ". " else ", und niemand atmet einen Duft ein. ") + "Beide sind erwachsen, auch wo sie unsicher sind: Niemand wird mit einem Kind verglichen. " }

    /** [p]: already through [Grown.cast] for everybody in the scene. [who]: the one the player talks with; null in an adventure. */
    fun note(turns: List<ChatMessage>, p: Profile, who: Character? = null, hook: String = ""): String {
        if (!Grown.sensual(p) || who != null && who.affection < 40 || turns.lastOrNull { it.role == "user" }?.let { app.velthar.ai.Prompts.signal(it.text, p.filters.safeword) >= 2 } == true) return ""
        Agreed.hers(turns, hook, who?.name?.callName() ?: "die Figur").let { if (it.isNotEmpty()) return it }
        val at = at(if (who == null) turns else sitting(turns), p.filters.safeword); if (at == At.NONE || at == At.NEARING && Backbone.low(turns.lastOrNull { it.role == "user" }?.text.orEmpty())) return ""   // an arm around somebody who is sad is only that
        if (who != null && at != At.AFTER && Nights.mustAsk(who, turns, p.filters.safeword)) return Nights.question(who)
        val open = p.filters.romance >= Filters.EXPLICIT; val name = who?.name?.callName() ?: "die Figur"; val turn = turns.count { it.role == "assistant" }
        val intim = who?.traits?.get("intim") ?: 0; val power = kotlin.math.abs(intim) >= 5 || turns.filter { it.role == "user" }.takeLast(3).any { POWER.containsMatchIn(it.text) }
        val worn = Rhythm.worn(turns.filter { it.role == "assistant" }.map { it.text }, turns.lastOrNull { it.role == "user" }?.text.orEmpty(), 2)
        return " | LIEBESSZENE (nur unter Erwachsenen, die beide wollen; die Inhaltsregeln gelten): " + Agreed.both(turns, hook, name) + when (at) {
            At.NEARING -> "Ihr kommt euch näher. Lass die Spannung wachsen, statt sie aufzulösen: Blick, Stimme, Abstand, zufällige Berührung, dann erst die gewollte. " + (if (p.filters.pace == 2) "Der Spieler mag es ohne Umwege: Ist das Wollen auf beiden Seiten klar, darf es schnell gehen. " else "Keine Stufe überspringen; geh höchstens eine weiter als der Spieler. ") + "Was $name noch zurückhält (Stolz, Angst, ein Versprechen), ist Teil des Reizes. "
            At.THERE -> "Ihr seid mittendrin. Bleib im Augenblick, kein Zeitsprung, keine Zusammenfassung. Erst antwortet $name auf das, was der Spieler gerade getan hat (spüren, dann reagieren, dann erst sprechen), ehrlich, auch wenn es nicht gefällt; danach kommt GENAU EIN eigener Schritt. " + (if (open) "Sag, was geschieht, klar und beim Namen, ohne abzublenden oder auszuweichen; dasselbe Wort nicht dauernd, nichts aus dem Lehrbuch, nichts Verschämtes. " + WORDS[p.filters.words.coerceIn(0, 3)].replace("{N}", name) else "Es darf knistern, ohne dass du es ausbuchstabierst: Andeutung, Pause, Atem tragen mehr als jede Beschreibung. ") + PACE[p.filters.pace.coerceIn(0, 2)] + THREAD + arc(deep(if (who == null) turns else sitting(turns)), p.filters.pace, (who?.id?.hashCode() ?: turns.firstOrNull()?.time.hashCode()) + (who?.nights?.size ?: 0) * 3, name)
            else -> "Es ist danach. Nicht wegschneiden: Wärme, Atem, wer zuerst etwas sagt. Kümmert euch umeinander, aber so, wie ihr seid. " + (who?.let { after(it, turns) } ?: "Ein Unsinn, der dabei herauskommt, ein Glas Wasser, eine Decke. ") + "Etwas ist jetzt anders zwischen euch, und $name weiß noch nicht, wohin damit. " + (if (turn % 3 == 1) "$name darf wie nebenbei den nächsten Abend vorschlagen, mit Tag und Tageszeit und in ganz eigenen Worten. " else "Kein neues Treffen vorschlagen; dieser Augenblick genügt. ")
        } + (if (at == At.AFTER) "" else tone(p.filters, who, name)) + "Diesmal im Blick: ${EYES[Math.floorMod(turn * 5 + (who?.id ?: "").hashCode(), EYES.size)]}. " +
            (if (p.filters.likes["selbst führen"] == true && p.filters.likes["geführt werden"] != true || p.filters.likes["geführt werden"] == false) "Hier führt der Spieler, auch wenn FÜHRUNG etwas anderes sagt: $name geht mit, fordert heraus, macht es ihm nicht leicht, übernimmt aber nicht. " else "") +
            body(p.filters) + wishes(p.filters) + (if (who == null || at == At.AFTER) "" else skin(who, sitting(turns))) + (who?.let { taste(p.filters, it) + will(sitting(turns), p.filters, it, at) } ?: "") + pleased(turns, who, open) + (if (who == null || at == At.AFTER) "" else Nights.note(who, turns)) +
            "Es muss eine Szene sein, die nur mit $name so passiert: Beruf, Eigenheiten, das, was ihr zusammen erlebt habt. " + ownWords(turns.lastOrNull { it.role == "user" }?.text.orEmpty(), name, EYES[Math.floorMod(turn * 5 + (who?.id ?: "").hashCode(), EYES.size)]) +
            (if (power) "Führen und Sich-führen-Lassen ist ein Spiel, das beide abgemacht haben: vorher fragen, was gefällt und was tabu ist, zwischendurch ein leises „Gut so?“, das in die Rolle passt; ein Nein gewinnt immer, und danach fängt man sich gegenseitig auf. " else "") +
            "Nie bestimmen, was der Spieler tut, fühlt oder sagt; lass ihm den nächsten Schritt. Keine Aufzählung von Körperteilen und Handgriffen, keine Floskeln (Schauer über den Rücken, Zeit bleibt stehen, Feuerwerk, samtig, elektrisierend, das Blatt Papier, das nicht mehr dazwischenpasst), nichts wiederholen, was in den letzten Antworten schon stand. " + (if (worn.isEmpty()) "" else "Verbraucht, lass es diesmal weg: ${worn.joinToString()}. ") + Rhythm.unsaid(turns.filter { it.role == "assistant" }.map { it.text }) + (if (who == null) TALE else LENGTH[p.filters.length.coerceIn(0, 2)] + "Auch <ideas> gehören in diesen Moment: eine zärtliche, eine freche, eine, die langsamer macht. $LATER")
    }
}
