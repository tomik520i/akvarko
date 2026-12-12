package cz.opicebot.akvarko.ui.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.opicebot.akvarko.ai.AskAi
import cz.opicebot.akvarko.ai.AskAiContext
import cz.opicebot.akvarko.ai.AskIntent
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.glass.GlassButton

/** Velké tlačítko „Zeptat se AI“. [intents] = nabídka záměrů (u jednoho se chipy nezobrazí). */
@Composable
fun AskAiButton(ctx: AskAiContext, intents: List<String>, modifier: Modifier = Modifier, label: String = tr("Zeptat se AI", "Ask an AI")) {
    var open by remember { mutableStateOf(false) }
    GlassButton(onClick = { open = true }, modifier = modifier) {
        Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
        Text(label)
    }
    if (open) AskAiSheet(ctx, intents, onDismiss = { open = false })
}

/** Malé tlačítko vedle varování, tipu nebo krmení. */
@Composable
fun AskAiChip(ctx: AskAiContext, intent: String, modifier: Modifier = Modifier, label: String = tr("Zeptat se AI", "Ask an AI")) {
    var open by remember { mutableStateOf(false) }
    AssistChip(
        onClick = { open = true },
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp)) },
        modifier = modifier,
    )
    if (open) AskAiSheet(ctx, listOf(intent), onDismiss = { open = false })
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AskAiSheet(ctx: AskAiContext, intents: List<String>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var intent by remember { mutableStateOf(intents.first()) }
    var question by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }
    val prompt = remember(intent, question, ctx) { AskAi.build(context, intent, ctx, question) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                Text(tr("Zeptat se AI", "Ask an AI"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(
                tr("Zkopíruj dotaz, otevři ChatGPT, Claude nebo jinou AI a vlož ho tam – dostaneš podrobnou odpověď přímo k tvému akváriu.",
                    "Copy the question, open ChatGPT, Claude or another AI and paste it there – you will get a detailed answer about your own aquarium."),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (intents.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    intents.forEach { i ->
                        FilterChip(i == intent, { intent = i }, label = { Text(AskAi.intentLabel(context, i)) })
                    }
                }
            }
            Text(tr("Nevíš, na co se zeptat? Klepni:", "Not sure what to ask? Tap one:"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AskAi.examples(context, intent).forEach { ex ->
                    AssistChip(onClick = { question = ex }, label = { Text(ex) })
                }
            }
            OutlinedTextField(
                question, { question = it.take(600) }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 5,
                label = {
                    Text(if (intent == AskIntent.PROBLEM) tr("Co se děje? (příznaky, co se změnilo)", "What is happening? (symptoms, what changed)")
                    else tr("Tvoje otázka (nepovinné)", "Your question (optional)"))
                },
            )
            GlassButton(
                onClick = { copyText(context, prompt) }, modifier = Modifier.fillMaxWidth(),
                tint = MaterialTheme.colorScheme.primary, height = 56.dp,
            ) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(20.dp))
                Text(tr("Zkopírovat dotaz", "Copy the question"), fontWeight = FontWeight.Bold)
            }
            GlassButton(onClick = { share(context, prompt) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                Text(tr("Sdílet do AI appky", "Share to an AI app"))
            }
            Text(
                if (showPreview) tr("Skrýt náhled", "Hide preview") else tr("Ukázat, co se zkopíruje", "Show what will be copied"),
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clickable { showPreview = !showPreview }.padding(vertical = 6.dp),
            )
            if (showPreview) {
                Column(Modifier.fillMaxWidth().height(260.dp).verticalScroll(rememberScrollState())) {
                    Text(prompt, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(
                tr("Vlož do libovolné AI – ChatGPT, Claude, Gemini… Akvárko žádnou AI nepoužívá a nic neodesílá.",
                    "Paste it into any AI – ChatGPT, Claude, Gemini… Aquarko does not use any AI and sends nothing."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Aquarko", text))
    Toast.makeText(context, tr("Zkopírováno – vlož to do své AI", "Copied – paste it into your AI"), Toast.LENGTH_LONG).show()
}

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    context.startActivity(Intent.createChooser(send, tr("Sdílet dotaz", "Share the question")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
