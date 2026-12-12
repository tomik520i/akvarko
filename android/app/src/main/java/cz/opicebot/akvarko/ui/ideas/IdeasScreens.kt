package cz.opicebot.akvarko.ui.ideas

import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.WarnColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Lightbulb
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.ApiException
import cz.opicebot.akvarko.data.Idea
import cz.opicebot.akvarko.data.IdeaComment
import cz.opicebot.akvarko.data.IdeaDetail
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.data.contentLangs
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.ui.community.VerifyHint
import cz.opicebot.akvarko.ui.agoLabel
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassIconButton
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassSegmented
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import cz.opicebot.akvarko.ui.glass.OceanSectionTitle
import cz.opicebot.akvarko.ui.glass.OnOcean
import cz.opicebot.akvarko.ui.glass.OnOceanMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

// ---------------------------------------------------------------- společné

private class IdeaStatus(val key: String, val icon: ImageVector, private val cs: String, private val en: String) {
    val label: String get() = tr(cs, en)
}

private val IDEA_STATUS = listOf(
    IdeaStatus("new", Icons.Rounded.Spa, "Nový", "New"),
    IdeaStatus("planned", Icons.AutoMirrored.Rounded.EventNote, "Plánujeme", "Planned"),
    IdeaStatus("progress", Icons.Rounded.Build, "Dělám na tom", "In progress"),
    IdeaStatus("done", Icons.Rounded.CheckCircle, "Hotovo", "Done"),
    IdeaStatus("declined", Icons.Rounded.Block, "Zamítnuto", "Declined"),
)

private val SORTS
    get() = listOf("top" to tr("Top", "Top"), "new" to tr("Nové", "New"), "active" to tr("Živé", "Active"))

private val FILTERS
    get() = listOf(
        "open" to tr("Otevřené", "Open"), "planned" to tr("Plánujeme", "Planned"), "progress" to tr("Dělám na tom", "In progress"),
        "done" to tr("Hotovo", "Done"), "declined" to tr("Zamítnuté", "Declined"), "all" to tr("Všechny", "All"),
    )

private fun filterIcon(k: String): ImageVector? = IDEA_STATUS.firstOrNull { it.key == k }?.icon

private val HEART = Color(0xFFE91E63)

private fun statusColor(s: String) = when (s) {
    "planned" -> Color(0xFF42A5F5)
    "progress" -> Color(0xFFFFA000)
    "done" -> Color(0xFF43A047)
    "declined" -> Color(0xFFE57373)
    else -> Color(0xFF26A69A)
}

/** Nápověda pro neověřené účty (číst může každý, psát jen ověřený). */
private val writeHint: String
    get() = tr(
        "Přidávat nápady, lajkovat a komentovat můžou ověřené účty – Nastavení → Účet.",
        "Only verified accounts can add ideas, like and comment – Settings → Account.",
    )

private fun ago(iso: String?): String =
    iso?.let { runCatching { agoLabel(Instant.parse(it).toEpochMilli()) }.getOrNull() } ?: ""

