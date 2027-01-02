package org.alignertracker.app.controls

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.alignertracker.app.MainActivity
import org.alignertracker.app.R
import org.alignertracker.app.TrackerApplication
import org.alignertracker.app.domain.TrackerSnapshot
import org.alignertracker.app.domain.WearCommand
import org.alignertracker.app.domain.WearMath

class TrackerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8000) { refresh(context) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun refresh(context: Context) {
            val localized = org.alignertracker.app.ui.DisplaySettings.wrapContext(context)
            val manager = AppWidgetManager.getInstance(context)
            val compactIds =
                manager.getAppWidgetIds(ComponentName(context, TrackerWidget::class.java))
            val cardIds =
                manager.getAppWidgetIds(ComponentName(context, TrackerCardWidget::class.java))
            if (compactIds.isEmpty() && cardIds.isEmpty()) return
            val snapshot =
                (context.applicationContext as TrackerApplication).container.repository.snapshot()
            val active = snapshot.plan != null && !snapshot.plan.completed
            val wearing = snapshot.events.lastOrNull()?.wearing == true
            val open =
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            for (id in compactIds) {
                val views = RemoteViews(context.packageName, R.layout.tracker_widget)
                views.setTextViewText(
                    R.id.widget_state,
                    localized.getString(
                        when {
                            snapshot.plan == null -> R.string.widget_setup
                            snapshot.plan.completed -> R.string.widget_completed
                            wearing -> R.string.widget_in
                            else -> R.string.widget_out
                        }
                    ),
                )
                views.setTextViewText(
                    R.id.widget_action,
                    localized.getString(
                        if (active) {
                            if (wearing) R.string.widget_take_out else R.string.widget_put_in
                        } else R.string.widget_open
                    ),
                )
                views.setInt(
                    R.id.widget_root,
                    "setBackgroundResource",
                    if (active && !wearing) R.drawable.widget_bg_out else R.drawable.widget_bg_in,
                )
                views.setTextColor(
                    R.id.widget_state,
                    if (active && !wearing) 0xFF9A3412.toInt() else 0xFF0C4A6E.toInt(),
                )
                views.setOnClickPendingIntent(R.id.widget_state, open)
                views.setOnClickPendingIntent(
                    R.id.widget_action,
                    if (active) TrackerControlReceiver.action(context, snapshot, !wearing) else open,
                )
                manager.updateAppWidget(id, views)
            }
            if (cardIds.isNotEmpty()) {
                TrackerCardWidget.updateIds(context, localized, manager, cardIds, snapshot, open)
            }
        }
    }
}

/** Medium 4x2 / resizable 2x2+ progress card widget with light & Obsidian dark theme support. */
class TrackerCardWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8000) { TrackerWidget.refresh(context) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        internal fun updateIds(
            context: Context,
            localized: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            snapshot: TrackerSnapshot,
            open: PendingIntent,
        ) {
            val plan = snapshot.plan
            val active = plan != null && !plan.completed
            val wearing = snapshot.events.lastOrNull()?.wearing == true
            val now = Instant.now()

            val pillText =
                localized.getString(
                    when {
                        plan == null -> R.string.widget_setup
                        plan.completed -> R.string.widget_completed
                        wearing -> R.string.widget_in
                        else -> R.string.widget_out
                    }
                )
            val actionText =
                localized.getString(
                    if (active) {
                        if (wearing) R.string.widget_take_out else R.string.widget_put_in
                    } else R.string.widget_open
                )

            var trayText = ""
            var wornText = localized.getString(R.string.widget_setup)
            var percentText = ""
            var subText = localized.getString(R.string.widget_card_tap_hint)
            var progress = 0
            var goalMet = false

            if (plan != null) {
                val zone = ZoneId.of(plan.zoneId)
                val today = now.atZone(zone).toLocalDate()
                val summary = WearMath.summarize(snapshot, today, now)
                val wornMinutes = max(0L, summary.wornMillis) / 60_000L
                wornText =
                    localized.getString(
                        R.string.widget_card_worn_prefix,
                        formatCompact(localized, wornMinutes),
                    )
                val target = summary.goalMinutes?.takeIf { it > 0 }
                if (target != null) {
                    progress = ((wornMinutes * 100L) / target).toInt().coerceIn(0, 100)
                    goalMet = wornMinutes >= target
                    percentText =
                        if (goalMet) localized.getString(R.string.history_target_met_badge)
                        else localized.getString(R.string.today_ring_percent, progress)
                    val budgetLeftMillis =
                        max(0L, (1440 - target) * 60_000L) - summary.removedMillis
                    subText =
                        if (budgetLeftMillis >= 0L) {
                            localized.getString(
                                R.string.widget_card_budget_left,
                                formatCompact(localized, budgetLeftMillis / 60_000L),
                            )
                        } else {
                            localized.getString(
                                R.string.today_break_budget_exceeded,
                                formatCompact(localized, (-budgetLeftMillis + 59_999L) / 60_000L),
                            )
                        }
                } else {
                    progress = ((wornMinutes * 100L) / 1440L).toInt().coerceIn(0, 100)
                    percentText = ""
                    subText = localized.getString(R.string.today_ring_no_target)
                }

                val due = WearMath.nextChangeDate(snapshot)
                val trayPart =
                    when {
                        plan.currentTray != null && plan.totalTrays != null ->
                            localized.getString(
                                R.string.tray_fraction,
                                plan.currentTray,
                                plan.totalTrays,
                            )
                        plan.currentTray != null ->
                            localized.getString(R.string.tray_number_only, plan.currentTray)
                        else -> ""
                    }
                val duePart =
                    if (due != null) {
                        val days = ChronoUnit.DAYS.between(today, due)
                        when {
                            days > 0 -> localized.getString(R.string.today_tray_change_in, days)
                            days == 0L -> localized.getString(R.string.today_tray_change_today)
                            else -> localized.getString(R.string.today_tray_change_overdue)
                        }
                    } else ""
                trayText = listOf(trayPart, duePart).filter { it.isNotBlank() }.joinToString(" · ")
            }

            val isOut = active && !wearing
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.tracker_card_widget)
                views.setInt(
                    R.id.widget_card_root,
                    "setBackgroundResource",
                    if (isOut) R.drawable.widget_card_bg_out else R.drawable.widget_card_bg_in,
                )
                views.setInt(
                    R.id.widget_card_pill,
                    "setBackgroundResource",
                    if (isOut) R.drawable.widget_pill_out else R.drawable.widget_pill_in,
                )
                views.setTextColor(
                    R.id.widget_card_pill,
                    ContextCompat.getColor(
                        context,
                        if (isOut) R.color.widget_pill_out_text else R.color.widget_pill_in_text,
                    ),
                )
                views.setTextViewText(R.id.widget_card_pill, pillText)
                views.setTextViewText(R.id.widget_card_tray, trayText)
                views.setTextViewText(R.id.widget_card_worn, wornText)
                views.setTextViewText(R.id.widget_card_percent, percentText)
                views.setTextViewText(R.id.widget_card_sub, subText)
                views.setTextViewText(R.id.widget_card_action, actionText)
                views.setInt(
                    R.id.widget_card_action,
                    "setBackgroundResource",
                    if (active && wearing) R.drawable.widget_btn_out else R.drawable.widget_btn_in,
                )

