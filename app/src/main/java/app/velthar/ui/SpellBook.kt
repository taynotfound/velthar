package app.velthar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Checks
import app.velthar.game.Paws
import app.velthar.game.Spells

private val speech get() = if (Lang.en) "en-US" else "de-DE"

/** What this companion can teach you, asked for in their chat. */
@Composable
internal fun LearnSpellSheet(vm: AppViewModel, c: Character, close: () -> Unit) = ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { LearnSpells(vm, c, close) }

@Composable
internal fun LearnSpells(vm: AppViewModel, c: Character, close: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val list = remember(c.id, c.tagline) { Spells.taughtBy(c) }; val busy = vm.isWaiting(c.id)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        Text(tr("Zauber von ${shortName(c)}", "Magic from ${shortName(c)}"), style = type.headlineSmall)
        Text(tr("${shortName(c)} zeigt dir den Spruch im Gespräch. Sobald du ihn selbst gesagt oder geschrieben hast, wirkt er in jedem Abenteuer.", "${shortName(c)} shows you the words as you talk. Once you have said or written them yourself, they work in every adventure."), style = type.bodyMedium, color = cs.onSurfaceVariant)
        list.forEach { s -> val mine = vm.profile.spells.any { it.id == s.id }; val near = c.affection >= s.needs
            SpellCard(s, faded = !near && !mine) {
                when { mine -> Text(tr("Kannst du", "Learned"), style = type.labelLarge, color = cs.primary)
                    vm.profile.practice.let { it?.charId == c.id && it.spell == s.id } -> Text(tr("Übt ihr gerade", "Practising now"), style = type.labelLarge, color = cs.secondary)
                    !near -> Text(tr("ab Zuneigung ${s.needs}\n(jetzt ${c.affection})", "from affection ${s.needs}\n(now ${c.affection})"), style = type.labelMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.End)
                    else -> FilledTonalButton({ vm.learnSpell(c.id, s.id); close() }, enabled = !busy) { Text(tr("Zeig ihn mir", "Show me")) } } } }
    }
}

@Composable
private fun SpellCard(s: Spells.Spell, faded: Boolean = false, under: @Composable ColumnScope.() -> Unit = {}, end: @Composable () -> Unit) = Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Row(Modifier.padding(Gap.m), verticalAlignment = Alignment.CenterVertically) {
        Text(shown(s.emoji), Modifier.width(44.dp).alpha(if (faded) 0.45f else 1f), fontSize = 28.sp)
        Column(Modifier.weight(1f).padding(end = Gap.s)) { Text(s.name, style = MaterialTheme.typography.titleMedium); Text(s.does, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); under() }
        end() } }

/** While a companion teaches you a spell: its words, once they have been said, and the way to say them. */
@Composable
internal fun PracticeBar(vm: AppViewModel, c: Character, chat: PrivateChat) {
    val p = vm.profile.practice?.takeIf { it.charId == c.id } ?: return; val s = Spells.of(p.spell) ?: return; val cs = MaterialTheme.colorScheme
    val since = chat.messages.filter { it.role == "assistant" && it.time >= p.at }; val out = since.size >= 2 || since.any { Spells.says(it.text, s) }; val busy = vm.isWaiting(c.id)
    val listen = rememberListener(speech, s.words, { vm.celebrate("🎙️", tr("Dein Handy hört gerade nicht zu. Schreib den Spruch einfach.", "Your phone can't listen right now. Just write the words.")) }) { all ->
        val best = all.maxBy { Spells.heard(it, s) }; vm.sendToCompanion(c.id, if (Spells.says(best, s)) "„${s.words}!“" else best) }
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), shape = RoundedCornerShape(18.dp), color = cs.secondaryContainer) {
        Row(Modifier.padding(start = Gap.m, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(shown(s.emoji), fontSize = 24.sp)
            Column(Modifier.weight(1f).padding(horizontal = Gap.m)) {
                Text(if (out) "„${s.words}“" else s.name, style = if (out) StoryText.copy(fontSize = 17.sp, lineHeight = 23.sp) else MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer)
                Text(if (out) tr("Sag oder schreib es, dann gehört es dir.", "Say it or write it, and it is yours.") else tr("${shortName(c)} verrät dir gleich den Spruch.", "${shortName(c)} is about to tell you the words."), style = MaterialTheme.typography.labelMedium, color = cs.onSecondaryContainer.copy(alpha = 0.8f)) }
            if (out) FilledIconButton(listen, enabled = !busy) { Icon(Icons.Default.Mic, tr("Spruch sprechen", "Say the words")) }
            IconButton({ vm.stopPractice() }) { Icon(Icons.Default.Close, tr("Später weiter", "Leave it for now"), tint = cs.onSecondaryContainer) }
        } }
}

