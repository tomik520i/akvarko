package cz.opicebot.akvarko.data

import android.content.Context
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.StockItem
import cz.opicebot.akvarko.data.db.Aquarium
import cz.opicebot.akvarko.data.db.FeedTime
import cz.opicebot.akvarko.data.db.StockEntry
import cz.opicebot.akvarko.feed.FeedScheduler
import cz.opicebot.akvarko.feed.Notifications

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

    suspend fun addStock(aquariumId: Long, speciesId: String, count: Int) {
        val existing = dao.stock(aquariumId).firstOrNull { it.speciesId == speciesId }
        if (existing != null) dao.updateStock(existing.copy(count = existing.count + count))
        else dao.insertStock(StockEntry(aquariumId = aquariumId, speciesId = speciesId, count = count))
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

    fun suggestedMinutes(feedingsPerDay: Int): List<Int> = when (feedingsPerDay) {
        1 -> listOf(11 * 60)
        2 -> listOf(9 * 60, 18 * 60)
        else -> listOf(8 * 60, 13 * 60, 19 * 60)
    }

    /** Nahradí časy krmení návrhem podle osádky. */
    suspend fun applySuggestion(context: Context, aquariumId: Long, feedingsPerDay: Int) {
        dao.feedTimes(aquariumId).forEach { FeedScheduler.cancel(context, it) }
        dao.deleteFeedTimes(aquariumId)
        suggestedMinutes(feedingsPerDay).forEach { addFeedTime(context, aquariumId, it) }
    }

    fun stockItems(entries: List<StockEntry>): List<StockItem> =
        entries.mapNotNull { e -> AppGraph.species[e.speciesId]?.let { StockItem(it, e.count) } }
}
