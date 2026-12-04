package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
import com.example.data.BuiltInModCatalog
import com.example.data.DownloadCoordinator
import com.example.data.DownloadState
import com.example.data.FirestoreSyncRepository
import com.example.data.LocalAppPreferences
import com.example.data.LqEnvironmentBridge
import com.example.data.MainTab
import com.example.data.ModCategoryKey
import com.example.data.SavedModEntity
import com.example.data.SettingsDataStore
import com.example.data.SkinPackItem
import com.example.shizuku.ShizukuBridgeManager
import com.example.ui.AppCoreViewModel
import com.example.ui.CloudSyncViewModel
import com.example.ui.CloudUiState
import com.example.ui.components.AmbientAuroraBackground
import com.example.ui.components.DownloadConfirmBottomSheet
import com.example.ui.components.FloatingBackgroundDownloadBanner
import com.example.ui.components.FloatingPillBottomBar
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.FixLqScreen
import com.example.ui.screens.ModSkinScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdateScreen
import com.example.ui.theme.ProModSkinTheme
import com.example.ui.theme.ProModTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProModSkinApp()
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
                    appContext = appCtx,
                    downloader = DownloadCoordinator.getDownloader(appCtx),
                    settingsDataStore = SettingsDataStore(appCtx),
                    bridge = LqEnvironmentBridge(appCtx),
                    shizukuManager = ShizukuBridgeManager(appCtx),
                    adbClient = AdbWifiClient(appCtx)
                )
            }
        }
    )

    val localPrefs by coreViewModel.localPreferences.collectAsStateWithLifecycle()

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

    ProModSkinTheme(darkTheme = localPrefs.isDarkTheme) {
        val user = currentUser
        if (user == null) {
            ProModMainScaffold(
                coreViewModel = coreViewModel,
                localPrefs = localPrefs,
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
                    localPrefs = localPrefs,
                    currentUser = user,
                    savedMods = savedMods,
                    cloudViewModel = cloudViewModel
                )
            }
        }
    }
}

