package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.Date
import java.util.concurrent.TimeUnit

private const val TAG = "GmailSyncWorker"
private const val CHANNEL_ID = "dtd_urgent_email_alerts"
private const val FULL_SCAN_WORK_NAME = "dtd_gmail_full_scan"
private const val MONITOR_WORK_NAME = "dtd_gmail_periodic_monitor"

/**
 * Shared idempotent sync processor used by both the live ViewModel (foreground progress)
 * and WorkManager (resumable full-mailbox scan & 15-min incremental monitoring).
 */
class GmailSyncEngine(
    private val context: Context,
    private val repository: DayToDechRepository,
    private val aiRepository: GeminiAiRepository,
    private val gmailApi: GmailApiService,
    private val store: EmailAutomationStore,
) {
    suspend fun runSyncBatch(
        accountEmail: String,
        accessToken: String,
        mode: String, // "full_scan" | "incremental" | "retry_failed"
        maxMessagesPerRun: Int = 50,
        useGemini: Boolean = true,
        onProgress: ((GmailSyncState) -> Unit)? = null,
    ): GmailSyncState {
        val cleanEmail = accountEmail.trim().lowercase()
        val settings = store.loadAutomationSettings()
        val rules = store.loadRules()
        val learned = store.loadLearnedDomains()
        val hints = learned.entries.take(12).joinToString("\n") { (d, c) -> "- @$d -> ${c.key}" }
        val existingCp = store.loadCheckpoint(cleanEmail) ?: GmailSyncCheckpoint(accountEmail = cleanEmail)

        // Step 1: Verify profile & real mailbox totals + latest historyId
        val profileRes = gmailApi.getProfile(accessToken)
        if (profileRes.isFailure) {
            val err = profileRes.exceptionOrNull()
            val apiErr = err as? GmailApiException
            val status = when (apiErr?.kind) {
                GmailErrorKind.UNAUTHORIZED -> GmailAccountStatus.EXPIRED
                GmailErrorKind.FORBIDDEN -> GmailAccountStatus.REVOKED
                else -> GmailAccountStatus.ERROR
            }
            val msg = when (status) {
                GmailAccountStatus.EXPIRED -> "Access token expired. Tap Reconnect to refresh silently."
                GmailAccountStatus.REVOKED -> "Gmail permission revoked. Reconnect to grant access."
                else -> err?.localizedMessage ?: "Failed to connect to Gmail API."
            }
            store.upsertAccount(
                (store.loadAccounts().firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
                    ?: GmailAccountInfo(email = cleanEmail)).copy(status = status, lastError = msg),
            )
            store.appendAudit("SYNC_ERROR", "$cleanEmail · ${status.label}")
            return GmailSyncState(
                connected = status == GmailAccountStatus.ERROR,
                accountEmail = cleanEmail,
                accounts = store.loadAccounts(),
                phase = GmailSyncPhase.ERROR,
                totalDiscovered = existingCp.discovered,
                processedCount = existingCp.processed,
                categorizedCount = existingCp.categorized,
                failedCount = existingCp.failedIds.size,
                errorReport = msg,
                statusMessage = msg,
            ).also { onProgress?.invoke(it) }
        }

        val gmailProfile = profileRes.getOrThrow()
        val effectiveEmail = gmailProfile.emailAddress.ifBlank { cleanEmail }
        var discoveredTotal = maxOf(existingCp.discovered, gmailProfile.messagesTotal)
        var processed = existingCp.processed
        var categorized = existingCp.categorized
        var nextPageToken = existingCp.nextPageToken
        var initialComplete = existingCp.initialScanComplete
        val failedIds = existingCp.failedIds.toMutableSet()
        val processedIds = store.loadProcessedIds()
        var latestHistoryId = existingCp.lastHistoryId ?: gmailProfile.historyId

        val labelCache = if (settings.autoCreateGmailLabels) {
            gmailApi.loadLabelsMap(accessToken).getOrDefault(mutableMapOf())
        } else mutableMapOf()
        var labelsApplied = 0
        var urgentAlertsFound = 0

        val emitProgress: (GmailSyncPhase, String) -> GmailSyncState = { phase, msg ->
            GmailSyncState(
                connected = true,
                accountEmail = effectiveEmail,
                accounts = store.loadAccounts(),
                phase = phase,
                lastSyncTime = formatShortTime(Date()),
                totalDiscovered = discoveredTotal,
                processedCount = processed,
                categorizedCount = categorized,
                failedCount = failedIds.size,
                labelsSynced = labelsApplied,
                hasMorePages = !initialComplete || nextPageToken != null,
                errorReport = if (failedIds.isNotEmpty()) "${failedIds.size} messages failed and queued for retry" else null,
                statusMessage = msg,
            ).also { onProgress?.invoke(it) }
        }

        emitProgress(
            if (mode == "incremental") GmailSyncPhase.MONITORING else GmailSyncPhase.DISCOVERING,
            if (mode == "incremental") "Checking for new Gmail messages…" else "Scanning your Gmail mailbox…",
        )

        // Step 2: Determine message IDs to process
        val idsToProcess = mutableListOf<String>()
        when (mode) {
            "retry_failed" -> {
                idsToProcess.addAll(failedIds.take(maxMessagesPerRun))
            }
            "incremental" -> {
                if (!latestHistoryId.isNullOrBlank()) {
                    val histRes = gmailApi.listHistorySince(accessToken, latestHistoryId)
                    if (histRes.isSuccess) {
                        val h = histRes.getOrThrow()
                        h.latestHistoryId?.let { latestHistoryId = it }
                        idsToProcess.addAll(h.addedMessageIds.filter { it !in processedIds })
                    } else {
                        // History ID expired (404) -> reconcile recent inbox page cleanly
                        val page = gmailApi.listMessagesPage(accessToken, null, 30, "in:anywhere -in:trash").getOrNull()
                        page?.messageIds?.filter { it !in processedIds }?.let { idsToProcess.addAll(it) }
                        latestHistoryId = gmailProfile.historyId
                    }
                } else {
                    val page = gmailApi.listMessagesPage(accessToken, null, 30, "in:anywhere -in:trash").getOrNull()
                    page?.messageIds?.filter { it !in processedIds }?.let { idsToProcess.addAll(it) }
                }
            }
            else -> {
                // Full paginated historical mailbox scan
                var fetchedPages = 0
                while (idsToProcess.size < maxMessagesPerRun && fetchedPages < 3) {
                    val pageRes = gmailApi.listMessagesPage(
                        accessToken = accessToken,
                        pageToken = nextPageToken,
                        maxResults = 50,
                        query = "in:anywhere -in:trash",
                    )
                    if (pageRes.isFailure) {
                        val errMsg = pageRes.exceptionOrNull()?.localizedMessage ?: "Pagination interrupted"
                        store.saveCheckpoint(
                            GmailSyncCheckpoint(
                                accountEmail = effectiveEmail,
                                nextPageToken = nextPageToken,
                                lastHistoryId = latestHistoryId,
                                discovered = discoveredTotal,
                                processed = processed,
                                categorized = categorized,
                                failedIds = failedIds.toList(),
                                initialScanComplete = false,
                            ),
                        )
                        return emitProgress(GmailSyncPhase.PAUSED, "Scan paused at checkpoint: $errMsg")
                    }
                    val page = pageRes.getOrThrow()
                    discoveredTotal = maxOf(discoveredTotal, page.resultSizeEstimate, processed + page.messageIds.size)
                    val fresh = page.messageIds.filter { it !in processedIds && it !in idsToProcess }
                    idsToProcess.addAll(fresh)
                    nextPageToken = page.nextPageToken
                    fetchedPages++
                    if (nextPageToken == null) {
                        initialComplete = true
                        break
                    }
                }
            }
        }

        // Step 3: Fetch, classify, persist idempotently, and batch-apply Gmail labels
        val batchSize = idsToProcess.size.coerceAtMost(maxMessagesPerRun)
        val batchIds = idsToProcess.take(batchSize)
        val labelBuckets = mutableMapOf<String, MutableList<String>>() // labelId -> list of messageIds
        val gate = Semaphore(3)
        val newlyProcessedIds = mutableListOf<String>()

        coroutineScope {
            batchIds.chunked(10).forEach { chunk ->
                val results = chunk.map { msgId ->
                    async {
                        gate.withPermit {
                            val raw = gmailApi.getMessage(accessToken, msgId).getOrNull()
                            if (raw == null) {
                                return@withPermit Triple(msgId, false, null as Pair<EmailCategoryKey, Boolean>?)
                            }
                            val local = classifyEmailLocal(raw.sender, raw.subject, raw.body, rules, learned)
                            val skipAi = !settings.autoCategorize || !useGemini ||
                                local.analysisEngine == "custom-rule" || local.analysisEngine == "learned-preference"
                            val ai = if (!skipAi) {
                                aiRepository.analyzeEmailWithGemini(
                                    sender = raw.sender,
                                    subject = raw.subject,
                                    body = raw.body,
                                    learnedHints = hints,
                                    includeReplyDraft = settings.replyDetectionEnabled,
                                ).getOrNull()
                            } else null

                            val finalCat = EmailCategoryKey.fromKey(ai?.categoryKey ?: local.categoryKey)
                            val secondaryCats = ai?.secondaryCategories ?: local.secondaryCategories
                            val pLevel = if (settings.aiPriorityDetection) ai?.priorityLevel ?: local.priorityLevel else "normal"
                            val isUrgentAlert = pLevel == "critical" || (pLevel == "high" && (ai?.important ?: local.important))
                            val summaryText = if (settings.aiSummariesEnabled) ai?.summary ?: local.summary else raw.snippet.take(180)
                            val replyNeeded = settings.replyDetectionEnabled && (ai?.needsReply ?: local.needsReply)

                            val saveRes = repository.addEmail(
                                EmailMessage(
                                    sender = raw.sender,
                                    subject = raw.subject,
                                    snippet = raw.snippet.take(240),
                                    body = raw.body,
                                    categoryKey = finalCat.key,
                                    secondaryCategories = secondaryCats,
                                    verdict = ai?.verdict ?: local.verdict,
                                    priority = ai?.priority ?: local.priority,
                                    priorityLevel = pLevel,
                                    trustScore = ai?.trustScore ?: local.trustScore,
                                    importanceScore = ai?.importanceScore ?: local.importanceScore,
                                    confidence = ai?.confidence ?: local.confidence,
                                    important = (ai?.important ?: local.important) || raw.isImportant,
                                    read = !raw.isUnread,
                                    needsReply = replyNeeded,
                                    replyReason = ai?.replyReason ?: local.replyReason,
                                    suggestedReply = ai?.suggestedReply,
                                    gmailLabelApplied = settings.autoCreateGmailLabels,
                                    externalMessageId = raw.id,
                                    threadId = raw.threadId,
                                    recipients = raw.recipients.ifBlank { null },
                                    cc = raw.cc.ifBlank { null },
                                    gmailLabels = raw.labelIds,
                                    attachmentNames = raw.attachmentNames,
                                    accountEmail = effectiveEmail,
                                    gmailUrl = raw.gmailUrl,
                                    summary = summaryText,
                                    recommendedAction = ai?.recommendedAction ?: local.recommendedAction,
                                    estimatedMinutes = ai?.estimatedMinutes ?: local.estimatedMinutes,
                                    deadline = ai?.deadline ?: local.deadline,
                                    spamSignals = ai?.spamSignals ?: local.spamSignals,
                                    urgentSignals = ai?.urgentSignals ?: local.urgentSignals,
                                    analysisEngine = ai?.modelUsed ?: local.analysisEngine,
                                    receivedAt = raw.dateHeader.take(40),
                                ),
                            )
                            if (saveRes.isFailure) {
                                Triple(msgId, false, null)
                            } else {
                                Triple(msgId, true, finalCat to isUrgentAlert)
                            }
                        }
                    }
                }.awaitAll()

                for ((msgId, ok, catInfo) in results) {
                    if (ok && catInfo != null) {
                        val (cat, isUrgent) = catInfo
                        processed++
                        categorized++
                        failedIds.remove(msgId)
                        newlyProcessedIds.add(msgId)
                        if (isUrgent) urgentAlertsFound++
                        if (settings.autoCreateGmailLabels && cat != EmailCategoryKey.SPAM) {
                            val lblId = gmailApi.ensureLabel(accessToken, cat.gmailLabel, labelCache).getOrNull()
                            if (lblId != null) {
                                labelBuckets.getOrPut(lblId) { mutableListOf() }.add(msgId)
                            }
                        }
                    } else {
                        failedIds.add(msgId)
                    }
                }
                emitProgress(
                    if (mode == "incremental") GmailSyncPhase.MONITORING else GmailSyncPhase.SCANNING,
                    "Processed $processed of $discoveredTotal emails ($categorized categorized)…",
                )
            }
        }

        // Step 4: Apply Gmail labels in efficient batches (never archives or deletes!)
        if (settings.autoCreateGmailLabels && labelBuckets.isNotEmpty()) {
            labelBuckets.forEach { (labelId, msgIds) ->
                if (gmailApi.batchModifyLabels(accessToken, msgIds, addLabelIds = listOf(labelId)).isSuccess) {
                    labelsApplied += msgIds.size
                }
            }
        }

        // Step 5: Persist checkpoint, processed IDs, account stats & audit entry
        store.markProcessedBatch(newlyProcessedIds)
        val nowTime = formatShortTime(Date())
        store.saveCheckpoint(
            GmailSyncCheckpoint(
                accountEmail = effectiveEmail,
                nextPageToken = nextPageToken,
                lastHistoryId = latestHistoryId,
                discovered = discoveredTotal,
                processed = processed,
                categorized = categorized,
                failedIds = failedIds.toList(),
                initialScanComplete = initialComplete,
                lastUpdatedMillis = System.currentTimeMillis(),
            ),
        )
        store.upsertAccount(
            GmailAccountInfo(
                email = effectiveEmail,
                connectedAtMillis = store.loadAccounts().firstOrNull { it.email.equals(effectiveEmail, ignoreCase = true) }?.connectedAtMillis
                    ?: System.currentTimeMillis(),
                lastSyncTime = nowTime,
                lastHistoryId = latestHistoryId,
                status = GmailAccountStatus.CONNECTED,
                totalDiscovered = discoveredTotal,
                totalProcessed = processed,
                totalCategorized = categorized,
                failedCount = failedIds.size,
                lastError = if (failedIds.isNotEmpty()) "${failedIds.size} failed messages queued for retry" else null,
            ),
        )
        store.appendAudit(
            if (mode == "incremental") "INCREMENTAL_SYNC" else "MAILBOX_SCAN",
            "$effectiveEmail · +${newlyProcessedIds.size} processed · $labelsApplied labeled · ${failedIds.size} failed",
        )

        if (urgentAlertsFound > 0 && (settings.urgentNotifications || settings.importantNotifications)) {
            maybePostUrgentNotification(urgentAlertsFound, effectiveEmail)
        }

        val finalPhase = if (!initialComplete && nextPageToken != null) GmailSyncPhase.SCANNING else GmailSyncPhase.MONITORING
        val finalMsg = when {
            finalPhase == GmailSyncPhase.SCANNING ->
                "Checkpoint saved: $processed / $discoveredTotal processed · ${(discoveredTotal - processed).coerceAtLeast(0)} remaining"
            newlyProcessedIds.isEmpty() ->
                "Mailbox up to date · Monitoring new emails"
            else ->
                "Synced ${newlyProcessedIds.size} emails · $labelsApplied Gmail labels applied"
        }
        return emitProgress(finalPhase, finalMsg)
    }

    private fun maybePostUrgentNotification(count: Int, accountEmail: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Important & Urgent Emails",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts when critical or urgent emails are detected in your connected Gmail."
            }
            nm.createNotificationChannel(channel)
        }
        // Privacy-safe notification: never leaks email subject/body on lock screen
        val note = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$count important email${if (count == 1) "" else "s"} detected")
            .setContentText("New priority mail arrived in $accountEmail. Open Day-2-Dech to review.")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(accountEmail.hashCode(), note) }
    }
}

