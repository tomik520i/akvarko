package cz.opicebot.akvarko.ui.glass

import cz.opicebot.akvarko.i18n.tr
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.random.Random

/** Pozadí, které „vidí“ všechna skla (LayerBackdrop z AppNav). */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Kolik místa dole zabírá plovoucí lišta (obsah pod ní musí mít padding). */
val LocalNavInset = staticCompositionLocalOf { 0.dp }

/** Barva textu přímo na podmořském pozadí. */
val OnOcean = Color(0xFFF2FBFD)
val OnOceanMuted = Color(0xCCE3F4F8)

private val hasBlur = Build.VERSION.SDK_INT >= 31

enum class GlassStyle { Hero, Card, Light }

/** Barva „mléka“ ve skle – zajistí čitelnost textu (na starších Androidech bez blur hustší). */
@Composable
fun glassSurfaceColor(style: GlassStyle = GlassStyle.Card): Color {
    val dark = isSystemInDarkTheme()
    val base = if (dark) Color(0xFF0B2530) else Color.White
    val alpha = when {
        !hasBlur -> if (dark) 0.86f else 0.88f
        style == GlassStyle.Hero -> if (dark) 0.34f else 0.42f
        style == GlassStyle.Light -> if (dark) 0.50f else 0.62f
        else -> if (dark) 0.42f else 0.55f
    }
    return base.copy(alpha = alpha)
}

/** Základní skleněný povrch. */
fun Modifier.glass(
    backdrop: Backdrop?,
    shape: Shape,
    surface: Color,
    style: GlassStyle = GlassStyle.Card,
    tint: Color = Color.Unspecified,
): Modifier {
    if (backdrop == null) {
        return this.then(Modifier.graphicsLayer { this.shape = shape; clip = true })
    }
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            when (style) {
                GlassStyle.Hero -> { blur(6.dp.toPx()); lens(20.dp.toPx(), 36.dp.toPx(), depthEffect = true) }
                GlassStyle.Card -> { blur(10.dp.toPx()); lens(12.dp.toPx(), 20.dp.toPx()) }
                GlassStyle.Light -> blur(14.dp.toPx())
            }
        },
        onDrawSurface = {
            drawRect(surface)
            if (tint != Color.Unspecified) drawRect(tint)
        },
    )
}

/** Skleněná karta – náhrada za Material Card. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(26.dp),
    style: GlassStyle = GlassStyle.Card,
    tint: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.975f else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "press")
    val haptic = LocalHapticFeedback.current
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glass(LocalBackdrop.current, shape, glassSurfaceColor(style), style, tint)
            .then(
                if (onClick != null) Modifier.clickable(interaction, indication = null, role = Role.Button) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                } else Modifier
            ),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

/** Tekuté skleněné tlačítko (kapsle) – při stisku se „nafoukne“. */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    horizontalPadding: Dp = 18.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.06f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow), label = "btn")
    val haptic = LocalHapticFeedback.current
    val tinted = tint != Color.Unspecified
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.45f }
            .glass(LocalBackdrop.current, CircleShape, glassSurfaceColor(GlassStyle.Hero), GlassStyle.Hero, if (tinted) tint.copy(alpha = 0.78f) else Color.Unspecified)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .height(height)
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (tinted) Color.White else MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

/** Kulaté skleněné tlačítko s ikonou. */
@Composable
fun GlassIconButton(icon: ImageVector, contentDescription: String?, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Color.Unspecified) {
    GlassButton(onClick = onClick, modifier = modifier.size(44.dp), tint = tint, height = 44.dp, horizontalPadding = 0.dp) {
        Icon(icon, contentDescription, Modifier.size(22.dp))
    }
}

