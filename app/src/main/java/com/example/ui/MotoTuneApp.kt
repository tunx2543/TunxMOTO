package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.screens.AssemblyScreen
import com.example.ui.screens.DynoScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.PartsScreen
import com.example.ui.screens.TuneScreen
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.TextMuted
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MotoTuneViewModel

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(MainTab.TUNE, R.string.nav_tune, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_tune"),
    NavDestination(MainTab.PARTS, R.string.nav_parts, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_parts"),
    NavDestination(MainTab.ASSEMBLY, R.string.nav_assembly, Icons.Rounded.Build, Icons.Outlined.Build, "nav_assembly"),
    NavDestination(MainTab.DYNO, R.string.nav_dyno, Icons.Rounded.Speed, Icons.Outlined.Speed, "nav_dyno"),
    NavDestination(MainTab.GARAGE, R.string.nav_garage, Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_garage")
)

@Composable
fun MotoTuneApp(viewModel: MotoTuneViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedBuilds by viewModel.savedBuilds.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handler returns from ECU/OBD sub-tab to Engine first, then from secondary tabs to Tune
    BackHandler(enabled = uiState.activeTab != MainTab.TUNE || uiState.tuneSubTab != com.example.ui.viewmodel.TuneSubTab.ENGINE) {
        if (uiState.activeTab == MainTab.TUNE && uiState.tuneSubTab != com.example.ui.viewmodel.TuneSubTab.ENGINE) {
            viewModel.selectTuneSubTab(com.example.ui.viewmodel.TuneSubTab.ENGINE)
        } else {
            viewModel.selectTab(MainTab.TUNE)
        }
    }

    val criticalCount = uiState.simulation.criticalCount

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ChassisSurface,
                        tonalElevation = 0.dp
                    ) {
                        Destinations.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    if (dest.tab == MainTab.GARAGE && criticalCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = StatusCritical) {
                                                    Text(criticalCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.activeIcon else dest.inactiveIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.activeIcon else dest.inactiveIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RacingOrange,
                                    selectedTextColor = RacingOrange,
                                    indicatorColor = RacingOrangeContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = ChassisSurface) {
                        Destinations.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    if (dest.tab == MainTab.GARAGE && criticalCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = StatusCritical) {
                                                    Text(criticalCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.activeIcon else dest.inactiveIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) dest.activeIcon else dest.inactiveIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = RacingOrange,
                                    selectedTextColor = RacingOrange,
                                    indicatorColor = RacingOrangeContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier.widthIn(max = 720.dp)
                    when (uiState.activeTab) {
                        MainTab.TUNE -> TuneScreen(
                            uiState = uiState,
                            onSelectSubTab = viewModel::selectTuneSubTab,
                            onSelectPlatform = viewModel::selectPlatform,
                            onSelectModelYear = viewModel::selectModelYear,
                            onUpdateConfig = viewModel::updateConfig,
                            onResetStock = viewModel::resetToStock,
                            onToggleEcuEnabled = viewModel::toggleEcuEnabled,
                            onSelectEcuLoadStrategy = viewModel::selectEcuLoadStrategy,
                            onUpdateEcuCell = viewModel::updateEcuCell,
                            onToggleEcuCellLock = viewModel::toggleEcuCellLock,
                            onClearAllEcuLocks = viewModel::clearAllEcuLocks,
                            onUndoEcu = viewModel::undoEcu,
                            onRedoEcu = viewModel::redoEcu,
                            onAutoTuneEcu = viewModel::autoTuneEcu,
                            onSmoothEcuMap = viewModel::smoothEcuMap,
                            onTrimEcuMap = viewModel::trimEcuMap,
                            onResetEcuMap = viewModel::resetEcuMap,
                            onUpdateEcuCalibration = { transform -> viewModel.updateEcuCalibration(transform = transform) },
                            onBuildEcuCsv = viewModel::buildEcuCsv,
                            onImportEcuCsv = viewModel::importEcuCsv,
                            onSelectDiagnosticTransport = viewModel::selectDiagnosticTransport,
                            onScanDiagnosticDevices = viewModel::scanDiagnosticDevices,
                            onConnectDiagnosticDevice = viewModel::connectDiagnosticDevice,
                            onDisconnectDiagnostic = viewModel::disconnectDiagnostic,
                            onToggleObdPolling = viewModel::toggleObdPolling,
                            onReadDtcCodes = viewModel::readDtcCodes,
                            onClearDtcCodes = viewModel::clearDtcCodes,
                            onSendHondaKlineInit = viewModel::sendHondaKlineInit,
                            onToggleLogRecording = viewModel::toggleLogRecording,
                            onClearRecordedLog = viewModel::clearRecordedLog,
                            onBuildDatalogCsv = viewModel::buildDatalogCsv,
                            onLoadReplayCsv = viewModel::loadReplayCsv,
                            onSeekReplayIndex = viewModel::seekReplayIndex,
                            onToggleReplayPlayback = viewModel::toggleReplayPlayback,
                            onStartTpsSweep = viewModel::startTpsSweep,
                            onStopTpsSweep = viewModel::stopTpsSweep,
                            onResetTpsSweep = viewModel::resetTpsSweep,
                            onStartBatteryTest = viewModel::startBatteryTest,
                            onStopBatteryTest = viewModel::stopBatteryTest,
                            onResetBatteryTest = viewModel::resetBatteryTest,
                            onReadFreezeFrame = viewModel::readFreezeFrame,
                            onBuildDiagnosticReport = viewModel::buildShareableDiagnosticReport,
                            onRunAiFaultDiagnosis = viewModel::runAiFaultDiagnosis,
                            onNotify = viewModel::notifyMessage,
                            onGoToParts = { viewModel.selectTab(MainTab.PARTS) },
                            onGoToDyno = { viewModel.selectTab(MainTab.DYNO) },
                            onGoToRisks = { viewModel.selectTab(MainTab.GARAGE) },
                            modifier = contentModifier
                        )
                        MainTab.PARTS -> PartsScreen(
                            uiState = uiState,
                            onSelectPlatformId = viewModel::selectPlatformById,
                            onSelectModelYear = viewModel::selectModelYear,
                            onApplyPart = viewModel::applyCatalogPart,
                            onCopyPartCode = viewModel::notifyCopiedPartCode,
                            modifier = contentModifier
                        )
                        MainTab.ASSEMBLY -> AssemblyScreen(
                            uiState = uiState,
                            onTogglePart = viewModel::toggleAssemblyPart,
                            onMarkAll = viewModel::markAllAssembled,
                            onClearAll = viewModel::clearAssemblyChecklist,
                            onGoToDyno = { viewModel.selectTab(MainTab.DYNO) },
                            modifier = contentModifier
                        )
                        MainTab.DYNO -> DynoScreen(
                            uiState = uiState,
                            onSelectTestMode = viewModel::selectTestMode,
                            onStartDyno = viewModel::startDynoRun,
                            onStopDyno = viewModel::stopDynoRun,
                            onStartSpeed = viewModel::startSpeedRun,
                            onStopSpeed = viewModel::stopSpeedRun,
                            onUpdateSpeedConditions = viewModel::updateSpeedConditions,
                            onStartRealGps = viewModel::startRealGps,
                            onStopRealGps = viewModel::stopRealGps,
                            onArmRealGps = viewModel::armRealGpsLaunch,
                            onBuildGpsCsv = viewModel::buildRealGpsCsv,
                            onNotify = viewModel::notifyMessage,
                            onGoToRisks = { viewModel.selectTab(MainTab.GARAGE) },
                            modifier = contentModifier
                        )
                        MainTab.GARAGE -> GarageScreen(
                            uiState = uiState,
                            savedBuilds = savedBuilds,
                            presets = viewModel.presets,
                            onApplyAutoFix = viewModel::applyAutoFix,
                            onSaveBuild = viewModel::saveCurrentBuild,
                            onLoadPreset = viewModel::loadPreset,
                            onLoadSavedBuild = viewModel::loadSavedBuild,
                            onDeleteSavedBuild = viewModel::deleteBuild,
                            onNotify = viewModel::notifyMessage,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}
