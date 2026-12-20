package com.nounish.launcher.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nounish.launcher.ui.theme.CryptoGreen
import com.nounish.launcher.ui.theme.LauncherTheme

@Composable
fun SettingsCategoryCard(
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = typography.settingsItem.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                if (badge != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = badge,
                        style = typography.clock.copy(fontSize = 11.sp),
                        color = CryptoGreen
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = typography.settingsDescription,
                color = colors.textSecondary
            )
        }
        Text(
            text = "→",
            style = typography.settingsItem,
            color = colors.textSecondary.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun SettingsSectionHeader(title: String) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    Text(
        text = title.uppercase(),
        style = typography.settingsDescription,
        color = colors.textSecondary,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
    )
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = title,
                style = typography.settingsItem,
                color = colors.textPrimary
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = typography.settingsDescription,
                    color = colors.textSecondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (colors.accent == colors.textPrimary) colors.surface else Color.White,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surface
            )
        )
    }
}

@Composable
fun SettingsActionRow(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp)
    ) {
        Text(
            text = title,
            style = typography.settingsItem,
            color = colors.textPrimary
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = typography.settingsDescription,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
fun <T> SettingsOptionDialog(
    title: String,
    options: List<Pair<T, String>>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    listHeight: Dp = 220.dp,
    highlightAccent: Boolean = false
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = title,
                style = typography.settingsHeading,
                color = colors.textPrimary
            )
        },
        text = {
            LazyColumn(modifier = Modifier.height(listHeight)) {
                items(options) { (key, label) ->
                    val selected = isSelected(key)
                    Text(
                        text = label,
                        style = typography.settingsItem.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = when {
                            selected && highlightAccent -> colors.accent
                            selected -> colors.textPrimary
                            else -> colors.textSecondary
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(key)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp)
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun SettingsTextInputDialog(
    title: String,
    description: String,
    initialValue: String,
    singleLine: Boolean = true,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    onSecondaryAction: (() -> Unit)? = null
) {
    val colors = LauncherTheme.colors
    val typography = LauncherTheme.typography
    var input by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = title,
                style = typography.settingsHeading,
                color = colors.textPrimary
            )
        },
        text = {
            Column {
                Text(
                    text = description,
                    style = typography.settingsDescription,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    textStyle = typography.searchInput.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.textPrimary),
                    singleLine = singleLine,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (!singleLine) Modifier.heightIn(min = 60.dp) else Modifier)
                        .background(colors.background, RoundedCornerShape(8.dp))
                        .border(1.dp, colors.textSecondary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(input)
                    onDismiss()
                }
            ) {
                Text("Save", color = colors.textPrimary)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (onSecondaryAction != null) onSecondaryAction()
                    onDismiss()
                }
            ) {
                Text(dismissLabel, color = colors.textSecondary)
            }
        }
    )
}

class SettingsFocusTracker(private val focusKey: String?) {
    private var nextIndex = 0
    var targetIndex: Int = -1
        private set

    fun track(key: String? = null) {
        if (key != null && key == focusKey && targetIndex < 0) {
            targetIndex = nextIndex
        }
        nextIndex++
    }
}

fun openDefaultLauncherSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val intent = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {}
        }
    }
}
