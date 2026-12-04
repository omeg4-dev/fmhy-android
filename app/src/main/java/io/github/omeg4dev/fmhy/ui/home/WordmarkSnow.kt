package io.github.omeg4dev.fmhy.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Canvas as BitmapCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.theme.LocalIsDarkTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/** Cap height of the bold title font in em: where tapped-off flakes start falling from. */
internal const val WORDMARK_CAP_HEIGHT_EM = 0.68f

data class WordmarkFlake(
    val spawnX: Float,
    val spawnY: Float,
    val fallDistanceDp: Float,
    val swayAmpDp: Float,
    val swayFreqRad: Float,
    val swaySign: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val isStar: Boolean,
    val initialAngleDeg: Float,
    val rotationSpeedDeg: Float,
    val spawnNanos: Long,
    val durationNanos: Long,
)

class WordmarkSnowState(
    seed: Long = System.nanoTime(),
) {
    private class LetterBounds {
        var rootX: Float = 0f
        var rootY: Float = 0f
        var hasPosition: Boolean = false
        var leftPx: Float = 0f
        var rightPx: Float = 0f
        var capTopOffsetPx: Float = 0f
        var hasLayout: Boolean = false

        val isReady: Boolean get() = hasPosition && hasLayout
    }

    private val rng = Random(seed)
    private val letters = Array(LETTER_COUNT) { LetterBounds() }
    private val _flakes = mutableListOf<WordmarkFlake>()

    private var overlayOriginX: Float = 0f
    private var overlayOriginY: Float = 0f
    private var capAtTap: Float = 1f
    private var lastTapNanos: Long = NO_TAP

    var capAmount: Float by mutableFloatStateOf(1f)
        private set

    var tapVersion: Int by mutableIntStateOf(0)
        private set

    var hasActiveFlakes: Boolean by mutableStateOf(false)
        private set

    var frameNanos: Long by mutableLongStateOf(0L)
        private set

    val liveFlakes: List<WordmarkFlake> get() = _flakes

    fun setOverlayOrigin(rootX: Float, rootY: Float) {
        overlayOriginX = rootX
        overlayOriginY = rootY
    }

    fun updateLetterPosition(index: Int, rootX: Float, rootY: Float) {
        if (index !in 0 until LETTER_COUNT) return
        letters[index].apply {
            this.rootX = rootX
            this.rootY = rootY
            hasPosition = true
        }
    }

    fun updateLetterLayout(index: Int, leftPx: Float, rightPx: Float, capTopOffsetPx: Float) {
        if (index !in 0 until LETTER_COUNT) return
        letters[index].apply {
            this.leftPx = leftPx
            this.rightPx = rightPx
            this.capTopOffsetPx = capTopOffsetPx
            hasLayout = true
        }
    }

    fun capAmountAt(nowNanos: Long): Float {
        if (lastTapNanos == NO_TAP || capAtTap >= 1f) return 1f
        val elapsedNanos = (nowNanos - lastTapNanos).coerceAtLeast(0L)
        if (elapsedNanos <= REGROW_DELAY_NANOS) return capAtTap
        val regrowElapsed = elapsedNanos - REGROW_DELAY_NANOS
        val fraction = (regrowElapsed.toFloat() / REGROW_DURATION_NANOS.toFloat()).coerceIn(0f, 1f)
        return (capAtTap + (1f - capAtTap) * fraction).coerceIn(MIN_CAP_AMOUNT, 1f)
    }

    fun onTap(nowNanos: Long) {
        val current = capAmountAt(nowNanos)
        capAtTap = (current - THIN_STEP).coerceAtLeast(MIN_CAP_AMOUNT)
        lastTapNanos = nowNanos
        capAmount = capAtTap
        tapVersion++

        for (letter in letters) {
            if (!letter.isReady) continue
            val minX = letter.rootX + letter.leftPx - overlayOriginX
            val maxX = letter.rootX + letter.rightPx - overlayOriginX
            val spanX = (maxX - minX).coerceAtLeast(0f)
            val capY = letter.rootY + letter.capTopOffsetPx - overlayOriginY
            val count = rng.nextInt(MIN_FLAKES_PER_LETTER, MAX_FLAKES_PER_LETTER + 1)
            repeat(count) {
                val isStar = rng.nextFloat() < STAR_PROBABILITY
                val radiusDp = if (isStar) {
                    2.0f + rng.nextFloat() * 1.0f // 4..6 dp span
                } else {
                    1.4f + rng.nextFloat() * 1.6f // 1.4..3.0 dp radius
                }
                val durationSec = 1.2f + rng.nextFloat() * 0.6f
                val rotSpeed = if (isStar) {
                    val mag = 30f + rng.nextFloat() * 60f
                    if (rng.nextBoolean()) mag else -mag
                } else {
                    0f
                }
                _flakes.add(
                    WordmarkFlake(
                        spawnX = minX + rng.nextFloat() * spanX,
                        spawnY = capY,
                        fallDistanceDp = 140f + rng.nextFloat() * 80f,
                        swayAmpDp = SWAY_AMP_DP,
                        swayFreqRad = 3.0f + rng.nextFloat() * 2.5f,
                        swaySign = if (rng.nextBoolean()) 1f else -1f,
                        radiusDp = radiusDp,
                        baseAlpha = 0.75f + rng.nextFloat() * 0.25f,
                        isStar = isStar,
                        initialAngleDeg = if (isStar) rng.nextFloat() * 360f else 0f,
                        rotationSpeedDeg = rotSpeed,
                        spawnNanos = nowNanos,
                        durationNanos = (durationSec * NANOS_PER_SECOND).toLong(),
                    ),
                )
            }
        }

        while (_flakes.size > MAX_LIVE_FLAKES) {
            _flakes.removeAt(0)
        }
        hasActiveFlakes = _flakes.isNotEmpty()
        frameNanos = nowNanos
    }

    fun advanceCap(nowNanos: Long) {
        val updated = capAmountAt(nowNanos)
        capAmount = updated
        if (updated >= 1f) {
            capAtTap = 1f
            lastTapNanos = NO_TAP
        }
    }

    fun stepFlakes(nowNanos: Long): Boolean {
        advanceCap(nowNanos)
        _flakes.removeAll { (nowNanos - it.spawnNanos) >= it.durationNanos }
        frameNanos = nowNanos
        hasActiveFlakes = _flakes.isNotEmpty()
        return hasActiveFlakes
    }

    fun clear() {
        _flakes.clear()
        hasActiveFlakes = false
        capAtTap = 1f
        lastTapNanos = NO_TAP
        capAmount = 1f
        frameNanos = 0L
    }

    companion object {
        const val LETTER_COUNT = 4
        const val MIN_CAP_AMOUNT = 0.35f
        const val THIN_STEP = 0.15f
        const val MAX_LIVE_FLAKES = 80
        const val REGROW_DELAY_MS = 1500L
        const val NANOS_PER_SECOND = 1_000_000_000L
        const val REGROW_DELAY_NANOS = 1_500_000_000L
        const val REGROW_DURATION_NANOS = 10_000_000_000L
        private const val NO_TAP = -1L
        private const val MIN_FLAKES_PER_LETTER = 3
        private const val MAX_FLAKES_PER_LETTER = 5
        private const val STAR_PROBABILITY = 0.20f
        private const val SWAY_AMP_DP = 6f
    }
}

