package app.velthar.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.velthar.AppViewModel
import app.velthar.data.ChatMessage
import app.velthar.data.Drill
import app.velthar.data.Fix
import app.velthar.data.tr
import app.velthar.game.Course

/*
 * Learning a language inside the conversation (game/Course.kt): small cards under a reply, in the chat and in the
 * story alike. Never a screen of their own, never in the way – whoever ignores one simply goes on talking.
 */

/** The sentence with its reading and gloss under every word: the heart of the Birkenbihl method. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Decoded(item: Course.Item, lang: String) {
    val cs = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
        item.w.forEachIndexed { i, w ->
            Column {
                Text(w, style = MaterialTheme.typography.titleMedium)
                Course.reading(lang, item, i)?.let { Text(it, style = MaterialTheme.typography.labelMedium, fontStyle = FontStyle.Italic, color = cs.onSurfaceVariant) }
                Text(item.gloss.getOrElse(i) { "" }.replace('-', ' '), style = MaterialTheme.typography.bodySmall, color = cs.primary)
            }
        }
    }
}

/** The sentence this reply is about: first to read and hear, in later replies to recognise, build, say – and finally just to use. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrillCard(vm: AppViewModel, m: ChatMessage) {
    val d = m.drill ?: return
    val l = Course.language(d.lang) ?: return
    val item = remember(d.key) { Course.item(vm.courseBook(d.lang), d) }
    if (item == null && d.back.isBlank()) return
    val cs = MaterialTheme.colorScheme
    val phrase = item?.t ?: d.back; val meaning = item?.meaning ?: d.front
    fun settle(right: Boolean) { vm.answerDrill(m, right); if (d.kind != Drill.SAY) vm.sayForeign(phrase, l) }
    Surface(Modifier.widthIn(max = 320.dp).padding(top = 6.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Column(Modifier.padding(Gap.m).animateContentSize(), verticalArrangement = Arrangement.spacedBy(Gap.s)) {
            val open = d.kind != Drill.MEET && d.right == null
            if (!open) {
                // Met or answered: the sentence itself, to look at and to hear again.
                if (d.right != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    if (d.right) { Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = cs.primary); Spacer(Modifier.width(4.dp)) }
                    Text(if (d.right) tr("Sitzt", "Got it") else tr("Kommt bald noch mal", "Comes back soon"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                }
                if (item != null) Decoded(item, l.code) else Text(phrase, style = MaterialTheme.typography.titleMedium)
                Text(meaning, style = MaterialTheme.typography.bodyMedium)
                Listen(vm, l, phrase)
                if (d.kind == Drill.MEET && item != null && item.id > 0) Text("Tatoeba #${item.id}" + (if (item.by.isNotBlank()) " · ${item.by}" else "") + " · CC BY 2.0", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            } else when (d.kind) {
                Drill.PICK -> {
                    Text(phrase, style = MaterialTheme.typography.titleMedium)
                    d.options.forEach { o -> OutlinedButton({ settle(o == meaning) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium) { Text(o, Modifier.fillMaxWidth(), color = cs.onSurface) } }
                }
                Drill.BUILD -> {
                    val laid = remember { mutableStateListOf<Int>() }
                    val own = item!!.w.map(Course::tile)
                    Text(tr("Wie sagst du: ", "How do you say: ") + meaning, style = MaterialTheme.typography.titleSmall)
                    FlowRow(Modifier.fillMaxWidth().heightIn(min = 52.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (laid.isEmpty()) Text(tr("Tippe die Wörter der Reihe nach an.", "Tap the words in order."), Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        laid.toList().forEach { i -> Tile(d.options[i], tr("zurücklegen", "put back")) { laid.remove(i) } }
                    }
                    HorizontalDivider(color = cs.outlineVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { d.options.forEachIndexed { i, t -> if (i !in laid) Tile(t, tr("legen", "place")) { if (laid.size < own.size) laid.add(i) } } }
                    if (laid.size == own.size) Button({ settle(laid.map { d.options[it] }.zip(own).all { (a, b) -> a.equals(b, true) }) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Prüfen", "Check")) }
                }
                Drill.SAY -> {
                    var heard by remember { mutableStateOf<String?>(null) }
                    var deaf by remember { mutableStateOf(false) }
                    val listen = rememberListener(l.locale, phrase, { deaf = true }) { said ->
                        heard = said.first(); if (Course.heard(said, item!!, l.code) != Course.Mark.WRONG) settle(true)
                    }
                    Text(tr("Sprich es laut: ", "Say it out loud: ") + meaning, style = MaterialTheme.typography.titleSmall)
                    if (item != null) Decoded(item, l.code)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) {
                        if (!deaf) FilledTonalButton(listen, Modifier.heightIn(min = 48.dp)) { Icon(Icons.Default.Mic, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Sprechen", "Speak")) }
                        Listen(vm, l, phrase)
                    }
                    if (deaf) Text(tr("Dein Handy hat keine Spracherkennung. Sag den Satz laut oder schreib ihn in den Chat.", "Your phone has no speech recognition. Say it out loud or write it in the chat."), style = MaterialTheme.typography.bodySmall)
                    heard?.let { Text(tr("Verstanden: „$it“. Hör noch einmal hin und versuch es wieder.", "Heard: \"$it\". Listen once more and try again."), style = MaterialTheme.typography.bodySmall) }
                }
                // No field of its own: the chat below is where you say it.
                else -> {
                    Text(tr("Sag es auf ${l.name}: ", "Say it in ${l.name}: ") + meaning, style = MaterialTheme.typography.titleSmall)
                    if (item != null) Text(tr("Wort für Wort: ", "Word for word: ") + item.gloss.joinToString(" ") { it.replace('-', '\u2011') }, style = MaterialTheme.typography.bodySmall, color = cs.primary)
                    Text(tr("Schreib es einfach in deine nächste Nachricht.", "Just put it in your next message."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    TextButton({ settle(false) }, Modifier.heightIn(min = 48.dp)) { Text(tr("Zeig es mir", "Show me")) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Listen(vm: AppViewModel, l: Course.Language, text: String) = FlowRow {
    TextButton({ vm.sayForeign(text, l) }, Modifier.heightIn(min = 48.dp)) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Anhören", "Listen")) }
    TextButton({ vm.sayForeign(text, l, slow = true) }, Modifier.heightIn(min = 48.dp)) { Text(tr("Langsam", "Slowly")) }
}

@Composable
private fun Tile(t: String, action: String, onClick: () -> Unit) = Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer,
    modifier = Modifier.padding(vertical = 3.dp).heightIn(min = 48.dp).semantics { onClick(action, null) }) {
    Box(Modifier.padding(horizontal = Gap.m, vertical = Gap.m), contentAlignment = Alignment.Center) { Text(t, style = MaterialTheme.typography.bodyLarge) }
}

/** Under a companion's reply: how your sentence is said properly. */
@Composable
fun FixCard(vm: AppViewModel, f: Fix) {
    val cs = MaterialTheme.colorScheme
    Surface(Modifier.widthIn(max = 320.dp).padding(top = 6.dp), shape = MaterialTheme.shapes.large, color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant)) {
        Column(Modifier.padding(Gap.m)) {
            Text(tr("So sagt man es", "How it's said"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
            Text(f.right, style = MaterialTheme.typography.titleMedium, color = cs.primary)
            Text(tr("Du: ", "You: ") + f.said, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            if (f.why.isNotBlank()) Text(f.why, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
            Course.language(f.lang)?.let { Listen(vm, it, f.right) }
        }
    }
}
