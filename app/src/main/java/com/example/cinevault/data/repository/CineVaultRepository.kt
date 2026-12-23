package com.example.cinevault.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.R
import com.example.cinevault.data.local.CachedCategoryEntity
import com.example.cinevault.data.local.CachedMovieEntity
import com.example.cinevault.data.local.CineVaultDao
import com.example.cinevault.data.local.CineVaultDatabase
import com.example.cinevault.data.local.SearchHistoryEntity
import com.example.cinevault.data.local.SeedCatalog
import com.example.cinevault.data.local.WatchHistoryEntity
import com.example.cinevault.data.local.WatchlistEntity
import com.example.cinevault.data.model.AdminConfig
import com.example.cinevault.data.model.AdminIdValidator
import com.example.cinevault.data.model.AdminPasscodeHash
import com.example.cinevault.data.model.AdminPasscodeHasher
import com.example.cinevault.data.model.AdminRecord
import com.example.cinevault.data.model.Category
import com.example.cinevault.data.model.ContentType
import com.example.cinevault.data.model.Movie
import com.example.cinevault.data.model.UrlValidator
import com.example.cinevault.data.model.WatchHistoryCloudItem
import com.example.cinevault.data.model.WatchlistCloudItem
import com.example.cinevault.data.remote.OperationType
import com.example.cinevault.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class CineVaultRepository(
    private val dao: CineVaultDao,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val passcodePrefs: SharedPreferences? = null
) {
    constructor(context: Context) : this(
        dao = CineVaultDatabase.getInstance(context.applicationContext).dao(),
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        passcodePrefs = context.applicationContext.getSharedPreferences(
            "cinevault_admin_passcode",
            Context.MODE_PRIVATE
        )
    )

    val moviesFlow: Flow<List<Movie>> = dao.observeAllMovies().map { list ->
        list.map { it.toDomain() }
    }

    val categoriesFlow: Flow<List<Category>> = dao.observeCategories().map { list ->
        list.map { it.toDomain() }
    }

    val watchlistFlow: Flow<List<WatchlistEntity>> = dao.observeWatchlistRecords()

    val watchHistoryFlow: Flow<List<WatchHistoryEntity>> = dao.observeWatchHistory()

    val searchHistoryFlow: Flow<List<String>> = dao.observeSearchHistory().map { list ->
        list.map { it.query }
    }

    suspend fun ensureLocalSeedLoaded() {
        dao.upsertCategories(SeedCatalog.defaultCategories.map(CachedCategoryEntity::fromDomain))

        if (dao.countMovies() == 0) {
            dao.upsertMovies(SeedCatalog.defaultMovies.map(CachedMovieEntity::fromDomain))
        } else {
            val seedById = SeedCatalog.defaultMovies.associateBy { it.id }
            val current = dao.observeAllMovies().first()
            val hasObsoleteSeed = current.any { it.createdBy == "system_seed" && it.id !in seedById }
            val problematicHosts = listOf(
                "gtv-videos-bucket",
                "bitdash-a.akamaihd.net",
                "tears-of-steel.mp4/.m3u8",
                "img_bipbop_adv_example_fmp4/master.m3u8",
                "bipbop_16x9_variant.m3u8",
                "pts_shift/master.m3u8",
                "assets.afcdn.com/video49/20210722/v_645516.m3u8"
            )
            if (hasObsoleteSeed) {
                dao.deleteObsoleteSeedMovies(seedById.keys.toList())
                dao.upsertMovies(SeedCatalog.defaultMovies.map(CachedMovieEntity::fromDomain))
            } else {
                val missingSeeds = SeedCatalog.defaultMovies.filter { seed ->
                    current.none { it.id == seed.id }
                }
                val toHeal = current.mapNotNull { entity ->
                    val seed = seedById[entity.id] ?: return@mapNotNull null
                    val allUrls = listOf(
                        entity.streamUrl,
                        entity.url360p,
                        entity.url480p,
                        entity.url720p,
                        entity.url1080p
                    )
                    val hasProblematicHost = allUrls.any { url ->
                        problematicHosts.any { bad -> url.contains(bad) }
                    }
                    if (hasProblematicHost || entity.posterUrl.isBlank()) {
                        CachedMovieEntity.fromDomain(seed)
                    } else {
                        null
                    }
                }
                val upsertBatch = missingSeeds.map(CachedMovieEntity::fromDomain) + toHeal
                if (upsertBatch.isNotEmpty()) {
                    dao.upsertMovies(upsertBatch)
                }
            }
        }
    }

    /**
     * Refreshes the public catalog from Firestore while keeping the offline Room cache intact
     * when offline or before the admin publishes cloud documents.
     */
    suspend fun refreshPublicCatalogFromCloud(): Result<Int> {
        return try {
            val isAdminUser = isCurrentUserAdmin()
            val movieQuery = if (isAdminUser) {
                db.collection("movies")
            } else {
                // Must match allow list rule: resource.data.available == true
                db.collection("movies").whereEqualTo("available", true)
            }
            val movieSnap = movieQuery.get().await()
            val cloudMovies = movieSnap.toObjects(
                Movie::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (cloudMovies.isNotEmpty()) {
                dao.upsertMovies(cloudMovies.map(CachedMovieEntity::fromDomain))
            }

            val catQuery = if (isAdminUser) {
                db.collection("categories")
            } else {
                db.collection("categories").whereEqualTo("active", true)
            }
            val catSnap = catQuery.get().await()
            val cloudCats = catSnap.toObjects(
                Category::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (cloudCats.isNotEmpty()) {
                dao.upsertCategories(cloudCats.map(CachedCategoryEntity::fromDomain))
            }
            Result.success(cloudMovies.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "movies")
            Result.failure(e)
        }
    }

    /**
     * Real-time public catalog observation using Query.snapshots() with rule-aligned filter.
     */
    fun observeCloudMovies(asAdmin: Boolean): Flow<List<Movie>> {
        val query = if (asAdmin) {
            db.collection("movies")
        } else {
            db.collection("movies").whereEqualTo("available", true)
        }
        return query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Movie::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.rating }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null) {
                    handleFirestoreError(firestoreError, OperationType.LIST, "movies")
                }
                throw error
            }
    }

    suspend fun toggleWatchlist(movie: Movie): Boolean {
        val existing = dao.getWatchlistRecord(movie.id)
        val newInWatchlist = !(existing?.inWatchlist ?: false)
        val fav = existing?.favorite ?: false
        if (!newInWatchlist && !fav) {
            dao.deleteWatchlist(movie.id)
            deleteCloudWatchlistItem(movie.id)
        } else {
            dao.upsertWatchlist(
                WatchlistEntity(
                    movieId = movie.id,
                    title = movie.title,
                    inWatchlist = newInWatchlist,
                    favorite = fav,
                    savedAtMs = System.currentTimeMillis()
                )
            )
            syncWatchlistItemToCloud(movie.id, movie.title, fav)
        }
        return newInWatchlist
    }

    suspend fun toggleFavorite(movie: Movie): Boolean {
        val existing = dao.getWatchlistRecord(movie.id)
        val newFav = !(existing?.favorite ?: false)
        val inList = existing?.inWatchlist ?: false
        if (!newFav && !inList) {
            dao.deleteWatchlist(movie.id)
            deleteCloudWatchlistItem(movie.id)
        } else {
            dao.upsertWatchlist(
                WatchlistEntity(
                    movieId = movie.id,
                    title = movie.title,
                    inWatchlist = inList,
                    favorite = newFav,
                    savedAtMs = System.currentTimeMillis()
                )
            )
            syncWatchlistItemToCloud(movie.id, movie.title, newFav)
        }
        return newFav
    }

    suspend fun saveWatchProgress(
        movie: Movie,
        positionMs: Long,
        durationMs: Long,
        episodeNumber: Int = 1
    ) {
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val safeEp = episodeNumber.coerceIn(1, 500)
        dao.upsertWatchHistory(
            WatchHistoryEntity(
                movieId = movie.id,
                title = movie.title,
                positionMs = safePos,
                durationMs = safeDur,
                episodeNumber = safeEp,
                watchedAtMs = System.currentTimeMillis()
            )
        )
        val uid = auth.currentUser?.uid ?: return
        if (!isValidDocId(movie.id)) return
        val docPath = "users/$uid/history/${movie.id}"
        try {
            val docRef = db.collection("users").document(uid).collection("history").document(movie.id)
            val payload = mapOf(
                "userId" to uid,
                "movieId" to movie.id,
                "title" to movie.title.take(120).ifBlank { "Untitled" },
                "positionMs" to safePos,
                "durationMs" to safeDur,
                "episodeNumber" to safeEp.toLong(),
                "watchedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
        }
    }

    suspend fun getSavedPositionMs(movieId: String): Long =
        dao.getWatchHistory(movieId)?.positionMs ?: 0L

    suspend fun clearWatchHistory() {
        dao.clearWatchHistory()
    }

    suspend fun addSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            dao.upsertSearchQuery(SearchHistoryEntity(query = clean, searchedAtMs = System.currentTimeMillis()))
        }
    }

    suspend fun removeSearchHistory(query: String) {
        dao.deleteSearchQuery(query)
    }

    suspend fun clearSearchHistory() {
        dao.clearSearchHistory()
    }

    suspend fun syncUserLibraryFromCloud(): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google to sync your library."))
        return try {
            val watchlistSnap = db.collection("users").document(uid)
                .collection("watchlist").get().await()
            val cloudWatchlist = watchlistSnap.toObjects(
                WatchlistCloudItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            cloudWatchlist.forEach { item ->
                if (item.movieId.isNotBlank()) {
                    dao.upsertWatchlist(
                        WatchlistEntity(
                            movieId = item.movieId,
                            title = item.title,
                            inWatchlist = true,
                            favorite = item.favorite,
                            savedAtMs = (item.savedAt ?: Timestamp.now()).toDate().time
                        )
                    )
                }
            }

            val historySnap = db.collection("users").document(uid)
                .collection("history").get().await()
            val cloudHistory = historySnap.toObjects(
                WatchHistoryCloudItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            cloudHistory.forEach { item ->
                if (item.movieId.isNotBlank()) {
                    dao.upsertWatchHistory(
                        WatchHistoryEntity(
                            movieId = item.movieId,
                            title = item.title,
                            positionMs = item.positionMs,
                            durationMs = item.durationMs,
                            episodeNumber = item.episodeNumber.toInt().coerceIn(1, 500),
                            watchedAtMs = (item.watchedAt ?: Timestamp.now()).toDate().time
                        )
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
            Result.failure(e)
        }
    }

    private suspend fun syncWatchlistItemToCloud(movieId: String, title: String, favorite: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (!isValidDocId(movieId)) return
        val docPath = "users/$uid/watchlist/$movieId"
        try {
            val docRef = db.collection("users").document(uid).collection("watchlist").document(movieId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to title.take(120).ifBlank { "Untitled" },
                        "favorite" to favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "movieId" to movieId,
                        "title" to title.take(120).ifBlank { "Untitled" },
                        "favorite" to favorite,
                        "savedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
        }
    }

    private suspend fun deleteCloudWatchlistItem(movieId: String) {
        val uid = auth.currentUser?.uid ?: return
        if (!isValidDocId(movieId)) return
        val docPath = "users/$uid/watchlist/$movieId"
        try {
            db.collection("users").document(uid).collection("watchlist").document(movieId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
        }
    }

    suspend fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.isEmailVerified && user.email.equals(AdminConfig.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)) {
            return true
        }
        return try {
            val adminDoc = db.collection("admins").document(user.uid).get().await()
            adminDoc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun saveMovieAsAdmin(movie: Movie): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google as an Admin first."))

        val cleanTitle = movie.title.trim()
        val cleanDesc = movie.description.trim()
        if (cleanTitle.isEmpty() || cleanTitle.length > 120) {
            return Result.failure(IllegalArgumentException("Title must be 1–120 characters."))
        }
        if (cleanDesc.isEmpty() || cleanDesc.length > 1200) {
            return Result.failure(IllegalArgumentException("Description must be 1–1200 characters."))
        }
        if (!UrlValidator.isValidHttpsUrl(movie.streamUrl)) {
            return Result.failure(IllegalArgumentException("Primary stream URL must start with https://"))
        }
        if (!UrlValidator.isValidHttpsUrlOrEmpty(movie.posterUrl) ||
            !UrlValidator.isValidHttpsUrlOrEmpty(movie.backdropUrl) ||
            !UrlValidator.isValidHttpsUrlOrEmpty(movie.trailerUrl) ||
            !UrlValidator.isValidHttpsUrlOrEmpty(movie.subtitleUrl) ||
            !UrlValidator.isValidHttpsUrlOrEmpty(movie.url360p) ||
            !UrlValidator.isValidHttpsUrlOrEmpty(movie.url480p) ||
            !UrlValidator.isValidHttpsUrlOrEmpty(movie.url720p) ||
            !UrlValidator.isValidHttpsUrlOrEmpty(movie.url1080p)
        ) {
            return Result.failure(IllegalArgumentException("All optional media URLs must be empty or use https://"))
        }

        val movieId = movie.id.ifBlank {
            cleanTitle.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(64)
                .ifBlank { "movie_${System.currentTimeMillis()}" }
        }
        val docPath = "movies/$movieId"
        return try {
            val docRef = db.collection("movies").document(movieId)
            val existingDoc = docRef.get().await()
            val normalizedType = ContentType.fromRaw(movie.contentType).name
            val boundedCategories = movie.categories.filter { it.isNotBlank() }.take(10)
            val boundedAudio = movie.audioTracks.filter { it.isNotBlank() }.take(8).ifEmpty { listOf("Original Stereo") }

            val baseFields = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "description" to cleanDesc,
                "releaseYear" to movie.releaseYear.coerceIn(1900L, 2100L),
                "durationMinutes" to movie.durationMinutes.coerceIn(1L, 600L),
                "genre" to movie.genre.trim().ifBlank { "Drama" }.take(40),
                "language" to movie.language.trim().ifBlank { "English" }.take(40),
                "rating" to movie.rating.coerceIn(0.0, 10.0),
                "contentType" to normalizedType,
                "categories" to boundedCategories,
                "posterUrl" to movie.posterUrl.trim(),
                "backdropUrl" to movie.backdropUrl.trim(),
                "posterPreset" to movie.parsedPreset.key,
                "streamUrl" to movie.streamUrl.trim(),
                "trailerUrl" to movie.trailerUrl.trim(),
                "subtitleUrl" to movie.subtitleUrl.trim(),
                "url360p" to movie.url360p.trim(),
                "url480p" to movie.url480p.trim(),
                "url720p" to movie.url720p.trim(),
                "url1080p" to movie.url1080p.trim(),
                "audioTracks" to boundedAudio,
                "available" to movie.available,
                "featured" to movie.featured,
                "seasonsCount" to movie.seasonsCount.coerceIn(0L, 50L),
                "episodesCount" to movie.episodesCount.coerceIn(0L, 500L),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (existingDoc.exists()) {
                docRef.update(baseFields).await()
            } else {
                baseFields["createdBy"] = uid
                baseFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(baseFields).await()
            }
            dao.upsertMovie(CachedMovieEntity.fromDomain(movie.copy(id = movieId, createdBy = uid)))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMovieAsAdmin(movieId: String): Result<Unit> {
        val docPath = "movies/$movieId"
        return try {
            require(isValidDocId(movieId)) { "Invalid movie ID" }
            db.collection("movies").document(movieId).delete().await()
            dao.deleteMovie(movieId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCategoryAsAdmin(category: Category): Result<Unit> {
        val cleanName = category.name.trim()
        val cleanSlug = category.slug.trim().lowercase().replace(Regex("[^a-z0-9_\\-]+"), "_")
        if (cleanName.isEmpty() || cleanName.length > 60 || cleanSlug.isEmpty() || cleanSlug.length > 60) {
            return Result.failure(IllegalArgumentException("Category name and slug must be 1–60 characters."))
        }
        val docPath = "categories/$cleanSlug"
        return try {
            val docRef = db.collection("categories").document(cleanSlug)
            val existing = docRef.get().await()
            val payload = mutableMapOf<String, Any>(
                "name" to cleanName,
                "slug" to cleanSlug,
                "displayOrder" to category.displayOrder.coerceIn(0L, 100L),
                "active" to category.active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            dao.upsertCategories(listOf(CachedCategoryEntity.fromDomain(category.copy(id = cleanSlug, slug = cleanSlug))))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCategoryAsAdmin(slug: String): Result<Unit> {
        return try {
            require(isValidDocId(slug)) { "Invalid category ID" }
            db.collection("categories").document(slug).delete().await()
            dao.deleteCategory(slug)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "categories/$slug")
            Result.failure(e)
        }
    }

    suspend fun publishStarterCatalogToCloud(): Result<Int> {
        return try {
            var count = 0
            for (cat in SeedCatalog.defaultCategories) {
                val res = saveCategoryAsAdmin(cat)
                if (res.isFailure) return Result.failure(res.exceptionOrNull() ?: Exception("Category seed failed"))
            }
            for (movie in SeedCatalog.defaultMovies) {
                val res = saveMovieAsAdmin(movie)
                if (res.isFailure) return Result.failure(res.exceptionOrNull() ?: Exception("Movie seed failed"))
                count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CineVaultRepo", "Starter catalog publish failed", e)
            Result.failure(e)
        }
    }

    suspend fun loadAdminRecords(): Result<List<AdminRecord>> {
        return try {
            val snap = db.collection("admins").get().await()
            val list = snap.toObjects(
                AdminRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.label.lowercase() }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "admins")
            Result.failure(e)
        }
    }

    suspend fun createAdminRecord(targetUid: String, label: String): Result<AdminRecord> {
        val creatorUid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google as an Admin first."))
        val cleanUid = targetUid.trim()
        val cleanLabel = label.trim()
        if (!AdminIdValidator.isValidAdminUid(cleanUid)) {
            return Result.failure(IllegalArgumentException("Admin UID must be 1–128 letters, digits, '_' or '-' characters."))
        }
        if (!AdminIdValidator.isValidLabel(cleanLabel)) {
            return Result.failure(IllegalArgumentException("Label must be 1–80 characters."))
        }
        val docPath = "admins/$cleanUid"
        return try {
            val docRef = db.collection("admins").document(cleanUid)
            if (docRef.get().await().exists()) {
                return Result.failure(IllegalStateException("This Admin ID is already registered."))
            }
            val payload = mapOf(
                "adminId" to cleanUid,
                "role" to "ADMIN",
                "label" to cleanLabel,
                "createdBy" to creatorUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                AdminRecord(
                    id = cleanUid,
                    adminId = cleanUid,
                    role = "ADMIN",
                    label = cleanLabel,
                    createdBy = creatorUid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAdminRecord(adminId: String): Result<Unit> {
        val currentUid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google as an Admin first."))
        val cleanUid = adminId.trim()
        if (!AdminIdValidator.isValidAdminUid(cleanUid)) {
            return Result.failure(IllegalArgumentException("Invalid Admin ID"))
        }
        if (cleanUid == currentUid) {
            return Result.failure(IllegalArgumentException("You cannot revoke your own active session Admin ID."))
        }
        val docPath = "admins/$cleanUid"
        return try {
            db.collection("admins").document(cleanUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun hasConfiguredAdminPasscode(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return loadStoredAdminPasscode(uid) != null
    }

    suspend fun configureAdminPasscode(passcode: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google as an Admin first."))
        if (!AdminPasscodeHasher.isValidPasscodeFormat(passcode)) {
            return Result.failure(
                IllegalArgumentException(
                    "Passcode must be ${AdminPasscodeHasher.MIN_PASSCODE_LENGTH}–${AdminPasscodeHasher.MAX_PASSCODE_LENGTH} characters."
                )
            )
        }
        val docPath = "users/$uid/settings/admin_passcode"
        return try {
            val hash = withContext(Dispatchers.Default) {
                AdminPasscodeHasher.createHash(passcode)
            }
            val payload = mapOf(
                "userId" to uid,
                "saltHex" to hash.saltHex,
                "hashHex" to hash.hashHex,
                "iterations" to hash.iterations,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("settings").document("admin_passcode")
                .set(payload)
                .await()
            cachePasscodeHash(uid, hash)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun verifyAdminPasscode(passcode: String): Result<Boolean> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in with Google as an Admin first."))
        val stored = loadStoredAdminPasscode(uid)
            ?: return Result.failure(IllegalStateException("No Admin passcode has been set yet."))
        val matched = withContext(Dispatchers.Default) {
            AdminPasscodeHasher.verify(passcode, stored)
        }
        return Result.success(matched)
    }

    suspend fun changeAdminPasscode(currentPasscode: String, newPasscode: String): Result<Unit> {
        val verified = verifyAdminPasscode(currentPasscode)
        if (verified.isFailure) {
            return Result.failure(verified.exceptionOrNull() ?: IllegalStateException("Verification failed."))
        }
        if (verified.getOrDefault(false).not()) {
            return Result.failure(IllegalArgumentException("Current passcode is incorrect."))
        }
        return configureAdminPasscode(newPasscode)
    }

    private suspend fun loadStoredAdminPasscode(uid: String): AdminPasscodeHash? {
        val docPath = "users/$uid/settings/admin_passcode"
        try {
            val snap = db.collection("users").document(uid)
                .collection("settings").document("admin_passcode")
                .get()
                .await()
            if (snap.exists()) {
                val saltHex = snap.getString("saltHex").orEmpty()
                val hashHex = snap.getString("hashHex").orEmpty()
                val iterations = (snap.getLong("iterations") ?: 0L).toInt()
                if (AdminPasscodeHasher.isValidStoredSaltHex(saltHex) &&
                    AdminPasscodeHasher.isValidStoredHashHex(hashHex) &&
                    iterations in 100_000..500_000
                ) {
                    val cloudHash = AdminPasscodeHash(saltHex, hashHex, iterations)
                    cachePasscodeHash(uid, cloudHash)
                    return cloudHash
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
        }
        return readCachedPasscodeHash(uid)
    }

    private fun cachePasscodeHash(uid: String, hash: AdminPasscodeHash) {
        passcodePrefs?.edit()
            ?.putString("salt_$uid", hash.saltHex)
            ?.putString("hash_$uid", hash.hashHex)
            ?.putInt("iter_$uid", hash.iterations)
            ?.apply()
    }

    private fun readCachedPasscodeHash(uid: String): AdminPasscodeHash? {
        val prefs = passcodePrefs ?: return null
        val salt = prefs.getString("salt_$uid", null).orEmpty()
        val hash = prefs.getString("hash_$uid", null).orEmpty()
        val iter = prefs.getInt("iter_$uid", 0)
        return if (AdminPasscodeHasher.isValidStoredSaltHex(salt) &&
            AdminPasscodeHasher.isValidStoredHashHex(hash) &&
            iter in 100_000..500_000
        ) {
            AdminPasscodeHash(salt, hash, iter)
        } else {
            null
        }
    }

    private fun isValidDocId(id: String): Boolean =
        id.length in 1..128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
}
