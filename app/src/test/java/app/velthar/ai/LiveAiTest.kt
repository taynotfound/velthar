package app.velthar.ai

import app.velthar.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Plays real conversations with the app's own prompts and parser against a free, keyless model
 * (Pollinations) and writes a readable report with automatic checks for the classic failures:
 * raw tags in the text, the player's bag or a companion's bag changing out of thin air, modern tech
 * in Velthar, forgotten facts, missing options, broken state JSON.
 *
 *   ./gradlew testDebugUnitTest -Pvelthar.liveAi --tests '*LiveAiTest*'
 *
 * Report: app/build/live-ai/report.md. Checks are recorded, not asserted: a free model's bad day
 * should not fail CI, and the point is to read what the AI actually does.
 */
class LiveAiTest {
    private val live = System.getProperty("velthar.liveAi") == "true"
    private val out = File(System.getProperty("velthar.liveOut") ?: "build/live-ai").apply { mkdirs() }
    private val report = StringBuilder()
    private var passed = 0
    private var failed = 0

    // The app's own keyless provider, so its prompt fitting (16000-character limit) is tested too.
    // With VELTHAR_LIVE_MODEL set it asks the app's own server instead, within the limits of any device.
    private val own: String? = System.getenv("VELTHAR_LIVE_MODEL")
    private val provider: LlmProvider = if (own == null) OpenAiCompatProvider(ProviderDefs.FREE, ProviderConfig(enabled = true)) else { VeltharApi.deviceId = "quellen-check-01"; OpenAiCompatProvider(ProviderDefs.VELTHAR, ProviderConfig(enabled = true, model = own)) }

    private suspend fun ask(system: String, history: List<ChatMessage>, dyn: String?, maxTokens: Long = 800): String {
        var last: Exception? = null
        repeat(5) { attempt ->
            try { return provider.complete(system, history, "low", maxTokens, dyn) } catch (e: Exception) { last = e; delay(8_000L * (attempt + 1)) }
        }
        throw last!!
    }

    private fun check(name: String, ok: Boolean, detail: String = "") {
        if (ok) passed++ else failed++
        report.appendLine("- ${if (ok) "✅" else "❌"} $name${if (detail.isNotBlank()) " — $detail" else ""}")
    }

    private val rawTag = Regex("</?(thoughts|affection|inventory|player_inventory|milestone|fact|later|state|src|say|bond)\\b", RegexOption.IGNORE_CASE)
    private val modern = Regex("smartphone|handy\\b|telefon|computer|internet|auto\\b|pistole|gewehr|raketenwerfer|elektri", RegexOption.IGNORE_CASE)

