package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.AnimatedWaveBars
import com.example.ui.theme.ZadiCyan
import com.example.ui.theme.ZadiElectricBlue
import com.example.ui.theme.ZadiViolet
import com.example.ui.theme.ZadiVoidBlack
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.65f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        logoScale.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
        delay(1150L)
        onFinished()
    }

    val ringTransition = rememberInfiniteTransition(label = "splash_ring")
    val pulse by ringTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_pulse"
    )

    val previewBackdrop = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_zadi_backdrop_1798614249318)
    } else null
    val previewLogo = if (LocalInspectionMode.current) {
        painterResource(R.drawable.ic_zadi_voice_fg_1798614248955)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZadiVoidBlack)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = R.drawable.img_zadi_backdrop_1798614249318,
            contentDescription = null,
            placeholder = previewBackdrop,
            error = previewBackdrop,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.65f)
        )

        // Concentric glowing splash wave rings
        Canvas(modifier = Modifier.size(320.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            for (i in 0 until 3) {
                val p = (pulse + i / 3f) % 1f
                val r = 68.dp.toPx() + 92.dp.toPx() * p
                val alpha = (1f - p) * 0.55f
                drawCircle(
                    color = when (i) {
                        0 -> ZadiCyan.copy(alpha = alpha)
                        1 -> ZadiElectricBlue.copy(alpha = alpha)
                        else -> ZadiViolet.copy(alpha = alpha)
                    },
                    radius = r,
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(contentAlpha.value)
                .scale(logoScale.value)
                .padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(ZadiCyan.copy(alpha = 0.28f), ZadiViolet.copy(alpha = 0.14f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = R.drawable.ic_zadi_voice_fg_1798614248955,
                    contentDescription = "ZADI VOICE emblem",
                    placeholder = previewLogo,
                    error = previewLogo,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                )
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = "ZADI VOICE",
                style = MaterialTheme.typography.displayLarge.copy(
                    brush = Brush.linearGradient(listOf(ZadiCyan, ZadiElectricBlue, ZadiViolet)),
                    letterSpacing = 2.4.sp
                ),
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Personal AI Voice Controller",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFB4C6E7)
            )

            Spacer(Modifier.height(28.dp))

            AnimatedWaveBars(
                active = true,
                rmsLevel = 0.6f,
                modifier = Modifier.fillMaxWidth(0.68f),
                barCount = 16
            )
        }

        // Developer brand watermark at bottom
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 28.dp)
                .alpha(contentAlpha.value)
        ) {
            Text(
                text = "POWERED BY",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF64748B),
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "ZADI HUB",
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 3.sp),
                color = ZadiCyan
            )
        }
    }
}
