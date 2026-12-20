package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_tracks")
data class SavedTrackEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val artist: String,
  val title: String,
  val rawTitle: String,
  val stationName: String,
  val genreLabel: String,
  val bitrateKbps: Int,
  val codec: String,
  val streamUrl: String,
  val savedAtMillis: Long,
)

@Entity(tableName = "favorite_stations")
data class FavoriteStationEntity(
  @PrimaryKey val stationId: String,
  val addedAtMillis: Long = System.currentTimeMillis(),
)

@Dao
interface SavedTrackDao {
  @Query("SELECT * FROM saved_tracks ORDER BY savedAtMillis DESC")
  fun observeAll(): Flow<List<SavedTrackEntity>>

  @Query("SELECT * FROM saved_tracks ORDER BY savedAtMillis DESC")
  suspend fun getAllSnapshot(): List<SavedTrackEntity>

  @Query("SELECT COUNT(*) FROM saved_tracks WHERE LOWER(rawTitle) = LOWER(:rawTitle) AND LOWER(stationName) = LOWER(:stationName)")
  suspend fun countExact(rawTitle: String, stationName: String): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entity: SavedTrackEntity): Long

  @Query("DELETE FROM saved_tracks WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM saved_tracks")
  suspend fun clearAll()
}

@Dao
interface FavoriteStationDao {
  @Query("SELECT stationId FROM favorite_stations")
  fun observeIds(): Flow<List<String>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun add(entity: FavoriteStationEntity)

  @Query("DELETE FROM favorite_stations WHERE stationId = :stationId")
  suspend fun remove(stationId: String)
}

@Database(
  entities = [SavedTrackEntity::class, FavoriteStationEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class RadioDatabase : RoomDatabase() {
  abstract fun savedTrackDao(): SavedTrackDao
  abstract fun favoriteStationDao(): FavoriteStationDao

  companion object {
    @Volatile
    private var INSTANCE: RadioDatabase? = null

    fun getInstance(context: Context): RadioDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          RadioDatabase::class.java,
          "matrixradio.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}
