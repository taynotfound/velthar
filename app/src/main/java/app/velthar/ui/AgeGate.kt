package app.velthar.ui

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
import app.velthar.AppViewModel
import app.velthar.data.*
import app.velthar.game.Grown

/** Age rating and romance together (onboarding and System): what is for adults is only there for them. */
@Composable
fun AgeAndRomance(vm: AppViewModel, heading: androidx.compose.ui.text.TextStyle) {
    val f = vm.profile.filters; val up = Grown.up(vm.profile); val cs = MaterialTheme.colorScheme
    fun set(change: (Filters) -> Filters) = vm.updateProfile { it.copy(filters = change(it.filters)) }
    Text(tr("Altersfreigabe", "Age rating"), style = heading)
    ChoiceGroup(listOfNotNull(12, 16, 18.takeIf { up }).map { it to "FSK $it" }, f.fsk, { a -> set { it.copy(fsk = a) } })
    FskHint()
    Text(tr("Romantik", "Romance"), Modifier.padding(top = Gap.m), style = heading)
    ChoiceGroup(listOfNotNull(0 to tr("Keine", "None"), 1 to "Flirt", (2 to tr("Romantik", "Romance")).takeIf { up }, (Filters.SENSUAL to tr("Sinnlich", "Sensual")).takeIf { up }), f.romance.coerceAtMost(Filters.SENSUAL), { r -> set { it.copy(romance = r) } })
    Text(if (!Grown.up(vm.profile)) tr("FSK 18, „Romantik“ und „Sinnlich“ sind ab 18. Du hast angegeben, jünger zu sein.", "FSK 18, “Romance” and “Sensual” are for adults. You said you are younger.") else
        tr("Beides ab 18: „Romantik“ blendet bei Intimität ab, „Sinnlich“ spielt Liebesszenen aus wie ein guter Roman, ohne explizit zu werden. Stopp gilt immer: 🔴 oder dein Safeword. Mit Figuren, die nicht erwachsen sind, wird nie geflirtet.", "Both for adults: “Romance” fades to black at intimate moments, “Sensual” plays love scenes out like a good novel without getting explicit. Stop always counts: 🔴 or your safeword. Nobody ever flirts with characters who aren't grown up."), Modifier.padding(bottom = Gap.m), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    if (up && f.romance >= Filters.SENSUAL) {
        SwitchRow(tr("Explizite Szenen", "Explicit scenes"), f.romance >= Filters.EXPLICIT) { on -> set { it.copy(romance = if (on) Filters.EXPLICIT else Filters.SENSUAL) } }
        val open = f.romance >= Filters.EXPLICIT
        Text(if (open && !vm.explicitReady) tr("Es fehlt noch ein Modell, das das erlaubt. ", "A model that allows this is still missing. ") + Grown.which() else tr("Sex wird offen beschrieben. Das läuft nur über Modelle, die es erlauben, nie über den Velthar-Server, Claude oder Gemini. ", "Sex is described openly. This only runs on models that allow it, never on the Velthar server, Claude or Gemini. ") +
            (if (open) tr("Was in dieser Zeit geschrieben wird, bekommen andere Anbieter auch später nicht zu lesen.", "What is written meanwhile is never shown to other providers, not even later.") else Grown.which()),
            Modifier.padding(bottom = Gap.m), style = MaterialTheme.typography.bodySmall, color = if (open && !vm.explicitReady) cs.error else cs.onSurfaceVariant)
    }
}

/** The question before everything else. No way round it: back leaves the app. */
@Composable
fun AgePopup(vm: AppViewModel) {
    if (!Grown.ask(vm.profile)) return
    val leave = androidx.activity.compose.LocalActivity.current; val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    fun say(yes: Boolean) = vm.updateProfile { Grown.told(it, yes) }
    Surface(Modifier.fillMaxSize(), color = cs.surface) { BackHandler { leave?.finish() }
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(Gap.xl), Arrangement.Center, Alignment.CenterHorizontally) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = cs.errorContainer) { Text("18+", Modifier.padding(horizontal = Gap.xl, vertical = Gap.m), style = type.displayMedium, color = cs.onErrorContainer) }
            Text(tr("Bist du 18 oder älter?", "Are you 18 or older?"), Modifier.padding(top = Gap.xl), style = type.headlineMedium, textAlign = TextAlign.Center)
            Text(tr("Velthar hat Inhalte nur für Erwachsene: Liebesszenen, die ausgespielt werden, und düstere Themen in voller Härte. Bist du jünger, bleiben sie zu. Alles andere kannst du ganz normal spielen.", "Velthar has content for adults only: love scenes that are played out, and dark themes at full strength. If you are younger, that stays closed. Everything else is yours to play."), Modifier.padding(top = Gap.m, bottom = Gap.xl).widthIn(max = 480.dp), style = type.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            Button({ say(true) }, Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 60.dp)) { Text(tr("Ja, ich bin 18 oder älter", "Yes, I am 18 or older"), textAlign = TextAlign.Center) }
            Spacer(Modifier.height(Gap.m))
            OutlinedButton({ say(false) }, Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 60.dp)) { Text(tr("Nein, ich bin jünger", "No, I am younger"), textAlign = TextAlign.Center) }
            Text(tr("Deine Antwort bleibt auf diesem Handy.", "Your answer stays on this phone."), Modifier.padding(top = Gap.l), style = type.bodySmall, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) } } }
