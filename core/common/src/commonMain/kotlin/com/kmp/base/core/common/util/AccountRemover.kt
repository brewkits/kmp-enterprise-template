package com.kmp.base.core.common.util

enum class AccountRemoval {
    /** The server deleted the account; this device has been wiped and signed out. */
    DELETED,

    /** The user did not pass the identity check: nothing was asked of the server. */
    DECLINED,

    /** The server refused because the account still holds money or has transfers in progress. */
    NOT_EMPTY,

    /** Not confirmed by the server: nothing on this device was touched. */
    FAILED,
}

/** Permanently deletes the signed-in user's account, as both app stores require an app to offer. */
fun interface AccountRemover {
    suspend fun deleteAccount(): AccountRemoval
}
