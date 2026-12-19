package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.reelCraftDataStore by preferencesDataStore(name = "reelcraft_prefs")

data class StudioPreferences(
    val lowResourceMode: Boolean = false,
    val autoSaveEnabled: Boolean = true,
    val defaultDucking: Boolean = true,
    val defaultLanguage: String = "Nigerian English",
    val defaultAspectRatio: String = "9:16",
    val defaultQuality: String = "720p",
    val selectedVideoProviderId: String = "local_motion",
    val preferredGenerationMode: String = "TEXT_TO_VIDEO",
    val selfHostedServerUrl: String = ""
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val LOW_RESOURCE = booleanPreferencesKey("low_resource_mode")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_enabled")
        val DEFAULT_DUCKING = booleanPreferencesKey("default_ducking")
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val DEFAULT_ASPECT = stringPreferencesKey("default_aspect_ratio")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val VIDEO_PROVIDER_ID = stringPreferencesKey("video_provider_id")
        val GENERATION_MODE = stringPreferencesKey("generation_mode")
        val SELF_HOSTED_URL = stringPreferencesKey("self_hosted_server_url")
    }

    val preferences: Flow<StudioPreferences> = context.reelCraftDataStore.data.map { prefs ->
        StudioPreferences(
            lowResourceMode = prefs[Keys.LOW_RESOURCE] ?: false,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            defaultDucking = prefs[Keys.DEFAULT_DUCKING] ?: true,
            defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE] ?: "Nigerian English",
            defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT] ?: "9:16",
            defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: "720p",
            selectedVideoProviderId = prefs[Keys.VIDEO_PROVIDER_ID] ?: "local_motion",
            preferredGenerationMode = prefs[Keys.GENERATION_MODE] ?: "TEXT_TO_VIDEO",
            selfHostedServerUrl = prefs[Keys.SELF_HOSTED_URL] ?: ""
        )
    }

    suspend fun setLowResourceMode(enabled: Boolean) {
        context.reelCraftDataStore.edit { it[Keys.LOW_RESOURCE] = enabled }
    }

    suspend fun setAutoSaveEnabled(enabled: Boolean) {
        context.reelCraftDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setDefaultDucking(enabled: Boolean) {
        context.reelCraftDataStore.edit { it[Keys.DEFAULT_DUCKING] = enabled }
    }

    suspend fun setDefaultLanguage(language: String) {
        context.reelCraftDataStore.edit { it[Keys.DEFAULT_LANGUAGE] = language }
    }

    suspend fun setDefaultAspectRatio(ratio: String) {
        context.reelCraftDataStore.edit { it[Keys.DEFAULT_ASPECT] = ratio }
    }

    suspend fun setDefaultQuality(quality: String) {
        context.reelCraftDataStore.edit { it[Keys.DEFAULT_QUALITY] = quality }
    }

    suspend fun setVideoProviderId(providerId: String) {
        context.reelCraftDataStore.edit { it[Keys.VIDEO_PROVIDER_ID] = providerId }
    }

    suspend fun setGenerationMode(modeId: String) {
        context.reelCraftDataStore.edit { it[Keys.GENERATION_MODE] = modeId }
    }

    suspend fun setSelfHostedServerUrl(url: String) {
        context.reelCraftDataStore.edit { it[Keys.SELF_HOSTED_URL] = url.trim() }
    }
}
