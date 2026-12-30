package com.example.controller

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.PermissionStatusItem
import com.example.service.ZadiAccessibilityService

class PermissionController(
    private val context: Context,
    private val deviceLockController: DeviceLockController
) {

    fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun isAccessibilityEnabled(): Boolean {
        if (ZadiAccessibilityService.isConnected.value) return true
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(context.packageName, ignoreCase = true)
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isNotificationsGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
    }

    fun getAllPermissionStatuses(): List<PermissionStatusItem> = listOf(
        PermissionStatusItem(
            id = ID_MIC,
            title = "Microphone",
            purpose = "Listens to your spoken commands only when you activate ZADI VOICE.",
            instructions = "Tap Grant or allow Microphone in App Info > Permissions.",
            isGranted = isGranted(Manifest.permission.RECORD_AUDIO),
            isOptional = false
        ),
        PermissionStatusItem(
            id = ID_ACCESSIBILITY,
            title = "Accessibility Service",
            purpose = "Executes scroll, swipe, back, home, recents, tap text, and read non-sensitive screen text in response to your commands. Never collects passwords or OTPs.",
            instructions = "Open Accessibility Settings, select \"ZADI VOICE Navigation Controller\", and toggle it on.",
            isGranted = isAccessibilityEnabled(),
            isOptional = true,
            isSpecialSystemSetting = true
        ),
        PermissionStatusItem(
            id = ID_CONTACTS,
            title = "Contacts",
            purpose = "Looks up saved family and friend names locally when you say \"Call Mom\" or \"Call my brother\". Never uploaded.",
            instructions = "Tap Grant or allow Contacts in App Info > Permissions.",
            isGranted = isGranted(Manifest.permission.READ_CONTACTS),
            isOptional = true
        ),
        PermissionStatusItem(
            id = ID_PHONE,
            title = "Phone Calls",
            purpose = "Places confirmed calls directly. Without it, ZADI VOICE safely opens the dialer with the number pre-filled.",
            instructions = "Tap Grant or allow Phone in App Info > Permissions.",
            isGranted = isGranted(Manifest.permission.CALL_PHONE),
            isOptional = true
        ),
        PermissionStatusItem(
            id = ID_CAMERA,
            title = "Camera & Flashlight",
            purpose = "Toggles the device flashlight and opens the camera when explicitly requested. Never records secretly.",
            instructions = "Tap Grant or allow Camera in App Info > Permissions.",
            isGranted = isGranted(Manifest.permission.CAMERA),
            isOptional = true
        ),
        PermissionStatusItem(
            id = ID_NOTIFICATIONS,
            title = "Notifications & Foreground Service",
            purpose = "Displays a visible listening indicator and instant Stop button while continuous listening runs.",
            instructions = "Allow Notifications in App Info so the microphone indicator is always visible.",
            isGranted = isNotificationsGranted(),
            isOptional = true
        ),
        PermissionStatusItem(
            id = ID_SMS,
            title = "SMS Messaging",
            purpose = "Optional permission to send a drafted SMS after you explicitly confirm. Without it, the SMS app composer opens safely.",
            instructions = "Tap Grant or allow SMS in App Info > Permissions.",
            isGranted = isGranted(Manifest.permission.SEND_SMS),
            isOptional = true
        ),
        PermissionStatusItem(
            id = ID_DEVICE_ADMIN,
            title = "Device Lock (Admin)",
            purpose = "Optional fallback to lock your screen via DevicePolicyManager if Accessibility lock is disabled.",
            instructions = "Open Device Admin activation and confirm ZADI VOICE Screen Lock.",
            isGranted = deviceLockController.isDeviceAdminActive(),
            isOptional = true,
            isSpecialSystemSetting = true
        ),
        PermissionStatusItem(
            id = ID_BATTERY,
            title = "Battery Optimization Exemption",
            purpose = "Helps prevent Android from abruptly stopping active continuous listening sessions.",
            instructions = "Select \"Unrestricted\" in Battery settings if you use continuous listening.",
            isGranted = isIgnoringBatteryOptimizations(),
            isOptional = true,
            isSpecialSystemSetting = true
        )
    )

    fun openAppDetailsSettings() {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            // ignored
        }
    }

    fun openAccessibilitySettings() {
        try {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            openAppDetailsSettings()
        }
    }

    fun openDeviceAdminSettings() {
        try {
            context.startActivity(deviceLockController.buildEnableDeviceAdminIntent())
        } catch (_: Exception) {
            openAppDetailsSettings()
        }
    }

    fun openBatteryOptimizationSettings() {
        try {
            val intent = Intent(
                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            openAppDetailsSettings()
        }
    }

    companion object {
        const val ID_MIC = "mic"
        const val ID_ACCESSIBILITY = "accessibility"
        const val ID_CONTACTS = "contacts"
        const val ID_PHONE = "phone"
        const val ID_CAMERA = "camera"
        const val ID_NOTIFICATIONS = "notifications"
        const val ID_SMS = "sms"
        const val ID_DEVICE_ADMIN = "device_admin"
        const val ID_BATTERY = "battery"
    }
}
