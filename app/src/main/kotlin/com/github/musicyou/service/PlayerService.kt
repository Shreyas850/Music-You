package com.github.musicyou.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.database.SQLException
import android.graphics.Color
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaDescription
import android.media.MediaMetadata
import android.media.audiofx.AudioEffect
import android.media.audiofx.LoudnessEnhancer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.support.v4.media.session.MediaSessionCompat
import android.text.format.DateUtils
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.ContextCompat.startForegroundService
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.core.text.isDigitsOnly
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink.DefaultAudioProcessorChain
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import com.github.innertube.Innertube
import com.github.innertube.models.NavigationEndpoint
import com.github.innertube.requests.player
import com.github.innertube.requests.searchPage
import com.github.innertube.utils.from
import com.github.musicyou.MainActivity
import com.github.musicyou.audio.AudioEffectsProcessor
import com.github.musicyou.audio.AudioEffectsStore
import com.github.musicyou.R
import com.github.musicyou.database
import com.github.musicyou.enums.ExoPlayerDiskCacheMaxSize
import com.github.musicyou.models.Event
import com.github.musicyou.models.Format
import com.github.musicyou.models.QueuedMediaItem
import com.github.musicyou.utils.InvincibleService
import com.github.musicyou.utils.Scrobbling
import com.github.scrobbler.ScrobbleTrack
import com.github.musicyou.utils.RingBuffer
import com.github.musicyou.utils.TimerJob
import com.github.musicyou.utils.YouTubeRadio
import com.github.musicyou.utils.activityPendingIntent
import com.github.musicyou.utils.broadCastPendingIntent
import com.github.musicyou.utils.crossfadeDurationKey
import com.github.musicyou.utils.exoPlayerDiskCacheMaxSizeKey
import com.github.musicyou.utils.findNextMediaItemById
import com.github.musicyou.utils.forcePlayFromBeginning
import com.github.musicyou.utils.forceSeekToNext
import com.github.musicyou.utils.forceSeekToPrevious
import com.github.musicyou.utils.getEnum
import com.github.musicyou.utils.intent
import com.github.musicyou.utils.isAtLeastAndroid13
import com.github.musicyou.utils.isAtLeastAndroid8
import com.github.musicyou.utils.isInvincibilityEnabledKey
import com.github.musicyou.utils.isShowingThumbnailInLockscreenKey
import com.github.musicyou.utils.mediaItems
import com.github.musicyou.utils.persistentQueueKey
import com.github.musicyou.utils.positionAndDurationFlow
import com.github.musicyou.utils.preferences
import com.github.musicyou.utils.queueLoopEnabledKey
import com.github.musicyou.utils.resumePlaybackWhenDeviceConnectedKey
import com.github.musicyou.utils.shouldBePlaying
import com.github.musicyou.utils.skipSilenceKey
import com.github.musicyou.utils.shouldScrobble
import com.github.musicyou.utils.timer
import com.github.musicyou.utils.trackLoopEnabledKey
import com.github.musicyou.utils.volumeNormalizationKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.cancellable
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import android.os.Binder as AndroidBinder

