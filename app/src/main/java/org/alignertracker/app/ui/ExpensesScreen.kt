package org.alignertracker.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import org.alignertracker.app.R
import org.alignertracker.app.data.ExpenseCategory
import org.alignertracker.app.data.ExpenseEntry
import org.alignertracker.app.data.YinjiExtras
import org.alignertracker.app.data.YinjiExtrasStore
import org.alignertracker.app.domain.TrackerSnapshot

@StringRes
internal fun expenseCategoryLabel(category: ExpenseCategory): Int =
    when (category) {
        ExpenseCategory.ALIGNER -> R.string.expense_cat_aligner
        ExpenseCategory.EXAM -> R.string.expense_cat_exam
        ExpenseCategory.EXTRACTION -> R.string.expense_cat_extraction
        ExpenseCategory.ATTACHMENT -> R.string.expense_cat_attachment
        ExpenseCategory.RETAINER -> R.string.expense_cat_retainer
        ExpenseCategory.SUPPLIES -> R.string.expense_cat_supplies
        ExpenseCategory.OTHER -> R.string.expense_cat_other
    }

private fun expenseCategoryColor(category: ExpenseCategory): Color =
    when (category) {
        ExpenseCategory.ALIGNER -> Color(0xFF0284C7)
        ExpenseCategory.EXAM -> Color(0xFF0D9488)
        ExpenseCategory.EXTRACTION -> Color(0xFFEA580C)
        ExpenseCategory.ATTACHMENT -> Color(0xFF7C3AED)
        ExpenseCategory.RETAINER -> Color(0xFF2563EB)
        ExpenseCategory.SUPPLIES -> Color(0xFFD97706)
        ExpenseCategory.OTHER -> Color(0xFF64748B)
    }

