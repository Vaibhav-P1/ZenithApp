package com.example.zenith.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartPlacementTest {

    // keepInside: an item that would stick out of 0..total is pushed back in.

    @Test fun anItemThatFitsStaysWhereItIs() {
        assertEquals(40f, ChartPlacement.keepInside(start = 40f, size = 10f, total = 100f), 0.001f)
    }

    @Test fun anItemPastTheRightEdgeIsPulledBackIn() {
        // The "now" line at the very end of the day, or a minimum-width block at 23:59.
        assertEquals(98f, ChartPlacement.keepInside(start = 100f, size = 2f, total = 100f), 0.001f)
        assertEquals(92f, ChartPlacement.keepInside(start = 99f, size = 8f, total = 100f), 0.001f)
    }

    @Test fun anItemPastTheLeftEdgeIsPushedRight() {
        assertEquals(0f, ChartPlacement.keepInside(start = -6f, size = 12f, total = 100f), 0.001f)
    }

    @Test fun anItemWiderThanTheSpaceStartsAtZero() {
        assertEquals(0f, ChartPlacement.keepInside(start = 30f, size = 150f, total = 100f), 0.001f)
    }

    // centredOn: a label centred on its tick, whatever its measured width.

    @Test fun aLabelIsCentredOnItsTick() {
        assertEquals(45f, ChartPlacement.centredOn(centre = 50f, size = 10f, total = 100f), 0.001f)
        // A wider label (bigger font on another phone) stays centred.
        assertEquals(40f, ChartPlacement.centredOn(centre = 50f, size = 20f, total = 100f), 0.001f)
    }

    @Test fun theFirstAndLastLabelsStayInsideTheBar() {
        // Was: "6" drawn 6 dp left of the bar; "24" would run past the right edge.
        assertEquals(0f, ChartPlacement.centredOn(centre = 0f, size = 14f, total = 100f), 0.001f)
        assertEquals(86f, ChartPlacement.centredOn(centre = 100f, size = 14f, total = 100f), 0.001f)
    }
}
