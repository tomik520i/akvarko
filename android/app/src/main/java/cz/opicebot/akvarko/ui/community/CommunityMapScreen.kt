package cz.opicebot.akvarko.ui.community

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbsUpDown
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp as lerpF
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.Compatibility
import cz.opicebot.akvarko.compat.PairVerdict
import cz.opicebot.akvarko.data.CommEdge
import cz.opicebot.akvarko.data.CommMap
import cz.opicebot.akvarko.data.CommunityMapCache
import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.data.SpeciesData
import cz.opicebot.akvarko.data.TemperVotes
import cz.opicebot.akvarko.data.communityMap
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.groupName
import cz.opicebot.akvarko.i18n.num
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.SectionTitle
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassIconButton
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.OnOceanMuted
import cz.opicebot.akvarko.ui.species.SpeciesImage
import cz.opicebot.akvarko.ui.species.SpeciesImages
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Komunitní mapa soužití – nativní port webové mapy (mapa.js): pravidla z Compatibility.pair,
 * radiální rozložení v pásmech (hodí se / opatrně / nehodí se) a anonymní data komunity z `GET community/map`.
 */

/** Otevře komunitní mapu (null = výchozí druh, jinak předvybraný druh). Dodává AppNav. */
val LocalOpenMap = staticCompositionLocalOf<(String?) -> Unit> { {} }

private val GoodBand = Color(0xFF3CC49A)
private val CareBand = Color(0xFFF1B84B)
private val BadBand = Color(0xFFEF6F6C)
private val ExpKeep = Color(0xFF4F9DDE)

private fun bandColor(l: Int) = when (l) { 0 -> GoodBand; 1 -> CareBand; else -> BadBand }
private fun bandName(l: Int) = when (l) {
    0 -> tr("Hodí se k sobě", "Good matches")
    1 -> tr("Jde to, ale opatrně", "Possible, with care")
    else -> tr("Nehodí se", "Not compatible")
}
private fun bandIcon(l: Int): ImageVector = when (l) { 0 -> Icons.Rounded.CheckCircle; 1 -> Icons.Rounded.Warning; else -> Icons.Rounded.Block }

private fun expColor(e: CommEdge): Color {
    val total = e.rated
    if (total == 0) return ExpKeep
    val score = (e.good - e.bad).toFloat() / total
    return if (score > 0.3f) GoodBand else if (score < -0.3f) BadBand else CareBand
}

// ---------------------------------------------------------------- rozložení (port layout() z mapa.js)

private class Rel(val s: Species, val v: PairVerdict)
private class Ring(val lvl: Int, val r: Float)
private class MapLayout(
    val center: Species,
    val rel: List<Rel>,
    val bands: List<List<Rel>>,
    val pos: Map<String, Offset>,
    val rings: List<Ring>,
    val maxR: Float,
) {
    val span get() = maxR * 2 + 10
}

private fun buildLayout(center: Species, all: List<Species>): MapLayout {
    val rel = all.filter { it.id != center.id }.map { Rel(it, Compatibility.pair(center, it)) }
    val bands = List(3) { lvl ->
        rel.filter { it.v.level == lvl }.sortedWith(compareBy<Rel>({ it.s.group.lowercase() }, { it.s.name.lowercase() }))
    }
    val pos = HashMap<String, Offset>()
    pos[center.id] = Offset.Zero
    val rings = ArrayList<Ring>()
    var next = 92f
    bands.forEachIndexed { lvl, band ->
        val n = band.size
        if (n == 0) return@forEachIndexed
        val r = max(next, n * 17.5f / (2f * PI.toFloat()))
        val off = -PI / 2 + lvl * 0.35
        band.forEachIndexed { i, o ->
            val a = off + i.toDouble() / n * PI * 2
            val rr = if (n > 14) r + (i % 2) * 27 else r + 13
            pos[o.s.id] = Offset((cos(a) * rr).toFloat(), (sin(a) * rr).toFloat())
        }
        rings += Ring(lvl, r + 13)
        next = r + 27 + 46
    }
    val maxR = if (rings.isNotEmpty()) rings.last().r + 34 else 120f
    return MapLayout(center, rel, bands, pos, rings, maxR)
}