@Composable
fun ExpensesScreen(
    snapshot: TrackerSnapshot,
    extras: YinjiExtras,
    busy: Boolean,
    onSetBudget: (Long?) -> Unit,
    onSaveExpense: (ExpenseEntry, () -> Unit) -> Unit,
    onDeleteExpense: (Long) -> Unit,
) {
    val zone = ZoneId.of(snapshot.plan?.zoneId ?: ZoneId.systemDefault().id)
    val today = LocalDate.now(zone)
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme

    var editingBudget by rememberSaveable { mutableStateOf(false) }
    var editingEntry by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingNew by rememberSaveable { mutableStateOf(false) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }

    val spentCents = extras.totalSpentCents()
    val budgetCents = extras.totalBudgetCents
    val remainingCents = budgetCents?.let { it - spentCents }
    val categoryTotals = extras.categoryTotalsCents().entries.sortedByDescending { it.value }

    ScreenColumn {
        Heading(R.string.expenses_title)

        // Hero summary card
        YinjiCard(shape = RoundedCornerShape(24.dp), contentPadding = PaddingValues(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.expenses_total_spent),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        YinjiExtrasStore.formatYuan(spentCents),
                        style =
                            MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                        color = yinji.wearing,
                    )
                }
                OutlinedButton(
                    onClick = { editingBudget = true },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        stringResource(
                            if (budgetCents == null) R.string.expenses_set_budget
                            else R.string.expenses_edit_budget
                        ),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            if (budgetCents != null) {
                val ratio = (spentCents.toFloat() / budgetCents.toFloat()).coerceIn(0f, 1f)
                val pct = (ratio * 100f).roundToInt()
                val overBudget = remainingCents != null && remainingCents < 0L
                val fillColor = if (overBudget) yinji.removed else yinji.wearing
                Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(color = yinji.ringTrack, cornerRadius = radius)
                    val w = size.width * ratio
                    if (w > 0f) {
                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset.Zero,
                            size = Size(w.coerceAtLeast(size.height), size.height),
                            cornerRadius = radius,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        stringResource(
                            R.string.expenses_budget_line,
                            YinjiExtrasStore.formatYuan(budgetCents),
                            pct,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text =
                            if (overBudget) {
                                stringResource(
                                    R.string.expenses_over_budget,
                                    YinjiExtrasStore.formatYuan(-remainingCents!!),
                                )
                            } else {
                                stringResource(
                                    R.string.expenses_remaining_budget,
                                    YinjiExtrasStore.formatYuan(remainingCents ?: 0L),
                                )
                            },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (overBudget) yinji.removed else yinji.goalMet,
                    )
                }
            }

            if (categoryTotals.isNotEmpty() && spentCents > 0L) {
                HorizontalDivider(color = colors.outlineVariant)
                Text(
                    stringResource(R.string.expenses_breakdown_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
                Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                    var startX = 0f
                    categoryTotals.forEach { (cat, cents) ->
                        val w = size.width * (cents.toFloat() / spentCents.toFloat())
                        drawRect(
                            color = expenseCategoryColor(cat),
                            topLeft = Offset(startX, 0f),
                            size = Size(w, size.height),
                        )
                        startX += w
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categoryTotals.forEach { (cat, cents) ->
                        val share = ((cents * 100L) / spentCents).toInt()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                Modifier.size(8.dp)
                                    .clip(CircleShape)
                                    .background(expenseCategoryColor(cat))
                            )
                            Text(
                                "${stringResource(expenseCategoryLabel(cat))} ${YinjiExtrasStore.formatYuan(cents)} ($share%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = { addingNew = true },
            enabled = !busy,
            shape = RoundedCornerShape(16.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = yinji.wearing,
                    contentColor = Color.White,
                ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(
                stringResource(R.string.expenses_add_button),
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Text(
            stringResource(R.string.expenses_records_heading),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )

        val sorted =
            extras.expenses.sortedWith(
                compareByDescending<ExpenseEntry> { it.date }.thenByDescending { it.id }
            )
        if (sorted.isEmpty()) {
            YinjiCard(shape = RoundedCornerShape(20.dp)) {
                Text(
                    stringResource(R.string.expenses_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        } else {
            sorted.forEach { entry ->
                YinjiCard(
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.size(10.dp)
                                .clip(CircleShape)
                                .background(expenseCategoryColor(entry.category))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    stringResource(expenseCategoryLabel(entry.category)),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = yinji.ringTrack.copy(alpha = 0.7f),
                                ) {
                                    Text(
                                        readableDate(LocalDate.parse(entry.date)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                        modifier =
                                            Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            if (entry.note.isNotBlank()) {
                                Text(
                                    entry.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            YinjiExtrasStore.formatYuan(entry.amountCents),
                            style =
                                MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                            color = colors.onSurface,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        IconButton(onClick = { editingEntry = entry.id }, enabled = !busy) {
                            TrackerUtilityIcon(UtilityIcon.EDIT)
                        }
                        IconButton(onClick = { deletingId = entry.id }, enabled = !busy) {
                            TrackerUtilityIcon(UtilityIcon.DELETE)
                        }
                    }
                }
            }
        }

        Text(
            stringResource(R.string.expenses_local_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }

    if (editingBudget) {
        BudgetEditorDialog(
            currentCents = budgetCents,
            onSave = { cents ->
                editingBudget = false
                onSetBudget(cents)
            },
            onDismiss = { editingBudget = false },
        )
    }

    val existingToEdit = editingEntry?.let { id -> extras.expenses.firstOrNull { it.id == id } }
    if (addingNew || existingToEdit != null) {
        ExpenseEditorDialog(
            initial = existingToEdit,
            defaultDate = today,
            onSave = { entry ->
                onSaveExpense(entry) {
                    addingNew = false
                    editingEntry = null
                }
            },
            onDismiss = {
                addingNew = false
                editingEntry = null
            },
        )
    }

    deletingId?.let { id ->
        TrackerDialog(
            onDismissRequest = { deletingId = null },
            title = { Text(stringResource(R.string.delete_record)) },
            text = { Text(stringResource(R.string.expenses_delete_confirm)) },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        onDeleteExpense(id)
                        deletingId = null
                    },
                ) {
                    Text(stringResource(R.string.confirm_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun BudgetEditorDialog(
    currentCents: Long?,
    onSave: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by
        rememberSaveable(currentCents) {
            mutableStateOf(
                currentCents?.let {
                    if (it % 100L == 0L) (it / 100L).toString() else "%.2f".format(it / 100.0)
                } ?: ""
            )
        }
    val parsed = if (text.isBlank()) null else YinjiExtrasStore.parseYuanToCents(text)
    val invalid = text.isNotBlank() && parsed == null

    TrackerDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.expenses_budget_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.expenses_budget_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Entry(
                    value = text,
                    onChange = { text = it.take(12) },
                    label = R.string.expenses_budget_field,
                    numeric = true,
                    error = invalid,
                    errorMessage = if (invalid) R.string.expenses_amount_invalid else null,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !invalid, onClick = { onSave(parsed) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun ExpenseEditorDialog(
    initial: ExpenseEntry?,
    defaultDate: LocalDate,
    onSave: (ExpenseEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val yinji = YinjiTheme.colors
    var date by
        rememberSaveable(initial?.id) { mutableStateOf(initial?.date ?: defaultDate.toString()) }
    var categoryName by
        rememberSaveable(initial?.id) {
            mutableStateOf((initial?.category ?: ExpenseCategory.ALIGNER).name)
        }
    var amountText by
        rememberSaveable(initial?.id) {
            mutableStateOf(
                initial?.amountCents?.let {
                    if (it % 100L == 0L) (it / 100L).toString() else "%.2f".format(it / 100.0)
                } ?: ""
            )
        }
    var note by rememberSaveable(initial?.id) { mutableStateOf(initial?.note ?: "") }
    val parsedAmount = YinjiExtrasStore.parseYuanToCents(amountText)
    val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull()
    val valid = parsedAmount != null && parsedDate != null && parsedDate.year in 1970..2100

    TrackerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.expenses_add_button
                    else R.string.expenses_edit_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField(
                    value = date,
                    onChange = { date = it },
                    label = R.string.picker_date,
                    latest = defaultDate.plusYears(1),
                )
                Text(
                    stringResource(R.string.expenses_category_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        val selected = categoryName == cat.name
                        FilterChip(
                            selected = selected,
                            onClick = { categoryName = cat.name },
                            shape = RoundedCornerShape(10.dp),
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = yinji.wearingContainer,
                                    selectedLabelColor = yinji.onWearingContainer,
                                ),
                            label = { Text(stringResource(expenseCategoryLabel(cat))) },
                        )
                    }
                }
                Entry(
                    value = amountText,
                    onChange = { amountText = it.take(12) },
                    label = R.string.expenses_amount_label,
                    numeric = true,
                    error = amountText.isNotEmpty() && parsedAmount == null,
                    errorMessage =
                        if (amountText.isNotEmpty() && parsedAmount == null)
                            R.string.expenses_amount_invalid
                        else null,
                )
                Entry(
                    value = note,
                    onChange = { note = it.take(500) },
                    label = R.string.expenses_note_label,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        ExpenseEntry(
                            id = initial?.id ?: 0L,
                            date = date,
                            category = ExpenseCategory.valueOf(categoryName),
                            amountCents = parsedAmount!!,
                            note = note,
                        )
                    )
                },
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
