package cz.opicebot.akvarko.ui.messages

import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.WarnColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.foundation.layout.size
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Add
import cz.opicebot.akvarko.ui.ideas.IdeasPane
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.community.LocalOpenMap
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassIconButton
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassSegmented
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import cz.opicebot.akvarko.ui.glass.OnOcean
import cz.opicebot.akvarko.ui.glass.OnOceanMuted
import cz.opicebot.akvarko.ui.glass.glass
import cz.opicebot.akvarko.ui.glass.glassSurfaceColor
import cz.opicebot.akvarko.ui.glass.LocalBackdrop
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.ApiMessage
import cz.opicebot.akvarko.data.ApiThread
import cz.opicebot.akvarko.data.AppSettings
import cz.opicebot.akvarko.data.ThreadUser
import cz.opicebot.akvarko.ui.EmptyState
import cz.opicebot.akvarko.ui.isoLabel
import cz.opicebot.akvarko.ui.settings.RefreshAccountOnResume
import androidx.compose.ui.draw.alpha
import android.widget.Toast
import kotlinx.coroutines.launch

private class MsgKind(val key: String, private val cs: String, private val en: String, val icon: ImageVector) {
    val label: String get() = tr(cs, en)
}

private val KINDS = listOf(
    MsgKind("napad", "Nápad", "Idea", Icons.Rounded.Lightbulb),
    MsgKind("chyba", "Chyba", "Bug", Icons.Rounded.BugReport),
    MsgKind("dotaz", "Dotaz", "Question", Icons.Rounded.QuestionAnswer),
    MsgKind("jine", "Jiné", "Other", Icons.Rounded.ChatBubbleOutline),
)

