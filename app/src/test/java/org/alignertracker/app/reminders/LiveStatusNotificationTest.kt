package org.alignertracker.app.reminders

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.room.Room
import androidx.work.Configuration
import androidx.work.WorkManager
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.alignertracker.app.data.TrackerDatabase
import org.alignertracker.app.data.TrackerRepository
import org.alignertracker.app.domain.TreatmentPlan
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LiveStatusNotificationTest {
    private lateinit var context: Context
    private lateinit var database: TrackerDatabase
    private lateinit var repository: TrackerRepository
    private lateinit var settings: ReminderSettings
    private lateinit var scheduler: ReminderScheduler
    private lateinit var notifications: NotificationManager
    private lateinit var clock: MutableClock

    @Before
    fun setup() = runBlocking {
        context = RuntimeEnvironment.getApplication()
        clock = MutableClock(Instant.ofEpochMilli(System.currentTimeMillis()))
        database = Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build()
        repository = TrackerRepository(database, clock)
        settings = ReminderSettings(context)
        settings.update(ReminderPreferences())
        settings.clearDelivered()
        notifications = context.getSystemService(NotificationManager::class.java)
        shadowOf(RuntimeEnvironment.getApplication())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(notifications).setNotificationsEnabled(true)
        try {
            WorkManager.getInstance(context)
        } catch (_: IllegalStateException) {
            WorkManager.initialize(context, Configuration.Builder().build())
        }
        scheduler = ReminderScheduler(context, repository, settings)
    }

    @After
    fun tearDown() {
        if (::scheduler.isInitialized) scheduler.cancelAll()
        if (::database.isInitialized) database.close()
    }

    @Test
    fun `out only mode posts promoted live capsule when removed and clears when wearing`() =
        runBlocking {
            startPlan(wearing = false)
            settings.update(
                ReminderPreferences(
                    enabled = false,
                    trayEnabled = false,
                    liveStatusMode = LiveStatusMode.OUT_ONLY,
                )
            )
            assertEquals(LiveStatusMode.OUT_ONLY, settings.preferences.first().liveStatusMode)

            scheduler.reconcile()
            val live = activeLiveNotification()
            assertNotNull(live)
            assertTrue((live!!.flags and Notification.FLAG_ONGOING_EVENT) != 0)
            assertTrue(live.extras.getBoolean("android.requestPromotedOngoing", false))
            assertTrue(live.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false))
            assertFalse(live.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false))
            assertEquals(1, live.actions.size)

            clock.value = clock.value.plusSeconds(60)
            repository.setWearing(true)
            scheduler.reconcile()
            assertNull(activeLiveNotification())
        }

    @Test
    fun `always mode shows promoted ongoing capsule while wearing and countdown during break`() =
        runBlocking {
            startPlan(wearing = true)
            settings.update(
                ReminderPreferences(
                    enabled = true,
                    breakMinutes = 30,
                    liveStatusMode = LiveStatusMode.ALWAYS,
                )
            )
            scheduler.reconcile()

            val wearingLive = activeLiveNotification()
            assertNotNull(wearingLive)
            assertTrue(wearingLive!!.extras.getBoolean("android.requestPromotedOngoing", false))
            assertTrue(wearingLive.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false))
            assertFalse(
                wearingLive.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
            )

            clock.value = clock.value.plusSeconds(60)
            repository.setWearing(false)
            val snapshot = repository.snapshot()
            val outBuilt =
                LiveStatusNotification.build(
                    context = context,
                    snapshot = snapshot,
                    preferences = settings.preferences.first(),
                    now = clock.instant().plusSeconds(120),
                )
            assertNotNull(outBuilt)
            assertTrue(outBuilt!!.extras.getBoolean("android.requestPromotedOngoing", false))
            assertTrue(outBuilt.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false))
            assertTrue(outBuilt.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false))
            assertEquals(snapshot.events.last().at + 30 * 60_000L, outBuilt.`when`)

            // Once break reminder window expires, countdown switches smoothly to elapsed timer.
            val overdueBuilt =
                LiveStatusNotification.build(
                    context = context,
                    snapshot = snapshot,
                    preferences = settings.preferences.first(),
                    now = clock.instant().plusSeconds(35 * 60L),
                )
            assertNotNull(overdueBuilt)
            assertFalse(
                overdueBuilt!!.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
            )
            assertEquals(snapshot.events.last().at, overdueBuilt.`when`)
        }

    @Test
    fun `completion and cancelAll dismiss the live status capsule`() = runBlocking {
        startPlan(wearing = true)
        settings.update(ReminderPreferences(liveStatusMode = LiveStatusMode.ALWAYS))
        scheduler.reconcile()
        assertNotNull(activeLiveNotification())
        assertEquals(
            NotificationCompat.VISIBILITY_PUBLIC,
            notifications
                .getNotificationChannel(ReminderScheduler.LIVE_STATUS_CHANNEL)
                .lockscreenVisibility,
        )

        repository.completeTreatment()
        scheduler.reconcile()
        assertNull(activeLiveNotification())
    }

    private suspend fun startPlan(wearing: Boolean) {
        val started = clock.instant().minusSeconds(120)
        val date = started.atZone(ZoneOffset.UTC).toLocalDate().toString()
        repository.start(
            TreatmentPlan(
                startDate = date,
                totalTrays = 24,
                currentTray = 2,
                daysPerTray = 10,
                currentTrayStartedOn = date,
                dailyGoalMinutes = 1320,
                zoneId = "UTC",
                trackingStartedAt = started.toEpochMilli(),
            ),
            wearing = wearing,
        )
    }

    private fun activeLiveNotification(): Notification? =
        shadowOf(notifications).getNotification(LiveStatusNotification.NOTIFICATION_ID)

    private class MutableClock(var value: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = fixed(value, zone)

        override fun instant(): Instant = value
    }
}
