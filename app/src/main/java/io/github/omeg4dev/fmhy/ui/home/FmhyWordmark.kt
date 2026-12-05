package io.github.omeg4dev.fmhy.ui.home

import androidx.compose.animation.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable as FloatAnimatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.browser.animationsOn
import io.github.omeg4dev.fmhy.theme.LocalIsDarkTheme
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** "FMHY" spelled out: each initial grows the rest of its word. */
private val WORDS = listOf("F" to "ree", "M" to "edia", "H" to "eck", "Y" to "eah")

/** Logo colours: cyan, violet, magenta, amber, one per word F/M/H/Y. */
private val WORD_COLORS = listOf(
    Color(0xFF00E5FF),
    Color(0xFF7C5CFF),
    Color(0xFFFF3EC9),
    Color(0xFFFFC14D),
)

private val CHRISTMAS_RED_LIGHT = Color(0xFFC62828)
private val CHRISTMAS_GREEN_LIGHT = Color(0xFF2E7D32)
private val CHRISTMAS_RED_DARK = Color(0xFFEF5350)
private val CHRISTMAS_GREEN_DARK = Color(0xFF66BB6A)

private val CHRISTMAS_WORD_COLORS_LIGHT = listOf(
    CHRISTMAS_RED_LIGHT,
    CHRISTMAS_GREEN_LIGHT,
    CHRISTMAS_RED_LIGHT,
    CHRISTMAS_GREEN_LIGHT,
)

private val CHRISTMAS_WORD_COLORS_DARK = listOf(
    CHRISTMAS_RED_DARK,
    CHRISTMAS_GREEN_DARK,
    CHRISTMAS_RED_DARK,
    CHRISTMAS_GREEN_DARK,
)

private val CHRISTMAS_SHIMMER_LIGHT = Color(0xFFB8780A)
private val CHRISTMAS_SHIMMER_DARK = Color(0xFFFFCA4F)

internal data class WordmarkPalette(
    val idle: List<Color>,
    val sweepStart: List<Color>,
    val sweepPeak: List<Color>,
)

/** Resolves resting and tap-sweep colors for the 4 FMHY wordmark segments. */
internal fun wordmarkPalette(
    christmas: Boolean,
    isDark: Boolean,
    expanded: Boolean,
    baseColor: Color,
): WordmarkPalette {
    if (christmas) {
        val festive = if (isDark) CHRISTMAS_WORD_COLORS_DARK else CHRISTMAS_WORD_COLORS_LIGHT
        val shimmer = if (isDark) CHRISTMAS_SHIMMER_DARK else CHRISTMAS_SHIMMER_LIGHT
        return WordmarkPalette(
            idle = festive,
            sweepStart = festive,
            sweepPeak = List(WORDS.size) { shimmer },
        )
    }
    val idle = if (expanded) WORD_COLORS else List(WORDS.size) { baseColor }
    return WordmarkPalette(
        idle = idle,
        sweepStart = List(WORDS.size) { baseColor },
        sweepPeak = WORD_COLORS,
    )
}

private class SweepJobRef(var job: Job? = null)

/**
 * The Home title. Tap: a colourful wave runs across the letters with a small bounce.
 * Hold: toggles spelling out "FreeMediaHeckYeah", staying expanded until held again. Survives rotation.
 * When [christmas] is true, letters rest in alternating red and green and shimmer gold on tap.
 */
