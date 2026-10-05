package com.kmp.base.core.logger

import kotlin.test.Test
import kotlin.test.assertEquals

// Custom layers for testing extensibility
object TestLayer : Layer("TEST")

object CustomLayer1 : Layer("CUSTOM")

object CustomLayer2 : Layer("CUSTOM")

/**
 * Tests for AppLogger.
 *
 * Note: These tests verify the API surface and basic behavior.
 * Platform-specific logging behavior is tested through platform tests.
 */
internal class AppLoggerTest {
    @Test
    internal fun `AppLogLevel has correct order`() {
        // Verify log levels are in order of severity
        assertEquals(0, AppLogLevel.DEBUG.ordinal)
        assertEquals(1, AppLogLevel.INFO.ordinal)
        assertEquals(2, AppLogLevel.WARNING.ordinal)
        assertEquals(3, AppLogLevel.ERROR.ordinal)
    }

    @Test
    internal fun `AppLogLevel has all required levels`() {
        val levels = AppLogLevel.values()
        assertEquals(4, levels.size)
        assertEquals(AppLogLevel.DEBUG, levels[0])
        assertEquals(AppLogLevel.INFO, levels[1])
        assertEquals(AppLogLevel.WARNING, levels[2])
        assertEquals(AppLogLevel.ERROR, levels[3])
    }

    @Test
    internal fun `Layer has all built-in layers`() {
        val layers = Layer.builtInLayers()
        assertEquals(8, layers.size)
        assertEquals(Layer.UI, layers[0])
        assertEquals(Layer.VIEWMODEL, layers[1])
        assertEquals(Layer.REPOSITORY, layers[2])
        assertEquals(Layer.NETWORK, layers[3])
        assertEquals(Layer.DATABASE, layers[4])
        assertEquals(Layer.DOMAIN, layers[5])
        assertEquals(Layer.USECASE, layers[6])
        assertEquals(Layer.CACHE, layers[7])
    }

    @Test
    internal fun `Layer has core layers`() {
        val coreLayers = Layer.coreLayers()
        assertEquals(5, coreLayers.size)
        assertEquals(Layer.UI, coreLayers[0])
        assertEquals(Layer.VIEWMODEL, coreLayers[1])
        assertEquals(Layer.REPOSITORY, coreLayers[2])
        assertEquals(Layer.NETWORK, coreLayers[3])
        assertEquals(Layer.DATABASE, coreLayers[4])
    }

    @Test
    internal fun `Layer fromName finds built-in layers`() {
        assertEquals(Layer.UI, Layer.fromName("UI"))
        assertEquals(Layer.VIEWMODEL, Layer.fromName("VIEWMODEL"))
        assertEquals(Layer.REPOSITORY, Layer.fromName("REPOSITORY"))
        assertEquals(Layer.NETWORK, Layer.fromName("NETWORK"))
        assertEquals(Layer.DATABASE, Layer.fromName("DATABASE"))
        assertEquals(Layer.DOMAIN, Layer.fromName("DOMAIN"))
        assertEquals(Layer.USECASE, Layer.fromName("USECASE"))
        assertEquals(Layer.CACHE, Layer.fromName("CACHE"))
    }

    @Test
    internal fun `Layer fromName is case-insensitive`() {
        assertEquals(Layer.UI, Layer.fromName("ui"))
        assertEquals(Layer.VIEWMODEL, Layer.fromName("viewmodel"))
        assertEquals(Layer.REPOSITORY, Layer.fromName("RePoSiToRy"))
        assertEquals(Layer.NETWORK, Layer.fromName("NETWORK"))
    }

    @Test
    internal fun `Layer fromName returns null for unknown layer`() {
        assertEquals(null, Layer.fromName("UNKNOWN"))
        assertEquals(null, Layer.fromName("TEST"))
        assertEquals(null, Layer.fromName(""))
    }

