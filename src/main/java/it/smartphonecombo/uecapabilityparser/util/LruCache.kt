package it.smartphonecombo.uecapabilityparser.util

class LruCache<K, V>(private val maxCapacity: Int? = null) {
    private val internalMap: LinkedHashMap<K, V> =
        if (maxCapacity == null) {
            LinkedHashMap()
        } else {
            object : LinkedHashMap<K, V>(minOf(16, maxCapacity + 1), 0.75f, true) {
                override fun removeEldestEntry(eldest: Map.Entry<K, V>): Boolean {
                    return size > maxCapacity
                }
            }
        }
    private val lock = Any()

    // Reads need the lock too: in access order, get() reorders the internal linked list
    operator fun get(key: K): V? = synchronized(lock) { internalMap[key] }

    operator fun set(key: K, value: V) = put(key, value)

    fun remove(key: K): V? {
        synchronized(lock) {
            return internalMap.remove(key)
        }
    }

    fun put(key: K, value: V, skipIfFull: Boolean = false): Boolean {
        if (maxCapacity == 0) return false
        synchronized(lock) {
            if (skipIfFull && full()) return false
            internalMap[key] = value
        }
        return true
    }

    /** Must be called while holding [lock] */
    private fun full(): Boolean = maxCapacity != null && internalMap.size >= maxCapacity
}
