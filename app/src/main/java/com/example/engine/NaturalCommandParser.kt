package com.example.engine

import com.example.data.CustomShortcutEntity
import com.example.data.ZadiAction

/**
 * Intelligent multilingual natural-language command parser supporting:
 * - English
 * - Hindi (Devanagari script) & Hinglish
 * - Urdu (Arabic script) & Roman Urdu
 * - Multi-step chained commands ("Open YouTube and scroll down" / "YouTube खोलो और नीचे स्क्रॉल करो")
 * - User custom shortcuts
 */
class NaturalCommandParser {

    fun parse(
        rawInput: String,
        wakePhrase: String = "Hey Zadi",
        customShortcuts: List<CustomShortcutEntity> = emptyList()
    ): List<ZadiAction> {
        val original = rawInput.trim()
        if (original.isEmpty()) return listOf(ZadiAction.Unknown)

        var working = original
            .replace("।", ".")
            .replace("؟", "?")
            .trim()
        val lower = working.lowercase()

        // 1. Emergency stop command ALWAYS wins
        if (isEmergencyStop(lower)) {
            return listOf(ZadiAction.EmergencyStop)
        }

        // 2. Wake phrase handling (standalone or prefix)
        val cleanWake = wakePhrase.trim().lowercase()
        if (cleanWake.isNotEmpty()) {
            val stripped = stripWakePrefix(working, cleanWake)
            if (stripped != null) {
                if (stripped.isBlank()) {
                    return listOf(ZadiAction.WakeAcknowledge)
                }
                working = stripped.trim()
            }
        }

        // 3. Check enabled custom shortcuts by exact or contained trigger phrase
        val workingLower = working.lowercase()
        val shortcutMatch = customShortcuts.firstOrNull { shortcut ->
            val trigger = shortcut.triggerPhrase.trim().lowercase()
            shortcut.enabled && trigger.isNotEmpty() &&
                (workingLower == trigger || workingLower.contains(trigger))
        }
        if (shortcutMatch != null) {
            return listOf(ZadiAction.RunShortcut(shortcutMatch.id, shortcutMatch.name))
        }

        // 4. Split multi-step commands joined by English/Hindi/Urdu conjunctions
        val segments = splitMultiStep(working)
        val actions = segments.map { parseSingle(it) }.filter { it !is ZadiAction.Unknown }
        return if (actions.isNotEmpty()) actions else listOf(ZadiAction.Unknown)
    }

    private fun isEmergencyStop(lower: String): Boolean {
        return lower in listOf(
            "stop zadi", "zadi stop", "stop listening", "turn off mic",
            "stop assistant", "ज़ादी रुको", "रुको ज़ादी", "सुनना बंद करो", "بند کرو", "رک جاؤ"
        ) || lower.contains("stop zadi") || lower.contains("zadi stop")
    }

    private fun stripWakePrefix(text: String, wakeLower: String): String? {
        val lower = text.lowercase()
        val variants = listOf(wakeLower, "hey zadi", "hi zadi", "ok zadi", "hello zadi", "हे ज़ादी", "ہی زادی")
        for (v in variants.distinct()) {
            if (lower == v) return ""
            if (lower.startsWith("$v ") || lower.startsWith("$v,")) {
                return text.substring(v.length).trimStart(',', ' ', '.', '!')
            }
        }
        return null
    }

