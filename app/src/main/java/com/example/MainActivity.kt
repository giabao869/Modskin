package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.data.AdbWifiClient
import com.example.data.DownloadState
import com.example.data.FirestoreSyncRepository
import com.example.data.LqEnvironmentBridge
import com.example.data.MainTab
import com.example.data.MediaFireDownloader
import com.example.data.SavedModEntity
import com.example.data.SettingsDataStore
import com.example.shizuku.ShizukuBridgeManager
import com.example.ui.AppCoreViewModel
import com.example.ui.CloudSyncViewModel
import com.example.ui.CloudUiState
import com.example.ui.components.DownloadConfirmBottomSheet
import com.example.ui.components.FloatingPillBottomBar
import com.example.ui.screens.FixLqScreen
import com.example.ui.screens.ModSkinScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdateScreen
import com.example.ui.theme.AuroraPurple
import com.example.ui.theme.NightCanvas
import com.example.ui.theme.NightCanvasDeep
import com.example.ui.theme.ProModSkinTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProModSkinTheme {
                ProModSkinApp()
            }
        }
    }
}

@Composable
private fun ProModSkinApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val coreViewModel: AppCoreViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val appCtx = app.applicationContext
                AppCoreViewModel(
                    downloader = MediaFireDownloader(appCtx),
                    settingsDataStore = SettingsDataStore(appCtx),
                    bridge = LqEnvironmentBridge(appCtx),
                    shizukuManager = ShizukuBridgeManager(appCtx),
                    adbClient = AdbWifiClient(appCtx)
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, coreViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                coreViewModel.refreshEnvironmentStatuses()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope
        )
    }

    val user = currentUser
    if (user == null) {
        ProModMainScaffold(
            coreViewModel = coreViewModel,
            currentUser = null,
            savedMods = emptyList(),
            cloudViewModel = null
        )
    } else {
        key(user.uid) {
            val cloudViewModel: CloudSyncViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        CloudSyncViewModel(
                            repository = FirestoreSyncRepository(db, auth),
                            currentUserId = user.uid
                        )
                    }
                }
            )
            val modsUiState by cloudViewModel.savedModsState.collectAsStateWithLifecycle()
            val savedMods: List<SavedModEntity> = when (val state = modsUiState) {
                is CloudUiState.Success -> state.data
                else -> emptyList()
            }
            ProModMainScaffold(
                coreViewModel = coreViewModel,
                currentUser = user,
                savedMods = savedMods,
                cloudViewModel = cloudViewModel
            )
        }
    }
}

