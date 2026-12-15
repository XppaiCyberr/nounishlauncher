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
import com.nounish.launcher.ui.settings.ThemeSettingsSection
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
    NOUNS("Nouns DAO ⌐◨-◨", "Nouns", "Proposals, candidates, rotation, vote links"),
    THEME("Theme & Typography", "Theme", "AMOLED black, monospace, font scaling, icons"),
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

    BackHandler(enabled = selectedCategory != null) {
        selectedCategory = null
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
                            onClick = { selectedCategory = cat }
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
                                .clickable { selectedCategory = null }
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
                                    .clickable { selectedCategory = cat }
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
                            SettingsCategory.GENERAL -> GeneralSettingsSection(settings, allApps, onAction)
                            SettingsCategory.CRYPTO -> CryptoSettingsSection(settings, onAction)
                            SettingsCategory.IDX -> IdxSettingsSection(settings, onAction)
                            SettingsCategory.NOUNS -> NounsSettingsSection(settings, onAction)
                            SettingsCategory.THEME -> ThemeSettingsSection(settings, dailyWallpaperStatus, onAction)
                            SettingsCategory.MARKET_LAYOUT -> MarketLayoutSettingsSection(settings, onAction)
                            SettingsCategory.APPS_BACKUP -> AppsBackupSettingsSection(settings, allApps, onAction)
                        }
                    }
                }
            }
        }
    }
}