    private fun splitMultiStep(text: String): List<String> {
        val splitter = Regex(
            """\s+(?:and\s+then|then|and|aur|और|phir|फिर|پھر|اور)\s+""",
            RegexOption.IGNORE_CASE
        )
        return text.split(splitter).map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun parseSingle(segmentRaw: String): ZadiAction {
        val segment = segmentRaw.trim().trimEnd('.', '!', '?')
        val lower = segment.lowercase()

        // ---- Navigation & Accessibility ----
        if (matchesAny(lower, "stop scrolling", "स्क्रॉल रोको", "रुक जाओ", "اسکرول روکو")) {
            return ZadiAction.StopScrolling
        }
        if (matchesAny(lower, "scroll up", "upar scroll", "scroll uper", "ऊपर स्क्रॉल", "ऊपर जाओ", "اوپر اسکرول", "اوپر جاؤ")) {
            return ZadiAction.ScrollUp
        }
        if (matchesAny(lower, "scroll down", "neeche scroll", "niche scroll", "नीचे स्क्रॉल", "नीचे जाओ", "نیچے اسکرول", "نیچے جاؤ")) {
            return ZadiAction.ScrollDown
        }
        if (matchesAny(lower, "scroll left", "left scroll", "बाएं स्क्रॉल", "بائیں اسکرول")) {
            return ZadiAction.ScrollLeft
        }
        if (matchesAny(lower, "scroll right", "right scroll", "दाएं स्क्रॉल", "دائیں اسکرول")) {
            return ZadiAction.ScrollRight
        }
        if (matchesAny(lower, "swipe up", "ऊपर स्वाइप", "اوپر سوائپ")) {
            return ZadiAction.SwipeUp
        }
        if (matchesAny(lower, "swipe down", "नीचे स्वाइप", "نیچے سوائپ")) {
            return ZadiAction.SwipeDown
        }
        if (matchesAny(lower, "go back", "back", "navigate back", "peeche jao", "piche jao", "पीछे जाओ", "वापस जाओ", "پیچھے جاؤ", "واپس جاؤ")) {
            return ZadiAction.GoBack
        }
        if (matchesAny(lower, "go home", "open home", "home screen", "होम स्क्रीन", "होम जाओ", "ہوم اسکرین")) {
            return ZadiAction.OpenHome
        }
        if (matchesAny(lower, "recent apps", "open recents", "open recent", "recent applications", "रीसेंट ऐप्स", "حالیہ ایپس")) {
            return ZadiAction.OpenRecents
        }
        if (matchesAny(lower, "read screen", "read the screen", "what is on screen", "what's on screen", "स्क्रीन पढ़ो", "اسکرین پڑھو")) {
            return ZadiAction.ReadScreen
        }

        // Tap / Select visible text
        extractAfterPrefix(lower, segment, listOf("tap on ", "tap ", "click on ", "click ", "press ")).let {
            if (it != null) return ZadiAction.TapText(it)
        }
        extractAfterPrefix(lower, segment, listOf("select text ", "select ")).let {
            if (it != null) return ZadiAction.SelectText(it)
        }

        // ---- Lock & Power ----
        if (matchesAny(lower, "lock phone", "lock my phone", "lock screen", "phone lock", "फोन लॉक", "फ़ोन लॉक", "स्क्रीन लॉक", "فون لاک", "اسکرین لاک")) {
            return ZadiAction.LockPhone
        }
        if (matchesAny(lower, "power menu", "shutdown", "shut down", "restart phone", "reboot phone", "पावर मेनू", "बंद करो", "پاور مینو")) {
            return ZadiAction.OpenPowerMenu
        }
        if (matchesAny(lower, "battery settings", "open battery", "बैटरी सेटिंग")) {
            return ZadiAction.OpenBatterySettings
        }
        if (matchesAny(lower, "battery", "battery level", "battery percentage", "बैटरी कितनी", "بیتری", "بیٹری")) {
            return ZadiAction.ShowBatteryStatus
        }

        // ---- Flashlight ----
        if (containsAllOrAny(lower, listOf("flashlight off", "torch off", "turn off flashlight", "turn off torch", "टॉर्च बंद", "टॉर्च ऑफ", "ٹارچ بند"))) {
            return ZadiAction.SetFlashlight(false)
        }
        if (containsAllOrAny(lower, listOf("flashlight on", "torch on", "turn on flashlight", "turn on torch", "टॉर्च ऑन", "टॉर्च चालू", "लाइट ऑन", "ٹارچ آن"))) {
            return ZadiAction.SetFlashlight(true)
        }
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("टॉर्च") || lower.contains("ٹارچ")) {
            return ZadiAction.SetFlashlight(null)
        }

        // ---- Volume & Media ----
        val volumePercentMatch = Regex("""(?:volume|आवाज़|आवाज|वॉल्यूम).{0,16}?(\d{1,3})\s*%?""").find(lower)
            ?: Regex("""set\s+(?:media\s+)?volume\s+to\s+(\d{1,3})""").find(lower)
        if (volumePercentMatch != null && (lower.contains("set") || lower.contains("to") || lower.contains("%") || lower.contains("karo") || lower.contains("करो"))) {
            val pct = volumePercentMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 100)
            if (pct != null) return ZadiAction.SetVolumePercent(pct)
        }
        if (matchesAny(lower, "mute", "silent media", "volume mute", "म्यूट", "आवाज़ बंद", "میوٹ")) {
            return ZadiAction.VolumeMute
        }
        if (matchesAny(lower, "increase volume", "volume up", "louder", "raise volume", "awaz badhao", "volume badhao", "वॉल्यूम बढ़ाओ", "आवाज़ बढ़ाओ", "آواز بڑھاؤ")) {
            return ZadiAction.VolumeUp
        }
        if (matchesAny(lower, "decrease volume", "reduce volume", "volume down", "lower volume", "quieter", "awaz kam", "volume kam", "वॉल्यूम कम", "आवाज़ कम", "آواز کم")) {
            return ZadiAction.VolumeDown
        }
        if (matchesAny(lower, "next track", "next song", "skip song", "अगला गाना", "اگلا گانا")) {
            return ZadiAction.MediaNext
        }
        if (matchesAny(lower, "previous track", "previous song", "last song", "पिछला गाना", "پچھلا گانا")) {
            return ZadiAction.MediaPrevious
        }
        if (matchesAny(lower, "pause music", "pause video", "pause media", "pause", "पॉज़", "रोको")) {
            return ZadiAction.MediaPause
        }
        if (matchesAny(lower, "resume music", "resume video", "play music", "resume", "प्ले करो", "चलाओ")) {
            return ZadiAction.MediaPlay
        }
        if (matchesAny(lower, "open music", "music player", "म्यूजिक खोलो", "میوزک کھولو")) {
            return ZadiAction.OpenMusicPlayer
        }

