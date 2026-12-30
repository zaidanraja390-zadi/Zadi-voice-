package com.example

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.controller.PermissionController
import com.example.data.ThemeMode
import com.example.data.ZadiDestination
import com.example.ui.ZadiViewModel
import com.example.ui.components.PendingConfirmationDialog
import com.example.ui.components.PendingDisambiguationDialog
import com.example.ui.components.ZadiBottomNavBar
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ZadiVoiceTheme

class MainActivity : ComponentActivity() {

    private var onResumeCallback: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ZadiViewModel = viewModel()
            onResumeCallback = {
                viewModel.refreshPermissions()
                viewModel.refreshConnectivity()
            }
            ZadiVoiceRoot(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        onResumeCallback?.invoke()
    }
}

@Composable
private fun ZadiVoiceRoot(viewModel: ZadiViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteContacts.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> viewModel.onMicPermissionResult(granted) }
    )

    val genericPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { viewModel.refreshPermissions() }
    )

    @Suppress("DEPRECATION")
    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            viewModel.onDeviceCredentialResult(result.resultCode == Activity.RESULT_OK)
        }
    )

    LaunchedEffect(uiState.needsMicPermissionEvent) {
        if (uiState.needsMicPermissionEvent) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            viewModel.consumeMicPermissionEvent()
        }
    }

    LaunchedEffect(uiState.credentialPromptRequest) {
        val pending = uiState.credentialPromptRequest ?: return@LaunchedEffect
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        @Suppress("DEPRECATION")
        val confirmIntent = if (keyguard?.isDeviceSecure == true) {
            keyguard.createConfirmDeviceCredentialIntent("ZADI VOICE Security", pending.title)
        } else null
        if (confirmIntent != null) {
            deviceCredentialLauncher.launch(confirmIntent)
        } else {
            // Device has no PIN/biometric configured; proceed with already-confirmed action
            viewModel.onDeviceCredentialResult(true)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    ZadiVoiceTheme(darkTheme = settings.themeMode == ThemeMode.DARK) {
        if (uiState.currentDestination == ZadiDestination.Splash) {
            SplashScreen(onFinished = viewModel::onSplashFinished)
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    ZadiBottomNavBar(
                        current = uiState.currentDestination,
                        onSelect = { viewModel.navigateTo(it) }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    AnimatedContent(
                        targetState = uiState.currentDestination,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "screen_transition"
                    ) { destination ->
                        when (destination) {
                            ZadiDestination.Splash -> Unit
                            ZadiDestination.Home -> HomeScreen(
                                uiState = uiState,
                                settings = settings,
                                onMicClick = viewModel::toggleListening,
                                onStopClick = { viewModel.stopAllListening() },
                                onSubmitTextCommand = viewModel::submitTextCommand,
                                onNavigate = viewModel::navigateTo
                            )
                            ZadiDestination.History -> HistoryScreen(
                                items = history,
                                onReplayCommand = { cmd ->
                                    viewModel.navigateTo(ZadiDestination.Home)
                                    viewModel.submitTextCommand(cmd)
                                },
                                onDeleteItem = viewModel::deleteHistoryItem,
                                onClearAll = viewModel::clearHistory,
                                onBack = { viewModel.navigateTo(ZadiDestination.Home) }
                            )
                            ZadiDestination.Automation -> AutomationScreen(
                                shortcuts = shortcuts,
                                onSaveShortcut = viewModel::saveShortcut,
                                onToggleShortcut = viewModel::toggleShortcut,
                                onDeleteShortcut = viewModel::deleteShortcut,
                                onRunShortcut = { shortcut ->
                                    viewModel.navigateTo(ZadiDestination.Home)
                                    viewModel.runShortcutNow(shortcut)
                                },
                                onBack = { viewModel.navigateTo(ZadiDestination.Home) }
                            )
                            ZadiDestination.Permissions -> PermissionsScreen(
                                permissions = uiState.permissionStatuses,
                                onActionClick = { item ->
                                    val pc = viewModel.permissionController
                                    when {
                                        item.id == PermissionController.ID_ACCESSIBILITY -> pc.openAccessibilitySettings()
                                        item.id == PermissionController.ID_DEVICE_ADMIN -> pc.openDeviceAdminSettings()
                                        item.id == PermissionController.ID_BATTERY -> pc.openBatteryOptimizationSettings()
                                        item.isGranted -> pc.openAppDetailsSettings()
                                        item.id == PermissionController.ID_MIC -> genericPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        item.id == PermissionController.ID_CONTACTS -> genericPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                        item.id == PermissionController.ID_PHONE -> genericPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                                        item.id == PermissionController.ID_CAMERA -> genericPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        item.id == PermissionController.ID_SMS -> genericPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                                        item.id == PermissionController.ID_NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                                            genericPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        else -> pc.openAppDetailsSettings()
                                    }
                                },
                                onOpenAppSettings = { viewModel.permissionController.openAppDetailsSettings() },
                                onRefresh = viewModel::refreshPermissions,
                                onBack = { viewModel.navigateTo(ZadiDestination.Home) }
                            )
                            ZadiDestination.Settings -> SettingsScreen(
                                settings = settings,
                                availableVoices = uiState.availableVoices,
                                favorites = favorites,
                                onLanguageChange = viewModel::setLanguage,
                                onSpeechRateChange = viewModel::setSpeechRate,
                                onMicSensitivityChange = viewModel::setMicSensitivity,
                                onVoiceSelected = viewModel::setSelectedVoice,
                                onWakePhraseChange = viewModel::setWakePhrase,
                                onWakeWordEnabledChange = viewModel::setWakeWordEnabled,
                                onContinuousListeningChange = viewModel::setContinuousListening,
                                onSpokenResponsesChange = viewModel::setSpokenResponses,
                                onRequireConfirmationChange = viewModel::setRequireConfirmation,
                                onRequireCredentialChange = viewModel::setRequireDeviceCredential,
                                onOfflineModeChange = viewModel::setOfflineModeOnly,
                                onThemeModeChange = viewModel::setThemeMode,
                                onAssistantEnabledChange = viewModel::setAssistantEnabled,
                                onTestVoice = viewModel::testAssistantVoice,
                                onSaveFavorite = viewModel::saveFavoriteContact,
                                onDeleteFavorite = viewModel::deleteFavoriteContact,
                                onClearHistory = viewModel::clearHistory,
                                onNavigate = viewModel::navigateTo,
                                onBack = { viewModel.navigateTo(ZadiDestination.Home) }
                            )
                        }
                    }
                }
            }

            uiState.pendingConfirmation?.let { confirmation ->
                PendingConfirmationDialog(
                    confirmation = confirmation,
                    onConfirm = viewModel::confirmPendingAction,
                    onCancel = viewModel::cancelPendingAction,
                    onReadAloud = if (confirmation.readAloudText != null) {
                        { text -> viewModel.readDraftAloud(text) }
                    } else null
                )
            }

            uiState.pendingDisambiguation?.let { disambiguation ->
                PendingDisambiguationDialog(
                    disambiguation = disambiguation,
                    onSelect = viewModel::selectDisambiguationChoice,
                    onCancel = viewModel::cancelPendingAction
                )
            }
        }
    }
}
