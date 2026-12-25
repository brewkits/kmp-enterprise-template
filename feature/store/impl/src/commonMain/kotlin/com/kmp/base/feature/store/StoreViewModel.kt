package com.kmp.base.feature.store

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.api.MiniAppSecurityException
import com.kmp.base.core.miniapp.runtime.MiniAppManager
import com.kmp.base.core.miniapp.runtime.security.MiniAppSignatureVerifier

/** One installed mini-app. [verified] is the verifier's own answer for this manifest. */
@Immutable
data class StoreEntry(
    val manifest: MiniAppManifest,
    val verified: Boolean,
)

@Immutable
data class StoreState(
    val loading: Boolean = true,
    val entries: List<StoreEntry> = emptyList(),
    /** Id of the app being opened. */
    val opening: String? = null,
    /** Id of the last app the host refused to open. */
    val refused: String? = null,
)

sealed interface StoreSideEffect

/**
 * Lists what the [MiniAppRegistry] holds and opens apps through [MiniAppManager.launchApp], so
 * every launch runs the same signature check as a deep link does. The badge shown beside each
 * app is [MiniAppSignatureVerifier.verify] on its manifest, not a flag of the listing.
 */
class StoreViewModel(
    private val registry: MiniAppRegistry,
    private val verifier: MiniAppSignatureVerifier,
    private val manager: MiniAppManager,
) : BaseMviViewModel<StoreState, StoreSideEffect>(initialState = StoreState()) {
    init {
        launchEffect {
            val entries = registry
                .getAllApps()
                .map { StoreEntry(it.manifest, verifier.verify(it.manifest)) }
                .sortedBy { it.manifest.name }
            execute { reduce { copy(loading = false, entries = entries) } }
        }
    }

    fun open(id: String) =
        execute {
            if (state.opening != null) return@execute
            reduce { copy(opening = id, refused = null) }
            // Any other failure (an app whose onCreate throws, say) must still clear `opening`,
            // or every Open button stays disabled until the view model is recreated.
            launchEffect(onFailure = { reduce { copy(opening = null) } }) {
                val refused = try {
                    manager.launchApp(id)
                    false
                } catch (e: MiniAppSecurityException) {
                    // MiniAppManager has already reported it to the user.
                    AppLogger.w("MiniAppStore", "Refused to open $id: ${e.message}")
                    true
                }
                execute { reduce { copy(opening = null, refused = id.takeIf { refused }) } }
            }
        }
}
