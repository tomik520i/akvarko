package cz.opicebot.akvarko.ui.aquarium

import cz.opicebot.akvarko.i18n.tr
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.withFrameNanos
import cz.opicebot.akvarko.compat.StockItem
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private class Swimmer(
    val speciesId: String,
    val name: String,
    val kind: String,      // fish | shrimp | snail
    val layer: String,     // H | M | D
    val len: Float,        // délka v px
    var x: Float,          // 0..1
    var baseY: Float,      // 0..1
    var vx: Float,         // podíl šířky za sekundu
    var targetVx: Float,
    val phase: Float,
    var dir: Float = if (vx >= 0) 1f else -1f,
    var y: Float = baseY,
)

private class Particle(var x: Float, var y: Float, var vy: Float, var life: Float, val r: Float)

/** Bublina se jménem nad rybkou, na kterou se ťuklo. */
private class Label(val s: Swimmer, val title: String, val quip: String, var life: Float)

private val QUIPS
    get() = listOf(
        tr("blub blub", "blub blub"), tr("ahoj!", "hi!"), tr("máš krmení?", "got food?"), tr("plavu, plavu…", "just keep swimming…"),
        tr("nech mě, mám práci", "busy, go away"), tr("dneska je voda super", "the water is great today"),
        tr("ťuk ťuk… kdo je tam?", "knock knock… who’s there?"), tr("pst, spím s otevřenýma očima", "shh, I sleep with my eyes open"),
    )

private fun quipFor(s: Swimmer, rnd: Random): String {
    val id = s.speciesId
    val special = when {
        s.kind == "snail" -> listOf(tr("spěchám… pomalu", "hurrying… slowly"), tr("tady jsem doma", "home sweet shell"), tr("uklízím sklo", "cleaning the glass"))
        s.kind == "shrimp" -> listOf(tr("uklízím, nerušit", "cleaning, do not disturb"), tr("našla jsem drobek!", "found a crumb!"), tr("jsem malá, ale šikovná", "small but mighty"))
        id.startsWith("betta") -> listOf(tr("jsem tu šéf", "I’m the boss here"), tr("koukej, jaké mám ploutve", "look at my fins"))
        id.startsWith("pterophyllum") || id.startsWith("symphysodon") -> listOf(tr("jsem tu nejelegantnější", "most elegant fish here"), tr("královna akvária", "queen of the tank"))
        id.startsWith("paracheirodon") -> listOf(tr("svítím, i když je den", "glowing even by day"), tr("kde je zbytek hejna?", "where’s the rest of my school?"))
        id.startsWith("corydoras") -> listOf(tr("hledám drobky na dně", "looking for crumbs"), tr("mrk!", "wink!"))
        id.startsWith("ancistrus") || id.startsWith("otocinclus") -> listOf(tr("řasy mňam", "algae, yum"), tr("přisátá a spokojená", "stuck on and happy"))
        id.startsWith("danio") -> listOf(tr("závod?", "race you?"), tr("nestíháš, co?", "can’t keep up, huh?"))
        id.startsWith("poecilia") || id.startsWith("xiphophorus") -> listOf(tr("mám nejhezčí ocásek", "prettiest tail in town"), tr("rodina se zase rozrostla", "the family grew again"))
        id.startsWith("carinotetraodon") -> listOf(tr("šnečky bych si dal", "I could go for a snail"), tr("nafouknu se!", "I’ll puff up!"))
        id.startsWith("carassius") -> listOf(tr("splním ti tři přání… možná", "three wishes… maybe"), tr("jsem zlatá, jasně", "golden, obviously"))
        s.kind == "amphibian" -> listOf(
            tr("usmívám se, protože můžu", "smiling because I can"), tr("moje žábry jsou korunka", "my gills are a crown"),
            tr("kdyby něco, dorostu si nohu", "lost a leg? I’ll regrow it"), tr("studená voda je nejlepší", "cold water is the best"),
            tr("nejsem ryba, jsem dráček", "not a fish, a little dragon"), tr("žížalu?", "got a worm?"),
        )
        s.layer == "D" -> listOf(tr("tady dole je klid", "it’s quiet down here"))
        else -> emptyList()
    }
    return (QUIPS + special + special).random(rnd)
}

private fun bandFor(layer: String, kind: String): ClosedFloatingPointRange<Float> = when {
    kind == "amphibian" -> 0.76f..0.82f
    kind != "fish" -> 0.80f..0.84f
    layer == "H" -> 0.14f..0.32f
    layer == "D" -> 0.66f..0.80f
    else -> 0.32f..0.64f
}

