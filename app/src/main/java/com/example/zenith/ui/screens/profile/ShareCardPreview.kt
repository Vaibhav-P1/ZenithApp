package com.example.zenith.ui.screens.profile

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// ─────────────────────────────────────────────────────────────────────────────
// ShareCardPreview — card preview + PNG export
//
// The correct pattern for rememberGraphicsLayer in Compose 1.7+:
//   1. rememberGraphicsLayer() — creates the layer
//   2. Modifier.drawWithContent { layer.record { drawContent() }; drawLayer(layer) }
//      applied directly to the composable you want to capture
//   3. graphicsLayer.toImageBitmap() in a coroutine to get the bitmap
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ShareCardPreview(
    totalSeconds: Int,
    todaySeconds: Int,
    currentStreak: Int
) {
    val context       = LocalContext.current
    val scope         = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()

    val totalHours   = totalSeconds / 3600
    val todayHours   = todaySeconds / 3600
    val todayMinutes = (todaySeconds % 3600) / 60
    val dateStr      = LocalDate.now()
        .format(DateTimeFormatter.ofPattern("dd MMM yyyy"))

    Column {

        // ── Card preview ──────────────────────────────────────────────────
        // drawWithContent modifier captures this composable into graphicsLayer
        // The layer.record block draws the content into the layer.
        // drawLayer(graphicsLayer) then draws it to screen as normal.
        ShareCard(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    // Record everything drawn by this composable into the layer
                    graphicsLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    // Draw the layer to screen so it's still visible
                    drawLayer(graphicsLayer)
                },
            dateStr       = dateStr,
            todayHours    = todayHours,
            todayMinutes  = todayMinutes,
            totalHours    = totalHours,
            currentStreak = currentStreak
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ── Export button ─────────────────────────────────────────────────
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50.dp))
                .background(ZenithPlatinum)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = null
                ) {
                    scope.launch {
                        // Capture layer → ImageBitmap → Android Bitmap
                        val bitmap = graphicsLayer
                            .toImageBitmap()
                            .asAndroidBitmap()

                        // Save to Pictures/Zenith in gallery
                        val uri = saveBitmapToGallery(context, bitmap)

                        // Open share sheet
                        uri?.let { shareImage(context, it) }
                    }
                }
                .padding(vertical = 14.dp)
        ) {
            Text(
                text          = "Share Progress",
                fontSize      = 15.sp,
                fontWeight    = FontWeight.Medium,
                color         = ZenithBlack,
                letterSpacing = 0.5.sp
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ShareCard — the actual visual card that gets exported
// modifier is passed in so the capture layer can be applied externally
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ShareCard(
    modifier: Modifier = Modifier,
    dateStr: String,
    todayHours: Int,
    todayMinutes: Int,
    totalHours: Int,
    currentStreak: Int
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF111113))
            .border(1.dp, ZenithBorderMid, RoundedCornerShape(20.dp))
            .padding(24.dp)
    ) {
        Column {

            // ── Header row ────────────────────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Text(
                    text          = "ZENITH",
                    fontSize      = 11.sp,
                    fontWeight    = FontWeight.Medium,
                    color         = ZenithPlatinum,
                    letterSpacing = 4.sp
                )
                Text(
                    text     = dateStr,
                    fontSize = 11.sp,
                    color    = ZenithMuted
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── Big time display ──────────────────────────────────────────
            Text(
                text          = "${todayHours}h ${todayMinutes}m",
                fontSize      = 48.sp,
                fontWeight    = FontWeight.Thin,
                color         = ZenithPlatinum,
                letterSpacing = 2.sp
            )
            Text(
                text     = "studied today",
                fontSize = 13.sp,
                color    = ZenithMuted
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ── Divider ───────────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ZenithBorderSubtle)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ── Bottom stats ──────────────────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CardStat(value = "${totalHours}h", label = "All time")
                CardStat(
                    value = "$currentStreak days",
                    label = "Streak",
                    color = ZenithAmber
                )
            }
        }
    }
}

@Composable
private fun CardStat(
    value: String,
    label: String,
    color: Color = ZenithPlatinum
) {
    Column {
        Text(
            text       = value,
            fontSize   = 20.sp,
            fontWeight = FontWeight.Light,
            color      = color
        )
        Text(
            text     = label,
            fontSize = 11.sp,
            color    = ZenithMuted
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// UTILITY FUNCTIONS
// ─────────────────────────────────────────────────────────────────────────────

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Uri? {
    val filename = "zenith_${System.currentTimeMillis()}.png"

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/Zenith"
            )
        }
        val uri = context.contentResolver
            .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)

        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
        }
        uri
    } else {
        null
    }
}

private fun shareImage(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "My study progress tracked with Zenith 📚")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Progress"))
}