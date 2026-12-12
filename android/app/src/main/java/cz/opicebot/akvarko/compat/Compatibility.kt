package cz.opicebot.akvarko.compat

import cz.opicebot.akvarko.data.Species
import cz.opicebot.akvarko.i18n.num
import cz.opicebot.akvarko.i18n.tr
import kotlin.math.roundToInt

enum class Level { OK, WARN, BAD }

data class Issue(
    val level: Level,
    val title: String,
    val detail: String,
    val speciesIds: Set<String>,
)

data class StockItem(val species: Species, val count: Int, val juvenile: Boolean = false)

/** Návrh krmení: buď N× denně ([perDay]), nebo N× týdně ([perWeek]) ve dnech [weekDays] (0 = po … 6 = ne). */
/** Připomínky se nastaví podle spodní hranice; [hiPerWeek] je horní hranice doporučení (jen pro text). */
data class FeedPlan(val perDay: Int = 0, val perWeek: Int = 0, val hiPerWeek: Int = 0) {
    val daily get() = perDay > 0

    /** Týdenní plán převedený na interval: každých N dní (2–7); u denního plánu 0. */
    val everyDays: Int
        get() = if (daily) 0 else Math.round(7 / ((perWeek + minOf(hiPerWeek, 7)) / 2.0)).toInt().coerceIn(2, 7)

    /** Klíč plánu pro porovnání s aktuálním nastavením: „d<N>“ (denně) nebo „i<N>“ (interval). */
    val key: String get() = if (daily) "d$perDay" else "i$everyDays"

    val text: String
        get() {
            if (daily) {
                val hi = (hiPerWeek / 7.0).roundToInt().coerceIn(perDay, 5)
                val n = if (hi > perDay) "$perDay–$hi" else "$perDay"
                return tr("${n}× denně", "${n}× a day")
            }
            val range = when {
                hiPerWeek >= 7 -> tr("${perWeek}× týdně až denně", "${perWeek}× a week to daily")
                hiPerWeek > perWeek -> tr("${perWeek}–${hiPerWeek}× týdně", "${perWeek}–${hiPerWeek}× a week")
                else -> tr("${perWeek}× týdně", "${perWeek}× a week")
            }
            return "${everyText(everyDays)} ($range)"
        }

    companion object {
        /** „každé 3 dny“ / „každých 5 dní“ / „every 3 days“. */
        fun everyText(n: Int): String =
            tr(if (n in 2..4) "každé $n dny" else "každých $n dní", "every $n days")
    }
}

data class Report(
    val level: Level,
    val issues: List<Issue>,
    val tempRange: ClosedFloatingPointRange<Double>?,
    val phRange: ClosedFloatingPointRange<Double>?,
    val loadPercent: Int,
) {
    val idealTemp: Double? get() = tempRange?.let { ((it.start + it.endInclusive) / 2 * 2).roundToInt() / 2.0 }
}

/** Výsledek pro dvojici druhů: 0 hodí se, 1 opatrně, 2 nehodí se (stejná pravidla jako komunitní mapa na webu). */
data class PairVerdict(val level: Int, val reasons: List<String>)


/**
 * Pravidla kompatibility – bez AI, čistá logika nad parametry druhů.
 * Všechno je orientační: skutečné chování ryb se může lišit.
 */
object Compatibility {