private fun noMotionSetting(context: android.content.Context) =
    android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

// ---------------------------------------------------------------- obrazovka

@Composable
fun CommunityMapScreen(startSid: String?, onBack: () -> Unit, onOpenSpecies: (String) -> Unit) {
    val context = LocalContext.current
    val data by AppGraph.species.state.collectAsStateWithLifecycle()
    val all = data.all
    val noMotion = remember { noMotionSetting(context) }

    var centerId by rememberSaveable(startSid) {
        mutableStateOf(startSid?.takeIf { s -> all.any { it.id == s } } ?: "paracheirodon-innesi")
    }
    val center = all.firstOrNull { it.id == centerId } ?: all.firstOrNull() ?: return
    var peekId by remember { mutableStateOf<String?>(null) }
    var picker by remember { mutableStateOf(false) }

    var comm by remember { mutableStateOf(CommunityMapCache.data) }
    var commError by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload) {
        if (comm != null && reload == 0) return@LaunchedEffect
        commError = false
        runCatching { AppGraph.api.communityMap(force = reload > 0) }
            .onSuccess { comm = it }
            .onFailure { if (comm == null) commError = true }
    }

    val lang = AppLang.code
    val layout = remember(center.id, all, lang) { buildLayout(center, all) }
    val images = remember { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(layout) {
        for (id in listOf(layout.center.id) + layout.rel.map { it.s.id }) {
            if (images.containsKey(id)) continue
            (SpeciesImages.cached(id) ?: SpeciesImages.load(context, id))?.let { images[id] = it }
        }
    }

    fun pick(id: String) {
        if (id != centerId) { centerId = id; peekId = null }
    }

    GlassPage(
        title = tr("Komunitní mapa", "Community map"),
        onBack = onBack,
        backIcon = Icons.AutoMirrored.Filled.ArrowBack,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp),
        ) {
            Text(
                tr(
                    "Vyber druh a uvidíš, s kým se snáší. Barevná pásma počítají pravidla kompatibility z Akvárka, čáry ukazují, co lidé opravdu chovají spolu.",
                    "Pick a species to see who it gets along with. The coloured bands come from Aquarko’s compatibility rules, the lines show what people really keep together.",
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = OnOceanMuted,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            GlassButton(onClick = { picker = true }, modifier = Modifier.fillMaxWidth(), height = 52.dp, horizontalPadding = 8.dp) {
                SpeciesImage(center.id, Modifier.size(36.dp).clip(CircleShape))
                Column(Modifier.weight(1f)) {
                    Text(center.shortName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(center.latin, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.UnfoldMore, tr("Změnit druh", "Change species"))
            }
            Spacer(Modifier.height(12.dp))

            GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
                Column(Modifier.padding(10.dp)) {
                    MapCanvas(layout, comm, images, peekId, noMotion, onTap = { pick(it) }, onLong = { peekId = it })
                    Spacer(Modifier.height(8.dp))
                    Legend()
                    Text(
                        tr(
                            "Ťukni na rybku a mapa se přestaví kolem ní. Podržením zobrazíš detail dvojice, dvěma prsty můžeš přiblížit.",
                            "Tap a fish to re-centre the map around it. Long-press for the pair details, pinch to zoom.",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                    if (comm == null) {
                        Text(
                            if (commError) tr(
                                "Data komunity se teď nepodařilo načíst – mapa ukazuje jen pravidla kompatibility.",
                                "Community data could not be loaded – the map shows the compatibility rules only.",
                            ) else tr("Načítám data komunity…", "Loading community data…"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            val peek = peekId?.let { id -> layout.rel.firstOrNull { it.s.id == id } }
            if (peek != null) {
                Spacer(Modifier.height(12.dp))
                PairCard(center, peek, comm?.edge(center.id, peek.s.id), onCenter = { pick(peek.s.id) }, onDetail = { onOpenSpecies(peek.s.id) }, onClose = { peekId = null })
            }

            SectionTitle(tr("Vybraný druh", "Selected species"))
            FocusCard(center, layout, onOpenSpecies)

            Spacer(Modifier.height(12.dp))
            CommunityCard(center, layout, comm, commError, onRetry = { reload++ }, onPick = { pick(it) })

            SectionTitle(tr("Podrobně", "In detail"))
            layout.bands.forEachIndexed { lvl, band ->
                BandList(lvl, band, comm, center.id, onPick = { pick(it) })
                Spacer(Modifier.height(10.dp))
            }

            comm?.let { c ->
                SectionTitle(tr("Co lidé chovají nejčastěji", "What people keep most"))
                TopCard(c, all, onPick = { pick(it) })
            }

            Spacer(Modifier.height(16.dp))
            val k = comm?.k ?: 3
            Text(
                tr(
                    "Pravidla jsou orientační a vycházejí z běžných chovatelských doporučení – skutečné chování ryb se může lišit. Do mapy přispívají jen ti, kdo si to sami zapnou, a počty pod $k lidi se neukazují.",
                    "The rules are indicative and based on common fishkeeping recommendations – real fish behaviour may differ. Only people who turn it on contribute to the map, and counts below $k people are never shown.",
                ),
                style = MaterialTheme.typography.labelMedium,
                color = OnOceanMuted,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }

    if (picker) {
        SpeciesPickerDialog(all = data, current = center.id, onDismiss = { picker = false }, onPick = { picker = false; pick(it) })
    }
}

// ---------------------------------------------------------------- canvas s mapou

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (l in 0..2) LegendItem(bandColor(l), bandName(l))
        LegendItem(ExpKeep, tr("kroužek = zkušenost komunity", "ring = community experience"))
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(11.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun MapCanvas(
    layout: MapLayout,
    comm: CommMap?,
    images: Map<String, ImageBitmap>,
    peekId: String?,
    noMotion: Boolean,
    onTap: (String) -> Unit,
    onLong: (String) -> Unit,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val primary = MaterialTheme.colorScheme.primary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var shown by remember { mutableStateOf(layout) }
    var from by remember { mutableStateOf(layout.pos) }
    var fromSpan by remember { mutableFloatStateOf(layout.span) }
    val t = remember { Animatable(1f) }
    var moved by remember { mutableStateOf(false) }

    fun posAt(map: Map<String, Offset>, id: String, p: Float): Offset {
        val to = map[id] ?: Offset.Zero
        return lerp(from[id] ?: to, to, p)
    }

    LaunchedEffect(layout) {
        if (layout === shown) return@LaunchedEffect
        val p = t.value
        from = shown.pos.mapValues { (id, _) -> posAt(shown.pos, id, p) }
        fromSpan = lerpF(fromSpan, shown.span, p)
        shown = layout
        zoom = 1f
        pan = Offset.Zero
        if (noMotion) t.snapTo(1f) else {
            t.snapTo(0f)
            t.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
    }

    val onTapState = rememberUpdatedState(onTap)
    val onLongState = rememberUpdatedState(onLong)
    val minNodePx = with(density) { 7.dp.toPx() }
    val maxNodePx = with(density) { 26.dp.toPx() }
    val reachPx = with(density) { 14.dp.toPx() }

    fun nodeRadius(id: String, s: Float): Float =
        if (id == shown.center.id) max(40f * s, minNodePx * 3f).coerceAtMost(maxNodePx * 2.2f) else (13f * s).coerceIn(minNodePx, maxNodePx)

    fun hit(p: Offset, size: IntSize): String? {
        val w = size.width.toFloat()
        val s = w / lerpF(fromSpan, shown.span, t.value) * zoom
        val c = Offset(w / 2f, size.height / 2f) + pan
        var best: String? = null
        var bestD = Float.MAX_VALUE
        for (id in shown.pos.keys) {
            if (id == shown.center.id) continue
            val sp = c + posAt(shown.pos, id, t.value) * s
            val d = (sp - p).getDistance()
            if (d <= max(nodeRadius(id, s), reachPx) && d < bestD) { best = id; bestD = d }
        }
        return best
    }

    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { p -> if (!moved) hit(p, size)?.let { onTapState.value(it) } },
                        onLongPress = { p -> if (!moved) hit(p, size)?.let { onLongState.value(it) } },
                    )
                }
                .pointerInput(Unit) {
                    // pinch + posun; s jedním prstem a bez přiblížení nic nespotřebuje, takže stránka jde dál posouvat
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        moved = false
                        do {
                            val ev = awaitPointerEvent()
                            val multi = ev.changes.count { it.pressed } > 1
                            if (multi || zoom > 1.02f) {
                                val zc = ev.calculateZoom()
                                val pc = ev.calculatePan()
                                val ct = ev.calculateCentroid()
                                if ((zc != 1f || pc != Offset.Zero) && ct.isSpecified) {
                                    val nz = (zoom * zc).coerceIn(1f, 6f)
                                    val eff = nz / zoom
                                    val mid = Offset(size.width / 2f, size.height / 2f)
                                    val c1 = ct + (mid + pan - ct) * eff + pc
                                    val lim = size.width * (nz - 1f) / 2f
                                    val np = c1 - mid
                                    pan = Offset(np.x.coerceIn(-lim, lim), np.y.coerceIn(-lim, lim))
                                    zoom = nz
                                    moved = true
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                },
        ) {
            val w = size.width
            val tt = t.value
            val s = w / lerpF(fromSpan, shown.span, tt) * zoom
            val c = Offset(w / 2f, size.height / 2f) + pan
            val cid = shown.center.id
            fun scr(id: String) = c + posAt(shown.pos, id, tt) * s

            for (ring in shown.rings) {
                drawCircle(bandColor(ring.lvl).copy(alpha = 0.16f * tt), radius = ring.r * s, center = c, style = Stroke(width = 60f * s))
            }
            if (comm != null) {
                for (o in shown.rel) {
                    val e = comm.edge(cid, o.s.id) ?: continue
                    val wUnits = 1.5f + min(5f, ln(1f + (e.users ?: 0) + e.good + e.mixed + e.bad) / ln(2f))
                    drawLine(expColor(e).copy(alpha = 0.6f * tt), c, scr(o.s.id), strokeWidth = wUnits * 0.6f * density.density)
                }
            }
            val labelAt = zoom >= 2.2f

            fun node(id: String, r: Float, ring: Color, expRing: Color?, highlight: Boolean) {
                val p = scr(id)
                if (expRing != null) drawCircle(expRing, r + 3.5.dp.toPx(), p, style = Stroke(2.2.dp.toPx()))
                if (highlight) drawCircle(onSurface, r + 6.dp.toPx(), p, style = Stroke(1.6.dp.toPx()))
                val bmp = images[id]
                if (bmp != null) {
                    clipPath(Path().apply { addOval(Rect(p, r)) }) {
                        val side = min(bmp.width, bmp.height)
                        drawImage(
                            bmp,
                            srcOffset = IntOffset((bmp.width - side) / 2, (bmp.height - side) / 2),
                            srcSize = IntSize(side, side),
                            dstOffset = IntOffset((p.x - r).roundToInt(), (p.y - r).roundToInt()),
                            dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()),
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                } else drawCircle(surfaceHigh, r, p)
                drawCircle(ring, r, p, style = Stroke(2.dp.toPx()))
            }

            fun label(id: String, text: String, r: Float, bold: Boolean) {
                val p = scr(id)
                val res = measurer.measure(
                    text,
                    TextStyle(fontSize = if (bold) 13.sp else 10.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, color = onSurface, textAlign = TextAlign.Center),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = (w * 0.45f).toInt()),
                )
                val tl = Offset(p.x - res.size.width / 2f, p.y + r + 4.dp.toPx())
                drawRoundRect(
                    surface.copy(alpha = 0.82f),
                    tl - Offset(5.dp.toPx(), 2.dp.toPx()),
                    Size(res.size.width + 10.dp.toPx(), res.size.height + 4.dp.toPx()),
                    CornerRadius(8.dp.toPx()),
                )
                drawText(res, topLeft = tl)
            }

            for (o in shown.rel) {
                val id = o.s.id
                val p = scr(id)
                if (p.x < -40f || p.y < -40f || p.x > w + 40f || p.y > size.height + 40f) continue
                val r = nodeRadius(id, s)
                node(id, r, bandColor(o.v.level), comm?.edge(cid, id)?.let { expColor(it) }, id == peekId)
                if (labelAt && r > minNodePx * 1.6f) label(id, o.s.shortName, r, false)
            }
            peekId?.let { id -> shown.rel.firstOrNull { it.s.id == id }?.let { label(id, it.s.shortName, nodeRadius(id, s), false) } }
            val cr = nodeRadius(cid, s)
            drawCircle(primary.copy(alpha = 0.22f), cr + 9.dp.toPx(), scr(cid))
            node(cid, cr, primary, null, false)
            label(cid, shown.center.shortName, cr + 6.dp.toPx(), true)
        }
        if (zoom > 1.05f) {
            GlassIconButton(Icons.Rounded.ZoomOutMap, tr("Původní zobrazení", "Reset view"), { zoom = 1f; pan = Offset.Zero }, Modifier.align(Alignment.TopEnd))
        }
    }
}

// ---------------------------------------------------------------- panely

@Composable
private fun ExpRow(e: CommEdge, showUsers: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showUsers && e.users != null) ExpBadge(Icons.Rounded.Groups, e.users, ExpKeep)
        if (e.good > 0) ExpBadge(Icons.Rounded.ThumbUp, e.good, GoodBand)
        if (e.mixed > 0) ExpBadge(Icons.Rounded.ThumbsUpDown, e.mixed, CareBand)
        if (e.bad > 0) ExpBadge(Icons.Rounded.ThumbDown, e.bad, BadBand)
    }
}

@Composable
private fun ExpBadge(icon: ImageVector, n: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(14.dp), tint = color)
        Spacer(Modifier.width(3.dp))
        Text("$n", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

/** Detail dvojice (střed + podržený druh): důvody z pravidel a zkušenost komunity. */
@Composable
private fun PairCard(center: Species, o: Rel, e: CommEdge?, onCenter: () -> Unit, onDetail: () -> Unit, onClose: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, tint = bandColor(o.v.level).copy(alpha = 0.10f)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpeciesImage(o.s.id, Modifier.size(44.dp).clip(CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${center.shortName} + ${o.s.shortName}", fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(bandIcon(o.v.level), null, Modifier.size(16.dp), tint = bandColor(o.v.level))
                        Spacer(Modifier.width(5.dp))
                        Text(bandName(o.v.level), style = MaterialTheme.typography.labelLarge, color = bandColor(o.v.level), fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(onClick = onClose) { Text(tr("Zavřít", "Close")) }
            }
            if (o.v.reasons.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                o.v.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            } else {
                Text(tr("Podle pravidel nic nebrání soužití.", "By the rules nothing stands in the way."), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            }
            if (e != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Komunita:", "Community:"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    ExpRow(e, showUsers = true)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDetail) { Text(tr("Detail druhu", "Species details")) }
                TextButton(onClick = onCenter) {
                    Icon(Icons.Rounded.Hub, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Do středu", "Centre it"))
                }
            }
        }
    }
}

@Composable
private fun FocusCard(c: Species, layout: MapLayout, onOpenSpecies: (String) -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpeciesImage(c.id, Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(c.latin, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(groupName(c.group), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            Facts(
                listOf(
                    tr("Teplota", "Temperature") to "${num(c.tMin)}–${num(c.tMax)} °C",
                    "pH" to "${num(c.phMin)}–${num(c.phMax)}",
                    tr("Velikost", "Size") to tr("až ${num(c.size)} cm", "up to ${num(c.size)} cm"),
                    tr("Povaha", "Temperament") to c.temperLabel,
                ),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                for (l in 0..2) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(bandIcon(l), null, Modifier.size(17.dp), tint = bandColor(l))
                        Spacer(Modifier.width(4.dp))
                        Text("${layout.bands[l].size}", fontWeight = FontWeight.Bold, color = bandColor(l))
                    }
                }
                Text(tr("hodí se / opatrně / ne", "good / care / no"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { onOpenSpecies(c.id) }) {
                    Text(tr("Detail druhu", "Species details"))
                    Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Facts(items: List<Pair<String, String>>) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (k, v) ->
            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommunityCard(c: Species, layout: MapLayout, comm: CommMap?, error: Boolean, onRetry: () -> Unit, onPick: (String) -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Groups, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(tr("Co říká komunita", "What the community says"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            if (comm == null) {
                Text(
                    if (error) tr("Data komunity se teď nepodařilo načíst.", "Community data could not be loaded right now.") else tr("Načítám…", "Loading…"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
                if (error) TextButton(onClick = onRetry) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Zkusit znovu", "Try again"))
                }
                return@Column
            }
            val keepers = comm.keepers[c.id]
            Text(
                if (keepers != null) {
                    if (keepers == 1) tr("Chová ho 1 člověk v Akvárku.", "1 Aquarko user keeps it.") else tr("Chová ho $keepers lidí v Akvárku.", "$keepers Aquarko users keep it.")
                } else tr("Zatím ho chová méně než ${comm.k} lidé, kteří přispívají do mapy.", "Fewer than ${comm.k} contributing keepers have it so far."),
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp),
            )
            Label(tr("Jak se u lidí chová", "How it behaves for people"))
            val tv = comm.tempers[c.id] ?: TemperVotes()
            if (tv.total > 0) {
                TemperBar(tr("klidná", "calm"), tv.calm, tv.total, GoodBand)
                TemperBar(tr("občas agresivní", "sometimes aggressive"), tv.semi, tv.total, CareBand)
                TemperBar(tr("agresivní", "aggressive"), tv.aggressive, tv.total, BadBand)
            } else {
                Text(
                    tr("Zatím nikdo nehodnotil. Povahu můžeš ohodnotit v detailu druhu.", "No votes yet. You can rate its temperament on the species detail."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val partners = layout.rel.mapNotNull { o -> comm.edge(c.id, o.s.id)?.takeIf { it.users != null }?.let { o to it } }
                .sortedByDescending { it.second.users ?: 0 }.take(6)
            if (partners.isNotEmpty()) {
                Label(tr("Nejčastěji chovaná spolu s", "Most often kept with"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    partners.forEach { (o, e) -> SpeciesChip(o.s, ExpKeep, onClick = { onPick(o.s.id) }) { ExpBadge(Icons.Rounded.Groups, e.users ?: 0, ExpKeep) } }
                }
            }
            val rated = layout.rel.mapNotNull { o -> comm.edge(c.id, o.s.id)?.takeIf { it.rated > 0 }?.let { o to it } }
                .sortedByDescending { it.second.rated }.take(8)
            if (rated.isNotEmpty()) {
                Label(tr("Zkušenosti lidí", "People’s experience"))
                rated.forEach { (o, e) ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(o.s.id) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        SpeciesImage(o.s.id, Modifier.size(28.dp).clip(CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Text(o.s.shortName, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        ExpRow(e, showUsers = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
}

@Composable
private fun TemperBar(label: String, n: Int, total: Int, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(118.dp))
        Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))) {
            Box(Modifier.fillMaxWidth(if (total > 0) n.toFloat() / total else 0f).fillMaxHeight().background(color, CircleShape))
        }
        Text("$n", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
    }
}

@Composable
private fun SpeciesChip(s: Species, color: Color, onClick: () -> Unit, extra: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).clickable(onClick = onClick).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpeciesImage(s.id, Modifier.size(26.dp).clip(CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(s.shortName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (extra != null) {
            Spacer(Modifier.width(8.dp))
            extra()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BandList(lvl: Int, band: List<Rel>, comm: CommMap?, centerId: String, onPick: (String) -> Unit) {
    var expanded by remember(centerId, lvl) { mutableStateOf(false) }
    val limit = 12
    val shownItems = if (expanded || band.size <= limit) band else band.take(limit)
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(bandIcon(lvl), null, Modifier.size(20.dp), tint = bandColor(lvl))
                Spacer(Modifier.width(8.dp))
                Text(bandName(lvl), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Text("(${band.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (band.isEmpty()) {
                Text(tr("Žádný druh.", "None."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            } else if (lvl == 0) {
                FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shownItems.forEach { o ->
                        val e = comm?.edge(centerId, o.s.id)
                        SpeciesChip(o.s, bandColor(0), onClick = { onPick(o.s.id) }, extra = if (e != null) ({ ExpRow(e, showUsers = true) }) else null)
                    }
                }
            } else {
                shownItems.forEach { o ->
                    val e = comm?.edge(centerId, o.s.id)
                    Row(Modifier.fillMaxWidth().clickable { onPick(o.s.id) }.padding(top = 10.dp), verticalAlignment = Alignment.Top) {
                        SpeciesImage(o.s.id, Modifier.size(34.dp).clip(CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(o.s.shortName, fontWeight = FontWeight.SemiBold)
                            if (o.v.reasons.isNotEmpty()) Text(o.v.reasons.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (e != null) ExpRow(e, showUsers = true)
                    }
                }
            }
            if (band.size > limit) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) tr("Zobrazit méně", "Show less") else tr("Zobrazit všech ${band.size}", "Show all ${band.size}"))
                }
            }
        }
    }
}

@Composable
private fun TopCard(c: CommMap, all: List<Species>, onPick: (String) -> Unit) {
    val byId = remember(all) { all.associateBy { it.id } }
    val kept = c.keepers.entries.filter { it.key in byId }.sortedByDescending { it.value }.take(10)
    val pairs = c.edges.filter { it.users != null && it.a in byId && it.b in byId }.sortedByDescending { it.users ?: 0 }.take(10)
    GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light) {
        Column(Modifier.padding(14.dp)) {
            val lt = "< ${c.k}"
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat(c.totals.keepers?.toString() ?: lt, tr("chovatelů přispívá", "keepers contribute"))
                Stat(c.totals.tanks?.toString() ?: lt, tr("sdílených akvárií", "shared tanks"))
                Stat(c.totals.ratings?.toString() ?: lt, tr("hodnocení dvojic", "pair ratings"))
            }
            if (kept.isEmpty() && pairs.isEmpty()) {
                Label(tr("Mapa se teprve plní", "The map is just filling up"))
                Text(
                    tr(
                        "Jakmile bude aspoň ${c.k} lidí sdílet podobné akvárium, objeví se tu nejčastější druhy a kombinace. V Nastavení zapni Přispívat do komunitní mapy a u druhů hodnoť, jak se ti snáší.",
                        "As soon as at least ${c.k} people share similar tanks, the most common species and combinations show up here. Turn on Contribute to the community map in Settings and rate how your species get along.",
                    ),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            if (kept.isNotEmpty()) {
                Label(tr("Nejvíc chované druhy", "Most kept species"))
                kept.forEachIndexed { i, (id, n) ->
                    val s = byId[id] ?: return@forEachIndexed
                    Row(Modifier.fillMaxWidth().clickable { onPick(id) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}.", Modifier.width(26.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SpeciesImage(id, Modifier.size(28.dp).clip(CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Text(s.shortName, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(tr("$n lidí", "$n people"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Label(tr("Nejčastější dvojice", "Most common pairs"))
            if (pairs.isEmpty()) {
                Text(tr("Zatím málo dat.", "Not enough data yet."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                pairs.forEachIndexed { i, e ->
                    val a = byId[e.a] ?: return@forEachIndexed
                    val b = byId[e.b] ?: return@forEachIndexed
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}.", Modifier.width(26.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(a.shortName, Modifier.clickable { onPick(a.id) }, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            Text(" + ")
                            Text(b.shortName, Modifier.clickable { onPick(b.id) }, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                        ExpRow(e, showUsers = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

// ---------------------------------------------------------------- výběr druhu

@Composable
private fun SpeciesPickerDialog(all: SpeciesData, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query, all) { all.search(query) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(14.dp)) {
                Text(tr("Vyber druh", "Pick a species"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(tr("Hledat druh…", "Search species…")) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    shape = CircleShape,
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 440.dp)) {
                    items(results, key = { it.id }) { s ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (s.id == current) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { onPick(s.id) }.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SpeciesImage(s.id, Modifier.size(38.dp).clip(CircleShape))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.shortName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(s.latin, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(tr("Zavřít", "Close")) }
            }
        }
    }
}
