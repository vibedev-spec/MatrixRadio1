package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.MatrixPalettePreset
import com.example.model.WallpaperConfig
import com.example.ui.components.MatrixBadge
import com.example.ui.components.MatrixGlassCard
import com.example.ui.theme.LocalMatrixExtras
import kotlin.math.roundToInt

@Composable
fun ConfigScreen(
  wallpaperConfig: WallpaperConfig,
  autoLogEnabled: Boolean,
  sleepTimerMinutesRemaining: Int?,
  filePathDisplay: String,
  savedTrackCount: Int,
  onUpdateWallpaper: (WallpaperConfig) -> Unit,
  onSelectPalette: (MatrixPalettePreset) -> Unit,
  onToggleAutoLog: (Boolean) -> Unit,
  onSetSleepTimer: (Int?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extras = LocalMatrixExtras.current

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("config_screen"),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Header
    item {
      Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
          text = "MATRIX CONFIG",
          style = MaterialTheme.typography.headlineMedium,
          color = extras.glowPrimary,
        )
        Text(
          text = "Tune live wallpaper rain, phosphor theme & device logging",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Phosphor palette presets
    item {
      MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = extras.glowPrimary, modifier = Modifier.size(20.dp))
            Text(
              text = "PHOSPHOR THEME",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MatrixPalettePreset.entries.chunked(2).forEach { pair ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                pair.forEach { preset ->
                  val selected = wallpaperConfig.palette == preset
                  val swatch = Color(preset.primaryHex)
                  Surface(
                    modifier = Modifier
                      .weight(1f)
                      .height(52.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .clickable { onSelectPalette(preset) }
                      .testTag("palette_${preset.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) swatch.copy(alpha = 0.2f) else extras.cardGlass,
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) swatch else extras.cardBorder),
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Box(
                        modifier = Modifier
                          .size(16.dp)
                          .clip(CircleShape)
                          .background(swatch)
                      )
                      Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) swatch else MaterialTheme.colorScheme.onSurface,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Matrix Digital Rain Wallpaper Controls
    item {
      MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = extras.glowPrimary, modifier = Modifier.size(20.dp))
              Column {
                Text(
                  text = "DIGITAL RAIN WALLPAPER",
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Live animated Matrix glyph canvas",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = wallpaperConfig.enabled,
              onCheckedChange = { onUpdateWallpaper(wallpaperConfig.copy(enabled = it)) },
              colors = SwitchDefaults.colors(
                checkedThumbColor = extras.voidBg,
                checkedTrackColor = extras.glowPrimary,
              ),
              modifier = Modifier.testTag("rain_toggle_switch"),
            )
          }

          LabeledSlider(
            label = "Rain Velocity",
            valueText = "${(wallpaperConfig.speed * 100).roundToInt()}%",
            value = wallpaperConfig.speed,
            valueRange = 0.2f..1.0f,
            enabled = wallpaperConfig.enabled,
            onValueChange = { onUpdateWallpaper(wallpaperConfig.copy(speed = it)) },
            testTag = "rain_speed_slider",
          )

          LabeledSlider(
            label = "Column Density",
            valueText = "${(wallpaperConfig.density * 100).roundToInt()}%",
            value = wallpaperConfig.density,
            valueRange = 0.3f..1.0f,
            enabled = wallpaperConfig.enabled,
            onValueChange = { onUpdateWallpaper(wallpaperConfig.copy(density = it)) },
            testTag = "rain_density_slider",
          )

          LabeledSlider(
            label = "Glow Intensity",
            valueText = "${(wallpaperConfig.opacity * 100).roundToInt()}%",
            value = wallpaperConfig.opacity,
            valueRange = 0.15f..0.85f,
            enabled = wallpaperConfig.enabled,
            onValueChange = { onUpdateWallpaper(wallpaperConfig.copy(opacity = it)) },
            testTag = "rain_opacity_slider",
          )
        }
      }
    }

    // Track Auto-Logging Toggle
    item {
      MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Rounded.BookmarkAdded, contentDescription = null, tint = extras.glowPrimary, modifier = Modifier.size(22.dp))
            Column {
              Text(
                text = "Auto-Log Tracks to .TXT",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Automatically save each new song detected on air into matrixradio_saved_tracks.txt",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = autoLogEnabled,
            onCheckedChange = onToggleAutoLog,
            colors = SwitchDefaults.colors(
              checkedThumbColor = extras.voidBg,
              checkedTrackColor = extras.glowPrimary,
            ),
            modifier = Modifier.testTag("auto_log_switch"),
          )
        }
      }
    }

    // Sleep Timer Presets
    item {
      MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Timer, contentDescription = null, tint = extras.glowPrimary, modifier = Modifier.size(20.dp))
            Text(
              text = "SLEEP TIMER",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (sleepTimerMinutesRemaining != null) {
              MatrixBadge(text = "${sleepTimerMinutesRemaining}m left", color = extras.glowPrimary)
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(null to "OFF", 15 to "15m", 30 to "30m", 60 to "60m", 90 to "90m").forEach { (mins, label) ->
              val active = sleepTimerMinutesRemaining == mins
              Surface(
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onSetSleepTimer(mins) }
                  .testTag("sleep_preset_${label.lowercase()}"),
                shape = RoundedCornerShape(8.dp),
                color = if (active) extras.glowPrimary.copy(alpha = 0.24f) else extras.cardGlass,
                border = BorderStroke(1.dp, if (active) extras.glowPrimary else extras.cardBorder),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (active) extras.glowPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Storage info
    item {
      MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Storage, contentDescription = null, tint = extras.glowAccent, modifier = Modifier.size(20.dp))
            Text(
              text = "LOCAL ARCHIVE STATUS",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = "Path: $filePathDisplay",
            style = MaterialTheme.typography.bodySmall,
            color = extras.glowAccent,
          )
          Text(
            text = "Entries logged: $savedTrackCount • Format: UTF-8 plain text",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "Background playback runs via Android Media3 MediaSessionService with lock-screen & notification controls.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun LabeledSlider(
  label: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  enabled: Boolean,
  onValueChange: (Float) -> Unit,
  testTag: String,
) {
  val extras = LocalMatrixExtras.current
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelMedium,
        color = extras.glowPrimary,
      )
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = valueRange,
      enabled = enabled,
      colors = SliderDefaults.colors(
        thumbColor = extras.glowPrimary,
        activeTrackColor = extras.glowPrimary,
        inactiveTrackColor = extras.glowDim.copy(alpha = 0.35f),
      ),
      modifier = Modifier.testTag(testTag),
    )
  }
}
