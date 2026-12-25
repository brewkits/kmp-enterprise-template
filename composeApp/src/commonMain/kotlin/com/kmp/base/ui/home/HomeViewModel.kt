package com.kmp.base.ui.home

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.ui.model.HomeTab

import kotlinx.serialization.Serializable

import com.kmp.base.core.common.model.AppUiType

@Immutable
@Serializable
data class HomeState(
    val selectedTab: HomeTab = HomeTab.WALLET,
    val uiType: AppUiType = AppUiType.KMP_COMPOSE,
    val unreadMessagesCount: Int = 0,
    val userId: String? = null
)

sealed class HomeSideEffect

class HomeViewModel(
    private val sessionManager: SessionManager,
) : BaseMviViewModel<HomeState, HomeSideEffect>(HomeState()) {
    /** Reads the authenticated user ID from session — called once when HomePage enters composition. */
    fun initFromSession() =
        execute {
            if (state.userId != null) return@execute
            reduce { copy(userId = sessionManager.userId) }
        }

    fun selectTab(tab: HomeTab) =
        execute {
            reduce { copy(selectedTab = tab) }
        }

    fun selectTabByName(name: String) =
        execute {
            val tab = when (name.lowercase()) {
                "wallet", "home" -> HomeTab.WALLET
                "market" -> HomeTab.MARKET
                "portfolio" -> HomeTab.PORTFOLIO
                "apps", "store" -> HomeTab.APPS
                "settings", "profile" -> HomeTab.SETTINGS
                else -> null
            }
            if (tab != null) {
                reduce { copy(selectedTab = tab) }
            }
        }

    fun toggleUiType(type: AppUiType) =
        execute {
            reduce { copy(uiType = type) }
        }
}
