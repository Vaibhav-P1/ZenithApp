package com.example.zenith.ui.screens.splash

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.zenith.R
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithPlatinum
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onSplashComplete: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }

    val alpha by animateFloatAsState(
        targetValue   = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 800, easing = EaseInOutSine),
        label         = "splashAlpha"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(1800)
        onSplashComplete()
    }

    Box(
        modifier         = Modifier
            .fillMaxSize()
            .background(ZenithBlack),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            painter            = painterResource(id = R.drawable.zenith_splash),
            contentDescription = "Zenith",
            colorFilter        = ColorFilter.tint(ZenithPlatinum),
            modifier           = Modifier
                .width(200.dp)
                .alpha(alpha)
        )
    }
}