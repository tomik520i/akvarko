package cz.opicebot.akvarko.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.AppSettings
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.OkColor
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.WarnColor
import cz.opicebot.akvarko.ui.glass.GlassButton
import kotlinx.coroutines.launch

/*
 * Nastavení → Účet: přezdívka, e-mail + heslo (ověřený účet = komunita), přihlášení k existujícímu účtu,
 * odhlášení a smazání. Admin práva plynou z účtu (is_admin) – žádné zvláštní admin přihlášení.
 */

/** Při každém návratu na obrazovku (např. z pošty po kliknutí na ověřovací odkaz) obnoví stav účtu. */
@Composable
fun RefreshAccountOnResume() {
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { scope.launch { AppGraph.api.refreshAccount(5_000) } }
}

/** Upozornění u každého zadávání e-mailu (požadavek: sdílená adresa odesílatele). */
internal val mailSenderNotice: String
    get() = tr(
        "E-maily zatím chodí z adresy shop@opicebot.cz, kterou sdílíme s opicebot shopem. Když projekt vyroste, dostane vlastní.",
        "E-mails currently come from shop@opicebot.cz, an address shared with the opicebot shop. If the project grows, it will get its own.",
    )

private val EMAIL_RE = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")

private fun emailOk(e: String) = EMAIL_RE.matches(e.trim())

