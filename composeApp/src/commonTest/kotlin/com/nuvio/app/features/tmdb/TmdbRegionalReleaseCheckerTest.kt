package com.nuvio.app.features.tmdb

import com.nuvio.app.features.home.RegionalReleaseType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TmdbRegionalReleaseCheckerTest {

    @Test
    fun `normalizeCountryCode accepts valid 2-letter ISO codes`() {
        assertEquals("IT", TmdbRegionalReleaseChecker.normalizeCountryCode(" it "))
        assertEquals("", TmdbRegionalReleaseChecker.normalizeCountryCode(""))
        assertEquals("", TmdbRegionalReleaseChecker.normalizeCountryCode("ITA"))
        assertEquals("", TmdbRegionalReleaseChecker.normalizeCountryCode("12"))
    }

    @Test
    fun `evaluateMovieRegionalRelease distinguishes theatrical vs digital release`() {
        val today = "2026-06-01"
        val results = listOf(
            TmdbMovieReleaseDateCountry(
                iso31661 = "IT",
                releaseDates = listOf(
                    TmdbReleaseDate(releaseDate = "2026-05-15T00:00:00.000Z", type = 3),
                    TmdbReleaseDate(releaseDate = "2026-07-10T00:00:00.000Z", type = 4),
                ),
            ),
        )

        assertFalse(
            TmdbRegionalReleaseChecker.evaluateMovieRegionalRelease(
                results = results,
                countryCode = "IT",
                releaseType = RegionalReleaseType.ALL,
                todayIsoDate = today,
            ),
        )
        assertTrue(
            TmdbRegionalReleaseChecker.evaluateMovieRegionalRelease(
                results = results,
                countryCode = "IT",
                releaseType = RegionalReleaseType.DIGITAL_OR_PHYSICAL,
                todayIsoDate = today,
            ),
        )
    }

    @Test
    fun `evaluateTvRegionalLocalization checks IT providers or IT translation`() {
        val usTranslation = TmdbTvTranslation(
            iso31661 = "US",
            iso6391 = "en",
            data = TmdbTvTranslationData(name = "English Show"),
        )
        val itTranslation = TmdbTvTranslation(
            iso31661 = "IT",
            iso6391 = "it",
            data = TmdbTvTranslationData(name = "Serie Italiana"),
        )

        assertTrue(
            TmdbRegionalReleaseChecker.evaluateTvRegionalLocalization(
                providerCountries = setOf("US"),
                translations = listOf(usTranslation),
                countryCode = "IT",
                hadSuccessfulResponse = true,
            ),
        )
        assertFalse(
            TmdbRegionalReleaseChecker.evaluateTvRegionalLocalization(
                providerCountries = setOf("IT"),
                translations = listOf(usTranslation),
                countryCode = "IT",
                hadSuccessfulResponse = true,
            ),
        )
        assertFalse(
            TmdbRegionalReleaseChecker.evaluateTvRegionalLocalization(
                providerCountries = emptySet(),
                translations = listOf(usTranslation, itTranslation),
                countryCode = "IT",
                hadSuccessfulResponse = true,
            ),
        )
    }
}
