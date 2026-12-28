package com.kmp.base.core.ui.component

import com.kmp.base.core.ui.a11y_clear_search
import com.kmp.base.core.ui.search_hint
import com.kmp.base.core.ui.Res
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.delay

/**
 * Design-system search bar with built-in debounce.
 *
 * Emits [onQueryChange] after [debounceMs] of inactivity to avoid firing a search request
 * on every keystroke. Setting [debounceMs] = 0 disables debounce (useful in tests).
 *
 * @param query Controlled current query value.
 * @param onQueryChange Called with the new query after debounce. Pass `""` on clear.
 * @param placeholder Hint text shown when query is empty.
 * @param debounceMs How long to wait after the last keystroke before calling [onQueryChange].
 */
@Composable
fun AppSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(Res.string.search_hint),
    debounceMs: Long = 300L,
    onSearch: (() -> Unit)? = null,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    var rawText by remember(query) { mutableStateOf(query) }

    // Debounce: emit only after the user stops typing for [debounceMs]
    LaunchedEffect(rawText) {
        if (debounceMs > 0) delay(debounceMs)
        onQueryChange(rawText)
    }

    OutlinedTextField(
        value = rawText,
        onValueChange = { rawText = it },
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = placeholder },
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
        singleLine = true,
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (rawText.isNotEmpty()) {
                IconButton(onClick = {
                    rawText = ""
                    onQueryChange("")
                }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(Res.string.a11y_clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            keyboard?.hide()
            onSearch?.invoke()
        }),
        shape = MaterialTheme.shapes.extraLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
    )
}
