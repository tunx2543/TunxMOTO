package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.SavedBuildEntity
import com.example.data.TuningPreset
import com.example.domain.RiskItem
import com.example.ui.components.SegmentedSubTabBar
import com.example.ui.viewmodel.CareSubTab
import com.example.ui.viewmodel.MotoTuneUiState

/**
 * Clean dedicated Care tab combining:
 * - Service reminders (Cloud Firestore)
 * - Fuel fill-up log & real km/L (Cloud Firestore)
 * - Saved builds, presets & engine risk audit (GarageScreen)
 */
@Composable
fun CareScreen(
    uiState: MotoTuneUiState,
    savedBuilds: List<SavedBuildEntity>,
    presets: List<TuningPreset>,
    onSelectSubTab: (CareSubTab) -> Unit,
    onApplyAutoFix: (RiskItem) -> Unit,
    onSaveBuild: (name: String, note: String) -> Unit,
    onLoadPreset: (TuningPreset) -> Unit,
    onLoadSavedBuild: (SavedBuildEntity) -> Unit,
    onDeleteSavedBuild: (Int) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        SegmentedSubTabBar(
            items = listOf(
                Triple(CareSubTab.SERVICE, "ซ่อมบำรุง", "care_tab_service"),
                Triple(CareSubTab.FUEL, "เติมน้ำมัน", "care_tab_fuel"),
                Triple(CareSubTab.GARAGE, "สเปก/เสี่ยง", "care_tab_garage")
            ),
            selected = uiState.careSubTab,
            onSelect = onSelectSubTab
        )

        when (uiState.careSubTab) {
            CareSubTab.SERVICE, CareSubTab.FUEL -> {
                val forced = if (uiState.careSubTab == CareSubTab.SERVICE) "service" else "fuel"
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ServiceAndFuelLogSection(
                            onNotify = onNotify,
                            forcedTab = forced
                        )
                    }
                }
            }
            CareSubTab.GARAGE -> {
                GarageScreen(
                    uiState = uiState,
                    savedBuilds = savedBuilds,
                    presets = presets,
                    onApplyAutoFix = onApplyAutoFix,
                    onSaveBuild = onSaveBuild,
                    onLoadPreset = onLoadPreset,
                    onLoadSavedBuild = onLoadSavedBuild,
                    onDeleteSavedBuild = onDeleteSavedBuild,
                    onNotify = onNotify
                )
            }
        }
    }
}
