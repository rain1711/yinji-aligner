package org.alignertracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import org.alignertracker.app.R
import org.alignertracker.app.domain.TreatmentPlan

/** Calendar-time position in the current tray; never a wear score or automatic advancement. */
@Composable
internal fun ScheduleNextChange(
    plan: TreatmentPlan,
    due: LocalDate,
    now: Instant,
    lastTray: Boolean,
) {
    val today = now.atZone(ZoneId.of(plan.zoneId)).toLocalDate()
    val days = ChronoUnit.DAYS.between(today, due)
    val dueUrgent = days <= 0L
    val remaining =
        when {
            days > 0 -> pluralStringResource(R.plurals.schedule_days_until, days.toInt(), days)
            days == 0L -> stringResource(R.string.schedule_planned_today)
            else -> stringResource(R.string.schedule_date_passed)
        }
    val colors = MaterialTheme.colorScheme
    val yinji = YinjiTheme.colors
    val accent = if (dueUrgent) yinji.removed else yinji.wearing
    val badgeBg = if (dueUrgent) yinji.removedContainer else yinji.wearingContainer
    val badgeFg = if (dueUrgent) yinji.onRemovedContainer else yinji.onWearingContainer

    YinjiCard(
        shape = RoundedCornerShape(24.dp),
        borderColor = if (dueUrgent) yinji.removedBorder else yinji.cardBorder,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(shape = CircleShape, color = badgeBg) {
                Text(
                    stringResource(
                        if (lastTray) R.string.schedule_planned_finish
                        else R.string.schedule_next_change
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
            Text(
                remaining,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                textAlign = TextAlign.Center,
            )
            Text(
                readableDate(due),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            if (!lastTray && plan.currentTray != null)
                Text(
                    stringResource(R.string.schedule_next_tray, plan.currentTray + 1),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = colors.outlineVariant,
            )

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    trayLabel(plan),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                if (plan.currentTray != null && plan.totalTrays != null && plan.totalTrays > 0) {
                    val overallPct =
                        ((plan.currentTray.toFloat() / plan.totalTrays.toFloat()) * 100f)
                            .roundToInt()
                            .coerceIn(0, 100)
                    Text(
                        stringResource(R.string.schedule_overall_progress, overallPct),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            plan.currentTrayStartedOn?.let { value ->
                val start = LocalDate.parse(value)
                val interval = ChronoUnit.DAYS.between(start, due).coerceAtLeast(1)
                val elapsed = ChronoUnit.DAYS.between(start, today).coerceAtLeast(0)
                val fraction = (elapsed.toFloat() / interval.toFloat()).coerceIn(0f, 1f)
                val description = stringResource(R.string.schedule_elapsed, elapsed, interval)
                Canvas(Modifier.fillMaxWidth().height(12.dp).clearAndSetSemantics {}) {
                    val radius = CornerRadius(size.height / 2, size.height / 2)
                    drawRoundRect(color = yinji.ringTrack, cornerRadius = radius)
                    val fillW =
                        (size.width * fraction).coerceAtLeast(if (elapsed > 0) size.height else 0f)
                    if (fillW > 0f) {
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset.Zero,
                            size = Size(fillW.coerceAtMost(size.width), size.height),
                            cornerRadius = radius,
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.current_started, readableDate(start)),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
