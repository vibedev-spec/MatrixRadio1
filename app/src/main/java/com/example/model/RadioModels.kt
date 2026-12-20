package com.example.model

enum class RadioGenre(val label: String, val apiTag: String, val code: String) {
  ALL("All", "", "00"),
  EURODANCE("Eurodance", "eurodance", "01"),
  ITALO_DISCO("Italo Disco", "italo disco", "02"),
  DANCE("Dance", "dance", "03"),
  HIP_HOP("Hip Hop", "hip hop", "04"),
  CLASSIC_ROCK("Classic Rock", "classic rock", "05"),
  POWER_METAL("Power Metal", "power metal", "06"),
  SYNTHWAVE("Synthwave", "synthwave", "07"),
}

data class RadioStation(
  val id: String,
  val name: String,
  val streamUrl: String,
  val genre: RadioGenre,
  val country: String = "Global",
  val bitrateKbps: Int = 128,
  val codec: String = "MP3",
  val faviconUrl: String = "",
  val tags: String = "",
  val isCurated: Boolean = true,
)

data class TrackInfo(
  val rawTitle: String = "",
  val artist: String = "",
  val title: String = "",
  val stationName: String = "",
  val genreLabel: String = "",
  val bitrateKbps: Int = 0,
  val codec: String = "",
  val streamUrl: String = "",
  val detectedAtMillis: Long = System.currentTimeMillis(),
) {
  val hasTrackTitle: Boolean
    get() = rawTitle.isNotBlank() && !rawTitle.equals(stationName, ignoreCase = true)

  val displayTitle: String
    get() = title.ifBlank { rawTitle.ifBlank { "Live Broadcast Signal" } }

  val displayArtist: String
    get() = artist.ifBlank { if (hasTrackTitle) stationName else "Tuning stream metadata..." }

  val uniqueKey: String
    get() = "${rawTitle.trim().lowercase()}|${stationName.trim().lowercase()}"
}

enum class PlaybackStatus {
  IDLE,
  BUFFERING,
  PLAYING,
  PAUSED,
  STOPPED,
  ERROR,
}

data class PlaybackUiState(
  val status: PlaybackStatus = PlaybackStatus.IDLE,
  val currentStation: RadioStation? = null,
  val currentTrack: TrackInfo = TrackInfo(),
  val isMuted: Boolean = false,
  val errorMessage: String? = null,
  val sessionHistory: List<TrackInfo> = emptyList(),
  val sleepTimerMinutesRemaining: Int? = null,
  val signalLatencyMs: Int? = null,
)

enum class MatrixPalettePreset(
  val label: String,
  val primaryHex: Long,
  val accentHex: Long,
  val dimHex: Long,
  val bgHex: Long,
  val surfaceHex: Long,
) {
  CLASSIC_GREEN(
    label = "Matrix Green",
    primaryHex = 0xFF00FF41,
    accentHex = 0xFF8AFFA8,
    dimHex = 0xFF008F11,
    bgHex = 0xFF020703,
    surfaceHex = 0xFF07140A,
  ),
  NEON_CYAN(
    label = "Cyber Cyan",
    primaryHex = 0xFF00E5FF,
    accentHex = 0xFF8CF2FF,
    dimHex = 0xFF007C91,
    bgHex = 0xFF02060A,
    surfaceHex = 0xFF06131A,
  ),
  AMBER_CRT(
    label = "Amber CRT",
    primaryHex = 0xFFFFB000,
    accentHex = 0xFFFFDC7A,
    dimHex = 0xFF9E6B00,
    bgHex = 0xFF080501,
    surfaceHex = 0xFF161004,
  ),
  RED_PILL(
    label = "Red Pill",
    primaryHex = 0xFFFF2A54,
    accentHex = 0xFFFF8AA2,
    dimHex = 0xFF99122F,
    bgHex = 0xFF090204,
    surfaceHex = 0xFF18070B,
  ),
}

data class WallpaperConfig(
  val enabled: Boolean = true,
  val speed: Float = 0.6f,       // 0.2f .. 1.0f
  val density: Float = 0.65f,    // 0.3f .. 1.0f
  val opacity: Float = 0.52f,    // 0.15f .. 0.85f
  val palette: MatrixPalettePreset = MatrixPalettePreset.CLASSIC_GREEN,
)

enum class AppTab(val label: String) {
  STATIONS("Stations"),
  DECK("Deck"),
  LOG("Tracks.txt"),
  CONFIG("Config"),
}

object TrackMetadataParser {
  fun parse(
    rawStreamTitle: String?,
    station: RadioStation?,
    timestampMillis: Long = System.currentTimeMillis(),
  ): TrackInfo {
    val cleaned = rawStreamTitle
      ?.replace("\u0000", "")
      ?.replace(Regex("\\s+"), " ")
      ?.trim()
      .orEmpty()

    if (cleaned.isBlank()) {
      return TrackInfo(
        rawTitle = "",
        artist = "",
        title = "",
        stationName = station?.name.orEmpty(),
        genreLabel = station?.genre?.label.orEmpty(),
        bitrateKbps = station?.bitrateKbps ?: 0,
        codec = station?.codec.orEmpty(),
        streamUrl = station?.streamUrl.orEmpty(),
        detectedAtMillis = timestampMillis,
      )
    }

    val separatorRegex = Regex("\\s[-–—|]\\s")
    val parts = separatorRegex.split(cleaned, limit = 2)
    val artist = if (parts.size == 2) parts[0].trim() else ""
    val title = if (parts.size == 2) parts[1].trim() else cleaned

    return TrackInfo(
      rawTitle = cleaned,
      artist = artist,
      title = title,
      stationName = station?.name.orEmpty(),
      genreLabel = station?.genre?.label.orEmpty(),
      bitrateKbps = station?.bitrateKbps ?: 0,
      codec = station?.codec.orEmpty(),
      streamUrl = station?.streamUrl.orEmpty(),
      detectedAtMillis = timestampMillis,
    )
  }
}
