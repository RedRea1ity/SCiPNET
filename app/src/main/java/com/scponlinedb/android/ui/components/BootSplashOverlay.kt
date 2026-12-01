package com.scponlinedb.android.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scponlinedb.android.BuildConfig
import kotlinx.coroutines.delay

/**
 * Fullscreen SCP / SCiPNET RAISA cold-boot sequence displayed briefly at startup.
 * Tapping anywhere skips directly into the archive workspace.
 */
@Composable
fun BootSplashOverlay(
    onFinished: () -> Unit
) {
    var startEmblem by remember { mutableStateOf(false) }
    var targetProgress by remember { mutableFloatStateOf(0f) }
    var stageIndex by remember { mutableIntStateOf(0) }

    val emblemScale by animateFloatAsState(
        targetValue = if (startEmblem) 1f else 0.72f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "emblemScale"
    )
    val emblemAlpha by animateFloatAsState(
        targetValue = if (startEmblem) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "emblemAlpha"
    )
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 980, easing = FastOutSlowInEasing),
        label = "bootProgress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringRotation"
    )
    val scanRatio by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanRatio"
    )

    LaunchedEffect(Unit) {
        startEmblem = true
        targetProgress = 1f
        stageIndex = 1
        delay(340)
        stageIndex = 2
        delay(360)
        stageIndex = 3
        delay(480)
        onFinished()
    }

    val bootLines = listOf(
        "> BOOTING SCiPNET KERNEL v${BuildConfig.VERSION_NAME}...",
        "> VERIFYING RAISA SECURITY CLEARANCE... LEVEL-4",
        "> MOUNTING WIKIDOT / CROM CONTAINMENT DATALINK...",
        "> ACCESS GRANTED · 基金会档案终端已就绪"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030409))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                onFinished()
            }
    ) {
        // Subtle CRT containment grid + vertical scan beam
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridStep = 44.dp.toPx()
            val gridColor = Color(0x10C81D25)
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += gridStep
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += gridStep
            }

            val scanY = size.height * scanRatio
            drawLine(
                color = Color(0x45D92638),
                start = Offset(0f, scanY),
                end = Offset(size.width, scanY),
                strokeWidth = 2.dp.toPx()
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .scale(emblemScale)
                    .alpha(emblemAlpha),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeOuter = Stroke(
                        width = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f),
                        cap = StrokeCap.Round
                    )
                    drawArc(
                        color = Color(0xCCD92638),
                        startAngle = ringRotation,
                        sweepAngle = 280f,
                        useCenter = false,
                        topLeft = Offset(6f, 6f),
                        size = Size(size.width - 12f, size.height - 12f),
                        style = strokeOuter
                    )
                    drawArc(
                        color = Color(0x55E8EAEE),
                        startAngle = -ringRotation * 1.4f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(18f, 18f),
                        size = Size(size.width - 36f, size.height - 36f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                ScpEmblem(size = 92.dp)
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "SCiPNET // RAISA",
                color = Color(0xFFE8EAEE),
                fontSize = 22.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "SECURE · CONTAIN · PROTECT",
                color = Color(0xFFD92638),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.4.sp
            )

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A0D16), RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFF202536), RoundedCornerShape(4.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                bootLines.take(stageIndex + 1).forEachIndexed { idx, line ->
                    val isLast = idx == bootLines.lastIndex
                    Text(
                        text = line,
                        color = if (isLast) Color(0xFF4ADE80) else Color(0xFFB4BAC8),
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color(0xFF1A2030), RoundedCornerShape(2.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(Color(0xFFD92638), RoundedCornerShape(2.dp))
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(6.dp)
                    .background(Color(0xFFD92638))
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME} · 点击任意位置跳过自检",
                color = Color(0xFF6B7285),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
