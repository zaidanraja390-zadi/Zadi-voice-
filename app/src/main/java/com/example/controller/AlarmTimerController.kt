package com.example.controller

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.example.data.CommandExecutionResult

class AlarmTimerController(private val context: Context) {

    fun setAlarm(hour24: Int, minute: Int, label: String): CommandExecutionResult {
        val safeHour = hour24.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, safeHour)
                putExtra(AlarmClock.EXTRA_MINUTES, safeMin)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val formatted = "%02d:%02d".format(safeHour, safeMin)
            CommandExecutionResult(true, "Alarm set for $formatted.", "Alarm $formatted")
        } catch (_: Exception) {
            CommandExecutionResult(false, "No compatible clock app was found to set an alarm.", "Set alarm")
        }
    }

    fun showAlarms(): CommandExecutionResult {
        return try {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            CommandExecutionResult(true, "Opening your alarms so you can cancel or modify them.", "Manage alarms")
        } catch (_: Exception) {
            CommandExecutionResult(false, "Unable to open the alarms screen.", "Manage alarms")
        }
    }

    fun setTimer(seconds: Int, label: String): CommandExecutionResult {
        val safeSeconds = seconds.coerceIn(1, 86_400)
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            CommandExecutionResult(
                true,
                "Timer set for ${formatDuration(safeSeconds)}.",
                "Timer ${formatDuration(safeSeconds)}"
            )
        } catch (_: Exception) {
            CommandExecutionResult(false, "No compatible clock app was found to start a timer.", "Set timer")
        }
    }

    fun openStopwatch(): CommandExecutionResult {
        return try {
            val intent = Intent(AlarmClock.ACTION_SHOW_TIMERS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            CommandExecutionResult(true, "Opening timers and stopwatch.", "Open stopwatch")
        } catch (_: Exception) {
            openClock()
        }
    }

    fun openClock(): CommandExecutionResult {
        return try {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            CommandExecutionResult(true, "Opening clock app.", "Open clock")
        } catch (_: Exception) {
            CommandExecutionResult(false, "Clock app is unavailable on this device.", "Open clock")
        }
    }

    private fun formatDuration(totalSec: Int): String {
        val hours = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return buildList {
            if (hours > 0) add("$hours hour${if (hours == 1) "" else "s"}")
            if (mins > 0) add("$mins minute${if (mins == 1) "" else "s"}")
            if (secs > 0) add("$secs second${if (secs == 1) "" else "s"}")
        }.joinToString(" ").ifEmpty { "$totalSec seconds" }
    }
}
