package com.kmp.base.ui.base

sealed class NavigationEvent {
    object NavigateToLogin : NavigationEvent()

    data class NavigateToDeepLink(
        val deepLink: String
    ) : NavigationEvent()

    data class OpenWebUrl(
        val url: String
    ) : NavigationEvent()
}
