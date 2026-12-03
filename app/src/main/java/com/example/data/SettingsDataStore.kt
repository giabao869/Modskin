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
    val isDarkTheme: Boolean = true,
    val notifyOnComplete: Boolean = true,
    val autoResolveDirectLink: Boolean = true,
    val downloadedPackIds: Set<String> = emptySet(),
    val executionMethod: ExecutionMethod = ExecutionMethod.STANDARD_SAF,
    val adbHost: String = "127.0.0.1",
    val adbPort: Int = 5555,
    val safTreeUri: String? = null,
    val modTarUri: String? = null,
    val customDisplayName: String = "",
    val customBio: String = ""
)

class SettingsDataStore(private val context: Context) {
    private val darkThemeKey = booleanPreferencesKey("is_dark_theme")
    private val notifyKey = booleanPreferencesKey("notify_on_complete")
    private val autoResolveKey = booleanPreferencesKey("auto_resolve_direct_link")
    private val downloadedIdsKey = stringSetPreferencesKey("downloaded_pack_ids")
    private val executionMethodKey = stringPreferencesKey("execution_method")
    private val adbHostKey = stringPreferencesKey("adb_host")
    private val adbPortKey = intPreferencesKey("adb_port")
    private val safTreeUriKey = stringPreferencesKey("saf_tree_uri")
    private val modTarUriKey = stringPreferencesKey("mod_tar_uri")
    private val customDisplayNameKey = stringPreferencesKey("custom_display_name")
    private val customBioKey = stringPreferencesKey("custom_bio")

    val preferencesFlow: Flow<LocalAppPreferences> = context.appDataStore.data.map { prefs ->
        LocalAppPreferences(
            isDarkTheme = prefs[darkThemeKey] ?: true,
            notifyOnComplete = prefs[notifyKey] ?: true,
            autoResolveDirectLink = prefs[autoResolveKey] ?: true,
            downloadedPackIds = prefs[downloadedIdsKey] ?: emptySet(),
            executionMethod = ExecutionMethod.fromRaw(prefs[executionMethodKey]),
            adbHost = prefs[adbHostKey] ?: "127.0.0.1",
            adbPort = prefs[adbPortKey] ?: 5555,
            safTreeUri = prefs[safTreeUriKey],
            modTarUri = prefs[modTarUriKey],
            customDisplayName = prefs[customDisplayNameKey] ?: "",
            customBio = prefs[customBioKey] ?: ""
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.appDataStore.edit { it[darkThemeKey] = enabled }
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

    suspend fun setModTarUri(uriString: String?) {
        context.appDataStore.edit {
            if (uriString.isNullOrBlank()) {
                it.remove(modTarUriKey)
            } else {
                it[modTarUriKey] = uriString
            }
        }
    }

    suspend fun setCustomProfile(displayName: String, bio: String) {
        context.appDataStore.edit {
            it[customDisplayNameKey] = displayName.trim().take(40)
            it[customBioKey] = bio.trim().take(120)
        }
    }
}
