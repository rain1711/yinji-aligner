package org.alignertracker.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.alignertracker.app.R
import org.alignertracker.app.domain.*

@Composable
fun TreatmentDetailsScreen(
    snapshot: TrackerSnapshot,
    model: TrackerViewModel,
    busy: Boolean,
    onDone: () -> Unit = {},
) {
    val active = snapshot.phases.firstOrNull { it.active }
    var intervals by
        rememberSaveable(active?.id) {
            mutableStateOf(
                active?.let { "1-${it.totalTrays}:${snapshot.plan?.daysPerTray}" }.orEmpty()
            )
        }
    var reason by rememberSaveable { mutableStateOf("") }
    var phaseName by rememberSaveable { mutableStateOf("") }
    var count by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableStateOf("") }
    var phaseWearing by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var kind by rememberSaveable { mutableStateOf(TreatmentPhaseKind.REFINEMENT.name) }
    var confirm by remember { mutableStateOf<String?>(null) }
    val parsed =
        runCatching {
                intervals
                    .split(',')
                    .map { part ->
                        val sides = part.trim().split(':')
                        require(sides.size == 2)
                        val range = sides[0].split('-')
                        require(range.size in 1..2)
                        TrayIntervalDraft(
                            range[0].trim().toInt(),
                            range.last().trim().toInt(),
                            sides[1].trim().toInt(),
                        )
                    }
                    .also { require(it.isNotEmpty()) }
            }
            .getOrNull()
    ScreenColumn {
        Heading(R.string.treatment_details)
        TreatmentPlanOverview(snapshot.plan)
        ExpandableBlock(
            R.string.support_plan_edit,
            stringResource(R.string.support_plan_edit_hint),
            Destination.DETAILS,
        ) {
            OptionalTreatmentForm(snapshot, model, busy)
        }
        if (active != null && snapshot.plan?.completed == false)
            ExpandableBlock(
                R.string.save_schedule,
                stringResource(R.string.support_schedule_hint),
                Destination.SCHEDULE,
            ) {
                Text(stringResource(R.string.schedule_instructions))
                TrackerTextField(
                    intervals,
                    { intervals = it },
                    modifier =
                        Modifier.fillMaxWidth()
                            .fieldError(parsed == null, R.string.schedule_format_invalid),
                    label = { Text(stringResource(R.string.variable_intervals)) },
                    supportingText = { Text(stringResource(R.string.interval_example)) },
                    isError = parsed == null,
                )
                if (parsed == null) FormFeedback(R.string.schedule_format_invalid)
                TrackerTextField(
                    reason,
                    { reason = it.take(1000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.adjustment_reason)) },
                )
                Button(
                    shape = androidx.compose.material3.MaterialTheme.shapes.small,
                    onClick = { confirm = "schedule" },
                    enabled = !busy && parsed != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.save_schedule))
                }
            }
        ExpandableBlock(
            R.string.new_phase,
            stringResource(R.string.support_phase_hint),
            Destination.SCHEDULE,
        ) {
            Text(stringResource(R.string.phase_instructions))
            TrackerTextField(
                phaseName,
                { phaseName = it.take(100) },
                modifier =
                    Modifier.fillMaxWidth()
                        .fieldError(phaseName.isBlank(), R.string.phase_name_required),
                label = { Text(stringResource(R.string.phase_name)) },
                isError = phaseName.isBlank(),
            )
            for (phaseKind in
                listOf(TreatmentPhaseKind.REFINEMENT, TreatmentPhaseKind.RETENTION)) FilterChip(
                selected = kind == phaseKind.name,
                onClick = { kind = phaseKind.name },
                label = {
                    Text(
                        stringResource(
                            if (phaseKind == TreatmentPhaseKind.REFINEMENT)
                                R.string.phase_refinement
                            else R.string.phase_retention
                        )
                    )
                },
            )
            TrackerTextField(
                count,
                { count = it },
                modifier =
                    Modifier.fillMaxWidth()
                        .fieldError(count.toIntOrNull() !in 1..1000, R.string.tray_count_invalid),
                label = { Text(stringResource(R.string.phase_count)) },
                isError = count.toIntOrNull() !in 1..1000,
            )
            TrackerTextField(
                days,
                { days = it },
                modifier =
                    Modifier.fillMaxWidth()
                        .fieldError(days.toIntOrNull() !in 1..365, R.string.tray_days_invalid),
                label = { Text(stringResource(R.string.phase_days)) },
                isError = days.toIntOrNull() !in 1..365,
            )
            Text(stringResource(R.string.phase_choose_state))
            for (state in listOf(true, false)) FilterChip(
                selected = phaseWearing == state,
                onClick = { phaseWearing = state },
                label = {
                    Text(stringResource(if (state) R.string.widget_in else R.string.widget_out))
                },
            )
            if (
                phaseName.isBlank() ||
                    count.toIntOrNull() !in 1..1000 ||
                    days.toIntOrNull() !in 1..365
            )
                FormFeedback(R.string.phase_form_invalid)
            Button(
                shape = androidx.compose.material3.MaterialTheme.shapes.small,
                onClick = { confirm = "phase" },
                enabled =
                    !busy &&
                        phaseWearing != null &&
                        phaseName.isNotBlank() &&
                        count.toIntOrNull() in 1..1000 &&
                        days.toIntOrNull() in 1..365,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.begin_phase))
            }
        }
        if (
            snapshot.trayHistory.isNotEmpty() ||
                (active != null && snapshot.plan?.completed == false)
        )
            ExpandableBlock(
                R.string.actual_tray_history,
                stringResource(R.string.support_history_hint),
                Destination.HISTORY,
            ) {
                Text(
                    stringResource(R.string.actual_tray_history),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                if (snapshot.trayHistory.isEmpty())
                    Text(stringResource(R.string.tray_history_empty))
                snapshot.trayHistory.asReversed().forEach { entry ->
                    val rawName = snapshot.phases.firstOrNull { it.id == entry.phaseId }?.name ?: ""
                    Text(
                        stringResource(
                            R.string.tray_history_row,
                            localizedPhaseName(rawName),
                            entry.trayNumber,
                            entry.startedOn,
                            entry.endedOn ?: stringResource(R.string.ongoing),
                            entry.prescribedDays,
                        )
                    )
                }
                if (active != null && snapshot.plan?.completed == false) {
                    HorizontalDivider()
                    BackfillPastTrayForm(
                        totalTrays = active.totalTrays,
                        defaultDays = snapshot.plan.daysPerTray ?: 7,
                        zoneId = snapshot.plan.zoneId,
                        busy = busy,
                    ) { draft ->
                        model.addHistoricalTrays(listOf(draft))
                    }
                }
            }
    }
    confirm?.let { action ->
        TrackerDialog(
            onDismissRequest = { confirm = null },
            title = {
                Text(
                    stringResource(
                        if (action == "phase") R.string.begin_phase else R.string.save_schedule
                    )
                )
            },
            text = {
                Text(
                    stringResource(
                        if (action == "phase") R.string.phase_confirm else R.string.schedule_confirm
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (action == "phase")
                            model.beginPhase(
                                TreatmentPhaseKind.valueOf(kind),
                                phaseName,
                                count.toInt(),
                                days.toInt(),
                                phaseWearing!!,
                            )
                        else if (active != null && parsed != null)
                            model.replaceSchedule(active.id, parsed, reason)
                        confirm = null
                    },
                    enabled = !busy,
                ) {
                    Text(stringResource(R.string.apply_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun BackfillPastTrayForm(
    totalTrays: Int,
    defaultDays: Int,
    zoneId: String,
    busy: Boolean,
    onSave: (HistoricalTrayDraft) -> Unit,
) {
    val today = java.time.LocalDate.now(java.time.ZoneId.of(zoneId))
    var trayNo by rememberSaveable { mutableStateOf("1") }
    var days by rememberSaveable { mutableStateOf(defaultDays.toString()) }
    var startDate by rememberSaveable {
        mutableStateOf(today.minusDays(defaultDays.toLong()).toString())
    }
    var endDate by rememberSaveable { mutableStateOf(today.toString()) }
    var invalid by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.backfill_history_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            stringResource(R.string.backfill_history_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        ) {
            Entry(
                value = trayNo,
                onChange = {
                    trayNo = it
                    invalid = false
                },
                label = R.string.backfill_tray_number,
                numeric = true,
                enabled = !busy,
                modifier = Modifier.weight(1f),
            )
            Entry(
                value = days,
                onChange = {
                    days = it
                    invalid = false
                },
                label = R.string.backfill_days,
                numeric = true,
                enabled = !busy,
                modifier = Modifier.weight(1f),
            )
        }
        DateField(
            value = startDate,
            onChange = {
                startDate = it
                invalid = false
            },
            label = R.string.backfill_start_date,
            latest = today,
            enabled = !busy,
        )
        DateField(
            value = endDate,
            onChange = {
                endDate = it
                invalid = false
            },
            label = R.string.backfill_end_date,
            latest = today,
            enabled = !busy,
        )
        if (invalid) ErrorText(R.string.backfill_invalid)
        Button(
            onClick = {
                val n = parseUserInteger(trayNo)
                val d = parseUserInteger(days)
                val ok =
                    n != null &&
                        n in 1..totalTrays &&
                        d != null &&
                        d in 1..365 &&
                        startDate <= endDate &&
                        endDate <= today.toString()
                invalid = !ok
                if (ok) onSave(HistoricalTrayDraft(n!!, startDate, endDate, d!!))
            },
            enabled = !busy,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.backfill_save))
        }
    }
}
