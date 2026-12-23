package com.example.cinevault.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ContentType(val label: String) {
    MOVIE("Movie"),
    SERIES("Web Series");

    companion object {
        fun fromRaw(raw: String?): ContentType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MOVIE
    }
}

enum class VideoQuality(val label: String, val maxHeightPx: Int) {
    AUTO("Auto", Int.MAX_VALUE),
    Q_360P("360p", 360),
    Q_480P("480p", 480),
    Q_720P("720p", 720),
    Q_1080P("1080p", 1080)
}

enum class PosterPreset(val key: String, val displayName: String) {
    HERO_SOLARIS("hero_solaris", "Cosmic Sci-Fi"),
    POSTER_NOIR("poster_noir", "Kolkata Noir"),
    POSTER_EPIC("poster_epic", "Golden Epic"),
    POSTER_ROMANCE("poster_romance", "Himalayan Express");

    companion object {
        fun fromKey(key: String?): PosterPreset =
            entries.firstOrNull { it.key == key } ?: HERO_SOLARIS
    }
}

object AdminConfig {
    const val BOOTSTRAP_ADMIN_EMAIL = "jinarulsk493@gmail.com"
}

object UrlValidator {
    fun isValidHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        return trimmed.length in 10..500 && trimmed.startsWith("https://", ignoreCase = true)
    }

    fun isValidHttpsUrlOrEmpty(url: String?): Boolean {
        if (url.isNullOrBlank()) return true
        return isValidHttpsUrl(url)
    }
}

@Keep
@IgnoreExtraProperties
data class Movie(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val releaseYear: Long = 2025L,
    val durationMinutes: Long = 120L,
    val genre: String = "Drama",
    val language: String = "English",
    val rating: Double = 8.0,
    val contentType: String = ContentType.MOVIE.name,
    val categories: List<String> = emptyList(),
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val posterPreset: String = PosterPreset.HERO_SOLARIS.key,
    val streamUrl: String = "",
    val trailerUrl: String = "",
    val subtitleUrl: String = "",
    val url360p: String = "",
    val url480p: String = "",
    val url720p: String = "",
    val url1080p: String = "",
    val audioTracks: List<String> = listOf("Original Stereo"),
    val available: Boolean = true,
    val featured: Boolean = false,
    val seasonsCount: Long = 0L,
    val episodesCount: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: ContentType
        get() = ContentType.fromRaw(contentType)

    val parsedPreset: PosterPreset
        get() = PosterPreset.fromKey(posterPreset)

    fun streamUrlForQuality(quality: VideoQuality): String {
        val candidate = when (quality) {
            VideoQuality.Q_360P -> url360p
            VideoQuality.Q_480P -> url480p
            VideoQuality.Q_720P -> url720p
            VideoQuality.Q_1080P -> url1080p
            VideoQuality.AUTO -> streamUrl
        }
        return if (UrlValidator.isValidHttpsUrl(candidate)) candidate else streamUrl
    }

    val effectiveTrailerUrl: String
        get() = if (UrlValidator.isValidHttpsUrl(trailerUrl)) trailerUrl else streamUrl
}

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val displayOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchlistCloudItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val movieId: String = "",
    val title: String = "",
    val favorite: Boolean = false,
    @ServerTimestamp val savedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryCloudItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val movieId: String = "",
    val title: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val episodeNumber: Long = 1L,
    @ServerTimestamp val watchedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val role: String = "ADMIN",
    val label: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object AdminIdValidator {
    private val idRegex = Regex("^[a-zA-Z0-9_\\-]+$")

    fun isValidAdminUid(uid: String?): Boolean {
        val clean = uid?.trim().orEmpty()
        return clean.length in 1..128 && idRegex.matches(clean)
    }

    fun isValidLabel(label: String?): Boolean {
        val clean = label?.trim().orEmpty()
        return clean.length in 1..80
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
