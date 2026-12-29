package com.example.veil.ui.shell

import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Global controller shortcuts (Start, Select, L1/R1, X, Y), intercepted in
 * `MainActivity.dispatchKeyEvent`.
 *
 * Why not `Modifier.onPreviewKeyEvent`? Compose only routes key events to the *focused* subtree. On a
 * fresh launch — or an empty library — nothing has focus yet, so shortcuts handled in Compose were
 * silently dropped until the user nudged the D-pad. Catching them at the Activity level makes them work
 * regardless of focus.
 *
 * Keys are only consumed while a screen is collecting [events] (i.e. the home screen is visible); on any
 * other screen they pass through untouched.
 */
object ControllerShortcuts {
    private val _events = MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val events: SharedFlow<Int> = _events.asSharedFlow()

    private val keys = setOf(
        KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_BUTTON_SELECT,
        KeyEvent.KEYCODE_BUTTON_L1,
        KeyEvent.KEYCODE_BUTTON_R1,
        KeyEvent.KEYCODE_BUTTON_X,
        KeyEvent.KEYCODE_BUTTON_Y,
    )

    /** @return true if the event was a shortcut and has been consumed. */
    fun dispatch(event: KeyEvent): Boolean {
        if (event.keyCode !in keys || _events.subscriptionCount.value == 0) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) _events.tryEmit(event.keyCode)
        return true // consume both DOWN and UP so nothing else reacts to them
    }
}
