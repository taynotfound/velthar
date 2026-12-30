package app.velthar.ui

import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.Icons
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Grown

/** Age rating and romance together (onboarding and System): what is for adults is only there for them. */
@Composable
fun AgeAndRomance(vm: AppViewModel, heading: androidx.compose.ui.text.TextStyle) {
    val f = vm.profile.filters; val up = Grown.up(vm.profile); val cs = MaterialTheme.colorScheme
    fun set(change: (Filters) -> Filters) = vm.updateProfile { it.copy(filters = change(it.filters)) }
    Text(tr("Altersfreigabe", "Age rating"), style = heading)
    ChoiceGroup(listOf(6, 12, 16, 18).filter { it <= Grown.top(vm.profile) }.map { it to "FSK $it" }, f.fsk, { a -> set { it.copy(fsk = a) } })
    FskHint()
    Text(tr("Romantik", "Romance"), Modifier.padding(top = Gap.m), style = heading)
    ChoiceGroup(listOfNotNull(0 to tr("Keine", "None"), (1 to "Flirt").takeIf { up }, (2 to tr("Romantik", "Romance")).takeIf { up }, (Filters.SENSUAL to tr("Sinnlich", "Sensual")).takeIf { up }), f.romance.coerceAtMost(Filters.SENSUAL), { r -> set { it.copy(romance = r) } })
    Text(if (!Grown.up(vm.profile)) tr("Velthar richtet sich nach deinem Alter. Romantik und FSK 18 gibt es erst ab 18.", "Velthar follows your age. Romance and FSK 18 are for adults.") else
        tr("Beides ab 18: „Romantik“ blendet bei Intimität ab, „Sinnlich“ spielt Liebesszenen aus wie ein guter Roman, ohne explizit zu werden. Stopp gilt immer: 🔴 oder dein Safeword. Mit Figuren, die nicht erwachsen sind, wird nie geflirtet.", "Both for adults: “Romance” fades to black at intimate moments, “Sensual” plays love scenes out like a good novel without getting explicit. Stop always counts: 🔴 or your safeword. Nobody ever flirts with characters who aren't grown up."), Modifier.padding(bottom = Gap.m), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    if (up && f.romance >= Filters.SENSUAL) {
        SwitchRow(tr("Explizite Szenen", "Explicit scenes"), f.romance >= Filters.EXPLICIT) { on -> set { it.copy(romance = if (on) Filters.EXPLICIT else Filters.SENSUAL) } }
        val open = f.romance >= Filters.EXPLICIT
        Text(if (open && !vm.explicitReady) tr("Es fehlt noch ein Modell, das das erlaubt. ", "A model that allows this is still missing. ") + Grown.which() else tr("Sex wird offen beschrieben. Das läuft nur über Modelle, die es erlauben, nie über Claude oder Gemini, und über den Velthar-Server nur mit persönlicher Freigabe. ", "Sex is described openly. This only runs on models that allow it, never on Claude or Gemini, and on the Velthar server only once approved in person. ") +
            (if (open) tr("Was in dieser Zeit geschrieben wird, bekommen andere Anbieter auch später nicht zu lesen.", "What is written meanwhile is never shown to other providers, not even later.") else Grown.which()),
            Modifier.padding(bottom = Gap.m), style = MaterialTheme.typography.bodySmall, color = if (open && !vm.explicitReady) cs.error else cs.onSurfaceVariant)
        if (open && !vm.explicitReady) ExplicitSetup(vm)
        WhatILike(vm, open)
    }
    if (up && f.romance >= 2) ExpandableSection(tr("Was hier alles geht", "What you can do here"), tr("Alles für Erwachsene auf einen Blick", "Everything for adults at a glance")) {
        guide(f.romance).forEach { (e, what, how) -> Row(Modifier.fillMaxWidth().padding(vertical = Gap.s)) { Text(e, style = MaterialTheme.typography.titleMedium); Spacer(Modifier.width(Gap.m)); Column { Text(what, style = MaterialTheme.typography.titleSmall); Text(how, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) } } } }
}

/** Where to find what, for the level that is on. */
internal fun guide(romance: Int): List<Triple<String, String, String>> = listOfNotNull(
    Triple("🌹", tr("Ausgehen", "Going out"), tr("Im Chat auf das + neben dem Textfeld, dann „Zusammen ausgehen“. Auch die Figur darf fragen, oder Nein sagen. Fragt sie, genügt dein „Ja“.", "In a chat, the + next to the text field, then “Go out together”. They may ask too, or say no. If they ask, your “yes” is enough.")),
    Triple("🎭", tr("Rollenspiele", "Role plays"), tr("Am selben Ort unter „Rollenspiel“: fertige, oder du schreibst dein eigenes. Bei vielen lassen sich die Rollen tauschen. Beim nächsten Mal geht es dort weiter.", "In the same place under “Role play”: ready-made ones, or write your own. In many you can swap roles. Next time it goes on from there.")).takeIf { romance >= Filters.SENSUAL },
    Triple("🍾", tr("Wahrheit oder Pflicht", "Truth or dare"), tr("Steht bei den Rollenspielen. Fängt harmlos an, wird wärmer, und passen darf jeder.", "It is among the role plays. Starts harmless, gets warmer, and everybody may pass.")).takeIf { romance >= Filters.SENSUAL },
    Triple("🌙", tr("Träume und der Morgen danach", "Dreams and the morning after"), tr("Wer dir sehr nahesteht, träumt nachts manchmal von dir. Du kannst mit hinein und am Morgen danach fragen.", "Those very close to you sometimes dream of you at night. You can step inside, and ask about it in the morning.")).takeIf { romance >= Filters.SENSUAL },
    Triple("🏺", tr("Der Wunschkrug", "The wishing jar"), tr("Auch bei den Rollenspielen. Schreib Wünsche auf Zettel; die Figur hat eigene hineingelegt. Einer wird gezogen.", "Also among the role plays. Write wishes on slips; they have put in some of their own. One is drawn.")).takeIf { romance >= Filters.SENSUAL },
    Triple("🎲", tr("Zwei Würfel", "Two dice"), tr("Auch dort. Einer sagt was, einer sagt wo. Wer würfelt, bekommt es vom anderen; der Knopf zum Würfeln steht dann über dem Textfeld. Eigene Würfelseiten gehen auch.", "There too. One says what, one says where. Whoever rolls gets it from the other; the button to roll is then above the text field. You can write sides of your own, too.")).takeIf { romance >= Filters.SENSUAL },
    Triple("🌙", tr("Vorfreude", "Looking forward"), tr("Schreib „Heute Abend bei dir?“ oder „Morgen Abend gehörst du mir.“ Bis dahin lässt die Figur es durchblicken, und am Abend ist sie vorbereitet. Du auch, wenn du willst: Was du heimlich vorbereitest, holst du dann mit einem Tipp hervor.", "Write “Tonight, your place?” or “Tomorrow night you're mine.” Until then they let it show, and when the evening comes they are ready. So are you, if you like: what you got ready in secret you bring out with a tap.")),
    Triple("🎚️", tr("Regie", "Directing"), tr("Kommt ihr euch nah, stehen über dem Textfeld kleine Knöpfe: langsamer, näher, frag mich … „Alle“ zeigt auch die übrigen, dazu Orte (ans Fenster, ins Wasser …) und Dinge (Feder, Seidentuch …). Zwei gehen zusammen, und mit „Eigene Regie“ sagst du es in deinen Worten. Sie gelten für die nächste Antwort und kosten nichts.", "When you get close, small buttons appear above the text field: slower, closer, ask me … “All” shows the others, too, with places (to the window, into the water …) and things (feather, silk scarf …). Two go together, and with “Your own” you say it in your words. They count for the next answer and cost nothing.")).takeIf { romance >= Filters.SENSUAL },
    Triple("🎬", tr("Maske ab", "Masks off"), tr("Nach ein paar Zügen im Rollenspiel erscheint über dem Textfeld ein Knopf: aussteigen, darüber reden und merken, was dir gefallen hat.", "After a few turns of a role play a button appears above the text field: step out, talk about it and keep what you liked.")).takeIf { romance >= Filters.SENSUAL },
    Triple("⏳", tr("Tempo, Länge, Stimmung, Wortwahl", "Pace, length, mood, words"), tr("Stellst du hier darüber ein, oder mitten in der Szene mit dem Regler links neben den Regie-Knöpfen; dort auch nur für eine Figur. Es gilt ab der nächsten Antwort.", "You set them above, or in the middle of a scene with the sliders to the left of the directing buttons; there also for one companion alone. They count from the next answer on.")).takeIf { romance >= Filters.SENSUAL },
    Triple("💋", tr("Liebesbriefe", "Love letters"), tr("Auch beim +: „Brief schreiben“. Auf einen Liebesbrief kommt einer zurück. Nach einer Nacht liegt manchmal ein Zettel auf dem Kissen; „Zurückschreiben“ steht darunter. Alle liegen gesammelt in der Chronik der Figur.", "Also at the +: “Write a letter”. A love letter gets one back. After a night there is sometimes a note on the pillow, with “Write back” below it. All of them are kept in their chronicle.")),
    Triple("📖", tr("Abenteuer ab 18", "Adventures for adults"), tr("Sie stehen bei den anderen Abenteuern, sobald „Romantik“ an ist.", "They are among the other adventures as soon as “Romance” is on.")),
    Triple("🌶️", tr("Nähe & Grenzen", "Closeness & limits"), tr("Figur bearbeiten, dann „Kern“: was sie mag und was für sie tabu ist. Das wiegt schwerer als jeder Wunsch.", "Edit a companion, then “Core”: what they like and what is off limits. It outweighs any wish.")),
    Triple("❤️", tr("Was dir gefallen hat", "What you liked"), tr("Gib einer Nachricht ❤️ oder 🔥. Die Figur merkt sich den Ton, nicht den Wortlaut. Nach einer Liebesszene stehen über dem Textfeld auch Dinge, die dabei waren: einmal tippen heißt gern wieder, zweimal nie.", "Give a message ❤️ or 🔥. They remember the tone, not the wording. After a love scene, things that were part of it also stand above the text field: tap once for gladly again, twice for never.")).takeIf { romance >= Filters.SENSUAL },
    Triple("♥️", tr("Das mögt ihr beide", "You both like this"), tr("Tippe oben an, was du magst. Mag die Figur es auch und ihr kennt euch gut, steht es beim Rollenspiel. Sagt nur einer Ja, erfährst du es dort nicht.", "Tap what you like above. If they like it too and you know each other well, you see it with the role plays. If only one of you says yes, it isn't shown there.")).takeIf { romance >= Filters.SENSUAL },
    Triple("🌙", tr("Zu zweit", "The two of you"), tr("In der Chronik der Figur stehen eure Abende. „Weißt du noch?“ bringt euch ins Gespräch darüber, „Nochmal so ein Abend“ verabredet euch neu, und du kannst jeden einzeln vergessen lassen.", "Your evenings are in their chronicle. “Do you remember?” gets you talking about one, “Another evening like that” makes a new date, and you can have each one forgotten.")).takeIf { romance >= Filters.SENSUAL },
    Triple("🔴", tr("Stopp", "Stop"), tr("🟡 macht langsamer, 🔴 oder dein Safeword beendet die Szene sofort. Kostet nie eine Nachricht.", "🟡 slows down, 🔴 or your safeword ends the scene at once. It never costs a message.")))


/** The same settings from the middle of a scene: they count from the next answer on, and stay. */
@Composable
internal fun SceneWishes(vm: AppViewModel, who: Character? = null) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.l).navigationBarsPadding()) {
    Text(tr("Wie es weitergeht", "How it goes on"), style = MaterialTheme.typography.headlineSmall)
    Text(tr("Gilt ab der nächsten Antwort und bleibt so, bis du es änderst. Die Szene läuft einfach weiter.", "Counts from the next answer on and stays until you change it. The scene simply goes on."), Modifier.padding(top = Gap.xs, bottom = Gap.m), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    WhatILike(vm, vm.profile.filters.romance >= Filters.EXPLICIT, who) }

/** What somebody enjoys and what never happens: every scene keeps to it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhatILike(vm: AppViewModel, open: Boolean, who: Character? = null) {
    val c = who?.let { vm.character(it.id) }; val all = vm.profile.filters; val f = c?.love?.let { app.velthar.game.Grown.with(all, it) } ?: all
    // Pace, length, mood and words: for everybody, or for this one alone.
    fun way(n: Filters) { if (c?.love == null) vm.updateProfile { it.copy(filters = n) } else vm.loveWay(c.id, LoveWay(n.pace, n.length, n.mood, n.words, n.after, n.evening, n.voice)) }
    if (c != null) { ChoiceGroup(listOf(false to tr("Bei allen", "With everybody"), true to tr("Nur mit ${shortName(c)}", "Only with ${shortName(c)}")), c.love != null, { own -> vm.loveWay(c.id, if (own) c.love ?: LoveWay(all.pace, all.length, all.mood, all.words, all.after, all.evening, all.voice) else null) })
        Text(if (c.love != null) tr("Das alles bis „Und danach“ gilt jetzt nur für euch beide.", "All of this down to “And afterwards” now counts for the two of you only.") else tr("Gilt für alle, für die du nichts Eigenes eingestellt hast.", "Counts for everybody you have not set something of their own for."), Modifier.padding(bottom = Gap.m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
     val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val e = app.velthar.game.Embers; var own by remember { mutableStateOf("") }
    fun set(m: Map<String, Boolean>) = vm.updateProfile { it.copy(filters = it.filters.copy(likes = m)) }
    ReadyWays(vm, f) { w -> way(app.velthar.game.Grown.with(f, w)) }
    // Heard before it is chosen: changes with every tap on mood, length and who tells it.
    Surface(Modifier.fillMaxWidth().padding(vertical = Gap.s), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) { Column(Modifier.padding(Gap.m)) {
        Text(tr("So klingt es ungefähr", "Roughly what it sounds like"), Modifier.padding(bottom = Gap.xs), style = type.labelMedium, color = cs.primary)
        androidx.compose.animation.Crossfade(e.sample(f), label = "sample") { s -> Text(androidx.compose.ui.text.buildAnnotatedString { s.split('*').forEachIndexed { i, x -> if (i % 2 == 1) { pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = cs.onSurfaceVariant)); append(x); pop() } else append(x) } }, style = type.bodyLarge) } } }
    Text(tr("Tempo", "Pace"), style = type.titleSmall); ChoiceGroup(e.PACE_NAMES.mapIndexed { i, n -> i to n }, f.pace, { x -> way(f.copy(pace = x)) })
    Text(tr("Länge der Antworten im Chat", "Length of answers in a chat"), Modifier.padding(top = Gap.xs), style = type.titleSmall); ChoiceGroup(e.LENGTH_NAMES.mapIndexed { i, n -> i to n }, f.length, { x -> way(f.copy(length = x)) })
    Text(tr("Wie lange der Abend geht", "How long the evening goes on"), Modifier.padding(top = Gap.xs), style = type.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { e.EVENING_NAMES.forEachIndexed { i, n -> FilterChip(f.evening == i, { way(f.copy(evening = i)) }, label = { Text(n) }, shape = MaterialTheme.shapes.medium) } }
    Text(tr("Wer die Gesten erzählt", "Who tells the gestures"), Modifier.padding(top = Gap.xs), style = type.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { e.VOICE_NAMES.forEachIndexed { i, n -> FilterChip(f.voice == i, { way(f.copy(voice = i)) }, label = { Text(n, fontStyle = if (i == 0) null else androidx.compose.ui.text.font.FontStyle.Italic) }, shape = MaterialTheme.shapes.medium) } }
    if (open) { Text(tr("Wortwahl", "Choice of words"), Modifier.padding(top = Gap.xs), style = type.titleSmall); ChoiceGroup(e.WORD_NAMES.mapIndexed { i, n -> i to n }, f.words, { x -> way(f.copy(words = x)) }) }
    Text(tr("Stimmung", "Mood"), Modifier.padding(top = Gap.xs), style = type.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { e.MOOD_NAMES.forEachIndexed { i, n -> FilterChip(f.mood == i, { way(f.copy(mood = i)) }, label = { Text(n) }, shape = MaterialTheme.shapes.medium) } }
    Text(tr("Und danach", "And afterwards"), Modifier.padding(top = Gap.xs), style = type.titleSmall)
    Text(tr("Was dir guttut, wenn es vorbei ist. Jede Figur macht es auf ihre Art.", "What does you good when it is over. Everybody does it in their own way."), style = type.bodySmall, color = cs.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { e.AFTER_NAMES.forEachIndexed { i, n -> FilterChip(f.after == i, { way(f.copy(after = i)) }, label = { Text(n) }, shape = MaterialTheme.shapes.medium) } }
    Text(tr("Über dich", "About you"), Modifier.padding(top = Gap.m), style = type.titleSmall)
    Text(tr("Wie du bist und welche Wörter du dafür magst. Liebesszenen richten sich danach, sonst liest es keine Figur.", "How you are made and which words you like for it. Love scenes go by it; otherwise no companion reads it."), style = type.bodySmall, color = cs.onSurfaceVariant)
    var about by remember { mutableStateOf(f.about) }; val bad = e.aboutMe(about) == null
    OutlinedTextField(about, { x -> about = x.take(e.ABOUT_MOST); e.aboutMe(about)?.let { a -> vm.updateProfile { it.copy(filters = it.filters.copy(about = a)) } } }, Modifier.fillMaxWidth().padding(top = Gap.xs), minLines = 2, maxLines = 4, shape = MaterialTheme.shapes.large, isError = bad,
        placeholder = { Text(tr("Zum Beispiel: groß, breite Schultern, Narbe an der Hüfte. Kitzlig am Hals.", "For example: tall, broad shoulders, a scar on my hip. Ticklish at the neck.")) }, supportingText = if (bad) ({ Text(tr("Das wird nicht gespeichert: Hier sind alle erwachsen.", "This isn't saved: everybody here is an adult.")) }) else null)
    Spacer(Modifier.height(Gap.m))
    Text(tr("Was du magst, was nie", "What you like, what never"), style = type.titleSmall)
    Text(tr("Einmal tippen: gern. Zweimal: nie. Jede Szene hält sich daran.", "Tap once: gladly. Twice: never. Every scene keeps to it."), style = type.bodySmall, color = cs.onSurfaceVariant)
    TasteChips(f.likes) { set(e.tapped(f.likes, it)) }
    OutlinedTextField(own, { own = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text(if (open) tr("Eigenes", "Your own") else tr("Eigenes Tabu", "Your own limit")) })
    Row(Modifier.fillMaxWidth().padding(bottom = Gap.m), horizontalArrangement = Arrangement.End) {
        TextButton({ set(e.added(f.likes, own, false)); own = "" }, enabled = own.isNotBlank()) { Text(tr("Nie", "Never")) }
        if (open) TextButton({ set(e.added(f.likes, own, true)); own = "" }, enabled = own.isNotBlank()) { Text(tr("Gern", "Gladly")) } }
}

/** A whole evening in one tap: ready-made ones, and those the player put together. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadyWays(vm: AppViewModel, f: Filters, set: (LoveWay) -> Unit) { val e = app.velthar.game.Embers; val type = MaterialTheme.typography; val cs = MaterialTheme.colorScheme; val mine = vm.profile.filters.ways
    var naming by remember { mutableStateOf(false) }; var name by remember { mutableStateOf("") }; val ready = e.WAYS; val known = ready.any { e.isWay(f, it.second, false) } || mine.values.any { e.isWay(f, it, true) }
    fun keep(m: Map<String, LoveWay>) = vm.updateProfile { it.copy(filters = it.filters.copy(ways = m)) }
    Text(tr("Fertige Abende", "Ready-made evenings"), style = type.titleSmall)
    Text(tr("Ein Tipp stellt alles darunter ein, bis „Und danach“. Ändern kannst du es trotzdem.", "One tap sets everything below, down to “And afterwards”. You can still change it."), style = type.bodySmall, color = cs.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        mine.forEach { (n, w) -> InputChip(e.isWay(f, w, true), { set(w) }, label = { Text("★ $n") }, shape = MaterialTheme.shapes.medium, trailingIcon = { IconButton({ keep(mine - n) }, Modifier.size(32.dp)) { Icon(Icons.Default.Close, tr("$n vergessen", "Forget $n"), Modifier.size(16.dp)) } }) }
        ready.forEach { (n, w) -> FilterChip(e.isWay(f, w, false), { set(w.copy(words = f.words, voice = f.voice)) }, label = { Text(n) }, shape = MaterialTheme.shapes.medium) } }
    if (!known && e.wayOf(f) != LoveWay()) { if (!naming) TextButton({ naming = true }) { Text(tr("★ Diese Mischung merken", "★ Keep this mixture")) }
        else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(name, { name = it.take(28) }, Modifier.weight(1f), singleLine = true, shape = MaterialTheme.shapes.large, label = { Text(tr("Wie soll sie heißen?", "What shall it be called?")) })
            TextButton({ keep(e.keepWay(mine, name, e.wayOf(f))); name = ""; naming = false }, enabled = name.isNotBlank()) { Text(tr("Merken", "Keep")) } } }
    Spacer(Modifier.height(Gap.s)) }

/** Every taste as a chip, in groups; what the player wrote themselves comes last. */
@Composable
internal fun TasteChips(likes: Map<String, Boolean>, tap: (String) -> Unit) { val e = app.velthar.game.Embers; val cs = MaterialTheme.colorScheme; val names = e.WISHES.toMap()
    (e.groups() + (tr("Eigenes", "Your own") to likes.keys.filter { it !in names })).filter { it.second.isNotEmpty() }.forEach { (head, keys) ->
        Text(head, Modifier.padding(top = Gap.s).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = cs.primary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { keys.forEach { key -> val v = likes[key]
            FilterChip(v != null, { tap(key) }, label = { Text(when (v) { true -> "♥ "; false -> "✕ "; null -> "" } + (names[key] ?: key)) }, shape = MaterialTheme.shapes.medium,
                modifier = Modifier.semantics { stateDescription = when (v) { true -> tr("gern", "gladly"); false -> tr("nie", "never"); null -> tr("nichts gesagt", "nothing said") } },
                colors = if (v == false) FilterChipDefaults.filterChipColors(selectedContainerColor = cs.errorContainer, selectedLabelColor = cs.onErrorContainer) else FilterChipDefaults.filterChipColors()) } } }
    Spacer(Modifier.height(Gap.s)) }

/** Straight from the switch to a model that may do it: a key for OpenRouter, or the model for the phone. */
@Composable
private fun ExplicitSetup(vm: AppViewModel) {
    val uri = androidx.compose.ui.platform.LocalUriHandler.current; val type = MaterialTheme.typography; val or = vm.providerConfig("openrouter"); var key by remember { mutableStateOf(or.apiKey) }
    Surface(Modifier.fillMaxWidth().padding(bottom = Gap.m), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
        val s = vm.data.settings; var name by remember { mutableStateOf(vm.playerName.orEmpty()) }; var pin by remember { mutableStateOf("") }
        LaunchedEffect(Unit) { if (s.adultCode.isNotBlank() && !s.adultOk) vm.checkAdult(quiet = true) }
        Text(tr("Über den Velthar-Server", "On the Velthar server"), style = type.titleSmall)
        if (s.pinHash == null) { Text(tr("Zuerst ein Code für den Start der App, damit niemand anderes hineinkommt.", "First a code for opening the app, so that nobody else gets in."), style = type.bodySmall)
            OutlinedTextField(pin, { x -> pin = x.filter(Char::isDigit).take(8) }, Modifier.fillMaxWidth(), label = { Text(tr("Code, mindestens 4 Ziffern", "Code, at least 4 digits")) }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
            Button({ vm.setPin(pin); pin = "" }, Modifier.fillMaxWidth(), enabled = pin.length >= 4) { Text(tr("Code setzen", "Set the code")) }
        } else if (s.adultCode.isBlank()) { Text(tr("Der Betreiber gibt dich von Hand frei, nachdem er deinen Ausweis persönlich gesehen hat. Schick nie ein Foto davon.", "The owner approves you by hand after seeing your ID in person. Never send a photo of it."), style = type.bodySmall)
            OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(tr("Name, unter dem er dich kennt", "The name they know you by")) }, singleLine = true)
            Button({ vm.checkAdult(name.trim()) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank() && !vm.askingAdult) { Text(tr("Freigabe anfragen", "Ask for approval")) }
        } else { Text(s.adultCode, Modifier.fillMaxWidth(), style = type.headlineMedium, textAlign = TextAlign.Center); Text(tr("Angefragt. Zeig deinen Ausweis persönlich und nenn dabei diesen Code.", "Asked. Show your ID in person and give this code."), style = type.bodySmall)
            OutlinedButton({ vm.checkAdult() }, Modifier.fillMaxWidth(), enabled = !vm.askingAdult) { Text(tr("Schon freigegeben?", "Approved yet?")) } }
        HorizontalDivider(Modifier.padding(vertical = Gap.s))
        Text(tr("Über OpenRouter", "Through OpenRouter"), style = type.titleSmall)
        Text(tr("Schreibt besser. Kostet dort etwas Guthaben, meist weit unter einem Cent pro Nachricht. Dein OpenRouter-Modell wird auf Mistral Small gestellt.", "Writes better. Uses some credit there, usually far below a cent per message. Your OpenRouter model is set to Mistral Small."), style = type.bodySmall)
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text(tr("API-Schlüssel", "API key")) }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        Button({ vm.setProviderConfig("openrouter", or.copy(enabled = true, apiKey = key.trim(), model = Grown.SUGGESTED)) }, Modifier.fillMaxWidth(), enabled = key.isNotBlank()) { Text(tr("Mit Mistral verbinden", "Connect with Mistral")) }
        TextButton({ uri.openUri(app.velthar.ai.ProviderDefs.OPENROUTER.keyUrl) }) { Text(tr("Schlüssel holen ↗", "Get a key ↗")) }
        val small = app.velthar.ai.DeviceCheck.recommended(vm.deviceInfo)
        if (small != null) { HorizontalDivider(Modifier.padding(vertical = Gap.s)); Text(tr("Auf dem Handy", "On the phone"), style = type.titleSmall)
            Text(tr("Gratis, nichts verlässt das Gerät. Langsamer und einfacher geschrieben.", "Free, nothing leaves the device. Slower and more simply written."), style = type.bodySmall)
            val here = vm.installedModels.firstOrNull { Grown.allows("local", it) }
            OutlinedButton({ if (here != null) vm.selectLocalModel(here) else vm.requestDownload(small) }, Modifier.fillMaxWidth()) { Text(if (here != null) tr("Geladenes Modell nutzen", "Use the downloaded model") else tr("${small.label} laden (${small.sizeGb} GB)", "Download ${small.label} (${small.sizeGb} GB)"), textAlign = TextAlign.Center) } }
    } }
}

