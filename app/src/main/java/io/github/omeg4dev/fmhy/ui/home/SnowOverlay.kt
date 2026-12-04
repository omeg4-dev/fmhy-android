package io.github.omeg4dev.fmhy.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.theme.LocalIsDarkTheme
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * One-shot "launch snow" signal: armed on every fresh open of the app (MainActivity created
 * without saved state), consumed by Home once. Recents, rotation and in-app navigation never re-arm it.
 */
object LaunchSnow {
    private val pending = AtomicBoolean(false)

    fun arm() = pending.set(true)

    fun consume(): Boolean = pending.getAndSet(false)
}

data class SnowFlake(
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    val alpha: Float,
    val isStar: Boolean = false,
    val angleDeg: Float = 0f,
)

class SnowField(
    seed: Long,
    val count: Int = 90,
) {
    private data class FlakeSpec(
        val x0: Float,
        val y0: Float,
        val radiusDp: Float,
        val speed: Float,
        val swayAmp: Float,
        val swayFreq: Float,
        val swayPhase: Float,
        val alpha: Float,
        val isStar: Boolean,
        val initialAngleDeg: Float,
        val rotationSpeedDeg: Float,
    )

    private val specs: List<FlakeSpec> = List(count) { i ->
        val rng = Random(seed + i * 0x61C8864680B583EBL)
        val isStar = i % 4 == 0
        val radiusDp = if (isStar) {
            rng.nextFloat() * 1.5f + 2.0f // half-arm 2.0..3.5 dp -> 4..7 dp star span
        } else {
            rng.nextFloat() * 2.6f + 1.6f // 1.6..4.2 dp radius
        }
        val rotSpeed = if (isStar) {
            val mag = rng.nextFloat() * 60f + 30f // 30..90 deg/s
            if (rng.nextBoolean()) mag else -mag
        } else {
            0f
        }
        FlakeSpec(
            x0 = rng.nextFloat() * 0.96f + 0.02f,
            y0 = rng.nextFloat() * 0.80f - 0.45f, // -0.45..0.35 so flakes start across top and above
            radiusDp = radiusDp,
            speed = rng.nextFloat() * 0.35f + 0.25f, // 0.25..0.60 screen heights/s
            swayAmp = rng.nextFloat() * 0.02f + 0.01f,
            swayFreq = rng.nextFloat() * 2.0f + 1.5f,
            swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
            alpha = rng.nextFloat() * 0.35f + 0.60f,
            isStar = isStar,
            initialAngleDeg = if (isStar) rng.nextFloat() * 360f else 0f,
            rotationSpeedDeg = rotSpeed,
        )
    }

    fun positionsAt(tSeconds: Float): List<SnowFlake> =
        specs.map { spec ->
            val x = (spec.x0 + spec.swayAmp * sin(spec.swayFreq * tSeconds + spec.swayPhase)).coerceIn(0f, 1f)
            val y = spec.y0 + spec.speed * tSeconds
            val angleDeg = if (spec.isStar) spec.initialAngleDeg + spec.rotationSpeedDeg * tSeconds else 0f
            SnowFlake(
                x = x,
                y = y,
                radiusDp = spec.radiusDp,
                alpha = spec.alpha,
                isStar = spec.isStar,
                angleDeg = angleDeg,
            )
        }
}

private const val SNOW_DURATION_MS = 2500f
private const val SNOW_FADE_MS = 500f
private val LIGHT_HALO_COLOR = Color(0xFF7A8CA3)

@Composable
fun SnowOverlay(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val field = remember { SnowField(seed = System.nanoTime()) }
    val currentOnFinish by rememberUpdatedState(onFinish)
    var elapsedMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val startNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            val ms = (nowNs - startNs) / 1_000_000f
            if (ms >= SNOW_DURATION_MS) {
                currentOnFinish()
                break
            }
            elapsedMs = ms
        }
    }

    val fadeAlpha = if (elapsedMs <= SNOW_DURATION_MS - SNOW_FADE_MS) {
        1f
    } else {
        ((SNOW_DURATION_MS - elapsedMs) / SNOW_FADE_MS).coerceIn(0f, 1f)
    }
    val tSeconds = elapsedMs / 1000f

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { currentOnFinish() }
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val flakes = field.positionsAt(tSeconds)
            val lightHaloExtraPx = 1.2.dp.toPx()
            val starStrokePx = 1.2.dp.toPx()

            for (flake in flakes) {
                val radiusPx = flake.radiusDp.dp.toPx()
                val marginPx = if (isDark) radiusPx * 2.2f else radiusPx + lightHaloExtraPx
                val cy = flake.y * size.height
                if (cy < -marginPx || cy > size.height + marginPx) continue
                val cx = flake.x * size.width
                val flakeAlpha = (flake.alpha * fadeAlpha).coerceIn(0f, 1f)
                drawSnowFlake(
                    cx = cx,
                    cy = cy,
                    radiusPx = radiusPx,
                    alpha = flakeAlpha,
                    isStar = flake.isStar,
                    angleDeg = flake.angleDeg,
                    isDark = isDark,
                    starStrokePx = starStrokePx,
                    lightHaloExtraPx = lightHaloExtraPx,
                )
            }
        }
    }
}

internal fun DrawScope.drawSnowFlake(
    cx: Float,
    cy: Float,
    radiusPx: Float,
    alpha: Float,
    isStar: Boolean,
    angleDeg: Float,
    isDark: Boolean,
    starStrokePx: Float = 1.2.dp.toPx(),
    lightHaloExtraPx: Float = 1.2.dp.toPx(),
    withBackdrop: Boolean = true,
) {
    val center = Offset(cx, cy)
    if (isStar) {
        val baseRad = angleDeg * (PI.toFloat() / 180f)
        if (withBackdrop) {
            if (!isDark) {
                val starHaloStrokePx = starStrokePx + lightHaloExtraPx * 2f
                for (k in 0..2) {
                    val a = baseRad + k * (PI.toFloat() / 3f)
                    val dx = radiusPx * cos(a)
                    val dy = radiusPx * sin(a)
                    drawLine(
                        color = LIGHT_HALO_COLOR.copy(alpha = 0.45f * alpha),
                        start = Offset(cx - dx, cy - dy),
                        end = Offset(cx + dx, cy + dy),
                        strokeWidth = starHaloStrokePx,
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f * alpha),
                    radius = radiusPx * 2.2f,
                    center = center,
                )
            }
        }
        for (k in 0..2) {
            val a = baseRad + k * (PI.toFloat() / 3f)
            val dx = radiusPx * cos(a)
            val dy = radiusPx * sin(a)
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(cx - dx, cy - dy),
                end = Offset(cx + dx, cy + dy),
                strokeWidth = starStrokePx,
                cap = StrokeCap.Round,
            )
        }
    } else {
        if (withBackdrop) {
            if (!isDark) {
                drawCircle(
                    color = LIGHT_HALO_COLOR.copy(alpha = 0.45f * alpha),
                    radius = radiusPx + lightHaloExtraPx,
                    center = center,
                )
            } else {
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f * alpha),
                    radius = radiusPx * 2.2f,
                    center = center,
                )
            }
        }
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = radiusPx,
            center = center,
        )
    }
}
