package app.velthar.ai

import app.velthar.data.Items

/**
 * Cheap, deterministic help against the most common hallucination in companion chats: the player says
 * "my golden sword" or "lend me your telescope", and the model plays along although nobody has one.
 * Before the turn we look at what the message claims and tell the model what is really in the bags;
 * after the turn we can recover a real gift the model forgot to book.
 */
object Claims {
    private val VERB_DE = Regex("\\b(geb|gib|schenk|reich|überreich|leg|zeig|zieh|hol|nehm|nimm|wirf|werf|benutz|trink|ess|iss|biet|leih|halt|schwing|setz|spiel|lies|les|schau|guck|tausch|verkauf|kauf|zück|zuck|öffne|klapp)\\p{L}*", RegexOption.IGNORE_CASE)
    private val VERB_EN = Regex("\\b(give|hand|offer|show|draw|pull|take|use|drink|eat|lend|hold|swing|play|read|check|look|trade|sell|open)\\w*", RegexOption.IGNORE_CASE)
    private val MINE_DE = Regex("\\bmein(?:e|en|em|er|es)?\\s+((?:[a-zäöüß-]+\\s+){0,2})([A-ZÄÖÜ][\\p{L}-]{2,})")
    private val YOURS_DE = Regex("\\bdein(?:e|en|em|er|es)?\\s+((?:[a-zäöüß-]+\\s+){0,2})([A-ZÄÖÜ][\\p{L}-]{2,})")
    private val MINE_EN = Regex("\\bmy\\s+((?:[a-z-]+\\s+){0,2})([a-z-]{3,})\\b", RegexOption.IGNORE_CASE)
    private val YOURS_EN = Regex("\\byour\\s+((?:[a-z-]+\\s+){0,2})([a-z-]{3,})\\b", RegexOption.IGNORE_CASE)

    /** Things you "have" that are not things in a bag: body, people, feelings, ideas, places. */
    private val NOT_ITEMS = setOf(
        "hand", "hände", "arm", "arme", "kopf", "herz", "name", "namen", "zeit", "leben", "augen", "auge", "mund", "lippen", "finger",
        "schulter", "schultern", "stimme", "meinung", "frage", "antwort", "geschichte", "geheimnis", "gefühl", "gefühle", "wort", "worte",
        "ehre", "platz", "tag", "nacht", "zimmer", "haus", "zuhause", "haar", "haare", "gesicht", "körper", "bein", "beine", "fuß", "füße",
        "rücken", "seite", "weg", "ruhe", "liebe", "hilfe", "idee", "plan", "job", "arbeit", "familie", "mutter", "vater", "bruder",
        "schwester", "freund", "freundin", "freunde", "katze", "hund", "kind", "kinder", "partner", "partnerin", "chef", "chefin", "wange",
        "stirn", "nacken", "hals", "knie", "schoß", "atem", "blick", "lächeln", "mut", "angst", "sorge", "sorgen", "traum", "träume",
        "lieblingsessen", "lieblingsbuch", "vertrauen", "wunsch", "rat", "gesellschaft", "aufmerksamkeit", "geduld", "kopfschmerzen",
        "hand", "hands", "arm", "arms", "head", "heart", "name", "time", "life", "eyes", "eye", "mouth", "lips", "finger", "fingers",
        "shoulder", "shoulders", "voice", "opinion", "question", "answer", "story", "secret", "feeling", "feelings", "word", "words",
        "honor", "honour", "place", "day", "night", "room", "house", "home", "hair", "face", "body", "leg", "legs", "foot", "feet", "back",
        "side", "way", "love", "help", "idea", "plan", "job", "work", "family", "mother", "father", "brother", "sister", "friend",
        "friends", "cat", "dog", "kid", "kids", "partner", "boss", "cheek", "neck", "knee", "lap", "breath", "gaze", "smile", "courage",
        "fear", "worry", "dream", "dreams", "trust", "wish", "advice", "company", "attention", "patience", "own", "best", "favourite",
        "favorite", "mind", "thoughts", "turn", "hand.", "self", "dear", "love,",
    )

    private val CUT = setOf("is", "are", "was", "to", "and", "for", "with", "at", "in", "on", "of", "the", "a", "an", "that", "it", "into", "from", "und", "zu", "für", "mit")

    private fun nouns(text: String, de: Regex, en: Regex): List<String> {
        val found = (de.findAll(text) + en.findAll(text)).map { m ->
            (m.groupValues[1] + m.groupValues[2]).trim().split(Regex("\\s+")).takeWhile { it.lowercase() !in CUT }.joinToString(" ")
        }.filter { it.isNotBlank() }
        return found.filter { phrase -> phrase.split(' ').last().lowercase().trim('.', ',', '!', '?') !in NOT_ITEMS }.distinct().toList()
    }

    private fun acts(text: String) = '*' in text || VERB_DE.containsMatchIn(text) || VERB_EN.containsMatchIn(text)

