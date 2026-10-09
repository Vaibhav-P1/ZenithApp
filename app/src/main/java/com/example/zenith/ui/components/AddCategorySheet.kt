package com.example.zenith.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.data.repository.AddCategoryResult
import com.example.zenith.ui.theme.*
import kotlinx.coroutines.launch

// ─────────────────────────────────────────────────────────────────────────────
// AddCategorySheet — bottom sheet for creating a new category
//
// What you'll learn:
//   • ModalBottomSheet — Material 3 bottom sheet component
//   • FocusRequester — programmatically focus a TextField
//   • KeyboardOptions / KeyboardActions — configure keyboard behavior
//   • Character counter pattern — common UX for limited input fields
// ─────────────────────────────────────────────────────────────────────────────

private const val MAX_CATEGORY_LENGTH = 20

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCategorySheet(
    onDismiss: () -> Unit,
    onAdd: suspend (String) -> AddCategoryResult
) {
    var text          by remember { mutableStateOf("") }
    var errorMessage  by remember { mutableStateOf<String?>(null) }
    var isLoading     by remember { mutableStateOf(false) }

    val focusRequester       = remember { FocusRequester() }
    val keyboardController   = LocalSoftwareKeyboardController.current
    val scope                = rememberCoroutineScope()

    // Auto-focus the text field when sheet opens
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    ModalBottomSheet(
        onDismissRequest  = onDismiss,
        containerColor    = ZenithSurface,
        dragHandle = {
            // Custom drag handle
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // ── Header ────────────────────────────────────────────────────
            Text(
                text       = "New category",
                fontSize   = 18.sp,
                fontWeight = FontWeight.Light,
                color      = ZenithPlatinum
            )

            // ── Text field ────────────────────────────────────────────────
            Column {
                OutlinedTextField(
                    value         = text,
                    onValueChange = { input ->
                        // Allow typing but cap visually
                        if (input.length <= MAX_CATEGORY_LENGTH) {
                            text = input
                            errorMessage = null     // clear error on type
                        }
                    },
                    placeholder = {
                        Text(
                            text  = "e.g. Machine Learning",
                            color = ZenithMuted,
                            fontSize = 15.sp
                        )
                    },
                    singleLine    = true,
                    modifier      = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction      = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor   = ZenithPlatinum.copy(alpha = 0.5f),
                        unfocusedBorderColor = ZenithBorderMid,
                        focusedTextColor     = ZenithPlatinum,
                        unfocusedTextColor   = ZenithPlatinum,
                        cursorColor          = ZenithPlatinum,
                        errorBorderColor     = ZenithRose
                    ),
                    isError = errorMessage != null,
                    shape   = RoundedCornerShape(12.dp)
                )

                // ── Character counter + error ─────────────────────────────
                Row(
                    modifier              = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Error message
                    Text(
                        text     = errorMessage ?: "",
                        fontSize = 12.sp,
                        color    = ZenithRose
                    )
                    // Character counter
                    Text(
                        text     = "${text.length}/$MAX_CATEGORY_LENGTH",
                        fontSize = 12.sp,
                        color    = if (text.length >= MAX_CATEGORY_LENGTH)
                            ZenithAmber else ZenithMuted
                    )
                }
            }

            // ── Buttons ───────────────────────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Cancel
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50.dp))
                        .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp))
                        .clickableSafe { onDismiss() }
                        .padding(vertical = 14.dp)
                ) {
                    Text(
                        text      = "Cancel",
                        fontSize  = 15.sp,
                        color     = ZenithSilver,
                        fontWeight = FontWeight.Normal
                    )
                }

                // Add button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50.dp))
                        .background(
                            if (text.trim().isEmpty() || isLoading)
                                ZenithPlatinum.copy(alpha = 0.3f)
                            else ZenithPlatinum
                        )
                        .clickableSafe(
                            enabled = text.trim().isNotEmpty() && !isLoading
                        ) {
                            isLoading = true
                            scope.launch {
                                val result = onAdd(text.trim())
                                when (result) {
                                    is AddCategoryResult.Success -> {
                                        keyboardController?.hide()
                                        onDismiss()
                                    }
                                    is AddCategoryResult.Duplicate ->
                                        errorMessage = "Already exists"
                                    is AddCategoryResult.TooLong ->
                                        errorMessage = "Max 20 characters"
                                    is AddCategoryResult.EmptyName ->
                                        errorMessage = "Name can't be empty"
                                    is AddCategoryResult.NotSignedIn ->
                                        errorMessage = "Sign in to add a category"
                                }
                                isLoading = false
                            }
                        }
                        .padding(vertical = 14.dp)
                ) {
                    Text(
                        text      = if (isLoading) "Adding..." else "Add",
                        fontSize  = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color     = if (text.trim().isEmpty() || isLoading)
                            ZenithBlack.copy(alpha = 0.4f)
                        else ZenithBlack
                    )
                }
            }
        }
    }
}

// ── Helper — clickable with enabled state ─────────────────────────────────────
private fun Modifier.clickableSafe(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = this.then(
    if (enabled) {
        Modifier.clickable { onClick() }
    } else {
        Modifier
    }
)