package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AdherenceEvent
import com.example.data.PriorityTier
import com.example.data.TaskCategory
import com.example.data.isCurrentlyQuietHours
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DechBadge
import com.example.ui.components.DechCard
import com.example.ui.components.DechChip
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechScreenHeader
import com.example.ui.components.DechSecondaryButton
import com.example.ui.components.DechSectionTitle
import com.example.ui.theme.MonoFontFamily

@Composable
fun AlertsScreen(
    viewModel: DayToDechViewModel,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()

    var showNewForm by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var timeInput by remember { mutableStateOf("09:00") }
    var selectedCategory by remember { mutableStateOf(TaskCategory.HEALTH) }
    var selectedTier by remember { mutableStateOf(PriorityTier.IMPORTANT) }
    var skipTarget by remember { mutableStateOf<AdherenceEvent?>(null) }
    var skipReason by remember { mutableStateOf("") }

    val pendingEvents = remember(events) { events.filter { it.choice.isNullOrBlank() } }
    val resolvedEvents = remember(events) { events.filter { !it.choice.isNullOrBlank() }.take(8) }
    val quietNow = profile?.let {
        isCurrentlyQuietHours(it.quietHoursEnabled, it.quietHoursStart, it.quietHoursEnd)
    } ?: false

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("alerts_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DechScreenHeader(
                eyebrow = "Escalating Check-Ins",
                title = "Alerts",
                subtitle = "${pendingEvents.size} due now · ${reminders.count { it.enabled }} active schedules.",
                trailing = {
                    IconButton(
                        onClick = { showNewForm = !showNewForm },
                        modifier = Modifier.testTag("toggle_new_reminder_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "New reminder")
                    }
                },
            )
        }

        // Quiet hours status strip
        item {
            DechCard(
                tone = if (quietNow) "warning" else "default",
                contentPadding = 16.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Bedtime, contentDescription = null)
                        Column {
                            Text(
                                text = if (quietNow) "Quiet Hours Active" else "Standard Alerting",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = if (profile?.quietHoursEnabled == true) {
                                    "${profile?.quietHoursStart}–${profile?.quietHoursEnd} · Critical bypass ${if (profile?.criticalBypass == true) "ON" else "OFF"}"
                                } else {
                                    "All tiers deliver immediately."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    DechBadge(
                        label = if (quietNow) "Muted" else "Live",
                        tone = if (quietNow) "warning" else "success",
                    )
                }
            }
        }

        // Collapsible new reminder form
        item {
            AnimatedVisibility(visible = showNewForm) {
                DechCard {
                    DechSectionTitle(title = "New Reminder")
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Reminder title") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_title_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = timeInput,
                        onValueChange = { timeInput = it },
                        label = { Text("Time (HH:mm)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TaskCategory.entries.forEach { cat ->
                            DechChip(
                                label = cat.label.substringBefore(" &"),
                                selected = selectedCategory == cat,
                                dotColor = Color(cat.colorHex),
                                onClick = { selectedCategory = cat },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PriorityTier.entries.forEach { tier ->
                            DechChip(
                                label = tier.label,
                                selected = selectedTier == tier,
                                onClick = { selectedTier = tier },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    DechPrimaryButton(
                        text = "Create Reminder",
                        enabled = titleInput.isNotBlank(),
                        onClick = {
                            viewModel.addReminder(titleInput.trim(), selectedCategory, selectedTier, timeInput.ifBlank { "09:00" })
                            titleInput = ""
                            showNewForm = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_reminder_button"),
                    )
                }
            }
        }

        // Pending Alerts
        if (pendingEvents.isNotEmpty()) {
            item {
                DechSectionTitle(
                    title = "Due Now (${pendingEvents.size})",
                    leading = {
                        Icon(
                            Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
            items(pendingEvents, key = { it.id }) { ev ->
                val stageTone = when {
                    ev.escalationLevel >= 2 -> "critical"
                    ev.escalationLevel == 1 -> "warning"
                    else -> "primary"
                }
                DechCard(tone = stageTone, contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(ev.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        DechBadge(
                            label = if (ev.escalationLevel >= 2) "Caregiver" else "Stage ${ev.escalationLevel}",
                            tone = stageTone,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${ev.category.uppercase()} · ${ev.tier.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DechPrimaryButton(
                            text = "Done",
                            onClick = { viewModel.resolveAlert(ev, "done") },
                        )
                        DechSecondaryButton(
                            text = "Snooze 15m",
                            onClick = { viewModel.resolveAlert(ev, "snooze") },
                        )
                        DechSecondaryButton(
                            text = "Skip",
                            onClick = { skipTarget = ev },
                        )
                        if (ev.escalationLevel < 2) {
                            DechSecondaryButton(
                                text = "Escalate",
                                onClick = { viewModel.escalateAlert(ev) },
                            )
                        }
                    }
                }
            }
        }

        // Scheduled Reminders
        item {
            DechSectionTitle(title = "Schedules")
        }
        items(reminders, key = { it.id }) { rem ->
            DechCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rem.title, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                rem.time,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            DechBadge(
                                label = rem.tier,
                                tone = if (rem.tier == "critical") "critical" else "neutral",
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.triggerReminderNow(rem) }) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Trigger ${rem.title} now")
                        }
                        Switch(
                            checked = rem.enabled,
                            onCheckedChange = { viewModel.toggleReminder(rem) },
                        )
                    }
                }
            }
        }

        if (resolvedEvents.isNotEmpty()) {
            item {
                DechSectionTitle(title = "Recent Activity")
            }
            items(resolvedEvents, key = { "res_${it.id}" }) { ev ->
                DechCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ev.title, style = MaterialTheme.typography.bodyMedium)
                            if (!ev.reason.isNullOrBlank()) {
                                Text(
                                    "Reason: ${ev.reason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        DechBadge(
                            label = ev.choice.orEmpty(),
                            tone = if (ev.choice == "done") "success" else "neutral",
                        )
                    }
                }
            }
        }
    }

    skipTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { skipTarget = null },
            title = { Text("Skip Alert") },
            text = {
                OutlinedTextField(
                    value = skipReason,
                    onValueChange = { skipReason = it },
                    label = { Text("Reason (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                DechPrimaryButton(
                    text = "Confirm Skip",
                    onClick = {
                        viewModel.resolveAlert(target, "skip", skipReason.ifBlank { null })
                        skipReason = ""
                        skipTarget = null
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { skipTarget = null }) { Text("Cancel") }
            },
        )
    }
}
