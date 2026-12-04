package io.github.omeg4dev.fmhy.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omeg4dev.fmhy.R
import io.github.omeg4dev.fmhy.data.AppIcon
import io.github.omeg4dev.fmhy.data.ColorSource
import io.github.omeg4dev.fmhy.data.ThemeMode
import io.github.omeg4dev.fmhy.nav.BottomBarStyle
import io.github.omeg4dev.fmhy.theme.ACCENT_PRESETS
import io.github.omeg4dev.fmhy.theme.CHRISTMAS_PALETTE
import io.github.omeg4dev.fmhy.theme.ChristmasSeason
import io.github.omeg4dev.fmhy.theme.LocalIsDarkTheme
import io.github.omeg4dev.fmhy.theme.colors
import io.github.omeg4dev.fmhy.theme.paletteColorScheme
import io.github.omeg4dev.fmhy.theme.paletteFor
import io.github.omeg4dev.fmhy.theme.withVividMaterialYou
import io.github.omeg4dev.fmhy.ui.common.EntryRow
import io.github.omeg4dev.fmhy.ui.common.Motion
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearancePage(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    extraRows: LazyListScope.() -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appearance = state.appearance
    val christmasPrefs by viewModel.christmasPrefs.collectAsStateWithLifecycle()
    val inSeason = remember { ChristmasSeason.inSeason(ChristmasSeason.today()) }
    val previewEntry by viewModel.previewEntry.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val haptics = rememberHaptics()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Appearance") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.navigationBars,
        modifier = modifier,
    ) { innerPadding ->
        val eChristmas = SettingsCatalog.appearanceChristmas
        val eTheme = SettingsCatalog.appearanceTheme
        val ePureBlack = SettingsCatalog.appearancePureBlack
        val eAccent = SettingsCatalog.appearanceAccentColor
        val eBottomBar = SettingsCatalog.appearanceBottomBarStyle
        val eTextSize = SettingsCatalog.appearanceTextSize
        val eAppIcon = SettingsCatalog.appearanceAppIcon

        val sectionSettingIds = remember(inSeason) {
            buildList {
                if (inSeason) add(listOf(eChristmas.id))
                add(listOf(eTheme.id, ePureBlack.id))
                add(listOf(eAccent.id))
                add(listOf(eTextSize.id))
                add(listOf(eBottomBar.id))
                add(listOf(eAppIcon.id))
            }
        }
        val listState = rememberFocusedListState(sectionSettingIds)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (inSeason) {
                item {
                    SettingsSection {
                        SwitchRow(
                            title = eChristmas.title,
                            summary = eChristmas.description,
                            checked = christmasPrefs.mode,
                            settingId = eChristmas.id,
                            onChange = { enabled ->
                                if (enabled) viewModel.enableChristmas() else viewModel.disableChristmas()
                            },
                        )
                    }
                }
            }

            // Theme section
            item {
                SettingsSection(title = eTheme.title) {
                    ChoiceRow(
                        title = eTheme.title,
                        options = listOf(
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Light",
                            ThemeMode.DARK to "Dark",
                        ),
                        selected = appearance.themeMode,
                        settingId = eTheme.id,
                        onSelect = { viewModel.setThemeMode(it) },
                    )
                    SettingsDivider()
                    SwitchRow(
                        title = ePureBlack.title,
                        summary = if (isDark) ePureBlack.description else "Only in dark mode",
                        checked = appearance.pureBlack,
                        enabled = isDark,
                        settingId = ePureBlack.id,
                        onChange = { viewModel.setPureBlack(it) },
                    )
                }
            }

            // Accent section
            item {
                val fmhyDots = remember(appearance.accentSeed, isDark) {
                    paletteDots(appearance.accentSeed, isDark)
                }
                val isMaterialYouAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                val materialYouPreviewScheme = remember(isDark, isMaterialYouAvailable) {
                    if (isMaterialYouAvailable) {
                        val scheme = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                        scheme.withVividMaterialYou(context, isDark)
                    } else {
                        null
                    }
                }
                val materialYouDots = remember(materialYouPreviewScheme, isDark, fmhyDots) {
                    materialYouPreviewScheme?.let { materialYouDots(it, isDark) } ?: fmhyDots
                }

                SettingsSection(
                    title = eAccent.title,
                    modifier = Modifier.settingHighlight(eAccent.id),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Accent Card
                        val isFmhySelected = appearance.colorSource == ColorSource.FMHY
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .selectable(
                                    selected = isFmhySelected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.setColorSource(ColorSource.FMHY)
                                    }
                                ),
                            border = BorderStroke(
                                if (isFmhySelected) 2.dp else 1.dp,
                                if (isFmhySelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(bottom = 12.dp)
                                ) {
                                    listOf(
                                        fmhyDots.accent,
                                        fmhyDots.selected,
                                        fmhyDots.tip,
                                    ).forEach { color ->
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .background(color, CircleShape)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Accent", style = MaterialTheme.typography.titleSmall)
                                    if (isFmhySelected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Material You Card
                        val isMaterialYouSelected = appearance.colorSource == ColorSource.MATERIAL_YOU
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .selectable(
                                    selected = isMaterialYouSelected,
                                    enabled = isMaterialYouAvailable,
                                    role = Role.RadioButton,
                                    onClick = {
                                        if (isMaterialYouAvailable) {
                                            haptics.tick()
                                            viewModel.setColorSource(ColorSource.MATERIAL_YOU)
                                        }
                                    }
                                )
                                .then(if (!isMaterialYouAvailable) Modifier.alpha(0.38f) else Modifier),
                            border = BorderStroke(
                                if (isMaterialYouSelected) 2.dp else 1.dp,
                                if (isMaterialYouSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(bottom = 12.dp)
                                ) {
                                    listOf(
                                        materialYouDots.accent,
                                        materialYouDots.selected,
                                        materialYouDots.tip,
                                    ).forEach { color ->
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .background(color, CircleShape)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Material You", style = MaterialTheme.typography.titleSmall)
                                    if (isMaterialYouSelected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (!isMaterialYouAvailable) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Needs Android 12+",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (appearance.colorSource == ColorSource.FMHY) {
                        var showCustomDialog by remember { mutableStateOf(false) }
                        val isCustomSelected = ACCENT_PRESETS.none { it.seed == appearance.accentSeed } &&
                            (!inSeason || appearance.accentSeed != CHRISTMAS_PALETTE.seed)

                        SettingsDivider()

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ACCENT_PRESETS.forEach { preset ->
                                val swatch = paletteFor(preset.seed)?.colors(isDark)?.accent ?: Color(preset.seed)
                                val isSelected = appearance.accentSeed == preset.seed
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .background(swatch, CircleShape)
                                        .selectable(
                                            selected = isSelected,
                                            role = Role.RadioButton,
                                            onClick = {
                                                haptics.tick()
                                                viewModel.setAccentSeed(preset.seed)
                                            }
                                        )
                                        .semantics { contentDescription = preset.name },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = if (swatch.luminance() > 0.4f) Color.Black else Color.White,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }

                            if (inSeason) {
                                val christmasRed = CHRISTMAS_PALETTE.colors(isDark).accent
                                val christmasGreen = Color(0xFF2E7D32)
                                val isChristmasSelected = appearance.accentSeed == CHRISTMAS_PALETTE.seed
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .then(
                                            if (isChristmasSelected) {
                                                Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clip(CircleShape)
                                        .selectable(
                                            selected = isChristmasSelected,
                                            role = Role.RadioButton,
                                            onClick = {
                                                haptics.tick()
                                                viewModel.applyChristmasPalette()
                                            }
                                        )
                                        .semantics { contentDescription = "Christmas" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val w = size.width
                                        val h = size.height
                                        drawPath(
                                            path = Path().apply {
                                                moveTo(0f, 0f)
                                                lineTo(w, 0f)
                                                lineTo(0f, h)
                                                close()
                                            },
                                            color = christmasRed,
                                        )
                                        drawPath(
                                            path = Path().apply {
                                                moveTo(w, 0f)
                                                lineTo(w, h)
                                                lineTo(0f, h)
                                                close()
                                            },
                                            color = christmasGreen,
                                        )
                                    }
                                    if (isChristmasSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }

                            val customColor = remember(appearance.accentSeed, isDark) {
                                paletteColorScheme(appearance.accentSeed, isDark).primary
                            }
                            val customOnColor = remember(appearance.accentSeed, isDark) {
                                paletteColorScheme(appearance.accentSeed, isDark).onPrimary
                            }

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .then(
                                        if (isCustomSelected) {
                                            Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .background(if (isCustomSelected) customColor else MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                    .selectable(
                                        selected = isCustomSelected,
                                        role = Role.RadioButton,
                                        onClick = {
                                            showCustomDialog = true
                                        }
                                    )
                                    .semantics { contentDescription = "Custom" },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isCustomSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = customOnColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        if (showCustomDialog) {
                            CustomColorDialog(
                                initialSeed = appearance.accentSeed,
                                isDark = isDark,
                                onDismiss = { showCustomDialog = false },
                                onConfirm = { seed ->
                                    viewModel.setAccentSeed(seed)
                                }
                            )
                        }
                    }
                }
            }

            // Text size section
            item {
                SettingsSection(
                    title = eTextSize.title,
                ) {
                    var textScaleSliderValue by remember(appearance.textScale) {
                        mutableFloatStateOf(appearance.textScale)
                    }
                    SliderRow(
                        title = eTextSize.title,
                        value = textScaleSliderValue,
                        valueRange = 0.85f..1.30f,
                        steps = 8,
                        valueLabel = "${(textScaleSliderValue * 100).roundToInt()} %",
                        settingId = eTextSize.id,
                        onValueChange = { textScaleSliderValue = it },
                        onValueChangeFinished = { viewModel.setTextScale(textScaleSliderValue) },
                    )
                    val currentDensity = LocalDensity.current
                    val previewFontScale = if (appearance.textScale > 0f) {
                        (currentDensity.fontScale / appearance.textScale) * textScaleSliderValue
                    } else {
                        currentDensity.fontScale * textScaleSliderValue
                    }
                    CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, previewFontScale)) {
                        Column(modifier = Modifier.padding(bottom = 8.dp)) {
                            Text(
                                text = "Preview",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Box {
                                    EntryRow(
                                        entry = previewEntry,
                                        onOpenUrl = {},
                                        modifier = Modifier.clearAndSetSemantics {},
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent().changes.forEach { it.consume() }
                                                    }
                                                }
                                            },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom bar section
            item {
                SettingsSection(
                    title = "Bottom bar",
                    modifier = Modifier.settingHighlight(eBottomBar.id),
                ) {
                    ListItem(
                        headlineContent = {
                            SettingsRowTitle(eBottomBar.title)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    BottomBarStyle.entries.forEach { style ->
                        BottomBarStyleRow(
                            style = style,
                            selected = appearance.bottomBarStyle == style,
                            onClick = { viewModel.setBottomBarStyle(style) },
                        )
                    }
                }
            }

            // App icon section
            item {
                var selectedIcon by remember(appearance.appIcon) {
                    mutableStateOf(appearance.appIcon)
                }
                var showLight by remember { mutableStateOf(appearance.appIcon.light) }
                val hasChanged = selectedIcon != appearance.appIcon

                SettingsSection(
                    title = eAppIcon.title,
                    modifier = Modifier.settingHighlight(eAppIcon.id),
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        SegmentedButton(
                            selected = !showLight,
                            onClick = {
                                if (showLight) {
                                    haptics.tick()
                                    showLight = false
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                SegmentedButtonDefaults.Icon(active = !showLight) {
                                    Icon(
                                        imageVector = Icons.Default.DarkMode,
                                        contentDescription = null,
                                        modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                                    )
                                }
                            },
                            label = { Text("Dark") },
                        )
                        SegmentedButton(
                            selected = showLight,
                            onClick = {
                                if (!showLight) {
                                    haptics.tick()
                                    showLight = true
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                SegmentedButtonDefaults.Icon(active = showLight) {
                                    Icon(
                                        imageVector = Icons.Default.LightMode,
                                        contentDescription = null,
                                        modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                                    )
                                }
                            },
                            label = { Text("Light") },
                        )
                    }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        maxItemsInEachRow = 4,
                    ) {
                        val icons = remember(showLight, inSeason, appearance.appIcon) {
                            val base = AppIcon.entries.filter {
                                !it.hidden && it != AppIcon.CHRISTMAS && it.light == showLight
                            }
                            if (inSeason || appearance.appIcon == AppIcon.CHRISTMAS) {
                                listOf(AppIcon.CHRISTMAS) + base
                            } else {
                                base
                            }
                        }
                        icons.forEach { icon ->
                            val isSelected = selectedIcon == icon
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clickable(
                                        role = Role.RadioButton,
                                        onClick = {
                                            haptics.tick()
                                            selectedIcon = icon
                                        },
                                    )
                                    .padding(vertical = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(64.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppIconPreview(
                                        icon = icon,
                                        size = 64.dp,
                                        modifier = Modifier.then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    3.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(percent = 30),
                                                )
                                            } else {
                                                Modifier.border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                                    RoundedCornerShape(percent = 30),
                                                )
                                            }
                                        ),
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .offset(x = 2.dp, y = 2.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = icon.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = hasChanged,
                        enter = fadeIn(Motion.enter()) + expandVertically(Motion.enter()),
                        exit = fadeOut(Motion.exit()) + shrinkVertically(Motion.exit()),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            SettingsDivider()

                            Spacer(modifier = Modifier.height(16.dp))

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                                ) {
                                    AppIconPreview(
                                        icon = selectedIcon,
                                        size = 96.dp,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "FMHY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "The new icon appears after you leave the app. Some launchers remove the app from the home screen when its icon changes; add it again from the app drawer if needed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                            ) {
                                TextButton(
                                    onClick = {
                                        selectedIcon = appearance.appIcon
                                    },
                                ) {
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = {
                                        haptics.success()
                                        if (selectedIcon == AppIcon.CHRISTMAS) {
                                            viewModel.applyChristmasIcon()
                                        } else {
                                            viewModel.setAppIcon(selectedIcon)
                                        }
                                    },
                                ) {
                                    Text("Apply")
                                }
                            }
                        }
                    }
                }
            }

            extraRows()
        }
    }
}

@Composable
private fun AppIconPreview(
    icon: AppIcon,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(percent = 30)
    val bgColor = iconBackgroundColor(icon)
    val fgRes = iconForegroundRes(icon)
    val fgSize = size * 1.5f

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(fgRes),
            contentDescription = null,
            modifier = Modifier.size(fgSize),
        )
    }
}

private fun iconBackgroundColor(icon: AppIcon): Color =
    if (icon.light) Color(0xFFFFFFFF) else Color(0xFF000000)

private fun iconForegroundRes(icon: AppIcon): Int = when (icon) {
    AppIcon.DEFAULT, AppIcon.BLACK -> R.drawable.ic_launcher_foreground
    AppIcon.UWU -> R.drawable.ic_launcher_uwu_foreground
    AppIcon.SIMPLE -> R.drawable.ic_launcher_monochrome
    AppIcon.LIGHT -> R.drawable.ic_launcher_fg_light
    AppIcon.SIMPLE_LIGHT -> R.drawable.ic_launcher_fg_simple_light
    AppIcon.MONOCHROME -> R.drawable.ic_launcher_fg_purple
    AppIcon.PURPLE_LIGHT -> R.drawable.ic_launcher_fg_purple_light
    AppIcon.BLUE -> R.drawable.ic_launcher_fg_blue
    AppIcon.BLUE_LIGHT -> R.drawable.ic_launcher_fg_blue_light
    AppIcon.GREEN -> R.drawable.ic_launcher_fg_green
    AppIcon.GREEN_LIGHT -> R.drawable.ic_launcher_fg_green_light
    AppIcon.RED -> R.drawable.ic_launcher_fg_red
    AppIcon.RED_LIGHT -> R.drawable.ic_launcher_fg_red_light
    AppIcon.CHRISTMAS -> R.drawable.ic_launcher_fg_christmas
}

@Composable
private fun BottomBarStyleRow(
    style: BottomBarStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    ListItem(
        headlineContent = {
            SettingsRowTitle(style.label)
        },
        leadingContent = {
            BottomBarPreview(style = style)
        },
        trailingContent = {
            RadioButton(
                selected = selected,
                onClick = null,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            ),
    )
}

@Composable
private fun BottomBarPreview(
    style: BottomBarStyle,
    modifier: Modifier = Modifier,
) {
    val backdropColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val barColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val barBorder = MaterialTheme.colorScheme.outlineVariant
    val activeDotColor = MaterialTheme.colorScheme.primary
    val inactiveDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .size(width = 56.dp, height = 28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(backdropColor)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            when (style) {
                BottomBarStyle.CLASSIC -> {
                    val barH = 13.dp.toPx()
                    val barTop = h - barH
                    drawRect(
                        color = barColor,
                        topLeft = Offset(0f, barTop),
                        size = Size(w, barH),
                    )
                    drawLine(
                        color = barBorder.copy(alpha = 0.5f),
                        start = Offset(0f, barTop),
                        end = Offset(w, barTop),
                        strokeWidth = 1.dp.toPx(),
                    )
                    val dotY = barTop + barH / 2f
                    drawCircle(color = activeDotColor, radius = 2.dp.toPx(), center = Offset(w * 0.25f, dotY))
                    drawCircle(color = inactiveDotColor, radius = 1.8.dp.toPx(), center = Offset(w * 0.50f, dotY))
                    drawCircle(color = inactiveDotColor, radius = 1.8.dp.toPx(), center = Offset(w * 0.75f, dotY))
                }
                BottomBarStyle.ROUNDED_TOP -> {
                    val barH = 13.dp.toPx()
                    val barTop = h - barH
                    val cornerR = 5.dp.toPx()
                    val path = Path().apply {
                        moveTo(0f, h)
                        lineTo(0f, barTop + cornerR)
                        quadraticTo(0f, barTop, cornerR, barTop)
                        lineTo(w - cornerR, barTop)
                        quadraticTo(w, barTop, w, barTop + cornerR)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(path, color = barColor)
                    val borderPath = Path().apply {
                        moveTo(0f, barTop + cornerR)
                        quadraticTo(0f, barTop, cornerR, barTop)
                        lineTo(w - cornerR, barTop)
                        quadraticTo(w, barTop, w, barTop + cornerR)
                    }
                    drawPath(borderPath, color = barBorder.copy(alpha = 0.6f), style = Stroke(width = 1.dp.toPx()))

                    val dotY = barTop + barH / 2f
                    drawCircle(color = activeDotColor, radius = 2.dp.toPx(), center = Offset(w * 0.25f, dotY))
                    drawCircle(color = inactiveDotColor, radius = 1.8.dp.toPx(), center = Offset(w * 0.50f, dotY))
                    drawCircle(color = inactiveDotColor, radius = 1.8.dp.toPx(), center = Offset(w * 0.75f, dotY))
                }
                BottomBarStyle.FLOATING -> {
                    val pillW = 42.dp.toPx()
                    val pillH = 11.dp.toPx()
                    val pillLeft = (w - pillW) / 2f
                    val pillTop = h - pillH - 2.5.dp.toPx()
                    val r = pillH / 2f

                    // Shadow
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.18f),
                        topLeft = Offset(pillLeft, pillTop + 1.2.dp.toPx()),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(r, r),
                    )
                    // Bubble body
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(r, r),
                    )
                    // Bubble border
                    drawRoundRect(
                        color = barBorder,
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    val dotY = pillTop + pillH / 2f
                    drawCircle(color = activeDotColor, radius = 1.8.dp.toPx(), center = Offset(pillLeft + pillW * 0.25f, dotY))
                    drawCircle(color = inactiveDotColor, radius = 1.6.dp.toPx(), center = Offset(pillLeft + pillW * 0.50f, dotY))
                    drawCircle(color = inactiveDotColor, radius = 1.6.dp.toPx(), center = Offset(pillLeft + pillW * 0.75f, dotY))
                }
                BottomBarStyle.SELECTED_LABEL_ONLY -> {
                    val barH = 12.dp.toPx()
                    val barTop = h - barH
                    drawRect(
                        color = barColor,
                        topLeft = Offset(0f, barTop),
                        size = Size(w, barH),
                    )
                    drawLine(
                        color = barBorder.copy(alpha = 0.5f),
                        start = Offset(0f, barTop),
                        end = Offset(w, barTop),
                        strokeWidth = 1.dp.toPx(),
                    )
                    val activeDotY = barTop + 3.5.dp.toPx()
                    drawCircle(color = activeDotColor, radius = 1.6.dp.toPx(), center = Offset(w * 0.25f, activeDotY))
                    drawRoundRect(
                        color = activeDotColor,
                        topLeft = Offset(w * 0.25f - 3.5.dp.toPx(), barTop + 7.dp.toPx()),
                        size = Size(7.dp.toPx(), 1.5.dp.toPx()),
                        cornerRadius = CornerRadius(0.75.dp.toPx(), 0.75.dp.toPx()),
                    )
                    val otherDotY = barTop + barH / 2f
                    drawCircle(color = inactiveDotColor, radius = 1.8.dp.toPx(), center = Offset(w * 0.50f, otherDotY))
                    drawCircle(color = inactiveDotColor, radius = 1.8.dp.toPx(), center = Offset(w * 0.75f, otherDotY))
                }
            }
        }
    }
}
