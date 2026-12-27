package app.velthar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.Dish
import app.velthar.data.Kitchen
import app.velthar.data.LifeBook
import app.velthar.data.localDay
import app.velthar.data.tr
import app.velthar.game.Allergen
import app.velthar.game.Food
import app.velthar.game.Kitchens
import app.velthar.game.LifeBooks

/** The kitchen in the life book: what may be eaten, what is there, what could be cooked with it, and what to buy. */
@Composable
fun KitchenScreen(vm: AppViewModel, back: () -> Unit, today: Long = localDay()) {
    val book = vm.profile.lifeBook; val keeper = book?.let { vm.character(it.keeper) }; var change by remember { mutableStateOf(false) }; var open by remember { mutableStateOf<Dish?>(null) }
    Scaffolded(tr("Küche", "Kitchen"), back, actions = { if (book?.kitchen != null) IconButton({ change = !change }) { Icon(Icons.Default.Tune, tr("Was ich nicht esse", "What I don't eat")) } }, titleIcon = keeper?.let { k -> { CharacterAvatar(k, 38.dp) } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gap.l).padding(bottom = Gap.xxl)) {
            if (book == null) Text(tr("Die Küche steckt im Lebensbuch. Such dir dort zuerst aus, wer es führt.", "The kitchen is part of the life book. First choose there who keeps it."), Modifier.padding(Gap.s), style = StoryText)
            else if (book.kitchen == null || change) Rules(book.kitchen ?: Kitchen()) { k -> vm.inKitchen { it.copy(avoid = k.avoid, also = k.also, diet = k.diet) }; change = false }
            else Cooking(vm, book, today) { open = it }
        }
    }
    LaunchedEffect(vm.freshDish) { val id = vm.freshDish ?: return@LaunchedEffect; open = vm.profile.lifeBook?.kitchen?.own?.firstOrNull { it.id == id }; vm.freshDish = null }
    if (book != null) open?.let { DishDialog(vm, book, it, today) { open = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Rules(was: Kitchen, onDone: (Kitchen) -> Unit) {
    val cs = MaterialTheme.colorScheme; var k by remember { mutableStateOf(was) }
    Text(tr("Was darf nicht auf den Teller?", "What must not be on your plate?"), Modifier.padding(top = Gap.s), style = MaterialTheme.typography.headlineSmallEmphasized)
    SectionTitle(tr("Allergien und Unverträglichkeiten", "Allergies and intolerances"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Allergen.entries.forEach { a -> FilterChip(a.name in k.avoid, { k = k.copy(avoid = if (a.name in k.avoid) k.avoid - a.name else k.avoid + a.name) }, { Text(a.label) }) } }
    SectionTitle(tr("Ernährung", "Diet"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Kitchens.Diet.entries.forEach { d -> FilterChip(Kitchens.Diet.of(k.diet) == d, { k = k.copy(diet = d.name) }, { Text(d.label) }) } }
    OutlinedTextField(k.also, { k = k.copy(also = it.take(200)) }, Modifier.fillMaxWidth().padding(top = Gap.m), label = { Text(tr("Und sonst nicht, mit Komma getrennt", "Anything else, separated by commas")) }, placeholder = { Text(tr("Pilze, Paprika", "mushrooms, peppers")) })
    Kitchens.unknown(k).takeIf { it.isNotEmpty() }?.let { Text(tr("⚠️ Das kennt die Küche nicht und kann nicht darauf achten: ", "⚠️ The kitchen doesn't know this and can't watch out for it: ") + it.joinToString(), Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.bodySmall, color = cs.error) }
    Text(tr("Bei Allergien gilt immer die Zutatenliste auf der Packung: Rezepte, auch erdachte, ersetzen sie nicht. Diese Angaben bleiben auf deinem Handy; die KI bekommt nur eine Liste erlaubter Zutaten.", "With allergies the ingredients on the packet always count: recipes, invented ones too, don't replace them. This stays on your phone; the AI only gets a list of allowed ingredients."), Modifier.padding(vertical = Gap.m), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
    Button({ onDone(k) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Passt so", "That's it")) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Cooking(vm: AppViewModel, book: LifeBook, today: Long, onOpen: (Dish) -> Unit) {
    val cs = MaterialTheme.colorScheme; val k = book.kitchen!!; val home = remember(book, today) { Kitchens.pantry(book, today) }; val ideas = remember(book, today, app.velthar.data.Lang.en) { Kitchens.ideas(book, today) }; var add by remember { mutableStateOf(false) }; var want by remember { mutableStateOf("") }
    SectionTitle(tr("Heute auf dem Herd", "On the stove today"))
    if (ideas.isEmpty()) Text(tr("Mit diesen Regeln kenne ich kein fertiges Gericht. Lass dir eins ausdenken.", "I know no ready dish for these rules. Have one thought up."), color = cs.onSurfaceVariant)
    ideas.forEach { d -> val lack = Kitchens.lacking(d, book, today)
        Surface(onClick = { onOpen(d) }, modifier = Modifier.fillMaxWidth().padding(bottom = Gap.s), shape = MaterialTheme.shapes.large, color = if (lack.isEmpty()) cs.secondaryContainer else cs.surfaceContainerLow, border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)) {
            Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(d.name, style = MaterialTheme.typography.titleMedium)
                Text(if (lack.isEmpty()) tr("Alles da!", "Everything is there!") else tr("Fehlt: ", "Missing: ") + lack.joinToString { it.name }, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }; Text("${d.minutes} min", style = MaterialTheme.typography.labelLarge) }
        }
    }
    OutlinedButton({ vm.thinkOfDish() }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !vm.lifeBookBusy) { if (vm.lifeBookBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(vm.character(book.keeper)?.let { tr("${shortName(it)} denkt sich was aus", "${shortName(it)} thinks of something") } ?: tr("Etwas ausdenken", "Think of something")) }
    vm.lifeBookSays?.let { Text(it, Modifier.padding(top = Gap.xs), style = MaterialTheme.typography.bodySmall, color = cs.secondary) }

    SectionTitle(tr("Ist wohl noch da", "Probably still there"))
    Text(if (home.isEmpty()) tr("Fotografierte Kassenbons füllen das Regal von selbst. Oder du fügst etwas hinzu.", "Photographed receipts fill the shelf by themselves. Or add something.") else tr("Aus deinen Bons. Tippe an, was aufgebraucht ist.", "From your receipts. Tap what is used up."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
        home.forEach { f -> InputChip(true, { vm.atHome(f.id, false) }, { Text(f.name) }, trailingIcon = { Icon(Icons.Default.Close, tr("aufgebraucht", "used up"), Modifier.size(16.dp)) }) }
        AssistChip({ add = true }, { Text(tr("Hinzufügen", "Add")) }, leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(18.dp)) })
    }

    SectionTitle(tr("Einkaufszettel", "Shopping list"))
    k.list.forEach { w -> val p = if (w.done || w.food.isEmpty()) emptyList() else Kitchens.prices(book, w.food, today).take(2)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.bought(w) }, verticalAlignment = Alignment.CenterVertically) { Checkbox(w.done, { vm.bought(w) })
            Column(Modifier.weight(1f)) { Text(w.what, style = MaterialTheme.typography.bodyLarge, textDecoration = if (w.done) TextDecoration.LineThrough else null)
                if (p.isNotEmpty()) Text(tr("zuletzt ", "last ") + p.joinToString(" · ") { LifeBooks.money(it.cents) + " " + it.shop }, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) } }
    }
    fun put() { vm.want(want); want = "" }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(want, { want = it.take(60) }, Modifier.weight(1f), placeholder = { Text(tr("Was fehlt noch?", "What else is missing?")) }, singleLine = true, keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { put() })); IconButton({ put() }, enabled = want.isNotBlank()) { Icon(Icons.Default.Add, tr("Auf den Zettel", "Onto the list")) } }
    if (k.list.any { it.done }) TextButton({ vm.clearBought() }) { Text(tr("Erledigtes wegräumen", "Clear what's done")) }
    Text(tr("Die Preise stammen aus deinen eigenen Bons. Packungen können verschieden groß sein.", "The prices come from your own receipts. Packets may differ in size."), Modifier.padding(top = Gap.s), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    if (add) AlertDialog({ add = false }, title = { Text(tr("Was ist da?", "What is there?")) }, confirmButton = { TextButton({ add = false }) { Text(tr("Fertig", "Done")) } }, text = {
        FlowRow(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Food.ALL.filter { !it.staple && Kitchens.allowed(it, k) }.sortedBy { it.name }.forEach { f -> val on = f in home; FilterChip(on, { vm.atHome(f.id, !on) }, { Text(f.name) }) } } })
}

@Composable
private fun DishDialog(vm: AppViewModel, book: LifeBook, d: Dish, today: Long, close: () -> Unit) {
    val lack = Kitchens.lacking(d, book, today); val cs = MaterialTheme.colorScheme; val strict = book.kitchen?.let { it.avoid.isNotEmpty() || it.also.isNotBlank() } == true
    AlertDialog(close, title = { Text(d.name) }, text = {
        Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Gap.xs)) {
            Text(tr("Für 2 Portionen, etwa ${d.minutes} Minuten", "Serves 2, about ${d.minutes} minutes"), style = MaterialTheme.typography.labelLarge, color = cs.primary)
            Kitchens.needs(d).forEach { (f, n) -> Text((if (f in lack) "○ " else "● ") + listOf(n, f.name).filter { it.isNotBlank() }.joinToString(" "), color = if (f in lack) cs.onSurfaceVariant else cs.onSurface, style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(Gap.xs))
            d.steps.forEachIndexed { i, s -> Text("${i + 1}. $s", style = MaterialTheme.typography.bodyLarge) }
            if (strict) Text(tr("⚠️ Bitte die Zutatenlisten auf den Packungen lesen, auch wegen Spuren.", "⚠️ Please read the ingredients on the packets, also for traces."), style = MaterialTheme.typography.bodySmall, color = cs.error)
            if (lack.isNotEmpty()) OutlinedButton({ lack.forEach { vm.want(it.name, it.id) }; close() }, Modifier.fillMaxWidth()) { Text(tr("Fehlendes auf den Zettel", "Put what's missing on the list")) }
        }
    }, confirmButton = { TextButton({ vm.cooked(d); close() }) { Text(tr("Gekocht!", "Cooked it!")) } }, dismissButton = { TextButton(close) { Text(tr("Schließen", "Close")) } })
}
