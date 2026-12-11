package cz.opicebot.akvarko.sync

import android.content.Context
import android.util.Log
import cz.opicebot.akvarko.AppGraph
import cz.opicebot.akvarko.compat.Compatibility
import cz.opicebot.akvarko.data.AquariumActions
import cz.opicebot.akvarko.data.SyncAquarium
import cz.opicebot.akvarko.ui.aquarium.feedStreak
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Nahrává složení akvárií na server – JEN když uživatel v Nastavení zapne „Přispívat do komunitní mapy“
 * nebo „Zobrazovat akvária na webu“. Vypnutí obou pošle Nastavení rovnou a server nahraná data smaže.
 * Změny se sbírají a posílají nejdřív po 8 s klidu, ať se při úpravách neposílá každý klik.
 */
object CommunitySync {
    private const val TAG = "CommunitySync"
    private const val DAY = 86_400_000L

    private data class Snapshot(val share: Boolean, val web: Boolean, val payload: List<SyncAquarium>)

    @OptIn(FlowPreview::class)
    fun start(context: Context, scope: CoroutineScope) {
        val dao = AppGraph.dao
        val sharing = AppGraph.settings.flow.map { it.shareStats to it.webSync }.distinctUntilChanged()
        var wasOn = false
        scope.launch {
            combine(sharing, dao.observeAll(), dao.observeAllStock(), dao.observeFedLog()) { (share, web), aquariums, stock, fed ->
                if (!share && !web) return@combine Snapshot(false, false, emptyList())
                val now = System.currentTimeMillis()
                Snapshot(share, web, aquariums.map { a ->
                    val entries = stock.filter { it.aquariumId == a.id }
                    val fedTimes = fed.filter { it.aquariumId == a.id }.map { it.at }
                    val items = AquariumActions.stockItems(entries)
                    SyncAquarium(
                        localId = a.id,
                        name = a.name,
                        volumeL = a.volumeL,
                        waterType = a.waterType,
                        targetTemp = a.targetTemp,
                        level = if (items.isEmpty()) null else Compatibility.analyze(a.volumeL, a.targetTemp, items).level.name,
                        streakDays = feedStreak(fedTimes),
                        feeds30d = fedTimes.count { it > now - 30 * DAY },
                        lastFedAt = fedTimes.maxOrNull()?.let { Instant.ofEpochMilli(it).toString() },
                        stock = entries.map { it.speciesId to it.count },
                    )
                })
            }
                .distinctUntilChanged()
                .debounce(8_000)
                .collect { snap ->
                    // vypnutí posílá Nastavení hned; tady je to pojistka, kdyby to tehdy nevyšlo (offline)
                    if (snap.share || snap.web || wasOn) upload(snap)
                    wasOn = snap.share || snap.web
                }
        }
    }

    private suspend fun upload(snap: Snapshot) {
        for (attempt in 1..3) {
            try {
                AppGraph.api.syncAquariums(snap.share, snap.web, snap.payload)
                return
            } catch (e: Exception) {
                Log.w(TAG, "sync failed ($attempt): ${e.message}")
                delay(30_000L * attempt)
            }
        }
    }
}
