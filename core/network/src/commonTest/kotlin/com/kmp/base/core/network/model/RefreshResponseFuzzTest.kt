package com.kmp.base.core.network.model

import kotlinx.serialization.SerializationException
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * The refresh response comes from the network. A malformed one must fail with a parsing error
 * the auth plugin handles (the session then ends cleanly), never with a ClassCastException or
 * an IndexOutOfBounds that escapes as a crash.
 */
class RefreshResponseFuzzTest {
    private val fragments = listOf(
        "{",
        "}",
        "[",
        "]",
        ":",
        ",",
        "\"",
        "null",
        "true",
        "1e999",
        "-0",
        "\"data\"",
        "\"accessToken\"",
        "\"access_token\"",
        "\"refreshToken\"",
        "\"x\"",
        "\\u0000",
        "{\"data\":",
        "[]",
        "{}",
        " ",
    )

    private fun randomBody(random: Random): String {
        val pieces = random.nextInt(0, MAX_PIECES)
        return buildString { repeat(pieces) { append(fragments[random.nextInt(fragments.size)]) } }
    }

    @Test
    fun malformedBodiesFailWithAParsingErrorOnly() {
        val seed = 1_226
        val random = Random(seed)
        repeat(30_000) {
            val body = randomBody(random)
            // Not JSON (SerializationException) or no access token (IllegalArgumentException) are
            // the expected refusals; anything else would escape the auth plugin as a crash.
            val error = runCatching { parseRefreshResponse(body) }.exceptionOrNull()
            if (error != null && error !is SerializationException && error !is IllegalArgumentException) {
                fail("seed $seed: ${error::class.simpleName} for body $body")
            }
        }
    }

    @Test
    fun bothShapesAreReadWhateverTheExtraFields() {
        val random = Random(3)
        repeat(2_000) {
            val token = "t" + random.nextLong().toULong()
            val noise = """"n$it": ${random.nextInt()}"""
            assertEquals(token, parseRefreshResponse("""{"data": {"accessToken": "$token", $noise}}""").accessToken)
            assertEquals(token, parseRefreshResponse("""{"access_token": "$token", $noise}""").accessToken)
        }
    }

    private companion object {
        const val MAX_PIECES = 30
    }
}
