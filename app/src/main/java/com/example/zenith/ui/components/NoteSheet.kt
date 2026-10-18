package com.example.zenith.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.ui.theme.ZenithAmber
import com.example.zenith.ui.theme.ZenithBorderMid
import com.example.zenith.ui.theme.ZenithMuted
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithSpacing

// A small sheet for writing a private, on-device note about a study session. Used right after a
// session is saved (skippable) and from History when editing a note.
@Composable
fun NoteSheet(
    title: String,
    hint: String,
    confirmLabel: String,
    dismissLabel: String,
    initialText: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    val limit = StudyRepository.MAX_NOTE_LENGTH

    ZenithSheet(title = title, onDismiss = onDismiss) {
        Column {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= limit) text = it },
                placeholder = { Text(hint, color = ZenithMuted, style = MaterialTheme.typography.bodyLarge) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZenithPlatinum.copy(alpha = 0.5f),
                    unfocusedBorderColor = ZenithBorderMid,
                    focusedTextColor = ZenithPlatinum,
                    unfocusedTextColor = ZenithPlatinum,
                    cursorColor = ZenithPlatinum
                ),
                shape = RoundedCornerShape(12.dp)
            )
            Text(
                text = "${text.length}/$limit",
                style = MaterialTheme.typography.labelSmall,
                color = if (text.length >= limit) ZenithAmber else ZenithMuted,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = ZenithSpacing.xs, end = ZenithSpacing.xs)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ZenithSpacing.md)) {
            ZenithButton(
                text = dismissLabel,
                onClick = onDismiss,
                style = ZenithButtonStyle.Secondary,
                modifier = Modifier.weight(1f)
            )
            ZenithButton(
                text = confirmLabel,
                onClick = { onConfirm(text) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
