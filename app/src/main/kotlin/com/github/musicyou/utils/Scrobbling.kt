package com.github.musicyou.utils

import android.content.Context
import com.github.scrobbler.LastFmScrobbler
import com.github.scrobbler.ListenBrainzScrobbler
import com.github.scrobbler.ScrobbleTrack
import com.github.scrobbler.Scrobbler

object Scrobbling {
    const val ProviderListenBrainz = "listenbrainz"
    const val ProviderLastFm = "lastfm"

    /** Builds a scrobbler from the stored credentials, or null when scrobbling is disabled. */
    fun create(context: Context): Scrobbler? {
        val preferences = context.applicationContext.preferences
        if (!preferences.getBoolean(scrobbleEnabledKey, false)) return null

        return when (preferences.getString(scrobbleProviderKey, ProviderListenBrainz)) {
            ProviderLastFm -> {
                val apiKey = preferences.getString(scrobbleLastFmApiKeyKey, null)
                val apiSecret = preferences.getString(scrobbleLastFmApiSecretKey, null)
                val sessionKey = preferences.getString(scrobbleLastFmSessionKey, null)
                if (apiKey.isNullOrBlank() || apiSecret.isNullOrBlank() || sessionKey.isNullOrBlank()) {
                    null
                } else {
                    LastFmScrobbler(apiKey = apiKey, apiSecret = apiSecret, sessionKey = sessionKey)
                }
            }

            else -> {
                val token = preferences.getString(scrobbleTokenKey, null)
                if (token.isNullOrBlank()) null else ListenBrainzScrobbler(token = token)
            }
        }
    }

    suspend fun scrobble(context: Context, track: ScrobbleTrack) {
        val scrobbler = create(context) ?: return
        scrobbler.scrobble(track)
    }
}
