package cz.opicebot.akvarko.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.ui.graphics.vector.ImageVector
import cz.opicebot.akvarko.i18n.tr

/** Jediné místo pro 3 typy vody (hodnota `Aquarium.waterType`). */
enum class WaterType(
    val id: String,
    private val cs: String, private val en: String,
    private val subCs: String, private val subEn: String,
    private val shortCs: String, private val shortEn: String,
    val defaultTemp: Double,
    val icon: ImageVector,
) {
    TROPICAL("TROPICAL", "Teplá sladká voda", "Warm freshwater",
        "s topítkem · 22–28 °C · nejvíc druhů", "heated · 22–28 °C · most species",
        "teplá sladká", "warm fresh", 25.0, Icons.Rounded.LocalFireDepartment),
    COLD("COLD", "Studená sladká voda", "Cold freshwater",
        "bez topítka · pokojová teplota 16–22 °C", "unheated · room temperature 16–22 °C",
        "studená sladká", "cold fresh", 18.0, Icons.Rounded.AcUnit),
    MARINE("MARINE", "Mořská voda", "Marine (saltwater)",
        "slaná · 24–27 °C · pro pokročilé", "salt · 24–27 °C · for advanced keepers",
        "mořská", "marine", 25.0, Icons.Rounded.Waves);

    val title: String get() = tr(cs, en)
    val subtitle: String get() = tr(subCs, subEn)
    val short: String get() = tr(shortCs, shortEn)

    companion object {
        /** Neznámá / prázdná hodnota = teplá sladká. */
        fun of(id: String?): WaterType = entries.firstOrNull { it.id == id } ?: TROPICAL
        fun isValid(id: String?) = entries.any { it.id == id }
        fun defaultTemp(id: String?): Double = of(id).defaultTemp
    }
}
