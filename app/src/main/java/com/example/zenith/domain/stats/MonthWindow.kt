package com.example.zenith.domain.stats

import java.time.LocalDate
import java.time.YearMonth

/**
 * The month shown on the Analytics Month tab and how far the picker may move.
 * The current month ends today; a past month is the whole month. The picker never goes after the
 * current month or before the first month that has a session.
 */
data class MonthWindow(
    val month: YearMonth,
    val start: LocalDate,
    val end: LocalDate,
    val isCurrent: Boolean,
    val canGoBack: Boolean,
    val canGoForward: Boolean
) {
    /** Days counted for averages and "N of M": today's day of month, or the month's length. */
    val daysCounted: Int get() = end.dayOfMonth

    /** The month before this one, for the "vs last month" chip. */
    val previous: YearMonth get() = month.minusMonths(1)

    companion object {
        fun of(month: YearMonth, today: LocalDate, earliest: YearMonth?): MonthWindow {
            val current = YearMonth.from(today)
            // A first month after today (a clock that jumped back) still leaves the current month reachable.
            val first = earliest?.takeIf { it <= current } ?: current
            val shown = month.coerceIn(first, current)
            val isCurrent = shown == current
            return MonthWindow(
                month = shown,
                start = shown.atDay(1),
                end = if (isCurrent) today else shown.atEndOfMonth(),
                isCurrent = isCurrent,
                canGoBack = shown > first,
                canGoForward = shown < current
            )
        }

        /** The month of the oldest ISO "yyyy-MM-dd" date, or null when there are none. */
        fun earliestOf(dates: List<String>): YearMonth? =
            dates.minOrNull()?.let { YearMonth.parse(it.take(7)) }
    }
}
