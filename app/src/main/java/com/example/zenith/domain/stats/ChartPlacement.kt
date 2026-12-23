package com.example.zenith.domain.stats

/**
 * Placement rules for things drawn on the Analytics charts, in pixels. Labels are measured, not
 * guessed, so a bigger font or display size on another phone cannot push them out of the chart.
 */
object ChartPlacement {

    /** Start of an item of [size] that wants to start at [start], kept within 0..[total]. */
    fun keepInside(start: Float, size: Float, total: Float): Float =
        if (size >= total) 0f else start.coerceIn(0f, total - size)

    /** Start of an item of [size] centred on [centre], kept within 0..[total]. */
    fun centredOn(centre: Float, size: Float, total: Float): Float =
        keepInside(centre - size / 2f, size, total)
}

/**
 * Vertical scale of a bar chart [height] px tall whose top [labelHeight] + [labelGap] px are kept
 * free for the goal label, so the label stays inside the chart even when the goal is the tallest
 * value on it.
 */
class ChartScale(val height: Float, private val labelHeight: Float, private val labelGap: Float) {
    private val plotTop = labelHeight + labelGap

    /** Height available to the bars. */
    val plotHeight: Float = (height - plotTop).coerceAtLeast(0f)

    /** Y of a value that is [fraction] (0..1) of the chart's maximum; 0 is the bottom edge. */
    fun yFor(fraction: Float): Float = height - plotHeight * fraction.coerceIn(0f, 1f)

    /** Top of the goal label, sitting just above a line at [lineY]. */
    fun labelTopAbove(lineY: Float): Float = (lineY - labelGap - labelHeight).coerceAtLeast(0f)
}
