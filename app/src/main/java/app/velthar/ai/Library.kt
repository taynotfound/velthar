package app.velthar.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder

/**
 * The Velthar library: books on the server the AIs can read from. Before a reply, the conversation's last
 * lines become a search; the best passages go into the prompt as background the character may draw on.
 */
object Library {
    @Serializable data class Book(val id: String, val title: String, val author: String = "", val year: String = "", val lang: String = "",
        val tags: List<String> = emptyList(), val source: String = "", val license: String = "", val summary: String = "", val passages: Int = 0)
    @Serializable data class Hit(val book: String, val title: String, val author: String = "", val passage: Int = 0, val heading: String = "",
        val text: String, val score: Double = 0.0)
    @Serializable private data class Books(val books: List<Book> = emptyList())
    @Serializable private data class Hits(val results: List<Hit> = emptyList())
    @Serializable data class Passage(val i: Int, val heading: String = "", val text: String)
    @Serializable private data class Passages(val passages: List<Passage> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Book count from the last listing; 0 = skip searching (an empty library costs nothing). -1 = not asked yet. */
    @Volatile var known = -1
        private set
    @Volatile private var checkedAt = 0L

    suspend fun books(): List<Book> = withContext(Dispatchers.IO) {
        json.decodeFromString(Books.serializer(), VeltharApi.request("GET", "${VeltharApi.V1}/library", timeout = 10_000).decodeToString()).books
            .also { known = it.size; checkedAt = System.currentTimeMillis() }
    }

    /** [strict] = for an AI about to answer: the server looks only when [said], the player's own words, asks for knowledge, and hands out only what really answers it. */
    suspend fun search(q: String, limit: Int = 4, book: String = "", strict: Boolean = true, said: String = ""): List<Hit> = withContext(Dispatchers.IO) {
        // What fits is picked by Claude on the server: nothing out of a love scene goes there.
        if (strict && app.velthar.game.Grown.let { it.fond && (app.velthar.game.Embers.near(q) || app.velthar.game.Embers.near(said)) }) return@withContext emptyList()
        json.decodeFromString(Hits.serializer(), VeltharApi.request("GET",
            "${VeltharApi.V1}/library/search?q=${enc(q.take(400))}&limit=$limit&strict=${if (strict) 1 else 0}" + (if (book.isNotBlank()) "&book=${enc(book)}" else "") + (if (said.isNotBlank()) "&said=${enc(said.take(400))}" else ""), timeout = 6_000).decodeToString()).results
    }

    /** Textbook passages for a theme of the course: in the player's own language if there is such a book, else whatever explains it. */
    suspend fun textbook(l: app.velthar.game.Course.Language, theme: app.velthar.game.Course.Theme, limit: Int = 4): List<Hit> = withContext(Dispatchers.IO) {
        fun get(lang: String) = json.decodeFromString(Hits.serializer(), VeltharApi.request("GET",
            "${VeltharApi.V1}/library/search?q=${enc(theme.search)}&limit=$limit&strict=0&tag=${enc("lehrbuch-" + l.de.lowercase())}&lang=$lang", timeout = 6_000).decodeToString()).results
        // An older server ignores the tag it doesn't know; nothing found is simply nothing shown.
        get(if (app.velthar.data.Lang.en) "en" else "de").ifEmpty { get("en") }
    }
    private val lessonNotes = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** The same for the teaching companion; asked once per theme, never slower than ~2.5 s. */
    suspend fun lessonNote(l: app.velthar.game.Course.Language, theme: app.velthar.game.Course.Theme): String {
        val key = "${l.code}|${theme.id}|${app.velthar.data.Lang.en}"
        lessonNotes[key]?.let { return it }
        val hits = withTimeoutOrNull(2_500) { runCatching { textbook(l, theme, 2) }.getOrNull() } ?: return ""
        return (if (hits.isEmpty()) "" else " | AUS DEM LEHRBUCH (${l.de}; damit stimmt, was du beibringst – nicht vorlesen, keine Regeln aufsagen): " +
            hits.joinToString(" ‖ ") { h -> "„${h.title}“, ${h.heading}: " + h.text.replace("\n", " ").take(500) }).also { lessonNotes[key] = it }
    }

    suspend fun read(book: String, from: Int, count: Int = 3): List<Passage> = withContext(Dispatchers.IO) {
        json.decodeFromString(Passages.serializer(), VeltharApi.request("GET", "${VeltharApi.V1}/library/books/${enc(book)}/$from?count=$count", timeout = 10_000).decodeToString()).passages
    }

    /** Words that make a search worth it: the player's message plus a bit of the reply before it. */
    fun queryFrom(userText: String, before: String = "") = (userText + " " + before.takeLast(200)).replace(Regex("\\*[^*]*\\*"), " ").trim()

    /**
     * Prompt note with the best passages, or "" – never slows a reply by more than ~3 s and never fails it. Small talk and
     * actions get "" at once; a question gets a passage only if one on the shelves answers it (decided by the server).
     */
    suspend fun note(said: String, before: String = ""): String {
        val query = queryFrom(said, before)
        if (query.length < 12) return ""
        if (known == 0 && System.currentTimeMillis() - checkedAt < 30 * 60_000) return ""
        if (known < 0 || System.currentTimeMillis() - checkedAt > 30 * 60_000) withTimeoutOrNull(2_000) { runCatching { books() } }
        if (known == 0) return ""
        val hits = withTimeoutOrNull(3_000) { runCatching { search(query, 2, said = queryFrom(said)) }.getOrNull() }.orEmpty().take(2)
        if (hits.isEmpty()) return ""
        return " | AUS DER BIBLIOTHEK (Hintergrundwissen, nur nutzen, wenn es passt; in eigenen Worten und in der Rolle, nicht zitieren oder vorlesen, " +
            "nichts davon als eigene Erfindung ausgeben): " + hits.joinToString(" ‖ ") { h ->
                "„${h.title}“" + (if (h.author.isNotBlank()) " (${h.author})" else "") + (if (h.heading.isNotBlank()) ", ${h.heading}" else "") + ": " + h.text.replace("\n", " ").take(700)
            }
    }
}
