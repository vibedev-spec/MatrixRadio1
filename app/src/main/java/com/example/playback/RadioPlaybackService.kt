package com.example.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.model.PlaybackStatus
import com.example.model.PlaybackUiState
import com.example.model.RadioGenre
import com.example.model.RadioStation
import com.example.model.TrackInfo
import com.example.model.TrackMetadataParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared in-process state bridge between RadioPlaybackService and UI ViewModel.
 * Exposes live ICY metadata, stream status, latency, and session track history.
 */
object RadioPlaybackBridge {
  private val _state = MutableStateFlow(PlaybackUiState())
  val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

  private var onNewTrackDetected: ((TrackInfo) -> Unit)? = null

  fun setOnNewTrackDetected(callback: ((TrackInfo) -> Unit)?) {
    onNewTrackDetected = callback
  }

  fun updateStatus(status: PlaybackStatus, errorMessage: String? = null) {
    _state.update { it.copy(status = status, errorMessage = errorMessage) }
  }

  fun updateStation(station: RadioStation?) {
    _state.update { current ->
      if (current.currentStation?.id == station?.id) return@update current
      current.copy(
        currentStation = station,
        currentTrack = TrackMetadataParser.parse(null, station),
        errorMessage = null,
      )
    }
  }

  fun updateTrackFromIcy(rawTitle: String?, station: RadioStation?) {
    val parsed = TrackMetadataParser.parse(rawTitle, station)
    var isFresh = false
    _state.update { current ->
      val isSame = current.currentTrack.uniqueKey == parsed.uniqueKey
      val nextHistory = if (parsed.hasTrackTitle && !isSame &&
        current.sessionHistory.none { it.uniqueKey == parsed.uniqueKey }
      ) {
        isFresh = true
        (listOf(parsed) + current.sessionHistory).take(40)
      } else {
        current.sessionHistory
      }
      current.copy(
        currentTrack = if (parsed.rawTitle.isNotBlank() || !current.currentTrack.hasTrackTitle) parsed else current.currentTrack,
        sessionHistory = nextHistory,
      )
    }
    if (isFresh) {
      onNewTrackDetected?.invoke(parsed)
    }
  }

  fun updateMuted(muted: Boolean) {
    _state.update { it.copy(isMuted = muted) }
  }

  fun updateSleepTimer(minutesRemaining: Int?) {
    _state.update { it.copy(sleepTimerMinutesRemaining = minutesRemaining) }
  }

  fun updateLatency(latencyMs: Int?) {
    _state.update { it.copy(signalLatencyMs = latencyMs) }
  }
}

class RadioPlaybackService : MediaSessionService() {

  private var mediaSession: MediaSession? = null
  private var player: ExoPlayer? = null
  private var bufferStartTimeMs: Long = 0L

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    ensureNotificationChannel()

    val httpDataSourceFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(10_000)
      .setReadTimeoutMs(15_000)
      .setUserAgent("MatrixRadio/1.0 (Android; ExoPlayer)")
      .setDefaultRequestProperties(mapOf("Icy-MetaData" to "1"))

    val audioAttributes = AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
      .build()

