package com.kmp.base.core.ui.component

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.theme.placeHolder
import com.kmp.base.core.ui.theme.severityNegativeColor

// Corrected import path based on build.gradle.kts configuration
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.hide_password
import com.kmp.base.core.ui.show_password

@Composable
fun TextFormField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    placeholder: String? = null,
    errorText: String? = null,
    isPassword: Boolean = false,
    passwordShowLabel: String? = null,
    passwordHideLabel: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    contentPadding: PaddingValues? = null,
) {
    val finalContentPadding = contentPadding ?: OutlinedTextFieldDefaults.contentPadding(
        start = 12.dp,
        end = 12.dp,
        top = 10.dp,
        bottom = 10.dp
    )
    val resolvedShowLabel = if (isPassword) passwordShowLabel ?: stringResource(Res.string.show_password) else ""
    val resolvedHideLabel = if (isPassword) passwordHideLabel ?: stringResource(Res.string.hide_password) else ""

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                if (errorText != null) {
                    error(errorText)
                }
            }
    ) {
        TextFormFieldTitle(title)

        TextFormFieldInput(
            value = value,
            onValueChange = onValueChange,
            name = title ?: placeholder,
            placeholder = placeholder,
            errorText = errorText,
            isPassword = isPassword,
            passwordShowLabel = resolvedShowLabel,
            passwordHideLabel = resolvedHideLabel,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            contentPadding = finalContentPadding
        )

        TextFormFieldError(errorText)
    }
}

@Composable
private fun TextFormFieldTitle(title: String?) {
    title?.let {
        Text(
            text = it,
            style = AppTheme.typography.body.copy(color = AppTheme.colors.textSecondary),
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextFormFieldInput(
    value: String,
    onValueChange: (String) -> Unit,
    name: String?,
    placeholder: String?,
    errorText: String?,
    isPassword: Boolean,
    passwordShowLabel: String,
    passwordHideLabel: String,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    contentPadding: PaddingValues,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val visualTransformation = if (isPassword && !passwordVisible) {
        PasswordVisualTransformation()
    } else {
        VisualTransformation.None
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isError = !errorText.isNullOrEmpty()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> AppTheme.colors.utilityNegative
            isFocused -> AppTheme.colors.primary
            else -> AppTheme.colors.transparent
        }
    )

    val borderWidth by animateDpAsState(
        targetValue = if (isFocused || isError) 1.5.dp else 1.dp
    )

    val finalKeyboardOptions = if (isPassword && keyboardOptions.keyboardType == KeyboardType.Password) {
        keyboardOptions
    } else if (isPassword) {
        keyboardOptions.copy(keyboardType = KeyboardType.Password)
    } else {
        keyboardOptions
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .border(borderWidth, borderColor, RoundedCornerShape(12.dp)),
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        singleLine = true,
        textStyle = AppTheme.typography.subheadline.copy(color = AppTheme.colors.textPrimary),
        keyboardOptions = finalKeyboardOptions,
        keyboardActions = keyboardActions,
        cursorBrush = SolidColor(AppTheme.colors.textPrimary),
        decorationBox = { innerTextField ->
            TextFormFieldDecorationBox(
                value = value,
                innerTextField = { Named(name.takeIf { value.isNotEmpty() || it != placeholder }, innerTextField) },
                placeholder = placeholder,
                isError = isError,
                isPassword = isPassword,
                passwordVisible = passwordVisible,
                passwordShowLabel = passwordShowLabel,
                passwordHideLabel = passwordHideLabel,
                onPasswordToggle = { passwordVisible = !passwordVisible },
                visualTransformation = visualTransformation,
                interactionSource = interactionSource,
                contentPadding = contentPadding
            )
        }
    )
}

/**
 * Keeps the field's [name] for screen readers. The placeholder names an empty field, but it goes
 * away with the first letter typed, and then only the value would be read. The name sits on a
 * child, as
 * Material's own label does: on the field itself it would replace the value.
 */
@Composable
private fun Named(
    name: String?,
    field: @Composable () -> Unit,
) {
    val semantics = if (name == null) Modifier else Modifier.semantics { contentDescription = name }
    Box(semantics, propagateMinConstraints = true) { field() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextFormFieldDecorationBox(
    value: String,
    innerTextField: @Composable () -> Unit,
    placeholder: String?,
    isError: Boolean,
    isPassword: Boolean,
    passwordVisible: Boolean,
    passwordShowLabel: String,
    passwordHideLabel: String,
    onPasswordToggle: () -> Unit,
    visualTransformation: VisualTransformation,
    interactionSource: MutableInteractionSource,
    contentPadding: PaddingValues
) {
    val colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = AppTheme.colors.surfaceSubBackground,
        focusedBorderColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        unfocusedContainerColor = AppTheme.colors.surfaceSubBackground,
        errorBorderColor = Color.Transparent,
        errorContainerColor = AppTheme.colors.surfaceSubBackground,
        cursorColor = AppTheme.colors.textPrimary,
    )

    OutlinedTextFieldDefaults.DecorationBox(
        value = value,
        innerTextField = innerTextField,
        enabled = true,
        singleLine = true,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        isError = isError,
        placeholder = placeholder?.let {
            {
                Text(text = it, style = AppTheme.typography.subheadline.placeHolder)
            }
        },
        trailingIcon = {
            if (isPassword) {
                PasswordToggleIcon(
                    isVisible = passwordVisible,
                    onToggle = onPasswordToggle,
                    showLabel = passwordShowLabel,
                    hideLabel = passwordHideLabel,
                )
            }
        },
        colors = colors,
        contentPadding = contentPadding,
        container = {
            OutlinedTextFieldDefaults.Container(
                enabled = true,
                isError = isError,
                interactionSource = interactionSource,
                colors = colors,
                shape = RoundedCornerShape(12.dp),
            )
        }
    )
}

@Composable
private fun PasswordToggleIcon(
    isVisible: Boolean,
    onToggle: () -> Unit,
    showLabel: String,
    hideLabel: String,
) {
    val image = if (isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
    val contentDescription = if (isVisible) hideLabel else showLabel
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = image,
            contentDescription = contentDescription,
            tint = AppTheme.colors.primary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun TextFormFieldError(errorText: String?) {
    AnimatedVisibility(
        visible = !errorText.isNullOrEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Row(
            modifier = Modifier
                .padding(top = 8.dp)
                .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = AppTheme.colors.utilityNegative,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = errorText ?: "",
                style = AppTheme.typography.small.severityNegativeColor
            )
        }
    }
}
