package com.example.zenith.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

// ─────────────────────────────────────────────────────────────────────────────
// ZENITH MOTION
//
// One set of durations and curves for the whole app (Part 5 motion spec).
// When the phone's "Remove animations" setting is on, screens use MotionPolicy.Reduced:
// fades instead of movement, static instead of looping.
// ─────────────────────────────────────────────────────────────────────────────

object ZenithMotion {
    const val INSTANT = 120     // press scale
    const val QUICK = 220       // colour changes, tooltips
    const val STANDARD = 320    // tabs, segments, pushed screens
    const val EMPHASIZED = 480  // splash and sign-in cross-fades
    const val ENTER = 560       // content entering (onboarding)
    const val DATA = 700        // charts and counters

    /** Fast start, gentle landing. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    /** A soft, slightly springy settle for things that pop in. */
    fun <T> springSoft(): SpringSpec<T> =
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
}

enum class MotionPolicy {
    Full, Reduced;

    companion object {
        /** The system animator scale is 0 when "Remove animations" is on. */
        fun fromAnimatorScale(scale: Float): MotionPolicy = if (scale == 0f) Reduced else Full
    }
}

val LocalMotionPolicy = staticCompositionLocalOf { MotionPolicy.Full }

@Composable
fun rememberMotionPolicy(): MotionPolicy {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        MotionPolicy.fromAnimatorScale(
            Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        )
    }
}