    val exoPlayer = ExoPlayer.Builder(this)
      .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory))
      .setAudioAttributes(audioAttributes, true)
      .setHandleAudioBecomingNoisy(true)
      .setWakeMode(C.WAKE_MODE_NETWORK)
      .build()

    exoPlayer.addListener(playerListener)
    player = exoPlayer

    val openAppIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val sessionActivityPendingIntent = PendingIntent.getActivity(
      this,
      1001,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
      .setChannelId(CHANNEL_ID)
      .setNotificationId(NOTIFICATION_ID)
      .build()
      .apply {
        setSmallIcon(R.drawable.ic_stat_radio)
      }
    setMediaNotificationProvider(notificationProvider)

    mediaSession = MediaSession.Builder(this, exoPlayer)
      .setSessionActivity(sessionActivityPendingIntent)
      .build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val activePlayer = mediaSession?.player
    if (activePlayer == null || !activePlayer.playWhenReady || activePlayer.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    player?.removeListener(playerListener)
    mediaSession?.run {
      this.player.release()
      release()
      mediaSession = null
    }
    player = null
    super.onDestroy()
  }

  private fun ensureNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val channel = NotificationChannel(
        CHANNEL_ID,
        getString(R.string.notification_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = getString(R.string.notification_channel_desc)
        setShowBadge(false)
      }
      manager?.createNotificationChannel(channel)
    }
  }

  private fun stationFromMediaItem(item: MediaItem?): RadioStation? {
    if (item == null) return null
    val extras = item.mediaMetadata.extras ?: return null
    val streamUrl = extras.getString(EXTRA_STREAM_URL) ?: item.localConfiguration?.uri?.toString() ?: return null
    val genreName = extras.getString(EXTRA_GENRE_ENUM) ?: RadioGenre.DANCE.name
    val genre = runCatching { RadioGenre.valueOf(genreName) }.getOrDefault(RadioGenre.DANCE)
    return RadioStation(
      id = item.mediaId,
      name = extras.getString(EXTRA_STATION_NAME) ?: item.mediaMetadata.artist?.toString().orEmpty(),
      streamUrl = streamUrl,
      genre = genre,
      country = extras.getString(EXTRA_COUNTRY) ?: "NET",
      bitrateKbps = extras.getInt(EXTRA_BITRATE, 128),
      codec = extras.getString(EXTRA_CODEC) ?: "MP3",
      faviconUrl = extras.getString(EXTRA_FAVICON).orEmpty(),
      tags = extras.getString(EXTRA_TAGS).orEmpty(),
      isCurated = extras.getBoolean(EXTRA_CURATED, true),
    )
  }

  private fun updateNotificationMetadata(rawTitle: String, station: RadioStation) {
    val activePlayer = player ?: return
    val currentIndex = activePlayer.currentMediaItemIndex
    val currentItem = activePlayer.currentMediaItem ?: return
    if (currentIndex < 0) return

    val parsed = TrackMetadataParser.parse(rawTitle, station)
    val updatedExtras = Bundle(currentItem.mediaMetadata.extras ?: Bundle()).apply {
      putString(EXTRA_LAST_TRACK_TITLE, rawTitle)
    }
    val updatedMetadata = currentItem.mediaMetadata.buildUpon()
      .setTitle(parsed.displayTitle)
      .setArtist("${station.name} • ${station.genre.label}")
      .setAlbumTitle(station.name)
      .setStation(station.name)
      .setSubtitle(parsed.displayArtist)
      .setExtras(updatedExtras)
      .build()

    val updatedItem = currentItem.buildUpon()
      .setMediaMetadata(updatedMetadata)
      .build()
    // Avoid resetting playback when metadata updates; update UI bridge directly and session via playlist metadata if supported
    if (updatedItem.mediaMetadata.title != currentItem.mediaMetadata.title) {
      // Only update playlist item metadata cleanly without re-preparing
      try {
        activePlayer.replaceMediaItem(currentIndex, updatedItem)
      } catch (_: Exception) {
        // Ignore if index shifted during station switch
      }
    }
  }

  private val playerListener = object : Player.Listener {
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
      val station = stationFromMediaItem(mediaItem)
      RadioPlaybackBridge.updateStation(station)
      bufferStartTimeMs = System.currentTimeMillis()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
      val isPlaying = player?.playWhenReady == true
      when (playbackState) {
        Player.STATE_BUFFERING -> {
          if (bufferStartTimeMs == 0L) bufferStartTimeMs = System.currentTimeMillis()
          RadioPlaybackBridge.updateStatus(PlaybackStatus.BUFFERING)
        }
        Player.STATE_READY -> {
          if (bufferStartTimeMs > 0L) {
            val latency = (System.currentTimeMillis() - bufferStartTimeMs).toInt().coerceIn(20, 9999)
            RadioPlaybackBridge.updateLatency(latency)
            bufferStartTimeMs = 0L
          }
          RadioPlaybackBridge.updateStatus(
            if (isPlaying) PlaybackStatus.PLAYING else PlaybackStatus.PAUSED
          )
        }
        Player.STATE_ENDED -> {
          RadioPlaybackBridge.updateStatus(PlaybackStatus.STOPPED)
        }
        Player.STATE_IDLE -> {
          val currentStatus = RadioPlaybackBridge.state.value.status
          if (currentStatus != PlaybackStatus.ERROR) {
            RadioPlaybackBridge.updateStatus(PlaybackStatus.IDLE)
          }
        }
      }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
      val activePlayer = player ?: return
      if (isPlaying) {
        RadioPlaybackBridge.updateStatus(PlaybackStatus.PLAYING)
      } else if (activePlayer.playbackState == Player.STATE_READY) {
        RadioPlaybackBridge.updateStatus(PlaybackStatus.PAUSED)
      }
    }

    @OptIn(UnstableApi::class)
    override fun onMetadata(metadata: Metadata) {
      val station = stationFromMediaItem(player?.currentMediaItem) ?: RadioPlaybackBridge.state.value.currentStation
      for (i in 0 until metadata.length()) {
        val entry = metadata.get(i)
        if (entry is IcyInfo) {
          val title = entry.title
          if (!title.isNullOrBlank()) {
            RadioPlaybackBridge.updateTrackFromIcy(title, station)
            if (station != null) {
              updateNotificationMetadata(title, station)
            }
          }
        }
      }
    }

    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
      val station = stationFromMediaItem(player?.currentMediaItem) ?: RadioPlaybackBridge.state.value.currentStation
      val candidate = mediaMetadata.title?.toString()?.trim()
      if (!candidate.isNullOrBlank() &&
        !candidate.equals(station?.name, ignoreCase = true) &&
        candidate != RadioPlaybackBridge.state.value.currentTrack.displayTitle
      ) {
        RadioPlaybackBridge.updateTrackFromIcy(candidate, station)
      }
    }

    override fun onPlayerError(error: PlaybackException) {
      bufferStartTimeMs = 0L
      val friendlyMsg = when {
        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
          error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
          "Signal lost. Check network or switch stream."
        error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
          "Station server unavailable (HTTP error)."
        else -> "Stream decode failed. Try another station."
      }
      RadioPlaybackBridge.updateStatus(PlaybackStatus.ERROR, friendlyMsg)
    }
  }

  companion object {
    const val CHANNEL_ID = "matrixradio_playback_channel"
    const val NOTIFICATION_ID = 4201
    const val EXTRA_STATION_NAME = "extra_station_name"
    const val EXTRA_STREAM_URL = "extra_stream_url"
    const val EXTRA_GENRE_ENUM = "extra_genre_enum"
    const val EXTRA_COUNTRY = "extra_country"
    const val EXTRA_BITRATE = "extra_bitrate"
    const val EXTRA_CODEC = "extra_codec"
    const val EXTRA_FAVICON = "extra_favicon"
    const val EXTRA_TAGS = "extra_tags"
    const val EXTRA_CURATED = "extra_curated"
    const val EXTRA_LAST_TRACK_TITLE = "extra_last_track_title"

    fun buildMediaItem(station: RadioStation): MediaItem {
      val extras = Bundle().apply {
        putString(EXTRA_STATION_NAME, station.name)
        putString(EXTRA_STREAM_URL, station.streamUrl)
        putString(EXTRA_GENRE_ENUM, station.genre.name)
        putString(EXTRA_COUNTRY, station.country)
        putInt(EXTRA_BITRATE, station.bitrateKbps)
        putString(EXTRA_CODEC, station.codec)
        putString(EXTRA_FAVICON, station.faviconUrl)
        putString(EXTRA_TAGS, station.tags)
        putBoolean(EXTRA_CURATED, station.isCurated)
      }
      val metadata = MediaMetadata.Builder()
        .setTitle(station.name)
        .setArtist("${station.genre.label} • ${station.bitrateKbps} kbps")
        .setAlbumTitle(station.name)
        .setStation(station.name)
        .setGenre(station.genre.label)
        .setExtras(extras)
        .build()

      return MediaItem.Builder()
        .setMediaId(station.id)
        .setUri(station.streamUrl)
        .setMediaMetadata(metadata)
        .build()
    }
  }
}
