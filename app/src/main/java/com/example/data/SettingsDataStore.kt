package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore by preferencesDataStore(name = "pro_mod_skin_prefs")

data class LocalAppPreferences(
    val notifyOnComplete: Boolean = true,
    val autoResolveDirectLink: Boolean = true,
    val downloadedPackIds: Set<String> = emptySet()
)

class SettingsDataStore(private val context: Context) {
    private val notifyKey = booleanPreferencesKey("notify_on_complete")
    private val autoResolveKey = booleanPreferencesKey("auto_resolve_direct_link")
    private val downloadedIdsKey = stringSetPreferencesKey("downloaded_pack_ids")

    val preferencesFlow: Flow<LocalAppPreferences> = context.appDataStore.data.map { prefs ->
        LocalAppPreferences(
            notifyOnComplete = prefs[notifyKey] ?: true,
            autoResolveDirectLink = prefs[autoResolveKey] ?: true,
            downloadedPackIds = prefs[downloadedIdsKey] ?: emptySet()
        )
    }

    suspend fun setNotifyOnComplete(enabled: Boolean) {
        context.appDataStore.edit { it[notifyKey] = enabled }
    }

    suspend fun setAutoResolveDirectLink(enabled: Boolean) {
        context.appDataStore.edit { it[autoResolveKey] = enabled }
    }

    suspend fun markPackDownloaded(packId: String) {
        context.appDataStore.edit { prefs ->
            val updated = (prefs[downloadedIdsKey] ?: emptySet()) + packId
            prefs[downloadedIdsKey] = updated
        }
    }
}
