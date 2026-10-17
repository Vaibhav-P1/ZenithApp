package com.example.zenith.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithBorderMid
import com.example.zenith.ui.theme.ZenithMuted
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithSilver
import com.example.zenith.ui.theme.ZenithSurface
import com.example.zenith.ui.theme.ZenithAmber

// A small sheet for writing a private, on-device note about a study session. Used right after a
// session is saved (skippable) and from History when editing a note.
@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ZenithSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.Light, color = ZenithPlatinum)

            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= limit) text = it },
                    placeholder = { Text(hint, color = ZenithMuted, fontSize = 15.sp) },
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
                    fontSize = 12.sp,
                    color = if (text.length >= limit) ZenithAmber else ZenithMuted,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 4.dp, end = 4.dp)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50.dp))
                        .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp))
                        .clickable { onDismiss() }
                        .padding(vertical = 14.dp)
                ) {
                    Text(dismissLabel, fontSize = 15.sp, color = ZenithSilver)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50.dp))
                        .background(ZenithPlatinum)
                        .clickable { onConfirm(text) }
                        .padding(vertical = 14.dp)
                ) {
                    Text(confirmLabel, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ZenithBlack)
                }
            }
        }
    }
}
