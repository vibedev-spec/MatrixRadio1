package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CuratedStations
import com.example.data.PreferencesRepository
import com.example.data.RadioDirectoryRepository
import com.example.data.local.FavoriteStationEntity
import com.example.data.local.RadioDatabase
import com.example.data.local.SavedTrackEntity
import com.example.data.local.TrackFileManager
import com.example.model.AppTab
import com.example.model.MatrixPalettePreset
import com.example.model.PlaybackStatus
import com.example.model.PlaybackUiState
import com.example.model.RadioGenre
import com.example.model.RadioStation
import com.example.model.TrackInfo
import com.example.model.WallpaperConfig
import com.example.playback.RadioControllerManager
import com.example.playback.RadioPlaybackBridge
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StationDirectoryState(
  val selectedGenre: RadioGenre = RadioGenre.ALL,
  val searchQuery: String = "",
  val showFavoritesOnly: Boolean = false,
  val isFetchingDirectory: Boolean = false,
  val stations: List<RadioStation> = CuratedStations.list,
  val favoriteIds: Set<String> = emptySet(),
  val directoryMessage: String? = null,
)

data class TrackLogState(
  val savedTracks: List<SavedTrackEntity> = emptyList(),
  val filePathDisplay: String = "",
  val fileSizeBytes: Long = 0L,
  val rawTextPreview: String = "",
  val autoLogEnabled: Boolean = false,
  val showRawConsole: Boolean = false,
)

class MatrixRadioViewModel(application: Application) : AndroidViewModel(application) {

  private val db = RadioDatabase.getInstance(application)
  private val savedTrackDao = db.savedTrackDao()
  private val favoriteDao = db.favoriteStationDao()
  private val directoryRepo = RadioDirectoryRepository()
  private val trackFileManager = TrackFileManager(application)
  private val prefsRepo = PreferencesRepository(application)
  private val controller = RadioControllerManager(application)

  private val _currentTab = MutableStateFlow(AppTab.STATIONS)
  val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

  private val _selectedGenre = MutableStateFlow(RadioGenre.ALL)
  private val _searchQuery = MutableStateFlow("")
  private val _showFavoritesOnly = MutableStateFlow(false)
  private val _isFetchingDirectory = MutableStateFlow(false)
  private val _liveStationsByGenre = MutableStateFlow<Map<RadioGenre, List<RadioStation>>>(emptyMap())
  private val _searchResultsLive = MutableStateFlow<List<RadioStation>>(emptyList())
  private val _directoryMessage = MutableStateFlow<String?>(null)

  private val _filePathDisplay = MutableStateFlow(trackFileManager.getReadableLocation())
  private val _fileSizeBytes = MutableStateFlow(0L)
  private val _rawTextPreview = MutableStateFlow("")
  private val _showRawConsole = MutableStateFlow(false)

  private val _uiMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val uiMessage: SharedFlow<String> = _uiMessage.asSharedFlow()

  private var sleepTimerJob: Job? = null
  private var searchDebounceJob: Job? = null