/**
 * Záložka Komunita: 0 = nápady (fórum), 1 = zprávy adminovi, 2 = schránka (jen admin = účet s is_admin).
 * Číst může každý; přidávat nápady jen ověřený účet. Zprávy adminovi jsou pro všechny.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    startSection: Int,
    onOpenThread: (Long) -> Unit,
    onOpenIdea: (Long) -> Unit,
    onNewIdea: () -> Unit,
) {
    val context = LocalContext.current
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val isAdmin = settings.isAdmin
    var tab by rememberSaveable { mutableStateOf(startSection) }
    RefreshAccountOnResume() // ověření / admin práva se můžou změnit (e-mail potvrzený na webu apod.)
    var refreshKey by remember { mutableStateOf(0) }
    val sections = listOf(tr("Nápady", "Ideas"), tr("Napiš nám", "Write us")) + if (isAdmin) listOf(tr("Schránka", "Inbox")) else emptyList()
    val current = tab.coerceIn(0, sections.lastIndex)

    GlassPage(
        title = tr("Komunita", "Community"),
        actions = { GlassIconButton(Icons.Default.Refresh, tr("Obnovit", "Refresh"), { refreshKey++ }) },
        floating = if (current == 0) {
            {
                // neověřený účet: tlačítko je ztlumené a místo formuláře vysvětlí, proč to nejde
                val canWrite = settings.verified
                GlassButton(
                    onClick = {
                        if (canWrite) onNewIdea()
                        else Toast.makeText(context, tr("Přidávat nápady můžou ověřené účty – Nastavení → Účet.", "Only verified accounts can add ideas – Settings → Account."), Toast.LENGTH_LONG).show()
                    },
                    modifier = if (canWrite) Modifier else Modifier.alpha(0.55f),
                    tint = MaterialTheme.colorScheme.primary,
                    height = 56.dp,
                ) {
                    Icon(Icons.Default.Add, null)
                    Text(tr("Nápad", "Idea"), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
            }
        } else null,
    ) {
        val openMap = LocalOpenMap.current
        GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), onClick = { openMap(null) }, style = GlassStyle.Light) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Rounded.Hub, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(tr("Komunitní mapa", "Community map"), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text(
                        tr("Kdo se s kým snáší – pravidla i zkušenosti lidí", "Who gets along with whom – rules and people’s experience"),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        GlassSegmented(sections, current, { tab = it }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        when (current) {
            0 -> IdeasPane(refreshKey, onOpenIdea)
            1 -> UserConversation(refreshKey, settings)
            else -> AdminInbox(refreshKey, onOpenThread)
        }
    }
}

@Composable
private fun UserConversation(refreshKey: Int, settings: AppSettings) {
    val api = AppGraph.api
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<ApiMessage>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("napad") }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    suspend fun load() {
        try {
            val m = api.myMessages()
            messages = m
            error = null
            m.filter { it.sender == "admin" }.maxOfOrNull { it.id }?.let { maxId ->
                AppGraph.settings.setLastUserMsgId(maxId)
                if (m.any { it.sender == "admin" && it.readAt == null }) runCatching { api.markMyMessagesRead(maxId) }
            }
            NotificationManagerCompat.from(context).cancel(50)
        } catch (e: Exception) {
            error = e.friendly()
        }
    }

    LaunchedEffect(refreshKey) { load() }
    LaunchedEffect(messages?.size) { messages?.let { if (it.isNotEmpty()) listState.animateScrollToItem(it.size) } }

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                    Text(
                        tr(
                            "Našel(a) jsi chybu, chceš se na něco zeptat nebo napsat jen adminovi? Zpráva přijde přímo " +
                                "adminovi a odpověď ti dorazí jako notifikace. Nápady, které můžou lajkovat i ostatní, " +
                                "přidávej v sekci Nápady.\n\nPíšeš jako: ",
                            "Found a bug, have a question or want to write just to the admin? The message goes straight " +
                                "to the admin and the reply arrives as a notification. Ideas that others can like " +
                                "go to the Ideas section.\n\nYou write as: ",
                        ) + (settings.userName ?: "…"),
                        Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            when {
                messages == null && error == null -> item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                error != null && messages == null -> item {
                    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                        Column(Modifier.padding(16.dp)) {
                            IconLine(Icons.Rounded.Warning, error ?: "", style = MaterialTheme.typography.bodyMedium, tint = WarnColor)
                            Spacer(Modifier.height(10.dp))
                            GlassButton(onClick = { scope.launch { load() } }, tint = MaterialTheme.colorScheme.primary) { Text(tr("Zkusit znovu", "Try again")) }
                        }
                    }
                }
                else -> items(messages.orEmpty(), key = { it.id }) { m -> Bubble(m, mine = m.sender == "user") }
            }
        }
        Column(
            Modifier
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = LocalNavInset.current + 8.dp)
                .glass(LocalBackdrop.current, RoundedCornerShape(28.dp), glassSurfaceColor(GlassStyle.Light), GlassStyle.Light),
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KINDS.forEach { k -> FilterChip(kind == k.key, { kind = k.key }, label = { Text(k.label, style = MaterialTheme.typography.labelSmall) }, leadingIcon = { Icon(k.icon, null, Modifier.size(16.dp)) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        text, { text = it.take(4000) },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(tr("Napiš zprávu…", "Write a message…")) },
                        maxLines = 5,
                    )
                    IconButton(
                        enabled = text.isNotBlank() && !sending,
                        onClick = {
                            sending = true
                            scope.launch {
                                try {
                                    api.sendMessage(kind, text.trim())
                                    text = ""
                                    load()
                                } catch (e: Exception) {
                                    error = e.friendly()
                                    android.widget.Toast.makeText(context, e.friendly(), android.widget.Toast.LENGTH_LONG).show()
                                } finally {
                                    sending = false
                                }
                            }
                        },
                    ) {
                        if (sending) CircularProgressIndicator(Modifier.padding(4.dp)) else Icon(Icons.AutoMirrored.Filled.Send, tr("Odeslat", "Send"))
                    }
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: ApiMessage, mine: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .background(
                    if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            val color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            if (!mine) Text("Admin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(m.body, color = color, style = MaterialTheme.typography.bodyMedium)
            Text(
                isoLabel(m.createdAt) + (KINDS.firstOrNull { it.key == m.kind }?.let { " · ${it.label}" } ?: ""),
                color = color.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

// ----------------------------------------------------------------- admin

@Composable
private fun AdminInbox(refreshKey: Int, onOpenThread: (Long) -> Unit) {
    val context = LocalContext.current
    var threads by remember { mutableStateOf<List<ApiThread>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshKey) {
        try {
            val t = AppGraph.api.adminThreads()
            threads = t
            error = null
            t.maxOfOrNull { it.lastId }?.let { AppGraph.settings.setLastAdminMsgId(it) }
            NotificationManagerCompat.from(context).cancel(51)
        } catch (e: Exception) {
            error = e.friendly()
        }
    }

    val list = threads
    when {
        list == null && error == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        list == null -> EmptyState(Icons.Rounded.CloudOff, tr("Nepodařilo se načíst", "Couldn’t load"), error ?: "")
        list.isEmpty() -> EmptyState(Icons.Rounded.Inbox, tr("Prázdná schránka", "Empty inbox"), tr("Zatím nikdo nenapsal.", "No messages yet."))
        else -> LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    tr("Nepřečteno: ", "Unread: ") + list.sumOf { it.unread } + tr(" · konverzací: ", " · conversations: ") + list.size,
                    style = MaterialTheme.typography.labelLarge,
                    color = OnOceanMuted,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            items(list, key = { it.userId }) { t ->
                GlassCard(Modifier.fillMaxWidth(), onClick = { onOpenThread(t.userId) }, style = GlassStyle.Light) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name + if (t.source == "web") "  · web" else "", style = MaterialTheme.typography.titleSmall)
                            Text(
                                (if (t.lastSender == "admin") tr("Ty: ", "You: ") else "") + t.lastBody,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(isoLabel(t.lastAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (t.unread > 0) Badge { Text("${t.unread}") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminThreadScreen(userId: Long, onBack: () -> Unit) {
    val api = AppGraph.api
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf<ThreadUser?>(null) }
    var messages by remember { mutableStateOf<List<ApiMessage>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(userId) {
        try {
            val r = api.adminThread(userId)
            user = r.user; messages = r.messages
            runCatching { api.adminMarkRead(userId) }
        } catch (e: Exception) {
            error = e.friendly()
        }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size) }

    GlassPage(title = user?.name ?: tr("Konverzace", "Conversation"), onBack = onBack, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
        Column(Modifier.fillMaxSize().imePadding()) {
            LazyColumn(Modifier.weight(1f), state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                user?.let { u ->
                    item {
                        Text(
                            listOfNotNull(
                                if (u.source == "web") tr("Z webového formuláře", "From the web form") else tr("Z aplikace", "From the app"),
                                u.device?.let { "$it, Android ${u.android ?: "?"}" },
                                u.appVersion?.let { tr("appka ", "app ") + it },
                                u.contactEmail,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = OnOceanMuted,
                        )
                    }
                }
                error?.let { item { IconLine(Icons.Rounded.Warning, it, color = OnOcean, tint = WarnColor) } }
                items(messages, key = { it.id }) { m -> Bubble(m, mine = m.sender == "admin") }
            }
            val u = user
            if (u != null && u.source == "web") {
                GlassCard(Modifier.padding(start = 12.dp, end = 12.dp, bottom = LocalNavInset.current + 8.dp), style = GlassStyle.Light) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(tr("Zpráva přišla z webu – odpovědět jde jen e-mailem.", "This message came from the web – you can only reply by e-mail."), style = MaterialTheme.typography.bodyMedium)
                        u.contactEmail?.let { mail ->
                            TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$mail"))) }) { Text(tr("Napsat na ", "Write to ") + mail) }
                        }
                    }
                }
            } else {
                GlassCard(Modifier.padding(start = 12.dp, end = 12.dp, bottom = LocalNavInset.current + 8.dp), style = GlassStyle.Light, shape = RoundedCornerShape(28.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(text, { text = it.take(4000) }, Modifier.weight(1f), placeholder = { Text(tr("Odpověď…", "Reply…")) }, maxLines = 5)
                        Spacer(Modifier.padding(4.dp))
                        IconButton(
                            enabled = text.isNotBlank() && !sending,
                            onClick = {
                                sending = true
                                scope.launch {
                                    try {
                                        val r = api.adminReply(userId, text.trim())
                                        messages = r.messages
                                        text = ""
                                    } catch (e: Exception) {
                                        error = e.friendly()
                                    } finally {
                                        sending = false
                                    }
                                }
                            },
                        ) { Icon(Icons.AutoMirrored.Filled.Send, tr("Odeslat", "Send")) }
                    }
                }
            }
        }
    }
}
