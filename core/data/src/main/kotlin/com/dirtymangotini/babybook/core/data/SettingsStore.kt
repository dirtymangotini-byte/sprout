package com.dirtymangotini.babybook.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

data class AppSettings(
    val activeChildId: String? = null,
    val updateCheckEnabled: Boolean = true,
    val lastUpdateCheckAt: Long = 0L,
    val lastSeenVersionCode: Int = 0,
    /** "region" follows the active pack. "metric" and "imperial" are explicit parent choices. */
    val unitSystem: String = "region",
    /** The carer on this phone. Entries are authored with this id. */
    val localCarerId: String? = null,
    val lastSyncAt: Long = 0L,
    val lastSyncPeer: String = "",
)

class SettingsStore(context: Context) {
    private val dataStore = PreferenceDataStoreFactory.create(
        produceFile = { context.applicationContext.preferencesDataStoreFile("babybook_settings") },
    )

    val settings: Flow<AppSettings> = dataStore.data.map { prefs -> prefs.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setActiveChild(childId: String?) {
        dataStore.edit { prefs ->
            if (childId == null) prefs.remove(ACTIVE_CHILD) else prefs[ACTIVE_CHILD] = childId
        }
    }

    suspend fun setUpdateCheckEnabled(enabled: Boolean) {
        dataStore.edit { it[UPDATE_CHECK] = enabled }
    }

    suspend fun setLastUpdateCheckAt(time: Long) {
        dataStore.edit { it[LAST_UPDATE_CHECK] = time }
    }

    suspend fun setLastSeenVersionCode(code: Int) {
        dataStore.edit { it[LAST_SEEN_VERSION] = code }
    }

    suspend fun setUnitSystem(system: String) {
        dataStore.edit { it[UNIT_SYSTEM] = system }
    }

    suspend fun getLocalCarerId(): String? = dataStore.data.first()[LOCAL_CARER]

    suspend fun setLocalCarerId(id: String?) {
        dataStore.edit { prefs ->
            if (id == null) prefs.remove(LOCAL_CARER) else prefs[LOCAL_CARER] = id
        }
    }

    suspend fun setLastSync(peerName: String, at: Long) {
        dataStore.edit { prefs ->
            prefs[LAST_SYNC_PEER] = peerName
            prefs[LAST_SYNC_AT] = at
        }
    }

    suspend fun deviceId(): String {
        val existing = dataStore.data.first()[DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val fresh = UUID.randomUUID().toString()
        dataStore.edit { prefs ->
            if (prefs[DEVICE_ID].isNullOrBlank()) prefs[DEVICE_ID] = fresh
        }
        return dataStore.data.first()[DEVICE_ID] ?: fresh
    }

    private fun Preferences.toSettings() = AppSettings(
        activeChildId = this[ACTIVE_CHILD],
        updateCheckEnabled = this[UPDATE_CHECK] ?: true,
        lastUpdateCheckAt = this[LAST_UPDATE_CHECK] ?: 0L,
        lastSeenVersionCode = this[LAST_SEEN_VERSION] ?: 0,
        unitSystem = this[UNIT_SYSTEM] ?: "region",
        localCarerId = this[LOCAL_CARER],
        lastSyncAt = this[LAST_SYNC_AT] ?: 0L,
        lastSyncPeer = this[LAST_SYNC_PEER] ?: "",
    )

    private companion object {
        val ACTIVE_CHILD = stringPreferencesKey("active_child_id")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val UPDATE_CHECK = booleanPreferencesKey("update_check_enabled")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check_at")
        val LAST_SEEN_VERSION = intPreferencesKey("last_seen_version_code")
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val LOCAL_CARER = stringPreferencesKey("local_carer_id")
        val LAST_SYNC_AT = stringPreferencesKey("last_sync_at").let { longPreferencesKey("last_sync_at") }
        val LAST_SYNC_PEER = stringPreferencesKey("last_sync_peer")
    }
}
