package com.nounish.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nounish.launcher.data.DailyWallpaperRepository
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.ui.theme.LauncherTheme
import com.nounish.launcher.ui.theme.getAccentColor
import kotlin.math.abs

@Composable
fun ThemeSettingsSection(
    settings: LauncherSettings,
    dailyWallpaperStatus: String,
    onAction: (SettingsAction) -> Unit,
    focusItemKey: String? = null
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val listState = rememberLazyListState()

    var showWallpaperDimDialog by remember { mutableStateOf(false) }
    var showWallpaperScaleDialog by remember { mutableStateOf(false) }
    var showChangeWallpaperDialog by remember { mutableStateOf(false) }
    var showManifestUrlDialog by remember { mutableStateOf(false) }
    var showAccentColorDialog by remember { mutableStateOf(false) }
    var showHapticDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }

    val effectiveManifestUrl = DailyWallpaperRepository.resolveManifestUrl(settings.dailyWallpaperManifestUrl)

    var itemCounter = 0
    var targetScrollIdx = -1
    fun track(key: String) {
        if (key == focusItemKey && targetScrollIdx < 0) {
            targetScrollIdx = itemCounter
        }
        itemCounter++
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        track("light_theme")
        item {
            SettingsSwitchRow(
                title = "Light theme",
                subtitle = if (settings.isLightTheme) "Light theme" else "AMOLED Black (Pure #000000)",
                checked = settings.isLightTheme,
                onCheckedChange = { onAction(SettingsAction.ToggleLightTheme(it)) }
            )
        }

        track("show_wallpaper")
        item {
            SettingsSwitchRow(
                title = "Show system wallpaper",
                subtitle = if (settings.showWallpaper) {
                    "Wallpaper visible with ${(settings.wallpaperDimLevel * 100).toInt()}% dark scrim"
                } else {
                    "Pitch black AMOLED background"
                },
                checked = settings.showWallpaper,
                onCheckedChange = { onAction(SettingsAction.ToggleShowWallpaper(it)) }
            )
        }

        track("daily_wallpaper")
        item {
            val host = runCatching { java.net.URI(effectiveManifestUrl).host }.getOrNull() ?: "pip.xpp.wtf"
            SettingsSwitchRow(
                title = "Daily animated wallpaper",
                subtitle = if (settings.enableDailyWallpaper) {
                    "Auto-rotates daily from $host (WebP)"
                } else {
                    "Disabled · Streams & caches daily WebP"
                },
                checked = settings.enableDailyWallpaper,
                onCheckedChange = { onAction(SettingsAction.ToggleEnableDailyWallpaper(it)) }
            )
        }

        track("daily_wallpaper_url")
        item {
            SettingsActionRow(
                title = "Daily wallpaper manifest URL",
                subtitle = settings.dailyWallpaperManifestUrl.ifBlank {
                    "Default (${DailyWallpaperRepository.MANIFEST_URL})"
                },
                onClick = { showManifestUrlDialog = true }
            )
        }

        if (settings.enableDailyWallpaper) {
            track("cycle_daily_wallpaper")
            item {
                SettingsActionRow(
                    title = "Switch daily wallpaper now",
                    subtitle = dailyWallpaperStatus.ifBlank { "Tap to cycle to next wallpaper" },
                    onClick = { onAction(SettingsAction.CycleDailyWallpaper) }
                )
            }

            track("randomize_daily_wallpaper")
            item {
                SettingsActionRow(
                    title = "Randomize wallpaper",
                    subtitle = "Pick a random wallpaper from manifest",
                    onClick = { onAction(SettingsAction.RandomizeDailyWallpaper) }
                )
            }

            track("wallpaper_scale")
            item {
                val scaleLabel = when (settings.dailyWallpaperScaleMode) {
                    "fit_center" -> "Fit screen (Show full artwork)"
                    "fit_xy" -> "Stretch to fill"
                    else -> "Fill screen (Center crop)"
                }
                SettingsActionRow(
                    title = "Wallpaper scale / fit",
                    subtitle = scaleLabel,
                    onClick = { showWallpaperScaleDialog = true }
                )
            }
        }

        if (settings.showWallpaper || settings.enableDailyWallpaper) {
            track("wallpaper_scrim")
            item {
                SettingsActionRow(
                    title = "Wallpaper dark scrim level",
                    subtitle = "${(settings.wallpaperDimLevel * 100).toInt()}% dark overlay",
                    onClick = { showWallpaperDimDialog = true }
                )
            }
        }

        track("change_wallpaper")
        item {
            SettingsActionRow(
                title = "Change wallpaper",
                subtitle = "Choose from gallery or system wallpaper picker",
                onClick = { showChangeWallpaperDialog = true }
            )
        }

        val accentLabel = when (settings.accentColor) {
            "nounish_red" -> "Nounish Red ⌐◨-◨ (#E53935)"
            "warm_amber" -> "Warm Amber (#FFB300)"
            "mint_green" -> "AMOLED Mint Green (#00E676)"
            "slate_blue" -> "Muted Slate (#90A4AE)"
            "lavender" -> "Soft Lavender (#B39DDB)"
            else -> "Pure Monochrome (Default)"
        }

        track("accent_color")
        item {
            SettingsActionRow(
                title = "Accent color",
                subtitle = accentLabel,
                onClick = { showAccentColorDialog = true }
            )
        }

        val hapticLabel = when (settings.hapticFeedbackLevel) {
            "subtle" -> "Subtle (Light Tick)"
            "firm" -> "Firm (Strong)"
            "off" -> "Off (Disabled)"
            else -> "Standard (Default)"
        }

        track("haptics")
        item {
            SettingsActionRow(
                title = "Haptic feedback intensity",
                subtitle = hapticLabel,
                onClick = { showHapticDialog = true }
            )
        }

        track("monospace")
        item {
            SettingsSwitchRow(
                title = "Monospace font",
                subtitle = if (settings.useMonospace) "Monospace" else "System default sans",
                checked = settings.useMonospace,
                onCheckedChange = { onAction(SettingsAction.ToggleMonospace(it)) }
            )
        }

        val fontSizeLabel = when (settings.fontSize) {
            "micro", "tiny" -> "Micro (65%)"
            "extra_small" -> "Extra Small (75%)"
            "small" -> "Small (85%)"
            "compact" -> "Compact (92%)"
            "large" -> "Large (115%)"
            "extra_large" -> "Extra Large (130%)"
            else -> "Default (100%)"
        }

        track("font_size")
        item {
            SettingsActionRow(
                title = "Font size",
                subtitle = fontSizeLabel,
                onClick = { showFontSizeDialog = true }
            )
        }

        track("show_app_icons")
        item {
            SettingsSwitchRow(
                title = "Show app icons",
                subtitle = if (settings.showAppIcons) "App icons displayed beside names" else "Text-only (pure minimalist)",
                checked = settings.showAppIcons,
                onCheckedChange = { onAction(SettingsAction.ToggleShowAppIcons(it)) }
            )
        }

        if (settings.showAppIcons) {
            track("monochrome_icons")
            item {
                SettingsSwitchRow(
                    title = "Monochrome icons",
                    subtitle = if (settings.monochromeIcons) "Minimalist grayscale icons" else "Original app colors",
                    checked = settings.monochromeIcons,
                    onCheckedChange = { onAction(SettingsAction.ToggleMonochromeIcons(it)) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    LaunchedEffect(focusItemKey, targetScrollIdx) {
        if (focusItemKey != null && targetScrollIdx >= 0) {
            listState.animateScrollToItem(targetScrollIdx)
        }
    }

    if (showManifestUrlDialog) {
        SettingsTextInputDialog(
            title = "Daily Wallpaper Manifest URL",
            description = "Enter a JSON manifest URL matching {\"wallpapers\": [{\"id\": \"...\", \"url\": \"https://...\"}]}. Leave blank for default:",
            initialValue = settings.dailyWallpaperManifestUrl,
            onConfirm = { onAction(SettingsAction.UpdateDailyWallpaperManifestUrl(it)) },
            onDismiss = { showManifestUrlDialog = false },
            dismissLabel = if (settings.dailyWallpaperManifestUrl.isNotBlank()) "Reset Default" else "Cancel",
            onSecondaryAction = if (settings.dailyWallpaperManifestUrl.isNotBlank()) {
                { onAction(SettingsAction.UpdateDailyWallpaperManifestUrl("")) }
            } else {
                null
            }
        )
    }

    if (showFontSizeDialog) {
        SettingsOptionDialog(
            title = "Font Size",
            options = listOf(
                "micro" to "Micro (65%)",
                "extra_small" to "Extra Small (75%)",
                "small" to "Small (85%)",
                "compact" to "Compact (92%)",
                "medium" to "Default (100%)",
                "large" to "Large (115%)",
                "extra_large" to "Extra Large (130%)"
            ),
            isSelected = { it == settings.fontSize },
            onSelect = { onAction(SettingsAction.UpdateFontSize(it)) },
            onDismiss = { showFontSizeDialog = false },
            listHeight = 260.dp
        )
    }

    if (showWallpaperDimDialog) {
        SettingsOptionDialog(
            title = "Wallpaper Scrim Level",
            options = listOf(
                0.50f to "50% - Moderate Scrim",
                0.65f to "65% - Balanced Dim",
                0.80f to "80% - Deep AMOLED Dim (Recommended)",
                0.90f to "90% - Ultra Dark",
                0.95f to "95% - Nearly Black"
            ),
            isSelected = { abs(it - settings.wallpaperDimLevel) < 0.05f },
            onSelect = { onAction(SettingsAction.UpdateWallpaperDimLevel(it)) },
            onDismiss = { showWallpaperDimDialog = false },
            listHeight = 240.dp
        )
    }

    if (showWallpaperScaleDialog) {
        val scaleModes = listOf(
            Triple("center_crop", "Fill screen (Center crop)", "Fills screen edge-to-edge, crops overflowing sides"),
            Triple("fit_center", "Fit screen (Show full artwork)", "Shows full image without cropping"),
            Triple("fit_xy", "Stretch to fill", "Stretches to exact screen dimensions")
        )
        AlertDialog(
            onDismissRequest = { showWallpaperScaleDialog = false },
            containerColor = colors.surface,
            title = { Text("Wallpaper Scale / Fit", style = typography.settingsHeading, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    scaleModes.forEach { (key, title, desc) ->
                        val isSelected = settings.dailyWallpaperScaleMode == key ||
                            (key == "center_crop" && settings.dailyWallpaperScaleMode !in listOf("fit_center", "fit_xy"))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAction(SettingsAction.UpdateDailyWallpaperScaleMode(key))
                                    showWallpaperScaleDialog = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = title,
                                style = typography.settingsItem.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                                color = if (isSelected) colors.textPrimary else colors.textSecondary
                            )
                            Text(text = desc, style = typography.settingsDescription, color = colors.textSecondary)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showWallpaperScaleDialog = false }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }

    if (showChangeWallpaperDialog) {
        AlertDialog(
            onDismissRequest = { showChangeWallpaperDialog = false },
            containerColor = colors.surface,
            title = { Text("Change Wallpaper", style = typography.settingsHeading, color = colors.textPrimary) },
            text = {
                Column {
                    Text(
                        text = "Select how you would like to set your wallpaper:",
                        style = typography.settingsDescription,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Text(
                        text = "Choose from Gallery / Photos",
                        style = typography.settingsItem,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showChangeWallpaperDialog = false
                                onAction(SettingsAction.ChangeWallpaperGallery)
                            }
                            .padding(vertical = 12.dp)
                    )
                    Text(
                        text = "System Wallpaper & Style",
                        style = typography.settingsItem,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showChangeWallpaperDialog = false
                                onAction(SettingsAction.ChangeWallpaperSystem)
                            }
                            .padding(vertical = 12.dp)
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showChangeWallpaperDialog = false }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }

    if (showAccentColorDialog) {
        val accents = listOf(
            "monochrome" to "Pure Monochrome (Default)",
            "nounish_red" to "Nounish Red ⌐◨-◨ (#E53935)",
            "warm_amber" to "Warm Amber (#FFB300)",
            "mint_green" to "AMOLED Mint Green (#00E676)",
            "slate_blue" to "Muted Slate (#90A4AE)",
            "lavender" to "Soft Lavender (#B39DDB)"
        )
        AlertDialog(
            onDismissRequest = { showAccentColorDialog = false },
            containerColor = colors.surface,
            title = { Text("Accent Color", style = typography.settingsHeading, color = colors.textPrimary) },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(accents) { (key, label) ->
                        val isSelected = key == settings.accentColor
                        val previewColor = getAccentColor(key, settings.isLightTheme)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAction(SettingsAction.UpdateAccentColor(key))
                                    showAccentColorDialog = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .background(previewColor, RoundedCornerShape(8.dp))
                                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                style = typography.settingsItem.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                                color = if (isSelected) previewColor else colors.textSecondary
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAccentColorDialog = false }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }

    if (showHapticDialog) {
        SettingsOptionDialog(
            title = "Haptic Feedback",
            options = listOf(
                "standard" to "Standard (Default)",
                "subtle" to "Subtle (Light Tick)",
                "firm" to "Firm (Strong)",
                "off" to "Off (Disabled)"
            ),
            isSelected = { it == settings.hapticFeedbackLevel },
            onSelect = { onAction(SettingsAction.UpdateHapticFeedbackLevel(it)) },
            onDismiss = { showHapticDialog = false },
            listHeight = 200.dp,
            highlightAccent = true
        )
    }
}
