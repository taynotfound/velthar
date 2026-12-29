package app.velthar.ui

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import app.velthar.ai.Multiplayer
import app.velthar.ai.VeltharApi
import kotlinx.coroutines.launch
import app.velthar.AppViewModel
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.velthar.data.RECOMMEND_COINS
import app.velthar.data.tr

/** What the numbers on the start screen and the hearts mean – explained by Pip, with as little lecture as possible. */
enum class PipTopic { COINS, MESSAGES, LEVEL, STREAK, HEARTS }

private data class Explain(val title: String, val quip: String, val points: List<String>)

private fun explain(t: PipTopic): Explain = when (t) {
    PipTopic.COINS -> Explain(
        shown("🪙") + tr(" Münzen", " Coins"),
        tr("»Glänzend, rund, und Pim will sie alle. Gib sie ihm nicht.«", "“Shiny, round, and Pim wants all of them. Don't give them to him.”"),
        listOf(
            tr("Wofür: Gebäude für deine Stadt, Waren bei Händlern und andere Stile für die 3D-Welt. Nachrichten kosten keine Münzen.", "What for: buildings for your town, goods from traders and other looks for the 3D world. Messages cost no coins."),
            tr("Woher: +10 beim ersten Öffnen am Tag, +20 für die Tagesfragen, bis +30 pro Lerneinheit, +25 pro Stufenaufstieg, Boni für Serien und versteckte Easter Eggs. +$RECOMMEND_COINS, wenn jemand Neues Velthar auf deine Empfehlung spielt.", "From: +10 on the first open of the day, +20 for the daily questions, up to +30 per lesson, +25 per level-up, streak bonuses and hidden easter eggs. +$RECOMMEND_COINS when someone new plays Velthar because you recommended it."),
            tr("Echtes Geld gibt es hier nicht. Niemand verkauft dir Münzen – auch ich nicht, ich bin eine Eule.", "No real money here. Nobody sells you coins – not even me, I'm an owl."),
        ),
    )
    PipTopic.MESSAGES -> Explain(
        tr("💬 Freinachrichten", "💬 Free messages"),
        tr("»Reden ist Silber. Bei mir ist es sogar gratis.«", "“Speech is silver. With me it's even free.”"),
        listOf(
            tr("Jeden Tag bekommst du neue Nachrichten geschenkt – für Chats, Lagerfeuer und Storys. Um Mitternacht füllt sich alles wieder auf.", "Every day you get new messages for free – for chats, the campfire and stories. At midnight everything refills."),
            tr("Wie viele es sind, rechnet der Server jeden Tag neu aus: Je weniger los ist, desto mehr bekommt jeder. An einem Tag werden es nie weniger, höchstens mehr.", "How many there are is worked out anew by the server every day: the quieter it is, the more everyone gets. Within a day it never goes down, only up."),
            tr("Kam keine Antwort (Fehler, Abbruch)? „Antwort holen“ ist gratis – die Nachricht ist ja schon gezählt.", "No reply came (error, cancel)? \"Get reply\" is free – the message has already been counted."),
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
        tr("»Herzen kann man nicht kaufen. Glaub mir, Berenike hat es versucht.«", "“You can't buy hearts. Believe me, Berenike tried.”"),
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
fun PipExplainDialog(topic: PipTopic, vm: AppViewModel? = null, onDismiss: () -> Unit) {
    val e = explain(topic)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text("🦉", style = MaterialTheme.typography.displaySmall) },
        title = { Text(e.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) { PipExplainText(topic, vm) }
        },
        confirmButton = { TextButton(onDismiss) { Text(tr("Danke, Pip", "Thanks, Pip")) } },
    )
}
@Composable
internal fun PipExplainText(topic: PipTopic, vm: AppViewModel?) {
    val e = explain(topic)
    Text(tr("Pip: ", "Pip: ") + e.quip, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(bottom = 10.dp))
    e.points.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp)) }
    if (vm != null && (topic == PipTopic.COINS || topic == PipTopic.MESSAGES)) Recommend(vm)
}

