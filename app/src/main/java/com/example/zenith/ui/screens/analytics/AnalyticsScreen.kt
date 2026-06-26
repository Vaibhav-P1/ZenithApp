package com.example.zenith.ui.screens.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithMuted
import com.example.zenith.ui.theme.ZenithPlatinum

@Composable
fun AnalyticsScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text       = "Analytics",
                fontSize   = 24.sp,
                fontWeight = FontWeight.Light,
                color      = ZenithPlatinum
            )
            Text(
                text     = "Coming in Phase 3",
                fontSize = 13.sp,
                color    = ZenithMuted
            )
        }
    }
}