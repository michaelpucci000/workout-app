package com.workoutlog.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val defaultRestSeconds: Int = 90,
    val restTimerEnabled: Boolean = true,
    val autoClearMoveUp: Boolean = false,
    val batteryPromptShown: Boolean = false,
    val restSound: String = "CHIME",
    val weekStartsMonday: Boolean = false,
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val rest = intPreferencesKey("default_rest_seconds")
        val restEnabled = booleanPreferencesKey("rest_timer_enabled")
        val autoClear = booleanPreferencesKey("auto_clear_move_up")
        val batteryPrompt = booleanPreferencesKey("battery_prompt_shown")
        val restSound = stringPreferencesKey("rest_sound")
        val mondayFirst = booleanPreferencesKey("week_starts_monday")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            defaultRestSeconds = p[Keys.rest] ?: 90,
            restTimerEnabled = p[Keys.restEnabled] ?: true,
            autoClearMoveUp = p[Keys.autoClear] ?: false,
            batteryPromptShown = p[Keys.batteryPrompt] ?: false,
            restSound = p[Keys.restSound] ?: "CHIME",
            weekStartsMonday = p[Keys.mondayFirst] ?: false,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setDefaultRest(seconds: Int) = context.dataStore.edit { it[Keys.rest] = seconds }
    suspend fun setRestEnabled(on: Boolean) = context.dataStore.edit { it[Keys.restEnabled] = on }
    suspend fun setAutoClearMoveUp(on: Boolean) = context.dataStore.edit { it[Keys.autoClear] = on }
    suspend fun setWeekStartsMonday(on: Boolean) = context.dataStore.edit { it[Keys.mondayFirst] = on }
    suspend fun setRestSound(name: String) = context.dataStore.edit { it[Keys.restSound] = name }
    suspend fun setBatteryPromptShown() = context.dataStore.edit { it[Keys.batteryPrompt] = true }
}
