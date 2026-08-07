package com.harrikirik.rescheck.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.harrikirik.rescheck.dto.BaseInfoObject
import com.harrikirik.rescheck.dto.InfoItem
import com.harrikirik.rescheck.ui.theme.Accent
import com.harrikirik.rescheck.ui.theme.Accent70
import com.harrikirik.rescheck.ui.theme.ResCheckTheme
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.random.Random

private const val PIXELS_PER_ITEM = 180_000 // Density: 1 item per this many pixels
private const val ITEM_RECYCLE_PADDING = 200f // Pixels outside screen before recycling
private const val MIN_VELOCITY = 100f
private const val MAX_VELOCITY = 150f

@Immutable
data class DriftingItemState(val id: Int, val x: Float, val y: Float, val vx: Float, val vy: Float, val item: InfoItem)

@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
fun DemoModeOverlay(
    specs: List<BaseInfoObject>,
    onDismiss: () -> Unit
) {
    val infoItems = remember(specs) {
        specs.filterIsInstance<InfoItem>().filter { !it.value.isNullOrBlank() && !it.isPlaceholder }
    }

    if (infoItems.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var screenSize by remember { mutableStateOf(IntSize.Zero) }
    var nextItemIndex by remember { mutableIntStateOf(0) }
    val activeItems = remember { mutableStateListOf<DriftingItemState>() }

    BackHandler(onBack = onDismiss)

    // Animation loop
    LaunchedEffect(screenSize) {
        if (screenSize == IntSize.Zero) return@LaunchedEffect

        // Initial population
        val targetCount = (screenSize.width * screenSize.height / PIXELS_PER_ITEM).coerceIn(4, 20)
        if (activeItems.isEmpty()) {
            repeat(targetCount) {
                activeItems.add(createRandomItem(screenSize, infoItems[nextItemIndex % infoItems.size], it, true))
                nextItemIndex++
            }
        }

        val startTime = System.nanoTime()
        var lastTime = startTime

        while (isActive) {
            withFrameNanos { frameTime ->
                val dt = (frameTime - lastTime) / 1_000_000_000f
                lastTime = frameTime

                for (i in activeItems.indices) {
                    val current = activeItems[i]
                    val nextX = current.x + current.vx * dt
                    val nextY = current.y + current.vy * dt

                    // Check if off screen
                    val isOffScreen = nextX < -ITEM_RECYCLE_PADDING ||
                        nextX > screenSize.width + ITEM_RECYCLE_PADDING ||
                        nextY < -ITEM_RECYCLE_PADDING ||
                        nextY > screenSize.height + ITEM_RECYCLE_PADDING

                    if (isOffScreen) {
                        activeItems[i] = createRandomItem(screenSize, infoItems[nextItemIndex % infoItems.size], current.id, false)
                        nextItemIndex++
                    } else {
                        activeItems[i] = current.copy(x = nextX, y = nextY)
                    }
                }
            }
        }
    }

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
        activeItems.forEach { state ->
            key(state.id) {
                DriftingSpecItem(
                    state = state
                )
            }
        }
    }
}

@Suppress("LongMethod", "CyclomaticComplexMethod", "MagicNumber")
private fun createRandomItem(screenSize: IntSize, item: InfoItem, id: Int, randomStart: Boolean): DriftingItemState {
    val random = Random(System.nanoTime() + id)
    val edge = if (randomStart) -1 else random.nextInt(4) // 0: Top, 1: Bottom, 2: Left, 3: Right

    val x: Float
    val y: Float
    val vx: Float
    val vy: Float

    val speed = random.nextFloat() * (MAX_VELOCITY - MIN_VELOCITY) + MIN_VELOCITY

    if (randomStart) {
        x = random.nextFloat() * screenSize.width
        y = random.nextFloat() * screenSize.height
        vx = (random.nextFloat() - 0.5f) * speed * 2
        vy = (random.nextFloat() - 0.5f) * speed * 2
    } else {
        when (edge) {
            0 -> { // Top
                x = random.nextFloat() * screenSize.width
                y = -ITEM_RECYCLE_PADDING + 10f
                vx = (random.nextFloat() - 0.5f) * speed
                vy = speed
            }
            1 -> { // Bottom
                x = random.nextFloat() * screenSize.width
                y = screenSize.height + ITEM_RECYCLE_PADDING - 10f
                vx = (random.nextFloat() - 0.5f) * speed
                vy = -speed
            }
            2 -> { // Left
                x = -ITEM_RECYCLE_PADDING + 10f
                y = random.nextFloat() * screenSize.height
                vx = speed
                vy = (random.nextFloat() - 0.5f) * speed
            }
            else -> { // Right
                x = screenSize.width + ITEM_RECYCLE_PADDING - 10f
                y = random.nextFloat() * screenSize.height
                vx = -speed
                vy = (random.nextFloat() - 0.5f) * speed
            }
        }
    }

    return DriftingItemState(id, x, y, vx, vy, item)
}

@Composable
private fun DriftingSpecItem(
    state: DriftingItemState
) {
    val density = LocalDensity.current
    Box(
        modifier = Modifier.offset(
            x = with(density) { state.x.toDp() },
            y = with(density) { state.y.toDp() }
        )
    ) {
        SpecCard(item = state.item)
    }
}

@Suppress("MagicNumber")
@Composable
private fun SpecCard(item: InfoItem) {
    ElevatedCard(
        modifier = Modifier.widthIn(max = 240.dp)
    ) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = item.value ?: "",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                ),
                color = Accent,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.key.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall,
                color = Accent70,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Suppress("UnusedPrivateMember")
@Preview
@Composable
private fun SpecCardPreview() {
    ResCheckTheme {
        Box(modifier = Modifier.padding(20.dp)) {
            SpecCard(
                item = InfoItem("Model", "Pixel 8 Pro", null)
            )
        }
    }
}
