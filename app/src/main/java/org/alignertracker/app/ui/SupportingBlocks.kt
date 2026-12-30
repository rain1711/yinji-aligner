package org.alignertracker.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.alignertracker.app.R
import org.alignertracker.app.domain.TreatmentPlan

/** Apple-Health-style clean expandable card block. */
@Composable
internal fun ExpandableBlock(
    title: Int,
    summary: String,
    icon: Destination,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    val yinji = YinjiTheme.colors
    val state =
        stringResource(if (expanded) R.string.support_expanded else R.string.support_collapsed)
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = yinji.cardSurface,
        border = BorderStroke(1.dp, yinji.cardBorder),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth()
                    .clip(shape)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .semantics { stateDescription = state }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = yinji.wearingContainer,
                    contentColor = yinji.wearing,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { TrackerNavIcon(icon) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    if (expanded) "−" else "+",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            if (expanded)
                holder.SaveableStateProvider("content") {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content,
                    )
                }
        }
    }
}

@Composable
internal fun TreatmentPlanOverview(plan: TreatmentPlan?) {
    val yinji = YinjiTheme.colors
    YinjiCard(shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(20.dp)) {
        Text(
            stringResource(R.string.support_saved_plan),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            if (plan?.currentTray != null && plan.totalTrays != null)
                stringResource(R.string.support_tray_position, plan.currentTray, plan.totalTrays)
            else stringResource(R.string.not_known),
            style = MaterialTheme.typography.headlineMedium,
        )
        if (plan?.currentTray != null && plan.totalTrays != null) {
            val primary = yinji.wearing
            val track = yinji.ringTrack
            Canvas(Modifier.fillMaxWidth().height(20.dp)) {
                val count = plan.totalTrays.coerceAtMost(30)
                val current =
                    ((plan.currentTray - 1).toFloat() / plan.totalTrays * count)
                        .toInt()
                        .coerceIn(0, count - 1)
                val step = size.width / count
                repeat(count) { i ->
                    drawCircle(
                        color =
                            when {
                                i < current -> primary.copy(alpha = 0.45f)
                                i == current -> primary
                                else -> track
                            },
                        radius = if (i == current) 6.dp.toPx() else 3.dp.toPx(),
                        center = Offset(step * (i + .5f), size.height / 2),
                    )
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                plan?.dailyGoalMinutes?.let {
                    stringResource(R.string.support_daily_target, compactDuration(it * 60000L))
                } ?: stringResource(R.string.report_goal_unknown),
                style = MaterialTheme.typography.bodyMedium,
            )
            plan?.daysPerTray?.let {
                Text(
                    stringResource(R.string.support_tray_interval, it),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (plan?.completed == true) Text(stringResource(R.string.completed_title))
    }
}

@Composable
internal fun PhotoProgressEntry(count: Int, onClick: () -> Unit) {
    val yinji = YinjiTheme.colors
    YinjiCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp),
        onClick = onClick,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = yinji.wearingContainer,
                contentColor = yinji.wearing,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) { TrackerNavIcon(Destination.PHOTOS) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.support_photo_progress),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(
                        if (count == 0) R.string.support_photo_empty
                        else R.string.support_photo_saved,
                        count,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TrackerChevron(forward = true, description = "")
        }
    }
}