@OptIn(UnstableApi::class)
class PlayerService : InvincibleService(), Player.Listener, PlaybackStatsListener.Callback,
    SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var mediaSession: MediaSession
    private lateinit var cache: SimpleCache
    private lateinit var player: ExoPlayer

    private val stateBuilder
        get() = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY
                        or PlaybackState.ACTION_PAUSE
                        or PlaybackState.ACTION_PLAY_PAUSE
                        or PlaybackState.ACTION_STOP
                        or PlaybackState.ACTION_SKIP_TO_PREVIOUS
                        or PlaybackState.ACTION_SKIP_TO_NEXT
                        or PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM
                        or PlaybackState.ACTION_SEEK_TO
                        or PlaybackState.ACTION_REWIND
                        or PlaybackState.ACTION_PLAY_FROM_SEARCH
            )
            .addCustomAction(
                FAVORITE_ACTION,
                "Toggle like",
                if (isLikedState.value) R.drawable.heart else R.drawable.heart_outline
            )

    private val playbackStateMutex = Mutex()

    private val metadataBuilder = MediaMetadata.Builder()

    private var notificationManager: NotificationManager? = null

    private var timerJob: TimerJob? = null

    private var radio: YouTubeRadio? = null

    private lateinit var bitmapProvider: BitmapProvider

    private val coroutineScope = CoroutineScope(Dispatchers.IO) + Job()

    private var volumeNormalizationJob: Job? = null

    private val audioEffectsProcessor = AudioEffectsProcessor()

    private val playbackStatsListener = PlaybackStatsListener(false, this)

    private val stopAfterTrackState = MutableStateFlow(false)

    private var crossfadeJob: Job? = null
    private var crossfadeActive = false
    private var volumeBeforeFade = 1f
    private var transitionRequestedAt: Long = 0L
    private var pendingInitialSpeedRestore = 0
    private var prefetchedMediaId: String? = null
    private var prefetchFailedMediaId: String? = null
    private var prefetchFailedAt: Long = 0L
    private var isProcessingRadio = false

    /**
     * Tracks the listen that is currently being accumulated. Scrobbles are submitted on
     * [Player.EVENT_IS_PLAYING_CHANGED] transitions (see [maybeScrobbleCurrentTrack]) so that a
     * paused or stopped track is scrobbled too, not only one that ran to its end.
     */
    private var playbackSessionId: String? = null
    private var sessionMediaItem: MediaItem? = null
    private var sessionPlayTimeMs: Long = 0L
    private var sessionDurationMs: Long = C.TIME_UNSET
    private var sessionScrobbled: Boolean = false
    private var lastPlaybackEventTimeMs: Long = 0L
    private var wasPlayingSinceLastEvent: Boolean = false
    private var prefetchJob: Job? = null

    private var isPersistentQueueEnabled = false
    private var isShowingThumbnailInLockscreen = true
    override var isInvincibilityEnabled = false

    private var audioManager: AudioManager? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null

    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val binder = Binder()

    private val ringBuffer = RingBuffer<Pair<String, Uri>?>(4) { null }

    private var isNotificationStarted = false

    override val notificationId: Int
        get() = NOTIFICATION_ID

    private lateinit var notificationActionReceiver: NotificationActionReceiver

    private val mediaItemState = MutableStateFlow<MediaItem?>(null)

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    private val isLikedState = mediaItemState
        .flatMapMerge { item ->
            item?.mediaId?.let {
                database
                    .likedAt(it)
                    .distinctUntilChanged()
                    .cancellable()
            } ?: flowOf(null)
        }
        .map { it != null }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    override fun onBind(intent: Intent?): AndroidBinder {
        super.onBind(intent)
        return binder
    }

    override fun onCreate() {
        super.onCreate()

        bitmapProvider = BitmapProvider(
            context = applicationContext,
            bitmapSize = (256 * resources.displayMetrics.density).roundToInt(),
            colorProvider = { isSystemInDarkMode ->
                if (isSystemInDarkMode) Color.BLACK else Color.WHITE
            }
        )

        createNotificationChannel()

        preferences.registerOnSharedPreferenceChangeListener(this)

        val preferences = preferences
        isPersistentQueueEnabled = preferences.getBoolean(persistentQueueKey, false)
        isInvincibilityEnabled = preferences.getBoolean(isInvincibilityEnabledKey, false)
        isShowingThumbnailInLockscreen =
            preferences.getBoolean(isShowingThumbnailInLockscreenKey, false)

        val cacheEvictor = when (val size =
            preferences.getEnum(exoPlayerDiskCacheMaxSizeKey, ExoPlayerDiskCacheMaxSize.`2GB`)) {
            ExoPlayerDiskCacheMaxSize.Unlimited -> NoOpCacheEvictor()
            else -> LeastRecentlyUsedCacheEvictor(size.bytes)
        }

        // TODO: Remove in a future release
        val directory = cacheDir.resolve("exoplayer").also { directory ->
            if (directory.exists()) return@also

            directory.mkdir()

            cacheDir.listFiles()?.forEach { file ->
                if (file.isDirectory && file.name.length == 1 && file.name.isDigitsOnly() || file.extension == "uid") {
                    if (!file.renameTo(directory.resolve(file.name))) {
                        file.deleteRecursively()
                    }
                }
            }

            filesDir.resolve("coil").deleteRecursively()
        }
        cache = SimpleCache(directory, cacheEvictor, StandaloneDatabaseProvider(this))

        player = ExoPlayer.Builder(this, createRendersFactory(), createMediaSourceFactory())
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setUsePlatformDiagnostics(false)
            .build()

        player.repeatMode = when {
            preferences.getBoolean(trackLoopEnabledKey, false) -> Player.REPEAT_MODE_ONE
            preferences.getBoolean(queueLoopEnabledKey, false) -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }

        player.skipSilenceEnabled = preferences.getBoolean(skipSilenceKey, false)
        player.addListener(this)
        player.addAnalyticsListener(playbackStatsListener)

        AudioEffectsStore.attach(this)
        pendingInitialSpeedRestore = 2
        applyAudioEffects()
        applyPlaybackTuning()
        observeAudioEffects()

        coroutineScope.launch(Dispatchers.Main) {
            combine(
                AudioEffectsStore.tuning,
                player.positionAndDurationFlow()
            ) { tuning, (position, duration) ->
                tuning.crossfadeMs to (position to duration)
            }.collect { (crossfadeMs, positionAndDuration) ->
                prefetchUpcomingMediaItem()
                scheduleCrossfadeIfNeeded(crossfadeMs, positionAndDuration.first, positionAndDuration.second)
            }
        }

        maybeRestorePlayerQueue()

        mediaSession = MediaSession(baseContext, "PlayerService")
        mediaSession.setCallback(SessionCallback(player))
        mediaSession.setPlaybackState(stateBuilder.build())
        mediaSession.isActive = true

        coroutineScope.launch {
            isLikedState
                .onEach { withContext(Dispatchers.Main) { updatePlaybackState() } }
                .collect()
        }

        notificationActionReceiver = NotificationActionReceiver(player)

        val filter = IntentFilter().apply {
            addAction(Action.play.value)
            addAction(Action.pause.value)
            addAction(Action.next.value)
            addAction(Action.previous.value)
        }

        ContextCompat.registerReceiver(
            this,
            notificationActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        maybeResumePlaybackWhenDeviceConnected()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.shouldBePlaying) {
            broadCastPendingIntent<NotificationDismissReceiver>().send()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        crossfadeJob?.cancel()
        volumeNormalizationJob?.cancel()
        prefetchJob?.cancel()
        // Flush the listen that is currently playing (e.g. the user closed the app mid-track).
        maybeScrobbleCurrentTrack()
        maybeSavePlayerQueue()

        preferences.unregisterOnSharedPreferenceChangeListener(this)

        player.removeListener(this)
        player.removeAnalyticsListener(playbackStatsListener)
        player.stop()
        player.release()

        // The player is gone: stop the periodic prefetch/crossfade collector and the tuning
        // observers so they cannot touch a released player.
        coroutineScope.cancel()

        unregisterReceiver(notificationActionReceiver)

        mediaSession.isActive = false
        mediaSession.release()
        cache.release()

        loudnessEnhancer?.release()

        super.onDestroy()
    }

    override fun shouldBeInvincible(): Boolean {
        return !player.shouldBePlaying
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        if (bitmapProvider.setDefaultBitmap() && player.currentMediaItem != null) {
            notificationManager?.notify(NOTIFICATION_ID, notification())
        }
        super.onConfigurationChanged(newConfig)
    }

    override fun onPlaybackStatsReady(
        eventTime: AnalyticsListener.EventTime,
        playbackStats: PlaybackStats
    ) {
        val mediaItem =
            eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem

        val totalPlayTimeMs = playbackStats.totalPlayTimeMs

        if (totalPlayTimeMs > 5000) {
            database.query {
                database.incrementTotalPlayTimeMs(mediaItem.mediaId, totalPlayTimeMs)
            }
        }

        if (totalPlayTimeMs > 30000) {
            database.query {
                try {
                    database.insert(
                        Event(
                            songId = mediaItem.mediaId,
                            timestamp = System.currentTimeMillis(),
                            playTime = totalPlayTimeMs
                        )
                    )
                } catch (_: SQLException) {
                }
            }
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        mediaItemState.update { mediaItem }

        if (pendingInitialSpeedRestore > 0) {
            pendingInitialSpeedRestore--
            applyPlaybackTuning()
        }

        // Flush the listen of the item that just ended and start a fresh session, so a repeated
        // track (repeat-one) or a re-queued song can be scrobbled again.
        maybeScrobbleCurrentTrack()
        playbackSessionId = null
        sessionMediaItem = null
        sessionPlayTimeMs = 0L
        sessionDurationMs = C.TIME_UNSET
        sessionScrobbled = false

        // "Stop after this track" sleep timer: pause as soon as the next track begins.
        if (stopAfterTrackState.value) {
            stopAfterTrackState.value = false
            timerJob?.cancel()
            timerJob = null
            coroutineScope.launch(Dispatchers.Main) { player.pause() }
        }

        if (crossfadeActive) {
            crossfadeActive = false
            crossfadeJob?.cancel()
            crossfadeJob = null
            if (audioEffectsProcessor.isFading()) {
                applyCrossfadeTail()
            } else {
                player.volume = volumeBeforeFade
            }
        }

        maybeRecoverPlaybackError()
        maybeNormalizeVolume()
        maybeProcessRadio()

        if (mediaItem == null) {
            bitmapProvider.listener?.invoke(null)
        } else if (mediaItem.mediaMetadata.artworkUri == bitmapProvider.lastUri) {
            bitmapProvider.listener?.invoke(bitmapProvider.lastBitmap)
        }

        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
            updateMediaSessionQueue(player.currentTimeline)
        }
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
            updateMediaSessionQueue(timeline)
        }
    }

    private fun updateMediaSessionQueue(timeline: Timeline) {
        val builder = MediaDescription.Builder()

        val currentMediaItemIndex = player.currentMediaItemIndex
        val lastIndex = timeline.windowCount - 1
        var startIndex = currentMediaItemIndex - 7
        var endIndex = currentMediaItemIndex + 7

        if (startIndex < 0) endIndex -= startIndex

        if (endIndex > lastIndex) {
            startIndex -= (endIndex - lastIndex)
            endIndex = lastIndex
        }

        startIndex = startIndex.coerceAtLeast(0)

        mediaSession.setQueue(
            List(endIndex - startIndex + 1) { index ->
                val mediaItem = timeline.getWindow(index + startIndex, Timeline.Window()).mediaItem
                MediaSession.QueueItem(
                    builder
                        .setMediaId(mediaItem.mediaId)
                        .setTitle(mediaItem.mediaMetadata.title)
                        .setSubtitle(mediaItem.mediaMetadata.artist)
                        .setIconUri(mediaItem.mediaMetadata.artworkUri)
                        .build(),
                    (index + startIndex).toLong()
                )
            }
        )
    }

    private fun maybeRecoverPlaybackError() {
        if (player.playerError != null) player.prepare()
    }

    private fun maybeProcessRadio() {
        val radio = radio ?: return
        if (isProcessingRadio) return

        if (player.mediaItemCount - player.currentMediaItemIndex <= 5) {
            isProcessingRadio = true
            coroutineScope.launch(Dispatchers.Main) {
                try {
                    val items = radio.process()
                    if (items.isNotEmpty()) player.addMediaItems(items)
                } finally {
                    isProcessingRadio = false
                }
            }
        }
    }

    private fun maybeSavePlayerQueue() {
        if (!isPersistentQueueEnabled) return

        val mediaItems = player.currentTimeline.mediaItems
        val mediaItemIndex = player.currentMediaItemIndex
        val mediaItemPosition = player.currentPosition

        preferences.edit()
            .putLong("lastPlaybackPositionMs", mediaItemPosition)
            .apply()

        mediaItems.mapIndexed { index, mediaItem ->
            QueuedMediaItem(
                mediaItem = mediaItem,
                position = if (index == mediaItemIndex) mediaItemPosition else null
            )
        }.let { queuedMediaItems ->
            database.query {
                database.clearQueue()
                database.insert(queuedMediaItems)
            }
        }
    }

    private fun maybeRestorePlayerQueue() {
        if (!isPersistentQueueEnabled) return

        database.query {
            val queuedSong = database.queue()
            database.clearQueue()

            if (queuedSong.isEmpty()) return@query

            val index = queuedSong.indexOfFirst { it.position != null }.coerceAtLeast(0)
            val mediaItems = queuedSong.map { mediaItem ->
                mediaItem.mediaItem.buildUpon()
                    .setUri(mediaItem.mediaItem.mediaId)
                    .setCustomCacheKey(mediaItem.mediaItem.mediaId)
                    .build().apply {
                        mediaMetadata.extras?.putBoolean("isFromPersistentQueue", true)
                    }
            }
            val position = queuedSong[index].position ?: C.TIME_UNSET
            val savedPosition = preferences.getLong("lastPlaybackPositionMs", C.TIME_UNSET)

            // Player/SDK calls have to run on the main thread, but blocking the Room query
            // executor on the main looper with runBlocking(Dispatchers.Main) invited the
            // very ANR/dropped-frame pattern the executor was meant to avoid: hand the work
            // back to the main thread instead.
            coroutineScope.launch(Dispatchers.Main.immediate) {
                applyRestoredQueue(mediaItems, index, position, savedPosition)
            }
        }
    }

    private fun applyRestoredQueue(
        mediaItems: List<MediaItem>,
        index: Int,
        position: Long,
        savedPosition: Long
    ) {
        player.setMediaItems(mediaItems, index, position)
        if (savedPosition != C.TIME_UNSET) player.seekTo(index, savedPosition)
        player.prepare()

        isNotificationStarted = true
        startForegroundService(this@PlayerService, intent<PlayerService>())
        startForeground(NOTIFICATION_ID, notification())
    }

    private fun maybeNormalizeVolume() {
        if (!preferences.getBoolean(volumeNormalizationKey, false)) {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
            loudnessEnhancer = null
            volumeNormalizationJob?.cancel()
            player.volume = 1f
            return
        }

        if (loudnessEnhancer == null) {
            loudnessEnhancer = LoudnessEnhancer(player.audioSessionId)
        }

        player.currentMediaItem?.mediaId?.let { songId ->
            volumeNormalizationJob?.cancel()
            volumeNormalizationJob = coroutineScope.launch(Dispatchers.Main) {
                database.loudnessDb(songId).cancellable().collectLatest { loudnessDb ->
                    try {
                        loudnessEnhancer?.setTargetGain(-((loudnessDb ?: 0f) * 100).toInt() + 500)
                        loudnessEnhancer?.enabled = true
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun maybeShowSongCoverInLockScreen() {
        val bitmap =
            if (isAtLeastAndroid13 || isShowingThumbnailInLockscreen) bitmapProvider.bitmap else null

        metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bitmap)

        if (isAtLeastAndroid13 && player.currentMediaItemIndex == 0) {
            metadataBuilder.putText(
                MediaMetadata.METADATA_KEY_TITLE,
                "${player.mediaMetadata.title} "
            )
        }

        mediaSession.setMetadata(metadataBuilder.build())
    }

    private fun maybeResumePlaybackWhenDeviceConnected() {
        if (preferences.getBoolean(resumePlaybackWhenDeviceConnectedKey, false)) {
            if (audioManager == null) {
                audioManager = getSystemService(AUDIO_SERVICE) as AudioManager?
            }

            audioDeviceCallback = object : AudioDeviceCallback() {
                private fun canPlayMusic(audioDeviceInfo: AudioDeviceInfo): Boolean {
                    if (!audioDeviceInfo.isSink) return false

                    return audioDeviceInfo.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            audioDeviceInfo.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            audioDeviceInfo.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            (isAtLeastAndroid8 && audioDeviceInfo.type == AudioDeviceInfo.TYPE_USB_HEADSET)
                }

                override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                    if (!player.isPlaying && addedDevices.any(::canPlayMusic)) {
                        player.play()
                    }
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) = Unit
            }

            audioManager?.registerAudioDeviceCallback(audioDeviceCallback, handler)

        } else {
            audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
            audioDeviceCallback = null
        }
    }

    private fun sendOpenEqualizerIntent() {
        sendBroadcast(
            Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
        )
    }

    private fun sendCloseEqualizerIntent() {
        sendBroadcast(
            Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
            }
        )
    }

    private fun updatePlaybackState() = coroutineScope.launch {
        playbackStateMutex.withLock {
            withContext(Dispatchers.Main) {
                mediaSession.setPlaybackState(
                    stateBuilder
                        .setState(player.androidPlaybackState, player.currentPosition, 1f)
                        .setBufferedPosition(player.bufferedPosition)
                        .build()
                )
            }
        }
    }

    private val Player.androidPlaybackState: Int
        get() = when (playbackState) {
            Player.STATE_BUFFERING -> if (playWhenReady) PlaybackState.STATE_BUFFERING else PlaybackState.STATE_PAUSED
            Player.STATE_READY -> if (playWhenReady) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            Player.STATE_ENDED -> PlaybackState.STATE_STOPPED
            Player.STATE_IDLE -> PlaybackState.STATE_NONE
            else -> PlaybackState.STATE_NONE
        }

    @Suppress("DEPRECATION")
    override fun onEvents(player: Player, events: Player.Events) {
        if (player.duration != C.TIME_UNSET) {
            mediaSession.setMetadata(
                metadataBuilder
                    .putText(MediaMetadata.METADATA_KEY_TITLE, player.mediaMetadata.title)
                    .putText(MediaMetadata.METADATA_KEY_ARTIST, player.mediaMetadata.artist)
                    .putText(MediaMetadata.METADATA_KEY_ALBUM, player.mediaMetadata.albumTitle)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, player.duration)
                    .build()
            )
        }

        updatePlaybackState()
        trackPlaybackTime()

        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_POSITION_DISCONTINUITY
            )
        ) {
            val notification = notification()

            if (notification == null) {
                isNotificationStarted = false
                makeInvincible(false)
                stopForeground(false)
                sendCloseEqualizerIntent()
                notificationManager?.cancel(NOTIFICATION_ID)
                return
            }

            if (!player.shouldBePlaying) cancelCrossfade()

            if (player.shouldBePlaying && !isNotificationStarted) {
                isNotificationStarted = true
                startForegroundService(this@PlayerService, intent<PlayerService>())
                startForeground(NOTIFICATION_ID, notification)
                makeInvincible(false)
                sendOpenEqualizerIntent()
            } else {
                if (!player.shouldBePlaying) {
                    isNotificationStarted = false
                    stopForeground(false)
                    makeInvincible(true)
                    sendCloseEqualizerIntent()
                }
                notificationManager?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            persistentQueueKey -> if (sharedPreferences != null) {
                isPersistentQueueEnabled =
                    sharedPreferences.getBoolean(key, isPersistentQueueEnabled)
            }

            volumeNormalizationKey -> maybeNormalizeVolume()

            crossfadeDurationKey -> if (preferences.getLong(crossfadeDurationKey, 0L) == 0L) {
                cancelCrossfade()
            }

            resumePlaybackWhenDeviceConnectedKey -> maybeResumePlaybackWhenDeviceConnected()

            isInvincibilityEnabledKey -> if (sharedPreferences != null) {
                isInvincibilityEnabled =
                    sharedPreferences.getBoolean(key, isInvincibilityEnabled)
            }

            skipSilenceKey -> if (sharedPreferences != null) {
                player.skipSilenceEnabled = sharedPreferences.getBoolean(key, false)
            }

            isShowingThumbnailInLockscreenKey -> {
                if (sharedPreferences != null) {
                    isShowingThumbnailInLockscreen = sharedPreferences.getBoolean(key, true)
                }
                maybeShowSongCoverInLockScreen()
            }

            trackLoopEnabledKey, queueLoopEnabledKey -> {
                player.repeatMode = when {
                    preferences.getBoolean(trackLoopEnabledKey, false) -> Player.REPEAT_MODE_ONE
                    preferences.getBoolean(queueLoopEnabledKey, false) -> Player.REPEAT_MODE_ALL
                    else -> Player.REPEAT_MODE_OFF
                }
            }
        }
    }

    private fun observeAudioEffects() {
        coroutineScope.launch(Dispatchers.Main) {
            AudioEffectsStore.equalizer.collect { applyAudioEffects() }
        }
        coroutineScope.launch(Dispatchers.Main) {
            AudioEffectsStore.tuning.collect { applyPlaybackTuning() }
        }
    }

    private fun applyAudioEffects() {
        val state = AudioEffectsStore.equalizer.value
        audioEffectsProcessor.configureEqualizer(
            enabled = state.enabled,
            bandsDb = state.bands.toFloatArray(),
            bassBoostDb = state.bassBoostDb,
            preampDb = state.preampDb
        )
    }

    private fun applyPlaybackTuning() {
        val tuning = AudioEffectsStore.tuning.value
        runCatching {
            player.playbackParameters = PlaybackParameters(tuning.speed, tuning.pitch)
        }
    }

    private fun scheduleCrossfadeIfNeeded(
        crossfadeMs: Long,
        position: Long,
        rawDuration: Long
    ) {
        val crossfadeEnabled = crossfadeMs > 0L &&
                !crossfadeActive &&
                player.repeatMode != Player.REPEAT_MODE_ONE &&
                player.mediaItemCount > 0 &&
                player.hasNextMediaItem()

        if (!crossfadeEnabled) return

        val duration = if (rawDuration != C.TIME_UNSET && rawDuration > 0) rawDuration else 0L
        val fadeMs = crossfadeMs
        val window = 400L

        val shouldStart = if (duration > 0L) {
            val remaining = duration - position
            remaining in 1..(fadeMs + window) && remaining < (duration - 500L)
        } else {
            position > 500L
        }

        if (shouldStart && System.currentTimeMillis() - transitionRequestedAt > 2500L) {
            beginCrossfade(fadeMs)
        }
    }

    /**
     * Resolves the audio URL of the next queue item up front so that both the crossfade handover
     * and the regular next-track transition start without a network round-trip. The resolved URL
     * is stored in the same ring buffer [createDataSourceFactory] already consults, and the whole
     * stream is warmed into the media cache in the background.
     */
    private fun prefetchUpcomingMediaItem() {
        if (player.mediaItemCount == 0 || !player.hasNextMediaItem()) return

        val nextItem = runCatching { player.getMediaItemAt(player.nextMediaItemIndex) }.getOrNull() ?: return
        val mediaId = nextItem.mediaId
        if (mediaId.isBlank() || prefetchedMediaId == mediaId) return

        // A lookup for this item failed recently: do not hammer the API every tick, retry after
        // the backoff instead (the guard above alone would retry on every position tick).
        if (mediaId == prefetchFailedMediaId &&
            System.currentTimeMillis() - prefetchFailedAt < PREFETCH_RETRY_BACKOFF_MS
        ) {
            return
        }

        prefetchedMediaId = mediaId
        prefetchJob?.cancel()
        prefetchJob = coroutineScope.launch(Dispatchers.IO) {
            val resolved = Innertube.player(videoId = mediaId)?.getOrNull()
            val status = resolved?.playabilityStatus?.status
            val format = resolved?.streamingData?.highestQualityFormat
            val url = format?.url

            if (status != "OK" || url == null) {
                // Allow a later tick to retry the lookup, but only after the backoff window.
                prefetchFailedMediaId = mediaId
                prefetchFailedAt = System.currentTimeMillis()
                prefetchedMediaId = null
                return@launch
            }

            ringBuffer.append(mediaId to url.toUri())

            // The next item may not be in the Song table yet (radio/queue items are only inserted
            // when they actually start playing). Format has a foreign key to Song, so inserting it
            // here for a missing song throws SQLiteConstraintException on the Room executor thread,
            // which cannot be caught from the caller. Only cache metadata for songs that exist,
            // and never let a cache failure crash playback.
            database.query {
                try {
                    database.insert(
                        Format(
                            songId = mediaId,
                            itag = format.itag,
                            mimeType = format.mimeType,
                            bitrate = format.bitrate,
                            loudnessDb = resolved.playerConfig?.audioConfig?.normalizedLoudnessDb,
                            contentLength = format.contentLength,
                            lastModified = format.lastModified
                        )
                    )
                } catch (_: SQLException) {
                    // No parent Song row yet; the real insertion happens when the track starts.
                }
            }

            runCatching {
                format.contentLength?.takeIf { it > 0 }?.let { length ->
                    val dataSpec = DataSpec(mediaId.toUri())
                        .buildUpon()
                        .setKey(mediaId)
                        .setPosition(0)
                        .setLength(length)
                        .build()

                    CacheWriter(
                        CacheDataSource.Factory()
                            .setCache(cache)
                            .setUpstreamDataSourceFactory(
                                DefaultHttpDataSource.Factory()
                                    .setConnectTimeoutMs(16000)
                                    .setReadTimeoutMs(8000)
                                    .setUserAgent("Mozilla/5.0 (Windows NT 10.0; rv:91.0) Gecko/20100101 Firefox/91.0")
                            )
                            .createDataSource(),
                        dataSpec,
                        null,
                        null
                    ).cache()
                }
            }
        }
    }

    private fun beginCrossfade(fadeMs: Long) {
        crossfadeActive = true
        transitionRequestedAt = System.currentTimeMillis()
        volumeBeforeFade = player.volume

        crossfadeJob?.cancel()
        crossfadeJob = coroutineScope.launch {
            audioEffectsProcessor.startFadeOut(fadeMs)
            delay(fadeMs / 2)
            if (isActive && crossfadeActive) {
                withContext(Dispatchers.Main) {
                    runCatching { player.seekToNext() }
                }
                audioEffectsProcessor.startFadeIn(fadeMs)
            }
        }
    }

    private fun cancelCrossfade() {
        if (!crossfadeActive) return
        crossfadeActive = false
        crossfadeJob?.cancel()
        crossfadeJob = null
        if (audioEffectsProcessor.isFading()) applyCrossfadeTail()
    }

    private fun applyCrossfadeTail() {
        val fadeMs = AudioEffectsStore.tuning.value.crossfadeMs
        runCatching { player.volume = volumeBeforeFade }
        if (fadeMs > 0L) audioEffectsProcessor.startFadeIn(minOf(fadeMs, 1500L))
    }

    /**
     * Accumulates wall-clock playback time for the item currently playing and submits the listen
     * once the track is paused, stopped, replaced or the service is destroyed. Media3's
     * [PlaybackStatsListener] only reports a finished session when playback stops completely, so
     * scrobbling from its callback missed every track that was skipped, paused or followed by
     * another one.
     */
    private fun trackPlaybackTime() {
        val now = System.currentTimeMillis()
        val mediaItem = player.currentMediaItem
        val sessionId = mediaItem?.mediaId

        if (sessionId != playbackSessionId) {
            maybeScrobbleCurrentTrack()

            playbackSessionId = sessionId
            sessionMediaItem = mediaItem
            sessionPlayTimeMs = 0L
            sessionDurationMs = C.TIME_UNSET
            sessionScrobbled = false
            lastPlaybackEventTimeMs = now
            wasPlayingSinceLastEvent = player.isPlaying
            return
        }

        val elapsed = (now - lastPlaybackEventTimeMs).coerceAtLeast(0L)
        lastPlaybackEventTimeMs = now
        if (wasPlayingSinceLastEvent) sessionPlayTimeMs += elapsed
        wasPlayingSinceLastEvent = player.isPlaying

        if (mediaItem == null) return

        val duration = player.duration
        if (duration != C.TIME_UNSET && duration > 0) sessionDurationMs = duration

        if (!player.isPlaying) maybeScrobbleCurrentTrack()
    }

    private fun maybeScrobbleCurrentTrack() {
        val mediaItem = sessionMediaItem ?: return
        if (sessionScrobbled) return

        val playedMs = sessionPlayTimeMs
        val durationMs = sessionDurationMs

        // Last.fm rule: at least 30 seconds or half of the track, whichever is shorter.
        val knownDurationMs = durationMs.takeIf { it != C.TIME_UNSET } ?: 0L
        if (!shouldScrobble(playedMs, knownDurationMs)) return

        sessionScrobbled = true
        sessionPlayTimeMs = 0L

        val track = ScrobbleTrack(
            artist = mediaItem.mediaMetadata.artist?.toString().orEmpty(),
            title = mediaItem.mediaMetadata.title?.toString().orEmpty(),
            album = mediaItem.mediaMetadata.albumTitle?.toString(),
            durationSeconds = durationMs.takeIf { it != C.TIME_UNSET && it > 0 }
                ?.let { (it / 1000).toInt() }
        )

        // Detached from the service scope: the flush triggered from onDestroy must be allowed to
        // finish even though the service scope is cancelled right after player.release().
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                Scrobbling.scrobble(this@PlayerService, track)
            } catch (_: Throwable) {
                // Scrobbling is best effort and must never interrupt playback.
            }
        }
    }

    override fun notification(): Notification? {
        if (player.currentMediaItem == null) return null

        val playIntent = Action.play.pendingIntent
        val pauseIntent = Action.pause.pendingIntent
        val nextIntent = Action.next.pendingIntent
        val prevIntent = Action.previous.pendingIntent

        val mediaMetadata = player.mediaMetadata

        val builder = NotificationCompat.Builder(applicationContext, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(mediaMetadata.title)
            .setContentText(mediaMetadata.artist)
            .setSubText(player.playerError?.message)
            .setLargeIcon(bitmapProvider.bitmap)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSmallIcon(player.playerError?.let { R.drawable.alert_circle }
                ?: R.drawable.app_icon)
            .setOngoing(false)
            .setContentIntent(
                activityPendingIntent<MainActivity>(
                    flags = PendingIntent.FLAG_UPDATE_CURRENT
                ) { putExtra("expandPlayerBottomSheet", true) })
            .setDeleteIntent(broadCastPendingIntent<NotificationDismissReceiver>())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setShowActionsInCompactView(0, 1, 2)
                    .setMediaSession(MediaSessionCompat.Token.fromToken(mediaSession.sessionToken))
            )
            .addAction(R.drawable.play_skip_back, "Skip back", prevIntent)
            .addAction(
                if (player.shouldBePlaying) R.drawable.pause else R.drawable.play,
                if (player.shouldBePlaying) "Pause" else "Play",
                if (player.shouldBePlaying) pauseIntent else playIntent
            )
            .addAction(R.drawable.play_skip_forward, "Skip forward", nextIntent)

        bitmapProvider.load(mediaMetadata.artworkUri) { bitmap ->
            maybeShowSongCoverInLockScreen()
            notificationManager?.notify(NOTIFICATION_ID, builder.setLargeIcon(bitmap).build())
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        notificationManager = getSystemService()

        if (!isAtLeastAndroid8) return

        notificationManager?.run {
            if (getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
                createNotificationChannel(
                    NotificationChannel(
                        NOTIFICATION_CHANNEL_ID,
                        getString(R.string.now_playing),
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        setSound(null, null)
                        enableLights(false)
                        enableVibration(false)
                    }
                )
            }

            if (getNotificationChannel(SLEEP_TIMER_NOTIFICATION_CHANNEL_ID) == null) {
                createNotificationChannel(
                    NotificationChannel(
                        SLEEP_TIMER_NOTIFICATION_CHANNEL_ID,
                        getString(R.string.sleep_timer),
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        setSound(null, null)
                        enableLights(false)
                        enableVibration(false)
                    }
                )
            }
        }
    }

    private fun createCacheDataSource(): DataSource.Factory {
        return CacheDataSource.Factory().setCache(cache).apply {
            setUpstreamDataSourceFactory(
                DefaultHttpDataSource.Factory()
                    .setConnectTimeoutMs(16000)
                    .setReadTimeoutMs(8000)
                    .setUserAgent("Mozilla/5.0 (Windows NT 10.0; rv:91.0) Gecko/20100101 Firefox/91.0")
            )
        }
    }

    private fun createDataSourceFactory(): DataSource.Factory {
        val chunkLength = 512 * 1024L

        return ResolvingDataSource.Factory(createCacheDataSource()) { dataSpec ->
            val videoId = dataSpec.key ?: error("A key must be set")

            if (cache.isCached(videoId, dataSpec.position, chunkLength)) {
                dataSpec
            } else {
                val cachedUrl = ringBuffer.find(videoId) { it?.first }?.second

                val resolved = when {
                    // A URL pre-resolved and cached by the prefetch job (or an earlier chunk).
                    cachedUrl != null -> dataSpec.withUri(cachedUrl)
                    else -> {
                        val urlResult = runBlocking(Dispatchers.IO) {
                            Innertube.player(videoId = videoId)
                        }?.mapCatching { body ->
                            if (body.videoDetails?.videoId != videoId) {
                                throw VideoIdMismatchException()
                            }

                            when (val status = body.playabilityStatus?.status) {
                                "OK" -> body.streamingData?.highestQualityFormat?.let { format ->
                                    val mediaItem = runBlocking(Dispatchers.Main) {
                                        player.findNextMediaItemById(videoId)
                                    }

                                    if (mediaItem?.mediaMetadata?.extras?.getString("durationText") == null) {
                                        format.approxDurationMs?.div(1000)
                                            ?.let(DateUtils::formatElapsedTime)?.removePrefix("0")
                                            ?.let { durationText ->
                                                mediaItem?.mediaMetadata?.extras?.putString(
                                                    "durationText",
                                                    durationText
                                                )
                                                database.updateDurationText(videoId, durationText)
                                            }
                                    }

                                    database.query {
                                        try {
                                            mediaItem?.let(database::insert)

                                            database.insert(
                                                Format(
                                                    songId = videoId,
                                                    itag = format.itag,
                                                    mimeType = format.mimeType,
                                                    bitrate = format.bitrate,
                                                    loudnessDb = body.playerConfig?.audioConfig?.normalizedLoudnessDb,
                                                    contentLength = format.contentLength,
                                                    lastModified = format.lastModified
                                                )
                                            )
                                        } catch (_: SQLException) {
                                            // Metadata caching must never take playback down.
                                        }
                                    }

                                    format.url
                                } ?: throw PlayableFormatNotFoundException()

                                "UNPLAYABLE" -> throw UnplayableException()
                                "LOGIN_REQUIRED" -> throw LoginRequiredException()
                                else -> throw PlaybackException(
                                    status,
                                    null,
                                    PlaybackException.ERROR_CODE_REMOTE_ERROR
                                )
                            }
                        }

                        urlResult?.getOrThrow()?.let { url ->
                            ringBuffer.append(videoId to url.toUri())
                            dataSpec.withUri(url.toUri())
                        } ?: throw PlaybackException(
                            null,
                            urlResult?.exceptionOrNull(),
                            PlaybackException.ERROR_CODE_REMOTE_ERROR
                        )
                    }
                }

                resolved.subrange(dataSpec.uriPositionOffset, chunkLength)
            }
        }
    }

    private fun createMediaSourceFactory(): MediaSource.Factory {
        return DefaultMediaSourceFactory(createDataSourceFactory(), DefaultExtractorsFactory())
    }

    private fun createRendersFactory(): RenderersFactory {
        val audioSink = DefaultAudioSink.Builder(applicationContext)
            .setAudioOutputProvider(
                AudioTrackAudioOutputProvider.Builder(applicationContext).build()
            )
            .setAudioProcessorChain(
                DefaultAudioProcessorChain(
                    arrayOf(audioEffectsProcessor),
                    SilenceSkippingAudioProcessor(2_000_000, 0.01f, 2_000_000, 0, 256),
                    SonicAudioProcessor()
                )
            )
            .build()

        return RenderersFactory { handler: Handler?, _, audioListener: AudioRendererEventListener?, _, _ ->
            arrayOf(
                MediaCodecAudioRenderer(
                    this,
                    MediaCodecSelector.DEFAULT,
                    handler,
                    audioListener,
                    audioSink
                )
            )
        }
    }

    inner class Binder : AndroidBinder() {
        val player: ExoPlayer
            get() = this@PlayerService.player

        val cache: Cache
            get() = this@PlayerService.cache

        val mediaSession
            get() = this@PlayerService.mediaSession

        val sleepTimerMillisLeft: StateFlow<Long?>?
            get() = timerJob?.millisLeft

        val stopAfterTrackRequested: StateFlow<Boolean>
            get() = stopAfterTrackState

        fun setStopAfterTrack(enabled: Boolean) {
            stopAfterTrackState.value = enabled
        }

        fun consumeStopAfterTrack() {
            if (stopAfterTrackState.value) {
                stopAfterTrackState.value = false
                timerJob?.cancel()
                timerJob = null
                player.pause()
            }
        }

        private var radioJob: Job? = null

        var isLoadingRadio by mutableStateOf(false)
            private set

        fun startSleepTimer(delayMillis: Long) {
            timerJob?.cancel()

            timerJob = coroutineScope.timer(delayMillis) {
                val notification = NotificationCompat
                    .Builder(this@PlayerService, SLEEP_TIMER_NOTIFICATION_CHANNEL_ID)
                    .setContentTitle(getString(R.string.sleep_timer_ended))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(true)
                    .setSmallIcon(R.drawable.app_icon)
                    .build()

                notificationManager?.notify(SLEEP_TIMER_NOTIFICATION_ID, notification)

                stopSelf()
                exitProcess(0)
            }
        }

        fun cancelSleepTimer() {
            timerJob?.cancel()
            timerJob = null
        }

        fun setupRadio(endpoint: NavigationEndpoint.Endpoint.Watch?) =
            startRadio(endpoint = endpoint, justAdd = true)

        fun playRadio(endpoint: NavigationEndpoint.Endpoint.Watch?) =
            startRadio(endpoint = endpoint, justAdd = false)

        private fun startRadio(endpoint: NavigationEndpoint.Endpoint.Watch?, justAdd: Boolean) {
            radioJob?.cancel()
            radio = null
            YouTubeRadio(
                endpoint?.videoId,
                endpoint?.playlistId,
                endpoint?.playlistSetVideoId,
                endpoint?.params
            ).let {
                isLoadingRadio = true
                radioJob = coroutineScope.launch(Dispatchers.Main) {
                    if (justAdd) {
                        player.addMediaItems(it.process().drop(1))
                    } else {
                        player.forcePlayFromBeginning(it.process())
                    }
                    radio = it
                    isLoadingRadio = false
                }
            }
        }

        fun stopRadio() {
            isLoadingRadio = false
            radioJob?.cancel()
            radio = null
        }

        fun playFromSearch(query: String) {
            coroutineScope.launch {
                Innertube.searchPage(
                    query = query,
                    params = Innertube.SearchFilter.Song.value,
                    fromMusicShelfRendererContent = Innertube.SongItem.Companion::from
                )
            }
        }
    }

    private fun likeAction() = mediaItemState.value?.let { mediaItem ->
        database.query {
            runCatching {
                database.like(
                    songId = mediaItem.mediaId,
                    likedAt = if (isLikedState.value) null else System.currentTimeMillis()
                )
            }
        }
    }

    private fun play() {
        if (player.playerError != null) player.prepare()
        else if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition(0)
        else player.play()
    }

    private inner class SessionCallback(private val player: Player) : MediaSession.Callback() {
        override fun onPlay() = play()
        override fun onPause() = player.pause()
        override fun onSkipToPrevious() = runCatching(player::forceSeekToPrevious).let { }
        override fun onSkipToNext() = runCatching(player::forceSeekToNext).let { }
        override fun onSeekTo(pos: Long) = player.seekTo(pos)
        override fun onStop() = player.pause()
        override fun onRewind() = player.seekToDefaultPosition()
        override fun onSkipToQueueItem(id: Long) =
            runCatching { player.seekToDefaultPosition(id.toInt()) }.let { }

        override fun onPlayFromSearch(query: String?, extras: Bundle?) {
            if (query.isNullOrBlank()) return
            binder.playFromSearch(query)
        }

        override fun onCustomAction(action: String, extras: Bundle?) {
            super.onCustomAction(action, extras)
            if (action == FAVORITE_ACTION) likeAction()
        }
    }

    private inner class NotificationActionReceiver(private val player: Player) :
        BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Action.pause.value -> player.pause()
                Action.play.value -> play()
                Action.next.value -> player.forceSeekToNext()
                Action.previous.value -> player.forceSeekToPrevious()
            }
        }
    }

    class NotificationDismissReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            context.stopService(context.intent<PlayerService>())
        }
    }

    @JvmInline
    private value class Action(val value: String) {
        context(context: Context)
        val pendingIntent: PendingIntent
            get() = PendingIntent.getBroadcast(
                context,
                100,
                Intent(value).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT.or(PendingIntent.FLAG_IMMUTABLE)
            )

        companion object {
            val pause = Action("com.github.musicyou.pause")
            val play = Action("com.github.musicyou.play")
            val next = Action("com.github.musicyou.next")
            val previous = Action("com.github.musicyou.previous")
        }
    }

    private companion object {
        const val NOTIFICATION_ID = 1001
        const val NOTIFICATION_CHANNEL_ID = "default_channel_id"

        const val SLEEP_TIMER_NOTIFICATION_ID = 1002
        const val SLEEP_TIMER_NOTIFICATION_CHANNEL_ID = "sleep_timer_channel_id"

        const val FAVORITE_ACTION = "FAVORITE"

        /** How long a failed next-track prefetch waits before being retried. */
        const val PREFETCH_RETRY_BACKOFF_MS = 15_000L
    }
}