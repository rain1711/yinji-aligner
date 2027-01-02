package org.alignertracker.app.reminders

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.reminderDataStore by preferencesDataStore(name = "reminders")

enum class LiveStatusMode(val key: String) {
    OFF("off"),
    OUT_ONLY("out_only"),
    ALWAYS("always");

    companion object {
        fun fromKey(key: String?): LiveStatusMode = entries.firstOrNull { it.key == key } ?: OFF
    }
}

data class ReminderPreferences(
    val enabled: Boolean = false,
    val breakMinutes: Int = 30,
    val trayEnabled: Boolean = false,
    val precise: Boolean = false,
    val streaksEnabled: Boolean = false,
    val trayReminderHour: Int = 9,
    val trayReminderMinute: Int = 0,
    val liveStatusMode: LiveStatusMode = LiveStatusMode.OFF,
)

class ReminderSettings(context: Context) {
    private val store = context.applicationContext.reminderDataStore
    private val enabledKey = booleanPreferencesKey("break_enabled")
    private val minutesKey = intPreferencesKey("break_minutes")
    private val trayKey = booleanPreferencesKey("tray_enabled")
    private val preciseKey = booleanPreferencesKey("precise")
    private val trayHourKey = intPreferencesKey("tray_reminder_hour")
    private val trayMinuteKey = intPreferencesKey("tray_reminder_minute")
    private val liveStatusModeKey = stringPreferencesKey("live_status_mode")
    val preferences: Flow<ReminderPreferences> =
        store.data.map {
            ReminderPreferences(
                enabled = it[enabledKey] ?: false,
                breakMinutes = it[minutesKey] ?: 30,
                trayEnabled = it[trayKey] ?: false,
                precise = it[preciseKey] ?: false,
                streaksEnabled = it[booleanPreferencesKey("streaks_enabled")] ?: false,
                trayReminderHour = (it[trayHourKey] ?: 9).coerceIn(0, 23),
                trayReminderMinute = (it[trayMinuteKey] ?: 0).coerceIn(0, 59),
                liveStatusMode = LiveStatusMode.fromKey(it[liveStatusModeKey]),
            )
        }

    suspend fun update(preferences: ReminderPreferences) {
        require(preferences.breakMinutes in 1..240) {
            "Break reminder must be between 1 and 240 minutes."
        }
        require(preferences.trayReminderHour in 0..23 && preferences.trayReminderMinute in 0..59) {
            "Tray reminder time must be valid."
        }
        store.edit {
            it[enabledKey] = preferences.enabled
            it[minutesKey] = preferences.breakMinutes
            it[trayKey] = preferences.trayEnabled
            it[preciseKey] = preferences.precise
            it[booleanPreferencesKey("streaks_enabled")] = preferences.streaksEnabled
            it[trayHourKey] = preferences.trayReminderHour
            it[trayMinuteKey] = preferences.trayReminderMinute
            it[liveStatusModeKey] = preferences.liveStatusMode.key
        }
    }

    internal suspend fun snooze(kind: String, baseKey: String, until: Long) {
        store.edit { it[longPreferencesKey("snooze_until:$kind:$baseKey")] = until }
    }

    internal suspend fun snoozed(candidate: ReminderCandidate): ReminderCandidate {
        val data = store.data.first()
        val until = data[longPreferencesKey("snooze_until:${candidate.kind}:${candidate.key}")]
        return if (until != null)
            candidate.copy(key = "${candidate.key}:snooze:$until", dueAt = until)
        else candidate
    }

    internal suspend fun delivered(): Set<String> {
        val data = store.data.first()
        return listOfNotNull(
                data[stringPreferencesKey("delivered_break")],
                data[stringPreferencesKey("delivered_tray")],
            )
            .toSet() + (data[stringSetPreferencesKey("delivered_appointments")] ?: emptySet())
    }

    internal suspend fun markDelivered(candidate: ReminderCandidate) {
        store.edit {
            if (candidate.kind == "appointment")
                it[stringSetPreferencesKey("delivered_appointments")] =
                    (it[stringSetPreferencesKey("delivered_appointments")] ?: emptySet()) +
                        candidate.key
            else it[stringPreferencesKey("delivered_${candidate.kind}")] = candidate.key
        }
    }

    internal suspend fun clearDelivered() {
        store.edit {
            it.remove(stringSetPreferencesKey("delivered_appointments"))
            it.remove(stringPreferencesKey("delivered_break"))
            it.remove(stringPreferencesKey("delivered_tray"))
            it.asMap()
                .keys
                .filter { key -> key.name.startsWith("snooze_until:") }
                .forEach { key -> it.remove(key) }
            for (kind in listOf("break", "tray", "appointment")) {
                it.remove(stringPreferencesKey("snooze_key_$kind"))
                it.remove(longPreferencesKey("snooze_until_$kind"))
            }
        }
    }
}
