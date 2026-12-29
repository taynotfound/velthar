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
    const val SAVER_WINDOW = 12  // data saver: fewer messages per request, summarised sooner

    /**
     * Summarise as soon as the unsummarised part no longer fits the [window] that gets sent –
     * otherwise messages between the window and the summary fall into a gap and are simply forgotten.
     */
    fun needsSummary(total: Int, summarized: Int, window: Int = TRIGGER) = total - summarized > window

    /** How many recent messages stay verbatim after a summary: half the window. */
    fun keepFor(window: Int) = (window / 2).coerceIn(4, KEEP)

    /** Messages to fold into the summary and the new summarized count. */
    fun toSummarize(messages: List<ChatMessage>, summarized: Int, keep: Int = KEEP): Pair<List<ChatMessage>, Int> {
        val end = (messages.size - keep).coerceAtLeast(summarized)
        return messages.subList(summarized.coerceAtMost(end), end) to end
    }

    /** Index of the first message [window] sends; everything before it is only in the summary (and in [Recall]). */
    fun windowStart(size: Int, summarized: Int, max: Int) = maxOf(summarized.coerceAtMost(size), size - max).coerceAtLeast(0)

    /** Whether the first [n] messages are still the ones that were summed up. */
    fun unchanged(then: List<ChatMessage>, now: List<ChatMessage>, n: Int) = n in 1..now.size && n <= then.size && now[n - 1].time == then[n - 1].time && now[0].time == then[0].time

    /** What actually gets sent. */
    fun window(messages: List<ChatMessage>, summarized: Int, max: Int): List<ChatMessage> =
        messages.drop(summarized.coerceAtMost(messages.size)).takeLast(max)

    fun dynamic(summary: String, extra: String?): String? =
        listOfNotNull(summary.takeIf { it.isNotBlank() }?.let { "BISHER GESCHEHEN: $it" }, extra).joinToString(" | ").ifBlank { null }

    /** Structured, cumulative memory instead of free prose: models keep lists far better than stories. */
    val SUMMARY_SYSTEM get() = "Du führst das Gedächtnis eines Rollenspiels. Schreibe auf ${Prompts.LANG}, höchstens 220 Wörter, als knappe Stichpunkte unter genau diesen Überschriften:\n" +
        "FAKTEN: Namen (exakt geschrieben), Orte, Gegenstände, wer was weiß.\n" +
        "VERSPRECHEN: Abmachungen, Schulden, Verabredungen – nur wirklich Zugesagtes; eine Absage (\"kann ich nicht\") bleibt eine Absage.\n" +
        "BEZIEHUNG: Stand, Spitznamen, Insiderwitze, Streit.\n" +
        "ENDGÜLTIG: nur, wenn es das gab: wer gestorben ist, was zerstört ist, welches Problem gelöst ist, je mit Namen und Ort. Diese Zeile wird nie gekürzt.\n" +
        "OFFEN: ungelöste Fragen, Pläne, Gefahren.\n" +
        "ZULETZT: 1–2 Sätze, wo und wie die Szene gerade steht.\n" +
        "Übernimm alles noch Gültige aus der bisherigen Zusammenfassung; streiche nur Erledigtes oder Widerlegtes. Erfinde nichts. Keine Wertung, kein Stil."

    fun summaryPrompt(oldSummary: String, msgs: List<ChatMessage>): String =
        (if (oldSummary.isNotBlank()) "Bisherige Zusammenfassung:\n$oldSummary\n\n" else "") +
            "Neue Ereignisse:\n" + msgs.filter { it.role != "image" }.map { it.told() }.joinToString("\n") { "${if (it.role == "user") "Spieler" else (it.speaker ?: "Erzähler")}: ${it.text.take(500)}" } +
            "\n\nSchreibe die aktualisierte Gesamt-Zusammenfassung."
}
