package cz.opicebot.akvarko.data

import android.content.Context
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.FeedPlan
import cz.opicebot.akvarko.compat.StockItem
import cz.opicebot.akvarko.data.db.Aquarium
import cz.opicebot.akvarko.data.db.FeedTime
import cz.opicebot.akvarko.data.db.StockEntry
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.feed.Notifications
import cz.opicebot.akvarko.i18n.tr

/** Operace nad akvárii, které zároveň hlídají naplánované alarmy. */
object AquariumActions {
    private val dao get() = AppGraph.dao

    const val DEFAULT_FEED_MINUTE = 11 * 60

    suspend fun create(context: Context, name: String, volumeL: Int, waterType: String, targetTemp: Double?): Long {
        val id = dao.insert(Aquarium(name = name, volumeL = volumeL, waterType = waterType, targetTemp = targetTemp))
        val ftId = dao.insertFeedTime(FeedTime(aquariumId = id, minuteOfDay = DEFAULT_FEED_MINUTE))
        dao.feedTime(ftId)?.let { FeedScheduler.schedule(context, it) }
        return id
    }

    suspend fun update(a: Aquarium) {
        dao.update(a)
        TankShare.localChanged(AppGraph.appContext, a.id)
    }

    suspend fun delete(context: Context, a: Aquarium) {
        dao.feedTimes(a.id).forEach { FeedScheduler.cancel(context, it) }
        FeedScheduler.cancelReminder(context, a.id)
        Notifications.cancelFeed(context, a.id)
        TankShare.onLocalDelete(a.id)
        dao.delete(a)
    }

    suspend fun addStock(aquariumId: Long, speciesId: String, count: Int, juvenile: Boolean = false) {
        val existing = dao.stock(aquariumId).firstOrNull { it.speciesId == speciesId }
        // mláďata + dospělci téhož druhu: vyhrává náročnější fáze (mláďata)
        if (existing != null) dao.updateStock(existing.copy(count = existing.count + count, stage = if (juvenile || existing.stage == "JUV") "JUV" else "ADULT"))
        else dao.insertStock(StockEntry(aquariumId = aquariumId, speciesId = speciesId, count = count, stage = if (juvenile) "JUV" else "ADULT"))
        TankShare.localChanged(AppGraph.appContext, aquariumId)
    }

    suspend fun setCount(entry: StockEntry, count: Int) {
        if (count <= 0) dao.deleteStock(entry) else dao.updateStock(entry.copy(count = count))
        TankShare.localChanged(AppGraph.appContext, entry.aquariumId)
    }

    suspend fun addFeedTime(context: Context, aquariumId: Long, minute: Int) {
        val id = dao.insertFeedTime(FeedTime(aquariumId = aquariumId, minuteOfDay = minute))
        dao.feedTime(id)?.let { FeedScheduler.schedule(context, it) }
        TankShare.localChanged(context, aquariumId)
    }

    suspend fun updateFeedTime(context: Context, ft: FeedTime) {
        dao.updateFeedTime(ft)
        FeedScheduler.schedule(context, ft)
        TankShare.localChanged(context, ft.aquariumId)
    }

    suspend fun deleteFeedTime(context: Context, ft: FeedTime) {
        FeedScheduler.cancel(context, ft)
        dao.deleteFeedTime(ft)
        TankShare.localChanged(context, ft.aquariumId)
    }

    /** Časy (minuty od půlnoci) a maska dnů pro návrh krmení. */
    fun suggestedTimes(plan: FeedPlan): List<Pair<Int, Int>> =
        if (plan.daily) {
            val mins = when (plan.perDay) {
                1 -> listOf(11)
                2 -> listOf(9, 18)
                3 -> listOf(8, 13, 19)
                4 -> listOf(8, 12, 16, 20)
                else -> listOf(7, 10, 13, 16, 19)
            }
            mins.map { it * 60 to FeedTime.ALL_DAYS }
        } else {
            listOf(18 * 60 to FeedTime.approxMask(plan.everyDays))
        }

    /** Nahradí časy krmení návrhem podle osádky. */
    suspend fun applySuggestion(context: Context, aquariumId: Long, plan: FeedPlan) {
        dao.feedTimes(aquariumId).forEach { FeedScheduler.cancel(context, it) }
        dao.deleteFeedTimes(aquariumId)
        val today = java.time.LocalDate.now().toEpochDay()
        suggestedTimes(plan).forEach { (minute, mask) ->
            val ft = FeedTime(
                aquariumId = aquariumId, minuteOfDay = minute, daysMask = mask,
                everyDays = if (plan.daily) 0 else plan.everyDays,
                anchorDay = if (plan.daily) 0 else today,
            )
            val id = dao.insertFeedTime(ft)
            dao.feedTime(id)?.let { FeedScheduler.schedule(context, it) }
        }
        TankShare.localChanged(context, aquariumId)
    }

    /** Klíč aktuálního nastavení krmení pro porovnání s [FeedPlan.key]: iN / d<počet> / custom / none. */
    fun scheduleKey(feedTimes: List<FeedTime>): String {
        val on = feedTimes.filter { it.enabled }
        if (on.isEmpty()) return "none"
        if (on.size == 1 && on[0].everyDays >= 2) return "i${on[0].everyDays}"
        // denní režim: aspoň 5 dní v týdnu se počítá jako „denně“ (odškrtnutý den půstu nevadí)
        if (on.all { it.everyDays < 2 && Integer.bitCount(it.daysMask and FeedTime.ALL_DAYS) >= 5 }) return "d${on.size}"
        return "custom"
    }

    /** Aktuální nastavení krmení slovně („1× denně v 11:00“, „každé 3 dny v 18:00“). */
    fun scheduleText(feedTimes: List<FeedTime>): String {
        val on = feedTimes.filter { it.enabled }.sortedBy { it.minuteOfDay }
        fun hm(m: Int) = "%d:%02d".format(m / 60, m % 60)
        return when (val k = scheduleKey(feedTimes)) {
            "none" -> tr("vypnuto", "off")
            "custom" -> tr("vlastní nastavení", "custom schedule")
            else -> {
                val times = on.joinToString(", ") { hm(it.minuteOfDay) }
                if (k.startsWith("i")) tr("${FeedPlan.everyText(on[0].everyDays)} v $times", "${FeedPlan.everyText(on[0].everyDays)} at $times")
                else tr("${on.size}× denně v $times", "${on.size}× a day at $times")
            }
        }
    }

    /** Změní fázi života u položky osádky. */
    suspend fun setStage(entry: StockEntry, juvenile: Boolean) {
        dao.updateStock(entry.copy(stage = if (juvenile) "JUV" else "ADULT"))
        TankShare.localChanged(AppGraph.appContext, entry.aquariumId)
    }

    fun stockItems(entries: List<StockEntry>): List<StockItem> =
        entries.mapNotNull { e -> AppGraph.species[e.speciesId]?.let { StockItem(it, e.count, e.stage == "JUV") } }
}