/**
 * „Zrcadlo“ akvária: ryby z osádky plavou ve své vrstvě.
 * Ťuknutí je vyplaší, [feedSignal] (+1) nasype krmení a ryby k němu připlavou.
 */
@Composable
fun LiveTank(items: List<StockItem>, feedSignal: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val frame = remember { mutableLongStateOf(0L) }
    val rnd = remember { Random(42) }

    // vytvořit plavce podle osádky (max ~26 kusů, aby to zůstalo přehledné)
    val key = items.joinToString { "${it.species.id}:${it.count}" }
    val swimmers = remember(key) {
        val total = items.sumOf { it.count }.coerceAtLeast(1)
        val scale = if (total > 26) 26f / total else 1f
        items.flatMap { item ->
            val n = (item.count * scale).toInt().coerceIn(1, 10)
            val s = item.species
            val lenDp = when (s.kind) {
                "shrimp" -> 14f
                "snail" -> 12f
                "amphibian" -> 44f
                else -> (9f + sqrt(s.size.toFloat()) * 5f).coerceIn(14f, 38f)
            }
            List(n) {
                val band = bandFor(s.layer, s.kind)
                val speed = when (s.kind) {
                    "snail" -> 0.006f
                    "shrimp" -> 0.02f
                    "amphibian" -> 0.018f + rnd.nextFloat() * 0.01f
                    else -> 0.05f + rnd.nextFloat() * 0.05f
                }
                val v = if (rnd.nextBoolean()) speed else -speed
                Swimmer(
                    speciesId = s.id, name = s.shortName, kind = s.kind, layer = s.layer,
                    len = with(density) { lenDp.dp.toPx() },
                    x = 0.08f + rnd.nextFloat() * 0.84f,
                    baseY = band.start + rnd.nextFloat() * (band.endInclusive - band.start),
                    vx = v, targetVx = v, phase = rnd.nextFloat() * 6.28f,
                )
            }
        }
    }
    val bubbles = remember { mutableListOf<Particle>() }
    val flakes = remember { mutableListOf<Particle>() }
    val labels = remember(key) { mutableListOf<Label>() }
    val textMeasurer = rememberTextMeasurer()

    // krmení
    LaunchedEffect(feedSignal) {
        if (feedSignal > 0) repeat(16) {
            flakes += Particle(0.15f + rnd.nextFloat() * 0.7f, 0.02f + rnd.nextFloat() * 0.05f, 0.05f + rnd.nextFloat() * 0.05f, 14f, 2.2f)
        }
    }

    // herní smyčka jen když je obrazovka vidět
    LaunchedEffect(key, reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            var t = 0f
            while (true) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                    last = now
                    t += dt
                    step(swimmers, flakes, bubbles, dt, t, rnd)
                    labels.removeAll { l -> l.life -= dt; l.life <= 0f }
                    frame.longValue = now
                }
            }
        }
    }

    Canvas(
        modifier.pointerInput(key) {
            detectTapGestures { pos ->
                val px = pos.x / size.width
                val py = pos.y / size.height
                // ťuknutí přímo na rybku = představí se
                fun distPx(s: Swimmer) = hypot((s.x - px) * size.width, (s.y - py) * size.height)
                val hit = swimmers.minByOrNull(::distPx)?.takeIf { distPx(it) < it.len * 0.7f + 14.dp.toPx() }
                if (hit != null) {
                    labels.clear()
                    labels += Label(hit, hit.name, quipFor(hit, rnd), 2.8f)
                    if (hit.kind == "fish") {
                        hit.baseY = (hit.baseY - 0.05f).coerceAtLeast(0.12f) // radostný poskok
                        hit.vx = hit.dir * 0.25f
                    }
                    repeat(3) { bubbles += Particle(hit.x, hit.y - 0.03f, 0.15f + rnd.nextFloat() * 0.08f, 3f, 1.5f + rnd.nextFloat() * 2f) }
                    frame.longValue++
                    return@detectTapGestures
                }
                swimmers.forEach { s ->
                    if (s.kind == "snail") return@forEach
                    val dx = s.x - px
                    if (abs(dx) < 0.3f && abs(s.y - py) < 0.3f) {
                        val away = if (dx >= 0) 1f else -1f
                        s.vx = away * 0.6f
                        s.targetVx = away * (0.06f + rnd.nextFloat() * 0.05f)
                    }
                }
                repeat(6) { bubbles += Particle(px + (rnd.nextFloat() - 0.5f) * 0.05f, py, 0.12f + rnd.nextFloat() * 0.1f, 4f, 2f + rnd.nextFloat() * 3f) }
            }
        },
    ) {
        frame.longValue // čtení stavu = překreslit každý snímek
        drawTank(this)
        flakes.forEach { f ->
            drawCircle(Color(0xFFD7A15A), f.r.dp.toPx(), Offset(f.x * size.width, f.y * size.height))
        }
        swimmers.sortedBy { it.len }.forEach { s ->
            val look = lookFor(s.speciesId)
            val center = Offset(s.x * size.width, s.y * size.height)
            when (s.kind) {
                "snail" -> drawSnail(center, s.len, look.body, look.accent)
                "shrimp" -> drawShrimp(center, s.len, look.body, s.dir)
                else -> drawFish(center, s.len, look, s.dir, sin((frame.longValue / 1e8f) + s.phase))
            }
        }
        bubbles.forEach { b ->
            drawCircle(Color.White.copy(alpha = 0.55f * (b.life / 4f).coerceIn(0f, 1f)), b.r.dp.toPx(), Offset(b.x * size.width, b.y * size.height), style = Stroke(1.dp.toPx()))
        }
        labels.forEach { l ->
            val a = (l.life / 0.4f).coerceIn(0f, 1f)
            val layout = textMeasurer.measure(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp)) { append(l.title) }
                    append("\n")
                    withStyle(SpanStyle(fontSize = 12.sp)) { append(l.quip) }
                },
                style = TextStyle(color = Color.White, textAlign = TextAlign.Center, lineHeight = 16.sp),
            )
            val padH = 12.dp.toPx()
            val padV = 6.dp.toPx()
            val bw = layout.size.width + padH * 2
            val bh = layout.size.height + padV * 2
            val cx = (l.s.x * size.width).coerceIn(bw / 2 + 4f, size.width - bw / 2 - 4f)
            var top = l.s.y * size.height - l.s.len * 0.6f - bh - 6.dp.toPx()
            if (top < 4f) top = l.s.y * size.height + l.s.len * 0.6f + 6.dp.toPx()
            val r = CornerRadius(14.dp.toPx())
            drawRoundRect(Color(0xFF0B3A4D).copy(alpha = 0.82f * a), Offset(cx - bw / 2, top), Size(bw, bh), r)
            drawRoundRect(Color.White.copy(alpha = 0.45f * a), Offset(cx - bw / 2, top), Size(bw, bh), r, style = Stroke(1.dp.toPx()))
            drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, top + padV), alpha = a)
        }
    }
}

