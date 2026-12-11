package cz.opicebot.akvarko.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "akvarko_settings")

data class AppSettings(
    // krmení
    val snoozeMinutes: Int = 120,
    val dismissRepeatMinutes: Int = 60,
    val maxRepeats: Int = 3,
    val quietEnabled: Boolean = true,
    val quietFrom: Int = 22 * 60,
    val quietTo: Int = 7 * 60,
    val skipIfFedWithinMinutes: Int = 90,
    // účet
    val userToken: String? = null,
    val userId: Long = 0,
    val userName: String? = null,
    // zprávy
    val notifyReplies: Boolean = true,
    val lastUserMsgId: Long = 0,
    // admin
    val adminToken: String? = null,
    val adminName: String? = null,
    val adminNotify: Boolean = true,
    val lastAdminMsgId: Long = 0,
    // fórum nápadů (-1 = ještě neinicializováno, první poll jen nastaví výchozí bod)
    val notifyIdeas: Boolean = true,
    val lastIdeaCommentId: Long = -1,
    val lastAdminIdeaId: Long = -1,
    // aktualizace
    val notifiedVersionCode: Int = 0,
    val onboardingDone: Boolean = false,
    // hravé pozadí
    val liveBackground: Boolean = true,
    val goldenFish: Int = 0,
    val fedBackground: Int = 0,
    // jazyk: auto | cs | en
    val language: String = "auto",
    // komunita (obojí dobrovolné, výchozí vypnuto)
    val shareStats: Boolean = false,
    val webSync: Boolean = false,
)

class SettingsStore(private val context: Context) {
    private object K {
        val snooze = intPreferencesKey("snooze_min")
        val dismissRepeat = intPreferencesKey("dismiss_repeat_min")
        val maxRepeats = intPreferencesKey("max_repeats")
        val quietEnabled = booleanPreferencesKey("quiet_enabled")
        val quietFrom = intPreferencesKey("quiet_from")
        val quietTo = intPreferencesKey("quiet_to")
        val skipIfFed = intPreferencesKey("skip_if_fed_min")
        val userToken = stringPreferencesKey("user_token")
        val userId = longPreferencesKey("user_id")
        val userName = stringPreferencesKey("user_name")
        val notifyReplies = booleanPreferencesKey("notify_replies")
        val lastUserMsgId = longPreferencesKey("last_user_msg_id")
        val adminToken = stringPreferencesKey("admin_token")
        val adminName = stringPreferencesKey("admin_name")
        val adminNotify = booleanPreferencesKey("admin_notify")
        val lastAdminMsgId = longPreferencesKey("last_admin_msg_id")
        val notifyIdeas = booleanPreferencesKey("notify_ideas")
        val lastIdeaCommentId = longPreferencesKey("last_idea_comment_id")
        val lastAdminIdeaId = longPreferencesKey("last_admin_idea_id")
        val notifiedVersion = intPreferencesKey("notified_version")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val liveBackground = booleanPreferencesKey("live_background")
        val goldenFish = intPreferencesKey("golden_fish")
        val fedBackground = intPreferencesKey("fed_background")
        val language = stringPreferencesKey("language")
        val shareStats = booleanPreferencesKey("share_stats")
        val webSync = booleanPreferencesKey("web_sync")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p -> p.toSettings() }

