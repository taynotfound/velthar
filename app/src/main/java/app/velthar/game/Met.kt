package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import kotlinx.serialization.json.*

/**
 * People the narrator made up can stay in touch: whoever you met in an adventure becomes someone you can write to.
 * They are drawn from what really happened between you, know only what they saw, and open with a letter of their own.
 */
object Met {
    /** They don't count against your own creations, but a town has only so many beds. */
    const val MOST = 12
    fun key(storyId: String, name: String) = "met:$storyId:$name"
    data class Person(val who: Character, val hello: String)
    sealed interface Read { data class Ok(val person: Person) : Read; data object TooYoung : Read; data object Gone : Read; data object Unreadable : Read }

    private val PLAIN = setOf("der", "die", "das", "den", "dem", "ein", "eine", "einer", "the", "an", "herr", "frau", "meister", "meisterin", "alte", "alter", "junge", "junger", "old", "young", "mister", "lady", "lord", "von", "vom", "zur", "zum", "of")
    /** The words of a name people are called by: "Der alte Fährmann" is the "Fährmann". */
    fun calls(name: String): List<String> = name.split(Regex("[^\\p{L}'’-]+")).filter { it.length >= 3 && it.lowercase() !in PLAIN }.ifEmpty { listOf(name.trim()).filter { it.isNotEmpty() } }
    fun named(text: String, name: String): Boolean = calls(name).any { Regex("(?<!\\p{L})" + Regex.escape(it) + "(?!\\p{L}{3})", RegexOption.IGNORE_CASE).containsMatchIn(text) }
    private fun same(a: String, b: String) = a.trim().equals(b.trim(), true)

    /** Who of [s] you already write to: name in the story to the person. */
    fun kept(s: Story, p: Profile): Map<String, Character> = s.state.npcs.keys.mapNotNull { n -> p.characters.firstOrNull { it.fromTemplate == null && it.metIn == s.title && it.metAs(n) }?.let { n to it } }.toMap()
    private fun Character.metAs(n: String) = same(name, n) || categories[AS]?.let { same(it, n) } == true
    /** The name the story uses, when the person turned out to have a longer one. */
    const val AS = "Name in der Geschichte"

    /** The people of [s] who could stay in touch, those met last first. Companions are there anyway. */
    fun people(s: Story, p: Profile): List<Pair<String, String>> { val mates = s.companionIds.mapNotNull { id -> p.characters.firstOrNull { it.id == id } }.map { it.name } + p.characters.filter { it.isPlayer }.map { it.name }
        return s.state.npcs.entries.filter { (n, _) -> n.isNotBlank() && mates.none { m -> same(m, n) || same(m.substringBefore(' '), n) || same(m, n.substringBefore(' ')) } }.map { it.key to it.value }.reversed() }
    /** What the register says about somebody, without the notes that are only for the narrator. */
    fun about(s: Story, name: String) = s.state.npcs[name].orEmpty().substringBefore("; der Spieler hat").trim()
    fun full(p: Profile) = p.characters.count { it.fromTemplate == null && it.fromCommunity == null && it.metIn != null } >= MOST

    /** What the two of you went through: only the scenes they are in, the latest ones. */
    fun scenes(s: Story, name: String, most: Int = 7): String { val m = s.messages.filter { it.role != "image" && !it.text.startsWith("(") }
        val hits = m.indices.filter { m[it].role == "assistant" && named(m[it].text, name) }.takeLast(most); val show = hits.flatMap { listOf(it - 1, it) }.filter { it >= 0 }.distinct()
        return show.joinToString("\n") { (if (m[it].role == "user") "Spieler: " else "Erzähler: ") + m[it].text.replace("\n", " ").take(800) } }

