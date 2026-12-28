package app.velthar.ai

import app.velthar.data.ChatMessage

/** What companions learn about the player. The reply should carry it along in <fact>; when it doesn't, a small helper reads the message once more. */
object Facts {
    fun ask(said: String, name: String, known: List<String>): Pair<String, List<ChatMessage>> =
        ("Du führst Notizen über den Spieler eines Rollenspiels (er heißt $name). Lies seine Nachricht. Erzählt er etwas über sein eigenes Leben, das neu ist und länger wahr bleibt (Menschen, Tiere, Vorlieben, Beruf, Pläne, Sorgen), " +
            "schreib EINE Zeile: \"FAKT: \" und einen kurzen Satz auf ${Prompts.LANG} in der dritten Person mit seinem Namen. Nur was wirklich dasteht, nichts dazu. Spielhandlungen, Gegenstände im Spiel, Fragen und Stimmungen des Augenblicks sind nichts zum Merken: dann nur \"FAKT: -\"." +
            (if (known.isEmpty()) "" else " Schon bekannt: " + known.takeLast(12).joinToString(" | "))) to listOf(ChatMessage("user", said.take(1200)))

    /** The helper's line, if it says something that stands in the message and isn't known yet. */
    fun read(raw: String, said: String, name: String, known: List<String>): String? {
        val f = Regex("(?im)^\\W*(?:FAKT|FACT)\\W*:\\s*(.+)$").find(raw)?.groupValues?.get(1)?.trim()?.trim('"', '„', '“', '*')?.trim() ?: return null
        if (f.length !in 8..160 || !f.any { it.isLetter() }) return null
        val told = words(said); val mine = words(f) - words(name)
        // Something of it has to come from the player's own words.
        if (mine.none { w -> told.any { it.take(5) == w.take(5) } }) return null
        return f.takeIf { isNew(it, known) }
    }

    /** False when the same thing is already noted in nearly the same words. */
    fun isNew(fact: String, known: List<String>): Boolean { val a = words(fact); return known.none { k -> val b = words(k); k.equals(fact, true) || (a.size >= 3 && b.containsAll(a) && clue(k) == clue(fact)) } }

    // ---- what stays when there is much of it
    const val MOST = 120; private const val SHOWN = 25; private const val LASTING = 10
    /** People, animals, birthdays, health, home and work: what a friend never forgets, however long ago it was said. */
    private val CORE = Regex("(?i)(?<!\\p{L})(heißt|genannt|name|(?:groß|stief)?(?:mutter|vater|eltern|schwester|bruder)|geschwister|mama|papa|oma|opa|tochter|sohn|kind(?:er)?|baby|frau|mann|freundin|freund|partner(?:in)?|verheiratet|verlobt|hund|hündin|kater|katze|geburtstag|geboren|jahre alt|allerg\\p{L}*|krank\\p{L}*|diabet\\p{L}*|asthma|depress\\p{L}*|angst|verstorben|gestorben|tot|vegan\\p{L}*|vegetari\\p{L}*|wohnt|lebt in|arbeitet|beruf|studiert|" +
        "called|mother|father|mom|mum|dad|parents|sister|brother|siblings|grand(?:mother|father|ma|pa)|daughter|son|child(?:ren)?|wife|husband|girlfriend|boyfriend|married|engaged|dog|cat|birthday|born|years old|ill(?:ness)?|sick|afraid|fear|died|dead|lives in|works|job|studies)(?!\\p{L})")
    fun lasting(fact: String) = CORE.containsMatchIn(fact)
    /** For the character's sheet: the latest, and of the older ones those that last. In the order they were told. */
    fun shown(all: List<String>, most: Int = SHOWN, last: Int = LASTING): List<String> { if (all.size <= most) return all; val old = all.dropLast(most - last); val keep = old.filter(::lasting).takeLast(last); return keep + all.takeLast(most - keep.size).filter { it !in keep } }

    // ---- what stays between the two of you
    private val PRIVATE = Regex("(?i)(?<!\\p{L})(\\p{L}*(?:angst|ängste|panik|streit|schulden|krankheit|kummer)|ängstlich\\p{L}*|fürchtet|krank\\p{L}*|allerg\\p{L}*|diabet\\p{L}*|asthma|depress\\p{L}*|diagnos\\p{L}*|therap\\p{L}*|psych\\p{L}*|medikament\\p{L}*|schwanger\\p{L}*|operation|geheim\\p{L}*|heimlich|niemand\\p{L}*|verliebt|getrennt|trennung|geschieden|scheidung|ex-?(?:freund|frau|mann|partner)\\p{L}*|einsam\\p{L}*|allein|weint\\p{L}*|geweint|traurig|sorgen?|sorgt sich|belastet|überfordert|geld|gehalt|pleite|gekündigt|arbeitslos|gestorben|verstorben|tot|tod|beerdigung|trauert|alkohol|süchtig|trinkt zu viel|schämt|gemobbt|mobbing|" +
        "afraid|scared|fears?|anxi\\p{L}*|panic|ill(?:ness)?|sick\\p{L}*|diseases?|doctor|therap(?:y|ist)|medication|pregnant|surgery|secret\\p{L}*|nobody|in love|broke up|break-?up|divorc\\p{L}*|ex-?(?:boyfriend|girlfriend|wife|husband|partner)|lonely|alone|cr(?:ies|ied|ying)|sad|worr\\p{L}*|money|debts?|salary|fired|unemployed|died|dead|death|funeral|griev\\p{L}*|alcohol|addict\\p{L}*|ashamed|bullied|argument|fights?)(?!\\p{L})")
    /** Fears, health, love, quarrels, money, grief: told to one friend, not to the town. Those are never passed on. */
    fun private(fact: String) = PRIVATE.containsMatchIn(fact)
    fun tellable(facts: List<String>) = facts.filterNot(::private)
    /** One or more new ones; what has to go when there are too many is small talk first. */
    fun add(all: List<String>, new: List<String>): List<String> { val out = (all + new).toMutableList(); while (out.size > MOST) { val i = out.subList(0, MOST / 2).indexOfFirst { !lasting(it) }; out.removeAt(i.coerceAtLeast(0)) }; return out }

    // "mag" and "mag nicht" are not the same; numbers count too.
    private fun clue(s: String) = Regex("(?i)(?<!\\p{L})(nicht|nie|kein\\p{L}*|mehr|not|never|no|\\p{L}+n't)(?!\\p{L})|\\d+").findAll(s).map { it.value.lowercase() }.toSet()
    private fun words(s: String) = Regex("\\p{L}{3,}").findAll(s.lowercase()).map { it.value }.filterNot { it in SMALL }.toSet()
    private val SMALL = setOf("der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "einer", "einem", "und", "ist", "hat", "mit", "sein", "seine", "seinen", "seiner", "ihr", "ihre", "mein", "meine", "ich", "sich", "the", "and", "has", "his", "her", "their", "with", "for", "are")
}
