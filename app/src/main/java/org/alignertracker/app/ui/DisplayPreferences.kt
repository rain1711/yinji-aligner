package org.alignertracker.app.ui

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppLanguage(val key: String, val languageTag: String?) {
    SYSTEM("system", null),
    ZH("zh", "zh-Hans"),
    EN("en", "en");

    companion object {
        fun fromKey(key: String?): AppLanguage = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppLockMode(val key: String) {
    OFF("off"),
    PHOTOS_ONLY("photos_only"),
    WHOLE_APP("whole_app");

    companion object {
        fun fromKey(key: String?): AppLockMode = entries.firstOrNull { it.key == key } ?: OFF
    }
}

/** Local display preferences (theme mode, app language & privacy lock); strictly device-local. */
object DisplaySettings {
    private const val PREFS_NAME = "yinji_display_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_APP_LOCK = "app_lock_mode"

    private val _themeMode = MutableStateFlow(AppThemeMode.SYSTEM)
    private val _language = MutableStateFlow(AppLanguage.SYSTEM)
    private val _appLockMode = MutableStateFlow(AppLockMode.OFF)

    @Volatile private var initialized = false

    private fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs =
                context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _themeMode.value = AppThemeMode.fromKey(prefs.getString(KEY_THEME, null))
            _language.value = AppLanguage.fromKey(prefs.getString(KEY_LANGUAGE, null))
            _appLockMode.value = AppLockMode.fromKey(prefs.getString(KEY_APP_LOCK, null))
            initialized = true
        }
    }

    fun themeModeFlow(context: Context): StateFlow<AppThemeMode> {
        ensureLoaded(context)
        return _themeMode.asStateFlow()
    }

    fun languageFlow(context: Context): StateFlow<AppLanguage> {
        ensureLoaded(context)
        return _language.asStateFlow()
    }

    fun appLockModeFlow(context: Context): StateFlow<AppLockMode> {
        ensureLoaded(context)
        return _appLockMode.asStateFlow()
    }

    fun setAppLockMode(context: Context, mode: AppLockMode) {
        ensureLoaded(context)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LOCK, mode.key)
            .apply()
        _appLockMode.value = mode
    }

    fun currentLanguage(context: Context): AppLanguage {
        ensureLoaded(context)
        return _language.value
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        ensureLoaded(context)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, mode.key)
            .apply()
        _themeMode.value = mode
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        ensureLoaded(context)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.key)
            .apply()
        _language.value = language
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching {
                val manager = context.getSystemService(LocaleManager::class.java)
                manager?.applicationLocales =
                    if (language.languageTag != null)
                        LocaleList.forLanguageTags(language.languageTag)
                    else LocaleList.getEmptyLocaleList()
            }
        }
    }

    fun wrapContext(base: Context): Context {
        val prefs = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val language = AppLanguage.fromKey(prefs.getString(KEY_LANGUAGE, null))
        val tag = language.languageTag ?: return base
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    fun isChinese(locale: Locale): Boolean = locale.language.equals("zh", ignoreCase = true)
}
