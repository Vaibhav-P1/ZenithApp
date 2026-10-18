package com.example.zenith.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithSurfaceVar
import com.example.zenith.ui.theme.ZenithTimerFontFamily

/**
 * The profile avatar: initials in the logo typeface inside a ring that fills as the next level
 * gets closer, with the level number on a small badge.
 */
@Composable
fun MonogramAvatar(
    letters: String,
    level: Int,
    progress: Float,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp
) {
    Box(modifier = modifier.size(size).semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            val stroke = 3.dp.toPx()
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(Color(0x1AFFFFFF), 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
            if (progress > 0f) {
                drawArc(ZenithPlatinum, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(7.dp)
                .fillMaxSize()
                .clip(CircleShape)
                .background(ZenithSurfaceVar)
                .clearAndSetSemantics {}
        ) {
            Text(
                text = letters,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = ZenithTimerFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = if (letters.codePointCount(0, letters.length) > 1) 24.sp else 30.sp,
                    letterSpacing = 2.sp
                ),
                color = ZenithPlatinum,
                modifier = Modifier.padding(start = 2.dp)   // balances the trailing letter-spacing
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(ZenithPlatinum)
                .border(3.dp, ZenithBlack, CircleShape)
                .clearAndSetSemantics {}
        ) {
            Text(
                text = level.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, letterSpacing = 0.sp),
                color = ZenithBlack
            )
        }
    }
}
