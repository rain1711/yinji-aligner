package org.alignertracker.app.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.ByteArrayOutputStream
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.alignertracker.app.data.BackupCodec
import org.alignertracker.app.data.EncryptedBackup
import org.alignertracker.app.data.PortableArchive
import org.alignertracker.app.data.TrackerRepository
import org.alignertracker.app.domain.TrackerSnapshot
import org.alignertracker.app.domain.TreatmentPlan
import org.alignertracker.app.photos.PhotoStore
import org.alignertracker.app.reminders.ReminderPreferences
import org.alignertracker.app.reminders.ReminderScheduler
import org.alignertracker.app.reminders.ReminderSettings

/** Keeps operations and an inspected restore independent of screen recomposition/rotation. */
class TrackerViewModel(
    private val repository: TrackerRepository,
    private val settings: ReminderSettings,
    private val scheduler: ReminderScheduler,
    private val photoStore: PhotoStore? = null,
    private val clockGuard: org.alignertracker.app.data.ClockGuard? = null,
    private val errorText: UserErrorText? = null,
    private val extrasStore: org.alignertracker.app.data.YinjiExtrasStore? = null,
) : ViewModel() {
    private val _snapshot = MutableStateFlow<TrackerSnapshot?>(null)
    val snapshot: StateFlow<TrackerSnapshot?> = _snapshot
    private val _preferences = MutableStateFlow(ReminderPreferences())
    val preferences: StateFlow<ReminderPreferences> = _preferences
    private val _extras = MutableStateFlow(org.alignertracker.app.data.YinjiExtras())
    val extras: StateFlow<org.alignertracker.app.data.YinjiExtras> = extrasStore?.state ?: _extras
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice
    private val _pendingRestore = MutableStateFlow<TrackerSnapshot?>(null)
    val pendingRestore: StateFlow<TrackerSnapshot?> = _pendingRestore
    private val _pendingCsvImport =
        MutableStateFlow<org.alignertracker.app.data.ParsedCsvMigration?>(null)
    val pendingCsvImport: StateFlow<org.alignertracker.app.data.ParsedCsvMigration?> =
        _pendingCsvImport

    private var inspectedArchive: PortableArchive.Inspected? = null

    enum class Notice {
        SAVED,
        EXPORTED,
        RESTORED,
        DELETED,
        REMINDER_RETRY,
        CLEANUP_RETRY,
    }

    init {
        viewModelScope.launch {
            try {
                try {
                    photoStore?.recover()
                } catch (_: Exception) {
                    _notice.value = Notice.CLEANUP_RETRY
                }
                repository.snapshots.collect { _snapshot.value = it }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _error.value =
                    errorText?.message(exception)
                        ?: exception.message
                        ?: exception.javaClass.simpleName
            }
        }
        viewModelScope.launch {
            try {
                settings.preferences.collect { _preferences.value = it }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _error.value =
                    errorText?.message(exception)
                        ?: exception.message
                        ?: exception.javaClass.simpleName
            }
        }
    }

    fun dismissMessage() {
        _error.value = null
        _notice.value = null
    }

    fun reportError(detail: String) {
        _error.value = detail
    }

    private fun operate(notice: Notice? = Notice.SAVED, block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        _notice.value = null
        viewModelScope.launch {
            try {
                block()
                _snapshot.value = repository.snapshot()
                if (_notice.value == null) _notice.value = notice
                reconcileSafely()
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _error.value =
                    errorText?.message(exception)
                        ?: exception.message
                        ?: exception.javaClass.simpleName
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun reconcileSafely() {
        try {
            clockGuard?.observe()
            scheduler.reconcile()
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            // The data operation succeeded. Do not imply that retrying it is necessary.
            _notice.value = Notice.REMINDER_RETRY
        }
    }

    fun reconcile() {
        viewModelScope.launch { reconcileSafely() }
    }

    fun startTracking(
        wearing: Boolean,
        zoneId: String,
        dailyGoalMinutes: Int? = null,
        totalTrays: Int? = null,
        currentTray: Int? = null,
        daysPerTray: Int? = null,
        currentTrayStartedOn: String? = null,
        startDate: String? = null,
        historicalTrays: List<org.alignertracker.app.domain.HistoricalTrayDraft> = emptyList(),
        enableTrayReminder: Boolean = false,
        trayReminderHour: Int = 9,
        trayReminderMinute: Int = 0,
    ) = operate {
        repository.startTracking(
            wearing = wearing,
            zoneId = zoneId,
            dailyGoalMinutes = dailyGoalMinutes,
            totalTrays = totalTrays,
            currentTray = currentTray,
            daysPerTray = daysPerTray,
            currentTrayStartedOn = currentTrayStartedOn,
            startDate = startDate,
            historicalTrays = historicalTrays,
        )
        if (enableTrayReminder) {
            settings.update(
                _preferences.value.copy(
                    trayEnabled = true,
                    trayReminderHour = trayReminderHour.coerceIn(0, 23),
                    trayReminderMinute = trayReminderMinute.coerceIn(0, 59),
                )
            )
        }
    }

    fun addHistoricalTrays(
        trays: List<org.alignertracker.app.domain.HistoricalTrayDraft>,
        onSaved: () -> Unit = {},
    ) = operate {
        repository.addHistoricalTrays(trays)
        onSaved()
    }

    fun exportCsvTemplate(resolver: ContentResolver, uri: Uri, zh: Boolean) =
        operate(Notice.EXPORTED) {
            val content = org.alignertracker.app.data.ExternalCsvImport.template(zh)
            withContext(Dispatchers.IO) {
                resolver.openOutputStream(uri, "wt")?.use { it.write(content.toByteArray()) }
                    ?: error("Cannot open selected document")
            }
        }

    fun inspectExternalCsv(resolver: ContentResolver, uri: Uri) =
        operate(null) {
            val current = repository.snapshot()
            val zone =
                java.time.ZoneId.of(current.plan?.zoneId ?: java.time.ZoneId.systemDefault().id)
            val today = java.time.LocalDate.now(zone)
            val parsed =
                withContext(Dispatchers.IO) {
                    val bytes =
                        resolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Cannot read selected CSV file")
                    org.alignertracker.app.data.ExternalCsvImport.parse(bytes, today)
                }
            _pendingCsvImport.value = parsed
        }

    fun cancelCsvImport() {
        _pendingCsvImport.value = null
    }

    fun confirmCsvImport() =
        operate(Notice.RESTORED) {
            val pending = _pendingCsvImport.value ?: return@operate
            when (pending) {
                is org.alignertracker.app.data.ParsedCsvMigration.PastTrays -> {
                    repository.addHistoricalTrays(pending.trays)
                }
                is org.alignertracker.app.data.ParsedCsvMigration.DailyCoarseWear -> {
                    val existing = repository.snapshot()
                    val zoneId = existing.plan?.zoneId ?: java.time.ZoneId.systemDefault().id
                    val rebuilt =
                        org.alignertracker.app.data.ExternalCsvImport.buildCoarseSnapshot(
                            existing = existing,
                            days = pending.days,
                            zoneId = zoneId,
                            now = Instant.now(),
                        )
                    repository.replaceFromBackup(rebuilt)
                    scheduler.resetAfterRestore()
                }
            }
            _pendingCsvImport.value = null
        }

    fun updateTreatmentDetails(
        startDate: String?,
        totalTrays: Int?,
        currentTray: Int?,
        daysPerTray: Int?,
        currentTrayStartedOn: String?,
    ) = operate {
        repository.updateTreatmentDetails(
            startDate,
            totalTrays,
            currentTray,
            daysPerTray,
            currentTrayStartedOn,
        )
    }

    fun start(plan: TreatmentPlan, wearing: Boolean) = operate { repository.start(plan, wearing) }

    fun setWearing(wearing: Boolean) =
        operate(null) {
            clockGuard?.observe()
            repository.setWearing(wearing)
        }

    fun updateEvent(id: Long, at: Long, onSaved: () -> Unit = {}) = operate {
        repository.updateEvent(id, at)
        onSaved()
    }

    fun replaceSchedule(
        phaseId: Long,
        intervals: List<org.alignertracker.app.domain.TrayIntervalDraft>,
        reason: String,
    ) = operate { repository.replaceSchedule(phaseId, intervals, reason.ifBlank { null }) }

    fun beginPhase(
        kind: org.alignertracker.app.domain.TreatmentPhaseKind,
        name: String,
        count: Int,
        days: Int,
        wearing: Boolean,
    ) = operate {
        clockGuard?.observe()
        repository.beginPhase(kind, name, count, days, wearing)
    }

    fun insertMissingInterval(
        startAt: Long,
        endAt: Long,
        wearing: Boolean,
        onSaved: () -> Unit = {},
    ) = operate {
        repository.insertMissingInterval(startAt, endAt, wearing)
        onSaved()
    }

    fun saveNote(note: org.alignertracker.app.domain.TreatmentNote, onSaved: () -> Unit = {}) =
        operate {
            if (note.id == 0L) repository.addNote(note) else repository.updateNote(note)
            onSaved()
        }

    fun deleteNote(id: Long) = operate { repository.deleteNote(id) }

    fun saveAppointment(
        appointment: org.alignertracker.app.domain.Appointment,
        onSaved: () -> Unit = {},
    ) = operate {
        if (appointment.id == 0L) repository.addAppointment(appointment)
        else repository.updateAppointment(appointment)
        onSaved()
    }

    fun deleteAppointment(id: Long) = operate { repository.deleteAppointment(id) }

    fun advance() = operate {
        clockGuard?.observe()
        repository.advanceTray()
    }

    fun complete() = operate {
        clockGuard?.observe()
        repository.completeTreatment()
    }

    fun updateGoal(minutes: Int) = operate { repository.updateGoal(minutes) }

    fun updateReminders(value: ReminderPreferences) = operate { settings.update(value) }

    fun addChewieSession(date: String, durationSeconds: Int) = operate {
        val next = extrasStore?.addChewieSession(date, durationSeconds)
        if (next != null) _extras.value = next
    }

    fun deleteChewieSession(id: Long) = operate {
        val next = extrasStore?.deleteChewieSession(id)
        if (next != null) _extras.value = next
    }

    fun setBudgetCents(cents: Long?) = operate {
        val next = extrasStore?.setTotalBudgetCents(cents)
        if (next != null) _extras.value = next
    }

    fun saveExpense(entry: org.alignertracker.app.data.ExpenseEntry, onSaved: () -> Unit = {}) =
        operate {
            val next = extrasStore?.upsertExpense(entry)
            if (next != null) _extras.value = next
            onSaved()
        }

    fun deleteExpense(id: Long) = operate {
        val next = extrasStore?.deleteExpense(id)
        if (next != null) _extras.value = next
    }

    fun exportCalendarIcs(resolver: ContentResolver, uri: Uri, zh: Boolean) =
        operate(Notice.EXPORTED) {
            val current = repository.snapshot()
            val prefs = _preferences.value
            val ics =
                org.alignertracker.app.data.CalendarIcsExport.export(
                    snapshot = current,
                    preferences = prefs,
                    zh = zh,
                    now = Instant.now(),
                )
            withContext(Dispatchers.IO) {
                resolver.openOutputStream(uri, "wt")?.use {
                    it.write(ics.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open selected document")
            }
        }

    fun clearAll() =
        operate(Notice.DELETED) {
            val oldPhotos = repository.snapshot().photos.mapNotNull { it.ownedFileName }
            repository.clearAll()
            extrasStore?.clearAll()
            _extras.value = org.alignertracker.app.data.YinjiExtras()
            withContext(Dispatchers.IO) {
                photoStore?.deleteOwned(oldPhotos)
                photoStore?.recover(removeCaptures = true)
            }
            inspectedArchive = null
            _pendingRestore.value = null
            try {
                settings.update(ReminderPreferences())
                scheduler.resetAfterRestore()
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _notice.value = Notice.REMINDER_RETRY
            }
        }

    fun export(resolver: ContentResolver, uri: Uri, csv: Boolean, password: CharArray? = null) =
        operate(Notice.EXPORTED) {
            val current = repository.snapshot()
            withContext(Dispatchers.IO) {
                try {
                    val plaintext =
                        if (csv) BackupCodec.csv(current, Instant.now()).toByteArray()
                        else
                            photoStore?.let {
                                PortableArchive.encode(current, it, extrasStore?.exportJsonOrNull())
                            } ?: BackupCodec.encode(current).toByteArray()
                    val bytes =
                        if (password == null) plaintext
                        else EncryptedBackup.encrypt(plaintext, password)
                    val output =
                        resolver.openOutputStream(uri, "wt")
                            ?: error("Cannot open selected document")
                    output.use { it.write(bytes) }
                } finally {
                    password?.fill('\u0000')
                }
            }
        }

    fun inspectImport(resolver: ContentResolver, uri: Uri, password: CharArray? = null) =
        operate(null) {
            _pendingRestore.value = null
            inspectedArchive = null
            val candidate =
                withContext(Dispatchers.IO) {
                    val input =
                        resolver.openInputStream(uri) ?: error("Cannot open selected document")
                    val bytes =
                        input.use { stream ->
                            val output = ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val read = stream.read(buffer)
                                if (read < 0) break
                                total += read
                                require(total <= EncryptedBackup.MAX_FILE_BYTES) {
                                    "Backup exceeds the portable import limit"
                                }
                                output.write(buffer, 0, read)
                            }
                            output.toByteArray()
                        }
                    // Reject malformed UTF-8, rather than silently replacing bytes before JSON
                    // validation.
                    try {
                        val plaintext =
                            if (EncryptedBackup.isEncrypted(bytes)) {
                                require(password != null) {
                                    "Choose encrypted import and enter the backup password."
                                }
                                EncryptedBackup.decrypt(bytes, password)
                            } else bytes
                        PortableArchive.inspect(plaintext)
                    } finally {
                        password?.fill('\u0000')
                    }
                }
            inspectedArchive = candidate
            _pendingRestore.value = candidate.snapshot
        }

    fun exportTimeLapse(
        resolver: ContentResolver,
        uri: Uri,
        selected: Set<Long>,
        locale: java.util.Locale = java.util.Locale.getDefault(),
    ) =
        operate(Notice.EXPORTED) {
            val current = repository.snapshot()
            withContext(Dispatchers.IO) {
                val html =
                    org.alignertracker.app.photos.PhotoTimeLapse.export(
                        current.photos.filter { it.id in selected },
                        requireNotNull(photoStore),
                        java.time.ZoneId.of(requireNotNull(current.plan).zoneId),
                        locale,
                    )
                resolver.openOutputStream(uri, "wt")?.use { it.write(html.toByteArray()) }
                    ?: error("Cannot open selected document")
            }
        }

    fun createCapture(): Uri = requireNotNull(photoStore).createCapture()

    fun discardCapture(uri: Uri) =
        operate(null) {
            withContext(Dispatchers.IO) { requireNotNull(photoStore).finishCapture(uri) }
        }

    fun importCapture(resolver: ContentResolver, uri: Uri, capturedAt: Long, caption: String) =
        operate {
            try {
                requireNotNull(photoStore).import(uri, capturedAt, caption)
            } finally {
                withContext(Dispatchers.IO) { requireNotNull(photoStore).finishCapture(uri) }
            }
        }

    fun importPhoto(uri: Uri, capturedAt: Long, caption: String) = operate {
        requireNotNull(photoStore).import(uri, capturedAt, caption)
    }

    fun deletePhoto(id: Long) = operate { requireNotNull(photoStore).delete(id) }

    fun photoFile(name: String) = photoStore?.file(name)

    fun cancelImport() {
        if (!_busy.value) {
            _pendingRestore.value = null
            inspectedArchive = null
        }
    }

    fun confirmImport() {
        val candidate = _pendingRestore.value ?: return
        operate(Notice.RESTORED) {
            val inspected = inspectedArchive
            if (inspected != null && photoStore != null) {
                val cleaned =
                    withContext(Dispatchers.IO) {
                        PortableArchive.restore(inspected, repository, photoStore)
                    }
                if (!cleaned) _notice.value = Notice.CLEANUP_RETRY
                inspected.extrasJson?.let { raw ->
                    runCatching {
                        val decoded = org.alignertracker.app.data.YinjiExtrasStore.decodeJson(raw)
                        extrasStore?.replaceAll(decoded)
                        _extras.value = decoded
                    }
                }
            } else repository.replaceFromBackup(candidate)
            inspectedArchive = null
            _pendingRestore.value = null
            try {
                scheduler.resetAfterRestore()
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _notice.value = Notice.REMINDER_RETRY
            }
        }
    }
}
