package com.example.cinevault.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cinevault.data.local.WatchHistoryEntity
import com.example.cinevault.data.local.WatchlistEntity
import com.example.cinevault.data.model.AdminRecord
import com.example.cinevault.data.model.Category
import com.example.cinevault.data.model.Movie
import com.example.cinevault.data.repository.CineVaultRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeShelf(
    val slug: String,
    val title: String,
    val movies: List<Movie>
)

data class SearchFilterState(
    val query: String = "",
    val selectedGenre: String = "All",
    val selectedLanguage: String = "All"
)

data class MainUiState(
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val movies: List<Movie> = emptyList(),
    val categories: List<Category> = emptyList(),
    val watchlistRecords: List<WatchlistEntity> = emptyList(),
    val watchHistory: List<WatchHistoryEntity> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val searchFilter: SearchFilterState = SearchFilterState(),
    val currentUser: FirebaseUser? = null,
    val isAdmin: Boolean = false,
    val isAdminChecking: Boolean = false,
    val hasAdminPasscode: Boolean? = null,
    val isAdminUnlocked: Boolean = false,
    val isPasscodeBusy: Boolean = false,
    val adminPasscodeError: String? = null,
    val adminRecords: List<AdminRecord> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val publishedMovies: List<Movie>
        get() = movies.filter { it.available }

    val featuredMovies: List<Movie>
        get() = publishedMovies.filter { it.featured }.ifEmpty { publishedMovies.take(3) }

    val watchlistIds: Set<String>
        get() = watchlistRecords.filter { it.inWatchlist }.map { it.movieId }.toSet()

    val favoriteIds: Set<String>
        get() = watchlistRecords.filter { it.favorite }.map { it.movieId }.toSet()

    val watchlistMovies: List<Movie>
        get() = watchlistRecords.filter { it.inWatchlist }
            .mapNotNull { rec -> movies.firstOrNull { it.id == rec.movieId } }

    val favoriteMovies: List<Movie>
        get() = watchlistRecords.filter { it.favorite }
            .mapNotNull { rec -> movies.firstOrNull { it.id == rec.movieId } }

    val continueWatching: List<Pair<Movie, WatchHistoryEntity>>
        get() = watchHistory
            .filter { it.positionMs > 2_000L && it.progressFraction < 0.96f }
            .mapNotNull { h -> movies.firstOrNull { it.id == h.movieId }?.let { it to h } }

    val historyMovies: List<Pair<Movie, WatchHistoryEntity>>
        get() = watchHistory
            .mapNotNull { h -> movies.firstOrNull { it.id == h.movieId }?.let { it to h } }

    val shelves: List<HomeShelf>
        get() {
            val active = publishedMovies
            val orderedCats = categories.filter { it.active }.sortedBy { it.displayOrder }
            val result = orderedCats.mapNotNull { cat ->
                val list = active.filter { cat.slug in it.categories }
                if (list.isEmpty()) null else HomeShelf(cat.slug, cat.name, list)
            }.toMutableList()

            val recommended = recommendedMovies
            if (recommended.isNotEmpty()) {
                result.add(HomeShelf("recommended", "Recommended For You", recommended))
            }
            return result
        }

    val recommendedMovies: List<Movie>
        get() {
            val preferredGenres = (favoriteMovies + watchlistMovies + continueWatching.map { it.first })
                .map { it.genre }.toSet()
            val watchedIds = watchHistory.map { it.movieId }.toSet()
            return publishedMovies
                .sortedWith(
                    compareByDescending<Movie> { it.genre in preferredGenres }
                        .thenByDescending { it.id !in watchedIds }
                        .thenByDescending { it.rating }
                )
                .take(8)
        }

    val availableGenres: List<String>
        get() = listOf("All") + publishedMovies.map { it.genre }.distinct().sorted()

    val availableLanguages: List<String>
        get() = listOf("All") + publishedMovies.map { it.language }.distinct().sorted()

    val filteredSearchResults: List<Movie>
        get() {
            val q = searchFilter.query.trim().lowercase()
            return publishedMovies.filter { movie ->
                val matchesQuery = q.isEmpty() ||
                    movie.title.lowercase().contains(q) ||
                    movie.genre.lowercase().contains(q) ||
                    movie.language.lowercase().contains(q) ||
                    movie.description.lowercase().contains(q)
                val matchesGenre = searchFilter.selectedGenre == "All" ||
                    movie.genre.equals(searchFilter.selectedGenre, ignoreCase = true)
                val matchesLang = searchFilter.selectedLanguage == "All" ||
                    movie.language.equals(searchFilter.selectedLanguage, ignoreCase = true)
                matchesQuery && matchesGenre && matchesLang
            }
        }

    val searchSuggestions: List<String>
        get() {
            val q = searchFilter.query.trim().lowercase()
            val pool = publishedMovies.flatMap { listOf(it.title, it.genre, it.language) }.distinct()
            return if (q.isEmpty()) pool.take(6)
            else pool.filter { it.lowercase().contains(q) && !it.equals(q, ignoreCase = true) }.take(6)
        }

    fun movieById(id: String): Movie? = movies.firstOrNull { it.id == id }

    fun relatedTo(movie: Movie): List<Movie> =
        publishedMovies
            .filter { it.id != movie.id }
            .sortedWith(
                compareByDescending<Movie> { it.genre == movie.genre }
                    .thenByDescending { it.language == movie.language }
                    .thenByDescending { it.rating }
            )
            .take(6)
}

