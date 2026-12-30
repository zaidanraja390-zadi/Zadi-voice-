package com.example.engine

import android.view.KeyEvent
import com.example.controller.AlarmTimerController
import com.example.controller.AppLauncherController
import com.example.controller.ContactCallSmsController
import com.example.controller.DeviceLockController
import com.example.controller.DeviceSettingsController
import com.example.controller.MediaAudioController
import com.example.data.CommandExecutionResult
import com.example.data.CustomShortcutEntity
import com.example.data.PendingConfirmation
import com.example.data.PendingDisambiguation
import com.example.data.ShortcutActionTemplate
import com.example.data.ShortcutStep
import com.example.data.VoiceSettings
import com.example.data.ZadiAction
import com.example.data.ZadiRepository
import com.example.service.ZadiAccessibilityService
import kotlinx.coroutines.delay

sealed interface RouterOutcome {
    data class Executed(val result: CommandExecutionResult) : RouterOutcome
    data class NeedsConfirmation(val confirmation: PendingConfirmation) : RouterOutcome
    data class NeedsDisambiguation(val disambiguation: PendingDisambiguation) : RouterOutcome
}

/**
 * Centralized allowlist command router validating every parsed action before execution.
 * Separates intent parsing from Android system side effects and enforces safety confirmations.
 */
