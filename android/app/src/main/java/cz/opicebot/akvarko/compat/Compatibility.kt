package cz.opicebot.akvarko.compat

import cz.opicebot.akvarko.data.Species
import kotlin.math.roundToInt

enum class Level { OK, WARN, BAD }

data class Issue(
    val level: Level,
    val title: String,
    val detail: String,
    val speciesIds: Set<String>,
)

data class StockItem(val species: Species, val count: Int)

data class Report(
    val level: Level,
    val issues: List<Issue>,
    val tempRange: ClosedFloatingPointRange<Double>?,
    val phRange: ClosedFloatingPointRange<Double>?,
    val loadPercent: Int,
) {
    val idealTemp: Double? get() = tempRange?.let { ((it.start + it.endInclusive) / 2 * 2).roundToInt() / 2.0 }
}

/**
 * Pravidla kompatibility – bez AI, čistá logika nad parametry druhů.
 * Všechno je orientační: skutečné chování ryb se může lišit.
 */
object Compatibility {

    fun analyze(volumeL: Int, targetTemp: Double?, stock: List<StockItem>): Report {
        val items = stock.filter { it.count > 0 }
        if (items.isEmpty()) return Report(Level.OK, emptyList(), null, null, 0)

        val issues = mutableListOf<Issue>()
        val all = items.map { it.species }

        // --- teplota
        val tLo = all.maxOf { it.tMin }
        val tHi = all.minOf { it.tMax }
        val tempRange: ClosedFloatingPointRange<Double>?
        if (tLo > tHi) {
            val needsWarm = all.maxBy { it.tMin }
            val needsCold = all.minBy { it.tMax }
            issues += Issue(
                Level.BAD, "Nesedí teplota",
                "${needsWarm.cz} potřebuje aspoň ${fmt(needsWarm.tMin)} °C, ale ${needsCold.cz} snese nejvýš ${fmt(needsCold.tMax)} °C.",
                setOf(needsWarm.id, needsCold.id),
            )
            tempRange = null
        } else {
            tempRange = tLo..tHi
            if (tHi - tLo < 1.0 && all.size > 1) {
                issues += Issue(Level.WARN, "Úzké teplotní rozmezí", "Všem vyhovuje jen ${fmt(tLo)}–${fmt(tHi)} °C.", all.map { it.id }.toSet())
            }
            if (targetTemp != null) {
                val outside = all.filter { targetTemp < it.tMin || targetTemp > it.tMax }
                for (s in outside) {
                    issues += Issue(
                        Level.WARN, "${s.cz}: teplota ${fmt(targetTemp)} °C mimo rozsah",
                        "${s.cz} se daří při ${fmt(s.tMin)}–${fmt(s.tMax)} °C. Ideální teplota pro celou osádku je ${fmt(tLo)}–${fmt(tHi)} °C.",
                        setOf(s.id),
                    )
                }
            }
        }

        // --- pH
        val pLo = all.maxOf { it.phMin }
        val pHi = all.minOf { it.phMax }
        val phRange: ClosedFloatingPointRange<Double>?
        if (pLo > pHi) {
            val a = all.maxBy { it.phMin }
            val b = all.minBy { it.phMax }
            val gap = pLo - pHi
            issues += Issue(
                if (gap > 0.5) Level.BAD else Level.WARN, "Nesedí pH",
                "${a.cz} chce pH aspoň ${fmt(a.phMin)}, ${b.cz} nejvýš ${fmt(b.phMax)}.",
                setOf(a.id, b.id),
            )
            phRange = null
        } else {
            phRange = pLo..pHi
        }

        // --- dravci × kořist
        for (p in all.filter { it.pred > 0 }) {
            for (prey in all) {
                if (prey.id == p.id || prey.isSnail) continue
                if (prey.size < p.size * p.pred) {
                    issues += Issue(
                        Level.BAD, "${p.cz} může sežrat: ${prey.cz}",
                        "Dospělý jedinec (${fmt(p.size)} cm) loví živočichy menší než cca ${fmt(p.size * p.pred)} cm – ${prey.cz} má ${fmt(prey.size)} cm.",
                        setOf(p.id, prey.id),
                    )
                }
            }
        }

        // --- krevetky
        val shrimps = all.filter { it.isShrimp }
        if (shrimps.isNotEmpty()) {
            for (f in all.filter { it.isFish && it.shrimp > 0 && it.pred == 0.0 }) {
                if (f.shrimp >= 2) {
                    issues += Issue(Level.BAD, "${f.cz} loví krevetky", "Sežere i dospělé krevetky (${shrimps.joinToString { it.cz }}).", setOf(f.id) + shrimps.map { it.id })
                } else {
                    issues += Issue(Level.WARN, "${f.cz} loví mladé krevetky", "Dospělé krevetky přežijí, ale mláďata budou mizet. Pomůže hodně rostlin a mechu.", setOf(f.id) + shrimps.map { it.id })
                }
            }
        }

        // --- šneci
        val snails = all.filter { it.isSnail }
        if (snails.isNotEmpty()) {
            for (f in all.filter { it.snails }) {
                issues += Issue(Level.WARN, "${f.cz} požírá šneky", "Šneci (${snails.joinToString { it.cz }}) pravděpodobně nepřežijí.", setOf(f.id) + snails.map { it.id })
            }
        }

        // --- obojživelníci (axolotl) patří do samostatného akvária
        for (a in all.filter { it.isAmphibian }) {
            val fish = all.filter { it.isFish }
            if (fish.isNotEmpty()) {
                issues += Issue(
                    Level.BAD, "${a.cz} a ryby nejdou dohromady",
                    "Ryby mu okusují jemné žábry a stresují ho, menší ryby naopak sám sežere. Axolotl patří do samostatného studeného akvária.",
                    setOf(a.id) + fish.map { it.id },
                )
            }
        }

        // --- okusovači ploutví
        for (n in all.filter { it.nip }) {
            for (v in all.filter { it.longFins && it.id != n.id }) {
                issues += Issue(Level.WARN, "${n.cz} okusuje ploutve", "${v.cz} má dlouhé ploutve a bude terčem.", setOf(n.id, v.id))
            }
        }

        // --- agresivní vs. mírumilovné
        for (a in all.filter { it.temper == "A" }) {
            for (v in all.filter { it.isFish && it.temper == "P" && it.id != a.id && it.size <= a.size }) {
                val alreadyPrey = v.size < a.size * a.pred
                if (!alreadyPrey) {
                    issues += Issue(Level.WARN, "${a.cz} může šikanovat: ${v.cz}", "Agresivní / teritoriální druh s mírumilovnou rybou – hodně úkrytů a prostoru.", setOf(a.id, v.id))
                }
            }
        }

        // --- per druh: hejno, objem, samci
        for (item in items) {
            val s = item.species
            if (s.school > 0 && item.count < s.school) {
                issues += Issue(
                    Level.WARN, "${s.cz}: malá skupina",
                    if (s.isFish) "Je to hejnová ryba – máš ${item.count} ks, doporučeno aspoň ${s.school}." else "Doporučeno aspoň ${s.school} ks, máš ${item.count}.",
                    setOf(s.id),
                )
            }
            if (volumeL < s.vol) {
                issues += Issue(
                    if (volumeL < s.vol * 0.75) Level.BAD else Level.WARN, "${s.cz}: malé akvárium",
                    "Potřebuje aspoň ${s.vol} l, akvárium má $volumeL l.",
                    setOf(s.id),
                )
            }
            if (s.males && item.count > 1) {
                val betta = s.id == "betta-splendens"
                issues += Issue(
                    if (betta) Level.BAD else Level.WARN, "${s.cz}: samci se perou",
                    if (betta) "Pokud je mezi nimi víc než 1 samec, budou bojovat až do smrti. Samice jen ve větší skupině a velkém akváriu."
                    else "Drž jen 1 samce na víc samic, nebo zajisti dost místa a úkrytů.",
                    setOf(s.id),
                )
            }
        }

        // --- zatížení (hrubý odhad: cca 1 cm ryby na 1,5 l pro malé ryby)
        val cm = items.filter { it.species.isFish || it.species.isAmphibian }.sumOf { it.count * it.species.size }
        val load = if (volumeL > 0) (cm / (volumeL * 1.5) * 100).roundToInt() else 0
        if (load > 150) {
            issues += Issue(Level.BAD, "Přerybněno (odhad $load %)", "Na $volumeL l je ryb hodně. Zvaž větší akvárium nebo menší osádku.", emptySet())
        } else if (load > 100) {
            issues += Issue(Level.WARN, "Hodně ryb (odhad $load %)", "Akvárium je na hraně – silnější filtr a častější výměny vody.", emptySet())
        }

        val sorted = issues.distinctBy { it.title }.sortedByDescending { it.level.ordinal }
        val level = sorted.maxOfOrNull { it.level } ?: Level.OK
        return Report(level, sorted, tempRange, phRange, load)
    }

    /** Druhy, které jde přidat bez nového problému (🟢). */
    fun suggestions(volumeL: Int, targetTemp: Double?, stock: List<StockItem>, candidates: List<Species>, limit: Int = 20): List<Species> {
        val present = stock.map { it.species.id }.toSet()
        val base = analyze(volumeL, targetTemp, stock)
        val baseTitles = base.issues.map { it.title }.toSet()
        return candidates.asSequence()
            .filter { it.id !in present }
            .filter { c ->
                val r = analyze(volumeL, targetTemp, stock + StockItem(c, maxOf(c.school, 1)))
                r.issues.none { it.title !in baseTitles }
            }
            .sortedWith(compareBy<Species> { if (it.isFish) 0 else 1 }.thenBy { it.cz })
            .take(limit)
            .toList()
    }

    /** Návrh krmení podle osádky: počet krmení denně. */
    fun suggestedFeedingsPerDay(stock: List<StockItem>): Int {
        val fish = stock.filter { (it.species.isFish || it.species.isAmphibian) && it.count > 0 }
        if (fish.isEmpty()) return 1
        return fish.maxOf { it.species.feed }.coerceIn(1, 3)
    }

    fun fmt(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else String.format("%.1f", d).replace('.', ',')
}