    @Test
    internal fun `Layer has correct name property`() {
        assertEquals("UI", Layer.UI.name)
        assertEquals("VIEWMODEL", Layer.VIEWMODEL.name)
        assertEquals("REPOSITORY", Layer.REPOSITORY.name)
        assertEquals("NETWORK", Layer.NETWORK.name)
        assertEquals("DATABASE", Layer.DATABASE.name)
        assertEquals("DOMAIN", Layer.DOMAIN.name)
        assertEquals("USECASE", Layer.USECASE.name)
        assertEquals("CACHE", Layer.CACHE.name)
    }

    @Test
    internal fun `Custom layers can be created`() {
        // Verify custom layer works
        assertEquals("TEST", TestLayer.name)
        assertEquals("TEST", TestLayer.toString())

        // Verify custom layer can be used in LogEntry
        val entry = LogEntry(
            id = 1,
            layer = TestLayer,
            type = LogType.INFO,
            message = "Custom layer test",
            data = null,
            timestamp = "2026-02-11T15:30:45Z"
        )
        assertEquals(TestLayer, entry.layer)
    }

    @Test
    internal fun `Layer equality works correctly`() {
        assertEquals(Layer.UI, Layer.UI)
        assertEquals(Layer.DOMAIN, Layer.DOMAIN)

        // Two layers with the same name should be equal
        assertEquals<Layer>(CustomLayer1, CustomLayer2)
    }

    @Test
    internal fun `Layer hashCode works correctly`() {
        assertEquals(Layer.UI.hashCode(), Layer.UI.hashCode())

        // Custom layers with same name should have same hashCode
        assertEquals(CustomLayer1.hashCode(), CustomLayer2.hashCode())
    }

    @Test
    internal fun `LogType enum has all required types`() {
        val types = LogType.values()
        assertEquals(5, types.size)
        assertEquals(LogType.INPUT, types[0])
        assertEquals(LogType.OUTPUT, types[1])
        assertEquals(LogType.TRANSFORM, types[2])
        assertEquals(LogType.ERROR, types[3])
        assertEquals(LogType.INFO, types[4])
    }

    @Test
    internal fun `LogEntry data class holds correct fields`() {
        val entry = LogEntry(
            id = 123,
            layer = Layer.NETWORK,
            type = LogType.ERROR,
            message = "Test message",
            data = "Test data",
            timestamp = "2026-02-11T15:30:45Z"
        )

        assertEquals(123, entry.id)
        assertEquals(Layer.NETWORK, entry.layer)
        assertEquals(LogType.ERROR, entry.type)
        assertEquals("Test message", entry.message)
        assertEquals("Test data", entry.data)
        assertEquals("2026-02-11T15:30:45Z", entry.timestamp)
    }

    @Test
    internal fun `LogEntry data field is nullable`() {
        val entry = LogEntry(
            id = 1,
            layer = Layer.UI,
            type = LogType.INFO,
            message = "Message",
            data = null,
            timestamp = "2026-02-11T15:30:45Z"
        )

        assertEquals(null, entry.data)
    }

    // Note: Testing actual logging behavior requires platform-specific tests
    // because AppLogger.d(), i(), w(), e() methods depend on isDebug flag
    // which is platform-specific (BuildConfig.DEBUG on Android, Platform.isDebugBinary on iOS)

    // The following would be tested in platform-specific test source sets:
    // - Verify logs are disabled in Release builds
    // - Verify logs are enabled in Debug builds
    // - Verify throwable stack traces are included
    // - Verify tag and message are formatted correctly

    @Test
    internal fun `isPlanted reports only trees that are actually planted`() {
        val tree = DebugTree(DefaultBuildConfiguration(isDebug = true))
        AppLogger.plant(tree)
        try {
            kotlin.test.assertTrue(AppLogger.isPlanted { it === tree })
        } finally {
            AppLogger.uproot(tree)
        }
        kotlin.test.assertFalse(AppLogger.isPlanted { it === tree })
    }
}
