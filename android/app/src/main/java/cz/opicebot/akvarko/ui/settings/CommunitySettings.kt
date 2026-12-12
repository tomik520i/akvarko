package cz.opicebot.akvarko.ui.settings

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import java.util.Locale
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.data.AppSettings
import cz.opicebot.akvarko.data.WebLoginInfo
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.WarnColor
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassSegmented
import kotlinx.coroutines.launch

/* Nastavení: jazyk, jazyk komunitních příspěvků, komunitní mapa (sdílení) a přihlášení na web přes appku. */

private val LANGS = listOf("auto", "cs", "en")
private val COMMUNITY_LANGS = listOf("auto", "cs", "en", "all")

@Composable
internal fun LanguageSection(s: AppSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    SectionTitle(tr("Jazyk", "Language"))
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            GlassSegmented(
                listOf(tr("Automaticky", "Automatic"), "Čeština", "English"),
                LANGS.indexOf(s.language).coerceAtLeast(0),
                { i ->
                    val choice = LANGS[i]
                    AppLang.apply(context, choice) // hned, ať se UI přepne bez čekání
                    scope.launch { AppGraph.settings.setLanguage(choice) }
                },
            )
            Spacer(Modifier.padding(top = 8.dp))
            IconLine(
                Icons.Rounded.Language,
                if (s.language == "auto") tr("Podle jazyka a země telefonu – pro Česko a Slovensko čeština.", "Based on the phone’s language and country – Czech for Czechia and Slovakia.")
                else tr("Nastaveno ručně.", "Set manually."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
internal fun CommunitySection(s: AppSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loginDialog by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf(false) }

    fun setSharing(share: Boolean, web: Boolean) {
        scope.launch {
            AppGraph.settings.setSharing(share, web)
            // vypnutí obojího = server smaže nahraná akvária (zapnutí odešle data synchronizace sama)
            if (!share && !web) {
                runCatching { AppGraph.api.syncAquariums(false, false, emptyList()) }
                    .onFailure { Toast.makeText(context, tr("Smazání ze serveru se nepovedlo, zkusím to znovu později.", "Couldn’t delete from the server, I’ll retry later."), Toast.LENGTH_LONG).show() }
            }
        }
    }

    SectionTitle(tr("Komunita, mapa a web", "Community, map & web"))
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            // jazyk příspěvků (nápady, poznámky k rybám, návrhy oprav) – CZ a EN se nemíchají, pokud nechceš
            Text(tr("Jazyk příspěvků komunity", "Community post language"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            GlassSegmented(
                listOf(tr("Auto", "Auto"), tr("Česky", "Czech"), tr("Anglicky", "English"), tr("Obojí", "Both")),
                COMMUNITY_LANGS.indexOf(s.communityLangs).coerceAtLeast(0),
                { i -> scope.launch { AppGraph.settings.setCommunityLangs(COMMUNITY_LANGS[i]) } },
                Modifier.padding(top = 8.dp),
            )
            IconLine(
                Icons.Rounded.Forum,
                when (s.communityLangs) {
                    "cs" -> tr("Nápady a poznámky jen v češtině.", "Ideas and notes in Czech only.")
                    "en" -> tr("Nápady a poznámky jen v angličtině.", "Ideas and notes in English only.")
                    "all" -> tr("Nápady a poznámky česky i anglicky, s označením jazyka.", "Ideas and notes in Czech and English, marked by language.")
                    else -> tr("Podle jazyka appky – teď česky.", "Based on the app language – English now.")
                } + " " + tr("Hodnocení a počty jsou společné.", "Ratings and counts are shared."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            )

            SwitchRow(
                tr("Přispívat do komunitní mapy", "Contribute to the community map"),
                if (s.verified) tr(
                    "Anonymně pošle, jaké druhy chováš spolu. Ostatní uvidí jen součty od 3 lidí výš – nikdy tvoje jméno ani akvárium.",
                    "Anonymously shares which species you keep together. Others only see totals from 3+ people – never your name or tank.",
                ) else tr(
                    "Přispívat můžou ověřené účty – přidej a potvrď e-mail v sekci Účet. Data jsou i tak anonymní, ostatní vidí jen součty.",
                    "Only verified accounts can contribute – add and confirm your e-mail in the Account section. The data stays anonymous, others only see totals.",
                ),
                s.shareStats && s.verified,
                enabled = s.verified,
            ) { setSharing(it && s.verified, s.webSync) }
            SwitchRow(
                tr("Zobrazovat akvária na webu", "Show my tanks on the web"),
                tr(
                    "Po přihlášení na webu uvidíš přehled akvárií, krmení a svých nápadů. Vidíš ho jen ty.",
                    "Log in on the web to see an overview of your tanks, feeding and ideas. Only you can see it.",
                ),
                s.webSync,
            ) { setSharing(s.shareStats && s.verified, it) }

            Text(tr("Přihlášení na webu", "Web login"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
            Text(
                tr(
                    "Účet z appky funguje i na webu – bez hesla. Na počítači otevři opicebot.cz/akvarko/ucet a opiš kód sem.",
                    "Your app account works on the web too – no password. Open opicebot.cz/akvarko/ucet on your computer and enter the code here.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = { loginDialog = true }, enabled = s.userToken != null) {
                    Icon(Icons.Rounded.Computer, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Zadat kód", "Enter code"))
                }
                TextButton(
                    enabled = s.userToken != null && !opening,
                    onClick = {
                        opening = true
                        scope.launch {
                            runCatching { AppGraph.api.webLoginLink() }
                                .onSuccess { url -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
                                .onFailure { Toast.makeText(context, it.friendly(), Toast.LENGTH_LONG).show() }
                            opening = false
                        }
                    },
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Otevřít můj přehled", "Open my overview"))
                }
            }
            TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.WEB_BASE + "mapa"))) } }) {
                Icon(Icons.Rounded.Public, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr("Komunitní mapa na webu", "Community map on the web"))
            }
        }
    }

    if (loginDialog) WebLoginDialog { loginDialog = false }
}

/** "CZ" → "Česko" / "Czechia" podle jazyka appky. */
private fun countryName(code: String): String =
    runCatching { Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.forLanguageTag(AppLang.code)) }.getOrNull()?.takeIf { it.isNotBlank() } ?: code

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked, onChange, enabled = enabled)
    }
}

