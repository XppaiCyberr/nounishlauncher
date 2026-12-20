package com.nounish.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nounish.launcher.R
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.model.AppItem
import com.nounish.launcher.ui.settings.AppsBackupSettingsSection
import com.nounish.launcher.ui.settings.CryptoSettingsSection
import com.nounish.launcher.ui.settings.GeneralSettingsSection
import com.nounish.launcher.ui.settings.IdxSettingsSection
import com.nounish.launcher.ui.settings.MarketLayoutSettingsSection
import com.nounish.launcher.ui.settings.NounsSettingsSection
import com.nounish.launcher.ui.settings.SettingsAction
import com.nounish.launcher.ui.settings.SettingsActionRow
import com.nounish.launcher.ui.settings.SettingsCategoryCard
import com.nounish.launcher.ui.settings.SettingsSectionHeader
import com.nounish.launcher.ui.settings.SettingsSwitchRow
import com.nounish.launcher.ui.settings.ThemeSettingsSection
import com.nounish.launcher.ui.settings.filterSettingsEntries
import com.nounish.launcher.ui.settings.openDefaultLauncherSettings
import com.nounish.launcher.ui.theme.LauncherTheme

enum class SettingsCategory(
    val title: String,
    val tabName: String,
    val description: String
) {
    GENERAL("General", "General", "Clock, date, gestures, drawer, corner text"),
    CRYPTO("Crypto", "Crypto", "Binance prices, coins, quote currency, websocket"),
    IDX("IDX Saham", "IDX", "Indonesian stock exchange, indices, watchlist"),
    NOUNS("Nouns DAO ⌐◨-◨", "Nouns", "Proposals, candidates, rotation, Ethereum RPC URL"),
    THEME("Theme & Typography", "Theme", "AMOLED black, wallpaper URL, font scaling, icons"),
    MARKET_LAYOUT("Market Layout", "Layout", "Widget separation, carousel slideshow, currency"),
    APPS_BACKUP("Apps & Backup", "Apps", "Pinned apps, hidden apps, offline JSON backup")
}

