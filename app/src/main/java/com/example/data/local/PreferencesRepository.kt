package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AlertScope
import com.example.data.model.AppSettings
import com.example.data.model.ThemeColor
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fgDataStore by preferencesDataStore(name = "fgfootball_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_COLOR = stringPreferencesKey("theme_color")
        val DEFAULT_LEAGUE = stringPreferencesKey("default_league")
        val ALERT_SCOPE = stringPreferencesKey("alert_scope")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_HANDLE = stringPreferencesKey("user_handle")
        val AVATAR_URI = stringPreferencesKey("avatar_uri")
        val NEWS_LANGUAGE = stringPreferencesKey("news_language")
        val DEVELOPER_MODE = booleanPreferencesKey("developer_mode")
    }

    val developerMode: Flow<Boolean> = context.fgDataStore.data.map { prefs ->
        prefs[Keys.DEVELOPER_MODE] ?: false
    }

    val settings: Flow<AppSettings> = context.fgDataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            themeColor = runCatching {
                ThemeColor.valueOf(prefs[Keys.THEME_COLOR] ?: ThemeColor.CORAL_RED.name)
            }.getOrDefault(ThemeColor.CORAL_RED),
            defaultLeagueId = prefs[Keys.DEFAULT_LEAGUE] ?: "esp.1",
            alertScope = runCatching {
                AlertScope.valueOf(prefs[Keys.ALERT_SCOPE] ?: AlertScope.FAVORITES.name)
            }.getOrDefault(AlertScope.FAVORITES),
            userName = prefs[Keys.USER_NAME] ?: "Aficionado",
            userHandle = prefs[Keys.USER_HANDLE] ?: "@fgfootball",
            avatarUri = prefs[Keys.AVATAR_URI] ?: "",
            newsLanguage = (prefs[Keys.NEWS_LANGUAGE] ?: "es").let { if (it == "en") "en" else "es" }
        )
    }

    suspend fun setDeveloperMode(enabled: Boolean) {
        context.fgDataStore.edit { it[Keys.DEVELOPER_MODE] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.fgDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemeColor(color: ThemeColor) {
        context.fgDataStore.edit { it[Keys.THEME_COLOR] = color.name }
    }

    suspend fun setDefaultLeague(leagueId: String) {
        context.fgDataStore.edit { it[Keys.DEFAULT_LEAGUE] = leagueId }
    }

    suspend fun setAlertScope(scope: AlertScope) {
        context.fgDataStore.edit { it[Keys.ALERT_SCOPE] = scope.name }
    }

    suspend fun setNewsLanguage(lang: String) {
        val norm = if (lang == "en") "en" else "es"
        context.fgDataStore.edit { it[Keys.NEWS_LANGUAGE] = norm }
    }

    suspend fun updateProfile(name: String, handle: String) {
        context.fgDataStore.edit {
            it[Keys.USER_NAME] = name.trim().ifEmpty { "Aficionado" }
            val normalized = handle.trim().ifEmpty { "@fgfootball" }
            it[Keys.USER_HANDLE] = if (normalized.startsWith("@")) normalized else "@$normalized"
        }
    }

    suspend fun setAvatarUri(uri: String) {
        context.fgDataStore.edit { it[Keys.AVATAR_URI] = uri }
    }
}
