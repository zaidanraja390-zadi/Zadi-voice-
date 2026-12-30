package com.example.controller

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.data.CommandExecutionResult

/**
 * Opens official Android system settings panels when Android restricts third-party apps
 * from directly toggling system radios, airplane mode, location, or hotspot.
 */
class DeviceSettingsController(private val context: Context) {

    fun openWifiSettings(): CommandExecutionResult = openSetting(
        action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS,
        fallbackAction = Settings.ACTION_WIFI_SETTINGS,
        message = "Android restricts direct Wi-Fi toggling. Opening Wi-Fi controls.",
        summary = "Wi-Fi settings"
    )

    fun openBluetoothSettings(): CommandExecutionResult = openSetting(
        action = Settings.ACTION_BLUETOOTH_SETTINGS,
        message = "Opening Bluetooth settings.",
        summary = "Bluetooth settings"
    )

    fun openMobileNetworkSettings(): CommandExecutionResult = openSetting(
        action = Settings.ACTION_NETWORK_OPERATOR_SETTINGS,
        fallbackAction = Settings.ACTION_DATA_ROAMING_SETTINGS,
        message = "Opening mobile network settings.",
        summary = "Mobile network settings"
    )

    fun openBrightnessSettings(): CommandExecutionResult = openSetting(
        action = Settings.ACTION_DISPLAY_SETTINGS,
        message = "Opening display and brightness settings.",
        summary = "Display settings"
    )

    fun adjustBrightnessHint(increase: Boolean): CommandExecutionResult {
        val writeAllowed = Settings.System.canWrite(context)
        if (!writeAllowed) {
            return openSetting(
                action = Settings.ACTION_DISPLAY_SETTINGS,
                message = "To change brightness directly, grant Modify System Settings. Opening brightness controls instead.",
                summary = "Brightness settings"
            )
        }
        return try {
            val current = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            val delta = if (increase) 38 else -38
            val updated = (current + delta).coerceIn(10, 255)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, updated)
            val pct = ((updated / 255f) * 100).toInt()
            CommandExecutionResult(
                true,
                "Brightness ${if (increase) "increased" else "decreased"} to $pct percent.",
                "Brightness $pct%"
            )
        } catch (_: Exception) {
            openBrightnessSettings()
        }
    }

    fun openAirplaneSettings(): CommandExecutionResult = openSetting(
        action = Settings.ACTION_AIRPLANE_MODE_SETTINGS,
        message = "Android doesn't allow apps to toggle airplane mode directly. Opening airplane mode settings.",
        summary = "Airplane mode settings"
    )

    fun openLocationSettings(): CommandExecutionResult = openSetting(
        action = Settings.ACTION_LOCATION_SOURCE_SETTINGS,
        message = "Opening location settings.",
        summary = "Location settings"
    )

    fun openNotificationSettings(): CommandExecutionResult = openSetting(
        action = Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
        fallbackAction = Settings.ACTION_SETTINGS,
        message = "Opening notification settings.",
        summary = "Notification settings"
    )

    fun openHotspotSettings(): CommandExecutionResult = openSetting(
        action = "android.settings.TETHER_SETTINGS",
        fallbackAction = Settings.ACTION_WIRELESS_SETTINGS,
        message = "Opening hotspot and tethering settings.",
        summary = "Hotspot settings"
    )

    fun openSystemSettings(): CommandExecutionResult = openSetting(
        action = Settings.ACTION_SETTINGS,
        message = "Opening device settings.",
        summary = "System settings"
    )

    private fun openSetting(
        action: String,
        fallbackAction: String? = null,
        message: String,
        summary: String
    ): CommandExecutionResult {
        val candidates = listOfNotNull(action, fallbackAction)
        for (target in candidates) {
            try {
                val intent = Intent(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return CommandExecutionResult(true, message, summary)
            } catch (_: Exception) {
                // try next candidate
            }
        }
        return CommandExecutionResult(false, "That system settings screen isn't available on this device.", summary)
    }
}