/**
 * WorkManager background worker enabling resumable historical scanning and
 * unattended 15-minute incremental monitoring when the app is closed.
 */
class GmailSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return Result.success()
        val accountEmail = inputData.getString("account_email") ?: return Result.success()
        val mode = inputData.getString("mode") ?: "incremental"
        val store = EmailAutomationStore(applicationContext, uid)
        val settings = store.loadAutomationSettings()
        if (mode == "incremental" && !settings.newEmailMonitoring) return Result.success()
        if (mode == "full_scan" && !settings.historicalScanEnabled) return Result.success()

        val tokenStore = SecureTokenStore(applicationContext, uid)
        val freshToken = when (val auth = GmailOAuthManager.requestOrRefreshAuthorization(applicationContext, accountEmail)) {
            is GmailAuthOutcome.Authorized -> {
                tokenStore.saveAccessToken(accountEmail, auth.accessToken)
                auth.accessToken
            }
            else -> tokenStore.getAccessToken(accountEmail)
        } ?: run {
            Log.i(TAG, "No valid background token for $accountEmail; awaiting reconnect")
            return Result.success()
        }

        val engine = GmailSyncEngine(
            context = applicationContext,
            repository = DayToDechRepository(applicationContext),
            aiRepository = GeminiAiRepository(),
            gmailApi = GmailApiService(),
            store = store,
        )
        val state = engine.runSyncBatch(
            accountEmail = accountEmail,
            accessToken = freshToken,
            mode = mode,
            maxMessagesPerRun = if (mode == "full_scan") 50 else 25,
            useGemini = settings.autoCategorize,
        )

        if (mode == "full_scan" && state.hasMorePages && state.phase != GmailSyncPhase.ERROR) {
            enqueueFullScan(applicationContext, accountEmail)
        }
        return if (state.phase == GmailSyncPhase.PAUSED) Result.retry() else Result.success()
    }

    companion object {
        fun enqueueFullScan(context: Context, accountEmail: String) {
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val req = OneTimeWorkRequestBuilder<GmailSyncWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf("account_email" to accountEmail.lowercase(), "mode" to "full_scan"))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "${FULL_SCAN_WORK_NAME}_${accountEmail.lowercase()}",
                ExistingWorkPolicy.REPLACE,
                req,
            )
        }

        fun schedulePeriodicMonitoring(context: Context, accountEmail: String) {
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val req = PeriodicWorkRequestBuilder<GmailSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(workDataOf("account_email" to accountEmail.lowercase(), "mode" to "incremental"))
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "${MONITOR_WORK_NAME}_${accountEmail.lowercase()}",
                ExistingPeriodicWorkPolicy.UPDATE,
                req,
            )
        }

        fun cancelForAccount(context: Context, accountEmail: String) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork("${FULL_SCAN_WORK_NAME}_${accountEmail.lowercase()}")
            wm.cancelUniqueWork("${MONITOR_WORK_NAME}_${accountEmail.lowercase()}")
        }
    }
}
