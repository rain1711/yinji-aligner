package org.alignertracker.app.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import org.alignertracker.app.domain.*

data class CoarseDayWear(val date: LocalDate, val wornMinutes: Int)

sealed class ParsedCsvMigration {
    data class PastTrays(val trays: List<HistoricalTrayDraft>) : ParsedCsvMigration()

    data class DailyCoarseWear(val days: List<CoarseDayWear>) : ParsedCsvMigration()
}

/**
 * Simple offline CSV migration helper for users switching from other aligner apps. Supports two
 * clean formats: (1) past tray start/end dates, and (2) daily coarse worn hours.
 */
object ExternalCsvImport {
    private const val MAX_BYTES = 1024 * 1024
    private const val MAX_ROWS = 1000

    fun template(zh: Boolean): String =
        if (zh) {
            "\uFEFF" +
                "# 隐迹 外部迁移 CSV 模板（以 # 开头的说明行会自动忽略）\n" +
                "# 模式一（当前模板）：补录过往已戴牙套起止日期，可直接导入进“实际换套记录”\n" +
                "# 列说明：副数,开始日期(YYYY-MM-DD),结束日期(YYYY-MM-DD),每副天数\n" +
                "副数,开始日期,结束日期,每副天数\n" +
                "1,2026-12-20,2026-12-27,7\n" +
                "#\n" +
                "# 模式二：如需导入按天粗颗粒佩戴时长，新建一个 CSV，仅保留下面表头和数据行即可：\n" +
                "# 日期,佩戴小时\n" +
                "# 2026-12-28,21.5\n" +
                "# 2026-12-29,22.0\n"
        } else {
            "\uFEFF" +
                "# Yinji simple CSV migration template (lines starting with # are ignored)\n" +
                "# Mode 1 (default): past tray start and end dates\n" +
                "tray,start_date,end_date,days\n" +
                "1,2026-12-20,2026-12-27,7\n" +
                "#\n" +
                "# Mode 2: coarse daily wear hours (use a separate CSV with header below)\n" +
                "# date,worn_hours\n" +
                "# 2026-12-28,21.5\n" +
                "# 2026-12-29,22.0\n"
        }

    fun parse(rawBytes: ByteArray, today: LocalDate): ParsedCsvMigration {
        require(rawBytes.size <= MAX_BYTES) { "CSV file is too large (max 1 MiB)." }
        val text = rawBytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        val lines =
            text
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .toList()
        require(lines.size >= 2) { "CSV must include a header row and at least one data row." }
        require(lines.size - 1 <= MAX_ROWS) { "CSV has too many rows (max 1,000)." }

        val headers = splitRow(lines.first()).map { it.lowercase() }
        val isTrayMode =
            headers.size >= 3 &&
                (headers[0].contains("tray") || headers[0].contains("副")) &&
                (headers[1].contains("start") || headers[1].contains("开始"))
        val isDailyMode =
            headers.size >= 2 &&
                (headers[0].contains("date") || headers[0].contains("日期")) &&
                (headers[1].contains("hour") ||
                    headers[1].contains("worn") ||
                    headers[1].contains("小时") ||
                    headers[1].contains("佩戴"))

        require(isTrayMode || isDailyMode) {
            "Unrecognized CSV header. Export the migration template to see supported formats."
        }

        return if (isTrayMode) {
            val trays =
                lines.drop(1).map { line ->
                    val cols = splitRow(line)
                    require(cols.size >= 3) { "Each tray row requires tray, start_date, end_date." }
                    val number =
                        cols[0].toIntOrNull()?.takeIf { it in 1..1000 }
                            ?: throw IllegalArgumentException("Invalid tray number: ${cols[0]}")
                    val start = parseFlexibleDate(cols[1])
                    val end = parseFlexibleDate(cols[2])
                    require(start <= end && end <= today) {
                        "Tray $number dates must be ordered and not in the future."
                    }
                    val prescribed =
                        cols.getOrNull(3)?.takeIf { it.isNotBlank() }?.toIntOrNull()
                            ?: Duration.between(start.atStartOfDay(), end.atStartOfDay())
                                .toDays()
                                .toInt()
                                .coerceIn(1, 365)
                    require(prescribed in 1..365) { "Invalid prescribed days for tray $number." }
                    HistoricalTrayDraft(number, start.toString(), end.toString(), prescribed)
                }
            require(trays.isNotEmpty()) { "No tray rows found." }
            ParsedCsvMigration.PastTrays(
                trays.sortedWith(compareBy({ it.startedOn }, { it.trayNumber }))
            )
        } else {
            val byDate = linkedMapOf<LocalDate, Int>()
            lines.drop(1).forEach { line ->
                val cols = splitRow(line)
                require(cols.size >= 2) { "Each daily row requires date and worn_hours." }
                val date = parseFlexibleDate(cols[0])
                require(date <= today) { "Daily wear date cannot be in the future: $date" }
                val hours =
                    cols[1].replace('，', '.').toDoubleOrNull()
                        ?: throw IllegalArgumentException("Invalid hours value: ${cols[1]}")
                require(hours in 0.0..24.0) { "Worn hours must be between 0 and 24." }
                byDate[date] = (hours * 60.0).roundToInt().coerceIn(0, 1440)
            }
            require(byDate.isNotEmpty()) { "No daily wear rows found." }
            ParsedCsvMigration.DailyCoarseWear(
                byDate.entries.sortedBy { it.key }.map { CoarseDayWear(it.key, it.value) }
            )
        }
    }

