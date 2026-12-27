package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.RevertGuideBottomSheet
import com.example.ui.components.SaveSnapshotDialog
import com.example.ui.components.launchSystemSettings
import com.example.ui.navigation.TensorDestination
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.OledUniformityInspectorOverlay
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ProfilesScreen
import com.example.ui.screens.TuneScreen
import com.example.ui.theme.TensorTuneTheme
import com.example.viewmodel.TensorTuneViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TensorTuneApp(viewModel: TensorTuneViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TensorDestination.Overview.route

    var showOledInspector by remember { mutableStateOf(false) }
    var showSaveSnapshotDialog by remember { mutableStateOf(false) }
    var showRevertGuideSheet by remember { mutableStateOf(false) }

    val settingsUnavailableText = stringResource(R.string.settings_unavailable_msg)
    val reportChooserTitle = stringResource(R.string.report_chooser_title)
    val backupSavedText = stringResource(R.string.backup_saved_toast)
    val backupRestoredText = stringResource(R.string.backup_restored_toast)
    val backupExportedText = stringResource(R.string.backup_exported_toast)
    val backupImportedText = stringResource(R.string.backup_imported_toast)
    val backupErrorText = stringResource(R.string.backup_error_toast)
    val undoCompleteText = stringResource(R.string.undo_complete_toast)

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val json = viewModel.exportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
            }
            snackbarHostState.showSnackbar(if (result.isSuccess) backupExportedText else backupErrorText)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val jsonResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Input stream unavailable")
                }
            }
            val imported = jsonResult.fold(
                onSuccess = { json -> viewModel.importBackupJson(json) },
                onFailure = { Result.failure(it) },
            )
            if (imported.isSuccess) {
                val res = snackbarHostState.showSnackbar(
                    message = backupImportedText,
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Long,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.undoLastChange()
                }
            } else {
                snackbarHostState.showSnackbar(
                    imported.exceptionOrNull()?.message ?: backupErrorText
                )
            }
        }
    }

    fun openSettings(action: String, fallback: String? = null) {
        val launched = launchSystemSettings(context, action, fallback)
        if (!launched) {
            scope.launch {
                snackbarHostState.showSnackbar(settingsUnavailableText)
            }
        }
    }

    fun navigateTopLevel(destination: TensorDestination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun shareDiagnosticReport() {
        val reportText = viewModel.buildDiagnosticReport()
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Tensor Tune — Pixel 8a Diagnostic Report")
            putExtra(Intent.EXTRA_TEXT, reportText)
        }
        val chooser = Intent.createChooser(sendIntent, reportChooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun launchExportJson() {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        exportBackupLauncher.launch("pixel8a_tensortune_backup_$stamp.json")
    }

    fun launchImportJson() {
        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    TensorTuneTheme(themeMode = uiState.preferences.themeMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.statusBars,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                TensorDestination.all.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxHeight(),
                            ) {
                                TensorDestination.all.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = TensorDestination.Overview.route,
                            modifier = Modifier.weight(1f),
                        ) {
                            composable(TensorDestination.Overview.route) {
                                OverviewScreen(
                                    uiState = uiState,
                                    onRefresh = viewModel::refreshTelemetry,
                                    onSelectProfile = viewModel::setActiveProfile,
                                    onToggleOptimization = viewModel::toggleOptimization,
                                    onLaunchSettings = { item ->
                                        openSettings(item.settingsAction, item.fallbackAction)
                                    },
                                    onNavigateToTune = { navigateTopLevel(TensorDestination.Tune) },
                                    onNavigateToDiagnostics = { navigateTopLevel(TensorDestination.Diagnostics) },
                                )
                            }

                            composable(TensorDestination.Tune.route) {
                                TuneScreen(
                                    uiState = uiState,
                                    onSelectCategory = viewModel::selectCategory,
                                    onSelectStatus = viewModel::selectStatusFilter,
                                    onSelectVisualFilter = viewModel::selectVisualFilter,
                                    onToggleExpanded = viewModel::toggleExpandedItem,
                                    onToggleOptimization = viewModel::toggleOptimization,
                                    onLaunchSettings = { item ->
                                        openSettings(item.settingsAction, item.fallbackAction)
                                    },
                                    onSaveBackupClick = { showSaveSnapshotDialog = true },
                                    onOpenRevertGuideClick = { showRevertGuideSheet = true },
                                )
                            }

                            composable(TensorDestination.Diagnostics.route) {
                                DiagnosticsScreen(
                                    uiState = uiState,
                                    onRefresh = viewModel::refreshTelemetry,
                                    onOpenSettingsAction = ::openSettings,
                                    onOpenOledInspector = { showOledInspector = true },
                                )
                            }

                            composable(TensorDestination.Profiles.route) {
                                ProfilesScreen(
                                    uiState = uiState,
                                    onSelectProfile = viewModel::setActiveProfile,
                                    onSelectTempUnit = viewModel::setTemperatureUnit,
                                    onSelectThemeMode = viewModel::setThemeMode,
                                    onSelectRefreshInterval = viewModel::setRefreshInterval,
                                    onSaveSnapshotClick = { showSaveSnapshotDialog = true },
                                    onRestoreSnapshot = { snapshot ->
                                        viewModel.restoreSnapshot(snapshot) {
                                            scope.launch {
                                                val res = snackbarHostState.showSnackbar(
                                                    message = backupRestoredText,
                                                    actionLabel = "Undo",
                                                    duration = SnackbarDuration.Long,
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    viewModel.undoLastChange()
                                                }
                                            }
                                        }
                                    },
                                    onDeleteSnapshot = viewModel::deleteSnapshot,
                                    onUndoLastChange = {
                                        viewModel.undoLastChange { restored ->
                                            if (restored) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(undoCompleteText)
                                                }
                                            }
                                        }
                                    },
                                    onExportJsonBackup = ::launchExportJson,
                                    onImportJsonBackup = ::launchImportJson,
                                    onOpenRevertGuide = { showRevertGuideSheet = true },
                                    onExportReport = ::shareDiagnosticReport,
                                    onResetChecklist = {
                                        viewModel.resetChecklist()
                                        scope.launch {
                                            val res = snackbarHostState.showSnackbar(
                                                message = "Checklist reset. Saved undo snapshot.",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Long,
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                viewModel.undoLastChange()
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (showSaveSnapshotDialog) {
                SaveSnapshotDialog(
                    onDismiss = { showSaveSnapshotDialog = false },
                    onConfirmSave = { name ->
                        showSaveSnapshotDialog = false
                        viewModel.saveSnapshot(name) {
                            scope.launch {
                                snackbarHostState.showSnackbar(backupSavedText)
                            }
                        }
                    },
                )
            }

            if (showRevertGuideSheet) {
                RevertGuideBottomSheet(
                    changedItems = uiState.changedItems,
                    canUndo = uiState.preferences.lastUndoSnapshot != null,
                    undoLabel = uiState.preferences.lastUndoSnapshot?.name,
                    onDismiss = { showRevertGuideSheet = false },
                    onUndoLastChange = {
                        viewModel.undoLastChange { restored ->
                            if (restored) {
                                scope.launch { snackbarHostState.showSnackbar(undoCompleteText) }
                            }
                        }
                    },
                    onMarkReverted = { id -> viewModel.toggleOptimization(id) },
                    onOpenSettings = { item ->
                        openSettings(item.settingsAction, item.fallbackAction)
                    },
                    onResetAll = {
                        showRevertGuideSheet = false
                        viewModel.resetChecklist()
                        scope.launch {
                            val res = snackbarHostState.showSnackbar(
                                message = "Checklist reset. Saved undo snapshot.",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Long,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                viewModel.undoLastChange()
                            }
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = showOledInspector,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                OledUniformityInspectorOverlay(
                    onDismiss = { showOledInspector = false },
                )
            }
        }
    }
}