    /** `waterType`: TROPICAL / COLD / MARINE; null = podle osádky (sladkovodní × mořské druhy spolu nejdou). */
    fun analyze(volumeL: Int, targetTemp: Double?, stock: List<StockItem>, waterType: String? = null): Report {
        val items = stock.filter { it.count > 0 }
        if (items.isEmpty()) return Report(Level.OK, emptyList(), null, null, 0)

        val issues = mutableListOf<Issue>()
        val all = items.map { it.species }

        // --- typ vody (sladká / brakická / mořská)
        val wt = waterType?.uppercase()
        if (wt == "MARINE") {
            for (s in all.filter { it.isFresh }) {
                issues += Issue(
                    Level.BAD, tr("${s.name} je sladkovodní – do mořského akvária nepatří", "${s.name} is a freshwater species – it doesn't belong in a marine tank"),
                    tr("Ve slané vodě by sladkovodní druh dlouho nepřežil.", "A freshwater species would not survive long in salt water."),
                    setOf(s.id),
                )
            }
        } else if (wt != null) {
            for (s in all.filter { it.isMarine }) {
                issues += Issue(
                    Level.BAD, tr("${s.name} je mořský druh – potřebuje slanou vodu", "${s.name} is a marine species – it needs saltwater"),
                    tr("Ve sladké vodě mořský druh nepřežije.", "A marine species cannot survive in fresh water."),
                    setOf(s.id),
                )
            }
        } else {
            val fresh = all.filter { it.isFresh }
            val marine = all.filter { it.isMarine }
            if (fresh.isNotEmpty() && marine.isNotEmpty()) {
                issues += Issue(
                    Level.BAD, tr("Sladkovodní a mořské druhy nemůžou žít spolu", "Freshwater and marine species can't live together"),
                    tr("Sladkovodní druhy potřebují sladkou vodu, mořské slanou – každé patří do jiného akvária.", "Freshwater species need fresh water and marine species need salt water – each belongs in its own tank."),
                    (fresh + marine).map { it.id }.toSet(),
                )
            }
        }
        if (wt != null) {
            for (s in all.filter { it.isBrackish }) {
                issues += Issue(
                    Level.WARN, tr("${s.name} má nejraději brakickou vodu (trochu soli)", "${s.name} prefers brackish water (a little salt)"),
                    tr("Brakický druh se ve sladké ani plně mořské vodě nebude cítit nejlépe – potřebuje vodu s trochou soli.", "A brackish species is not at its best in fresh or full-strength sea water – it needs water with a little salt."),
                    setOf(s.id),
                )
            }
        }

        // --- teplota
        val tLo = all.maxOf { it.tMin }
        val tHi = all.minOf { it.tMax }
        val tempRange: ClosedFloatingPointRange<Double>?
        if (tLo > tHi) {
            val needsWarm = all.maxBy { it.tMin }
            val needsCold = all.minBy { it.tMax }
            issues += Issue(
                Level.BAD, tr("Nesedí teplota", "Temperature mismatch"),
                tr("${needsWarm.name} potřebuje aspoň ${fmt(needsWarm.tMin)} °C, ale ${needsCold.name} snese nejvýš ${fmt(needsCold.tMax)} °C.",
                    "${needsWarm.name} needs at least ${fmt(needsWarm.tMin)} °C, but ${needsCold.name} tolerates at most ${fmt(needsCold.tMax)} °C."),
                setOf(needsWarm.id, needsCold.id),
            )
            tempRange = null
        } else {
            tempRange = tLo..tHi
            if (tHi - tLo < 1.0 && all.size > 1) {
                issues += Issue(Level.WARN, tr("Úzké teplotní rozmezí", "Narrow temperature range"), tr("Všem vyhovuje jen ${fmt(tLo)}–${fmt(tHi)} °C.", "Only ${fmt(tLo)}–${fmt(tHi)} °C suits everyone."), all.map { it.id }.toSet())
            }
            if (targetTemp != null) {
                val outside = all.filter { targetTemp < it.tMin || targetTemp > it.tMax }
                for (s in outside) {
                    issues += Issue(
                        Level.WARN, tr("${s.name}: teplota ${fmt(targetTemp)} °C mimo rozsah", "${s.name}: ${fmt(targetTemp)} °C is out of range"),
                        tr("${s.name} se daří při ${fmt(s.tMin)}–${fmt(s.tMax)} °C. Ideální teplota pro celou osádku je ${fmt(tLo)}–${fmt(tHi)} °C.",
                            "${s.name} does well at ${fmt(s.tMin)}–${fmt(s.tMax)} °C. The ideal temperature for the whole tank is ${fmt(tLo)}–${fmt(tHi)} °C."),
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
                if (gap > 0.5) Level.BAD else Level.WARN, tr("Nesedí pH", "pH mismatch"),
                tr("${a.name} chce pH aspoň ${fmt(a.phMin)}, ${b.name} nejvýš ${fmt(b.phMax)}.", "${a.name} wants pH of at least ${fmt(a.phMin)}, ${b.name} at most ${fmt(b.phMax)}."),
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
                        Level.BAD, tr("${p.name} může sežrat: ${prey.name}", "${p.name} may eat: ${prey.name}"),
                        tr("Dospělý jedinec (${fmt(p.size)} cm) loví živočichy menší než cca ${fmt(p.size * p.pred)} cm – ${prey.name} má ${fmt(prey.size)} cm.",
                            "An adult (${fmt(p.size)} cm) hunts animals smaller than about ${fmt(p.size * p.pred)} cm – ${prey.name} is ${fmt(prey.size)} cm."),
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
                    issues += Issue(Level.BAD, tr("${f.name} loví krevetky", "${f.name} hunts shrimp"), tr("Sežere i dospělé krevetky (${shrimps.joinToString { it.name }}).", "It eats even adult shrimp (${shrimps.joinToString { it.name }})."), setOf(f.id) + shrimps.map { it.id })
                } else {
                    issues += Issue(Level.WARN, tr("${f.name} loví mladé krevetky", "${f.name} hunts baby shrimp"), tr("Dospělé krevetky přežijí, ale mláďata budou mizet. Pomůže hodně rostlin a mechu.", "Adult shrimp survive, but the babies will disappear. Lots of plants and moss help."), setOf(f.id) + shrimps.map { it.id })
                }
            }
        }

        // --- šneci
        val snails = all.filter { it.isSnail }
        if (snails.isNotEmpty()) {
            for (f in all.filter { it.snails }) {
                issues += Issue(Level.WARN, tr("${f.name} požírá šneky", "${f.name} eats snails"), tr("Šneci (${snails.joinToString { it.name }}) pravděpodobně nepřežijí.", "The snails (${snails.joinToString { it.name }}) will probably not survive."), setOf(f.id) + snails.map { it.id })
            }
        }

        // --- obojživelníci (axolotl) patří do samostatného akvária
        for (a in all.filter { it.isAmphibian }) {
            val fish = all.filter { it.isFish }
            if (fish.isNotEmpty()) {
                issues += Issue(
                    Level.BAD, tr("${a.name} a ryby nejdou dohromady", "${a.name} and fish don’t mix"),
                    tr("Ryby mu okusují jemné žábry a stresují ho, menší ryby naopak sám sežere. Axolotl patří do samostatného studeného akvária.",
                        "Fish nibble its delicate gills and stress it, and it eats smaller fish itself. An axolotl belongs in its own cold-water tank."),
                    setOf(a.id) + fish.map { it.id },
                )
            }
        }

        // --- okusovači ploutví
        for (n in all.filter { it.nip }) {
            for (v in all.filter { it.longFins && it.id != n.id }) {
                issues += Issue(Level.WARN, tr("${n.name} okusuje ploutve", "${n.name} nips fins"), tr("${v.name} má dlouhé ploutve a bude terčem.", "${v.name} has long fins and will be a target."), setOf(n.id, v.id))
            }
        }

        // --- agresivní vs. mírumilovné
        for (a in all.filter { it.temper == "A" }) {
            for (v in all.filter { it.isFish && it.temper == "P" && it.id != a.id && it.size <= a.size }) {
                val alreadyPrey = v.size < a.size * a.pred
                if (!alreadyPrey) {
                    issues += Issue(Level.WARN, tr("${a.name} může šikanovat: ${v.name}", "${a.name} may bully: ${v.name}"), tr("Agresivní / teritoriální druh s mírumilovnou rybou – hodně úkrytů a prostoru.", "An aggressive / territorial species with a peaceful fish – give lots of hiding places and space."), setOf(a.id, v.id))
                }
            }
        }

        // --- per druh: hejno, objem, samci
        for (item in items) {
            val s = item.species
            if (s.school > 0 && item.count < s.school) {
                issues += Issue(
                    Level.WARN, tr("${s.name}: malá skupina", "${s.name}: group too small"),
                    if (s.isFish) tr("Je to hejnová ryba – máš ${item.count} ks, doporučeno aspoň ${s.school}.", "It’s a schooling fish – you have ${item.count}, at least ${s.school} recommended.")
                    else tr("Doporučeno aspoň ${s.school} ks, máš ${item.count}.", "At least ${s.school} recommended, you have ${item.count}."),
                    setOf(s.id),
                )
            }
            if (volumeL < s.vol) {
                issues += Issue(
                    if (volumeL < s.vol * 0.75) Level.BAD else Level.WARN, tr("${s.name}: malé akvárium", "${s.name}: tank too small"),
                    tr("Potřebuje aspoň ${s.vol} l, akvárium má $volumeL l.", "Needs at least ${s.vol} l, the tank has $volumeL l."),
                    setOf(s.id),
                )
            }
            if (s.males && item.count > 1) {
                val betta = s.id == "betta-splendens"
                issues += Issue(
                    if (betta) Level.BAD else Level.WARN, tr("${s.name}: samci se perou", "${s.name}: males fight"),
                    if (betta) tr("Pokud je mezi nimi víc než 1 samec, budou bojovat až do smrti. Samice jen ve větší skupině a velkém akváriu.",
                        "With more than 1 male they will fight to the death. Females only in a larger group and a big tank.")
                    else tr("Drž jen 1 samce na víc samic, nebo zajisti dost místa a úkrytů.", "Keep only 1 male per several females, or provide plenty of space and hiding places."),
                    setOf(s.id),
                )
            }
        }

        // --- zatížení (hrubý odhad: cca 1 cm ryby na 1,5 l pro malé ryby)
        val cm = items.filter { it.species.isFish || it.species.isAmphibian }.sumOf { it.count * it.species.size }
        val load = if (volumeL > 0) (cm / (volumeL * 1.5) * 100).roundToInt() else 0
        if (load > 150) {
            issues += Issue(Level.BAD, tr("Přerybněno (odhad $load %)", "Overstocked (est. $load %)"), tr("Na $volumeL l je ryb hodně. Zvaž větší akvárium nebo menší osádku.", "That’s a lot of fish for $volumeL l. Consider a bigger tank or fewer fish."), emptySet())
        } else if (load > 100) {
            issues += Issue(Level.WARN, tr("Hodně ryb (odhad $load %)", "Many fish (est. $load %)"), tr("Akvárium je na hraně – silnější filtr a častější výměny vody.", "The tank is at its limit – use a stronger filter and change water more often."), emptySet())
        }

        val sorted = issues.distinctBy { it.title }.sortedByDescending { it.level.ordinal }
        val level = sorted.maxOfOrNull { it.level } ?: Level.OK
        return Report(level, sorted, tempRange, phRange, load)
    }

    /** Rychlé posouzení dvojice druhů (komunitní mapa). Odpovídá `pair()` v `mapa.js`. */
    fun pair(a: Species, b: Species): PairVerdict {
        val out = mutableListOf<Pair<Int, String>>()
        val lo = maxOf(a.tMin, b.tMin)
        val hi = minOf(a.tMax, b.tMax)
        if (lo > hi) {
            out += 2 to tr("Nesedí teplota (${fmt(a.tMin)}–${fmt(a.tMax)} vs. ${fmt(b.tMin)}–${fmt(b.tMax)} °C)", "Temperature mismatch (${fmt(a.tMin)}–${fmt(a.tMax)} vs. ${fmt(b.tMin)}–${fmt(b.tMax)} °C)")
        } else if (hi - lo < 1) {
            out += 1 to tr("Úzké společné teploty: ${fmt(lo)}–${fmt(hi)} °C", "Narrow shared temperature: ${fmt(lo)}–${fmt(hi)} °C")
        }
        for ((f, m) in listOf(a to b, b to a)) {
            if (f.isFresh && m.isMarine) out += 2 to tr("${f.name} je sladkovodní, ${m.name} mořský", "${f.name} is freshwater, ${m.name} is marine")
        }
        val pLo = maxOf(a.phMin, b.phMin)
        val pHi = minOf(a.phMax, b.phMax)
        if (pLo > pHi) out += (if (pLo - pHi > 0.5) 2 else 1) to tr("Nesedí pH", "pH mismatch")
        for ((p, prey) in listOf(a to b, b to a)) {
            if (p.pred > 0 && !prey.isSnail && prey.size < p.size * p.pred) {
                out += 2 to tr("${p.name} může sežrat: ${prey.name}", "${p.name} may eat: ${prey.name}")
            }
        }
        for ((f, sh) in listOf(a to b, b to a)) {
            if (sh.isShrimp && f.isFish && f.shrimp > 0 && f.pred == 0.0) {
                out += if (f.shrimp >= 2) 2 to tr("${f.name} loví krevetky", "${f.name} hunts shrimp")
                else 1 to tr("${f.name} loví mladé krevetky", "${f.name} hunts baby shrimp")
            }
            if (sh.isSnail && f.snails) out += 1 to tr("${f.name} požírá šneky", "${f.name} eats snails")
            if (f.isAmphibian && sh.isFish) out += 2 to tr("Axolotl patří do akvária bez ryb", "Axolotls belong in a tank without fish")
            if (f.nip && sh.longFins) out += 1 to tr("${f.name} okusuje ploutve", "${f.name} nips fins")
            if (f.temper == "A" && sh.isFish && sh.temper == "P" && sh.size <= f.size && !(sh.size < f.size * f.pred)) {
                out += 1 to tr("${f.name} může šikanovat: ${sh.name}", "${f.name} may bully: ${sh.name}")
            }
        }
        val reasons = out.distinctBy { it.second }.sortedByDescending { it.first }
        return PairVerdict(reasons.maxOfOrNull { it.first } ?: 0, reasons.map { it.second })
    }

    /**
     * Druhy, které jde přidat bez nového problému. `waterType` MARINE → jen mořské druhy, TROPICAL / COLD → jen sladkovodní
     * (a brakické); null = podle osádky (mořská osádka → mořské, jinak sladkovodní).
     */
    fun suggestions(volumeL: Int, targetTemp: Double?, stock: List<StockItem>, candidates: List<Species>, limit: Int = 20, waterType: String? = null): List<Species> {
        val present = stock.map { it.species.id }.toSet()
        val marine = (waterType?.uppercase() ?: if (stock.any { it.count > 0 && it.species.isMarine }) "MARINE" else "TROPICAL") == "MARINE"
        val wt = if (marine) "MARINE" else (waterType?.uppercase() ?: "TROPICAL")
        val base = analyze(volumeL, targetTemp, stock, wt)
        val baseTitles = base.issues.map { it.title }.toSet()
        return candidates.asSequence()
            .filter { it.id !in present }
            .filter { it.isMarine == marine }
            .filter { c ->
                val r = analyze(volumeL, targetTemp, stock + StockItem(c, maxOf(c.school, 1)), wt)
                r.issues.none { it.title !in baseTitles }
            }
            .sortedWith(compareBy<Species> { if (it.isFish) 0 else 1 }.thenBy { it.name })
            .take(limit)
            .toList()
    }

    /** Návrh krmení podle osádky: nejnáročnější druh (a fáze života) vyhrává. */
    fun suggestedFeeding(stock: List<StockItem>): FeedPlan {
        val live = stock.filter { it.count > 0 }
        var cands = live.filter { it.species.isFish || it.species.isAmphibian }
        if (cands.isEmpty()) cands = live.filter { it.species.isShrimp || it.species.isSnail }
        if (cands.isEmpty()) return FeedPlan(perDay = 1)
        val max = cands.maxOf { it.species.feedPerWeek(it.juvenile) }
        val hi = maxOf(max, cands.maxOf { it.species.feedPerWeekMax(it.juvenile) })
        return if (max >= 7) FeedPlan(perDay = (max / 7.0).roundToInt().coerceIn(1, 5), hiPerWeek = hi)
        else FeedPlan(perWeek = max.coerceAtLeast(1), hiPerWeek = hi)
    }

    fun fmt(d: Double): String = num(d)
}
