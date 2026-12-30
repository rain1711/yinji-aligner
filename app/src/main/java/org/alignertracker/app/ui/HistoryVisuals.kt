package org.alignertracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import org.alignertracker.app.R
import org.alignertracker.app.domain.WearEvent

/** Dual-color code-drawn legend matching the sky-blue IN & warm-coral OUT day timeline. */
@Composable
internal fun HistoryBarLegend() {
    val colors = MaterialTheme.colorScheme
    val yinji = YinjiTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
                R.string.history_legend_in,
                R.string.history_legend_out,
                R.string.history_legend_unknown,
                R.string.history_legend_future,
            )
            .forEachIndexed { index, label ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Canvas(Modifier.size(18.dp, 12.dp)) {
                        val r = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        when (index) {
                            0 -> drawRoundRect(yinji.wearing, cornerRadius = r)
                            1 -> {
                                val stroke = 1.5.dp.toPx()
                                drawRoundRect(yinji.removedContainer, cornerRadius = r)
                                drawRoundRect(
                                    yinji.removed,
                                    topLeft = Offset(stroke / 2, stroke / 2),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    cornerRadius = r,
                                    style = Stroke(stroke),
                                )
                            }
                            2 -> {
                                val stroke = 1.dp.toPx()
                                drawRoundRect(yinji.cardSurface, cornerRadius = r)
                                for (x in listOf(4.5f, 9f, 13.5f)) drawCircle(
                                    colors.outline,
                                    1.1.dp.toPx(),
                                    Offset(x.dp.toPx(), size.height / 2),
                                )
                                drawRoundRect(
                                    colors.outlineVariant,
                                    topLeft = Offset(stroke / 2, stroke / 2),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    cornerRadius = r,
                                    style = Stroke(stroke),
                                )
                            }
                            else -> {
                                drawLine(
                                    colors.outline,
                                    Offset(0f, size.height / 2),
                                    Offset(size.width, size.height / 2),
                                    1.5.dp.toPx(),
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
    }
    Text(
        stringResource(R.string.history_bar_note),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
    )
}

/** Recorded switch timeline item with dual-state colors and optional segment duration pill. */
@Composable
internal fun HistoryEventRow(
    event: WearEvent,
    zone: ZoneId,
    first: Boolean,
    last: Boolean,
    initial: Boolean,
    completed: Boolean,
    busy: Boolean,
    onEdit: () -> Unit,
    segmentDurationMillis: Long? = null,
    isOngoing: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val yinji = YinjiTheme.colors
    val accent = if (event.wearing) yinji.wearing else yinji.removed
    val pillBg = if (event.wearing) yinji.wearingContainer else yinji.removedContainer
    val pillFg = if (event.wearing) yinji.onWearingContainer else yinji.onRemovedContainer
    val state = stringResource(if (event.wearing) R.string.state_in else R.string.state_out)
    val editLabel =
        stringResource(R.string.edit_transition_accessibility, state, readableTime(event.at, zone))
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.width(22.dp).fillMaxHeight()) {
            val x = size.width / 2
            val y = 24.dp.toPx()
            if (!first) drawLine(colors.outlineVariant, Offset(x, 0f), Offset(x, y), 1.5.dp.toPx())
            if (!last)
                drawLine(colors.outlineVariant, Offset(x, y), Offset(x, size.height), 1.5.dp.toPx())
            drawCircle(yinji.cardSurface, 8.dp.toPx(), Offset(x, y))
            if (event.wearing) {
                drawCircle(accent, 6.dp.toPx(), Offset(x, y))
            } else {
                drawCircle(yinji.removedContainer, 6.dp.toPx(), Offset(x, y))
                drawCircle(accent, 6.dp.toPx(), Offset(x, y), style = Stroke(2.2.dp.toPx()))
            }
        }
        Column(
            Modifier.weight(1f).padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(state, style = MaterialTheme.typography.titleMedium, color = accent)
                if (segmentDurationMillis != null && segmentDurationMillis >= 0L) {
                    Surface(shape = RoundedCornerShape(8.dp), color = pillBg) {
                        Text(
                            text =
                                stringResource(
                                    if (isOngoing) R.string.history_event_ongoing
                                    else R.string.history_event_duration,
                                    compactTodayHours(segmentDurationMillis / 60_000L),
                                ),
                            style = MaterialTheme.typography.labelSmall,
                            color = pillFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                readableTime(event.at, zone, includeDate = false),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            if (initial)
                Text(
                    stringResource(R.string.initial_event),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
        }
        if (!initial && !completed)
            IconButton(
                onClick = onEdit,
                enabled = !busy,
                modifier =
                    Modifier.padding(top = 4.dp).heightIn(min = 48.dp).recordAction(editLabel),
            ) {
                TrackerUtilityIcon(UtilityIcon.EDIT)
            }
    }
}
