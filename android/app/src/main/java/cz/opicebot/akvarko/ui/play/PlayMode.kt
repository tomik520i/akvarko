package cz.opicebot.akvarko.ui.play

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.data.AppSettings
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.IconLine
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassIconButton

private val Gold = Color(0xFFFFC107)

/**
 * Režim „jen pozadí“: schová celé rozhraní a nechá jen živé akvárium na pozadí,
 * se kterým si člověk hraje (ťuknutí, krmení, zlatá rybka). Obrazovka je průhledná
 * a dotyky mimo tlačítka propouští do pozadí (zpracovává je AppNav).
 */
@Composable
fun PlayModeScreen(onExit: () -> Unit) {
    val s by AppGraph.settings.flow.collectAsStateWithLifecycle(initialValue = AppSettings())
    var help by rememberSaveable { mutableStateOf(true) }
    BackHandler { if (help) help = false else onExit() }
    ImmersiveSystemBars()

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassIconButton(Icons.Rounded.Close, tr("Zpět do appky", "Back to the app"), onExit)
            Spacer(Modifier.weight(1f))
            GlassButton(onClick = { help = true }, height = 44.dp, horizontalPadding = 14.dp) {
                IconLine(Icons.Rounded.Star, "${s.goldenFish}", tint = Gold, fontWeight = FontWeight.Bold)
                IconLine(Icons.Rounded.Restaurant, "${s.fedBackground}×", tint = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            GlassIconButton(Icons.AutoMirrored.Rounded.HelpOutline, tr("Nápověda", "Help"), { help = !help })
        }

        AnimatedVisibility(
            visible = help,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
        ) {
            GlassCard(Modifier.widthIn(max = 520.dp).fillMaxWidth(), onClick = { help = false }) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Hraj si s akváriem", "Play with the aquarium"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    HelpLine(Icons.Rounded.TouchApp, tr("Ťukni do vody – rybky se leknou a rozprchnou.", "Tap the water – the fish get startled and scatter."))
                    HelpLine(Icons.Rounded.Restaurant, tr("Podrž prst – nasypeš krmení a rybky si pro něj připlavou.", "Press and hold – you drop food and the fish come to eat."))
                    HelpLine(Icons.Rounded.Star, tr("Občas proplave zlatá rybka – chyť ji ťuknutím. Počítá se to!", "Now and then a golden fish swims by – tap it to catch it. It counts!"), Gold)
                    HelpLine(Icons.Rounded.SetMeal, tr("Plavou tu druhy z tvých akvárií.", "The fish here are the species from your tanks."))
                    HelpLine(Icons.Rounded.Bedtime, tr("V tichých hodinách se setmí a rybky odpočívají.", "During quiet hours it gets dark and the fish rest."))
                    HelpLine(Icons.Rounded.Waves, tr("Ťukni sem a nápověda zmizí. Zpět se dostaneš křížkem nebo tlačítkem Zpět.", "Tap here to hide this help. The cross or the Back button takes you back."))
                }
            }
        }
    }
}

@Composable
private fun HelpLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: Color = MaterialTheme.colorScheme.primary) {
    IconLine(icon, text, style = MaterialTheme.typography.bodyLarge, tint = tint)
}

/** Na celou obrazovku: skryje stavový a navigační pruh (přejetím od okraje se ukážou). */
@Composable
private fun ImmersiveSystemBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val ctl = window?.let { WindowCompat.getInsetsController(it, view) }
        ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctl?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { ctl?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
