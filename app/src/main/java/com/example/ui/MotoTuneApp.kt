package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BuildCircle
import androidx.compose.material.icons.outlined.DirectionsBike
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BuildCircle
import androidx.compose.material.icons.rounded.DirectionsBike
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
import com.example.ui.components.BikeSelectorTopBar
import com.example.ui.screens.CareScreen
import com.example.ui.screens.DiagScreen
import com.example.ui.screens.DynoScreen
import com.example.ui.screens.TuneScreen
import com.example.ui.screens.XrayScreen
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.TextMuted
import com.example.ui.viewmodel.CareSubTab
import com.example.ui.viewmodel.DiagSubTab
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MotoTuneViewModel
import com.example.ui.viewmodel.TuneSubTab

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(MainTab.DIAG, R.string.nav_diag, Icons.Rounded.DirectionsBike, Icons.Outlined.DirectionsBike, "nav_diag"),
    NavDestination(MainTab.XRAY, R.string.nav_xray, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_xray"),
    NavDestination(MainTab.TUNE, R.string.nav_tune, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_tune"),
    NavDestination(MainTab.DYNO, R.string.nav_dyno, Icons.Rounded.Speed, Icons.Outlined.Speed, "nav_dyno"),
    NavDestination(MainTab.CARE, R.string.nav_care, Icons.Rounded.BuildCircle, Icons.Outlined.BuildCircle, "nav_care")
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

    val isAtNestedSubTab = (uiState.activeTab == MainTab.DIAG && uiState.diagSubTab != DiagSubTab.LIVE) ||
        (uiState.activeTab == MainTab.TUNE && uiState.tuneSubTab != TuneSubTab.ENGINE) ||
        (uiState.activeTab == MainTab.CARE && uiState.careSubTab != CareSubTab.SERVICE)

    BackHandler(enabled = uiState.activeTab != MainTab.DIAG || isAtNestedSubTab) {
        when {
            uiState.activeTab == MainTab.DIAG && uiState.diagSubTab != DiagSubTab.LIVE ->
                viewModel.selectDiagSubTab(DiagSubTab.LIVE)
            uiState.activeTab == MainTab.TUNE && uiState.tuneSubTab != TuneSubTab.ENGINE ->
                viewModel.selectTuneSubTab(TuneSubTab.ENGINE)
            uiState.activeTab == MainTab.CARE && uiState.careSubTab != CareSubTab.SERVICE ->
                viewModel.selectCareSubTab(CareSubTab.SERVICE)
            else -> viewModel.selectTab(MainTab.DIAG)
        }
    }

    val criticalCount = uiState.simulation.criticalCount
    val dtcCount = uiState.liveDiagnostic.dtcCodes.size
    val platform = uiState.simulation.platform
    val screenTitle = when (uiState.activeTab) {
        MainTab.DIAG -> stringResource(R.string.nav_diag)
        MainTab.XRAY -> stringResource(R.string.nav_xray)
        MainTab.TUNE -> stringResource(R.string.nav_tune)
        MainTab.DYNO -> stringResource(R.string.nav_dyno)
        MainTab.CARE -> stringResource(R.string.nav_care)
    }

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
                            val badgeCount = when (dest.tab) {
                                MainTab.DIAG -> dtcCount
                                MainTab.CARE -> criticalCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    if (badgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = StatusCritical) {
                                                    Text(badgeCount.toString())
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
                            val badgeCount = when (dest.tab) {
                                MainTab.DIAG -> dtcCount
                                MainTab.CARE -> criticalCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    if (badgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = StatusCritical) {
                                                    Text(badgeCount.toString())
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

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val contentModifier = Modifier.widthIn(max = 720.dp)
                    BikeSelectorTopBar(
                        title = screenTitle,
                        platform = platform,
                        connectionState = uiState.liveDiagnostic.connectionState,
                        onObdStatusClick = {
                            viewModel.selectTab(MainTab.DIAG)
                            viewModel.selectDiagSubTab(DiagSubTab.LIVE)
                        },
                        onSelectPlatform = viewModel::selectPlatform,
                        onSelectModelYear = viewModel::selectModelYear,
                        modifier = contentModifier
                    )

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        when (uiState.activeTab) {
                            MainTab.DIAG -> DiagScreen(
                                bikeName = platform.name,
                                yearLabel = platform.yearLabel,
                                platformId = platform.id,
                                subTab = uiState.diagSubTab,
                                session = uiState.liveDiagnostic,
                                onSelectSubTab = viewModel::selectDiagSubTab,
                                onSelectTransport = viewModel::selectDiagnosticTransport,
                                onScanDevices = viewModel::scanDiagnosticDevices,
                                onConnectDevice = viewModel::connectDiagnosticDevice,
                                onDisconnect = viewModel::disconnectDiagnostic,
                                onTogglePolling = viewModel::toggleObdPolling,
                                onReadDtc = viewModel::readDtcCodes,
                                onClearDtc = viewModel::clearDtcCodes,
                                onSendHondaInit = viewModel::sendHondaKlineInit,
                                onToggleLogRecording = viewModel::toggleLogRecording,
                                onClearRecordedLog = viewModel::clearRecordedLog,
                                onBuildDatalogCsv = viewModel::buildDatalogCsv,
                                onLoadReplayCsv = viewModel::loadReplayCsv,
                                onSeekReplay = viewModel::seekReplayIndex,
                                onToggleReplayPlay = viewModel::toggleReplayPlayback,
                                onStartTpsSweep = viewModel::startTpsSweep,
                                onStopTpsSweep = viewModel::stopTpsSweep,
                                onResetTpsSweep = viewModel::resetTpsSweep,
                                onStartBatteryTest = viewModel::startBatteryTest,
                                onStopBatteryTest = viewModel::stopBatteryTest,
                                onResetBatteryTest = viewModel::resetBatteryTest,
                                onReadFreezeFrame = viewModel::readFreezeFrame,
                                onReadExtendedDtcs = viewModel::readExtendedDtcs,
                                onReadReadiness = viewModel::readReadinessInfo,
                                onReadVehicleInfo = viewModel::readVehicleInfo,
                                onScanSupportedPids = viewModel::scanSupportedPids,
                                onArmAccelTimer = viewModel::armObdAccelTimer,
                                onResetAccelTimer = viewModel::resetObdAccelTimer,
                                onOpenXray = { viewModel.selectTab(MainTab.XRAY) },
                                onBuildDiagnosticReport = viewModel::buildShareableDiagnosticReport,
                                onNotify = viewModel::notifyMessage,
                                modifier = contentModifier
                            )

                            MainTab.XRAY -> XrayScreen(
                                bikeName = platform.name,
                                yearLabel = platform.yearLabel,
                                session = uiState.liveDiagnostic,
                                aiState = uiState.aiFaultState,
                                onRunDiagnosis = viewModel::runAiFaultDiagnosis,
                                onNotify = viewModel::notifyMessage,
                                modifier = contentModifier
                            )

                            MainTab.TUNE -> TuneScreen(
                                uiState = uiState,
                                onSelectSubTab = viewModel::selectTuneSubTab,
                                onSelectPlatformId = viewModel::selectPlatformById,
                                onSelectModelYear = viewModel::selectModelYear,
                                onUpdateConfig = viewModel::updateConfig,
                                onResetStock = viewModel::resetToStock,
                                onApplyPart = viewModel::applyCatalogPart,
                                onCopyPartCode = viewModel::notifyCopiedPartCode,
                                onToggleAssemblyPart = viewModel::toggleAssemblyPart,
                                onMarkAllAssembled = viewModel::markAllAssembled,
                                onClearAssembly = viewModel::clearAssemblyChecklist,
                                onGoToDyno = { viewModel.selectTab(MainTab.DYNO) },
                                onGoToRisks = {
                                    viewModel.selectTab(MainTab.CARE)
                                    viewModel.selectCareSubTab(CareSubTab.GARAGE)
                                },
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
                                onGoToRisks = {
                                    viewModel.selectTab(MainTab.CARE)
                                    viewModel.selectCareSubTab(CareSubTab.GARAGE)
                                },
                                modifier = contentModifier
                            )

                            MainTab.CARE -> CareScreen(
                                uiState = uiState,
                                savedBuilds = savedBuilds,
                                presets = viewModel.presets,
                                onSelectSubTab = viewModel::selectCareSubTab,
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
}
