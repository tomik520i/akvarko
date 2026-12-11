package cz.opicebot.akvarko.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.plural
import cz.opicebot.akvarko.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.opicebot.akvarko.compat.Level
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

val DAY_LABELS: List<String> get() = if (AppLang.isEn) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su") else listOf("Po", "Út", "St", "Čt", "Pá", "So", "Ne")

fun minuteLabel(m: Int): String = "%02d:%02d".format(m / 60, m % 60)

private val timeFmt = DateTimeFormatter.ofPattern("H:mm")
private val dateFmtCs = DateTimeFormatter.ofPattern("d. M.")
private val dateFmtEn = DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)

fun dayTimeLabel(z: ZonedDateTime): String {
    val today = LocalDate.now(z.zone)
    val d = z.toLocalDate()
    val day = when (d) {
        today -> tr("dnes", "today")
        today.plusDays(1) -> tr("zítra", "tomorrow")
        today.minusDays(1) -> tr("včera", "yesterday")
        else -> d.format(if (AppLang.isEn) dateFmtEn else dateFmtCs)
    }
    return "$day ${z.format(timeFmt)}"
}

fun millisLabel(ms: Long): String = dayTimeLabel(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

fun isoLabel(iso: String): String =
    runCatching { dayTimeLabel(Instant.parse(iso).atZone(ZoneId.systemDefault())) }.getOrDefault(iso)

fun agoLabel(ms: Long, now: Long = System.currentTimeMillis()): String {
    val min = (now - ms) / 60_000
    return when {
        min < 1 -> tr("právě teď", "just now")
        min < 60 -> tr("před $min min", "$min min ago")
        min < 60 * 24 -> tr("před ${min / 60} h", "${min / 60} h ago")
        else -> tr("před ${min / (60 * 24)} d", "${min / (60 * 24)} d ago")
    }
}

fun pieces(n: Int): String = "$n " + plural(n, "kus", "kusy", "kusů", "pc", "pcs")

@Composable
fun LevelDot(level: Level, modifier: Modifier = Modifier) {
    Box(modifier.size(12.dp).background(level.color(), CircleShape))
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = cz.opicebot.akvarko.ui.glass.OnOceanMuted,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(start = 6.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(84.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f))))
                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(42.dp), tint = cz.opicebot.akvarko.ui.glass.OnOcean) }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, color = cz.opicebot.akvarko.ui.glass.OnOcean, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = cz.opicebot.akvarko.ui.glass.OnOceanMuted, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

/** Malá ikona + text v řádku (místo emoji na začátku textu). */
@Composable
fun IconLine(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    tint: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val size = with(LocalDensity.current) { style.fontSize.toDp() } + 2.dp
        Icon(icon, null, Modifier.size(size), tint = if (tint != Color.Unspecified) tint else if (color != Color.Unspecified) color else LocalContentColor.current)
        Spacer(Modifier.width(6.dp))
        Text(text, style = style, color = color, fontWeight = fontWeight)
    }
}

@Composable
fun KeyValue(key: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(key, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