private enum class AccountDialog { Rename, Email, Password, Login, Logout, Delete }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountSection(s: AppSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<AccountDialog?>(null) }
    var resending by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    SectionTitle(tr("Účet", "Account"))
    SettingCard {
        // ---- přezdívka (+ odznak admina)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AccountCircle, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        s.userName ?: tr("Účet se vytvoří po připojení k internetu", "The account is created once you’re online"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (s.isAdmin) {
                        Spacer(Modifier.width(8.dp))
                        AdminBadge()
                    }
                }
                Text(tr("Přezdívka, pod kterou tě vidí ostatní", "The nickname others see"), style = MaterialTheme.typography.bodySmall, color = muted)
            }
        }
        TextButton(onClick = { dialog = AccountDialog.Rename }) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr("Změnit přezdívku", "Change nickname"))
        }

        Divider()

        // ---- e-mail: žádný / čeká na potvrzení / ověřený
        val pending = s.emailPending
        val verifiedEmail = s.email?.takeIf { s.verified }
        when {
            pending != null -> {
                if (verifiedEmail != null) {
                    IconLine(Icons.Rounded.Verified, tr("Ověřený e-mail: ", "Verified e-mail: ") + verifiedEmail, style = MaterialTheme.typography.bodyMedium, tint = OkColor)
                    Spacer(Modifier.padding(top = 6.dp))
                }
                IconLine(
                    Icons.Rounded.MarkEmailUnread,
                    tr("Potvrď e-mail – poslali jsme odkaz na ", "Confirm your e-mail – we sent a link to ") + pending,
                    style = MaterialTheme.typography.titleSmall,
                    tint = WarnColor,
                )
                Text(
                    tr(
                        "Klikni na odkaz v e-mailu (platí 24 hodin). Nic nepřišlo? Mrkni i do spamu.",
                        "Click the link in the e-mail (valid for 24 hours). Nothing arrived? Check your spam folder too.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(
                        enabled = !resending,
                        onClick = {
                            resending = true
                            scope.launch {
                                try {
                                    val sent = AppGraph.api.resendVerify()
                                    Toast.makeText(
                                        context,
                                        if (sent) tr("Odkaz jsme poslali znovu na ", "We sent the link again to ") + pending
                                        else tr("E-mail se teď nepodařilo odeslat, zkus to za chvíli.", "Couldn’t send the e-mail right now, try again in a moment."),
                                        Toast.LENGTH_LONG,
                                    ).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.friendly(), Toast.LENGTH_LONG).show()
                                } finally {
                                    resending = false
                                }
                            }
                        },
                    ) { Text(tr("Poslat znovu", "Send again")) }
                    TextButton(onClick = { dialog = AccountDialog.Email }) { Text(tr("Změnit e-mail", "Change e-mail")) }
                }
            }
            verifiedEmail != null -> {
                IconLine(Icons.Rounded.Verified, tr("E-mail $verifiedEmail ověřen", "E-mail $verifiedEmail verified"), style = MaterialTheme.typography.titleSmall, tint = OkColor)
                Text(
                    tr(
                        "Můžeš hodnotit a psát do komunity a přihlásit se na jiném telefonu nebo na webu.",
                        "You can rate and post in the community and sign in on another phone or on the web.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { dialog = AccountDialog.Password }) {
                        Icon(Icons.Rounded.Key, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (s.hasPassword) tr("Změnit heslo", "Change password") else tr("Nastavit heslo", "Set password"))
                    }
                    TextButton(onClick = { dialog = AccountDialog.Email }) { Text(tr("Změnit e-mail", "Change e-mail")) }
                }
            }
            else -> {
                IconLine(Icons.Rounded.MailOutline, tr("Anonymní účet bez e-mailu", "Anonymous account without e-mail"), style = MaterialTheme.typography.titleSmall)
                Text(
                    tr(
                        "Ověřený e-mail odemkne komunitu (hodnocení, nápady, sdílení do mapy) a umožní přihlásit se na jiném telefonu nebo na webu. Číst komunitu můžeš i bez něj.",
                        "A verified e-mail unlocks the community (ratings, ideas, sharing to the map) and lets you sign in on another phone or on the web. You can read the community without it.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
                GlassButton(onClick = { dialog = AccountDialog.Email }, tint = MaterialTheme.colorScheme.primary, height = 44.dp) {
                    Icon(Icons.Rounded.AlternateEmail, null, Modifier.size(20.dp))
                    Text(tr("Přidat e-mail a heslo", "Add e-mail and password"), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Divider()

        // ---- upozornění
        ToggleRow(tr("Upozornit na odpověď od admina", "Notify me of admin replies"), null, s.notifyReplies) { scope.launch { AppGraph.settings.setNotifyReplies(it) } }
        ToggleRow(tr("Novinky u mých nápadů", "Updates on my ideas"), tr("Komentáře a změny stavu ve fóru nápadů", "Comments and status changes in the ideas forum"), s.notifyIdeas) { scope.launch { AppGraph.settings.setNotifyIdeas(it) } }
        ToggleRow(
            tr("Upozornit, když nakrmí někdo z rodiny", "Notify me when someone in the family feeds"),
            tr("U sdílených akvárií. Během tichých hodin se neozve.", "For shared aquariums. Silent during quiet hours."),
            s.notifyFamilyFeeds,
        ) { scope.launch { AppGraph.settings.setNotifyFamilyFeeds(it) } }
        if (s.isAdmin) {
            ToggleRow(
                tr("Admin: nové zprávy a nápady", "Admin: new messages and ideas"),
                tr("Telefon cinkne, když někdo napíše nebo přidá nápad. Schránka je v záložce Komunita.", "Your phone pings when someone writes or adds an idea. The inbox is in the Community tab."),
                s.adminNotify,
            ) { scope.launch { AppGraph.settings.setAdminNotify(it) } }
        }

        Divider()

        // ---- přihlášení / odhlášení / smazání
        TextButton(onClick = { dialog = AccountDialog.Login }) {
            Icon(Icons.AutoMirrored.Rounded.Login, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr("Přihlásit se k existujícímu účtu", "Sign in to an existing account"))
        }
        if (s.verified) {
            TextButton(onClick = { dialog = AccountDialog.Logout }) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr("Odhlásit se", "Sign out"))
            }
        }
        TextButton(
            onClick = { dialog = AccountDialog.Delete },
            enabled = s.userToken != null,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr("Smazat účet", "Delete account"))
        }
    }

    val close = { dialog = null }
    when (dialog) {
        AccountDialog.Rename -> RenameDialog(s.userName ?: "", close)
        AccountDialog.Email -> EmailDialog(s, close)
        AccountDialog.Password -> PasswordDialog(s.hasPassword, close)
        AccountDialog.Login -> LoginDialog(s, close)
        AccountDialog.Logout -> LogoutDialog(close)
        AccountDialog.Delete -> DeleteDialog(close)
        null -> Unit
    }
}

// ---------------------------------------------------------------- dialogy

