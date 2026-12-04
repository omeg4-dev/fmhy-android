package io.github.omeg4dev.fmhy.ui.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.data.model.ChangeKind
import io.github.omeg4dev.fmhy.nav.LocalBottomBarPadding
import io.github.omeg4dev.fmhy.ui.common.EmptyState
import io.github.omeg4dev.fmhy.ui.common.displayTitle
import io.github.omeg4dev.fmhy.ui.common.enterStagger

private val DIGEST_KINDS: List<ChangeKind> = listOf(
    ChangeKind.ADDED,
    ChangeKind.STARRED,
    ChangeKind.REMOVED,
)

private val SMALLER_KINDS: List<ChangeKind> = listOf(
    ChangeKind.URL_CHANGED,
    ChangeKind.RENAMED,
    ChangeKind.MOVED,
    ChangeKind.UNSTARRED,
    ChangeKind.EDITED,
)

private fun periodShort(p: WhatsNewPeriod): String = when (p) {
    WhatsNewPeriod.SINCE_LAST_VISIT -> "New"
    WhatsNewPeriod.DAY -> "Day"
    WhatsNewPeriod.WEEK -> "Week"
    WhatsNewPeriod.MONTH -> "Month"
}

private fun periodHeadlineSuffix(p: WhatsNewPeriod): String = when (p) {
    WhatsNewPeriod.SINCE_LAST_VISIT -> "changes since your last visit"
    WhatsNewPeriod.DAY -> "changes today"
    WhatsNewPeriod.WEEK -> "changes this week"
    WhatsNewPeriod.MONTH -> "changes this month"
}

private fun digestTitle(kind: ChangeKind): String = when (kind) {
    ChangeKind.ADDED -> "New sites"
    ChangeKind.STARRED -> "Now starred"
    ChangeKind.REMOVED -> "Removed"
    else -> kind.label()
}

private fun digestFooter(kind: ChangeKind, count: Int): String = when (kind) {
    ChangeKind.ADDED -> "See all $count new sites"
    ChangeKind.STARRED -> "See all $count now starred"
    ChangeKind.REMOVED -> "See all $count removed"
    else -> "See all $count"
}

private fun smallerChipText(kind: ChangeKind, count: Int): String = when (kind) {
    ChangeKind.URL_CHANGED -> if (count == 1) "1 new link" else "$count new links"
    ChangeKind.RENAMED -> "$count renamed"
    ChangeKind.MOVED -> "$count moved"
    ChangeKind.UNSTARRED -> "$count unstarred"
    ChangeKind.EDITED -> "$count edited"
    else -> "$count"
}

@Composable
fun WhatsNewSearchField(
    text: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text("Search changes") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            capitalization = KeyboardCapitalization.None,
            imeAction = ImeAction.Search,
        ),
    )
}