  val wallpaperConfig: StateFlow<WallpaperConfig> = prefsRepo.wallpaperConfig
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WallpaperConfig())

  val autoLogEnabled: StateFlow<Boolean> = prefsRepo.autoLogTracks
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val playbackState: StateFlow<PlaybackUiState> = RadioPlaybackBridge.state

  private val favoriteIds: StateFlow<Set<String>> = favoriteDao.observeIds()
    .combine(MutableStateFlow(Unit)) { list, _ -> list.toSet() }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  val savedTracks: StateFlow<List<SavedTrackEntity>> = savedTrackDao.observeAll()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val directoryState: StateFlow<StationDirectoryState> = combine(
    combine(_selectedGenre, _searchQuery, _showFavoritesOnly) { g, q, fav -> Triple(g, q, fav) },
    combine(_liveStationsByGenre, _searchResultsLive, _isFetchingDirectory, _directoryMessage) { live, searchRes, loading, msg ->
      DirectoryAux(live, searchRes, loading, msg)
    },
    favoriteIds,
  ) { filterTriple, aux, favIds ->
    val (genre, query, favOnly) = filterTriple
    val allCombined = buildList {
      addAll(CuratedStations.list)
      aux.live.values.flatten().forEach { liveStation ->
        if (none { it.streamUrl.equals(liveStation.streamUrl, ignoreCase = true) }) {
          add(liveStation)
        }
      }
      if (query.trim().length >= 2) {
        aux.searchRes.forEach { res ->
          if (none { it.streamUrl.equals(res.streamUrl, ignoreCase = true) }) {
            add(res)
          }
        }
      }
    }

    val filtered = allCombined.filter { station ->
      val matchesGenre = genre == RadioGenre.ALL || station.genre == genre
      val q = query.trim().lowercase()
      val matchesQuery = q.isEmpty() ||
        station.name.lowercase().contains(q) ||
        station.genre.label.lowercase().contains(q) ||
        station.tags.lowercase().contains(q) ||
        station.country.lowercase().contains(q)
      val matchesFav = !favOnly || favIds.contains(station.id)
      matchesGenre && matchesQuery && matchesFav
    }

    StationDirectoryState(
      selectedGenre = genre,
      searchQuery = query,
      showFavoritesOnly = favOnly,
      isFetchingDirectory = aux.loading,
      stations = filtered,
      favoriteIds = favIds,
      directoryMessage = aux.message,
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StationDirectoryState())

  val trackLogState: StateFlow<TrackLogState> = combine(
    savedTracks,
    _filePathDisplay,
    _fileSizeBytes,
    _rawTextPreview,
    combine(autoLogEnabled, _showRawConsole) { auto, raw -> auto to raw },
  ) { tracks, path, size, preview, toggles ->
    TrackLogState(
      savedTracks = tracks,
      filePathDisplay = path,
      fileSizeBytes = size,
      rawTextPreview = preview,
      autoLogEnabled = toggles.first,
      showRawConsole = toggles.second,
    )
  }.stateIn(
    viewModelScope,
    SharingStarted.WhileSubscribed(5000),
    TrackLogState(filePathDisplay = trackFileManager.getReadableLocation()),
  )

  private data class DirectoryAux(
    val live: Map<RadioGenre, List<RadioStation>>,
    val searchRes: List<RadioStation>,
    val loading: Boolean,
    val message: String?,
  )

  init {
    controller.connect()

    // Listen for newly detected ICY track updates to optionally auto-save into tracks.txt
    RadioPlaybackBridge.setOnNewTrackDetected { track ->
      viewModelScope.launch {
        if (autoLogEnabled.value && track.hasTrackTitle) {
          saveTrackInternal(track, silent = true)
        }
      }
    }

    // Keep text preview & disk file synced whenever Room saved_tracks changes
    viewModelScope.launch {
      savedTracks.collect { tracks ->
        _rawTextPreview.value = trackFileManager.formatTrackLogText(tracks)
        val syncResult = trackFileManager.syncToDeviceFiles(tracks, publishToDownloads = true)
        _filePathDisplay.value = syncResult.displayPath
        _fileSizeBytes.value = syncResult.fileSizeBytes
      }
    }

    // Select last tuned station (without autoplaying abruptly on cold start)
    viewModelScope.launch {
      val lastId = prefsRepo.lastStationId.first()
      val initialStation = CuratedStations.list.firstOrNull { it.id == lastId }
        ?: CuratedStations.list.first()
      if (RadioPlaybackBridge.state.value.currentStation == null) {
        RadioPlaybackBridge.updateStation(initialStation)
      }
    }
  }

  fun selectTab(tab: AppTab) {
    _currentTab.value = tab
  }

  fun selectGenre(genre: RadioGenre) {
    _selectedGenre.value = genre
    _directoryMessage.value = null
    if (genre != RadioGenre.ALL && !_liveStationsByGenre.value.containsKey(genre)) {
      fetchGenreStations(genre)
    }
  }

  fun refreshCurrentGenre() {
    val genre = _selectedGenre.value
    if (genre == RadioGenre.ALL) {
      fetchGenreStations(RadioGenre.EURODANCE)
      fetchGenreStations(RadioGenre.ITALO_DISCO)
      fetchGenreStations(RadioGenre.POWER_METAL)
    } else {
      fetchGenreStations(genre)
    }
  }

  private fun fetchGenreStations(genre: RadioGenre) {
    viewModelScope.launch {
      _isFetchingDirectory.value = true
      val fetched = directoryRepo.fetchLiveStationsForGenre(genre)
      _isFetchingDirectory.value = false
      if (fetched.isNotEmpty()) {
        _liveStationsByGenre.update { it + (genre to fetched) }
        _directoryMessage.value = "Synced ${fetched.size} live ${genre.label} nodes"
      } else {
        _directoryMessage.value = "Showing built-in ${genre.label} relays"
      }
    }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
    searchDebounceJob?.cancel()
    if (query.trim().length < 2) {
      _searchResultsLive.value = emptyList()
      return
    }
    searchDebounceJob = viewModelScope.launch {
      delay(450)
      _isFetchingDirectory.value = true
      val remote = directoryRepo.searchLiveStations(query)
      _searchResultsLive.value = remote
      _isFetchingDirectory.value = false
    }
  }

  fun toggleFavoritesFilter() {
    _showFavoritesOnly.update { !it }
  }

  fun toggleFavorite(station: RadioStation) {
    viewModelScope.launch {
      if (favoriteIds.value.contains(station.id)) {
        favoriteDao.remove(station.id)
        _uiMessage.emit("Removed ${station.name} from favorites")
      } else {
        favoriteDao.add(FavoriteStationEntity(stationId = station.id))
        _uiMessage.emit("Pinned ${station.name} to favorites")
      }
    }
  }

  fun playStation(station: RadioStation, openDeck: Boolean = false) {
    val playlist = directoryState.value.stations.ifEmpty { CuratedStations.list }
    controller.playStation(station, playlist)
    viewModelScope.launch {
      prefsRepo.setLastStationId(station.id)
    }
    if (openDeck) {
      _currentTab.value = AppTab.DECK
    }
  }

  fun togglePlayPause() {
    val current = playbackState.value
    if (current.status == PlaybackStatus.IDLE || current.status == PlaybackStatus.STOPPED) {
      val station = current.currentStation ?: CuratedStations.list.first()
      playStation(station, openDeck = false)
    } else {
      controller.togglePlayPause()
    }
  }

  fun stopPlayback() {
    controller.stop()
  }

  fun nextStation() {
    controller.nextStation(directoryState.value.stations.ifEmpty { CuratedStations.list })
  }

  fun previousStation() {
    controller.previousStation(directoryState.value.stations.ifEmpty { CuratedStations.list })
  }

  fun toggleMute() {
    controller.toggleMute()
  }

  fun saveCurrentTrack() {
    val state = playbackState.value
    val station = state.currentStation
    if (station == null) {
      _uiMessage.tryEmit("Select a radio station first")
      return
    }
    val track = state.currentTrack.copy(
      stationName = state.currentTrack.stationName.ifBlank { station.name },
      genreLabel = state.currentTrack.genreLabel.ifBlank { station.genre.label },
      bitrateKbps = if (state.currentTrack.bitrateKbps > 0) state.currentTrack.bitrateKbps else station.bitrateKbps,
      codec = state.currentTrack.codec.ifBlank { station.codec },
      streamUrl = state.currentTrack.streamUrl.ifBlank { station.streamUrl },
      rawTitle = state.currentTrack.rawTitle.ifBlank { "${station.name} - Live Broadcast" },
      title = state.currentTrack.title.ifBlank {
        if (state.currentTrack.rawTitle.isNotBlank()) state.currentTrack.rawTitle else "Live Broadcast"
      },
    )
    viewModelScope.launch {
      saveTrackInternal(track, silent = false)
    }
  }

  fun saveHistoryTrack(track: TrackInfo) {
    viewModelScope.launch {
      saveTrackInternal(track, silent = false)
    }
  }

  private suspend fun saveTrackInternal(track: TrackInfo, silent: Boolean) {
    val raw = track.rawTitle.ifBlank { track.displayTitle }
    val stationName = track.stationName.ifBlank { "MatrixRadio Stream" }
    val exists = savedTrackDao.countExact(raw, stationName) > 0
    if (exists) {
      if (!silent) {
        _uiMessage.emit("Already logged in matrixradio_saved_tracks.txt")
      }
      return
    }
    savedTrackDao.insert(
      SavedTrackEntity(
        artist = track.artist,
        title = track.title.ifBlank { raw },
        rawTitle = raw,
        stationName = stationName,
        genreLabel = track.genreLabel.ifBlank { "Radio" },
        bitrateKbps = track.bitrateKbps,
        codec = track.codec.ifBlank { "STREAM" },
        streamUrl = track.streamUrl,
        savedAtMillis = System.currentTimeMillis(),
      )
    )
    if (!silent) {
      _uiMessage.emit("Logged to ${TrackFileManager.FILE_NAME}")
    }
  }

  fun deleteSavedTrack(id: Long) {
    viewModelScope.launch {
      savedTrackDao.deleteById(id)
      _uiMessage.emit("Entry removed from track log")
    }
  }

  fun clearAllSavedTracks() {
    viewModelScope.launch {
      savedTrackDao.clearAll()
      _uiMessage.emit("Track log cleared")
    }
  }

  fun toggleRawConsole(showRaw: Boolean) {
    _showRawConsole.value = showRaw
  }

  fun forceSyncTextFile() {
    viewModelScope.launch {
      val tracks = savedTrackDao.getAllSnapshot()
      val result = trackFileManager.syncToDeviceFiles(tracks, publishToDownloads = true)
      _filePathDisplay.value = result.displayPath
      _fileSizeBytes.value = result.fileSizeBytes
      _uiMessage.emit(result.message)
    }
  }

  fun exportToSafUri(uri: Uri) {
    viewModelScope.launch {
      val tracks = savedTrackDao.getAllSnapshot()
      val ok = trackFileManager.exportToSafUri(uri, tracks)
      _uiMessage.emit(
        if (ok) "Exported ${tracks.size} tracks to selected .txt file"
        else "Could not write to selected file"
      )
    }
  }

  suspend fun getShareableFileUri(): Uri {
    val tracks = savedTrackDao.getAllSnapshot()
    return trackFileManager.getShareableFileUri(tracks)
  }

  fun copyTrackToClipboard(text: String) {
    val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("MatrixRadio Track", text))
    _uiMessage.tryEmit("Copied track details to clipboard")
  }

  fun updateWallpaperConfig(config: WallpaperConfig) {
    viewModelScope.launch {
      prefsRepo.updateWallpaperConfig(config)
    }
  }

  fun setPalette(preset: MatrixPalettePreset) {
    updateWallpaperConfig(wallpaperConfig.value.copy(palette = preset))
  }

  fun setAutoLogEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setAutoLogTracks(enabled)
      _uiMessage.emit(
        if (enabled) "Auto-logging new tracks to .txt enabled"
        else "Auto-logging disabled"
      )
    }
  }

  fun setSleepTimer(minutes: Int?) {
    sleepTimerJob?.cancel()
    if (minutes == null || minutes <= 0) {
      RadioPlaybackBridge.updateSleepTimer(null)
      _uiMessage.tryEmit("Sleep timer disabled")
      return
    }
    RadioPlaybackBridge.updateSleepTimer(minutes)
    _uiMessage.tryEmit("Sleep timer set for $minutes min")
    sleepTimerJob = viewModelScope.launch {
      var remaining = minutes
      while (remaining > 0) {
        delay(60_000L)
        remaining--
        RadioPlaybackBridge.updateSleepTimer(remaining.takeIf { it > 0 })
      }
      controller.stop()
      _uiMessage.emit("Sleep timer finished — playback stopped")
    }
  }

  override fun onCleared() {
    sleepTimerJob?.cancel()
    searchDebounceJob?.cancel()
    RadioPlaybackBridge.setOnNewTrackDetected(null)
    controller.release()
    super.onCleared()
  }
}
