package com.example.zenith.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/** Tablets, unfolded foldables and landscape phones: 840 dp or wider. They get a rail and two panes. */
const val EXPANDED_WIDTH_DP = 840

@Composable
fun isExpandedWidth(): Boolean = LocalConfiguration.current.screenWidthDp >= EXPANDED_WIDTH_DP
