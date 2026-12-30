package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AssistantPhase
import com.example.data.PendingConfirmation
import com.example.data.PendingDisambiguation
import com.example.data.ZadiDestination
import com.example.ui.theme.ZadiCyan
import com.example.ui.theme.ZadiDanger
import com.example.ui.theme.ZadiElectricBlue
import com.example.ui.theme.ZadiPulsePurple
import com.example.ui.theme.ZadiSuccess
import com.example.ui.theme.ZadiViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
    backgroundColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        content()
    }
}

@Composable
fun PhaseStatusPill(
    phase: AssistantPhase,
    isOffline: Boolean,
    modifier: Modifier = Modifier
) {
    val dotColor = when {
        phase == AssistantPhase.DISABLED -> ZadiDanger
        phase == AssistantPhase.LISTENING -> ZadiCyan
        phase == AssistantPhase.PROCESSING -> ZadiViolet
        phase == AssistantPhase.SPEAKING -> ZadiElectricBlue
        phase == AssistantPhase.WAITING_CONFIRMATION -> Color(0xFFF59E0B)
        else -> ZadiSuccess
    }
    val label = if (isOffline && phase == AssistantPhase.IDLE) "READY • OFFLINE" else phase.label.uppercase()

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = dotColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ZadiVoiceOrb(
    phase: AssistantPhase,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 220.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "zadi_orb")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (phase == AssistantPhase.LISTENING) 1200 else 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (phase == AssistantPhase.PROCESSING) 2200 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val activeEnergy = when (phase) {
        AssistantPhase.LISTENING -> (0.35f + rmsLevel * 0.65f).coerceIn(0.35f, 1f)
        AssistantPhase.SPEAKING -> 0.55f + 0.25f * sin(pulse * 2 * PI).toFloat()
        AssistantPhase.PROCESSING -> 0.6f
        AssistantPhase.DISABLED -> 0f
        else -> 0.16f
    }

    val coreBrush = when (phase) {
        AssistantPhase.LISTENING -> Brush.linearGradient(listOf(ZadiCyan, ZadiElectricBlue, ZadiViolet))
        AssistantPhase.SPEAKING -> Brush.linearGradient(listOf(ZadiElectricBlue, ZadiCyan, ZadiPulsePurple))
        AssistantPhase.PROCESSING -> Brush.linearGradient(listOf(ZadiViolet, ZadiPulsePurple, ZadiCyan))
        AssistantPhase.DISABLED -> Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
        else -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), ZadiElectricBlue, ZadiViolet))
    }

    Box(
        modifier = modifier
            .size(orbSize)
            .semantics {
                contentDescription = if (phase == AssistantPhase.LISTENING) {
                    "Stop listening"
                } else {
                    "Activate ZADI VOICE microphone"
                }
            }
            .testTag("mic_orb_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(orbSize)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.29f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ZadiCyan.copy(alpha = 0.26f * (0.6f + activeEnergy)),
                        ZadiViolet.copy(alpha = 0.14f * (0.6f + activeEnergy)),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.5f
                ),
                radius = size.minDimension * 0.5f,
                center = center
            )

            // Expanding concentric sound wave rings
            val waveCount = if (phase == AssistantPhase.LISTENING || phase == AssistantPhase.SPEAKING) 3 else 2
            for (i in 0 until waveCount) {
                val offsetProgress = (pulse + i.toFloat() / waveCount) % 1f
                val ringRadius = baseRadius + (size.minDimension * 0.20f) * offsetProgress * (0.7f + activeEnergy * 0.45f)
                val ringAlpha = (1f - offsetProgress) * if (phase == AssistantPhase.DISABLED) 0.08f else (0.28f + activeEnergy * 0.45f)
                drawCircle(
                    color = if (i % 2 == 0) ZadiCyan.copy(alpha = ringAlpha) else ZadiViolet.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = (2.dp.toPx()) * (1.2f - offsetProgress * 0.5f))
                )
            }

            // Rotating segmented arc halo
            if (phase != AssistantPhase.DISABLED) {
                val arcRadius = baseRadius + 14.dp.toPx()
                val arcColor = if (phase == AssistantPhase.LISTENING) ZadiCyan else ZadiElectricBlue
                for (a in 0 until 3) {
                    val startAngle = rotation + a * 120f
                    drawArc(
                        color = arcColor.copy(alpha = 0.72f),
                        startAngle = startAngle,
                        sweepAngle = 68f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Reactive radial frequency spokes while listening or speaking
            if (phase == AssistantPhase.LISTENING || phase == AssistantPhase.SPEAKING) {
                val spokes = 28
                for (s in 0 until spokes) {
                    val angleRad = (s * (360f / spokes) + rotation * 0.35f) * PI / 180.0
                    val mod = 0.45f + 0.55f * sin(s * 0.9f + pulse * 2f * PI.toFloat()).let { (it + 1f) / 2f }
                    val inner = baseRadius + 6.dp.toPx()
                    val outer = inner + (18.dp.toPx() * activeEnergy * mod)
                    val sx = center.x + (inner * cos(angleRad)).toFloat()
                    val sy = center.y + (inner * sin(angleRad)).toFloat()
                    val ex = center.x + (outer * cos(angleRad)).toFloat()
                    val ey = center.y + (outer * sin(angleRad)).toFloat()
                    drawLine(
                        color = if (s % 2 == 0) ZadiCyan.copy(alpha = 0.85f) else ZadiPulsePurple.copy(alpha = 0.75f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Tactile glowing center microphone button
        val innerSize = orbSize * 0.54f
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(CircleShape)
                .background(coreBrush)
                .border(2.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            val icon = when (phase) {
                AssistantPhase.LISTENING -> Icons.Filled.Stop
                AssistantPhase.SPEAKING -> Icons.Filled.GraphicEq
                AssistantPhase.DISABLED -> Icons.Filled.MicOff
                else -> Icons.Filled.Mic
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

@Composable
fun AnimatedWaveBars(
    active: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 18
) {
    val transition = rememberInfiniteTransition(label = "wave_bars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Canvas(modifier = modifier.height(34.dp).fillMaxWidth()) {
        val gap = 5.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3.dp.toPx())
        val totalWidth = barCount * barWidth + (barCount - 1) * gap
        val startX = (size.width - totalWidth) / 2f
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val envelope = 1f - kotlin.math.abs((i - (barCount - 1) / 2f) / ((barCount - 1) / 2f))
            val dynamicWave = ((sin(phase + i * 0.55f) + 1f) / 2f)
            val heightFactor = if (active) {
                (0.22f + (0.35f + rmsLevel * 0.65f) * dynamicWave * (0.4f + envelope * 0.6f)).coerceIn(0.14f, 1f)
            } else {
                (0.12f + 0.14f * envelope * dynamicWave).coerceIn(0.1f, 0.3f)
            }
            val barH = size.height * heightFactor
            val x = startX + i * (barWidth + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(ZadiCyan, ZadiElectricBlue, ZadiViolet)),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun ZadiBottomNavBar(
    current: ZadiDestination,
    onSelect: (ZadiDestination) -> Unit
) {
    val items = listOf(
        Triple(ZadiDestination.Home, "Assistant", Pair(Icons.Filled.Mic, Icons.Outlined.Mic)),
        Triple(ZadiDestination.History, "History", Pair(Icons.Filled.History, Icons.Outlined.History)),
        Triple(ZadiDestination.Automation, "Shortcuts", Pair(Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)),
        Triple(ZadiDestination.Permissions, "Access", Pair(Icons.Filled.Security, Icons.Outlined.Security)),
        Triple(ZadiDestination.Settings, "Settings", Pair(Icons.Filled.Settings, Icons.Outlined.Settings))
    )

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        items.forEach { (destination, label, icons) ->
            val selected = current == destination
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        imageVector = if (selected) icons.first else icons.second,
                        contentDescription = label
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_${label.lowercase()}")
            )
        }
    }
}

@Composable
fun PendingConfirmationDialog(
    confirmation: PendingConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onReadAloud: ((String) -> Unit)?
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = confirmation.title,
                style = MaterialTheme.typography.titleLarge,
                color = if (confirmation.isEmergency) ZadiDanger else MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = confirmation.detail,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (confirmation.readAloudText != null && onReadAloud != null) {
                    TextButton(
                        onClick = { onReadAloud(confirmation.readAloudText) },
                        modifier = Modifier.testTag("read_draft_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Read draft aloud")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (confirmation.isEmergency) ZadiDanger else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("confirm_action_button")
            ) {
                Text(confirmation.confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_action_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PendingDisambiguationDialog(
    disambiguation: PendingDisambiguation,
    onSelect: (Int) -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(disambiguation.title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    disambiguation.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                disambiguation.choices.forEachIndexed { index, match ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(index) }
                            .testTag("contact_choice_$index")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text(
                                text = match.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = buildString {
                                    append(match.phoneNumber)
                                    if (!match.relationTag.isNullOrBlank()) append(" • ${match.relationTag}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
        }
    )
}
