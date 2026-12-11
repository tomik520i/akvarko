package cz.opicebot.akvarko.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.ui.graphics.vector.ImageVector
import cz.opicebot.akvarko.i18n.tr
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import cz.opicebot.akvarko.compat.Level

private val Light = lightColorScheme(
    primary = Color(0xFF0F7C8C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB8ECF2),
    onPrimaryContainer = Color(0xFF00363D),
    secondary = Color(0xFFE08A1E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB5),
    onSecondaryContainer = Color(0xFF2B1700),
    background = Color(0xFFF4F8F9),
    surface = Color(0xFFF4F8F9),
    surfaceContainer = Color(0xFFE8F0F2),
    surfaceContainerHigh = Color(0xFFE1EBEE),
    surfaceContainerLow = Color(0xFFFFFFFF),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF4FC3D4),
    onPrimary = Color(0xFF00363D),
    primaryContainer = Color(0xFF004F58),
    onPrimaryContainer = Color(0xFFB8ECF2),
    secondary = Color(0xFFFFB86B),
    onSecondary = Color(0xFF482900),
    secondaryContainer = Color(0xFF673D00),
    onSecondaryContainer = Color(0xFFFFDDB5),
    background = Color(0xFF0D1A1E),
    surface = Color(0xFF0D1A1E),
    surfaceContainer = Color(0xFF16272C),
    surfaceContainerHigh = Color(0xFF1C3036),
    surfaceContainerLow = Color(0xFF132328),
)

@Composable
fun AkvarkoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

val OkColor = Color(0xFF2E7D32)
val WarnColor = Color(0xFFE09B00)
val BadColor = Color(0xFFC62828)

fun Level.color(): Color = when (this) {
    Level.OK -> OkColor
    Level.WARN -> WarnColor
    Level.BAD -> BadColor
}

fun Level.icon(): ImageVector = when (this) {
    Level.OK -> Icons.Rounded.CheckCircle
    Level.WARN -> Icons.Rounded.Warning
    Level.BAD -> Icons.Rounded.Block
}

fun Level.label(): String = when (this) {
    Level.OK -> tr("V pohodě", "All good")
    Level.WARN -> tr("Pozor", "Caution")
    Level.BAD -> tr("Problém", "Problem")
}