class CineVaultViewModel(
    private val repository: CineVaultRepository,
    private val auth: FirebaseAuth = Firebase.auth
) : ViewModel() {

    private val _isInitialLoading = MutableStateFlow(true)
    private val _isRefreshing = MutableStateFlow(false)
    private val _searchFilter = MutableStateFlow(SearchFilterState())
    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    private val _isAdmin = MutableStateFlow(false)
    private val _isAdminChecking = MutableStateFlow(false)
    private val _hasAdminPasscode = MutableStateFlow<Boolean?>(null)
    private val _isAdminUnlocked = MutableStateFlow(false)
    private val _isPasscodeBusy = MutableStateFlow(false)
    private val _adminPasscodeError = MutableStateFlow<String?>(null)
    private val _adminRecords = MutableStateFlow<List<AdminRecord>>(emptyList())
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUser.value = user
        if (user != null) {
            checkAdminAndSync(user)
        } else {
            _isAdmin.value = false
            _hasAdminPasscode.value = null
            _isAdminUnlocked.value = false
            _adminPasscodeError.value = null
            _adminRecords.value = emptyList()
        }
    }

    private val localDataFlow = combine(
        repository.moviesFlow,
        repository.categoriesFlow,
        repository.watchlistFlow,
        repository.watchHistoryFlow,
        repository.searchHistoryFlow
    ) { movies, categories, watchlist, history, searchHistory ->
        LocalBundle(movies, categories, watchlist, history, searchHistory)
    }

    private val metaFlow = combine(
        _isInitialLoading,
        _isRefreshing,
        _searchFilter,
        _currentUser,
        _isAdmin
    ) { initLoad, refreshing, filter, user, admin ->
        MetaBundle(initLoad, refreshing, filter, user, admin)
    }

    private val passcodeBundleFlow = combine(
        _hasAdminPasscode,
        _isAdminUnlocked,
        _isPasscodeBusy,
        _adminPasscodeError
    ) { hasCode, unlocked, busy, err ->
        PasscodeUiBundle(hasCode, unlocked, busy, err)
    }

    private val adminBundleFlow = combine(
        _isAdminChecking,
        _adminRecords,
        _statusMessage,
        _errorMessage
    ) { adminChecking, admins, status, error ->
        AdminUiBundle(adminChecking, admins, status, error)
    }

    val uiState: StateFlow<MainUiState> = combine(
        localDataFlow,
        metaFlow,
        adminBundleFlow,
        passcodeBundleFlow
    ) { local, meta, adminUi, passcodeUi ->
        MainUiState(
            isInitialLoading = meta.isInitialLoading && local.movies.isEmpty(),
            isRefreshing = meta.isRefreshing,
            movies = local.movies,
            categories = local.categories,
            watchlistRecords = local.watchlist,
            watchHistory = local.history,
            searchHistory = local.searchHistory,
            searchFilter = meta.searchFilter,
            currentUser = meta.currentUser,
            isAdmin = meta.isAdmin,
            isAdminChecking = adminUi.isAdminChecking,
            hasAdminPasscode = passcodeUi.hasAdminPasscode,
            isAdminUnlocked = passcodeUi.isAdminUnlocked,
            isPasscodeBusy = passcodeUi.isPasscodeBusy,
            adminPasscodeError = passcodeUi.adminPasscodeError,
            adminRecords = adminUi.adminRecords,
            statusMessage = adminUi.statusMessage,
            errorMessage = adminUi.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState()
    )

    init {
        auth.addAuthStateListener(authListener)
        viewModelScope.launch {
            repository.ensureLocalSeedLoaded()
            _isInitialLoading.value = false
            refreshCatalog(showIndicator = false)
        }
        auth.currentUser?.let { checkAdminAndSync(it) }
    }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authListener)
    }

    private fun checkAdminAndSync(user: FirebaseUser) {
        viewModelScope.launch {
            _isAdminChecking.value = true
            try {
                _isAdmin.value = repository.isCurrentUserAdmin()
                repository.syncUserLibraryFromCloud()
                if (_isAdmin.value) {
                    _hasAdminPasscode.value = repository.hasConfiguredAdminPasscode()
                    repository.refreshPublicCatalogFromCloud()
                    repository.loadAdminRecords().onSuccess { _adminRecords.value = it }
                } else {
                    _hasAdminPasscode.value = null
                    _isAdminUnlocked.value = false
                    _adminRecords.value = emptyList()
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isAdminChecking.value = false
            }
        }
    }

    fun refreshCatalog(showIndicator: Boolean = true) {
        viewModelScope.launch {
            if (showIndicator) _isRefreshing.value = true
            try {
                val res = repository.refreshPublicCatalogFromCloud()
                if (res.isFailure && showIndicator) {
                    _statusMessage.value = "Showing offline cached catalog"
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun onAuthStateChanged() {
        val user = auth.currentUser
        _currentUser.value = user
        if (user != null) {
            _statusMessage.value = "Signed in as ${user.email ?: user.displayName ?: "Viewer"}"
            checkAdminAndSync(user)
        } else {
            _isAdmin.value = false
        }
    }

    fun toggleWatchlist(movie: Movie) {
        viewModelScope.launch {
            val saved = repository.toggleWatchlist(movie)
            _statusMessage.value = if (saved) "Added to Watchlist" else "Removed from Watchlist"
        }
    }

    fun toggleFavorite(movie: Movie) {
        viewModelScope.launch {
            val fav = repository.toggleFavorite(movie)
            _statusMessage.value = if (fav) "Added to Favorites" else "Removed from Favorites"
        }
    }

    fun saveWatchProgress(movie: Movie, positionMs: Long, durationMs: Long, episode: Int = 1) {
        viewModelScope.launch {
            repository.saveWatchProgress(movie, positionMs, durationMs, episode)
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            repository.clearWatchHistory()
            _statusMessage.value = "Watch history cleared"
        }
    }

    fun updateSearchQuery(query: String) {
        _searchFilter.value = _searchFilter.value.copy(query = query)
    }

    fun submitSearch(query: String) {
        _searchFilter.value = _searchFilter.value.copy(query = query)
        viewModelScope.launch {
            repository.addSearchHistory(query)
        }
    }

    fun selectGenre(genre: String) {
        _searchFilter.value = _searchFilter.value.copy(selectedGenre = genre)
    }

    fun selectLanguage(language: String) {
        _searchFilter.value = _searchFilter.value.copy(selectedLanguage = language)
    }

    fun removeSearchHistory(query: String) {
        viewModelScope.launch { repository.removeSearchHistory(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            _statusMessage.value = "Search history cleared"
        }
    }

    fun saveMovie(movie: Movie) {
        viewModelScope.launch {
            val result = repository.saveMovieAsAdmin(movie)
            result.onSuccess {
                _statusMessage.value = "Saved \"${movie.title}\" to catalog"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to save movie"
            }
        }
    }

    fun deleteMovie(movie: Movie) {
        viewModelScope.launch {
            val result = repository.deleteMovieAsAdmin(movie.id)
            result.onSuccess {
                _statusMessage.value = "Removed \"${movie.title}\""
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to delete movie"
            }
        }
    }

    fun saveCategory(category: Category) {
        viewModelScope.launch {
            val result = repository.saveCategoryAsAdmin(category)
            result.onSuccess {
                _statusMessage.value = "Saved category \"${category.name}\""
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to save category"
            }
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            val result = repository.deleteCategoryAsAdmin(category.slug)
            result.onSuccess {
                _statusMessage.value = "Removed category \"${category.name}\""
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to remove category"
            }
        }
    }

    fun publishStarterCatalog() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val res = repository.publishStarterCatalogToCloud()
            _isRefreshing.value = false
            res.onSuccess { count ->
                _statusMessage.value = "Published $count open-cinema titles to Firestore"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to publish catalog"
            }
        }
    }

    fun createAdminId(targetUid: String, label: String) {
        viewModelScope.launch {
            val res = repository.createAdminRecord(targetUid, label)
            res.onSuccess { record ->
                _adminRecords.value = (_adminRecords.value.filterNot { it.adminId == record.adminId } + record)
                    .sortedBy { it.label.lowercase() }
                _statusMessage.value = "Created Admin ID for ${record.label}"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to create Admin ID"
            }
        }
    }

    fun deleteAdminId(adminId: String) {
        viewModelScope.launch {
            val res = repository.deleteAdminRecord(adminId)
            res.onSuccess {
                _adminRecords.value = _adminRecords.value.filterNot { it.adminId == adminId }
                _statusMessage.value = "Revoked Admin ID"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Failed to revoke Admin ID"
            }
        }
    }

    fun setupAdminPasscode(passcode: String, confirmPasscode: String) {
        if (passcode != confirmPasscode) {
            _adminPasscodeError.value = "Passcodes do not match."
            return
        }
        viewModelScope.launch {
            _isPasscodeBusy.value = true
            _adminPasscodeError.value = null
            try {
                val res = repository.configureAdminPasscode(passcode)
                res.onSuccess {
                    _hasAdminPasscode.value = true
                    _isAdminUnlocked.value = true
                    _statusMessage.value = "Admin Studio passcode saved and unlocked"
                }.onFailure { err ->
                    _adminPasscodeError.value = err.message ?: "Could not save Admin passcode."
                }
            } finally {
                _isPasscodeBusy.value = false
            }
        }
    }

    fun unlockAdminWithPasscode(passcode: String) {
        if (passcode.isBlank()) {
            _adminPasscodeError.value = "Enter your Admin passcode."
            return
        }
        viewModelScope.launch {
            _isPasscodeBusy.value = true
            _adminPasscodeError.value = null
            try {
                val res = repository.verifyAdminPasscode(passcode)
                res.onSuccess { matched ->
                    if (matched) {
                        _isAdminUnlocked.value = true
                        _statusMessage.value = "Admin Studio unlocked"
                    } else {
                        _adminPasscodeError.value = "Incorrect Admin passcode. Try again."
                    }
                }.onFailure { err ->
                    _adminPasscodeError.value = err.message ?: "Could not verify passcode."
                }
            } finally {
                _isPasscodeBusy.value = false
            }
        }
    }

    fun changeAdminPasscode(currentPasscode: String, newPasscode: String, confirmPasscode: String) {
        if (newPasscode != confirmPasscode) {
            _errorMessage.value = "New passcodes do not match."
            return
        }
        viewModelScope.launch {
            _isPasscodeBusy.value = true
            try {
                val res = repository.changeAdminPasscode(currentPasscode, newPasscode)
                res.onSuccess {
                    _statusMessage.value = "Admin passcode updated"
                }.onFailure { err ->
                    _errorMessage.value = err.message ?: "Failed to update Admin passcode"
                }
            } finally {
                _isPasscodeBusy.value = false
            }
        }
    }

    fun lockAdminSession() {
        _isAdminUnlocked.value = false
        _adminPasscodeError.value = null
        _statusMessage.value = "Admin Studio locked"
    }

    fun clearPasscodeError() {
        _adminPasscodeError.value = null
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun showError(message: String) {
        _errorMessage.value = message
    }

    private data class LocalBundle(
        val movies: List<Movie>,
        val categories: List<Category>,
        val watchlist: List<WatchlistEntity>,
        val history: List<WatchHistoryEntity>,
        val searchHistory: List<String>
    )

    private data class MetaBundle(
        val isInitialLoading: Boolean,
        val isRefreshing: Boolean,
        val searchFilter: SearchFilterState,
        val currentUser: FirebaseUser?,
        val isAdmin: Boolean
    )

    private data class AdminUiBundle(
        val isAdminChecking: Boolean,
        val adminRecords: List<AdminRecord>,
        val statusMessage: String?,
        val errorMessage: String?
    )

    private data class PasscodeUiBundle(
        val hasAdminPasscode: Boolean?,
        val isAdminUnlocked: Boolean,
        val isPasscodeBusy: Boolean,
        val adminPasscodeError: String?
    )
}
