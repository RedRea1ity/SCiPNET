package com.scponlinedb.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.ui.navigation.AppNavigation
import com.scponlinedb.android.ui.theme.ScpDatabaseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ScpOnlineDatabaseApp).container

        setContent {
            val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())

            LaunchedEffect(Unit) {
                container.authManager.checkAuthStatus(force = false)
            }

            ScpDatabaseTheme(themeMode = settings.themeMode) {
                AppNavigation(container = container)
            }
        }
    }
}
