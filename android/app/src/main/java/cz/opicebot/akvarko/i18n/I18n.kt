package cz.opicebot.akvarko.i18n

import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Čeština / angličtina. Texty se píšou rovnou v kódu: tr("Česky", "English").
 * Jazyk je snapshot state, takže se po přepnutí v Nastavení překreslí celé UI bez restartu.
 * Automatika: jazyk telefonu čeština/slovenština → cs; jinak země SIM/sítě CZ/SK → cs; jinak en.
 */
object AppLang {
    /** Skutečně použitý jazyk: "cs" nebo "en". */
    var code by mutableStateOf("cs")
        private set

    /** Volba z Nastavení: "auto" | "cs" | "en". */
    var setting by mutableStateOf("auto")
        private set

    val isEn get() = code == "en"

    fun apply(context: Context, choice: String) {
        setting = if (choice in listOf("cs", "en")) choice else "auto"
        code = if (setting == "auto") detect(context) else setting
    }

    fun detect(context: Context): String {
        val loc = Locale.getDefault().language
        if (loc == "cs" || loc == "sk") return "cs"
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val countries = listOfNotNull(
            runCatching { tm?.simCountryIso }.getOrNull(),
            runCatching { tm?.networkCountryIso }.getOrNull(),
        ).map { it.lowercase() }
        if (countries.any { it == "cz" || it == "sk" }) return "cs"
        return "en"
    }
}

/** Text podle aktuálního jazyka. */
fun tr(cs: String, en: String): String = if (AppLang.isEn) en else cs

/** Česká množná čísla (1 / 2–4 / 5+) a anglická (1 / ostatní). */
fun plural(n: Int, one: String, few: String, many: String, enOne: String, enMany: String): String =
    if (AppLang.isEn) (if (n == 1) enOne else enMany)
    else when (n) {
        1 -> one
        in 2..4 -> few
        else -> many
    }

/** Číslo s desetinnou čárkou (cs) nebo tečkou (en), bez zbytečné nuly. */
fun num(d: Double): String {
    val s = if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale.US, "%.1f", d)
    return if (AppLang.isEn) s else s.replace('.', ',')
}

/** Názvy skupin druhů (v species.json jsou česky). */
fun groupName(cz: String): String = if (!AppLang.isEn) cz else when (cz) {
    "Živorodky" -> "Livebearers"
    "Tetry" -> "Tetras"
    "Kaprovité" -> "Barbs, danios & rasboras"
    "Labyrintky" -> "Labyrinth fish"
    "Cichlidy" -> "Cichlids"
    "Sumci a dno" -> "Catfish & bottom dwellers"
    "Studenovodní a ostatní" -> "Coldwater & others"
    "Bezobratlí" -> "Invertebrates"
    "Mořské ryby" -> "Marine fish"
    "Mořští bezobratlí" -> "Marine invertebrates"
    "Vlastní" -> "Custom"
    else -> cz
}
