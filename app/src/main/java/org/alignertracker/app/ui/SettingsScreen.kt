package org.alignertracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalTime
import org.alignertracker.app.R
import org.alignertracker.app.domain.TreatmentPlan
import org.alignertracker.app.reminders.LiveStatusMode
import org.alignertracker.app.reminders.ReminderPreferences

@Composable
fun SettingsScreen(
    plan: TreatmentPlan?,
    preferences: ReminderPreferences,
    busy: Boolean,
    notificationsAllowed: Boolean,
    exactAllowed: Boolean,
    breakChannelAllowed: Boolean,
    trayChannelAllowed: Boolean,
    onRequestNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestExact: () -> Unit,
    onGoal: (Int) -> Unit,
    onReminders: (ReminderPreferences) -> Unit,
    onExport: (Boolean) -> Unit,
    onImport: () -> Unit,
    onDelete: () -> Unit,
    onEncryptedExport: () -> Unit = {},
    onEncryptedImport: () -> Unit = {},
    appointmentChannelAllowed: Boolean = true,
    onDetails: () -> Unit = {},
    startupZone: String = java.time.ZoneId.systemDefault().id,
    onStartupZone: (String) -> Unit = {},
    onLanguageApplied: () -> Unit = {},
    onExportCsvTemplate: () -> Unit = {},
    onImportExternalCsv: () -> Unit = {},
    liveStatusChannelAllowed: Boolean = true,
    promotedNotificationsAllowed: Boolean = false,
    onOpenPromotionSettings: () -> Unit = {},
    onExpenses: () -> Unit = {},
    onExportCalendarIcs: () -> Unit = {},
    onAppLockChanged: (AppLockMode) -> Unit = {},
) {
    val context = LocalContext.current
    val yinji = YinjiTheme.colors
    val themeMode by DisplaySettings.themeModeFlow(context).collectAsStateWithLifecycle()
    val appLanguage by DisplaySettings.languageFlow(context).collectAsStateWithLifecycle()
    val appLockMode by DisplaySettings.appLockModeFlow(context).collectAsStateWithLifecycle()
    val deviceSecure = PrivacyLock.canAuthenticate(context)
    var choosingZone by rememberSaveable { mutableStateOf(false) }
    var zoneQuery by rememberSaveable { mutableStateOf("") }
    var enabled by rememberSaveable(preferences.enabled) { mutableStateOf(preferences.enabled) }
    var trayEnabled by
        rememberSaveable(preferences.trayEnabled) { mutableStateOf(preferences.trayEnabled) }
    var trayHour by
        rememberSaveable(preferences.trayReminderHour) {
            mutableIntStateOf(preferences.trayReminderHour)
        }
    var trayMinute by
        rememberSaveable(preferences.trayReminderMinute) {
            mutableIntStateOf(preferences.trayReminderMinute)
        }
    var pickingTrayTime by rememberSaveable { mutableStateOf(false) }
    var precise by rememberSaveable(preferences.precise) { mutableStateOf(preferences.precise) }
    var liveStatusModeKey by
        rememberSaveable(preferences.liveStatusMode.key) {
            mutableStateOf(preferences.liveStatusMode.key)
        }
    val liveStatusMode = LiveStatusMode.fromKey(liveStatusModeKey)
    var delay by
        rememberSaveable(preferences.breakMinutes) {
            mutableStateOf(preferences.breakMinutes.toString())
        }
    var delayError by rememberSaveable { mutableStateOf(false) }
    val formattedTrayTime = "%02d:%02d".format(trayHour, trayMinute)

    ScreenColumn {
        Heading(R.string.settings_heading)
        if (plan != null) {
            TreatmentSettingsLink(onDetails)
            ExpensesSettingsLink(onExpenses)
        }

        // Appearance & Language Settings Card
        AppearanceSettingsCard(
            themeMode = themeMode,
            appLanguage = appLanguage,
            onSelectTheme = { DisplaySettings.setThemeMode(context, it) },
            onSelectLanguage = { selected ->
                if (selected != appLanguage) {
                    DisplaySettings.setLanguage(context, selected)
                    onLanguageApplied()
                }
            },
        )

        // Local Biometric / Device Credential Privacy Lock Card
        PrivacyLockSettingsCard(
            lockMode = appLockMode,
            deviceSecure = deviceSecure,
            onSelectLock = { mode ->
                DisplaySettings.setAppLockMode(context, mode)
                onAppLockChanged(mode)
            },
        )

        if (plan != null && !plan.completed)
            ExpandableBlock(
                R.string.reminder_heading,
                stringResource(
                    if (notificationsAllowed) R.string.notifications_allowed
                    else R.string.notifications_blocked
                ),
                Destination.TODAY,
            ) {
                Text(stringResource(R.string.reminder_staged))
                ToggleRow(stringResource(R.string.break_reminder), enabled, !busy) {
                    enabled = it
                    if (it && !notificationsAllowed) onRequestNotifications()
                }
                Text(
                    stringResource(R.string.reminder_break_presets),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(15, 30, 45, 60).forEach { preset ->
                        val selected = delay.trim() == preset.toString()
                        FilterChip(
                            selected = selected,
                            onClick = {
                                delay = preset.toString()
                                delayError = false
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = yinji.wearingContainer,
                                    selectedLabelColor = yinji.onWearingContainer,
                                ),
                            label = {
                                Text(
                                    stringResource(R.string.reminder_chip_minutes, preset),
                                    fontWeight =
                                        if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                        )
                    }
                }
                Entry(
                    delay,
                    {
                        delay = it
                        delayError = false
                    },
                    R.string.break_delay,
                    numeric = true,
                    error = delayError,
                    errorMessage = if (delayError) R.string.reminder_delay_invalid else null,
                    enabled = !busy,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(stringResource(R.string.tray_reminder), trayEnabled, !busy) {
                    trayEnabled = it
                    if (it && !notificationsAllowed) onRequestNotifications()
                }
                Text(
                    stringResource(R.string.reminder_tray_time_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                            Triple(9, 0, R.string.reminder_time_morning),
                            Triple(21, 0, R.string.reminder_time_bedtime_21),
                            Triple(22, 0, R.string.reminder_time_bedtime_22),
                        )
                        .forEach { (h, m, labelRes) ->
                            val selected = trayHour == h && trayMinute == m
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    trayHour = h
                                    trayMinute = m
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(12.dp),
                                colors =
                                    FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = yinji.wearingContainer,
                                        selectedLabelColor = yinji.onWearingContainer,
                                    ),
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    val customSelected =
                        (trayHour to trayMinute) !in setOf(9 to 0, 21 to 0, 22 to 0)
                    FilterChip(
                        selected = customSelected,
                        onClick = { pickingTrayTime = true },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = yinji.wearingContainer,
                                selectedLabelColor = yinji.onWearingContainer,
                            ),
                        label = {
                            Text(stringResource(R.string.reminder_time_custom, formattedTrayTime))
                        },
                    )
                }
                Text(
                    stringResource(R.string.tray_reminder_help_dynamic, formattedTrayTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    stringResource(R.string.live_capsule_heading),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(R.string.live_capsule_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                            LiveStatusMode.OFF to R.string.live_capsule_mode_off,
                            LiveStatusMode.OUT_ONLY to R.string.live_capsule_mode_out_only,
                            LiveStatusMode.ALWAYS to R.string.live_capsule_mode_always,
                        )
                        .forEach { (mode, labelRes) ->
                            val selected = liveStatusMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    liveStatusModeKey = mode.key
                                    if (mode != LiveStatusMode.OFF && !notificationsAllowed) {
                                        onRequestNotifications()
                                    }
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(12.dp),
                                colors =
                                    FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = yinji.wearingContainer,
                                        selectedLabelColor = yinji.onWearingContainer,
                                    ),
                                label = {
                                    Text(
                                        stringResource(labelRes),
                                        fontWeight =
                                            if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                            )
                        }
                }
                if (liveStatusMode != LiveStatusMode.OFF) {
                    Text(
                        stringResource(
                            if (liveStatusChannelAllowed) R.string.live_capsule_channel_allowed
                            else R.string.live_capsule_channel_blocked
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (android.os.Build.VERSION.SDK_INT >= 36) {
                        Text(
                            stringResource(
                                if (promotedNotificationsAllowed)
                                    R.string.live_capsule_promoted_allowed
                                else R.string.live_capsule_promoted_blocked
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                if (promotedNotificationsAllowed) yinji.goalMet
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onOpenPromotionSettings) {
                            Text(stringResource(R.string.live_capsule_open_promotion_settings))
                        }
                    }
                    Text(
                        stringResource(R.string.live_capsule_oem_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(stringResource(R.string.precise_reminders), precise, !busy) { value ->
                    precise = value
                    if (value && !exactAllowed) onRequestExact()
                }
                Text(stringResource(R.string.precise_help))
                Button(
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        val minutes = parseUserInteger(delay)
                        delayError = minutes == null || minutes !in 1..240
                        if (!delayError)
                            onReminders(
                                preferences.copy(
                                    enabled = enabled,
                                    breakMinutes = minutes!!,
                                    trayEnabled = trayEnabled,
                                    precise = precise,
                                    streaksEnabled = preferences.streaksEnabled,
                                    trayReminderHour = trayHour,
                                    trayReminderMinute = trayMinute,
                                    liveStatusMode = liveStatusMode,
                                )
                            )
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.reminder_save))
                }
                Text(
                    stringResource(
                        if (notificationsAllowed) R.string.notifications_allowed
                        else R.string.notifications_blocked
                    )
                )
                if (enabled)
                    Text(
                        stringResource(
                            if (breakChannelAllowed) R.string.break_channel_allowed
                            else R.string.break_channel_blocked
                        )
                    )
                if (trayEnabled)
                    Text(
                        stringResource(
                            if (trayChannelAllowed) R.string.tray_channel_allowed
                            else R.string.tray_channel_blocked
                        )
                    )
                Text(
                    stringResource(
                        if (appointmentChannelAllowed) R.string.appointment_channel_allowed
                        else R.string.appointment_channel_blocked
                    )
                )
                if (!notificationsAllowed)
                    TextButton(onClick = onRequestNotifications) {
                        Text(stringResource(R.string.enable_notifications))
                    }
                TextButton(onClick = onOpenNotificationSettings) {
                    Text(stringResource(R.string.notifications_settings))
                }
                if (precise) {
                    Text(
                        stringResource(
                            if (exactAllowed) R.string.precise_available
                            else R.string.precise_unavailable
                        )
                    )
                    if (!exactAllowed)
                        TextButton(onClick = onRequestExact) {
                            Text(stringResource(R.string.precise_settings))
                        }
                }
                Text(
                    stringResource(R.string.reminder_limits),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        ExpandableBlock(
            R.string.treatment_zone,
            readableZone(plan?.zoneId ?: startupZone),
            Destination.HISTORY,
        ) {
            Text(stringResource(R.string.zone_value, readableZone(plan?.zoneId ?: startupZone)))
            Text(stringResource(R.string.fixed_zone_help))
            if (plan == null) {
                TextButton(onClick = { choosingZone = !choosingZone }) {
                    Text(stringResource(R.string.change_accounting_zone))
                }
                if (choosingZone) {
                    Entry(zoneQuery, { zoneQuery = it }, R.string.search_zones)
                    java.time.ZoneId.getAvailableZoneIds()
                        .sorted()
                        .filter { it.replace('_', ' ').contains(zoneQuery, ignoreCase = true) }
                        .take(40)
                        .forEach { id ->
                            TextButton(
                                onClick = {
                                    onStartupZone(id)
                                    choosingZone = false
                                }
                            ) {
                                Text(readableZone(id))
                            }
                        }
                }
            }
        }
        ExpandableBlock(
            R.string.data_heading,
            stringResource(R.string.support_data_hint),
            Destination.SETTINGS,
        ) {
            Text(stringResource(R.string.data_help))
            if (plan != null) {
                OutlinedButton(
                    shape = RoundedCornerShape(14.dp),
                    onClick = { onExport(false) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.export_backup))
                }
                OutlinedButton(
                    shape = RoundedCornerShape(14.dp),
                    onClick = onEncryptedExport,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.export_encrypted_backup))
                }
                OutlinedButton(
                    shape = RoundedCornerShape(14.dp),
                    onClick = { onExport(true) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.export_csv))
                }
                OutlinedButton(
                    shape = RoundedCornerShape(14.dp),
                    onClick = onExportCalendarIcs,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.calendar_export_ics_button))
                }
            }
            OutlinedButton(
                shape = RoundedCornerShape(14.dp),
                onClick = onImport,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.import_backup))
            }
            OutlinedButton(
                shape = RoundedCornerShape(14.dp),
                onClick = onEncryptedImport,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.import_encrypted_backup))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                stringResource(R.string.csv_migration_heading),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                stringResource(R.string.csv_migration_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                shape = RoundedCornerShape(14.dp),
                onClick = onExportCsvTemplate,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.csv_export_template))
            }
            OutlinedButton(
                shape = RoundedCornerShape(14.dp),
                onClick = onImportExternalCsv,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.csv_import_button))
            }

            if (plan != null)
                TextButton(
                    onClick = onDelete,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(R.string.delete_data),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
        }
        ExpandableBlock(
            R.string.watch_information,
            stringResource(R.string.support_watch_hint),
            Destination.SETTINGS,
        ) {
            Text(
                stringResource(R.string.watch_privacy),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ExpandableBlock(
            R.string.about_version_title,
            stringResource(R.string.about_version_summary),
            Destination.DETAILS,
        ) {
            Text(
                stringResource(R.string.about_version_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PrivacyInformation()
        Text(
            stringResource(R.string.privacy_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (pickingTrayTime) {
        ClockDialog(
            value = LocalTime.of(trayHour, trayMinute),
            onSelect = { selected ->
                trayHour = selected.hour
                trayMinute = selected.minute
                pickingTrayTime = false
            },
            onDismiss = { pickingTrayTime = false },
        )
    }
}

@Composable
private fun AppearanceSettingsCard(
    themeMode: AppThemeMode,
    appLanguage: AppLanguage,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    val yinji = YinjiTheme.colors
    YinjiCard(shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.appearance_heading),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.appearance_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.theme_mode_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                    AppThemeMode.SYSTEM to R.string.theme_system,
                    AppThemeMode.LIGHT to R.string.theme_light,
                    AppThemeMode.DARK to R.string.theme_dark,
                )
                .forEach { (mode, labelRes) ->
                    val selected = themeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTheme(mode) },
                        shape = RoundedCornerShape(12.dp),
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = yinji.wearingContainer,
                                selectedLabelColor = yinji.onWearingContainer,
                            ),
                        label = {
                            Text(
                                stringResource(labelRes),
                                fontWeight =
                                    if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                    )
                }
        }
        Text(
            stringResource(R.string.language_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                    AppLanguage.SYSTEM to R.string.language_system,
                    AppLanguage.ZH to R.string.language_zh,
                    AppLanguage.EN to R.string.language_en,
                )
                .forEach { (lang, labelRes) ->
                    val selected = appLanguage == lang
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectLanguage(lang) },
                        shape = RoundedCornerShape(12.dp),
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = yinji.wearingContainer,
                                selectedLabelColor = yinji.onWearingContainer,
                            ),
                        label = {
                            Text(
                                stringResource(labelRes),
                                fontWeight =
                                    if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                    )
                }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onChecked,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
private fun ExpensesSettingsLink(onExpenses: () -> Unit) {
    val yinji = YinjiTheme.colors
    YinjiCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp),
        onClick = onExpenses,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = yinji.wearingContainer,
                contentColor = yinji.wearing,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) { TrackerNavIcon(Destination.EXPENSES) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.expenses_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.expenses_settings_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TrackerChevron(forward = true, description = "")
        }
    }
}

@Composable
private fun PrivacyLockSettingsCard(
    lockMode: AppLockMode,
    deviceSecure: Boolean,
    onSelectLock: (AppLockMode) -> Unit,
) {
    val yinji = YinjiTheme.colors
    YinjiCard(shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.privacy_lock_heading),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.privacy_lock_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                    AppLockMode.OFF to R.string.privacy_lock_off,
                    AppLockMode.PHOTOS_ONLY to R.string.privacy_lock_photos,
                    AppLockMode.WHOLE_APP to R.string.privacy_lock_whole_app,
                )
                .forEach { (mode, labelRes) ->
                    val selected = lockMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectLock(mode) },
                        enabled = mode == AppLockMode.OFF || deviceSecure,
                        shape = RoundedCornerShape(12.dp),
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = yinji.wearingContainer,
                                selectedLabelColor = yinji.onWearingContainer,
                            ),
                        label = {
                            Text(
                                stringResource(labelRes),
                                fontWeight =
                                    if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                    )
                }
        }
        if (!deviceSecure) {
            Text(
                stringResource(R.string.privacy_lock_no_device_credential),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TreatmentSettingsLink(onDetails: () -> Unit) {
    val yinji = YinjiTheme.colors
    YinjiCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp),
        onClick = onDetails,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = yinji.wearingContainer,
                contentColor = yinji.wearing,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) { TrackerNavIcon(Destination.DETAILS) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.treatment_details),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.support_plan_edit_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TrackerChevron(forward = true, description = "")
        }
    }
}
