package com.nounish.launcher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nounish.launcher.data.LauncherSettings
import com.nounish.launcher.model.AppItem
import com.nounish.launcher.ui.theme.LauncherTheme

@Composable
fun AppsBackupSettingsSection(
    settings: LauncherSettings,
    allApps: List<AppItem>,
    onAction: (SettingsAction) -> Unit,
    focusItemKey: String? = null
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    val listState = rememberLazyListState()
    val tracker = SettingsFocusTracker(focusItemKey)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tracker.track()
        item { SettingsSectionHeader(title = "Backup & Restore") }

        tracker.track("export_json")
        item {
            SettingsActionRow(
                title = "Export settings (JSON)",
                subtitle = "Export pinned apps, hidden apps, custom labels, and settings to a JSON file",
                onClick = { onAction(SettingsAction.ExportSettings) }
            )
        }

        tracker.track("import_json")
        item {
            SettingsActionRow(
                title = "Import settings (JSON)",
                subtitle = "Restore launcher setup from a JSON backup file",
                onClick = { onAction(SettingsAction.ImportSettings) }
            )
        }

        tracker.track("pinned_apps")
        item { SettingsSectionHeader(title = "Pinned Apps (${settings.pinnedApps.size}/8)") }

        if (settings.pinnedApps.isEmpty()) {
            tracker.track()
            item {
                Text(
                    text = "No pinned apps. Long-press any app in the drawer to pin.",
                    style = typography.settingsDescription,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        } else {
            settings.pinnedApps.forEach { _ -> tracker.track() }
            itemsIndexed(settings.pinnedApps) { index, pkg ->
                val app = AppItem.findByStoredId(allApps, pkg)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${index + 1}. ${app?.displayLabel ?: pkg}",
                        style = typography.settingsItem,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (index > 0) {
                            Text(
                                text = "↑",
                                style = typography.settingsItem,
                                color = colors.textPrimary,
                                modifier = Modifier
                                    .clickable {
                                        val mutable = settings.pinnedApps.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index - 1, item)
                                        onAction(SettingsAction.ReorderPinnedApps(mutable))
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        if (index < settings.pinnedApps.size - 1) {
                            Text(
                                text = "↓",
                                style = typography.settingsItem,
                                color = colors.textPrimary,
                                modifier = Modifier
                                    .clickable {
                                        val mutable = settings.pinnedApps.toMutableList()
                                        val item = mutable.removeAt(index)
                                        mutable.add(index + 1, item)
                                        onAction(SettingsAction.ReorderPinnedApps(mutable))
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "Remove",
                            style = typography.settingsDescription,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .clickable { onAction(SettingsAction.UnpinApp(pkg)) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (settings.hiddenApps.isNotEmpty()) {
            tracker.track("hidden_apps")
            item { SettingsSectionHeader(title = "Hidden Apps (${settings.hiddenApps.size})") }

            items(settings.hiddenApps.toList()) { pkg ->
                val app = AppItem.findByStoredId(allApps, pkg)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = app?.displayLabel ?: pkg,
                        style = typography.settingsItem,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Unhide",
                        style = typography.settingsDescription,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .clickable { onAction(SettingsAction.UnhideApp(pkg)) }
                            .padding(vertical = 4.dp, horizontal = 6.dp)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    LaunchedEffect(focusItemKey, tracker.targetIndex) {
        if (focusItemKey != null && tracker.targetIndex >= 0) {
            listState.animateScrollToItem(tracker.targetIndex)
        }
    }
}
