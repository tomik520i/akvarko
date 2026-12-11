package cz.opicebot.akvarko.ui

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

val DAY_LABELS = listOf("Po", "Út", "St", "Čt", "Pá", "So", "Ne")

fun minuteLabel(m: Int): String = "%02d:%02d".format(m / 60, m % 60)

private val timeFmt = DateTimeFormatter.ofPattern("H:mm")
private val dateFmt = DateTimeFormatter.ofPattern("d. M.")

fun dayTimeLabel(z: ZonedDateTime): String {
    val today = LocalDate.now(z.zone)
    val d = z.toLocalDate()
    val day = when (d) {
        today -> "dnes"
        today.plusDays(1) -> "zítra"
        today.minusDays(1) -> "včera"
        else -> d.format(dateFmt)
    }
    return "$day ${z.format(timeFmt)}"
}

fun millisLabel(ms: Long): String = dayTimeLabel(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

fun isoLabel(iso: String): String =
    runCatching { dayTimeLabel(Instant.parse(iso).atZone(ZoneId.systemDefault())) }.getOrDefault(iso)

fun agoLabel(ms: Long, now: Long = System.currentTimeMillis()): String {
    val min = (now - ms) / 60_000
    return when {
        min < 1 -> "právě teď"
        min < 60 -> "před $min min"
        min < 60 * 24 -> "před ${min / 60} h"
        else -> "před ${min / (60 * 24)} d"
    }
}

fun pieces(n: Int): String = when (n) {
    1 -> "1 kus"
    in 2..4 -> "$n kusy"
    else -> "$n kusů"
}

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
fun EmptyState(emoji: String, title: String, text: String, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(emoji, style = MaterialTheme.typography.displayMedium)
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

@Composable
fun KeyValue(key: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(key, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
