package com.example.data

import com.example.model.RadioGenre
import com.example.model.RadioStation
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class RadioBrowserStationDto(
  @Json(name = "stationuuid") val uuid: String = "",
  @Json(name = "name") val name: String = "",
  @Json(name = "url_resolved") val urlResolved: String = "",
  @Json(name = "url") val url: String = "",
  @Json(name = "countrycode") val countryCode: String = "",
  @Json(name = "bitrate") val bitrate: Int = 0,
  @Json(name = "codec") val codec: String = "",
  @Json(name = "favicon") val favicon: String = "",
  @Json(name = "tags") val tags: String = "",
  @Json(name = "hls") val hls: Int = 0,
  @Json(name = "lastcheckok") val lastCheckOk: Int = 1,
)

interface RadioBrowserApi {
  @GET("json/stations/bytag/{tag}")
  suspend fun getStationsByTag(
    @Path("tag") tag: String,
    @Query("limit") limit: Int = 20,
    @Query("order") order: String = "clickcount",
    @Query("reverse") reverse: Boolean = true,
    @Query("hidebroken") hideBroken: Boolean = true,
  ): List<RadioBrowserStationDto>

  @GET("json/stations/search")
  suspend fun searchStations(
    @Query("name") query: String,
    @Query("limit") limit: Int = 25,
    @Query("order") order: String = "clickcount",
    @Query("reverse") reverse: Boolean = true,
    @Query("hidebroken") hideBroken: Boolean = true,
  ): List<RadioBrowserStationDto>
}

class RadioDirectoryRepository {
  private val mirrors = listOf(
    "https://de1.api.radio-browser.info/",
    "https://at1.api.radio-browser.info/",
    "https://fr1.api.radio-browser.info/",
  )

  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(7, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .addInterceptor { chain ->
      val req = chain.request().newBuilder()
        .header("User-Agent", "MatrixRadio/1.0 Android")
        .build()
      chain.proceed(req)
    }
    .build()

  private fun apiFor(baseUrl: String): RadioBrowserApi =
    Retrofit.Builder()
      .baseUrl(baseUrl)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(RadioBrowserApi::class.java)

  suspend fun fetchLiveStationsForGenre(genre: RadioGenre): List<RadioStation> =
    withContext(Dispatchers.IO) {
      if (genre == RadioGenre.ALL) {
        return@withContext emptyList()
      }
      for (mirror in mirrors) {
        try {
          val dtos = apiFor(mirror).getStationsByTag(tag = genre.apiTag, limit = 16)
          val mapped = mapDtos(dtos, genre)
          if (mapped.isNotEmpty()) return@withContext mapped
        } catch (_: Exception) {
          // Try next Radio Browser mirror
        }
      }
      emptyList()
    }

  suspend fun searchLiveStations(query: String): List<RadioStation> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.length < 2) return@withContext emptyList()
      for (mirror in mirrors) {
        try {
          val dtos = apiFor(mirror).searchStations(query = trimmed, limit = 20)
          val mapped = mapDtos(dtos, inferGenre(trimmed))
          if (mapped.isNotEmpty()) return@withContext mapped
        } catch (_: Exception) {
          // Try next mirror
        }
      }
      emptyList()
    }

  private fun mapDtos(
    dtos: List<RadioBrowserStationDto>,
    fallbackGenre: RadioGenre,
  ): List<RadioStation> {
    return dtos
      .asSequence()
      .filter { it.lastCheckOk == 1 }
      .filter { dto ->
        val rawUrl = dto.urlResolved.ifBlank { dto.url }
        rawUrl.startsWith("https://") || rawUrl.startsWith("http://")
      }
      .filter { dto ->
        val codec = dto.codec.uppercase()
        codec.isBlank() || codec.contains("MP3") || codec.contains("AAC") || codec.contains("OGG") || codec.contains("FLAC")
      }
      .distinctBy { dto -> (dto.urlResolved.ifBlank { dto.url }).lowercase() }
      .map { dto ->
        val streamUrl = dto.urlResolved.ifBlank { dto.url }
        val inferred = if (fallbackGenre == RadioGenre.ALL) {
          inferGenre(dto.tags + " " + dto.name)
        } else {
          fallbackGenre
        }
        RadioStation(
          id = "rb_${dto.uuid.ifBlank { streamUrl.hashCode().toString() }}",
          name = dto.name.trim().ifBlank { "Live Stream" },
          streamUrl = streamUrl,
          genre = inferred,
          country = dto.countryCode.uppercase().ifBlank { "NET" },
          bitrateKbps = if (dto.bitrate > 0) dto.bitrate else 128,
          codec = dto.codec.uppercase().ifBlank { "STREAM" },
          faviconUrl = dto.favicon,
          tags = dto.tags,
          isCurated = false,
        )
      }
      .toList()
  }

  private fun inferGenre(text: String): RadioGenre {
    val lower = text.lowercase()
    return when {
      lower.contains("eurodance") || lower.contains("90s dance") -> RadioGenre.EURODANCE
      lower.contains("italo") -> RadioGenre.ITALO_DISCO
      lower.contains("power metal") || lower.contains("symphonic metal") || lower.contains("metal") -> RadioGenre.POWER_METAL
      lower.contains("classic rock") || lower.contains("rock") -> RadioGenre.CLASSIC_ROCK
      lower.contains("hip hop") || lower.contains("hip-hop") || lower.contains("rap") -> RadioGenre.HIP_HOP
      lower.contains("synthwave") || lower.contains("cyberpunk") || lower.contains("vaporwave") -> RadioGenre.SYNTHWAVE
      else -> RadioGenre.DANCE
    }
  }
}