    /** Items the player refers to as theirs but doesn't carry, and items they ask of the companion that it doesn't carry. */
    fun missing(text: String, myBag: List<String>, theirBag: List<String>): Pair<List<String>, List<String>> {
        if (!acts(text)) return emptyList<String>() to emptyList()
        fun has(bag: List<String>, phrase: String) = bag.any { Items.same(it, phrase) || Items.mentioned(it, phrase) || Items.mentioned(phrase, it) }
        val mine = nouns(text, MINE_DE, MINE_EN).filterNot { has(myBag, it) }
        val theirs = nouns(text, YOURS_DE, YOURS_EN).filterNot { has(theirBag, it) }
        return mine to theirs
    }

    /** A real item from the player's bag that the message offers to the companion ("Ich gebe dir mein Messer"). */
    fun offered(text: String, myBag: List<String>): String? {
        if (!GIVE.containsMatchIn(text)) return null
        val named = nouns(text, MINE_DE, MINE_EN)
        return myBag.firstOrNull { item -> named.any { Items.same(item, it) || Items.mentioned(item, it) } }
    }

    /** A short note for the model's context, or "" when everything the message mentions is really there. */
    fun hint(text: String, myBag: List<String>, theirBag: List<String>, them: String): String {
        val (mine, theirs) = missing(text, myBag, theirBag)
        val gift = offered(text, myBag)
        if (mine.isEmpty() && theirs.isEmpty() && gift == null) return ""
        return buildString {
            append(" | BESITZ-CHECK:")
            // Small models mix up who gives whom: say it plainly.
            if (gift != null) append(" Der SPIELER bietet $them gerade \"$gift\" aus SEINER Tasche an. Nimmt $them es an, wandert es zu $them (beide Listen anhängen).")
            if (mine.isNotEmpty()) append(" Der Spieler hat NICHT bei sich: ${mine.joinToString()}. Will er es in der Szene benutzen oder hergeben, greift er ins Leere – reagiere glaubwürdig (Erzählungen aus seinem Leben sind davon unberührt).")
            if (theirs.isNotEmpty()) append(" $them hat NICHT bei sich: ${theirs.joinToString()} – kann es also weder zeigen noch hergeben.")
        }
    }

    private val GIVE = Regex("\\b(geb|schenk|reich|überreich|leg\\p{L}*\\s+dir|für dich|give|hand|offer|this is for you|for you)\\p{L}*", RegexOption.IGNORE_CASE)
    private val REFUSE = Regex("\\b(nein|behalt|zurück|lehnt ab|nimmt es nicht|nimmt ihn nicht|nimmt sie nicht|will (es|ihn|sie) nicht|no\\b|keep it|refuse|gives it back|push(es)? it back)", RegexOption.IGNORE_CASE)

    private val TAKE = Regex("\\b(nimm|nehm|greif|schnapp|pack|klau|stibitz|steck|gib mir|gibst du mir|her damit|take|grab|snatch|pocket|steal|give me|hand me)\\p{L}*", RegexOption.IGNORE_CASE)

    /**
     * The reverse: the player takes (or asks for) something the companion really carries, the reply goes
     * along with it, but the model wrote no inventory lists. Returns the item from the companion's bag.
     */
    fun inferredTake(userText: String, replyText: String, theirBag: List<String>): String? {
        if (!TAKE.containsMatchIn(userText) || REFUSE.containsMatchIn(replyText)) return null
        return theirBag.firstOrNull { Items.mentioned(userText, it) && Items.mentioned(replyText, it) }
    }

    private val COUNT_WORDS = mapOf("zwei" to 2, "drei" to 3, "vier" to 4, "fünf" to 5, "sechs" to 6, "sieben" to 7, "acht" to 8, "neun" to 9, "zehn" to 10, "zwölf" to 12,
        "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "twelve" to 12)

    /**
     * Taking one from a stack: "Drei kandierte Käfer" → the owner keeps "2 kandierte Käfer", the taker gets
     * "1 kandierte Käfer". Not a stack (or the player says all of them): the whole item moves (null, item).
     */
    fun splitOne(item: String, userText: String = ""): Pair<String?, String> {
        if (Regex("\\b(alle|all|sämtlich)", RegexOption.IGNORE_CASE).containsMatchIn(userText)) return null to item
        val first = item.substringBefore(' ')
        val n = first.toIntOrNull() ?: COUNT_WORDS[first.lowercase()] ?: return null to item
        val rest = item.substringAfter(' ')
        if (n < 2 || rest == item) return null to item
        return "${n - 1} $rest" to "1 $rest"
    }

    /**
     * The player handed over something they really carry, the reply clearly deals with it and doesn't refuse,
     * but the model wrote no inventory lists: book the gift anyway. Returns the item from the player's bag.
     */
    fun inferredGift(userText: String, replyText: String, myBag: List<String>): String? {
        if (!GIVE.containsMatchIn(userText) || REFUSE.containsMatchIn(replyText)) return null
        val named = nouns(userText, MINE_DE, MINE_EN)
        return myBag.firstOrNull { item ->
            named.any { Items.same(item, it) || Items.mentioned(item, it) } && Items.mentioned(replyText, item)
        }
    }
}
