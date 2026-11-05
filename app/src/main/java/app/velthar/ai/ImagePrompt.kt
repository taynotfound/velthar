package app.velthar.ai

/**
 * Builds Stable Diffusion prompts that survive a weak (on-device) language model.
 *
 * The model only *suggests* tags. Everything it returns is cleaned and filtered here, a keyword
 * dictionary adds setting and mood straight from the German/English text, and the result is
 * assembled in a fixed order within SD 1.5's ~75-token window:
 *   fixed character look → setting → action/mood → quality.
 * If the model returns garbage (prose, German, markdown, refusals), the dictionary alone still
 * gives a usable picture, and the character's colours can never be overwritten.
 */
object ImagePrompt {
    /** Rough CLIP budget in words (≈ 1.3 tokens per word), leaving room for the quality suffix. */
    private const val MAX_WORDS = 52

    private val BANNED = Regex(
        "\\b(nsfw|nude|naked|nudity|nipples?|sex|sexy|erotic|lingerie|underwear|child|children|kid|kids|teen|teenager|loli|underage|" +
            "text|words|letters|caption|watermark|signature|logo|gore|blood|guts)\\b",
    )
    /** Body/colour words: in a scene they would fight the character's fixed look. */
    private val LOOK_WORDS = Regex("\\b(hair|fur|eyes?|skin|beard|horns?|ears?|tail|blonde|brunette|redhead|freckles)\\b")
    private val GERMAN = Regex("\\b(und|der|die|das|mit|ein|eine|ist|sich|nicht|auf|im|zu|von|den|dem|des|ich|du|er|wir|ihr|kann|nur|leider|kein|keine|da|bin|sind|hat|wird|oder|aber|als|wie|auch|noch|mich|dich|uns|sehr|hier|dort)\\b")
    private val PREFACE = Regex("^(sure|here|okay|ok|of course|certainly|prompt|tags|output|answer|i can|i'm|as an ai)\\b.*?[:!.]\\s*", RegexOption.IGNORE_CASE)

    /** Turns any model reply into clean, short, English, comma-separated tags. */
    fun sanitize(raw: String, maxTags: Int = 12, scene: Boolean = false): List<String> {
        val text = raw
            .replace(Regex("<think>.*?</think>", RegexOption.DOT_MATCHES_ALL), " ")
            .replace(Regex("```[a-z]*"), " ")
            .lines().map { it.trim() }.filter { it.isNotEmpty() }
            .map { it.replace(PREFACE, "") }
            .filter { it.isNotEmpty() }
            .joinToString(", ")
        return text.lowercase()
            .replace(Regex("[*_#>\"“”„`\\[\\]{}()|]"), " ")
            .replace(Regex("[^a-z0-9 ,'\\-]"), " ")      // drops umlauts/emoji → German leftovers become obvious
            .split(',', ';', '.', '\n')
            .map { it.trim().replace(Regex("\\s+"), " ").trim('-', '\'', ' ') }
            .filter { t ->
                t.length in 3..48 && t.split(' ').size <= 6 &&
                    !BANNED.containsMatchIn(t) && !GERMAN.containsMatchIn(t) &&
                    // Scenes must not repaint the character (no "brown fur", "blonde hair").
                    !(scene && LOOK_WORDS.containsMatchIn(t))
            }
            .distinct()
            .take(maxTags)
    }

    private enum class Kind { PLACE, LIGHT, ACTION }

