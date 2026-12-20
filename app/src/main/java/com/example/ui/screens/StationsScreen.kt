package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.PlaybackStatus
import com.example.model.PlaybackUiState
import com.example.model.RadioGenre
import com.example.model.RadioStation
import com.example.ui.components.LiveEqualizerBars
import com.example.ui.components.MatrixBadge
import com.example.ui.components.MatrixGlassCard
import com.example.ui.theme.LocalMatrixExtras
import com.example.viewmodel.StationDirectoryState

@Composable
fun StationsScreen(
  directoryState: StationDirectoryState,
  playbackState: PlaybackUiState,
  onSelectGenre: (RadioGenre) -> Unit,
  onSearchChange: (String) -> Unit,
  onToggleFavoritesOnly: () -> Unit,
  onRefresh: () -> Unit,
  onPlayStation: (RadioStation) -> Unit,
  onToggleFavorite: (RadioStation) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extras = LocalMatrixExtras.current
  val currentStationId = playbackState.currentStation?.id
  val isLivePlaying = playbackState.status == PlaybackStatus.PLAYING
  val isBuffering = playbackState.status == PlaybackStatus.BUFFERING

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("stations_list"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Hero banner
    item {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .height(142.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, extras.glowPrimary.copy(alpha = 0.55f)),
        color = extras.voidBg,
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          Image(
            painter = painterResource(id = R.drawable.img_matrix_hero),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.horizontalGradient(
                  colors = listOf(
                    extras.voidBg.copy(alpha = 0.92f),
                    extras.voidBg.copy(alpha = 0.65f),
                    Color.Transparent,
                  )
                )
              )
          )
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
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
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isLivePlaying) extras.glowPrimary else extras.glowAccent.copy(alpha = 0.6f))
                )
                Text(
                  text = if (isLivePlaying) "SIGNAL LOCKED" else "MATRIX UPLINK",
                  style = MaterialTheme.typography.labelSmall,
                  color = extras.glowAccent,
                )
              }
              MatrixBadge(
                text = "${directoryState.stations.size} NODES",
                color = extras.glowPrimary,
              )
            }

            Column {
              Text(
                text = "MATRIXRADIO",
                style = MaterialTheme.typography.displaySmall,
                color = extras.glowPrimary,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "Eurodance • Italo Disco • Hip Hop • Metal & more",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    // Search + actions
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = directoryState.searchQuery,
          onValueChange = onSearchChange,
          modifier = Modifier
            .weight(1f)
            .testTag("station_search_input"),
          placeholder = {
            Text(
              text = "Search stations or genres...",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = stringResource(R.string.cd_search),
              tint = extras.glowPrimary,
            )
          },
          trailingIcon = {
            if (directoryState.searchQuery.isNotEmpty()) {
              IconButton(
                onClick = { onSearchChange("") },
                modifier = Modifier.testTag("clear_search_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.cd_clear),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = extras.glowPrimary,
            unfocusedBorderColor = extras.cardBorder,
            focusedContainerColor = extras.cardGlass,
            unfocusedContainerColor = extras.cardGlass,
            cursorColor = extras.glowPrimary,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
          ),
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (directoryState.showFavoritesOnly) extras.glowPrimary.copy(alpha = 0.22f) else extras.cardGlass,
          border = BorderStroke(
            1.dp,
            if (directoryState.showFavoritesOnly) extras.glowPrimary else extras.cardBorder,
          ),
        ) {
          IconButton(
            onClick = onToggleFavoritesOnly,
            modifier = Modifier.testTag("favorites_filter_button"),
          ) {
            Icon(
              imageVector = if (directoryState.showFavoritesOnly) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription = stringResource(R.string.cd_favorite),
              tint = if (directoryState.showFavoritesOnly) extras.glowPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = extras.cardGlass,
          border = BorderStroke(1.dp, extras.cardBorder),
        ) {
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("refresh_directory_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.cd_refresh),
              tint = extras.glowAccent,
            )
          }
        }
      }
    }

    // Genre filter chips
    item {
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        items(RadioGenre.entries, key = { it.name }) { genre ->
          val selected = directoryState.selectedGenre == genre
          FilterChip(
            selected = selected,
            onClick = { onSelectGenre(genre) },
            label = {
              Text(
                text = if (genre == RadioGenre.ALL) "ALL" else "${genre.code} ${genre.label}",
                style = MaterialTheme.typography.labelMedium,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = extras.cardGlass,
              labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
              selectedContainerColor = extras.glowPrimary.copy(alpha = 0.24f),
              selectedLabelColor = extras.glowPrimary,
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected,
              borderColor = extras.cardBorder,
              selectedBorderColor = extras.glowPrimary,
              borderWidth = 1.dp,
              selectedBorderWidth = 1.3.dp,
            ),
            modifier = Modifier.testTag("genre_chip_${genre.name.lowercase()}"),
          )
        }
      }
    }

    // Directory status / loading indicator
    if (directoryState.isFetchingDirectory || !directoryState.directoryMessage.isNullOrBlank()) {
      item {
        Column(modifier = Modifier.fillMaxWidth()) {
          if (directoryState.isFetchingDirectory) {
            LinearProgressIndicator(
              modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
              color = extras.glowPrimary,
              trackColor = extras.glowDim.copy(alpha = 0.25f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Scanning global Radio Browser relays...",
              style = MaterialTheme.typography.bodySmall,
              color = extras.glowAccent,
            )
          } else {
            directoryState.directoryMessage?.let { msg ->
              Text(
                text = "// $msg",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Station list
    if (directoryState.stations.isEmpty()) {
      item {
        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = null,
              tint = extras.glowPrimary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text = "No matching broadcast nodes",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = if (directoryState.showFavoritesOnly) {
                "Tap the heart icon on any station to pin it here."
              } else {
                "Try another search term or switch genre filter."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(directoryState.stations, key = { it.id }) { station ->
        val isActive = station.id == currentStationId
        val isFav = directoryState.favoriteIds.contains(station.id)
        StationRowCard(
          station = station,
          isActive = isActive,
          isPlaying = isActive && isLivePlaying,
          isBuffering = isActive && isBuffering,
          isFavorite = isFav,
          onClick = { onPlayStation(station) },
          onToggleFavorite = { onToggleFavorite(station) },
        )
      }
    }
  }
}

@Composable
private fun StationRowCard(
  station: RadioStation,
  isActive: Boolean,
  isPlaying: Boolean,
  isBuffering: Boolean,
  isFavorite: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val extras = LocalMatrixExtras.current

  MatrixGlassCard(
    highlighted = isActive,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag("station_card_${station.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(extras.glowDim.copy(alpha = if (isActive) 0.42f else 0.2f)),
        contentAlignment = Alignment.Center,
      ) {
        when {
          isBuffering -> CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.dp,
            color = extras.glowPrimary,
          )
          isPlaying -> LiveEqualizerBars(
            isPlaying = true,
            barColor = extras.glowPrimary,
            modifier = Modifier
              .width(24.dp)
              .height(22.dp),
          )
          station.faviconUrl.isNotBlank() -> AsyncImage(
            model = station.faviconUrl,
            contentDescription = station.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          else -> Icon(
            imageVector = if (isActive) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
            contentDescription = null,
            tint = if (isActive) extras.glowPrimary else extras.glowAccent.copy(alpha = 0.8f),
            modifier = Modifier.size(24.dp),
          )
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = station.name,
          style = MaterialTheme.typography.titleMedium,
          color = if (isActive) extras.glowPrimary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          MatrixBadge(
            text = station.genre.label.uppercase(),
            color = if (isActive) extras.glowPrimary else extras.glowAccent,
            backgroundAlpha = 0.14f,
          )
          Text(
            text = "${station.codec} ${station.bitrateKbps}k • ${station.country}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.testTag("fav_button_${station.id}"),
      ) {
        Icon(
          imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
          contentDescription = stringResource(R.string.cd_favorite),
          tint = if (isFavorite) extras.glowPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp),
        )
      }

      if (!isActive) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = stringResource(R.string.cd_play),
          tint = extras.glowAccent,
          modifier = Modifier
            .padding(end = 6.dp)
            .size(22.dp),
        )
      }
    }
  }
}
