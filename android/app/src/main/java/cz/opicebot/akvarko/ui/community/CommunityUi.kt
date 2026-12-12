package cz.opicebot.akvarko.ui.community

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbsUpDown
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.BuildConfig
import cz.opicebot.akvarko.compat.StockItem
import cz.opicebot.akvarko.data.CommunitySimilar
import cz.opicebot.akvarko.data.CommunitySpecies
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.data.TemperVotes
import cz.opicebot.akvarko.data.friendly
import cz.opicebot.akvarko.i18n.plural
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.BadColor
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.OkColor
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.WarnColor
import cz.opicebot.akvarko.ui.aquarium.openLink
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.species.SpeciesImage
import kotlinx.coroutines.launch

/*
 * Komunitní mapa v appce: anonymní součty z ostatních akvárií + vlastní hodnocení.
 * Počty pod 3 lidi server vůbec nepošle (null), takže tu nikdy nejde poznat konkrétního chovatele.
 */

private val TEMPERS = listOf("calm", "semi", "aggressive")

private fun temperLabel(t: String) = when (t) {
    "calm" -> tr("klidný", "calm")
    "semi" -> tr("občas agresivní", "sometimes aggressive")
    else -> tr("agresivní", "aggressive")
}

private fun temperIcon(t: String): ImageVector = when (t) {
    "calm" -> Icons.Rounded.SentimentSatisfied
    "semi" -> Icons.Rounded.SentimentNeutral
    else -> Icons.Rounded.SentimentVeryDissatisfied
}

private fun temperColor(t: String) = when (t) {
    "calm" -> OkColor
    "semi" -> WarnColor
    else -> BadColor
}

private fun pairKey(a: String, b: String) = if (a < b) "$a|$b" else "$b|$a"