private fun step(swimmers: List<Swimmer>, flakes: MutableList<Particle>, bubbles: MutableList<Particle>, dt: Float, t: Float, rnd: Random) {
    // krmení klesá
    val fit = flakes.iterator()
    while (fit.hasNext()) {
        val f = fit.next()
        f.y = (f.y + f.vy * dt).coerceAtMost(0.86f)
        f.x += sin(t * 2f + f.r * 10f) * 0.004f * dt
        f.life -= dt
        if (f.life <= 0f) fit.remove()
    }
    // bublinky z filtru vpravo
    if (rnd.nextFloat() < dt * 2.2f) bubbles += Particle(0.94f + rnd.nextFloat() * 0.02f, 0.86f, 0.18f + rnd.nextFloat() * 0.1f, 6f, 1.5f + rnd.nextFloat() * 2.5f)
    val bit = bubbles.iterator()
    while (bit.hasNext()) {
        val b = bit.next()
        b.y -= b.vy * dt
        b.x += sin(t * 3f + b.r) * 0.01f * dt
        b.life -= dt
        if (b.y < 0.03f || b.life <= 0f) bit.remove()
    }
    swimmers.forEach { s ->
        val band = bandFor(s.layer, s.kind)
        // ryby jdou po krmení
        val food = if (s.kind == "fish" || s.kind == "amphibian") flakes.minByOrNull { hypot(it.x - s.x, it.y - s.y) } else null
        if (food != null) {
            val dx = food.x - s.x
            s.targetVx = (dx * 1.6f).coerceIn(-0.22f, 0.22f)
            s.baseY = (s.baseY + (food.y - s.baseY) * (dt * 1.8f)).coerceIn(0.12f, 0.84f)
            if (hypot(dx, food.y - s.y) < 0.03f) flakes.remove(food)
        } else {
            if (s.baseY < band.start) s.baseY += dt * 0.15f
            if (s.baseY > band.endInclusive) s.baseY -= dt * 0.15f
            if (rnd.nextFloat() < dt * 0.25f) {
                val speed = abs(s.targetVx).coerceAtLeast(if (s.kind == "snail") 0.006f else 0.03f)
                s.targetVx = if (rnd.nextFloat() < 0.35f) -s.targetVx.sign() * speed else s.targetVx
                if (s.kind == "fish") s.baseY = (s.baseY + (rnd.nextFloat() - 0.5f) * 0.08f).coerceIn(band.start, band.endInclusive)
            }
        }
        s.vx += (s.targetVx - s.vx) * (dt * 1.5f).coerceAtMost(1f)
        s.x += s.vx * dt
        if (s.x < 0.06f) { s.x = 0.06f; s.targetVx = abs(s.targetVx); s.vx = abs(s.vx) }
        if (s.x > 0.94f) { s.x = 0.94f; s.targetVx = -abs(s.targetVx); s.vx = -abs(s.vx) }
        if (abs(s.vx) > 0.002f) s.dir = s.vx.sign()
        val bob = if (s.kind == "fish") sin(t * 1.6f + s.phase) * 0.012f else 0f
        s.y = s.baseY + bob
    }
}

