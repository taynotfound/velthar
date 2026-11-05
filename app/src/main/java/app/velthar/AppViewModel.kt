package app.velthar

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.velthar.ai.*
import app.velthar.data.*
import app.velthar.game.Morality
import app.velthar.game.Skills
import app.velthar.game.VillageGenerator
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    var data by mutableStateOf(store.load())
        private set
    var unlocked by mutableStateOf(data.settings.pinHash == null)
    var busy by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)

    val profile: Profile
        get() = data.profiles.firstOrNull { it.id == data.activeProfileId } ?: data.profiles.first()

    val worlds: List<World> get() = Prompts.BUILTIN_WORLDS + profile.worlds

    init {
        // One-time switch of existing installs to the cheapest configuration.
        if (data.settings.costVersion < 1) updateSettings {
            it.copy(model = ClaudeClient.CHEAP_MODEL, pipeline = false, effort = "low", dataSaver = true, costVersion = 1)
        }
        dailyLogin()
    }

    // ---------------------------------------------------------------- persistence
    private fun commit(d: AppData) { data = d; store.save(d) }
    fun updateSettings(f: (AppSettings) -> AppSettings) = commit(data.copy(settings = f(data.settings)))
    fun updateProfile(f: (Profile) -> Profile) {
        val p = f(profile)
        commit(data.copy(profiles = data.profiles.map { if (it.id == p.id) p else it }, activeProfileId = p.id))
    }

    // ---------------------------------------------------------------- lock & profiles
    fun tryUnlock(pin: String): Boolean {
        val ok = data.settings.pinHash == null || sha256(pin) == data.settings.pinHash
        if (ok) unlocked = true
        return ok
    }
    fun setPin(pin: String?) = updateSettings { it.copy(pinHash = pin?.takeIf { p -> p.length >= 4 }?.let(::sha256)) }

    fun switchProfile(id: String) { commit(data.copy(activeProfileId = id)); dailyLogin() }
    fun addProfile(name: String) {
        val p = Profile(name = name.ifBlank { "Spielstand ${data.profiles.size + 1}" })
        commit(data.copy(profiles = data.profiles + p, activeProfileId = p.id))
    }
    fun deleteProfile(id: String) {
        if (data.profiles.size <= 1) return
        val rest = data.profiles.filterNot { it.id == id }
        commit(data.copy(profiles = rest, activeProfileId = rest.first().id))
    }

    private fun today() = System.currentTimeMillis() / 86_400_000L

    /** Daily reset of the free-message quota; abandoned user stories (4 months) delete themselves. */
    private fun dailyLogin() {
        val t = today()
        if (profile.lastLoginDay == t) return
        val cutoff = System.currentTimeMillis() - 120L * 86_400_000L
        updateProfile {
            it.copy(
                lastLoginDay = t,
                freeMessagesLeft = DAILY_FREE_MESSAGES,
                coins = it.coins + 10,
                stories = it.stories.filter { s -> !s.userCreated || s.lastPlayed > cutoff },
            )
        }
    }

    val dailyQuestionsPending: Boolean get() = profile.dailyAnswered != today()
    fun dailyQuestions(): Pair<String, String> {
        val t = today().toInt()
        return Prompts.DAILY_PREF_QUESTIONS[t % Prompts.DAILY_PREF_QUESTIONS.size] to
            Prompts.DAILY_RPG_QUESTIONS[t % Prompts.DAILY_RPG_QUESTIONS.size]
    }
    fun answerDaily(a1: String, a2: String) {
        val (q1, q2) = dailyQuestions()
        updateProfile {
            it.copy(
                dailyAnswered = today(), coins = it.coins + 20, xp = it.xp + 10,
                prefs = it.prefs.copy(answers = it.prefs.answers + mapOf(q1 to a1, q2 to a2).filterValues { v -> v.isNotBlank() }),
            )
        }
    }

    /** "Chat-Stop": free daily messages, then 2 coins per message. Returns false if blocked. */
    private fun spendMessage(): Boolean {
        val p = profile
        return when {
            p.freeMessagesLeft > 0 -> { updateProfile { it.copy(freeMessagesLeft = it.freeMessagesLeft - 1) }; true }
            p.coins >= 2 -> { updateProfile { it.copy(coins = it.coins - 2) }; true }
            else -> { error = "Chat-Stop: Keine Freinachrichten und Münzen mehr. Beantworte die Tagesfragen oder mach eine Lerneinheit."; false }
        }
    }

    // ---------------------------------------------------------------- AI providers
    fun providerConfig(id: String): ProviderConfig = when (id) {
        "anthropic" -> ProviderConfig(enabled = data.settings.providers["anthropic"]?.enabled ?: data.settings.apiKey.isNotBlank(),
            apiKey = data.settings.apiKey, model = data.settings.model)
        "local" -> ProviderConfig(enabled = data.settings.providers["local"]?.enabled ?: (data.settings.localModel != null))
        else -> data.settings.providers[id] ?: ProviderConfig()
    }
    fun setProviderConfig(id: String, cfg: ProviderConfig) = updateSettings { st ->
        var n = st.copy(providers = st.providers + (id to cfg))
        if (id == "anthropic") n = n.copy(apiKey = cfg.apiKey.trim(), model = cfg.model.ifBlank { ClaudeClient.CHEAP_MODEL })
        n
    }
    fun moveProvider(id: String, delta: Int) = updateSettings { st ->
        val order = (st.providerOrder + ProviderDefs.DEFAULT_ORDER).distinct().toMutableList()
        val i = order.indexOf(id); val j = (i + delta).coerceIn(0, order.lastIndex)
        order.removeAt(i); order.add(j, id)
        st.copy(providerOrder = order)
    }
    val providerOrder: List<String> get() = (data.settings.providerOrder + ProviderDefs.DEFAULT_ORDER).distinct()

    private fun buildProvider(id: String, cheapClaude: Boolean): LlmProvider? {
        val cfg = providerConfig(id)
        if (!cfg.enabled) return null
        return when (id) {
            "anthropic" -> if (cfg.apiKey.isBlank()) null else ClaudeClient(cfg.apiKey, if (cheapClaude) ClaudeClient.CHEAP_MODEL else cfg.model)
            "local" -> LocalProvider(getApplication(), data.settings.localModel, data.settings.localGpu)
            else -> OpenAiCompatProvider(ProviderDefs.byId(id), cfg)
        }
    }
    private fun router(cheapClaude: Boolean = false) =
        ProviderRouter(providerOrder.mapNotNull { buildProvider(it, cheapClaude) }, data.settings.fallback)
    val anyProviderReady: Boolean get() = providerOrder.any { buildProvider(it, false) != null }

    var lastProvider by mutableStateOf<String?>(null)
    private fun client(): LlmProvider = router()
    /** Utility calls (auto-create, memories, quizzes) use the cheapest option. */
    private fun cheap(): LlmProvider = router(cheapClaude = true)
    private fun pipeline(): Pipeline {
        val main = router(); val helper = router(cheapClaude = true)
        return Pipeline(main, helper, data.settings.pipeline, data.settings.effort).also {
            it.onStage = { s -> busy = s }
        }.also { lastRouter = main }
    }
    private var lastRouter: ProviderRouter? = null
    private fun noteProvider() { lastProvider = lastRouter?.lastUsed }

    suspend fun fetchModels(id: String): List<String> =
        OpenAiCompatProvider(ProviderDefs.byId(id), providerConfig(id)).listModels()

    // ---------------------------------------------------------------- on-device models
    var downloadProgress by mutableStateOf<Pair<String, Float>?>(null)
    var installedModels by mutableStateOf(LocalModels.installed(app))
        private set
    fun refreshModels() { installedModels = LocalModels.installed(getApplication()) }
    fun selectLocalModel(name: String?) = updateSettings { it.copy(localModel = name, providers = it.providers + ("local" to ProviderConfig(enabled = name != null))) }
    fun setLocalGpu(v: Boolean) { LocalProvider.release(); updateSettings { it.copy(localGpu = v) } }
    fun downloadModel(p: LocalModelPreset) = viewModelScope.launch {
        if (downloadProgress != null) return@launch
        downloadProgress = p.file to 0f
        try {
            LocalModels.download(getApplication(), p) { f -> downloadProgress = p.file to f }
            refreshModels(); selectLocalModel(p.file)
        } catch (e: Exception) { error = "Download unterbrochen (${e.message}). Erneut tippen setzt ihn fort." }
        downloadProgress = null
    }
    fun importModel(uri: android.net.Uri, name: String) = viewModelScope.launch {
        busy = "Modell wird importiert…"
        try { val f = LocalModels.import(getApplication(), uri, name); refreshModels(); selectLocalModel(f) }
        catch (e: Exception) { error = e.message }
        busy = null
    }
    fun deleteModel(name: String) {
        LocalModels.delete(getApplication(), name); refreshModels()
        if (data.settings.localModel == name) selectLocalModel(installedModels.firstOrNull())
    }
    private val maxTokens: Long get() = if (data.settings.dataSaver) 450 else 800
    private val historyWindow: Int get() = if (data.settings.dataSaver) 12 else 20

    // ---------------------------------------------------------------- characters
    fun saveCharacter(c: Character): Boolean {
        val exists = profile.characters.any { it.id == c.id }
        if (!exists && !c.isPlayer && profile.createdCount >= MAX_CHARACTER_CREATIONS) {
            error = "Maximal $MAX_CHARACTER_CREATIONS Charakter-Kreationen pro Spielstand."
            return false
        }
        updateProfile { p ->
            var chars = if (exists) p.characters.map { if (it.id == c.id) c else it } else p.characters + c
            if (c.isPartner) chars = chars.map { if (it.id != c.id) it.copy(isPartner = false) else it }
            if (c.isPlayer) chars = chars.map { if (it.id != c.id) it.copy(isPlayer = false) else it }
            p.copy(characters = chars)
        }
        return true
    }
    fun deleteCharacter(id: String) = updateProfile { p ->
        p.copy(characters = p.characters.filterNot { it.id == id }, chats = p.chats.filterNot { it.characterId == id })
    }
    fun character(id: String) = profile.characters.firstOrNull { it.id == id }
    val playerCharacter: Character? get() = profile.characters.firstOrNull { it.isPlayer }

    /** "Automatisch erstellen": Claude fills the character sheet from a short idea. */
    fun autoCreateCharacter(idea: String, onDone: (Character) -> Unit) = viewModelScope.launch {
        busy = "Charakter wird erschaffen…"
        try {
            val sys = """
Erschaffe eine originelle, erwachsene Rollenspielfigur auf Deutsch aus der Idee des Spielers. Antworte NUR mit JSON:
{"name":"","tagline":"","traits":{${TRAITS.joinToString(",") { "\"${it.key}\":0" }}},"categories":{${CHARACTER_CATEGORIES.joinToString(",") { "\"$it\":\"\"" }}}}
Wertebereiche: ${TRAITS.joinToString { "${it.key} ${it.min}..${it.max}" }}. Keine geschützten Figuren kopieren, nur inspirieren lassen.
${Prompts.contentRules(profile.filters)}
""".trim()
            val raw = cheap().complete(sys, listOf(ChatMessage("user", idea)), "low", 1500)
            val o = Json.parseToJsonElement(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1)).jsonObject
            val c = Character(
                name = o["name"]?.jsonPrimitive?.content.orEmpty(),
                tagline = o["tagline"]?.jsonPrimitive?.content.orEmpty(),
                traits = (o["traits"] as? JsonObject)?.mapNotNull { (k, v) ->
                    val t = TRAITS.firstOrNull { it.key == k } ?: return@mapNotNull null
                    k to (v.jsonPrimitive.intOrNull ?: 0).coerceIn(t.min, t.max)
                }?.toMap().orEmpty(),
                categories = (o["categories"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.content }.orEmpty(),
            )
            onDone(c)
        } catch (e: Exception) { error = e.message ?: "Fehler beim Erstellen" }
        busy = null
    }

    // ---------------------------------------------------------------- private chats
    fun chatFor(id: String) = profile.chats.firstOrNull { it.characterId == id } ?: PrivateChat(id)

    private fun saveChat(chat: PrivateChat) = updateProfile { p ->
        p.copy(chats = p.chats.filterNot { it.characterId == chat.characterId } + chat)
    }

    fun sendToCompanion(charId: String, text: String) {
        val c = character(charId) ?: return
        if (busy != null || !spendMessage()) return
        val chat = chatFor(charId)
        val history = chat.messages + ChatMessage("user", text)
        saveChat(chat.copy(messages = history))
        viewModelScope.launch {
            try {
                val sys = Prompts.companionSystem(c, profile, playerCharacter)
                val dyn = "Zuneigung von ${c.name} zum Spieler: ${c.affection} (-100..100)"
                val raw = pipeline().run(sys, dyn, history.takeLast(historyWindow), maxTokens)
                val parsed = OutputParser.parse(raw)
                noteProvider()
                saveChat(chatFor(charId).copy(messages = history + ChatMessage("assistant", parsed.text, parsed.thoughts, c.name)))
                updateProfile { p ->
                    p.copy(
                        xp = p.xp + 2,
                        characters = p.characters.map {
                            if (it.id == charId) it.copy(affection = (it.affection + parsed.affectionDelta).coerceIn(-100, 100)) else it
                        },
                    )
                }
            } catch (e: Exception) { error = e.message }
            busy = null
        }
    }

    fun clearChat(charId: String) = saveChat(PrivateChat(charId))

    /** Store a chat summary as a memory on the character ("Erinnerungen"). */
    fun memorize(charId: String) = viewModelScope.launch {
        val chat = chatFor(charId)
        if (chat.messages.isEmpty()) return@launch
        busy = "Erinnerung wird gespeichert…"
        try {
            val t = chat.messages.takeLast(16).joinToString("\n") { "${it.role}: ${it.text}" }
            val mem = cheap().complete(
                "Fasse den Chat aus Sicht der Figur in EINEM Satz als Erinnerung zusammen (Deutsch).",
                listOf(ChatMessage("user", t)), "low", 120,
            )
            updateProfile { p -> p.copy(characters = p.characters.map { if (it.id == charId) it.copy(memories = it.memories + mem) else it }) }
        } catch (e: Exception) { error = e.message }
        busy = null
    }

    // ---------------------------------------------------------------- stories
    fun createStory(s: Story) = updateProfile { it.copy(stories = it.stories + s) }
    fun story(id: String) = profile.stories.firstOrNull { it.id == id }
    fun deleteStory(id: String) = updateProfile { it.copy(stories = it.stories.filterNot { s -> s.id == id }) }
    private fun saveStory(s: Story) = updateProfile { p -> p.copy(stories = p.stories.map { if (it.id == s.id) s else it }) }

    fun storyAction(storyId: String, action: String) {
        val s = story(storyId) ?: return
        if (busy != null || !spendMessage()) return
        val history = s.messages + ChatMessage("user", action)
        saveStory(s.copy(messages = history, options = emptyList(), lastPlayed = System.currentTimeMillis()))
        viewModelScope.launch {
            try {
                val world = worlds.firstOrNull { it.id == s.worldId } ?: Prompts.BUILTIN_WORLDS.first()
                val comps = s.companionIds.mapNotNull { character(it) }
                val village = s.villageId?.let { vid -> profile.villages.firstOrNull { it.id == vid } }?.let { VillageGenerator.summarize(it) }
                val dyn = "ZUSTAND: " + Json.encodeToString(GameState.serializer(), s.state) +
                    " | FÄHIGKEITEN: " + Skills.summary(profile.skills)
                val sys = Prompts.narratorSystem(s, world, profile, comps, playerCharacter, village)
                val raw = pipeline().run(sys, dyn, history.takeLast(historyWindow), maxTokens)
                val parsed = OutputParser.parse(raw, s.state)
                noteProvider()
                val cur = story(storyId) ?: return@launch
                saveStory(cur.copy(
                    messages = history + ChatMessage("assistant", parsed.text, parsed.thoughts),
                    options = parsed.options,
                    state = parsed.state ?: cur.state,
                ))
                var skills = profile.skills
                parsed.xp.forEach { (k, v) -> skills = Skills.addXp(skills, k, s.worldId, v) }
                updateProfile { it.copy(skills = skills, xp = it.xp + 3) }
            } catch (e: Exception) { error = e.message }
            busy = null
        }
    }

    /** "Chat importieren und in die Story einbetten". */
    fun importChat(storyId: String, speaker: String, transcript: String) {
        val s = story(storyId) ?: return
        val note = ChatMessage(
            "user",
            "(IMPORT: Folgende Unterhaltung stammt aus einer anderen App/Story. Bette sie und die Figur \"$speaker\" glaubwürdig in die laufende Handlung ein – $speaker taucht jetzt auf und erinnert sich daran.)\n$transcript",
        )
        saveStory(s.copy(messages = s.messages + note))
        storyAction(storyId, "$speaker taucht auf.")
    }

    fun exportStory(s: Story): String = buildString {
        appendLine("SPIELSTAND: ${s.title} (${s.worldId})")
        appendLine(Json { prettyPrint = true }.encodeToString(GameState.serializer(), s.state))
        appendLine("Fähigkeiten: ${Skills.summary(profile.skills)}")
        appendLine("Letzte Szene: ${s.messages.lastOrNull { it.role == "assistant" }?.text.orEmpty().take(600)}")
    }

    // ---------------------------------------------------------------- villages & worlds
    fun generateVillage(morality: Morality, seed: Long = System.nanoTime()) =
        updateProfile { it.copy(villages = it.villages + VillageGenerator.generate(seed, morality)) }
    fun deleteVillage(id: String) = updateProfile { it.copy(villages = it.villages.filterNot { v -> v.id == id }) }
    fun saveWorld(w: World) = updateProfile { p -> p.copy(worlds = p.worlds.filterNot { it.id == w.id } + w) }

    // ---------------------------------------------------------------- learning units
    data class Quiz(val topic: String, val items: List<Pair<String, String>>)
    var quiz by mutableStateOf<Quiz?>(null)

    fun startQuiz(topic: String, skill: String) = viewModelScope.launch {
        busy = "Lerneinheit wird vorbereitet…"
        try {
            val raw = cheap().complete(
                "Erstelle eine Lerneinheit mit genau 5 kurzen Fragen zum Thema. Antworten sind ein Wort oder eine kurze Phrase. Antworte NUR mit JSON: [{\"q\":\"\",\"a\":\"\"}]",
                listOf(ChatMessage("user", "Thema: $topic (Fähigkeit: $skill). Niveau passend zu Stufe ${profile.skills.firstOrNull { it.skill == skill }?.level ?: 0} von 30.")),
                "low", 500,
            )
            val arr = Json.parseToJsonElement(raw.substring(raw.indexOf('['), raw.lastIndexOf(']') + 1)).jsonArray
            quiz = Quiz("$skill: $topic", arr.map { it.jsonObject["q"]!!.jsonPrimitive.content to it.jsonObject["a"]!!.jsonPrimitive.content })
        } catch (e: Exception) { error = e.message ?: "Lerneinheit fehlgeschlagen" }
        busy = null
    }

    /** Returns number of correct answers; rewards coins, XP and skill progress. */
    fun finishQuiz(skill: String, answers: List<String>): Int {
        val q = quiz ?: return 0
        fun norm(s: String) = s.lowercase().trim().replace(Regex("[^\\p{L}\\p{N} ]"), "")
        val correct = q.items.zip(answers).count { (item, a) -> norm(a).isNotEmpty() && (norm(a) == norm(item.second) || norm(item.second).contains(norm(a)) && norm(a).length > 3) }
        updateProfile {
            it.copy(
                coins = it.coins + correct * 6, xp = it.xp + correct * 4,
                skills = Skills.addXp(it.skills, skill, "lernen", if (correct >= 4) 10 else correct * 2),
            )
        }
        return correct
    }
}
