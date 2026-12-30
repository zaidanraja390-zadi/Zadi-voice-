package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.controller.SpeechController
import com.example.data.FavoriteContactEntity
import com.example.data.SupportedLanguage
import com.example.data.ThemeMode
import com.example.data.VoiceSettings
import com.example.data.ZadiDestination
import com.example.ui.components.GlassCard
import com.example.ui.theme.ZadiDanger
import com.example.ui.theme.ZadiWarning

@Composable
fun SettingsScreen(
    settings: VoiceSettings,
    availableVoices: List<SpeechController.VoiceInfo>,
    favorites: List<FavoriteContactEntity>,
    onLanguageChange: (SupportedLanguage) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onMicSensitivityChange: (Float) -> Unit,
    onVoiceSelected: (String) -> Unit,
    onWakePhraseChange: (String) -> Unit,
    onWakeWordEnabledChange: (Boolean) -> Unit,
    onContinuousListeningChange: (Boolean) -> Unit,
    onSpokenResponsesChange: (Boolean) -> Unit,
    onRequireConfirmationChange: (Boolean) -> Unit,
    onRequireCredentialChange: (Boolean) -> Unit,
    onOfflineModeChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAssistantEnabledChange: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onSaveFavorite: (String, String, String) -> Unit,
    onDeleteFavorite: (FavoriteContactEntity) -> Unit,
    onClearHistory: () -> Unit,
    onNavigate: (ZadiDestination) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var wakeInput by remember(settings.wakePhrase) { mutableStateOf(settings.wakePhrase) }
    var showAddFavoriteDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Voice engine, wake phrase, privacy & ZADI HUB preferences",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Master Power Toggle
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SettingSwitchRow(
                        title = "ZADI VOICE Master Switch",
                        subtitle = if (settings.assistantEnabled) "Assistant is active and ready" else "All listening & commands disabled",
                        checked = settings.assistantEnabled,
                        onCheckedChange = onAssistantEnabledChange,
                        icon = { Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, tint = if (settings.assistantEnabled) MaterialTheme.colorScheme.primary else ZadiDanger) },
                        testTag = "master_assistant_switch"
                    )
                }
            }

            // Language & Speech
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("LANGUAGE & VOICE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SupportedLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = settings.language == lang,
                                    onClick = { onLanguageChange(lang) },
                                    label = { Text(lang.displayName) },
                                    modifier = Modifier.testTag("lang_chip_${lang.code}")
                                )
                            }
                        }

                        Text("Speech speed: ${"%.1f".format(settings.speechRate)}x", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = settings.speechRate,
                            onValueChange = onSpeechRateChange,
                            valueRange = 0.6f..1.8f,
                            modifier = Modifier.testTag("speech_speed_slider")
                        )

                        Text("Microphone sensitivity: ${(settings.micSensitivity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = settings.micSensitivity,
                            onValueChange = onMicSensitivityChange,
                            valueRange = 0.2f..1.0f,
                            modifier = Modifier.testTag("mic_sensitivity_slider")
                        )

                        if (availableVoices.isNotEmpty()) {
                            Text("Assistant voice", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            availableVoices.take(4).forEach { voice ->
                                val selected = settings.selectedVoiceName == voice.name
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onVoiceSelected(voice.name) }
                                ) {
                                    Text(
                                        text = voice.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onTestVoice,
                            modifier = Modifier.testTag("test_voice_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test Spoken Response")
                        }
                    }
                }
            }

            // Wake Word & Continuous Listening
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("WAKE COMMAND & LISTENING", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        OutlinedTextField(
                            value = wakeInput,
                            onValueChange = { wakeInput = it },
                            label = { Text("Wake phrase") },
                            singleLine = true,
                            trailingIcon = {
                                Text(
                                    text = "Save",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { onWakePhraseChange(wakeInput) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("wake_phrase_input")
                        )

                        SettingSwitchRow(
                            title = "Wake-Phrase Listening (Foreground)",
                            subtitle = "Listens only while the visible mic notification is active",
                            checked = settings.wakeWordEnabled,
                            onCheckedChange = onWakeWordEnabledChange,
                            testTag = "wake_word_switch"
                        )
                        SettingSwitchRow(
                            title = "Continuous Listening",
                            subtitle = "Auto-restarts recognition while assistant stays active",
                            checked = settings.continuousListening,
                            onCheckedChange = onContinuousListeningChange,
                            testTag = "continuous_listening_switch"
                        )
                        SettingSwitchRow(
                            title = "Prefer Offline Speech Recognition",
                            subtitle = "Uses installed on-device speech packs when supported",
                            checked = settings.offlineModeOnly,
                            onCheckedChange = onOfflineModeChange,
                            testTag = "offline_mode_switch"
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = ZadiWarning, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Android restricts third-party apps from always-on screen-off wake words, voice-only device unlocking, and powering on a turned-off phone. Use \"Hey Zadi\" while the visible foreground service is running.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Safety & Appearance
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SAFETY, PRIVACY & THEME", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        SettingSwitchRow(
                            title = "Spoken Responses (TTS)",
                            subtitle = "Speak confirmations and answers aloud",
                            checked = settings.spokenResponses,
                            onCheckedChange = onSpokenResponsesChange,
                            testTag = "spoken_responses_switch"
                        )
                        SettingSwitchRow(
                            title = "Confirm Sensitive Commands",
                            subtitle = "Require approval before calls, SMS, alarms, or lock",
                            checked = settings.requireConfirmation,
                            onCheckedChange = onRequireConfirmationChange,
                            testTag = "confirm_sensitive_switch"
                        )
                        SettingSwitchRow(
                            title = "Device Lock / Biometric Check",
                            subtitle = "Ask for PIN, fingerprint, or face before sensitive actions",
                            checked = settings.requireDeviceCredentialForSensitive,
                            onCheckedChange = onRequireCredentialChange,
                            testTag = "credential_gate_switch"
                        )

                        Spacer(Modifier.height(4.dp))
                        Text("Appearance", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("theme_${mode.code}")
                                )
                            }
                        }
                    }
                }
            }

            // Favorite Contacts Manager
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("FAVORITE CONTACTS & ALIASES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            IconButton(
                                onClick = { showAddFavoriteDialog = true },
                                modifier = Modifier.testTag("add_favorite_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = "Add favorite contact", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (favorites.isEmpty()) {
                            Text(
                                "Save aliases like \"Family\", \"Mom\", \"Brother\", or \"Friend\" so voice calling works reliably even offline.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            favorites.forEach { fav ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("${fav.alias} — ${fav.displayName}", style = MaterialTheme.typography.bodyLarge)
                                        Text(fav.phoneNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onDeleteFavorite(fav) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove favorite", tint = ZadiDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Links & Clear Data
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onNavigate(ZadiDestination.Permissions) },
                            modifier = Modifier.fillMaxWidth().testTag("settings_permissions_button")
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Manage Accessibility & Permissions")
                        }
                        OutlinedButton(
                            onClick = onClearHistory,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ZadiDanger),
                            modifier = Modifier.fillMaxWidth().testTag("settings_clear_history_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Clear Command History")
                        }
                    }
                }
            }

            // Brand Footer
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("ZADI VOICE • v1.0", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Built by ZADI HUB • Local-first & Privacy-first", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showAddFavoriteDialog) {
        AddFavoriteDialog(
            onDismiss = { showAddFavoriteDialog = false },
            onSave = { alias, name, phone ->
                onSaveFavorite(alias, name, phone)
                showAddFavoriteDialog = false
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    icon: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = if (icon != null) 16.dp else 0.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun AddFavoriteDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var alias by remember { mutableStateOf("Family") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Favorite Contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text("Voice alias (Family, Mom, Brother…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(alias, name, phone) },
                enabled = alias.isNotBlank() && phone.isNotBlank()
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