@Composable
private fun ProModMainScaffold(
    coreViewModel: AppCoreViewModel,
    localPrefs: LocalAppPreferences,
    currentUser: FirebaseUser?,
    savedMods: List<SavedModEntity>,
    cloudViewModel: CloudSyncViewModel?
) {
    val context = LocalContext.current
    val colors = ProModTheme.colors
    val selectedTab by coreViewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedFilter by coreViewModel.selectedFilter.collectAsStateWithLifecycle()
    val openedCategory by coreViewModel.openedCategory.collectAsStateWithLifecycle()
    val pendingPack by coreViewModel.pendingDownloadPack.collectAsStateWithLifecycle()
    val downloadStates by coreViewModel.downloadStates.collectAsStateWithLifecycle()
    val statusBanner by coreViewModel.statusBanner.collectAsStateWithLifecycle()
    val gameStatus by coreViewModel.gameStatus.collectAsStateWithLifecycle()
    val shizukuStatus by coreViewModel.shizukuStatus.collectAsStateWithLifecycle()
    val shizukuConnectionState by coreViewModel.shizukuConnectionState.collectAsStateWithLifecycle()
    val adbProbeResult by coreViewModel.adbProbeResult.collectAsStateWithLifecycle()
    val isProbingAdb by coreViewModel.isProbingAdb.collectAsStateWithLifecycle()
    val browserState by coreViewModel.browserState.collectAsStateWithLifecycle()
    val bridgeBusy by coreViewModel.bridgeBusy.collectAsStateWithLifecycle()
    val bridgeActionResult by coreViewModel.bridgeActionResult.collectAsStateWithLifecycle()
    val showModTarSheet by coreViewModel.showModTarSheet.collectAsStateWithLifecycle()
    val localModTarAvailable by coreViewModel.localModTarAvailable.collectAsStateWithLifecycle()
    val localFix0ZipAvailable by coreViewModel.localFix0ZipAvailable.collectAsStateWithLifecycle()
    val localResourcesZipAvailable by coreViewModel.localResourcesZipAvailable.collectAsStateWithLifecycle()
    val installingPackTitle by coreViewModel.installingPackTitle.collectAsStateWithLifecycle()
    val localAccount by coreViewModel.localAccountSession.collectAsStateWithLifecycle()
    val authBusy by coreViewModel.authBusy.collectAsStateWithLifecycle()
    val authError by coreViewModel.authError.collectAsStateWithLifecycle()
    val aiMessages by coreViewModel.aiMessages.collectAsStateWithLifecycle()
    val aiBusy by coreViewModel.aiBusy.collectAsStateWithLifecycle()
    val aiError by coreViewModel.aiError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Download still proceeds in background even if user declines notifications
    }

    val ensureNotificationPermissionIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            coreViewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(cloudViewModel, savedMods) {
        coreViewModel.completedPackEvents.collect { completedPackId ->
            if (savedMods.any { it.id == completedPackId }) {
                cloudViewModel?.markModDownloaded(completedPackId)
            }
        }
    }

    val activeDownloadEntry = remember(downloadStates) {
        downloadStates.values.firstOrNull {
            it is DownloadState.Downloading || it is DownloadState.Resolving
        }
    }

    val downloadedCount = remember(localPrefs.downloadedPackIds, downloadStates) {
        val sessionDone = downloadStates.values.filterIsInstance<DownloadState.Completed>().map { it.packId }.toSet()
        (localPrefs.downloadedPackIds + sessionDone).size
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientAuroraBackground(
            colors = colors,
            modifier = Modifier.fillMaxSize()
        )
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
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val forward = MainTab.entries.indexOf(targetState) >=
                            MainTab.entries.indexOf(initialState)
                        val slideIn = slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = 0.85f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { fullWidth -> if (forward) fullWidth / 9 else -fullWidth / 9 }
                        val slideOut = slideOutHorizontally(
                            animationSpec = tween(220)
                        ) { fullWidth -> if (forward) -fullWidth / 12 else fullWidth / 12 }
                        (slideIn + fadeIn(tween(240)) + scaleIn(initialScale = 0.985f, animationSpec = tween(240)))
                            .togetherWith(slideOut + fadeOut(tween(180)))
                    },
                    label = "main_tab_transition",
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
                            localResourcesZipAvailable = localResourcesZipAvailable,
                            installingPackTitle = installingPackTitle,
                            isSignedIn = currentUser != null,
                            isPackDownloadedLocally = coreViewModel::isPackDownloadedLocally,
                            onSelectFilter = coreViewModel::selectFilter,
                            onOpenCategory = coreViewModel::openCategory,
                            onCloseCategory = coreViewModel::closeCategory,
                            onTapPackForDownload = { pack ->
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.smartTapPack(pack)
                            },
                            onVerifyPackDownload = { pack ->
                                coreViewModel.requestDownloadConfirmation(pack)
                            },
                            onInjectPack = { pack ->
                                coreViewModel.injectPackIntoLq(pack)
                            },
                            onCancelDownload = coreViewModel::cancelDownload,
                            onFixSkinResourcesClicked = {
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.onFixSkinResourcesClicked()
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
                            installingPackTitle = installingPackTitle,
                            bridgeActionResult = bridgeActionResult,
                            builtInPacks = coreViewModel.builtInPacks,
                            localModTarAvailable = localModTarAvailable,
                            modTarDownloadState = downloadStates[AppCoreViewModel.MOD_TAR_PACK_ID]
                                ?: DownloadState.Idle,
                            localFix0ZipAvailable = localFix0ZipAvailable,
                            fix0ZipDownloadState = downloadStates[BuiltInModCatalog.fixUpdate0ZipPack.id]
                                ?: DownloadState.Idle,
                            localResourcesZipAvailable = localResourcesZipAvailable,
                            resourcesZipDownloadState = downloadStates[BuiltInModCatalog.fixSkinResourcesPack.id]
                                ?: DownloadState.Idle,
                            showModTarSheet = showModTarSheet,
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
                            onJumpToSpecificPath = coreViewModel::jumpToSpecificPath,
                            onOpenBrowserEntry = coreViewModel::openBrowserEntry,
                            onNavigateUpDir = coreViewModel::navigateUpDirectory,
                            onRefreshDir = coreViewModel::refreshCurrentDirectory,
                            onDeleteBrowserEntry = coreViewModel::deleteBrowserEntry,
                            onInjectPack = coreViewModel::injectPackIntoLq,
                            onFixAutoProClicked = {
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.onFixAutoProClicked()
                            },
                            onStartDirectModTarDownload = {
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.startModTarDirectDownload()
                            },
                            onFixUpdate0ZipClicked = {
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.onFixUpdate0ZipClicked()
                            },
                            onFixSkinResourcesClicked = {
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.onFixSkinResourcesClicked()
                            },
                            onVerifyPackDownload = coreViewModel::requestDownloadConfirmation,
                            onCancelPackDownload = coreViewModel::cancelDownload,
                            onOpenModTarSheet = coreViewModel::openModTarSheet,
                            onDismissModTarSheet = coreViewModel::dismissModTarSheet,
                            onModTarDirectResolved = { url, cookie, ua ->
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.startModTarDownloadFromWebView(url, cookie, ua)
                            },
                            onCancelModTarDownload = {
                                coreViewModel.cancelDownload(AppCoreViewModel.MOD_TAR_PACK_ID)
                            },
                            onModTarFilePicked = coreViewModel::onModTarFilePicked,
                            onApplyModTarNow = coreViewModel::applyModTarToLq,
                            onRunCleanAction = coreViewModel::runFixCleanAction,
                            onOpenExecutionSettings = {
                                coreViewModel.selectTab(MainTab.SETTINGS)
                            },
                            onClearResult = coreViewModel::clearBridgeActionResult
                        )

                        MainTab.AI_ASSISTANT -> AiAssistantScreen(
                            messages = aiMessages,
                            isBusy = aiBusy,
                            errorMessage = aiError,
                            isApiKeyConfigured = coreViewModel.aiClient.isApiKeyConfigured(),
                            gameStatus = gameStatus,
                            executionMethod = localPrefs.executionMethod,
                            localFix0ZipAvailable = localFix0ZipAvailable,
                            localResourcesZipAvailable = localResourcesZipAvailable,
                            onAskPrompt = coreViewModel::askAiAssistant,
                            onRunSystemCheck = coreViewModel::runAiSystemCheck,
                            onDiagnoseError = coreViewModel::diagnoseLastErrorAi,
                            onBeginnerGuide = coreViewModel::runBeginnerGuideAi,
                            onClearChat = coreViewModel::clearAiMessages,
                            onTriggerFix0Zip = {
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.onFixUpdate0ZipClicked()
                            },
                            onTriggerFixResources = {
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.onFixSkinResourcesClicked()
                            },
                            onOpenFixLqTab = {
                                coreViewModel.selectTab(MainTab.FIX_LQ)
                            }
                        )

                        MainTab.UPDATE -> UpdateScreen(
                            downloadStates = downloadStates,
                            downloadedPackIds = localPrefs.downloadedPackIds,
                            executionMethod = localPrefs.executionMethod,
                            localFix0ZipAvailable = localFix0ZipAvailable,
                            installingPackTitle = installingPackTitle,
                            onFixUpdateClicked = {
                                ensureNotificationPermissionIfNeeded()
                                coreViewModel.onFixUpdate0ZipClicked()
                            },
                            onVerify0Zip = {
                                coreViewModel.requestDownloadConfirmation(BuiltInModCatalog.fixUpdate0ZipPack)
                            },
                            onCancelDownload = coreViewModel::cancelDownload
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            currentUser = currentUser,
                            localAccount = localAccount,
                            authBusy = authBusy,
                            authError = authError,
                            preferences = localPrefs,
                            downloadedPackCount = downloadedCount,
                            gameStatus = gameStatus,
                            shizukuStatus = shizukuStatus,
                            shizukuConnectionState = shizukuConnectionState,
                            adbProbeResult = adbProbeResult,
                            isProbingAdb = isProbingAdb,
                            bridge = coreViewModel.bridge,
                            onLoginLocal = coreViewModel::loginLocalAccount,
                            onRegisterLocal = coreViewModel::registerLocalAccount,
                            onLogoutLocal = coreViewModel::logoutLocalAccount,
                            onClearAuthError = coreViewModel::clearAuthError,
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
                            onToggleDarkTheme = coreViewModel::setDarkTheme,
                            onSaveProfile = coreViewModel::saveCustomProfile,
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

        AnimatedVisibility(
            visible = activeDownloadEntry != null,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 92.dp)
        ) {
            val active = activeDownloadEntry
            if (active != null) {
                val activePackId = when (active) {
                    is DownloadState.Downloading -> active.packId
                    is DownloadState.Resolving -> active.packId
                    else -> ""
                }
                FloatingBackgroundDownloadBanner(
                    downloadState = active,
                    onTapBanner = {
                        when (activePackId) {
                            AppCoreViewModel.MOD_TAR_PACK_ID -> {
                                coreViewModel.selectTab(MainTab.FIX_LQ)
                                coreViewModel.openModTarSheet()
                            }
                            BuiltInModCatalog.fixUpdate0ZipPack.id -> {
                                coreViewModel.requestDownloadConfirmation(BuiltInModCatalog.fixUpdate0ZipPack)
                            }
                            BuiltInModCatalog.fixSkinResourcesPack.id -> {
                                coreViewModel.requestDownloadConfirmation(BuiltInModCatalog.fixSkinResourcesPack)
                            }
                            else -> {
                                val foundPack = coreViewModel.builtInPacks.firstOrNull { it.id == activePackId }
                                    ?: savedMods.firstOrNull { it.id == activePackId }?.let { entity ->
                                        SkinPackItem(
                                            id = entity.id,
                                            title = entity.title,
                                            heroName = entity.note ?: "Tệp mod cá nhân",
                                            category = ModCategoryKey.fromRaw(entity.category),
                                            downloadUrl = entity.downloadUrl,
                                            displayUrl = entity.downloadUrl,
                                            fileName = entity.fileName,
                                            versionTag = "Đã đồng bộ",
                                            description = entity.note ?: "",
                                            isUserCustom = true,
                                            downloaded = entity.downloaded
                                        )
                                    }
                                if (foundPack != null) {
                                    coreViewModel.requestDownloadConfirmation(foundPack)
                                }
                            }
                        }
                    },
                    onCancel = {
                        if (activePackId.isNotEmpty()) {
                            coreViewModel.cancelDownload(activePackId)
                        }
                    }
                )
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
            val isCached = coreViewModel.isPackDownloadedLocally(packToConfirm)
            DownloadConfirmBottomSheet(
                pack = packToConfirm,
                downloadState = packState,
                alreadyDownloadedOnDevice = isCached,
                onDismiss = coreViewModel::dismissDownloadConfirmation,
                onConfirmDownload = {
                    ensureNotificationPermissionIfNeeded()
                    coreViewModel.startConfirmedDownload()
                },
                onInstallNow = {
                    coreViewModel.dismissDownloadConfirmation()
                    coreViewModel.injectPackIntoLq(packToConfirm)
                },
                onCancelDownload = {
                    coreViewModel.cancelDownload(packToConfirm.id)
                },
                onDirectDownloadResolved = { url, cookie, ua ->
                    ensureNotificationPermissionIfNeeded()
                    coreViewModel.startDirectPackDownloadFromWebView(packToConfirm, url, cookie, ua)
                }
            )
        }
    }
}
