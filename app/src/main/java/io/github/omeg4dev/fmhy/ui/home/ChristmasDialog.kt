package io.github.omeg4dev.fmhy.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.omeg4dev.fmhy.R
import io.github.omeg4dev.fmhy.browser.animationsOn
import io.github.omeg4dev.fmhy.theme.LocalIsDarkTheme
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private val CARD_SHAPE = RoundedCornerShape(28.dp)
private val HEADER_ICON_SHAPE = RoundedCornerShape(22.dp)
private val LIGHT_GRADIENT = listOf(Color(0xFFC62828), Color(0xFF8E1515))
private val DARK_GRADIENT = listOf(Color(0xFF8E1515), Color(0xFF560B0B))
private val SNOW_CAP_DARK = Color(0xFFECEFF4)
private val CHIP_SNOW_BG_LIGHT = Color(0xFFE3F1E5)
private val CHIP_SNOW_BG_DARK = Color(0xFF1E3A24)
private val CHIP_SNOW_FG_LIGHT = Color(0xFF2E7D32)
private val CHIP_SNOW_FG_DARK = Color(0xFF81C784)
private val CHIP_COLORS_BG_LIGHT = Color(0xFFFBE3E3)
private val CHIP_COLORS_BG_DARK = Color(0xFF3D1C1C)
private val DOT_RED = Color(0xFFC62828)
private val DOT_GREEN = Color(0xFF2E7D32)
private val DOT_GOLD = Color(0xFFE8A33A)
private val TURN_ON_BG_LIGHT = Color(0xFFC62828)
private val TURN_ON_BG_DARK = Color(0xFFE57373)
private val TURN_ON_FG_DARK = Color(0xFF2B0000)

private const val HEADER_SNOW_SEED = 20251225L
private const val HEADER_SNOW_COUNT = 22
private const val SCALLOP_COUNT = 12
private val SCALLOP_OFFSETS_DP = floatArrayOf(12f, 16f, 11f, 18f, 13f, 15f, 10f, 17f, 12f, 16f, 11f, 14f)

