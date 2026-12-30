package com.github.musicyou.utils

import androidx.media3.common.Player
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlin.time.Duration.Companion.milliseconds

/**
 * Emits `(position, duration)` twice per second while collected. Must be collected on the player's
 * application thread (the main thread).
 */
fun Player.positionAndDurationFlow(intervalMillis: Long = 500L): Flow<Pair<Long, Long>> = flow {
    while (currentCoroutineContext().isActive) {
        emit(currentPosition to duration)
        delay(intervalMillis.milliseconds)
    }
}
