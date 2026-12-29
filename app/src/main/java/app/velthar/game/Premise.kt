package app.velthar.game

import app.velthar.data.*

/** What an adventure begins with counts more than what is usual: a dog that is at the neighbour's today does not lie by the fire. */
object Premise {
    private const val EARLY = 8
    /** For the narrator, over the first pages: the beginning once more, close to where it writes. */
    fun note(s: Story, history: List<ChatMessage>): String = if (s.hook.isBlank() || s.learn.isNotBlank() || s.coup != null || Dreams.isDream(s) || history.count { it.role == "user" } > EARLY) "" else
        " | EINSTIEG (gilt vor den Charakterblättern und vor allem, was sonst üblich ist): »${s.hook.replace('\n', ' ').take(900)}« Prüfe beim Schreiben: Wer oder was laut Einstieg heute NICHT da ist, kommt nicht vor, auch kein Tier und kein Begleiter, der sonst immer dabei ist. Wer dort was tut, hält oder zu lesen bekommt, bleibt so. Erzähle den Einstieg nicht nach."
    /** What the player does is done by them, and done: nobody else reads their line out or picks up what they picked up. */
    fun deed(action: String): String = if (action.isBlank() || action.startsWith("(")) "" else
        " | WER WAS TUT: Was in der letzten Nachricht steht, tut und sagt der SPIELER selbst (es kann misslingen, aber es ist seine Tat). Keine andere Figur tut oder sagt dasselbe, und es wird nicht noch einmal erzählt. Fang mit dem an, was es auslöst."
}