    /** German + English cue words → visual tags, grouped so one long place list can't crowd out the action. */
    private val CUES: List<Triple<Kind, Regex, String>> = listOf(
        Kind.PLACE to "flüsterwald|whisperwood" to "misty enchanted forest, glowing mushrooms",
        Kind.PLACE to "gasthaus|taverne|schenke|wirtshaus|tavern|\\binn\\b" to "cozy tavern interior, warm firelight",
        Kind.PLACE to "bibliothek|library|bücherregal" to "old library, bookshelves",
        Kind.PLACE to "schmiede|forge|amboss|anvil" to "blacksmith forge, glowing embers",
        Kind.PLACE to "markt|market|basar" to "busy market square",
        Kind.PLACE to "hafen|harbor|harbour|pier" to "harbor, ships",
        Kind.PLACE to "\\bmeer|ocean|\\bsea\\b|strand|beach|küste" to "seaside, waves",
        Kind.PLACE to "sumpf|\\bmoor\\b|swamp|marsh" to "foggy swamp",
        Kind.PLACE to "höhle|\\bcave|grotte|stollen|unterwurzel" to "dark cave, glowing crystals",
        Kind.PLACE to "\\bburg\\b|festung|schloss|castle|fortress|\\bturm|tower" to "stone castle",
        Kind.PLACE to "ruine|ruins" to "ancient ruins",
        Kind.PLACE to "tempel|temple|schrein|shrine" to "old temple",
        Kind.PLACE to "küche|kitchen" to "rustic kitchen",
        Kind.PLACE to "garten|garden|wiese|meadow" to "flower meadow",
        Kind.PLACE to "gebirge|mountain|gipfel|klippe|cliff" to "mountains",
        Kind.PLACE to "wald|forest|woods" to "forest",
        Kind.LIGHT to "lagerfeuer|campfire|feuerstelle|kamin|fireplace" to "campfire glow",
        Kind.LIGHT to "schnee|snow|frost|winter" to "snow",
        Kind.LIGHT to "regen|regn|rain|gewitter|storm" to "rain",
        Kind.LIGHT to "nebel|\\bfog|\\bmist" to "fog",
        Kind.LIGHT to "sonnenuntergang|sunset|abendrot|dämmerung|dusk" to "sunset, golden hour",
        Kind.LIGHT to "sonnenaufgang|sunrise|morgengrauen|dawn" to "soft morning light",
        Kind.LIGHT to "kerze|candle" to "candlelight",
        Kind.LIGHT to "\\bmond|moon" to "moonlight",
        Kind.LIGHT to "nacht|night|mitternacht|sterne|stars" to "night",
        Kind.ACTION to "lacht|lachen|grinst|lächelt|kichert|laugh|smil|grin|giggl" to "smiling",
        Kind.ACTION to "weint|traurig|tränen|\\bcries|\\bsad\\b|tears" to "sad expression",
        Kind.ACTION to "wütend|zornig|knurrt|angry|growl" to "angry expression",
        Kind.ACTION to "erschrocken|ängstlich|scared|afraid" to "frightened",
        Kind.ACTION to "schläft|schlafend|döst|sleep" to "sleeping, curled up",
        Kind.ACTION to "kämpft|kampf|zieht das schwert|fight|battle" to "dynamic action pose",
        Kind.ACTION to "tanzt|tanzen|dance" to "dancing",
        Kind.ACTION to "liest|lesen|reads|reading" to "reading a book",
        Kind.ACTION to "laute|lute|singt|sings" to "playing a lute",
        Kind.ACTION to "trinkt|trinken|drinks|becher|krug|\\bmug" to "holding a mug",
        Kind.ACTION to "isst|essen|frisst|kaut|\\beats|eating" to "eating",
        Kind.ACTION to "löffel|spoon" to "holding a brass spoon",
        Kind.ACTION to "knopf|knöpfe|button" to "shiny buttons",
        Kind.ACTION to "\\bring\\b" to "small gold ring",
        Kind.ACTION to "tauscht|tausch|trade|geschenk|gift|überreicht" to "holding out a trinket",
        Kind.ACTION to "runen|rune" to "glowing runes",
        Kind.ACTION to "\\bkarte|\\bmap\\b" to "old map",
        Kind.ACTION to "schulter|shoulder" to "sitting on a shoulder",
    ).map { (kr, v) -> Triple(kr.first, Regex(kr.second, RegexOption.IGNORE_CASE), v) }

    /** Setting/light/action tags read straight from the text, no model needed: at most two of each kind. */
    fun cues(text: String, max: Int = 6): List<String> {
        val hits = CUES.filter { it.second.containsMatchIn(text) }
        fun of(k: Kind, n: Int) = hits.filter { it.first == k }.flatMap { it.third.split(", ") }.distinct().take(n)
        return (of(Kind.PLACE, 2) + of(Kind.ACTION, 2) + of(Kind.LIGHT, 2)).take(max)
    }

