package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore by preferencesDataStore(name = "pro_mod_skin_prefs")

data class LocalAppPreferences(
    val notifyOnComplete: Boolean = true,
    val autoResolveDirectLink: Boolean = true,
    val downloadedPackIds: Set<String> = emptySet(),
    val executionMethod: ExecutionMethod = ExecutionMethod.STANDARD_SAF,
    val adbHost: String = "127.0.0.1",
    val adbPort: Int = 5555,
    val safTreeUri: String? = null
)

class SettingsDataStore(private val context: Context) {
    private val notifyKey = booleanPreferencesKey("notify_on_complete")
    private val autoResolveKey = booleanPreferencesKey("auto_resolve_direct_link")
    private val downloadedIdsKey = stringSetPreferencesKey("downloaded_pack_ids")
    private val executionMethodKey = stringPreferencesKey("execution_method")
    private val adbHostKey = stringPreferencesKey("adb_host")
    private val adbPortKey = intPreferencesKey("adb_port")
    private val safTreeUriKey = stringPreferencesKey("saf_tree_uri")

    val preferencesFlow: Flow<LocalAppPreferences> = context.appDataStore.data.map { prefs ->
        LocalAppPreferences(
            notifyOnComplete = prefs[notifyKey] ?: true,
            autoResolveDirectLink = prefs[autoResolveKey] ?: true,
            downloadedPackIds = prefs[downloadedIdsKey] ?: emptySet(),
            executionMethod = ExecutionMethod.fromRaw(prefs[executionMethodKey]),
            adbHost = prefs[adbHostKey] ?: "127.0.0.1",
            adbPort = prefs[adbPortKey] ?: 5555,
            safTreeUri = prefs[safTreeUriKey]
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

    suspend fun setExecutionMethod(method: ExecutionMethod) {
        context.appDataStore.edit { it[executionMethodKey] = method.name }
    }

    suspend fun setAdbEndpoint(host: String, port: Int) {
        context.appDataStore.edit {
            it[adbHostKey] = host.trim().ifEmpty { "127.0.0.1" }
            it[adbPortKey] = port.coerceIn(1, 65535)
        }
    }

    suspend fun setSafTreeUri(uriString: String?) {
        context.appDataStore.edit {
            if (uriString.isNullOrBlank()) {
                it.remove(safTreeUriKey)
            } else {
                it[safTreeUriKey] = uriString
            }
        }
    }
}
