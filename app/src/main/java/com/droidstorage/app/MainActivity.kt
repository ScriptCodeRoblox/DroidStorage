package com.droidstorage.app

import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.droidstorage.app.navigation.DroidStorageRoute
import com.droidstorage.app.permissions.StoragePermissionHelper
import com.droidstorage.app.presentation.MainViewModel
import com.droidstorage.app.presentation.UiEvent
import com.droidstorage.app.presentation.components.DeleteConfirmationDialog
import com.droidstorage.app.presentation.screens.AnalyzerScreen
import com.droidstorage.app.presentation.screens.DashboardScreen
import com.droidstorage.app.presentation.screens.DuplicatesScreen
import com.droidstorage.app.presentation.screens.ExplorerScreen
import com.droidstorage.app.presentation.screens.SettingsScreen
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.DroidStorageTheme
import com.droidstorage.app.storage.FileOperationsManager

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as DroidStorageApp).container

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            repository = appContainer.storageRepository,
            analyzeLargeFilesUseCase = appContainer.analyzeLargeFilesUseCase,
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            DroidStorageTheme {
                DroidStorageRoot(
                    viewModel = mainViewModel,
                    fileOperationsManager = appContainer.fileOperationsManager
                )
            }
        }
    }
}

@Composable
private fun DroidStorageRoot(
    viewModel: MainViewModel,
    fileOperationsManager: FileOperationsManager
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val overview by viewModel.storageOverview.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val snapshot by viewModel.latestSnapshot.collectAsStateWithLifecycle()
    val permissionState by viewModel.permissionState.collectAsStateWithLifecycle()
    val safFolders by viewModel.grantedSafFolders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val analyzerState by viewModel.analyzerState.collectAsStateWithLifecycle()
    val analyzedFiles by viewModel.analyzedFiles.collectAsStateWithLifecycle()
    val duplicatesState by viewModel.duplicatesState.collectAsStateWithLifecycle()
    val explorerState by viewModel.explorerState.collectAsStateWithLifecycle()
    val pendingDeletion by viewModel.pendingDeletion.collectAsStateWithLifecycle()

    var hasDeniedOnce by remember { mutableStateOf(false) }
    var pendingSystemDeleteUris by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingSystemDeleteBytes by remember { mutableLongStateOf(0L) }

    // Runtime permission request launcher (Android 10–16 adaptive)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val anyDenied = results.values.any { !it }
        if (anyDenied) hasDeniedOnce = true
        val refreshed = StoragePermissionHelper.checkState(
            context = context,
            userDeniedPreviously = hasDeniedOnce
        )
        viewModel.updatePermissionState(refreshed, autoScanIfEligible = false)
        if (refreshed.hasAnyMediaAccess) {
            viewModel.startScan()
        } else {
            viewModel.notifyMessage(
                "Media permission denied. You can still inspect specific folders via 'Add Folder (SAF)'."
            )
        }
    }

    // SAF folder picker launcher (ACTION_OPEN_DOCUMENT_TREE)
    val safPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.onSafFolderGranted(treeUri.toString())
        }
    }

    // System-approved MediaStore delete launcher (API 30+ createDeleteRequest / API 29 RecoverableSecurityException)
    val systemDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val approved = result.resultCode == Activity.RESULT_OK
        val uris = pendingSystemDeleteUris
        val bytes = pendingSystemDeleteBytes
        pendingSystemDeleteUris = emptyList()
        pendingSystemDeleteBytes = 0L
        viewModel.onSystemDeleteResult(approved = approved, uris = uris, totalBytes = bytes)
    }

    // Check permissions on initial start and whenever user returns from App Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val fresh = StoragePermissionHelper.checkState(
                    context = context,
                    userDeniedPreviously = hasDeniedOnce
                )
                viewModel.updatePermissionState(fresh, autoScanIfEligible = true)
                viewModel.refreshBaseStatsAndFolders()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navigateToRoute: (DroidStorageRoute) -> Unit = { target ->
        navController.navigate(target.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // One-shot UI event collector
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = if (event.isError) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                }
                is UiEvent.OpenFile -> {
                    fileOperationsManager.openFile(event.file).onFailure { err ->
                        snackbarHostState.showSnackbar(
                            message = "No compatible app found to open ${event.file.name}: ${err.message ?: ""}".trim()
                        )
                    }
                }
                is UiEvent.LaunchSystemDelete -> {
                    fileOperationsManager.buildMediaStoreDeleteIntentSender(event.uris)
                        .onSuccess { intentSender ->
                            pendingSystemDeleteUris = event.uris
                            pendingSystemDeleteBytes = event.totalBytes
                            systemDeleteLauncher.launch(
                                IntentSenderRequest.Builder(intentSender).build()
                            )
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(
                                message = "Could not request Android delete confirmation: ${err.message ?: "unsupported"}"
                            )
                        }
                }
                is UiEvent.NavigateTo -> navigateToRoute(event.route)
            }
        }
    }

    val requestMediaPermissions = {
        permissionLauncher.launch(StoragePermissionHelper.getRuntimePermissionsArray())
    }
    val attachSafFolder = {
        runCatching { safPickerLauncher.launch(null) }.onFailure { err ->
            viewModel.notifyMessage(
                "Could not launch system folder picker: ${err.message ?: "unavailable"}",
                isError = true
            )
        }
        Unit
    }
    val openAppSettings = {
        runCatching {
            context.startActivity(StoragePermissionHelper.buildAppSettingsIntent(context))
        }.onFailure {
            viewModel.notifyMessage("Unable to open system App Settings.", isError = true)
        }
        Unit
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DroidStorageRoute.Dashboard.route

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(DroidColors.ObsidianBg),
        containerColor = DroidColors.ObsidianBg,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = DroidColors.SurfaceElevated,
                    contentColor = DroidColors.TextPrimary,
                    actionColor = DroidColors.CyanPrimary,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    DroidColors.BorderSubtle.copy(alpha = 0.25f),
                                    DroidColors.CyanPrimary.copy(alpha = 0.45f),
                                    DroidColors.ElectricBlue.copy(alpha = 0.45f),
                                    DroidColors.BorderSubtle.copy(alpha = 0.25f)
                                )
                            )
                        )
                )
                NavigationBar(
                    containerColor = DroidColors.SurfaceBase,
                    tonalElevation = 0.dp
                ) {
                    DroidStorageRoute.entries.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToRoute(dest) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = DroidColors.CyanPrimary,
                                selectedTextColor = DroidColors.CyanPrimary,
                                unselectedIconColor = DroidColors.TextMuted,
                                unselectedTextColor = DroidColors.TextMuted,
                                indicatorColor = DroidColors.CyanContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = DroidStorageRoute.Dashboard.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = { fadeIn(animationSpec = tween(180)) },
            exitTransition = { fadeOut(animationSpec = tween(140)) }
        ) {
            composable(DroidStorageRoute.Dashboard.route) {
                DashboardScreen(
                    overview = overview,
                    scanState = scanState,
                    snapshot = snapshot,
                    permissionState = permissionState,
                    safFolders = safFolders,
                    settings = settings,
                    onStartScan = viewModel::startScan,
                    onCancelScan = viewModel::cancelScan,
                    onRequestPermissions = requestMediaPermissions,
                    onAttachSafFolder = attachSafFolder,
                    onOpenAppSettings = openAppSettings,
                    onOpenCategory = viewModel::openCategoryFromDashboard,
                    onOpenDuplicates = { navigateToRoute(DroidStorageRoute.Duplicates) },
                    onOpenSafeCleanup = viewModel::openSafeCleanupFromDashboard
                )
            }

            composable(DroidStorageRoute.Analyzer.route) {
                AnalyzerScreen(
                    scanState = scanState,
                    snapshot = snapshot,
                    filterState = analyzerState,
                    analyzedFiles = analyzedFiles,
                    settings = settings,
                    onStartScan = viewModel::startScan,
                    onCancelScan = viewModel::cancelScan,
                    onSelectSubTab = viewModel::setAnalyzerSubTab,
                    onSearchChange = viewModel::setAnalyzerSearch,
                    onCategoryChange = viewModel::setAnalyzerCategory,
                    onMinSizeChange = viewModel::setAnalyzerMinSize,
                    onSortChange = viewModel::setAnalyzerSort,
                    onToggleSelectFile = viewModel::toggleAnalyzerSelection,
                    onSelectAll = viewModel::selectAllAnalyzedFiles,
                    onClearSelection = viewModel::clearAnalyzerSelection,
                    onOpenFile = viewModel::openFile,
                    onRequestDeleteSingle = viewModel::requestDeleteSingleFile,
                    onRequestDeleteSelected = viewModel::requestDeleteSelectedAnalyzerFiles,
                    onToggleRecommendation = viewModel::toggleRecommendationExpanded,
                    onRequestDeleteRecommendation = viewModel::requestDeleteRecommendation
                )
            }

            composable(DroidStorageRoute.Duplicates.route) {
                DuplicatesScreen(
                    scanState = scanState,
                    snapshot = snapshot,
                    uiState = duplicatesState,
                    settings = settings,
                    onStartScan = viewModel::startScan,
                    onCancelScan = viewModel::cancelScan,
                    onSearchChange = viewModel::setDuplicatesSearch,
                    onCategoryChange = viewModel::setDuplicatesCategory,
                    onToggleGroupExpanded = viewModel::toggleDuplicateGroupExpanded,
                    onToggleFileSelected = viewModel::toggleDuplicateFileSelection,
                    onSmartSelect = viewModel::smartSelectDuplicates,
                    onClearSelection = viewModel::clearDuplicateSelection,
                    onOpenFile = viewModel::openFile,
                    onRequestDeleteSelected = viewModel::requestDeleteSelectedDuplicates
                )
            }

            composable(DroidStorageRoute.Explorer.route) {
                ExplorerScreen(
                    uiState = explorerState,
                    safFolders = safFolders,
                    snapshot = snapshot,
                    settings = settings,
                    onAttachSafFolder = attachSafFolder,
                    onRevokeSafFolder = viewModel::revokeSafFolder,
                    onOpenSafRoot = viewModel::openSafRoot,
                    onOpenMediaCategory = viewModel::openMediaCategoryInExplorer,
                    onOpenEntry = viewModel::openExplorerDirectory,
                    onNavigateBreadcrumb = viewModel::navigateExplorerBreadcrumb,
                    onNavigateUp = viewModel::navigateExplorerUp,
                    onReload = viewModel::reloadCurrentSafDirectory,
                    onSearchChange = viewModel::setExplorerSearch,
                    onSortChange = viewModel::setExplorerSort,
                    onToggleSelect = viewModel::toggleExplorerSelection,
                    onClearSelection = viewModel::clearExplorerSelection,
                    onInspectEntry = viewModel::inspectExplorerEntry,
                    onDismissInspect = viewModel::dismissInspectedEntry,
                    onComputeSha256 = viewModel::computeInspectedEntrySha256,
                    onOpenFile = viewModel::openFile,
                    onRequestDeleteSingle = viewModel::requestDeleteSingleFile,
                    onRequestDeleteSelected = viewModel::requestDeleteSelectedExplorerFiles
                )
            }

            composable(DroidStorageRoute.Settings.route) {
                SettingsScreen(
                    settings = settings,
                    permissionState = permissionState,
                    safFolders = safFolders,
                    onUpdateLargeThreshold = viewModel::updateLargeFileThreshold,
                    onUpdateMinDuplicateSize = viewModel::updateMinDuplicateSize,
                    onUpdateShowHidden = viewModel::updateShowHiddenFiles,
                    onUpdateBinaryUnits = viewModel::updateUseBinaryUnits,
                    onUpdateHashMode = viewModel::updateHashVerificationMode,
                    onRequestMediaPermissions = requestMediaPermissions,
                    onOpenAppSettings = openAppSettings,
                    onAttachSafFolder = attachSafFolder,
                    onRevokeSafFolder = viewModel::revokeSafFolder
                )
            }
        }
    }

    // Explicit deletion confirmation dialog shown globally across all screens
    val deletionRequest = pendingDeletion
    if (deletionRequest != null) {
        DeleteConfirmationDialog(
            request = deletionRequest,
            useBinaryUnits = settings.useBinaryUnits,
            onConfirm = viewModel::confirmPendingDeletion,
            onDismiss = viewModel::dismissPendingDeletion
        )
    }
}
