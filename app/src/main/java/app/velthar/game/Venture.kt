package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*
import kotlinx.serialization.json.*

/** What you talk about in a chat becomes a text adventure for the two of you: the plan is drawn from the conversation. */
object Venture {
    data class Plan(val title: String, val hook: String, val genre: String, val place: String, val tags: List<String>)
    fun key(charId: String) = "venture:$charId"
    /** Written on every story that came out of a chat. */
    fun tag(charId: String) = "gespräch:$charId"
    const val LEAST = 2
    private fun said(m: List<ChatMessage>) = m.filter { it.role != "image" && it.text.isNotBlank() }
    fun may(m: List<ChatMessage>) = said(m).count { it.role == "user" } >= LEAST

    private val CALL = Regex("abenteuer|schatz|schätze|aufbrechen|brechen wir auf|losziehen|zieh(en|t|st)? (wir )?los|unterwegs|expedition|ruine|höhle|verschwunden|vermisst|entführ|rätsel|geheimnis(voll)?en?\\b|verfolg|landkarte|schatzkarte|mission|auftrag|einbrechen|befreien|retten|jagd|fluch|geister|" +
        "adventure|treasure|set out|head out|expedition|ruins|cave|missing|vanished|kidnap|riddle|mystery|treasure map|quest|rescue|break in|haunted|curse|hunt", RegexOption.IGNORE_CASE)
    /** Is the talk itching to become more than talk? Then the chat offers the way out of the door by itself. */
    fun calls(m: List<ChatMessage>): Boolean = may(m) && said(m).takeLast(4).let { l -> l.lastOrNull()?.role == "assistant" && l.count { CALL.containsMatchIn(it.text) } >= 2 }

    fun prompt(c: Character, world: World, f: Filters) = """
Du planst aus einem Chat ein kurzes Text-Abenteuer für zwei: den Spieler und ${c.name}. Schreibe auf ${Prompts.LANG}. Welt: ${world.name}, ${world.genre}.
Nimm, worüber die beiden wirklich geredet haben (einen Plan, einen Ort, einen Gegenstand, eine offene Frage, einen Scherz), und mach daraus den Anlass. Erfinde keine frühere gemeinsame Geschichte. Haben sie nichts Greifbares besprochen, lass etwas in ihr Gespräch hineinplatzen, das zu ${c.name} passt.
Antworte NUR mit JSON: {"title":"…","hook":"…","genre":"…","place":"…","tags":["…"]}
title: 2 bis 5 Wörter, neugierig machend, kein Doppelpunkt, kein "Abenteuer".
hook: 45 bis 80 Wörter, an den Spieler in der Du-Form: was ihr vorhabt (ein klares Ziel, das man heute angehen kann), warum gerade jetzt und was im Weg steht. Der Spieler heißt darin immer nur "du", nie "der Spieler". Verrate keine Lösung und nichts aus dem Steckbrief, das im Gespräch nicht vorkam: Geheimnisse und Wunden von ${c.name} bleiben ungesagt.
genre: 1 bis 3 Wörter, was für eine Geschichte es wird (z. B. Schatzsuche, Krimi, Gaunerstück), nicht das Genre der Welt. place: wo die erste Szene spielt, höchstens 5 Wörter.
tags: 1 bis 3 aus ${Willingness.TAGS.joinToString(", ")}.
${Prompts.contentRules(f)}
""".trim()

    fun asked(c: Character, chat: PrivateChat, profile: Profile): String = Prompts.compactSheet(c, profile).take(2200) + "\nZUNEIGUNG ZUM SPIELER: ${c.affection}" + (if (chat.summary.isBlank()) "" else "\nFRÜHER BESPROCHEN: ${chat.summary.take(700)}") +
        (if (c.scene.isBlank()) "" else "\nWO SIE GERADE SIND: ${c.scene}") + "\nDAS GESPRÄCH:\n" + said(chat.messages).takeLast(14).joinToString("\n") { (if (it.role == "user") "Spieler: " else "${c.name}: ") + it.text.replace("\n", " ").take(500) }

    fun read(raw: String): Plan? {
        val a = raw.indexOf('{'); val z = raw.lastIndexOf('}'); if (a < 0 || z <= a) return null
        val o = runCatching { Json { isLenient = true }.parseToJsonElement(raw.substring(a, z + 1)) as? JsonObject }.getOrNull() ?: return null
        fun words(e: JsonElement?, most: Int) = (e as? JsonPrimitive)?.contentOrNull.orEmpty().replace(Regex("[<>*]"), "").replace(Regex("\\s+"), " ").trim().take(most)
        val title = words(o["title"], 60).trim('"', '„', '“', '.'); val hook = words(o["hook"], 900); if (title.isEmpty() || title == "…" || hook.length < 60) return null
        return Plan(title, hook, words(o["genre"], 40).ifBlank { tr("Abenteuer", "Adventure") }, words(o["place"], 60), (o["tags"] as? JsonArray).orEmpty().map { words(it, 20) }.mapNotNull { t -> Willingness.TAGS.firstOrNull { it.equals(t, true) } }.distinct().take(3))
    }

    /** An adventure from this chat that is still going: the chat leads back into it. */
    fun running(profile: Profile, charId: String): Story? = profile.stories.lastOrNull { it.ending == null && tag(charId) in it.tags }

    /** [talk]: how the conversation ended, so the first scene picks up right there. They set out themselves, so nothing they dread is written on it. */
    fun story(p: Plan, c: Character, worldId: String, taken: Collection<String>, talk: List<ChatMessage> = emptyList()): Story { var t = p.title; while (t in taken) t = Endings.nextTitle(t)
        return Story(title = t, worldId = worldId, genre = p.genre, companionIds = listOf(c.id), tags = p.tags.filter { it !in Willingness.fears(c) } + tag(c.id), hook = p.hook + "\nDer Spieler und ${c.name} brechen direkt aus ihrem Gespräch heraus auf; ${c.name} ist von Anfang an dabei und erinnert sich daran." + said(talk).takeLast(4).takeIf { it.isNotEmpty() }?.joinToString(" | ", "\nIhre letzten Worte davor: ") { (if (it.role == "user") "Spieler: " else "${c.name}: ") + it.text.replace("\n", " ").take(260) }.orEmpty(), state = GameState(location = p.place)) }
}
