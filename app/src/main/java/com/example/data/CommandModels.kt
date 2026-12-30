package com.example.data

import java.util.Locale

enum class AssistantPhase(val label: String) {
    IDLE("Ready"),
    LISTENING("Listening"),
    PROCESSING("Processing"),
    SPEAKING("Speaking"),
    WAITING_CONFIRMATION("Confirm"),
    DISABLED("Disabled")
}

enum class SupportedLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String,
    val speechLocaleTag: String,
    val ttsLocale: Locale
) {
    ENGLISH("en", "English", "English", "en-US", Locale.US),
    HINDI("hi", "Hindi", "हिन्दी / Hinglish", "hi-IN", Locale("hi", "IN")),
    URDU("ur", "Urdu", "اردو / Roman Urdu", "ur-PK", Locale("ur", "PK"));

    companion object {
        fun fromCode(code: String): SupportedLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class ThemeMode(val code: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        fun fromCode(code: String): ThemeMode =
            entries.firstOrNull { it.code == code } ?: DARK
    }
}

data class VoiceSettings(
    val language: SupportedLanguage = SupportedLanguage.ENGLISH,
    val speechRate: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val selectedVoiceName: String = "",
    val micSensitivity: Float = 0.65f,
    val wakePhrase: String = "Hey Zadi",
    val wakeWordEnabled: Boolean = false,
    val continuousListening: Boolean = false,
    val spokenResponses: Boolean = true,
    val requireConfirmation: Boolean = true,
    val requireDeviceCredentialForSensitive: Boolean = false,
    val offlineModeOnly: Boolean = false,
    val assistantEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK
)

sealed class ZadiAction(val displayName: String, val isSensitive: Boolean = false) {
    // Safety / control
    data object WakeAcknowledge : ZadiAction("Wake up")
    data object EmergencyStop : ZadiAction("Stop listening")
    data object Unknown : ZadiAction("Unrecognized command")

    // App launching & system navigation
    data class OpenApp(val appQuery: String) : ZadiAction("Open $appQuery")
    data class YouTubeSearch(val query: String) : ZadiAction("Search YouTube: $query")
    data object OpenHome : ZadiAction("Go home")
    data object OpenRecents : ZadiAction("Open recent apps")
    data object GoBack : ZadiAction("Go back")

    // Accessibility navigation & screen actions
    data object ScrollUp : ZadiAction("Scroll up")
    data object ScrollDown : ZadiAction("Scroll down")
    data object ScrollLeft : ZadiAction("Scroll left")
    data object ScrollRight : ZadiAction("Scroll right")
    data object SwipeUp : ZadiAction("Swipe up")
    data object SwipeDown : ZadiAction("Swipe down")
    data object StopScrolling : ZadiAction("Stop scrolling")
    data class TapText(val target: String) : ZadiAction("Tap \"$target\"")
    data class SelectText(val target: String) : ZadiAction("Select \"$target\"")
    data object ReadScreen : ZadiAction("Read visible screen text")

    // Calls & messages
    data class CallContact(
        val query: String,
        val phoneNumber: String? = null,
        val isEmergency: Boolean = false
    ) : ZadiAction("Call $query", isSensitive = true)

    data class DialNumber(val number: String, val isEmergency: Boolean = false) :
        ZadiAction("Dial $number", isSensitive = isEmergency)

    data class OpenWhatsAppChat(val contactOrPhone: String, val message: String = "") :
        ZadiAction("Open WhatsApp chat with $contactOrPhone")

    data class ComposeSms(
        val recipientQuery: String,
        val recipientPhone: String? = null,
        val messageBody: String,
        val sendDirectly: Boolean = false
    ) : ZadiAction("SMS to $recipientQuery", isSensitive = sendDirectly)

    // Lock & power
    data object LockPhone : ZadiAction("Lock phone", isSensitive = true)
    data object OpenPowerMenu : ZadiAction("Open power menu", isSensitive = true)
    data object ShowBatteryStatus : ZadiAction("Check battery status")
    data object OpenBatterySettings : ZadiAction("Open battery settings")

    // Volume & media
    data object VolumeUp : ZadiAction("Increase volume")
    data object VolumeDown : ZadiAction("Decrease volume")
    data object VolumeMute : ZadiAction("Mute volume")
    data class SetVolumePercent(val percent: Int) : ZadiAction("Set volume to $percent%")
    data object MediaPlayPause : ZadiAction("Play or pause media")
    data object MediaPlay : ZadiAction("Resume media")
    data object MediaPause : ZadiAction("Pause media")
    data object MediaNext : ZadiAction("Next track")
    data object MediaPrevious : ZadiAction("Previous track")
    data object OpenMusicPlayer : ZadiAction("Open music player")
    data object OpenGallery : ZadiAction("Open gallery")
    data object OpenVideos : ZadiAction("Open videos")
    data object OpenPhotos : ZadiAction("Open photos")

    // Device settings & hardware
    data object OpenWifiSettings : ZadiAction("Open Wi-Fi settings")
    data object OpenBluetoothSettings : ZadiAction("Open Bluetooth settings")
    data object OpenMobileNetworkSettings : ZadiAction("Open mobile network settings")
    data object OpenBrightnessSettings : ZadiAction("Open brightness settings")
    data object BrightnessUp : ZadiAction("Increase brightness")
    data object BrightnessDown : ZadiAction("Decrease brightness")
    data object OpenAirplaneSettings : ZadiAction("Open airplane mode settings")
    data object OpenLocationSettings : ZadiAction("Open location settings")
    data object OpenNotificationSettings : ZadiAction("Open notification settings")
    data object OpenHotspotSettings : ZadiAction("Open hotspot settings")
    data object OpenAppSettings : ZadiAction("Open system settings")
    data class SetFlashlight(val enabled: Boolean?) :
        ZadiAction(if (enabled == true) "Turn flashlight on" else if (enabled == false) "Turn flashlight off" else "Toggle flashlight")

    // Camera
    data class OpenCamera(val frontCamera: Boolean = false, val takePhoto: Boolean = false) :
        ZadiAction(if (frontCamera) "Open selfie camera" else if (takePhoto) "Take a photo" else "Open camera")

    // Alarms & timers
    data class SetAlarm(val hour24: Int, val minute: Int, val label: String = "ZADI Alarm") :
        ZadiAction("Set alarm for %02d:%02d".format(hour24, minute), isSensitive = true)

    data object CancelOrShowAlarms : ZadiAction("Manage alarms")
    data class SetTimer(val durationSeconds: Int, val label: String = "ZADI Timer") :
        ZadiAction("Set timer for ${durationSeconds}s")

    data object OpenStopwatch : ZadiAction("Open stopwatch")
    data object OpenClock : ZadiAction("Open clock")

    // Custom shortcut execution
    data class RunShortcut(val shortcutId: Long, val title: String) :
        ZadiAction("Run shortcut: $title")
}

data class CommandExecutionResult(
    val success: Boolean,
    val message: String,
    val actionSummary: String,
    val requiresPermissionHint: String? = null,
    val shouldStopListening: Boolean = false
)

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String,
    val relationTag: String? = null
)