    private fun words(tags: List<String>) = tags.sumOf { it.split(' ').size }

    /**
     * Final prompt: fixed look first (never trimmed below its first tags), then setting cues,
     * then the model's scene tags, cut to the word budget, then quality tags.
     */
    fun compose(look: List<String>, cues: List<String> = emptyList(), scene: List<String> = emptyList(), portrait: Boolean = false, others: List<List<String>> = emptyList()): String {
        val out = mutableListOf<String>()
        fun add(tags: List<String>, budget: Int) {
            for (t in tags) if (t !in out && words(out) + t.split(' ').size <= budget) out += t
        }
        add(look, if (others.isEmpty()) 30 else 22)
        others.forEach { add(it.take(6), MAX_WORDS - 16) }      // second character in a story scene, shorter
        if (portrait) add(listOf("portrait", "centered", "simple background"), MAX_WORDS)
        add(cues, MAX_WORDS - 6)
        add(scene, MAX_WORDS)
        return (out + listOf("fantasy art", "digital painting", "highly detailed", "best quality")).joinToString(", ")
    }

    /** German appearance text → rough English tags when no model is available at all. */
    private val LOOK_DICT = listOf(
        "moosgrün" to "moss green", "grün" to "green", "rot" to "red", "kupferrot" to "copper red", "blau" to "blue", "gelb" to "yellow",
        "schwarz" to "black", "rabenschwarz" to "raven black", "weiß" to "white", "weißblond" to "platinum blonde", "blond" to "blonde",
        "grau" to "grey", "braun" to "brown", "golden" to "golden", "silber" to "silver", "bernstein" to "amber", "violett" to "violet", "lila" to "purple",
        "haar" to "hair", "zöpfe" to "braids", "locken" to "curly hair", "bart" to "beard", "fell" to "fur", "augen" to "eyes", "hörner" to "horns",
        "narbe" to "scar", "sommersprossen" to "freckles", "flügel" to "wings", "schwanz" to "tail", "ohren" to "ears", "krallen" to "claws",
        "groß" to "tall", "klein" to "small", "katzengroß" to "tiny", "breitschultrig" to "broad shoulders", "schmal" to "slender", "rundlich" to "plump",
        "kettenhemd" to "chainmail", "mantel" to "coat", "umhang" to "cloak", "robe" to "robe", "rüstung" to "armor", "handschuhe" to "gloves",
        "tätowiert" to "tattoos", "runen" to "rune tattoos", "laute" to "lute", "tasche" to "pouch",
    )
    private val CREATURE = Regex("fell|pfote|schwanz|schnauze|krallen|flügel|schuppen|fur\\b|paws?|snout|scales|wings", RegexOption.IGNORE_CASE)

    fun fallbackLook(name: String, appearance: String): List<String> {
        val a = appearance.lowercase()
        // Colour + noun pairs ("moosgrünes Fell" → "moss green fur") keep colours attached to the right part.
        val pairs = Regex("(\\p{L}+?)(?:e|es|er|en|em)?\\s+(\\p{L}+)").findAll(a).mapNotNull { m ->
            val col = LOOK_DICT.firstOrNull { (de, _) -> m.groupValues[1].startsWith(de) && de in listOf("moosgrün", "grün", "rot", "kupferrot", "blau", "gelb", "schwarz", "rabenschwarz", "weiß", "weißblond", "blond", "grau", "braun", "golden", "silber", "bernstein", "violett", "lila") }?.second
            val noun = LOOK_DICT.firstOrNull { (de, _) -> m.groupValues[2].startsWith(de) }?.second
            if (col != null && noun != null && col != noun) "$col $noun" else null
        }.toList()
        val singles = LOOK_DICT.filter { (de, _) -> de in a }.map { it.second }.filter { s -> pairs.none { s in it } }
        val base = if (CREATURE.containsMatchIn(a)) listOf("small fantasy creature", "furry") else listOf("adult fantasy character")
        return (base + pairs + singles + if (CREATURE.containsMatchIn(a)) listOf("no humans") else emptyList()).distinct().take(12)
            .ifEmpty { listOf("fantasy character named ${name.lowercase()}") }
    }
}
