package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BuiltInModCatalog
import com.example.data.DownloadState
import com.example.data.FirestoreSyncRepository
import com.example.data.LocalAppPreferences
import com.example.data.MainTab
import com.example.data.MediaFireDownloader
import com.example.data.ModCategoryFilter
import com.example.data.ModCategoryKey
import com.example.data.SavedModEntity
import com.example.data.SettingsDataStore
import com.example.data.SkinPackItem
import com.example.data.UserSettingsEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class AppCoreViewModel(
    private val downloader: MediaFireDownloader,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.MOD_SKIN)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedFilter = MutableStateFlow(ModCategoryFilter.ALL)
    val selectedFilter: StateFlow<ModCategoryFilter> = _selectedFilter.asStateFlow()

    private val _openedCategory = MutableStateFlow<ModCategoryKey?>(null)
    val openedCategory: StateFlow<ModCategoryKey?> = _openedCategory.asStateFlow()

    private val _pendingDownloadPack = MutableStateFlow<SkinPackItem?>(null)
    val pendingDownloadPack: StateFlow<SkinPackItem?> = _pendingDownloadPack.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val downloadStates: StateFlow<Map<String, DownloadState>> = downloader.states

    val localPreferences: StateFlow<LocalAppPreferences> = settingsDataStore.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LocalAppPreferences()
        )

    val builtInPacks: List<SkinPackItem> = BuiltInModCatalog.defaultPacks

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun selectFilter(filter: ModCategoryFilter) {
        _selectedFilter.value = filter
    }

    fun openCategory(category: ModCategoryKey) {
        _openedCategory.value = category
    }

    fun closeCategory() {
        _openedCategory.value = null
    }

    fun requestDownloadConfirmation(pack: SkinPackItem) {
        downloader.clearError(pack.id)
        _pendingDownloadPack.value = pack
    }

    fun dismissDownloadConfirmation() {
        _pendingDownloadPack.value = null
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun startConfirmedDownload(onCloudMarkDownloaded: ((SkinPackItem) -> Unit)? = null) {
        val pack = _pendingDownloadPack.value ?: return
        val autoResolve = localPreferences.value.autoResolveDirectLink
        viewModelScope.launch {
            val result = downloader.downloadPack(pack, autoResolve)
            result.onSuccess { completed ->
                settingsDataStore.markPackDownloaded(pack.id)
                onCloudMarkDownloaded?.invoke(pack)
                if (localPreferences.value.notifyOnComplete) {
                    _statusBanner.value = "Đã tải xong: ${completed.fileName}"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Không thể tải tệp về máy."
            }
        }
    }

    fun setNotifyOnComplete(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setNotifyOnComplete(enabled)
        }
    }

    fun setAutoResolveDirectLink(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setAutoResolveDirectLink(enabled)
        }
    }
}

class CloudSyncViewModel(
    private val repository: FirestoreSyncRepository,
    private val currentUserId: String
) : ViewModel() {

    val savedModsState: StateFlow<CloudUiState<List<SavedModEntity>>> =
        repository.observeSavedMods(currentUserId)
            .map<List<SavedModEntity>, CloudUiState<List<SavedModEntity>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing saved mods", root)
                emit(CloudUiState.Error(root.message ?: "Không thể tải danh sách mod đã lưu."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    val cloudSettingsState: StateFlow<CloudUiState<UserSettingsEntity?>> =
        repository.observeUserSettings(currentUserId)
            .map<UserSettingsEntity?, CloudUiState<UserSettingsEntity?>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing user settings", root)
                emit(CloudUiState.Error(root.message ?: "Không thể đồng bộ cài đặt."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    fun saveCustomMod(
        title: String,
        category: ModCategoryKey,
        downloadUrl: String,
        fileName: String,
        note: String?,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.saveCustomMod(
                userId = currentUserId,
                title = title,
                category = category,
                downloadUrl = downloadUrl,
                fileName = fileName,
                note = note
            )
            onResult(res)
        }
    }

    fun markModDownloaded(modId: String) {
        viewModelScope.launch {
            repository.markModDownloaded(currentUserId, modId)
        }
    }

    fun deleteSavedMod(modId: String) {
        viewModelScope.launch {
            repository.deleteSavedMod(currentUserId, modId)
        }
    }

    fun syncSettings(notifyOnComplete: Boolean, autoResolveDirectLink: Boolean) {
        viewModelScope.launch {
            repository.upsertUserSettings(
                userId = currentUserId,
                notifyOnComplete = notifyOnComplete,
                autoResolveDirectLink = autoResolveDirectLink
            )
        }
    }

    private companion object {
        const val TAG = "CloudSyncVM"
    }
}