/** Opsání 8místného kódu z webu → ukáže, který prohlížeč se přihlašuje → potvrzení. */
@Composable
private fun WebLoginDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<WebLoginInfo?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val digits = code.filter { it.isDigit() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun call(confirm: Boolean) {
        busy = true; err = null
        scope.launch {
            try {
                val r = AppGraph.api.webLoginCode(digits, confirm)
                if (confirm) {
                    Toast.makeText(context, tr("Hotovo – web se za chvilku sám přihlásí.", "Done – the web page will log in by itself in a moment."), Toast.LENGTH_LONG).show()
                    onClose()
                } else {
                    info = r
                }
            } catch (e: Exception) {
                err = e.friendly()
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Rounded.Computer, null) },
        title = { Text(if (info == null) tr("Přihlásit web", "Log in on the web") else tr("Je to tvůj prohlížeč?", "Is this your browser?")) },
        text = {
            Column {
                val i = info
                if (i == null) {
                    Text(
                        tr("Opiš 8místný kód, který ti ukazuje stránka opicebot.cz/akvarko/ucet.", "Enter the 8-digit code shown on opicebot.cz/akvarko/ucet."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        code,
                        { v -> code = v.filter { it.isDigit() }.take(8) },
                        singleLine = true,
                        label = { Text(tr("Kód z webu", "Code from the web")) },
                        placeholder = { Text("1234 5678") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).focusRequester(focus),
                    )
                } else {
                    IconLine(Icons.Rounded.Computer, i.browser ?: tr("Neznámý prohlížeč", "Unknown browser"), style = MaterialTheme.typography.titleSmall)
                    i.country?.let { IconLine(Icons.Rounded.Public, countryName(it), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
                    IconLine(
                        Icons.Rounded.Lock,
                        tr(
                            "Potvrď jen, pokud jsi kód opsal(a) ze svého počítače. Ten pak uvidí tvůj přehled (akvária, nápady, zprávy). Odhlásit ho můžeš na webu.",
                            "Only confirm if you copied the code from your own computer. It will then see your overview (tanks, ideas, messages). You can log it out on the web.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        tint = WarnColor,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && digits.length == 8, onClick = { call(confirm = info != null) }) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(if (info == null) tr("Pokračovat", "Continue") else tr("Přihlásit", "Log in"))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Zrušit", "Cancel")) } },
    )
}
