package org.alignertracker.app.data

import android.content.Context
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class ExpenseCategory {
    ALIGNER,
    EXAM,
    EXTRACTION,
    ATTACHMENT,
    RETAINER,
    SUPPLIES,
    OTHER,
}

@Serializable
data class ChewieSession(
    val id: Long,
    val date: String,
    val durationSeconds: Int,
    val recordedAt: Long,
)

@Serializable
data class ExpenseEntry(
    val id: Long,
    val date: String,
    val category: ExpenseCategory,
    val amountCents: Long,
    val note: String = "",
)

@Serializable
data class YinjiExtras(
    val schemaVersion: Int = 1,
    val chewieSessions: List<ChewieSession> = emptyList(),
    val totalBudgetCents: Long? = null,
    val expenses: List<ExpenseEntry> = emptyList(),
) {
    fun chewieSecondsForDate(date: String): Int =
        chewieSessions.filter { it.date == date }.sumOf { it.durationSeconds }

    fun totalSpentCents(): Long = expenses.sumOf { it.amountCents }

    fun categoryTotalsCents(): Map<ExpenseCategory, Long> =
        expenses.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amountCents } }
}

/**
 * Pure-local atomic JSON store for Yinji additive records (chewie timer logs & orthodontic
 * expenses), keeping the upstream Room schema 100% intact while surviving portable backups.
 */