@Composable
fun WordmarkSnowOverlay(
    state: WordmarkSnowState,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current

    LaunchedEffect(state, state.hasActiveFlakes) {
        if (!state.hasActiveFlakes) return@LaunchedEffect
        while (state.hasActiveFlakes) {
            withFrameNanos { nowNanos ->
                state.stepFlakes(nowNanos)
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                state.setOverlayOrigin(pos.x, pos.y)
            },
    ) {
        val nowNanos = state.frameNanos
        val flakes = state.liveFlakes
        if (flakes.isEmpty()) return@Canvas

        val lightHaloExtraPx = 1.2.dp.toPx()
        val starStrokePx = 1.2.dp.toPx()

        for (flake in flakes) {
            val ageNanos = (nowNanos - flake.spawnNanos).coerceAtLeast(0L)
            if (ageNanos >= flake.durationNanos) continue
            val progress = (ageNanos.toFloat() / flake.durationNanos.toFloat()).coerceIn(0f, 1f)
            val ageSec = ageNanos.toFloat() / WordmarkSnowState.NANOS_PER_SECOND.toFloat()

            val swayPx = flake.swaySign * flake.swayAmpDp.dp.toPx() * sin(flake.swayFreqRad * ageSec)
            val cx = flake.spawnX + swayPx
            val cy = flake.spawnY + flake.fallDistanceDp.dp.toPx() * progress
            val lifeAlpha = if (progress <= 0.6f) {
                1f
            } else {
                ((1f - progress) / 0.4f).coerceIn(0f, 1f)
            }
            val alpha = (flake.baseAlpha * lifeAlpha).coerceIn(0f, 1f)
            val angleDeg = if (flake.isStar) {
                flake.initialAngleDeg + flake.rotationSpeedDeg * ageSec
            } else {
                0f
            }

            drawSnowFlake(
                cx = cx,
                cy = cy,
                radiusPx = flake.radiusDp.dp.toPx(),
                alpha = alpha,
                isStar = flake.isStar,
                angleDeg = angleDeg,
                isDark = isDark,
                starStrokePx = starStrokePx,
                lightHaloExtraPx = lightHaloExtraPx,
            )
        }
    }
}

/** Top edge of one glyph's ink: [tops] holds, per pixel column from [left], the topmost ink y (NaN where no ink). */
internal class GlyphTops(val left: Int, val tops: FloatArray)

/** Measures the top edge of the layout's glyph by rasterizing it once (per text layout) and reading the alpha. */
internal fun glyphTops(layout: TextLayoutResult, density: Density): GlyphTops? {
    val w = layout.size.width
    val h = layout.size.height
    if (w <= 0 || h <= 0) return null
    val bitmap = ImageBitmap(w, h)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, BitmapCanvas(bitmap), Size(w.toFloat(), h.toFloat())) {
        drawText(layout, color = Color.Black)
    }
    val pixels = IntArray(w * h)
    bitmap.readPixels(pixels)
    val tops = FloatArray(w) { x ->
        var y = 0
        while (y < h && (pixels[y * w + x] ushr 24) < INK_ALPHA) y++
        if (y < h) y.toFloat() else Float.NaN
    }
    return GlyphTops(0, tops)
}

