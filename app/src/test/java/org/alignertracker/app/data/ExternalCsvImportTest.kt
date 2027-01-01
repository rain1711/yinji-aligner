package org.alignertracker.app.data

import androidx.room.Room
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.alignertracker.app.domain.HistoricalTrayDraft
import org.alignertracker.app.domain.TrackerValidation
import org.alignertracker.app.domain.WearMath
import org.alignertracker.app.reminders.ReminderPreferences
import org.alignertracker.app.reminders.ReminderRules
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class ExternalCsvImportTest {
    private val context = RuntimeEnvironment.getApplication()
    private lateinit var db: TrackerDatabase
    private lateinit var repo: TrackerRepository
    private val instant = Instant.parse("2026-12-30T10:00:00Z")
    private val clock =
        object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId): Clock = Clock.fixed(instant, zone)

            override fun instant(): Instant = instant
        }

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build()
        repo = TrackerRepository(db, clock)
    }

    @After
    fun close() {
        db.close()
    }

    @Test
    fun parsesChineseTrayMigrationCsvAndBackfillsIntoRepository() = runBlocking {
        val csv =
            "\uFEFF# 注释行\n副数,开始日期,结束日期,每副天数\n1，2026/12/13，2026/12/20，7\n2,2026-12-20,2026-12-27,7\n"
        val parsed =
            ExternalCsvImport.parse(csv.toByteArray(Charsets.UTF_8), LocalDate.of(2026, 12, 30))
        assertTrue(parsed is ParsedCsvMigration.PastTrays)
        val trays = (parsed as ParsedCsvMigration.PastTrays).trays
        assertEquals(2, trays.size)
        assertEquals("2026-12-13", trays[0].startedOn)

        repo.startTracking(
            wearing = true,
            zoneId = "Asia/Shanghai",
            dailyGoalMinutes = 1320,
            totalTrays = 20,
            currentTray = 3,
            daysPerTray = 7,
            currentTrayStartedOn = "2026-12-27",
        )
        repo.addHistoricalTrays(trays)
        val snapshot = repo.snapshot()
        assertEquals("2026-12-13", snapshot.plan!!.startDate)
        assertEquals(3, snapshot.trayHistory.size)
        assertEquals(LocalDate.of(2027, 1, 3), WearMath.nextChangeDate(snapshot))
        TrackerValidation.snapshot(snapshot, instant, expanded = true)
    }

    @Test
    fun parsesCoarseDailyCsvAndReconstructsAccurateDailyTotals() = runBlocking {
        val csv = "日期,佩戴小时\n2026-12-28,21.5\n2026-12-29,22.0\n"
        val parsed =
            ExternalCsvImport.parse(csv.toByteArray(Charsets.UTF_8), LocalDate.of(2026, 12, 30))
        assertTrue(parsed is ParsedCsvMigration.DailyCoarseWear)
        val days = (parsed as ParsedCsvMigration.DailyCoarseWear).days
        val rebuilt =
            ExternalCsvImport.buildCoarseSnapshot(
                existing = null,
                days = days,
                zoneId = "Asia/Shanghai",
                now = instant,
            )
        repo.replaceFromBackup(rebuilt)
        val stored = repo.snapshot()
        val zone = ZoneId.of("Asia/Shanghai")
        val d1 = WearMath.summarize(stored, LocalDate.of(2026, 12, 28), instant)
        val d2 = WearMath.summarize(stored, LocalDate.of(2026, 12, 29), instant)
        assertEquals(21 * 60 + 30L, d1.wornMillis / 60_000L)
        assertEquals(22 * 60L, d2.wornMillis / 60_000L)
        assertEquals(zone.id, stored.plan!!.zoneId)
    }

    @Test
    fun startupWithPastTraysAndBedtimeReminderSchedulesExactChangeAlarm() = runBlocking {
        repo.startTracking(
            wearing = true,
            zoneId = "Asia/Shanghai",
            dailyGoalMinutes = 1320,
            totalTrays = 20,
            currentTray = 2,
            daysPerTray = 7,
            currentTrayStartedOn = "2026-12-27",
            historicalTrays = listOf(HistoricalTrayDraft(1, "2026-12-20", "2026-12-27", 7)),
        )
        val snapshot = repo.snapshot()
        assertEquals("2026-12-20", snapshot.plan!!.startDate)
        assertEquals("2026-12-27", snapshot.plan.currentTrayStartedOn)
        assertEquals(2, snapshot.trayHistory.size)

        val prefs =
            ReminderPreferences(trayEnabled = true, trayReminderHour = 21, trayReminderMinute = 0)
        val due = ReminderRules.pending(snapshot, prefs).single { it.kind == "tray" }
        val expectedMillis =
            LocalDate.of(2027, 1, 3)
                .atTime(LocalTime.of(21, 0))
                .atZone(ZoneId.of("Asia/Shanghai"))
                .toInstant()
                .toEpochMilli()
        assertEquals(expectedMillis, due.dueAt)
    }
}
