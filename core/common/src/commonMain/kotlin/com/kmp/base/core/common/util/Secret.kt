package com.kmp.base.core.common.util

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * A security-focused wrapper for sensitive data (passwords, tokens).
 * Uses [CharArray] instead of [String] to allow manual memory wiping (zeroing).
 *
 * **CRITICAL:** Use [use] to process data and ensure it's wiped immediately.
 */
@Serializable(with = SecretSerializer::class)
class Secret(private var data: CharArray?) {
    /**
     * Access the raw character array.
     * WARNING: Only use this for transient operations (like JNI or encryption).
     * DO NOT store the result.
     */
    val raw: CharArray
        get() = data ?: throw IllegalStateException("Secret has been wiped")

    /**
     * Executes the [block] with the raw characters and then wipes the secret.
     */
    fun <T> use(block: (CharArray) -> T): T {
        return try {
            block(raw)
        } finally {
            wipe()
        }
    }

    /**
     * Manually zero-out the memory backing this secret.
     */
    fun wipe() {
        data?.fill('\u0000')
        data = null
    }

    override fun toString(): String = "[REDACTED]"

    companion object {
        fun fromString(value: String): Secret = Secret(value.toCharArray())
    }
}

/**
 * Custom Serializer that minimizes String allocations.
 * Note: Standard JSON serializers eventually require a String,
 * but we use the CharArray directly as long as possible.
 */
object SecretSerializer : KSerializer<Secret> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Secret", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: Secret
    ) {
        // Research Note: While converting to String is necessary for standard JSON serialization,
        // it creates a transient String in memory. The Secret should still be wiped as soon as possible.
        encoder.encodeString(value.raw.concatToString())
    }

    override fun deserialize(decoder: Decoder): Secret {
        return Secret.fromString(decoder.decodeString())
    }
}