        // ---- Settings ----
        if (matchesAny(lower, "wifi", "wi-fi", "वाईफाई", "وائی فائی")) return ZadiAction.OpenWifiSettings
        if (matchesAny(lower, "bluetooth", "ब्लूटूथ", "بلوٹوتھ")) return ZadiAction.OpenBluetoothSettings
        if (matchesAny(lower, "mobile network", "mobile data", "cellular", "मोबाइल डेटा", "موبائل ڈیٹا")) return ZadiAction.OpenMobileNetworkSettings
        if (matchesAny(lower, "airplane mode", "flight mode", "एयरप्लेन मोड", "فلائٹ موڈ")) return ZadiAction.OpenAirplaneSettings
        if (matchesAny(lower, "hotspot", "tethering", "हॉटस्पॉट", "ہاٹ اسپاٹ")) return ZadiAction.OpenHotspotSettings
        if (matchesAny(lower, "location settings", "gps settings", "open location", "लोकेशन सेटिंग", "لوکیشن")) return ZadiAction.OpenLocationSettings
        if (matchesAny(lower, "notification settings", "notifications", "नोटिफिकेशन सेटिंग")) return ZadiAction.OpenNotificationSettings
        if (lower.contains("brightness")) {
            return when {
                lower.contains("increase") || lower.contains("up") || lower.contains("raise") || lower.contains("badhao") -> ZadiAction.BrightnessUp
                lower.contains("decrease") || lower.contains("down") || lower.contains("lower") || lower.contains("kam") -> ZadiAction.BrightnessDown
                else -> ZadiAction.OpenBrightnessSettings
            }
        }

        // ---- Camera & Gallery ----
        if (matchesAny(lower, "front camera", "selfie camera", "open selfie", "सेल्फी कैमरा")) {
            return ZadiAction.OpenCamera(frontCamera = true, takePhoto = false)
        }
        if (matchesAny(lower, "take a photo", "take photo", "take a picture", "click photo", "फोटो खींचो", "تصویر لو")) {
            return ZadiAction.OpenCamera(frontCamera = false, takePhoto = true)
        }
        if (matchesAny(lower, "open camera", "launch camera", "camera", "कैमरा खोलो", "کیمرہ کھولو")) {
            return ZadiAction.OpenCamera(frontCamera = false, takePhoto = false)
        }
        if (matchesAny(lower, "open videos", "my videos", "वीडियो खोलो", "ویڈیوز کھولو")) return ZadiAction.OpenVideos
        if (matchesAny(lower, "open photos", "my photos", "pictures", "फोटो खोलो", "تصاویر کھولو")) return ZadiAction.OpenPhotos
        if (matchesAny(lower, "open gallery", "my gallery", "gallery", "गैलरी खोलो", "گیلری کھولو")) return ZadiAction.OpenGallery