/** Horní lišta stránky – velký nadpis přímo na vodě + skleněná tlačítka. */
@Composable
fun GlassTopBar(title: String, onBack: (() -> Unit)? = null, backIcon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null && backIcon != null) {
            GlassIconButton(backIcon, tr("Zpět", "Back"), onBack)
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            style = if (onBack == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = OnOcean,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

/** Kostra stránky: horní lišta + obsah + volitelné plovoucí tlačítko nad spodní lištou. */
@Composable
fun GlassPage(
    title: String,
    onBack: (() -> Unit)? = null,
    backIcon: ImageVector? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floating: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        GlassTopBar(title, onBack, backIcon, actions)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize(), content = content)
            if (floating != null) {
                Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = LocalNavInset.current + 16.dp)) { floating() }
            }
        }
    }
}

/** Segmentový přepínač s „tekutou“ kapkou, která přejíždí mezi volbami. */
@Composable
fun GlassSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val backdrop = LocalBackdrop.current
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(46.dp)
            .glass(backdrop, CircleShape, glassSurfaceColor(GlassStyle.Light), GlassStyle.Light),
    ) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow), label = "seg")
        Box(
            Modifier
                .offset(x = x)
                .width(w)
                .fillMaxHeight()
                .padding(4.dp)
                .glass(backdrop, CircleShape, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), GlassStyle.Hero),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null) {
                            if (i != selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (i == selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

data class NavItem(val route: String, val label: String, val icon: ImageVector)

/** Plovoucí skleněná spodní lišta s tekutým indikátorem. */
@Composable
fun GlassNavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val backdrop = LocalBackdrop.current
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(68.dp)
            .glass(backdrop, CircleShape, glassSurfaceColor(GlassStyle.Hero), GlassStyle.Hero),
    ) {
        val w = maxWidth / items.size
        val x by animateDpAsState(w * selected.coerceAtLeast(0), spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), label = "nav")
        if (selected >= 0) {
            Box(
                Modifier
                    .offset(x = x)
                    .width(w)
                    .fillMaxHeight()
                    .padding(6.dp)
                    .glass(backdrop, CircleShape, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), GlassStyle.Hero),
            )
        }
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, item ->
                val active = i == selected
                val iconScale by animateFloatAsState(if (active) 1.15f else 1f, spring(dampingRatio = 0.4f), label = "icon")
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) {
                            if (!active) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val c = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Icon(item.icon, null, tint = c, modifier = Modifier.size(24.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale })
                    Text(item.label, style = MaterialTheme.typography.labelSmall, color = c, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

/**
 * Podmořská scéna za vším obsahem: hloubka, světelné paprsky, bubliny, písek a rostliny.
 * Je statická (žádná nekonečná animace) – skla ji jen lámou při scrollu, šetří to baterii.
 */
@Composable
fun OceanBackground(modifier: Modifier = Modifier, night: Float = 0f) {
    val dark = isSystemInDarkTheme()
    val bubbles = remember { List(46) { Triple(Random(it * 31 + 7).nextFloat(), Random(it * 17 + 3).nextFloat(), Random(it * 13 + 1).nextFloat()) } }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // voda
        drawRect(
            Brush.verticalGradient(
                if (dark) listOf(Color(0xFF0F5568), Color(0xFF07303F), Color(0xFF031A24), Color(0xFF020F16))
                else listOf(Color(0xFF7FDBEA), Color(0xFF2FA7BF), Color(0xFF0F6F8C), Color(0xFF0A4A63)),
            ),
        )
        // barevné „světla“ pro hezký lom ve skle
        drawCircle(Brush.radialGradient(listOf(Color(0x66FFB74D), Color.Transparent), Offset(w * 0.15f, h * 0.78f), w * 0.55f), w * 0.55f, Offset(w * 0.15f, h * 0.78f))
        drawCircle(Brush.radialGradient(listOf(Color(0x5580DEEA), Color.Transparent), Offset(w * 0.9f, h * 0.18f), w * 0.6f), w * 0.6f, Offset(w * 0.9f, h * 0.18f))
        drawCircle(Brush.radialGradient(listOf(Color(0x40F06292), Color.Transparent), Offset(w * 0.85f, h * 0.6f), w * 0.4f), w * 0.4f, Offset(w * 0.85f, h * 0.6f))
        // paprsky světla od hladiny
        val rays = listOf(0.08f to 0.10f, 0.30f to 0.06f, 0.52f to 0.12f, 0.74f to 0.07f)
        rays.forEach { (x0, width) ->
            val p = Path().apply {
                moveTo(w * x0, 0f)
                lineTo(w * (x0 + width), 0f)
                lineTo(w * (x0 + width * 2.6f + 0.12f), h * 0.85f)
                lineTo(w * (x0 + 0.08f), h * 0.85f)
                close()
            }
            drawPath(p, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.10f else 0.20f), Color.Transparent), 0f, h * 0.85f))
        }
        // bubliny
        bubbles.forEach { (bx, by, bs) ->
            val r = 2.dp.toPx() + bs * 7.dp.toPx()
            val c = Offset(w * (0.05f + bx * 0.9f), h * (0.05f + by * 0.8f))
            drawCircle(Color.White.copy(alpha = 0.10f + bs * 0.12f), r, c, style = Stroke(1.2.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.18f), r * 0.28f, c + Offset(-r * 0.35f, -r * 0.35f))
        }
        // rostliny
        val weedColor = if (dark) Color(0xFF0E3B2E) else Color(0xFF1B6B4F)
        listOf(0.04f, 0.12f, 0.2f, 0.78f, 0.87f, 0.95f).forEachIndexed { i, x ->
            val top = h * (0.62f + (i % 3) * 0.06f)
            val p = Path().apply {
                moveTo(w * x, h)
                cubicTo(w * (x - 0.05f), h * 0.9f, w * (x + 0.05f), top + (h - top) * 0.4f, w * (x + 0.01f), top)
                cubicTo(w * (x + 0.07f), top + (h - top) * 0.45f, w * (x + 0.02f), h * 0.9f, w * (x + 0.035f), h)
                close()
            }
            drawPath(p, weedColor.copy(alpha = 0.75f))
        }
        // písek
        val sand = Path().apply {
            moveTo(0f, h * 0.93f)
            cubicTo(w * 0.25f, h * 0.9f, w * 0.55f, h * 0.96f, w, h * 0.91f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(sand, Brush.verticalGradient(if (dark) listOf(Color(0xFF5C4A2E), Color(0xFF2E2416)) else listOf(Color(0xFFE8D3A2), Color(0xFFC9A96A)), h * 0.9f, h))
        // noc 🌙 (tichý režim): voda ztmavne a nad hladinou vykoukne měsíc
        if (night > 0.01f) {
            drawRect(Color(0xFF020A1C).copy(alpha = 0.42f * night))
            val mc = Offset(w * 0.8f, h * 0.075f)
            val glow = w * 0.42f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFDDEBFF).copy(alpha = 0.30f * night), Color.Transparent), mc, glow), glow, mc)
            drawCircle(Color(0xFFF4F8FF).copy(alpha = 0.88f * night), w * 0.055f, mc)
            drawCircle(Color(0xFFC9D6E8).copy(alpha = 0.7f * night), w * 0.012f, mc + Offset(-w * 0.018f, -w * 0.01f))
            drawCircle(Color(0xFFC9D6E8).copy(alpha = 0.6f * night), w * 0.008f, mc + Offset(w * 0.02f, w * 0.016f))
        }
    }
}

/**
 * Jak moc je „noc“ (0..1) v minutě [minute] dne pro okno [from]–[to] (může jít přes půlnoc).
 * Na začátku a konci okna se 45 minut plynule stmívá / rozednívá.
 */
internal fun nightAmount(minute: Int, from: Int, to: Int, fade: Int = 45): Float {
    val inside = if (from <= to) minute in from until to else (minute >= from || minute < to)
    if (!inside || from == to) return 0f
    val sinceStart = (minute - from + 1440) % 1440
    val untilEnd = (to - minute + 1440) % 1440
    return (minOf(sinceStart, untilEnd).toFloat() / fade).coerceIn(0f, 1f)
}

/** Nadpis sekce přímo na vodě. */
@Composable
fun OceanSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = OnOceanMuted,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp),
    )
}