class YinjiExtrasStore(private val file: File) {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, FILE_NAME))

    private val lock = Any()
    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<YinjiExtras> = _state.asStateFlow()

    private fun loadInitial(): YinjiExtras {
        if (!file.exists()) return YinjiExtras()
        return runCatching { decodeJson(file.readText(Charsets.UTF_8)) }.getOrDefault(YinjiExtras())
    }

    private fun persistLocked(next: YinjiExtras) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val temp = File(parent, "${file.name}.tmp")
        temp.writeText(encodeJson(next), Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            file.writeText(temp.readText(Charsets.UTF_8), Charsets.UTF_8)
            temp.delete()
        }
        _state.value = next
    }

    fun addChewieSession(
        date: String,
        durationSeconds: Int,
        recordedAt: Long = System.currentTimeMillis(),
    ): YinjiExtras {
        require(durationSeconds in 1..MAX_CHEWIE_SECONDS) {
            "Chewie session duration must be between 1 second and 2 hours."
        }
        validateDate(date)
        synchronized(lock) {
            val current = _state.value
            require(current.chewieSessions.size < MAX_ITEMS) { "Chewie log limit reached." }
            val nextId = (current.chewieSessions.maxOfOrNull { it.id } ?: 0L) + 1L
            val next =
                current.copy(
                    chewieSessions =
                        current.chewieSessions +
                            ChewieSession(nextId, date, durationSeconds, recordedAt)
                )
            persistLocked(next)
            return next
        }
    }

    fun deleteChewieSession(id: Long): YinjiExtras {
        synchronized(lock) {
            val current = _state.value
            val next =
                current.copy(chewieSessions = current.chewieSessions.filterNot { it.id == id })
            persistLocked(next)
            return next
        }
    }

    fun setTotalBudgetCents(cents: Long?): YinjiExtras {
        if (cents != null) {
            require(cents in 1L..MAX_AMOUNT_CENTS) { "Budget amount is out of range." }
        }
        synchronized(lock) {
            val next = _state.value.copy(totalBudgetCents = cents)
            persistLocked(next)
            return next
        }
    }

    fun upsertExpense(entry: ExpenseEntry): YinjiExtras {
        validateExpense(entry)
        synchronized(lock) {
            val current = _state.value
            val nextList =
                if (entry.id == 0L) {
                    require(current.expenses.size < MAX_ITEMS) { "Expense record limit reached." }
                    val nextId = (current.expenses.maxOfOrNull { it.id } ?: 0L) + 1L
                    current.expenses + entry.copy(id = nextId, note = entry.note.trim())
                } else {
                    current.expenses.map { existing ->
                        if (existing.id == entry.id) entry.copy(note = entry.note.trim())
                        else existing
                    }
                }
            val next = current.copy(expenses = nextList)
            persistLocked(next)
            return next
        }
    }

    fun deleteExpense(id: Long): YinjiExtras {
        synchronized(lock) {
            val current = _state.value
            val next = current.copy(expenses = current.expenses.filterNot { it.id == id })
            persistLocked(next)
            return next
        }
    }

    fun replaceAll(extras: YinjiExtras) {
        validate(extras)
        synchronized(lock) { persistLocked(extras) }
    }

    fun clearAll() {
        synchronized(lock) {
            if (file.exists()) file.delete()
            _state.value = YinjiExtras()
        }
    }

    fun exportJsonOrNull(): String? {
        val current = _state.value
        if (
            current.chewieSessions.isEmpty() &&
                current.expenses.isEmpty() &&
                current.totalBudgetCents == null
        ) {
            return null
        }
        return encodeJson(current)
    }

    companion object {
        const val FILE_NAME = "yinji-extras.json"
        const val ARCHIVE_ENTRY_NAME = "yinji_extras.json"
        const val MAX_CHEWIE_SECONDS = 7200
        const val MAX_AMOUNT_CENTS = 100_000_000_00L
        const val MAX_ITEMS = 20_000

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun encodeJson(extras: YinjiExtras): String = json.encodeToString(extras)

        fun decodeJson(raw: String): YinjiExtras {
            require(raw.length <= 2 * 1024 * 1024) { "Extras payload exceeds limit." }
            val decoded = json.decodeFromString<YinjiExtras>(raw)
            validate(decoded)
            return decoded
        }

        private fun validateDate(date: String) {
            val parsed = LocalDate.parse(date)
            require(parsed.year in 1970..2100) { "Date out of supported range." }
        }

        private fun validateExpense(entry: ExpenseEntry) {
            validateDate(entry.date)
            require(entry.amountCents in 1L..MAX_AMOUNT_CENTS) {
                "Expense amount must be positive."
            }
            require(entry.note.length <= 500) { "Expense note is too long." }
        }

        private fun validate(extras: YinjiExtras) {
            require(extras.schemaVersion == 1) { "Unsupported Yinji extras schema." }
            require(extras.chewieSessions.size <= MAX_ITEMS && extras.expenses.size <= MAX_ITEMS) {
                "Too many Yinji extras records."
            }
            extras.totalBudgetCents?.let {
                require(it in 1L..MAX_AMOUNT_CENTS) { "Invalid budget amount." }
            }
            extras.chewieSessions.forEach { session ->
                validateDate(session.date)
                require(session.durationSeconds in 1..MAX_CHEWIE_SECONDS) {
                    "Invalid chewie session duration."
                }
            }
            extras.expenses.forEach(::validateExpense)
        }

        fun parseYuanToCents(raw: String): Long? {
            val cleaned = raw.trim().replace(",", "").replace("¥", "").replace("￥", "")
            if (cleaned.isEmpty() || cleaned.length > 12) return null
            val decimal = runCatching { cleaned.toBigDecimal() }.getOrNull() ?: return null
            if (decimal <= java.math.BigDecimal.ZERO) return null
            val cents =
                runCatching {
                        decimal
                            .multiply(java.math.BigDecimal(100))
                            .setScale(0, java.math.RoundingMode.HALF_UP)
                            .longValueExact()
                    }
                    .getOrNull() ?: return null
            return cents.takeIf { it in 1L..MAX_AMOUNT_CENTS }
        }

        fun formatYuan(cents: Long): String {
            val whole = cents / 100L
            val frac = kotlin.math.abs(cents % 100L)
            return if (frac == 0L) "¥$whole" else "¥$whole.${"%02d".format(frac)}"
        }
    }
}
