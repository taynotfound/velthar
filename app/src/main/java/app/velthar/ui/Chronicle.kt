package app.velthar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.Screen
import app.velthar.data.Character
import app.velthar.data.items
import app.velthar.data.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Entry(val emoji: String, val title: String, val detail: String? = null, val accent: Boolean = false)

/** Everything you two have been through, gathered from what the app already remembers. */
private fun chronicleOf(vm: AppViewModel, c: Character): List<Pair<String, List<Entry>>> {
    val p = vm.profile
    val first = c.name.substringBefore(' ')
    val fmt = SimpleDateFormat("d. MMMM yyyy", if (app.velthar.data.Lang.en) Locale.ENGLISH else Locale.GERMAN)
    val chat = vm.chatFor(c.id)
    val met = chat.messages.firstOrNull()?.time
    val sections = mutableListOf<Pair<String, List<Entry>>>()
    sections += tr("Anfang", "Beginning") to listOfNotNull(
        met?.let { Entry("🤝", tr("Kennengelernt", "First met"), fmt.format(Date(it))) },
        chat.messages.count { it.role == "user" }.let { n -> Entry("💬", if (n == 1) tr("1 Nachricht von dir", "1 message from you") else tr("$n Nachrichten von dir", "$n messages from you")) },
    )
    if (c.milestones.isNotEmpty()) sections += tr("Meilensteine", "Milestones") to c.milestones.map { m ->
        val secret = m.startsWith("Geheimnis", true) || m.startsWith("Secret", true)
        Entry(if (secret) "🔓" else "✦", m, accent = secret)
    }
    val fromThem = p.itemNotes.filter { (_, note) -> note.contains(first, true) }.filterKeys { it in p.bag }
    val fromYou = c.itemNotes.filter { (_, note) -> note.startsWith("von dir") || note.startsWith("from you") }.filterKeys { it in c.items }
    if (fromThem.isNotEmpty() || fromYou.isNotEmpty()) sections += tr("Geschenke & Tausch", "Gifts & trades") to
        fromThem.map { (item, note) -> Entry(itemEmoji(item), item, note) } + fromYou.map { (item, note) -> Entry(itemEmoji(item), item, tr("$first hat es noch – $note", "$first still has it – $note")) }
    val adventures = p.stories.filter { c.id in it.companionIds && it.messages.isNotEmpty() }.sortedBy { it.lastPlayed }
    if (adventures.isNotEmpty()) sections += tr("Gemeinsame Abenteuer", "Adventures together") to adventures.map { s ->
        Entry("📖", s.title, listOfNotNull(s.state.conflict.takeIf { it.isNotBlank() }, tr("Akt ${s.state.act}", "Act ${s.state.act}"), s.state.location.takeIf { it.isNotBlank() }).joinToString(" · "))
    }
    if (c.lifeLog.isNotEmpty()) sections += tr("Eigenleben – während du weg warst", "Their own life – while you were away") to c.lifeLog.reversed().map { e ->
        Entry(e.place.substringBefore(' '), e.text, listOfNotNull(fmt.format(Date(e.time)),
            e.with.takeIf { it.isNotEmpty() }?.joinToString(", ", tr("mit ", "with ")) { it.substringBefore(' ') },
            e.by.takeIf { it.isNotBlank() && !it.equals(first, true) }?.let { tr("erzählt von $it", "told by $it") }).joinToString(" · "))
    }
    if (c.moments.isNotEmpty()) sections += tr("Lieblingsmomente", "Favourite moments") to c.moments.reversed().map { Entry("⭐", it, accent = true) }
    if (c.memories.isNotEmpty()) sections += tr("Erinnerungen", "Memories") to c.memories.map { Entry("📝", it) }
    if (c.playerFacts.isNotEmpty()) sections += tr("Was $first über dich weiß", "What $first knows about you") to c.playerFacts.map { Entry("💭", it) }
    return sections
}

@Composable
fun ChronicleScreen(vm: AppViewModel, charId: String?, back: () -> Unit, go: (Screen) -> Unit) {
    val c = charId?.let { vm.character(it) }
    if (c == null) {
        // Overview: one card per companion.
        val all = vm.profile.characters.filter { !it.isPlayer }
        Scaffolded(tr("Chronik", "Chronicle"), back) { pad ->
            LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
                if (all.isEmpty()) item { Text(tr("Noch keine Geschichten. Sprich mit einem Begleiter.", "No stories yet. Talk to a companion."), Modifier.padding(24.dp)) }
                items(all, key = { it.id }) { ch ->
                    Card(onClick = { go(Screen.Chronicle(ch.id)) }, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = MaterialTheme.shapes.large) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            CharacterAvatar(ch, 48.dp); Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ch.name, style = MaterialTheme.typography.titleMedium)
                                // Zero counts say nothing: show the bond, then only what is there.
                                Text((listOf(app.velthar.ai.Prompts.stageEmoji(ch.affection) + " " + app.velthar.ai.Prompts.stageName(ch.affection, vm.profile.filters.romance)) +
                                    listOfNotNull(ch.milestones.size.takeIf { it > 0 }?.let { tr("$it Meilensteine", "$it milestones") },
                                        ch.memories.size.takeIf { it > 0 }?.let { tr("$it Erinnerungen", "$it memories") })).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        return
    }
    val sections = remember(c, vm.profile.stories, vm.profile.itemNotes) { chronicleOf(vm, c) }
    val cs = MaterialTheme.colorScheme
    Scaffolded(tr("Chronik", "Chronicle"), back, titleIcon = { CharacterAvatar(c, 38.dp) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CharacterAvatar(c, 96.dp)
                    Text(tr("Du & ${c.name}", "You & ${c.name}"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
                    RelationshipCard(c, vm.profile.filters.romance, Modifier.fillMaxWidth().padding(top = 12.dp), details = false)
                }
            }
            sections.forEach { (title, entries) ->
                item(key = "h_$title") { Text(title, style = MaterialTheme.typography.titleSmall, color = cs.primary, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)) }
                items(entries.size, key = { "${title}_$it" }) { i ->
                    val e = entries[i]
                    // Timeline row: dot on a vertical line, then the entry.
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(Modifier.width(36.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.width(2.dp).fillMaxHeight().background(if (i == entries.lastIndex) Color.Transparent else cs.outlineVariant))
                            Box(Modifier.padding(top = 6.dp).size(28.dp).clip(MaterialShapes.Cookie6Sided.toShape())
                                .background(if (e.accent) cs.tertiaryContainer else cs.secondaryContainer), contentAlignment = Alignment.Center) {
                                Text(e.emoji, fontSize = 13.sp)
                            }
                        }
                        Surface(Modifier.weight(1f).padding(start = 6.dp, bottom = 8.dp), shape = RoundedCornerShape(18.dp),
                            color = if (e.accent) cs.tertiaryContainer else cs.surfaceContainerHigh) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(e.title, style = MaterialTheme.typography.bodyMedium, fontWeight = if (e.accent) FontWeight.SemiBold else FontWeight.Normal)
                                e.detail?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                            }
                        }
                    }
                }
            }
        }
    }
}
