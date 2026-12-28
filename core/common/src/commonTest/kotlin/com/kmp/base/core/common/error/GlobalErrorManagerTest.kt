package com.kmp.base.core.common.error

import com.kmp.base.core.error.model.ApiError
import kotlinx.coroutines.test.runTest
import app.cash.turbine.test
import kotlin.test.Test
import kotlin.test.assertEquals

class GlobalErrorManagerTest {
    @Test
    fun `emitError propagates error through flow`() =
        runTest {
            val manager = GlobalErrorManager()
            val error = ApiError(messageKey = "global_failure")

            manager.errors.test {
                manager.emitError(error)
                assertEquals(error, awaitItem())
            }
        }
}