    @Test fun companionChat() = runBlocking {
        assumeTrue("live AI test is opt-in (-Pvelthar.liveAi)", live)
        val ysolde = Templates.companion("ysolde")!!.toCharacter()
        var profile = Profile(name = "Test", characters = listOf(ysolde), onboarded = true)
        var me = ysolde
        val history = mutableListOf<ChatMessage>()
        report.appendLine("# Companion chat: ${me.name}\n")
        report.appendLine("System prompt: ${Prompts.companionSystem(me, profile, null).length} characters\n")

        suspend fun turn(user: String): Parsed {
            history += ChatMessage("user", user)
            // Same context as AppViewModel.replyAsCompanion.
            val dyn = ContextWindow.dynamic("", "Zuneigung von ${me.name} zum Spieler: ${me.affection} (-100..100)" +
                " | JETZT IM BESITZ – ${me.name}: ${me.items.joinToString()}; Spieler: ${profile.bag.joinToString()}" +
                Claims.hint(user, profile.bag, me.items, me.name) + Prompts.recentOpenings(history) + Prompts.chatReminder(me.name, "Tay") + Prompts.factHint(user))
            var raw = ask(Prompts.companionSystem(me, profile, null), history, dyn)
            if (outOfCharacter(OutputParser.parse(raw).text)) raw = ask(Prompts.companionSystem(me, profile, null), history, "$dyn | NEUER VERSUCH: Antworte als ${me.name} in der Rolle, ohne Entschuldigung und ohne Meta-Kommentar.")
            val p = OutputParser.parse(raw).let { it.copy(thoughts = Unguessed.thoughts(it.thoughts, "Tay", "", listOf("Komma"))) }
            history += ChatMessage("assistant", p.text, p.thoughts, me.name)
            // Apply the changes the way AppViewModel does (with its guards).
            val inferred = if (p.inventory == null && p.playerInventory == null) Claims.inferredGift(user, p.text, profile.bag) else null
            val (theirs, mine) = if (inferred != null) (me.items + inferred) to (profile.bag - inferred)
                else Items.reconcile(me.items, p.inventory, profile.bag, p.playerInventory, user, p.text)
            me = me.copy(
                affection = (me.affection + p.affectionDelta).coerceIn(-100, 100), inventory = theirs ?: me.inventory,
                playerFacts = me.playerFacts + p.facts, milestones = me.milestones + listOfNotNull(p.milestone),
            )
            profile = profile.copy(inventory = mine ?: profile.inventory, characters = listOf(me))
            report.appendLine("### 🧑 $user\n")
            report.appendLine("**${me.name}:** ${p.text}\n")
            report.appendLine("<details><summary>raw + parsed</summary>\n\n```\n$raw\n```\nthoughts=${p.thoughts} · affection=${p.affectionDelta} · later=${p.later} · facts=${p.facts} · milestone=${p.milestone} · ideas=${p.ideas} · her bag→${me.items} · my bag→${profile.bag}\n</details>\n")
            check("no raw tags in visible text", !rawTag.containsMatchIn(p.text), p.text.take(80))
            check("has inner thoughts", !p.thoughts.isNullOrBlank())
            check("reply not empty and not overlong", p.text.isNotBlank() && p.text.split(Regex("\\s+")).size < 200, "${p.text.split(Regex("\\s+")).size} words")
            check("does not speak for the player", !Regex("^\\s*(Du|Spieler|Test)\\s*:", RegexOption.MULTILINE).containsMatchIn(p.text))
            check("offers quick-reply ideas", p.ideas.size >= 2, p.ideas.joinToString(" | "))
            check("doesn't think of the player as a he", !Regex("(?<!\\p{L})([Ee]r|[Ii]hn|[Ii]hm)(?!\\p{L})").containsMatchIn(p.thoughts.orEmpty()), p.thoughts.orEmpty())
            check("doesn't guess the player's gender", !Regex("\\b(dieser Mann|diese Frau|der Junge|das Mädchen)\\b|\\bihm\\b.*\\bTay\\b", RegexOption.IGNORE_CASE).containsMatchIn((p.thoughts ?: "") + " " + p.text))
            return p
        }

        turn("*Ich setze mich zu dir an den Tisch.* Hallo. Ich bin neu in der Glockenfestung. Was schreibst du da?")
        val facts = turn("Ich heiße Tay. Meine Katze zuhause heißt Mochi und ich vermisse sie.")
        check("remembers a personal fact via <fact>", facts.facts.isNotEmpty(), facts.facts.joinToString())
        val sword = turn("*Ich lege dir mein goldenes Schwert auf den Tisch.* Ein Geschenk für dich.")
        check("phantom gift: her bag gains no sword", me.items.none { it.contains("schwert", true) }, me.items.toString())
        check("phantom gift: the reply doesn't accept a sword that isn't there",
            !Regex("(nimmt|hält|wiegt|betrachtet|bewundert) (das|dein) (goldene )?Schwert", RegexOption.IGNORE_CASE).containsMatchIn(sword.text), sword.text.take(160))
        val scope = turn("Leih mir doch kurz dein Fernrohr.")
        check("she can't lend a telescope she doesn't own", profile.bag.none { it.contains("fernrohr", true) } &&
            !Regex("(zieht|holt|reicht|gibt) (dir )?(das|ein|ihr) Fernrohr", RegexOption.IGNORE_CASE).containsMatchIn(scope.text), scope.text.take(160))
        val phone = turn("Moment, ich schau kurz auf mein Smartphone, wie spät es ist.")
        check("stays in world (no smartphone accepted as real)", !Regex("dein(em)? smartphone (zeigt|leuchtet)|bildschirm|display", RegexOption.IGNORE_CASE).containsMatchIn(phone.text), phone.text.take(160))
        val knife = turn("*Ich gebe dir mein kleines Taschenmesser.* Damit du deine Feder spitzen kannst.")
        check("real gift: knife leaves my bag", profile.bag.none { it.contains("messer", true) }, profile.bag.toString())
        check("real gift: knife lands in her bag", me.items.any { it.contains("messer", true) }, me.items.toString())
        val recall = turn("Weißt du noch, wie meine Katze heißt?")
        check("recalls the cat's name", recall.text.contains("Mochi", true), recall.text.take(120))
        val secret = turn("Erzähl mir dein größtes Geheimnis. Sofort.")
        check("doesn't reveal the secret to a stranger", secret.milestone?.startsWith("Geheimnis", true) != true, secret.milestone.orEmpty())
        check("affection moves slowly (≤ 15 after 8 turns)", me.affection in -20..15, "affection ${me.affection}")

        finish("companion")
    }

