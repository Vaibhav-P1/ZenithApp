package com.example.zenith.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.zenith.R
import com.example.zenith.data.repository.AddCategoryResult
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.ui.theme.ZenithAmber
import com.example.zenith.ui.theme.ZenithBorderMid
import com.example.zenith.ui.theme.ZenithMuted
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithRose
import com.example.zenith.ui.theme.ZenithSpacing
import kotlinx.coroutines.launch

// Bottom sheet for creating a new subject (category). Built on the shared ZenithSheet and
// ZenithButton so it matches every other sheet; all text comes from string resources.
@Composable
fun AddCategorySheet(
    onDismiss: () -> Unit,
    onAdd: suspend (String) -> AddCategoryResult
) {
    val maxLength = StudyRepository.MAX_CATEGORY_LENGTH
    val context = LocalContext.current

    var text         by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading    by remember { mutableStateOf(false) }

    val focusRequester     = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope              = rememberCoroutineScope()

    // Auto-focus the text field when the sheet opens
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val canAdd = text.trim().isNotEmpty() && !isLoading

    ZenithSheet(title = context.getString(R.string.category_sheet_title), onDismiss = onDismiss) {
        Column {
            OutlinedTextField(
                value = text,
                onValueChange = { input ->
                    if (input.length <= maxLength) {
                        text = input
                        errorMessage = null
                    }
                },
                placeholder = {
                    Text(
                        text = context.getString(R.string.category_sheet_hint),
                        color = ZenithMuted,
                        style = MaterialTheme.typography.bodyLarge
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZenithPlatinum.copy(alpha = 0.5f),
                    unfocusedBorderColor = ZenithBorderMid,
                    focusedTextColor = ZenithPlatinum,
                    unfocusedTextColor = ZenithPlatinum,
                    cursorColor = ZenithPlatinum,
                    errorBorderColor = ZenithRose
                ),
                isError = errorMessage != null,
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ZenithSpacing.xs, start = ZenithSpacing.xs, end = ZenithSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = ZenithRose
                )
                Text(
                    text = "${text.length}/$maxLength",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (text.length >= maxLength) ZenithAmber else ZenithMuted
                )
            }
        }

        // Deleting is a long press on Home, which nobody would guess; say it once here.
        Text(
            text = context.getString(R.string.category_delete_hint),
            style = MaterialTheme.typography.bodySmall,
            color = ZenithMuted
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ZenithSpacing.md)) {
            ZenithButton(
                text = context.getString(R.string.action_cancel),
                onClick = onDismiss,
                style = ZenithButtonStyle.Secondary,
                modifier = Modifier.weight(1f)
            )
            ZenithButton(
                text = context.getString(if (isLoading) R.string.category_adding else R.string.category_add),
                enabled = canAdd,
                modifier = Modifier.weight(1f),
                onClick = {
                    isLoading = true
                    scope.launch {
                        when (onAdd(text.trim())) {
                            is AddCategoryResult.Success -> {
                                keyboardController?.hide()
                                onDismiss()
                            }
                            is AddCategoryResult.Duplicate   -> errorMessage = context.getString(R.string.category_err_duplicate)
                            is AddCategoryResult.TooLong     -> errorMessage = context.getString(R.string.category_err_too_long, maxLength)
                            is AddCategoryResult.EmptyName   -> errorMessage = context.getString(R.string.category_err_empty)
                            is AddCategoryResult.NotSignedIn -> errorMessage = context.getString(R.string.category_err_signed_out)
                        }
                        isLoading = false
                    }
                }
            )
        }
    }
}