data class PendingConfirmation(
    val title: String,
    val detail: String,
    val confirmLabel: String,
    val requiresDeviceCredential: Boolean = false,
    val onConfirm: suspend () -> CommandExecutionResult,
    val readAloudText: String? = null,
    val isEmergency: Boolean = false
)

data class PendingDisambiguation(
    val title: String,
    val subtitle: String,
    val choices: List<ContactMatch>,
    val onSelect: suspend (ContactMatch) -> CommandExecutionResult
)

data class PermissionStatusItem(
    val id: String,
    val title: String,
    val purpose: String,
    val instructions: String,
    val isGranted: Boolean,
    val isOptional: Boolean = true,
    val isSpecialSystemSetting: Boolean = false
)

enum class ShortcutActionTemplate(val key: String, val label: String, val needsParam: Boolean = false, val paramHint: String = "") {
    OPEN_APP("open_app", "Open app", true, "e.g., YouTube"),
    YOUTUBE_SEARCH("youtube_search", "Search YouTube", true, "e.g., lofi study music"),
    VOLUME_SET("volume_set", "Set volume (%)", true, "0 - 100"),
    VOLUME_DOWN("volume_down", "Decrease volume"),
    VOLUME_UP("volume_up", "Increase volume"),
    VOLUME_MUTE("volume_mute", "Mute volume"),
    MEDIA_PLAY_PAUSE("media_play_pause", "Play / pause media"),
    SCROLL_DOWN("scroll_down", "Scroll down"),
    SCROLL_UP("scroll_up", "Scroll up"),
    GO_HOME("go_home", "Go home"),
    GO_BACK("go_back", "Go back"),
    FLASHLIGHT_ON("flashlight_on", "Turn flashlight on"),
    FLASHLIGHT_OFF("flashlight_off", "Turn flashlight off"),
    OPEN_WIFI("open_wifi", "Open Wi-Fi settings"),
    OPEN_BLUETOOTH("open_bluetooth", "Open Bluetooth settings"),
    OPEN_GALLERY("open_gallery", "Open gallery"),
    OPEN_CAMERA("open_camera", "Open camera"),
    BATTERY_STATUS("battery_status", "Announce battery"),
    CALL_ALIAS("call_alias", "Call contact / alias", true, "e.g., Family or Mom"),
    LOCK_PHONE("lock_phone", "Lock phone")
}

sealed interface ZadiDestination {
    data object Splash : ZadiDestination
    data object Home : ZadiDestination
    data object History : ZadiDestination
    data object Automation : ZadiDestination
    data object Permissions : ZadiDestination
    data object Settings : ZadiDestination
}
