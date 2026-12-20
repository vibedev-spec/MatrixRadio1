package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.MatrixPalettePreset
import com.example.model.WallpaperConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.matrixDataStore: DataStore<Preferences> by preferencesDataStore(name = "matrixradio_prefs")

class PreferencesRepository(private val context: Context) {

  private object Keys {
    val RAIN_ENABLED = booleanPreferencesKey("rain_enabled")
    val RAIN_SPEED = floatPreferencesKey("rain_speed")
    val RAIN_DENSITY = floatPreferencesKey("rain_density")
    val RAIN_OPACITY = floatPreferencesKey("rain_opacity")
    val PALETTE_NAME = stringPreferencesKey("palette_name")
    val AUTO_LOG_TRACKS = booleanPreferencesKey("auto_log_tracks")
    val LAST_STATION_ID = stringPreferencesKey("last_station_id")
  }

  val wallpaperConfig: Flow<WallpaperConfig> = context.matrixDataStore.data.map { prefs ->
    val paletteName = prefs[Keys.PALETTE_NAME] ?: MatrixPalettePreset.CLASSIC_GREEN.name
    val palette = runCatching { MatrixPalettePreset.valueOf(paletteName) }
      .getOrDefault(MatrixPalettePreset.CLASSIC_GREEN)
    WallpaperConfig(
      enabled = prefs[Keys.RAIN_ENABLED] ?: true,
      speed = (prefs[Keys.RAIN_SPEED] ?: 0.6f).coerceIn(0.2f, 1.0f),
      density = (prefs[Keys.RAIN_DENSITY] ?: 0.65f).coerceIn(0.3f, 1.0f),
      opacity = (prefs[Keys.RAIN_OPACITY] ?: 0.52f).coerceIn(0.15f, 0.85f),
      palette = palette,
    )
  }

  val autoLogTracks: Flow<Boolean> = context.matrixDataStore.data.map { prefs ->
    prefs[Keys.AUTO_LOG_TRACKS] ?: false
  }

  val lastStationId: Flow<String?> = context.matrixDataStore.data.map { prefs ->
    prefs[Keys.LAST_STATION_ID]
  }

  suspend fun updateWallpaperConfig(config: WallpaperConfig) {
    context.matrixDataStore.edit { prefs ->
      prefs[Keys.RAIN_ENABLED] = config.enabled
      prefs[Keys.RAIN_SPEED] = config.speed
      prefs[Keys.RAIN_DENSITY] = config.density
      prefs[Keys.RAIN_OPACITY] = config.opacity
      prefs[Keys.PALETTE_NAME] = config.palette.name
    }
  }

  suspend fun setAutoLogTracks(enabled: Boolean) {
    context.matrixDataStore.edit { prefs ->
      prefs[Keys.AUTO_LOG_TRACKS] = enabled
    }
  }

  suspend fun setLastStationId(id: String) {
    context.matrixDataStore.edit { prefs ->
      prefs[Keys.LAST_STATION_ID] = id
    }
  }
}
