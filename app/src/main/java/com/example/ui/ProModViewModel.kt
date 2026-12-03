package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdbProbeResult
import com.example.data.AdbWifiClient
import com.example.data.BackgroundDownloadService
import com.example.data.BridgeActionResult
import com.example.data.BuiltInModCatalog
import com.example.data.DownloadState
import com.example.data.ExecutionMethod
import com.example.data.FirestoreSyncRepository
import com.example.data.GamePackageStatus
import com.example.data.LocalAppPreferences
import com.example.data.LqEnvironmentBridge
import com.example.data.MainTab
import com.example.data.MediaFireDownloader
import com.example.data.ModCategoryFilter
import com.example.data.ModCategoryKey
import com.example.data.RemoteDirEntry
import com.example.data.SavedModEntity
import com.example.data.SettingsDataStore
import com.example.data.ShizukuAppStatus
import com.example.data.SkinPackItem
import com.example.data.UserSettingsEntity
import com.example.shizuku.ShizukuBridgeManager
import com.example.shizuku.ShizukuConnectionState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

data class DirectoryBrowserState(
    val activeMethod: ExecutionMethod = ExecutionMethod.STANDARD_SAF,
    val currentPathOrUri: String = "",
    val displayPath: String = "",
    val parentStack: List<Pair<String, String>> = emptyList(),
    val entries: List<RemoteDirEntry> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AppCoreViewModel(
    private val appContext: Context,
    private val downloader: MediaFireDownloader,
    private val settingsDataStore: SettingsDataStore,
    val bridge: LqEnvironmentBridge,
    val shizukuManager: ShizukuBridgeManager,
    private val adbClient: AdbWifiClient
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

    private val _gameStatus = MutableStateFlow(bridge.detectInstalledGame())
    val gameStatus: StateFlow<GamePackageStatus> = _gameStatus.asStateFlow()

    private val _shizukuStatus = MutableStateFlow(bridge.checkShizukuStatus())
    val shizukuStatus: StateFlow<ShizukuAppStatus> = _shizukuStatus.asStateFlow()

    val shizukuConnectionState: StateFlow<ShizukuConnectionState> = shizukuManager.connectionState

    private val _adbProbeResult = MutableStateFlow<AdbProbeResult?>(null)
    val adbProbeResult: StateFlow<AdbProbeResult?> = _adbProbeResult.asStateFlow()

    private val _isProbingAdb = MutableStateFlow(false)
    val isProbingAdb: StateFlow<Boolean> = _isProbingAdb.asStateFlow()

    private val _bridgeBusy = MutableStateFlow(false)
    val bridgeBusy: StateFlow<Boolean> = _bridgeBusy.asStateFlow()

    private val _bridgeActionResult = MutableStateFlow<BridgeActionResult?>(null)
    val bridgeActionResult: StateFlow<BridgeActionResult?> = _bridgeActionResult.asStateFlow()

    private val _browserState = MutableStateFlow(DirectoryBrowserState())
    val browserState: StateFlow<DirectoryBrowserState> = _browserState.asStateFlow()

    private val _showModTarSheet = MutableStateFlow(false)
    val showModTarSheet: StateFlow<Boolean> = _showModTarSheet.asStateFlow()

    private val _localModTarAvailable = MutableStateFlow(false)
    val localModTarAvailable: StateFlow<Boolean> = _localModTarAvailable.asStateFlow()

    val downloadStates: StateFlow<Map<String, DownloadState>> = downloader.states

    private val _completedPackEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val completedPackEvents: SharedFlow<String> = _completedPackEvents.asSharedFlow()

    val localPreferences: StateFlow<LocalAppPreferences> = settingsDataStore.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = LocalAppPreferences()
        )

    val builtInPacks: List<SkinPackItem> = BuiltInModCatalog.defaultPacks

    private var pendingAutoOpenShizuku = false
    private var pendingSwitchToFixLqTab = false

    init {
        _localModTarAvailable.value = bridge.findLocalModTar(null) != null
        viewModelScope.launch {
            downloader.completedEvents.collect { completed ->
                _completedPackEvents.tryEmit(completed.packId)
                if (completed.packId == MOD_TAR_PACK_ID) {
                    _localModTarAvailable.value = true
                    _statusBanner.value = "Đã tải xong mod.tar, đang kiểm tra nạp FIX AUTO PRO..."
                    val prefs = localPreferences.value
                    val methodReady = when (prefs.executionMethod) {
                        ExecutionMethod.SHIZUKU -> shizukuManager.connectionState.value is ShizukuConnectionState.Connected
                        ExecutionMethod.ADB_WIFI -> true
                        ExecutionMethod.STANDARD_SAF -> bridge.hasPersistedSafGrant(prefs.safTreeUri)
                    }
                    if (methodReady) {
                        applyModTarToLq()
                    }
                } else if (localPreferences.value.notifyOnComplete) {
                    _statusBanner.value = "Đã tải xong: ${completed.fileName}"
                }
            }
        }
        viewModelScope.launch {
            shizukuManager.connectionState.collect { connState ->
                if (connState is ShizukuConnectionState.Connected) {
                    val prefs = settingsDataStore.preferencesFlow.first()
                    val shouldAutoNavigate = pendingAutoOpenShizuku ||
                        (prefs.executionMethod == ExecutionMethod.SHIZUKU &&
                            (_browserState.value.activeMethod != ExecutionMethod.SHIZUKU ||
                                _browserState.value.currentPathOrUri.isBlank()))
                    val switchTab = pendingSwitchToFixLqTab
                    pendingAutoOpenShizuku = false
                    pendingSwitchToFixLqTab = false

                    if (shouldAutoNavigate) {
                        autoNavigateShizukuToGameDir(switchTab = switchTab)
                    }
                }
            }
        }
    }

    fun refreshEnvironmentStatuses() {
        _gameStatus.value = bridge.detectInstalledGame()
        _shizukuStatus.value = bridge.checkShizukuStatus()
        _localModTarAvailable.value = bridge.findLocalModTar(localPreferences.value.modTarUri) != null
        shizukuManager.refreshState(autoBindIfPermitted = true)
        val prefs = localPreferences.value
        when (prefs.executionMethod) {
            ExecutionMethod.STANDARD_SAF -> {
                if (bridge.hasPersistedSafGrant(prefs.safTreeUri)) {
                    val current = _browserState.value
                    val folderUri = if (current.activeMethod == ExecutionMethod.STANDARD_SAF && current.currentPathOrUri.isNotBlank()) {
                        current.currentPathOrUri
                    } else {
                        null
                    }
                    loadSafDirectory(prefs.safTreeUri!!, folderUri, pushHistory = false)
                }
            }
            ExecutionMethod.SHIZUKU -> {
                if (shizukuManager.connectionState.value is ShizukuConnectionState.Connected) {
                    val current = _browserState.value
                    if (current.activeMethod == ExecutionMethod.SHIZUKU && current.currentPathOrUri.isNotBlank()) {
                        loadShizukuDirectory(current.currentPathOrUri, pushHistory = false)
                    } else {
                        viewModelScope.launch { autoNavigateShizukuToGameDir(switchTab = false) }
                    }
                }
            }
            ExecutionMethod.ADB_WIFI -> {
                if (_adbProbeResult.value?.reachable == true) {
                    val current = _browserState.value
                    if (current.activeMethod == ExecutionMethod.ADB_WIFI && current.currentPathOrUri.isNotBlank()) {
                        loadAdbDirectory(current.currentPathOrUri, pushHistory = false)
                    }
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        if (tab == MainTab.FIX_LQ || tab == MainTab.SETTINGS) {
            refreshEnvironmentStatuses()
        }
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

    fun startConfirmedDownload() {
        val pack = _pendingDownloadPack.value ?: return
        val autoResolve = localPreferences.value.autoResolveDirectLink
        BackgroundDownloadService.enqueuePackDownload(appContext, pack, autoResolve)
        _statusBanner.value = "Đã bắt đầu tải chạy ngầm: ${pack.fileName}"
    }

    fun cancelDownload(packId: String) {
        BackgroundDownloadService.cancelDownload(appContext, packId)
        downloader.cancelDownload(packId)
        _statusBanner.value = "Đã hủy tải xuống."
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setDarkTheme(enabled) }
    }

    fun saveCustomProfile(displayName: String, bio: String) {
        viewModelScope.launch {
            settingsDataStore.setCustomProfile(displayName, bio)
            _statusBanner.value = "Đã cập nhật hồ sơ cá nhân."
        }
    }

    fun setNotifyOnComplete(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setNotifyOnComplete(enabled) }
    }

    fun setAutoResolveDirectLink(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setAutoResolveDirectLink(enabled) }
    }

    fun setExecutionMethod(method: ExecutionMethod) {
        viewModelScope.launch {
            settingsDataStore.setExecutionMethod(method)
            _statusBanner.value = "Đã chuyển phương thức chạy sang ${method.title}"
            when (method) {
                ExecutionMethod.SHIZUKU -> {
                    shizukuManager.refreshState(autoBindIfPermitted = true)
                    if (shizukuManager.connectionState.value is ShizukuConnectionState.Connected) {
                        autoNavigateShizukuToGameDir(switchTab = false)
                    }
                }
                ExecutionMethod.STANDARD_SAF -> {
                    val safUri = localPreferences.value.safTreeUri
                    if (bridge.hasPersistedSafGrant(safUri)) {
                        loadSafDirectory(safUri!!, null, pushHistory = false)
                    } else {
                        _browserState.value = DirectoryBrowserState(activeMethod = ExecutionMethod.STANDARD_SAF)
                    }
                }
                ExecutionMethod.ADB_WIFI -> {
                    _browserState.value = DirectoryBrowserState(activeMethod = ExecutionMethod.ADB_WIFI)
                }
            }
        }
    }

    fun connectShizukuAndAutoNavigate(switchToFixLqTab: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setExecutionMethod(ExecutionMethod.SHIZUKU)
            _shizukuStatus.value = bridge.checkShizukuStatus()
            val currentState = shizukuManager.connectionState.value
            if (currentState is ShizukuConnectionState.Connected) {
                autoNavigateShizukuToGameDir(switchTab = switchToFixLqTab)
            } else {
                pendingAutoOpenShizuku = true
                pendingSwitchToFixLqTab = switchToFixLqTab
                shizukuManager.requestPermissionOrBind()
            }
        }
    }

    private suspend fun autoNavigateShizukuToGameDir(switchTab: Boolean) {
        val targetPkg = _gameStatus.value.packageName ?: LqEnvironmentBridge.DEFAULT_LQ_PACKAGE
        val targetDir = shizukuManager.resolveAutoTargetDirectory(targetPkg)
        _browserState.value = DirectoryBrowserState(
            activeMethod = ExecutionMethod.SHIZUKU,
            currentPathOrUri = targetDir,
            displayPath = targetDir,
            parentStack = emptyList(),
            isLoading = true
        )
        val listed = shizukuManager.listDirectory(targetDir)
        listed.onSuccess { (resolvedPath, entries) ->
            _browserState.value = DirectoryBrowserState(
                activeMethod = ExecutionMethod.SHIZUKU,
                currentPathOrUri = resolvedPath,
                displayPath = resolvedPath,
                parentStack = emptyList(),
                entries = entries,
                isLoading = false,
                errorMessage = null
            )
            _statusBanner.value = "Shizuku đã kết nối & tự mở $resolvedPath"
            if (switchTab) {
                _selectedTab.value = MainTab.FIX_LQ
            }
        }.onFailure { err ->
            _browserState.value = DirectoryBrowserState(
                activeMethod = ExecutionMethod.SHIZUKU,
                currentPathOrUri = targetDir,
                displayPath = targetDir,
                parentStack = emptyList(),
                entries = emptyList(),
                isLoading = false,
                errorMessage = err.localizedMessage ?: "Không thể đọc thư mục $targetDir"
            )
            if (switchTab) {
                _selectedTab.value = MainTab.FIX_LQ
            }
        }
    }

    fun updateAdbEndpointAndTest(
        host: String,
        port: Int,
        switchToFixLqTab: Boolean = false
    ) {
        viewModelScope.launch {
            settingsDataStore.setAdbEndpoint(host, port)
            settingsDataStore.setExecutionMethod(ExecutionMethod.ADB_WIFI)
            _isProbingAdb.value = true
            val connResult = adbClient.connectAndVerify(host, port)
            _adbProbeResult.value = AdbProbeResult(
                reachable = connResult.connected,
                message = connResult.message,
                shellIdentity = connResult.shellIdentity
            )
            _isProbingAdb.value = false

            if (connResult.connected) {
                val targetPkg = _gameStatus.value.packageName ?: LqEnvironmentBridge.DEFAULT_LQ_PACKAGE
                val resolved = adbClient.resolveAutoTargetDirectory(host, port, targetPkg)
                    .getOrDefault("/storage/emulated/0/Android/data/$targetPkg")
                loadAdbDirectory(resolved, pushHistory = false)
                _statusBanner.value = "ADB WiFi đã kết nối & mở $resolved"
                if (switchToFixLqTab) {
                    _selectedTab.value = MainTab.FIX_LQ
                }
            }
        }
    }

    fun saveSafTreeUri(uri: Uri?) {
        viewModelScope.launch {
            val raw = uri?.toString()
            settingsDataStore.setSafTreeUri(raw)
            if (raw != null) {
                settingsDataStore.setExecutionMethod(ExecutionMethod.STANDARD_SAF)
                loadSafDirectory(raw, null, pushHistory = false)
                _statusBanner.value = "Đã cấp quyền & mở thư mục Liên Quân (SAF)."
            }
        }
    }

    fun jumpToLqGameDirectory() {
        val prefs = localPreferences.value
        val targetPkg = _gameStatus.value.packageName ?: LqEnvironmentBridge.DEFAULT_LQ_PACKAGE
        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> {
                if (shizukuManager.connectionState.value is ShizukuConnectionState.Connected) {
                    viewModelScope.launch { autoNavigateShizukuToGameDir(switchTab = false) }
                } else {
                    connectShizukuAndAutoNavigate(switchToFixLqTab = false)
                }
            }
            ExecutionMethod.ADB_WIFI -> {
                viewModelScope.launch {
                    val resolved = adbClient.resolveAutoTargetDirectory(
                        prefs.adbHost,
                        prefs.adbPort,
                        targetPkg
                    ).getOrDefault("/storage/emulated/0/Android/data/$targetPkg")
                    loadAdbDirectory(resolved, pushHistory = false)
                }
            }
            ExecutionMethod.STANDARD_SAF -> {
                val safUri = prefs.safTreeUri
                if (bridge.hasPersistedSafGrant(safUri)) {
                    loadSafDirectory(safUri!!, null, pushHistory = false)
                }
            }
        }
    }

    fun jumpToSpecificPath(relativeSubPath: String) {
        val prefs = localPreferences.value
        val targetPkg = _gameStatus.value.packageName ?: LqEnvironmentBridge.DEFAULT_LQ_PACKAGE
        val cleanSub = relativeSubPath.trim().trim('/')
        val fullPath = if (cleanSub.isEmpty()) {
            "/storage/emulated/0/Android/data/$targetPkg"
        } else {
            "/storage/emulated/0/Android/data/$targetPkg/$cleanSub"
        }
        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> loadShizukuDirectory(fullPath, pushHistory = true)
            ExecutionMethod.ADB_WIFI -> loadAdbDirectory(fullPath, pushHistory = true)
            ExecutionMethod.STANDARD_SAF -> {
                val safUri = prefs.safTreeUri ?: return
                if (!bridge.hasPersistedSafGrant(safUri)) return
                if (cleanSub.isEmpty()) {
                    loadSafDirectory(safUri, null, pushHistory = false)
                } else {
                    val existing = _browserState.value.entries.firstOrNull {
                        it.isDirectory && it.name.equals(cleanSub.substringAfterLast('/'), ignoreCase = true)
                    }
                    if (existing != null) {
                        loadSafDirectory(safUri, existing.pathOrUri, pushHistory = true)
                    } else {
                        loadSafDirectory(safUri, null, pushHistory = false)
                    }
                }
            }
        }
    }

    fun openBrowserEntry(entry: RemoteDirEntry) {
        if (!entry.isDirectory) return
        val prefs = localPreferences.value
        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> loadShizukuDirectory(entry.pathOrUri, pushHistory = true)
            ExecutionMethod.ADB_WIFI -> loadAdbDirectory(entry.pathOrUri, pushHistory = true)
            ExecutionMethod.STANDARD_SAF -> {
                val treeUri = prefs.safTreeUri ?: return
                loadSafDirectory(treeUri, entry.pathOrUri, pushHistory = true)
            }
        }
    }

    fun navigateUpDirectory() {
        val current = _browserState.value
        val prefs = localPreferences.value
        if (current.parentStack.isNotEmpty()) {
            val prev = current.parentStack.last()
            val newStack = current.parentStack.dropLast(1)
            when (prefs.executionMethod) {
                ExecutionMethod.SHIZUKU -> loadShizukuDirectory(prev.first, pushHistory = false, explicitStack = newStack)
                ExecutionMethod.ADB_WIFI -> loadAdbDirectory(prev.first, pushHistory = false, explicitStack = newStack)
                ExecutionMethod.STANDARD_SAF -> {
                    val treeUri = prefs.safTreeUri ?: return
                    loadSafDirectory(treeUri, prev.first, pushHistory = false, explicitStack = newStack)
                }
            }
            return
        }

        if (prefs.executionMethod != ExecutionMethod.STANDARD_SAF) {
            val path = current.currentPathOrUri.trimEnd('/')
            if (path.isNotBlank() && path != ShizukuBridgeManager.STORAGE_ROOT) {
                val parent = path.substringBeforeLast('/', ShizukuBridgeManager.STORAGE_ROOT)
                    .ifBlank { "/" }
                when (prefs.executionMethod) {
                    ExecutionMethod.SHIZUKU -> loadShizukuDirectory(parent, pushHistory = false)
                    ExecutionMethod.ADB_WIFI -> loadAdbDirectory(parent, pushHistory = false)
                    ExecutionMethod.STANDARD_SAF -> Unit
                }
            }
        }
    }

    fun refreshCurrentDirectory() {
        val current = _browserState.value
        val prefs = localPreferences.value
        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> {
                if (current.currentPathOrUri.isNotBlank()) {
                    loadShizukuDirectory(current.currentPathOrUri, pushHistory = false, explicitStack = current.parentStack)
                } else {
                    jumpToLqGameDirectory()
                }
            }
            ExecutionMethod.ADB_WIFI -> {
                if (current.currentPathOrUri.isNotBlank()) {
                    loadAdbDirectory(current.currentPathOrUri, pushHistory = false, explicitStack = current.parentStack)
                } else {
                    jumpToLqGameDirectory()
                }
            }
            ExecutionMethod.STANDARD_SAF -> {
                val treeUri = prefs.safTreeUri
                if (bridge.hasPersistedSafGrant(treeUri)) {
                    loadSafDirectory(
                        treeUri!!,
                        current.currentPathOrUri.ifBlank { null },
                        pushHistory = false,
                        explicitStack = current.parentStack
                    )
                }
            }
        }
    }

    private fun loadShizukuDirectory(
        path: String,
        pushHistory: Boolean,
        explicitStack: List<Pair<String, String>>? = null
    ) {
        val prev = _browserState.value
        val nextStack = explicitStack ?: if (pushHistory && prev.currentPathOrUri.isNotBlank()) {
            prev.parentStack + (prev.currentPathOrUri to prev.displayPath)
        } else {
            prev.parentStack
        }
        viewModelScope.launch {
            _browserState.value = prev.copy(
                activeMethod = ExecutionMethod.SHIZUKU,
                isLoading = true,
                errorMessage = null
            )
            shizukuManager.listDirectory(path).onSuccess { (resolved, items) ->
                _browserState.value = DirectoryBrowserState(
                    activeMethod = ExecutionMethod.SHIZUKU,
                    currentPathOrUri = resolved,
                    displayPath = resolved,
                    parentStack = nextStack,
                    entries = items,
                    isLoading = false
                )
            }.onFailure { err ->
                _browserState.value = _browserState.value.copy(
                    activeMethod = ExecutionMethod.SHIZUKU,
                    isLoading = false,
                    errorMessage = err.localizedMessage ?: "Không thể đọc thư mục $path"
                )
            }
        }
    }

    private fun loadAdbDirectory(
        path: String,
        pushHistory: Boolean,
        explicitStack: List<Pair<String, String>>? = null
    ) {
        val prefs = localPreferences.value
        val prev = _browserState.value
        val nextStack = explicitStack ?: if (pushHistory && prev.currentPathOrUri.isNotBlank()) {
            prev.parentStack + (prev.currentPathOrUri to prev.displayPath)
        } else {
            prev.parentStack
        }
        viewModelScope.launch {
            _browserState.value = prev.copy(
                activeMethod = ExecutionMethod.ADB_WIFI,
                isLoading = true,
                errorMessage = null
            )
            adbClient.listDirectory(prefs.adbHost, prefs.adbPort, path).onSuccess { (resolved, items) ->
                _browserState.value = DirectoryBrowserState(
                    activeMethod = ExecutionMethod.ADB_WIFI,
                    currentPathOrUri = resolved,
                    displayPath = resolved,
                    parentStack = nextStack,
                    entries = items,
                    isLoading = false
                )
            }.onFailure { err ->
                _browserState.value = _browserState.value.copy(
                    activeMethod = ExecutionMethod.ADB_WIFI,
                    isLoading = false,
                    errorMessage = err.localizedMessage ?: "Không thể đọc thư mục qua ADB WiFi."
                )
            }
        }
    }

    private fun loadSafDirectory(
        treeUriString: String,
        folderDocUriString: String?,
        pushHistory: Boolean,
        explicitStack: List<Pair<String, String>>? = null
    ) {
        val prev = _browserState.value
        val nextStack = explicitStack ?: if (pushHistory && prev.currentPathOrUri.isNotBlank()) {
            prev.parentStack + (prev.currentPathOrUri to prev.displayPath)
        } else {
            prev.parentStack
        }
        viewModelScope.launch {
            _browserState.value = prev.copy(
                activeMethod = ExecutionMethod.STANDARD_SAF,
                isLoading = true,
                errorMessage = null
            )
            bridge.listSafDirectory(treeUriString, folderDocUriString).onSuccess { (docUri, items) ->
                _browserState.value = DirectoryBrowserState(
                    activeMethod = ExecutionMethod.STANDARD_SAF,
                    currentPathOrUri = docUri,
                    displayPath = bridge.describeSafUri(docUri),
                    parentStack = nextStack,
                    entries = items,
                    isLoading = false
                )
            }.onFailure { err ->
                _browserState.value = _browserState.value.copy(
                    activeMethod = ExecutionMethod.STANDARD_SAF,
                    isLoading = false,
                    errorMessage = err.localizedMessage ?: "Không thể đọc thư mục SAF."
                )
            }
        }
    }

    fun deleteBrowserEntry(entry: RemoteDirEntry) {
        val prefs = localPreferences.value
        viewModelScope.launch {
            _bridgeBusy.value = true
            val result = when (prefs.executionMethod) {
                ExecutionMethod.SHIZUKU -> shizukuManager.deletePath(entry.pathOrUri)
                ExecutionMethod.ADB_WIFI -> adbClient.deletePath(prefs.adbHost, prefs.adbPort, entry.pathOrUri)
                ExecutionMethod.STANDARD_SAF -> bridge.deleteSafEntry(entry.pathOrUri)
            }
            _bridgeActionResult.value = result
            _bridgeBusy.value = false
            if (result.success) {
                refreshCurrentDirectory()
            }
        }
    }

    fun injectPackIntoLq(pack: SkinPackItem) {
        val prefs = localPreferences.value
        val zipUri = (downloadStates.value[pack.id] as? DownloadState.Completed)?.contentUri
            ?: bridge.findDownloadedZipForPack(pack)

        if (zipUri == null) {
            _bridgeActionResult.value = BridgeActionResult(
                success = false,
                summary = "Chưa tìm thấy tệp ${pack.fileName} trong Downloads/ProModSkin.",
                logs = listOf("Hãy tải gói mod về máy ở tab Mod Skin trước khi nạp vào Liên Quân.")
            )
            return
        }

        val targetPkg = _gameStatus.value.packageName ?: LqEnvironmentBridge.DEFAULT_LQ_PACKAGE
        val currentBrowser = _browserState.value

        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> {
                if (shizukuManager.connectionState.value !is ShizukuConnectionState.Connected) {
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = "Shizuku chưa kết nối.",
                        logs = listOf("Hãy bấm nút \"Kết nối Shizuku\" để cấp quyền và tự mở $targetPkg trước.")
                    )
                    return
                }
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val stagedZip = bridge.stageZipForShellAccess(zipUri, pack.fileName)
                    if (stagedZip == null) {
                        _bridgeActionResult.value = BridgeActionResult(
                            success = false,
                            summary = "Không thể chuẩn bị tệp ZIP cho Shizuku đọc.",
                            logs = listOf("Hãy thử tải lại gói mod ở tab Mod Skin.")
                        )
                        _bridgeBusy.value = false
                        return@launch
                    }
                    val destDir = if (currentBrowser.activeMethod == ExecutionMethod.SHIZUKU &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        shizukuManager.resolveAutoTargetDirectory(targetPkg)
                    }
                    val result = shizukuManager.extractZip(stagedZip, destDir)
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadShizukuDirectory(destDir, pushHistory = false, explicitStack = currentBrowser.parentStack)
                    }
                }
            }

            ExecutionMethod.ADB_WIFI -> {
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val stagedZip = bridge.stageZipForShellAccess(zipUri, pack.fileName)
                    if (stagedZip == null) {
                        _bridgeActionResult.value = BridgeActionResult(
                            success = false,
                            summary = "Không thể chuẩn bị tệp ZIP cho ADB WiFi đọc.",
                            logs = listOf("Hãy thử tải lại gói mod ở tab Mod Skin.")
                        )
                        _bridgeBusy.value = false
                        return@launch
                    }
                    val destDir = if (currentBrowser.activeMethod == ExecutionMethod.ADB_WIFI &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        "/storage/emulated/0/Android/data/$targetPkg"
                    }
                    val result = adbClient.extractZip(prefs.adbHost, prefs.adbPort, stagedZip, destDir)
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadAdbDirectory(destDir, pushHistory = false, explicitStack = currentBrowser.parentStack)
                    }
                }
            }

            ExecutionMethod.STANDARD_SAF -> {
                val safUri = prefs.safTreeUri
                if (!bridge.hasPersistedSafGrant(safUri)) {
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = "Chưa cấp quyền thư mục Android/data qua SAF.",
                        logs = listOf("Hãy bấm nút \"Cấp quyền thư mục dữ liệu LQ (SAF)\" rồi chọn thư mục Android/data/$targetPkg.")
                    )
                    return
                }
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val targetFolderUri = if (currentBrowser.activeMethod == ExecutionMethod.STANDARD_SAF &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        null
                    }
                    val result = bridge.injectZipIntoSafTree(zipUri, safUri!!, targetFolderUri)
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    if (result.success) {
                        refreshCurrentDirectory()
                    }
                }
            }
        }
    }

    fun runFixCleanAction(targetFolders: Set<String>, actionLabel: String) {
        val prefs = localPreferences.value
        val targetPkg = _gameStatus.value.packageName ?: LqEnvironmentBridge.DEFAULT_LQ_PACKAGE
        val currentBrowser = _browserState.value

        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> {
                if (shizukuManager.connectionState.value !is ShizukuConnectionState.Connected) {
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = "Shizuku chưa kết nối để $actionLabel.",
                        logs = listOf("Hãy bấm \"Kết nối Shizuku\" trước.")
                    )
                    return
                }
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val baseDir = if (currentBrowser.activeMethod == ExecutionMethod.SHIZUKU &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        shizukuManager.resolveAutoTargetDirectory(targetPkg)
                    }
                    val result = shizukuManager.deleteMatchingSubdirs(baseDir, targetFolders, actionLabel)
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    refreshCurrentDirectory()
                }
            }

            ExecutionMethod.ADB_WIFI -> {
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val baseDir = if (currentBrowser.activeMethod == ExecutionMethod.ADB_WIFI &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        "/storage/emulated/0/Android/data/$targetPkg"
                    }
                    val result = adbClient.deleteMatchingSubdirs(
                        prefs.adbHost,
                        prefs.adbPort,
                        baseDir,
                        targetFolders,
                        actionLabel
                    )
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    refreshCurrentDirectory()
                }
            }

            ExecutionMethod.STANDARD_SAF -> {
                val safUri = prefs.safTreeUri
                if (!bridge.hasPersistedSafGrant(safUri)) {
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = "Chưa có quyền thư mục dữ liệu Liên Quân để $actionLabel.",
                        logs = listOf("Vui lòng cấp quyền SAF ở trên (hoặc chuyển sang Shizuku / ADB WiFi).")
                    )
                    return
                }
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val result = bridge.clearSafFolderCacheOrMods(safUri!!, targetFolders)
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    refreshCurrentDirectory()
                }
            }
        }
    }

    fun clearBridgeActionResult() {
        _bridgeActionResult.value = null
    }

    fun openModTarSheet() {
        _localModTarAvailable.value = bridge.findLocalModTar(localPreferences.value.modTarUri) != null
        _showModTarSheet.value = true
    }

    fun dismissModTarSheet() {
        _showModTarSheet.value = false
    }

    fun onFixAutoProClicked() {
        val prefs = localPreferences.value
        val existingTar = (downloadStates.value[MOD_TAR_PACK_ID] as? DownloadState.Completed)?.contentUri
            ?: bridge.findLocalModTar(prefs.modTarUri)
        _localModTarAvailable.value = existingTar != null

        if (existingTar == null) {
            _showModTarSheet.value = true
            return
        }

        val methodReady = when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> shizukuManager.connectionState.value is ShizukuConnectionState.Connected
            ExecutionMethod.ADB_WIFI -> true
            ExecutionMethod.STANDARD_SAF -> bridge.hasPersistedSafGrant(prefs.safTreeUri)
        }
        if (!methodReady) {
            _showModTarSheet.value = true
            return
        }
        applyModTarToLq()
    }

    fun startModTarDownloadFromWebView(
        directUrl: String,
        cookie: String?,
        userAgent: String?
    ) {
        BackgroundDownloadService.enqueueDirectDownload(
            context = appContext,
            packId = MOD_TAR_PACK_ID,
            fileName = LqEnvironmentBridge.MOD_TAR_FILENAME,
            directUrl = directUrl,
            fallbackUrl = LqEnvironmentBridge.MOD_TAR_MEDIAFIRE_URL,
            cookie = cookie,
            userAgent = userAgent
        )
        _statusBanner.value = "Đang tải chạy ngầm mod.tar (~2.33 GB)..."
    }

    fun onModTarFilePicked(uri: Uri) {
        viewModelScope.launch {
            settingsDataStore.setModTarUri(uri.toString())
            _localModTarAvailable.value = true
            applyModTarToLq()
        }
    }

    fun applyModTarToLq() {
        val prefs = localPreferences.value
        val tarUri = (downloadStates.value[MOD_TAR_PACK_ID] as? DownloadState.Completed)?.contentUri
            ?: bridge.findLocalModTar(prefs.modTarUri)

        if (tarUri == null) {
            _showModTarSheet.value = true
            _bridgeActionResult.value = BridgeActionResult(
                success = false,
                summary = "Chưa tìm thấy tệp mod.tar trên máy.",
                logs = listOf("Hãy tải mod.tar trong app hoặc chọn tệp mod.tar đã tải sẵn.")
            )
            return
        }

        val targetPkg = _gameStatus.value.packageName ?: LqEnvironmentBridge.DEFAULT_LQ_PACKAGE
        val currentBrowser = _browserState.value

        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> {
                if (shizukuManager.connectionState.value !is ShizukuConnectionState.Connected) {
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = "Shizuku chưa kết nối để chạy FIX AUTO PRO.",
                        logs = listOf("Hãy bấm \"Kết nối Shizuku & Mở kgvn\" ở trên trước.")
                    )
                    return
                }
                _showModTarSheet.value = false
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val destDir = if (currentBrowser.activeMethod == ExecutionMethod.SHIZUKU &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        shizukuManager.resolveAutoTargetDirectory(targetPkg)
                    }
                    val result = shizukuManager.extractTarFromUriOrPath(tarUri, destDir)
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadShizukuDirectory(destDir, pushHistory = false, explicitStack = currentBrowser.parentStack)
                    }
                }
            }

            ExecutionMethod.ADB_WIFI -> {
                val tarPath = bridge.resolveDirectPathForShell(tarUri)
                if (tarPath.isNullOrBlank()) {
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = "ADB WiFi cần tệp mod.tar nằm trong Downloads hoặc Downloads/ProModSkin.",
                        logs = listOf("Hãy tải mod.tar trong app để lưu vào Downloads/ProModSkin/mod.tar.")
                    )
                    return
                }
                _showModTarSheet.value = false
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val destDir = if (currentBrowser.activeMethod == ExecutionMethod.ADB_WIFI &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        "/storage/emulated/0/Android/data/$targetPkg"
                    }
                    val result = adbClient.extractTar(prefs.adbHost, prefs.adbPort, tarPath, destDir)
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadAdbDirectory(destDir, pushHistory = false, explicitStack = currentBrowser.parentStack)
                    }
                }
            }

            ExecutionMethod.STANDARD_SAF -> {
                val safUri = prefs.safTreeUri
                if (!bridge.hasPersistedSafGrant(safUri)) {
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = "Chưa cấp quyền thư mục Android/data qua SAF.",
                        logs = listOf("Hãy bấm \"Cấp quyền thư mục dữ liệu LQ (SAF)\" trước.")
                    )
                    return
                }
                _showModTarSheet.value = false
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    val targetFolderUri = if (currentBrowser.activeMethod == ExecutionMethod.STANDARD_SAF &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        null
                    }
                    val result = bridge.extractTarIntoSafTree(tarUri, safUri!!, targetFolderUri)
                    _bridgeActionResult.value = result
                    _bridgeBusy.value = false
                    if (result.success) {
                        refreshCurrentDirectory()
                    }
                }
            }
        }
    }

    override fun onCleared() {
        shizukuManager.dispose()
        super.onCleared()
    }

    companion object {
        const val MOD_TAR_PACK_ID = "fix_auto_pro_mod_tar"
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
        viewModelScope.launch { repository.markModDownloaded(currentUserId, modId) }
    }

    fun deleteSavedMod(modId: String) {
        viewModelScope.launch { repository.deleteSavedMod(currentUserId, modId) }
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
