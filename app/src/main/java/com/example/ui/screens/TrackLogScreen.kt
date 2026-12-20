package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SavedTrackEntity
import com.example.ui.components.MatrixBadge
import com.example.ui.components.MatrixGlassCard
import com.example.ui.theme.LocalMatrixExtras
import com.example.viewmodel.TrackLogState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TrackLogScreen(
  logState: TrackLogState,
  onToggleRawConsole: (Boolean) -> Unit,
  onSyncNow: () -> Unit,
  onExportSaveAs: () -> Unit,
  onShareFile: () -> Unit,
  onCopyEntry: (String) -> Unit,
  onDeleteEntry: (Long) -> Unit,
  onClearAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extras = LocalMatrixExtras.current
  var confirmClear by remember { mutableStateOf(false) }
  val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

  if (confirmClear) {
    AlertDialog(
      onDismissRequest = { confirmClear = false },
      containerColor = extras.voidBg,
      title = {
        Text(
          text = "Purge track log?",
          style = MaterialTheme.typography.titleLarge,
          color = extras.glowPrimary,
        )
      },
      text = {
        Text(
          text = "This removes all ${logState.savedTracks.size} saved songs from the app database and overwrites matrixradio_saved_tracks.txt.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            confirmClear = false
            onClearAll()
          },
          modifier = Modifier.testTag("confirm_clear_log_button"),
        ) {
          Text("CLEAR", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmClear = false }) {
          Text("CANCEL", color = extras.glowAccent)
        }
      },
    )
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("track_log_screen"),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Device file summary card
    item {
      MatrixGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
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
              Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = extras.glowPrimary,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "DEVICE TRACK FILE",
                style = MaterialTheme.typography.titleLarge,
                color = extras.glowPrimary,
              )
            }
            MatrixBadge(
              text = "${logState.savedTracks.size} SAVED",
              color = extras.glowAccent,
            )
          }

          Text(
            text = logState.filePathDisplay,
            style = MaterialTheme.typography.bodySmall,
            color = extras.glowAccent,
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            MatrixBadge(text = "UTF-8 .TXT", color = extras.glowPrimary)
            MatrixBadge(text = formatBytes(logState.fileSizeBytes), color = extras.glowAccent)
            if (logState.autoLogEnabled) {
              MatrixBadge(text = "AUTO-LOG ON", color = extras.glowPrimary)
            }
          }

          // Primary action buttons
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onExportSaveAs,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("export_txt_button"),
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = extras.glowPrimary.copy(alpha = 0.22f),
                contentColor = extras.glowPrimary,
              ),
              border = BorderStroke(1.dp, extras.glowPrimary),
              contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
              Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("SAVE AS .TXT", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }

            OutlinedButton(
              onClick = onShareFile,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("share_txt_button"),
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, extras.glowAccent.copy(alpha = 0.65f)),
              contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
              Icon(
                Icons.Rounded.Share,
                contentDescription = null,
                tint = extras.glowAccent,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                "SHARE .TXT",
                style = MaterialTheme.typography.labelLarge,
                color = extras.glowAccent,
                maxLines = 1,
              )
            }
          }

          // Secondary row: sync, toggle view, clear
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ViewTogglePill(
                label = "CARDS",
                icon = Icons.Rounded.ViewAgenda,
                selected = !logState.showRawConsole,
                onClick = { onToggleRawConsole(false) },
                testTag = "view_mode_cards",
              )
              ViewTogglePill(
                label = "RAW .TXT",
                icon = Icons.Rounded.Code,
                selected = logState.showRawConsole,
                onClick = { onToggleRawConsole(true) },
                testTag = "view_mode_raw",
              )
            }

            Row {
              IconButton(
                onClick = onSyncNow,
                modifier = Modifier.testTag("sync_txt_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Sync,
                  contentDescription = "Sync text file",
                  tint = extras.glowAccent,
                  modifier = Modifier.size(20.dp),
                )
              }
              if (logState.savedTracks.isNotEmpty()) {
                IconButton(
                  onClick = { confirmClear = true },
                  modifier = Modifier.testTag("clear_all_tracks_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = "Clear all saved tracks",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
        }
      }
    }

    if (logState.showRawConsole) {
      // Raw monospace .TXT preview
      item {
        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "> cat matrixradio_saved_tracks.txt",
                style = MaterialTheme.typography.labelMedium,
                color = extras.glowPrimary,
              )
              IconButton(
                onClick = { onCopyEntry(logState.rawTextPreview) },
                modifier = Modifier.testTag("copy_raw_txt_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = stringResource(R.string.cd_copy),
                  tint = extras.glowAccent,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = logState.rawTextPreview,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            )
          }
        }
      }
    } else if (logState.savedTracks.isEmpty()) {
      item {
        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Description,
              contentDescription = null,
              tint = extras.glowPrimary,
              modifier = Modifier.size(40.dp),
            )
            Text(
              text = "Track log is empty",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Play any station and tap SAVE TRACK on the Deck or Mini Player to record song details to your device text file.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(logState.savedTracks, key = { it.id }) { entry ->
        SavedTrackCard(
          entry = entry,
          formattedDate = dateFormat.format(Date(entry.savedAtMillis)),
          onCopy = {
            val line = buildString {
              if (entry.artist.isNotBlank()) append("${entry.artist} - ")
              append(entry.title.ifBlank { entry.rawTitle })
              append(" | ${entry.stationName} (${entry.genreLabel})")
            }
            onCopyEntry(line)
          },
          onDelete = { onDeleteEntry(entry.id) },
        )
      }
    }
  }
}

@Composable
private fun ViewTogglePill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val extras = LocalMatrixExtras.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(8.dp),
    color = if (selected) extras.glowPrimary.copy(alpha = 0.22f) else extras.cardGlass,
    border = BorderStroke(1.dp, if (selected) extras.glowPrimary else extras.cardBorder),
    modifier = Modifier
      .height(48.dp)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) extras.glowPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) extras.glowPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SavedTrackCard(
  entry: SavedTrackEntity,
  formattedDate: String,
  onCopy: () -> Unit,
  onDelete: () -> Unit,
) {
  val extras = LocalMatrixExtras.current
  MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = entry.title.ifBlank { entry.rawTitle },
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = extras.glowPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (entry.artist.isNotBlank()) {
          Text(
            text = entry.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          MatrixBadge(text = entry.genreLabel.uppercase(), color = extras.glowAccent)
          Text(
            text = "${entry.stationName} • $formattedDate",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onCopy,
        modifier = Modifier.testTag("copy_saved_track_${entry.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.ContentCopy,
          contentDescription = stringResource(R.string.cd_copy),
          tint = extras.glowAccent,
          modifier = Modifier.size(19.dp),
        )
      }

      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("delete_saved_track_${entry.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = stringResource(R.string.cd_delete),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

private fun formatBytes(bytes: Long): String {
  return when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024f * 1024f))
  }
}
