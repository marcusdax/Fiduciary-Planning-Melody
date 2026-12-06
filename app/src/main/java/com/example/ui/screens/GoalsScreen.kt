package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.engine.Formatters
import com.example.domain.model.FinancialGoal
import com.example.domain.model.GoalInvestmentTip
import com.example.domain.model.GoalPriority
import com.example.domain.model.TipPriority
import com.example.notifications.GoalReminderScheduler
import com.example.ui.components.DisclosureFooter
import com.example.ui.components.EtchedSectionHeader
import com.example.ui.components.GoalCircularProgressRing
import com.example.ui.components.GoalEditorDialog
import com.example.ui.components.GoalProgressBarChart
import com.example.ui.components.MachinedPlate
import com.example.ui.components.RecessedWell
import com.example.ui.components.SignalTone
import com.example.ui.components.SixMonthSavingsLineChart
import com.example.ui.components.StatusReadoutPill
import com.example.ui.state.FinancialGoalsViewModel
import com.example.ui.state.GoalsDataUiState
import com.example.ui.state.GoalsTipsUiState
import com.example.ui.theme.LocalAuctumTokens
import com.example.ui.theme.LocalPreferredCurrency
import java.time.LocalDate
import kotlin.math.roundToLong

@Composable
fun GoalsScreen(
    viewModel: FinancialGoalsViewModel,
    onOpenSettings: () -> Unit = {}
) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val context = LocalContext.current

    val goalsState by viewModel.goalsState.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val selectedGoalId by viewModel.selectedGoalId.collectAsStateWithLifecycle()
    val tipsState by viewModel.tipsState.collectAsStateWithLifecycle()
    val mutationError by viewModel.mutationError.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    var showEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<FinancialGoal?>(null) }
    var aiFocusNote by remember { mutableStateOf("") }

    var hasNotifPermission by remember {
        mutableStateOf(GoalReminderScheduler.hasNotificationPermission(context))
    }
    var pendingCheckAfterPermission by remember { mutableStateOf(false) }
    var reminderFeedback by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            GoalReminderScheduler.schedulePeriodicReminders(context)
            if (pendingCheckAfterPermission) {
                pendingCheckAfterPermission = false
                GoalReminderScheduler.triggerImmediateCheck(
                    context = context,
                    forceNotify = true,
                    isDemo = viewModel.isDemoMode
                )
                val count = goals.count { it.isDeadlineApproaching() }
                reminderFeedback = if (count > 0) {
                    "Notifications enabled. Dispatched local check for $count approaching ${if (count == 1) "goal" else "goals"}."
                } else {
                    "Notifications enabled. Background checks scheduled every 12 hours."
                }
            } else {
                reminderFeedback = "Local deadline notifications enabled."
            }
        } else {
            pendingCheckAfterPermission = false
            reminderFeedback = "Notification permission denied. Enable it in system settings to receive local deadline alerts."
        }
    }

    val totalTarget = remember(goals) { goals.sumOf { it.targetAmount } }
    val totalSaved = remember(goals) { goals.sumOf { it.currentAmount } }
    val overallPct = remember(totalSaved, totalTarget) {
        if (totalTarget <= 0.0) 0.0 else (totalSaved / totalTarget * 100.0).coerceIn(0.0, 100.0)
    }
    val approachingGoals = remember(goals) {
        goals.filter { it.isDeadlineApproaching() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("goals_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Summary & Primary Controls
        item(key = "hero_summary") {
            MachinedPlate(accentRim = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (viewModel.isDemoMode) {
                                "FINANCIAL GOALS · DEMO ACCOUNT (LOCAL)"
                            } else {
                                "FINANCIAL GOALS · CLOUD FIRESTORE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.gold
                        )
                        Text(
                            text = "Track targets & plan with Gemini",
                            style = MaterialTheme.typography.headlineSmall,
                            color = tokens.ink
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.wellHi,
                            border = BorderStroke(1.dp, tokens.rule),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("goals_currency_settings_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${currency.code} (${currency.symbol})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.gold
                                )
                            }
                        }
                        StatusReadoutPill(
                            label = "${goals.size} ${if (goals.size == 1) "goal" else "goals"}",
                            tone = SignalTone.ACCENT
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RecessedWell(
                        label = "Total Saved",
                        value = Formatters.money(totalSaved, currency = currency),
                        receipt = "of ${Formatters.money(totalTarget, currency = currency)} target",
                        modifier = Modifier.weight(1f),
                        valueColor = tokens.accent
                    )
                    RecessedWell(
                        label = "Overall Funded",
                        value = Formatters.pct(overallPct, 1),
                        receipt = "${Formatters.money((totalTarget - totalSaved).coerceAtLeast(0.0), currency = currency)} remaining",
                        modifier = Modifier.weight(1f),
                        valueColor = if (overallPct >= 100.0) tokens.ok else tokens.gold
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            editingGoal = null
                            showEditor = true
                        },
                        enabled = !isMutating,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("goals_add_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accent,
                            contentColor = tokens.accentInk
                        )
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Define Goal", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = { viewModel.generateInvestmentTips(userContextNote = aiFocusNote) },
                        enabled = goals.isNotEmpty() &&
                            tipsState !is GoalsTipsUiState.Loading &&
                            tipsState !is GoalsTipsUiState.Streaming,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("goals_generate_tips_button")
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Gemini Tips", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Mutation error banner (with smooth expand/collapse animation)
        item(key = "mutation_error_banner") {
            AnimatedVisibility(
                visible = mutationError != null,
                enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(180))
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.critSoft,
                    border = BorderStroke(1.dp, tokens.crit.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Firestore Save Error",
                            tint = tokens.crit
                        )
                        Text(
                            text = mutationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.ink,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = viewModel::dismissMutationError,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss error",
                                tint = tokens.ink2
                            )
                        }
                    }
                }
            }
        }

        // Visual Progress Bar Chart across all goals
        item(key = "bar_chart_section") {
            AnimatedVisibility(
                visible = goals.isNotEmpty(),
                enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
            ) {
                Column {
                    EtchedSectionHeader(
                        index = "01",
                        title = "Goal Progress Bar Chart",
                        subtitle = if (viewModel.isDemoMode) {
                            "Local demo account; tap a bar to focus."
                        } else {
                            "Synced live with Cloud Firestore; tap a bar to focus."
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    MachinedPlate(modifier = Modifier.animateContentSize()) {
                        GoalProgressBarChart(
                            goals = goals,
                            selectedGoalId = selectedGoalId,
                            onSelectGoal = { viewModel.selectGoal(it) }
                        )
                    }
                }
            }
        }

        // 6-Month Savings Progress vs. Target Line Chart
        item(key = "line_chart_section") {
            AnimatedVisibility(
                visible = goals.isNotEmpty(),
                enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
            ) {
                Column {
                    EtchedSectionHeader(
                        index = "02",
                        title = "6-Month Savings vs. Target",
                        subtitle = "Monthly savings trajectory compared against required target pace."
                    )
                    Spacer(Modifier.height(10.dp))
                    MachinedPlate(modifier = Modifier.animateContentSize()) {
                        SixMonthSavingsLineChart(goals = goals)
                    }
                }
            }
        }

        // Individual Goals with Circular Progress Rings + Manual Progress Input
        item(key = "goals_section_header") {
            EtchedSectionHeader(
                index = "03",
                title = "Defined Financial Goals",
                subtitle = if (viewModel.isDemoMode) {
                    "Adjust saved amounts on any demo goal; exit demo anytime to sign in with Google."
                } else {
                    "Adjust saved amounts directly on any goal; changes sync across sessions."
                }
            )
        }

        when (val state = goalsState) {
            is GoalsDataUiState.Loading -> {
                item(key = "goals_loading_card") {
                    MachinedPlate {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = tokens.accent
                            )
                            Text(
                                text = "Syncing your financial goals from Cloud Firestore...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.ink2
                            )
                        }
                    }
                }
            }

            is GoalsDataUiState.Error -> {
                item(key = "goals_error_card") {
                    MachinedPlate {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "Firestore Error",
                                    tint = tokens.crit
                                )
                                Text(
                                    text = "Unable to sync goals",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.crit
                                )
                            }
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.ink2
                            )
                            OutlinedButton(
                                onClick = viewModel::retryObserveGoals,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Retry Sync")
                            }
                        }
                    }
                }
            }

            is GoalsDataUiState.Success -> {
                if (state.goals.isEmpty()) {
                    item(key = "goals_empty_card") {
                        MachinedPlate {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Flag,
                                    contentDescription = "No financial goals yet",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "No financial goals defined yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.ink
                                )
                                Text(
                                    text = "Add goals like Retirement or House Down Payment with target amounts and dates to sync progress to Firestore and receive deadline reminders.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.muted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            editingGoal = null
                                            showEditor = true
                                        },
                                        enabled = !isMutating,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = tokens.accent,
                                            contentColor = tokens.accentInk
                                        )
                                    ) {
                                        Text("Add First Goal")
                                    }
                                    OutlinedButton(
                                        onClick = viewModel::loadStarterGoals,
                                        enabled = !isMutating,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("load_sample_goals_button")
                                    ) {
                                        Text("Load Sample Goals")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(state.goals, key = { it.id }) { goal ->
                        GoalProgressCard(
                            goal = goal,
                            isSelected = goal.id == selectedGoalId,
                            isAiBusy = tipsState is GoalsTipsUiState.Loading ||
                                tipsState is GoalsTipsUiState.Streaming,
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(durationMillis = 280),
                                fadeOutSpec = tween(durationMillis = 220),
                                placementSpec = spring(
                                    dampingRatio = 0.85f,
                                    stiffness = 360f
                                )
                            ),
                            onManualAmountCommit = { amount ->
                                viewModel.updateGoalCurrentAmount(goal.id, amount)
                            },
                            onQuickAdd = { delta ->
                                viewModel.incrementGoalProgress(goal.id, delta)
                            },
                            onEdit = {
                                editingGoal = goal
                                showEditor = true
                            },
                            onDelete = { viewModel.deleteGoal(goal.id) },
                            onAskGeminiForGoal = {
                                viewModel.selectGoal(goal.id)
                                viewModel.generateInvestmentTips(
                                    focusGoalId = goal.id,
                                    userContextNote = aiFocusNote
                                )
                            }
                        )
                    }
                }
            }
        }

        // Local Deadline Reminder Scheduler Section
        item(key = "deadline_reminders_section") {
            EtchedSectionHeader(
                index = "04",
                title = "Deadline Reminder Schedule",
                subtitle = "Local WorkManager checks alert you when a goal's target date is approaching."
            )
            Spacer(Modifier.height(10.dp))
            GoalRemindersCard(
                hasPermission = hasNotifPermission,
                approachingCount = approachingGoals.size,
                feedback = reminderFeedback,
                onRequestPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onCheckNow = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                        pendingCheckAfterPermission = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        GoalReminderScheduler.triggerImmediateCheck(
                            context = context,
                            forceNotify = true,
                            isDemo = viewModel.isDemoMode
                        )
                        reminderFeedback = if (approachingGoals.isNotEmpty()) {
                            "Local notification dispatched for ${approachingGoals.size} approaching ${if (approachingGoals.size == 1) "goal" else "goals"}."
                        } else {
                            "Checked all goals: none are within their reminder lead window right now."
                        }
                    }
                }
            )
        }

        // Gemini Personalized Investment Planning Tips Section
        item(key = "gemini_tips_section") {
            EtchedSectionHeader(
                index = "05",
                title = "Gemini Investment Planning Tips",
                subtitle = "Personalized educational strategies aligned to your goal targets and dates."
            )
            Spacer(Modifier.height(10.dp))
            GeminiInvestmentTipsSection(
                goalsEmpty = goals.isEmpty(),
                tipsState = tipsState,
                focusNote = aiFocusNote,
                onFocusNoteChange = { aiFocusNote = it },
                onGenerateAll = { viewModel.generateInvestmentTips(userContextNote = aiFocusNote) },
                onRetry = viewModel::retryLastTipsRequest
            )
        }

        item(key = "disclosure_footer") {
            DisclosureFooter(stringResource(R.string.disclosure_banner))
        }
    }

    if (showEditor) {
        GoalEditorDialog(
            initialGoal = editingGoal,
            onDismiss = { showEditor = false },
            onConfirm = { name, category, target, current, date, monthly, notes, reminderEnabled, reminderDaysBefore, priority ->
                val currentEditing = editingGoal
                if (currentEditing == null) {
                    viewModel.addGoal(
                        name = name,
                        category = category,
                        targetAmount = target,
                        currentAmount = current,
                        targetDate = date,
                        monthlyContribution = monthly,
                        notes = notes,
                        reminderEnabled = reminderEnabled,
                        reminderDaysBefore = reminderDaysBefore,
                        priority = priority
                    )
                } else {
                    viewModel.updateGoal(
                        goalId = currentEditing.id,
                        name = name,
                        category = category,
                        targetAmount = target,
                        currentAmount = current,
                        targetDate = date,
                        monthlyContribution = monthly,
                        notes = notes,
                        reminderEnabled = reminderEnabled,
                        reminderDaysBefore = reminderDaysBefore,
                        priority = priority
                    )
                }
                showEditor = false
            }
        )
    }
}

