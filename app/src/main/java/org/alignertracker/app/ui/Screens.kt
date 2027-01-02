package org.alignertracker.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.core.text.BidiFormatter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.max
import org.alignertracker.app.R
import org.alignertracker.app.domain.DaySummary
import org.alignertracker.app.domain.HistoricalTrayDraft
import org.alignertracker.app.domain.TrackerSnapshot
import org.alignertracker.app.domain.TreatmentPlan
import org.alignertracker.app.domain.WearEvent
import org.alignertracker.app.domain.WearMath

@Composable
internal fun localizedPhaseName(name: String): String =
    if (name == "Initial treatment") stringResource(R.string.phase_initial_localized) else name

@Composable
internal fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.widthIn(max = 680.dp)
            .fillMaxWidth()
            .semantics { isTraversalGroup = true }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

internal val LocalScreenHeadingVisible = androidx.compose.runtime.staticCompositionLocalOf { true }

@Composable
internal fun Heading(@StringRes title: Int) {
    if (!LocalScreenHeadingVisible.current) return
    Text(
        stringResource(title),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
internal fun Section(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

@Composable
internal fun Entry(
    value: String,
    onChange: (String) -> Unit,
    @StringRes label: Int,
    numeric: Boolean = false,
    error: Boolean = false,
    @StringRes errorMessage: Int? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val message = errorMessage?.let { stringResource(it) }
    TrackerTextField(
        value,
        onChange,
        modifier.fillMaxWidth().semantics { if (error && message != null) this.error(message) },
        label = { Text(stringResource(label)) },
        supportingText = message?.let { { Text(it) } },
        singleLine = true,
        isError = error,
        enabled = enabled,
        keyboardOptions =
            KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
    )
}

@Composable
internal fun ErrorText(@StringRes error: Int) {
    Text(
        stringResource(error),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
    )
}

@Composable
internal fun durationLabel(millis: Long): String {
    val minutes = max(0L, millis) / 60_000
    val hours = minutes / 60
    val remainingMinutes = minutes % 60
    return if (hours == 0L) {
        androidx.compose.ui.res.pluralStringResource(
            R.plurals.duration_minutes,
            remainingMinutes.toInt(),
            remainingMinutes,
        )
    } else {
        stringResource(
            R.string.duration_hours_minutes,
            androidx.compose.ui.res.pluralStringResource(
                R.plurals.duration_hours,
                hours.toInt(),
                hours,
            ),
            androidx.compose.ui.res.pluralStringResource(
                R.plurals.duration_minutes,
                remainingMinutes.toInt(),
                remainingMinutes,
            ),
        )
    }
}

internal fun formatDateForLocale(date: LocalDate, locale: Locale): String =
    if (DisplaySettings.isChinese(locale))
        date.format(DateTimeFormatter.ofPattern("yyyy年M月d日", locale))
    else date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

@Composable
private fun currentLocale(): Locale =
    ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

@Composable
internal fun readableDate(date: LocalDate): String {
    val locale = currentLocale()
    return BidiFormatter.getInstance(locale).unicodeWrap(formatDateForLocale(date, locale))
}

@Composable
internal fun readableTime(at: Long, zone: ZoneId, includeDate: Boolean = true): String {
    val locale = currentLocale()
    val zoned = Instant.ofEpochMilli(at).atZone(zone)
    if (DisplaySettings.isChinese(locale)) {
        val pattern = if (includeDate) "M月d日 HH:mm" else "HH:mm"
        return zoned.format(DateTimeFormatter.ofPattern(pattern, locale))
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val pattern =
        android.text.format.DateFormat.getBestDateTimePattern(
            locale,
            (if (includeDate) "yMMMd" else "") +
                if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm",
        )
    return BidiFormatter.getInstance(locale)
        .unicodeWrap(zoned.format(DateTimeFormatter.ofPattern(pattern, locale)))
}

@Composable
internal fun readableZone(zoneId: String): String =
    BidiFormatter.getInstance(currentLocale())
        .unicodeWrap(
            ZoneId.of(zoneId).getDisplayName(java.time.format.TextStyle.FULL, currentLocale()) +
                " · " +
                zoneId.replace('_', ' ')
        )

internal fun parseUserInteger(value: String): Int? {
    val input = value.trim()
    if (input.isEmpty()) return null
    var result = 0
    input.forEach { character ->
        val digit = Character.digit(character, 10)
        if (digit < 0 || result > (Int.MAX_VALUE - digit) / 10) return null
        result = result * 10 + digit
    }
    return result
}

internal fun parseUserHours(value: String): Int? {
    val normalized = StringBuilder()
    var separatorSeen = false
    value.trim().forEach { character ->
        val digit = Character.digit(character, 10)
        when {
            digit >= 0 -> normalized.append(digit)
            (character == '.' || character == ',' || character == '\u066B') && !separatorSeen -> {
                normalized.append('.')
                separatorSeen = true
            }
            else -> return null
        }
    }
    if (normalized.isEmpty() || normalized.length > 8) return null
    return runCatching {
            (normalized.toString().toBigDecimal() * 60.toBigDecimal()).intValueExact()
        }
        .getOrNull()
}

data class StartupPlanConfig(
    val dailyGoalMinutes: Int? = null,
    val totalTrays: Int? = null,
    val currentTray: Int? = null,
    val daysPerTray: Int? = null,
    val currentTrayStartedOn: String? = null,
    val historicalTrays: List<HistoricalTrayDraft> = emptyList(),
    val enableTrayReminder: Boolean = false,
    val trayReminderHour: Int = 21,
    val trayReminderMinute: Int = 0,
)

@Composable
fun OnboardingScreen(busy: Boolean, onStart: (Boolean, String) -> Unit, onImport: () -> Unit) =
    OnboardingScreen(
        busy = busy,
        onStartWithConfig = { wearing, zone, _ -> onStart(wearing, zone) },
        onImport = onImport,
    )

@Composable
fun OnboardingScreen(
    busy: Boolean,
    onStartWithConfig: (Boolean, String, StartupPlanConfig) -> Unit,
    onImport: () -> Unit,
) {
    var zone by rememberSaveable { mutableStateOf(ZoneId.systemDefault().id) }
    val todayInZone = LocalDate.now(ZoneId.of(zone))
    var wearing by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var goalHoursInput by rememberSaveable { mutableStateOf("22") }
    var totalTraysInput by rememberSaveable { mutableStateOf("") }
    var currentTrayInput by rememberSaveable { mutableStateOf("1") }
    var daysPerTrayInput by rememberSaveable { mutableStateOf("7") }
    var currentTrayStart by rememberSaveable { mutableStateOf(todayInZone.toString()) }
    var pickingCurrentStart by rememberSaveable { mutableStateOf(false) }
    var pastTrayEntries by
        androidx.compose.runtime.remember { mutableStateOf(listOf<HistoricalTrayDraft>()) }
    var pickingPastTarget by
        androidx.compose.runtime.remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    var enableTrayReminder by rememberSaveable { mutableStateOf(true) }
    var reminderHour by rememberSaveable { mutableStateOf(21) }
    var attempted by rememberSaveable { mutableStateOf(false) }

    val parsedGoalMinutes = if (goalHoursInput.isBlank()) null else parseUserHours(goalHoursInput)
    val goalError =
        goalHoursInput.isNotBlank() && (parsedGoalMinutes == null || parsedGoalMinutes !in 1..1440)
    val parsedTotalTrays =
        if (totalTraysInput.isBlank()) null else parseUserInteger(totalTraysInput)
    val totalError =
        totalTraysInput.isNotBlank() && (parsedTotalTrays == null || parsedTotalTrays !in 1..1000)
    val parsedCurrentTray =
        if (currentTrayInput.isBlank()) null else parseUserInteger(currentTrayInput)
    val currentError =
        currentTrayInput.isNotBlank() &&
            (parsedCurrentTray == null ||
                parsedCurrentTray !in 1..1000 ||
                (parsedTotalTrays != null && parsedCurrentTray > parsedTotalTrays))
    val parsedDaysPerTray =
        if (daysPerTrayInput.isBlank()) null else parseUserInteger(daysPerTrayInput)
    val daysError =
        daysPerTrayInput.isNotBlank() && (parsedDaysPerTray == null || parsedDaysPerTray !in 1..365)
    val formValid = !goalError && !totalError && !currentError && !daysError

    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    val currentTrayStartDate =
        runCatching { LocalDate.parse(currentTrayStart) }.getOrDefault(todayInZone)
    val nextChangePreview =
        if (!daysError && parsedDaysPerTray != null && parsedTotalTrays != null && !totalError)
            currentTrayStartDate.plusDays(parsedDaysPerTray.toLong())
        else null

    fun autoFillPastTrays() {
        val current = parsedCurrentTray ?: return
        val interval = (parsedDaysPerTray ?: 7).coerceIn(1, 365)
        if (current <= 1) {
            pastTrayEntries = emptyList()
            return
        }
        val list = mutableListOf<HistoricalTrayDraft>()
        var endDate = currentTrayStartDate
        for (tray in (current - 1) downTo 1) {
            val startDate = endDate.minusDays(interval.toLong())
            list += HistoricalTrayDraft(tray, startDate.toString(), endDate.toString(), interval)
            endDate = startDate
        }
        pastTrayEntries = list.reversed()
    }

    ScreenColumn {
        // Brand Hero Header
        YinjiCard(
            shape = RoundedCornerShape(26.dp),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 22.dp),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_tracker),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(60.dp).clip(RoundedCornerShape(16.dp)),
                )
                Text(
                    stringResource(R.string.quick_start_title),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(R.string.onboarding_brand_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Surface(shape = CircleShape, color = yinji.wearingContainer) {
                    Text(
                        stringResource(R.string.onboarding_feature_offline),
                        style = MaterialTheme.typography.labelMedium,
                        color = yinji.onWearingContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // First-launch Treatment Plan Card (Daily wear goal, Total/Current tray, Days per tray)
        YinjiCard(shape = RoundedCornerShape(24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.onboarding_plan_heading),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(R.string.onboarding_plan_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            // 1. Daily wear target presets + custom hours input
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.onboarding_goal_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(20, 21, 22).forEach { hours ->
                        val selected = goalHoursInput.trim() == hours.toString()
                        FilterChip(
                            selected = selected,
                            onClick = { goalHoursInput = hours.toString() },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = yinji.wearingContainer,
                                    selectedLabelColor = yinji.onWearingContainer,
                                ),
                            label = {
                                Text(
                                    stringResource(R.string.onboarding_chip_hours, hours),
                                    fontWeight =
                                        if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                        )
                    }
                }
                Entry(
                    value = goalHoursInput,
                    onChange = { goalHoursInput = it },
                    label = R.string.onboarding_custom_hours,
                    numeric = true,
                    error = attempted && goalError,
                    errorMessage =
                        if (attempted && goalError) R.string.goal_hours_invalid else null,
                    enabled = !busy,
                )
            }

            // 2. Total trays & Current tray
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stackFields = maxWidth / LocalDensity.current.fontScale < 300.dp
                if (stackFields) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Entry(
                            value = totalTraysInput,
                            onChange = { totalTraysInput = it },
                            label = R.string.optional_total_trays,
                            numeric = true,
                            error = attempted && totalError,
                            errorMessage =
                                if (attempted && totalError) R.string.tray_count_invalid else null,
                            enabled = !busy,
                        )
                        Entry(
                            value = currentTrayInput,
                            onChange = { currentTrayInput = it },
                            label = R.string.optional_current_tray,
                            numeric = true,
                            error = attempted && currentError,
                            errorMessage =
                                if (attempted && currentError) R.string.current_tray_invalid
                                else null,
                            enabled = !busy,
                        )
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Entry(
                            value = totalTraysInput,
                            onChange = { totalTraysInput = it },
                            label = R.string.optional_total_trays,
                            numeric = true,
                            error = attempted && totalError,
                            errorMessage =
                                if (attempted && totalError) R.string.tray_count_invalid else null,
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        )
                        Entry(
                            value = currentTrayInput,
                            onChange = { currentTrayInput = it },
                            label = R.string.optional_current_tray,
                            numeric = true,
                            error = attempted && currentError,
                            errorMessage =
                                if (attempted && currentError) R.string.current_tray_invalid
                                else null,
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 3. Days per tray presets + custom input
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.onboarding_days_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(7, 10, 14).forEach { days ->
                        val selected = daysPerTrayInput.trim() == days.toString()
                        FilterChip(
                            selected = selected,
                            onClick = { daysPerTrayInput = days.toString() },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = yinji.wearingContainer,
                                    selectedLabelColor = yinji.onWearingContainer,
                                ),
                            label = {
                                Text(
                                    stringResource(R.string.onboarding_chip_days, days),
                                    fontWeight =
                                        if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                        )
                    }
                }
                Entry(
                    value = daysPerTrayInput,
                    onChange = { daysPerTrayInput = it },
                    label = R.string.onboarding_custom_days,
                    numeric = true,
                    error = attempted && daysError,
                    errorMessage = if (attempted && daysError) R.string.tray_days_invalid else null,
                    enabled = !busy,
                )
            }

            // 4. Current tray actual start date & past trays migration backfill
            if (parsedTotalTrays != null && !totalError) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.onboarding_current_tray_started),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { pickingCurrentStart = true },
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(readableDate(currentTrayStartDate))
                    }
                }

                if (parsedCurrentTray != null && parsedCurrentTray > 1 && !currentError) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                stringResource(R.string.onboarding_past_trays_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                stringResource(
                                    R.string.onboarding_past_trays_hint,
                                    parsedCurrentTray - 1,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = ::autoFillPastTrays,
                                    enabled = !busy,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(stringResource(R.string.onboarding_autofill_past))
                                }
                                if (pastTrayEntries.isNotEmpty()) {
                                    TextButton(
                                        onClick = { pastTrayEntries = emptyList() },
                                        enabled = !busy,
                                    ) {
                                        Text(stringResource(R.string.onboarding_clear_past))
                                    }
                                }
                            }
                            pastTrayEntries
                                .filter { it.trayNumber < parsedCurrentTray }
                                .forEach { entry ->
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            stringResource(
                                                R.string.onboarding_past_tray_row,
                                                entry.trayNumber,
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.widthIn(min = 56.dp),
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                pickingPastTarget = entry.trayNumber to true
                                            },
                                            enabled = !busy,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding =
                                                PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(
                                                entry.startedOn,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                        Text("→", style = MaterialTheme.typography.bodySmall)
                                        OutlinedButton(
                                            onClick = {
                                                pickingPastTarget = entry.trayNumber to false
                                            },
                                            enabled = !busy,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding =
                                                PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(
                                                entry.endedOn,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        stringResource(R.string.onboarding_tray_reminder_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = enableTrayReminder,
                        onCheckedChange = { enableTrayReminder = it },
                        enabled = !busy,
                    )
                }
                if (enableTrayReminder) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                                9 to R.string.reminder_time_morning,
                                21 to R.string.reminder_time_bedtime_21,
                                22 to R.string.reminder_time_bedtime_22,
                            )
                            .forEach { (hour, labelRes) ->
                                val selected = reminderHour == hour
                                FilterChip(
                                    selected = selected,
                                    onClick = { reminderHour = hour },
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
                    }
                }
            }

            if (nextChangePreview != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = yinji.wearingContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            R.string.setup_date_preview,
                            readableDate(nextChangePreview),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = yinji.onWearingContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // State picker card
        YinjiCard(shape = RoundedCornerShape(24.dp)) {
            Text(
                stringResource(R.string.setup_state),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.onboarding_choose_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (state in listOf(true, false)) {
                    val selected = wearing == state
                    val accent = if (state) yinji.wearing else yinji.removed
                    val container = if (state) yinji.wearingContainer else yinji.removedContainer
                    val cardShape = RoundedCornerShape(16.dp)
                    Surface(
                        color = if (selected) container else colors.surface,
                        shape = cardShape,
                        border =
                            BorderStroke(
                                if (selected) 1.8.dp else 1.dp,
                                if (selected) accent else colors.outlineVariant,
                            ),
                    ) {
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(cardShape)
                                .selectable(
                                    selected,
                                    enabled = !busy,
                                    role = Role.RadioButton,
                                    onClick = { wearing = state },
                                )
                                .heightIn(min = 68.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                                enabled = !busy,
                                colors = RadioButtonDefaults.colors(selectedColor = accent),
                            )
                            Text(
                                stringResource(
                                    if (state) R.string.state_in else R.string.state_out
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) accent else colors.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            AlignerStatusIllustration(wearing = state, compact = true)
                        }
                    }
                }
            }
            Text(
                stringResource(R.string.setup_coverage),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Button(
                onClick = {
                    attempted = true
                    if (formValid && wearing != null) {
                        val hasScheduleFields = parsedTotalTrays != null
                        val validPast =
                            if (hasScheduleFields && parsedCurrentTray != null) {
                                pastTrayEntries.filter {
                                    it.trayNumber in 1 until parsedCurrentTray &&
                                        it.startedOn <= it.endedOn &&
                                        it.endedOn <= todayInZone.toString()
                                }
                            } else emptyList()
                        onStartWithConfig(
                            wearing!!,
                            zone,
                            StartupPlanConfig(
                                dailyGoalMinutes = parsedGoalMinutes,
                                totalTrays = parsedTotalTrays,
                                currentTray =
                                    if (hasScheduleFields) parsedCurrentTray ?: 1
                                    else parsedCurrentTray,
                                daysPerTray =
                                    if (hasScheduleFields) parsedDaysPerTray
                                    else if (parsedCurrentTray != null) parsedDaysPerTray else null,
                                currentTrayStartedOn =
                                    if (hasScheduleFields) currentTrayStartDate.toString()
                                    else null,
                                historicalTrays = validPast,
                                enableTrayReminder = hasScheduleFields && enableTrayReminder,
                                trayReminderHour = reminderHour,
                                trayReminderMinute = 0,
                            ),
                        )
                    }
                },
                enabled = !busy && wearing != null,
                shape = RoundedCornerShape(16.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = if (wearing == false) yinji.removed else yinji.wearing,
                        contentColor = Color.White,
                    ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(
                    stringResource(if (busy) R.string.saving else R.string.setup_start),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        OutlinedButton(
            shape = RoundedCornerShape(16.dp),
            onClick = onImport,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) {
            Text(stringResource(R.string.setup_import))
        }
    }

    if (pickingCurrentStart) {
        CalendarDialog(
            value = currentTrayStart,
            latest = todayInZone,
            onSelect = {
                currentTrayStart = it
                pickingCurrentStart = false
            },
            onDismiss = { pickingCurrentStart = false },
        )
    }

    pickingPastTarget?.let { (trayNo, isStart) ->
        val existing = pastTrayEntries.firstOrNull { it.trayNumber == trayNo }
        if (existing != null) {
            CalendarDialog(
                value = if (isStart) existing.startedOn else existing.endedOn,
                latest = todayInZone,
                onSelect = { chosen ->
                    pastTrayEntries =
                        pastTrayEntries.map { row ->
                            if (row.trayNumber != trayNo) row
                            else if (isStart)
                                row.copy(startedOn = chosen, endedOn = maxOf(chosen, row.endedOn))
                            else
                                row.copy(startedOn = minOf(row.startedOn, chosen), endedOn = chosen)
                        }
                    pickingPastTarget = null
                },
                onDismiss = { pickingPastTarget = null },
            )
        }
    }
}

@Composable
internal fun trayLabel(plan: TreatmentPlan): String =
    when {
        plan.currentTray == null -> stringResource(R.string.tray_unknown)
        plan.totalTrays == null -> stringResource(R.string.tray_number_only, plan.currentTray)
        else -> stringResource(R.string.tray_fraction, plan.currentTray, plan.totalTrays)
    }

@Composable
internal fun Totals(
    summary: DaySummary,
    now: Instant,
    zone: ZoneId,
    showCurrentNote: Boolean = false,
    wearGoalBelowBar: Boolean = false,
    timelineSnapshot: TrackerSnapshot? = null,
    showTopWornRow: Boolean = !wearGoalBelowBar,
) {
    val date = LocalDate.parse(summary.date)
    val elapsed =
        Duration.between(
                date.atStartOfDay(zone).toInstant(),
                minOf(date.plusDays(1).atStartOfDay(zone).toInstant(), now),
            )
            .toMillis()
            .coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showTopWornRow) {
            SummaryRow(
                R.string.worn,
                if (summary.trackedMillis == 0L) stringResource(R.string.report_no_record)
                else compactDuration(summary.wornMillis),
                prominent = true,
            )
        }
        if (timelineSnapshot != null) HistoryDayTimeline(timelineSnapshot, date, now, zone)
        else BreakdownBar(summary, now, zone)
        if (wearGoalBelowBar) TodayWearGoal(summary)
        val colon = if (DisplaySettings.isChinese(currentLocale())) "：" else ": "
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.removed) +
                    colon +
                    if (summary.trackedMillis == 0L) stringResource(R.string.report_no_record)
                    else compactDuration(summary.removedMillis),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.untracked) +
                    colon +
                    compactDuration((elapsed - summary.trackedMillis).coerceAtLeast(0)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (timelineSnapshot != null) HistoryBarLegend()
        else
            DetailsDisclosure(R.string.time_details) {
                Text(stringResource(R.string.time_details_body))
                SummaryRow(R.string.covered, durationLabel(summary.trackedMillis))
                SummaryRow(R.string.future_time, durationLabel(dayParts(summary, now, zone).last()))
            }
    }
}

/** Compact facts retain complete units and stack when scaled text needs more room. */
@Composable
internal fun SummaryRow(@StringRes label: Int, value: String, prominent: Boolean = false) {
    BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        val valueStyle =
            if (prominent) MaterialTheme.typography.titleMedium
            else MaterialTheme.typography.bodyMedium
        if (maxWidth / LocalDensity.current.fontScale < 280.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, style = valueStyle)
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(label),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, Modifier.weight(1.15f), style = valueStyle, textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
internal fun MetricPair(
    @StringRes first: Int,
    firstValue: String,
    @StringRes second: Int,
    secondValue: String,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth / LocalDensity.current.fontScale < 280.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric(first, firstValue)
                Metric(second, secondValue)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) { Metric(first, firstValue) }
                Column(Modifier.weight(1f)) { Metric(second, secondValue) }
            }
        }
    }
}

@Composable
internal fun Metric(@StringRes title: Int, value: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun TodayScreen(
    snapshot: TrackerSnapshot,
    now: Instant,
    busy: Boolean,
    onToggle: (Boolean) -> Unit,
) = TodayScreen(snapshot, now, busy, {}, onToggle, {})

@Composable
fun TodayScreen(
    snapshot: TrackerSnapshot,
    now: Instant,
    busy: Boolean,
    onDetails: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onCorrect: () -> Unit = {},
    todayChewieSeconds: Int = 0,
    onSaveChewieSession: ((String, Int) -> Unit)? = null,
) {
    val plan = snapshot.plan ?: return
    val zone = ZoneId.of(plan.zoneId)
    val wearing = WearMath.isWearing(snapshot)
    val todayDate = now.atZone(zone).toLocalDate()
    val summary = WearMath.summarize(snapshot, todayDate, now)
    var showChewieDialog by rememberSaveable { mutableStateOf(false) }
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val uiPreferences =
        androidx.compose.ui.platform.LocalContext.current.getSharedPreferences(
            "presentation",
            android.content.Context.MODE_PRIVATE,
        )
    var detailsDismissed by
        rememberSaveable(plan.trackingStartedAt) {
            mutableStateOf(
                uiPreferences.getLong("detailsDismissedFor", -1L) == plan.trackingStartedAt
            )
        }
    val actionButtonColor by
        animateColorAsState(
            targetValue = if (wearing) yinji.removed else yinji.wearing,
            animationSpec = tween(300),
            label = "todayActionColor",
        )
    BoxWithConstraints(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
        val compact = maxHeight / LocalDensity.current.fontScale < 250.dp
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!compact) {
                    Text(
                        readableDate(now.atZone(zone).toLocalDate()),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                // 1. Hero Circular Wear Gauge Card
                TodayHeroCard(
                    snapshot = snapshot,
                    summary = summary,
                    now = now,
                    zone = zone,
                    wearing = wearing,
                )

                // 2. Dual Quick Metric Cards (Break Budget + Current Tray)
                if (!plan.completed) {
                    TodayQuickMetricsRow(
                        snapshot = snapshot,
                        summary = summary,
                        now = now,
                        zone = zone,
                        onDetails = onDetails,
                    )
                }

                // 2.5 Chewie Timer & Daily Log Card
                if (!plan.completed && onSaveChewieSession != null) {
                    TodayChewieCard(
                        todaySeconds = todayChewieSeconds,
                        wearing = wearing,
                        busy = busy,
                        onStartTimer = { showChewieDialog = true },
                    )
                }

                if (compact && !plan.completed) {
                    TextButton(onClick = onCorrect, enabled = !busy) {
                        Text(stringResource(R.string.correct_missed_transition))
                    }
                }

                // 3. Today 24-Hour Timeline Card
                YinjiCard(shape = RoundedCornerShape(22.dp)) {
                    Text(
                        stringResource(R.string.today_timeline_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Totals(
                        summary = summary,
                        now = now,
                        zone = zone,
                        showCurrentNote = !plan.completed,
                        wearGoalBelowBar = false,
                        timelineSnapshot = snapshot,
                        showTopWornRow = false,
                    )
                }

                // 4. Optional treatment details setup card
                if (
                    !detailsDismissed &&
                        !plan.completed &&
                        (plan.dailyGoalMinutes == null || !plan.hasSchedule)
                ) {
                    YinjiCard(
                        containerColor = yinji.wearingContainer.copy(alpha = 0.5f),
                        borderColor = yinji.wearingBorder,
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(
                            stringResource(R.string.optional_details_invitation),
                            style = MaterialTheme.typography.titleMedium,
                            color = yinji.onWearingContainer,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(R.string.optional_details_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = onDetails,
                                shape = RoundedCornerShape(12.dp),
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = yinji.wearing,
                                        contentColor = Color.White,
                                    ),
                            ) {
                                Text(stringResource(R.string.add_treatment_details))
                            }
                            TextButton(
                                onClick = {
                                    detailsDismissed = true
                                    uiPreferences
                                        .edit()
                                        .putLong("detailsDismissedFor", plan.trackingStartedAt)
                                        .apply()
                                }
                            ) {
                                Text(stringResource(R.string.not_now))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            // Pinned Dual-Color Action Dock
            if (!plan.completed) {
                Surface(color = yinji.cardSurface, shadowElevation = 0.dp) {
                    Column(Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = yinji.cardBorder)
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Button(
                                shape = RoundedCornerShape(16.dp),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggle(!wearing)
                                },
                                enabled = !busy,
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = actionButtonColor,
                                        contentColor = Color.White,
                                    ),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (busy) R.string.saving
                                        else if (wearing) R.string.take_out else R.string.put_in
                                    ),
                                    style =
                                        MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                )
                            }
                            if (!compact) {
                                TextButton(
                                    onClick = onCorrect,
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                                ) {
                                    Text(
                                        stringResource(R.string.correct_missed_transition),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChewieDialog && onSaveChewieSession != null) {
        ChewieTimerDialog(
            onSaveSession = { seconds ->
                showChewieDialog = false
                onSaveChewieSession(todayDate.toString(), seconds)
            },
            onDismiss = { showChewieDialog = false },
        )
    }
}

@Composable
fun ScheduleScreen(
    snapshot: TrackerSnapshot,
    busy: Boolean,
    onAdvance: () -> Unit,
    onComplete: () -> Unit,
    onDetails: () -> Unit = {},
    now: Instant = Instant.now(),
    onAddNextToCalendar: (() -> Unit)? = null,
    onExportCalendarIcs: (() -> Unit)? = null,
) {
    val plan = snapshot.plan ?: return
    val due = WearMath.nextChangeDate(snapshot)
    val lastTray = plan.hasSchedule && plan.currentTray == plan.totalTrays
    var expanded by rememberSaveable { mutableStateOf(false) }
    val yinji = YinjiTheme.colors
    ScreenColumn {
        Heading(R.string.plan_heading)
        if (plan.completed) {
            YinjiCard {
                Text(
                    stringResource(R.string.completed_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    stringResource(R.string.completed_body),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (due == null) {
            YinjiCard(shape = RoundedCornerShape(24.dp)) {
                Text(
                    stringResource(R.string.schedule_plan_next),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    stringResource(R.string.schedule_missing_details),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (plan.currentTray != null)
                    Text(trayLabel(plan), style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = onDetails,
                    enabled = !busy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.edit_treatment_details))
                }
            }
        } else {
            ScheduleNextChange(plan, due, now, lastTray)
            Text(
                stringResource(R.string.schedule_estimate_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            if (plan.hasSchedule) {
                Button(
                    onClick = if (lastTray) onComplete else onAdvance,
                    enabled = !busy,
                    shape = RoundedCornerShape(16.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = yinji.wearing,
                            contentColor = Color.White,
                        ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        stringResource(
                            if (lastTray) R.string.complete_action else R.string.advance_tray
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            OutlinedButton(
                onClick = onDetails,
                enabled = !busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) {
                Text(stringResource(R.string.edit_treatment_details))
            }
            if (onAddNextToCalendar != null || onExportCalendarIcs != null) {
                YinjiCard(shape = RoundedCornerShape(22.dp)) {
                    Text(
                        stringResource(R.string.calendar_sync_heading),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.calendar_sync_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (onAddNextToCalendar != null) {
                        OutlinedButton(
                            onClick = onAddNextToCalendar,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.calendar_add_next_button))
                        }
                    }
                    if (onExportCalendarIcs != null) {
                        OutlinedButton(
                            onClick = onExportCalendarIcs,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.calendar_export_ics_button))
                        }
                    }
                }
            }
            val following = WearMath.futureTrayStarts(snapshot).drop(1)
            if (following.isNotEmpty()) {
                YinjiCard(shape = RoundedCornerShape(22.dp)) {
                    Text(
                        stringResource(R.string.schedule_after_next),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    (if (expanded) following else following.take(3)).forEach { (tray, startDate) ->
                        TrayMilestone(
                            stringResource(R.string.tray_number_only, tray),
                            readableDate(startDate),
                            true,
                            showStateLabel = false,
                        )
                    }
                    if (following.size > 3)
                        TextButton(onClick = { expanded = !expanded }) {
                            Text(
                                stringResource(
                                    if (expanded) R.string.schedule_fewer
                                    else R.string.schedule_more
                                )
                            )
                        }
                    if (expanded && plan.totalTrays!! > plan.currentTray!! + 12)
                        Text(
                            stringResource(R.string.future_more),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                }
            }
        }
        if (snapshot.trayHistory.isNotEmpty()) {
            YinjiCard(shape = RoundedCornerShape(22.dp)) {
                DetailsDisclosure(R.string.actual_tray_history) {
                    snapshot.trayHistory.takeLast(4).forEach { entry ->
                        TrayMilestone(
                            stringResource(R.string.tray_number_only, entry.trayNumber),
                            readableDate(LocalDate.parse(entry.startedOn)),
                            false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    snapshot: TrackerSnapshot,
    now: Instant,
    busy: Boolean,
    onEdit: (Long) -> Unit,
    onAddMissingInterval: ((Long, Long, Boolean, () -> Unit) -> Unit)? = null,
) {
    val plan = snapshot.plan ?: return
    val zone = ZoneId.of(plan.zoneId)
    val today = now.atZone(zone).toLocalDate()
    var selected by rememberSaveable(plan.trackingStartedAt) { mutableStateOf(today.toString()) }
    var dateEntry by rememberSaveable { mutableStateOf(false) }
    var showMissingDialog by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.parse(selected)
    val summary = WearMath.summarize(snapshot, date, now)
    val events =
        snapshot.events.filter { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() == date }
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    val goalMet =
        summary.trackedMillis > 0L &&
            summary.goalMinutes != null &&
            summary.wornMillis >= summary.goalMinutes * 60_000L
    val showGoalBadge = summary.trackedMillis > 0L && summary.goalMinutes != null
    val activeEndAt = plan.completedAt?.let { minOf(it, now.toEpochMilli()) } ?: now.toEpochMilli()

    ScreenColumn {
        Heading(R.string.history_heading)

        // Date Picker Capsule Card
        YinjiCard(
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { selected = date.minusDays(1).toString() },
                    enabled = date > LocalDate.of(1970, 1, 1),
                ) {
                    TrackerChevron(
                        forward = false,
                        description = stringResource(R.string.previous_day),
                    )
                }
                TextButton(
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    onClick = { dateEntry = true },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(readableDate(date), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.choose_date),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = { selected = date.plusDays(1).toString() },
                    enabled = date < today,
                ) {
                    TrackerChevron(forward = true, description = stringResource(R.string.next_day))
                }
            }
        }

        // Day Summary & Timeline Card
        YinjiCard(shape = RoundedCornerShape(22.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.worn),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        if (summary.trackedMillis == 0L) stringResource(R.string.report_no_record)
                        else compactDuration(summary.wornMillis),
                        style =
                            MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                    )
                }
                if (showGoalBadge) {
                    Surface(
                        shape = CircleShape,
                        color = if (goalMet) yinji.goalMetContainer else yinji.removedContainer,
                    ) {
                        Text(
                            stringResource(
                                if (goalMet) R.string.history_target_met_badge
                                else R.string.history_target_missed_badge
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color =
                                if (goalMet) yinji.onGoalMetContainer else yinji.onRemovedContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            if (summary.trackedMillis == 0L) {
                Text(
                    stringResource(R.string.no_tracking),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Totals(
                summary = summary,
                now = now,
                zone = zone,
                showCurrentNote = date == today && !plan.completed,
                timelineSnapshot = snapshot,
                showTopWornRow = false,
            )
        }

        // State Changes Timeline Card
        YinjiCard(shape = RoundedCornerShape(22.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.events_heading),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                if (!plan.completed && onAddMissingInterval != null) {
                    FilledTonalButton(
                        onClick = { showMissingDialog = true },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = yinji.wearingContainer,
                                contentColor = yinji.onWearingContainer,
                            ),
                    ) {
                        Text(
                            stringResource(R.string.history_add_missing_interval),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            if (events.isEmpty()) {
                Text(
                    stringResource(R.string.no_changes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Column {
                    events.forEachIndexed { index, event ->
                        val globalIndex = snapshot.events.indexOfFirst { it.id == event.id }
                        val nextEvent = snapshot.events.getOrNull(globalIndex + 1)
                        val isLatest = nextEvent == null && !plan.completed
                        val segEnd = nextEvent?.at ?: activeEndAt
                        val hasGap =
                            snapshot.trackingGaps.any { it.endAt > event.at && it.startAt < segEnd }
                        val segMillis =
                            if (!hasGap && segEnd >= event.at) segEnd - event.at else null
                        HistoryEventRow(
                            event = event,
                            zone = zone,
                            first = index == 0,
                            last = index == events.lastIndex,
                            initial = event.id == snapshot.events.firstOrNull()?.id,
                            completed = plan.completed,
                            busy = busy,
                            onEdit = { onEdit(event.id) },
                            segmentDurationMillis = segMillis,
                            isOngoing = isLatest,
                        )
                    }
                }
            }
        }
    }
    if (dateEntry)
        CalendarDialog(
            selected,
            today,
            {
                selected = it
                dateEntry = false
            },
            { dateEntry = false },
        )
    if (showMissingDialog && onAddMissingInterval != null) {
        MissingIntervalQuickDialog(
            snapshot = snapshot,
            date = date,
            now = now,
            zone = zone,
            busy = busy,
            onDismiss = { showMissingDialog = false },
            onSave = { startAt, endAt, isWearing ->
                onAddMissingInterval(startAt, endAt, isWearing) { showMissingDialog = false }
            },
        )
    }
}

@Composable
private fun MissingIntervalQuickDialog(
    snapshot: TrackerSnapshot,
    date: LocalDate,
    now: Instant,
    zone: ZoneId,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Boolean) -> Unit,
) {
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    val today = now.atZone(zone).toLocalDate()
    val plan = snapshot.plan
    val events = snapshot.events
    val firstEvent = events.firstOrNull()

    // Compute stable minute-aligned initial defaults once when dialog opens for this date.
    val initial =
        androidx.compose.runtime.remember(date, plan?.trackingStartedAt) {
            val nowMin = now.atZone(zone).withSecond(0).withNano(0).toInstant().toEpochMilli()
            val maxEnd = minOf(nowMin - 60_000L, plan?.completedAt ?: Long.MAX_VALUE)
            val chosenEnd =
                if (date == today) {
                    maxEnd.coerceAtLeast(
                        date.atStartOfDay(zone).toInstant().toEpochMilli() + 60_000L
                    )
                } else {
                    minOf(date.atTime(12, 30).atZone(zone).toInstant().toEpochMilli(), maxEnd)
                }
            val candidateStart =
                if (date == today) {
                    val lastAt = events.lastOrNull()?.at
                    if (lastAt != null && chosenEnd - lastAt >= 5 * 60_000L) {
                        maxOf(((lastAt / 60_000L) + 1L) * 60_000L, chosenEnd - 30 * 60_000L)
                    } else {
                        (chosenEnd - 30 * 60_000L).coerceAtLeast(
                            date.atStartOfDay(zone).toInstant().toEpochMilli()
                        )
                    }
                } else {
                    chosenEnd - 30 * 60_000L
                }
            val safeStart = candidateStart.coerceAtMost(chosenEnd - 60_000L)
            val surroundingWearing =
                events.lastOrNull { it.at < safeStart }?.wearing ?: firstEvent?.wearing ?: true
            Triple(safeStart, chosenEnd, !surroundingWearing)
        }

    val initStartZoned = Instant.ofEpochMilli(initial.first).atZone(zone)
    val initEndZoned = Instant.ofEpochMilli(initial.second).atZone(zone)
    var wearingState by rememberSaveable(date.toString()) { mutableStateOf(initial.third) }
    var startDate by
        rememberSaveable(date.toString()) {
            mutableStateOf(initStartZoned.toLocalDate().toString())
        }
    var startTime by
        rememberSaveable(date.toString()) {
            mutableStateOf("%02d:%02d".format(initStartZoned.hour, initStartZoned.minute))
        }
    var endDate by
        rememberSaveable(date.toString()) { mutableStateOf(initEndZoned.toLocalDate().toString()) }
    var endTime by
        rememberSaveable(date.toString()) {
            mutableStateOf("%02d:%02d".format(initEndZoned.hour, initEndZoned.minute))
        }

    val parsedStartDate = runCatching { LocalDate.parse(startDate) }.getOrNull()
    val parsedEndDate = runCatching { LocalDate.parse(endDate) }.getOrNull()
    val startMillis = parsePickerTime(parsedStartDate, startTime, zone)
    val endMillis = parsePickerTime(parsedEndDate, endTime, zone)
    val upperBound = minOf(plan?.completedAt ?: now.toEpochMilli(), now.toEpochMilli())

    // Live inline validation mirroring TrackerRepository.insertMissingInterval exactly
    val validationIssue: Int? =
        when {
            startMillis == null || endMillis == null -> R.string.timestamp_invalid
            startMillis >= endMillis -> R.string.error_missing_interval_order
            endMillis > upperBound -> R.string.history_missing_future_error
            snapshot.trackingGaps.any { startMillis < it.endAt && endMillis > it.startAt } ->
                R.string.error_missing_interval_gap
            firstEvent != null &&
                (startMillis < firstEvent.at ||
                    (startMillis == firstEvent.at && wearingState != firstEvent.wearing)) -> {
                val secondAt = events.getOrNull(1)?.at
                if (secondAt != null && endMillis >= secondAt)
                    R.string.history_missing_crosses_switch
                else null
            }
            else -> {
                val ownerIdx = events.indexOfLast { it.at < startMillis }
                if (ownerIdx < 0) R.string.error_missing_interval_bounds
                else {
                    val owner = events[ownerIdx]
                    val nextAt = events.getOrNull(ownerIdx + 1)?.at
                    when {
                        nextAt != null && endMillis >= nextAt ->
                            R.string.history_missing_crosses_switch
                        owner.wearing == wearingState -> R.string.error_missing_interval_state
                        else -> null
                    }
                }
            }
        }

    val extendsEarlier =
        firstEvent != null &&
            startMillis != null &&
            startMillis < firstEvent.at &&
            validationIssue == null

    TrackerDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.history_missing_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.history_missing_dialog_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.history_missing_state_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to R.string.state_out, true to R.string.state_in).forEach {
                        (value, labelRes) ->
                        val selected = wearingState == value
                        FilterChip(
                            selected = selected,
                            onClick = { wearingState = value },
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor =
                                        if (value) yinji.wearingContainer
                                        else yinji.removedContainer,
                                    selectedLabelColor =
                                        if (value) yinji.onWearingContainer
                                        else yinji.onRemovedContainer,
                                ),
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.history_missing_start),
                    style = MaterialTheme.typography.labelLarge,
                )
                DateField(
                    value = startDate,
                    onChange = { chosen ->
                        startDate = chosen
                        if (endDate < chosen) endDate = chosen
                    },
                    label = R.string.picker_date,
                    latest = today,
                    enabled = !busy,
                )
                TimeField(
                    value = startTime,
                    onChange = { startTime = it },
                    label = R.string.choose_time,
                    date = parsedStartDate,
                    zone = zone,
                    enabled = !busy,
                )
                Text(
                    stringResource(R.string.history_missing_end),
                    style = MaterialTheme.typography.labelLarge,
                )
                DateField(
                    value = endDate,
                    onChange = { endDate = it },
                    label = R.string.picker_date,
                    latest = today,
                    enabled = !busy,
                )
                TimeField(
                    value = endTime,
                    onChange = { endTime = it },
                    label = R.string.choose_time,
                    date = parsedEndDate,
                    zone = zone,
                    enabled = !busy,
                )
                if (startMillis != null && endMillis != null && endMillis > startMillis) {
                    Text(
                        stringResource(
                            R.string.history_missing_duration_preview,
                            durationLabel(endMillis - startMillis),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = yinji.wearing,
                    )
                }
                if (extendsEarlier) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = yinji.wearingContainer.copy(alpha = 0.6f),
                    ) {
                        Text(
                            stringResource(
                                R.string.history_missing_extends_start_note,
                                readableTime(firstEvent!!.at, zone),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = yinji.onWearingContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                if (validationIssue != null) {
                    ErrorText(validationIssue)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled =
                    !busy && validationIssue == null && startMillis != null && endMillis != null,
                onClick = { onSave(startMillis!!, endMillis!!, wearingState) },
            ) {
                Text(stringResource(if (busy) R.string.saving else R.string.save_correction))
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
fun ProgressScreen(snapshot: TrackerSnapshot, now: Instant) {
    val plan = snapshot.plan ?: return
    val zone = ZoneId.of(plan.zoneId)
    val today = now.atZone(zone).toLocalDate()
    ScreenColumn {
        Heading(R.string.progress_heading)
        Text(trayLabel(plan), style = MaterialTheme.typography.titleLarge)
        listOf(7, 30).forEach { period ->
            val summaries =
                (0 until period).map {
                    WearMath.summarize(snapshot, today.minusDays(it.toLong()), now)
                }
            val recorded = summaries.filter { it.trackedMillis > 0 }
            val fullyTracked =
                summaries.filter {
                    val date = LocalDate.parse(it.date)
                    val fullDay =
                        Duration.between(
                                date.atStartOfDay(zone),
                                date.plusDays(1).atStartOfDay(zone),
                            )
                            .toMillis()
                    date < today && it.trackedMillis == fullDay && it.goalMinutes != null
                }
            YinjiCard {
                Text(
                    stringResource(R.string.progress_period, period),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                if (recorded.isEmpty()) Text(stringResource(R.string.no_progress))
                else {
                    Metric(
                        R.string.average_recorded,
                        durationLabel(recorded.sumOf { it.wornMillis } / recorded.size),
                    )
                    Text(stringResource(R.string.days_with_data, recorded.size, period))
                    Text(
                        stringResource(
                            R.string.full_days,
                            fullyTracked.count {
                                it.goalMinutes?.let { goal -> it.wornMillis >= goal * 60_000L } ==
                                    true
                            },
                            fullyTracked.size,
                        )
                    )
                }
                Text(
                    stringResource(R.string.progress_description),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Text(stringResource(R.string.progress_goal_policy))
    }
}

@Composable
internal fun EditEventDialog(
    snapshot: TrackerSnapshot,
    event: WearEvent,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit,
) {
    val zone = ZoneId.of(snapshot.plan!!.zoneId)
    var value by rememberSaveable(event.id) { mutableStateOf<Long?>(event.at) }
    var invalid by rememberSaveable(event.id) { mutableStateOf(false) }
    val index = snapshot.events.indexOfFirst { it.id == event.id }
    val previous = snapshot.events.getOrNull(index - 1)
    val following = snapshot.events.getOrNull(index + 1)
    TrackerDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.edit_event_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                previous?.let {
                    Text(stringResource(R.string.previous_event, readableTime(it.at, zone)))
                }
                Text(
                    if (following == null) stringResource(R.string.no_following_event)
                    else stringResource(R.string.following_event, readableTime(following.at, zone))
                )
                MomentField(
                    event.at,
                    {
                        value = it
                        invalid = false
                    },
                    zone,
                    !busy,
                )
                if (invalid) ErrorText(R.string.timestamp_invalid)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    val result =
                        runCatching {
                                val instant = requireNotNull(value)
                                require(
                                    previous != null &&
                                        instant > previous.at &&
                                        instant <= Instant.now().toEpochMilli()
                                )
                                require(following == null || instant < following.at)
                                instant
                            }
                            .getOrNull()
                    invalid = result == null
                    result?.let(onSave)
                },
            ) {
                Text(stringResource(if (busy) R.string.saving else R.string.save))
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
