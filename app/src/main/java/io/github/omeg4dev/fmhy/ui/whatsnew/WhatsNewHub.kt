package io.github.omeg4dev.fmhy.ui.whatsnew

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omeg4dev.fmhy.data.model.ChangeKind
import io.github.omeg4dev.fmhy.nav.LocalBottomBarPadding
import io.github.omeg4dev.fmhy.theme.LocalIsDarkTheme
import io.github.omeg4dev.fmhy.ui.common.EmptyState
import io.github.omeg4dev.fmhy.ui.common.enterStagger

private val SPOTLIGHT_KINDS: List<ChangeKind> = listOf(
    ChangeKind.ADDED,
    ChangeKind.STARRED,
    ChangeKind.REMOVED,
)

private val SECONDARY_KIND_PAIRS: List<Pair<ChangeKind, ChangeKind>> = listOf(
    ChangeKind.URL_CHANGED to ChangeKind.RENAMED,
    ChangeKind.MOVED to ChangeKind.UNSTARRED,
)

internal fun periodCompactLabel(p: WhatsNewPeriod): String = when (p) {
    WhatsNewPeriod.SINCE_LAST_VISIT -> "Since visit"
    WhatsNewPeriod.DAY -> "24h"
    WhatsNewPeriod.WEEK -> "7d"
    WhatsNewPeriod.MONTH -> "30d"
}

private fun spotlightTitle(kind: ChangeKind): String = when (kind) {
    ChangeKind.ADDED -> "New sites"
    ChangeKind.STARRED -> "Starred"
    ChangeKind.REMOVED -> "Removed"
    else -> kind.label()
}

