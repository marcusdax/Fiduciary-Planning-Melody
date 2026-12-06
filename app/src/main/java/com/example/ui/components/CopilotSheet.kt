package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AgentChatMessage
import com.example.ai.AgentPersonaCatalog
import com.example.ai.AgentRequestState
import com.example.ui.state.FiduciaryViewModel
import com.example.ui.theme.LocalAuctumTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopilotSheet(
    viewModel: FiduciaryViewModel,
    onDismiss: () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val currentDest by viewModel.currentDestination.collectAsStateWithLifecycle()
    val agentState by viewModel.agentState.collectAsStateWithLifecycle()
    val messages by viewModel.agentMessages.collectAsStateWithLifecycle()
    val savedPersona by viewModel.agentPersona.collectAsStateWithLifecycle()
    val autoApply by viewModel.agentAutoApply.collectAsStateWithLifecycle()

    val effectivePersona = savedPersona?.takeIf { it.isNotBlank() }
        ?: AgentPersonaCatalog.DEFAULT_PERSONA
    var showPersonaEditor by remember { mutableStateOf(false) }
    var personaDraft by remember(effectivePersona) { mutableStateOf(effectivePersona) }
    var promptInput by remember { mutableStateOf("") }
    var lastFailedPrompt by remember { mutableStateOf("") }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val quickPrompts = remember(currentDest) { AgentPersonaCatalog.quickPromptsFor(currentDest) }

    LaunchedEffect(messages.size, agentState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.paper2,
        contentColor = tokens.ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Gemini Copilot",
                        tint = tokens.accent
                    )
                    Column {
                        Text(
                            text = "Fiduciary Copilot",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.ink
                        )
                        Text(
                            text = "Viewing: ${currentDest.label} · Educates & automates",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.muted
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showPersonaEditor = !showPersonaEditor },
                        modifier = Modifier.testTag("copilot_persona_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit agent persona",
                            tint = if (showPersonaEditor) tokens.accent else tokens.ink2
                        )
                    }
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearAgentConversation() },
                            modifier = Modifier.testTag("copilot_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Clear conversation",
                                tint = tokens.muted
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("copilot_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Copilot",
                            tint = tokens.muted
                        )
                    }
                }
            }

            // Automation policy row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = tokens.gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Auto-apply UI automations",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.ink2
                    )
                }
                Switch(
                    checked = autoApply,
                    onCheckedChange = { viewModel.setAgentAutoApply(it) },
                    modifier = Modifier.testTag("copilot_auto_apply_switch")
                )
            }

            // Collapsible Persona Editor
            AnimatedVisibility(visible = showPersonaEditor) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.wellHi,
                    border = BorderStroke(1.dp, tokens.rule),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "AGENT PERSONA SPECIFICATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.gold
                        )
                        Text(
                            text = "Paste your Google Doc persona rules or tailor how Gemini educates and automates actions across workspaces.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                        OutlinedTextField(
                            value = personaDraft,
                            onValueChange = { personaDraft = it },
                            minLines = 4,
                            maxLines = 7,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("copilot_persona_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.accent,
                                unfocusedBorderColor = tokens.rule,
                                focusedTextColor = tokens.ink,
                                unfocusedTextColor = tokens.ink
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.resetAgentPersona()
                                    personaDraft = AgentPersonaCatalog.DEFAULT_PERSONA
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Reset Default")
                            }
                            Button(
                                onClick = {
                                    viewModel.saveAgentPersona(personaDraft)
                                    showPersonaEditor = false
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("copilot_save_persona_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.accent,
                                    contentColor = tokens.accentInk
                                )
                            ) {
                                Text("Save Persona")
                            }
                        }
                    }
                }
            }

            // Page-aware Quick Prompts
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(quickPrompts) { suggestion ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = tokens.wellHi,
                        border = BorderStroke(1.dp, tokens.rule),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(
                                enabled = agentState !is AgentRequestState.Loading &&
                                    agentState !is AgentRequestState.Streaming
                            ) {
                                lastFailedPrompt = suggestion
                                viewModel.askCopilot(suggestion)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.ink2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = tokens.rule, thickness = 1.dp)

            // Conversation feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.wellHi,
                            border = BorderStroke(1.dp, tokens.rule),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.School,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Page-Aware Educator & Automation",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.ink
                                    )
                                }
                                Text(
                                    text = "Ask what any metric, formula, or chart on ${currentDest.label} means — or tell Copilot to switch tabs, adjust household sliders, toggle renovation levers, run tax/horizon comparisons, or trigger Advisor Monte Carlo stress tests.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.muted
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    CopilotMessageBubble(
                        message = msg,
                        onApplyActions = { viewModel.applyActionsForMessage(msg.id) }
                    )
                }

                when (val s = agentState) {
                    is AgentRequestState.Loading -> {
                        item {
                            StreamingStatusRow(text = "Gemini is reading ${currentDest.label} context...")
                        }
                    }
                    is AgentRequestState.Streaming -> {
                        item {
                            StreamingStatusRow(text = "Streaming structured response (${s.streamedChars} chars)...")
                        }
                    }
                    is AgentRequestState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.critSoft,
                                border = BorderStroke(1.dp, tokens.crit.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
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
                                            contentDescription = "Error",
                                            tint = tokens.crit
                                        )
                                        Text(
                                            text = "Gemini Request Error",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tokens.crit
                                        )
                                    }
                                    Text(
                                        text = s.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.ink
                                    )
                                    if (lastFailedPrompt.isNotBlank()) {
                                        TextButton(
                                            onClick = { viewModel.askCopilot(lastFailedPrompt) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Retry Last Request", color = tokens.accent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isBusy = agentState is AgentRequestState.Loading ||
                    agentState is AgentRequestState.Streaming
                OutlinedTextField(
                    value = promptInput,
                    onValueChange = { promptInput = it },
                    placeholder = {
                        Text(
                            text = "Ask about ${currentDest.label} or automate a feature...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = false,
                    maxLines = 3,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copilot_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.accent,
                        unfocusedBorderColor = tokens.rule,
                        focusedTextColor = tokens.ink,
                        unfocusedTextColor = tokens.ink
                    )
                )
                FilledIconButton(
                    onClick = {
                        val toSend = promptInput.trim()
                        if (toSend.isNotEmpty()) {
                            lastFailedPrompt = toSend
                            promptInput = ""
                            viewModel.askCopilot(toSend)
                        }
                    },
                    enabled = !isBusy && promptInput.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("copilot_send_button"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = tokens.accent,
                        contentColor = tokens.accentInk
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send to Gemini"
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingStatusRow(text: String) {
    val tokens = LocalAuctumTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(tokens.wellHi)
            .border(1.dp, tokens.rule, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = tokens.accent
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.muted
        )
    }
}

@Composable
private fun CopilotMessageBubble(
    message: AgentChatMessage,
    onApplyActions: () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = tokens.accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(0.86f)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.ink,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.wellHi,
            border = BorderStroke(1.dp, tokens.rule),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FIDUCIARY COPILOT",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accent
                    )
                    message.modelUsed?.let { model ->
                        Text(
                            text = model,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.faint
                        )
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.ink
                )

                message.teachingPoint?.let { tip ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.paper2,
                        border = BorderStroke(1.dp, tokens.gold.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = tokens.gold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                if (message.actions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (message.applied) {
                                "AUTOMATED (${message.appliedActionCount}/${message.actions.size} APPLIED)"
                            } else {
                                "PROPOSED AUTOMATIONS (${message.actions.size})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.applied) tokens.ok else tokens.gold
                        )
                        message.actions.forEach { action ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (message.applied) Icons.Filled.CheckCircle else Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = if (message.applied) tokens.ok else tokens.gold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = action.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.ink2
                                )
                            }
                        }
                        if (!message.applied) {
                            Button(
                                onClick = onApplyActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("copilot_apply_actions_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.accent,
                                    contentColor = tokens.accentInk
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Apply ${message.actions.size} Action(s)")
                            }
                        }
                    }
                }
            }
        }
    }
}
