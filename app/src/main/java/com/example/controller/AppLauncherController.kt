package com.example.controller

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import com.example.data.CommandExecutionResult

class AppLauncherController(private val context: Context) {

    private val knownPackageAliases: Map<String, List<String>> = mapOf(
        "youtube" to listOf("com.google.android.youtube"),
        "यूट्यूब" to listOf("com.google.android.youtube"),
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "व्हाट्सएप" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "instagram" to listOf("com.instagram.android"),
        "इंस्टाग्राम" to listOf("com.instagram.android"),
        "chrome" to listOf("com.android.chrome"),
        "क्रोम" to listOf("com.android.chrome"),
        "play store" to listOf("com.android.vending"),
        "playstore" to listOf("com.android.vending"),
        "प्ले स्टोर" to listOf("com.android.vending"),
        "calculator" to listOf("com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator"),
        "कैलकुलेटर" to listOf("com.google.android.calculator", "com.android.calculator2"),
        "clock" to listOf("com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage"),
        "gmail" to listOf("com.google.android.gm"),
        "maps" to listOf("com.google.android.apps.maps"),
        "google maps" to listOf("com.google.android.apps.maps"),
        "spotify" to listOf("com.spotify.music"),
        "telegram" to listOf("org.telegram.messenger"),
        "snapchat" to listOf("com.snapchat.android"),
        "facebook" to listOf("com.facebook.katana"),
        "messages" to listOf("com.google.android.apps.messaging", "com.android.mms"),
        "phone" to listOf("com.google.android.dialer", "com.android.dialer")
    )

    fun openApp(queryRaw: String): CommandExecutionResult {
        val query = queryRaw.trim().lowercase()

        // Built-in special destinations
        when {
            query in listOf("settings", "setting", "सेटिंग", "सेटिंग्स") -> {
                return startSafeIntent(Intent(Settings.ACTION_SETTINGS), "Opening Settings.")
            }
            query in listOf("camera", "कैमरा", "کیمرہ") -> {
                return openCamera(front = false, takePhoto = false)
            }
            query in listOf("gallery", "photos", "गैलरी", "फोटो", "گیلری") -> {
                return openGallery()
            }
            query in listOf("videos", "video", "वीडियो", "ویڈیوز") -> {
                return openVideos()
            }
            query in listOf("home", "home screen", "होम") -> {
                return openHomeScreen()
            }
            query in listOf("calculator", "कैलकुलेटर") -> {
                val calcIntent = Intent.makeMainSelectorActivity(
                    Intent.ACTION_MAIN,
                    Intent.CATEGORY_APP_CALCULATOR
                )
                if (tryStart(calcIntent)) {
                    return CommandExecutionResult(true, "Opening Calculator.", "Open Calculator")
                }
            }
            query in listOf("music", "music player", "संगीत", "میوزک") -> {
                return openMusicPlayer()
            }
            query in listOf("browser", "internet") -> {
                val browserIntent = Intent.makeMainSelectorActivity(
                    Intent.ACTION_MAIN,
                    Intent.CATEGORY_APP_BROWSER
                )
                if (tryStart(browserIntent)) {
                    return CommandExecutionResult(true, "Opening browser.", "Open Browser")
                }
            }
        }

        // Known package alias lookup
        val knownPackages = knownPackageAliases[query]
        if (knownPackages != null) {
            for (pkg in knownPackages) {
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null && tryStart(launch)) {
                    val label = getAppLabel(pkg) ?: queryRaw.trim()
                    return CommandExecutionResult(true, "Opening $label.", "Open $label")
                }
            }
        }

        // Dynamic PackageManager search across launcher apps (uses <queries> MAIN/LAUNCHER)
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = context.packageManager.queryIntentActivities(mainIntent, 0)
        val matched = resolveInfos.firstOrNull { info ->
            val label = info.loadLabel(context.packageManager).toString().lowercase()
            label == query
        } ?: resolveInfos.firstOrNull { info ->
            val label = info.loadLabel(context.packageManager).toString().lowercase()
            label.contains(query) || info.activityInfo.packageName.lowercase().contains(query)
        }

