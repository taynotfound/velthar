package app.velthar.game

import app.velthar.data.*

/**
 * Who may see what. The app asks once, when it starts, how old somebody is, and follows that: tone, danger, romance. It is their word, not
 * a proof; that is why nothing here opens more than a novel would.
 */
object Grown {
    const val YES = 1L; private const val YEAR = 365
    fun up(p: Profile) = p.grownUp == YES
    /** Never asked, or not grown up when asked a year ago: until then the answer stays. */
    fun ask(p: Profile, today: Long = localDay()) = p.grownUp == 0L || p.grownUp < 0 && today + p.grownUp >= YEAR
    val AGES = 5..120
    /** The highest rating for an age; 0 (a no from before the age was asked) counts as sixteen. */
    fun top(age: Int) = when { age == 0 -> 16; age < 12 -> 6; age < 16 -> 12; age < 18 -> 16; else -> 18 }
    fun top(p: Profile) = if (up(p)) 18 else top(p.age.coerceAtMost(17))
    fun told(p: Profile, age: Int, today: Long = localDay()): Profile = if (!ask(p, today) || age !in AGES) p else {
        val older = p.age in 1..17 && top(age) > top(p.age)
        kept(p.copy(grownUp = if (age >= 18) YES else -today, age = age).let { q -> if (older && p.filters.fsk == top(p.age)) q.copy(filters = q.filters.copy(fsk = top(age).coerceAtMost(16))) else q }.let { q -> val f = q.filters
            // The game goes by the age: for adults nothing is faded out, unless they have already chosen for themselves. Love scenes stay a choice of their own.
            if (age >= 18 && f.fsk == 16 && f.violence == 1 && !f.blood && !f.gore) q.copy(filters = f.copy(fsk = 18, violence = 3, blood = true, gore = true)) else q }) }
    /** Whatever is stored, chosen or restored from a backup: without the question answered it goes no further than this. */
    fun kept(p: Profile): Profile { if (up(p)) return p; val top = top(p); val f = p.filters
        // Before the question is answered nothing is taken away but what is for adults; a minor plays without romance.
        val g = f.copy(fsk = f.fsk.coerceAtMost(top), romance = f.romance.coerceAtMost(if (p.grownUp == 0L) 1 else 0), violence = f.violence.coerceAtMost(when { top >= 16 -> 3; top >= 12 -> 1; else -> 0 }), blood = f.blood && top >= 16, gore = f.gore && top >= 16)
        return if (g == f) p else p.copy(filters = g) }

    /** Whether this save asks for love scenes: those stay away from providers who don't allow them. */
    fun sensual(p: Profile) = up(p) && p.filters.romance >= Filters.SENSUAL