@Composable
private fun GoalRemindersCard(
    hasPermission: Boolean,
    approachingCount: Int,
    feedback: String?,
    onRequestPermission: () -> Unit,
    onCheckNow: () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    MachinedPlate(
        accentRim = approachingCount > 0,
        modifier = Modifier
            .animateContentSize()
            .testTag("goal_reminders_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (hasPermission) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsOff,
                    contentDescription = "Goal deadline notifications",
                    tint = if (approachingCount > 0) tokens.gold else tokens.accent
                )
                Column {
                    Text(
                        text = if (approachingCount > 0) {
                            "$approachingCount ${if (approachingCount == 1) "goal deadline" else "goal deadlines"} approaching"
                        } else {
                            "Background checks active (12h)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.ink
                    )
                    Text(
                        text = "Configure alert lead time (7–90 days) inside any goal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.muted
                    )
                }
            }
            StatusReadoutPill(
                label = if (hasPermission) "Alerts Ready" else "Allow Alerts",
                tone = if (hasPermission) SignalTone.OK else SignalTone.WARN
            )
        }

        AnimatedVisibility(visible = feedback != null) {
            Column {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = tokens.wellHi,
                    border = BorderStroke(1.dp, tokens.rule),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = feedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.ink2,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("enable_notifications_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accent,
                        contentColor = tokens.accentInk
                    )
                ) {
                    Text("Enable Alerts", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            OutlinedButton(
                onClick = onCheckNow,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("check_deadlines_now_button")
            ) {
                Text("Check Deadlines Now", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun GoalProgressCard(
    goal: FinancialGoal,
    isSelected: Boolean,
    isAiBusy: Boolean,
    modifier: Modifier = Modifier,
    onManualAmountCommit: (Double) -> Unit,
    onQuickAdd: (Double) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAskGeminiForGoal: () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    val today = remember { LocalDate.now() }
    val monthsLeft = remember(goal.targetDate) { goal.monthsRemaining(today) }
    val daysLeft = remember(goal.targetDate) { goal.daysRemaining(today) }
    val approaching = remember(goal, today) { goal.isDeadlineApproaching(today) }
    val requiredPace = remember(goal.targetAmount, goal.currentAmount, goal.targetDate) {
        goal.requiredMonthlyPace(today)
    }
    val funded = goal.isGoalFunded()
    val onPace = goal.isOnPace(today)

    var manualText by remember(goal.id) {
        mutableStateOf(goal.currentAmount.roundToLong().toString())
    }
    LaunchedEffect(goal.currentAmount) {
        val currentRounded = goal.currentAmount.roundToLong().toString()
        if (manualText.toDoubleOrNull()?.roundToLong() != goal.currentAmount.roundToLong()) {
            manualText = currentRounded
        }
    }

    MachinedPlate(
        accentRim = isSelected || approaching,
        modifier = modifier
            .animateContentSize()
            .testTag("goal_card_${goal.id}")
    ) {
        // Top row: Circular progress ring + Metadata
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GoalCircularProgressRing(
                progressFraction = goal.progressFraction,
                progressPercent = goal.progressPercent,
                isFunded = funded,
                isOnPace = onPace
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = goal.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GoalPriorityChip(
                            priority = goal.priority,
                            modifier = Modifier.testTag("goal_priority_chip_${goal.id}")
                        )
                        StatusReadoutPill(
                            label = when {
                                funded -> "Funded"
                                approaching -> "Due in ${daysLeft.coerceAtLeast(0L)}d"
                                onPace -> "On Pace"
                                else -> "Boost Pace"
                            },
                            tone = when {
                                funded -> SignalTone.OK
                                approaching -> SignalTone.WARN
                                onPace -> SignalTone.ACCENT
                                else -> SignalTone.WARN
                            }
                        )
                    }
                }

                Text(
                    text = goal.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.ink
                )

                Text(
                    text = "${Formatters.money(goal.currentAmount, currency = currency)} of ${Formatters.money(goal.targetAmount, currency = currency)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.ink2
                )

                val reminderBadge = if (goal.reminderEnabled) {
                    "Alert ${goal.reminderDaysBefore}d before"
                } else {
                    "Alerts off"
                }
                Text(
                    text = "Target: ${goal.formattedTargetDate()} · $monthsLeft mo left · $reminderBadge",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Pace & remaining summary strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(tokens.wellHi)
                .border(1.dp, tokens.rule, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("REMAINING", style = MaterialTheme.typography.labelSmall, color = tokens.faint)
                Text(
                    text = Formatters.money(goal.remainingAmount, currency = currency),
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.ink
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("PACE NEEDED / PLANNED", style = MaterialTheme.typography.labelSmall, color = tokens.faint)
                Text(
                    text = "${Formatters.money(requiredPace, currency = currency)}/mo · Plan ${Formatters.money(goal.monthlyContribution, currency = currency)}/mo",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (onPace) tokens.ok else tokens.gold
                )
            }
        }

        if (goal.notes.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = goal.notes,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.muted
            )
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = tokens.rule)
        Spacer(Modifier.height(10.dp))

        // Linked Manual Progress Input
        Text(
            text = "MANUAL PROGRESS INPUT",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.muted
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = manualText,
                onValueChange = { manualText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Saved amount (${currency.symbol})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("goal_manual_input_${goal.id}")
            )
            Button(
                onClick = {
                    val parsed = manualText.toDoubleOrNull()
                    if (parsed != null) {
                        onManualAmountCommit(parsed)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("goal_manual_apply_${goal.id}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accent,
                    contentColor = tokens.accentInk
                )
            ) {
                Text("Update")
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onQuickAdd(500.0) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("goal_add_500_${goal.id}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text("+${currency.symbol}500")
                }
                OutlinedButton(
                    onClick = { onQuickAdd(2_500.0) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("goal_add_2500_${goal.id}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text("+${currency.symbol}2.5k")
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onAskGeminiForGoal,
                    enabled = !isAiBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("goal_tip_btn_${goal.id}")
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = "Get Gemini tip for ${goal.name}",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Tip")
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("goal_edit_btn_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit ${goal.name}",
                        tint = tokens.ink2
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("goal_delete_btn_${goal.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete ${goal.name}",
                        tint = tokens.crit
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalPriorityChip(
    priority: GoalPriority,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAuctumTokens.current
    val (bgColor, textColor) = when (priority) {
        GoalPriority.HIGH -> tokens.critSoft to tokens.crit
        GoalPriority.MEDIUM -> tokens.warnSoft to tokens.gold
        GoalPriority.LOW -> tokens.okSoft to tokens.ok
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Text(
            text = "${priority.label.uppercase()} PRIORITY",
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun GeminiInvestmentTipsSection(
    goalsEmpty: Boolean,
    tipsState: GoalsTipsUiState,
    focusNote: String,
    onFocusNoteChange: (String) -> Unit,
    onGenerateAll: () -> Unit,
    onRetry: () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val isBusy = tipsState is GoalsTipsUiState.Loading || tipsState is GoalsTipsUiState.Streaming

    MachinedPlate(accentRim = tipsState is GoalsTipsUiState.Success) {
        OutlinedTextField(
            value = focusNote,
            onValueChange = onFocusNoteChange,
            label = { Text("Optional focus or risk preference (e.g., tax-efficient growth)") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("goals_ai_context_input")
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onGenerateAll,
            enabled = !goalsEmpty && !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("goals_ai_submit_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = tokens.accent,
                contentColor = tokens.accentInk
            )
        ) {
            Icon(
                imageVector = if (tipsState is GoalsTipsUiState.Success) Icons.Outlined.Refresh else Icons.Filled.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (tipsState is GoalsTipsUiState.Success) {
                    "Refresh Personalized Investment Tips"
                } else {
                    "Generate Personalized Investment Tips"
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        when (tipsState) {
            is GoalsTipsUiState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.wellHi,
                    border = BorderStroke(1.dp, tokens.rule),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                            contentDescription = null,
                            tint = tokens.accent
                        )
                        Text(
                            text = "Tap Generate to have Gemini analyze your goal targets, current progress, and time horizons into tailored educational investment planning tips.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                }
            }

            is GoalsTipsUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(tokens.wellHi)
                        .border(1.dp, tokens.rule, RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = tokens.accent
                    )
                    Text(
                        text = "Analyzing your financial goals and target dates with Gemini...",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.ink2
                    )
                }
            }

            is GoalsTipsUiState.Streaming -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(tokens.wellHi)
                        .border(1.dp, tokens.rule, RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = tokens.accent
                    )
                    Text(
                        text = "Streaming personalized investment plan (${tipsState.streamedChars} chars)...",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.ink2
                    )
                }
            }

            is GoalsTipsUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.critSoft,
                    border = BorderStroke(1.dp, tokens.crit.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goals_ai_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Gemini Error",
                                tint = tokens.crit
                            )
                            Text(
                                text = if (
                                    tipsState.message.contains("credit", ignoreCase = true) ||
                                    tipsState.message.contains("billing", ignoreCase = true)
                                ) {
                                    "Gemini Credits Depleted"
                                } else {
                                    "Unable to Generate Tips"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.crit
                            )
                        }
                        Text(
                            text = tipsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.ink
                        )
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Retry Request", color = tokens.accent)
                        }
                    }
                }
            }

            is GoalsTipsUiState.Success -> {
                AnimatedVisibility(visible = true) {
                    Column(
                        modifier = Modifier.testTag("goals_ai_success_panel"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PORTFOLIO SYNTHESIS",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.gold
                            )
                            Text(
                                text = tipsState.plan.modelUsed,
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.faint
                            )
                        }
                        Text(
                            text = tipsState.plan.portfolioSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.ink
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.wellHi,
                            border = BorderStroke(1.dp, tokens.gold.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "HORIZON & LIQUIDITY BALANCE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.gold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = tipsState.plan.allocationNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.ink2
                                )
                            }
                        }

                        tipsState.plan.tips.forEach { tip ->
                            GoalTipItemCard(tip = tip)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalTipItemCard(tip: GoalInvestmentTip) {
    val tokens = LocalAuctumTokens.current
    val tone = when (tip.priority) {
        TipPriority.HIGH -> SignalTone.WARN
        TipPriority.MEDIUM -> SignalTone.ACCENT
        TipPriority.ON_TRACK -> SignalTone.OK
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tokens.wellHi,
        border = BorderStroke(1.dp, tokens.rule),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tip.goalName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                StatusReadoutPill(label = tip.priority.label, tone = tone)
            }
            Text(
                text = tip.headline,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.ink
            )
            Text(
                text = tip.recommendation,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.ink2
            )
            Text(
                text = "Illustrative vehicle: ${tip.suggestedVehicle}",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.gold
            )
        }
    }
}
