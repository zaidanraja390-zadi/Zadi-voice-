package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AssistantPhase
import com.example.data.VoiceSettings
import com.example.data.ZadiDestination
import com.example.ui.ZadiUiState
import com.example.ui.components.AnimatedWaveBars
import com.example.ui.components.GlassCard
import com.example.ui.components.PhaseStatusPill
import com.example.ui.components.ZadiVoiceOrb
import com.example.ui.theme.ZadiCyan
import com.example.ui.theme.ZadiDanger
import com.example.ui.theme.ZadiElectricBlue
import com.example.ui.theme.ZadiSuccess
import com.example.ui.theme.ZadiViolet
import com.example.ui.theme.ZadiWarning

@Composable
fun HomeScreen(
    uiState: ZadiUiState,
    settings: VoiceSettings,
    onMicClick: () -> Unit,
    onStopClick: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onNavigate: (ZadiDestination) -> Unit
) {
    var typedCommand by remember { mutableStateOf("") }
    val darkTheme = settings.themeMode.code == "dark"
    val previewBackdrop = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_zadi_backdrop_1798614249318)
    } else null

    val quickCommands = remember {
        listOf(
            "Open YouTube" to "YouTube",
            "YouTube खोलो" to "Hindi",
            "Scroll down" to "Scroll",
            "Increase volume" to "Volume",
            "Flashlight on" to "Torch",
            "Battery status" to "Battery",
            "Open gallery" to "Gallery",
            "Open Wi-Fi settings" to "Wi-Fi",
            "Set alarm for 7 am" to "Alarm",
            "Lock my phone" to "Lock"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (darkTheme) {
            AsyncImage(
                model = R.drawable.img_zadi_backdrop_1798614249318,
                contentDescription = null,
                placeholder = previewBackdrop,
                error = previewBackdrop,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.32f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .widthIn(max = 620.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))

            // Top Command Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ZadiCyan, ZadiViolet))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "ZADI VOICE",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${settings.language.nativeLabel} • \"${settings.wakePhrase}\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onNavigate(ZadiDestination.Permissions) },
                        modifier = Modifier.testTag("home_permissions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Open Permissions Center",
                            tint = if (uiState.isAccessibilityActive && uiState.micPermissionGranted) {
                                ZadiSuccess
                            } else {
                                ZadiWarning
                            }
                        )
                    }
                    IconButton(
                        onClick = { onNavigate(ZadiDestination.Settings) },
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Open Settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Status pills row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PhaseStatusPill(phase = uiState.phase, isOffline = !uiState.isOnline)

                if (uiState.isForegroundServiceActive) {
                    Surface(
                        shape = CircleShape,
                        color = ZadiCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ZadiCyan.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = ZadiCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Text("MIC LIVE", style = MaterialTheme.typography.labelSmall, color = ZadiCyan)
                        }
                    }
                }

                if (settings.offlineModeOnly || !uiState.isOnline) {
                    Surface(
                        shape = CircleShape,
                        color = ZadiWarning.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ZadiWarning.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = ZadiWarning,
                                modifier = Modifier.size(13.dp)
                            )
                            Text("LOCAL MODE", style = MaterialTheme.typography.labelSmall, color = ZadiWarning)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Center animated AI Orb
            ZadiVoiceOrb(
                phase = uiState.phase,
                rmsLevel = uiState.rmsLevel,
                onClick = onMicClick,
                orbSize = 230.dp
            )

            AnimatedWaveBars(
                active = uiState.phase == AssistantPhase.LISTENING || uiState.phase == AssistantPhase.SPEAKING,
                rmsLevel = uiState.rmsLevel,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .padding(top = 4.dp)
            )

            Spacer(Modifier.height(12.dp))

            // Manual Activate + Emergency Stop Controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onMicClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.phase == AssistantPhase.LISTENING) ZadiElectricBlue else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("manual_mic_button")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (uiState.phase == AssistantPhase.LISTENING) "Listening…" else "Tap to Speak",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (uiState.phase == AssistantPhase.LISTENING ||
                    uiState.phase == AssistantPhase.SPEAKING ||
                    uiState.isForegroundServiceActive
                ) {
                    Button(
                        onClick = onStopClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = ZadiDanger),
                        modifier = Modifier.testTag("stop_zadi_button")
                    ) {
                        Icon(Icons.Filled.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop Zadi")
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Live Transcript & Assistant Response Card
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.liveTranscript.isNotBlank()) {
                        Text(
                            text = "HEARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "\"${uiState.liveTranscript}\"",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        )
                    }

                    Text(
                        text = "ZADI RESPONSE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.lastResponseSuccess) ZadiCyan else ZadiWarning
                    )
                    Text(
                        text = uiState.assistantResponse,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (!uiState.lastPermissionHint.isNullOrBlank()) {
                        TextButton(
                            onClick = { onNavigate(ZadiDestination.Permissions) },
                            modifier = Modifier.testTag("fix_permission_cta")
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Enable ${uiState.lastPermissionHint} in Permissions")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Direct Command Text Input
            OutlinedTextField(
                value = typedCommand,
                onValueChange = { typedCommand = it },
                placeholder = { Text("Type command in English, Hindi, or Urdu…") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (typedCommand.isNotBlank()) {
                                onSubmitTextCommand(typedCommand)
                                typedCommand = ""
                            }
                        },
                        modifier = Modifier.testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Execute typed command",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (typedCommand.isNotBlank()) {
                            onSubmitTextCommand(typedCommand)
                            typedCommand = ""
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("command_text_input")
            )

            Spacer(Modifier.height(18.dp))

            // Quick Command Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK VOICE COMMANDS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { onNavigate(ZadiDestination.Automation) }) {
                    Text("Shortcuts")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickCommands.forEach { (command, shortLabel) ->
                    AssistChip(
                        onClick = { onSubmitTextCommand(command) },
                        label = { Text(shortLabel, maxLines = 1) },
                        leadingIcon = {
                            val icon = when (shortLabel) {
                                "Torch" -> Icons.Filled.FlashlightOn
                                "Battery" -> Icons.Filled.BatteryChargingFull
                                "Wi-Fi" -> Icons.Filled.Wifi
                                "Lock" -> Icons.Filled.Lock
                                "Scroll" -> Icons.Filled.AccessibilityNew
                                else -> Icons.Filled.Mic
                            }
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("quick_cmd_${shortLabel.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Compact System Readiness Strip
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ReadinessMetric(
                        label = "Mic",
                        ready = uiState.micPermissionGranted
                    )
                    ReadinessMetric(
                        label = "Navigation",
                        ready = uiState.isAccessibilityActive
                    )
                    ReadinessMetric(
                        label = "Speech Engine",
                        ready = uiState.speechAvailable
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Privacy-first: Audio is only processed when active. Say \"Stop Zadi\" anytime.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ReadinessMetric(label: String, ready: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (ready) ZadiSuccess else ZadiWarning)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
