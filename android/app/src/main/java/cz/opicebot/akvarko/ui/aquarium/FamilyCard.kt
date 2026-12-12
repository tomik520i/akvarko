package cz.opicebot.akvarko.ui.aquarium

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.TankMemberDto
import cz.opicebot.akvarko.data.TankShare
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassStyle
import kotlinx.coroutines.launch

private fun prettyCode(c: String): String = c.uppercase().filter { it.isLetterOrDigit() }.let { if (it.length == 8) it.take(4) + "-" + it.drop(4) else c }

private fun shareText(code: String) = tr(
    "Přidej se k mému akváriu v Akvárku – kód $code. Appka: https://opicebot.cz/akvarko/stazeni",
    "Join my aquarium in Aquarko – code $code. App: https://opicebot.cz/akvarko/stazeni",
)

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("code", text))
    Toast.makeText(context, tr("Zkopírováno", "Copied"), Toast.LENGTH_SHORT).show()
}

private fun systemShare(context: Context, code: String) {
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, shareText(code)) }
    runCatching { context.startActivity(Intent.createChooser(i, tr("Pozvat do akvária", "Invite to the aquarium")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Karta „Rodina“ v detailu akvária: sdílení, pozvánky, členové. */
@Composable
fun FamilyCard(aquariumId: Long, aquariumName: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val links by TankShare.links.collectAsStateWithLifecycle()
    val link = links[aquariumId]
    var busy by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }   // "leave" | "unshare"
    var removing by remember { mutableStateOf<TankMemberDto?>(null) }

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { block() } catch (e: Exception) { Toast.makeText(context, e.friendly(), Toast.LENGTH_LONG).show() } finally { busy = false }
        }
    }
    fun invite(tankId: Long) = run { code = prettyCode(TankShare.invite(tankId).first) }

    val s = settings ?: return
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
        Column(Modifier.padding(14.dp)) {
            IconLine(Icons.Rounded.People, tr("Rodina", "Family"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            when {
                link == null && !s.verified -> {
                    IconLine(
                        Icons.Rounded.Info,
                        tr("Sdílení je pro ověřené účty – Nastavení → Účet.", "Sharing is for verified accounts – Settings → Account."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                link == null -> {
                    Text(
                        tr("Sdílej akvárium s rodinou: osádka a časy krmení se synchronizují, když někdo nakrmí, ostatním zmizí připomínka.",
                            "Share the aquarium with your family: stock and feeding times sync, and when someone feeds, the reminder disappears for the others."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GlassButton(
                        onClick = { run { val l = TankShare.share(aquariumId); code = prettyCode(TankShare.invite(l.tankId).first) } },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        tint = MaterialTheme.colorScheme.primary,
                        enabled = !busy,
                    ) {
                        Icon(Icons.Rounded.People, null, Modifier.size(18.dp))
                        Text(tr("Sdílet s rodinou", "Share with family"), fontWeight = FontWeight.SemiBold)
                    }
                }
                else -> {
                    val owner = link.role == "owner"
                    link.members.forEach { m ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.name + if (m.me) tr(" (ty)", " (you)") else "", style = MaterialTheme.typography.bodyMedium)
                                if (m.role == "owner") Text(tr("Správce", "Owner"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (owner && !m.me) {
                                IconButton(onClick = { removing = m }) { Icon(Icons.Rounded.PersonRemove, tr("Odebrat", "Remove")) }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (owner) {
                            GlassButton(onClick = { invite(link.tankId) }, modifier = Modifier.weight(1f), enabled = !busy) {
                                Icon(Icons.Rounded.PersonAdd, null, Modifier.size(18.dp))
                                Text(tr("Pozvat dalšího", "Invite more"))
                            }
                        }
                        GlassButton(onClick = { confirm = if (owner) "unshare" else "leave" }, modifier = Modifier.weight(1f), enabled = !busy) {
                            Text(if (owner) tr("Zrušit sdílení", "Stop sharing") else tr("Opustit sdílení", "Leave sharing"))
                        }
                    }
                }
            }
        }
    }

    code?.let { c ->
        AlertDialog(
            onDismissRequest = { code = null },
            title = { Text(tr("Kód pozvánky", "Invite code")) },
            text = {
                Column {
                    Text(c, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("Platí 7 dní a jde použít jednou. Zadá se v seznamu akvárií přes „Připojit se ke sdílenému akváriu“.",
                            "Valid for 7 days, single use. It’s entered in the aquarium list under “Join a shared aquarium”."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(Modifier.padding(top = 8.dp)) {
                        TextButton(onClick = { copy(context, c) }) { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Kopírovat", "Copy")) }
                        TextButton(onClick = { systemShare(context, c) }) { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Sdílet", "Share")) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { code = null }) { Text(tr("Hotovo", "Done")) } },
        )
    }

    confirm?.let { kind ->
        val unshare = kind == "unshare"
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (unshare) tr("Zrušit sdílení?", "Stop sharing?") else tr("Opustit sdílení?", "Leave sharing?")) },
            text = {
                Text(
                    if (unshare) tr("Sdílení „$aquariumName“ se zruší všem. Kopie v appkách zůstanou, ale přestanou se synchronizovat.",
                        "Sharing of “$aquariumName” ends for everyone. Copies stay in the apps but stop syncing.")
                    else tr("Akvárium ti zůstane v appce, ale přestane se synchronizovat. Zpět se dostaneš novou pozvánkou.",
                        "The aquarium stays in your app but stops syncing. You can rejoin with a new invite."),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    run { if (unshare) TankShare.unshare(aquariumId) else TankShare.leave(aquariumId) }
                }) { Text(if (unshare) tr("Zrušit sdílení", "Stop sharing") else tr("Opustit", "Leave")) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr("Zpět", "Back")) } },
        )
    }

    removing?.let { m ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(tr("Odebrat člena?", "Remove member?")) },
            text = { Text(tr("${m.name} už akvárium neuvidí.", "${m.name} will no longer see the aquarium.")) },
            confirmButton = { TextButton(onClick = { removing = null; run { TankShare.removeMember(aquariumId, m.userId) } }) { Text(tr("Odebrat", "Remove")) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("Zrušit", "Cancel")) } },
        )
    }
}

/** Zadání kódu pozvánky v seznamu akvárií. */
@Composable
fun JoinTankDialog(verified: Boolean, onDismiss: () -> Unit, onJoined: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val norm = code.uppercase().filter { it.isLetterOrDigit() }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(tr("Připojit se ke sdílenému akváriu", "Join a shared aquarium")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!verified) {
                    IconLine(
                        Icons.Rounded.Info,
                        tr("Připojit se můžou ověřené účty – Nastavení → Účet.", "Only verified accounts can join – Settings → Account."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    code, { code = it.take(9); error = null },
                    label = { Text(tr("Kód pozvánky", "Invite code")) }, placeholder = { Text("ABCD-EFGH") },
                    singleLine = true, enabled = verified && !busy, isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = verified && norm.length == 8 && !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        val id = TankShare.join(context, norm)
                        onJoined(id)
                    } catch (e: cz.opicebot.akvarko.data.ApiException) {
                        error = if (e.error == "invite_invalid") tr("Kód je neplatný, prošlý nebo už použitý.", "The code is invalid, expired or already used.") else e.friendly()
                    } catch (e: Exception) {
                        error = e.friendly()
                    } finally { busy = false }
                }
            }) { Text(tr("Připojit", "Join")) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(tr("Zrušit", "Cancel")) } },
    )
}