    fun prompt(s: Story, world: World, name: String, player: String?) = """
Aus einer Nebenfigur eines Text-Abenteuers in der Welt ${world.name} wird jemand, dem der Spieler${player?.let { " ($it)" } ?: ""} schreiben kann. Schreibe auf ${Prompts.LANG}. Die Figur heißt „$name“.
Alles, was im Abenteuer über sie steht, gilt; widersprich nichts. Was fehlt, ergänzt du so, dass es dazu passt: eigen, mit einem Widerspruch, keine Schablone.
Antworte NUR mit JSON: {"name":"…","age":0,"kind":"mensch|tier|wesen","alive":true,"emoji":"…","tagline":"…","traits":{${TRAITS.joinToString(",") { "\"${it.key}\":0" }}},"categories":{${ASK.joinToString(",") { "\"$it\":\"…\"" }}},"items":["…"],"memory":"…","hello":"…"}
name: so, wie sie im Abenteuer heißt; steht dort nur eine Bezeichnung (etwa „Der Fährmann“), gib ihr einen passenden Namen.
age: Alter in Jahren. Ist sie im Abenteuer ein Kind oder jugendlich, sag das ehrlich. alive: false, wenn sie im Abenteuer gestorben ist.
tagline: 3 bis 7 Wörter. traits: ${TRAITS.joinToString { "${it.key} ${it.min}..${it.max}" }}.
categories: je 1 bis 2 Sätze. "Aussehen": 3 bis 4 feste Merkmale mit Farben, dabei die aus dem Abenteuer. "Sprechstil & Attitüde": hörbares Verhalten statt Adjektive.
items: 2 bis 4 Dinge, die sie bei sich trägt.
memory: ein Satz, höchstens 30 Wörter: was sie vom Spieler behalten hat, aus dem, was sie selbst miterlebt hat.
hello: ihre erste Nachricht an den Spieler nach dem Abenteuer, 25 bis 60 Wörter, in ihrer Stimme, mit Bezug auf etwas Konkretes, das zwischen ihnen geschah, und mit einer offenen Frage am Ende. Keine Anrede mit Titel, keine Unterschrift. Sie weiß nur, was sie selbst gesehen oder gehört hat.
""".trim()
    private val ASK = listOf("Kernkonzept", "Aussehen", "Sprechstil & Attitüde", "Marotten & Gesten", "Persönliche Ziele", "Wunde & innerer Wunsch", "Geheimnis", "Job", "Humor & Running Gag", "Hasst")

    fun asked(s: Story, name: String, me: String? = null): String = (me?.let { "MEHRERE SPIELER: Vor jeder Zeile steht, wer handelt. Die Figur schreibt nur an $it; was die anderen taten, taten die anderen.\n" } ?: "") + "ABENTEUER: ${s.title}\nANFANG: ${s.hook}\nORT: ${s.state.location}\nDIE FIGUR: $name: ${about(s, name)}" +
        (s.state.relations.entries.firstOrNull { same(it.key, name) }?.let { "\nBEZIEHUNG ZUM SPIELER: ${it.value}" } ?: "") + "\nBISHER: ${s.summary.take(1200)}" + (s.ending?.let { "\nSO GING ES AUS: ${it.text.take(900)}" } ?: "") + "\nSZENEN MIT IHR:\n" + scenes(s, name)

