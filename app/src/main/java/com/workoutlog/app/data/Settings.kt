package com.workoutlog.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
    val driveEnabled: Boolean = false,
    val lastDriveBackup: Long? = null,
    val driveError: String? = null,
    val style: String = "GILDED",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val rest = intPreferencesKey("default_rest_seconds")
        val restEnabled = booleanPreferencesKey("rest_timer_enabled")
        val autoClear = booleanPreferencesKey("auto_clear_move_up")
        val batteryPrompt = booleanPreferencesKey("battery_prompt_shown")
        val restSound = stringPreferencesKey("rest_sound")
        val mondayFirst = booleanPreferencesKey("week_starts_monday")
        val driveEnabled = booleanPreferencesKey("drive_enabled")
        val lastDrive = longPreferencesKey("last_drive_backup")
        val driveError = stringPreferencesKey("drive_error")
        val style = stringPreferencesKey("app_style")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings() // a missing key means the default
        AppSettings(
            defaultRestSeconds = p[Keys.rest] ?: d.defaultRestSeconds,
            restTimerEnabled = p[Keys.restEnabled] ?: d.restTimerEnabled,
            autoClearMoveUp = p[Keys.autoClear] ?: d.autoClearMoveUp,
            batteryPromptShown = p[Keys.batteryPrompt] ?: d.batteryPromptShown,
            restSound = p[Keys.restSound] ?: d.restSound,
            weekStartsMonday = p[Keys.mondayFirst] ?: d.weekStartsMonday,
            driveEnabled = p[Keys.driveEnabled] ?: d.driveEnabled,
            lastDriveBackup = p[Keys.lastDrive],
            driveError = p[Keys.driveError],
            style = p[Keys.style] ?: d.style,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setDefaultRest(seconds: Int) = context.dataStore.edit { it[Keys.rest] = seconds }
    suspend fun setRestEnabled(on: Boolean) = context.dataStore.edit { it[Keys.restEnabled] = on }
    suspend fun setAutoClearMoveUp(on: Boolean) = context.dataStore.edit { it[Keys.autoClear] = on }
    suspend fun setStyle(name: String) = context.dataStore.edit { it[Keys.style] = name }
    suspend fun setDriveEnabled(on: Boolean) = context.dataStore.edit { it[Keys.driveEnabled] = on; it.remove(Keys.driveError) }

    /** Records the outcome of a Drive backup: a success time, or an error to show in Settings. */
    suspend fun setDriveResult(successAt: Long?, error: String?) = context.dataStore.edit {
        if (successAt != null) it[Keys.lastDrive] = successAt
        if (error != null) it[Keys.driveError] = error else it.remove(Keys.driveError)
    }

    suspend fun setWeekStartsMonday(on: Boolean) = context.dataStore.edit { it[Keys.mondayFirst] = on }
    suspend fun setRestSound(name: String) = context.dataStore.edit { it[Keys.restSound] = name }
    suspend fun setBatteryPromptShown() = context.dataStore.edit { it[Keys.batteryPrompt] = true }
}
