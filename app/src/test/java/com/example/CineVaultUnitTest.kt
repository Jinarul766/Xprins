package com.example

import com.example.cinevault.data.local.SeedCatalog
import com.example.cinevault.data.model.AdminIdValidator
import com.example.cinevault.data.model.AdminPasscodeHasher
import com.example.cinevault.data.model.ContentType
import com.example.cinevault.data.model.UrlValidator
import com.example.cinevault.data.model.VideoQuality
import com.example.cinevault.ui.AppLanguage
import com.example.cinevault.ui.AppStrings
import com.example.cinevault.ui.MainUiState
import com.example.cinevault.ui.SearchFilterState
import com.example.cinevault.ui.components.formatDurationMinutes
import com.example.cinevault.ui.components.formatTimeMs
import com.example.cinevault.ui.screens.resolveHeroPreviewUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CineVaultUnitTest {

    @Test
    fun `url validator enforces https only`() {
        assertTrue(UrlValidator.isValidHttpsUrl("https://example.com/stream.m3u8"))
        assertFalse(UrlValidator.isValidHttpsUrl("http://example.com/stream.m3u8"))
        assertFalse(UrlValidator.isValidHttpsUrl("javascript:alert(1)"))
        assertFalse(UrlValidator.isValidHttpsUrl("file:///etc/passwd"))
        assertTrue(UrlValidator.isValidHttpsUrlOrEmpty(""))
        assertFalse(UrlValidator.isValidHttpsUrlOrEmpty("http://insecure.example/a.jpg"))
    }

    @Test
    fun `all seed catalog streams use valid https legal sources`() {
        assertTrue(SeedCatalog.defaultMovies.size >= 12)
        assertTrue(SeedCatalog.defaultCategories.size >= 10)
        val blockedSubstrings = listOf(
            "gtv-videos-bucket",
            "bitdash-a.akamaihd.net",
            "bipbop_16x9_variant.m3u8",
            "img_bipbop_adv_example_fmp4"
        )
        SeedCatalog.defaultMovies.forEach { movie ->
            assertTrue("Stream must be https for ${movie.id}", UrlValidator.isValidHttpsUrl(movie.streamUrl))
            assertTrue("Trailer must be valid https or empty for ${movie.id}", UrlValidator.isValidHttpsUrlOrEmpty(movie.trailerUrl))
            assertTrue("Poster URL must be valid non-empty https for ${movie.id}", UrlValidator.isValidHttpsUrl(movie.posterUrl))
            blockedSubstrings.forEach { blocked ->
                assertFalse("Stream for ${movie.id} uses blocked host/pattern $blocked", movie.streamUrl.contains(blocked))
            }
        }
    }

    @Test
    fun `quality selector returns dedicated url or falls back safely`() {
        val movie = SeedCatalog.defaultMovies.first { it.id == "utopia_atoll_k_1951" }
        assertEquals(movie.url360p, movie.streamUrlForQuality(VideoQuality.Q_360P))
        assertEquals(movie.url1080p, movie.streamUrlForQuality(VideoQuality.Q_1080P))
        assertEquals(movie.streamUrl, movie.streamUrlForQuality(VideoQuality.AUTO))
    }

    @Test
    fun `search filtering filters by query genre and language`() {
        val state = MainUiState(
            isInitialLoading = false,
            movies = SeedCatalog.defaultMovies,
            categories = SeedCatalog.defaultCategories,
            searchFilter = SearchFilterState(
                query = "McLintock",
                selectedGenre = "Comedy",
                selectedLanguage = "English"
            )
        )
        val matches = state.filteredSearchResults
        assertTrue(matches.any { it.id == "mclintock_1963" })
        assertTrue(matches.all { it.genre == "Comedy" && it.language == "English" })
    }

    @Test
    fun `catalog includes multiple 2 to 3 hour full length movies`() {
        val fullLength = SeedCatalog.defaultMovies.filter { it.durationMinutes >= 119L }
        assertTrue("Expected at least 5 full-length (~2-3h) movies, found ${fullLength.size}", fullLength.size >= 5)
    }

    @Test
    fun `series entry exposes seasons and episodes metadata`() {
        val series = SeedCatalog.defaultMovies.first { it.parsedType == ContentType.SERIES }
        assertTrue(series.seasonsCount >= 1L)
        assertTrue(series.episodesCount >= 4L)
    }

    @Test
    fun `app language resolves english bengali and hindi bundles`() {
        val en = AppStrings.forLanguage(AppLanguage.ENGLISH)
        val bn = AppStrings.forLanguage(AppLanguage.BENGALI)
        val hi = AppStrings.forLanguage(AppLanguage.HINDI)

        assertEquals("Home", en.navHome)
        assertEquals("হোম", bn.navHome)
        assertEquals("होम", hi.navHome)

        assertEquals("Full-Length Movies (2–3 Hr)", en.shelfTitle("full_length", "Fallback"))
        assertEquals("সম্পূর্ণ মুভি (২–৩ ঘণ্টা)", bn.shelfTitle("full_length", "Fallback"))
        assertEquals("पूरी फिल्में (2–3 घंटे)", hi.shelfTitle("full_length", "Fallback"))
        assertEquals("PREVIEW", en.previewBadge)
        assertEquals("প্রিভিউ", bn.previewBadge)
        assertEquals("प्रीव्यू", hi.previewBadge)
    }

    @Test
    fun `hero preview url resolver picks safe https trailer`() {
        SeedCatalog.defaultMovies.filter { it.featured }.forEach { movie ->
            val preview = resolveHeroPreviewUrl(movie)
            assertTrue("Expected valid HTTPS preview URL for ${movie.id}", UrlValidator.isValidHttpsUrl(preview))
        }
    }

    @Test
    fun `admin id validator enforces safe uid and label bounds`() {
        assertTrue(AdminIdValidator.isValidAdminUid("alice_uid_001-XYZ"))
        assertFalse(AdminIdValidator.isValidAdminUid(""))
        assertFalse(AdminIdValidator.isValidAdminUid("bad/uid/path"))
        assertFalse(AdminIdValidator.isValidAdminUid("a".repeat(129)))
        assertTrue(AdminIdValidator.isValidLabel("Co-Admin (team@example.com)"))
        assertFalse(AdminIdValidator.isValidLabel("   "))
        assertFalse(AdminIdValidator.isValidLabel("x".repeat(81)))
    }

    @Test
    fun `admin passcode hasher produces unique salted hashes and verifies accurately`() {
        val samplePasscode = "Vault#Curator2026"
        val first = AdminPasscodeHasher.createHash(samplePasscode)
        val second = AdminPasscodeHasher.createHash(samplePasscode)

        assertTrue(AdminPasscodeHasher.isValidStoredSaltHex(first.saltHex))
        assertTrue(AdminPasscodeHasher.isValidStoredHashHex(first.hashHex))
        assertFalse("Each hash must use a fresh random salt", first.saltHex == second.saltHex)
        assertTrue(AdminPasscodeHasher.verify(samplePasscode, first))
        assertTrue(AdminPasscodeHasher.verify(samplePasscode, second))
        assertFalse(AdminPasscodeHasher.verify("wrong-passcode", first))
        assertFalse(AdminPasscodeHasher.isValidPasscodeFormat("12345"))
        assertTrue(AdminPasscodeHasher.isValidPasscodeFormat(samplePasscode))
    }

    @Test
    fun `time and duration formatters produce clean strings`() {
        assertEquals("02:05", formatTimeMs(125_000L))
        assertEquals("1:01:05", formatTimeMs(3_665_000L))
        assertEquals("2h 12m", formatDurationMinutes(132L))
        assertEquals("15m", formatDurationMinutes(15L))
    }
}
