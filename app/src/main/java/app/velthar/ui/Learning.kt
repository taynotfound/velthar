package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.*
import app.velthar.game.Lessons
import app.velthar.game.Wardrobe

/*
 * Learning (the library's "Lernen" door): live lessons in a companion's chat after Vera F. Birkenbihl, language
 * adventures, the short quiz – and what all of it has taught so far. Below it the wardrobe, the other idea of
 * that round (CONCEPT.md 8b).
 */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnScreen(vm: AppViewModel, back: () -> Unit, go: (Screen) -> Unit) {
    val p = vm.profile
    val cs = MaterialTheme.colorScheme
    val running = p.lesson?.takeIf { vm.character(it.charId) != null }
    var topic by remember { mutableStateOf(running?.topic ?: "") }
    val teachers = remember(p.characters) { vm.lifeMates.filter { it.kindOf != Kind.PET && it.canDm } }
    var teacher by remember { mutableStateOf(running?.charId ?: teachers.firstOrNull()?.id) }
    val tones = Lessons.tones(p.filters)
    var tone by remember { mutableStateOf(running?.tone?.takeIf { it in tones } ?: Lessons.FRIENDLY) }
    var answers by remember { mutableStateOf(listOf<String>()) }
    val result = vm.quizResult
    val q = vm.quiz
    val skill = Lessons.skillFor(topic)
    Scaffolded(tr("Lernen", "Learn"), back) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            BusyBar(vm)
            // ---- the learning streak and what today still pays
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.secondaryContainer) {
                Column(Modifier.padding(14.dp)) {
                    val streak = vm.learnStreakNow
                    Text(if (streak > 0) tr("🔥 Lernserie: $streak ${if (streak == 1) "Tag" else "Tage"}", "🔥 Learning streak: $streak ${if (streak == 1) "day" else "days"}")
                        else tr("🔥 Lernserie: Fang heute an", "🔥 Learning streak: start today"), style = MaterialTheme.typography.titleMedium)
                    Text(if (vm.learnedToday) tr("Heute schon gelernt ✓ · ${p.learnWords} neue Wörter. Jedes neue Wort bringt ${Lessons.WORD_COINS} Münzen, die ersten ${Lessons.PAID_WORDS_A_DAY} am Tag.",
                            "Learned today ✓ · ${p.learnWords} new words. Every new word brings ${Lessons.WORD_COINS} coins, the first ${Lessons.PAID_WORDS_A_DAY} a day.")
                        else tr("Das Erste, was du heute lernst, bringt +${Lessons.dailyBonus(streak + 1)} Münzen Tagesbonus – jeden Tag in Folge etwas mehr. Dazu ${Lessons.WORD_COINS} Münzen pro neuem Wort.",
                            "The first thing you learn today brings a +${Lessons.dailyBonus(streak + 1)} coin daily bonus – a little more every day in a row. Plus ${Lessons.WORD_COINS} coins per new word."),
                        style = MaterialTheme.typography.bodySmall)
                }
            }

            if (q == null) {
                SectionTitle(tr("Was möchtest du lernen?", "What would you like to learn?"))
                OutlinedTextField(topic, { topic = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Thema oder Sprache", "Topic or language")) },
                    placeholder = { Text(tr("z. B. Italienisch, Kochen, Statik …", "e.g. Italian, cooking, statics …")) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Lessons.topics(p.filters).forEach { t ->
                        FilterChip(shape = MaterialTheme.shapes.medium, selected = topic == t.name, onClick = { topic = t.name }, label = { Text("${t.emoji} ${t.name}") })
                    }
                }

                // ---- live: in a companion's chat
                SectionTitle(tr("Lebendig lernen – im Chat", "Learn alive – in a chat"))
                Text(tr("Nach Vera F. Birkenbihl: kein Pauken, keine Vokabellisten. Dein Begleiter bringt es dir mitten im Gespräch bei, übersetzt Wort für Wort – und ersetzt nach und nach deutsche Wörter durch die, die du schon kannst.",
                    "After Vera F. Birkenbihl: no cramming, no word lists. Your companion teaches you in the middle of the conversation, translates word for word – and bit by bit swaps in the words you already know."),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                running?.let { l ->
                    val c = vm.character(l.charId)!!
                    Surface(Modifier.fillMaxWidth().padding(top = 8.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerHigh) {
                        Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            CharacterAvatar(c, 40.dp); Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Läuft: ${l.topic} mit ${shortName(c)}", "Running: ${l.topic} with ${shortName(c)}"), style = MaterialTheme.typography.titleSmall)
                                Text(Lessons.toneName(l.tone.takeIf { it in tones } ?: Lessons.FRIENDLY), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            TextButton({ vm.endLesson() }) { Text(tr("Beenden", "End")) }
                            FilledTonalButton({ go(Screen.Chat(c.id)) }) { Text(tr("Weiter", "Go on")) }
                        }
                    }
                }
                if (teachers.isEmpty()) Text(tr("Dafür brauchst du einen Begleiter, der dir schreibt. Tippe in deiner Stadt auf den Bauplatz.", "For this you need a companion who texts you. Tap the building lot in your town."),
                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
                else {
                    Text(tr("Wer bringt es dir bei?", "Who teaches you?"), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        teachers.forEach { c -> FilterChip(shape = MaterialTheme.shapes.medium, selected = teacher == c.id, onClick = { teacher = c.id }, label = { Text(shortName(c)) }) }
                    }
                    if (tones.size > 1) {
                        Text(tr("In welchem Ton?", "In which mood?"), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge)
                        Row { ChoiceGroup(tones.map { it to Lessons.toneName(it) }, tone, { tone = it }) }
                    }
                    if (tones.size < 3) Text(tr("Welche Töne es gibt, bestimmen deine Filter (System → Filter).", "Your filters decide which moods exist (System → Filters)."),
                        style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Button({ teacher?.let { id -> vm.startLesson(id, topic, tone); go(Screen.Chat(id)) } }, enabled = topic.isNotBlank() && teacher != null, shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp)) { Text(tr("Im Chat lernen", "Learn in the chat"), style = MaterialTheme.typography.titleMedium) }
                }
                if (Lessons.isLanguage(topic)) {
                    OutlinedButton({ go(Screen.Play(vm.startLanguageStory(topic.trim(), teacher))) }, enabled = vm.busy == null, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp)) {
                        Icon(Icons.Default.AutoStories, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Als Sprachabenteuer spielen", "Play as a language adventure"))
                    }
                    Text(tr("Eine Story an einem Ort, an dem alle ${topic.trim()} sprechen. Dein Lehrer kommt mit.", "A story in a place where everyone speaks ${topic.trim()}. Your teacher comes along."),
                        style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }

                // ---- the short quiz
                SectionTitle(tr("Kurzes Quiz", "Short quiz"))
                Text(tr("Fünf Fragen zum Thema. Jede richtige Antwort bringt 6 Münzen; 4 von 5 richtig = +1 Stufe in „${label(skill)}“.", "Five questions on the topic. Every right answer brings 6 coins; 4 of 5 right = +1 level in \"${label(skill)}\"."),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                OutlinedButton({ answers = List(5) { "" }; vm.startQuiz(topic.trim().ifBlank { label(skill) }, skill) }, enabled = vm.busy == null, shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) { Text(tr("Quiz starten", "Start quiz")) }
                result?.let { Text(tr("Ergebnis: $it/5 richtig (+${it * 6} Münzen)", "Result: $it/5 correct (+${it * 6} coins)"), Modifier.padding(top = 12.dp), fontWeight = FontWeight.SemiBold) }

                // ---- what has stuck so far
                SectionTitle(tr("Gelernt", "Learned"))
                if (p.vocab.isEmpty() && p.memory.isEmpty()) Text(tr("Noch nichts. Was du in lebendigen Lerneinheiten und Sprachabenteuern lernst, sammelt sich hier.", "Nothing yet. What you learn in live lessons and language adventures gathers here."),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                app.velthar.game.Course.offered().forEach { l -> app.velthar.game.Course.tally(p, l.code).takeIf { it.first > 0 }?.let { (met, solid) ->
                    Text(tr("${l.flag} ${l.name} · $met Sätze, $solid sitzen", "${l.flag} ${l.name} · $met sentences, $solid sit firmly"), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall)
                } }
                p.vocab.groupBy { it.topic }.forEach { (t, words) ->
                    Text("$t · ${words.size}", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall)
                    Text(words.takeLast(12).asReversed().joinToString(" · ") { "${it.word} – ${it.meaning}" }, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Spacer(Modifier.height(24.dp))
            } else {
                SectionTitle(q.topic)
                if (answers.size != q.items.size) answers = List(q.items.size) { "" }
                q.items.forEachIndexed { i, item ->
                    Text("${i + 1}. ${item.first}", Modifier.padding(top = 8.dp))
                    OutlinedTextField(answers[i], { v -> answers = answers.toMutableList().also { it[i] = v } }, Modifier.fillMaxWidth(), singleLine = true)
                    if (result != null) Text(tr("Lösung: ${item.second}", "Answer: ${item.second}"), style = MaterialTheme.typography.labelSmall, color = cs.secondary)
                }
                if (result == null) Button({ vm.finishQuiz(q.topic.substringBefore(':'), answers) }, modifier = Modifier.padding(top = 12.dp), shapes = ButtonDefaults.shapes()) { Text(tr("Abgeben", "Submit")) }
                else {
                    Text(tr("Ergebnis: $result/${q.items.size}", "Result: $result/${q.items.size}"), fontWeight = FontWeight.SemiBold)
                    TextButton({ vm.quiz = null }) { Text(tr("Zurück zum Lernen", "Back to learning")) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------- wardrobe

/** A character's wardrobe: describe an outfit, keep it, put it on – and have it painted for coins. */
@Composable
fun WardrobeSheet(vm: AppViewModel, charId: String) {
    val c = vm.character(charId) ?: return
    val cs = MaterialTheme.colorScheme
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var big by remember { mutableStateOf<Outfit?>(null) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("👗 Kleiderschrank: ${shortName(c)}", "👗 Wardrobe: ${shortName(c)}"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            Icon(Icons.Default.Toll, tr("Münzen", "Coins"), Modifier.size(18.dp), tint = cs.primary); Spacer(Modifier.width(4.dp)); Text("${vm.profile.coins}", style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("Beschreibe ein Outfit, und es hängt im Schrank. Anziehen kostet nichts. Ein Bild davon kostet Münzen: je mehr Worte und je freizügiger, desto mehr.",
            "Describe an outfit and it hangs in the wardrobe. Putting it on is free. A picture of it costs coins: the more words and the more revealing, the more."),
            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        ImageJobBar(vm)
        if (c.outfit.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Trägt gerade: ", "Wearing now: ") + c.outfit, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            if (c.wardrobe.none { it.text.equals(c.outfit.trim(), true) }) TextButton({ vm.addOutfit(charId, c.outfit) }) { Text(tr("Einlagern", "Store")) }
        }
        if (!c.isPlayer && c.kindOf == app.velthar.data.Kind.HUMAN) { app.velthar.game.Closet.line(c)?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = cs.primary) }; OwnTaste(c.ownTaste) { vm.setOwnTaste(charId, it) } }
        var trying by remember { mutableStateOf(false) }
        if (c.kindOf != app.velthar.data.Kind.PET) Button({ trying = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Default.Checkroom, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Zusammenstellen und anprobieren", "Put together and try on")) }
        if (trying) FittingDialog(vm, c) { trying = false }
        OutlinedTextField(text, { text = it.take(200) }, Modifier.fillMaxWidth(), minLines = 2, label = { Text(tr("Outfit beschreiben", "Describe an outfit")) },
            placeholder = { Text(tr("z. B. dunkelgrüner Samtmantel, hohe Stiefel, silberne Brosche", "e.g. dark green velvet coat, high boots, silver brooch")) })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (text.isBlank()) "" else tr("Ein Bild davon: ${Wardrobe.cost(text)} Münzen", "A picture of it: ${Wardrobe.cost(text)} coins"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            Button({ vm.addOutfit(charId, text); text = "" }, enabled = text.trim().length >= 3) { Text(tr("In den Schrank", "Into the wardrobe")) }
        }
        if (c.wardrobe.isEmpty()) Text(tr("Noch hängt hier nichts.", "Nothing hangs here yet."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        c.wardrobe.asReversed().forEach { o ->
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant)) {
                Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        rememberStoredImage(o.image, 256)?.let {
                            Image(it, tr("Bild des Outfits", "Picture of the outfit"), Modifier.size(72.dp).clip(MaterialTheme.shapes.medium).clickable { big = o }, contentScale = ContentScale.Crop)
                            Spacer(Modifier.width(Gap.m))
                        }
                        Column(Modifier.weight(1f)) { Text(o.text, style = MaterialTheme.typography.bodyMedium); if (!c.isPlayer && c.kindOf == app.velthar.data.Kind.HUMAN) app.velthar.game.Closet.taste(c, o.text).let { t -> Text(shown(t.emoji) + " " + t.title, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) } }
                        IconButton({ vm.removeOutfit(charId, o.id) }) { Icon(Icons.Default.Delete, tr("Aus dem Schrank nehmen", "Take out of the wardrobe")) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                        if (c.outfit == o.text) Text(tr("wird gerade getragen ✓", "being worn ✓"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                        else { FilledTonalButton({ vm.wearOutfit(charId, o.id) }) { Text(tr("Anziehen", "Put on")) }; Spacer(Modifier.weight(1f)) }
                        val cost = Wardrobe.cost(o.text)
                        OutlinedButton({ vm.paintOutfit(charId, o.id) }, enabled = vm.imageJob == null && vm.profile.coins >= cost) {
                            Icon(Icons.Default.Brush, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                            Text((if (o.image == null) tr("Bild", "Picture") else tr("Neu malen", "Repaint")) + " · $cost"); Spacer(Modifier.width(2.dp))
                            Icon(Icons.Default.Toll, tr("Münzen", "Coins"), Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
    big?.let { o -> o.image?.let { FullscreenImage(it, o.text) { big = null } } }
}