private fun Float.sign(): Float = if (this >= 0f) 1f else -1f

private fun drawTank(d: DrawScope) = with(d) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0x5580DEEA), Color(0x55107A94), Color(0x770A4A63))))
    // kaustiky
    for (i in 0..5) {
        val x = w * (i / 5f)
        val p = Path().apply { moveTo(x, 0f); lineTo(x + w * 0.06f, 0f); lineTo(x + w * 0.16f, h * 0.88f); lineTo(x + w * 0.1f, h * 0.88f); close() }
        drawPath(p, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent), 0f, h * 0.88f))
    }
    // rostliny
    listOf(0.07f to 0.45f, 0.13f to 0.58f, 0.82f to 0.5f, 0.88f to 0.62f).forEach { (x, top) ->
        val p = Path().apply {
            moveTo(w * x, h)
            cubicTo(w * (x - 0.04f), h * 0.85f, w * (x + 0.04f), h * (top + 0.15f), w * (x + 0.005f), h * top)
            cubicTo(w * (x + 0.05f), h * (top + 0.2f), w * (x + 0.01f), h * 0.85f, w * (x + 0.03f), h)
            close()
        }
        drawPath(p, Color(0xCC2E7D57))
    }
    // písek
    val sand = Path().apply {
        moveTo(0f, h * 0.88f)
        cubicTo(w * 0.3f, h * 0.84f, w * 0.6f, h * 0.92f, w, h * 0.86f)
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(sand, Brush.verticalGradient(listOf(Color(0xFFE6CF9C), Color(0xFFBF9C5C)), h * 0.84f, h))
    // filtr
    drawRoundRect(Color(0x553E5A63), Offset(w * 0.925f, h * 0.08f), Size(w * 0.05f, h * 0.8f), androidx.compose.ui.geometry.CornerRadius(8f))
}

