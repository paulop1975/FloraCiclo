package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.annotation.DrawableRes
import com.example.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.appPrefsDataStore by preferencesDataStore(name = "flora_app_prefs")

enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    @param:DrawableRes val flagRes: Int
) {
    PT("pt", "Português", R.drawable.ic_flag_pt),
    ES("es", "Español", R.drawable.ic_flag_es),
    FR("fr", "Français", R.drawable.ic_flag_fr),
    EN("en", "English", R.drawable.ic_flag_en);

    companion object {
        fun fromTag(tag: String?): AppLanguage? =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) }

        fun defaultForDevice(): AppLanguage {
            val deviceLang = Locale.getDefault().language
            return fromTag(deviceLang) ?: PT
        }
    }
}

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SYSTEM
    }
}

data class AppPreferences(
    val language: AppLanguage = AppLanguage.defaultForDevice(),
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val hasShownNotificationPrompt: Boolean = false
)

class AppPreferencesManager(private val context: Context) {

    private val keyLanguage = stringPreferencesKey("app_language")
    private val keyThemeMode = stringPreferencesKey("app_theme_mode")
    private val keyNotifiedInviteIds = stringSetPreferencesKey("notified_invite_ids")
    private val keyNotificationPromptShown = booleanPreferencesKey("notification_prompt_shown")

    fun observePreferences(): Flow<AppPreferences> {
        return context.appPrefsDataStore.data.map { prefs ->
            AppPreferences(
                language = AppLanguage.fromTag(prefs[keyLanguage]) ?: AppLanguage.defaultForDevice(),
                themeMode = AppThemeMode.fromKey(prefs[keyThemeMode]),
                hasShownNotificationPrompt = prefs[keyNotificationPromptShown] ?: false
            )
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[keyLanguage] = language.tag
        }
    }

    suspend fun setThemeMode(themeMode: AppThemeMode) {
        context.appPrefsDataStore.edit { prefs ->
            prefs[keyThemeMode] = themeMode.key
        }
    }

    suspend fun markNotificationPromptShown() {
        context.appPrefsDataStore.edit { prefs ->
            prefs[keyNotificationPromptShown] = true
        }
    }

    suspend fun getNotifiedInviteIds(): Set<String> {
        return context.appPrefsDataStore.data.first()[keyNotifiedInviteIds] ?: emptySet()
    }

    suspend fun markInviteIdsNotified(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.appPrefsDataStore.edit { prefs ->
            val current = prefs[keyNotifiedInviteIds] ?: emptySet()
            prefs[keyNotifiedInviteIds] = (current + ids).toList().takeLast(200).toSet()
        }
    }
}
