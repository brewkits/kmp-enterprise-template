package com.kmp.base.core.ui.util

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.please_input_valid_email
import com.kmp.base.core.ui.required_password
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ErrorTranslatorTest {
    @Test
    internal fun `ux - maps technical 401 error to required password string`() {
        val error = ApiError(code = "401")
        val result = ErrorTranslator.translate(error)
        assertEquals(Res.string.required_password, result)
    }

    @Test
    internal fun `ux - maps network error to generic email error string`() {
        val error = ApiError(code = "NETWORK_ERROR")
        val result = ErrorTranslator.translate(error)
        assertEquals(Res.string.please_input_valid_email, result)
    }
}
