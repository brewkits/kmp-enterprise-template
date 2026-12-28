package com.kmp.base.feature.wallet.data

/** [WalletCache] for tests: keeps the snapshot in memory. */
class InMemoryWalletCache(
    var snapshot: WalletSnapshot? = null,
) : WalletCache {
    override suspend fun load(): WalletSnapshot? = snapshot

    override suspend fun save(snapshot: WalletSnapshot) {
        this.snapshot = snapshot
    }
}
