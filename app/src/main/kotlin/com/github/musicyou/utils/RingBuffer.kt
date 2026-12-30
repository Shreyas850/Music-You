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

    /** Returns the element at [index] when its key matches [key]. */
    @Synchronized
    fun find(key: String, keyOf: (T) -> String?): T? =
        list.firstOrNull { keyOf(it) == key }
}
