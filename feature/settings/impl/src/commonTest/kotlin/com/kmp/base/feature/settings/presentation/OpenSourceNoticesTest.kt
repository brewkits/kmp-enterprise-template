package com.kmp.base.feature.settings.presentation

import kotlin.test.Test
import kotlin.test.assertTrue

/** The SQLCipher BSD license is a release condition: its notice must ship in the app. */
class OpenSourceNoticesTest {
    @Test
    fun sqlcipherNoticeIsShippedVerbatim() {
        listOf(
            "Copyright (c) 2025, ZETETIC LLC",
            "Redistributions in binary form must reproduce the above copyright",
            "THIS SOFTWARE IS PROVIDED BY ZETETIC LLC ''AS IS'' AND ANY"
        ).forEach { clause ->
            assertTrue(clause in OpenSourceNotices.text, "missing license clause: $clause")
        }
    }
}