        // ---- Alarms & Timers ----
        parseAlarm(lower)?.let { return it }
        if (matchesAny(lower, "cancel alarm", "delete alarm", "show alarms", "my alarms", "अलार्म बंद", "अलार्म दिखाओ")) {
            return ZadiAction.CancelOrShowAlarms
        }
        parseTimer(lower)?.let { return it }
        if (matchesAny(lower, "stopwatch", "स्टॉपवॉच", "اسٹاپ واچ")) return ZadiAction.OpenStopwatch
        if (matchesAny(lower, "open clock", "clock", "घड़ी खोलो")) return ZadiAction.OpenClock

        // ---- YouTube Search ----
        Regex("""(?:search\s+youtube\s+for|youtube\s+search|play\s+on\s+youtube|find\s+on\s+youtube)\s+(.+)""", RegexOption.IGNORE_CASE)
            .find(segment)?.let {
                return ZadiAction.YouTubeSearch(it.groupValues[1].trim())
            }
        Regex("""(?:यूट्यूब\s+पर|youtube\s+par|youtube\s+pe)\s+(.+?)(?:\s+(?:सर्च|search|खोजो|चलाओ))?$""", RegexOption.IGNORE_CASE)
            .find(segment)?.let {
                return ZadiAction.YouTubeSearch(it.groupValues[1].trim())
            }

        // ---- WhatsApp ----
        Regex("""(?:whatsapp|व्हाट्सएप|واٹس ایپ)\s+(?:message\s+to|chat\s+with|msg|to|on)?\s*(.+)""", RegexOption.IGNORE_CASE)
            .find(segment)?.let {
                val target = it.groupValues[1].trim()
                if (target.isNotEmpty() && !lower.startsWith("open whatsapp") && !lower.endsWith("खोलो")) {
                    val msgSplit = target.split(Regex("""\s+(?:saying|message|that)\s+""", RegexOption.IGNORE_CASE), limit = 2)
                    return ZadiAction.OpenWhatsAppChat(
                        contactOrPhone = msgSplit[0].trim(),
                        message = msgSplit.getOrNull(1)?.trim().orEmpty()
                    )
                }
            }

        // ---- SMS Compose ----
        Regex("""(?:send\s+(?:an?\s+)?sms|send\s+(?:a\s+)?message|text|compose\s+sms)\s+(?:to\s+)?(.+?)\s+(?:saying|that|message)\s+(.+)""", RegexOption.IGNORE_CASE)
            .find(segment)?.let {
                return ZadiAction.ComposeSms(
                    recipientQuery = it.groupValues[1].trim(),
                    messageBody = it.groupValues[2].trim(),
                    sendDirectly = true
                )
            }

        // ---- Phone Calls (English, Hindi, Hinglish, Urdu) ----
        parseCall(segment, lower)?.let { return it }

        // ---- Open App (English, Hindi, Hinglish, Urdu) ----
        parseOpenApp(segment, lower)?.let { return it }