    /**
     * Converts coarse daily wear hours into a valid TrackerSnapshot using one synthetic IN block
     * per imported day (with gaps left cleanly untracked between non-adjacent dates).
     */
    fun buildCoarseSnapshot(
        existing: TrackerSnapshot?,
        days: List<CoarseDayWear>,
        zoneId: String,
        now: Instant,
    ): TrackerSnapshot {
        require(days.isNotEmpty()) { "No daily wear rows to import." }
        val zone = ZoneId.of(zoneId)
        val sorted = days.sortedBy { it.date }
        val nowMillis = now.toEpochMilli()
        val firstStart = sorted.first().date.atStartOfDay(zone).toInstant().toEpochMilli()
        require(firstStart <= nowMillis) { "Imported start date cannot be in the future." }

        val events = mutableListOf<WearEvent>()
        val gaps = mutableListOf<TrackingGap>()
        var nextEventId = 1L
        var nextGapId = 1L

        fun appendState(at: Long, wearing: Boolean) {
            if (at > nowMillis) return
            val last = events.lastOrNull()
            if (last == null) {
                events += WearEvent(nextEventId++, at, wearing)
            } else if (at > last.at && last.wearing != wearing) {
                events += WearEvent(nextEventId++, at, wearing)
            }
        }

        var prevDayEnd = firstStart
        sorted.forEachIndexed { index, entry ->
            val dayStart = entry.date.atStartOfDay(zone).toInstant().toEpochMilli()
            val rawEnd = entry.date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = minOf(rawEnd, nowMillis)
            if (index > 0 && dayStart > prevDayEnd) {
                gaps +=
                    TrackingGap(
                        nextGapId++,
                        prevDayEnd,
                        dayStart,
                        TrackingGapReason.MANUAL_CORRECTION,
                    )
            }
            val span = (dayEnd - dayStart).coerceAtLeast(0L)
            val wornMillis = minOf(entry.wornMinutes * 60_000L, span)
            when {
                wornMillis <= 0L -> appendState(dayStart, false)
                wornMillis >= span -> appendState(dayStart, true)
                else -> {
                    appendState(dayStart, true)
                    appendState(dayStart + wornMillis, false)
                }
            }
            prevDayEnd = dayEnd
        }
        if (prevDayEnd < nowMillis) {
            gaps +=
                TrackingGap(nextGapId++, prevDayEnd, nowMillis, TrackingGapReason.MANUAL_CORRECTION)
        }
        if (events.isEmpty()) {
            events += WearEvent(1L, firstStart, true)
        }

        val oldPlan = existing?.plan
        val earliestDate = sorted.first().date.toString()
        val effectiveStartDate =
            listOfNotNull(oldPlan?.startDate, earliestDate).minOrNull() ?: earliestDate
        val plan =
            TreatmentPlan(
                id = 1L,
                startDate =
                    if (oldPlan?.hasSchedule == true) effectiveStartDate else oldPlan?.startDate,
                totalTrays = oldPlan?.totalTrays,
                currentTray = oldPlan?.currentTray,
                daysPerTray = oldPlan?.daysPerTray,
                currentTrayStartedOn = oldPlan?.currentTrayStartedOn,
                dailyGoalMinutes = oldPlan?.dailyGoalMinutes,
                zoneId = oldPlan?.zoneId ?: zoneId,
                trackingStartedAt = events.first().at,
                completed = false,
                completedAt = null,
            )

        val phases =
            if (plan.hasSchedule) {
                listOf(
                    TreatmentPhase(
                        id = 1L,
                        kind = TreatmentPhaseKind.ALIGNER,
                        ordinal = 1,
                        name =
                            existing?.phases?.firstOrNull { it.active }?.name
                                ?: "Initial treatment",
                        totalTrays = plan.totalTrays!!,
                        startedOn = plan.startDate,
                        completedOn = null,
                        active = true,
                    )
                )
            } else emptyList()
        val revisions =
            if (plan.hasSchedule)
                listOf(ScheduleRevision(1L, 1L, nowMillis, "Imported coarse daily CSV"))
            else emptyList()
        val intervals =
            if (plan.hasSchedule)
                listOf(TrayInterval(1L, 1L, 1, plan.totalTrays!!, plan.daysPerTray!!))
            else emptyList()
        val trayHistory =
            if (plan.hasSchedule) {
                val existingPast =
                    existing
                        ?.trayHistory
                        ?.filter { it.endedOn != null }
                        ?.mapIndexed { idx, row ->
                            row.copy(
                                id = idx + 1L,
                                phaseId = 1L,
                                scheduleRevisionId = 1L,
                                startedAt = null,
                                endedAt = null,
                            )
                        } ?: emptyList()
                existingPast +
                    TrayHistoryEntry(
                        id = existingPast.size + 1L,
                        phaseId = 1L,
                        trayNumber = plan.currentTray!!,
                        startedOn = plan.currentTrayStartedOn!!,
                        endedOn = null,
                        scheduleRevisionId = 1L,
                        prescribedDays = plan.daysPerTray!!,
                        startedAt = null,
                        endedAt = null,
                    )
            } else emptyList()
        val targets =
            plan.dailyGoalMinutes?.let { goal ->
                listOf(TargetHistoryEntry(1L, earliestDate, goal, null))
            } ?: emptyList()

        val result =
            TrackerSnapshot(
                plan = plan,
                events = events,
                phases = phases,
                scheduleRevisions = revisions,
                trayIntervals = intervals,
                trayHistory = trayHistory,
                targetHistory = targets,
                notes =
                    existing?.notes?.mapIndexed { idx, n ->
                        n.copy(id = idx + 1L, phaseId = null, trayHistoryId = null)
                    } ?: emptyList(),
                appointments =
                    existing?.appointments?.mapIndexed { idx, a -> a.copy(id = idx + 1L) }
                        ?: emptyList(),
                photos = emptyList(),
                trackingGaps = gaps,
            )
        TrackerValidation.snapshot(result, now, expanded = true)
        return result
    }

    private fun splitRow(line: String): List<String> =
        line.replace('，', ',').split(',').map { it.trim().trim('"') }

    private fun parseFlexibleDate(raw: String): LocalDate {
        val cleaned = raw.trim().replace('/', '-').replace('.', '-')
        val parts = cleaned.split('-')
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                return LocalDate.of(y, m, d)
            }
        }
        return LocalDate.parse(cleaned)
    }
}
