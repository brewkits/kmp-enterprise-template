package com.kmp.base.feature.wallet.api

import androidx.compose.runtime.Composable
import kotlinx.serialization.Serializable

/** The super-app's home: balances, recent activity and sending money. */
public interface WalletFeatureApi {
    /** The Wallet tab. */
    @Composable
    public fun WalletScreen()

    /** The full, paged transaction history ([WalletActivityRoute]). */
    @Composable
    public fun ActivityScreen()
}

/** The transaction history, opened from the Wallet tab; the host registers it in its graph. */
@Serializable
public data object WalletActivityRoute
