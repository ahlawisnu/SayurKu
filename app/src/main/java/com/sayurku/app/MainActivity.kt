package com.sayurku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.sayurku.app.data.repository.SettingsRepository
import com.sayurku.app.ui.navigation.SayurMainShell
import com.sayurku.app.ui.theme.SayurKuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val settingsRepository = remember { SettingsRepository(applicationContext) }
            val storeSettings by settingsRepository.settingsFlow.collectAsState(initial = null)

            SayurKuTheme(darkTheme = storeSettings?.darkThemeEnabled ?: androidx.compose.foundation.isSystemInDarkTheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SayurMainShell(settingsRepository = settingsRepository)
                }
            }
        }
    }
}
