package com.example.zenith.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.zenith.ui.theme.ZenithBorderMid
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithSpacing
import com.example.zenith.ui.theme.ZenithSurface

// The one bottom-sheet frame: drag handle, title, then your content. Used by the note sheet
// and the add-subject sheet so every sheet looks and spaces the same.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenithSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ZenithSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = ZenithSpacing.md, bottom = ZenithSpacing.sm)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ZenithBorderMid)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ZenithSpacing.xl)
                .padding(bottom = ZenithSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(ZenithSpacing.lg)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = ZenithPlatinum
            )
            content()
        }
    }
}
