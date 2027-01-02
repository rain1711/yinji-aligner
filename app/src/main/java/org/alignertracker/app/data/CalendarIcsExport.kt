package org.alignertracker.app.data

import android.content.Intent
import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import org.alignertracker.app.domain.TrackerSnapshot
import org.alignertracker.app.domain.TreatmentPhaseKind
import org.alignertracker.app.domain.WearMath
import org.alignertracker.app.reminders.ReminderPreferences

/**
 * Pure offline RFC 5545 (.ics) calendar exporter and permission-free Android system calendar intent
 * helper for scheduled aligner tray changes and orthodontic appointments.
 */
object CalendarIcsExport {
    private val utcStampFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

    fun export(
        snapshot: TrackerSnapshot,
        preferences: ReminderPreferences,
        zh: Boolean,
        now: Instant = Instant.now(),
    ): String {
        val plan = snapshot.plan
        val stamp = utcStampFormatter.format(now.atZone(ZoneOffset.UTC))
        val events = mutableListOf<String>()

        if (plan != null && !plan.completed) {
            val zone = ZoneId.of(plan.zoneId)
            val time =
                LocalTime.of(
                    preferences.trayReminderHour.coerceIn(0, 23),
                    preferences.trayReminderMinute.coerceIn(0, 59),
                )
            val isRetention =
                snapshot.phases.firstOrNull { it.active }?.kind == TreatmentPhaseKind.RETENTION
            val nextDue = if (isRetention) null else WearMath.nextChangeDate(snapshot)
            if (nextDue != null && plan.currentTray != null && plan.totalTrays != null) {
                val upcoming = mutableListOf<Pair<Int, LocalDate>>()
                if (plan.currentTray < plan.totalTrays) {
                    upcoming += (plan.currentTray + 1) to nextDue
                    val further =
                        WearMath.futureTrayStarts(snapshot, limit = 100).filter { (tray, _) ->
                            tray > plan.currentTray + 1
                        }
                    upcoming += further
                } else {
                    upcoming += plan.totalTrays to nextDue
                }
                upcoming.forEach { (trayNum, date) ->
                    val isFinalFinish =
                        plan.currentTray == plan.totalTrays && trayNum == plan.totalTrays
                    val startInstant = date.atTime(time).atZone(zone).toInstant()
                    val endInstant = startInstant.plusSeconds(30 * 60L)
                    val summary =
                        if (isFinalFinish) {
                            if (zh) "隐迹：预计完成第 $trayNum 副牙套"
                            else "Yinji: Planned finish for Tray $trayNum"
                        } else {
                            if (zh) "隐迹：更换第 $trayNum/${plan.totalTrays} 副牙套"
                            else "Yinji: Switch to Tray $trayNum/${plan.totalTrays}"
                        }
                    val description =
                        if (zh) "由隐迹离线导出的换套计划提醒（请以正畸医生医嘱为准）。"
                        else
                            "Exported offline from Yinji aligner tracker (follow your orthodontist's guidance)."
                    events +=
                        buildEvent(
                            uid = "yinji-tray-${plan.trackingStartedAt}-$trayNum-$date@yinji.local",
                            stampUtc = stamp,
                            startUtc =
                                utcStampFormatter.format(startInstant.atZone(ZoneOffset.UTC)),
                            endUtc = utcStampFormatter.format(endInstant.atZone(ZoneOffset.UTC)),
                            summary = summary,
                            description = description,
                            alarmMinutesBefore = 0,
                        )
                }
            }
        }

        snapshot.appointments
            .filter { !it.completed }
            .sortedBy { it.startsAt }
            .forEach { appt ->
                val startInstant = Instant.ofEpochMilli(appt.startsAt)
                val endInstant =
                    startInstant.plusSeconds(appt.durationMinutes.coerceAtLeast(5) * 60L)
                val summary = if (zh) "隐迹复诊：${appt.title}" else "Yinji Appointment: ${appt.title}"
                val desc =
                    appt.note.ifBlank {
                        if (zh) "隐迹本地导出的正畸复诊日程。" else "Orthodontic appointment exported from Yinji."
                    }
                events +=
                    buildEvent(
                        uid = "yinji-appt-${appt.id}-${appt.startsAt}@yinji.local",
                        stampUtc = stamp,
                        startUtc = utcStampFormatter.format(startInstant.atZone(ZoneOffset.UTC)),
                        endUtc = utcStampFormatter.format(endInstant.atZone(ZoneOffset.UTC)),
                        summary = summary,
                        description = desc,
                        alarmMinutesBefore = appt.reminderMinutesBefore,
                    )
            }

        require(events.isNotEmpty()) {
            if (zh) "当前暂无可导出的未来换套日或未完成复诊日程。"
            else "No upcoming tray changes or incomplete appointments to export."
        }

        return buildString {
            append("BEGIN:VCALENDAR\r\n")
            append("VERSION:2.0\r\n")
            append("PRODID:-//Yinji//Aligner Tracker//CN\r\n")
            append("CALSCALE:GREGORIAN\r\n")
            append("METHOD:PUBLISH\r\n")
            events.forEach { append(it) }
            append("END:VCALENDAR\r\n")
        }
    }

    fun nextChangeCalendarIntent(
        snapshot: TrackerSnapshot,
        preferences: ReminderPreferences,
        title: String,
        description: String,
    ): Intent? {
        val plan = snapshot.plan ?: return null
        if (plan.completed) return null
        val due = WearMath.nextChangeDate(snapshot) ?: return null
        val zone = ZoneId.of(plan.zoneId)
        val time =
            LocalTime.of(
                preferences.trayReminderHour.coerceIn(0, 23),
                preferences.trayReminderMinute.coerceIn(0, 59),
            )
        val startMillis = due.atTime(time).atZone(zone).toInstant().toEpochMilli()
        val endMillis = startMillis + 30 * 60_000L
        return Intent(Intent.ACTION_INSERT)
            .setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
            .putExtra(CalendarContract.Events.TITLE, title)
            .putExtra(CalendarContract.Events.DESCRIPTION, description)
    }

    private fun buildEvent(
        uid: String,
        stampUtc: String,
        startUtc: String,
        endUtc: String,
        summary: String,
        description: String,
        alarmMinutesBefore: Int?,
    ): String = buildString {
        append("BEGIN:VEVENT\r\n")
        append("UID:").append(uid).append("\r\n")
        append("DTSTAMP:").append(stampUtc).append("\r\n")
        append("DTSTART:").append(startUtc).append("\r\n")
        append("DTEND:").append(endUtc).append("\r\n")
        append("SUMMARY:").append(escapeText(summary)).append("\r\n")
        append("DESCRIPTION:").append(escapeText(description)).append("\r\n")
        if (alarmMinutesBefore != null && alarmMinutesBefore >= 0) {
            append("BEGIN:VALARM\r\n")
            append("ACTION:DISPLAY\r\n")
            append("DESCRIPTION:").append(escapeText(summary)).append("\r\n")
            append("TRIGGER:-PT").append(alarmMinutesBefore).append("M\r\n")
            append("END:VALARM\r\n")
        }
        append("END:VEVENT\r\n")
    }

    private fun escapeText(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
}
