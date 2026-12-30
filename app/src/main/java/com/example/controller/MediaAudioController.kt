package com.example.controller

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.SystemClock
import android.view.KeyEvent
import com.example.data.CommandExecutionResult

class MediaAudioController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var flashlightOn = false

    fun increaseVolume(): CommandExecutionResult {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_RAISE,
            AudioManager.FLAG_SHOW_UI
        )
        val pct = getMediaVolumePercent()
        return CommandExecutionResult(true, "Volume increased to $pct percent.", "Volume Up ($pct%)")
    }

    fun decreaseVolume(): CommandExecutionResult {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI
        )
        val pct = getMediaVolumePercent()
        return CommandExecutionResult(true, "Volume decreased to $pct percent.", "Volume Down ($pct%)")
    }

    fun muteVolume(): CommandExecutionResult {
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
        return CommandExecutionResult(true, "Media volume muted.", "Volume Muted")
    }

    fun setVolumePercent(percent: Int): CommandExecutionResult {
        val safePercent = percent.coerceIn(0, 100)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = ((safePercent / 100f) * max).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return CommandExecutionResult(
            true,
            "Media volume set to $safePercent percent.",
            "Volume $safePercent%"
        )
    }

    fun getMediaVolumePercent(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((current.toFloat() / max) * 100f).toInt().coerceIn(0, 100)
    }

    fun dispatchMediaKey(keyCode: Int, description: String): CommandExecutionResult {
        return try {
            val eventTime = SystemClock.uptimeMillis()
            val downEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
            val upEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)
            audioManager.dispatchMediaKeyEvent(downEvent)
            audioManager.dispatchMediaKeyEvent(upEvent)
            CommandExecutionResult(true, description, description)
        } catch (e: Exception) {
            CommandExecutionResult(false, "Media control is unavailable right now.", description)
        }
    }

    fun setFlashlight(enabled: Boolean?): CommandExecutionResult {
        val desired = enabled ?: !flashlightOn
        return try {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return CommandExecutionResult(
                false,
                "This device doesn't have a supported flashlight.",
                "Flashlight unavailable"
            )
            cameraManager.setTorchMode(cameraId, desired)
            flashlightOn = desired
            val text = if (desired) "Flashlight turned on." else "Flashlight turned off."
            CommandExecutionResult(true, text, text.removeSuffix("."))
        } catch (_: Exception) {
            CommandExecutionResult(
                false,
                "Unable to toggle flashlight. Another app may be using the camera.",
                "Flashlight failed"
            )
        }
    }

    fun getBatteryStatus(): CommandExecutionResult {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val charging = batteryManager?.isCharging == true
        return if (pct in 0..100) {
            val state = if (charging) "and charging" else "and not charging"
            CommandExecutionResult(true, "Battery is at $pct percent $state.", "Battery $pct%")
        } else {
            CommandExecutionResult(false, "Battery percentage could not be read.", "Battery check")
        }
    }

    fun openBatterySettings(): CommandExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            CommandExecutionResult(true, "Opening battery settings.", "Battery settings")
        } catch (_: Exception) {
            CommandExecutionResult(false, "Battery settings screen is unavailable.", "Battery settings")
        }
    }
}
