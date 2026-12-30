package org.alignertracker.app.ui

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YinjiLocalizationTest {
    @Test
    fun chineseDateUsesNaturalChineseFormat() {
        val date = LocalDate.of(2026, 9, 12)
        assertEquals("2026年9月12日", formatDateForLocale(date, Locale.SIMPLIFIED_CHINESE))
        assertTrue(DisplaySettings.isChinese(Locale.SIMPLIFIED_CHINESE))
        assertFalse(DisplaySettings.isChinese(Locale.US))
    }

    @Test
    fun themeAndLanguageKeyRoundTrip() {
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromKey(null))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey("dark"))
        assertEquals(AppLanguage.ZH, AppLanguage.fromKey("zh"))
        assertEquals(AppLanguage.EN, AppLanguage.fromKey("en"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromKey("unknown"))
    }
}
