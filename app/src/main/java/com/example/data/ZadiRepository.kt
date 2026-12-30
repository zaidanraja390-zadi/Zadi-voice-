package com.example.data

import kotlinx.coroutines.flow.Flow

class ZadiRepository(
    private val database: ZadiDatabase,
    private val preferences: ZadiPreferences
) {
    private val historyDao = database.commandHistoryDao()
    private val shortcutDao = database.customShortcutDao()
    private val favoriteDao = database.favoriteContactDao()

    val settings: Flow<VoiceSettings> = preferences.settingsFlow
    val commandHistory: Flow<List<CommandHistoryEntity>> = historyDao.observeAll()
    val shortcuts: Flow<List<CustomShortcutEntity>> = shortcutDao.observeAll()
    val favoriteContacts: Flow<List<FavoriteContactEntity>> = favoriteDao.observeAll()

    suspend fun updateSettings(transform: (VoiceSettings) -> VoiceSettings) {
        preferences.update(transform)
    }

    suspend fun recordCommand(
        rawCommand: String,
        actionSummary: String,
        responseMessage: String,
        languageCode: String,
        succeeded: Boolean
    ) {
        historyDao.insert(
            CommandHistoryEntity(
                rawCommand = rawCommand,
                actionSummary = actionSummary,
                responseMessage = responseMessage,
                languageCode = languageCode,
                succeeded = succeeded
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)

    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun getEnabledShortcuts(): List<CustomShortcutEntity> = shortcutDao.getEnabledShortcuts()

    suspend fun saveShortcut(shortcut: CustomShortcutEntity) {
        if (shortcut.id == 0L) shortcutDao.insert(shortcut) else shortcutDao.update(shortcut)
    }

    suspend fun toggleShortcut(shortcut: CustomShortcutEntity, enabled: Boolean) {
        shortcutDao.update(shortcut.copy(enabled = enabled))
    }

    suspend fun deleteShortcut(shortcut: CustomShortcutEntity) {
        shortcutDao.delete(shortcut)
    }

    suspend fun getFavoriteContacts(): List<FavoriteContactEntity> = favoriteDao.getAll()

    suspend fun saveFavoriteContact(contact: FavoriteContactEntity) {
        favoriteDao.insert(contact)
    }

    suspend fun deleteFavoriteContact(contact: FavoriteContactEntity) {
        favoriteDao.delete(contact)
    }

    suspend fun ensureStarterShortcuts() {
        if (shortcutDao.count() > 0) return
        val defaults = listOf(
            CustomShortcutEntity(
                name = "Entertainment Mode",
                triggerPhrase = "open my entertainment apps",
                stepsEncoded = ShortcutStep.encodeAll(
                    listOf(
                        ShortcutStep(ShortcutActionTemplate.VOLUME_SET.key, "60"),
                        ShortcutStep(ShortcutActionTemplate.OPEN_APP.key, "YouTube")
                    )
                ),
                enabled = true,
                requireConfirmation = false
            ),
            CustomShortcutEntity(
                name = "Study Mode",
                triggerPhrase = "start my study mode",
                stepsEncoded = ShortcutStep.encodeAll(
                    listOf(
                        ShortcutStep(ShortcutActionTemplate.VOLUME_SET.key, "20"),
                        ShortcutStep(ShortcutActionTemplate.FLASHLIGHT_OFF.key, "")
                    )
                ),
                enabled = true,
                requireConfirmation = false
            ),
            CustomShortcutEntity(
                name = "Quiet YouTube",
                triggerPhrase = "open youtube and reduce volume",
                stepsEncoded = ShortcutStep.encodeAll(
                    listOf(
                        ShortcutStep(ShortcutActionTemplate.OPEN_APP.key, "YouTube"),
                        ShortcutStep(ShortcutActionTemplate.VOLUME_DOWN.key, "")
                    )
                ),
                enabled = true,
                requireConfirmation = false
            ),
            CustomShortcutEntity(
                name = "Call My Family",
                triggerPhrase = "call my family",
                stepsEncoded = ShortcutStep.encodeAll(
                    listOf(
                        ShortcutStep(ShortcutActionTemplate.CALL_ALIAS.key, "Family")
                    )
                ),
                enabled = true,
                requireConfirmation = true
            )
        )
        defaults.forEach { shortcutDao.insert(it) }
    }
}