@Composable
fun WhatsNewSearchField(
    text: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null,
    onTrailingBadgeClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text("Search changes…") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = when {
            text.isNotEmpty() -> {
                {
                    IconButton(onClick = { onChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            }
            !trailingBadge.isNullOrBlank() && onTrailingBadgeClick != null -> {
                {
                    val badgeBg = colors.primary.copy(alpha = 0.14f).compositeOver(colors.surface)
                    Surface(
                        onClick = onTrailingBadgeClick,
                        shape = CircleShape,
                        color = badgeBg,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text(
                            text = trailingBadge,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            else -> null
        },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainer,
            unfocusedContainerColor = colors.surfaceContainer,
            unfocusedBorderColor = colors.outlineVariant,
        ),
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            capitalization = KeyboardCapitalization.None,
            imeAction = ImeAction.Search,
        ),
    )
}

/** Zero-scroll Bento Control Hub for What's new: stretches proportionally to the bottom bar on normal phones. */
@Composable
fun WhatsNewHub(
    state: WhatsNewUiState,
    onSetPeriod: (WhatsNewPeriod) -> Unit,
    onSetScope: (WhatsNewScope) -> Unit,
    onChooseSections: () -> Unit,
    onOpenAll: () -> Unit,
    onOpenKind: (ChangeKind) -> Unit,
    onToggleEdits: (Boolean) -> Unit,
    onSetRemember: (Boolean) -> Unit,
    onResetFilters: () -> Unit,
    onManageFollowing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val editsIncluded = state.types.isEmpty() || ChangeKind.EDITED in state.types
    val isCustom = filtersAreCustom(state.period, state.types, state.scope)
    val bottomPad = LocalBottomBarPadding.current + 10.dp
    val minStretchHeight = 520.dp + bottomPad

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val stretched = maxHeight >= minStretchHeight
        val baseModifier = Modifier
            .fillMaxSize()
            .then(if (stretched) Modifier else Modifier.verticalScroll(rememberScrollState()))
            .padding(
                start = 14.dp,
                end = 14.dp,
                top = 2.dp,
                bottom = bottomPad,
            )

        Column(
            modifier = baseModifier,
            verticalArrangement = Arrangement.spacedBy(if (stretched) 11.dp else 8.dp),
        ) {
            ControlDeckCard(
                period = state.period,
                scope = state.scope,
                followCount = state.followCount,
                onSetPeriod = onSetPeriod,
                onSetScope = onSetScope,
                onChooseSections = onChooseSections,
                modifier = Modifier.enterStagger(0),
            )

            HeroActivityCard(
                state = state,
                editsIncluded = editsIncluded,
                isCustom = isCustom,
                stretched = stretched,
                onOpenAll = onOpenAll,
                onResetFilters = onResetFilters,
                modifier = Modifier.enterStagger(1),
            )

            when {
                state.isLoading -> {
                    HubSkeleton(
                        stretched = stretched,
                        modifier = Modifier
                            .then(if (stretched) Modifier.weight(1f) else Modifier)
                            .enterStagger(2),
                    )
                }
                state.totalCards == 0 -> {
                    HubEmptyCard(
                        state = state,
                        stretched = stretched,
                        onSetPeriod = onSetPeriod,
                        onSetScope = onSetScope,
                        onChooseSections = onChooseSections,
                        onResetFilters = onResetFilters,
                        onManageFollowing = onManageFollowing,
                        modifier = Modifier
                            .then(if (stretched) Modifier.weight(1f) else Modifier)
                            .enterStagger(2),
                    )
                }
                else -> {
                    SpotlightTrioRow(
                        counts = state.counts,
                        previews = state.previews,
                        stretched = stretched,
                        onOpenKind = onOpenKind,
                        modifier = Modifier
                            .then(if (stretched) Modifier.weight(1.1f) else Modifier)
                            .enterStagger(2),
                    )

                    SecondaryKindsGrid(
                        counts = state.counts,
                        editsIncluded = editsIncluded,
                        stretched = stretched,
                        onOpenKind = onOpenKind,
                        onToggleEdits = onToggleEdits,
                        modifier = Modifier
                            .then(if (stretched) Modifier.weight(1.32f) else Modifier)
                            .enterStagger(3),
                    )
                }
            }

            PreferencesFooterStrip(
                rememberFilters = state.rememberFilters,
                stretched = stretched,
                onSetRemember = onSetRemember,
                onManageFollowing = onManageFollowing,
                modifier = Modifier.enterStagger(4),
            )
        }
    }
}

@Composable
private fun ControlDeckCard(
    period: WhatsNewPeriod,
    scope: WhatsNewScope,
    followCount: Int,
    onSetPeriod: (WhatsNewPeriod) -> Unit,
    onSetScope: (WhatsNewScope) -> Unit,
    onChooseSections: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val softAccentBg = colors.primary.copy(alpha = 0.14f).compositeOver(colors.surface)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.75f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 32.dp) {
            Column(
                modifier = Modifier.padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        WhatsNewPeriod.entries.forEach { p ->
                            val selected = period == p
                            Surface(
                                onClick = { onSetPeriod(p) },
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) colors.primaryContainer else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    if (selected && p != WhatsNewPeriod.SINCE_LAST_VISIT) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = colors.onPrimaryContainer,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                    }
                                    Text(
                                        text = periodCompactLabel(p),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ScopePill(
                        label = "All",
                        icon = if (scope is WhatsNewScope.All) Icons.Rounded.Check else null,
                        selected = scope is WhatsNewScope.All,
                        softAccentBg = softAccentBg,
                        onClick = { onSetScope(WhatsNewScope.All) },
                        modifier = Modifier.weight(0.76f),
                    )
                    ScopePill(
                        label = "Following",
                        icon = Icons.Outlined.NotificationsNone,
                        badge = followCount.takeIf { it > 0 }?.toString(),
                        selected = scope is WhatsNewScope.Following,
                        softAccentBg = softAccentBg,
                        onClick = { onSetScope(WhatsNewScope.Following) },
                        modifier = Modifier.weight(1.16f),
                    )
                    ScopePill(
                        label = "Saved",
                        icon = Icons.Outlined.BookmarkBorder,
                        selected = scope is WhatsNewScope.Saved,
                        softAccentBg = softAccentBg,
                        onClick = { onSetScope(WhatsNewScope.Saved) },
                        modifier = Modifier.weight(0.86f),
                    )
                    val secCount = (scope as? WhatsNewScope.Sections)?.sections?.size ?: 0
                    ScopePill(
                        label = if (secCount > 0) "$secCount sec" else "Sections",
                        icon = if (secCount > 0) Icons.Rounded.Check else Icons.Outlined.Tune,
                        trailingIcon = Icons.Rounded.ExpandMore,
                        selected = scope is WhatsNewScope.Sections,
                        softAccentBg = softAccentBg,
                        onClick = onChooseSections,
                        modifier = Modifier.weight(1.12f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopePill(
    label: String,
    selected: Boolean,
    softAccentBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    badge: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val bg = if (selected) softAccentBg else colors.surfaceContainerLowest
    val fg = if (selected) colors.primary else colors.onSurfaceVariant
    val border = if (selected) null else BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.8f))

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = border,
        modifier = modifier.height(34.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (badge != null) {
                Spacer(Modifier.width(4.dp))
                Surface(
                    shape = CircleShape,
                    color = colors.onSurface.copy(alpha = 0.10f),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            if (trailingIcon != null) {
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun HeroActivityCard(
    state: WhatsNewUiState,
    editsIncluded: Boolean,
    isCustom: Boolean,
    stretched: Boolean,
    onOpenAll: () -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val segments = remember(state.counts) { WhatsNewGrouping.mixSegments(state.counts) }
    val hiddenEdits = (state.totalCards - state.activeCards).coerceAtLeast(0)
    val subline = when {
        state.isLoading -> "Loading changes…"
        !editsIncluded && hiddenEdits > 0 -> "${state.totalCards} total · $hiddenEdits edits hidden"
        state.totalCards != state.activeCards -> "${state.totalCards} total · custom types"
        state.period == WhatsNewPeriod.SINCE_LAST_VISIT -> {
            val rel = sinceLastVisitLabel(state.cutoffTs, System.currentTimeMillis() / 1000)
                .substringAfter(" · ", "since last visit")
            "${state.totalCards} total · $rel"
        }
        else -> "${state.totalCards} total · ${state.period.label.lowercase()}"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.75f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (stretched) 13.dp else 11.dp),
            verticalArrangement = Arrangement.spacedBy(if (stretched) 11.dp else 9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (state.isLoading) "–" else "${state.activeCards}",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = if (stretched) 32.sp else 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (state.query.isNotBlank()) "matching changes" else "active changes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                        )
                        if (isCustom && !state.isLoading) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onResetFilters)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = subline,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = onOpenAll,
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 13.dp, end = 9.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Open feed",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (stretched) 10.dp else 8.dp)
                    .clip(CircleShape),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (state.isLoading || state.totalCards == 0 || segments.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.surfaceContainerHighest),
                    )
                } else {
                    segments.forEach { (kind, fraction) ->
                        Box(
                            modifier = Modifier
                                .weight(fraction)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(kind.style().contentColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightTrioRow(
    counts: Map<ChangeKind, Int>,
    previews: Map<ChangeKind, List<ChangeCard>>,
    stretched: Boolean,
    onOpenKind: (ChangeKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val iconPlateBg = if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.55f)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SPOTLIGHT_KINDS.forEach { kind ->
            val look = kind.style()
            val count = counts[kind] ?: 0
            val previewCards = previews[kind].orEmpty()
            val cardModifier = Modifier
                .weight(1f)
                .then(if (stretched) Modifier.fillMaxHeight() else Modifier)
                .alpha(if (count == 0) 0.55f else 1f)

            Surface(
                onClick = { onOpenKind(kind) },
                shape = RoundedCornerShape(16.dp),
                color = look.containerColor,
                modifier = cardModifier,
            ) {
                Column(
                    modifier = Modifier
                        .then(if (stretched) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                        .padding(
                            horizontal = 10.dp,
                            vertical = if (stretched) 12.dp else 9.dp,
                        ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (stretched) 28.dp else 24.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(iconPlateBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = look.icon,
                                contentDescription = null,
                                tint = look.contentColor,
                                modifier = Modifier.size(if (stretched) 17.dp else 15.dp),
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = look.contentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    if (stretched) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        Spacer(Modifier.height(6.dp))
                    }

                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = if (stretched) 24.sp else 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = look.contentColor,
                        maxLines = 1,
                    )
                    Text(
                        text = spotlightTitle(kind),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = if (stretched) 13.sp else 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (stretched) {
                        Spacer(Modifier.height(4.dp))
                        val line1 = previewCards.getOrNull(0)?.name ?: "None"
                        val line2 = previewCards.getOrNull(1)?.name.orEmpty()
                        Text(
                            text = line1,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = line2,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        val previewText = remember(previewCards) {
                            WhatsNewGrouping.spotlightPreviewText(previewCards).ifBlank { "None" }
                        }
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecondaryKindsGrid(
    counts: Map<ChangeKind, Int>,
    editsIncluded: Boolean,
    stretched: Boolean,
    onOpenKind: (ChangeKind) -> Unit,
    onToggleEdits: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (stretched) 9.dp else 7.dp),
    ) {
        SECONDARY_KIND_PAIRS.forEach { (left, right) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (stretched) Modifier.weight(1f) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(if (stretched) 9.dp else 7.dp),
            ) {
                SecondaryKindTile(
                    kind = left,
                    count = counts[left] ?: 0,
                    stretched = stretched,
                    onClick = { onOpenKind(left) },
                    modifier = Modifier
                        .weight(1f)
                        .then(if (stretched) Modifier.fillMaxHeight() else Modifier),
                )
                SecondaryKindTile(
                    kind = right,
                    count = counts[right] ?: 0,
                    stretched = stretched,
                    onClick = { onOpenKind(right) },
                    modifier = Modifier
                        .weight(1f)
                        .then(if (stretched) Modifier.fillMaxHeight() else Modifier),
                )
            }
        }

        EditedToggleRow(
            count = counts[ChangeKind.EDITED] ?: 0,
            included = editsIncluded,
            stretched = stretched,
            onOpenEdits = { onOpenKind(ChangeKind.EDITED) },
            onToggleShow = onToggleEdits,
            modifier = if (stretched) Modifier.weight(1.08f).fillMaxHeight() else Modifier,
        )
    }
}

@Composable
private fun SecondaryKindTile(
    kind: ChangeKind,
    count: Int,
    stretched: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val look = kind.style()
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 42.dp) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceContainerLow,
            border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.75f)),
            modifier = modifier
                .defaultMinSize(minHeight = 42.dp)
                .alpha(if (count == 0) 0.55f else 1f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(if (stretched) 30.dp else 26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(look.containerColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = look.icon,
                        contentDescription = null,
                        tint = look.contentColor,
                        modifier = Modifier.size(if (stretched) 17.dp else 15.dp),
                    )
                }
                Text(
                    text = look.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (stretched) 13.5.sp else 12.5.sp,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = if (stretched) 14.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = look.contentColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EditedToggleRow(
    count: Int,
    included: Boolean,
    stretched: Boolean,
    onOpenEdits: () -> Unit,
    onToggleShow: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val look = ChangeKind.EDITED.style()
    val containerColor = if (included) look.containerColor.copy(alpha = 0.55f) else colors.surfaceContainerLow
    val borderColor = if (included) look.contentColor.copy(alpha = 0.45f) else colors.outlineVariant.copy(alpha = 0.85f)

    Surface(
        onClick = onOpenEdits,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(0.5.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .alpha(if (count == 0 && !included) 0.65f else 1f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (stretched) 30.dp else 26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(look.containerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = look.icon,
                    contentDescription = null,
                    tint = look.contentColor,
                    modifier = Modifier.size(if (stretched) 17.dp else 15.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Edited · $count",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (stretched) 13.5.sp else 12.5.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = if (included) "Included in feed · tap row to view" else "Hidden from feed · tap row to view",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = if (stretched) 11.5.sp else 10.5.sp,
                    ),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "Show",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Switch(
                checked = included,
                onCheckedChange = onToggleShow,
                modifier = Modifier.scale(if (stretched) 0.85f else 0.8f),
            )
        }
    }
}

@Composable
private fun PreferencesFooterStrip(
    rememberFilters: Boolean,
    stretched: Boolean,
    onSetRemember: (Boolean) -> Unit,
    onManageFollowing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.75f)),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (stretched) 48.dp else 44.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .toggleable(
                        value = rememberFilters,
                        onValueChange = onSetRemember,
                        role = Role.Switch,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (rememberFilters) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = null,
                    tint = if (rememberFilters) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Remember filters",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Switch(
                    checked = rememberFilters,
                    onCheckedChange = null,
                    modifier = Modifier.scale(0.8f),
                )
            }

            Spacer(Modifier.weight(1f))

            TextButton(onClick = onManageFollowing) {
                Text(
                    text = "Manage following",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun HubSkeleton(
    stretched: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLow
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (stretched) 10.dp else 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (stretched) Modifier.weight(1.1f) else Modifier.height(92.dp)),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(3) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bg,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {}
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (stretched) Modifier.weight(1.32f) else Modifier),
            verticalArrangement = Arrangement.spacedBy(if (stretched) 9.dp else 7.dp),
        ) {
            repeat(2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (stretched) Modifier.weight(1f) else Modifier.height(42.dp)),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    repeat(2) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {}
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bg,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (stretched) Modifier.weight(1.08f) else Modifier.height(48.dp)),
            ) {}
        }
    }
}

@Composable
private fun HubEmptyCard(
    state: WhatsNewUiState,
    stretched: Boolean,
    onSetPeriod: (WhatsNewPeriod) -> Unit,
    onSetScope: (WhatsNewScope) -> Unit,
    onChooseSections: () -> Unit,
    onResetFilters: () -> Unit,
    onManageFollowing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.75f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = if (stretched) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.scope is WhatsNewScope.Following && !state.hasFollows -> {
                    EmptyState(
                        icon = Icons.Outlined.NotificationsNone,
                        title = "No followed sections",
                        body = "Follow sections or subsections to see their updates here.",
                        actionLabel = "Follow sections",
                        onAction = onManageFollowing,
                    )
                }
                state.period == WhatsNewPeriod.SINCE_LAST_VISIT -> {
                    EmptyState(
                        icon = Icons.Rounded.CheckCircle,
                        title = "Nothing new since your last visit",
                        body = "You are up to date.",
                        actionLabel = "Show this week",
                        onAction = { onSetPeriod(WhatsNewPeriod.WEEK) },
                    )
                }
                state.scope is WhatsNewScope.Sections -> {
                    EmptyState(
                        icon = Icons.Outlined.HistoryToggleOff,
                        title = "No changes in picked sections",
                        body = "Try picking more sections or switching to all.",
                        actionLabel = "Choose sections",
                        onAction = onChooseSections,
                    )
                }
                state.scope !is WhatsNewScope.All -> {
                    EmptyState(
                        icon = Icons.Outlined.HistoryToggleOff,
                        title = "Nothing here for this scope",
                        body = "Try all sections or a longer period above.",
                        actionLabel = "Show all sections",
                        onAction = { onSetScope(WhatsNewScope.All) },
                    )
                }
                else -> {
                    EmptyState(
                        icon = Icons.Outlined.HistoryToggleOff,
                        title = "No changes in this period",
                        body = "Try a longer period above.",
                        actionLabel = if (state.period != WhatsNewPeriod.MONTH) "Show this month" else "Reset filters",
                        onAction = {
                            if (state.period != WhatsNewPeriod.MONTH) onSetPeriod(WhatsNewPeriod.MONTH)
                            else onResetFilters()
                        },
                    )
                }
            }
        }
    }
}
