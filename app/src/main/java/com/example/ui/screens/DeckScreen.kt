package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PlaybackStatus
import com.example.model.PlaybackUiState
import com.example.model.TrackInfo
import com.example.ui.components.MatrixBadge
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.SpectrumVisualizer
import com.example.ui.theme.LocalMatrixExtras

@Composable
fun DeckScreen(
  playbackState: PlaybackUiState,
  savedCount: Int,
  onTogglePlayPause: () -> Unit,
  onStop: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onToggleMute: () -> Unit,
  onSaveCurrentTrack: () -> Unit,
  onSaveHistoryTrack: (TrackInfo) -> Unit,
  onCopyTrack: (String) -> Unit,
  onSetSleepTimer: (Int?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extras = LocalMatrixExtras.current
  val station = playbackState.currentStation
  val track = playbackState.currentTrack
  val isPlaying = playbackState.status == PlaybackStatus.PLAYING
  val isBuffering = playbackState.status == PlaybackStatus.BUFFERING
  var sleepMenuExpanded by remember { mutableStateOf(false) }

  val rotationTransition = rememberInfiniteTransition(label = "deck_spin")
  val spinAngle by rotationTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 18000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "spin_angle",
  )

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("deck_screen"),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Telemetry Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val statusLabel = when (playbackState.status) {
          PlaybackStatus.PLAYING -> "● ON AIR"
          PlaybackStatus.BUFFERING -> "◌ BUFFERING"
          PlaybackStatus.PAUSED -> "❚❚ PAUSED"
          PlaybackStatus.STOPPED -> "■ STANDBY"
          PlaybackStatus.ERROR -> "▲ ERROR"
          PlaybackStatus.IDLE -> "○ READY"
        }
        MatrixBadge(
          text = statusLabel,
          color = if (playbackState.status == PlaybackStatus.ERROR) MaterialTheme.colorScheme.error else extras.glowPrimary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          playbackState.signalLatencyMs?.let { ms ->
            MatrixBadge(text = "${ms}ms", color = extras.glowAccent)
          }
          playbackState.sleepTimerMinutesRemaining?.let { mins ->
            MatrixBadge(text = "SLEEP ${mins}m", color = extras.glowAccent)
          }
          MatrixBadge(text = "LOG: $savedCount", color = extras.glowPrimary)
        }
      }
    }

    // Main Oscilloscope Disc Card
    item {
      MatrixGlassCard(
        highlighted = isPlaying,
        cornerRadius = 22.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier = Modifier
              .size(210.dp)
              .clip(CircleShape)
              .background(extras.voidBg)
              .padding(6.dp)
              .clip(CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(id = R.drawable.img_matrix_deck_art),
              contentDescription = stringResource(R.string.cd_deck_art),
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .graphicsLayer {
                  rotationZ = if (isPlaying) spinAngle else 0f
                },
            )
            if (isBuffering) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(extras.voidBg.copy(alpha = 0.52f)),
                contentAlignment = Alignment.Center,
              ) {
                CircularProgressIndicator(
                  color = extras.glowPrimary,
                  strokeWidth = 3.dp,
                  modifier = Modifier.size(44.dp),
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(18.dp))

          // Spectrum visualizer
          SpectrumVisualizer(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            barCount = 26,
            modifier = Modifier
              .fillMaxWidth()
              .height(42.dp),
          )

          Spacer(modifier = Modifier.height(16.dp))

          // Track metadata
          Text(
            text = track.displayTitle,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = extras.glowPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = track.displayArtist,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(modifier = Modifier.height(10.dp))

          if (station != null) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              MatrixBadge(text = station.genre.label.uppercase(), color = extras.glowAccent)
              MatrixBadge(text = "${station.codec} ${station.bitrateKbps} kbps", color = extras.glowPrimary)
              MatrixBadge(text = station.country, color = extras.glowAccent)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = station.name,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          playbackState.errorMessage?.let { err ->
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            ) {
              Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }

    // Transport Controls
    item {
      MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp, horizontal = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onToggleMute,
              modifier = Modifier.testTag("deck_mute_button"),
            ) {
              Icon(
                imageVector = if (playbackState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = stringResource(R.string.cd_mute),
                tint = if (playbackState.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
              )
            }

            IconButton(
              onClick = onPrevious,
              modifier = Modifier.testTag("deck_prev_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.cd_previous),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(34.dp),
              )
            }

            // Central Play/Pause orb
            Surface(
              modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .clickable(onClick = onTogglePlayPause)
                .testTag("deck_play_pause_button"),
              shape = CircleShape,
              color = extras.glowPrimary,
              border = BorderStroke(2.dp, extras.glowAccent),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isPlaying || isBuffering) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                  tint = Color(0xFF021205),
                  modifier = Modifier.size(38.dp),
                )
              }
            }

            IconButton(
              onClick = onNext,
              modifier = Modifier.testTag("deck_next_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.cd_next),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(34.dp),
              )
            }

            Box {
              IconButton(
                onClick = { sleepMenuExpanded = true },
                modifier = Modifier.testTag("deck_sleep_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Timer,
                  contentDescription = stringResource(R.string.cd_sleep_timer),
                  tint = if (playbackState.sleepTimerMinutesRemaining != null) extras.glowPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(24.dp),
                )
              }
              DropdownMenu(
                expanded = sleepMenuExpanded,
                onDismissRequest = { sleepMenuExpanded = false },
                containerColor = extras.voidBg,
              ) {
                listOf(null to "Timer Off", 15 to "15 Minutes", 30 to "30 Minutes", 60 to "60 Minutes", 90 to "90 Minutes").forEach { (mins, label) ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (playbackState.sleepTimerMinutesRemaining == mins) extras.glowPrimary else MaterialTheme.colorScheme.onSurface,
                      )
                    },
                    onClick = {
                      sleepMenuExpanded = false
                      onSetSleepTimer(mins)
                    },
                  )
                }
              }
            }
          }

          // Primary Save Track to .TXT CTA + Stop + Copy
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Button(
              onClick = onSaveCurrentTrack,
              modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .testTag("deck_save_track_button"),
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = extras.glowPrimary.copy(alpha = 0.22f),
                contentColor = extras.glowPrimary,
              ),
              border = BorderStroke(1.2.dp, extras.glowPrimary),
            ) {
              Icon(
                imageVector = Icons.Rounded.BookmarkAdd,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "SAVE TRACK TO .TXT",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = extras.cardGlass,
              border = BorderStroke(1.dp, extras.cardBorder),
            ) {
              IconButton(
                onClick = {
                  val summary = buildString {
                    append(track.displayTitle)
                    if (track.artist.isNotBlank()) append(" — ${track.artist}")
                    if (station != null) append(" [${station.name} | ${station.genre.label}]")
                  }
                  onCopyTrack(summary)
                },
                modifier = Modifier.testTag("deck_copy_track_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = stringResource(R.string.cd_copy),
                  tint = extras.glowAccent,
                  modifier = Modifier.size(20.dp),
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = extras.cardGlass,
              border = BorderStroke(1.dp, extras.cardBorder),
            ) {
              IconButton(
                onClick = onStop,
                modifier = Modifier.testTag("deck_stop_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Stop,
                  contentDescription = stringResource(R.string.cd_stop),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
          }
        }
      }
    }

    // Live Session Stream History
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.History,
          contentDescription = null,
          tint = extras.glowPrimary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "SESSION STREAM INTERCEPT",
          style = MaterialTheme.typography.labelLarge,
          color = extras.glowAccent,
        )
      }
    }

    if (playbackState.sessionHistory.isEmpty()) {
      item {
        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Live ICY track titles will appear automatically as stations broadcast them. You can also save the current station signal anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(playbackState.sessionHistory, key = { "${it.uniqueKey}_${it.detectedAtMillis}" }) { item ->
        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${item.displayArtist} • ${item.stationName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = { onSaveHistoryTrack(item) },
              modifier = Modifier.testTag("history_save_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.BookmarkAdd,
                contentDescription = stringResource(R.string.cd_save_track),
                tint = extras.glowPrimary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}
