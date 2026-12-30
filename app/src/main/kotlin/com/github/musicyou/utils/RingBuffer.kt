package com.github.musicyou.utils

class RingBuffer<T>(val size: Int, init: (index: Int) -> T) {
    private val list = MutableList(size, init)

    @Volatile
    private var index = 0

    @Synchronized
    fun getOrNull(index: Int): T? = list.getOrNull(index)

    @Synchronized
    fun append(element: T) {
        list[index % size] = element
        index++
    }

    /**
     * Returns the most recently appended element whose key matches [key].
     *
     * Slots are scanned newest-first: the same key can appear more than once after its URL is
     * re-resolved (URLs expire), and the stale entry must not shadow the fresh one.
     */
    @Synchronized
    fun find(key: String, keyOf: (T) -> String?): T? {
        for (offset in 1..size) {
            val slot = ((index - offset) % size + size) % size
            val element = list[slot]
            if (keyOf(element) == key) return element
        }
        return null
    }
}
