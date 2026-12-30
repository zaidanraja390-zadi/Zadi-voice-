package com.example.controller

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.CommandExecutionResult
import com.example.service.ZadiAccessibilityService
import com.example.service.ZadiDeviceAdminReceiver

class DeviceLockController(private val context: Context) {

    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val adminComponent = ComponentName(context, ZadiDeviceAdminReceiver::class.java)

    fun isDeviceAdminActive(): Boolean = dpm.isAdminActive(adminComponent)

    fun isDeviceLocked(): Boolean {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return keyguard?.isKeyguardLocked == true
    }

    fun buildEnableDeviceAdminIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Allows ZADI VOICE to lock your screen when you say \"Lock my phone\"."
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun lockPhone(): CommandExecutionResult {
        // 1. Prefer AccessibilityService GLOBAL_ACTION_LOCK_SCREEN on Android 9+ (keeps biometrics working)
        val a11y = ZadiAccessibilityService.instance
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && a11y != null) {
            if (a11y.lockScreenAction()) {
                return CommandExecutionResult(true, "Phone locked.", "Lock phone")
            }
        }

        // 2. Fallback to DevicePolicyManager lockNow() when explicitly activated by the user
        if (isDeviceAdminActive()) {
            return try {
                dpm.lockNow()
                CommandExecutionResult(true, "Phone locked.", "Lock phone")
            } catch (_: SecurityException) {
                CommandExecutionResult(
                    false,
                    "Device Admin lock permission was revoked. Enable it in Permissions.",
                    "Lock phone",
                    requiresPermissionHint = "Device Lock"
                )
            }
        }

        // 3. Honest limitation notice + guidance
        return CommandExecutionResult(
            false,
            "To lock your phone, enable either ZADI VOICE Accessibility Service or Device Lock permission in the Permissions tab.",
            "Lock phone (permission needed)",
            requiresPermissionHint = "Device Lock"
        )
    }

    fun openPowerMenu(): CommandExecutionResult {
        val a11y = ZadiAccessibilityService.instance
        return if (a11y != null && a11y.openPowerDialogAction()) {
            CommandExecutionResult(
                true,
                "System power menu opened. Third-party apps cannot force a shutdown or power on a turned-off phone.",
                "Open power menu"
            )
        } else {
            CommandExecutionResult(
                false,
                "Enable ZADI VOICE Accessibility Service to open the system power menu. Android does not allow apps to force shutdown or power on a switched-off device.",
                "Power menu (permission needed)",
                requiresPermissionHint = "Accessibility"
            )
        }
    }
}
