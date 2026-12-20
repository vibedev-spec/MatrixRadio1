package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PlaybackStatus
import com.example.model.PlaybackUiState
import com.example.ui.theme.LocalMatrixExtras
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun MatrixGlassCard(
  modifier: Modifier = Modifier,
  highlighted: Boolean = false,
  cornerRadius: Dp = 14.dp,
  content: @Composable () -> Unit,
) {
  val extras = LocalMatrixExtras.current
  val borderColor = if (highlighted) extras.glowPrimary.copy(alpha = 0.85f) else extras.cardBorder
  val bgColor = if (highlighted) extras.glowDim.copy(alpha = 0.24f) else extras.cardGlass
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(cornerRadius),
    color = bgColor,
    border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, borderColor),
    tonalElevation = 0.dp,
  ) {
    content()
  }
}

@Composable
fun MatrixBadge(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = LocalMatrixExtras.current.glowPrimary,
  backgroundAlpha: Float = 0.16f,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = color.copy(alpha = backgroundAlpha),
    border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
    )
  }
}

@Composable
fun LiveEqualizerBars(
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
  barCount: Int = 4,
  barColor: Color = LocalMatrixExtras.current.glowPrimary,
) {
  val transition = rememberInfiniteTransition(label = "eq_bars")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "eq_phase",
  )

  Canvas(modifier = modifier) {
    val gap = 3.dp.toPx()
    val totalGap = gap * (barCount - 1)
    val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
    for (i in 0 until barCount) {
      val fraction = if (isPlaying) {
        0.25f + 0.72f * abs(sin(phase * (1f + i * 0.28f) + i * 1.15f))
      } else {
        0.2f
      }
      val barHeight = size.height * fraction
      drawRoundRect(
        color = barColor,
        topLeft = Offset(x = i * (barWidth + gap), y = size.height - barHeight),
        size = Size(width = barWidth, height = barHeight),
        cornerRadius = CornerRadius(2f, 2f),
      )
    }
  }
}

@Composable
fun SpectrumVisualizer(
  isPlaying: Boolean,
  isBuffering: Boolean,
  modifier: Modifier = Modifier,
  barCount: Int = 28,
) {
  val extras = LocalMatrixExtras.current
  val transition = rememberInfiniteTransition(label = "spectrum")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1800, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "spectrum_phase",
  )

  Canvas(modifier = modifier) {
    val gap = 3.dp.toPx()
    val totalGap = gap * (barCount - 1)
    val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
    val centerIndex = barCount / 2f

    for (i in 0 until barCount) {
      val dist = abs(i - centerIndex) / centerIndex
      val envelope = (1f - dist * 0.65f).coerceIn(0.2f, 1f)
      val hFraction = when {
        isPlaying -> {
          val wave = abs(sin(phase * 1.5f + i * 0.45f)) * 0.55f +
            abs(sin(phase * 2.7f - i * 0.8f)) * 0.35f + 0.1f
          (wave * envelope).coerceIn(0.12f, 1f)
        }
        isBuffering -> {
          (0.18f + 0.4f * abs(sin(phase * 2f - i * 0.3f))).coerceIn(0.12f, 0.7f)
        }
        else -> (0.08f + 0.08f * envelope)
      }
      val barH = size.height * hFraction
      val topY = (size.height - barH) / 2f
      drawRoundRect(
        brush = Brush.verticalGradient(
          colors = listOf(extras.glowAccent, extras.glowPrimary, extras.glowDim),
          startY = topY,
          endY = topY + barH,
        ),
        topLeft = Offset(i * (barWidth + gap), topY),
        size = Size(barWidth, barH),
        cornerRadius = CornerRadius(4f, 4f),
      )
    }
  }
}

@Composable
fun MiniPlayerBar(
  playbackState: PlaybackUiState,
  onOpenDeck: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onQuickSaveTrack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extras = LocalMatrixExtras.current
  val station = playbackState.currentStation ?: return
  val isPlaying = playbackState.status == PlaybackStatus.PLAYING
  val isBuffering = playbackState.status == PlaybackStatus.BUFFERING

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onOpenDeck)
      .testTag("mini_player_bar"),
    shape = RoundedCornerShape(14.dp),
    color = extras.voidBg.copy(alpha = 0.94f),
    border = BorderStroke(1.2.dp, extras.glowPrimary.copy(alpha = 0.65f)),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(extras.glowDim.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
      ) {
        if (isPlaying) {
          LiveEqualizerBars(
            isPlaying = true,
            barColor = extras.glowPrimary,
            modifier = Modifier
              .width(22.dp)
              .height(20.dp),
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = extras.glowPrimary,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = playbackState.currentTrack.displayTitle,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = station.name,
            style = MaterialTheme.typography.bodySmall,
            color = extras.glowAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isBuffering) {
            Text(
              text = "SYNC",
              style = MaterialTheme.typography.labelSmall,
              color = extras.glowPrimary,
            )
          }
        }
      }

      IconButton(
        onClick = onQuickSaveTrack,
        modifier = Modifier.testTag("mini_save_track_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.BookmarkAdd,
          contentDescription = stringResource(R.string.cd_save_track),
          tint = extras.glowAccent,
          modifier = Modifier.size(22.dp),
        )
      }

      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(extras.glowPrimary.copy(alpha = 0.2f))
          .clickable(onClick = onTogglePlayPause)
          .testTag("mini_play_pause_button"),
        contentAlignment = Alignment.Center,
      ) {
        if (isBuffering) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.dp,
            color = extras.glowPrimary,
          )
        } else {
          Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
            tint = extras.glowPrimary,
            modifier = Modifier.size(26.dp),
          )
        }
      }

      IconButton(
        onClick = onNext,
        modifier = Modifier.testTag("mini_next_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.SkipNext,
          contentDescription = stringResource(R.string.cd_next),
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(24.dp),
        )
      }
    }
  }
}
