package com.manihq.tripmate.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manihq.tripmate.android.navigation.DebugLaunchOptions
import com.manihq.tripmate.android.navigation.TripMateNavHost
import com.manihq.tripmate.android.theme.TripMateTheme
import com.manihq.tripmate.android.viewmodel.AppViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {

    private val appViewModel: AppViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val debugScreen = DebugLaunchOptions.screenFrom(intent)
        setContent {
            val themeMode by appViewModel.themeMode.collectAsStateWithLifecycle()
            TripMateTheme(themeMode) {
                TripMateNavHost(debugScreen = debugScreen)
            }
        }
    }
}
