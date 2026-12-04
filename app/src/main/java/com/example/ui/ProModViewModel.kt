package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.LocalAccountRepository
import com.example.auth.LocalAccountSession
import com.example.data.AdbProbeResult
import com.example.data.AdbWifiClient
import com.example.data.AiChatMessage
import com.example.data.AppDiagnosticSnapshot
import com.example.data.BackgroundDownloadService
import com.example.data.BridgeActionResult
import com.example.data.BuiltInModCatalog
import com.example.data.DownloadState
import com.example.data.ExecutionMethod
import com.example.data.FirestoreSyncRepository
import com.example.data.GamePackageStatus
import com.example.data.GroqAiAssistantClient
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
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

    private val localAccountRepo = LocalAccountRepository(appContext)
    val aiClient = GroqAiAssistantClient()

    val localAccountSession: StateFlow<LocalAccountSession?> = localAccountRepo.currentAccountFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _localFix0ZipAvailable = MutableStateFlow(false)
    val localFix0ZipAvailable: StateFlow<Boolean> = _localFix0ZipAvailable.asStateFlow()

    private val _localResourcesZipAvailable = MutableStateFlow(false)
    val localResourcesZipAvailable: StateFlow<Boolean> = _localResourcesZipAvailable.asStateFlow()

    private val _installingPackTitle = MutableStateFlow<String?>(null)
    val installingPackTitle: StateFlow<String?> = _installingPackTitle.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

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

    private val pendingAutoInstallPacks = mutableMapOf<String, SkinPackItem>()
    private var pendingAutoOpenShizuku = false
    private var pendingSwitchToFixLqTab = false

    init {
        _localModTarAvailable.value = bridge.findLocalModTar(null) != null
        _localFix0ZipAvailable.value = bridge.findDownloadedZipForPack(BuiltInModCatalog.fixUpdate0ZipPack) != null
        _localResourcesZipAvailable.value = bridge.findDownloadedZipForPack(BuiltInModCatalog.fixSkinResourcesPack) != null

        viewModelScope.launch {
            downloader.completedEvents.collect { completed ->
                _completedPackEvents.tryEmit(completed.packId)
                when (completed.packId) {
                    MOD_TAR_PACK_ID -> {
                        _localModTarAvailable.value = true
                        _statusBanner.value = "Đã tải xong mod.tar, đang kiểm tra nạp FIX AUTO PRO..."
                        if (isExecutionReadyForAutoInstall(localPreferences.value)) {
                            applyModTarToLq()
                        }
                    }

                    else -> {
                        if (completed.packId == BuiltInModCatalog.fixUpdate0ZipPack.id) {
                            _localFix0ZipAvailable.value = true
                        }
                        if (completed.packId == BuiltInModCatalog.fixSkinResourcesPack.id) {
                            _localResourcesZipAvailable.value = true
                        }
                        val autoPack = pendingAutoInstallPacks.remove(completed.packId)
                        if (autoPack != null) {
                            _pendingDownloadPack.value = null
                            if (isExecutionReadyForAutoInstall(localPreferences.value)) {
                                _statusBanner.value = "Đã tải xong ${completed.fileName}, đang tự cài vào Liên Quân..."
                                injectPackIntoLq(autoPack)
                            } else {
                                _statusBanner.value = "Đã tải xong ${completed.fileName}! Kết nối ${localPreferences.value.executionMethod.shortBadge} để nạp vào LQ."
                            }
                        } else if (localPreferences.value.notifyOnComplete) {
                            _statusBanner.value = "Đã tải xong: ${completed.fileName}"
                        }
                    }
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
        _localFix0ZipAvailable.value = bridge.findDownloadedZipForPack(BuiltInModCatalog.fixUpdate0ZipPack) != null
        _localResourcesZipAvailable.value = bridge.findDownloadedZipForPack(BuiltInModCatalog.fixSkinResourcesPack) != null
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

    fun isPackDownloadedLocally(pack: SkinPackItem): Boolean {
        val completed = (downloadStates.value[pack.id] as? DownloadState.Completed)?.contentUri
        return completed != null || bridge.findDownloadedZipForPack(pack) != null
    }

    private fun isExecutionReadyForAutoInstall(prefs: LocalAppPreferences): Boolean =
        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> shizukuManager.connectionState.value is ShizukuConnectionState.Connected
            ExecutionMethod.ADB_WIFI -> _adbProbeResult.value?.reachable == true
            ExecutionMethod.STANDARD_SAF -> bridge.hasPersistedSafGrant(prefs.safTreeUri)
        }

    fun smartTapPack(pack: SkinPackItem) {
        val alreadyOnDevice = isPackDownloadedLocally(pack)
        if (alreadyOnDevice) {
            val prefs = localPreferences.value
            if (isExecutionReadyForAutoInstall(prefs)) {
                _pendingDownloadPack.value = null
                _statusBanner.value = "Đã có tệp ${pack.fileName} — tự động cài vào Liên Quân..."
                injectPackIntoLq(pack)
            } else {
                downloader.clearError(pack.id)
                _pendingDownloadPack.value = pack
                _statusBanner.value = "Đã có sẵn ${pack.fileName}. Hãy kết nối ${prefs.executionMethod.shortBadge} để tự cài."
            }
            return
        }

        val currentDl = downloadStates.value[pack.id]
        if (currentDl is DownloadState.Downloading || currentDl is DownloadState.Resolving) {
            _pendingDownloadPack.value = pack
            return
        }

        downloader.clearError(pack.id)
        pendingAutoInstallPacks[pack.id] = pack
        _pendingDownloadPack.value = null
        BackgroundDownloadService.enqueuePackDownload(
            appContext,
            pack,
            true
        )
        _statusBanner.value = "Đang tự tải chạy ngầm ${pack.fileName} — xong sẽ tự cài..."
    }

    fun onFixUpdate0ZipClicked() {
        smartTapPack(BuiltInModCatalog.fixUpdate0ZipPack)
    }

    fun onFixSkinResourcesClicked() {
        smartTapPack(BuiltInModCatalog.fixSkinResourcesPack)
    }

    fun startConfirmedDownload() {
        val pack = _pendingDownloadPack.value ?: return
        pendingAutoInstallPacks[pack.id] = pack
        val autoResolve = localPreferences.value.autoResolveDirectLink
        BackgroundDownloadService.enqueuePackDownload(appContext, pack, autoResolve)
        _statusBanner.value = "Đã bắt đầu tải chạy ngầm: ${pack.fileName}"
    }

    fun startDirectPackDownloadFromWebView(
        pack: SkinPackItem,
        directUrl: String,
        cookie: String?,
        userAgent: String?
    ) {
        downloader.clearError(pack.id)
        pendingAutoInstallPacks[pack.id] = pack
        BackgroundDownloadService.enqueueDirectDownload(
            context = appContext,
            packId = pack.id,
            fileName = pack.fileName,
            directUrl = directUrl,
            fallbackUrl = pack.downloadUrl,
            cookie = cookie,
            userAgent = userAgent
        )
        _statusBanner.value = "Đang tải chạy ngầm ${pack.fileName}..."
    }

    fun cancelDownload(packId: String) {
        pendingAutoInstallPacks.remove(packId)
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
            localAccountRepo.updateProfile(displayName, bio)
            _statusBanner.value = "Đã cập nhật hồ sơ cá nhân."
        }
    }

    fun registerLocalAccount(usernameOrEmail: String, displayName: String, password: String) {
        viewModelScope.launch {
            _authBusy.value = true
            _authError.value = null
            val res = localAccountRepo.register(usernameOrEmail, displayName, password)
            res.onSuccess { session ->
                settingsDataStore.setCustomProfile(session.displayName, session.bio)
                _statusBanner.value = "Đăng ký thành công! Xin chào ${session.displayName}."
            }.onFailure { err ->
                _authError.value = err.localizedMessage ?: "Không thể đăng ký tài khoản."
            }
            _authBusy.value = false
        }
    }

    fun loginLocalAccount(usernameOrEmail: String, password: String) {
        viewModelScope.launch {
            _authBusy.value = true
            _authError.value = null
            val res = localAccountRepo.login(usernameOrEmail, password)
            res.onSuccess { session ->
                settingsDataStore.setCustomProfile(session.displayName, session.bio)
                _statusBanner.value = "Đăng nhập thành công (${session.displayName})."
            }.onFailure { err ->
                _authError.value = err.localizedMessage ?: "Đăng nhập thất bại."
            }
            _authBusy.value = false
        }
    }

    fun logoutLocalAccount() {
        viewModelScope.launch {
            localAccountRepo.logout()
            _authError.value = null
            _statusBanner.value = "Đã đăng xuất tài khoản."
        }
    }

    fun clearAuthError() {
        _authError.value = null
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
        val isCanonicalFixArchive = pack.id == BuiltInModCatalog.fixUpdate0ZipPack.id ||
            pack.id == BuiltInModCatalog.fixSkinResourcesPack.id

        when (prefs.executionMethod) {
            ExecutionMethod.SHIZUKU -> {
                if (shizukuManager.connectionState.value !is ShizukuConnectionState.Connected) {
                    val msg = "Shizuku chưa kết nối — hãy kết nối Shizuku để tự cài ${pack.fileName}."
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = msg,
                        logs = listOf("Bấm \"Kết nối Shizuku & Mở kgvn\" ở tab Fix LQ để cấp quyền và tự mở $targetPkg.")
                    )
                    _statusBanner.value = msg
                    _selectedTab.value = MainTab.FIX_LQ
                    return
                }
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    _installingPackTitle.value = pack.fileName
                    val stagedZip = bridge.stageZipForShellAccess(zipUri, pack.fileName)
                    if (stagedZip == null) {
                        val err = "Không thể chuẩn bị tệp nén cho Shizuku đọc."
                        _bridgeActionResult.value = BridgeActionResult(
                            success = false,
                            summary = err,
                            logs = listOf("Hãy thử tải lại gói mod ở tab Mod Skin.")
                        )
                        _statusBanner.value = err
                        _installingPackTitle.value = null
                        _bridgeBusy.value = false
                        return@launch
                    }
                    val destDir = if (!isCanonicalFixArchive &&
                        currentBrowser.activeMethod == ExecutionMethod.SHIZUKU &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        "/storage/emulated/0/Android/data/$targetPkg"
                    }
                    val result = shizukuManager.extractZip(
                        zipFilePath = stagedZip,
                        destDirPath = destDir,
                        cleanModDirsFirst = false
                    )
                    _bridgeActionResult.value = result
                    _statusBanner.value = result.summary
                    _installingPackTitle.value = null
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadShizukuDirectory(destDir, pushHistory = false, explicitStack = currentBrowser.parentStack)
                    }
                }
            }

            ExecutionMethod.ADB_WIFI -> {
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    _installingPackTitle.value = pack.fileName
                    val stagedZip = bridge.stageZipForShellAccess(zipUri, pack.fileName)
                    if (stagedZip == null) {
                        val err = "Không thể chuẩn bị tệp nén cho ADB WiFi đọc."
                        _bridgeActionResult.value = BridgeActionResult(
                            success = false,
                            summary = err,
                            logs = listOf("Hãy thử tải lại gói mod ở tab Mod Skin.")
                        )
                        _statusBanner.value = err
                        _installingPackTitle.value = null
                        _bridgeBusy.value = false
                        return@launch
                    }
                    val destDir = if (!isCanonicalFixArchive &&
                        currentBrowser.activeMethod == ExecutionMethod.ADB_WIFI &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        "/storage/emulated/0/Android/data/$targetPkg"
                    }
                    val result = adbClient.extractZip(
                        host = prefs.adbHost,
                        port = prefs.adbPort,
                        zipFilePath = stagedZip,
                        destDirPath = destDir,
                        cleanModDirsFirst = false
                    )
                    _bridgeActionResult.value = result
                    _statusBanner.value = result.summary
                    _installingPackTitle.value = null
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadAdbDirectory(destDir, pushHistory = false, explicitStack = currentBrowser.parentStack)
                    }
                }
            }

            ExecutionMethod.STANDARD_SAF -> {
                val safUri = prefs.safTreeUri
                if (!bridge.hasPersistedSafGrant(safUri)) {
                    val msg = "Chưa cấp quyền SAF — hãy mở Fix LQ để cấp quyền Android/data/$targetPkg."
                    _bridgeActionResult.value = BridgeActionResult(
                        success = false,
                        summary = msg,
                        logs = listOf("Bấm nút \"Cấp quyền thư mục dữ liệu LQ (SAF)\" rồi chọn Android/data/$targetPkg.")
                    )
                    _statusBanner.value = msg
                    _selectedTab.value = MainTab.FIX_LQ
                    return
                }
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    _installingPackTitle.value = pack.fileName
                    val targetFolderUri = if (!isCanonicalFixArchive &&
                        currentBrowser.activeMethod == ExecutionMethod.STANDARD_SAF &&
                        currentBrowser.currentPathOrUri.isNotBlank()
                    ) {
                        currentBrowser.currentPathOrUri
                    } else {
                        null
                    }
                    val result = bridge.injectZipIntoSafTree(zipUri, safUri!!, targetFolderUri)
                    _bridgeActionResult.value = result
                    _statusBanner.value = result.summary
                    _installingPackTitle.value = null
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
            val currentDl = downloadStates.value[MOD_TAR_PACK_ID]
            if (currentDl !is DownloadState.Downloading && currentDl !is DownloadState.Resolving) {
                startModTarDirectDownload()
            }
            return
        }

        val methodReady = isExecutionReadyForAutoInstall(prefs)
        if (!methodReady) {
            _showModTarSheet.value = true
            _statusBanner.value = "Đã có Resources.zip • Hãy kết nối ${prefs.executionMethod.shortBadge} để giải nén vào Liên Quân."
            return
        }
        applyModTarToLq()
    }

    fun startModTarDirectDownload() {
        downloader.clearError(MOD_TAR_PACK_ID)
        val modTarPack = SkinPackItem(
            id = MOD_TAR_PACK_ID,
            title = "FIX AUTO PRO • Resources.zip",
            heroName = "Gói khôi phục & giải nén Resources.zip",
            category = ModCategoryKey.SKIN_LQ,
            downloadUrl = LqEnvironmentBridge.MOD_TAR_MEDIAFIRE_URL,
            displayUrl = LqEnvironmentBridge.MOD_TAR_MEDIAFIRE_URL,
            fileName = LqEnvironmentBridge.MOD_TAR_FILENAME,
            versionTag = "FIX AUTO PRO",
            description = "Gói Resources.zip tự động giải nén, tìm thư mục và ghi đè vào Liên Quân."
        )
        BackgroundDownloadService.enqueuePackDownload(appContext, modTarPack, autoResolve = true)
        _statusBanner.value = "Đang tự tải chạy ngầm Resources.zip..."
    }

    fun startModTarDownloadFromWebView(
        directUrl: String,
        cookie: String?,
        userAgent: String?
    ) {
        downloader.clearError(MOD_TAR_PACK_ID)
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
            startModTarDirectDownload()
            return
        }

        val targetPkg = _gameStatus.value.packageName ?: LqEnvironmentBridge.DEFAULT_LQ_PACKAGE
        val canonicalDestDir = "/storage/emulated/0/Android/data/$targetPkg"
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
                    _installingPackTitle.value = LqEnvironmentBridge.MOD_TAR_FILENAME
                    val stagedZip = bridge.stageZipForShellAccess(tarUri, LqEnvironmentBridge.MOD_TAR_FILENAME) ?: ""
                    val result = shizukuManager.extractZip(
                        zipFilePath = stagedZip,
                        destDirPath = canonicalDestDir,
                        cleanModDirsFirst = false
                    )
                    _bridgeActionResult.value = result
                    _statusBanner.value = result.summary
                    _installingPackTitle.value = null
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadShizukuDirectory(canonicalDestDir, pushHistory = false, explicitStack = emptyList())
                    }
                }
            }

            ExecutionMethod.ADB_WIFI -> {
                _showModTarSheet.value = false
                viewModelScope.launch {
                    _bridgeBusy.value = true
                    _installingPackTitle.value = LqEnvironmentBridge.MOD_TAR_FILENAME
                    val zipPath = bridge.stageZipForShellAccess(tarUri, LqEnvironmentBridge.MOD_TAR_FILENAME)
                    if (zipPath.isNullOrBlank()) {
                        val err = BridgeActionResult(
                            success = false,
                            summary = "Không đọc được tệp Resources.zip cho ADB WiFi.",
                            logs = listOf("Hãy tải Resources.zip trong app để lưu vào Downloads/ProModSkin/Resources.zip.")
                        )
                        _bridgeActionResult.value = err
                        _statusBanner.value = err.summary
                        _installingPackTitle.value = null
                        _bridgeBusy.value = false
                        return@launch
                    }
                    val result = adbClient.extractZip(
                        host = prefs.adbHost,
                        port = prefs.adbPort,
                        zipFilePath = zipPath,
                        destDirPath = canonicalDestDir,
                        cleanModDirsFirst = false
                    )
                    _bridgeActionResult.value = result
                    _statusBanner.value = result.summary
                    _installingPackTitle.value = null
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadAdbDirectory(canonicalDestDir, pushHistory = false, explicitStack = emptyList())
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
                    _installingPackTitle.value = LqEnvironmentBridge.MOD_TAR_FILENAME
                    val result = bridge.injectZipIntoSafTree(tarUri, safUri!!, null)
                    _bridgeActionResult.value = result
                    _statusBanner.value = result.summary
                    _installingPackTitle.value = null
                    _bridgeBusy.value = false
                    if (result.success) {
                        loadSafDirectory(safUri, null, pushHistory = false, explicitStack = currentBrowser.parentStack)
                    }
                }
            }
        }
    }

    // --- Groq 120B AI Assistant ---

    fun askAiAssistant(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiBusy.value) return
        val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            content = clean,
            timestampLabel = nowLabel
        )
        val historySnapshot = _aiMessages.value
        _aiMessages.value = historySnapshot + userMsg
        _aiError.value = null
        _aiBusy.value = true

        viewModelScope.launch {
            val snapshot = buildDiagnosticSnapshot()
            val reply = aiClient.askGroq120B(clean, historySnapshot, snapshot)
            reply.onSuccess { text ->
                val aiMsg = AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    content = text,
                    timestampLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                )
                _aiMessages.value = _aiMessages.value + aiMsg
            }.onFailure { err ->
                _aiError.value = err.localizedMessage ?: "Không thể nhận phản hồi từ Groq 120B."
            }
            _aiBusy.value = false
        }
    }

    fun runAiSystemCheck() {
        refreshEnvironmentStatuses()
        askAiAssistant(
            "Hãy kiểm tra toàn bộ trạng thái máy và cấu hình hiện tại của tôi (Liên Quân, Shizuku/ADB/SAF, các gói mod.tar, 0.zip, Resources.zip). Báo rõ mục nào đã ổn và bước tiếp theo tôi cần làm là gì?"
        )
    }

    fun diagnoseLastErrorAi() {
        val lastErr = _bridgeActionResult.value?.summary
            ?: downloadStates.value.values.filterIsInstance<DownloadState.Error>().firstOrNull()?.message
        val prompt = if (!lastErr.isNullOrBlank()) {
            "Tôi đang gặp lỗi: \"$lastErr\". Hãy phân tích nguyên nhân và hướng dẫn cách sửa triệt để bằng 0.zip, Resources.zip, mod.tar hoặc công cụ trong Fix LQ."
        } else {
            "Hãy liệt kê các lỗi thường gặp khi mod skin Liên Quân (lỗi 20% mạng, mất hiệu ứng, lỗi màn hình đen, lỗi Update) và cách dùng 0.zip / Resources.zip / mod.tar để sửa nhanh."
        }
        askAiAssistant(prompt)
    }

    fun runBeginnerGuideAi() {
        askAiAssistant(
            "Tôi là người mới sử dụng Pro Mod Skin lần đầu. Hãy hướng dẫn từng bước ngắn gọn từ cách chọn Shizuku/ADB WiFi/SAF, tải & tự động cài skin, cho tới cách dùng 0.zip và Resources.zip khi gặp lỗi."
        )
    }

    fun clearAiMessages() {
        _aiMessages.value = emptyList()
        _aiError.value = null
    }

    private fun buildDiagnosticSnapshot(): AppDiagnosticSnapshot {
        val prefs = localPreferences.value
        val gs = _gameStatus.value
        val shizukuDesc = when (val st = shizukuManager.connectionState.value) {
            ShizukuConnectionState.NotInstalled -> "Chưa cài trên máy"
            ShizukuConnectionState.ServiceNotRunning -> "Đã cài nhưng chưa bật dịch vụ"
            ShizukuConnectionState.PermissionRequired -> "Đang chạy, chờ cấp quyền"
            ShizukuConnectionState.Binding -> "Đang kết nối"
            is ShizukuConnectionState.Connected -> "Đã kết nối (UID ${st.uid})"
            is ShizukuConnectionState.Error -> "Lỗi: ${st.message}"
        }
        val sessionDl = downloadStates.value.values.filterIsInstance<DownloadState.Completed>().map { it.packId }.toSet()
        return AppDiagnosticSnapshot(
            gameInstalled = gs.installed,
            gamePackage = gs.packageName,
            gameVersion = gs.versionName,
            executionMethod = prefs.executionMethod,
            shizukuStatusText = shizukuDesc,
            adbReachable = _adbProbeResult.value?.reachable,
            hasSafGrant = bridge.hasPersistedSafGrant(prefs.safTreeUri),
            browserPath = _browserState.value.displayPath,
            downloadedPackCount = (prefs.downloadedPackIds + sessionDl).size,
            modTarReady = _localModTarAvailable.value,
            updateFix0ZipReady = _localFix0ZipAvailable.value,
            resourcesFixZipReady = _localResourcesZipAvailable.value,
            lastActionSummary = _bridgeActionResult.value?.summary
        )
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