@Composable
private fun StatusChip(status: String) {
    val st = IDEA_STATUS.firstOrNull { it.key == status } ?: IDEA_STATUS[0]
    val c = statusColor(status)
    Row(
        Modifier
            .background(c.copy(alpha = 0.18f), CircleShape)
            .border(1.dp, c.copy(alpha = 0.6f), CircleShape)
            .padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(st.icon, null, Modifier.size(14.dp), tint = c)
        Spacer(Modifier.width(4.dp))
        Text(st.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Srdíčko s počtem lajků – při ťuknutí poskočí. */
@Composable
private fun VoteButton(votes: Int, voted: Boolean, big: Boolean = false, locked: Boolean = false, onClick: (() -> Unit)?) {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .size(if (big) 70.dp else 56.dp, if (big) 74.dp else 62.dp)
            .alpha(if (locked) 0.55f else 1f)
            .clip(shape)
            .background(if (voted) HEART.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.22f))
            .border(1.dp, if (voted) HEART.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.55f), shape)
            .then(
                if (onClick != null && locked) Modifier.clickable(onClick = onClick)
                else if (onClick != null) Modifier.clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch {
                        scale.snapTo(0.6f)
                        scale.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = 500f))
                    }
                    onClick()
                } else Modifier,
            )
            .semantics { contentDescription = (if (voted) tr("Odebrat lajk", "Remove like") else tr("Dát lajk", "Like")) + ", $votes" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            if (voted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            null,
            tint = if (voted) HEART else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (big) 28.dp else 24.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        )
        Text("$votes", style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IdeaCard(idea: Idea, onOpen: () -> Unit, onVote: (() -> Unit)?, showLang: Boolean = false, locked: Boolean = false) {
    GlassCard(Modifier.fillMaxWidth().alpha(if (idea.hidden) 0.6f else 1f), onClick = onOpen) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            VoteButton(idea.votes, idea.voted, locked = locked, onClick = onVote)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(idea.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (idea.body.isNotBlank()) {
                    Text(
                        idea.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(idea.status)
                    if (showLang) {
                        Spacer(Modifier.width(6.dp))
                        LangBadge(idea.lang)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.ChatBubbleOutline, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        " ${idea.comments} · ${idea.author}${if (idea.mine) tr(" (ty)", " (you)") else ""} · ${ago(idea.createdAt)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (idea.hidden) Text(tr("skryto – vidíš jen jako admin", "hidden – only you as admin can see it"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Malé označení jazyka příspěvku (jen když se zobrazují oba jazyky). */
@Composable
private fun LangBadge(lang: String) {
    Text(
        if (lang == "en") "EN" else "CZ",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** Přepínač jazyka psaného příspěvku CZ / EN. */
@Composable
private fun PostLangToggle(lang: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Jazyk příspěvku", "Post language"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        listOf("cs" to "CZ", "en" to "EN").forEach { (code, label) ->
            Spacer(Modifier.width(6.dp))
            FilterChip(lang == code, { onChange(code) }, label = { Text(label, fontWeight = FontWeight.Bold) })
        }
    }
}

@Composable
private fun LoadingBox() = Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = OnOcean) }

@Composable
private fun ErrorCard(error: String, onRetry: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
        Column(Modifier.padding(16.dp)) {
            IconLine(Icons.Rounded.Warning, error, style = MaterialTheme.typography.bodyMedium, tint = WarnColor)
            Spacer(Modifier.height(10.dp))
            GlassButton(onClick = onRetry, tint = MaterialTheme.colorScheme.primary) { Text(tr("Zkusit znovu", "Try again")) }
        }
    }
}

// ---------------------------------------------------------------- seznam

/** Seznam nápadů v záložce Komunita: řazení, filtr podle stavu, lajky přímo v seznamu. */
@Composable
fun IdeasPane(refreshKey: Int, onOpen: (Long) -> Unit) {
    val api = AppGraph.api
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf("open") }
    var ideas by remember { mutableStateOf<List<Idea>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val langs = settings?.contentLangs
    val canWrite = settings?.verified == true

    LaunchedEffect(refreshKey, sort, filter, tick, langs) {
        if (langs == null) return@LaunchedEffect // nastavení se ještě načítá
        try {
            ideas = api.ideas(SORTS[sort].first, filter)
            error = null
        } catch (e: Exception) {
            error = e.friendly()
        }
    }

    fun vote(idea: Idea) {
        if (!canWrite) {
            Toast.makeText(context, writeHint, Toast.LENGTH_LONG).show()
            return
        }
        val on = !idea.voted
        fun patch(f: (Idea) -> Idea) { ideas = ideas?.map { if (it.id == idea.id) f(it) else it } }
        patch { it.copy(voted = on, votes = (it.votes + if (on) 1 else -1).coerceAtLeast(0)) }
        scope.launch {
            try {
                val r = api.voteIdea(idea.id, on)
                patch { it.copy(voted = r.voted, votes = r.votes) }
            } catch (e: Exception) {
                patch { it.copy(voted = idea.voted, votes = idea.votes) }
                Toast.makeText(context, e.friendly(), Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        GlassSegmented(SORTS.map { it.second }, sort, { sort = it }, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(FILTERS, key = { it.first }) { (k, label) ->
                FilterChip(
                    selected = filter == k,
                    onClick = { filter = k },
                    label = { Text(label) },
                    leadingIcon = filterIcon(k)?.let { ic -> { Icon(ic, null, Modifier.size(16.dp), tint = OnOcean) } },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White.copy(alpha = 0.10f),
                        labelColor = OnOcean,
                        selectedContainerColor = Color.White.copy(alpha = 0.30f),
                        selectedLabelColor = OnOcean,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true, selected = filter == k,
                        borderColor = OnOceanMuted.copy(alpha = 0.5f), selectedBorderColor = Color.White.copy(alpha = 0.7f),
                    ),
                )
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val list = ideas
            if (settings != null && !canWrite) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                        VerifyHint(Modifier.padding(14.dp), text = writeHint, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            when {
                list == null && error == null -> item { LoadingBox() }
                list == null -> item { ErrorCard(error ?: "") { tick++ } }
                list.isEmpty() -> item {
                    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                        Text(
                            if (filter == "open" || filter == "all") tr("Zatím tu žádný nápad není – buď první!\nCo by Akvárko mělo umět?", "No ideas here yet – be the first!\nWhat should Aquarko be able to do?")
                            else tr("V tomhle stavu zatím nic není.", "Nothing in this state yet."),
                            Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                else -> {
                    item {
                        Text(
                            tr("Co má nejvíc lajků, to přijde na řadu dřív. Lajkuj, komentuj, přidávej!", "The most liked ideas come first. Like, comment, add!"),
                            style = MaterialTheme.typography.labelMedium, color = OnOceanMuted,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                    val both = langs == "cs,en"
                    items(list, key = { it.id }) { idea ->
                        IdeaCard(idea, onOpen = { onOpen(idea.id) }, onVote = { vote(idea) }, showLang = both, locked = !canWrite)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- detail

@Composable
fun IdeaDetailScreen(ideaId: Long, onBack: () -> Unit) {
    val api = AppGraph.api
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val isAdmin = settings?.isAdmin == true
    val canWrite = settings?.verified == true
    var detail by remember { mutableStateOf<IdeaDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, suspend () -> Unit>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    fun act(block: suspend () -> Unit) {
        scope.launch {
            try { block() } catch (e: Exception) { Toast.makeText(context, e.friendly(), Toast.LENGTH_LONG).show() }
        }
    }

    LaunchedEffect(ideaId, tick) {
        try {
            detail = api.idea(ideaId)
            error = null
        } catch (e: Exception) {
            error = e.friendly()
        }
        NotificationManagerCompat.from(context).cancel(Notifications.ID_IDEAS)
        NotificationManagerCompat.from(context).cancel(Notifications.ID_ADMIN_IDEAS)
    }

    val idea = detail?.idea
    GlassPage(
        title = tr("Nápad", "Idea"),
        onBack = onBack,
        backIcon = Icons.AutoMirrored.Filled.ArrowBack,
        actions = {
            if (idea != null && (idea.mine || isAdmin)) {
                GlassIconButton(Icons.Default.Delete, tr("Smazat nápad", "Delete idea"), {
                    confirm = tr("Smazat nápad „${idea.title}“ i s lajky a komentáři?", "Delete the idea “${idea.title}” with its likes and comments?") to suspend {
                        api.deleteIdea(idea.id)
                        Toast.makeText(context, tr("Nápad smazán", "Idea deleted"), Toast.LENGTH_SHORT).show()
                        onBack()
                    }
                })
            }
        },
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            LazyColumn(
                Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val d = detail
                when {
                    d == null && error == null -> item { LoadingBox() }
                    d == null -> item { ErrorCard(error ?: "") { tick++ } }
                    else -> {
                        item {
                            IdeaHeader(d.idea, locked = !canWrite) {
                                if (!canWrite) {
                                    Toast.makeText(context, writeHint, Toast.LENGTH_LONG).show()
                                    return@IdeaHeader
                                }
                                val on = !d.idea.voted
                                detail = d.copy(idea = d.idea.copy(voted = on, votes = (d.idea.votes + if (on) 1 else -1).coerceAtLeast(0)))
                                act {
                                    val r = api.voteIdea(d.idea.id, on)
                                    detail = detail?.let { it.copy(idea = it.idea.copy(voted = r.voted, votes = r.votes)) }
                                }
                            }
                        }
                        if (isAdmin) item { AdminIdeaPanel(d.idea) { st, note, hidden -> act { detail = api.adminUpdateIdea(d.idea.id, st, note, hidden) } } }
                        item { OceanSectionTitle(tr("Komentáře", "Comments") + " (${d.idea.comments})") }
                        if (d.comments.isEmpty()) {
                            item { Text(tr("Zatím bez komentářů – napiš první.", "No comments yet – write the first one."), color = OnOceanMuted, modifier = Modifier.padding(start = 6.dp)) }
                        }
                        items(d.comments, key = { it.id }) { c ->
                            CommentItem(
                                c, isAdmin,
                                onDelete = { confirm = tr("Smazat komentář?", "Delete comment?") to suspend { detail = api.deleteComment(c.id) } },
                                onHide = { act { detail = api.adminHideComment(c.id, !c.hidden) } },
                            )
                        }
                    }
                }
            }
            if (idea != null && settings != null && !canWrite) {
                GlassCard(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = LocalNavInset.current + 8.dp),
                    style = GlassStyle.Light,
                    shape = RoundedCornerShape(28.dp),
                ) {
                    VerifyHint(
                        Modifier.padding(16.dp),
                        text = tr("Komentovat můžou ověřené účty – Nastavení → Účet.", "Only verified accounts can comment – Settings → Account."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (idea != null && canWrite) {
                GlassCard(
                    Modifier.padding(start = 12.dp, end = 12.dp, bottom = LocalNavInset.current + 8.dp),
                    style = GlassStyle.Light,
                    shape = RoundedCornerShape(28.dp),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            text, { text = it.take(1500) }, Modifier.weight(1f),
                            placeholder = { Text(if (isAdmin) tr("Komentář jako Admin…", "Comment as Admin…") else tr("Napiš komentář…", "Write a comment…")) },
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        )
                        IconButton(
                            enabled = text.isNotBlank() && !sending,
                            onClick = {
                                sending = true
                                scope.launch {
                                    try {
                                        detail = api.commentIdea(idea.id, text.trim())
                                        text = ""
                                        listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.friendly(), Toast.LENGTH_LONG).show()
                                    } finally {
                                        sending = false
                                    }
                                }
                            },
                        ) {
                            if (sending) CircularProgressIndicator(Modifier.size(22.dp)) else Icon(Icons.AutoMirrored.Filled.Send, tr("Odeslat komentář", "Send comment"))
                        }
                    }
                }
            }
        }
    }

    confirm?.let { (msg, action) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(tr("Opravdu?", "Are you sure?")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { confirm = null; act(action) }) { Text(tr("Smazat", "Delete")) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr("Zrušit", "Cancel")) } },
        )
    }
}

@Composable
private fun IdeaHeader(idea: Idea, locked: Boolean, onVote: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Hero) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                VoteButton(idea.votes, idea.voted, big = true, locked = locked, onClick = onVote)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(idea.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    StatusChip(idea.status)
                    Text(
                        "${idea.author}${if (idea.mine) tr(" (ty)", " (you)") else ""} · ${ago(idea.createdAt)}",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            if (idea.body.isNotBlank()) Text(idea.body, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 14.dp))
            idea.adminNote?.takeIf { it.isNotBlank() }?.let { note ->
                Column(
                    Modifier.padding(top = 14.dp).fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                ) {
                    IconLine(Icons.Rounded.Shield, tr("Poznámka admina", "Admin note"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, tint = MaterialTheme.colorScheme.primary)
                    Text(note, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (idea.hidden) {
                Text(tr("Nápad je skrytý – vidíš ho jen jako admin.", "This idea is hidden – only you as admin can see it."), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminIdeaPanel(idea: Idea, onUpdate: (status: String?, note: String?, hidden: Boolean?) -> Unit) {
    var note by rememberSaveable(idea.id) { mutableStateOf(idea.adminNote ?: "") }
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = Color(0x22FFC107)) {
        Column(Modifier.padding(14.dp)) {
            IconLine(Icons.Rounded.Shield, tr("Správa nápadu", "Manage idea"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                IDEA_STATUS.forEach { st ->
                    FilterChip(idea.status == st.key, { if (idea.status != st.key) onUpdate(st.key, null, null) }, label = { Text(st.label) }, leadingIcon = { Icon(st.icon, null, Modifier.size(16.dp)) })
                }
            }
            OutlinedTextField(
                note, { note = it.take(500) }, Modifier.fillMaxWidth().padding(top = 4.dp),
                label = { Text(tr("Poznámka pro komunitu", "Note for the community")) }, maxLines = 4,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                GlassButton(onClick = { onUpdate(null, note.trim(), null) }, tint = MaterialTheme.colorScheme.primary, height = 44.dp) { Text(tr("Uložit poznámku", "Save note")) }
                OutlinedButton(onClick = { onUpdate(null, null, !idea.hidden) }) { Text(if (idea.hidden) tr("Zobrazit", "Show") else tr("Skrýt", "Hide")) }
            }
        }
    }
}

@Composable
private fun CommentItem(c: IdeaComment, isAdmin: Boolean, onDelete: () -> Unit, onHide: () -> Unit) {
    if (c.isSystem) {
        Text(
            "— ${c.body} · ${ago(c.createdAt)} —",
            style = MaterialTheme.typography.labelMedium, color = OnOceanMuted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        )
        return
    }
    GlassCard(
        Modifier.fillMaxWidth().alpha(if (c.hidden) 0.5f else 1f),
        style = GlassStyle.Light,
        tint = if (c.isAdmin) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Unspecified,
    ) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (c.isAdmin) "Admin" else c.author + if (c.mine) tr(" (ty)", " (you)") else "",
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (c.isAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    " · ${ago(c.createdAt)}" + if (c.hidden) tr(" · skryto", " · hidden") else "",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (isAdmin && !c.isAdmin) TextButton(onClick = onHide) { Text(if (c.hidden) tr("Zobrazit", "Show") else tr("Skrýt", "Hide"), style = MaterialTheme.typography.labelSmall) }
                if (c.mine || isAdmin) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) { Icon(Icons.Outlined.Delete, tr("Smazat komentář", "Delete comment"), Modifier.size(18.dp)) }
                } else {
                    Spacer(Modifier.height(40.dp))
                }
            }
            Text(c.body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 10.dp))
        }
    }
}

// ---------------------------------------------------------------- nový nápad

@Composable
fun NewIdeaScreen(onBack: () -> Unit, onOpenIdea: (Long) -> Unit) {
    val api = AppGraph.api
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var lang by rememberSaveable { mutableStateOf(AppLang.code) }
    var sending by remember { mutableStateOf(false) }
    var similar by remember { mutableStateOf<List<Idea>>(emptyList()) }
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val canWrite = settings?.verified == true
    val valid = title.trim().length >= 4

    // podobné nápady už při psaní – ať místo duplicity stačí lajk
    LaunchedEffect(title) {
        val t = title.trim()
        if (t.length < 4) {
            similar = emptyList()
            return@LaunchedEffect
        }
        delay(450)
        similar = runCatching { api.ideas("top", "all", t) }.getOrDefault(emptyList()).take(3)
    }

    GlassPage(title = tr("Nový nápad", "New idea"), onBack = onBack, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, LocalNavInset.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                    Text(
                        tr(
                            "Co by Akvárko mělo umět? Napiš krátký výstižný nadpis – ostatní ho pak snáz najdou a lajknou. " +
                                "Co má nejvíc lajků, přijde na řadu dřív.",
                            "What should Aquarko be able to do? Write a short, clear title – others will find and like it more easily. " +
                                "The most liked ideas come first.",
                        ),
                        Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            title, { title = it.replace("\n", " ").take(100) }, Modifier.fillMaxWidth(),
                            label = { Text(tr("Nadpis", "Title")) },
                            placeholder = { Text(tr("např. Připomínka výměny vody", "e.g. Water change reminder")) },
                            singleLine = true,
                            supportingText = { Text("${title.length}/100") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        )
                        OutlinedTextField(
                            body, { body = it.take(2000) }, Modifier.fillMaxWidth().padding(top = 4.dp),
                            label = { Text(tr("Popis (nepovinné)", "Description (optional)")) },
                            placeholder = { Text(tr("Jak by to mělo fungovat a proč by se to hodilo…", "How should it work and why would it help…")) },
                            minLines = 4, maxLines = 10,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        )
                        PostLangToggle(lang, { lang = it }, Modifier.padding(top = 8.dp))
                    }
                }
            }
            if (settings != null && !canWrite) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                        VerifyHint(Modifier.padding(14.dp), text = writeHint, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (similar.isNotEmpty()) {
                item { OceanSectionTitle(tr("Podobné nápady – možná stačí lajk", "Similar ideas – maybe a like is enough")) }
                items(similar, key = { it.id }) { idea -> IdeaCard(idea, onOpen = { onOpenIdea(idea.id) }, onVote = null) }
            }
            item {
                GlassButton(
                    onClick = {
                        sending = true
                        scope.launch {
                            try {
                                val d = api.createIdea(title.trim(), body.trim(), lang)
                                Toast.makeText(context, tr("Díky! Nápad je venku.", "Thanks! Your idea is out."), Toast.LENGTH_SHORT).show()
                                onOpenIdea(d.idea.id)
                            } catch (e: ApiException) {
                                Toast.makeText(context, e.friendly(), Toast.LENGTH_LONG).show()
                                if (e.error == "duplicate") e.ideaId?.let(onOpenIdea)
                            } catch (e: Exception) {
                                Toast.makeText(context, e.friendly(), Toast.LENGTH_LONG).show()
                            } finally {
                                sending = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = valid && !sending && canWrite,
                    tint = MaterialTheme.colorScheme.primary,
                    height = 56.dp,
                ) {
                    if (!sending) { Icon(Icons.Rounded.Lightbulb, null); Spacer(Modifier.width(6.dp)) }
                    Text(if (sending) tr("Odesílám…", "Sending…") else tr("Přidat nápad", "Add idea"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
