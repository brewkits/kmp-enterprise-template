package com.kmp.base.core.ui.i18n

import com.kmp.base.core.ui.msg_access_denied
import com.kmp.base.core.ui.msg_server_error
import com.kmp.base.core.ui.msg_not_found
import com.kmp.base.core.ui.msg_invalid_request
import com.kmp.base.core.ui.msg_timeout
import androidx.compose.runtime.Composable
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.error_account_delete_failed
import com.kmp.base.core.ui.error_account_not_empty
import com.kmp.base.core.ui.error_pending_transfers_lost
import com.kmp.base.core.ui.login_biometric_success
import com.kmp.base.core.ui.login_rate_limit
import com.kmp.base.core.ui.msg_generic_error
import com.kmp.base.core.ui.msg_insufficient_balance
import com.kmp.base.core.ui.msg_invalid_email
import com.kmp.base.core.ui.msg_invalid_otp
import com.kmp.base.core.ui.msg_miniapp_blocked
import com.kmp.base.core.ui.msg_network_failed
import com.kmp.base.core.ui.msg_required_password
import com.kmp.base.core.ui.msg_session_expired
import com.kmp.base.core.ui.msg_update_required
import com.kmp.base.core.ui.msg_verification_required
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private val messageResources: Map<String, StringResource> = mapOf(
    "validation.email.invalid" to Res.string.msg_invalid_email,
    "validation.password.required" to Res.string.msg_required_password,
    "otp.code.invalid" to Res.string.msg_invalid_otp,
    "login.biometric_success" to Res.string.login_biometric_success,
    "error.network_failed" to Res.string.msg_network_failed,
    "network_error" to Res.string.msg_network_failed,
    "error.insufficient_balance" to Res.string.msg_insufficient_balance,
    "error.verification_required" to Res.string.msg_verification_required,
    "error.update_required" to Res.string.msg_update_required,
    "error_miniapp_security_verification_failed" to Res.string.msg_miniapp_blocked,
    "error_session_expired" to Res.string.msg_session_expired,
    "error_pending_transfers_lost" to Res.string.error_pending_transfers_lost,
    "error_account_not_empty" to Res.string.error_account_not_empty,
    "error_account_delete_failed" to Res.string.error_account_delete_failed,
    "error_unknown" to Res.string.msg_generic_error,
    "error_generic" to Res.string.msg_generic_error,
    "error_critical_crash" to Res.string.msg_generic_error,
    "error_network" to Res.string.msg_network_failed,
    "error_network_offline" to Res.string.msg_network_failed,
    "error_access_denied" to Res.string.msg_access_denied,
    "error_server" to Res.string.msg_server_error,
    "error_service_unavailable" to Res.string.msg_server_error,
    "error_not_found" to Res.string.msg_not_found,
    "error_validation" to Res.string.msg_invalid_request,
    "error_timeout" to Res.string.msg_timeout,
    "login.rate_limit" to Res.string.login_rate_limit,
)

/** "error.foo" / "error_foo" style identifiers, as opposed to a sentence sent by the server. */
private val messageKeyPattern = Regex("^[a-z0-9]+([._][a-z0-9]+)+$")

private fun resourceFor(key: String?): StringResource? =
    when {
        key.isNullOrBlank() -> Res.string.msg_generic_error
        else -> messageResources[key] ?: Res.string.msg_generic_error.takeIf { messageKeyPattern.matches(key) }
    }

/** The user-facing text for a message key. Text that is not a key is returned unchanged. */
@Composable
fun localizedMessage(key: String?): String {
    val resource = resourceFor(key) ?: return key.orEmpty()
    return stringResource(resource)
}

/** Same as [localizedMessage], for use inside effect handlers. */
@Suppress("SpreadOperator")
suspend fun resolveMessage(
    key: String?,
    args: List<String> = emptyList()
): String {
    val resource = resourceFor(key) ?: return key.orEmpty()
    return if (args.isEmpty()) getString(resource) else getString(resource, *args.toTypedArray())
}
