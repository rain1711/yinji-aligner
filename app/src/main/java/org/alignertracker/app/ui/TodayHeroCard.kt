package org.alignertracker.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import org.alignertracker.app.R
import org.alignertracker.app.domain.DaySummary
import org.alignertracker.app.domain.TrackerSnapshot
import org.alignertracker.app.domain.WearMath

/** Clean Apple-Health-style floating card used consistently across Yinji screens. */
@Composable
internal fun YinjiCard(
    modifier: Modifier = Modifier,
    containerColor: Color = YinjiTheme.colors.cardSurface,
    borderColor: Color = YinjiTheme.colors.cardBorder,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier =
            modifier.fillMaxWidth().let { m ->
                if (onClick != null) m.clip(shape).clickable(role = Role.Button, onClick = onClick)
                else m
            },
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Hero circular wear progress dial + dual-state sky-blue / warm-coral status indicator. */
@Composable
internal fun TodayHeroCard(
    snapshot: TrackerSnapshot,
    summary: DaySummary,
    now: Instant,
    zone: ZoneId,
    wearing: Boolean,
) {
    val plan = snapshot.plan ?: return
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    val completed = plan.completed
    val hasEvents = snapshot.events.isNotEmpty()
    val goalMillis = summary.goalMinutes?.times(60_000L)
    val goalReached = goalMillis != null && goalMillis > 0L && summary.wornMillis >= goalMillis
    val targetFraction =
        when {
            goalMillis != null && goalMillis > 0L ->
                (summary.wornMillis.toFloat() / goalMillis.toFloat()).coerceIn(0f, 1f)
            summary.trackedMillis > 0L ->
                (summary.wornMillis.toFloat() / (24f * 3_600_000f)).coerceIn(0f, 1f)
            else -> 0f
        }
    val animatedProgress by
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            label = "wearRingProgress",
        )
    val accentColor by
        animateColorAsState(
            targetValue =
                when {
                    completed || !hasEvents -> colors.primary
                    !wearing -> yinji.removed
                    goalReached -> yinji.goalMet
                    else -> yinji.wearing
                },
            animationSpec = tween(320),
            label = "heroAccent",
        )
    val pillBg by
        animateColorAsState(
            targetValue =
                when {
                    completed || !hasEvents -> yinji.wearingContainer
                    !wearing -> yinji.removedContainer
                    goalReached -> yinji.goalMetContainer
                    else -> yinji.wearingContainer
                },
            animationSpec = tween(320),
            label = "pillBg",
        )
    val pillText by
        animateColorAsState(
            targetValue =
                when {
                    completed || !hasEvents -> yinji.onWearingContainer
                    !wearing -> yinji.onRemovedContainer
                    goalReached -> yinji.onGoalMetContainer
                    else -> yinji.onWearingContainer
                },
            animationSpec = tween(320),
            label = "pillText",
        )
    val cardBorder by
        animateColorAsState(
            targetValue =
                if (!completed && hasEvents && !wearing) yinji.removedBorder else yinji.cardBorder,
            animationSpec = tween(320),
            label = "heroCardBorder",
        )

    YinjiCard(
        borderColor = cardBorder,
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (completed || !hasEvents) {
                Text(
                    stringResource(
                        if (completed) R.string.completed_title else R.string.status_unavailable
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                if (completed) {
                    Text(
                        stringResource(R.string.completed_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                val lastEvent = snapshot.events.last()
                val uncertain = snapshot.trackingGaps.any { it.endAt > lastEvent.at }
                val sessionText =
                    if (uncertain) stringResource(R.string.clock_duration_uncertain)
                    else durationLabel(now.toEpochMilli() - lastEvent.at)
                // State Pill
                Surface(
                    shape = CircleShape,
                    color = pillBg,
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(8.dp).clip(CircleShape).background(accentColor)
                        )
                        Text(
                            stringResource(
                                if (wearing) R.string.today_status_in_pill
                                else R.string.today_status_out_pill,
                                sessionText,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = pillText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // Large Circular Progress Dial
                val ringGradientStart =
                    when {
                        !wearing -> yinji.removedGradientStart
                        goalReached -> yinji.goalMet
                        else -> yinji.wearingGradientStart
                    }
                val ringGradientEnd =
                    when {
                        !wearing -> yinji.removedGradientEnd
                        goalReached -> yinji.wearingGradientEnd
                        else -> yinji.wearingGradientEnd
                    }
                val ringTrack = yinji.ringTrack
                val dialSummary =
                    stringResource(
                        R.string.today_wear_goal_description,
                        if (summary.trackedMillis > 0L) durationLabel(summary.wornMillis)
                        else stringResource(R.string.report_no_record),
                        summary.goalMinutes?.let { durationLabel(it * 60_000L) }
                            ?: stringResource(R.string.report_goal_unknown),
                    )
                Box(
                    modifier =
                        Modifier.size(236.dp).clearAndSetSemantics {
                            contentDescription = dialSummary
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 14.dp.toPx()
                        val pad = strokeWidth / 2f + 4.dp.toPx()
                        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                        val topLeft = Offset(pad, pad)
                        val startAngle = 145f
                        val fullSweep = 250f
                        // Background track arc
                        drawArc(
                            color = ringTrack,
                            startAngle = startAngle,
                            sweepAngle = fullSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                        // Active progress arc
                        val sweep =
                            (fullSweep * animatedProgress).coerceAtLeast(
                                if (summary.wornMillis > 0L) 4f else 0f
                            )
                        if (sweep > 0f) {
                            drawArc(
                                brush =
                                    Brush.linearGradient(
                                        colors = listOf(ringGradientStart, ringGradientEnd),
                                        start = Offset(0f, size.height),
                                        end = Offset(size.width, 0f),
                                    ),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                            // Luminous indicator dot at tip of arc
                            val rad = (startAngle + sweep) * PI / 180.0
                            val radius = arcSize.width / 2f
                            val cx = size.width / 2f + (radius * cos(rad)).toFloat()
                            val cy = size.height / 2f + (radius * sin(rad)).toFloat()
                            drawCircle(
                                color = Color.White,
                                radius = 4.dp.toPx(),
                                center = Offset(cx, cy),
                            )
                        }
                    }

                    // Strictly compact center stack well inside the inner circle (zero arc overlap)
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AlignerStatusIllustration(wearing = wearing, compact = true)
                        Text(
                            stringResource(R.string.today_ring_worn_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text =
                                if (summary.trackedMillis > 0L)
                                    compactTodayHours(summary.wornMillis / 60_000L)
                                else stringResource(R.string.today_value_unknown),
                            style =
                                MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        val ringChipText =
                            when {
                                goalMillis == null -> stringResource(R.string.today_ring_no_target)
                                goalReached -> stringResource(R.string.history_target_met_badge)
                                else ->
                                    stringResource(
                                        R.string.today_ring_percent,
                                        (targetFraction * 100f).roundToInt().coerceIn(0, 100),
                                    )
                            }
                        Surface(
                            shape = CircleShape,
                            color =
                                if (goalReached) yinji.goalMetContainer
                                else yinji.ringTrack.copy(alpha = 0.75f),
                        ) {
                            Text(
                                text = ringChipText,
                                style = MaterialTheme.typography.labelSmall,
                                color =
                                    if (goalReached) yinji.onGoalMetContainer
                                    else colors.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                // Full-width goal status pill cleanly positioned BELOW the ring (no overlap)
                val goalLineText =
                    when {
                        goalMillis == null -> stringResource(R.string.today_ring_no_target)
                        goalReached -> stringResource(R.string.today_ring_goal_reached)
                        else ->
                            stringResource(
                                R.string.today_ring_goal_line,
                                compactTodayHours(summary.goalMinutes.toLong()),
                                stringResource(
                                    R.string.today_ring_remaining_to_goal,
                                    compactTodayHours(
                                        ((goalMillis - summary.wornMillis).coerceAtLeast(0L) +
                                            59_999L) / 60_000L
                                    ),
                                ),
                            )
                    }
                Surface(
                    shape = CircleShape,
                    color = if (goalReached) yinji.goalMetContainer else colors.surface,
                ) {
                    Text(
                        text = goalLineText,
                        style = MaterialTheme.typography.labelMedium,
                        color =
                            if (goalReached) yinji.onGoalMetContainer else colors.onSurfaceVariant,
                        fontWeight = if (goalReached) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                // Since timestamp
                Text(
                    stringResource(R.string.state_since, readableTime(lastEvent.at, zone)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                // Gentle warm-coral reminder banner when aligners are currently OUT
                if (!wearing) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = yinji.removedContainer,
                        border = BorderStroke(1.dp, yinji.removedBorder),
                    ) {
                        Text(
                            text = stringResource(R.string.today_out_reminder_tip),
                            style = MaterialTheme.typography.bodySmall,
                            color = yinji.onRemovedContainer,
                            textAlign = TextAlign.Center,
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Dual side-by-side Apple-Health-style quick cards: Break budget left + Current tray countdown. */
@Composable
internal fun TodayQuickMetricsRow(
    snapshot: TrackerSnapshot,
    summary: DaySummary,
    now: Instant,
    zone: ZoneId,
    onDetails: () -> Unit,
) {
    val plan = snapshot.plan ?: return
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    val today = now.atZone(zone).toLocalDate()
    val goalMinutes = summary.goalMinutes ?: plan.dailyGoalMinutes
    val budgetMillis = goalMinutes?.let { ((24 * 60) - it).coerceAtLeast(0) * 60_000L }
    val remainingBudget = budgetMillis?.let { it - summary.removedMillis }
    val budgetOver = remainingBudget != null && remainingBudget < 0L
    val budgetLow = remainingBudget != null && remainingBudget in 0L..(20 * 60_000L)
    val budgetValue =
        when {
            remainingBudget == null -> stringResource(R.string.today_break_budget_none)
            budgetOver ->
                stringResource(
                    R.string.today_break_budget_exceeded,
                    compactTodayHours((-remainingBudget + 59_999L) / 60_000L),
                )
            else -> compactTodayHours(remainingBudget / 60_000L)
        }
    val budgetSub =
        goalMinutes?.let { stringResource(R.string.goal_value, compactTodayHours(it.toLong())) }
            ?: stringResource(R.string.today_tray_not_set)

    val due = WearMath.nextChangeDate(snapshot)
    val trayValue =
        if (plan.currentTray != null) trayLabel(plan)
        else stringResource(R.string.today_tray_not_set)
    val traySub =
        when {
            due == null -> stringResource(R.string.tray_unknown)
            else -> {
                val days = ChronoUnit.DAYS.between(today, due)
                when {
                    days > 0 -> stringResource(R.string.today_tray_change_in, days)
                    days == 0L -> stringResource(R.string.today_tray_change_today)
                    else -> stringResource(R.string.today_tray_change_overdue)
                }
            }
        }
    val trayDueHighlight = due != null && ChronoUnit.DAYS.between(today, due) <= 0L

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = maxWidth / LocalDensity.current.fontScale < 300.dp
        if (stack) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickMetricCard(
                    title = stringResource(R.string.today_break_budget_title),
                    value = budgetValue,
                    subtitle = budgetSub,
                    valueColor =
                        when {
                            budgetOver || budgetLow -> yinji.removed
                            remainingBudget == null -> colors.primary
                            else -> colors.onSurface
                        },
                    accentDot = if (budgetOver || budgetLow) yinji.removed else yinji.wearing,
                    onClick = if (remainingBudget == null) onDetails else null,
                )
                QuickMetricCard(
                    title = stringResource(R.string.today_tray_card_title),
                    value = trayValue,
                    subtitle = traySub,
                    valueColor = if (trayDueHighlight) yinji.removed else colors.onSurface,
                    accentDot = if (trayDueHighlight) yinji.removed else yinji.wearing,
                    onClick = onDetails,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QuickMetricCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.today_break_budget_title),
                    value = budgetValue,
                    subtitle = budgetSub,
                    valueColor =
                        when {
                            budgetOver || budgetLow -> yinji.removed
                            remainingBudget == null -> colors.primary
                            else -> colors.onSurface
                        },
                    accentDot = if (budgetOver || budgetLow) yinji.removed else yinji.wearing,
                    onClick = if (remainingBudget == null) onDetails else null,
                )
                QuickMetricCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.today_tray_card_title),
                    value = trayValue,
                    subtitle = traySub,
                    valueColor = if (trayDueHighlight) yinji.removed else colors.onSurface,
                    accentDot = if (trayDueHighlight) yinji.removed else yinji.wearing,
                    onClick = onDetails,
                )
            }
        }
    }
}

@Composable
private fun QuickMetricCard(
    title: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    accentDot: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    YinjiCard(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(15.dp),
        onClick = onClick,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(accentDot))
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun compactTodayHours(minutes: Long): String {
    val safe = minutes.coerceAtLeast(0L)
    val h = safe / 60L
    val m = safe % 60L
    return when {
        h == 0L ->
            androidx.compose.ui.res.pluralStringResource(R.plurals.duration_minutes, m.toInt(), m)
        m == 0L -> stringResource(R.string.today_hours, h)
        else -> stringResource(R.string.today_hours_minutes, h, m)
    }
}
