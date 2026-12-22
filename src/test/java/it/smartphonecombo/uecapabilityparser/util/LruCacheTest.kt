package it.smartphonecombo.uecapabilityparser.util

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class LruCacheTest {

    @Test
    fun evictsLeastRecentlyUsed() {
        val cache = LruCache<Int, Int>(2)
        cache[1] = 1
        cache[2] = 2
        cache[1]
        cache[3] = 3

        assertEquals(1, cache[1])
        assertNull(cache[2])
        assertEquals(3, cache[3])
    }

    @Test
    fun skipIfFull() {
        val cache = LruCache<Int, Int>(1)

        assertTrue(cache.put(1, 1, skipIfFull = true))
        assertFalse(cache.put(2, 2, skipIfFull = true))
        assertEquals(1, cache[1])
        assertNull(cache[2])
    }

    @Test
    fun zeroCapacityDisablesCache() {
        val cache = LruCache<Int, Int>(0)

        assertFalse(cache.put(1, 1))
        assertNull(cache[1])
    }

    @Test
    fun nullCapacityIsUnlimited() {
        val cache = LruCache<Int, Int>()
        repeat(100) { assertTrue(cache.put(it, it, skipIfFull = true)) }

        repeat(100) { assertEquals(it, cache[it]) }
    }

    @Test
    fun concurrentAccessKeepsCapacity() {
        val capacity = 1000
        val keys = 1050
        val threads = 4
        val executor = Executors.newFixedThreadPool(threads)

        try {
            repeat(20) {
                val cache = LruCache<Int, Int>(capacity)
                val tasks =
                    List(threads) { thread ->
                        Callable {
                            for (i in 0 until keys * 4) {
                                val key = (i + thread * keys / threads) % keys
                                if (cache[key] == null) cache[key] = key
                            }
                        }
                    }
                executor.invokeAll(tasks).forEach { it.get() }

                val size = (0 until keys).count { cache[it] != null }
                assertTrue(size <= capacity, "Cache holds $size items")
            }
        } finally {
            executor.shutdownNow()
        }
    }
}
