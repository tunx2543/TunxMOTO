package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.GarageRepository
import com.example.data.MotoTuneDatabase
import com.example.ui.MotoTuneApp
import com.example.ui.theme.MotoTuneTheme
import com.example.ui.viewmodel.MotoTuneViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.firebase.configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val database = MotoTuneDatabase.getInstance(applicationContext)
        val repository = GarageRepository(database.savedBuildDao())
        val diagnosticClient = com.example.hardware.LiveDiagnosticClient(applicationContext)
        val gpsTracker = com.example.hardware.RealGpsTracker(applicationContext)

        setContent {
            MotoTuneTheme {
                val vm: MotoTuneViewModel = viewModel(
                    factory = MotoTuneViewModel.Factory(repository, diagnosticClient, gpsTracker)
                )
                MotoTuneApp(viewModel = vm)
            }
        }
    }
}
