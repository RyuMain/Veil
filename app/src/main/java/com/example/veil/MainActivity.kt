package com.example.veil

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.veil.ui.shell.ControllerShortcuts
import com.example.veil.ui.shell.VeilNavHost
import com.example.veil.ui.theme.Veil
import com.example.veil.ui.theme.VeilTheme
import com.example.veil.ui.theme.designFor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class MainActivity : ComponentActivity() {

    @Volatile private var swapConfirm = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBars(dark = true) // matches the default Dark theme until settings load
        val container = (application as VeilApplication).container
        val settings = container.settingsRepository.settings.stateIn(lifecycleScope, SharingStarted.Eagerly, null)

        setContent {
            val s by settings.collectAsStateWithLifecycle()
            val current = s
            if (current == null) {
                // Settings load in a few ms; avoid flashing onboarding or the wrong theme.
                VeilTheme { Box(Modifier.fillMaxSize().background(Veil.design.background)) }
                return@setContent
            }
            swapConfirm = current.swapConfirmButtons
            // Decide the start destination once; later changes are handled by navigation itself.
            val startOnboarding = remember { !current.onboardingComplete }
            // Keep status/navigation bar icons readable: light icons on dark themes, dark icons on light ones.
            val darkTheme = designFor(current.theme).isDark
            LaunchedEffect(darkTheme) { applySystemBars(darkTheme) }
            VeilTheme(current.theme) {
                VeilNavHost(startOnboarding = startOnboarding)
            }
        }
    }

    private fun applySystemBars(dark: Boolean) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    /**
     * Gamepad normalization before events reach Compose:
     *  - Confirm button (A, or B when swapped) → DPAD_CENTER, so every clickable treats it as "select".
     *  - Back button (B, or A when swapped) → OnBackPressedDispatcher. We call the dispatcher directly
     *    instead of synthesizing KEYCODE_BACK: with predictive back (default for targetSdk 36+) the system
     *    handles Back in the window's input pipeline, *before* Activity.dispatchKeyEvent, so a synthetic
     *    BACK event raised here is ignored. The dispatcher drives NavHost and every Compose BackHandler.
     *  - Global shortcuts (Start/Select/L1/R1/X/Y) go to [ControllerShortcuts] so they work without focus.
     *
     * Dialogs and bottom sheets are separate windows and never reach this method; there the platform's
     * default gamepad fallbacks apply (A → DPAD_CENTER, B → BACK).
     */
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (ControllerShortcuts.dispatch(event)) return true
        val confirm = if (swapConfirm) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        val back = if (swapConfirm) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
        when (event.keyCode) {
            back -> {
                // Fire once, on release, like a real Back key.
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
                return true
            }
            confirm -> return super.dispatchKeyEvent(
                KeyEvent(
                    event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount,
                    event.metaState, event.deviceId, event.scanCode, event.flags, event.source,
                )
            )
        }
        return super.dispatchKeyEvent(event)
    }
}
