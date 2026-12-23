package com.example.cinevault.data.local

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
import com.example.cinevault.data.model.Category
import com.example.cinevault.data.model.Movie
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_movies")
data class CachedMovieEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val releaseYear: Long,
    val durationMinutes: Long,
    val genre: String,
    val language: String,
    val rating: Double,
    val contentType: String,
    val categoriesCsv: String,
    val posterUrl: String,
    val backdropUrl: String,
    val posterPreset: String,
    val streamUrl: String,
    val trailerUrl: String,
    val subtitleUrl: String,
    val url360p: String,
    val url480p: String,
    val url720p: String,
    val url1080p: String,
    val audioTracksCsv: String,
    val available: Boolean,
    val featured: Boolean,
    val seasonsCount: Long,
    val episodesCount: Long,
    val createdBy: String,
    val updatedAtMs: Long
) {
    fun toDomain(): Movie = Movie(
        id = id,
        title = title,
        description = description,
        releaseYear = releaseYear,
        durationMinutes = durationMinutes,
        genre = genre,
        language = language,
        rating = rating,
        contentType = contentType,
        categories = categoriesCsv.split("|").filter { it.isNotBlank() },
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        posterPreset = posterPreset,
        streamUrl = streamUrl,
        trailerUrl = trailerUrl,
        subtitleUrl = subtitleUrl,
        url360p = url360p,
        url480p = url480p,
        url720p = url720p,
        url1080p = url1080p,
        audioTracks = audioTracksCsv.split("|").filter { it.isNotBlank() }.ifEmpty { listOf("Original Stereo") },
        available = available,
        featured = featured,
        seasonsCount = seasonsCount,
        episodesCount = episodesCount,
        createdBy = createdBy
    )

    companion object {
        fun fromDomain(movie: Movie): CachedMovieEntity = CachedMovieEntity(
            id = movie.id,
            title = movie.title,
            description = movie.description,
            releaseYear = movie.releaseYear,
            durationMinutes = movie.durationMinutes,
            genre = movie.genre,
            language = movie.language,
            rating = movie.rating,
            contentType = movie.contentType,
            categoriesCsv = movie.categories.joinToString("|"),
            posterUrl = movie.posterUrl,
            backdropUrl = movie.backdropUrl,
            posterPreset = movie.posterPreset,
            streamUrl = movie.streamUrl,
            trailerUrl = movie.trailerUrl,
            subtitleUrl = movie.subtitleUrl,
            url360p = movie.url360p,
            url480p = movie.url480p,
            url720p = movie.url720p,
            url1080p = movie.url1080p,
            audioTracksCsv = movie.audioTracks.joinToString("|"),
            available = movie.available,
            featured = movie.featured,
            seasonsCount = movie.seasonsCount,
            episodesCount = movie.episodesCount,
            createdBy = movie.createdBy,
            updatedAtMs = System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "cached_categories")
data class CachedCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val slug: String,
    val displayOrder: Long,
    val active: Boolean
) {
    fun toDomain(): Category = Category(
        id = id,
        name = name,
        slug = slug,
        displayOrder = displayOrder,
        active = active
    )

    companion object {
        fun fromDomain(cat: Category): CachedCategoryEntity = CachedCategoryEntity(
            id = cat.id.ifBlank { cat.slug },
            name = cat.name,
            slug = cat.slug,
            displayOrder = cat.displayOrder,
            active = cat.active
        )
    }
}

@Entity(tableName = "watchlist_items")
data class WatchlistEntity(
    @PrimaryKey val movieId: String,
    val title: String,
    val inWatchlist: Boolean,
    val favorite: Boolean,
    val savedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val movieId: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val episodeNumber: Int = 1,
    val watchedAtMs: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface CineVaultDao {
    @Query("SELECT * FROM cached_movies ORDER BY featured DESC, rating DESC")
    fun observeAllMovies(): Flow<List<CachedMovieEntity>>

    @Query("SELECT COUNT(*) FROM cached_movies")
    suspend fun countMovies(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMovies(movies: List<CachedMovieEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMovie(movie: CachedMovieEntity)

    @Query("DELETE FROM cached_movies WHERE id = :id")
    suspend fun deleteMovie(id: String)

    @Query("DELETE FROM cached_movies WHERE createdBy = 'system_seed' AND id NOT IN (:keepIds)")
    suspend fun deleteObsoleteSeedMovies(keepIds: List<String>)

    @Query("SELECT * FROM cached_categories ORDER BY displayOrder ASC")
    fun observeCategories(): Flow<List<CachedCategoryEntity>>

    @Query("SELECT COUNT(*) FROM cached_categories")
    suspend fun countCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategories(categories: List<CachedCategoryEntity>)

    @Query("DELETE FROM cached_categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("SELECT * FROM watchlist_items ORDER BY savedAtMs DESC")
    fun observeWatchlistRecords(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM watchlist_items WHERE movieId = :movieId LIMIT 1")
    suspend fun getWatchlistRecord(movieId: String): WatchlistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlist(item: WatchlistEntity)

    @Query("DELETE FROM watchlist_items WHERE movieId = :movieId")
    suspend fun deleteWatchlist(movieId: String)

    @Query("SELECT * FROM watch_history ORDER BY watchedAtMs DESC")
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE movieId = :movieId LIMIT 1")
    suspend fun getWatchHistory(movieId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchHistory(item: WatchHistoryEntity)

    @Query("DELETE FROM watch_history")
    suspend fun clearWatchHistory()

    @Query("SELECT * FROM search_history ORDER BY searchedAtMs DESC LIMIT 12")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchQuery(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteSearchQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}

@Database(
    entities = [
        CachedMovieEntity::class,
        CachedCategoryEntity::class,
        WatchlistEntity::class,
        WatchHistoryEntity::class,
        SearchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CineVaultDatabase : RoomDatabase() {
    abstract fun dao(): CineVaultDao

    companion object {
        @Volatile
        private var instance: CineVaultDatabase? = null

        fun getInstance(context: Context): CineVaultDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CineVaultDatabase::class.java,
                    "cinevault_cache.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
