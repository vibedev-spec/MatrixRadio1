package com.example.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.PlaybackStatus
import com.example.model.RadioStation
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors

class RadioControllerManager(private val context: Context) {
  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var controller: MediaController? = null
  private var pendingAction: ((MediaController) -> Unit)? = null
  private var isMuted = false

  fun connect() {
    if (controllerFuture != null) return
    val token = SessionToken(context, ComponentName(context, RadioPlaybackService::class.java))
    val future = MediaController.Builder(context, token).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        runCatching { future.get() }.onSuccess { mc ->
          controller = mc
          pendingAction?.invoke(mc)
          pendingAction = null
        }
      },
      MoreExecutors.directExecutor(),
    )
  }

  private fun withController(action: (MediaController) -> Unit) {
    val active = controller
    if (active != null) {
      action(active)
    } else {
      pendingAction = action
      connect()
    }
  }

  fun playStation(station: RadioStation, playlist: List<RadioStation>) {
    RadioPlaybackBridge.updateStation(station)
    RadioPlaybackBridge.updateStatus(PlaybackStatus.BUFFERING)
    val ordered = playlist.ifEmpty { listOf(station) }
    val targetIndex = ordered.indexOfFirst { it.id == station.id }.takeIf { it >= 0 } ?: 0
    val mediaItems = ordered.map { RadioPlaybackService.buildMediaItem(it) }

    withController { mc ->
      mc.setMediaItems(mediaItems, targetIndex, 0L)
      mc.volume = if (isMuted) 0f else 1f
      mc.prepare()
      mc.play()
    }
  }

  fun togglePlayPause() {
    withController { mc ->
      if (mc.isPlaying || mc.playbackState == androidx.media3.common.Player.STATE_BUFFERING) {
        mc.pause()
      } else {
        if (mc.mediaItemCount > 0) {
          mc.prepare()
          mc.play()
        }
      }
    }
  }

  fun stop() {
    withController { mc ->
      mc.stop()
      RadioPlaybackBridge.updateStatus(PlaybackStatus.STOPPED)
    }
  }

  fun nextStation(fallbackList: List<RadioStation>) {
    withController { mc ->
      if (mc.hasNextMediaItem()) {
        mc.seekToNextMediaItem()
        mc.prepare()
        mc.play()
      } else if (fallbackList.isNotEmpty()) {
        playStation(fallbackList.first(), fallbackList)
      }
    }
  }

  fun previousStation(fallbackList: List<RadioStation>) {
    withController { mc ->
      if (mc.hasPreviousMediaItem()) {
        mc.seekToPreviousMediaItem()
        mc.prepare()
        mc.play()
      } else if (fallbackList.isNotEmpty()) {
        playStation(fallbackList.last(), fallbackList)
      }
    }
  }

  fun toggleMute() {
    isMuted = !isMuted
    RadioPlaybackBridge.updateMuted(isMuted)
    controller?.volume = if (isMuted) 0f else 1f
  }

  fun release() {
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
    controller = null
    pendingAction = null
  }
}
