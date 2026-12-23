package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.cinevault.data.local.CineVaultDatabase
import com.example.cinevault.data.local.SearchHistoryEntity
import com.example.cinevault.data.local.SeedCatalog
import com.example.cinevault.data.local.WatchHistoryEntity
import com.example.cinevault.data.local.WatchlistEntity
import com.example.cinevault.data.local.CachedMovieEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: CineVaultDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, CineVaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches CineVault brand`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CineVault", context.getString(R.string.app_name))
    }

    @Test
    fun `offline cache stores movies watchlist history and searches`() = runBlocking {
        val dao = db.dao()
        dao.upsertMovies(SeedCatalog.defaultMovies.map(CachedMovieEntity::fromDomain))
        assertTrue(dao.countMovies() >= 10)

        dao.upsertWatchlist(
            WatchlistEntity(
                movieId = "tears_of_steel",
                title = "Horizon Breach",
                inWatchlist = true,
                favorite = true
            )
        )
        val wl = dao.observeWatchlistRecords().first()
        assertEquals(1, wl.size)
        assertTrue(wl.first().favorite)

        dao.upsertWatchHistory(
            WatchHistoryEntity(
                movieId = "tears_of_steel",
                title = "Horizon Breach",
                positionMs = 30_000L,
                durationMs = 600_000L,
                episodeNumber = 1
            )
        )
        val history = dao.observeWatchHistory().first()
        assertEquals(0.05f, history.first().progressFraction, 0.001f)

        dao.upsertSearchQuery(SearchHistoryEntity("Sci-Fi"))
        assertEquals("Sci-Fi", dao.observeSearchHistory().first().first().query)
    }
}