    fun read(raw: String, s: Story, name: String): Read {
        val a = raw.indexOf('{'); val z = raw.lastIndexOf('}'); if (a < 0 || z <= a) return Read.Unreadable
        val o = runCatching { Json { isLenient = true }.parseToJsonElement(raw.substring(a, z + 1)) as? JsonObject }.getOrNull() ?: return Read.Unreadable
        fun words(e: JsonElement?, most: Int) = (e as? JsonPrimitive)?.contentOrNull.orEmpty().replace(Regex("[<>]"), "").replace(Regex("\\s+"), " ").trim().take(most)
        val kind = words(o["kind"], 10).lowercase().takeIf { it in Kind.ALL } ?: Kind.HUMAN
        if (words(o["alive"], 6).equals("false", true)) return Read.Gone
        // A child from a story stays in the story. A person without an age counts as unread, not as grown up.
        val age = Regex("\\d+").find(words(o["age"], 20))?.value?.toIntOrNull(); if (kind != Kind.PET) { if (age == null || age == 0) return Read.Unreadable; if (age < 18) return Read.TooYoung }
        val called = words(o["name"], 40).trim('"', '„', '“', '.'); val hello = words(o["hello"], 700).trim('"', '„', '“'); val cats = (o["categories"] as? JsonObject).orEmpty().filterKeys { it in ASK }.mapValues { words(it.value, 500) }.filterValues { it.length > 3 && it != "…" }
        if (called.isEmpty() || called == "…" || hello.length < 15 || cats.size < 3) return Read.Unreadable
        val bond = s.messages.sumOf { m -> m.bond.entries.filter { same(it.key, name) || same(it.key, called) || same(it.key, called.substringBefore(' ')) }.sumOf { it.value } }; val met = tr("Kennengelernt in »${s.title}«", "Met in \"${s.title}\"")
        return Read.Ok(Person(Character(name = called, tagline = words(o["tagline"], 80).trimEnd('.'), kind = kind, emoji = words(o["emoji"], 8).ifBlank { Kind.emoji(kind) },
            traits = (o["traits"] as? JsonObject).orEmpty().mapNotNull { (k, v) -> val t = TRAITS.firstOrNull { it.key == k } ?: return@mapNotNull null; k to ((v as? JsonPrimitive)?.intOrNull ?: 0).coerceIn(t.min, t.max) }.toMap(),
            categories = cats + (Origins.ORIGIN to tr("Im Abenteuer »${s.title}« begegnet", "Met in the adventure \"${s.title}\"")) + (if (same(called, name)) emptyMap() else mapOf(AS to name)),
            inventory = (o["items"] as? JsonArray).orEmpty().map { words(it, 40) }.filter { it.length > 1 && it != "…" }.take(4), memories = listOf(words(o["memory"], 260)).filter { it.length > 8 },
            affection = (5 + bond * 2).coerceIn(-30, 40), metIn = s.title, milestones = listOf(met), homeWorld = s.worldId.takeIf { it in Life.MAPS.map { m -> m.id } }.orEmpty()), hello))
    }

    /** For the chat: where they know you from, and how it stands there. They were not there for the rest. */
    fun chatNote(c: Character, p: Profile): String { if (c.metIn == null || c.fromTemplate != null) return ""; val s = p.stories.firstOrNull { it.title == c.metIn && c.id !in it.companionIds } ?: return ""
        val name = c.categories[AS] ?: c.name; val seen = scenes(s, name, 2).takeLast(1100)
        return "\nWOHER IHR EUCH KENNT: ${c.name} ist dem Spieler im Abenteuer »${s.title}« begegnet und weiß davon nur, was sie oder er selbst miterlebt hat." + (about(s, name).takeIf { it.isNotEmpty() }?.let { " Dort: $it." } ?: "") + (if (seen.isBlank()) "" else " Zuletzt gemeinsam erlebt: $seen") + (if (s.ending != null) " Das Abenteuer ist vorbei." else " Das Abenteuer läuft noch.") }

    /** For the narrator: whoever writes to the player remembers it when they meet again in the story. */
    fun storyNote(s: Story, p: Profile): String = kept(s, p).filterValues { it.id !in s.companionIds && !it.dead }.entries.take(4).mapNotNull { (n, c) -> val chat = p.chats.firstOrNull { it.characterId == c.id } ?: return@mapNotNull null
        val said = chat.summary.take(260).ifBlank { chat.messages.filter { it.role != "image" }.takeLast(4).joinToString(" / ") { (if (it.role == "user") "Spieler: " else "$n: ") + it.text.replace("\n", " ").take(140) } }; if (said.isBlank()) null else "- $n (Zuneigung ${c.affection}): $said" }
        .takeIf { it.isNotEmpty() }?.joinToString("\n", "\nSCHREIBEN SICH PRIVAT MIT DEM SPIELER (sie erinnern sich daran, wenn sie auftreten; nie vorlesen):\n").orEmpty()
}