// ---------------------------------------------------------------- detail druhu

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeciesCommunitySection(species: Species, onOpenSpecies: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val canRate = settings?.verified == true
    var data by remember(species.id) { mutableStateOf<CommunitySpecies?>(null) }
    var error by remember(species.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(species.id) {
        runCatching { AppGraph.api.communitySpecies(species.id) }
            .onSuccess { data = it; error = null }
            .onFailure { error = it.friendly() }
    }

    SectionTitle(tr("Komunita", "Community"))
    GlassCard(Modifier.fillMaxWidth().animateContentSize(), style = GlassStyle.Light) {
        Column(Modifier.padding(16.dp)) {
            val d = data
            when {
                d == null && error != null -> Text(error!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                d == null -> Loading()
                else -> {
                    IconLine(
                        Icons.Rounded.Groups,
                        d.keepers?.let { n -> tr("Chová ho $n ${plural(n, "člověk", "lidé", "lidí", "", "")} v Akvárku.", "$n Aquarko ${plural(n, "", "", "", "user keeps", "users keep")} it.") }
                            ?: tr("Zatím ho chovají méně než 3 lidé, kteří přispívají do mapy.", "Fewer than 3 contributing keepers have it so far."),
                        style = MaterialTheme.typography.bodyMedium,
                        tint = MaterialTheme.colorScheme.primary,
                    )

                    Label(tr("Jak se u lidí chová", "How it behaves for people"))
                    if (d.temper.total == 0) {
                        Text(tr("Zatím nikdo nehodnotil – buď první.", "No votes yet – be the first."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        TemperBars(d.temper)
                    }

                    Label(tr("Jaký je u tebe?", "What is it like for you?"))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TEMPERS.forEach { t ->
                            val on = d.mine.temper == t
                            Pill(
                                selected = on,
                                color = temperColor(t),
                                enabled = canRate,
                                onClick = {
                                    val new = if (on) null else t
                                    val before = d
                                    data = d.copy(mine = d.mine.copy(temper = new))
                                    scope.launch {
                                        runCatching { AppGraph.api.rateTemper(species.id, new) }
                                            .onSuccess { data = it }
                                            .onFailure { data = before; Toast.makeText(context, it.friendly(), Toast.LENGTH_LONG).show() }
                                    }
                                },
                            ) {
                                Icon(temperIcon(t), null, Modifier.size(18.dp), tint = if (on) Color.White else temperColor(t))
                                Spacer(Modifier.width(6.dp))
                                Text(temperLabel(t), style = MaterialTheme.typography.labelLarge, color = if (on) Color.White else Color.Unspecified)
                            }
                        }
                    }
                    if (settings != null && !canRate) VerifyHint(Modifier.padding(top = 8.dp))

                    val kept = d.partners.filter { it.users != null }.take(6)
                    if (kept.isNotEmpty()) {
                        Label(tr("Nejčastěji chovaný spolu s", "Most often kept with"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            kept.forEach { p ->
                                val other = AppGraph.species[p.id] ?: return@forEach
                                SpeciesPill(other, "${other.shortName} · ${p.users}") { onOpenSpecies(other.id) }
                            }
                        }
                    }

                    val rated = d.partners.filter { it.rated > 0 }.sortedByDescending { it.rated }.take(8)
                    if (rated.isNotEmpty()) {
                        Label(tr("Zkušenosti lidí", "People’s experience"))
                        rated.forEach { p ->
                            val other = AppGraph.species[p.id] ?: return@forEach
                            Row(Modifier.fillMaxWidth().clickable { onOpenSpecies(other.id) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                SpeciesImage(other.id, Modifier.size(30.dp).clip(CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Text(other.shortName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                ExpBadges(p.good, p.mixed, p.bad)
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconLine(
                            Icons.Rounded.Lock,
                            tr("Anonymní – ostatní vidí jen součty.", "Anonymous – others only see totals."),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { openLink(context, BuildConfig.WEB_BASE + "mapa#" + species.id) }) {
                            Icon(Icons.Rounded.Hub, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Mapa", "Map"))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- detail akvária

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TankCommunitySection(items: List<StockItem>, onOpenSpecies: (String) -> Unit) {
    val ids = remember(items) { items.map { it.species.id }.distinct().sorted() }
    if (ids.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = null)
    val canRate = settings?.verified == true
    var data by remember(ids) { mutableStateOf<CommunitySimilar?>(null) }
    var error by remember(ids) { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(ids, reload) {
        runCatching { AppGraph.api.communitySimilar(ids) }
            .onSuccess { data = it; error = null }
            .onFailure { if (data == null) error = it.friendly() }
    }

    SectionTitle(tr("Komunita", "Community"))
    GlassCard(Modifier.fillMaxWidth().animateContentSize(), style = GlassStyle.Light) {
        Column(Modifier.padding(16.dp)) {
            val d = data
            when {
                d == null && error != null -> Text(error!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                d == null -> Loading()
                else -> {
                    val n = d.usersSimilar
                    IconLine(
                        Icons.Rounded.Groups,
                        if (n != null) tr("Podobnou osádku má dalších $n ${plural(n, "člověk", "lidé", "lidí", "", "")}.", "$n other ${plural(n, "", "", "", "person keeps", "people keep")} a similar mix.")
                        else tr("Podobnou osádku zatím nemají aspoň 3 další lidé.", "Fewer than 3 other people keep a similar mix so far."),
                        style = MaterialTheme.typography.bodyMedium,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    d.usersExact?.let { e ->
                        Text(
                            tr("Úplně stejné druhy má $e ${plural(e, "člověk", "lidé", "lidí", "", "")}.", "$e ${plural(e, "", "", "", "person has", "people have")} exactly the same species."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 26.dp, top = 2.dp),
                        )
                    }
                    val adds = d.additions.mapNotNull { a -> AppGraph.species[a.id]?.let { it to a.users } }.take(5)
                    if (adds.isNotEmpty()) {
                        Label(tr("Lidé k tomu často přidávají", "People often add"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            adds.forEach { (s, users) -> SpeciesPill(s, "${s.shortName} · $users") { onOpenSpecies(s.id) } }
                        }
                    }

                    if (ids.size >= 2) {
                        Label(tr("Jak se ti spolu snáší?", "How do they get along for you?"))
                        if (settings != null && !canRate) VerifyHint(Modifier.padding(bottom = 4.dp))
                        val pairs = buildList { for (i in ids.indices) for (j in i + 1 until ids.size) add(ids[i] to ids[j]) }.take(15)
                        pairs.forEach { (a, b) ->
                            val sa = AppGraph.species[a] ?: return@forEach
                            val sb = AppGraph.species[b] ?: return@forEach
                            val key = pairKey(a, b)
                            val mine = d.mine[key]
                            val exp = d.pairs.firstOrNull { pairKey(it.a, it.b) == key }
                            PairRow(sa, sb, mine, exp?.good ?: 0, exp?.mixed ?: 0, exp?.bad ?: 0, enabled = canRate) { value ->
                                val new = if (mine == value) null else value
                                val before = d
                                data = d.copy(mine = if (new == null) d.mine - key else d.mine + (key to new))
                                scope.launch {
                                    runCatching { AppGraph.api.ratePair(a, b, new) }
                                        .onSuccess { reload++ }
                                        .onFailure { data = before; Toast.makeText(context, it.friendly(), Toast.LENGTH_LONG).show() }
                                }
                            }
                        }
                    }

                    val s = settings
                    if (s != null && !(s.shareStats && s.verified)) {
                        Text(
                            if (s.verified) tr(
                                "Tvoje akvárium se do počtů nezapočítává. Zapnout můžeš v Nastavení → Přispívat do komunitní mapy.",
                                "Your aquarium isn’t counted. Turn it on in Settings → Contribute to the community map.",
                            ) else tr(
                                "Tvoje akvárium se do počtů nezapočítává. Přispívat můžou ověřené účty – Nastavení → Účet.",
                                "Your aquarium isn’t counted. Only verified accounts can contribute – Settings → Account.",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconLine(
                            Icons.Rounded.Lock,
                            tr("Hodnocení je anonymní.", "Ratings are anonymous."),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { openLink(context, BuildConfig.WEB_BASE + "mapa#" + ids.first()) }) {
                            Icon(Icons.Rounded.Hub, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Komunitní mapa", "Community map"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PairRow(a: Species, b: Species, mine: Int?, good: Int, mixed: Int, bad: Int, enabled: Boolean, onRate: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(52.dp).height(32.dp)) {
                SpeciesImage(a.id, Modifier.size(32.dp).clip(CircleShape).border(1.5.dp, Color.White, CircleShape))
                SpeciesImage(b.id, Modifier.offset(x = 20.dp).size(32.dp).clip(CircleShape).border(1.5.dp, Color.White, CircleShape))
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("${a.shortName} + ${b.shortName}", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (good + mixed + bad > 0) ExpBadges(good, mixed, bad)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RateButton(Icons.Rounded.ThumbUp, tr("v pohodě", "fine"), OkColor, mine == 1, enabled, Modifier.weight(1f)) { onRate(1) }
            RateButton(Icons.Rounded.ThumbsUpDown, tr("občas potíže", "some trouble"), WarnColor, mine == 0, enabled, Modifier.weight(1f)) { onRate(0) }
            RateButton(Icons.Rounded.ThumbDown, tr("špatně", "bad"), BadColor, mine == -1, enabled, Modifier.weight(1f)) { onRate(-1) }
        }
    }
}

@Composable
private fun RateButton(icon: ImageVector, label: String, color: Color, selected: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (selected) 1f else 0.96f, label = "rate")
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) color.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = if (selected) 1f else 0.45f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size((16 * scale).dp), tint = if (selected) Color.White else color)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else Color.Unspecified, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ExpBadges(good: Int, mixed: Int, bad: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (good > 0) Badge(Icons.Rounded.ThumbUp, good, OkColor)
        if (mixed > 0) Badge(Icons.Rounded.ThumbsUpDown, mixed, WarnColor)
        if (bad > 0) Badge(Icons.Rounded.ThumbDown, bad, BadColor)
    }
}

@Composable
private fun Badge(icon: ImageVector, n: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = color)
        Spacer(Modifier.width(3.dp))
        Text("$n", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun TemperBars(v: TemperVotes) {
    Column(Modifier.fillMaxWidth()) {
        TEMPERS.forEach { t ->
            val n = when (t) { "calm" -> v.calm; "semi" -> v.semi; else -> v.aggressive }
            val frac by animateFloatAsState(if (v.total > 0) n.toFloat() / v.total else 0f, label = "bar")
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(temperLabel(t), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(128.dp))
                Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(CircleShape).background(temperColor(t)))
                }
                Text("$n", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(30.dp).padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun Pill(selected: Boolean, color: Color, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(if (selected) color.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = if (selected) 1f else 0.5f), CircleShape)
            .clickable(enabled = enabled) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun SpeciesPill(s: Species, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 3.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpeciesImage(s.id, Modifier.size(26.dp).clip(CircleShape))
        Spacer(Modifier.width(7.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Krátká nápověda u zamčených komunitních akcí (zápis smí jen ověřený účet, čtení je veřejné).
 * Použitelné i jinde (nápady, knihovna ryb).
 */
@Composable
fun VerifyHint(
    modifier: Modifier = Modifier,
    text: String = tr("Hodnotit můžou ověřené účty – Nastavení → Účet.", "Only verified accounts can rate – Settings → Account."),
    style: TextStyle = MaterialTheme.typography.labelMedium,
) {
    IconLine(
        Icons.Rounded.VerifiedUser,
        text,
        modifier = modifier,
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        tint = WarnColor,
    )
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
}

@Composable
private fun Loading() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(tr("Načítám…", "Loading…"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
