package com.hamzacode.gigwake.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gigwake_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val IS_ARMED = booleanPreferencesKey("is_armed")
        val ALWAYS_ARMED = booleanPreferencesKey("always_armed")
        val SCHEDULE_START_MINUTES = intPreferencesKey("schedule_start_minutes")
        val SCHEDULE_END_MINUTES = intPreferencesKey("schedule_end_minutes")
        val WATCHED_PACKAGES = stringSetPreferencesKey("watched_packages")
        val ALARM_KEYWORDS_JSON = stringPreferencesKey("alarm_keywords_json")
        val IGNORE_KEYWORDS_JSON = stringPreferencesKey("ignore_keywords_json")
        val ALARM_SOUND_URI = stringPreferencesKey("alarm_sound_uri")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val READ_NOTIFICATION_TEXT = booleanPreferencesKey("read_notification_text")
        val FLASHLIGHT_ENABLED = booleanPreferencesKey("flashlight_enabled")
        val HOLD_TO_STOP_SECONDS = intPreferencesKey("hold_to_stop_seconds")
        val HISTORY_JSON = stringPreferencesKey("history_json")
        val IS_LIFETIME_UNLOCKED = booleanPreferencesKey("is_lifetime_unlocked")
        val LOCAL_TRIAL_ALARMS_USED = intPreferencesKey("local_trial_alarms_used")
    }

    val settingsFlow: Flow<GigWakeSettings> = context.dataStore.data.map { prefs ->
        GigWakeSettings(
            isArmed = prefs[Keys.IS_ARMED] ?: true,
            alwaysArmed = prefs[Keys.ALWAYS_ARMED] ?: false,
            scheduleStartMinutes = prefs[Keys.SCHEDULE_START_MINUTES] ?: (23 * 60),
            scheduleEndMinutes = prefs[Keys.SCHEDULE_END_MINUTES] ?: (7 * 60),
            watchedPackages = prefs[Keys.WATCHED_PACKAGES] ?: emptySet(),
            alarmKeywords = parseStringList(prefs[Keys.ALARM_KEYWORDS_JSON], DefaultKeywords.ALARM),
            ignoreKeywords = parseStringList(prefs[Keys.IGNORE_KEYWORDS_JSON], DefaultKeywords.IGNORE),
            alarmSoundUri = prefs[Keys.ALARM_SOUND_URI] ?: "",
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            readNotificationText = prefs[Keys.READ_NOTIFICATION_TEXT] ?: false,
            flashlightEnabled = prefs[Keys.FLASHLIGHT_ENABLED] ?: true,
            holdToStopSeconds = (prefs[Keys.HOLD_TO_STOP_SECONDS] ?: 3).coerceIn(2, 10),
            isLifetimeUnlocked = prefs[Keys.IS_LIFETIME_UNLOCKED] ?: false,
            localTrialAlarmsUsed = prefs[Keys.LOCAL_TRIAL_ALARMS_USED] ?: 0
        )
    }

    val historyFlow: Flow<List<HistoryEntry>> = context.dataStore.data.map { prefs ->
        parseHistory(prefs[Keys.HISTORY_JSON])
    }

    suspend fun getCurrentSettings(): GigWakeSettings = settingsFlow.first()

    suspend fun setArmed(armed: Boolean) {
        context.dataStore.edit { it[Keys.IS_ARMED] = armed }
    }

    suspend fun setAlwaysArmed(alwaysArmed: Boolean) {
        context.dataStore.edit { it[Keys.ALWAYS_ARMED] = alwaysArmed }
    }

    suspend fun setSchedule(startMinutes: Int, endMinutes: Int) {
        context.dataStore.edit {
            it[Keys.SCHEDULE_START_MINUTES] = startMinutes
            it[Keys.SCHEDULE_END_MINUTES] = endMinutes
        }
    }

    suspend fun toggleWatchedPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.WATCHED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(packageName)) {
                current.remove(packageName)
            }
            prefs[Keys.WATCHED_PACKAGES] = current
        }
    }

    suspend fun setWatchedPackages(packages: Set<String>) {
        context.dataStore.edit { it[Keys.WATCHED_PACKAGES] = packages }
    }

    suspend fun setAlarmKeywords(keywords: List<String>) {
        context.dataStore.edit {
            it[Keys.ALARM_KEYWORDS_JSON] = encodeStringList(keywords)
        }
    }

    suspend fun setIgnoreKeywords(keywords: List<String>) {
        context.dataStore.edit {
            it[Keys.IGNORE_KEYWORDS_JSON] = encodeStringList(keywords)
        }
    }

    suspend fun setAlarmSoundUri(uri: String) {
        context.dataStore.edit { it[Keys.ALARM_SOUND_URI] = uri }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setReadNotificationText(enabled: Boolean) {
        context.dataStore.edit { it[Keys.READ_NOTIFICATION_TEXT] = enabled }
    }

    suspend fun setFlashlightEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLASHLIGHT_ENABLED] = enabled }
    }

    suspend fun setHoldToStopSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.HOLD_TO_STOP_SECONDS] = seconds.coerceIn(2, 10) }
    }

    suspend fun setLifetimeUnlocked(unlocked: Boolean) {
        context.dataStore.edit { it[Keys.IS_LIFETIME_UNLOCKED] = unlocked }
    }

    suspend fun setLocalTrialAlarmsUsed(count: Int) {
        context.dataStore.edit { it[Keys.LOCAL_TRIAL_ALARMS_USED] = count.coerceAtLeast(0) }
    }

    suspend fun incrementLocalTrialAlarmsUsed() {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.LOCAL_TRIAL_ALARMS_USED] ?: 0
            prefs[Keys.LOCAL_TRIAL_ALARMS_USED] = current + 1
        }
    }

    suspend fun appendHistory(entry: HistoryEntry) {
        context.dataStore.edit { prefs ->
            val existing = parseHistory(prefs[Keys.HISTORY_JSON]).toMutableList()
            existing.add(0, entry)
            val trimmed = existing.take(MAX_HISTORY_ITEMS)
            prefs[Keys.HISTORY_JSON] = encodeHistory(trimmed)
        }
    }

    suspend fun markHistoryAcknowledged(entryId: String, acknowledgedAtMillis: Long) {
        context.dataStore.edit { prefs ->
            val updated = parseHistory(prefs[Keys.HISTORY_JSON]).map { item ->
                if (item.id == entryId) item.copy(acknowledgedAtMillis = acknowledgedAtMillis) else item
            }
            prefs[Keys.HISTORY_JSON] = encodeHistory(updated)
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { it.remove(Keys.HISTORY_JSON) }
    }

    private fun encodeStringList(items: List<String>): String {
        val array = JSONArray()
        items.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { array.put(it) }
        return array.toString()
    }

    private fun parseStringList(raw: String?, fallback: List<String>): List<String> {
        if (raw == null) return fallback
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun encodeHistory(entries: List<HistoryEntry>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("timestampMillis", entry.timestampMillis)
                put("packageName", entry.packageName)
                put("appName", entry.appName)
                put("title", entry.title)
                put("textPreview", entry.textPreview)
                put("decision", entry.decision.name)
                put("reason", entry.reason)
                if (entry.acknowledgedAtMillis != null) {
                    put("acknowledgedAtMillis", entry.acknowledgedAtMillis)
                }
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun parseHistory(raw: String?): List<HistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val decisionName = obj.optString("decision", FilterDecision.IGNORED_FILTER.name)
                    val decision = FilterDecision.entries.firstOrNull { it.name == decisionName }
                        ?: FilterDecision.IGNORED_FILTER
                    add(
                        HistoryEntry(
                            id = obj.optString("id"),
                            timestampMillis = obj.optLong("timestampMillis"),
                            packageName = obj.optString("packageName"),
                            appName = obj.optString("appName"),
                            title = obj.optString("title"),
                            textPreview = obj.optString("textPreview"),
                            decision = decision,
                            reason = obj.optString("reason"),
                            acknowledgedAtMillis = if (obj.has("acknowledgedAtMillis")) {
                                obj.optLong("acknowledgedAtMillis")
                            } else {
                                null
                            }
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private companion object {
        const val MAX_HISTORY_ITEMS = 200
    }
}