internal fun DrawScope.drawFish(c: Offset, len: Float, look: FishLook, dir: Float, wag: Float) {
    val color = look.body
    val accent = look.accent
    val bodyH = len * when (look.shape) {
        FishShape.TALL -> 0.78f
        FishShape.LONG -> 0.22f
        FishShape.BOTTOM -> 0.38f
        FishShape.NORMAL -> 0.44f
        FishShape.AXOLOTL -> return drawAxolotl(c, len, look, dir, wag)
    }
    val longFins = look.shape == FishShape.TALL || look.pattern == FishPattern.VEIL
    withTransform({ translate(c.x, c.y); scale(dir, 1f, Offset.Zero) }) {
        // ocas
        val tailLen = if (look.pattern == FishPattern.VEIL) 0.5f else 0.24f
        val tailH = if (look.pattern == FishPattern.VEIL) bodyH * 1.1f else bodyH * 0.55f
        val tail = Path().apply {
            moveTo(-len * 0.38f, 0f)
            lineTo(-len * (0.38f + tailLen), -tailH + wag * len * 0.05f)
            lineTo(-len * (0.34f + tailLen * 0.8f), wag * len * 0.03f)
            lineTo(-len * (0.38f + tailLen), tailH + wag * len * 0.05f)
            close()
        }
        drawPath(tail, (if (look.pattern == FishPattern.TAIL || look.pattern == FishPattern.VEIL) accent else color).copy(alpha = 0.92f))
        // ploutve (u vysokých ryb dlouhé)
        if (longFins) {
            val top = Path().apply { moveTo(-len * 0.2f, -bodyH * 0.4f); lineTo(-len * 0.05f, -bodyH * 1.15f); lineTo(len * 0.12f, -bodyH * 0.38f); close() }
            val bottom = Path().apply { moveTo(-len * 0.2f, bodyH * 0.4f); lineTo(-len * 0.08f, bodyH * 1.25f); lineTo(len * 0.1f, bodyH * 0.38f); close() }
            drawPath(top, color.copy(alpha = 0.75f)); drawPath(bottom, color.copy(alpha = 0.75f))
        } else {
            val fin = Path().apply { moveTo(-len * 0.1f, -bodyH * 0.42f); lineTo(len * 0.04f, -bodyH * 0.85f); lineTo(len * 0.14f, -bodyH * 0.4f); close() }
            drawPath(fin, darken(color, 0.15f).copy(alpha = 0.85f))
        }
        // tělo + kresba oříznutá do těla
        val bodyTopLeft = Offset(-len * 0.45f, -bodyH / 2)
        val bodySize = Size(len * 0.9f, bodyH)
        val bodyPath = Path().apply { addOval(androidx.compose.ui.geometry.Rect(bodyTopLeft, bodySize)) }
        drawPath(bodyPath, Brush.verticalGradient(listOf(lighten(color, 0.3f), color, darken(color, 0.22f)), -bodyH / 2, bodyH / 2))
        clipPath(bodyPath) {
            when (look.pattern) {
                FishPattern.STRIPE -> drawRect(accent, Offset(-len * 0.45f, -bodyH * 0.12f), Size(len * 0.9f, bodyH * 0.2f))
                FishPattern.NEON -> {
                    drawRect(accent, Offset(-len * 0.45f, bodyH * 0.05f), Size(len * 0.9f, bodyH * 0.5f))
                    drawRect(Color(0xFF39E4FF), Offset(-len * 0.4f, -bodyH * 0.12f), Size(len * 0.8f, bodyH * 0.16f))
                }
                FishPattern.CARDINAL -> {
                    drawRect(accent, Offset(-len * 0.45f, bodyH * 0.02f), Size(len * 0.9f, bodyH * 0.5f))
                    drawRect(Color(0xFF39E4FF), Offset(-len * 0.45f, -bodyH * 0.15f), Size(len * 0.9f, bodyH * 0.17f))
                }
                FishPattern.BARS -> for (i in 0..3) {
                    drawRect(accent.copy(alpha = 0.85f), Offset(-len * 0.3f + i * len * 0.18f, -bodyH / 2), Size(len * 0.07f, bodyH))
                }
                FishPattern.SPOTS -> for (i in 0..5) for (j in 0..2) {
                    drawCircle(accent.copy(alpha = 0.8f), len * 0.025f, Offset(-len * 0.32f + i * len * 0.12f, -bodyH * 0.25f + j * bodyH * 0.25f))
                }
                FishPattern.BELLY -> drawRect(accent.copy(alpha = 0.8f), Offset(-len * 0.45f, bodyH * 0.12f), Size(len * 0.9f, bodyH * 0.4f))
                FishPattern.TRIANGLE -> {
                    val t = Path().apply { moveTo(-len * 0.2f, 0f); lineTo(len * 0.12f, -bodyH * 0.3f); lineTo(len * 0.12f, bodyH * 0.3f); close() }
                    drawPath(t, accent)
                }
                FishPattern.TAIL, FishPattern.VEIL, FishPattern.NONE -> Unit
            }
        }
        // oko
        drawCircle(Color.White, len * 0.06f, Offset(len * 0.27f, -bodyH * 0.1f))
        drawCircle(Color(0xFF12303A), len * 0.035f, Offset(len * 0.285f, -bodyH * 0.1f))
    }
}

