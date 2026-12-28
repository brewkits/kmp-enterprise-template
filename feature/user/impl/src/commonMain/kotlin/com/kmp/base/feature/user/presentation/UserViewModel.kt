package com.kmp.base.feature.user.presentation

import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.common.mvi.UiAction
import com.kmp.base.core.common.permission.PermissionManager
import com.kmp.base.core.logger.AppLogger

data class UserState(
    val avatarUrl: String? = null,
    val username: String = "John Doe",
    val isUploading: Boolean = false
)

sealed class UserSideEffect {
    data object OpenCamera : UserSideEffect()

    data class NotifyError(
        val message: String
    ) : UserSideEffect()
}

class UserViewModel(
    val permissionManager: PermissionManager? = null
) : BaseMviViewModel<UserState, UserSideEffect>(UserState()) {
    fun onUploadAvatarClicked() =
        execute {
            if (permissionManager == null) {
                AppLogger.w(
                    "UserViewModel",
                    "PermissionManager is null — camera permission check skipped. " +
                        "Register it in your platform DI module."
                )
            }
            // Business logic after permission is granted (called from PermissionButton)
            reduce { copy(isUploading = true) }

            // Mock upload process
            postSideEffect(UserSideEffect.OpenCamera)

            reduce { copy(isUploading = false) }
        }

    fun handlePermissionDenied() =
        execute {
            dispatch(UiAction.ShowToast("Camera permission is required to change avatar"))
        }
}
