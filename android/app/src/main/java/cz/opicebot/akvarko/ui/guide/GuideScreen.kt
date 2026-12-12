package cz.opicebot.akvarko.ui.guide

import cz.opicebot.akvarko.ai.AskAiContext
import cz.opicebot.akvarko.ai.AskIntent
import cz.opicebot.akvarko.ui.ai.AskAiChip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.i18n.AppLang
import cz.opicebot.akvarko.i18n.tr
import cz.opicebot.akvarko.ui.glass.GlassButton
import cz.opicebot.akvarko.ui.glass.GlassCard
import cz.opicebot.akvarko.ui.glass.GlassPage
import cz.opicebot.akvarko.ui.glass.GlassStyle
import cz.opicebot.akvarko.ui.glass.LocalNavInset
import cz.opicebot.akvarko.ui.glass.OceanSectionTitle
import cz.opicebot.akvarko.ui.glass.OnOcean
import cz.opicebot.akvarko.ui.glass.OnOceanMuted
import cz.opicebot.akvarko.ui.species.SpeciesImage

/** Material ikona podle jména z guide.json (druhá část „fa|Material“); neznámé jméno → informační ikona. */
private fun guideIcon(name: String): ImageVector = when (name) {
    "Autorenew" -> Icons.Rounded.Autorenew
    "Science" -> Icons.Rounded.Science
    "WaterDrop" -> Icons.Rounded.WaterDrop
    "SetMeal" -> Icons.Rounded.SetMeal
    "Restaurant" -> Icons.Rounded.Restaurant
    "Waves" -> Icons.Rounded.Waves
    "Thermostat" -> Icons.Rounded.Thermostat
    "Shield" -> Icons.Rounded.Shield
    "Eco" -> Icons.Rounded.Eco
    "LightMode" -> Icons.Rounded.LightMode
    "WbSunny" -> Icons.Rounded.WbSunny
    "AcUnit" -> Icons.Rounded.AcUnit
    "Groups" -> Icons.Rounded.Groups
    "Checklist" -> Icons.Rounded.Checklist
    else -> Icons.Rounded.Info
}

@Composable
private fun Dots(level: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..3) {
            Box(
                Modifier.size(12.dp).clip(CircleShape).background(
                    if (i <= level) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                )
            )
        }
    }
}

@Composable
private fun Bullets(items: List<GText>) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        for (t in items) Row {
            Text("•  ", style = MaterialTheme.typography.bodyMedium)
            Text(t.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
}

@Composable
fun GuideScreen(onBack: () -> Unit, onTryCombo: (GuideCombo) -> Unit, onOpenSpecies: (String) -> Unit) {
    val context = LocalContext.current
    val data = remember { Guide.load(context) }
    val lang = AppLang.code // změna jazyka překreslí obrazovku
    val combos = remember(lang) { Guide.combos(context) }
    val speciesData = AppGraph.species
    val typeTitle = data.types.associate { it.id to it.title.text }

    GlassPage(title = tr("Začínáme", "Getting started"), onBack = onBack, backIcon = Icons.AutoMirrored.Filled.ArrowBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = LocalNavInset.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                tr(
                    "První akvárium nemusí být složité. Vyber typ vody, pochop záběh a nasazuj pomalu.",
                    "Your first aquarium does not have to be complicated. Pick a water type, understand cycling and stock slowly.",
                ),
                style = MaterialTheme.typography.bodyLarge, color = OnOcean, modifier = Modifier.padding(horizontal = 6.dp),
            )

            OceanSectionTitle(tr("Který typ vody?", "Which water type?"))
            for (ty in data.types) {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Card, shape = RoundedCornerShape(26.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(guideIcon(ty.icon.substringAfter('|', "")), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ty.title.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(ty.sub.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Obtížnost", "Difficulty") + "  ", style = MaterialTheme.typography.labelLarge)
                            Dots(ty.difficulty)
                            Spacer(Modifier.weight(1f))
                            Text(ty.temp, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Label(tr("Cena vybavení", "Equipment cost")); Text(ty.setupCost.text, style = MaterialTheme.typography.bodyMedium)
                        Label(tr("Údržba", "Upkeep")); Text(ty.upkeep.text, style = MaterialTheme.typography.bodyMedium)
                        Label(tr("Co potřebuješ", "What you need")); Bullets(ty.equipment)
                        Label(tr("Výhody", "Pros")); Bullets(ty.pros)
                        Label(tr("Na co si dát pozor", "Watch out for")); Bullets(ty.cons)
                        AskAiChip(AskAiContext(topic = "${ty.title.text}\n${ty.sub.text}", waterType = ty.id), AskIntent.GUIDE_TOPIC, Modifier.padding(top = 8.dp))
                        Label(tr("Příklady druhů", "Example species"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (id in ty.examples) {
                                val s = speciesData[id] ?: continue
                                Row(
                                    Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                        .clickable { onOpenSpecies(id) }.padding(end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SpeciesImage(id, Modifier.size(34.dp).clip(CircleShape), ContentScale.Crop)
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.name, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            OceanSectionTitle(tr("Poctivé srovnání", "An honest comparison"))
            for (row in data.compare) {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(row.label.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        for (ty in data.types) {
                            val v = row.values[ty.id]?.text ?: continue
                            Row {
                                Text(ty.title.text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(112.dp))
                                Text(v, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            OceanSectionTitle(tr("Tipy do začátku", "Tips for the start"))
            for (tip in data.tips) {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Light, shape = RoundedCornerShape(22.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(guideIcon(tip.materialIcon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tip.title.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(tip.text.text, style = MaterialTheme.typography.bodyMedium)
                            AskAiChip(AskAiContext(topic = "${tip.title.text}\n${tip.text.text}"), AskIntent.GUIDE_TOPIC, Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }

            OceanSectionTitle(tr("Osvědčené kombinace", "Proven combinations"))
            for (c in combos) {
                GlassCard(Modifier.fillMaxWidth(), style = GlassStyle.Card, shape = RoundedCornerShape(26.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(c.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val levelLabel = when (c.level) {
                            "advanced" -> tr("pro pokročilé", "advanced")
                            "intermediate" -> tr("mírně pokročilí", "intermediate")
                            else -> tr("pro začátečníky", "beginner")
                        }
                        Text(
                            "${c.volume} l · ${cz.opicebot.akvarko.i18n.num(c.temp)} °C · ${typeTitle[c.water] ?: c.water} · $levelLabel",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for ((id, n) in c.stock) {
                                val s = speciesData[id] ?: continue
                                Row(
                                    Modifier.clip(RoundedCornerShape(16.dp)).clickable { onOpenSpecies(id) },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SpeciesImage(id, Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)), ContentScale.Crop)
                                    Spacer(Modifier.width(8.dp))
                                    Text("$n× ${s.name}", style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.width(6.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(tr("Proč to funguje: ", "Why it works: ") + c.why, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        GlassButton(onClick = { onTryCombo(c) }, tint = MaterialTheme.colorScheme.primary) {
                            Icon(Icons.Rounded.Science, null, Modifier.size(18.dp))
                            Text(tr("Vyzkoušet v zkušebním akváriu", "Try in the playground"))
                        }
                    }
                }
            }
        }
    }
}
