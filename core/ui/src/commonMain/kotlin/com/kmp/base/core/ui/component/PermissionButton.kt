package com.kmp.base.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.kmp.base.core.common.permission.AppPermission
import com.kmp.base.core.common.permission.PermissionManager
import com.kmp.base.core.common.permission.PermissionState
import kotlinx.coroutines.launch

/**
 * A "Magic" Button that handles permissions automatically before executing click logic.
 */
@Composable
fun PermissionButton(
    title: String,
    permission: AppPermission,
    permissionManager: PermissionManager?,
    onClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onPermissionDenied: ((PermissionState) -> Unit)? = null,
    isLoading: Boolean = false,
    enabled: Boolean = true
) {
    val scope = rememberCoroutineScope()

    PrimaryButton(
        title = title,
        modifier = modifier,
        isLoading = isLoading,
        enabled = enabled,
        onClicked = {
            if (permissionManager == null) {
                onClicked()
                return@PrimaryButton
            }

            scope.launch {
                val status = permissionManager.requestPermission(permission)
                when (status) {
                    PermissionState.GRANTED -> {
                        onClicked()
                    }

                    else -> {
                        // Provides a hook for UI to show "Go to Settings" dialog
                        onPermissionDenied?.invoke(status)
                    }
                }
            }
        }
    )
}
