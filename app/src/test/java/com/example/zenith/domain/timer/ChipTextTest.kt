package com.example.zenith.domain.timer

import org.junit.Assert.assertEquals
import org.junit.Test

class ChipTextTest {

    @Test fun underAMinuteIsShownAsZeroMinutes() {
        assertEquals("0:00", ChipText.of(0))
        assertEquals("0:09", ChipText.of(9))
    }

    @Test fun minutesAndSecondsAreZeroPaddedOnlyForSeconds() {
        assertEquals("1:05", ChipText.of(65))
        assertEquals("42:17", ChipText.of(42 * 60 + 17))
        assertEquals("59:59", ChipText.of(3599))
    }

    @Test fun anHourOrMoreAddsTheHourWithPaddedMinutes() {
        assertEquals("1:00:00", ChipText.of(3600))
        assertEquals("1:02:05", ChipText.of(3725))
        assertEquals("12:00:00", ChipText.of(12 * 3600))
    }

    @Test fun aNegativeValueIsTreatedAsZero() {
        assertEquals("0:00", ChipText.of(-5))
    }
}