@Composable
private fun ProModMainScaffold(
    coreViewModel: AppCoreViewModel,
    currentUser: FirebaseUser?,
    savedMods: List<SavedModEntity>,
    cloudViewModel: CloudSyncViewModel?
) {
    val selectedTab by coreViewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedFilter by coreViewModel.selectedFilter.collectAsStateWithLifecycle()
    val openedCategory by coreViewModel.openedCategory.collectAsStateWithLifecycle()
    val pendingPack by coreViewModel.pendingDownloadPack.collectAsStateWithLifecycle()
    val downloadStates by coreViewModel.downloadStates.collectAsStateWithLifecycle()
    val localPrefs by coreViewModel.localPreferences.collectAsStateWithLifecycle()
    val statusBanner by coreViewModel.statusBanner.collectAsStateWithLifecycle()
    val gameStatus by coreViewModel.gameStatus.collectAsStateWithLifecycle()
    val shizukuStatus by coreViewModel.shizukuStatus.collectAsStateWithLifecycle()
    val shizukuConnectionState by coreViewModel.shizukuConnectionState.collectAsStateWithLifecycle()
    val adbProbeResult by coreViewModel.adbProbeResult.collectAsStateWithLifecycle()
    val isProbingAdb by coreViewModel.isProbingAdb.collectAsStateWithLifecycle()
    val browserState by coreViewModel.browserState.collectAsStateWithLifecycle()
    val bridgeBusy by coreViewModel.bridgeBusy.collectAsStateWithLifecycle()
    val bridgeActionResult by coreViewModel.bridgeActionResult.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            coreViewModel.clearStatusBanner()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(AuroraPurple.copy(alpha = 0.72f), NightCanvas, NightCanvasDeep),
                    center = Offset(120f, 120f),
                    radius = 1200f
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Crossfade(
                    targetState = selectedTab,
                    label = "main_tab_crossfade",
                    modifier = Modifier.fillMaxSize()
                ) { tab ->
                    when (tab) {
                        MainTab.MOD_SKIN -> ModSkinScreen(
                            selectedFilter = selectedFilter,
                            openedCategory = openedCategory,
                            executionMethod = localPrefs.executionMethod,
                            builtInPacks = coreViewModel.builtInPacks,
                            savedMods = savedMods,
                            downloadStates = downloadStates,
                            downloadedPackIds = localPrefs.downloadedPackIds,
                            isSignedIn = currentUser != null,
                            onSelectFilter = coreViewModel::selectFilter,
                            onOpenCategory = coreViewModel::openCategory,
                            onCloseCategory = coreViewModel::closeCategory,
                            onTapPackForDownload = coreViewModel::requestDownloadConfirmation,
                            onInjectPack = { pack ->
                                coreViewModel.injectPackIntoLq(pack)
                                coreViewModel.closeCategory()
                                coreViewModel.selectTab(MainTab.FIX_LQ)
                            },
                            onSaveCustomMod = { title, category, fileName, url, note ->
                                cloudViewModel?.saveCustomMod(
                                    title = title,
                                    category = category,
                                    downloadUrl = url,
                                    fileName = fileName,
                                    note = note,
                                    onResult = { /* handled via CloudSyncViewModel */ }
                                )
                            },
                            onDeleteSavedMod = { modId ->
                                cloudViewModel?.deleteSavedMod(modId)
                            },
                            onNavigateToSettings = {
                                coreViewModel.closeCategory()
                                coreViewModel.selectTab(MainTab.SETTINGS)
                            }
                        )

                        MainTab.FIX_LQ -> FixLqScreen(
                            preferences = localPrefs,
                            gameStatus = gameStatus,
                            shizukuStatus = shizukuStatus,
                            shizukuConnectionState = shizukuConnectionState,
                            adbProbeResult = adbProbeResult,
                            isProbingAdb = isProbingAdb,
                            browserState = browserState,
                            bridgeBusy = bridgeBusy,
                            bridgeActionResult = bridgeActionResult,
                            builtInPacks = coreViewModel.builtInPacks,
                            bridge = coreViewModel.bridge,
                            onRefreshStatus = coreViewModel::refreshEnvironmentStatuses,
                            onConnectShizuku = {
                                coreViewModel.connectShizukuAndAutoNavigate(switchToFixLqTab = false)
                            },
                            onConnectAdb = {
                                coreViewModel.updateAdbEndpointAndTest(
                                    host = localPrefs.adbHost,
                                    port = localPrefs.adbPort,
                                    switchToFixLqTab = false
                                )
                            },
                            onSafTreeSelected = coreViewModel::saveSafTreeUri,
                            onJumpToGameDir = coreViewModel::jumpToLqGameDirectory,
                            onOpenBrowserEntry = coreViewModel::openBrowserEntry,
                            onNavigateUpDir = coreViewModel::navigateUpDirectory,
                            onRefreshDir = coreViewModel::refreshCurrentDirectory,
                            onDeleteBrowserEntry = coreViewModel::deleteBrowserEntry,
                            onInjectPack = coreViewModel::injectPackIntoLq,
                            onRunCleanAction = coreViewModel::runFixCleanAction,
                            onOpenExecutionSettings = {
                                coreViewModel.selectTab(MainTab.SETTINGS)
                            },
                            onClearResult = coreViewModel::clearBridgeActionResult
                        )

                        MainTab.UPDATE -> UpdateScreen(
                            downloadStates = downloadStates,
                            downloadedPackIds = localPrefs.downloadedPackIds
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            currentUser = currentUser,
                            preferences = localPrefs,
                            gameStatus = gameStatus,
                            shizukuStatus = shizukuStatus,
                            shizukuConnectionState = shizukuConnectionState,
                            adbProbeResult = adbProbeResult,
                            isProbingAdb = isProbingAdb,
                            bridge = coreViewModel.bridge,
                            onSelectExecutionMethod = coreViewModel::setExecutionMethod,
                            onConnectShizuku = {
                                coreViewModel.connectShizukuAndAutoNavigate(switchToFixLqTab = true)
                            },
                            onTestAdbEndpoint = { host, port ->
                                coreViewModel.updateAdbEndpointAndTest(
                                    host = host,
                                    port = port,
                                    switchToFixLqTab = true
                                )
                            },
                            onSafTreeSelected = coreViewModel::saveSafTreeUri,
                            onToggleNotify = { enabled ->
                                coreViewModel.setNotifyOnComplete(enabled)
                                cloudViewModel?.syncSettings(enabled, localPrefs.autoResolveDirectLink)
                            },
                            onToggleAutoResolve = { enabled ->
                                coreViewModel.setAutoResolveDirectLink(enabled)
                                cloudViewModel?.syncSettings(localPrefs.notifyOnComplete, enabled)
                            }
                        )
                    }
                }
            }
        }

        FloatingPillBottomBar(
            selectedTab = selectedTab,
            onSelectTab = { tab ->
                if (tab != MainTab.MOD_SKIN) {
                    coreViewModel.closeCategory()
                }
                coreViewModel.selectTab(tab)
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        val packToConfirm = pendingPack
        if (packToConfirm != null) {
            val packState = downloadStates[packToConfirm.id] ?: DownloadState.Idle
            DownloadConfirmBottomSheet(
                pack = packToConfirm,
                downloadState = packState,
                onDismiss = coreViewModel::dismissDownloadConfirmation,
                onConfirmDownload = {
                    coreViewModel.startConfirmedDownload { downloadedPack ->
                        if (downloadedPack.isUserCustom) {
                            cloudViewModel?.markModDownloaded(downloadedPack.id)
                        }
                    }
                }
            )
        }
    }
}
