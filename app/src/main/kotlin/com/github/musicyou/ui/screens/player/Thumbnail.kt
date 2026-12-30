package com.github.musicyou.ui.screens.player

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.github.innertube.Innertube
import com.github.innertube.requests.visitorData
import com.github.musicyou.LocalPlayerServiceBinder
import com.github.musicyou.database
import com.github.musicyou.service.UnplayableException
import com.github.musicyou.service.VideoIdMismatchException
import androidx.compose.ui.platform.LocalContext
import com.github.musicyou.ui.styling.AlbumArtThemeState
import com.github.musicyou.ui.styling.Dimensions
import com.github.musicyou.ui.styling.extractAlbumArtColors
import com.github.musicyou.ui.styling.px
import com.github.musicyou.utils.Diagnostics
import com.github.musicyou.utils.DisposableListener
import com.github.musicyou.utils.currentWindow
import com.github.musicyou.utils.forceSeekToNext
import com.github.musicyou.utils.forceSeekToPrevious
import com.github.musicyou.utils.playerGesturesEnabledKey
import com.github.musicyou.utils.rememberPreference
import com.github.musicyou.utils.thumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.swipe.SwipeAction
import me.saket.swipe.SwipeableActionsBox

@OptIn(UnstableApi::class)
@Composable
fun Thumbnail(
    isShowingLyrics: Boolean,
    onShowLyrics: (Boolean) -> Unit,
    fullScreenLyrics: Boolean,
    toggleFullScreenLyrics: () -> Unit,
    isShowingStatsForNerds: Boolean,
    onShowStatsForNerds: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val binder = LocalPlayerServiceBinder.current
    val player = binder?.player ?: return

    var playerGesturesEnabled by rememberPreference(playerGesturesEnabledKey, true)
    var nullableWindow by remember { mutableStateOf(player.currentWindow) }
    var error by remember { mutableStateOf<PlaybackException?>(player.playerError) }
    var errorCounter by remember(error) { mutableIntStateOf(0) }
    // Captured here so the player listener below can persist diagnostics outside composition.
    val appContext = LocalContext.current.applicationContext

    val (thumbnailSizeDp, thumbnailSizePx) = Dimensions.thumbnails.player.song.let {
        it to (it - 64.dp).px
    }

    val scope = rememberCoroutineScope()

    val retry: () -> Unit = {
        when (error?.cause?.cause) {
            is VideoIdMismatchException -> {
                // The retry runs from a click/dismiss callback on the main thread, and the
                // visitor-data refresh is a network round-trip: do it off the main thread
                // instead of blocking the UI with runBlocking.
                scope.launch {
                    withContext(Dispatchers.IO) {
                        Innertube.visitorData = Innertube.visitorData().getOrNull()
                    }
                    player.prepare()
                }
            }

            is UnplayableException -> {
                player.forceSeekToNext()
            }

            else -> {
                if (error?.cause?.message?.contains("Invalid NAL length") == true) {
                    player.currentMediaItem?.mediaId?.let { binder.cache.removeResource(it) }
                }

                player.prepare()
            }
        }
    }

    player.DisposableListener {
        object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                nullableWindow = player.currentWindow
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                error = player.playerError
            }

            @OptIn(UnstableApi::class)
            override fun onPlayerError(playbackException: PlaybackException) {
                error = playbackException
                // Keep the last failure on disk so it can be shared later from Settings.
                Diagnostics.recordError(
                    appContext,
                    playbackException,
                    player.currentMediaItem?.mediaId
                )

                if (errorCounter == 0) {
                    retry()
                    errorCounter += 1
                }
            }
        }
    }

    val window = nullableWindow ?: return
    val context = LocalContext.current

    // Sync the app palette with the artwork of the song that is about to play. The palette is
    // extracted off the main thread and every failure (network, decode, hardware bitmap) is
    // swallowed so artwork can never take the UI down.
    LaunchedEffect(window.mediaItem.mediaMetadata.artworkUri) {
        val artworkUri = window.mediaItem.mediaMetadata.artworkUri
        if (artworkUri == null) {
            AlbumArtThemeState.update(null)
            return@LaunchedEffect
        }

        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.imageLoader.execute(
                    ImageRequest.Builder(context)
                        .data(artworkUri.thumbnail(96))
                        .allowHardware(false)
                        .build()
                ).image?.toBitmap()
            }.getOrNull()
        } ?: return@LaunchedEffect

        val colors = withContext(Dispatchers.Default) {
            runCatching { extractAlbumArtColors(bitmap) }.getOrNull()
        }
        if (colors != null) AlbumArtThemeState.update(colors)
    }

    DisposableEffect(Unit) {
        onDispose { AlbumArtThemeState.update(null) }
    }

    AnimatedContent(
        targetState = window,
        transitionSpec = {
            val duration = 500
            val slideDirection =
                if (targetState.firstPeriodIndex > initialState.firstPeriodIndex) AnimatedContentTransitionScope.SlideDirection.Left else AnimatedContentTransitionScope.SlideDirection.Right

            ContentTransform(
                targetContentEnter = slideIntoContainer(
                    towards = slideDirection,
                    animationSpec = tween(duration)
                ) + fadeIn(
                    animationSpec = tween(duration)
                ) + scaleIn(
                    initialScale = 0.85f,
                    animationSpec = tween(duration)
                ),
                initialContentExit = slideOutOfContainer(
                    towards = slideDirection,
                    animationSpec = tween(duration)
                ) + fadeOut(
                    animationSpec = tween(duration)
                ) + scaleOut(
                    targetScale = 0.85f,
                    animationSpec = tween(duration)
                ),
                sizeTransform = SizeTransform(clip = false)
            )
        },
        contentAlignment = Alignment.Center,
        label = "thumbnail"
    ) { currentWindow ->
        val thumbnailContent: @Composable BoxScope.() -> Unit = @Composable {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val height = animateDpAsState(
                    targetValue = if (fullScreenLyrics) maxHeight else thumbnailSizeDp
                )

                Box(
                    modifier = Modifier
                        .width(thumbnailSizeDp)
                        .height(height.value)
                ) {
                    AsyncImage(
                        model = currentWindow.mediaItem.mediaMetadata.artworkUri.thumbnail(
                            size = thumbnailSizePx
                        ),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .combinedClickable(
                                onClick = { onShowLyrics(true) },
                                onLongClick = { onShowStatsForNerds(true) }
                            )
                            .fillMaxSize()
                    )

                    Lyrics(
                        mediaId = currentWindow.mediaItem.mediaId,
                        isDisplayed = isShowingLyrics && error == null,
                        onDismiss = {
                            onShowLyrics(false)
                            if (fullScreenLyrics) toggleFullScreenLyrics()
                        },
                        ensureSongInserted = { database.insert(currentWindow.mediaItem) },
                        size = thumbnailSizeDp,
                        mediaMetadataProvider = currentWindow.mediaItem::mediaMetadata,
                        durationProvider = player::getDuration,
                        fullScreenLyrics = fullScreenLyrics,
                        toggleFullScreenLyrics = toggleFullScreenLyrics
                    )

                    if (isShowingStatsForNerds) {
                        StatsForNerds(
                            mediaId = currentWindow.mediaItem.mediaId,
                            onDismiss = { onShowStatsForNerds(false) }
                        )
                    }

                    PlaybackError(
                        error = error,
                        onDismiss = retry
                    )
                }
            }
        }

        val startAction = SwipeAction(
            onSwipe = { binder.player.forceSeekToPrevious() },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.SkipPrevious,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 32.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            },
            background = MaterialTheme.colorScheme.primaryContainer
        )

        val endAction = SwipeAction(
            onSwipe = { binder.player.forceSeekToNext() },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.SkipNext,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 32.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            },
            background = MaterialTheme.colorScheme.primaryContainer
        )

        if (playerGesturesEnabled) {
            SwipeableActionsBox(
                modifier = modifier.clip(shape = MaterialTheme.shapes.large),
                startActions = listOf(startAction),
                endActions = listOf(endAction),
                content = thumbnailContent
            )
        } else {
            Box(
                modifier = modifier.clip(shape = MaterialTheme.shapes.large),
                content = thumbnailContent
            )
        }
    }
}