package com.kmp.base.core.common.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EventQueueTest {
    @Test
    fun `events sent while nobody collects reach the next collector in order`() =
        runTest {
            val queue = EventQueue<Int>()
            repeat(3) { queue.send(it) }
            queue.close()

            assertEquals(listOf(0, 1, 2), queue.events.toList())
        }

    @Test
    fun `an event survives a collector cancelled before it could run`() =
        runTest {
            val queue = EventQueue<String>()
            val first = mutableListOf<String>()
            val collector = launch { queue.events.collect { first += it } }
            runCurrent()

            // The collector is resumed by send() but cancelled before it is dispatched.
            queue.send("logged in")
            collector.cancel()
            runCurrent()
            queue.close()

            assertTrue(first.isEmpty())
            assertEquals(listOf("logged in"), queue.events.toList())
        }

    @Test
    fun `a collector cancelled by one event leaves the rest in the queue`() =
        runTest {
            val queue = EventQueue<Int>()
            repeat(3) { queue.send(it) }
            val first = mutableListOf<Int>()
            launch {
                val screen = this
                queue.events.collect {
                    first += it
                    screen.cancel()
                }
            }
            runCurrent()
            queue.close()

            assertEquals(listOf(0), first)
            assertEquals(listOf(1, 2), queue.events.toList())
        }

    @Test
    fun `a full queue drops the oldest event`() =
        runTest {
            val queue = EventQueue<Int>(capacity = 2)
            repeat(4) { queue.send(it) }
            queue.close()

            assertEquals(listOf(2, 3), queue.events.toList())
        }

    @Test
    fun `closing ends every collector and later events are ignored`() =
        runTest {
            val queue = EventQueue<Int>()
            val collectors = List(2) { launch { queue.events.collect { } } }
            runCurrent()

            queue.close()
            queue.close()
            queue.send(1)
            runCurrent()

            assertTrue(collectors.all { it.isCompleted })
            assertTrue(queue.events.toList().isEmpty())
        }

    @Test
    fun `nothing is lost or repeated while collectors are cancelled on other threads`() =
        runTest {
            val total = 2_000
            val queue = EventQueue<Int>(capacity = total)
            val seen = mutableListOf<Int>()

            withContext(Dispatchers.Default) {
                val sender = launch {
                    repeat(total) {
                        queue.send(it)
                        if (it % 10 == 0) yield()
                    }
                }
                val scope = CoroutineScope(Dispatchers.Default)
                // One collector at a time, each cancelled at an arbitrary moment.
                while (sender.isActive) {
                    val collector = scope.launch { queue.events.collect { seen += it } }
                    yield()
                    collector.cancelAndJoin()
                }
                scope.cancel()
            }
            queue.close()
            seen += queue.events.toList()

            assertEquals((0 until total).toList(), seen)
        }
}
