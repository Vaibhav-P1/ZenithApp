package com.example.zenith.ui.util

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

// The three kinds of tactile feedback Zenith uses (Part 5 motion spec).
enum class ZenithHaptic { Tick, Confirm, LongPress }

/** The system haptic for [kind]; CONFIRM exists from Android 11 (API 30), older phones get a long press. */
fun hapticConstant(kind: ZenithHaptic, sdkInt: Int): Int = when (kind) {
    ZenithHaptic.Tick -> HapticFeedbackConstants.CLOCK_TICK
    ZenithHaptic.LongPress -> HapticFeedbackConstants.LONG_PRESS
    ZenithHaptic.Confirm ->
        if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.LONG_PRESS
}

/** Plays a Zenith haptic through the current view (respects the user's touch-feedback setting). */
@Composable
fun rememberHaptics(): (ZenithHaptic) -> Unit {
    val view = LocalView.current
    return remember(view) {
        { kind -> view.performHapticFeedback(hapticConstant(kind, Build.VERSION.SDK_INT)) }
    }
}