@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    allApps: List<AppItem>,
    dailyWallpaperStatus: String = "",
    onAction: (SettingsAction) -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val context = LocalContext.current

    var selectedCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var focusedSettingKey by remember { mutableStateOf<String?>(null) }

    val searchResults = remember(searchQuery) {
        filterSettingsEntries(searchQuery)
    }

    BackHandler(enabled = selectedCategory != null || searchQuery.isNotEmpty()) {
        if (selectedCategory != null) {
            selectedCategory = null
            focusedSettingKey = null
        } else {
            searchQuery = ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Crossfade(
            targetState = selectedCategory,
            animationSpec = tween(durationMillis = 120),
            label = "SettingsCategoryTransition"
        ) { category ->
            if (category == null) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Settings",
                                style = typography.settingsHeading,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Done",
                                style = typography.settingsItem,
                                color = colors.textSecondary,
                                modifier = Modifier
                                    .clickable { onAction(SettingsAction.CloseSettings) }
                                    .padding(6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = colors.textSecondary.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .background(colors.surface.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search settings (e.g. rpc, wallpaper, swipe)...",
                                            style = typography.settingsDescription,
                                            color = colors.textSecondary.copy(alpha = 0.6f)
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        textStyle = typography.settingsItem.copy(color = colors.textPrimary),
                                        cursorBrush = SolidColor(colors.accent),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Text(
                                        text = "Clear",
                                        style = typography.settingsDescription,
                                        color = colors.accent,
                                        modifier = Modifier
                                            .clickable { searchQuery = "" }
                                            .padding(start = 8.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (searchQuery.isNotBlank()) {
                        item {
                            SettingsSectionHeader(title = "Results (${searchResults.size})")
                        }
                        if (searchResults.isEmpty()) {
                            item {
                                Text(
                                    text = "No matching settings found for \"$searchQuery\"",
                                    style = typography.settingsDescription,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            }
                        } else {
                            items(searchResults, key = { it.key }) { entry ->
                                val isBool = entry.isBooleanToggle
                                val onToggleAction = entry.onToggle
                                if (isBool != null && onToggleAction != null) {
                                    SettingsSwitchRow(
                                        title = entry.title,
                                        subtitle = "${entry.category.tabName} · ${entry.subtitle}",
                                        checked = isBool(settings),
                                        onCheckedChange = { onAction(onToggleAction(it)) }
                                    )
                                } else {
                                    SettingsActionRow(
                                        title = entry.title,
                                        subtitle = "${entry.category.tabName} · ${entry.subtitle}",
                                        onClick = {
                                            focusedSettingKey = entry.key
                                            selectedCategory = entry.category
                                        }
                                    )
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    } else {
                        item {
                            SettingsActionRow(
                                title = "Set as default launcher",
                                subtitle = "Set Nounish Launcher as your home app",
                                onClick = { openDefaultLauncherSettings(context) }
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        item { SettingsSectionHeader(title = "Categories") }

                        items(SettingsCategory.values()) { cat ->
                            val badge = when (cat) {
                                SettingsCategory.CRYPTO -> if (settings.cryptoPriceEnabled) "Active" else null
                                SettingsCategory.IDX -> if (settings.showHomeIdx) "Active" else null
                                SettingsCategory.NOUNS -> if (
                                    settings.showHomeNouns ||
                                    settings.showNounsAuction ||
                                    settings.enableGovernanceScreen ||
                                    settings.enableLilGovernanceScreen ||
                                    settings.enableLilDigestScreen
                                ) "Active" else null
                                SettingsCategory.APPS_BACKUP -> "${settings.pinnedApps.size}/8 pinned"
                                else -> null
                            }
                            SettingsCategoryCard(
                                title = cat.title,
                                subtitle = cat.description,
                                badge = badge,
                                onClick = {
                                    focusedSettingKey = null
                                    selectedCategory = cat
                                }
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            SettingsSectionHeader(title = "About")
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.app_logo),
                                    contentDescription = "Nounish Launcher Logo",
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column {
                                    Text(
                                        text = "Nounish Launcher 1.1.1",
                                        style = typography.settingsItem,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Minimal, text-only, AMOLED friendly, zero tracking.",
                                        style = typography.settingsDescription,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable {
                                focusedSettingKey = null
                                selectedCategory = null
                            }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "← Back",
                                style = typography.settingsItem,
                                color = colors.textSecondary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = category.title,
                                style = typography.settingsHeading.copy(fontSize = 20.sp),
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = "Done",
                            style = typography.settingsItem,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .clickable { onAction(SettingsAction.CloseSettings) }
                                .padding(6.dp)
                        )
                    }

                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(SettingsCategory.values()) { cat ->
                            val isSelected = cat == category
                            Box(
                                modifier = Modifier
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) colors.accent else colors.textSecondary.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .background(
                                        if (isSelected) colors.accent.copy(alpha = 0.15f) else Color.Transparent,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        focusedSettingKey = null
                                        selectedCategory = cat
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = cat.tabName,
                                    style = typography.clock.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) colors.accent else colors.textSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        when (category) {
                            SettingsCategory.GENERAL -> GeneralSettingsSection(settings, allApps, onAction, focusedSettingKey)
                            SettingsCategory.CRYPTO -> CryptoSettingsSection(settings, onAction, focusedSettingKey)
                            SettingsCategory.IDX -> IdxSettingsSection(settings, onAction, focusedSettingKey)
                            SettingsCategory.NOUNS -> NounsSettingsSection(settings, onAction, focusedSettingKey)
                            SettingsCategory.THEME -> ThemeSettingsSection(settings, dailyWallpaperStatus, onAction, focusedSettingKey)
                            SettingsCategory.MARKET_LAYOUT -> MarketLayoutSettingsSection(settings, onAction, focusedSettingKey)
                            SettingsCategory.APPS_BACKUP -> AppsBackupSettingsSection(settings, allApps, onAction, focusedSettingKey)
                        }
                    }
                }
            }
        }
    }
}
