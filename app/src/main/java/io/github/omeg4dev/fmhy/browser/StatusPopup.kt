package io.github.omeg4dev.fmhy.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Segment
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight.Companion.Bold
import androidx.compose.ui.text.font.FontWeight.Companion.SemiBold
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.safety.readableReason
import io.github.omeg4dev.fmhy.ui.common.Motion

@Composable
internal fun statusGlyphVector(glyph: StatusGlyph): ImageVector = when (glyph) {
    StatusGlyph.STAR -> Icons.Filled.Star
    StatusGlyph.VERIFIED -> Icons.Filled.Verified
    StatusGlyph.INFO -> Icons.Outlined.Info
    StatusGlyph.WARNING -> Icons.Filled.GppMaybe
    StatusGlyph.ERROR -> Icons.Filled.GppBad
}

@Composable
internal fun statusToneColor(tone: StatusTone): Color = when (tone) {
    StatusTone.PRIMARY -> MaterialTheme.colorScheme.primary
    StatusTone.TERTIARY -> MaterialTheme.colorScheme.tertiary
    StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    StatusTone.ERROR -> MaterialTheme.colorScheme.error
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatusPopup(
    state: SiteBarState,
    sectionTitle: String?,
    preferAbove: Boolean,
    onDismiss: () -> Unit,
    onShowInSection: (Entry) -> Unit,
    onEntryDetails: (Entry) -> Unit,
    onConnectionClick: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val marginPx = with(density) { 16.dp.roundToPx() }
    val gapPx = with(density) { 6.dp.roundToPx() }
    val caretHalfPx = with(density) { 8.dp.roundToPx() }

    var placement by remember { mutableStateOf<StatusPopupPlacement?>(null) }

    val positionProvider = remember(preferAbove, marginPx, gapPx, caretHalfPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val p = statusPopupPlacement(
                    anchorLeft = anchorBounds.left,
                    anchorTop = anchorBounds.top,
                    anchorRight = anchorBounds.right,
                    anchorBottom = anchorBounds.bottom,
                    windowWidth = windowSize.width,
                    windowHeight = windowSize.height,
                    popupWidth = popupContentSize.width,
                    popupHeight = popupContentSize.height,
                    preferAbove = preferAbove,
                    marginPx = marginPx,
                    gapPx = gapPx,
                    caretHalfPx = caretHalfPx,
                )
                placement = p
                return IntOffset(p.x, p.y)
            }
        }
    }

    val configuration = LocalConfiguration.current
    val popupWidthDp = minOf(configuration.screenWidthDp - 32, 360).dp
    val maxHeightDp = (configuration.screenHeightDp * 0.6f).dp

    val spec = statusIconSpec(state.kind)
    val tone = statusToneColor(spec.tone)
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val caretWidthDp = 16.dp
    val caretHeightDp = 8.dp

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        val currentPlacement = placement
        val above = currentPlacement?.above ?: preferAbove

        val transitionState = remember { MutableTransitionState(false).apply { targetState = true } }
        val pivotX = currentPlacement?.let {
            val popupWidthPx = with(density) { popupWidthDp.toPx() }
            if (popupWidthPx > 0f) (it.caretX.toFloat() / popupWidthPx).coerceIn(0f, 1f) else 0.5f
        } ?: 0.5f
        val transformOrigin = TransformOrigin(pivotX, if (above) 1f else 0f)

        AnimatedVisibility(
            visibleState = transitionState,
            enter = fadeIn(Motion.enter()) + scaleIn(initialScale = 0.92f, transformOrigin = transformOrigin),
        ) {
            Column {
                val caretXPx = currentPlacement?.caretX

                if (!above) {
                    // Caret pointing UP (popup is below the icon)
                    Canvas(
                        modifier = Modifier
                            .width(popupWidthDp)
                            .height(caretHeightDp),
                    ) {
                        if (caretXPx != null) {
                            val cx = caretXPx.toFloat()
                            val hw = caretWidthDp.toPx() / 2f
                            val h = caretHeightDp.toPx()
                            val path = Path().apply {
                                moveTo(cx, 0f)
                                lineTo(cx - hw, h)
                                lineTo(cx + hw, h)
                                close()
                            }
                            drawPath(path, surfaceColor)
                        }
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = surfaceColor,
                    shadowElevation = 6.dp,
                    tonalElevation = 1.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .width(popupWidthDp)
                            .heightIn(max = maxHeightDp)
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = spacedBy(12.dp),
                    ) {
                        // Verdict band
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .background(tone.copy(alpha = 0.12f))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .semantics(mergeDescendants = true) { heading() },
                            verticalAlignment = CenterVertically,
                            horizontalArrangement = spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = statusGlyphVector(spec.glyph),
                                contentDescription = null,
                                tint = tone,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = statusTitle(state.kind),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = SemiBold,
                                color = tone,
                            )
                        }

                        // Kind-specific text
                        when (state.kind) {
                            SiteBarKind.NOT_ON_FMHY -> {
                                Text(
                                    "This site is not on the FMHY list. That does not mean it is unsafe.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            SiteBarKind.UNSAFE,
                            SiteBarKind.POTENTIALLY_UNSAFE -> {
                                readableReason(state.verdict.reason)?.let { reason ->
                                    Text(
                                        reason,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            else -> {}
                        }

                        // Places: the most relevant one (matches come sorted by star tier, then wiki order; it is
                        // also the place the bar text names) gets the full card, the rest fold into compact rows.
                        val places = state.verdict.matches
                        places.firstOrNull()?.let { main ->
                            Column(verticalArrangement = spacedBy(2.dp)) {
                                Text(
                                    text = main.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = placePath(main, sectionTitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            // Compact padding so both buttons fit side by side in the 320 dp popup; FlowRow only wraps on very large fonts
                            FlowRow(
                                horizontalArrangement = spacedBy(8.dp),
                                verticalArrangement = spacedBy(8.dp),
                            ) {
                                Button(onClick = { onShowInSection(main) }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Segment,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Show in section")
                                }
                                FilledTonalButton(onClick = { onEntryDetails(main) }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Entry details")
                                }
                            }

                            val others = places.drop(1)
                            if (others.isNotEmpty()) {
                                OtherPlaces(
                                    main = main,
                                    others = others,
                                    onShowInSection = onShowInSection,
                                    onEntryDetails = onEntryDetails,
                                )
                            }
                        }

                        if (onConnectionClick != null) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable(role = Role.Button) {
                                        onDismiss()
                                        onConnectionClick()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = CenterVertically,
                                horizontalArrangement = spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Connection & site check",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                if (above) {
                    // Caret pointing DOWN (popup is above the icon)
                    Canvas(
                        modifier = Modifier
                            .width(popupWidthDp)
                            .height(caretHeightDp),
                    ) {
                        if (caretXPx != null) {
                            val cx = caretXPx.toFloat()
                            val hw = caretWidthDp.toPx() / 2f
                            val h = caretHeightDp.toPx()
                            val path = Path().apply {
                                moveTo(cx - hw, 0f)
                                lineTo(cx + hw, 0f)
                                lineTo(cx, h)
                                close()
                            }
                            drawPath(path, surfaceColor)
                        }
                    }
                }
            }
        }
    }
}

/** "Also in 1 more place" / "Also in 3 more places". */
internal fun otherPlacesLabel(count: Int): String =
    if (count == 1) "Also in 1 more place" else "Also in $count more places"

/**
 * The places after the main one: a header row that expands to one compact 48 dp row per place
 * (tap = show in section, info = entry details), so an entry listed in many places stays short.
 */
@Composable
private fun OtherPlaces(
    main: Entry,
    others: List<Entry>,
    onShowInSection: (Entry) -> Unit,
    onEntryDetails: (Entry) -> Unit,
) {
    var expanded by remember(main.id, others.size) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, Motion.standard(), label = "placesChevron")
    Column {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button, onClickLabel = if (expanded) "Hide places" else "Show places") { expanded = !expanded }
                .padding(horizontal = 4.dp),
            verticalAlignment = CenterVertically,
        ) {
            Text(
                text = otherPlacesLabel(others.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(Motion.enter()) + expandVertically(Motion.enter()),
            exit = fadeOut(Motion.exit()) + shrinkVertically(Motion.exit()),
        ) {
            Column {
                others.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(role = Role.Button, onClickLabel = "Show in section") { onShowInSection(entry) }
                            .padding(start = 4.dp),
                        verticalAlignment = CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = placePath(entry),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            // The name only when it differs from the main place (usually it is the same site).
                            if (!entry.name.equals(main.name, ignoreCase = true)) {
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = { onEntryDetails(entry) }) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Entry details",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
