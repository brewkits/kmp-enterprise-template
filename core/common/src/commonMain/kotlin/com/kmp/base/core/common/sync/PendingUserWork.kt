package com.kmp.base.core.common.sync

/** Something the user did that has not reached the server yet and is lost if they sign out. */
fun interface PendingUserWork {
    suspend fun count(): Int
}
