package com.studytimer.app

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.studytimer.app.domain.model.ActiveTimerState
import com.studytimer.app.domain.model.AppearanceSettings
import com.studytimer.app.domain.model.shouldKeepScreenOn
import com.studytimer.app.ui.navigation.StudyTimerApp
import com.studytimer.app.ui.theme.StudyTimerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val app = application as StudyTimerApplication
        setContent {
            val appearance by app.preferencesRepository.appearanceSettingsFlow
                .collectAsStateWithLifecycle(initialValue = AppearanceSettings())
            val activeTimerState by app.timerRepository.activeTimerStateFlow
                .collectAsStateWithLifecycle(initialValue = ActiveTimerState.initial())
            var isFullScreenClock by rememberSaveable { mutableStateOf(false) }

            val systemDark = isSystemInDarkTheme()
            val isDark = appearance.themeMode.resolvesToDark(systemDark)

            SideEffect {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                window.decorView.setBackgroundColor(
                    if (isDark) 0xFF11100E.toInt() else 0xFFF6F1E7.toInt()
                )
            }

            DisposableEffect(isFullScreenClock) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (isFullScreenClock) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
                onDispose {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            var isForegrounded by remember(lifecycleOwner) {
                mutableStateOf(
                    lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                )
            }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                isForegrounded = true
            }
            LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
                isForegrounded = false
            }

            val keepAwake = shouldKeepScreenOn(
                keepScreenOnEnabled = appearance.keepScreenOnWhileRunning,
                timerStatus = activeTimerState.status,
                isUiForegrounded = isForegrounded,
            )

            DisposableEffect(keepAwake) {
                if (keepAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            StudyTimerTheme(
                themeMode = appearance.themeMode,
                accentPalette = appearance.accentPalette,
            ) {
                StudyTimerApp(
                    timerRepository = app.timerRepository,
                    studyHistoryRepository = app.studyHistoryRepository,
                    weeklyGoalCalculator = app.weeklyGoalProgressCalculator,
                    studyCompanionProvider = app.studyCompanionProvider,
                    isFullScreenClock = isFullScreenClock,
                    onFullScreenClockChange = { isFullScreenClock = it },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as StudyTimerApplication
        lifecycleScope.launch {
            app.timerRepository.reconcile()
        }
    }
}
