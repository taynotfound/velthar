package app.velthar.ai

import app.velthar.data.tr

import app.velthar.data.ChatMessage

/**
 * Rolling summary: instead of resending an ever-growing history, older messages are folded
 * into a short summary (done in the background, preferably on the phone) and only the most
 * recent messages are sent verbatim. Keeps every request small no matter how long a chat runs.
 */
object ContextWindow {
    const val KEEP = 10      // recent messages always sent word for word
    const val TRIGGER = 20   // summarise once this many unsummarised messages piled up

    fun needsSummary(total: Int, summarized: Int) = total - summarized > TRIGGER

    /** Messages to fold into the summary and the new summarized count. */
    fun toSummarize(messages: List<ChatMessage>, summarized: Int): Pair<List<ChatMessage>, Int> {
        val end = (messages.size - KEEP).coerceAtLeast(summarized)
        return messages.subList(summarized.coerceAtMost(end), end) to end
    }

    /** What actually gets sent. */
    fun window(messages: List<ChatMessage>, summarized: Int, max: Int): List<ChatMessage> =
        messages.drop(summarized.coerceAtMost(messages.size)).takeLast(max)

    fun dynamic(summary: String, extra: String?): String? =
        listOfNotNull(summary.takeIf { it.isNotBlank() }?.let { "BISHER GESCHEHEN: $it" }, extra).joinToString(" | ").ifBlank { null }

    val SUMMARY_SYSTEM get() = "Du fasst Rollenspiel-Verläufe zusammen. Schreibe auf ${Prompts.LANG} maximal 120 Wörter. " +
        "Behalte nur Fakten, die später wichtig sind: Namen, Orte, Versprechen, Geheimnisse, Gegenstände, Beziehungsstand, offene Fragen. Keine Wertung, kein Stil."

    fun summaryPrompt(oldSummary: String, msgs: List<ChatMessage>): String =
        (if (oldSummary.isNotBlank()) "Bisherige Zusammenfassung:\n$oldSummary\n\n" else "") +
            "Neue Ereignisse:\n" + msgs.filter { it.role != "image" }.joinToString("\n") { "${if (it.role == "user") "Spieler" else (it.speaker ?: "Erzähler")}: ${it.text.take(500)}" } +
            "\n\nSchreibe die aktualisierte Gesamt-Zusammenfassung."
}
