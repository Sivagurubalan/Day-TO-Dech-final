package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EmailCategoryKey
import com.example.data.EmailMessage
import com.example.data.GmailAuthOutcome
import com.example.data.GmailOAuthManager
import com.example.data.buildEmailDigest
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DechCard
import com.example.ui.components.DechChip
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechScreenHeader
import com.example.ui.components.DechSecondaryButton
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun VaultLockGate(
    title: String,
    subtitle: String,
    onUnlock: (String) -> Boolean,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DechCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = "Vault locked",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(40.dp),
                )
                Text(title, style = MaterialTheme.typography.headlineMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { next ->
                        if (next.length <= 8 && next.all { it.isDigit() }) {
                            pin = next
                            error = null
                        }
                    },
                    label = { Text("Vault PIN (default 2468)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_pin_input"),
                )
                DechPrimaryButton(
                    text = "Unlock Vault",
                    enabled = pin.length >= 4,
                    onClick = {
                        if (!onUnlock(pin)) {
                            error = "Incorrect PIN. Try 2468 if unchanged."
                        } else {
                            pin = ""
                            error = null
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unlock_vault_button"),
                )
            }
        }
    }
}

@Composable
fun InboxScreen(
    viewModel: DayToDechViewModel,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val verifiedGmail by viewModel.verifiedGmail.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val emails by viewModel.emails.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzingEmail.collectAsStateWithLifecycle()
    val isCategorizingAll by viewModel.isCategorizingAll.collectAsStateWithLifecycle()
    val emailRules by viewModel.emailRules.collectAsStateWithLifecycle()
    val learnedDomains by viewModel.learnedDomains.collectAsStateWithLifecycle()
    val gmailSyncState by viewModel.gmailSyncState.collectAsStateWithLifecycle()
    val automationSettings by viewModel.automationSettings.collectAsStateWithLifecycle()
    val auditLog by viewModel.auditLog.collectAsStateWithLifecycle()
    val searchQuery by viewModel.smartSearchQuery.collectAsStateWithLifecycle()
    val translatedQuery by viewModel.translatedGmailQuery.collectAsStateWithLifecycle()
    val searchExtIds by viewModel.searchResultExternalIds.collectAsStateWithLifecycle()
    val isSearchingEmails by viewModel.isSearchingEmails.collectAsStateWithLifecycle()
    val threadSummaryState by viewModel.threadSummaryState.collectAsStateWithLifecycle()

    // Official Google Play Services AuthorizationClient consent launcher (real OAuth 2.0!)
    val oauthConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val activity = context.findActivity()
        if (activity != null) {
            when (val outcome = GmailOAuthManager.parseConsentResult(activity, result.data)) {
                is GmailAuthOutcome.Authorized -> viewModel.onGmailOAuthAuthorized(outcome.accessToken, verifiedGmail)
                is GmailAuthOutcome.Failed -> viewModel.showToast(outcome.message)
                is GmailAuthOutcome.NeedsConsent -> viewModel.showToast("Please approve Gmail access to continue.")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* graceful optional permission */ }

    val startNativeGmailConnect: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        scope.launch {
            when (val outcome = GmailOAuthManager.requestOrRefreshAuthorization(context, verifiedGmail)) {
                is GmailAuthOutcome.Authorized -> viewModel.onGmailOAuthAuthorized(outcome.accessToken, verifiedGmail)
                is GmailAuthOutcome.NeedsConsent -> oauthConsentLauncher.launch(outcome.intentSenderRequest)
                is GmailAuthOutcome.Failed -> viewModel.showToast(outcome.message)
            }
        }
    }

    if (verifiedGmail.isNullOrBlank() && gmailSyncState.accounts.isEmpty()) {
        GmailVerifyGate(
            defaultEmail = profile?.email ?: viewModel.signedInEmail,
            onConfirmVerified = viewModel::confirmVerifiedGmail,
            contentPadding = contentPadding,
        )
        return
    }

    if (!vaultUnlocked && profile?.vaultLocked == true) {
        VaultLockGate(
            title = "Email Vault Locked",
            subtitle = "Verified Gmail: ${verifiedGmail ?: gmailSyncState.accountEmail.orEmpty()}. Enter your PIN to open your inbox.",
            onUnlock = viewModel::unlockVault,
            contentPadding = contentPadding,
        )
        return
    }

    var filterKey by remember { mutableStateOf("all") }
    var groupByCategory by remember { mutableStateOf(true) }
    var showComposer by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showManualTokenDialog by remember { mutableStateOf(false) }
    var selectedEmail by remember { mutableStateOf<EmailMessage?>(null) }

    val needsReplyCount = remember(emails) { emails.count { it.needsReply && it.verdict != "fake_spam" } }
    val needsReviewCount = remember(emails) { emails.count { it.categoryKey == EmailCategoryKey.NEEDS_REVIEW.key } }
    val unreadCount = remember(emails) { emails.count { !it.read && it.verdict != "fake_spam" } }

    val filtered = remember(emails, filterKey, searchQuery, searchExtIds) {
        val qLower = searchQuery.trim().lowercase()
        emails.filter { e ->
            val matchesFilter = when (filterKey) {
                "all" -> true
                "urgent" -> (e.important || e.priorityLevel == "critical" || e.priorityLevel == "high") && e.verdict != "fake_spam"
                "reply" -> e.needsReply && e.verdict != "fake_spam"
                "spam" -> e.verdict == "fake_spam" || e.categoryKey == "spam"
                else -> EmailCategoryKey.fromKey(e.categoryKey).key == filterKey
            }
            val matchesSearch = if (qLower.length < 2) {
                true
            } else {
                val localMatch = e.subject.lowercase().contains(qLower) ||
                    e.sender.lowercase().contains(qLower) ||
                    e.body.lowercase().contains(qLower) ||
                    e.categoryKey.lowercase().contains(qLower) ||
                    e.secondaryCategories.any { it.lowercase().contains(qLower) }
                val gmailMatch = searchExtIds != null && e.externalMessageId != null && e.externalMessageId in searchExtIds!!
                localMatch || gmailMatch
            }
            matchesFilter && matchesSearch
        }
    }

    val grouped = remember(filtered) {
        EmailCategoryKey.entries.mapNotNull { cat ->
            val items = filtered.filter { EmailCategoryKey.fromKey(it.categoryKey) == cat }
            if (items.isEmpty()) null else cat to items
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("inbox_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DechScreenHeader(
                eyebrow = "AI Gmail Automation",
                title = "Inbox",
                subtitle = buildEmailDigest(emails),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.testTag("email_automation_settings_button")) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Automation settings")
                        }
                        IconButton(onClick = { showRulesDialog = true }, modifier = Modifier.testTag("email_rules_button")) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Categorization rules")
                        }
                        IconButton(onClick = { viewModel.lockVault() }, modifier = Modifier.testTag("lock_vault_button")) {
                            Icon(Icons.Outlined.LockOpen, contentDescription = "Lock Email Vault")
                        }
                    }
                },
            )
        }

        // Native OAuth 2.0 Connect Gmail Account & Live Synchronisation Card
        item {
            GmailConnectAndSyncCard(
                syncState = gmailSyncState,
                isBusy = isCategorizingAll,
                onConnectGmail = startNativeGmailConnect,
                onSyncNow = { mode -> viewModel.syncActiveGmailNow(mode) },
                onDisconnectAccount = { email, deleteData -> viewModel.disconnectGmailApi(email, deleteData) },
                onOpenManualTokenDialog = { showManualTokenDialog = true },
            )
        }

        // Verified status bar
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Outlined.VerifiedUser,
                            contentDescription = "Verified Gmail",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Verified · ${emailRules.size} rules · ${learnedDomains.size} learned",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = verifiedGmail ?: gmailSyncState.accountEmail.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    TextButton(
                        onClick = { viewModel.resetGmailVerification() },
                        modifier = Modifier.testTag("switch_gmail_button"),
                    ) {
                        Text("Change")
                    }
                }
            }
        }

        // Smart Dashboard Summary Bar: Needs My Response / Needs Review / Unread
        item {
            NeedsResponseSummaryBar(
                count = needsReplyCount,
                needsReviewCount = needsReviewCount,
                unreadCount = unreadCount,
                onSelectNeedsReply = { filterKey = if (filterKey == "reply") "all" else "reply" },
                onSelectNeedsReview = { filterKey = if (filterKey == "needs_review") "all" else "needs_review" },
            )
        }

        // Natural-Language Smart Search
        item {
            SmartEmailSearchCard(
                query = searchQuery,
                translatedQuery = translatedQuery,
                isSearching = isSearchingEmails,
                onQueryChange = { q -> if (q.isEmpty()) viewModel.runSmartSearch("") else viewModel.runSmartSearch(q) },
                onSubmitSearch = viewModel::runSmartSearch,
            )
        }

        // 22+1 Category Summary Dashboard
        item {
            CategoryBreakdownDashboard(
                emails = emails,
                selectedCategoryKey = filterKey,
                onSelectCategory = { filterKey = it },
            )
        }

        // Actions
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DechPrimaryButton(
                    text = if (isAnalyzing) "Analyzing…" else "Analyze Email",
                    enabled = !isAnalyzing && !isCategorizingAll,
                    onClick = { showComposer = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("analyze_email_button"),
                )
                DechSecondaryButton(
                    text = if (isCategorizingAll) "Sorting…" else "Re-Sort All",
                    enabled = emails.isNotEmpty() && !isCategorizingAll && !isAnalyzing,
                    onClick = { viewModel.autoCategorizeAllEmails(useGemini = true) },
                    modifier = Modifier.testTag("auto_categorize_button"),
                )
            }
        }

        if (isAnalyzing || isCategorizingAll) {
            item {
                DechCard(contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            if (isCategorizingAll) "Running AI classification & Gmail label batch sync…"
                            else "Running fast Gemini classification…",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        // Quick filters + grouping toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DechChip(
                    label = if (groupByCategory) "Grouped" else "Flat List",
                    selected = groupByCategory,
                    onClick = { groupByCategory = !groupByCategory },
                )
                DechChip(label = "All", selected = filterKey == "all", onClick = { filterKey = "all" })
                DechChip(label = "Needs My Response", selected = filterKey == "reply", onClick = { filterKey = "reply" })
                DechChip(label = "Urgent", selected = filterKey == "urgent", onClick = { filterKey = "urgent" })
                EmailCategoryKey.entries.forEach { cat ->
                    DechChip(
                        label = cat.label,
                        selected = filterKey == cat.key,
                        dotColor = emailCategoryColor(cat),
                        onClick = { filterKey = cat.key },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                DechCard {
                    Text(
                        "No messages match this view. Connect Gmail Account above to scan your real mailbox or analyze an email manually.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else if (groupByCategory && filterKey == "all" && searchQuery.isBlank()) {
            grouped.forEach { (cat, catEmails) ->
                item(key = "header_${cat.key}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(emailCategoryColor(cat)),
                        )
                        Text(
                            text = cat.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${catEmails.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(catEmails, key = { "${cat.key}_${it.id}" }) { email ->
                    EmailRowCard(
                        email = email,
                        onClick = { selectedEmail = email },
                        onToggleImportant = { viewModel.toggleEmailImportant(email) },
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { email ->
                EmailRowCard(
                    email = email,
                    onClick = { selectedEmail = email },
                    onToggleImportant = { viewModel.toggleEmailImportant(email) },
                )
            }
        }
    }

    if (showComposer) {
        EmailComposerDialog(
            onDismiss = { showComposer = false },
            onAnalyze = { sender, subject, body ->
                viewModel.analyzeAndAddEmail(sender, subject, body, useGemini = true)
                showComposer = false
            },
        )
    }

    if (showRulesDialog) {
        CustomRulesDialog(
            rules = emailRules,
            learnedCount = learnedDomains.size,
            onAddRule = viewModel::addEmailRule,
            onDeleteRule = viewModel::deleteEmailRule,
            onDismiss = { showRulesDialog = false },
        )
    }

    if (showSettingsDialog) {
        EmailAutomationSettingsDialog(
            settings = automationSettings,
            auditLog = auditLog,
            learnedCount = learnedDomains.size,
            onUpdateSettings = viewModel::updateAutomationSettings,
            onResetLearning = viewModel::resetLearnedPreferences,
            onDismiss = { showSettingsDialog = false },
        )
    }

    if (showManualTokenDialog) {
        GmailApiConnectDialog(
            syncState = gmailSyncState,
            onSyncWithToken = viewModel::connectAndSyncGmailApi,
            onDisconnect = { viewModel.disconnectGmailApi() },
            onDismiss = { showManualTokenDialog = false },
        )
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
            onChangeCategory = { nextCat -> viewModel.recategorizeEmail(liveEmail, nextCat) },
            onChangePriority = { lvl -> viewModel.updateEmailPriority(liveEmail, lvl) },
            onSummarizeThread = { viewModel.summarizeEmailThread(liveEmail) },
            onGenerateDraft = { guidance, onReady -> viewModel.generateReplyDraft(liveEmail, guidance, onReady) },
            onSendApprovedReply = { body, onDone -> viewModel.sendUserApprovedReply(liveEmail, body, onDone) },
        )
    }
}