/** The question before everything else. No way round it: back leaves the app. */
@Composable
fun AgePopup(vm: AppViewModel) {
    if (!Grown.ask(vm.profile)) return
    val leave = androidx.activity.compose.LocalActivity.current; val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    var typed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }; val age = typed.toIntOrNull(); val fine = age != null && age in Grown.AGES
    fun say() { if (fine) vm.updateProfile { Grown.told(it, age!!) } }
    Surface(Modifier.fillMaxSize(), color = cs.surface) { BackHandler { leave?.finish() }
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(Gap.xl), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(shown("🎂"), fontSize = 64.sp)
            Text(tr("Wie alt bist du?", "How old are you?"), Modifier.padding(top = Gap.l), style = type.headlineMedium, textAlign = TextAlign.Center)
            Text(tr("Velthar richtet sich nach deinem Alter: wie die Leute mit dir reden, wie gefährlich die Abenteuer werden und welche Themen vorkommen.", "Velthar follows your age: how people talk to you, how dangerous the adventures get and which themes appear."), Modifier.widthIn(max = 480.dp).padding(top = Gap.m), style = type.bodyLarge, textAlign = TextAlign.Center)
            OutlinedTextField(typed, { t -> typed = t.filter { it in '0'..'9' }.take(3) }, Modifier.padding(vertical = Gap.xl).width(160.dp), textStyle = type.displaySmall.copy(textAlign = TextAlign.Center), singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                label = { Text(tr("Jahre", "Years")) }, isError = typed.length > 1 && !fine, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { say() }))
            Button({ say() }, Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 60.dp), enabled = fine) { Text(tr("Weiter", "Continue")) }
            Text(tr("Dein Alter bleibt auf diesem Handy.", "Your age stays on this phone."), Modifier.padding(top = Gap.l), style = type.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) } } }
