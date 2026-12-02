package com.example.zenith.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

// The motion tokens from the Part 5 spec and the "Remove animations" switch.
class MotionTest {

    @Test
    fun zeroScaleIsReduced() {
        assertEquals(MotionPolicy.Reduced, MotionPolicy.fromAnimatorScale(0f))
    }

    @Test
    fun normalScaleIsFull() {
        assertEquals(MotionPolicy.Full, MotionPolicy.fromAnimatorScale(1f))
    }

    @Test
    fun slowScaleIsStillFull() {
        assertEquals(MotionPolicy.Full, MotionPolicy.fromAnimatorScale(0.5f))
    }

    @Test
    fun tokensMatchTheSpec() {
        assertEquals(
            listOf(120, 220, 320, 480, 560, 700),
            with(ZenithMotion) { listOf(INSTANT, QUICK, STANDARD, EMPHASIZED, ENTER, DATA) }
        )
    }
}
