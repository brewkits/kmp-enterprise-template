package com.kmp.base.core.storage

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.providers.cryptokit.CryptoKit

internal actual fun aesGcmProvider(): CryptographyProvider = CryptographyProvider.CryptoKit
