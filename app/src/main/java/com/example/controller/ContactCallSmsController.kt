package com.example.controller

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.data.CommandExecutionResult
import com.example.data.ContactMatch
import com.example.data.FavoriteContactEntity
import java.net.URLEncoder

class ContactCallSmsController(private val context: Context) {

    fun isEmergencyNumber(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        return digits in setOf("112", "911", "100", "101", "102", "108", "999", "15", "16", "1122")
    }

    fun findContacts(
        queryRaw: String,
        savedFavorites: List<FavoriteContactEntity>
    ): List<ContactMatch> {
        val query = queryRaw.trim().lowercase()
        if (query.isEmpty()) return emptyList()

        val matches = mutableListOf<ContactMatch>()

        // 1. Check user-configured favorite contact aliases first
        val normalizedAlias = normalizeFamilyAlias(query)
        savedFavorites.forEach { fav ->
            val favAlias = fav.alias.lowercase()
            val favName = fav.displayName.lowercase()
            if (favAlias == query || favAlias == normalizedAlias ||
                favName.contains(query) || favAlias.contains(query) ||
                (normalizedAlias != null && favAlias.contains(normalizedAlias))
            ) {
                matches.add(
                    ContactMatch(
                        displayName = fav.displayName,
                        phoneNumber = fav.phoneNumber,
                        relationTag = fav.alias
                    )
                )
            }
        }

        // 2. Query Android ContactsContract if READ_CONTACTS is granted
        val hasContactsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (hasContactsPermission) {
            val searchTokens = buildSet {
                add(query)
                if (normalizedAlias != null) add(normalizedAlias)
                when (normalizedAlias) {
                    "family" -> addAll(listOf("mom", "mother", "mummy", "dad", "father", "papa", "home", "family"))
                    "mom" -> addAll(listOf("mom", "mother", "mummy", "maa", "ammi"))
                    "dad" -> addAll(listOf("dad", "father", "papa", "abbu", "baba"))
                    "brother" -> addAll(listOf("brother", "bhai", "bro"))
                    "sister" -> addAll(listOf("sister", "didi", "behen", "sis"))
                }
            }

            try {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null,
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext() && matches.size < 8) {
                        val name = cursor.getString(nameIdx)?.trim().orEmpty()
                        val number = cursor.getString(numIdx)?.trim().orEmpty()
                        val nameLower = name.lowercase()
                        if (name.isNotEmpty() && number.isNotEmpty() &&
                            searchTokens.any { token -> nameLower.contains(token) }
                        ) {
                            val normalizedPhone = number.filter { it.isDigit() || it == '+' }
                            if (matches.none { it.phoneNumber.filter { c -> c.isDigit() } == normalizedPhone.filter { c -> c.isDigit() } }) {
                                matches.add(ContactMatch(name, number))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Gracefully ignore restricted cursor access
            }
        }

        return matches
    }

    fun placeCall(phoneNumber: String, displayName: String?, isEmergency: Boolean): CommandExecutionResult {
        val cleanNum = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleanNum.isEmpty()) {
            return CommandExecutionResult(false, "That phone number is invalid.", "Call failed")
        }

        // Emergency calls ALWAYS use the system dialer interface rather than silently calling.
        if (isEmergency || isEmergencyNumber(cleanNum)) {
            return openDialer(cleanNum, "Opening emergency dialer with $cleanNum. Press call on screen to confirm.")
        }

        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCallPerm) {
            return try {
                val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleanNum")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(callIntent)
                val label = displayName ?: cleanNum
                CommandExecutionResult(true, "Calling $label.", "Call $label")
            } catch (_: Exception) {
                openDialer(cleanNum, "Opening dialer for ${displayName ?: cleanNum}.")
            }
        }

        return openDialer(
            cleanNum,
            "Phone call permission isn't granted, so I opened the dialer with ${displayName ?: cleanNum}."
        )
    }

    fun openDialer(phoneNumber: String, customMessage: String? = null): CommandExecutionResult {
        val cleanNum = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNum")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            CommandExecutionResult(
                true,
                customMessage ?: "Opening dialer with $cleanNum.",
                "Dial $cleanNum"
            )
        } catch (_: Exception) {
            CommandExecutionResult(false, "No dialer app is available on this device.", "Dial $cleanNum")
        }
    }

    fun openWhatsAppChat(contactOrPhone: String, message: String = ""): CommandExecutionResult {
        val digits = contactOrPhone.filter { it.isDigit() }
        val isPhone = digits.length >= 8
        return try {
            val intent = if (isPhone) {
                val encodedMsg = if (message.isNotBlank()) "?text=${URLEncoder.encode(message, "UTF-8")}" else ""
                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits$encodedMsg")).apply {
                    setPackage("com.whatsapp")
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage("com.whatsapp")
                    putExtra(Intent.EXTRA_TEXT, message.ifBlank { "Hi $contactOrPhone" })
                }
            }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

            context.startActivity(intent)
            val label = if (isPhone) digits else contactOrPhone
            CommandExecutionResult(true, "Opening WhatsApp for $label.", "WhatsApp $label")
        } catch (_: Exception) {
            CommandExecutionResult(false, "WhatsApp doesn't appear to be installed on this device.", "WhatsApp")
        }
    }

    fun composeSmsIntent(phoneNumber: String, messageBody: String): CommandExecutionResult {
        return try {
            val uri = Uri.parse("smsto:${phoneNumber.filter { it.isDigit() || it == '+' }}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", messageBody)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            CommandExecutionResult(
                true,
                "SMS draft opened for confirmation.",
                "Compose SMS"
            )
        } catch (_: Exception) {
            CommandExecutionResult(false, "No messaging app is available on this device.", "Compose SMS")
        }
    }

    @Suppress("DEPRECATION")
    fun sendConfirmedSms(phoneNumber: String, messageBody: String): CommandExecutionResult {
        val hasSmsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSmsPerm) {
            return composeSmsIntent(phoneNumber, messageBody)
        }
        return try {
            val smsManager = context.getSystemService(SmsManager::class.java)
                ?: SmsManager.getDefault()
            smsManager.sendTextMessage(phoneNumber, null, messageBody, null, null)
            CommandExecutionResult(true, "Message sent.", "SMS sent")
        } catch (_: Exception) {
            composeSmsIntent(phoneNumber, messageBody)
        }
    }

    private fun normalizeFamilyAlias(raw: String): String? {
        val cleaned = raw.lowercase()
            .replace("my ", "")
            .replace("meri ", "")
            .replace("mere ", "")
            .replace("मेरी ", "")
            .replace("मेरे ", "")
            .trim()
        return when (cleaned) {
            "mom", "mother", "mummy", "maa", "ammi", "मम्मी", "माँ", "امی" -> "mom"
            "dad", "father", "papa", "abbu", "baba", "पापा", "पिता", "ابو" -> "dad"
            "family", "parivar", "ghar", "फैमिली", "परिवार", "گھر", "فیملی" -> "family"
            "brother", "bhai", "bro", "भाई", "بھائی" -> "brother"
            "sister", "didi", "behen", "sis", "बहन", "بہن" -> "sister"
            "friend", "dost", "दोस्त", "دوست" -> "friend"
            else -> null
        }
    }
}
