package com.example.zenith.ui.util

import android.view.HapticFeedbackConstants
import org.junit.Assert.assertEquals
import org.junit.Test

// Which system haptic each Zenith haptic uses; CONFIRM only exists from Android 11 (API 30).
class HapticsTest {

    @Test
    fun confirmUsesConfirmOnAndroid11Plus() {
        assertEquals(HapticFeedbackConstants.CONFIRM, hapticConstant(ZenithHaptic.Confirm, 30))
    }

    @Test
    fun confirmFallsBackBeforeAndroid11() {
        assertEquals(HapticFeedbackConstants.LONG_PRESS, hapticConstant(ZenithHaptic.Confirm, 29))
    }

    @Test
    fun tickIsClockTick() {
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, hapticConstant(ZenithHaptic.Tick, 26))
    }

    @Test
    fun longPressIsLongPress() {
        assertEquals(HapticFeedbackConstants.LONG_PRESS, hapticConstant(ZenithHaptic.LongPress, 34))
    }
}
