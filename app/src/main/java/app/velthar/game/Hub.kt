package app.velthar.game

import app.velthar.ai.Prompts
import app.velthar.data.*

/** The story hub: adventures players made up themselves go out as a title, an opening and a short account, never as the pages they played. */
object Hub {
    const val FROM = "hub:"
    /** Only what you made up yourself: no template, no lesson, no big job, no dream, no visit, nothing out of the hub. */
    fun own(s: Story) = Returns.tale(s) && s.templateId == null && s.userCreated && Templates.STORIES.none { it.title == s.title }
    fun may(s: Story) = own(s) && Endings.turns(s) >= 3
    val KINDS = listOf(Triple("song", "🎵", "Lied" to "Song"), Triple("film", "🎬", "Film" to "Film"), Triple("comic", "💬", "Comic" to "Comic"), Triple("novel", "📚", "Roman" to "Novel"), Triple("story", "📖", "Kurzgeschichte" to "Short story"))

    fun prompt() = """Du fasst ein Text-Abenteuer für Leser zusammen, die nicht dabei waren. Schreibe auf ${Prompts.LANG}, in der dritten Person und in der Vergangenheit.
90 bis 140 Wörter, ein Absatz: womit es anfing, was auf dem Spiel stand, die zwei wichtigsten Wendungen, wie es steht oder ausging. Nur was wirklich geschah. Der Spieler heißt "die Hauptfigur", nie beim Namen. Keine Würfel, Zahlen oder Spielbegriffe, keine Wertung, keine Überschrift.
Intime Szenen höchstens mit einem Halbsatz andeuten. Antworte nur mit dem Absatz.""".trim()
    fun clean(raw: String) = raw.trim().replace(Regex("^(?:\\*\\*|#+ ?)?(?:Zusammenfassung|Summary)(?:\\*\\*)?:?\\s*", RegexOption.IGNORE_CASE), "").replace(Regex("[*#<>]"), "").replace(Regex("\\s+"), " ").trim().take(1500)
    /** Without an AI there is still something to start from: the last page, or what was noted so far. The player's own name never goes along. */
    fun first(s: Story, name: String?): String = nameless((s.ending?.text ?: s.summary).lines().filter { !it.trim().endsWith(":") }.joinToString(" "), name).let(::clean)
    fun nameless(t: String, name: String?) = if (name.isNullOrBlank() || name.length < 2) t else t.replace(Regex("(?<!\\p{L})${Regex.escape(name)}(?!\\p{L})", RegexOption.IGNORE_CASE), tr("die Hauptfigur", "the hero"))

    /** An adventure out of the hub, ready to be played by you. */
    fun story(id: String, title: String, genre: String, hook: String, tags: List<String>, mates: List<String>) = Story(title = title.take(80), genre = genre.ifBlank { "Fantasy" }.take(40), hook = hook.take(900), tags = tags.take(6), companionIds = mates, templateId = FROM + id, userCreated = false)
}
