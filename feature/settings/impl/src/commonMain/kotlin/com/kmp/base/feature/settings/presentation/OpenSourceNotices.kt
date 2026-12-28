package com.kmp.base.feature.settings.presentation

/**
 * Notices that must ship with the binary. SQLCipher's BSD license requires its copyright notice
 * to be reproduced "in the documentation and/or other materials provided with the distribution";
 * this text is that material on both platforms (iOS bundles SQLCipher in :core:database, Android
 * uses net.zetetic:sqlcipher-android).
 *
 * Keep the license text verbatim. When SQLCipher is updated, compare against
 * core/database/src/nativeInterop/sqlcipher/LICENSE.md.
 */
internal object OpenSourceNotices {
    val text: String =
        """
        SQLCipher
        Used to encrypt the local database (iOS: bundled; Android: sqlcipher-android).

        Copyright (c) 2025, ZETETIC LLC
        All rights reserved.

        Redistribution and use in source and binary forms, with or without
        modification, are permitted provided that the following conditions are met:
            * Redistributions of source code must retain the above copyright
              notice, this list of conditions and the following disclaimer.
            * Redistributions in binary form must reproduce the above copyright
              notice, this list of conditions and the following disclaimer in the
              documentation and/or other materials provided with the distribution.
            * Neither the name of the ZETETIC LLC nor the
              names of its contributors may be used to endorse or promote products
              derived from this software without specific prior written permission.

        THIS SOFTWARE IS PROVIDED BY ZETETIC LLC ''AS IS'' AND ANY
        EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
        WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
        DISCLAIMED. IN NO EVENT SHALL ZETETIC LLC BE LIABLE FOR ANY
        DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
        (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
        LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
        ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
        (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
        SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.

        SQLite
        The SQLite source code is in the public domain (https://sqlite.org/copyright.html).

        AndroidX SQLite driver (adapted for the iOS SQLCipher driver)
        Copyright The Android Open Source Project.
        Licensed under the Apache License, Version 2.0
        (https://www.apache.org/licenses/LICENSE-2.0).
        """.trimIndent()
}