/** Axolotl: široká hlava s úsměvem, věneček žaber, nožičky a ploutevní lem ocasu. */
internal fun DrawScope.drawAxolotl(c: Offset, len: Float, look: FishLook, dir: Float, wag: Float) {
    val body = look.body
    val gill = look.accent
    val round = androidx.compose.ui.graphics.StrokeCap.Round
    withTransform({ translate(c.x, c.y); scale(dir, 1f, Offset.Zero) }) {
        // nožičky na vzdálenější straně (tmavší)
        val farLeg = darken(body, 0.18f)
        drawLine(farLeg, Offset(len * 0.1f, len * 0.04f), Offset(len * 0.16f + wag * len * 0.02f, len * 0.15f), len * 0.05f, round)
        drawLine(farLeg, Offset(-len * 0.2f, len * 0.04f), Offset(-len * 0.15f - wag * len * 0.02f, len * 0.15f), len * 0.05f, round)
        // ocas s lemem (vlní se)
        val tip = Offset(-len * 0.58f, wag * len * 0.07f)
        val fin = Path().apply {
            moveTo(-len * 0.05f, -len * 0.1f)
            quadraticTo(-len * 0.35f, -len * 0.16f, tip.x, tip.y)
            quadraticTo(-len * 0.35f, len * 0.1f, -len * 0.18f, len * 0.06f)
            close()
        }
        drawPath(fin, lighten(body, 0.35f).copy(alpha = 0.75f))
        val tail = Path().apply {
            moveTo(-len * 0.14f, -len * 0.07f)
            quadraticTo(-len * 0.4f, -len * 0.06f, tip.x, tip.y)
            quadraticTo(-len * 0.4f, len * 0.04f, -len * 0.14f, len * 0.07f)
            close()
        }
        drawPath(tail, body)
        // tělo
        drawOval(
            Brush.verticalGradient(listOf(lighten(body, 0.3f), body, darken(body, 0.15f)), -len * 0.11f, len * 0.11f),
            Offset(-len * 0.3f, -len * 0.11f), Size(len * 0.52f, len * 0.22f),
        )
        // nožičky na bližší straně
        drawLine(body, Offset(len * 0.08f, len * 0.06f), Offset(len * 0.04f - wag * len * 0.02f, len * 0.17f), len * 0.055f, round)
        drawLine(body, Offset(-len * 0.22f, len * 0.06f), Offset(-len * 0.27f + wag * len * 0.02f, len * 0.17f), len * 0.055f, round)
        // žábry – „péřové“ větvičky za hlavou: tři nahoru/dozadu, jedna dolů (vzdálenější, tmavší)
        val gills = listOf(-1.8f to 0.22f, -2.3f to 0.21f, -2.8f to 0.18f, 2.75f to 0.15f)
        gills.forEachIndexed { i, (angle, l0) ->
            val a = angle + wag * 0.08f
            val color = if (i == 3) darken(gill, 0.2f) else gill
            val from = Offset(len * 0.16f, if (i == 3) len * 0.04f else -len * 0.05f + i * len * 0.02f)
            val l = len * l0
            val to = Offset(from.x + kotlin.math.cos(a) * l, from.y + kotlin.math.sin(a) * l)
            drawLine(color, from, to, len * 0.034f, round)
            for (k in 1..4) {
                val p = Offset(from.x + (to.x - from.x) * k / 4.4f, from.y + (to.y - from.y) * k / 4.4f)
                drawCircle(color.copy(alpha = 0.9f), len * 0.024f, p)
            }
        }
        // hlava
        drawOval(
            Brush.verticalGradient(listOf(lighten(body, 0.35f), body), -len * 0.13f, len * 0.13f),
            Offset(len * 0.1f, -len * 0.13f), Size(len * 0.33f, len * 0.25f),
        )
        // oko a úsměv
        drawCircle(Color(0xFF1B1B2A), len * 0.026f, Offset(len * 0.33f, -len * 0.045f))
        drawCircle(Color.White, len * 0.009f, Offset(len * 0.338f, -len * 0.053f))
        val smile = Path().apply {
            moveTo(len * 0.3f, len * 0.04f)
            quadraticTo(len * 0.37f, len * 0.085f, len * 0.425f, len * 0.025f)
        }
        drawPath(smile, darken(body, 0.35f), style = Stroke(len * 0.016f, cap = round))
        // tvářičky
        drawCircle(Color(0xFFFF6F91).copy(alpha = 0.35f), len * 0.025f, Offset(len * 0.29f, len * 0.025f))
    }
}

internal fun DrawScope.drawShrimp(c: Offset, len: Float, color: Color, dir: Float) {
    withTransform({ translate(c.x, c.y); scale(dir, 1f, Offset.Zero) }) {
        val body = Path().apply {
            moveTo(len * 0.45f, 0f)
            cubicTo(len * 0.3f, -len * 0.35f, -len * 0.35f, -len * 0.3f, -len * 0.5f, len * 0.1f)
            cubicTo(-len * 0.3f, -len * 0.05f, len * 0.2f, -len * 0.05f, len * 0.45f, 0f)
            close()
        }
        drawPath(body, color.copy(alpha = 0.9f))
        drawLine(color.copy(alpha = 0.7f), Offset(len * 0.42f, -len * 0.05f), Offset(len * 0.85f, -len * 0.35f), 1.2f)
        drawLine(color.copy(alpha = 0.7f), Offset(len * 0.42f, -len * 0.02f), Offset(len * 0.9f, -len * 0.15f), 1.2f)
    }
}

internal fun DrawScope.drawSnail(c: Offset, len: Float, color: Color, accent: Color) {
    drawOval(Color(0xFFB8A890), Offset(c.x - len * 0.6f, c.y + len * 0.05f), Size(len * 1.2f, len * 0.3f))
    drawCircle(color, len * 0.42f, Offset(c.x, c.y - len * 0.1f))
    drawCircle(accent, len * 0.22f, Offset(c.x + len * 0.05f, c.y - len * 0.12f), style = Stroke(len * 0.07f))
}

