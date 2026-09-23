package com.kmp.base.core.common.mvi

import com.kmp.base.core.error.model.ApiError

/**
 * Common UI actions that can be triggered from any ViewModel.
 * Enhanced with Type-Safe Navigation.
 */
sealed class UiAction {
    data class ShowToast(
        val message: String
    ) : UiAction()

    data class ShowError(
        val error: ApiError
    ) : UiAction()

    // 🚩 BUG FIX: Navigator now supports Any (Type-Safe routes)
    data class Navigate(
        val route: Any
    ) : UiAction()

    data object NavigateBack : UiAction()

    data class ShowLoading(
        val show: Boolean
    ) : UiAction()

    data object HideKeyboard : UiAction()

    data object ClearFocus : UiAction()
}