/** Recommend the game: pass on the link with one's own handle, see how many came, and as a new player say who it was. */
@Composable
fun Recommend(vm: AppViewModel) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val handle = vm.data.settings.mpHandle
    var me by remember { mutableStateOf<Multiplayer.Me?>(null) }; var from by remember { mutableStateOf("") }; var note by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    LaunchedEffect(handle) { if (Multiplayer.token.isNotBlank()) runCatching { Multiplayer.me() }.onSuccess { me = it; vm.payRecommendations(it) } }
    Column(Modifier.fillMaxWidth().padding(top = Gap.s), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        if (handle.isBlank()) { Text(tr("Weiterempfehlen geht mit einem Konto in Velthar: Geh durchs Stadttor und leg eins an. Es braucht nur einen Namen.", "Recommending needs an account in Velthar: walk through the town gate and create one. All it takes is a name."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); return@Column }
        FilledTonalButton({
            val text = tr("Komm mit nach Velthar! Leg in der Stadt ein Konto an und gib an, dass @$handle dich geschickt hat.", "Come to Velthar with me! Create an account in town and say that @$handle sent you.") + "\n" + VeltharApi.BASE + "/get"
            runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
        }, Modifier.fillMaxWidth()) { Text(tr("Weiterempfehlen: +$RECOMMEND_COINS Münzen", "Recommend: +$RECOMMEND_COINS coins")) }
        me?.recommended?.takeIf { it > 0 }?.let { Text(tr("Schon $it auf deine Empfehlung hier.", "$it here because of you so far."), style = MaterialTheme.typography.bodySmall) }
        if (me?.canRefer == true) {
            OutlinedTextField(from, { from = it.take(21); note = null }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Wer hat dich geschickt? @handle", "Who sent you? @handle")) })
            TextButton({ busy = true; scope.launch { note = sentBy(from); if (note == null) { me = me?.copy(canRefer = false, recommendedBy = from.trim().removePrefix("@")) }; busy = false } }, enabled = !busy && from.length >= 3) { Text(tr("Angeben", "Tell")) }
        }
        me?.recommendedBy?.takeIf { it.isNotBlank() }?.let { Text(tr("@$it hat dich hergebracht.", "@$it brought you here."), style = MaterialTheme.typography.bodySmall) }
        note?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

/** Tells the server who recommended the game; null when it worked, else what went wrong in plain words. */
suspend fun sentBy(handle: String): String? = try { Multiplayer.recommendedBy(handle); null } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
    when ((e as? VeltharApi.ApiException)?.code) {
        404 -> tr("Diesen Namen gibt es nicht. Schau noch einmal nach.", "There is no such name. Check it again."); 422 -> tr("Dich selbst kannst du nicht empfehlen.", "You can't recommend yourself."); 409 -> tr("Das geht nur einmal pro Handy und nur in den ersten 14 Tagen.", "This works once per phone and only in the first 14 days.")
        else -> e.message ?: tr("Das hat nicht geklappt.", "That didn't work.")
    }
}

// ---------------------------------------------------------------------------------------------- Pip's treehouse

/** The questions Pip knows by heart: answered at once, without AI, also offline. Together they are the tutorial. */
private fun pipFaq(): List<Pair<String, String>> = listOf(
    tr("Wo finde ich was?", "Where is what?") to tr(
        "Deine Stadt ist das Menü: Gebäude antippen heißt hineingehen. Dein Haus: Profil, Spielfigur, Einstellungen. Bibliothek: Storys, Bücher, Lernen. Werkstatt: Begleiter erschaffen, Bilder, Skills. Markt: deine Tasche. Tempel: die Chronik. Rathaus: die Karte zu anderen Dörfern und Städten. Stadttor: nach Velthar, in eine neue Story.",
        "Your town is the menu: tap a building to step inside. Your house: profile, character, settings. Library: stories, books, learning. Workshop: create companions, pictures, skills. Market: your bag. Temple: the chronicle. Town hall: the map to other villages and cities. Town gate: to Velthar, a new story."),
    tr("Wie besuche ich andere Dörfer?", "How do I visit other villages?") to tr(
        "Geh in dein Rathaus: Dort hängt die Karte. Tippe auf ein Dorf oder eine Stadt, dann bist du dort. Gebäude antippen heißt hineingehen, Leute antippen heißt kennenlernen. Umsehen kostet nichts; mit „Ansprechen“ beginnt eine Szene, in der du frei redest. Wer Hilfe braucht (🤝), hat ein Abenteuer für dich und manchmal einen kleinen Auftrag gegen Münzen. Unter „Wer kommt mit?“ nimmst du jemanden mit: Die Figur läuft neben dir her, sagt etwas zu den Orten und spielt in den Szenen mit. Dein erstes Dorf findet ein Kundschafter, den du ebenfalls im Rathaus losschickst.",
        "Go to your town hall: the map hangs there. Tap a village or city and you are there. Tap a building to step inside, tap people to meet them. Looking around is free; \"Talk to them\" starts a scene in which you say whatever you like. Whoever needs help (🤝) has an adventure for you, and sometimes a small errand for coins. Under \"Who is coming along?\" you take someone with you: they walk beside you, say something about the places and take part in the scenes. Your first village is found by a scout, whom you also send out from the town hall."),
    tr("Wie rede ich mit jemandem?", "How do I talk to someone?") to tr(
        "Tippe auf die Figur in der Stadt oder unten in der Leiste, dann auf „Reden“. In ihrem Haus findest du ihren Tagesplan und kannst sie bearbeiten.",
        "Tap the character in town or in the strip at the bottom, then \"Talk\". In their house you find their day plan and can edit them."),
    tr("Wie bekomme ich einen Begleiter?", "How do I get a companion?") to tr(
        "Tippe auf den Bauplatz oder unten auf „Bauen“: Dort erschaffst du jemanden in sieben Schritten, lädst eine fertige Figur ein oder holst eine aus dem Maskenhaus. Wer einzieht, bekommt ein Haus.",
        "Tap the building lot or \"Build\" at the bottom: there you create someone in seven steps, invite a ready-made character or fetch one from the House of Masks. Whoever moves in gets a house."),
    tr("Wie baue ich meine Stadt aus?", "How do I build up my town?") to tr(
        "Unten auf „Bauen“, dann unter „Für die Stadt bauen“ ein Gebäude wählen. Es kostet Münzen und ist danach ein neuer Ort im Tag deiner Begleiter: Sie gehen hin, treffen sich dort und erzählen dir davon.",
        "\"Build\" at the bottom, then pick a building under \"Build for the town\". It costs coins and is then a new place in your companions' day: they go there, meet there and tell you about it."),
    tr("Wofür sind Münzen und Freinachrichten?", "What are coins and free messages for?") to tr(
        "Jeden Tag bekommst du neue Freinachrichten; wie viele, rechnet der Server täglich neu aus. Münzen gibt es fürs tägliche Öffnen, die Tagesfragen, Lerneinheiten, neue Stufen und fürs Weiterempfehlen. Damit baust du, kaufst bei Händlern ein und holst dir andere Stile für die 3D-Welt. Echtes Geld gibt es hier nicht. Tippe oben auf eine Zahl, dann erkläre ich sie genauer.",
        "Every day you get new free messages; the server works out how many each day. You get coins for opening the app daily, the daily questions, lessons, new levels and recommending the game. With them you build, buy from traders and get other looks for the 3D world. No real money here. Tap a number at the top and I'll explain it in detail."),
    tr("Es kommt keine Antwort – was nun?", "No reply is coming – what now?") to tr(
        "Tippe im Chat auf „Antwort holen“: Das ist gratis, deine Nachricht ist schon gezählt. Hilft das nicht, schau unter System → KI-Anbieter nach. Und der Feedback-Knopf auf jedem Bildschirm bringt es zu den Leuten, die mich gebaut haben.",
        "Tap \"Get reply\" in the chat: it's free, your message has already been counted. If that doesn't help, check System → AI providers. And the feedback button on every screen takes it to the people who built me."),
)

/** Pip's treehouse: where is what, how does it work. The questions below she knows by heart; anything else she looks up. */
@Composable
fun PipHelp(vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    var input by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    LaunchedEffect(vm.pipChat.size, vm.pipBusy) { scroll.animateScrollTo(scroll.maxValue) }
    fun send() { vm.askPip(input); input = "" }
    Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = Gap.page).padding(bottom = Gap.l), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Text(tr("🦉 Pips Baumhaus", "🦉 Pip's treehouse"), style = MaterialTheme.typography.headlineSmall)
        Text(tr("»Du suchst etwas? Frag. Ich weiß, wo in dieser Stadt alles ist – und ich beiße nur selten.«", "“Looking for something? Ask. I know where everything is in this town – and I rarely bite.”"),
            fontStyle = FontStyle.Italic, color = cs.secondary, style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.weight(1f, fill = false).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            vm.pipChat.forEach { m ->
                val mine = m.role == "user"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Surface(shape = MaterialTheme.shapes.large, color = if (mine) cs.primaryContainer else cs.surfaceContainerHigh, modifier = Modifier.widthIn(max = 320.dp)) {
                        Text(if (mine) m.text else "🦉 " + m.text, Modifier.padding(horizontal = Gap.m, vertical = Gap.s), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (vm.pipBusy) Text(tr("Pip blättert in ihren Büchern …", "Pip is leafing through her books …"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
            pipFaq().forEach { (q, a) -> AssistChip(onClick = { vm.pipSays(q, a) }, label = { Text(q) }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it.take(300) }, Modifier.weight(1f), placeholder = { Text(tr("Frag Pip etwas zur App …", "Ask Pip about the app …")) },
                maxLines = 3, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }))
            IconButton({ send() }, enabled = input.isNotBlank() && !vm.pipBusy) { Icon(Icons.AutoMirrored.Filled.Send, tr("Fragen", "Ask")) }
        }
        Text(tr("Fragen an Pip kosten keine Freinachricht.", "Questions to Pip cost no free message."), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
    }
}
