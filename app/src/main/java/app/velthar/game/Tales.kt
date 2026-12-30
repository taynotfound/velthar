package app.velthar.game

import app.velthar.data.*

/**
 * "I only wanted to buy coffee beans, and then …": you tell somebody what you have been through. Which of your adventures it is about is
 * read off the words (title, village, place, a find). Those who weren't there only learn what you say; those who were remember it with you.
 */
object Tales {
    private const val KEEP = 6; private const val MOST = 260
    private val TELLS = Regex("\\b(?:eigentlich|dann|plötzlich|geschah|geschehen|passiert|erlebt|unterwegs|abenteuer|erzähl\\w*|ereignisse|wollte|war(?:en|st)?|kam(?:en)?|bekommen|gefunden|gelandet|bin (?:ich|dort|da)|ha(?:be?|tte)n? (?:ich|wir|dort|da)|ich hab\\w*|" +
        "actually|then|suddenly|happened|adventure|tell you|told|wanted|was|were|went|came|got|found|ended up)\\b", RegexOption.IGNORE_CASE)
    /** Places every other adventure has: they alone say nothing. */
    private val COMMON = setOf("taverne", "marktplatz", "markt", "wald", "dorf", "stadt", "keller", "straße", "hafen", "schloss", "burg", "höhle", "brücke", "tempel", "turm", "haus", "zimmer", "küche", "gasthaus", "schänke", "bibliothek", "friedhof", "eingang", "unterwegs", "tavern", "market", "forest", "village", "cellar", "street", "harbour", "castle", "cave", "bridge", "temple", "tower", "house", "kitchen", "library", "entrance")
    private fun words(t: String) = Regex("\\p{L}{4,}").findAll(t.lowercase()).map { it.value }.toList()
    private fun has(text: String, phrase: String) = phrase.length >= 4 && Regex("(?<!\\p{L})" + Regex.escape(phrase) + "s?(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(text)

    /** What one can tell of: played, and not dreamt. The latest first. */
    fun open(p: Profile) = p.stories.filter { s -> !Dreams.isDream(s) && s.title.isNotBlank() && s.messages.any { it.role == "user" } && s.messages.any { it.role == "assistant" } }.sortedByDescending { it.lastPlayed }
    fun places(s: Story): List<String> = (s.marks.map { it.state.location } + s.state.location).flatMap { it.split(Regex("[,·(;:–—/]")) }.map { it.trim(' ', ')', '.') }.filter { it.length in 4..40 }.distinctBy { it.lowercase() }
    private fun village(p: Profile, s: Story) = s.villageId?.let { id -> p.villages.firstOrNull { it.id == id }?.name }.orEmpty()
    /** What the player still carries from there. */
    fun finds(p: Profile, s: Story) = p.bag.filter { p.itemNotes[it]?.contains("»${s.title}«") == true || p.itemNotes[it]?.contains("\"${s.title}\"") == true }

    private fun score(text: String, p: Profile, s: Story): Int { val said = words(text)
        fun find(item: String) = words(item).any { w -> said.any { it == w || it.length >= 5 && w.endsWith(it) || w.length >= 5 && (it == w + "s" || it == w + "n") } }
        return (if (has(text, s.title)) 4 else 0) + (if (has(text, village(p, s))) 3 else 0) + (if (places(s).any { it.lowercase() !in COMMON && has(text, it) }) 2 else 0) + (if (finds(p, s).any(::find)) 2 else 0) + (if (s.state.npcs.keys.any { has(text, it.callName()) }) 1 else 0) }
    /** The adventure these words are about; null when they are about something else. */
    fun meant(text: String, p: Profile, except: String? = null): Story? { val sure = Regex("[»\"„“«]").containsMatchIn(text); if (text.length < 25 || !TELLS.containsMatchIn(text) && !sure) return null
        return open(p).filter { it.id != except }.map { it to score(text, p, it) }.filter { it.second >= 2 }.maxByOrNull { it.second }?.first }
    /** Told in several messages: whoever goes on telling is still at the same adventure. */
    fun now(text: String, before: List<ChatMessage>, p: Profile, except: String? = null): Story? = meant(text, p, except) ?: if (text.length < 40 || !TELLS.containsMatchIn(text)) null else
        before.takeLast(KEEP).filter { it.role == "user" && it.text != text && System.currentTimeMillis() - it.time < 4 * 3_600_000L }.asReversed().firstNotNullOfOrNull { meant(it.text, p, except) }

    /** What those who were along remember: the pages closest to what was just said. Nothing intimate, and nothing written for one model only. */
    private fun pages(text: String, s: Story): String { val said = words(text).toSet()
        return s.messages.filter { it.role == "assistant" && !it.adult && !Embers.wide(it.text) }.map { m -> m to words(m.text).toSet().count { it in said } }.filter { it.second >= 2 }.sortedByDescending { it.second }.take(2).sortedBy { it.first.time }
            .joinToString(" … ") { it.first.text.replace(Regex("[*\\s]+"), " ").trim().take(280) } }

    /** For the answer: who was there, who wasn't, and how one listens. [who]: everybody who hears it. */
    fun note(text: String, before: List<ChatMessage>, p: Profile, who: List<Character>, except: String? = null): String { val s = now(text, before, p, except) ?: return ""
        val (along, away) = who.filter { !it.isPlayer }.partition { it.id in s.companionIds }; if (along.isEmpty() && away.isEmpty()) return ""; fun names(l: List<Character>) = l.joinToString { it.name.callName() }
        val place = village(p, s).ifEmpty { places(s).lastOrNull().orEmpty() }; val got = finds(p, s).take(4)
        return " | DER SPIELER ERZÄHLT von einem Abenteuer, das er wirklich erlebt hat: »${s.title}«" + (if (place.isEmpty()) "" else " ($place)") + ". " + (if (got.isEmpty()) "" else "Von dort trägt er noch bei sich: ${got.joinToString()}. ") +
            (if (away.isEmpty()) "" else "${names(away)} war NICHT dabei und weiß davon nur, was er erzählt. Was dort sonst noch los war (Brand, Kampf, Tote, Schuldige), hat er nicht gesagt: nicht behaupten, höchstens danach fragen. Nichts vorwegnehmen, nicht so tun, als wäre man dabei gewesen. Hör richtig zu: Greif EINE Einzelheit aus seinen Worten auf und zeig, was sie auslöst (Staunen, Lachen, Sorge, Neid, Zweifel an einer Stelle, die zu schön klingt). ") +
            (if (along.isEmpty()) "" else "${names(along)} WAR DABEI und erinnert sich selbst daran: ergänzt eine Kleinigkeit, zieht ihn auf oder widerspricht, wenn er dick aufträgt. " + pages(text, s).let { if (it.isEmpty()) "Nur, was im Kontext steht, sonst nichts behaupten. " else "So war es: »$it« Nichts darüber hinaus behaupten. " }) +
            "Nicht nacherzählen, was er gerade gesagt hat, kein allgemeines Lob. Ist er noch mittendrin, genügt eine kurze Reaktion und höchstens eine genaue Frage, die ihn weitererzählen lässt; ist er fertig, sag, was davon hängen bleibt." }

    private fun mark(s: Story) = tr("Von »${s.title}« hat mir der Spieler erzählt", "The player told me about \"${s.title}\"")
    /** Somebody who wasn't there keeps what they were told, in one line for each adventure; it grows while the telling goes on. */
    fun kept(c: Character, text: String, before: List<ChatMessage>, p: Profile): List<String> { val s = now(text, before, p) ?: return c.memories; if (c.id in s.companionIds || c.kindOf == Kind.PET || c.isPlayer || Embers.wide(text)) return c.memories
        val m = mark(s); val old = c.memories.firstOrNull { it.startsWith(m) }; val new = text.replace(Regex("[*»«\\s]+"), " ").trim(); val had = old?.substringAfter(": »", "")?.removeSuffix("«").orEmpty(); if (had.endsWith(new.take(120))) return c.memories
        val all = if (had.isEmpty()) new else "$had … $new"
        return c.memories.filterNot { it == old } + "$m: »${if (all.length <= MOST * 2) all else all.take(MOST).trimEnd() + " … " + all.takeLast(MOST).trimStart()}«" }

    /** First words for whoever doesn't know how to begin. Each of them is understood by [meant]. */
    fun starts(p: Profile, s: Story, c: Character): List<String> { val place = village(p, s).ifEmpty { places(s).lastOrNull { it.lowercase() !in COMMON }.orEmpty() }; val got = finds(p, s).firstOrNull()
        return (if (c.id in s.companionIds) listOf(tr("Weißt du noch, »${s.title}«? Ich muss immer noch daran denken, wie ", "Do you remember “${s.title}”? I still keep thinking of how "), tr("Du erzählst »${s.title}« immer falsch. In Wahrheit war es so: ", "You always tell “${s.title}” wrong. This is how it really was: "))
        else listOfNotNull(tr("Hab ich dir schon von »${s.title}« erzählt? Eigentlich wollte ich nur ", "Did I ever tell you about “${s.title}”? I actually only wanted to "),
            got?.let { tr("*Ich zeige dir, was ich dabeihabe: $it.* Weißt du, wie ich daran gekommen bin? Das war so: ", "*I show you what I have with me: $it.* Do you know how I got it? It was like this: ") },
            place.takeIf { it.isNotEmpty() }?.let { tr("$it. Seit ich da war, glaube ich alles. Pass auf: ", "$it. Since I was there I believe anything. Listen: ") })).filter { meant(it, p) != null } }
}
