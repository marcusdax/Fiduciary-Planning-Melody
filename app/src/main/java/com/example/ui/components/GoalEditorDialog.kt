package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.FinancialGoal
import com.example.domain.model.GoalCategory
import com.example.domain.model.GoalPriority
import com.example.ui.theme.LocalAuctumTokens
import com.example.ui.theme.LocalPreferredCurrency
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalEditorDialog(
    initialGoal: FinancialGoal?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        category: GoalCategory,
        targetAmount: Double,
        currentAmount: Double,
        targetDate: LocalDate,
        monthlyContribution: Double,
        notes: String,
        reminderEnabled: Boolean,
        reminderDaysBefore: Int,
        priority: GoalPriority
    ) -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val today = remember { LocalDate.now() }

    var category by remember(initialGoal) {
        mutableStateOf(initialGoal?.category ?: GoalCategory.RETIREMENT)
    }
    var name by remember(initialGoal) {
        mutableStateOf(initialGoal?.name ?: GoalCategory.RETIREMENT.label)
    }
    var priority by remember(initialGoal) {
        mutableStateOf(initialGoal?.priority ?: GoalPriority.MEDIUM)
    }
    var targetText by remember(initialGoal) {
        mutableStateOf(
            initialGoal?.targetAmount?.roundToLong()?.toString() ?: "500000"
        )
    }
    var currentText by remember(initialGoal) {
        mutableStateOf(
            initialGoal?.currentAmount?.roundToLong()?.toString() ?: "25000"
        )
    }
    var monthlyText by remember(initialGoal) {
        mutableStateOf(
            initialGoal?.monthlyContribution?.roundToLong()?.toString() ?: "1000"
        )
    }
    var notes by remember(initialGoal) {
        mutableStateOf(initialGoal?.notes ?: "")
    }
    var targetDate by remember(initialGoal) {
        mutableStateOf(initialGoal?.targetDate ?: today.plusYears(5))
    }
    var reminderEnabled by remember(initialGoal) {
        mutableStateOf(initialGoal?.reminderEnabled ?: true)
    }
    var reminderDaysBefore by remember(initialGoal) {
        mutableIntStateOf(initialGoal?.reminderDaysBefore ?: 30)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val dateLabel = remember(targetDate) {
        targetDate.format(DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.paper2,
        titleContentColor = tokens.ink,
        textContentColor = tokens.ink2,
        title = {
            Text(
                text = if (initialGoal == null) "Define Financial Goal" else "Edit Financial Goal",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "GOAL CATEGORY PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.gold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GoalCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                val previousDefault = category.label
                                category = cat
                                if (initialGoal == null && (name.isBlank() || name == previousDefault)) {
                                    name = if (cat == GoalCategory.CUSTOM) "" else cat.label
                                }
                            },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("goal_cat_${cat.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        validationError = null
                    },
                    label = { Text("Goal name (e.g., Retirement, House Down Payment)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_editor_name")
                )

                Text(
                    text = "URGENCY PRIORITY",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.gold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GoalPriority.entries.forEach { option ->
                        val chipColor = when (option) {
                            GoalPriority.LOW -> tokens.ok
                            GoalPriority.MEDIUM -> tokens.gold
                            GoalPriority.HIGH -> tokens.crit
                        }
                        val chipSoft = when (option) {
                            GoalPriority.LOW -> tokens.okSoft
                            GoalPriority.MEDIUM -> tokens.warnSoft
                            GoalPriority.HIGH -> tokens.critSoft
                        }
                        FilterChip(
                            selected = priority == option,
                            onClick = { priority = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipSoft,
                                selectedLabelColor = chipColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("goal_priority_${option.name}")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = {
                            targetText = it.filter { ch -> ch.isDigit() || ch == '.' }
                            validationError = null
                        },
                        label = { Text("Target (${currency.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("goal_editor_target")
                    )
                    OutlinedTextField(
                        value = currentText,
                        onValueChange = {
                            currentText = it.filter { ch -> ch.isDigit() || ch == '.' }
                            validationError = null
                        },
                        label = { Text("Saved (${currency.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("goal_editor_current")
                    )
                }

                OutlinedTextField(
                    value = monthlyText,
                    onValueChange = { monthlyText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Planned monthly contribution (${currency.symbol}/mo)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_editor_monthly")
                )

                Text(
                    text = "TARGET DATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.muted
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("goal_editor_date_btn")
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = "Pick target date")
                    Spacer(Modifier.width(8.dp))
                    Text("Target: $dateLabel")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { targetDate = today.plusDays(14) },
                        label = { Text("+14d") }
                    )
                    listOf(2L, 5L, 10L, 20L).forEach { yrs ->
                        FilterChip(
                            selected = false,
                            onClick = { targetDate = today.plusYears(yrs) },
                            label = { Text("+${yrs}y") }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / account type (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_editor_notes")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DEADLINE REMINDER",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.gold
                        )
                        Text(
                            text = "Local notification before target date",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it },
                        modifier = Modifier.testTag("goal_editor_reminder_switch")
                    )
                }

                AnimatedVisibility(visible = reminderEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(7, 14, 30, 60, 90).forEach { days ->
                            FilterChip(
                                selected = reminderDaysBefore == days,
                                onClick = { reminderDaysBefore = days },
                                label = { Text("${days}d before") },
                                modifier = Modifier.testTag("goal_reminder_days_$days")
                            )
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.crit
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = targetText.toDoubleOrNull() ?: 0.0
                    val current = currentText.toDoubleOrNull() ?: 0.0
                    val monthly = monthlyText.toDoubleOrNull() ?: 0.0
                    when {
                        name.isBlank() -> validationError = "Please enter a goal name."
                        target <= 0.0 -> validationError = "Target amount must be greater than ${currency.symbol}0."
                        else -> onConfirm(
                            name,
                            category,
                            target,
                            current,
                            targetDate,
                            monthly,
                            notes,
                            reminderEnabled,
                            reminderDaysBefore,
                            priority
                        )
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("goal_editor_save_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accent,
                    contentColor = tokens.accentInk
                )
            ) {
                Text(if (initialGoal == null) "Save Goal" else "Update Goal")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )

    if (showDatePicker) {
        val initialMillis = targetDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            targetDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Set Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
