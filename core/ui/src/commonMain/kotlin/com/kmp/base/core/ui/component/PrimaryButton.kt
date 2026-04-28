package com.kmp.base.core.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import com.kmp.base.core.ui.theme.AppTheme
import com.kmp.base.core.ui.theme.onDarkColor
import kotlin.time.TimeSource
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun PrimaryButton(
    title: String,
    onClicked: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    throttleTimeMs: Long = 500L,
    radius: Dp = 8.dp,
    backgroundColor: Color? = null,
    disabledBackgroundColor: Color? = null,
    textStyle: TextStyle? = null,
    width: Modifier = Modifier.fillMaxWidth(),
    height: Dp = 40.dp,
) {
    val finalBackgroundColor = backgroundColor ?: AppTheme.colors.buttonPrimary
    val finalDisabledBackgroundColor = disabledBackgroundColor ?: AppTheme.colors.backgroundDisabled
    val finalTextStyle = textStyle ?: AppTheme.typography.button.onDarkColor

    val lastClickTime = remember { mutableStateOf<kotlin.time.TimeMark?>(null) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) 0.98f else 1f)

    val gradientBrush = if (enabled && !isLoading) {
        Brush.linearGradient(
            colors = listOf(
                finalBackgroundColor,
                finalBackgroundColor.copy(alpha = 0.85f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                finalDisabledBackgroundColor,
                finalDisabledBackgroundColor
            )
        )
    }

    Button(
        onClick = {
            val now = TimeSource.Monotonic.markNow()
            val last = lastClickTime.value
            if (last == null || last.elapsedNow() >= throttleTimeMs.milliseconds) {
                lastClickTime.value = now
                onClicked()
            }
        },
        modifier = modifier
            .then(width)
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(gradientBrush, shape = RoundedCornerShape(radius))
            .semantics {
                role = Role.Button
                contentDescription = title
                stateDescription = when {
                    isLoading -> "Loading"
                    !enabled -> "Disabled"
                    else -> ""
                }
            },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(radius),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = finalTextStyle.color,
            disabledContentColor = finalTextStyle.color.copy(alpha = 0.5f)
        ),
        enabled = enabled && !isLoading
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = finalTextStyle.color,
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = title,
                style = finalTextStyle
            )
        }
    }
}