    suspend fun get(): AppSettings = flow.first()

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            snoozeMinutes = this[K.snooze] ?: d.snoozeMinutes,
            dismissRepeatMinutes = this[K.dismissRepeat] ?: d.dismissRepeatMinutes,
            maxRepeats = this[K.maxRepeats] ?: d.maxRepeats,
            quietEnabled = this[K.quietEnabled] ?: d.quietEnabled,
            quietFrom = this[K.quietFrom] ?: d.quietFrom,
            quietTo = this[K.quietTo] ?: d.quietTo,
            skipIfFedWithinMinutes = this[K.skipIfFed] ?: d.skipIfFedWithinMinutes,
            userToken = this[K.userToken],
            userId = this[K.userId] ?: 0,
            userName = this[K.userName],
            notifyReplies = this[K.notifyReplies] ?: d.notifyReplies,
            lastUserMsgId = this[K.lastUserMsgId] ?: 0,
            adminToken = this[K.adminToken],
            adminName = this[K.adminName],
            adminNotify = this[K.adminNotify] ?: d.adminNotify,
            lastAdminMsgId = this[K.lastAdminMsgId] ?: 0,
            notifyIdeas = this[K.notifyIdeas] ?: d.notifyIdeas,
            lastIdeaCommentId = this[K.lastIdeaCommentId] ?: -1,
            lastAdminIdeaId = this[K.lastAdminIdeaId] ?: -1,
            notifiedVersionCode = this[K.notifiedVersion] ?: 0,
            onboardingDone = this[K.onboardingDone] ?: false,
            liveBackground = this[K.liveBackground] ?: d.liveBackground,
            goldenFish = this[K.goldenFish] ?: 0,
            fedBackground = this[K.fedBackground] ?: 0,
            language = this[K.language] ?: d.language,
            shareStats = this[K.shareStats] ?: false,
            webSync = this[K.webSync] ?: false,
        )
    }

    suspend fun setSnooze(min: Int) = context.dataStore.edit { it[K.snooze] = min }
    suspend fun setDismissRepeat(min: Int) = context.dataStore.edit { it[K.dismissRepeat] = min }
    suspend fun setMaxRepeats(n: Int) = context.dataStore.edit { it[K.maxRepeats] = n }
    suspend fun setQuiet(enabled: Boolean, from: Int, to: Int) = context.dataStore.edit {
        it[K.quietEnabled] = enabled; it[K.quietFrom] = from; it[K.quietTo] = to
    }
    suspend fun setSkipIfFed(min: Int) = context.dataStore.edit { it[K.skipIfFed] = min }

    suspend fun setUser(token: String?, id: Long, name: String?) = context.dataStore.edit {
        if (token == null) it.remove(K.userToken) else it[K.userToken] = token
        it[K.userId] = id
        if (name == null) it.remove(K.userName) else it[K.userName] = name
        it[K.lastUserMsgId] = 0
        it[K.lastIdeaCommentId] = -1
    }
    suspend fun setUserName(name: String) = context.dataStore.edit { it[K.userName] = name }
    suspend fun setNotifyReplies(v: Boolean) = context.dataStore.edit { it[K.notifyReplies] = v }
    suspend fun setLastUserMsgId(id: Long) = context.dataStore.edit {
        if ((it[K.lastUserMsgId] ?: 0) < id) it[K.lastUserMsgId] = id
    }

    suspend fun setAdmin(token: String?, name: String?, lastMsgId: Long = 0) = context.dataStore.edit {
        if (token == null) it.remove(K.adminToken) else it[K.adminToken] = token
        if (name == null) it.remove(K.adminName) else it[K.adminName] = name
        it[K.lastAdminMsgId] = lastMsgId
        it[K.lastAdminIdeaId] = -1
    }
    suspend fun setAdminNotify(v: Boolean) = context.dataStore.edit { it[K.adminNotify] = v }
    suspend fun setLastAdminMsgId(id: Long) = context.dataStore.edit {
        if ((it[K.lastAdminMsgId] ?: 0) < id) it[K.lastAdminMsgId] = id
    }

    suspend fun setNotifyIdeas(v: Boolean) = context.dataStore.edit { it[K.notifyIdeas] = v }
    suspend fun setLastIdeaCommentId(id: Long) = context.dataStore.edit {
        if ((it[K.lastIdeaCommentId] ?: -1) < id) it[K.lastIdeaCommentId] = id
    }
    suspend fun setLastAdminIdeaId(id: Long) = context.dataStore.edit {
        if ((it[K.lastAdminIdeaId] ?: -1) < id) it[K.lastAdminIdeaId] = id
    }

    suspend fun setNotifiedVersion(code: Int) = context.dataStore.edit { it[K.notifiedVersion] = code }
    suspend fun setOnboardingDone() = context.dataStore.edit { it[K.onboardingDone] = true }
    suspend fun setLiveBackground(v: Boolean) = context.dataStore.edit { it[K.liveBackground] = v }
    suspend fun addGoldenFish() = context.dataStore.edit { it[K.goldenFish] = (it[K.goldenFish] ?: 0) + 1 }
    suspend fun addFedBackground() = context.dataStore.edit { it[K.fedBackground] = (it[K.fedBackground] ?: 0) + 1 }
    suspend fun setLanguage(v: String) = context.dataStore.edit { it[K.language] = v }
    suspend fun setSharing(shareStats: Boolean, webSync: Boolean) = context.dataStore.edit {
        it[K.shareStats] = shareStats; it[K.webSync] = webSync
    }
}
