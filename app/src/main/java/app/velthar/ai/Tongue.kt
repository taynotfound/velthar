package app.velthar.ai

import app.velthar.data.Lang

/** The rules the AI gets are German, and small models then answer in German, too. Said last and looked at afterwards, an English game stays English. */
object Tongue {
    private val DE = setOf("der", "das", "ist", "nicht", "und", "hat", "eine", "einen", "einem", "einer", "ein", "mit", "auf", "trägt", "sie", "er", "oder", "ich", "du", "deine", "dein", "kann", "wird", "sich", "von", "zu", "dem", "den", "es", "wer", "wie", "ja", "nein", "auch", "aber", "noch", "schon", "haare", "kein", "keine", "denkst", "bin", "mir", "dir", "gerne")
    private val EN = setOf("the", "is", "not", "and", "has", "a", "an", "with", "on", "wears", "she", "he", "or", "i", "you", "your", "can", "will", "of", "to", "it", "who", "how", "yes", "no", "too", "but", "does", "do", "are", "that", "person", "they", "their", "my", "me", "hair", "any", "have", "this", "in", "for", "was", "what")
    private fun words(t: String) = Regex("<[^>]*>").replace(t, " ").lowercase().split(Regex("[^\\p{L}']+")).filter { it.isNotEmpty() }
    /** Is this German although it should be English? Names and a single stray word don't count. */
    fun german(text: String): Boolean { val w = words(text); val de = w.count { it in DE }; return de >= 2 && de > w.count { it in EN } }
    private val STARS = Regex("\\*([^*]+)\\*")
    /** The words are English, but what they do between the *stars* is not. */
    fun slipped(text: String) = wrong(text) || gestures(text)
    private fun gestures(text: String) = Lang.en && german(STARS.findAll(text).joinToString(" ") { it.groupValues[1] })
    /** The page is English, but one of the things to do next is not: it is left out, as long as there is still something to choose from. */
    fun ours(options: List<String>) = options.filterNot(::wrong).takeIf { it.size > 1 } ?: options
    fun wrong(text: String) = Lang.en && german(text)
    /** For the end of a prompt whose rules are German. The tags and the fixed answer words stay as they are. */
    val last: String get() = if (Lang.en) "\nLANGUAGE: The player plays in ENGLISH. Every word the player gets to read is natural English, never German; the German above are only instructions for you. Tag names and the fixed answer words of the format stay exactly as given." else ""
}