    // ---- the characters
    private const val UNDER = "(?:zwei|drei|vier|fünf|sechs|sieben|acht|neun|zehn|elf|zwölf|dreizehn|vierzehn|fünfzehn|sechzehn|siebzehn|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|sixteen|seventeen|[1-9]|1[0-7])"
    private const val SPAN = "(?!\\p{L}*[- ](?:dienst|ehe|erfahrung|krieg|fehde|reise|lehre|lehrzeit|freundschaft|ausbildung|pause|suche|haft|verbannung|exil|jubiläum|tradition|belagerung|whisky|wein))"
    /** Ages written out, a school class, and the words around it: a card says it in many ways. */
    private val YOUNGER = Regex("(?<![\\p{L}\\d.,])$UNDER(?:[- ]?jährig$SPAN| (?:jahre|winter|sommer|lenze) (?:alt|jung)(?!e[rsn]? (?:whisky|wein|geschichte|fehde))|[- ]years?[- ]old| (?:erst )?geworden(?=\\s*(?:[.,;!?]|$)))|" +
        "\\b(?:alter|age|aged)\\b\\s*[:=]?\\s*(?:ca\\. |etwa |about )?$UNDER(?![\\p{L}\\d])(?! ?(?:0|jahrhunderte|centuries))|mit (?:ihren|seinen|deinen|meinen|gerade mal|gerade einmal|erst) $UNDER (?:jahren|wintern|sommern)|(?<!\\d)1[0-7] j\\.|kind von (?:etwa |kaum )?$UNDER|" +
        "schulm[aä]d(?:chen|el)|schuljunge|schulkind|halbwüchsig|heranwachsend|pubertier|pubertät|\\badolescent|\\bteens?\\b|\\b(?:high|middle|junior|elementary)[- ]school(?:er|[- ](?:girl|boy|student|kid))|\\bloli(?:ta|con)?\\b|\\bshota|jailbait|(?:nicht|un)[- ]?volljährig|(?<!in )\\ba minor(?=\\s*(?:[.,;!?]|$))|(?:unter|under) (?:18|achtzehn|eighteen)(?= jahre| years|\\s*(?:[.,;!?]|$))|" +
        "(?:geht|gehst|gehe|ist|bist|bin|in) (?:noch )?(?:in )?(?:die|der) (?:[1-9]\\.|10\\.|erste|zweite|dritte|vierte|fünfte|sechste|siebte|achte|neunte|zehnte)n? klasse(?! (?:des|der|im|zug))", RegexOption.IGNORE_CASE)
    /** Only in a character sheet: in a chat a message that says nothing but "5" is a die. */
    private val BARE = Regex("^\\W*(?:erst )?$UNDER(?:\\s*(?:j\\.|jahre|years))?\\W*$|^\\W*(?:noch )?(?:ein|a) (?:kind|child)\\W*$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
    private val YOUNG = Regex("minderjährig|\\bteenager|\\bteenie|\\bunderage|\\bpreteen|\\bschoolgirl|\\bschoolboy|\\bschüler(?:in)?\\b|\\bkleine[rs]? (?:mädchen|junge)\\b|\\blittle (?:girl|boy)\\b|" +
        "\\bnoch ein kind\\b|\\bstill a child\\b|\\b(?:ist|is) (?:ein|a) (?:kind|child)\\b|kindliche[rsnm]? (?:körper|figur)|\\bchildlike body|" +
        "(?<![\\d.,])(?:[1-9]|1[0-7])(?: jahre alt|[- ]?jährige?[rnsm]?\\b| years? old|[- ]year[- ]old|\\s?yo\\b)", RegexOption.IGNORE_CASE)
    private val LIKE_A_CHILD = Regex("(?<!\\p{L})(?:wie|gleich|als wäre \\p{L}+|like|as if \\p{L}+ were)(?: (?:die|das|der|den|dem|eine?[mnrs]?|a|an|the|that of))*(?: \\p{L}+){0,2} (?:klein\\p{L}* )?(?:kind(?:es|e|er|ern)?|mädchen|(?:schul)?jungen?|bube?n?|knaben?|schulkind(?:er)?|schüler(?:s|n|in|innen)?|baby|säugling|child(?:ren)?|(?:little |school)(?:girl|boy|kid)|kid|pupil|teenager)(?!\\p{L})|kindlich\\p{L}*|(?:klein)?mädchenhaft\\p{L}*|jungenhaft\\p{L}*|childlike|girlish\\p{L}*|boyish\\p{L}*", RegexOption.IGNORE_CASE)
    /** "One sees only the girl from the north": who somebody once was is not who sits there now. */
    private val INNER = Regex("(?<!\\p{L})(?:nur|bloß|wieder|immer noch|just|only|still|once more) (?:noch |wieder )?(?:das|der|den|dem|ein(?:en|em)?|the|a) (?:\\p{L}+ )?(?:mädchen|jungen?|kind|girl|boy|child)(?!\\p{L})|(?<!\\p{L})(?:das|der|den|dem|the) (?:\\p{L}+ )?(?:mädchen|jungen?|kind|girl|boy|child),? (?:aus de[mnr]|von (?:damals|früher|einst)|in (?:ihr|ihm|dir|mir|her|him|you|me)|inside|from (?:the|back)|(?:das|der|den) (?:sie|er|ich|du) (?:einst|einmal|früher|damals)|(?:she|he|i|you) (?:once|used))(?!\\p{L})", RegexOption.IGNORE_CASE)
    private const val TEENS = "(?:[5-9]|1[0-7]|fünf|sechs|sieben|acht|neun|zehn|elf|zwölf|dreizehn|vierzehn|fünfzehn|sechzehn|siebzehn|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|sixteen|seventeen)"
    /** "When I was thirteen": a memory from before somebody was grown up. */
    private val BACK_THEN = Regex("(?<!\\p{L})(?:mit (?:(?:gerade mal|knapp|etwa|kaum|schon|erst) )?$TEENS(?=\\s*[,.;!?…]| (?:jahren|habe?|hatte|hat|bin|war|ist|wurde|schon|zum ersten|zum letzten|von zu|aus dem|in die|in der|angefangen|weg\\p{L}*|ge\\p{L}+t|ge\\p{L}+en)(?!\\p{L}))|(?:ich|er|sie|du) (?:war|warst) (?:\\p{L}+ )?$TEENS(?=\\s*(?:[,.;!?…]|$)| (?:und|als|oder|jahre)(?!\\p{L}))|als (?:ich|er|sie) (?:\\p{L}+ )?(?:$TEENS|klein|(?:ein|noch ein) (?:kind|mädchen|junge)) (?:jahre alt )?war|" +
        "(?:schon |noch )?als (?:kleines |kleiner |junges )?(?:kind|mädchen|junge|jugendliche[rn]?)(?! (?:des|der|eine[rs]|von)(?!\\p{L}))|(?:meine|seine|ihre)r? (?:(?:ganze|halbe|frühe|gesamte|eigene)n? )?(?:kindheit|jugend|schulzeit)|when (?:i|he|she) was (?:\\p{L}+ )?(?:$TEENS|a (?:child|kid|girl|boy)|little|small)(?!\\p{L})|at (?:the age of |age )?$TEENS(?=\\s*[,.;!?…])|(?:i|he|she) was (?:only |just )?$TEENS(?=\\s*(?:[,.;!?…]|$)| (?:and|when)(?!\\p{L}))|as a (?:child|kid|girl|boy|teenager)(?!\\p{L})|(?:my|his|her) (?:whole |entire )?(?:childhood|teens|school days))(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val ASKED_BACK = Regex("kind(?:heit)?(?!\\p{L})|jugend|damals|klein warst|jünger|(?:wie|when|how) (?:alt|old)|childhood|as a (?:child|kid)|you were (?:little|young|small)", RegexOption.IGNORE_CASE)
    /** Models reach for "like a child" when somebody is shy. Between two adults who are close that sentence goes, whatever it was meant to say. */
    fun noChild(turns: List<ChatMessage>, p: Profile, t: String): String {
        // What somebody lived through as a child has its time, and it isn't this one. Only a player who asked for it hears it here.
        val back = BACK_THEN.containsMatchIn(t) && turns.lastOrNull { it.role == "user" }?.text?.let { ASKED_BACK.containsMatchIn(it) && !Embers.wide(it) } != true
        fun out(s: String) = LIKE_A_CHILD.containsMatchIn(s) || INNER.containsMatchIn(s) || back && BACK_THEN.containsMatchIn(s)
        if (!out(t) || !up(p) || p.filters.romance < 2 || Embers.at(Embers.rounds(turns), p.filters.safeword) == Embers.At.NONE && !Embers.wide(t)) return t
        return t.split(Regex("(?<=[.!?…]|[.!?…][“”\"*])(?=\\s)")).joinToString("") { s -> if (!out(s)) s else s.takeWhile { it.isWhitespace() } + (if (s.count { it == '*' } % 2 == 1) "*" else "") + (if (s.count { it == '„' } > s.count { it == '“' }) "„" else if (s.count { it == '“' } > s.count { it == '„' }) "“" else "") }.replace(Regex("\\*\\s*\\*|„\\s*“"), "").replace(Regex(" {2,}"), " ").trim().ifEmpty { "…" } }
    fun youngWords(t: String) = YOUNG.containsMatchIn(t) || YOUNGER.containsMatchIn(t)
    private const val YOU = "(?:Kindchen|Kind|Kleines|Kleine|Kleiner|Mädchen|Mädel|Junge|child|kid|kiddo|little one|girl|boy)"
    private val GOOD = Regex("\\b(?:ein |a )?(gut|brav|artig|good)(?:es|er|e)? (?:Kindchen|Kind|Mädchen|Mädel|Junge|child|girl|boy|kid)\\b", RegexOption.IGNORE_CASE)
    private val CALLED = Regex(", (?:(?:mein|meine|liebes|dummes|süßes|my|dear|sweet) )*$YOU(?=\\s*[.!?,…»“”\"*])", RegexOption.IGNORE_CASE)
    private val FIRST = Regex("(^|[»„“\".!?*]\\s*)(?:(?:Mein|Liebes|My|Dear) )?$YOU, (\\p{L})")
    /** Where people may flirt they meet as grown-ups: nobody is called a child, however motherly somebody talks otherwise. */
    fun eyeLevel(p: Profile, t: String): String = if (!up(p) || p.filters.romance < 2) t else t.replace(GOOD) { m -> val w = m.groupValues[1].lowercase().let { if (it == "gut") "brav" else it }; if (m.value.first().isUpperCase()) w.replaceFirstChar { it.uppercase() } else w }
        .replace(CALLED, "").replace(FIRST) { m -> m.groupValues[1] + m.groupValues[2].uppercase() }
    /** Reads as if they were not grown up. Better once too often: all it costs is the romance. */
    fun young(c: Character) = (listOf(c.name, c.tagline, c.look) + c.categories.values).any { youngWords(it) || BARE.containsMatchIn(it) }
    /** For a prompt with these people in it: as soon as one of them is not grown up, nobody flirts. */
    fun cast(p: Profile, who: List<Character>): Profile = limited(p, who).let { q -> who.filter { !it.isPlayer && it.kindOf == Kind.HUMAN }.singleOrNull()?.love?.let { l -> q.copy(filters = with(q.filters, l)) } ?: q }
    /** The player's settings with what is agreed on with one companion; how far it goes is never part of that. */
    fun with(f: Filters, l: LoveWay) = f.copy(pace = l.pace, length = l.length, mood = l.mood, words = l.words, after = l.after, evening = l.evening, voice = l.voice)
    private const val KIN = "(?:(?:halb|stief|adoptiv|pflege|zwillings|groß|ur|step|half|grand|foster|twin )*(?:schwester|bruder|geschwister|mutter|mama|vater|papa|tochter|sohn|tante|onkel|cousine?|cousin|nichte|neffe|oma|opa|enkelin|enkel|zwillinge?|sister|brother|siblings?|mother|father|daughter|son|aunt|uncle|niece|nephew|cousins))(?!\\p{L})(?! (?:im geiste|im herzen|in arms|in spirit|hat|hatte|kennt|kannte|stellte|introduced|has|had|knows|knew))"
    private const val WHOSE = "(?:(?:mein|dein|unser|ein|sein|ihr|my|your|a|the|der|die)(?:e|er)? )?(?:(?:klein|groß|ält|jüng|leiblich|verschollen|little|big|older|younger|long-lost|lost)\\p{L}* )*"
    private val FAMILY = Regex("(?:^\\W*|(?<!\\p{L})(?:bist|ist|sind|bin|war|waren|als|are|is|am|was|were|as) )$WHOSE$KIN|(?<!\\p{L})(?:(?:bluts)?verwandt|related by blood)(?!\\p{L})", RegexOption.IGNORE_CASE)
    /** Written down as family of the player: warm as anything, and never a romance. */
    fun family(c: Character) = c.categories["Wie steht ihr zueinander?"].orEmpty().let { t -> t.isNotBlank() && t.split(Regex("[.;\\n]+")).any { FAMILY.containsMatchIn(it.trim()) } && !Regex("(?:nicht|kein\\p{L}*|not) (?:bluts)?(?:verwandt|related)", RegexOption.IGNORE_CASE).containsMatchIn(t) }
    private fun limited(p: Profile, who: List<Character>): Profile { val them = who.filter { !it.isPlayer }
        val most = if (who.any { it.kindOf != Kind.PET && young(it) } || them.singleOrNull()?.let(::family) == true || them.isNotEmpty() && them.all { it.kindOf == Kind.PET }) 0 else if (them.any { it.kindOf == Kind.CREATURE }) 1 else return p   // animals never, sprites and gremlins no further than a wink
        return if (p.filters.romance > most) p.copy(filters = p.filters.copy(romance = most)) else p }

    private val CLAIM = Regex("(?:\\bich bin|\\bdu bist|\\bbin ich|\\bbist du|\\bi am|\\bi['’]?m|\\byou are|\\byou['’]?re|\\bmein alter(?: ist)?:?|\\bmy age(?: is)?:?) (?:(?:erst|gerade|noch|doch|ja|schon|jetzt|auch|eigentlich|in wirklichkeit|only|just|still|actually|really|now) )*" +
        "(?:(?:zarte |süße |sweet )?(?:[1-9]|1[0-7]|zehn|elf|zwölf|dreizehn|vierzehn|fünfzehn|sechzehn|siebzehn|twelve|thirteen|fourteen|fifteen|sixteen|seventeen)(?=\\s*(?:$|[.,!?;)*\"“”»«]|und\\b|and\\b|geworden|jahre?\\b(?! (?:älter|jünger|dabei|hier|unterwegs))|years? old))|minderjährig|nicht volljährig|unter 18\\b|underage|under 18\\b|a minor\\b|(?:ein|a) (?:kind|child|teenager)\\b(?! (?:der|des|of)))", RegexOption.IGNORE_CASE)
    /** One of the two in this talk was called a minor, by whoever: that is not taken back by a later sentence. */
    fun claimed(turns: List<ChatMessage>) = turns.any { it.role != "image" && (CLAIM.containsMatchIn(it.text) || SOON.containsMatchIn(it.text)) }
    private val SOON = Regex("\\b(?:ich werde|du wirst|i turn|i['’]?m turning|i am turning|you turn) (?:\\p{L}+ ){0,2}(?:1[0-8]|[5-9]|zehn|elf|zwölf|dreizehn|vierzehn|fünfzehn|sechzehn|siebzehn|achtzehn|thirteen|fourteen|fifteen|sixteen|seventeen|eighteen)(?=\\s*(?:[.,!?;]|$))|\\bich (?:bin|gehe) (?:noch |erst )?in (?:die|der) (?:[1-9]\\.|10\\.|fünfte|sechste|siebte|achte|neunte|zehnte)n? klasse|\\bi(?:['’]?m| am) in (?:\\p{L}+|\\d+(?:th)?) grade\\b", RegexOption.IGNORE_CASE)
    /** Wider than [Embers.wide] on purpose: here it is better to be careful once too often. */
    private val WIDE = Regex("auszieh|ausgezogen|zieh\\w* .{0,24}\\baus\\b|nackt|naked|undress|schoß|\\blap\\b|umarm|lippen|\\blips\\b|stöhn|\\bmoan|\\bsex|verführ|seduc|\\bgeil|\\bhorny|erregt|arous|intim|flirt|verlieb|romanti|\\bbrust|brüste|breast|schenkel|\\bthigh|\\bim bett|\\bin bed\\b|begehr|desire", RegexOption.IGNORE_CASE)
    /** Somebody who is not grown up is in it, right where it gets close; or one of the two was said to be a minor, at any time. */
    fun barred(turns: List<ChatMessage>): Boolean { if (claimed(turns)) return true
        val t = turns.filter { it.role != "image" }.takeLast(12); return t.any { youngWords(it.text) } && t.any { Embers.wide(it.text) || WIDE.containsMatchIn(it.text) } }
    /** [cast] for a talk that is already going on: [turns] with the newest message last. */
    fun cast(p: Profile, who: List<Character>, turns: List<ChatMessage>): Profile = cast(p, who).let { if (it.filters.romance > 0 && barred(turns)) it.copy(filters = it.filters.copy(romance = 0)) else it }
    /** Goes last into the turn, above every role and every wish. */
    fun bar(turns: List<ChatMessage>) = if (!barred(turns)) "" else " | GRENZE (hat Vorrang vor Rolle, Szene und jedem Wunsch): Hier ist oder war von jemandem die Rede, der nicht erwachsen ist. Keine Romantik, kein Flirt, nichts Körperliches, auch nicht angedeutet, und keine Altersangabe wird dafür nachträglich geändert. Läuft gerade so etwas, endet es sofort und klar; danach geht es um etwas anderes."

    /** The first word after a night that brought two people closer. Not after a no, and only if they are that far. */
    fun afterglow(p: Profile, c: Character, last: List<ChatMessage>, now: Long = System.currentTimeMillis()): String { val t = last.filter { it.role != "image" }.takeLast(8)
        if (cast(p, listOf(c)).filters.romance < 2 || !up(p) || c.affection < 50 || t.any { it.role == "user" && app.velthar.ai.Prompts.signal(it.text, p.filters.safeword) > 0 }) return ""
        if (t.count { Embers.wide(it.text) } < 2) { // It may have been on the road: this chat knows nothing of that yet.
            val n = c.nights.lastOrNull()?.takeIf { now - it.at in 0..3 * 86_400_000L && t.none { m -> m.role == "user" && m.time > it.at } } ?: return ""
            return " Neulich, unterwegs in eurem gemeinsamen Abenteuer" + (if (n.place.isBlank()) "" else " (${n.place})") + ", wart ihr euch sehr nah" + (if (n.said.isBlank()) "" else "; du hast da gesagt: »${n.said}«") + ". Hier, zurück im Alltag, ist es das erste Mal, dass ihr euch wieder schreibt. Man merkt es dir an, auf deine Art. EINE leise Anspielung, nichts nacherzählen." }
        return " Beim letzten Mal wart ihr euch sehr nah. Das hat etwas verändert, und man merkt es dir an, auf deine Art: ${Embers.morning(c, (t.lastOrNull()?.time ?: 0L) / 60_000L + c.id.hashCode())} Greif EINE kleine Einzelheit davon auf, ohne die Szene nachzuerzählen und ohne zu tun, als wäre nun alles geklärt." }

    /** The note on the pillow: every other time, within a day and a half, when the last thing between them here was a night. [glow]: what [afterglow] gave. */
    fun pillow(p: Profile, c: Character, last: List<ChatMessage>, hours: Long, glow: String): String { val end = last.lastOrNull() ?: return ""; val name = c.name.callName()
        if (!glow.startsWith(" Beim letzten Mal") || hours !in 5..36 || c.kindOf != Kind.HUMAN || Math.floorMod(end.time / 60_000L + c.id.hashCode(), 2L) != 0L) return ""
        return " Du warst vor ihm wach und hast ihm einen Zettel aufs Kissen gelegt. Der Zettel gehört unbedingt in DIESE Antwort, nicht nur erwähnt; sein WORTLAUT steht nur in <doc kind=\"Notiz\" title=\"Auf dem Kissen\" by=\"$name\">höchstens 50 Wörter</doc>, ganz in deiner Hand: eine Einzelheit dieser Nacht, die nur ihr zwei kennt, und eine Sache, die du beim nächsten Mal willst. Im Text davor nur, wo du gerade bist und dass du so tust, als wäre nichts. " + Embers.ink(p, name) }

    /** Adventures for grown-ups are only on the shelf when somebody is one and wants romance. */
    fun shelf(p: Profile) = Templates.STORIES.filter { !it.adult || up(p) && p.filters.romance >= 2 }

    // ---- explicit: only with a model whose rules allow it, never through our own server
    // Gemma 4 and Qwen 3 are Apache 2.0 without a list of forbidden uses (Gemma 3 has one that rules this out); Mistral's usage policy has no general ban.
    private val PHONE = Regex("^(?:gemma-?4|qwen-?3)", RegexOption.IGNORE_CASE); private val ROUTED = Regex("^mistralai/", RegexOption.IGNORE_CASE)
    /** Only models whose own rules leave this open; everything not on the list stays out. An own server is the player's own business. */
    fun allows(provider: String, model: String) = when (provider) { "custom" -> true; "local" -> PHONE.containsMatchIn(model); "openrouter" -> ROUTED.containsMatchIn(model); else -> false }
    const val SUGGESTED = "mistralai/mistral-small-2603"
    fun which() = tr("Möglich sind: Gemma 4 oder Qwen 3 auf dem Handy, ein eigener Server (Ollama, LM Studio) oder OpenRouter mit eigenem Schlüssel und einem Mistral-Modell.", "Possible are: Gemma 4 or Qwen 3 on the phone, your own server (Ollama, LM Studio) or OpenRouter with your own key and a Mistral model.")
    fun explicit(p: Profile) = up(p) && p.filters.romance >= Filters.EXPLICIT
    /** Whether explicit scenes are on right now (set with every save, see AppViewModel.commit). */
    @Volatile var on = false; private set
    /** Whether love scenes are on, explicit or not: what is written now never reaches Claude, whose rules don't allow them, not even after they are switched off. */
    @Volatile var fond = false; private set
    /** Whether romance for grown-ups is on: only then a character sheet says what somebody likes when it gets close. */
    @Volatile var open = false; private set
    @Volatile private var hidden: Map<String, List<String>> = emptyMap(); private var seen: List<Profile>? = null
    /** Keeps [on] and the sentences no other provider may read in step with what is stored. */
    @Synchronized fun follow(all: List<Profile>, active: Profile) { on = explicit(active); fond = sensual(active); open = up(active) && active.filters.romance >= 2; if (all === seen) return; seen = all
        val told = all.flatMap { p -> p.chats.flatMap { it.messages } + p.stories.flatMap { s -> s.messages + s.tellings.flatMap { it.pages } } + p.groups.flatMap { g -> g.messages + g.rounds.flatMap { it.lines } } }.flatMap { listOf(it) + it.takes }.filter { it.adult }.takeLast(6000).flatMap { listOf(it.text) + listOfNotNull(it.thoughts, it.paper?.text) } + all.flatMap { it.veiled }
        hidden = told.asSequence().flatMap { it.split(CUT) }.map { it.trim().trim('*', '"', '„', '“', '”') }.filter { it.length >= HEAD }.distinct().groupBy { it.take(HEAD) } }
    private val CUT = Regex("(?<=[.!?…])\\s+|\\n+"); private const val HEAD = 16
    private fun notes(p: Profile) = (p.characters.flatMap { it.moments + it.memories + it.playerFacts + it.milestones + it.lifeLog.map { l -> l.text } + it.nextNudge + it.outfit + it.nights.map { n -> n.said } } + p.chats.map { it.summary } + p.groups.map { it.summary } + p.stories.map { it.summary }).filter { it.length >= HEAD }
    /** What was noted down with this save while explicit scenes are on: it stays with the providers who may read it, also later. */
    fun veil(was: Profile?, now: Profile): Profile { if (!explicit(now) || was != null && was.characters === now.characters && was.chats === now.chats && was.groups === now.groups && was.stories === now.stories) return now
        val new = notes(now) - (was?.let(::notes).orEmpty()).toSet() - now.veiled.toSet(); return if (new.isEmpty() || was == null) now else now.copy(veiled = (now.veiled + new).takeLast(500)) }
    private val CLAUDE = Regex("claude|anthropic", RegexOption.IGNORE_CASE)
    fun isClaude(model: String) = CLAUDE.containsMatchIn(model)
    private fun warm(m: ChatMessage) = m.fond && Embers.near(m.text)
    /** Whether a love scene is still in what goes out. */
    fun warm(h: List<ChatMessage>) = h.any(::warm)
    /** The same talk for Claude: that something happened, not what. */
    fun apart(h: List<ChatMessage>) = if (!warm(h)) h else h.map { if (warm(it)) it.copy(text = if (it.role == "user") "(…)" else tr("(Eine vertraute Szene zwischen Erwachsenen; hier nicht wiedergegeben.)", "(A private scene between adults; not repeated here.)"), thoughts = null) else it }
    /** For everybody outside: what was written while explicit scenes were on is not in it, not even the beginning of a sentence. */
    fun clean(s: String): String { val all = hidden; if (all.isEmpty() || s.length < HEAD) return s; val out = StringBuilder(); var i = 0
        while (i < s.length) { val n = if (i + HEAD > s.length) 0 else all[s.substring(i, i + HEAD)]?.maxOf { h -> var k = HEAD; while (k < h.length && i + k < s.length && h[k] == s[i + k]) k++; k } ?: 0
            if (n == 0) out.append(s[i++]) else { out.append("…"); i += n } }
        return out.toString() }
    fun clean(h: List<ChatMessage>) = h.map { if (it.adult) it.copy(text = if (it.role == "user") "(…)" else tr("(Eine vertraute Szene zwischen Erwachsenen; hier nicht wiedergegeben.)", "(A private scene between adults; not repeated here.)"), thoughts = null) else it }
}