internal fun lighten(c: Color, f: Float) = Color(c.red + (1 - c.red) * f, c.green + (1 - c.green) * f, c.blue + (1 - c.blue) * f, c.alpha)
internal fun darken(c: Color, f: Float) = Color(c.red * (1 - f), c.green * (1 - f), c.blue * (1 - f), c.alpha)

internal enum class FishShape { NORMAL, TALL, LONG, BOTTOM, AXOLOTL }
internal enum class FishPattern { NONE, STRIPE, NEON, CARDINAL, BARS, SPOTS, BELLY, TAIL, VEIL, TRIANGLE }

internal class FishLook(val body: Color, val accent: Color, val pattern: FishPattern = FishPattern.NONE, val shape: FishShape = FishShape.NORMAL)

private fun look(body: Long, accent: Long, pattern: FishPattern = FishPattern.NONE, shape: FishShape = FishShape.NORMAL) =
    FishLook(Color(body), Color(accent), pattern, shape)

/** Ručně laděný vzhled druhů, aby šly v animaci poznat. */
private val LOOKS: Map<String, FishLook> = mapOf(
    "amatitlania-nigrofasciata" to look(0xFFD5D8DA, 0xFF26282A, FishPattern.BARS, FishShape.TALL),
    "ancistrus-sp" to look(0xFF5B4A3A, 0xFFD8C8A0, FishPattern.SPOTS, FishShape.BOTTOM),
    "apistogramma-cacatuoides" to look(0xFFE8C46A, 0xFFE5532B, FishPattern.TAIL),
    "astronotus-ocellatus" to look(0xFF3A3A3A, 0xFFF07A2A, FishPattern.SPOTS, FishShape.TALL),
    "betta-splendens" to look(0xFFD7263D, 0xFF9E1030, FishPattern.VEIL),
    "boraras-brigittae" to look(0xFFF0603C, 0xFF8B1A1A, FishPattern.STRIPE),
    "carassius-auratus" to look(0xFFFF9A1F, 0xFFFFD27A, FishPattern.TAIL),
    "ambystoma-mexicanum" to look(0xFFF7B3C4, 0xFFE0466F, FishPattern.NONE, FishShape.AXOLOTL),
    "caridina-multidentata" to look(0xFFB8C4C0, 0xFF6E7F7A),
    "carinotetraodon-travancoricus" to look(0xFFE8C34A, 0xFF4A4426, FishPattern.SPOTS, FishShape.TALL),
    "chromobotia-macracanthus" to look(0xFFF28C1E, 0xFF1A1A1A, FishPattern.BARS),
    "corydoras-aeneus" to look(0xFF9AA27A, 0xFF2F5A4A, FishPattern.STRIPE, FishShape.BOTTOM),
    "corydoras-paleatus" to look(0xFFB0A890, 0xFF4A4A40, FishPattern.SPOTS, FishShape.BOTTOM),
    "corydoras-panda" to look(0xFFEDE6D6, 0xFF1A1A1A, FishPattern.BARS, FishShape.BOTTOM),
    "crossocheilus-oblongus" to look(0xFFD5C8A4, 0xFF222222, FishPattern.STRIPE, FishShape.LONG),
    "danio-margaritatus" to look(0xFF3B4A6A, 0xFFF26B3A, FishPattern.SPOTS),
    "danio-rerio" to look(0xFFE8E2B8, 0xFF2B4E8C, FishPattern.STRIPE),
    "epalzeorhynchos-bicolor" to look(0xFF1E1E1E, 0xFFE53A1E, FishPattern.TAIL),
    "gymnocorymbus-ternetzi" to look(0xFFC0C0B8, 0xFF222222, FishPattern.BELLY, FishShape.TALL),
    "hemigrammus-erythrozonus" to look(0xFFEBDCC6, 0xFFFF7A2A, FishPattern.STRIPE),
    "hemigrammus-rhodostomus" to look(0xFFDCE4E4, 0xFFE0302A, FishPattern.TAIL),
    "hyphessobrycon-amandae" to look(0xFFFF8A2A, 0xFFFF5A1A),
    "hyphessobrycon-herbertaxelrodi" to look(0xFFC8D0C0, 0xFF1A1A2A, FishPattern.STRIPE),
    "hyphessobrycon-megalopterus" to look(0xFF6E6A8A, 0xFF1A1A1A, FishPattern.NONE, FishShape.TALL),
    "labidochromis-caeruleus" to look(0xFFF5D020, 0xFF1A1A1A),
    "macropodus-opercularis" to look(0xFFE0482A, 0xFF2E6FBF, FishPattern.BARS),
    "maylandia-zebra" to look(0xFF4FB3E0, 0xFF1A2A4A, FishPattern.BARS),
    "melanotaenia-boesemani" to look(0xFF4A6AB0, 0xFFFF8A1A, FishPattern.BELLY, FishShape.TALL),
    "melanotaenia-praecox" to look(0xFF6FA8E8, 0xFFE8302A, FishPattern.TAIL),
    "mikrogeophagus-ramirezi" to look(0xFFE8D040, 0xFF3A6FD8, FishPattern.SPOTS, FishShape.TALL),
    "nannostomus-beckfordi" to look(0xFFE8C8A0, 0xFFD8402A, FishPattern.STRIPE, FishShape.LONG),
    "neocaridina-davidi" to look(0xFFE0201A, 0xFF8A0A0A),
    "neritina-sp" to look(0xFF7A5A2A, 0xFF1A1A1A),
    "otocinclus-sp" to look(0xFFB8AA88, 0xFF3A3020, FishPattern.STRIPE, FishShape.BOTTOM),
    "pangio-kuhlii" to look(0xFFE8A040, 0xFF2A1A10, FishPattern.BARS, FishShape.LONG),
    "paracheirodon-axelrodi" to look(0xFF2AA8E8, 0xFFE8201A, FishPattern.CARDINAL),
    "paracheirodon-innesi" to look(0xFFCFD8DC, 0xFFE8302A, FishPattern.NEON),
    "pelvicachromis-pulcher" to look(0xFFD8C090, 0xFFD8306A, FishPattern.BELLY),
    "pethia-padamya" to look(0xFFE84A2A, 0xFF1A1A1A, FishPattern.SPOTS),
    "planorbella-duryi" to look(0xFFC8962A, 0xFF6A4010),
    "poecilia-latipinna" to look(0xFF9AA0A0, 0xFF4A5A5A, FishPattern.SPOTS),
    "poecilia-reticulata" to look(0xFFC8C8C0, 0xFFFF6A2A, FishPattern.VEIL),
    "poecilia-sphenops" to look(0xFF2A2A2A, 0xFF4A4A4A),
    "poecilia-wingei" to look(0xFF3A8A3A, 0xFFFF6A1A, FishPattern.TAIL),
    "pterophyllum-scalare" to look(0xFFDADAD2, 0xFF2A2A2A, FishPattern.BARS, FishShape.TALL),
    "puntigrus-tetrazona" to look(0xFFE8C040, 0xFF1A1A1A, FishPattern.BARS, FishShape.TALL),
    "symphysodon-aequifasciatus" to look(0xFFE8803A, 0xFF3A9AD8, FishPattern.STRIPE, FishShape.TALL),
    "tanichthys-albonubes" to look(0xFFC8B890, 0xFFE8402A, FishPattern.TAIL),
    "thayeria-boehlkei" to look(0xFFC8C8B0, 0xFF1A1A1A, FishPattern.STRIPE),
    "trichogaster-chuna" to look(0xFFFFA020, 0xFFFF7A10),
    "trichogaster-lalius" to look(0xFFE8402A, 0xFF3AA8E8, FishPattern.BARS, FishShape.TALL),
    "trichopodus-leerii" to look(0xFFB8B0A0, 0xFFF4F4EC, FishPattern.SPOTS, FishShape.TALL),
    "trichopodus-trichopterus" to look(0xFF8AA8C8, 0xFF2A3A5A, FishPattern.SPOTS, FishShape.TALL),
    "trichopsis-pumila" to look(0xFF9A9A70, 0xFF3A6A8A, FishPattern.STRIPE),
    "trigonostigma-heteromorpha" to look(0xFFF0A080, 0xFF1A1A1A, FishPattern.TRIANGLE),
    "xiphophorus-hellerii" to look(0xFFFF6A1A, 0xFFD8201A, FishPattern.STRIPE),
    "xiphophorus-maculatus" to look(0xFFFF6A1A, 0xFF1A1A1A, FishPattern.TAIL),
)

private val DEFAULT_LOOK = look(0xFFFFB74D, 0xFFE07A1F)

/** Zlatá rybka z minihry na pozadí. */
internal val GOLDEN_LOOK = look(0xFFFFD54F, 0xFFFF8F00, FishPattern.VEIL)

internal fun lookFor(id: String): FishLook = LOOKS[id] ?: DEFAULT_LOOK
