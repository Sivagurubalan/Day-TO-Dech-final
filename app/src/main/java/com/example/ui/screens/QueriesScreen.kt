package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EmailMessage
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DechCard
import com.example.ui.components.DechChip
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechScreenHeader
import com.example.ui.components.DechSectionTitle

@Composable
fun QueriesScreen(
    viewModel: DayToDechViewModel,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val verifiedGmail by viewModel.verifiedGmail.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val emails by viewModel.emails.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzingEmail.collectAsStateWithLifecycle()
    val threadSummaryState by viewModel.threadSummaryState.collectAsStateWithLifecycle()

    if (verifiedGmail.isNullOrBlank()) {
        GmailVerifyGate(
            defaultEmail = profile?.email ?: viewModel.signedInEmail,
            onConfirmVerified = viewModel::confirmVerifiedGmail,
            contentPadding = contentPadding,
        )
        return
    }

    if (!vaultUnlocked && profile?.vaultLocked == true) {
        VaultLockGate(
            title = "Queries Locked",
            subtitle = "Verified Gmail: $verifiedGmail. Unlock your Email Vault to search across categorized messages.",
            onUnlock = viewModel::unlockVault,
            contentPadding = contentPadding,
        )
        return
    }

    var query by remember { mutableStateOf("") }
    var priorityFilter by remember { mutableStateOf("All") }
    var sortBy by remember { mutableStateOf("importance") }
    var selectedEmail by remember { mutableStateOf<EmailMessage?>(null) }
    var quickBody by remember { mutableStateOf("") }

    val results = remember(emails, query, priorityFilter, sortBy) {
        val q = query.trim().lowercase()
        val filtered = emails.filter { e ->
            val pOk = priorityFilter == "All" || e.priority.equals(priorityFilter, ignoreCase = true)
            val qOk = q.isEmpty() ||
                e.subject.lowercase().contains(q) ||
                e.sender.lowercase().contains(q) ||
                e.body.lowercase().contains(q) ||
                e.summary.orEmpty().lowercase().contains(q)
            pOk && qOk
        }
        when (sortBy) {
            "trust" -> filtered.sortedByDescending { it.trustScore }
            "duration" -> filtered.sortedByDescending { it.estimatedMinutes ?: 0 }
            "newest" -> filtered.sortedByDescending { it.createdAt?.seconds ?: 0L }
            else -> filtered.sortedByDescending { it.importanceScore }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("queries_screen"),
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
                eyebrow = "Vault Intelligence",
                title = "Queries",
                subtitle = "${results.size} matching message${if (results.size == 1) "" else "s"} across your analyzed vault.",
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text("Search subject, sender, summary…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queries_search_input"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("All", "Critical", "High", "Normal", "Medium", "Low").forEach { p ->
                        DechChip(
                            label = "Priority: $p",
                            selected = priorityFilter == p,
                            onClick = { priorityFilter = p },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "importance" to "Sort: Importance",
                        "trust" to "Sort: Trust",
                        "duration" to "Sort: Read Time",
                        "newest" to "Sort: Newest",
                    ).forEach { (key, label) ->
                        DechChip(
                            label = label,
                            selected = sortBy == key,
                            onClick = { sortBy = key },
                        )
                    }
                }
            }
        }

        item {
            DechCard {
                DechSectionTitle(title = "Quick Paste & Score")
                OutlinedTextField(
                    value = quickBody,
                    onValueChange = { quickBody = it },
                    placeholder = { Text("Paste a suspicious message to scan with Gemini…") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                DechPrimaryButton(
                    text = if (isAnalyzing) "Scanning…" else "Scan Message",
                    enabled = quickBody.isNotBlank() && !isAnalyzing,
                    onClick = {
                        viewModel.analyzeAndAddEmail("paste@scanner", quickBody.take(48), quickBody, useGemini = true)
                        quickBody = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (results.isEmpty()) {
            item {
                DechCard {
                    Text(
                        "No emails match the current filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(results, key = { it.id }) { email ->
                EmailRowCard(
                    email = email,
                    onClick = { selectedEmail = email },
                    onToggleImportant = { viewModel.toggleEmailImportant(email) },
                )
            }
        }
    }

    selectedEmail?.let { current ->
        val liveEmail = emails.firstOrNull { it.id == current.id } ?: current
        val liveThreadSummary = threadSummaryState?.takeIf { it.first == liveEmail.id }?.second
        EmailDetailDialog(
            email = liveEmail,
            threadSummary = liveThreadSummary,
            onDismiss = { selectedEmail = null },
            onToggleRead = { viewModel.toggleEmailRead(liveEmail) },
            onToggleImportant = { viewModel.toggleEmailImportant(liveEmail) },
            onToggleSpam = {
                val isSpamNow = liveEmail.verdict == "fake_spam" || liveEmail.categoryKey == "spam"
                viewModel.markEmailSpam(liveEmail, !isSpamNow)
                selectedEmail = null
            },
            onDelete = {
                viewModel.deleteEmail(liveEmail.id)
                selectedEmail = null
            },
            onChangeCategory = { nextCat ->
                viewModel.recategorizeEmail(liveEmail, nextCat)
            },
            onChangePriority = { lvl -> viewModel.updateEmailPriority(liveEmail, lvl) },
            onSummarizeThread = { viewModel.summarizeEmailThread(liveEmail) },
            onGenerateDraft = { guidance, onReady -> viewModel.generateReplyDraft(liveEmail, guidance, onReady) },
            onSendApprovedReply = { body, onDone -> viewModel.sendUserApprovedReply(liveEmail, body, onDone) },
        )
    }
}
