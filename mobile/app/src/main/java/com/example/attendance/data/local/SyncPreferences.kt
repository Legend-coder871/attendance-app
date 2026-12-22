package com.example.attendance.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// One DataStore file for the whole app.
private val Context.syncDataStore by preferencesDataStore(name = "sync_preferences")

// Remembers when the last successful sync happened (ISO timestamp or null).
class SyncPreferences(private val context: Context) {

    private val lastSyncKey = stringPreferencesKey("last_sync_time")

    // Live view: emits the stored time again after every sync, no matter
    // which one ran it (button, startup, network callback, background worker).
    val lastSyncTimeFlow: Flow<String?> =
        context.syncDataStore.data.map { it[lastSyncKey] }

    suspend fun getLastSyncTime(): String? =
        context.syncDataStore.data.first()[lastSyncKey]

    suspend fun setLastSyncTime(time: String) {
        context.syncDataStore.edit { it[lastSyncKey] = time }
    }
}
