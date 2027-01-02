package org.alignertracker.app.reminders

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import org.alignertracker.app.MainActivity
import org.alignertracker.app.R
import org.alignertracker.app.controls.TrackerControlReceiver
import org.alignertracker.app.domain.TrackerSnapshot
import org.alignertracker.app.domain.WearMath
import org.alignertracker.app.ui.DisplaySettings

/**
 * Builds Android 16 Live Updates (Promoted Ongoing Notifications) for status bar chips and OEM
 * capsules such as Honor MagicOS 10 Magic Capsule, with graceful ongoing-chronometer fallback on
 * Android 8–15. Uses the OS native chronometer with zero background ticking service.
 */
object LiveStatusNotification {
    const val NOTIFICATION_ID = 1004

    private const val COLOR_WEARING = 0xFF0284C7.toInt()
    private const val COLOR_GOAL_MET = 0xFF0D9488.toInt()
    private const val COLOR_REMOVED = 0xFFEA580C.toInt()

    fun shouldShow(snapshot: TrackerSnapshot, preferences: ReminderPreferences): Boolean {
        val plan = snapshot.plan ?: return false
        if (plan.completed) return false
        val last = snapshot.events.lastOrNull() ?: return false
        return when (preferences.liveStatusMode) {
            LiveStatusMode.OFF -> false
            LiveStatusMode.OUT_ONLY -> !last.wearing
            LiveStatusMode.ALWAYS -> true
        }
    }

    fun canPostPromoted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 36) {
            runCatching {
                    context
                        .getSystemService(NotificationManager::class.java)
                        .canPostPromotedNotifications()
                }
                .getOrDefault(false)
        } else {
            false
        }

    fun promotionSettingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= 36) {
            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }

    fun build(
        context: Context,
        snapshot: TrackerSnapshot,
        preferences: ReminderPreferences,
        now: Instant = Instant.now(),
    ): Notification? {
        if (!shouldShow(snapshot, preferences)) return null
        val plan = snapshot.plan ?: return null
        val last = snapshot.events.lastOrNull() ?: return null
        val wearing = last.wearing
        val localized = DisplaySettings.wrapContext(context)
        val zone = ZoneId.of(plan.zoneId)
        val today = now.atZone(zone).toLocalDate()
        val summary = WearMath.summarize(snapshot, today, now)
        val targetMinutes = summary.goalMinutes?.takeIf { it > 0 }
        val wornMinutes = max(0L, summary.wornMillis) / 60_000L
        val goalMet = targetMinutes != null && wornMinutes >= targetMinutes
        val nowMillis = now.toEpochMilli()

        val breakDueAt =
            if (!wearing && preferences.enabled) {
                last.at + preferences.breakMinutes * 60_000L
            } else {
                null
            }
        val countingDownBreak = breakDueAt != null && breakDueAt > nowMillis

        val title =
            if (wearing) {
                if (plan.hasSchedule) {
                    localized.getString(
                        R.string.live_capsule_title_in_tray,
                        plan.currentTray!!,
                        plan.totalTrays!!,
                    )
                } else {
                    localized.getString(R.string.live_capsule_title_in)
                }
            } else {
                when {
                    countingDownBreak -> {
                        val dueClock =
                            Instant.ofEpochMilli(breakDueAt!!)
                                .atZone(zone)
                                .format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
                        localized.getString(R.string.live_capsule_title_out_due, dueClock)
                    }
                    breakDueAt != null -> localized.getString(R.string.live_capsule_title_out_over)
                    else -> localized.getString(R.string.live_capsule_title_out)
                }
            }

        val wornText = formatDuration(localized, summary.wornMillis)
        val body =
            if (wearing) {
                if (targetMinutes != null) {
                    val targetMillis = targetMinutes * 60_000L
                    if (goalMet) {
                        localized.getString(R.string.live_capsule_body_in_goal_met, wornText)
                    } else {
                        val remaining = max(0L, targetMillis - summary.wornMillis)
                        localized.getString(
                            R.string.live_capsule_body_in_progress,
                            wornText,
                            formatDuration(localized, targetMillis),
                            formatDuration(localized, remaining),
                        )
                    }
                } else {
                    localized.getString(R.string.live_capsule_body_in_no_goal, wornText)
                }
            } else {
                if (targetMinutes != null) {
                    val maxBreakMillis = max(0L, (1440 - targetMinutes) * 60_000L)
                    val remainingBreak = maxBreakMillis - summary.removedMillis
                    if (remainingBreak >= 0L) {
                        localized.getString(
                            R.string.live_capsule_body_out_budget,
                            formatDuration(localized, remainingBreak),
                            wornText,
                        )
                    } else {
                        localized.getString(
                            R.string.live_capsule_body_out_exceeded,
                            formatDuration(localized, -remainingBreak),
                            wornText,
                        )
                    }
                } else {
                    localized.getString(R.string.live_capsule_body_out_no_goal, wornText)
                }
            }

        val accentColor =
            when {
                !wearing -> COLOR_REMOVED
                goalMet -> COLOR_GOAL_MET
                else -> COLOR_WEARING
            }

        val openIntent =
            PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val builder =
            NotificationCompat.Builder(context, ReminderScheduler.LIVE_STATUS_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(accentColor)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(openIntent)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setWhen(if (countingDownBreak) breakDueAt!! else last.at)
                .setChronometerCountDown(countingDownBreak)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setRequestPromotedOngoing(true)
                .addAction(
                    0,
                    localized.getString(
                        if (wearing) R.string.widget_take_out else R.string.widget_put_in
                    ),
                    TrackerControlReceiver.action(context, snapshot, !wearing),
                )

        if (targetMinutes != null) {
            val percent = ((wornMinutes * 100L) / targetMinutes).toInt().coerceIn(0, 100)
            val progressStyle =
                NotificationCompat.ProgressStyle()
                    .setStyledByProgress(true)
                    .addProgressSegment(
                        NotificationCompat.ProgressStyle.Segment(100).setColor(accentColor)
                    )
                    .setProgress(percent)
            builder.setStyle(progressStyle)
            if (Build.VERSION.SDK_INT < 36) {
                builder.setProgress(100, percent, false)
            }
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
        }

        return builder.build()
    }

    private fun formatDuration(localized: Context, millis: Long): String {
        val totalMinutes = max(0L, millis) / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (hours == 0L) {
            localized.resources.getQuantityString(
                R.plurals.duration_minutes,
                minutes.toInt(),
                minutes,
            )
        } else {
            localized.getString(
                R.string.duration_hours_minutes,
                localized.resources.getQuantityString(
                    R.plurals.duration_hours,
                    hours.toInt(),
                    hours,
                ),
                localized.resources.getQuantityString(
                    R.plurals.duration_minutes,
                    minutes.toInt(),
                    minutes,
                ),
            )
        }
    }
}
