package com.github.musicyou.utils

/**
 * Minimum play time a track must accumulate before it is scrobbled.
 *
 * Last.fm's rule: at least 30 seconds **or** half of the track, whichever is shorter. When the
 * track duration is unknown (`<= 0`) we fall back to the flat 30 second threshold.
 */
fun scrobbleThresholdMs(durationMs: Long): Long =
    if (durationMs > 0) minOf(30_000L, durationMs / 2) else 30_000L

/** Whether a track played for long enough to be scrobbled. */
fun shouldScrobble(playedMs: Long, durationMs: Long): Boolean =
    playedMs > scrobbleThresholdMs(durationMs)
