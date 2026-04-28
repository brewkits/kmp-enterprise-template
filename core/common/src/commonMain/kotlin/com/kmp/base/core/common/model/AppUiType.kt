package com.kmp.base.core.common.model

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.Serializable

@Serializable
enum class AppUiType {
    KMP_COMPOSE,
    NATIVE
}

val LocalAppUiType = staticCompositionLocalOf { AppUiType.KMP_COMPOSE }