@Composable
private fun RenameDialog(current: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(current) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val t = name.trim()
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Rounded.Badge, null) },
        title = { Text(tr("Změnit přezdívku", "Change nickname")) },
        text = {
            Column {
                Text(
                    tr("3–24 znaků: písmena, číslice, mezera a _ . -  Přezdívka musí být jedinečná.", "3–24 characters: letters, digits, space and _ . -  The nickname must be unique."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    name, { name = it.replace("\n", "").take(24); err = null },
                    singleLine = true,
                    isError = err != null,
                    label = { Text(tr("Přezdívka", "Nickname")) },
                    supportingText = { Text("${t.length}/24") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                ErrorText(err)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && t.length >= 3 && t != current,
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            AppGraph.api.rename(t)
                            Toast.makeText(context, tr("Přezdívka změněna.", "Nickname changed."), Toast.LENGTH_SHORT).show()
                            onClose()
                        } catch (e: Exception) {
                            err = e.friendly()
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { BusyLabel(busy, tr("Uložit", "Save")) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Zrušit", "Cancel")) } },
    )
}

/** Přidání e-mailu (a hesla, pokud ho účet ještě nemá) nebo změna e-mailu. */
@Composable
private fun EmailDialog(s: AppSettings, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adding = s.email == null && s.emailPending == null
    val needPassword = !s.hasPassword
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        val e = email.trim()
        err = when {
            !emailOk(e) -> tr("Tohle nevypadá jako e-mailová adresa.", "That doesn’t look like an e-mail address.")
            needPassword && pass.length < 8 -> tr("Heslo musí mít aspoň 8 znaků.", "The password must have at least 8 characters.")
            needPassword && pass.length > 200 -> tr("Heslo je moc dlouhé (max. 200 znaků).", "The password is too long (max. 200 characters).")
            needPassword && pass != pass2 -> tr("Hesla se neshodují.", "The passwords don’t match.")
            else -> null
        }
        if (err != null) return
        busy = true
        scope.launch {
            try {
                val sent = AppGraph.api.setEmail(e, if (needPassword) pass else null)
                Toast.makeText(
                    context,
                    if (sent) tr("Poslali jsme ověřovací odkaz na $e. Klikni na něj (platí 24 hodin).", "We sent a confirmation link to $e. Click it (valid for 24 hours).")
                    else tr("E-mail jsme uložili, ale odkaz se teď nepodařilo odeslat – zkus „Poslat znovu“ za chvíli.", "E-mail saved, but the link couldn’t be sent right now – try “Send again” in a moment."),
                    Toast.LENGTH_LONG,
                ).show()
                onClose()
            } catch (ex: Exception) {
                err = ex.friendly()
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Rounded.AlternateEmail, null) },
        title = { Text(if (adding) (if (needPassword) tr("Přidat e-mail a heslo", "Add e-mail and password") else tr("Přidat e-mail", "Add e-mail")) else tr("Změnit e-mail", "Change e-mail")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (adding) tr(
                        "Ověřený e-mail odemkne komunitu – hodnocení, nápady a sdílení do mapy – a umožní přihlásit se na jiném telefonu nebo na webu. Ostatním ho nikdy neukážeme.",
                        "A verified e-mail unlocks the community – ratings, ideas and sharing to the map – and lets you sign in on another phone or on the web. We never show it to others.",
                    ) else tr(
                        "Na novou adresu pošleme ověřovací odkaz. Dokud ji nepotvrdíš, platí ta dosavadní.",
                        "We’ll send a confirmation link to the new address. Until you confirm it, the current one stays.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    email, { email = it.trim().take(190); err = null },
                    singleLine = true,
                    label = { Text("E-mail") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
                if (needPassword) {
                    PasswordField(pass, { pass = it; err = null }, tr("Heslo (aspoň 8 znaků)", "Password (at least 8 characters)"))
                    PasswordField(pass2, { pass2 = it; err = null }, tr("Heslo znovu", "Password again"))
                }
                ErrorText(err)
                IconLine(
                    Icons.Rounded.Info, mailSenderNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && email.isNotBlank(), onClick = { submit() }) {
                BusyLabel(busy, tr("Poslat odkaz", "Send link"))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Zrušit", "Cancel")) } },
    )
}

@Composable
private fun PasswordDialog(hasPassword: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        err = when {
            hasPassword && current.isEmpty() -> tr("Napiš současné heslo.", "Enter your current password.")
            pass.length < 8 -> tr("Nové heslo musí mít aspoň 8 znaků.", "The new password must have at least 8 characters.")
            pass.length > 200 -> tr("Heslo je moc dlouhé (max. 200 znaků).", "The password is too long (max. 200 characters).")
            pass != pass2 -> tr("Hesla se neshodují.", "The passwords don’t match.")
            else -> null
        }
        if (err != null) return
        busy = true
        scope.launch {
            try {
                AppGraph.api.changePassword(if (hasPassword) current else null, pass)
                Toast.makeText(context, tr("Heslo změněno.", "Password changed."), Toast.LENGTH_SHORT).show()
                onClose()
            } catch (e: Exception) {
                err = e.friendly()
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Rounded.Key, null) },
        title = { Text(if (hasPassword) tr("Změnit heslo", "Change password") else tr("Nastavit heslo", "Set password")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (hasPassword) PasswordField(current, { current = it; err = null }, tr("Současné heslo", "Current password"))
                PasswordField(pass, { pass = it; err = null }, tr("Nové heslo (aspoň 8 znaků)", "New password (at least 8 characters)"))
                PasswordField(pass2, { pass2 = it; err = null }, tr("Nové heslo znovu", "New password again"))
                ErrorText(err)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && pass.isNotEmpty(), onClick = { submit() }) { BusyLabel(busy, tr("Uložit", "Save")) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Zrušit", "Cancel")) } },
    )
}

/** Přihlášení k existujícímu (ověřenému) účtu + zapomenuté heslo. */
@Composable
private fun LoginDialog(s: AppSettings, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun login() {
        val e = email.trim()
        if (!emailOk(e)) { err = tr("Tohle nevypadá jako e-mailová adresa.", "That doesn’t look like an e-mail address."); return }
        busy = true; err = null
        scope.launch {
            try {
                val u = AppGraph.api.login(e, pass)
                Toast.makeText(context, tr("Přihlášeno jako ", "Signed in as ") + u.name, Toast.LENGTH_LONG).show()
                onClose()
            } catch (ex: Exception) {
                err = ex.friendly()
            } finally {
                busy = false
            }
        }
    }

    fun forgot() {
        val e = email.trim()
        if (!emailOk(e)) { err = tr("Nejdřív napiš svůj e-mail.", "Enter your e-mail first."); return }
        busy = true; err = null
        scope.launch {
            try {
                AppGraph.api.forgotPassword(e)
                info = tr(
                    "Pokud k adrese $e existuje ověřený účet, poslali jsme na ni odkaz pro nové heslo (platí 1 hodinu). Mrkni do schránky, případně i do spamu.",
                    "If a verified account exists for $e, we sent it a link to set a new password (valid for 1 hour). Check your inbox, and your spam folder too.",
                )
            } catch (ex: Exception) {
                err = ex.friendly()
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.AutoMirrored.Rounded.Login, null) },
        title = { Text(tr("Přihlásit se k účtu", "Sign in to your account")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    tr(
                        "Přihlas se e-mailem a heslem ověřeného účtu – třeba z jiného telefonu nebo z webu.",
                        "Sign in with the e-mail and password of a verified account – e.g. from another phone or the web.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    email, { email = it.trim().take(190); err = null },
                    singleLine = true,
                    label = { Text("E-mail") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
                PasswordField(pass, { pass = it; err = null }, tr("Heslo", "Password"))
                TextButton(enabled = !busy, onClick = { forgot() }) { Text(tr("Zapomenuté heslo?", "Forgot password?")) }
                info?.let { IconLine(Icons.Rounded.MarkEmailUnread, it, style = MaterialTheme.typography.bodySmall, tint = OkColor) }
                ErrorText(err)
                IconLine(
                    Icons.Rounded.Warning,
                    if (!s.verified) tr(
                        "Anonymní účet z tohoto telefonu" + (s.userName?.let { " ($it)" } ?: "") + " se nahradí přihlášeným. Jeho nahraná akvária se ze serveru smažou, akvária v telefonu zůstanou.",
                        "This phone’s anonymous account" + (s.userName?.let { " ($it)" } ?: "") + " will be replaced by the signed-in one. Its uploaded tanks are deleted from the server; the tanks on your phone stay.",
                    ) else tr(
                        "Z účtu ${s.email ?: s.userName ?: ""} se na tomhle telefonu odhlásíš. Akvária v telefonu zůstanou.",
                        "You’ll be signed out of ${s.email ?: s.userName ?: ""} on this phone. The tanks on your phone stay.",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    tint = WarnColor,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && email.isNotBlank() && pass.isNotEmpty(), onClick = { login() }) {
                BusyLabel(busy, tr("Přihlásit", "Sign in"))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Zrušit", "Cancel")) } },
    )
}

@Composable
private fun LogoutDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.AutoMirrored.Rounded.Logout, null) },
        title = { Text(tr("Odhlásit se?", "Sign out?")) },
        text = {
            Text(
                tr(
                    "Na tomhle telefonu se pak založí nový anonymní účet a sdílení do mapy a na web se vypne. Tvůj účet zůstane – zpátky se přihlásíš e-mailem a heslem. Akvária v telefonu zůstanou.",
                    "A new anonymous account will be created on this phone and sharing to the map and web will be turned off. Your account stays – sign back in with your e-mail and password. The tanks on your phone stay.",
                ),
            )
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        AppGraph.api.logout()
                        AppGraph.settings.setSharing(false, false)
                        Toast.makeText(context, tr("Odhlášeno.", "Signed out."), Toast.LENGTH_SHORT).show()
                        onClose()
                    } catch (e: Exception) {
                        Toast.makeText(context, e.friendly(), Toast.LENGTH_LONG).show()
                    } finally {
                        busy = false
                    }
                }
            }) { BusyLabel(busy, tr("Odhlásit", "Sign out")) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Zrušit", "Cancel")) } },
    )
}

@Composable
private fun DeleteDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onClose,
        icon = { Icon(Icons.Rounded.DeleteOutline, null) },
        title = { Text(tr("Smazat účet?", "Delete account?")) },
        text = { Text(tr("Smaže se účet na serveru i všechno k němu – zprávy, nápady, hodnocení a nahraná akvária. Akvária v telefonu zůstanou. Nejde to vrátit.", "The account and everything linked to it on the server will be deleted – messages, ideas, ratings and uploaded aquariums. The aquariums on your phone stay. This can’t be undone.")) },
        confirmButton = {
            TextButton(onClick = {
                onClose()
                scope.launch {
                    val ok = runCatching { AppGraph.api.deleteAccount() }.isSuccess
                    if (ok) AppGraph.settings.setSharing(false, false)
                    Toast.makeText(context, if (ok) tr("Účet smazán.", "Account deleted.") else tr("Nepodařilo se – zkus to později.", "That didn’t work – try again later."), Toast.LENGTH_SHORT).show()
                }
            }) { Text(tr("Smazat", "Delete")) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Zrušit", "Cancel")) } },
    )
}

// ---------------------------------------------------------------- pomocné

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: String) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, { onChange(it.replace("\n", "").take(200)) },
        singleLine = true,
        label = { Text(label) },
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { show = !show }) {
                Icon(
                    if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    if (show) tr("Skrýt heslo", "Hide password") else tr("Zobrazit heslo", "Show password"),
                )
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    )
}

@Composable
private fun ErrorText(err: String?) {
    if (err == null) return
    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun BusyLabel(busy: Boolean, label: String) {
    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(label)
}

@Composable
private fun Divider() {
    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
}

/** Malý odznak „Admin“ u přezdívky. */
@Composable
internal fun AdminBadge() {
    val amber = Color(0xFFFFA000)
    Row(
        Modifier
            .clip(CircleShape)
            .background(amber.copy(alpha = 0.18f))
            .border(1.dp, amber.copy(alpha = 0.7f), CircleShape)
            .padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BadgeIcon(Icons.Rounded.Shield, amber)
        Spacer(Modifier.width(4.dp))
        Text("Admin", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BadgeIcon(icon: ImageVector, tint: Color) = Icon(icon, null, Modifier.size(14.dp), tint = tint)