private data class HeaderFlakeSpec(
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

private fun buildHeaderSnowSpecs(): List<HeaderFlakeSpec> = List(HEADER_SNOW_COUNT) { i ->
    val rng = Random(HEADER_SNOW_SEED + i * 0x61C8864680B583EBL)
    val isStar = i % 5 == 0
    val radiusDp = if (isStar) {
        rng.nextFloat() * 1.0f + 2.0f // 2.0..3.0 dp half-arm -> 4..6 dp star span
    } else {
        rng.nextFloat() * 1.2f + 1.2f // 1.2..2.4 dp radius
    }
    val rotSpeed = if (isStar) {
        val mag = rng.nextFloat() * 40f + 25f
        if (rng.nextBoolean()) mag else -mag
    } else {
        0f
    }
    HeaderFlakeSpec(
        x0 = rng.nextFloat() * 0.94f + 0.03f,
        y0 = rng.nextFloat(),
        radiusDp = radiusDp,
        speed = rng.nextFloat() * 0.13f + 0.12f, // 0.12..0.25 header heights/s
        swayAmp = rng.nextFloat() * 0.015f + 0.008f,
        swayFreq = rng.nextFloat() * 1.6f + 1.2f,
        swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
        alpha = rng.nextFloat() * 0.4f + 0.5f, // 0.5..0.9
        isStar = isStar,
        initialAngleDeg = if (isStar) rng.nextFloat() * 360f else 0f,
        rotationSpeedDeg = rotSpeed,
    )
}

@Composable
fun ChristmasDialog(
    onTurnOn: () -> Unit,
    onNoThanks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val screenWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val cardWidth = (screenWidth - 48.dp).coerceIn(200.dp, 340.dp)

    Dialog(
        onDismissRequest = onNoThanks,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier.width(cardWidth),
            shape = CARD_SHAPE,
            color = cardColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(
                modifier = Modifier
                    .clip(CARD_SHAPE)
                    .verticalScroll(rememberScrollState()),
            ) {
                DialogHeader(
                    isDark = isDark,
                    cardColor = cardColor,
                    animEnabled = remember(context) { animationsOn(context) },
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Turn on Christmas mode?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .semantics { heading() },
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FeatureRow(
                        chip = {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) CHIP_SNOW_BG_DARK else CHIP_SNOW_BG_LIGHT),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AcUnit,
                                    contentDescription = null,
                                    tint = if (isDark) CHIP_SNOW_FG_DARK else CHIP_SNOW_FG_LIGHT,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        title = "Snow when the app opens",
                    )

                    FeatureRow(
                        chip = {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) CHIP_COLORS_BG_DARK else CHIP_COLORS_BG_LIGHT),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val dotRadius = 3.5.dp.toPx()
                                    val dx = 4.5.dp.toPx()
                                    val topDy = 4.dp.toPx()
                                    val bottomDy = 3.5.dp.toPx()
                                    drawCircle(DOT_RED, radius = dotRadius, center = Offset(cx, cy - topDy))
                                    drawCircle(DOT_GREEN, radius = dotRadius, center = Offset(cx - dx, cy + bottomDy))
                                    drawCircle(DOT_GOLD, radius = dotRadius, center = Offset(cx + dx, cy + bottomDy))
                                }
                            }
                        },
                        title = "Red and green colours",
                    )

                    FeatureRow(
                        chip = {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_fg_christmas),
                                    contentDescription = null,
                                    modifier = Modifier.requiredSize(48.dp),
                                )
                            }
                        },
                        title = "Christmas app icon",
                        subtitle = "Changes when you leave the app",
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Snow and colours go back to normal on January 7. The icon only switches back when you say so. Some launchers remove the app from the home screen when its icon changes; add it again from the app drawer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            haptics.tick()
                            onNoThanks()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = if (isDark) CHIP_SNOW_FG_DARK else CHIP_SNOW_FG_LIGHT,
                        ),
                    ) {
                        Text("No thanks")
                    }
                    Button(
                        onClick = {
                            haptics.success()
                            onTurnOn()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) TURN_ON_BG_DARK else TURN_ON_BG_LIGHT,
                            contentColor = if (isDark) TURN_ON_FG_DARK else Color.White,
                        ),
                    ) {
                        Text("Turn on")
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogHeader(
    isDark: Boolean,
    cardColor: Color,
    animEnabled: Boolean,
) {
    val specs = remember { buildHeaderSnowSpecs() }
    var tSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animEnabled) {
        if (!animEnabled) {
            tSeconds = 0f
            return@LaunchedEffect
        }
        val startNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            tSeconds = (nowNs - startNs) / 1_000_000_000f
        }
    }

    val snowCapColor = if (isDark) SNOW_CAP_DARK else Color.White

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(156.dp)
            .clipToBounds()
            .background(Brush.verticalGradient(if (isDark) DARK_GRADIENT else LIGHT_GRADIENT)),
    ) {
        // Gentle looping snow inside the header.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val starStrokePx = 1.dp.toPx()
            for (spec in specs) {
                val xFrac = (spec.x0 + spec.swayAmp * sin(spec.swayFreq * tSeconds + spec.swayPhase))
                    .coerceIn(0f, 1f)
                // Wrap across [-0.05, 1.05) so flakes enter and exit smoothly.
                val yFrac = ((spec.y0 + 0.05f + spec.speed * tSeconds) % 1.10f) - 0.05f
                val angleDeg = if (spec.isStar) spec.initialAngleDeg + spec.rotationSpeedDeg * tSeconds else 0f
                drawSnowFlake(
                    cx = xFrac * size.width,
                    cy = yFrac * size.height,
                    radiusPx = spec.radiusDp.dp.toPx(),
                    alpha = spec.alpha,
                    isStar = spec.isStar,
                    angleDeg = angleDeg,
                    isDark = true,
                    starStrokePx = starStrokePx,
                    withBackdrop = false,
                )
            }
        }

        // Snow-cap scalloped top edge + soft card-colored bottom wave.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val basePx = 14.dp.toPx()
            val step = w / SCALLOP_COUNT
            val capPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, basePx)
                for (i in SCALLOP_COUNT - 1 downTo 0) {
                    val xRight = (i + 1) * step
                    val xLeft = i * step
                    val midX = (xLeft + xRight) / 2f
                    val hangPx = SCALLOP_OFFSETS_DP[i].dp.toPx()
                    quadraticTo(midX, basePx + hangPx, xLeft, basePx)
                }
                close()
            }
            drawPath(capPath, color = snowCapColor)

            val waveZonePx = 10.dp.toPx()
            val waveMidY = h - waveZonePx * 0.5f
            val wavePath = Path().apply {
                moveTo(0f, h)
                lineTo(0f, waveMidY)
                cubicTo(
                    w * 0.25f,
                    h - waveZonePx,
                    w * 0.35f,
                    h,
                    w * 0.55f,
                    waveMidY,
                )
                cubicTo(
                    w * 0.72f,
                    h - waveZonePx * 0.9f,
                    w * 0.86f,
                    h - waveZonePx * 0.1f,
                    w,
                    waveMidY - waveZonePx * 0.15f,
                )
                lineTo(w, h)
                close()
            }
            drawPath(wavePath, color = cardColor)
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(80.dp)
                .shadow(8.dp, HEADER_ICON_SHAPE)
                .clip(HEADER_ICON_SHAPE)
                .background(Color.Black)
                .border(2.dp, Color.White.copy(alpha = 0.5f), HEADER_ICON_SHAPE),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_fg_christmas),
                contentDescription = null,
                modifier = Modifier.requiredSize(120.dp),
            )
        }
    }
}

@Composable
private fun FeatureRow(
    chip: @Composable () -> Unit,
    title: String,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chip()
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