        if (matched != null) {
            val launch = context.packageManager.getLaunchIntentForPackage(matched.activityInfo.packageName)
            if (launch != null && tryStart(launch)) {
                val appLabel = matched.loadLabel(context.packageManager).toString()
                return CommandExecutionResult(true, "Opening $appLabel.", "Open $appLabel")
            }
        }

        // Fallback: offer Play Store search for known apps
        if (query == "youtube" || query == "whatsapp" || query == "instagram" || query == "chrome") {
            return CommandExecutionResult(
                false,
                "${queryRaw.trim()} is not installed on this device.",
                "Open ${queryRaw.trim()}"
            )
        }

        return CommandExecutionResult(
            false,
            "I couldn't find an installed app matching \"${queryRaw.trim()}\".",
            "Open ${queryRaw.trim()}"
        )
    }

    fun searchYouTube(searchQuery: String): CommandExecutionResult {
        val clean = searchQuery.trim()
        val ytPackage = "com.google.android.youtube"
        val appSearch = Intent(Intent.ACTION_SEARCH).apply {
            setPackage(ytPackage)
            putExtra("query", clean)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStart(appSearch)) {
            return CommandExecutionResult(
                true,
                "Searching YouTube for \"$clean\".",
                "YouTube search: $clean"
            )
        }
        val webUri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(clean)}")
        return startSafeIntent(
            Intent(Intent.ACTION_VIEW, webUri),
            "Opening YouTube search for \"$clean\"."
        )
    }

    fun openHomeScreen(): CommandExecutionResult {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeIntent(intent, "Going to home screen.")
    }

    fun openCamera(front: Boolean, takePhoto: Boolean): CommandExecutionResult {
        val intent = if (takePhoto) {
            Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        } else {
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        }.apply {
            if (front) {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val msg = when {
            front -> "Opening front camera."
            takePhoto -> "Opening camera to take a photo. Confirm the shutter on screen."
            else -> "Opening camera."
        }
        return if (tryStart(intent)) {
            CommandExecutionResult(true, msg, "Open Camera")
        } else {
            // Fallback to basic IMAGE_CAPTURE intent
            startSafeIntent(Intent(MediaStore.ACTION_IMAGE_CAPTURE), msg)
        }
    }

    fun openGallery(): CommandExecutionResult {
        val galleryIntent = Intent.makeMainSelectorActivity(
            Intent.ACTION_MAIN,
            Intent.CATEGORY_APP_GALLERY
        )
        if (tryStart(galleryIntent)) {
            return CommandExecutionResult(true, "Opening gallery.", "Open Gallery")
        }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            type = "image/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeIntent(viewIntent, "Opening photos.")
    }

    fun openVideos(): CommandExecutionResult {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            type = "video/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeIntent(intent, "Opening videos.")
    }

    fun openMusicPlayer(): CommandExecutionResult {
        val musicIntent = Intent.makeMainSelectorActivity(
            Intent.ACTION_MAIN,
            Intent.CATEGORY_APP_MUSIC
        )
        return if (tryStart(musicIntent)) {
            CommandExecutionResult(true, "Opening music player.", "Open Music")
        } else {
            CommandExecutionResult(
                false,
                "No default music player app was found on this device.",
                "Open Music"
            )
        }
    }

    private fun startSafeIntent(intent: Intent, successMessage: String): CommandExecutionResult {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (tryStart(intent)) {
            CommandExecutionResult(true, successMessage, successMessage.removeSuffix("."))
        } else {
            CommandExecutionResult(
                false,
                "No compatible app is available on this device for that action.",
                successMessage
            )
        }
    }

    private fun tryStart(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun getAppLabel(packageName: String): String? {
        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }
}
