@file:Suppress("MagicNumber")

package com.harrikirik.rescheck.ui.tools

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.UniformityPattern
import com.harrikirik.rescheck.ui.icons.ResCheckIcons
import kotlinx.coroutines.delay

private const val HUD_AUTO_HIDE_DELAY_MS = 4_000L
private const val GRADIENT_BAND_COUNT = 4
private val UNIFORMITY_HUD_BG = Color(0xCC11161E)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UniformityTestScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isTvMode: Boolean = false,
) {
    var patternOrdinal by rememberSaveable { mutableIntStateOf(0) }
    var showOverlay by remember { mutableStateOf(true) }
    val pattern = UniformityPattern.entries[patternOrdinal]
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        delay(HUD_AUTO_HIDE_DELAY_MS)
        showOverlay = false
    }

    val advance: () -> Unit = {
        patternOrdinal = pattern.next().ordinal
        showOverlay = false
    }
    val retreat: () -> Unit = {
        patternOrdinal = pattern.previous().ordinal
        showOverlay = false
    }
    val toggleOverlay: () -> Unit = { showOverlay = !showOverlay }

    val inputModifier = if (isTvMode) {
        Modifier
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event -> handleUniformityKey(event, advance, retreat, toggleOverlay) }
    } else {
        Modifier
            .focusRequester(focusRequester)
            .onKeyEvent { event -> handleUniformityKey(event, advance, retreat, toggleOverlay) }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = advance,
                onLongClick = toggleOverlay,
            )
    }

    Box(modifier = modifier.fillMaxSize().then(inputModifier)) {
        UniformityPatternSurface(pattern = pattern)
        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 24.dp, start = 16.dp, end = 16.dp),
        ) {
            UniformityHudPill(pattern = pattern, isTvMode = isTvMode, onClose = onClose)
        }
    }
}

private fun handleUniformityKey(
    event: androidx.compose.ui.input.key.KeyEvent,
    onAdvance: () -> Unit,
    onRetreat: () -> Unit,
    onToggleOverlay: () -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount > 0) return false
    return when (event.key) {
        Key.DirectionRight, Key.DirectionCenter, Key.Enter, Key.Spacebar -> {
            onAdvance()
            true
        }
        Key.DirectionLeft -> {
            onRetreat()
            true
        }
        Key.DirectionUp, Key.DirectionDown, Key.Menu, Key.Info -> {
            onToggleOverlay()
            true
        }
        else -> {
            false
        }
    }
}

@Composable
private fun UniformityPatternSurface(pattern: UniformityPattern) {
    if (pattern.isGradient) {
        ColorGradientBandingCanvas(modifier = Modifier.fillMaxSize())
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(pattern.argb)),
        )
    }
}

@Composable
private fun ColorGradientBandingCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val bandHeight = size.height / GRADIENT_BAND_COUNT
        val bands = listOf(Color.White, Color.Red, Color.Green, Color.Blue)
        bands.forEachIndexed { index, endColor ->
            val top = index * bandHeight
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Black, endColor)),
                topLeft = Offset(0f, top),
                size = Size(size.width, bandHeight + 1f),
            )
        }
    }
}

@Composable
private fun UniformityHudPill(
    pattern: UniformityPattern,
    isTvMode: Boolean,
    onClose: () -> Unit,
) {
    val label = stringResource(pattern.labelRes)
    val header = stringResource(
        R.string.tool_uniformity_slide_header,
        label,
        pattern.ordinal + 1,
        UniformityPattern.entries.size,
    )
    Surface(
        color = UNIFORMITY_HUD_BG,
        contentColor = Color.White,
        shape = RoundedCornerShape(16.dp),
    ) {
        val endPadding = if (isTvMode) 16.dp else 6.dp
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = endPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = header,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                Text(
                    text = stringResource(if (isTvMode) R.string.tool_uniformity_tv_hint else R.string.tool_uniformity_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCFD8DC),
                )
            }
            if (!isTvMode) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = ResCheckIcons.Close,
                        contentDescription = stringResource(R.string.cd_close_tool),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}
