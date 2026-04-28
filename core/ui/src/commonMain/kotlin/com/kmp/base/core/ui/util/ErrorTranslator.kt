package com.kmp.base.core.ui.util

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.*
import org.jetbrains.compose.resources.StringResource

/**
 * Translates technical API errors into user-friendly localized messages.
 */
object ErrorTranslator {
    fun translate(error: ApiError): StringResource {
        return when (error.code) {
            "401" -> Res.string.required_password
            "403" -> Res.string.required_password
            "NETWORK_ERROR" -> Res.string.please_input_valid_email
            else -> Res.string.please_input_valid_email
        }
    }
}