                val showOut = isOut
                val showMet = !isOut && goalMet
                val showIn = !showOut && !showMet
                views.setViewVisibility(
                    R.id.widget_card_progress_in,
                    if (showIn) View.VISIBLE else View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_card_progress_out,
                    if (showOut) View.VISIBLE else View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_card_progress_met,
                    if (showMet) View.VISIBLE else View.GONE,
                )
                views.setProgressBar(R.id.widget_card_progress_in, 100, progress, false)
                views.setProgressBar(R.id.widget_card_progress_out, 100, progress, false)
                views.setProgressBar(R.id.widget_card_progress_met, 100, progress, false)

                views.setOnClickPendingIntent(R.id.widget_card_root, open)
                views.setOnClickPendingIntent(
                    R.id.widget_card_action,
                    if (active) TrackerControlReceiver.action(context, snapshot, !wearing) else open,
                )
                manager.updateAppWidget(id, views)
            }
        }

        private fun formatCompact(localized: Context, minutes: Long): String {
            val safe = max(0L, minutes)
            val h = safe / 60L
            val m = safe % 60L
            return when {
                h == 0L ->
                    localized.resources.getQuantityString(R.plurals.duration_minutes, m.toInt(), m)
                m == 0L -> localized.getString(R.string.today_hours, h)
                else -> localized.getString(R.string.today_hours_minutes, h, m)
            }
        }
    }
}

/** Explicit immutable commands carry the rendered revision, never an unqualified toggle. */
class TrackerControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != controlAction(context)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8000) {
                    val container = (context.applicationContext as TrackerApplication).container
                    container.clockGuard.observe()
                    container.repository.applyWearCommand(
                        WearCommand(
                            idempotencyId = intent.getStringExtra("command") ?: return@withTimeout,
                            expectedGeneration =
                                intent.getStringExtra("generation") ?: return@withTimeout,
                            expectedRevision = intent.getLongExtra("revision", -1),
                            wearing = intent.getBooleanExtra("wearing", false),
                            requestedAt = intent.getLongExtra("requested", 0),
                            source = org.alignertracker.app.domain.CommandSource.PHONE,
                        )
                    )
                    container.reminderScheduler.reconcile()
                    TrackerWidget.refresh(context)
                }
            } catch (_: Exception) {
                org.alignertracker.app.reminders.ReminderScheduler.enqueueRecovery(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private fun controlAction(context: Context) = "${context.packageName}.CONTROL"

        fun action(context: Context, snapshot: TrackerSnapshot, wearing: Boolean): PendingIntent {
            val identity =
                "${snapshot.stateVersion.generation}:${snapshot.stateVersion.revision}:$wearing"
            val command = UUID.nameUUIDFromBytes(identity.toByteArray()).toString()
            return PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, TrackerControlReceiver::class.java)
                    .setAction(controlAction(context))
                    .setData(Uri.parse("aligner-control:$command"))
                    .putExtra("command", command)
                    .putExtra("generation", snapshot.stateVersion.generation)
                    .putExtra("revision", snapshot.stateVersion.revision)
                    .putExtra("wearing", wearing)
                    .putExtra("requested", System.currentTimeMillis()),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
