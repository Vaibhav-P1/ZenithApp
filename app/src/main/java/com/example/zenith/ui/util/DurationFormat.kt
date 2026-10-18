package com.example.zenith.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.zenith.R

/** "1h 05m", "42m" or "0m": the one duration style used on stat cards and charts. */
@Composable
fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return if (h > 0) stringResource(R.string.history_duration_hm, h, m) else stringResource(R.string.history_duration_m, m)
}
