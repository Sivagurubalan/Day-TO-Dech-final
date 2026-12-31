package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EmailAuditEntry
import com.example.data.EmailAutomationSettings
import com.example.data.EmailMessage
import com.example.data.GmailAccountStatus
import com.example.data.GmailSyncPhase
import com.example.data.GmailSyncState
import com.example.data.formatShortDateTime
import com.example.ui.components.DechBadge
import com.example.ui.components.DechCard
import com.example.ui.components.DechChip
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechSecondaryButton
import com.example.ui.components.DechSectionTitle
import com.example.ui.theme.MonoFontFamily
import java.util.Date

@Composable
fun GmailConnectAndSyncCard(
    syncState: GmailSyncState,
    isBusy: Boolean,
    onConnectGmail: () -> Unit,
    onSyncNow: (mode: String) -> Unit,
    onDisconnectAccount: (email: String, deleteData: Boolean) -> Unit,
    onOpenManualTokenDialog: () -> Unit,
) {
    var confirmDisconnectEmail by remember { mutableStateOf<String?>(null) }
    val progress = if (syncState.totalDiscovered > 0) {
        (syncState.processedCount.toFloat() / syncState.totalDiscovered.toFloat()).coerceIn(0f, 1f)
    } else 0f

    DechCard(contentPadding = 16.dp) {
        DechSectionTitle(
            title = "Gmail Synchronisation",
            leading = {
                Icon(
                    imageVector = if (syncState.connected) Icons.Outlined.CloudDone else Icons.Outlined.MailOutline,
                    contentDescription = null,
                    tint = if (syncState.connected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailing = {
                val badgeTone = when (syncState.phase) {
                    GmailSyncPhase.ERROR -> "critical"
                    GmailSyncPhase.PAUSED -> "warning"
                    GmailSyncPhase.SCANNING, GmailSyncPhase.DISCOVERING -> "primary"
                    GmailSyncPhase.MONITORING -> "success"
                    GmailSyncPhase.IDLE -> "neutral"
                }
                DechBadge(label = syncState.phase.label, tone = badgeTone)
            },
        )

        if (syncState.accounts.isEmpty() && !syncState.connected) {
            Text(
                text = "Connect your real Google account via official OAuth 2.0 (minimum scope: gmail.modify) to scan your full mailbox, create AI ORGANISATION labels, and monitor new mail automatically. Passwords are never requested.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            DechPrimaryButton(
                text = if (isBusy) "Connecting…" else "Connect Gmail Account",
                enabled = !isBusy,
                onClick = onConnectGmail,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("connect_gmail_account_button"),
            )
            TextButton(
                onClick = onOpenManualTokenDialog,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Use OAuth Token")
            }
        } else {
            // Connected accounts list (multi-account support)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                syncState.accounts.forEach { acct ->
                    val statusTone = when (acct.status) {
                        GmailAccountStatus.CONNECTED -> "success"
                        GmailAccountStatus.EXPIRED, GmailAccountStatus.REVOKED -> "warning"
                        GmailAccountStatus.ERROR -> "critical"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acct.email,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    DechBadge(label = acct.status.label, tone = statusTone)
                                    acct.lastSyncTime?.let {
                                        Text("Last: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (acct.status != GmailAccountStatus.CONNECTED) {
                                    IconButton(onClick = onConnectGmail) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = "Reconnect Gmail")
                                    }
                                }
                                IconButton(onClick = { confirmDisconnectEmail = acct.email }) {
                                    Icon(Icons.Outlined.LinkOff, contentDescription = "Disconnect Gmail")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Real backend progress counters
            if (syncState.totalDiscovered > 0 || syncState.processedCount > 0) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SyncMetricCol("Discovered", "${syncState.totalDiscovered}")
                    SyncMetricCol("Processed", "${syncState.processedCount}")
                    SyncMetricCol("Categorised", "${syncState.categorizedCount}")
                    SyncMetricCol("Remaining", "${syncState.remainingCount}")
                }
                Spacer(Modifier.height(6.dp))
            }

            Text(
                text = syncState.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (syncState.phase == GmailSyncPhase.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!syncState.errorReport.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(
                        text = syncState.errorReport,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DechPrimaryButton(
                    text = if (isBusy) "Syncing…" else if (syncState.hasMorePages) "Continue Scan" else "Sync Now",
                    enabled = !isBusy,
                    onClick = { onSyncNow(if (syncState.hasMorePages) "full_scan" else "incremental") },
                    modifier = Modifier.weight(1f),
                )
                if (syncState.failedCount > 0) {
                    DechSecondaryButton(
                        text = "Retry (${syncState.failedCount})",
                        enabled = !isBusy,
                        onClick = { onSyncNow("retry_failed") },
                    )
                } else {
                    DechSecondaryButton(
                        text = "+ Account",
                        enabled = !isBusy,
                        onClick = onConnectGmail,
                    )
                }
            }
        }
    }

    confirmDisconnectEmail?.let { targetEmail ->
        AlertDialog(
            onDismissRequest = { confirmDisconnectEmail = null },
            title = { Text("Disconnect Gmail?") },
            text = {
                Text(
                    "Disconnect $targetEmail and revoke its OAuth access token? You can keep already synced metadata or delete all synced messages for this account.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDisconnectAccount(targetEmail, true)
                        confirmDisconnectEmail = null
                    },
                ) { Text("Revoke & Delete Data", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            onDisconnectAccount(targetEmail, false)
                            confirmDisconnectEmail = null
                        },
                    ) { Text("Revoke Only") }
                    TextButton(onClick = { confirmDisconnectEmail = null }) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
private fun SyncMetricCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SmartEmailSearchCard(
    query: String,
    translatedQuery: String?,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
) {
    val quickQueries = listOf(
        "Bank statements this year",
        "University emails",
        "Pending order confirmations",
        "Invoices and receipts",
        "Travel bookings",
        "Important this week",
    )
    DechCard(contentPadding = 14.dp) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Ask naturally: \"bank statements this year\"…") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search emails") },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = {
                        onQueryChange("")
                        onSubmitSearch("")
                    }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                } else {
                    IconButton(onClick = { onSubmitSearch(query) }) {
                        Icon(Icons.Outlined.Sync, contentDescription = "Run search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("smart_email_search_input"),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            quickQueries.forEach { q ->
                DechChip(
                    label = q,
                    selected = query.equals(q, ignoreCase = true),
                    onClick = {
                        onQueryChange(q)
                        onSubmitSearch(q)
                    },
                )
            }
        }
        if (isSearching || !translatedQuery.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isSearching) "Translating to Gmail search operators…" else "Gmail query: $translatedQuery",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun NeedsResponseSummaryBar(
    count: Int,
    needsReviewCount: Int,
    unreadCount: Int,
    onSelectNeedsReply: () -> Unit,
    onSelectNeedsReview: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = onSelectNeedsReply,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(1f),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("$count", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily))
                Text("Needs My Response", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Surface(
            onClick = onSelectNeedsReview,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(1f),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("$needsReviewCount", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily))
                Text("Needs Review", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(0.8f),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("$unreadCount", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily))
                Text("Unread", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun EmailAutomationSettingsDialog(
    settings: EmailAutomationSettings,
    auditLog: List<EmailAuditEntry>,
    learnedCount: Int,
    onUpdateSettings: (EmailAutomationSettings) -> Unit,
    onResetLearning: () -> Unit,
    onDismiss: () -> Unit,
) {
    var local by remember(settings) { mutableStateOf(settings) }
    var showAudit by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Email Automation Settings") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showAudit) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Security Audit Log", style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { showAudit = false }) { Text("Back") }
                    }
                    Text(
                        "Action metadata only — email bodies and OAuth tokens are never logged.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (auditLog.isEmpty()) {
                        Text("No actions logged yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        auditLog.take(25).forEach { entry ->
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    "${entry.action} · ${formatShortDateTime(Date(entry.timestampMillis))}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                )
                                Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                } else {
                    SettingRow("Automatic categorisation", "Sort accessible emails into 22+1 categories", local.autoCategorize) {
                        local = local.copy(autoCategorize = it)
                    }
                    SettingRow("Historical email scanning", "Paginate full accessible mailbox on connect", local.historicalScanEnabled) {
                        local = local.copy(historicalScanEnabled = it)
                    }
                    SettingRow("New email monitoring", "Background WorkManager sync every 15 min", local.newEmailMonitoring) {
                        local = local.copy(newEmailMonitoring = it)
                    }
                    SettingRow("Create Gmail labels", "Maintain nested AI ORGANISATION/* labels", local.autoCreateGmailLabels) {
                        local = local.copy(autoCreateGmailLabels = it)
                    }
                    SettingRow("AI summaries", "Generate concise factual email summaries", local.aiSummariesEnabled) {
                        local = local.copy(aiSummariesEnabled = it)
                    }
                    SettingRow("Important notifications", "Alert when critical/important mail arrives", local.importantNotifications) {
                        local = local.copy(importantNotifications = it)
                    }
                    SettingRow("Urgent notifications", "High-priority alerts for urgent deadlines", local.urgentNotifications) {
                        local = local.copy(urgentNotifications = it)
                    }
                    SettingRow("AI priority detection", "Assign Critical, High, Normal, or Low", local.aiPriorityDetection) {
                        local = local.copy(aiPriorityDetection = it)
                    }
                    SettingRow("Response-required detection", "Detect emails needing a personal reply", local.replyDetectionEnabled) {
                        local = local.copy(replyDetectionEnabled = it)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingRow("Automatic archiving", "Off by default for mailbox safety", local.autoArchiveEnabled) {
                        local = local.copy(autoArchiveEnabled = it)
                    }
                    SettingRow("Automatic deletion", "Off by default — never deletes automatically", local.autoDeleteEnabled) {
                        local = local.copy(autoDeleteEnabled = it)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showAudit = true }) {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Audit Log (${auditLog.size})")
                        }
                        TextButton(onClick = onResetLearning, enabled = learnedCount > 0) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset Learned ($learnedCount)")
                        }
                    }
                }
            }
        },
        confirmButton = {
            DechPrimaryButton(
                text = "Save",
                onClick = {
                    onUpdateSettings(local)
                    onDismiss()
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