/** The spell book in an adventure: what you can cast, at what odds, and who among your people knows the rest. [act] gets the words and the roll. */
@Composable
internal fun CastSheet(vm: AppViewModel, st: Story, enabled: Boolean, close: () -> Unit, act: (String, Checks.Check?) -> Unit) = ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { SpellBook(vm, st, enabled, null, act) }

@Composable
internal fun SpellBook(vm: AppViewModel, st: Story, enabled: Boolean, first: String? = null, act: (String, Checks.Check?) -> Unit) {
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val dice = vm.data.settings.dice && st.learn.isBlank(); val known = vm.profile.spells.mapNotNull { k -> Spells.of(k.id)?.let { it to k } }
    var open by rememberSaveable { mutableStateOf(first) }; var aim by rememberSaveable { mutableStateOf("") }
    fun cast(s: Spells.Spell, aloud: Boolean) { val a = aim.trim(); act("„${s.words}!“" + if (a.isEmpty()) "" else " *" + tr("Mein Ziel: ", "My aim: ") + a + "*", if (dice) Spells.check(s, st.messages, aloud) else null) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Gap.page).padding(bottom = Gap.xl), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        PawsList(vm, st, enabled, dice, act)
        Row(verticalAlignment = Alignment.Bottom) { Text(tr("Zauberbuch", "Spell book"), Modifier.weight(1f), style = type.headlineSmall); Text(tr("${known.size} von ${Spells.ALL.size}", "${known.size} of ${Spells.ALL.size}"), style = type.labelLarge, color = cs.onSurfaceVariant) }
        if (known.isEmpty()) Text(tr("Noch ist es leer. Zauber lernst du im Gespräch: Öffne den Chat mit jemandem und tippe oben rechts auf „Zauber lernen“.", "Still empty. You learn magic by talking: open a chat with somebody and tap \"Learn magic\" at the top right."), style = type.bodyMedium, color = cs.onSurfaceVariant)
        known.forEach { (s, k) -> val on = open == s.id
            if (!on) Surface(onClick = { open = s.id; aim = "" }, shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) { SpellCard(s, under = { if (dice) Odds(Spells.check(s, st.messages), vm.profile.skills, Modifier.padding(top = 4.dp)) }) {} }
            else Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = cs.surfaceContainerHighest, border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.6f))) {
                Column(Modifier.padding(Gap.l), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                    Text(shown(s.emoji), fontSize = 40.sp); Text(s.name, style = type.titleLarge); Text("„${s.words}“", style = StoryText.copy(fontSize = 21.sp, lineHeight = 28.sp), color = cs.primary, textAlign = TextAlign.Center)
                    Text(s.does + tr(" Gelernt von ${k.by}.", " Learned from ${k.by}."), style = type.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                    if (dice) Odds(Spells.check(s, st.messages), vm.profile.skills)
                    if (dice && Spells.tired(s, st.messages)) Text(tr("Der Spruch ist noch warm vom letzten Mal: schwerer als sonst.", "The words are still warm from last time: harder than usual."), style = type.labelMedium, color = cs.error, textAlign = TextAlign.Center)
                    if (vm.profile.filters.freeText) OutlinedTextField(aim, { aim = it.replace("*", "").take(160) }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Worauf? (frei lassen geht auch)", "On what? (may stay empty)")) }, maxLines = 3, shape = RoundedCornerShape(16.dp))
                    val listen = rememberListener(speech, s.words, { vm.celebrate("🎙️", tr("Dein Handy hört gerade nicht zu. Tippe auf „Wirken“.", "Your phone can't listen right now. Tap \"Cast\".")) }) { all -> val best = all.maxOf { Spells.heard(it, s) }
                        if (best >= Spells.SAID) cast(s, best >= Spells.CLEAN) else vm.celebrate("💨", tr("Das war nicht ganz der Spruch. Nichts passiert, versuch es noch mal.", "Those weren't quite the words. Nothing happens, try again.")) }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                        Button(listen, Modifier.weight(1f).heightIn(min = 52.dp), enabled = enabled, contentPadding = PaddingValues(horizontal = 12.dp)) { Icon(Icons.Default.Mic, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Sprechen", "Say it")) }
                        FilledTonalButton({ cast(s, false) }, Modifier.weight(1f).heightIn(min = 52.dp), enabled = enabled, contentPadding = PaddingValues(horizontal = 12.dp)) { Icon(Icons.Default.AutoFixHigh, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Wirken", "Cast")) } }
                    if (dice) Text(tr("Laut und fehlerfrei gesprochen gelingt er leichter.", "Said aloud without a slip it works more easily."), style = type.labelMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                } }
        }
        val rest = Spells.ALL.filter { s -> known.none { it.first == s } }; val people = remember(vm.profile.characters) { vm.profile.characters.filter { it.canDm }.map { it to Spells.taughtBy(it) } }
        if (rest.isNotEmpty()) { Text(tr("Noch zu lernen", "Still to learn"), Modifier.padding(top = Gap.s), style = type.titleMedium)
            rest.forEach { s -> val who = people.filter { s in it.second }.sortedByDescending { it.first.affection }.take(2).joinToString(tr(" oder ", " or ")) { shortName(it.first) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(shown(s.emoji), Modifier.width(40.dp).alpha(0.5f), fontSize = 22.sp)
                    Column(Modifier.weight(1f)) { Text(s.name, style = type.bodyLarge); Text(if (who.isEmpty()) tr("Von deinen Leuten kennt ihn noch niemand.", "None of your people know it yet.") else tr("Frag $who.", "Ask $who."), style = type.bodySmall, color = cs.onSurfaceVariant) } } } }
    }
}

/** The animals of the party and what each can do. One tap on a talent, a word about the aim if you like, and off it goes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PawsList(vm: AppViewModel, st: Story, enabled: Boolean, dice: Boolean, act: (String, Checks.Check?) -> Unit) {
    val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val all = Paws.along(st.companionIds.mapNotNull(vm::character)); if (all.isEmpty()) return
    var chosen by rememberSaveable { mutableStateOf(pawsAtOnce) }; var aim by rememberSaveable { mutableStateOf("") }
    Text(tr("Tierische Helfer", "Helping paws"), style = type.headlineSmall)
    all.forEach { (c, p) -> val name = p.name.ifBlank { p.species }; val lends = Paws.lends(c); val tired = Paws.tired(p, st.messages); val mine = Paws.talents(p.species).firstOrNull { chosen == c.id + it.name }
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = if (mine != null) cs.surfaceContainerHighest else cs.surfaceContainerHigh, border = if (mine != null) BorderStroke(1.dp, cs.primary.copy(alpha = 0.6f)) else null) {
            Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(shown(Paws.emoji(p)), Modifier.width(48.dp).alpha(if (lends) 1f else 0.45f), fontSize = 32.sp)
                    Column(Modifier.weight(1f)) { Text(name, style = type.titleMedium)
                        Text(when { !lends -> tr("${shortName(c)} leiht dir gerade kein Tier. Vertragt euch erst.", "${shortName(c)} won't lend you an animal right now. Make up first."); tired -> tr("Hechelt noch vom letzten Mal: schwerer als sonst.", "Still out of breath from last time: harder than usual."); else -> tr("${p.species.ifBlank { "Tier" }} · gehört zu ${shortName(c)}", "${p.species.ifBlank { "Animal" }} · belongs to ${shortName(c)}") }, style = type.bodySmall, color = if (lends && tired) cs.error else cs.onSurfaceVariant) } }
                if (lends) FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { Paws.talents(p.species).forEach { t -> val key = c.id + t.name; FilterChip(chosen == key, { chosen = if (chosen == key) null else key; aim = "" }, { Text(t.label) }, leadingIcon = { Text(shown(t.emoji), fontSize = 16.sp) }) } }
                if (lends && mine != null) { if (dice) Odds(Paws.check(p, mine, st.messages), vm.profile.skills)
                    if (vm.profile.filters.freeText) OutlinedTextField(aim, { aim = it.replace("*", "").take(160) }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Wohin oder zu wem? (frei lassen geht auch)", "Where or to whom? (may stay empty)")) }, maxLines = 3, shape = RoundedCornerShape(16.dp))
                    Button({ act(Paws.words(p, mine, aim), if (dice) Paws.check(p, mine, st.messages) else null) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled) { Text(tr("Los, $name!", "Go, $name!"), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } }
            } } }
    Spacer(Modifier.height(Gap.s))
}
/** Only for pictures: the talent that is chosen from the start. */
internal var pawsAtOnce: String? = null
