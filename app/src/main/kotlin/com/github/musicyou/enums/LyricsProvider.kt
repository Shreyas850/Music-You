package com.github.musicyou.enums

import androidx.annotation.StringRes
import com.github.musicyou.R

enum class LyricsProvider(
    @StringRes val resourceId: Int
) {
    Auto(resourceId = R.string.lyrics_provider_auto),
    Lrclib(resourceId = R.string.lyrics_provider_lrclib),
    KuGou(resourceId = R.string.lyrics_provider_kugou),
    YouTubeMusic(resourceId = R.string.lyrics_provider_youtube_music)
}
