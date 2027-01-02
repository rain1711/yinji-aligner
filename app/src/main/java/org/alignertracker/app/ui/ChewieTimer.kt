package org.alignertracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.alignertracker.app.R

@Composable
internal fun TodayChewieCard(
    todaySeconds: Int,
    wearing: Boolean,
    busy: Boolean,
    onStartTimer: () -> Unit,
) {
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    val mins = todaySeconds / 60
    val secs = todaySeconds % 60
    val summaryText =
        when {
            todaySeconds <= 0 -> stringResource(R.string.chewie_today_none)
            mins == 0 -> stringResource(R.string.chewie_today_seconds, secs)
            secs == 0 -> stringResource(R.string.chewie_today_minutes, mins)
            else -> stringResource(R.string.chewie_today_minutes_seconds, mins, secs)
        }

    YinjiCard(shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.chewie_card_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (todaySeconds > 0) {
                        Surface(shape = CircleShape, color = yinji.goalMetContainer) {
                            Text(
                                summaryText,
                                style = MaterialTheme.typography.labelSmall,
                                color = yinji.onGoalMetContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text =
                        if (todaySeconds <= 0) {
                            stringResource(
                                if (wearing) R.string.chewie_card_hint_wearing
                                else R.string.chewie_card_hint_removed
                            )
                        } else {
                            stringResource(R.string.chewie_card_logged_hint, summaryText)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Button(
                onClick = onStartTimer,
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = yinji.wearing,
                        contentColor = Color.White,
                    ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    stringResource(R.string.chewie_start_action),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/**
 * Pure foreground countdown timer for orthodontic chewies (zero background service). Automatically
 * stops ticking if dismissed or backgrounded.
 */
@Composable
internal fun ChewieTimerDialog(onSaveSession: (Int) -> Unit, onDismiss: () -> Unit) {
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var presetMinutes by rememberSaveable { mutableIntStateOf(10) }
    var elapsedSeconds by rememberSaveable { mutableIntStateOf(0) }
    var running by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }

    val targetSeconds = presetMinutes * 60
    val remainingSeconds = (targetSeconds - elapsedSeconds).coerceAtLeast(0)

    LaunchedEffect(running, presetMinutes) {
        if (!running) return@LaunchedEffect
        while (running && elapsedSeconds < targetSeconds) {
            delay(1_000L)
            elapsedSeconds += 1
            if (elapsedSeconds >= targetSeconds) {
                running = false
                finished = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    val mm = remainingSeconds / 60
    val ss = remainingSeconds % 60
    val progress =
        if (targetSeconds > 0) (elapsedSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
        else 0f

    TrackerDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chewie_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(5, 10, 15).forEach { mins ->
                        val selected = presetMinutes == mins
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (!running) {
                                    presetMinutes = mins
                                    elapsedSeconds = 0
                                    finished = false
                                }
                            },
                            enabled = !running,
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = yinji.wearingContainer,
                                    selectedLabelColor = yinji.onWearingContainer,
                                ),
                            label = { Text(stringResource(R.string.reminder_chip_minutes, mins)) },
                        )
                    }
                }

                Box(modifier = Modifier.size(168.dp), contentAlignment = Alignment.Center) {
                    val trackColor = yinji.ringTrack
                    val activeColor = if (finished) yinji.goalMet else yinji.wearing
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 11.dp.toPx()
                        val pad = stroke / 2f + 4.dp.toPx()
                        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                        if (progress > 0f) {
                            drawArc(
                                color = activeColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "%02d:%02d".format(mm, ss),
                            style =
                                MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            color = colors.onSurface,
                        )
                        Text(
                            text =
                                stringResource(
                                    when {
                                        finished -> R.string.chewie_status_done
                                        running -> R.string.chewie_status_running
                                        elapsedSeconds > 0 -> R.string.chewie_status_paused
                                        else -> R.string.chewie_status_ready
                                    }
                                ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (finished) yinji.goalMet else colors.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!finished) {
                        Button(
                            onClick = { running = !running },
                            shape = RoundedCornerShape(14.dp),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = if (running) yinji.removed else yinji.wearing,
                                    contentColor = Color.White,
                                ),
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                        ) {
                            Text(
                                stringResource(
                                    if (running) R.string.chewie_pause else R.string.chewie_start
                                )
                            )
                        }
                    }
                    if (elapsedSeconds > 0) {
                        OutlinedButton(
                            onClick = {
                                running = false
                                elapsedSeconds = 0
                                finished = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                        ) {
                            Text(stringResource(R.string.chewie_reset))
                        }
                    }
                }

                Text(
                    stringResource(R.string.chewie_dialog_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = elapsedSeconds >= 10,
                onClick = {
                    running = false
                    onSaveSession(elapsedSeconds)
                },
            ) {
                Text(stringResource(R.string.chewie_finish_and_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    running = false
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.close))
            }
        },
    )
}