private const val INK_ALPHA = 128

/**
 * Column ranges (indices into [tops]) of the glyph's high, near-flat tops where snow can settle:
 * F → its top bar, H → both stems, M and Y → both arms. Ranges narrower than [minWidth] are dropped.
 */
internal fun snowLedges(tops: FloatArray, tolerancePx: Float, minWidth: Int): List<IntRange> {
    val highest = tops.filterNot { it.isNaN() }.minOrNull() ?: return emptyList()
    val ledges = mutableListOf<IntRange>()
    var start = -1
    for (i in 0..tops.size) {
        val onLedge = i < tops.size && !tops[i].isNaN() && tops[i] <= highest + tolerancePx
        if (onLedge && start < 0) start = i
        if (!onLedge && start >= 0) {
            if (i - start >= minWidth) ledges += start until i
            start = -1
        }
    }
    return ledges
}

/**
 * Snow resting on each top ledge of one wordmark letter: a soft mound that follows the glyph's top edge,
 * hangs a little over its ends and is shaded by a gradient (no outline). [capAmount] thins it after a tap.
 */
internal fun DrawScope.drawLetterSnowCap(
    glyph: GlyphTops,
    letterIndex: Int,
    capAmount: Float,
    isDark: Boolean,
) {
    if (capAmount <= 0f) return
    val ledges = snowLedges(glyph.tops, tolerancePx = 1.2.dp.toPx(), minWidth = 1.5.dp.toPx().toInt().coerceAtLeast(2))
    val overhang = 1.dp.toPx()
    val sink = 0.6.dp.toPx()
    val maxThickness = 3.4.dp.toPx() * capAmount
    val (topColor, bottomColor) = if (isDark) CAP_DARK_TOP to CAP_DARK_BOTTOM else CAP_LIGHT_TOP to CAP_LIGHT_BOTTOM

    ledges.forEachIndexed { ledgeIndex, ledge ->
        val x0 = glyph.left + ledge.first - overhang
        val x1 = glyph.left + ledge.last + 1 + overhang
        val width = x1 - x0
        val thickness = maxThickness.coerceAtMost(width * 0.35f)
        val edgeTop = { x: Float ->
            val i = (x - glyph.left).toInt().coerceIn(ledge.first, ledge.last)
            glyph.tops[i]
        }
        // Wide ledges (the F bar) get a few soft bumps; narrow stem tops stay a smooth rounded pillow.
        val bumps = (width / 6.dp.toPx()).roundToInt().coerceAtLeast(1)
        val bumpAmp = if (width >= 8.dp.toPx()) 0.12f else 0f
        val phase = (letterIndex * 2 + ledgeIndex) * 1.7f
        val steps = (width / 1.dp.toPx()).toInt().coerceIn(6, 64)

        val path = Path()
        var highest = Float.MAX_VALUE
        var lowest = -Float.MAX_VALUE
        // Upper edge, left to right: a dome with a few soft bumps.
        for (s in 0..steps) {
            val u = s.toFloat() / steps
            val x = x0 + width * u
            val dome = sin(PI.toFloat() * u).coerceAtLeast(0f).pow(0.3f)
            val bump = 1f + bumpAmp * sin(2f * PI.toFloat() * bumps * u + phase)
            val y = edgeTop(x) - thickness * dome * bump
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            highest = minOf(highest, y)
        }
        // Lower edge, right to left: sits just inside the letter's top; the overhang droops slightly.
        for (s in steps downTo 0) {
            val u = s.toFloat() / steps
            val x = x0 + width * u
            val outside = x < glyph.left + ledge.first || x > glyph.left + ledge.last + 1
            val y = edgeTop(x) + if (outside) thickness * 0.15f else sink
            path.lineTo(x, y)
            lowest = maxOf(lowest, y)
        }
        path.close()
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(topColor, bottomColor), startY = highest, endY = lowest),
        )
    }
}

private val CAP_LIGHT_TOP = Color(0xFFF2F6FB)
private val CAP_LIGHT_BOTTOM = Color(0xFFB9CADC)
private val CAP_DARK_TOP = Color.White
private val CAP_DARK_BOTTOM = Color(0xFFC9D7E6)
