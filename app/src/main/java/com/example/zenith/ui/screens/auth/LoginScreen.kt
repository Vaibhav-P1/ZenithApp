package com.example.zenith.ui.screens.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.R
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.AuthViewModel

// ─────────────────────────────────────────────────────────────────────────────
// LoginScreen — shown while signed out.
//
// Static amber glow with two hairline rings behind the wordmark (quiet focus),
// one primary Google button at the bottom.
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
            .background(ZenithBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        LoginBackdrop(Modifier.align(Alignment.Center))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = ZenithSpacing.gutter)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_zenith_logo_white),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.width(250.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.login_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = ZenithSilver
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = ZenithSpacing.gutter, vertical = 40.dp)
        ) {
            error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZenithRose,
                    textAlign = TextAlign.Center
                )
            }

            if (isLoading) {
                Box(Modifier.height(56.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = ZenithPlatinum,
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 1.5.dp
                    )
                }
            } else {
                GoogleSignInButton(onClick = { authViewModel.signInWithGoogle(context) })
            }

            Text(
                text = stringResource(R.string.login_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = ZenithMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 290.dp)
            )
        }
    }
}

// Soft amber glow and two hairline rings; decorative only.
@Composable
private fun LoginBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(420.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to ZenithAmber.copy(alpha = 0.13f),
                0.38f to ZenithAmber.copy(alpha = 0.04f),
                0.68f to Color.Transparent,
                center = c,
                radius = size.minDimension / 2f
            ),
            radius = size.minDimension / 2f,
            center = c
        )
        drawCircle(Color.White.copy(alpha = 0.06f), radius = 150.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.09f), radius = 110.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
    }
}

// ── Google Sign-In button ─────────────────────────────────────────────────────

@Composable
private fun GoogleSignInButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(50.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(ZenithPlatinum)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Image(
            painter = painterResource(R.drawable.ic_google_g),
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = stringResource(R.string.login_continue_google),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = ZenithBlack
        )
    }
}
