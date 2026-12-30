package com.example

import android.app.Application
import com.example.controller.AlarmTimerController
import com.example.controller.AppLauncherController
import com.example.controller.ContactCallSmsController
import com.example.controller.DeviceLockController
import com.example.controller.DeviceSettingsController
import com.example.controller.MediaAudioController
import com.example.controller.PermissionController
import com.example.data.ZadiDatabase
import com.example.data.ZadiPreferences
import com.example.data.ZadiRepository
import com.example.engine.CommandRouter
import com.example.engine.NaturalCommandParser

class AppContainer(application: Application) {
    val database = ZadiDatabase.getInstance(application)
    val preferences = ZadiPreferences(application)
    val repository = ZadiRepository(database, preferences)

    val appLauncherController = AppLauncherController(application)
    val mediaAudioController = MediaAudioController(application)
    val deviceSettingsController = DeviceSettingsController(application)
    val contactCallSmsController = ContactCallSmsController(application)
    val alarmTimerController = AlarmTimerController(application)
    val deviceLockController = DeviceLockController(application)
    val permissionController = PermissionController(application, deviceLockController)

    val parser = NaturalCommandParser()
    val commandRouter = CommandRouter(
        repository = repository,
        appLauncher = appLauncherController,
        mediaAudio = mediaAudioController,
        settingsController = deviceSettingsController,
        contactController = contactCallSmsController,
        alarmController = alarmTimerController,
        lockController = deviceLockController
    )
}

class ZadiVoiceApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
