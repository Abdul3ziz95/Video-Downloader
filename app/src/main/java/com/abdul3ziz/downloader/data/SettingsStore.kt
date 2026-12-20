package com.abdul3ziz.downloader.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

data class Settings(
    val language: String = "ar",          // ar | en
    val theme: String = "system",         // system | light | dark
    val defaultQuality: Int = 0,          // 0 = best, else max height
    val videoFormat: String = "mp4",      // mp4 | mkv | webm
    val audioFormat: String = "mp3",      // mp3 | m4a | opus | wav | flac
    val concurrent: Int = 2,
    val notifications: Boolean = true,
    val embedMeta: Boolean = true,        // cover art + title/artist inside the file
    val subLang: String = "",            // "" off | ar | en | ar,en
    val wifiOnly: Boolean = false
)

class SettingsStore(private val context: Context) {
    private object K {
        val lang = stringPreferencesKey("lang")
        val theme = stringPreferencesKey("theme")
        val quality = intPreferencesKey("quality")
        val vfmt = stringPreferencesKey("vfmt")
        val afmt = stringPreferencesKey("afmt")
        val conc = intPreferencesKey("conc")
        val notif = booleanPreferencesKey("notif")
        val embed = booleanPreferencesKey("embed")
        val subs = stringPreferencesKey("subs")
        val wifi = booleanPreferencesKey("wifi")
    }

    val flow: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    private fun Preferences.toSettings() = Settings(
        language = this[K.lang] ?: "ar",
        theme = this[K.theme] ?: "system",
        defaultQuality = this[K.quality] ?: 0,
        videoFormat = this[K.vfmt] ?: "mp4",
        audioFormat = this[K.afmt] ?: "mp3",
        concurrent = this[K.conc] ?: 2,
        notifications = this[K.notif] ?: true,
        embedMeta = this[K.embed] ?: true,
        subLang = this[K.subs] ?: "",
        wifiOnly = this[K.wifi] ?: false
    )

    suspend fun setLanguage(v: String) = context.dataStore.edit { it[K.lang] = v }
    suspend fun setTheme(v: String) = context.dataStore.edit { it[K.theme] = v }
    suspend fun setQuality(v: Int) = context.dataStore.edit { it[K.quality] = v }
    suspend fun setVideoFormat(v: String) = context.dataStore.edit { it[K.vfmt] = v }
    suspend fun setAudioFormat(v: String) = context.dataStore.edit { it[K.afmt] = v }
    suspend fun setConcurrent(v: Int) = context.dataStore.edit { it[K.conc] = v.coerceIn(1, 4) }
    suspend fun setNotifications(v: Boolean) = context.dataStore.edit { it[K.notif] = v }
    suspend fun setEmbedMeta(v: Boolean) = context.dataStore.edit { it[K.embed] = v }
    suspend fun setSubLang(v: String) = context.dataStore.edit { it[K.subs] = v }
    suspend fun setWifiOnly(v: Boolean) = context.dataStore.edit { it[K.wifi] = v }
}