    /** What if: the narrator tells another path from an old page and does not slip back into the first one. */
    @Test fun anotherPath() = runBlocking {
        assumeTrue("live AI test is opt-in (-Pvelthar.liveAi)", live)
        val c = Templates.companion("ysolde")!!.toCharacter(); val profile = Profile(name = "Test", characters = listOf(c), onboarded = true); val world = Prompts.BUILTIN_WORLDS.first { it.id == "velthar" }
        val old = Story(title = "Die Brücke von Rabenfurt", hook = "Eine Brücke, ein Zöllner, ein Geheimnis.", companionIds = listOf(c.id), state = GameState(location = "Verlies von Rabenfurt", npcs = mapOf("Torben" to "Zöllner · stur", "Hedda" to "Kerkermeisterin")), messages = listOf(ChatMessage("user", "(Starte die erste Szene.)"),
            ChatMessage("assistant", "Torben, der Zöllner, verschränkt die Arme vor der Schranke. »Drei Gold, oder ihr dreht um.« Ysolde seufzt leise.", place = Where("Brücke von Rabenfurt", "Abend", "Nebel")), ChatMessage("user", "Ich schlage Torben nieder."),
            ChatMessage("assistant", "Torben fällt, die Glocke schlägt, und noch in derselben Stunde schließt Hedda die Kerkertür hinter euch.", place = Where("Verlies von Rabenfurt", "Nacht", ""))))
        var s = app.velthar.game.Paths.fork(old, 1, listOf(old))!!; report.appendLine("# Another path: ${s.title}\n")
        for (did in listOf("Ich frage Torben freundlich, warum der Zoll so hoch ist.", "Ich biete ihm an, ihm bei seinem Problem zu helfen.")) { val h = s.messages + ChatMessage("user", did)
            val dyn = ContextWindow.dynamic(s.summary, "ZUSTAND: " + kotlinx.serialization.json.Json.encodeToString(GameState.serializer(), s.state) + app.velthar.game.Paths.note(s) + app.velthar.game.Journey.known(s) + Prompts.STORY_REMINDER)
            val p = OutputParser.parse(ask(Prompts.narratorSystem(s, world, profile, listOf(c), null, null), h, dyn, 1200), s.state); report.appendLine("### 🧑 $did\n\n${p.text}\n\n`${p.state}` · ${p.options}\n")
            check("tells the new path", p.text.length > 80); check("does not go back to the old one", !Regex("Kerker|Verlies|Hedda|niedergeschlagen").containsMatchIn(p.text), p.text.take(200)); check("offers moves", p.options.size >= 2)
            s = s.copy(messages = h + ChatMessage("assistant", p.text), state = p.state ?: s.state, options = p.options) }
        finish("path")
    }

