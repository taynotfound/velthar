package app.velthar.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.velthar.data.DAILY_FREE_MESSAGES
import app.velthar.data.tr

/** What the numbers on the start screen and the hearts mean – explained by Pip, with as little lecture as possible. */
enum class PipTopic { COINS, MESSAGES, LEVEL, STREAK, HEARTS }

private data class Explain(val title: String, val quip: String, val points: List<String>)

private fun explain(t: PipTopic): Explain = when (t) {
    PipTopic.COINS -> Explain(
        tr("🪙 Münzen", "🪙 Coins"),
        tr("»Glänzend, rund, und Pim will sie alle. Gib sie ihm nicht.«", "“Shiny, round, and Pim wants all of them. Don't give them to him.”"),
        listOf(
            tr("Wofür: Sind deine Freinachrichten des Tages aufgebraucht, kostet jede weitere Nachricht 2 Münzen.", "What for: once today's free messages are used up, each further message costs 2 coins."),
            tr("Woher: +10 beim ersten Öffnen am Tag, +20 für die Tagesfragen, bis +30 pro Lerneinheit, +25 pro Stufenaufstieg, Boni für Serien und versteckte Easter Eggs.", "From: +10 on the first open of the day, +20 for the daily questions, up to +30 per lesson, +25 per level-up, streak bonuses and hidden easter eggs."),
            tr("Echtes Geld gibt es hier nicht. Niemand verkauft dir Münzen – auch ich nicht, ich bin eine Eule.", "No real money here. Nobody sells you coins – not even me, I'm an owl."),
        ),
    )
    PipTopic.MESSAGES -> Explain(
        tr("💬 Freinachrichten", "💬 Free messages"),
        tr("»Reden ist Silber. Die ersten $DAILY_FREE_MESSAGES am Tag sind gratis.«", "“Speech is silver. The first $DAILY_FREE_MESSAGES a day are free.”"),
        listOf(
            tr("Jeden Tag bekommst du $DAILY_FREE_MESSAGES Nachrichten geschenkt – in Chats, am Lagerfeuer und in Storys.", "Every day you get $DAILY_FREE_MESSAGES messages for free – in chats, at the campfire and in stories."),
            tr("Danach kostet eine Nachricht 2 Münzen. Um Mitternacht füllt sich alles wieder auf.", "After that a message costs 2 coins. At midnight everything refills."),
            tr("Kam keine Antwort (Fehler, Abbruch)? „Antwort holen“ ist gratis – die Nachricht war ja schon bezahlt.", "No reply came (error, cancel)? \"Get reply\" is free – the message was already paid for."),
        ),
    )
    PipTopic.LEVEL -> Explain(
        tr("⭐ Stufe", "⭐ Level"),
        tr("»Du wirst erfahrener. Ich merke es daran, dass du seltener Löffel an Knabberwichte verleihst.«", "“You're getting more experienced. I can tell because you lend fewer spoons to nibblewights.”"),
        listOf(
            tr("Erfahrung bekommst du fürs Spielen: Chat-Antworten (+2), Story-Züge (+3), Tagesfragen (+10), Lerneinheiten.", "You earn experience by playing: chat replies (+2), story turns (+3), daily questions (+10), lessons."),
            tr("Jede neue Stufe bringt 25 Münzen.", "Every new level brings 25 coins."),
            tr("Die Fähigkeiten deiner Figur (Skills) steigen getrennt davon – nur, wenn du in Storys wirklich etwas Neues wagst.", "Your character's skills rise separately – only when you really try something new in stories."),
        ),
    )
    PipTopic.STREAK -> Explain(
        tr("🔥 Flammen", "🔥 Flames"),
        tr("»Tage in Folge. Keine Sorge: Wer einen Tag fehlt, wird von mir nicht gerügt. Nur beobachtet.«", "“Days in a row. Don't worry: miss a day and I won't scold you. Just watch.”"),
        listOf(
            tr("Die Zahl zählt, wie viele Tage hintereinander du Velthar geöffnet hast.", "The number counts how many days in a row you opened Velthar."),
            tr("Ein verpasster Tag pro Woche wird verziehen.", "One missed day per week is forgiven."),
            tr("Bonus-Münzen: 3 Tage +15, 7 Tage +40, 14 Tage +60, 30 Tage +150.", "Bonus coins: 3 days +15, 7 days +40, 14 days +60, 30 days +150."),
            tr("Reißt die Serie, ist das nicht schlimm. Hier gibt es keine Schuldgefühle.", "If the streak breaks, that's fine. No guilt trips here."),
        ),
    )
    PipTopic.HEARTS -> Explain(
        tr("♥ Herzen – eure Bindung", "♥ Hearts – your bond"),
        tr("»Herzen kann man nicht kaufen. Glaub mir, Vex hat es versucht.«", "“You can't buy hearts. Believe me, Vex tried.”"),
        listOf(
            tr("Der Balken zeigt, wie nah dir eine Figur steht (von −100 bis 100). Nette Momente bringen wenig, echte Bedeutung viel; Respektlosigkeit kostet.", "The bar shows how close a character is to you (−100 to 100). Nice moments bring a little, real meaning a lot; disrespect costs."),
            tr("Stufen: 🧊 Misstrauisch · 🌫️ Fremd · 🌱 Vertraut (ab 10) · 🔥 Eng (ab 40) · 💞 Tief verbunden (ab 70).", "Stages: 🧊 Wary · 🌫️ Strangers · 🌱 Familiar (from 10) · 🔥 Close (from 40) · 💞 Deeply bonded (from 70)."),
            tr("Was sie bringen: Die Figur verhält sich danach – in Chats und in Abenteuern. Misstrauische stellen Bedingungen, Enge riskieren etwas für dich, tief Verbundene folgen dir überallhin und verraten vielleicht ihr Geheimnis.", "What they do: the character acts on it – in chats and adventures. Wary ones set conditions, close ones take risks for you, deeply bonded ones follow you anywhere and may reveal their secret."),
            tr("Ab „Vertraut“ lassen Figuren dir ab und zu kleine Geschenke da, und Leute aus Storys schreiben dir dann auch privat.", "From \"Familiar\" on, characters sometimes leave you small gifts, and people from stories start texting you."),
            tr("Ängstliche kommen eher mit auf gefährliche Abenteuer, wenn ihr euch nahe steht.", "Timid ones are more likely to join dangerous adventures when you're close."),
        ),
    )
}

@Composable
fun PipExplainDialog(topic: PipTopic, onDismiss: () -> Unit) {
    val e = explain(topic)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("🦉", style = MaterialTheme.typography.displaySmall) },
        title = { Text(e.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("Pip: ", "Pip: ") + e.quip, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(bottom = 10.dp))
                e.points.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp)) }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(tr("Danke, Pip", "Thanks, Pip")) } },
    )
}
