package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.royalPrefsDataStore by preferencesDataStore(name = "dg_snake_royale_prefs")

data class RoyalPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val musicVolume: Float = 0.62f,
    val sfxVolume: Float = 0.78f,
    val audioMuted: Boolean = false,
    val backgroundMusicEnabled: Boolean = true,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val stunServerUrl: String = "stun:stun.l.google.com:19302",
    val turnServerUrl: String = "",
    val turnUsername: String = "",
    val turnCredential: String = ""
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val AUDIO_MUTED = booleanPreferencesKey("audio_muted")
        val BG_MUSIC = booleanPreferencesKey("background_music_enabled")
        val GRAPHICS = stringPreferencesKey("graphics_quality")
        val STUN_URL = stringPreferencesKey("stun_server_url")
        val TURN_URL = stringPreferencesKey("turn_server_url")
        val TURN_USER = stringPreferencesKey("turn_username")
        val TURN_CRED = stringPreferencesKey("turn_credential")
    }

    val preferences: Flow<RoyalPreferences> = context.applicationContext.royalPrefsDataStore.data.map { p ->
        RoyalPreferences(
            themeMode = enumValues<ThemeMode>().firstOrNull { it.name == p[Keys.THEME_MODE] } ?: ThemeMode.DARK,
            musicVolume = p[Keys.MUSIC_VOLUME] ?: 0.62f,
            sfxVolume = p[Keys.SFX_VOLUME] ?: 0.78f,
            audioMuted = p[Keys.AUDIO_MUTED] ?: false,
            backgroundMusicEnabled = p[Keys.BG_MUSIC] ?: true,
            graphicsQuality = enumValues<GraphicsQuality>().firstOrNull { it.name == p[Keys.GRAPHICS] } ?: GraphicsQuality.HIGH,
            stunServerUrl = p[Keys.STUN_URL] ?: "stun:stun.l.google.com:19302",
            turnServerUrl = p[Keys.TURN_URL] ?: "",
            turnUsername = p[Keys.TURN_USER] ?: "",
            turnCredential = p[Keys.TURN_CRED] ?: ""
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.royalPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setMusicVolume(v: Float) {
        context.applicationContext.royalPrefsDataStore.edit { it[Keys.MUSIC_VOLUME] = v.coerceIn(0f, 1f) }
    }

    suspend fun setSfxVolume(v: Float) {
        context.applicationContext.royalPrefsDataStore.edit { it[Keys.SFX_VOLUME] = v.coerceIn(0f, 1f) }
    }

    suspend fun setAudioMuted(muted: Boolean) {
        context.applicationContext.royalPrefsDataStore.edit { it[Keys.AUDIO_MUTED] = muted }
    }

    suspend fun setBackgroundMusicEnabled(enabled: Boolean) {
        context.applicationContext.royalPrefsDataStore.edit { it[Keys.BG_MUSIC] = enabled }
    }

    suspend fun setGraphicsQuality(quality: GraphicsQuality) {
        context.applicationContext.royalPrefsDataStore.edit { it[Keys.GRAPHICS] = quality.name }
    }

    suspend fun setIceServers(stun: String, turn: String, user: String, cred: String) {
        context.applicationContext.royalPrefsDataStore.edit {
            it[Keys.STUN_URL] = stun.trim()
            it[Keys.TURN_URL] = turn.trim()
            it[Keys.TURN_USER] = user.trim()
            it[Keys.TURN_CRED] = cred.trim()
        }
    }
}
