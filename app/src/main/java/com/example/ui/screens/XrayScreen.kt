package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ai.AiFaultUiState
import com.example.hardware.DiagnosticSessionState

/**
 * Clean dedicated top-level X-Ray AI Diagnostics screen with zero hero banner clutter.
 */
@Composable
fun XrayScreen(
    bikeName: String,
    yearLabel: String,
    session: DiagnosticSessionState,
    aiState: AiFaultUiState,
    onRunDiagnosis: (selectedSymptoms: List<String>, customNote: String) -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            XrayFaultSection(
                bikeName = bikeName,
                yearLabel = yearLabel,
                session = session,
                aiState = aiState,
                onRunDiagnosis = onRunDiagnosis,
                onNotify = onNotify
            )
        }
    }
}
