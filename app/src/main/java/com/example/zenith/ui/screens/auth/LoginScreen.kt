package com.example.zenith.ui.screens.auth

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.ui.components.TimerAura
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.AuthViewModel

// ─────────────────────────────────────────────────────────────────────────────
// LoginScreen — first screen if user is not logged in
//
// Shows the Zenith aura animation to make a strong first impression,
// then a Google Sign-In button.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    isLoading: Boolean,
    error: String?
) {
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment   = Alignment.CenterHorizontally,
            verticalArrangement   = Arrangement.Center,
            modifier              = Modifier.padding(32.dp)
        ) {

            // ── Aura animation as logo ────────────────────────────────────
            Box(
                contentAlignment = Alignment.Center,
                modifier         = Modifier.size(200.dp)
            ) {
                TimerAura(
                    modifier   = Modifier.size(200.dp),
                    timerState = TimerState.RUNNING,    // always alive on login
                    size       = 200.dp
                )
                Text(
                    text          = "ZENITH",
                    fontSize      = 18.sp,
                    fontWeight    = FontWeight.Light,
                    color         = ZenithPlatinum,
                    letterSpacing = 8.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text          = "Study smarter.\nTrack everything.",
                fontSize      = 22.sp,
                fontWeight    = FontWeight.Light,
                color         = ZenithPlatinum,
                textAlign     = TextAlign.Center,
                lineHeight    = 32.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text      = "Your personal study analytics platform",
                fontSize  = 13.sp,
                color     = ZenithMuted,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(56.dp))

            // ── Google Sign-In button ─────────────────────────────────────
            if (isLoading) {
                CircularProgressIndicator(
                    color     = ZenithPlatinum,
                    modifier  = Modifier.size(32.dp),
                    strokeWidth = 1.5.dp
                )
            } else {
                GoogleSignInButton(
                    onClick = {
                        authViewModel.signInWithGoogle(context)
                    }
                )
            }

            // ── Error message ─────────────────────────────────────────────
            error?.let {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text      = it,
                    fontSize  = 12.sp,
                    color     = ZenithRose,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            Text(
                text      = "By continuing you agree to our Terms of Service",
                fontSize  = 11.sp,
                color     = ZenithMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ── Google Sign-In button ─────────────────────────────────────────────────────

@Composable
private fun GoogleSignInButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null
            ) { onClick() }
            .padding(vertical = 16.dp)
    ) {
        Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Google G — drawn as text since we can't use external images
            Text(
                text       = "G",
                fontSize   = 18.sp,
                fontWeight = FontWeight.Bold,
                color      = Color(0xFF4285F4)   // Google blue
            )
            Text(
                text       = "Continue with Google",
                fontSize   = 15.sp,
                fontWeight = FontWeight.Normal,
                color      = ZenithPlatinum
            )
        }
    }
}