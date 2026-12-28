package com.kmp.base.core.common.mvi

import androidx.lifecycle.SavedStateHandle
import com.kmp.base.core.common.metrics.StateSizeReporter
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.logger.catching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

private const val KEY_STATE = "mvi_state_persistence"
private const val SAVE_DEBOUNCE_MS = 300L

/**
 * Hard limit for the serialized state; larger ones are not saved, which prevents
 * TransactionTooLargeException. A state must hold ids or cursors, never whole lists: see
 * [PartialSavableState].
 */
private const val MAX_SERIALIZATION_SIZE = 50_000

/** Logged as a warning, well before the hard limit, so that the state is slimmed down in time. */
private const val WARN_SERIALIZATION_SIZE = 10_000

/**
 * Keeps a view model's state in its [SavedStateHandle], so that it survives process death.
 * Without a [handle] or a [serializer] it does nothing.
 */
internal class StatePersistence<STATE : Any>(
    private val owner: String,
    private val handle: SavedStateHandle?,
    private val serializer: KSerializer<STATE>?,
) {
    /** Saves [state] unless a newer one arrives (and cancels this call) within the debounce. */
    suspend fun save(state: STATE) {
        delay(SAVE_DEBOUNCE_MS)
        val json = encode(state) ?: return
        // SavedStateHandle is not thread-safe.
        withContext(Dispatchers.Main) { handle?.set(KEY_STATE, json) }
    }

    fun restore(): STATE? {
        val json = handle?.get<String>(KEY_STATE)
        if (json == null || serializer == null) return null
        return catching { Json.decodeFromString(serializer, json) }
            .onFailure { AppLogger.w("MVI_STATE", "The saved state of $owner is unreadable; starting fresh", it) }
            .getOrNull()
    }

    private fun encode(state: STATE): String? {
        if (serializer == null) return null
        @Suppress("UNCHECKED_CAST")
        val savable = (state as? PartialSavableState<STATE>)?.toSavableState() ?: state
        return catching { Json.encodeToString(serializer, savable) }
            .onFailure { AppLogger.e("MVI_STATE", "The state of $owner cannot be saved", it) }
            .getOrNull()
            ?.takeIf(::fits)
    }

    private fun fits(json: String): Boolean {
        val tooLarge = json.length > MAX_SERIALIZATION_SIZE
        if (json.length > WARN_SERIALIZATION_SIZE) {
            val verdict = if (tooLarge) "NOT saved, the limit is $MAX_SERIALIZATION_SIZE" else "close to the limit"
            AppLogger.w("MVI_STATE", "State of $owner is ${json.length} chars: $verdict. Store ids, not lists.")
            StateSizeReporter.reportStateSize(
                screenName = owner,
                sizeBytes = json.length,
                isWarning = !tooLarge,
                isHardLimit = tooLarge,
            )
        }
        return !tooLarge
    }
}
