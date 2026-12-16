package com.dynobyte.mindscroll.logo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.ui.designsystem.MindyMoodBand
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

private const val TAG = "MS_ICON"

private val Context.dynamicIconDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dynamic_icon_prefs"
)

class DataStoreDynamicIconStore(context: Context) : DynamicIconStore {

    private val dataStore = context.applicationContext.dynamicIconDataStore

    override suspend fun read(): DynamicIconState {
        val prefs = dataStore.data
            .catch { err ->
                if (err is IOException) {
                    DebugLog.e(TAG, "Failed reading dynamic icon DataStore; using defaults", err)
                    emit(emptyPreferences())
                } else {
                    throw err
                }
            }
            .first()

        return DynamicIconState(
            enabled = prefs[KEY_ENABLED] ?: true,
            appliedBand = DynamicIconAliases.bandFromName(prefs[KEY_APPLIED_BAND])
                ?: MindyMoodBand.CHILL,
            peakBandToday = DynamicIconAliases.bandFromName(prefs[KEY_PEAK_BAND_TODAY])
                ?: MindyMoodBand.CHILL,
            peakDate = prefs[KEY_PEAK_DATE] ?: "",
            lastSwitchEpochMs = (prefs[KEY_LAST_SWITCH_MS] ?: 0L).coerceAtLeast(0L),
            pendingBand = DynamicIconAliases.bandFromName(prefs[KEY_PENDING_BAND])
        )
    }

    override suspend fun write(state: DynamicIconState) {
        dataStore.edit { prefs ->
            prefs[KEY_ENABLED] = state.enabled
            prefs[KEY_APPLIED_BAND] = state.appliedBand.name
            prefs[KEY_PEAK_BAND_TODAY] = state.peakBandToday.name
            prefs[KEY_PEAK_DATE] = state.peakDate
            prefs[KEY_LAST_SWITCH_MS] = state.lastSwitchEpochMs.coerceAtLeast(0L)
            val pending = state.pendingBand
            if (pending != null) {
                prefs[KEY_PENDING_BAND] = pending.name
            } else {
                prefs.remove(KEY_PENDING_BAND)
            }
        }
    }

    private companion object {
        val KEY_ENABLED = booleanPreferencesKey("dynamic_icon_enabled")
        val KEY_APPLIED_BAND = stringPreferencesKey("applied_band")
        val KEY_PEAK_BAND_TODAY = stringPreferencesKey("peak_band_today")
        val KEY_PEAK_DATE = stringPreferencesKey("peak_date")
        val KEY_LAST_SWITCH_MS = longPreferencesKey("last_switch_epoch_ms")
        val KEY_PENDING_BAND = stringPreferencesKey("pending_band")
    }
}