/** Landing screen of What's new: digest of notable kinds, mix bar, smaller changes, and scope chips. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WhatsNewHub(
    state: WhatsNewUiState,
    onSetPeriod: (WhatsNewPeriod) -> Unit,
    onOpenAll: () -> Unit,
    onOpenKind: (ChangeKind) -> Unit,
    onOpenScope: (WhatsNewScope) -> Unit,
    onOpenCard: (ChangeCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sectionTitles = remember(state.availableSections) {
        state.availableSections.associate { it.id to it.displayTitle }
    }
    val hasSmallerChanges = remember(state.counts) {
        SMALLER_KINDS.any { (state.counts[it] ?: 0) > 0 }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp,
            bottom = LocalBottomBarPadding.current + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "period") {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WhatsNewPeriod.entries.forEach { p ->
                        val selected = state.period == p
                        FilterChip(
                            selected = selected,
                            onClick = { onSetPeriod(p) },
                            label = { Text(periodShort(p)) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            } else null,
                        )
                    }
                }
                if (state.period == WhatsNewPeriod.SINCE_LAST_VISIT) {
                    Text(
                        text = sinceLastVisitLabel(state.cutoffTs, System.currentTimeMillis() / 1000),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                }
            }
        }

        item(key = "headline") {
            DigestHeadline(
                state = state,
                onOpenAll = onOpenAll,
                modifier = Modifier.enterStagger(0),
            )
        }

        when {
            state.isLoading -> {
                items(3, key = { "loading_$it" }) { idx ->
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .enterStagger(1 + idx),
                    ) {}
                }
                item(key = "scopes") {
                    ScopeChipsRow(
                        hasFollows = state.hasFollows,
                        onOpenScope = onOpenScope,
                        modifier = Modifier.enterStagger(4),
                    )
                }
            }

            state.totalCards == 0 -> {
                item(key = "empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (state.period == WhatsNewPeriod.SINCE_LAST_VISIT) {
                            EmptyState(
                                icon = Icons.Rounded.CheckCircle,
                                title = "Nothing new since your last visit",
                                body = "You are up to date.",
                                actionLabel = "Show this week",
                                onAction = { onSetPeriod(WhatsNewPeriod.WEEK) },
                            )
                        } else {
                            EmptyState(
                                icon = Icons.Outlined.HistoryToggleOff,
                                title = "No changes in this period",
                                body = "Try a longer period.",
                                actionLabel = "Show this month",
                                onAction = { onSetPeriod(WhatsNewPeriod.MONTH) },
                            )
                        }
                        Text(
                            text = "or pick Day · Week · Month above",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            else -> {
                var staggerIdx = 1
                DIGEST_KINDS.forEach { kind ->
                    val count = state.counts[kind] ?: 0
                    if (count > 0) {
                        val idx = staggerIdx++
                        item(key = "digest_${kind.name}") {
                            DigestKindCard(
                                kind = kind,
                                count = count,
                                previews = state.previews[kind].orEmpty().take(2),
                                sectionTitles = sectionTitles,
                                onOpenKind = { onOpenKind(kind) },
                                onOpenCard = onOpenCard,
                                modifier = Modifier.enterStagger(idx),
                            )
                        }
                    }
                }

                if (hasSmallerChanges) {
                    val idx = staggerIdx++
                    item(key = "smaller") {
                        SmallerChangesCard(
                            counts = state.counts,
                            onOpenKind = onOpenKind,
                            modifier = Modifier.enterStagger(idx),
                        )
                    }
                }

                val scopesIdx = staggerIdx
                item(key = "scopes") {
                    ScopeChipsRow(
                        hasFollows = state.hasFollows,
                        onOpenScope = onOpenScope,
                        modifier = Modifier.enterStagger(scopesIdx),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DigestHeadline(
    state: WhatsNewUiState,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val segments = remember(state.counts) { WhatsNewGrouping.mixSegments(state.counts) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (state.isLoading) "–" else "${state.totalCards}",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = periodHeadlineSuffix(state.period),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onOpenAll) {
                Text("See all ›")
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp)),
        ) {
            if (state.isLoading || state.totalCards == 0 || segments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            } else {
                segments.forEach { (kind, fraction) ->
                    Box(
                        modifier = Modifier
                            .weight(fraction)
                            .fillMaxHeight()
                            .background(kind.style().contentColor),
                    )
                }
            }
        }

        if (!state.isLoading && state.totalCards > 0) {
            val legendKinds = listOf(
                ChangeKind.ADDED to "new",
                ChangeKind.REMOVED to "removed",
                ChangeKind.STARRED to "starred",
            )
            val otherCount = SMALLER_KINDS.sumOf { state.counts[it] ?: 0 }
            val hasLegend = legendKinds.any { (k, _) -> (state.counts[k] ?: 0) > 0 } || otherCount > 0

            if (hasLegend) {
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    legendKinds.forEach { (kind, word) ->
                        val count = state.counts[kind] ?: 0
                        if (count > 0) {
                            val dotColor = kind.style().contentColor
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = dotColor)) { append("●") }
                                    append(" $count $word")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (otherCount > 0) {
                        Text(
                            text = "● $otherCount other",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DigestKindCard(
    kind: ChangeKind,
    count: Int,
    previews: List<ChangeCard>,
    sectionTitles: Map<String, String>,
    onOpenKind: () -> Unit,
    onOpenCard: (ChangeCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = kind.style()
    val isRemoved = kind == ChangeKind.REMOVED

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenKind)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(look.containerColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = look.icon,
                        contentDescription = null,
                        tint = look.contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = digestTitle(kind),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "$count ›",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = look.contentColor,
                )
            }

            previews.forEach { card ->
                val secondLine = if (isRemoved) {
                    "Tap for replacements"
                } else {
                    card.entry?.description?.ifBlank { null }
                        ?: cardSubsectionTitle(card, sectionTitles)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCard(card) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (isRemoved) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (secondLine.isNotBlank()) {
                        Text(
                            text = secondLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            TextButton(
                onClick = onOpenKind,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
            ) {
                Text(digestFooter(kind, count))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmallerChangesCard(
    counts: Map<ChangeKind, Int>,
    onOpenKind: (ChangeKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Smaller changes",
                style = MaterialTheme.typography.titleSmall,
            )
            // Each clickable Surface already reserves a 48 dp touch target, which spaces the rows.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SMALLER_KINDS.forEach { kind ->
                    val count = counts[kind] ?: 0
                    if (count > 0) {
                        val look = kind.style()
                        Surface(
                            onClick = { onOpenKind(kind) },
                            shape = RoundedCornerShape(8.dp),
                            color = look.containerColor,
                        ) {
                            Text(
                                text = smallerChipText(kind, count),
                                style = MaterialTheme.typography.labelLarge,
                                color = look.contentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeChipsRow(
    hasFollows: Boolean,
    onOpenScope: (WhatsNewScope) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (hasFollows) {
            AssistChip(
                onClick = { onOpenScope(WhatsNewScope.Following) },
                label = { Text("Following") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsNone,
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                },
            )
        }
        AssistChip(
            onClick = { onOpenScope(WhatsNewScope.Saved) },
            label = { Text("Saved") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(AssistChipDefaults.IconSize),
                )
            },
        )
    }
}
