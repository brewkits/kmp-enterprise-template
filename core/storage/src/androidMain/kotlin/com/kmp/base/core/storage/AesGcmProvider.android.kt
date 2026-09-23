package com.kmp.base.core.storage

import dev.whyoleg.cryptography.CryptographyProvider

internal actual fun aesGcmProvider(): CryptographyProvider = CryptographyProvider.Default
