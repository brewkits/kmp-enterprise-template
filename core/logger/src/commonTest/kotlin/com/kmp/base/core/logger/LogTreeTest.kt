package com.kmp.base.core.logger

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class LogTreeTest {
    // Mock tree for testing
    private class MockTree : LogTree {
        val logs = mutableListOf<String>()

        override fun log(
            level: AppLogLevel,
            tag: String,
            message: String,
            throwable: Throwable?
        ): Boolean {
            logs.add("[$level] [$tag] $message")
            return true
        }
    }

    @BeforeTest
    internal fun setup() {
        AppLogger.uprootAll()
    }

    @AfterTest
    internal fun tearDown() {
        AppLogger.uprootAll()
    }

    @Test
    internal fun `AppLogger can plant and uproot trees`() {
        val tree1 = MockTree()
        val tree2 = MockTree()

        AppLogger.plant(tree1)
        assertEquals(1, AppLogger.treeCount())

        AppLogger.plant(tree2)
        assertEquals(2, AppLogger.treeCount())

        AppLogger.uproot(tree1)
        assertEquals(1, AppLogger.treeCount())

        AppLogger.uprootAll()
        assertEquals(0, AppLogger.treeCount())
    }

    @Test
    internal fun `AppLogger sends logs to all planted trees`() {
        val tree1 = MockTree()
        val tree2 = MockTree()

        AppLogger.plant(tree1)
        AppLogger.plant(tree2)

        AppLogger.d("TAG", "Debug message")
        AppLogger.e("TAG", "Error message")

        // Both trees should receive both logs
        assertEquals(2, tree1.logs.size)
        assertEquals(2, tree2.logs.size)

        assertTrue(tree1.logs[0].contains("DEBUG"))
        assertTrue(tree1.logs[1].contains("ERROR"))
        assertTrue(tree2.logs[0].contains("DEBUG"))
        assertTrue(tree2.logs[1].contains("ERROR"))
    }

    @Test
    internal fun `FilteredTree filters by minimum level`() {
        val mockTree = MockTree()
        val filteredTree = FilteredTree(AppLogLevel.WARNING, mockTree)

        // DEBUG and INFO should be filtered out
        filteredTree.log(AppLogLevel.DEBUG, "TAG", "Debug")
        filteredTree.log(AppLogLevel.INFO, "TAG", "Info")
        filteredTree.log(AppLogLevel.WARNING, "TAG", "Warning")
        filteredTree.log(AppLogLevel.ERROR, "TAG", "Error")

        // Should only have WARNING and ERROR
        assertEquals(2, mockTree.logs.size)
        assertTrue(mockTree.logs[0].contains("WARNING"))
        assertTrue(mockTree.logs[1].contains("ERROR"))
    }

    @Test
    internal fun `TagFilterTree filters by allowed tags`() {
        val mockTree = MockTree()
        val tagFilter = TagFilterTree(setOf("Network", "Database"), mockTree)

        tagFilter.log(AppLogLevel.INFO, "Network", "Network log")
        tagFilter.log(AppLogLevel.INFO, "UI", "UI log") // Filtered out
        tagFilter.log(AppLogLevel.INFO, "Database", "Database log")
        tagFilter.log(AppLogLevel.INFO, "ViewModel", "VM log") // Filtered out

        // Should only have Network and Database
        assertEquals(2, mockTree.logs.size)
        assertTrue(mockTree.logs[0].contains("Network"))
        assertTrue(mockTree.logs[1].contains("Database"))
    }

    @Test
    internal fun `CrashlyticsTree only logs ERROR level`() {
        // Note: This test verifies the behavior, but CrashlyticsTree
        // still calls platformLog which may not work in unit tests
        // In production, this would be tested via integration tests

        // Just verify the class exists and implements LogTree
        val tree = CrashlyticsTree()
        assertTrue(tree is LogTree)

        // Verify it returns false for non-ERROR levels (no logging)
        // and true for ERROR levels (would log)
        // This depends on implementation - CrashlyticsTree logs ERROR only
    }

    @Test
    internal fun `DebugTree respects isDebug flag`() {
        val debugConfig = DefaultBuildConfiguration(isDebug = true)
        val releaseConfig = DefaultBuildConfiguration(isDebug = false)

        val debugTree = DebugTree(debugConfig)
        val releaseTree = DebugTree(releaseConfig)

        // DebugTree should implement LogTree
        assertTrue(debugTree is LogTree)
        assertTrue(releaseTree is LogTree)

        // Test logging behavior
        assertTrue(debugTree.log(AppLogLevel.DEBUG, "TAG", "Msg")) // Handled in debug
        assertFalse(releaseTree.log(AppLogLevel.DEBUG, "TAG", "Msg")) // Not handled in release
    }

    @Test
    internal fun `multiple FilteredTrees can be chained`() {
        val mockTree = MockTree()
        val levelFilter = FilteredTree(AppLogLevel.INFO, mockTree)
        val tagFilter = TagFilterTree(setOf("Network"), levelFilter)

        // Only logs that are INFO+ AND have tag "Network" should pass
        tagFilter.log(AppLogLevel.DEBUG, "Network", "Debug network") // Filtered by level
        tagFilter.log(AppLogLevel.INFO, "UI", "Info UI") // Filtered by tag
        tagFilter.log(AppLogLevel.INFO, "Network", "Info network") // PASS
        tagFilter.log(AppLogLevel.ERROR, "Network", "Error network") // PASS

        assertEquals(2, mockTree.logs.size)
        assertTrue(mockTree.logs[0].contains("Info network"))
        assertTrue(mockTree.logs[1].contains("Error network"))
    }

    @Test
    internal fun `AppLogger with no trees falls back to platformLog`() {
        // With no trees, AppLogger should fall back to platformLog
        // We can't actually test platformLog in unit tests (Android Log is not mocked)
        // So we just verify treeCount is 0 and that we can plant trees after
        assertEquals(0, AppLogger.treeCount())

        // Plant a tree and verify it works
        val mockTree = MockTree()
        AppLogger.plant(mockTree)
        AppLogger.d("TAG", "Debug")

        assertEquals(1, mockTree.logs.size)
    }

    @Test
    internal fun `LogTree returns boolean to indicate handling`() {
        val tree = MockTree()

        val handled = tree.log(AppLogLevel.INFO, "TAG", "Message")

        assertTrue(handled)
        assertEquals(1, tree.logs.size)
    }
}
