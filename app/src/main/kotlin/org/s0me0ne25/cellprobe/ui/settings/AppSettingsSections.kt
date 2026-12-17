// SPDX-License-Identifier: GPL-3.0-or-later

package org.s0me0ne25.cellprobe.ui.settings

import android.content.ActivityNotFoundException
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.s0me0ne25.cellprobe.R
import org.s0me0ne25.cellprobe.data.LegacyAlerts
import org.s0me0ne25.cellprobe.system.MonitoringPermissions
import org.s0me0ne25.cellprobe.ui.theme.ThemeMode
import org.s0me0ne25.cellprobe.ui.theme.ThemePreference

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun SwitchItem(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}

/**
 * The system notification settings of Cellprobe (spec §1.1): the channels
 * from API 26, the app details screen before. API 24–25 have no channels,
 * so sound and vibration of the transition notifications are switched here.
 */
@Composable
fun NotificationsSection(alerts: LegacyAlerts, onAlertsChange: ((LegacyAlerts) -> LegacyAlerts) -> Unit) {
    val context = LocalContext.current
    val permissions = remember(context) { MonitoringPermissions(context) }
    val legacy = Build.VERSION.SDK_INT < Build.VERSION_CODES.O
    Column {
        SectionTitle(stringResource(R.string.settings_section_notifications))
        ListItem(
            headlineContent = { Text(stringResource(R.string.notifications_system_settings)) },
            supportingContent = {
                Text(
                    stringResource(
                        if (legacy) R.string.notifications_system_settings_legacy else R.string.notifications_system_settings_description,
                    ),
                )
            },
            modifier = Modifier.clickable {
                try {
                    context.startActivity(permissions.notificationSettingsIntent())
                } catch (_: ActivityNotFoundException) {
                    // Nothing to open on this build.
                }
            },
        )
        HorizontalDivider()
        if (legacy) {
            val important = stringResource(R.string.channel_changes_important)
            val changes = stringResource(R.string.channel_changes)
            SwitchItem(stringResource(R.string.notifications_sound, important), alerts.importantSound) { on ->
                onAlertsChange { it.copy(importantSound = on) }
            }
            SwitchItem(stringResource(R.string.notifications_vibration, important), alerts.importantVibration) { on ->
                onAlertsChange { it.copy(importantVibration = on) }
            }
            SwitchItem(stringResource(R.string.notifications_sound, changes), alerts.changesSound) { on ->
                onAlertsChange { it.copy(changesSound = on) }
            }
            SwitchItem(stringResource(R.string.notifications_vibration, changes), alerts.changesVibration) { on ->
                onAlertsChange { it.copy(changesVibration = on) }
            }
            HorizontalDivider()
        }
    }
}

/** The theme: as in the system, light or dark (spec §9.2). */
@Composable
fun AppearanceSection() {
    val context = LocalContext.current
    val preference = remember(context) { ThemePreference(context) }
    val mode by preference.modes.collectAsState(initial = preference.get())
    var choosing by rememberSaveable { mutableStateOf(false) }

    Column {
        SectionTitle(stringResource(R.string.settings_section_appearance))
        ListItem(
            headlineContent = { Text(stringResource(R.string.appearance_theme)) },
            supportingContent = { Text(stringResource(mode.labelRes()), color = MaterialTheme.colorScheme.primary) },
            modifier = Modifier.clickable { choosing = true },
        )
        HorizontalDivider()
    }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.appearance_theme)) },
            text = {
                Column {
                    for (option in ThemeMode.entries) {
                        ListItem(
                            headlineContent = { Text(stringResource(option.labelRes())) },
                            leadingContent = { RadioButton(selected = option == mode, onClick = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.selectable(selected = option == mode, role = Role.RadioButton) {
                                choosing = false
                                // The activity is recreated with the new theme (recreateOnThemeChange).
                                if (option != mode) preference.set(option)
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.appearance_theme_system
    ThemeMode.LIGHT -> R.string.appearance_theme_light
    ThemeMode.DARK -> R.string.appearance_theme_dark
}
