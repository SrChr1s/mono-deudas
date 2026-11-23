package com.monodeudas.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.monodeudas.app.data.repository.ThemeMode
import com.monodeudas.app.ui.AppViewModel
import com.monodeudas.app.ui.MonoApp
import com.monodeudas.app.ui.theme.MonoDeudasTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { appViewModel.settings.value == null }

        setContent {
            val settings by appViewModel.settings.collectAsState()
            val current = settings ?: return@setContent // todavía en splash
            val dark = when (current.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            MonoDeudasTheme(darkTheme = dark, dynamicColor = current.dynamicColor) {
                // La pantalla inicial se decide una sola vez: onboarding si es el primer arranque.
                MonoApp(onboardingDone = startOnboardingDone(current.onboardingDone), mascotEvents = appViewModel.mascotEvents)
            }
        }
    }

    private var startDecision: Boolean? = null

    private fun startOnboardingDone(current: Boolean): Boolean = startDecision ?: current.also { startDecision = it }
}