@Composable
fun FmhyWordmark(
    modifier: Modifier = Modifier,
    christmas: Boolean = false,
    snow: WordmarkSnowState? = null,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val density = LocalDensity.current
    val isDark = LocalIsDarkTheme.current
    val currentSnow by rememberUpdatedState(snow)
    val currentChristmas by rememberUpdatedState(christmas)
    val currentIsDark by rememberUpdatedState(isDark)
    val bounce = remember { FloatAnimatable(1f) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val baseColor = LocalContentColor.current
    val currentBaseColor by rememberUpdatedState(baseColor)

    val wordColors = remember {
        val initial = wordmarkPalette(
            christmas = christmas,
            isDark = isDark,
            expanded = expanded,
            baseColor = baseColor,
        )
        List(WORDS.size) { index -> Animatable(initial.idle[index]) }
    }
    val sweepRef = remember { SweepJobRef() }

    LaunchedEffect(christmas, isDark, baseColor) {
        sweepRef.job?.cancel()
        val palette = wordmarkPalette(
            christmas = christmas,
            isDark = isDark,
            expanded = expanded,
            baseColor = baseColor,
        )
        wordColors.forEachIndexed { index, anim ->
            anim.snapTo(palette.idle[index])
        }
    }

    val tapVersion = snow?.tapVersion ?: 0
    LaunchedEffect(snow, tapVersion) {
        if (snow == null || tapVersion == 0) return@LaunchedEffect
        delay(WordmarkSnowState.REGROW_DELAY_MS)
        while (snow.capAmount < 1f) {
            withFrameNanos { nowNanos ->
                snow.advanceCap(nowNanos)
            }
        }
    }

    fun playSweep(isExpanded: Boolean) {
        val palette = wordmarkPalette(
            christmas = currentChristmas,
            isDark = currentIsDark,
            expanded = isExpanded,
            baseColor = currentBaseColor,
        )
        sweepRef.job?.cancel()
        sweepRef.job = scope.launch {
            wordColors.forEachIndexed { index, anim ->
                launch {
                    delay(index * 180L)
                    anim.snapTo(palette.sweepStart[index])
                    anim.animateTo(palette.sweepPeak[index], tween(350))
                    anim.animateTo(palette.idle[index], tween(350))
                }
            }
        }
        scope.launch {
            bounce.snapTo(0.92f)
            bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }

    val style: TextStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
            }
            .semantics { contentDescription = if (expanded) "FreeMediaHeckYeah" else "FMHY" }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        haptics.tick()
                        playSweep(expanded)
                        val activeSnow = currentSnow
                        if (activeSnow != null && animationsOn(context)) {
                            activeSnow.onTap(System.nanoTime())
                        }
                    },
                    onLongPress = {
                        haptics.longPress()
                        expanded = !expanded
                        playSweep(expanded)
                    },
                )
            },
    ) {
        WORDS.forEachIndexed { index, (initial, rest) ->
            val color = wordColors[index].value
            val textStyle = style.copy(color = color)
            var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
            // Keyed on the size, not the layout: the colour sweep relayouts every frame but never moves the ink.
            val glyph = remember(snow != null, textLayout?.size, style, density) {
                if (snow != null) textLayout?.let { glyphTops(it, density) } else null
            }

            LaunchedEffect(snow, textLayout, density) {
                val activeSnow = snow ?: return@LaunchedEffect
                val layout = textLayout ?: return@LaunchedEffect
                val box = layout.getBoundingBox(0)
                val overhangPx = with(density) { 1.dp.toPx() }
                val fontSizePx = with(density) { style.fontSize.toPx() }
                val capTopOffsetPx = layout.firstBaseline - WORDMARK_CAP_HEIGHT_EM * fontSizePx
                activeSnow.updateLetterLayout(
                    index = index,
                    leftPx = box.left - overhangPx,
                    rightPx = box.right + overhangPx,
                    capTopOffsetPx = capTopOffsetPx,
                )
            }

            val initialModifier = if (snow != null) {
                Modifier
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        snow.updateLetterPosition(index, pos.x, pos.y)
                    }
                    .drawWithContent {
                        drawContent()
                        val tops = glyph ?: return@drawWithContent
                        drawLetterSnowCap(
                            glyph = tops,
                            letterIndex = index,
                            capAmount = snow.capAmount,
                            isDark = isDark,
                        )
                    }
            } else {
                Modifier
            }

            Text(
                text = initial,
                style = textStyle,
                onTextLayout = { textLayout = it },
                modifier = initialModifier,
            )
            AnimatedVisibility(
                visible = expanded,
                enter = expandHorizontally(tween(260, delayMillis = index * 70)) + fadeIn(tween(260, delayMillis = index * 70)),
                exit = shrinkHorizontally(tween(220, delayMillis = (3 - index) * 50)) + fadeOut(tween(160)),
            ) {
                Text(
                    text = rest,
                    style = textStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
