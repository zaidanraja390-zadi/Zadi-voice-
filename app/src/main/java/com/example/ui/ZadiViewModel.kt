package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZadiVoiceApp
import com.example.controller.SpeechController
import com.example.data.AssistantPhase
import com.example.data.CommandExecutionResult
import com.example.data.CommandHistoryEntity
import com.example.data.CustomShortcutEntity
import com.example.data.FavoriteContactEntity
import com.example.data.PendingConfirmation
import com.example.data.PendingDisambiguation
import com.example.data.PermissionStatusItem
import com.example.data.SupportedLanguage
import com.example.data.ThemeMode
import com.example.data.VoiceSettings
import com.example.data.ZadiDestination
import com.example.engine.RouterOutcome
import com.example.service.ZadiAccessibilityService
import com.example.service.ZadiListeningService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ZadiUiState(
    val currentDestination: ZadiDestination = ZadiDestination.Splash,
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val liveTranscript: String = "",
    val lastCommand: String = "",
    val assistantResponse: String = "Tap the orb or say \"Hey Zadi\" to control your phone.",
    val lastResponseSuccess: Boolean = true,
    val lastPermissionHint: String? = null,
    val isOnline: Boolean = true,
    val isForegroundServiceActive: Boolean = false,
    val isAccessibilityActive: Boolean = false,
    val micPermissionGranted: Boolean = false,
    val permissionStatuses: List<PermissionStatusItem> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null,
    val pendingDisambiguation: PendingDisambiguation? = null,
    val needsMicPermissionEvent: Boolean = false,
    val credentialPromptRequest: PendingConfirmation? = null,
    val speechAvailable: Boolean = true,
    val rmsLevel: Float = 0f,
    val availableVoices: List<SpeechController.VoiceInfo> = emptyList(),
    val snackbarMessage: String? = null
)

class ZadiViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZadiVoiceApp
    private val container = app.container
    private val repository = container.repository
    private val parser = container.parser
    private val router = container.commandRouter
    val permissionController = container.permissionController

    private val _uiState = MutableStateFlow(ZadiUiState())
    val uiState: StateFlow<ZadiUiState> = _uiState.asStateFlow()

    val settings: StateFlow<VoiceSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = VoiceSettings()
    )

    val history: StateFlow<List<CommandHistoryEntity>> = repository.commandHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val shortcuts: StateFlow<List<CustomShortcutEntity>> = repository.shortcuts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteContacts: StateFlow<List<FavoriteContactEntity>> = repository.favoriteContacts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val speechController = SpeechController(
        context = application,
        onPartialText = { partial ->
            _uiState.update { it.copy(liveTranscript = partial, phase = AssistantPhase.LISTENING) }
        },
        onFinalText = { finalText ->
            handleRecognizedCommand(finalText)
        },
        onSpeechError = { errorMsg, shouldRestart ->
            _uiState.update {
                it.copy(
                    assistantResponse = errorMsg,
                    lastResponseSuccess = false,
                    phase = if (settings.value.assistantEnabled) AssistantPhase.IDLE else AssistantPhase.DISABLED
                )
            }
            if (shouldRestart && settings.value.assistantEnabled &&
                (settings.value.continuousListening || settings.value.wakeWordEnabled)
            ) {
                scheduleContinuousRestart()
            } else if (!shouldRestart && ZadiListeningService.isRunning.value && !settings.value.continuousListening) {
                ZadiListeningService.stop(getApplication())
            }
        },
        onSpeakingStateChanged = { speaking ->
            _uiState.update { current ->
                if (speaking) {
                    current.copy(phase = AssistantPhase.SPEAKING)
                } else if (current.phase == AssistantPhase.SPEAKING) {
                    current.copy(phase = if (settings.value.assistantEnabled) AssistantPhase.IDLE else AssistantPhase.DISABLED)
                } else {
                    current
                }
            }
            if (!speaking && settings.value.assistantEnabled &&
                (settings.value.continuousListening || settings.value.wakeWordEnabled) &&
                _uiState.value.pendingConfirmation == null
            ) {
                scheduleContinuousRestart(delayMs = 450L)
            }
        }
    )

    init {
        viewModelScope.launch {
            repository.ensureStarterShortcuts()
        }
        viewModelScope.launch {
            settings.collect { current ->
                speechController.updateSettings(current)
                _uiState.update {
                    if (!current.assistantEnabled) {
                        it.copy(phase = AssistantPhase.DISABLED)
                    } else if (it.phase == AssistantPhase.DISABLED) {
                        it.copy(phase = AssistantPhase.IDLE)
                    } else {
                        it
                    }
                }
            }
        }
        viewModelScope.launch {
            speechController.rmsNormalized.collect { rms ->
                _uiState.update { it.copy(rmsLevel = rms) }
            }
        }
        viewModelScope.launch {
            speechController.availableVoices.collect { voices ->
                _uiState.update { it.copy(availableVoices = voices) }
            }
        }
        viewModelScope.launch {
            speechController.speechAvailable.collect { available ->
                _uiState.update { it.copy(speechAvailable = available) }
            }
        }
        viewModelScope.launch {
            ZadiAccessibilityService.isConnected.collect { active ->
                _uiState.update { it.copy(isAccessibilityActive = active) }
                refreshPermissions()
            }
        }
        viewModelScope.launch {
            ZadiListeningService.isRunning.collect { running ->
                _uiState.update { it.copy(isForegroundServiceActive = running) }
            }
        }
        viewModelScope.launch {
            ZadiListeningService.stopRequested.collect { ts ->
                if (ts > 0L) stopAllListening("Listening stopped from notification.")
            }
        }
        refreshPermissions()
        refreshConnectivity()
    }

    fun navigateTo(destination: ZadiDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
        if (destination == ZadiDestination.Permissions || destination == ZadiDestination.Home) {
            refreshPermissions()
        }
        refreshConnectivity()
    }

    fun onSplashFinished() {
        if (_uiState.value.currentDestination == ZadiDestination.Splash) {
            navigateTo(ZadiDestination.Home)
        }
    }

    fun refreshPermissions() {
        val statuses = permissionController.getAllPermissionStatuses()
        val micGranted = permissionController.isGranted(Manifest.permission.RECORD_AUDIO)
        _uiState.update {
            it.copy(
                permissionStatuses = statuses,
                micPermissionGranted = micGranted,
                isAccessibilityActive = permissionController.isAccessibilityEnabled()
            )
        }
    }

    fun refreshConnectivity() {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(network)
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        _uiState.update { it.copy(isOnline = online) }
    }

    fun toggleListening() {
        val currentSettings = settings.value
        if (!currentSettings.assistantEnabled) {
            _uiState.update {
                it.copy(
                    assistantResponse = "ZADI VOICE is currently disabled. Enable it in Settings.",
                    lastResponseSuccess = false
                )
            }
            return
        }

        if (_uiState.value.phase == AssistantPhase.LISTENING || speechController.isListening.value) {
            stopAllListening("Listening paused.")
            return
        }

        startListeningInternal()
    }

    fun onMicPermissionResult(granted: Boolean) {
        refreshPermissions()
        _uiState.update { it.copy(needsMicPermissionEvent = false) }
        if (granted) {
            startListeningInternal()
        } else {
            _uiState.update {
                it.copy(
                    assistantResponse = "Microphone permission is needed to hear voice commands. You can still type commands below or enable it in Permissions.",
                    lastResponseSuccess = false,
                    lastPermissionHint = "Microphone"
                )
            }
        }
    }

    fun consumeMicPermissionEvent() {
        _uiState.update { it.copy(needsMicPermissionEvent = false) }
    }

    private fun startListeningInternal() {
        if (!permissionController.isGranted(Manifest.permission.RECORD_AUDIO)) {
            _uiState.update { it.copy(needsMicPermissionEvent = true) }
            return
        }
        val currentSettings = settings.value
        refreshConnectivity()
        val keepContinuous = currentSettings.continuousListening || currentSettings.wakeWordEnabled
        if (keepContinuous) {
            runCatching { ZadiListeningService.start(getApplication()) }
        }
        _uiState.update {
            it.copy(
                phase = AssistantPhase.LISTENING,
                liveTranscript = "",
                lastPermissionHint = null
            )
        }
        speechController.startListening(currentSettings, continuous = keepContinuous)
    }

    fun stopAllListening(message: String = "Zadi listening stopped.") {
        speechController.stopListening()
        speechController.stopSpeaking()
        runCatching { ZadiListeningService.stop(getApplication()) }
        _uiState.update {
            it.copy(
                phase = if (settings.value.assistantEnabled) AssistantPhase.IDLE else AssistantPhase.DISABLED,
                assistantResponse = message,
                liveTranscript = ""
            )
        }
    }

    fun submitTextCommand(commandText: String) {
        val clean = commandText.trim()
        if (clean.isEmpty()) return
        if (!settings.value.assistantEnabled) {
            _uiState.update { it.copy(assistantResponse = "Enable ZADI VOICE in Settings first.", lastResponseSuccess = false) }
            return
        }
        handleRecognizedCommand(clean)
    }

    private fun handleRecognizedCommand(rawText: String) {
        speechController.stopListening()
        _uiState.update {
            it.copy(
                phase = AssistantPhase.PROCESSING,
                liveTranscript = rawText,
                lastCommand = rawText,
                lastPermissionHint = null
            )
        }

        viewModelScope.launch {
            val currentSettings = settings.value
            val currentShortcuts = repository.getEnabledShortcuts()
            val actions = parser.parse(
                rawInput = rawText,
                wakePhrase = currentSettings.wakePhrase,
                customShortcuts = currentShortcuts
            )
            when (val outcome = router.routeSequence(actions, currentSettings, currentShortcuts)) {
                is RouterOutcome.Executed -> finalizeExecution(rawText, outcome.result)
                is RouterOutcome.NeedsConfirmation -> {
                    _uiState.update {
                        it.copy(
                            phase = AssistantPhase.WAITING_CONFIRMATION,
                            pendingConfirmation = outcome.confirmation,
                            assistantResponse = outcome.confirmation.title
                        )
                    }
                    if (currentSettings.spokenResponses) {
                        speechController.speak(outcome.confirmation.readAloudText ?: outcome.confirmation.title)
                    }
                }
                is RouterOutcome.NeedsDisambiguation -> {
                    _uiState.update {
                        it.copy(
                            phase = AssistantPhase.WAITING_CONFIRMATION,
                            pendingDisambiguation = outcome.disambiguation,
                            assistantResponse = outcome.disambiguation.title
                        )
                    }
                    if (currentSettings.spokenResponses) {
                        speechController.speak(outcome.disambiguation.title)
                    }
                }
            }
        }
    }

    fun confirmPendingAction() {
        val pending = _uiState.value.pendingConfirmation ?: return
        if (pending.requiresDeviceCredential) {
            _uiState.update { it.copy(pendingConfirmation = null, credentialPromptRequest = pending) }
            return
        }
        executeConfirmedAction(pending)
    }

    fun onDeviceCredentialResult(authenticated: Boolean) {
        val pending = _uiState.value.credentialPromptRequest ?: return
        _uiState.update { it.copy(credentialPromptRequest = null) }
        if (authenticated) {
            executeConfirmedAction(pending)
        } else {
            _uiState.update {
                it.copy(
                    phase = AssistantPhase.IDLE,
                    assistantResponse = "Verification cancelled. Action was not executed.",
                    lastResponseSuccess = false
                )
            }
        }
    }

    private fun executeConfirmedAction(pending: PendingConfirmation) {
        _uiState.update { it.copy(pendingConfirmation = null, phase = AssistantPhase.PROCESSING) }
        viewModelScope.launch {
            val result = pending.onConfirm()
            finalizeExecution(_uiState.value.lastCommand.ifBlank { pending.title }, result)
        }
    }

    fun cancelPendingAction() {
        _uiState.update {
            it.copy(
                pendingConfirmation = null,
                pendingDisambiguation = null,
                phase = AssistantPhase.IDLE,
                assistantResponse = "Action cancelled.",
                lastResponseSuccess = true
            )
        }
        if (settings.value.spokenResponses) speechController.speak("Cancelled.")
    }

    fun selectDisambiguationChoice(choiceIndex: Int) {
        val pending = _uiState.value.pendingDisambiguation ?: return
        val match = pending.choices.getOrNull(choiceIndex) ?: return
        _uiState.update { it.copy(pendingDisambiguation = null, phase = AssistantPhase.PROCESSING) }
        viewModelScope.launch {
            val result = pending.onSelect(match)
            finalizeExecution(_uiState.value.lastCommand.ifBlank { match.displayName }, result)
        }
    }

    fun readDraftAloud(text: String) {
        speechController.speak(text)
    }

    private suspend fun finalizeExecution(rawCommand: String, result: CommandExecutionResult) {
        val currentSettings = settings.value
        repository.recordCommand(
            rawCommand = rawCommand,
            actionSummary = result.actionSummary,
            responseMessage = result.message,
            languageCode = currentSettings.language.code,
            succeeded = result.success
        )

        if (result.shouldStopListening) {
            stopAllListening(result.message)
            if (currentSettings.spokenResponses) speechController.speak(result.message)
            return
        }

        _uiState.update {
            it.copy(
                assistantResponse = result.message,
                lastResponseSuccess = result.success,
                lastPermissionHint = result.requiresPermissionHint,
                phase = if (currentSettings.spokenResponses) AssistantPhase.SPEAKING else AssistantPhase.IDLE
            )
        }

        if (currentSettings.spokenResponses) {
            speechController.speak(result.message)
        } else if (currentSettings.continuousListening || currentSettings.wakeWordEnabled) {
            scheduleContinuousRestart(600L)
        }
    }

    private fun scheduleContinuousRestart(delayMs: Long = 900L) {
        viewModelScope.launch {
            delay(delayMs)
            val s = settings.value
            if (s.assistantEnabled && (s.continuousListening || s.wakeWordEnabled) &&
                _uiState.value.pendingConfirmation == null &&
                _uiState.value.pendingDisambiguation == null &&
                _uiState.value.phase == AssistantPhase.IDLE
            ) {
                startListeningInternal()
            }
        }
    }

    // ---- History ----
    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            showMessage("Command history cleared.")
        }
    }

    // ---- Automation Shortcuts ----
    fun saveShortcut(shortcut: CustomShortcutEntity) {
        viewModelScope.launch {
            repository.saveShortcut(shortcut)
            showMessage("Shortcut \"${shortcut.name}\" saved.")
        }
    }

    fun toggleShortcut(shortcut: CustomShortcutEntity, enabled: Boolean) {
        viewModelScope.launch { repository.toggleShortcut(shortcut, enabled) }
    }

    fun deleteShortcut(shortcut: CustomShortcutEntity) {
        viewModelScope.launch {
            repository.deleteShortcut(shortcut)
            showMessage("Shortcut deleted.")
        }
    }

    fun runShortcutNow(shortcut: CustomShortcutEntity) {
        viewModelScope.launch {
            val outcome = router.runShortcut(shortcut, settings.value, shortcuts.value)
            when (outcome) {
                is RouterOutcome.Executed -> finalizeExecution(shortcut.triggerPhrase, outcome.result)
                is RouterOutcome.NeedsConfirmation -> {
                    _uiState.update {
                        it.copy(
                            pendingConfirmation = outcome.confirmation,
                            phase = AssistantPhase.WAITING_CONFIRMATION,
                            currentDestination = ZadiDestination.Home
                        )
                    }
                }
                is RouterOutcome.NeedsDisambiguation -> {
                    _uiState.update {
                        it.copy(
                            pendingDisambiguation = outcome.disambiguation,
                            phase = AssistantPhase.WAITING_CONFIRMATION,
                            currentDestination = ZadiDestination.Home
                        )
                    }
                }
            }
        }
    }

    // ---- Favorite Contacts ----
    fun saveFavoriteContact(alias: String, displayName: String, phoneNumber: String) {
        if (alias.isBlank() || phoneNumber.isBlank()) return
        viewModelScope.launch {
            repository.saveFavoriteContact(
                FavoriteContactEntity(
                    alias = alias.trim(),
                    displayName = displayName.trim().ifBlank { alias.trim() },
                    phoneNumber = phoneNumber.trim()
                )
            )
            showMessage("Saved favorite \"$alias\".")
        }
    }

    fun deleteFavoriteContact(contact: FavoriteContactEntity) {
        viewModelScope.launch { repository.deleteFavoriteContact(contact) }
    }

    // ---- Settings Updates ----
    fun setLanguage(language: SupportedLanguage) {
        viewModelScope.launch { repository.updateSettings { it.copy(language = language) } }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { repository.updateSettings { it.copy(speechRate = rate) } }
    }

    fun setMicSensitivity(sensitivity: Float) {
        viewModelScope.launch { repository.updateSettings { it.copy(micSensitivity = sensitivity) } }
    }

    fun setSelectedVoice(voiceName: String) {
        viewModelScope.launch { repository.updateSettings { it.copy(selectedVoiceName = voiceName) } }
    }

    fun setWakePhrase(phrase: String) {
        viewModelScope.launch { repository.updateSettings { it.copy(wakePhrase = phrase.trim().ifBlank { "Hey Zadi" }) } }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(wakeWordEnabled = enabled) }
            if (!enabled && !settings.value.continuousListening) stopAllListening("Wake listening disabled.")
        }
    }

    fun setContinuousListening(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(continuousListening = enabled) }
            if (!enabled && !settings.value.wakeWordEnabled) stopAllListening("Continuous listening disabled.")
        }
    }

    fun setSpokenResponses(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings { it.copy(spokenResponses = enabled) } }
    }

    fun setRequireConfirmation(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings { it.copy(requireConfirmation = enabled) } }
    }

    fun setRequireDeviceCredential(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings { it.copy(requireDeviceCredentialForSensitive = enabled) } }
    }

    fun setOfflineModeOnly(enabled: Boolean) {
        viewModelScope.launch { repository.updateSettings { it.copy(offlineModeOnly = enabled) } }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.updateSettings { it.copy(themeMode = mode) } }
    }

    fun setAssistantEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    assistantEnabled = enabled,
                    continuousListening = if (enabled) it.continuousListening else false,
                    wakeWordEnabled = if (enabled) it.wakeWordEnabled else false
                )
            }
            if (!enabled) {
                stopAllListening("ZADI VOICE has been disabled.")
            } else {
                _uiState.update {
                    it.copy(
                        phase = AssistantPhase.IDLE,
                        assistantResponse = "ZADI VOICE is ready. Tap the orb or speak a command."
                    )
                }
            }
        }
    }

    fun testAssistantVoice() {
        val sample = when (settings.value.language) {
            SupportedLanguage.ENGLISH -> "Yes, how can I help you? ZADI VOICE is ready."
            SupportedLanguage.HINDI -> "जी, मैं आपकी क्या मदद कर सकता हूँ?"
            SupportedLanguage.URDU -> "جی، میں آپ کی کیا مدد کر سکتا ہوں؟"
        }
        speechController.speak(sample)
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    override fun onCleared() {
        super.onCleared()
        speechController.release()
    }
}