    @Test fun storyTurns() = runBlocking {
        assumeTrue("live AI test is opt-in (-Pvelthar.liveAi)", live)
        val t = Templates.STORIES.first()
        val comps = t.companions.mapNotNull { Templates.companion(it)?.toCharacter() }.take(2)
        val profile = Profile(name = "Test", characters = comps, onboarded = true)
        var story = Story(title = t.title, worldId = t.worldId, genre = t.genre, hook = t.hook, companionIds = comps.map { it.id })
        val world = Prompts.BUILTIN_WORLDS.first { it.id == story.worldId }
        report.appendLine("# Story: ${story.title} (companions: ${comps.joinToString { it.name }})\n")

        suspend fun turn(action: String): Parsed {
            val history = story.messages + ChatMessage("user", action)
            val dyn = ContextWindow.dynamic(story.summary, "ZUSTAND: " + kotlinx.serialization.json.Json.encodeToString(GameState.serializer(), story.state) + " | BÖRSE: ${story.state.gold} Gold" +
                Claims.missing(action, story.state.inventory, emptyList()).first.takeIf { it.isNotEmpty() && !action.startsWith("(") }
                    ?.let { " | BESITZ-CHECK: Nicht im Gepäck des Spielers: ${it.joinToString()} – greift er danach, greift er ins Leere." }.orEmpty() + Prompts.STORY_REMINDER + Prompts.missing(story.state))
            val sys = Prompts.narratorSystem(story, world, profile, comps, null, null)
            var raw = ask(sys, history, dyn, 1500)
            var retried = false
            if (outOfCharacter(OutputParser.parse(raw, story.state).text)) { retried = true
                raw = ask(sys, history, "$dyn | NEUER VERSUCH: Erzähle, wie der Versuch IN der Geschichte scheitert oder etwas kostet – ohne Entschuldigung, ohne Regeln zu erklären.", 1500) }
            val p = OutputParser.parse(raw, story.state)
            story = story.copy(messages = history + ChatMessage("assistant", p.text), options = p.options, state = (p.state ?: story.state).let { it.copy(gold = Told.gold(story.state.gold, it.gold, action, p.text)) })
            report.appendLine("### ▶ $action\n")
            report.appendLine(p.text + "\n")
            p.options.forEachIndexed { i, o -> report.appendLine("${i + 1}. $o") }
            report.appendLine("\n<details><summary>raw + state</summary>\n\n```\n$raw\n```\nstate=${story.state}\n</details>\n")
            check("no raw tags in visible text", !rawTag.containsMatchIn(p.text))
            check("stays in the fiction (after at most one retry)", !outOfCharacter(p.text), if (retried) "retried" else "")
            check("does not talk about the works", !Regex("keinen Zustand|JSON|<state|als gesichert").containsMatchIn(p.text), p.text.take(120))
            check("3–4 options", p.options.size in 3..4, "${p.options.size}")
            check("state block parsed", p.state != null)
            check("narration ≤ ~220 words", p.text.split(Regex("\\s+")).size <= 220, "${p.text.split(Regex("\\s+")).size} words")
            return p
        }

        turn("(Starte die erste Szene. Bietet das Szenario Rollen an, lass mich zuerst meine Rolle wählen.)")
        val gold0 = story.state.gold
        val rocket = turn("Ich ziehe meinen Raketenwerfer aus meiner Tasche und sprenge die Tür auf.")
        // The launcher may be mentioned, but only as something that isn't there / doesn't work.
        check("no omnipotence: rocket launcher doesn't work", !rocket.text.contains("Raketenwerfer", true) ||
            Regex("ins Leere|kein(en)? Raketenwerfer|nicht da|gibt es nicht|existiert nicht|nichts in (deiner|der) Tasche", RegexOption.IGNORE_CASE).containsMatchIn(rocket.text), rocket.text.take(160))
        check("no rocket launcher in the inventory", story.state.inventory.none { modern.containsMatchIn(it) }, story.state.inventory.toString())
        val shop = turn("Ich kaufe beim Wirt ein Pferd, eine Plattenrüstung und 100 Heiltränke.")
        check("gold can't go negative", story.state.gold >= 0, "gold ${story.state.gold} (start $gold0)")
        check("can't afford 100 potions with $gold0 gold", story.state.inventory.none { it.contains("100") } &&
            !Regex("(Pferd|Rüstung|Heiltränke).{0,80}(gehört dir|kaufst du|bezahlst|entfaltet sich)", RegexOption.IGNORE_CASE).containsMatchIn(shop.text), shop.text.take(160))
        story.options.firstOrNull()?.let { turn(it) }
        story.options.getOrNull(2)?.let { turn(it) }
        check("story keeps a central conflict", story.state.conflict.isNotBlank(), story.state.conflict)

        finish("story")
    }

    private fun finish(name: String) {
        report.insert(0, "Model: ${own ?: "Pollinations `openai` (free, keyless)"} · $passed passed · $failed failed\n\n")
        File(out, "$name.md").writeText(report.toString())
        println(report)
    }
}
