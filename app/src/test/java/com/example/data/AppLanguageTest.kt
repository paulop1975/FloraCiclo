package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppLanguageTest {

    @Test
    fun entriesContainOnlySupportedLanguages() {
        assertEquals(
            listOf("pt", "es", "fr", "en"),
            AppLanguage.entries.map { it.tag }
        )
    }

    @Test
    fun fromTagResolvesSupportedLanguagesCaseInsensitively() {
        assertEquals(AppLanguage.PT, AppLanguage.fromTag("pt"))
        assertEquals(AppLanguage.ES, AppLanguage.fromTag("ES"))
        assertEquals(AppLanguage.FR, AppLanguage.fromTag("Fr"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en"))
    }

    @Test
    fun fromTagRejectsUnsupportedLanguages() {
        assertNull(AppLanguage.fromTag("de"))
        assertNull(AppLanguage.fromTag("it"))
        assertNull(AppLanguage.fromTag(""))
        assertNull(AppLanguage.fromTag(null))
    }

    @Test
    fun defaultForDeviceFallsBackToPortugueseForUnsupportedLocale() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMAN)
            assertEquals(AppLanguage.PT, AppLanguage.defaultForDevice())

            Locale.setDefault(Locale.FRENCH)
            assertEquals(AppLanguage.FR, AppLanguage.defaultForDevice())

            Locale.setDefault(Locale.forLanguageTag("es"))
            assertEquals(AppLanguage.ES, AppLanguage.defaultForDevice())

            Locale.setDefault(Locale.ENGLISH)
            assertEquals(AppLanguage.EN, AppLanguage.defaultForDevice())
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun eachLanguageHasDistinctFlagDrawable() {
        val flagResources = AppLanguage.entries.map { it.flagRes }
        assertEquals(AppLanguage.entries.size, flagResources.toSet().size)
        assertTrue(flagResources.all { it != 0 })
    }
}