        return ZadiAction.Unknown
    }

    private fun parseCall(segment: String, lower: String): ZadiAction? {
        if (lower.contains("emergency") || lower.contains("ambulance") || lower.contains("police") || lower.contains("fire brigade")) {
            val number = when {
                lower.contains("police") -> "100"
                lower.contains("ambulance") -> "108"
                lower.contains("fire") -> "101"
                else -> "112"
            }
            return ZadiAction.DialNumber(number, isEmergency = true)
        }

        // Hindi/Hinglish: "मम्मी को कॉल करो", "पापा को फोन लगाओ", "family ko call karo"
        Regex("""(.+?)\s+(?:को|ko|کو)\s+(?:कॉल|call|फोन|फ़ोन|کال)\s*(?:करो|लगाओ|karo|lagao|کرو)?""", RegexOption.IGNORE_CASE)
            .find(segment)?.let {
                val target = it.groupValues[1]
                    .replace(Regex("""^(call|please|मेरी|मेरे|meri|mere|my)\s+""", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (target.isNotEmpty()) {
                    return resolveCallOrDial(target)
                }
            }

        // English: "call mom", "call my family", "dial 12345"
        extractAfterPrefix(lower, segment, listOf("call ", "dial ", "phone ", "ring ")).let { rawTarget ->
            if (rawTarget != null) {
                val cleaned = rawTarget.replace(Regex("""^(my|the)\s+""", RegexOption.IGNORE_CASE), "").trim()
                if (cleaned.isNotEmpty()) return resolveCallOrDial(cleaned)
            }
        }

        return null
    }

    private fun resolveCallOrDial(target: String): ZadiAction {
        val digits = target.filter { it.isDigit() || it == '+' }
        val isNumeric = digits.length >= 3 && digits.length == target.replace(" ", "").replace("-", "").length
        return if (isNumeric) {
            val emergency = digits in setOf("112", "911", "100", "101", "102", "108", "999")
            ZadiAction.DialNumber(digits, isEmergency = emergency)
        } else {
            ZadiAction.CallContact(query = target)
        }
    }

    private fun parseOpenApp(segment: String, lower: String): ZadiAction? {
        // Hindi/Hinglish/Urdu suffix form: "YouTube खोलो", "गैलरी खोलो", "Chrome kholo", "YouTube کھولو"
        Regex("""^(.+?)\s+(?:खोलो|ओपन\s*करो|चलाओ|kholo|open\s*karo|کھولو)$""", RegexOption.IGNORE_CASE)
            .find(segment)?.let {
                val appName = it.groupValues[1].trim()
                if (appName.isNotEmpty()) return ZadiAction.OpenApp(appName)
            }

        // English prefix form: "open youtube", "launch chrome", "switch to instagram"
        extractAfterPrefix(lower, segment, listOf("open ", "launch ", "switch to ", "start ", "go to ")).let { app ->
            if (app != null) {
                val cleaned = app.replace(Regex("""^(the|app|application|my)\s+""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""\s+app$""", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (cleaned.isNotEmpty()) return ZadiAction.OpenApp(cleaned)
            }
        }

        return null
    }

    private fun parseAlarm(lower: String): ZadiAction? {
        if (!lower.contains("alarm") && !lower.contains("अलार्म") && !lower.contains("الارم")) return null
        if (lower.contains("cancel") || lower.contains("delete") || lower.contains("show") || lower.contains("बंद") || lower.contains("दिखाओ")) {
            return null
        }
        val match = Regex("""(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?""").find(lower)
        if (match != null) {
            var hour = match.groupValues[1].toIntOrNull() ?: return ZadiAction.SetAlarm(7, 0)
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            val ampm = match.groupValues[3].replace(".", "").lowercase()
            if (ampm == "pm" && hour in 1..11) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            return ZadiAction.SetAlarm(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        }
        return ZadiAction.SetAlarm(7, 0)
    }

    private fun parseTimer(lower: String): ZadiAction? {
        if (!lower.contains("timer") && !lower.contains("टाइमर") && !lower.contains("ٹائمر")) return null
        val match = Regex("""(\d+)\s*(hour|hours|hr|minute|minutes|min|second|seconds|sec)""").find(lower)
        if (match != null) {
            val value = match.groupValues[1].toIntOrNull() ?: 60
            val unit = match.groupValues[2]
            val seconds = when {
                unit.startsWith("h") -> value * 3600
                unit.startsWith("m") -> value * 60
                else -> value
            }
            return ZadiAction.SetTimer(seconds)
        }
        return ZadiAction.SetTimer(300)
    }

    private fun extractAfterPrefix(lower: String, original: String, prefixes: List<String>): String? {
        for (prefix in prefixes) {
            if (lower.startsWith(prefix)) {
                return original.substring(prefix.length).trim().takeIf { it.isNotEmpty() }
            }
        }
        return null
    }

    private fun matchesAny(lower: String, vararg phrases: String): Boolean =
        phrases.any { lower == it || lower.contains(it) }

    private fun containsAllOrAny(lower: String, phrases: List<String>): Boolean =
        phrases.any { lower.contains(it) }
}