class CommandRouter(
    private val repository: ZadiRepository,
    private val appLauncher: AppLauncherController,
    private val mediaAudio: MediaAudioController,
    private val settingsController: DeviceSettingsController,
    private val contactController: ContactCallSmsController,
    private val alarmController: AlarmTimerController,
    private val lockController: DeviceLockController
) {
    private var lastAppOpened: String? = null

    suspend fun routeSequence(
        actions: List<ZadiAction>,
        settings: VoiceSettings,
        shortcuts: List<CustomShortcutEntity>
    ): RouterOutcome {
        if (actions.isEmpty()) {
            return RouterOutcome.Executed(
                CommandExecutionResult(false, "I didn't understand that command yet. Try \"Open YouTube\" or \"Scroll down\".", "Unknown command")
            )
        }

        // Single action goes through full confirmation & disambiguation flow
        if (actions.size == 1) {
            return routeSingle(actions.first(), settings, shortcuts)
        }

        // Multi-step execution (e.g., "YouTube खोलो और नीचे स्क्रॉल करो")
        val messages = mutableListOf<String>()
        val summaries = mutableListOf<String>()
        var allSuccess = true

        for ((index, action) in actions.withIndex()) {
            if (index > 0) delay(900L) // allow target screen to settle before next gesture
            if (action.isSensitive && settings.requireConfirmation) {
                return routeSingle(action, settings, shortcuts)
            }
            val outcome = routeSingle(action, settings.copy(requireConfirmation = false), shortcuts)
            when (outcome) {
                is RouterOutcome.Executed -> {
                    messages.add(outcome.result.message)
                    summaries.add(outcome.result.actionSummary)
                    if (!outcome.result.success) allSuccess = false
                }
                is RouterOutcome.NeedsConfirmation -> return outcome
                is RouterOutcome.NeedsDisambiguation -> return outcome
            }
        }

        return RouterOutcome.Executed(
            CommandExecutionResult(
                success = allSuccess,
                message = messages.joinToString(" "),
                actionSummary = summaries.joinToString(" → ")
            )
        )
    }

    private suspend fun routeSingle(
        action: ZadiAction,
        settings: VoiceSettings,
        shortcuts: List<CustomShortcutEntity>
    ): RouterOutcome {
        val result: CommandExecutionResult = when (action) {
            is ZadiAction.WakeAcknowledge -> CommandExecutionResult(
                true,
                "Yes, how can I help you?",
                "Wake response"
            )
            is ZadiAction.EmergencyStop -> CommandExecutionResult(
                true,
                "Zadi listening stopped.",
                "Emergency stop",
                shouldStopListening = true
            )
            is ZadiAction.Unknown -> CommandExecutionResult(
                false,
                "Sorry, I didn't recognize that command. Try opening an app, scrolling, adjusting volume, setting an alarm, or calling a contact.",
                "Unrecognized command"
            )

            // App launch & YouTube
            is ZadiAction.OpenApp -> {
                lastAppOpened = action.appQuery
                appLauncher.openApp(action.appQuery)
            }
            is ZadiAction.YouTubeSearch -> {
                lastAppOpened = "YouTube"
                appLauncher.searchYouTube(action.query)
            }
            is ZadiAction.OpenHome -> {
                val a11y = ZadiAccessibilityService.instance
                if (a11y != null && a11y.goHomeAction()) {
                    CommandExecutionResult(true, "Going home.", "Go home")
                } else {
                    appLauncher.openHomeScreen()
                }
            }
            is ZadiAction.OpenRecents -> performAccessibilityOrExplain("open recent apps") { it.openRecentsAction() }
            is ZadiAction.GoBack -> performAccessibilityOrExplain("go back") { it.goBackAction() }

            // Accessibility screen navigation
            is ZadiAction.ScrollUp -> performAccessibilityOrExplain("scroll up") {
                it.scrollDirection(ZadiAccessibilityService.ScrollDirection.UP)
            }
            is ZadiAction.ScrollDown -> performAccessibilityOrExplain("scroll down") {
                it.scrollDirection(ZadiAccessibilityService.ScrollDirection.DOWN)
            }
            is ZadiAction.ScrollLeft -> performAccessibilityOrExplain("scroll left") {
                it.scrollDirection(ZadiAccessibilityService.ScrollDirection.LEFT)
            }
            is ZadiAction.ScrollRight -> performAccessibilityOrExplain("scroll right") {
                it.scrollDirection(ZadiAccessibilityService.ScrollDirection.RIGHT)
            }
            is ZadiAction.SwipeUp -> performAccessibilityOrExplain("swipe up") {
                it.swipeDirection(ZadiAccessibilityService.ScrollDirection.UP)
            }
            is ZadiAction.SwipeDown -> performAccessibilityOrExplain("swipe down") {
                it.swipeDirection(ZadiAccessibilityService.ScrollDirection.DOWN)
            }
            is ZadiAction.StopScrolling -> {
                val a11y = ZadiAccessibilityService.instance
                a11y?.stopScrolling()
                CommandExecutionResult(true, "Scrolling stopped.", "Stop scrolling")
            }
            is ZadiAction.TapText -> performAccessibilityOrExplain("tap \"${action.target}\"") {
                it.tapVisibleText(action.target)
            }
            is ZadiAction.SelectText -> performAccessibilityOrExplain("select \"${action.target}\"") {
                it.selectVisibleText(action.target)
            }
            is ZadiAction.ReadScreen -> {
                val a11y = ZadiAccessibilityService.instance
                if (a11y == null) {
                    CommandExecutionResult(
                        false,
                        "Enable ZADI VOICE Accessibility Service in Permissions to read visible screen text.",
                        "Read screen (permission needed)",
                        requiresPermissionHint = "Accessibility"
                    )
                } else {
                    val res = a11y.readVisibleScreenText()
                    CommandExecutionResult(res.success, res.text, "Read visible screen")
                }
            }

            // Calls & Messaging
            is ZadiAction.CallContact -> return handleCallContact(action, settings)
            is ZadiAction.DialNumber -> return handleDialNumber(action, settings)
            is ZadiAction.OpenWhatsAppChat -> {
                val matches = contactController.findContacts(
                    action.contactOrPhone,
                    repository.getFavoriteContacts()
                )
                val target = matches.firstOrNull()?.phoneNumber ?: action.contactOrPhone
                contactController.openWhatsAppChat(target, action.message)
            }
            is ZadiAction.ComposeSms -> return handleSms(action, settings)

            // Lock & Power
            is ZadiAction.LockPhone -> {
                if (settings.requireConfirmation || settings.requireDeviceCredentialForSensitive) {
                    return RouterOutcome.NeedsConfirmation(
                        PendingConfirmation(
                            title = "Lock Phone?",
                            detail = "ZADI VOICE will lock your screen immediately. Use your normal PIN, fingerprint, or face unlock to reopen.",
                            confirmLabel = "Lock Now",
                            requiresDeviceCredential = settings.requireDeviceCredentialForSensitive,
                            onConfirm = { lockController.lockPhone() }
                        )
                    )
                }
                lockController.lockPhone()
            }
            is ZadiAction.OpenPowerMenu -> {
                return RouterOutcome.NeedsConfirmation(
                    PendingConfirmation(
                        title = "Open System Power Menu?",
                        detail = "Third-party apps cannot force a reboot/shutdown or turn on a fully powered-off phone. Confirm to open the official Android power menu.",
                        confirmLabel = "Open Power Menu",
                        onConfirm = { lockController.openPowerMenu() }
                    )
                )
            }
            is ZadiAction.ShowBatteryStatus -> mediaAudio.getBatteryStatus()
            is ZadiAction.OpenBatterySettings -> mediaAudio.openBatterySettings()

            // Volume & media
            is ZadiAction.VolumeUp -> mediaAudio.increaseVolume()
            is ZadiAction.VolumeDown -> mediaAudio.decreaseVolume()
            is ZadiAction.VolumeMute -> mediaAudio.muteVolume()
            is ZadiAction.SetVolumePercent -> mediaAudio.setVolumePercent(action.percent)
            is ZadiAction.MediaPlayPause -> mediaAudio.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Toggled media playback.")
            is ZadiAction.MediaPlay -> mediaAudio.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY, "Resumed media playback.")
            is ZadiAction.MediaPause -> mediaAudio.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE, "Paused media playback.")
            is ZadiAction.MediaNext -> mediaAudio.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Skipped to next track.")
            is ZadiAction.MediaPrevious -> mediaAudio.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Returned to previous track.")
            is ZadiAction.OpenMusicPlayer -> appLauncher.openMusicPlayer()
            is ZadiAction.OpenGallery -> appLauncher.openGallery()
            is ZadiAction.OpenVideos -> appLauncher.openVideos()
            is ZadiAction.OpenPhotos -> appLauncher.openGallery()

            // Settings & Flashlight
            is ZadiAction.OpenWifiSettings -> settingsController.openWifiSettings()
            is ZadiAction.OpenBluetoothSettings -> settingsController.openBluetoothSettings()
            is ZadiAction.OpenMobileNetworkSettings -> settingsController.openMobileNetworkSettings()
            is ZadiAction.OpenBrightnessSettings -> settingsController.openBrightnessSettings()
            is ZadiAction.BrightnessUp -> settingsController.adjustBrightnessHint(true)
            is ZadiAction.BrightnessDown -> settingsController.adjustBrightnessHint(false)
            is ZadiAction.OpenAirplaneSettings -> settingsController.openAirplaneSettings()
            is ZadiAction.OpenLocationSettings -> settingsController.openLocationSettings()
            is ZadiAction.OpenNotificationSettings -> settingsController.openNotificationSettings()
            is ZadiAction.OpenHotspotSettings -> settingsController.openHotspotSettings()
            is ZadiAction.OpenAppSettings -> settingsController.openSystemSettings()
            is ZadiAction.SetFlashlight -> mediaAudio.setFlashlight(action.enabled)

            // Camera
            is ZadiAction.OpenCamera -> appLauncher.openCamera(action.frontCamera, action.takePhoto)

            // Alarm & Timer
            is ZadiAction.SetAlarm -> {
                val formatted = "%02d:%02d".format(action.hour24, action.minute)
                if (settings.requireConfirmation) {
                    return RouterOutcome.NeedsConfirmation(
                        PendingConfirmation(
                            title = "Set Alarm for $formatted?",
                            detail = "Label: ${action.label}. Confirm to create this alarm in your Clock app.",
                            confirmLabel = "Set Alarm",
                            onConfirm = { alarmController.setAlarm(action.hour24, action.minute, action.label) }
                        )
                    )
                }
                alarmController.setAlarm(action.hour24, action.minute, action.label)
            }
            is ZadiAction.CancelOrShowAlarms -> alarmController.showAlarms()
            is ZadiAction.SetTimer -> alarmController.setTimer(action.durationSeconds, action.label)
            is ZadiAction.OpenStopwatch -> alarmController.openStopwatch()
            is ZadiAction.OpenClock -> alarmController.openClock()

            // Custom shortcut
            is ZadiAction.RunShortcut -> {
                val shortcut = shortcuts.firstOrNull { it.id == action.shortcutId }
                if (shortcut == null) {
                    CommandExecutionResult(false, "That custom shortcut was not found.", action.displayName)
                } else {
                    return runShortcut(shortcut, settings, shortcuts)
                }
            }
        }
        return RouterOutcome.Executed(result)
    }

    private suspend fun handleCallContact(action: ZadiAction.CallContact, settings: VoiceSettings): RouterOutcome {
        val favorites = repository.getFavoriteContacts()
        val matches = contactController.findContacts(action.query, favorites)

        if (matches.isEmpty()) {
            return RouterOutcome.Executed(
                CommandExecutionResult(
                    false,
                    "No matching contact found for \"${action.query}\". Add them in Settings > Favorite Contacts or grant Contacts permission.",
                    "Call ${action.query}"
                )
            )
        }

        if (matches.size > 1) {
            return RouterOutcome.NeedsDisambiguation(
                PendingDisambiguation(
                    title = "Which contact should I call?",
                    subtitle = "Multiple matches found for \"${action.query}\".",
                    choices = matches,
                    onSelect = { chosen ->
                        contactController.placeCall(chosen.phoneNumber, chosen.displayName, action.isEmergency)
                    }
                )
            )
        }

        val match = matches.first()
        val emergency = action.isEmergency || contactController.isEmergencyNumber(match.phoneNumber)
        if (emergency || settings.requireConfirmation) {
            return RouterOutcome.NeedsConfirmation(
                PendingConfirmation(
                    title = if (emergency) "Emergency Call Confirmation" else "Call ${match.displayName}?",
                    detail = "Number: ${match.phoneNumber}. You can cancel before the call is placed.",
                    confirmLabel = if (emergency) "Open Emergency Dialer" else "Call Now",
                    isEmergency = emergency,
                    requiresDeviceCredential = settings.requireDeviceCredentialForSensitive && !emergency,
                    onConfirm = {
                        contactController.placeCall(match.phoneNumber, match.displayName, emergency)
                    }
                )
            )
        }

        return RouterOutcome.Executed(
            contactController.placeCall(match.phoneNumber, match.displayName, emergency)
        )
    }

    private fun handleDialNumber(action: ZadiAction.DialNumber, settings: VoiceSettings): RouterOutcome {
        val emergency = action.isEmergency || contactController.isEmergencyNumber(action.number)
        if (emergency || settings.requireConfirmation) {
            return RouterOutcome.NeedsConfirmation(
                PendingConfirmation(
                    title = if (emergency) "Confirm Emergency Call" else "Call ${action.number}?",
                    detail = if (emergency) {
                        "Emergency number: ${action.number}. For safety, confirming opens the official Android emergency dialer."
                    } else {
                        "Number: ${action.number}."
                    },
                    confirmLabel = if (emergency) "Open Emergency Dialer" else "Call",
                    isEmergency = emergency,
                    onConfirm = {
                        contactController.placeCall(action.number, action.number, emergency)
                    }
                )
            )
        }
        return RouterOutcome.Executed(
            contactController.placeCall(action.number, action.number, emergency)
        )
    }

    private suspend fun handleSms(action: ZadiAction.ComposeSms, settings: VoiceSettings): RouterOutcome {
        val matches = contactController.findContacts(action.recipientQuery, repository.getFavoriteContacts())
        val phone = action.recipientPhone ?: matches.firstOrNull()?.phoneNumber
        val recipientLabel = matches.firstOrNull()?.displayName ?: action.recipientQuery

        if (phone.isNullOrBlank()) {
            return RouterOutcome.Executed(
                CommandExecutionResult(
                    false,
                    "I couldn't find a phone number for \"$recipientLabel\". Please save them in Favorites or grant Contacts permission.",
                    "SMS to $recipientLabel"
                )
            )
        }

        return RouterOutcome.NeedsConfirmation(
            PendingConfirmation(
                title = "Send SMS to $recipientLabel?",
                detail = "To: $phone\nMessage: \"${action.messageBody}\"",
                confirmLabel = "Send Message",
                readAloudText = "Draft message to $recipientLabel: ${action.messageBody}",
                requiresDeviceCredential = settings.requireDeviceCredentialForSensitive,
                onConfirm = {
                    if (action.sendDirectly) {
                        contactController.sendConfirmedSms(phone, action.messageBody)
                    } else {
                        contactController.composeSmsIntent(phone, action.messageBody)
                    }
                }
            )
        )
    }

    suspend fun runShortcut(
        shortcut: CustomShortcutEntity,
        settings: VoiceSettings,
        allShortcuts: List<CustomShortcutEntity>
    ): RouterOutcome {
        val steps = ShortcutStep.decodeAll(shortcut.stepsEncoded)
        if (steps.isEmpty()) {
            return RouterOutcome.Executed(
                CommandExecutionResult(false, "Shortcut \"${shortcut.name}\" has no actions configured.", shortcut.name)
            )
        }

        val mappedActions = steps.map { step ->
            when (step.templateKey) {
                ShortcutActionTemplate.OPEN_APP.key -> ZadiAction.OpenApp(step.param.ifBlank { "YouTube" })
                ShortcutActionTemplate.YOUTUBE_SEARCH.key -> ZadiAction.YouTubeSearch(step.param.ifBlank { "music" })
                ShortcutActionTemplate.VOLUME_SET.key -> ZadiAction.SetVolumePercent(step.param.toIntOrNull() ?: 50)
                ShortcutActionTemplate.VOLUME_DOWN.key -> ZadiAction.VolumeDown
                ShortcutActionTemplate.VOLUME_UP.key -> ZadiAction.VolumeUp
                ShortcutActionTemplate.VOLUME_MUTE.key -> ZadiAction.VolumeMute
                ShortcutActionTemplate.MEDIA_PLAY_PAUSE.key -> ZadiAction.MediaPlayPause
                ShortcutActionTemplate.SCROLL_DOWN.key -> ZadiAction.ScrollDown
                ShortcutActionTemplate.SCROLL_UP.key -> ZadiAction.ScrollUp
                ShortcutActionTemplate.GO_HOME.key -> ZadiAction.OpenHome
                ShortcutActionTemplate.GO_BACK.key -> ZadiAction.GoBack
                ShortcutActionTemplate.FLASHLIGHT_ON.key -> ZadiAction.SetFlashlight(true)
                ShortcutActionTemplate.FLASHLIGHT_OFF.key -> ZadiAction.SetFlashlight(false)
                ShortcutActionTemplate.OPEN_WIFI.key -> ZadiAction.OpenWifiSettings
                ShortcutActionTemplate.OPEN_BLUETOOTH.key -> ZadiAction.OpenBluetoothSettings
                ShortcutActionTemplate.OPEN_GALLERY.key -> ZadiAction.OpenGallery
                ShortcutActionTemplate.OPEN_CAMERA.key -> ZadiAction.OpenCamera()
                ShortcutActionTemplate.BATTERY_STATUS.key -> ZadiAction.ShowBatteryStatus
                ShortcutActionTemplate.CALL_ALIAS.key -> ZadiAction.CallContact(step.param.ifBlank { "Family" })
                ShortcutActionTemplate.LOCK_PHONE.key -> ZadiAction.LockPhone
                else -> ZadiAction.Unknown
            }
        }

        if (shortcut.requireConfirmation && settings.requireConfirmation) {
            return RouterOutcome.NeedsConfirmation(
                PendingConfirmation(
                    title = "Run \"${shortcut.name}\"?",
                    detail = "Steps: ${mappedActions.joinToString(" → ") { it.displayName }}",
                    confirmLabel = "Run Shortcut",
                    onConfirm = {
                        val subOutcome = routeSequence(mappedActions, settings.copy(requireConfirmation = false), allShortcuts)
                        when (subOutcome) {
                            is RouterOutcome.Executed -> subOutcome.result
                            else -> CommandExecutionResult(true, "Shortcut \"${shortcut.name}\" started.", shortcut.name)
                        }
                    }
                )
            )
        }

        return routeSequence(mappedActions, settings, allShortcuts)
    }

    private fun performAccessibilityOrExplain(
        actionLabel: String,
        block: (ZadiAccessibilityService) -> Boolean
    ): CommandExecutionResult {
        val service = ZadiAccessibilityService.instance
            ?: return CommandExecutionResult(
                false,
                "Please enable ZADI VOICE Accessibility Service in Permissions to $actionLabel.",
                "$actionLabel (permission needed)",
                requiresPermissionHint = "Accessibility"
            )
        val ok = block(service)
        return if (ok) {
            CommandExecutionResult(true, "Done: $actionLabel.", actionLabel)
        } else {
            CommandExecutionResult(
                false,
                "Couldn't $actionLabel on the current screen. Android may protect this view.",
                actionLabel
            )
        }
    }
}
