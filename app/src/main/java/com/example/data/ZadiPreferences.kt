package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zadiDataStore: DataStore<Preferences> by preferencesDataStore(name = "zadi_voice_prefs")

class ZadiPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val MIC_SENSITIVITY = floatPreferencesKey("mic_sensitivity")
        val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val CONTINUOUS_LISTENING = booleanPreferencesKey("continuous_listening")
        val SPOKEN_RESPONSES = booleanPreferencesKey("spoken_responses")
        val REQUIRE_CONFIRMATION = booleanPreferencesKey("require_confirmation")
        val REQUIRE_CREDENTIAL = booleanPreferencesKey("require_device_credential")
        val OFFLINE_MODE_ONLY = booleanPreferencesKey("offline_mode_only")
        val ASSISTANT_ENABLED = booleanPreferencesKey("assistant_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<VoiceSettings> = context.zadiDataStore.data.map { prefs ->
        VoiceSettings(
            language = SupportedLanguage.fromCode(prefs[Keys.LANGUAGE] ?: "en"),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.8f),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.7f, 1.5f),
            selectedVoiceName = prefs[Keys.VOICE_NAME] ?: "",
            micSensitivity = (prefs[Keys.MIC_SENSITIVITY] ?: 0.65f).coerceIn(0.2f, 1.0f),
            wakePhrase = prefs[Keys.WAKE_PHRASE]?.takeIf { it.isNotBlank() } ?: "Hey Zadi",
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            continuousListening = prefs[Keys.CONTINUOUS_LISTENING] ?: false,
            spokenResponses = prefs[Keys.SPOKEN_RESPONSES] ?: true,
            requireConfirmation = prefs[Keys.REQUIRE_CONFIRMATION] ?: true,
            requireDeviceCredentialForSensitive = prefs[Keys.REQUIRE_CREDENTIAL] ?: false,
            offlineModeOnly = prefs[Keys.OFFLINE_MODE_ONLY] ?: false,
            assistantEnabled = prefs[Keys.ASSISTANT_ENABLED] ?: true,
            themeMode = ThemeMode.fromCode(prefs[Keys.THEME_MODE] ?: "dark")
        )
    }

    suspend fun update(transform: (VoiceSettings) -> VoiceSettings) {
        context.zadiDataStore.edit { prefs ->
            val current = VoiceSettings(
                language = SupportedLanguage.fromCode(prefs[Keys.LANGUAGE] ?: "en"),
                speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
                voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.0f,
                selectedVoiceName = prefs[Keys.VOICE_NAME] ?: "",
                micSensitivity = prefs[Keys.MIC_SENSITIVITY] ?: 0.65f,
                wakePhrase = prefs[Keys.WAKE_PHRASE] ?: "Hey Zadi",
                wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
                continuousListening = prefs[Keys.CONTINUOUS_LISTENING] ?: false,
                spokenResponses = prefs[Keys.SPOKEN_RESPONSES] ?: true,
                requireConfirmation = prefs[Keys.REQUIRE_CONFIRMATION] ?: true,
                requireDeviceCredentialForSensitive = prefs[Keys.REQUIRE_CREDENTIAL] ?: false,
                offlineModeOnly = prefs[Keys.OFFLINE_MODE_ONLY] ?: false,
                assistantEnabled = prefs[Keys.ASSISTANT_ENABLED] ?: true,
                themeMode = ThemeMode.fromCode(prefs[Keys.THEME_MODE] ?: "dark")
            )
            val updated = transform(current)
            prefs[Keys.LANGUAGE] = updated.language.code
            prefs[Keys.SPEECH_RATE] = updated.speechRate
            prefs[Keys.VOICE_PITCH] = updated.voicePitch
            prefs[Keys.VOICE_NAME] = updated.selectedVoiceName
            prefs[Keys.MIC_SENSITIVITY] = updated.micSensitivity
            prefs[Keys.WAKE_PHRASE] = updated.wakePhrase
            prefs[Keys.WAKE_WORD_ENABLED] = updated.wakeWordEnabled
            prefs[Keys.CONTINUOUS_LISTENING] = updated.continuousListening
            prefs[Keys.SPOKEN_RESPONSES] = updated.spokenResponses
            prefs[Keys.REQUIRE_CONFIRMATION] = updated.requireConfirmation
            prefs[Keys.REQUIRE_CREDENTIAL] = updated.requireDeviceCredentialForSensitive
            prefs[Keys.OFFLINE_MODE_ONLY] = updated.offlineModeOnly
            prefs[Keys.ASSISTANT_ENABLED] = updated.assistantEnabled
            prefs[Keys.THEME_MODE] = updated.themeMode.code
        }
    }
}
