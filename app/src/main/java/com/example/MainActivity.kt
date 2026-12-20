package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.TrackFileManager
import com.example.model.AppTab
import com.example.ui.components.MatrixRainWallpaper
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.ConfigScreen
import com.example.ui.screens.DeckScreen
import com.example.ui.screens.StationsScreen
import com.example.ui.screens.TrackLogScreen
import com.example.ui.theme.LocalMatrixExtras
import com.example.ui.theme.MatrixRadioTheme
import com.example.viewmodel.MatrixRadioViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      MatrixRadioApp()
    }
  }
}

@Composable
fun MatrixRadioApp(
  viewModel: MatrixRadioViewModel = viewModel(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
  val wallpaperConfig by viewModel.wallpaperConfig.collectAsStateWithLifecycle()
  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
  val trackLogState by viewModel.trackLogState.collectAsStateWithLifecycle()

  // Request notification permission on Android 13+ when starting radio playback
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { /* Playback works either way; notification shows if granted */ }

  fun ensureNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  // Zero-permission SAF export launcher to save the .txt file anywhere on the device
  val exportTxtLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/plain"),
  ) { uri ->
    if (uri != null) {
      viewModel.exportToSafUri(uri)
    }
  }

  // Toast / Snackbar messages from ViewModel
  LaunchedEffect(Unit) {
    viewModel.uiMessage.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  // Return secondary tabs back to Stations on system Back press
  BackHandler(enabled = currentTab != AppTab.STATIONS) {
    viewModel.selectTab(AppTab.STATIONS)
  }

  MatrixRadioTheme(palette = wallpaperConfig.palette) {
    val extras = LocalMatrixExtras.current

    Box(modifier = Modifier.fillMaxSize()) {
      // Full-bleed live animated Matrix digital rain wallpaper behind every screen
      MatrixRainWallpaper(config = wallpaperConfig)

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
              Snackbar(
                snackbarData = data,
                containerColor = extras.voidBg.copy(alpha = 0.96f),
                contentColor = extras.glowPrimary,
                shape = RoundedCornerShape(12.dp),
              )
            }
          },
          bottomBar = {
            if (!useRail) {
              Column(
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
              ) {
                AnimatedVisibility(
                  visible = currentTab != AppTab.DECK && playbackState.currentStation != null,
                  enter = fadeIn() + slideInVertically { it / 2 },
                  exit = fadeOut() + slideOutVertically { it / 2 },
                ) {
                  MiniPlayerBar(
                    playbackState = playbackState,
                    onOpenDeck = { viewModel.selectTab(AppTab.DECK) },
                    onTogglePlayPause = {
                      ensureNotificationPermission()
                      viewModel.togglePlayPause()
                    },
                    onNext = {
                      ensureNotificationPermission()
                      viewModel.nextStation()
                    },
                    onQuickSaveTrack = { viewModel.saveCurrentTrack() },
                  )
                }

                MatrixBottomNavBar(
                  currentTab = currentTab,
                  savedCount = trackLogState.savedTracks.size,
                  onSelectTab = viewModel::selectTab,
                )
              }
            }
          },
        ) { innerPadding ->
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            if (useRail) {
              MatrixNavRail(
                currentTab = currentTab,
                savedCount = trackLogState.savedTracks.size,
                onSelectTab = viewModel::selectTab,
              )
            }

            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
              contentAlignment = Alignment.TopCenter,
            ) {
              Column(
                modifier = Modifier
                  .fillMaxHeight()
                  .widthIn(max = 760.dp),
              ) {
                Crossfade(
                  targetState = currentTab,
                  animationSpec = tween(durationMillis = 200),
                  modifier = Modifier.weight(1f),
                  label = "tab_crossfade",
                ) { tab ->
                  when (tab) {
                    AppTab.STATIONS -> StationsScreen(
                      directoryState = directoryState,
                      playbackState = playbackState,
                      onSelectGenre = viewModel::selectGenre,
                      onSearchChange = viewModel::updateSearchQuery,
                      onToggleFavoritesOnly = viewModel::toggleFavoritesFilter,
                      onRefresh = viewModel::refreshCurrentGenre,
                      onPlayStation = { station ->
                        ensureNotificationPermission()
                        viewModel.playStation(station, openDeck = false)
                      },
                      onToggleFavorite = viewModel::toggleFavorite,
                    )

                    AppTab.DECK -> DeckScreen(
                      playbackState = playbackState,
                      savedCount = trackLogState.savedTracks.size,
                      onTogglePlayPause = {
                        ensureNotificationPermission()
                        viewModel.togglePlayPause()
                      },
                      onStop = viewModel::stopPlayback,
                      onPrevious = {
                        ensureNotificationPermission()
                        viewModel.previousStation()
                      },
                      onNext = {
                        ensureNotificationPermission()
                        viewModel.nextStation()
                      },
                      onToggleMute = viewModel::toggleMute,
                      onSaveCurrentTrack = viewModel::saveCurrentTrack,
                      onSaveHistoryTrack = viewModel::saveHistoryTrack,
                      onCopyTrack = viewModel::copyTrackToClipboard,
                      onSetSleepTimer = viewModel::setSleepTimer,
                    )

                    AppTab.LOG -> TrackLogScreen(
                      logState = trackLogState,
                      onToggleRawConsole = viewModel::toggleRawConsole,
                      onSyncNow = viewModel::forceSyncTextFile,
                      onExportSaveAs = {
                        exportTxtLauncher.launch(TrackFileManager.FILE_NAME)
                      },
                      onShareFile = {
                        scope.launch {
                          val uri = viewModel.getShareableFileUri()
                          val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "MatrixRadio Saved Tracks")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                          }
                          context.startActivity(
                            Intent.createChooser(shareIntent, "Share MatrixRadio track log")
                          )
                        }
                      },
                      onCopyEntry = viewModel::copyTrackToClipboard,
                      onDeleteEntry = viewModel::deleteSavedTrack,
                      onClearAll = viewModel::clearAllSavedTracks,
                    )

                    AppTab.CONFIG -> ConfigScreen(
                      wallpaperConfig = wallpaperConfig,
                      autoLogEnabled = trackLogState.autoLogEnabled,
                      sleepTimerMinutesRemaining = playbackState.sleepTimerMinutesRemaining,
                      filePathDisplay = trackLogState.filePathDisplay,
                      savedTrackCount = trackLogState.savedTracks.size,
                      onUpdateWallpaper = viewModel::updateWallpaperConfig,
                      onSelectPalette = viewModel::setPalette,
                      onToggleAutoLog = viewModel::setAutoLogEnabled,
                      onSetSleepTimer = viewModel::setSleepTimer,
                    )
                  }
                }

                if (useRail && currentTab != AppTab.DECK && playbackState.currentStation != null) {
                  MiniPlayerBar(
                    playbackState = playbackState,
                    onOpenDeck = { viewModel.selectTab(AppTab.DECK) },
                    onTogglePlayPause = {
                      ensureNotificationPermission()
                      viewModel.togglePlayPause()
                    },
                    onNext = {
                      ensureNotificationPermission()
                      viewModel.nextStation()
                    },
                    onQuickSaveTrack = { viewModel.saveCurrentTrack() },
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

@Composable
private fun MatrixBottomNavBar(
  currentTab: AppTab,
  savedCount: Int,
  onSelectTab: (AppTab) -> Unit,
) {
  val extras = LocalMatrixExtras.current
  NavigationBar(
    containerColor = extras.voidBg.copy(alpha = 0.92f),
    contentColor = extras.glowPrimary,
    tonalElevation = 0.dp,
    windowInsets = WindowInsets(0, 0, 0, 0),
  ) {
    AppTab.entries.forEach { tab ->
      val selected = currentTab == tab
      val icon = tabIcon(tab, selected)
      NavigationBarItem(
        selected = selected,
        onClick = { onSelectTab(tab) },
        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
        icon = {
          if (tab == AppTab.LOG && savedCount > 0) {
            BadgedBox(
              badge = {
                Badge(
                  containerColor = extras.glowPrimary,
                  contentColor = Color(0xFF021205),
                ) {
                  Text(if (savedCount > 99) "99+" else savedCount.toString())
                }
              }
            ) {
              Icon(imageVector = icon, contentDescription = tab.label)
            }
          } else {
            Icon(imageVector = icon, contentDescription = tab.label)
          }
        },
        label = {
          Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
          )
        },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = extras.glowPrimary,
          selectedTextColor = extras.glowPrimary,
          indicatorColor = extras.glowPrimary.copy(alpha = 0.18f),
          unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
          unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
      )
    }
  }
}

@Composable
private fun MatrixNavRail(
  currentTab: AppTab,
  savedCount: Int,
  onSelectTab: (AppTab) -> Unit,
) {
  val extras = LocalMatrixExtras.current
  NavigationRail(
    containerColor = extras.voidBg.copy(alpha = 0.9f),
    contentColor = extras.glowPrimary,
  ) {
    AppTab.entries.forEach { tab ->
      val selected = currentTab == tab
      val icon = tabIcon(tab, selected)
      NavigationRailItem(
        selected = selected,
        onClick = { onSelectTab(tab) },
        modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
        icon = {
          if (tab == AppTab.LOG && savedCount > 0) {
            BadgedBox(
              badge = {
                Badge(
                  containerColor = extras.glowPrimary,
                  contentColor = Color(0xFF021205),
                ) {
                  Text(if (savedCount > 99) "99+" else savedCount.toString())
                }
              }
            ) {
              Icon(imageVector = icon, contentDescription = tab.label)
            }
          } else {
            Icon(imageVector = icon, contentDescription = tab.label)
          }
        },
        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
        colors = NavigationRailItemDefaults.colors(
          selectedIconColor = extras.glowPrimary,
          selectedTextColor = extras.glowPrimary,
          indicatorColor = extras.glowPrimary.copy(alpha = 0.18f),
          unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
          unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
      )
    }
  }
}

private fun tabIcon(tab: AppTab, selected: Boolean): ImageVector = when (tab) {
  AppTab.STATIONS -> if (selected) Icons.Rounded.Radio else Icons.Outlined.Radio
  AppTab.DECK -> if (selected) Icons.Rounded.GraphicEq else Icons.Outlined.GraphicEq
  AppTab.LOG -> if (selected) Icons.Rounded.Description else Icons.Outlined.Description
  AppTab.CONFIG -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
}
