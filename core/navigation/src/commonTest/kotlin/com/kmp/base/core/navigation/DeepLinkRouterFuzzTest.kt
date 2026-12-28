package com.kmp.base.core.navigation

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Deep links arrive from outside the app (other apps, notifications, the web), so the router
 * must survive any input: it may refuse a link, never crash on one. Seeded, so a failure is
 * reproducible; the seed and the input are printed in the failure message.
 */
class DeepLinkRouterFuzzTest {
    private val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789/:?#&=%+-_.~ !\"'<>[]{}|\\^`@\$,;*()" +
        "\u0000\u00e9\u4e2d\ud83d\ude00\u202e"

    private val prefixes = listOf("", "kmpbase://", "kmpbase:///", "https://", "KMPBASE://", "kmpbase://miniapp/")

    private val hostile = listOf(
        "kmpbase://",
        "kmpbase://%",
        "kmpbase://%zz",
        "kmpbase://market?%=%",
        "kmpbase://miniapp/",
        "kmpbase://miniapp/../../etc/passwd",
        "kmpbase://web?url=javascript:alert(1)",
        "kmpbase://web?url=file:///data/data",
        "kmpbase://" + "a".repeat(100_000),
        "kmpbase://market?" + "x=y&".repeat(10_000),
        "kmpbase://\u0000\u0000",
    )

    private fun randomInput(random: Random): String {
        val length = random.nextInt(0, 300)
        val body = buildString(length) { repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) } }
        return prefixes[random.nextInt(prefixes.size)] + body
    }

    @Test
    fun anyInputIsEitherRoutedOrRefusedNeverACrash() {
        val seed = 20_261_226
        val random = Random(seed)
        val inputs = hostile + List(20_000) { randomInput(random) }
        for (input in inputs) {
            try {
                val route = DeepLinkRouter.parse(input)
                if (route != null) DeepLinkRouter.toNavRoute(route, allowDebugRoutes = false)
            } catch (e: Exception) {
                fail("seed $seed: ${e::class.simpleName} for input ${input.take(120).encodeForMessage()}")
            }
        }
    }

    @Test
    fun releaseBuildsNeverReachDebugScreensFromOutside() {
        val random = Random(7)
        val candidates = listOf("kmpbase://debug", "kmpbase://debug/features", "kmpbase://debugfeatures") +
            List(5_000) { "kmpbase://debug" + randomInput(random).takeLast(20) }
        for (input in candidates) {
            val route = DeepLinkRouter.parse(input) ?: continue
            val nav = DeepLinkRouter.toNavRoute(route, allowDebugRoutes = false)
            assertTrue(nav != NavRoute.DebugFeatures, "release build opened debug screen for $input")
        }
    }

    private fun String.encodeForMessage(): String =
        map { char ->
            val printable = char.code in PRINTABLE_FIRST..PRINTABLE_LAST
            if (printable) "$char" else "\\u" + char.code.toString(HEX).padStart(4, '0')
        }.joinToString("")

    private companion object {
        const val PRINTABLE_FIRST = 32
        const val PRINTABLE_LAST = 126
        const val HEX = 16
    }
}
