package org.alignertracker.app.data

import java.io.File
import java.time.Instant
import org.alignertracker.app.domain.Appointment
import org.alignertracker.app.domain.TrackerSnapshot
import org.alignertracker.app.domain.TreatmentPlan
import org.alignertracker.app.domain.WearEvent
import org.alignertracker.app.reminders.ReminderPreferences
import org.alignertracker.app.ui.computeThreePointAngleDegrees
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class YinjiV12FeaturesTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun `extras store persists chewie logs and expenses atomically`() {
        val file = File(temp.root, "extras.json")
        val store = YinjiExtrasStore(file)
        store.addChewieSession("2026-05-01", 600, 1_000L)
        store.addChewieSession("2026-05-01", 300, 2_000L)
        store.setTotalBudgetCents(2_800_000L)
        store.upsertExpense(
            ExpenseEntry(0L, "2026-05-01", ExpenseCategory.ALIGNER, 1_000_000L, "首付")
        )
        store.upsertExpense(ExpenseEntry(0L, "2026-05-02", ExpenseCategory.EXAM, 50_000L, "拍片取模"))

        val reloaded = YinjiExtrasStore(file).state.value
        assertEquals(900, reloaded.chewieSecondsForDate("2026-05-01"))
        assertEquals(2_800_000L, reloaded.totalBudgetCents)
        assertEquals(1_050_000L, reloaded.totalSpentCents())
        assertEquals(1_000_000L, reloaded.categoryTotalsCents()[ExpenseCategory.ALIGNER])

        assertEquals(12345L, YinjiExtrasStore.parseYuanToCents("123.45"))
        assertEquals(2800000L, YinjiExtrasStore.parseYuanToCents("¥28,000"))
        assertNull(YinjiExtrasStore.parseYuanToCents("0"))
        assertNull(YinjiExtrasStore.parseYuanToCents("-50"))
        assertEquals("¥28000", YinjiExtrasStore.formatYuan(2_800_000L))
        assertEquals("¥123.45", YinjiExtrasStore.formatYuan(12_345L))

        store.clearAll()
        assertEquals(0, store.state.value.chewieSessions.size)
        assertEquals(0, store.state.value.expenses.size)
        assertNull(store.state.value.totalBudgetCents)
    }

    @Test
    fun `calendar ics export includes upcoming tray switches and appointments`() {
        val started = Instant.parse("2026-05-01T00:00:00Z")
        val plan =
            TreatmentPlan(
                startDate = "2026-05-01",
                totalTrays = 5,
                currentTray = 2,
                daysPerTray = 7,
                currentTrayStartedOn = "2026-05-08",
                dailyGoalMinutes = 1320,
                zoneId = "Asia/Shanghai",
                trackingStartedAt = started.toEpochMilli(),
            )
        val snapshot =
            TrackerSnapshot(
                plan = plan,
                events = listOf(WearEvent(1, started.toEpochMilli(), true)),
                appointments =
                    listOf(
                        Appointment(
                            id = 10,
                            startsAt = Instant.parse("2026-05-20T02:00:00Z").toEpochMilli(),
                            durationMinutes = 45,
                            title = "粘附件复诊",
                            note = "带好第3副",
                            reminderMinutesBefore = 60,
                            completed = false,
                        ),
                        Appointment(
                            id = 11,
                            startsAt = Instant.parse("2026-05-02T02:00:00Z").toEpochMilli(),
                            durationMinutes = 30,
                            title = "已完成复诊",
                            completed = true,
                        ),
                    ),
            )
        val prefs = ReminderPreferences(trayReminderHour = 21, trayReminderMinute = 30)
        val ics = CalendarIcsExport.export(snapshot, prefs, zh = true, now = started)

        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(ics.contains("SUMMARY:隐迹：更换第 3/5 副牙套\r\n"))
        assertTrue(ics.contains("SUMMARY:隐迹：更换第 4/5 副牙套\r\n"))
        assertTrue(ics.contains("SUMMARY:隐迹：更换第 5/5 副牙套\r\n"))
        assertTrue(ics.contains("SUMMARY:隐迹复诊：粘附件复诊\r\n"))
        assertTrue(ics.contains("TRIGGER:-PT60M\r\n"))
        assertTrue(!ics.contains("已完成复诊"))
        assertTrue(ics.endsWith("END:VCALENDAR\r\n"))
    }

    @Test
    fun `three point profile angle math returns exact degrees`() {
        assertEquals(90f, computeThreePointAngleDegrees(0f, 1f, 0f, 0f, 1f, 0f), 0.01f)
        assertEquals(180f, computeThreePointAngleDegrees(-1f, 0f, 0f, 0f, 1f, 0f), 0.01f)
        assertEquals(0f, computeThreePointAngleDegrees(1f, 0f, 0f, 0f, 2f, 0f), 0.01f)
        assertEquals(0f, computeThreePointAngleDegrees(0f, 0f, 0f, 0f, 1f, 0f), 0.01f)
    }

    @Test
    fun `extras json encodes and decodes cleanly`() {
        val sample =
            YinjiExtras(
                chewieSessions = listOf(ChewieSession(1, "2026-05-01", 600, 123456L)),
                totalBudgetCents = 2_000_000L,
                expenses =
                    listOf(
                        ExpenseEntry(1, "2026-05-01", ExpenseCategory.RETAINER, 150_000L, "透明保持器")
                    ),
            )
        val encoded = YinjiExtrasStore.encodeJson(sample)
        val decoded = YinjiExtrasStore.decodeJson(encoded)
        assertNotNull(decoded)
        assertEquals(sample, decoded)
    }
}
