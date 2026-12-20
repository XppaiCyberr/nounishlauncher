package com.nounish.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.model.AppItem
import com.nounish.launcher.ui.theme.LauncherTheme
import com.nounish.launcher.util.SystemNavigationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GeneralSettingsSection(
    settings: LauncherSettings,
    allApps: List<AppItem>,
    onAction: (SettingsAction) -> Unit,
    focusItemKey: String? = null
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var showClockFormatDialog by remember { mutableStateOf(false) }
    var showDateFormatDialog by remember { mutableStateOf(false) }
    var showCornerTextDialog by remember { mutableStateOf(false) }
    var showNotePositionDialog by remember { mutableStateOf(false) }
    var showSwipeDownDialog by remember { mutableStateOf(false) }
    var showSystemNavDialog by remember { mutableStateOf(false) }
    var showAppPickerForSwipe by remember { mutableStateOf<String?>(null) }

    val swipeLeftAppName = remember(settings.swipeLeftPackage, allApps) {
        settings.swipeLeftPackage?.let { AppItem.findByStoredId(allApps, it)?.displayLabel } ?: "None"
    }
    val swipeRightAppName = remember(settings.swipeRightPackage, allApps) {
        settings.swipeRightPackage?.let { AppItem.findByStoredId(allApps, it)?.displayLabel } ?: "None"
    }

    var itemCounter = 0
    var targetScrollIdx = -1
    fun track(key: String) {
        if (key == focusItemKey && targetScrollIdx < 0) {
            targetScrollIdx = itemCounter
        }
        itemCounter++
    }
    fun trackSpacer() { itemCounter++ }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        track("default_launcher")
        item {
            SettingsActionRow(
                title = "Set as default launcher",
                subtitle = "Set Nounish Launcher as your home app",
                onClick = { openDefaultLauncherSettings(context) }
            )
        }

        trackSpacer()
        item { SettingsSectionHeader(title = "Clock & Date") }

        track("show_clock")
        item {
            SettingsSwitchRow(
                title = "Show clock",
                checked = settings.showClock,
                onCheckedChange = { onAction(SettingsAction.ToggleShowClock(it)) }
            )
        }

        if (settings.showClock) {
            val clockFormatLabel = when (settings.clockTimeFormat) {
                "24h" -> "24-hour (14:30)"
                "12h" -> "12-hour with AM/PM (2:30 PM)"
                "12h_no_am_pm" -> "12-hour (2:30)"
                else -> "System default"
            }
            track("clock_format")
            item {
                SettingsActionRow(
                    title = "Clock format",
                    subtitle = clockFormatLabel,
                    onClick = { showClockFormatDialog = true }
                )
            }
            track("show_seconds")
            item {
                SettingsSwitchRow(
                    title = "Show seconds",
                    subtitle = if (settings.showClockSeconds) "Seconds displayed (:ss)" else "Seconds hidden",
                    checked = settings.showClockSeconds,
                    onCheckedChange = { onAction(SettingsAction.ToggleClockSeconds(it)) }
                )
            }
        }

        track("show_date")
        item {
            SettingsSwitchRow(
                title = "Show date",
                checked = settings.showDate,
                onCheckedChange = { onAction(SettingsAction.ToggleShowDate(it)) }
            )
        }

        if (settings.showDate) {
            val datePreview = try {
                SimpleDateFormat(settings.dateFormatPattern, Locale.getDefault()).format(Date())
            } catch (_: Exception) {
                settings.dateFormatPattern
            }
            track("date_format")
            item {
                SettingsActionRow(
                    title = "Date format",
                    subtitle = datePreview,
                    onClick = { showDateFormatDialog = true }
                )
            }
        }

        trackSpacer()
        item { SettingsSectionHeader(title = "Home Screen Details") }

        track("corner_text")
        item {
            SettingsSwitchRow(
                title = "Corner text",
                subtitle = if (settings.showCornerText) "Show custom text on bottom right corner" else "Hidden",
                checked = settings.showCornerText,
                onCheckedChange = { onAction(SettingsAction.ToggleShowCornerText(it)) }
            )
        }

        if (settings.showCornerText) {
            track("custom_corner_text")
            item {
                SettingsActionRow(
                    title = "Custom corner text",
                    subtitle = if (settings.cornerText.isNotBlank()) settings.cornerText else "None (tap to set)",
                    onClick = { showCornerTextDialog = true }
                )
            }
        }

        track("passive_note")
        item {
            val noteSubtitle = when {
                !settings.showHomeScreenNote -> "Disabled"
                settings.homeScreenNotePosition == "bottom_right" -> "Showing passive learning notes on bottom-right"
                else -> "Showing passive learning notes on top-right"
            }
            SettingsSwitchRow(
                title = "Passive learning note",
                subtitle = noteSubtitle,
                checked = settings.showHomeScreenNote,
                onCheckedChange = { onAction(SettingsAction.ToggleShowHomeScreenNote(it)) }
            )
        }

        if (settings.showHomeScreenNote) {
            track("passive_note_pos")
            item {
                val posLabel = if (settings.homeScreenNotePosition == "bottom_right") "Bottom right" else "Top right (Default)"
                SettingsActionRow(
                    title = "Passive note position",
                    subtitle = posLabel,
                    onClick = { showNotePositionDialog = true }
                )
            }
        }

        trackSpacer()
        item { SettingsSectionHeader(title = "Gestures") }

        track("swipe_down")
        item {
            val swipeDownSubtitle = when (settings.swipeDownAction) {
                "refresh" -> "Refresh market & Nouns data (Default, automatic polling off)"
                "notifications" -> "Open notification shade"
                "drawer" -> "Open app drawer"
                "none" -> "Disabled"
                else -> "Refresh market & Nouns data (Default, automatic polling off)"
            }
            SettingsActionRow(
                title = "Swipe down action",
                subtitle = swipeDownSubtitle,
                onClick = { showSwipeDownDialog = true }
            )
        }

        val isSwipeLeftGovEnabled = settings.enableGovernanceScreen || settings.enableLilGovernanceScreen
        track("swipe_left")
        item {
            val swipeLeftSubtitle = when {
                settings.enableGovernanceScreen && settings.enableLilGovernanceScreen -> "Fullscreen governance (Nouns DAO & Lil Nouns)"
                settings.enableGovernanceScreen -> "Fullscreen governance (Nouns DAO)"
                settings.enableLilGovernanceScreen -> "Fullscreen governance (Lil Nouns)"
                !settings.swipeLeftPackage.isNullOrEmpty() -> "App: $swipeLeftAppName"
                else -> "Disabled"
            }
            SettingsSwitchRow(
                title = "Swipe left",
                subtitle = swipeLeftSubtitle,
                checked = isSwipeLeftGovEnabled,
                onCheckedChange = { onAction(SettingsAction.ToggleSwipeLeftGovernance(it)) }
            )
        }

        if (!isSwipeLeftGovEnabled) {
            track("swipe_left_app")
            item {
                SettingsActionRow(
                    title = "Swipe left app",
                    subtitle = swipeLeftAppName,
                    onClick = { showAppPickerForSwipe = "left" }
                )
            }
        }

        track("swipe_right")
        item {
            SettingsSwitchRow(
                title = "Swipe right",
                subtitle = if (settings.enableLilDigestScreen) "Lil Nouns Digest"
                else if (!settings.swipeRightPackage.isNullOrEmpty()) "App: $swipeRightAppName"
                else "Disabled",
                checked = settings.enableLilDigestScreen,
                onCheckedChange = { onAction(SettingsAction.ToggleEnableLilDigestScreen(it)) }
            )
        }

        if (!settings.enableLilDigestScreen) {
            track("swipe_right_app")
            item {
                SettingsActionRow(
                    title = "Swipe right app",
                    subtitle = swipeRightAppName,
                    onClick = { showAppPickerForSwipe = "right" }
                )
            }
        }

        track("double_tap")
        item {
            SettingsSwitchRow(
                title = "Double tap to hide / show widgets",
                subtitle = if (settings.doubleTapHideWidgets) "Double-tap homescreen to hide or show all widgets" else "Disabled",
                checked = settings.doubleTapHideWidgets,
                onCheckedChange = { onAction(SettingsAction.ToggleDoubleTapHideWidgets(it)) }
            )
        }

        track("system_nav")
        item {
            SettingsActionRow(
                title = "System navigation (Gestures / Buttons)",
                subtitle = "Configure device full-screen gestures or 3-button navigation",
                onClick = { showSystemNavDialog = true }
            )
        }

        track("fullscreen_gesture")
        item {
            SettingsSwitchRow(
                title = "Full screen gesture mode",
                subtitle = "Hide system navigation bar for an immersive full-screen view",
                checked = settings.fullScreenGestureMode,
                onCheckedChange = { onAction(SettingsAction.ToggleFullScreenGestureMode(it)) }
            )
        }

        trackSpacer()
        item { SettingsSectionHeader(title = "App Drawer") }

        track("recent_apps")
        item {
            SettingsSwitchRow(
                title = "Show recent apps",
                subtitle = if (settings.showRecentApps) "Display recently launched apps at the top of the drawer" else "Recent apps hidden",
                checked = settings.showRecentApps,
                onCheckedChange = { onAction(SettingsAction.ToggleShowRecentApps(it)) }
            )
        }

        if (settings.showRecentApps && settings.recentApps.isNotEmpty()) {
            track("clear_recent")
            item {
                SettingsActionRow(
                    title = "Clear recent apps history",
                    subtitle = "Clears ${settings.recentApps.size} recent entries",
                    onClick = { onAction(SettingsAction.ClearRecentApps) }
                )
            }
        }

        track("auto_focus_search")
        item {
            SettingsSwitchRow(
                title = "Auto-open keyboard in drawer",
                subtitle = if (settings.autoFocusSearch) "Focuses search bar and opens keyboard on drawer open" else "Tap search bar manually to open keyboard",
                checked = settings.autoFocusSearch,
                onCheckedChange = { onAction(SettingsAction.ToggleAutoFocusSearch(it)) }
            )
        }

        track("auto_launch")
        item {
            SettingsSwitchRow(
                title = "Auto-launch on single match",
                subtitle = "Instantly open app when search yields 1 result",
                checked = settings.autoLaunchSingleMatch,
                onCheckedChange = { onAction(SettingsAction.ToggleAutoLaunch(it)) }
            )
        }

        track("search_bar_bottom")
        item {
            SettingsSwitchRow(
                title = "Search bar at bottom",
                subtitle = if (settings.searchBarAtBottom) "Search bar placed at bottom for one-handed reach" else "Search bar placed at top",
                checked = settings.searchBarAtBottom,
                onCheckedChange = { onAction(SettingsAction.ToggleSearchBarAtBottom(it)) }
            )
        }

        track("alphabet_right")
        item {
            SettingsSwitchRow(
                title = "Alphabet index on right",
                subtitle = if (settings.alphabetIndexOnRight) "Index on the right edge" else "Index on the left edge",
                checked = settings.alphabetIndexOnRight,
                onCheckedChange = { onAction(SettingsAction.ToggleIndexOnRight(it)) }
            )
        }

        track("alphabet_animation")
        item {
            SettingsSwitchRow(
                title = "Alphabet index animation",
                subtitle = if (settings.enableIndexAnimation) "Fluid wave animation enabled" else "Static list (no wave animation)",
                checked = settings.enableIndexAnimation,
                onCheckedChange = { onAction(SettingsAction.ToggleIndexAnimation(it)) }
            )
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    LaunchedEffect(focusItemKey, targetScrollIdx) {
        if (focusItemKey != null && targetScrollIdx >= 0) {
            listState.animateScrollToItem(targetScrollIdx)
        }
    }

    if (showClockFormatDialog) {
        SettingsOptionDialog(
            title = "Select Clock Format",
            options = listOf(
                "system" to "System default (Android setting)",
                "24h" to "24-hour (14:30)",
                "12h" to "12-hour with AM/PM (2:30 PM)",
                "12h_no_am_pm" to "12-hour without AM/PM (2:30)"
            ),
            isSelected = { it == settings.clockTimeFormat },
            onSelect = { onAction(SettingsAction.UpdateClockTimeFormat(it)) },
            onDismiss = { showClockFormatDialog = false }
        )
    }

    if (showDateFormatDialog) {
        val presets = listOf(
            "EEEE, d MMMM" to "Full (Tuesday, 10 November)",
            "EEE, d MMM" to "Short (Tue, 10 Nov)",
            "EEEE, d MMMM yyyy" to "Full with year (Tuesday, 10 November 2026)",
            "d MMMM yyyy" to "Standard (10 November 2026)",
            "yyyy-MM-dd" to "ISO 8601 (2026-11-10)",
            "MM/dd/yyyy" to "US Style (11/10/2026)",
            "dd/MM/yyyy" to "International (10/11/2026)",
            "d MMM" to "Compact (10 Nov)"
        )
        var customPatternInput by remember(settings.dateFormatPattern) { mutableStateOf(settings.dateFormatPattern) }
        AlertDialog(
            onDismissRequest = { showDateFormatDialog = false },
            containerColor = colors.surface,
            title = { Text("Date Format", style = typography.settingsHeading, color = colors.textPrimary) },
            text = {
                Column {
                    Text(
                        text = "Choose a preset:",
                        style = typography.settingsDescription,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyColumn(modifier = Modifier.height(200.dp)) {
                        items(presets) { (pattern, label) ->
                            val isSelected = pattern == settings.dateFormatPattern
                            Text(
                                text = label,
                                style = typography.settingsItem.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                                color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAction(SettingsAction.UpdateDateFormatPattern(pattern))
                                        showDateFormatDialog = false
                                    }
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Or custom pattern (SimpleDateFormat):",
                        style = typography.settingsDescription,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    BasicTextField(
                        value = customPatternInput,
                        onValueChange = { customPatternInput = it },
                        textStyle = typography.searchInput.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.textPrimary),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background, RoundedCornerShape(8.dp))
                            .border(1.dp, colors.textSecondary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = customPatternInput.trim()
                    if (clean.isNotEmpty()) onAction(SettingsAction.UpdateDateFormatPattern(clean))
                    showDateFormatDialog = false
                }) { Text("Apply", color = colors.textPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showDateFormatDialog = false }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }

    if (showCornerTextDialog) {
        SettingsTextInputDialog(
            title = "Custom Corner Text",
            description = "Enter text to display at the bottom-right corner of the Home screen:",
            initialValue = settings.cornerText,
            singleLine = true,
            onConfirm = { onAction(SettingsAction.UpdateCornerText(it.trim())) },
            onDismiss = { showCornerTextDialog = false },
            dismissLabel = "Reset Default",
            onSecondaryAction = { onAction(SettingsAction.UpdateCornerText("⌐◨-◨")) }
        )
    }

    if (showNotePositionDialog) {
        SettingsOptionDialog(
            title = "Passive Note Position",
            options = listOf("top_right" to "Top right (Default)", "bottom_right" to "Bottom right"),
            isSelected = { it == settings.homeScreenNotePosition },
            onSelect = { onAction(SettingsAction.UpdateHomeScreenNotePosition(it)) },
            onDismiss = { showNotePositionDialog = false },
            listHeight = 130.dp
        )
    }

    if (showSwipeDownDialog) {
        val actions = listOf(
            Triple("refresh", "Refresh market & Nouns data (Default)", "Manual pull-down refresh with ⌐◨-◨ indicator (turns off background polling)"),
            Triple("notifications", "Open notification shade", "Pulls down notification shade from anywhere on Home"),
            Triple("drawer", "Open app drawer", "Opens the search and app drawer"),
            Triple("none", "Disabled", "Do nothing")
        )
        AlertDialog(
            onDismissRequest = { showSwipeDownDialog = false },
            containerColor = colors.surface,
            title = { Text("Swipe Down Action", style = typography.settingsHeading, color = colors.textPrimary) },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(actions) { (key, label, desc) ->
                        val isSelected = key == settings.swipeDownAction
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAction(SettingsAction.UpdateSwipeDownAction(key))
                                    showSwipeDownDialog = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                style = typography.settingsItem.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                                color = if (isSelected) colors.textPrimary else colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = desc,
                                style = typography.settingsDescription,
                                color = colors.textSecondary.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwipeDownDialog = false }) { Text("Close", color = colors.textPrimary) }
            }
        )
    }

    if (showSystemNavDialog) {
        AlertDialog(
            onDismissRequest = { showSystemNavDialog = false },
            containerColor = colors.surface,
            title = { Text("System Navigation", style = typography.settingsHeading, color = colors.textPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Android supports two navigation styles: 3-Button Navigation (Back, Home, Recents) and Full Screen Gestures (swipe up for Home, swipe and hold for Recents, swipe from side for Back).",
                        style = typography.settingsItem,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "Device Compatibility:",
                        style = typography.settingsItem,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "• Google Pixel, Samsung Galaxy (One UI), Motorola, OnePlus, Asus: Full screen gesture navigation works seamlessly with third-party launchers out of the box.\n\n• Xiaomi / Redmi / Poco (HyperOS / MIUI): Xiaomi restrictions default third-party launchers to 3-button navigation. You can enable 'Full screen gesture mode' right below to hide the buttons for an edge-to-edge experience, or use an overlay gesture app (such as FNG or Edge Gestures).\n\n• Full Screen Gesture Mode: Hides the system navigation buttons across all launcher screens and expands pinned shortcuts to the full display height.",
                        style = typography.settingsItem,
                        color = colors.textSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showSystemNavDialog = false
                    SystemNavigationHelper.openSystemNavigationSettings(context)
                }) {
                    Text("Open System Settings", style = typography.settingsItem, fontWeight = FontWeight.Bold, color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSystemNavDialog = false }) {
                    Text("Close", style = typography.settingsItem, color = colors.textSecondary)
                }
            }
        )
    }

    showAppPickerForSwipe?.let { direction ->
        AlertDialog(
            onDismissRequest = { showAppPickerForSwipe = null },
            containerColor = colors.surface,
            title = { Text("Select app for swipe $direction", style = typography.settingsHeading, color = colors.textPrimary) },
            text = {
                LazyColumn(modifier = Modifier.height(350.dp)) {
                    item {
                        Text(
                            text = "None (Disable)",
                            style = typography.settingsItem,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (direction == "left") onAction(SettingsAction.SelectSwipeLeftApp(null))
                                    else onAction(SettingsAction.SelectSwipeRightApp(null))
                                    showAppPickerForSwipe = null
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                    items(allApps) { app ->
                        Text(
                            text = app.displayLabel,
                            style = typography.settingsItem,
                            color = colors.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (direction == "left") onAction(SettingsAction.SelectSwipeLeftApp(app.key))
                                    else onAction(SettingsAction.SelectSwipeRightApp(app.key))
                                    showAppPickerForSwipe = null
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAppPickerForSwipe = null }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }
}
