package com.example.zenith.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartScaleTest {

    // Chart 150 px tall; the goal label is 20 px tall plus a 4 px gap, so plotting starts at 24.

    private val scale = ChartScale(height = 150f, labelHeight = 20f, labelGap = 4f)

    @Test fun theGoalLineLeavesRoomForItsLabelWhenTheGoalIsTheTallestValue() {
        // Owner's report: goal 1h above a 6 min week drew "Goal 1h" outside the card.
        val lineY = scale.yFor(1f)
        val labelTop = scale.labelTopAbove(lineY)
        assertTrue("label top $labelTop must be inside the chart", labelTop >= 0f)
        assertEquals(0f, labelTop, 0.001f)
        assertEquals(24f, lineY, 0.001f)
    }

    @Test fun zeroSitsOnTheBottomEdge() {
        assertEquals(150f, scale.yFor(0f), 0.001f)
    }

    @Test fun valuesAreScaledIntoThePlotArea() {
        // Plot area is 24..150, 126 px tall.
        assertEquals(150f - 63f, scale.yFor(0.5f), 0.001f)
        assertEquals(126f, scale.plotHeight, 0.001f)
    }

    @Test fun aLargerFontReservesMoreRoom() {
        val big = ChartScale(height = 150f, labelHeight = 30f, labelGap = 4f)
        assertEquals(34f, big.yFor(1f), 0.001f)
        assertEquals(0f, big.labelTopAbove(big.yFor(1f)), 0.001f)
    }

    @Test fun aLowGoalLineKeepsItsLabelJustAboveIt() {
        val lineY = scale.yFor(0.25f)
        assertEquals(lineY - 24f, scale.labelTopAbove(lineY), 0.001f)
    }

    @Test fun fractionsOutsideZeroToOneAreClamped() {
        assertEquals(scale.yFor(1f), scale.yFor(1.4f), 0.001f)
        assertEquals(scale.yFor(0f), scale.yFor(-0.2f), 0.001f)
    }
}
