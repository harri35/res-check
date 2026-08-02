package com.harrikirik.rescheck.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.harrikirik.rescheck.dto.BaseInfoObject
import com.harrikirik.rescheck.dto.InfoItem
import kotlin.random.Random

@Composable
fun DemoModeOverlay(
    specs: List<BaseInfoObject>,
    onDismiss: () -> Unit
) {
    // Collect all printable spec strings
    val printableSpecs = remember(specs) {
        specs.filterIsInstance<InfoItem>()
            .mapNotNull { it.toPrintableString() }
            .filter { it.isNotBlank() }
    }

    if (printableSpecs.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var screenSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { screenSize = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                        onDismiss()
                    }
                }
            }
            .onKeyEvent {
                onDismiss()
                true
            }
    ) {
        if (screenSize != IntSize.Zero) {
            // Show a few drifting items
            val itemCount = 8
            repeat(itemCount) { index ->
                DriftingSpecItem(
                    text = printableSpecs[Random.nextInt(printableSpecs.size)],
                    containerSize = screenSize,
                    seed = index
                )
            }
        }
    }
}

@Composable
private fun DriftingSpecItem(
    text: String,
    containerSize: IntSize,
    seed: Int
) {
    val random = remember(seed) { Random(seed + System.currentTimeMillis().toInt()) }

    // Random start position
    val startX = remember { random.nextFloat() * containerSize.width }
    val startY = remember { random.nextFloat() * containerSize.height }

    // Random velocities
    val velocityX = remember { (random.nextFloat() - 0.5f) * 200f } // pixels per second
    val velocityY = remember { (random.nextFloat() - 0.5f) * 200f }

    val infiniteTransition = rememberInfiniteTransition(label = "drifting_spec")

    // Duration for a "cycle" - we'll use a large number to simulate continuous movement
    val duration = 60000 // 60 seconds

    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "progress"
    )

    // Calculate position with bounce logic
    var x = startX + velocityX * (progress * duration / 1000f)
    var y = startY + velocityY * (progress * duration / 1000f)

    // Simple bounce-like wrap for now to keep it moving
    val width = containerSize.width.toFloat()
    val height = containerSize.height.toFloat()

    x = (x % width + width) % width
    y = (y % height + height) % height

    Text(
        text = text,
        color = Color.White.copy(alpha = 0.7f),
        fontSize = 14.sp,
        modifier = Modifier.offset(
            x = with(LocalDensity.current) { x.toDp() },
            y = with(LocalDensity.current) { y.toDp() }
        )
    )
}
