package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Per-user local automation store isolated strictly by Firebase UID.
 * Stores custom rules, learned sender preferences, multi-account Gmail registry,
 * resumable sync checkpoints, automation settings, and redacted audit logs (zero email bodies/tokens).
 */
class EmailAutomationStore(context: Context, userId: String) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "dtd_automation_$userId",
        Context.MODE_PRIVATE,
    )

    fun loadRules(): List<EmailRule> {
        val raw = prefs.getString("rules_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                EmailRule(
                    id = o.optString("id"),
                    keyword = o.optString("keyword"),
                    matchField = o.optString("matchField", "any"),
                    targetCategory = EmailCategoryKey.fromKey(o.optString("targetCategory")),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveRules(rules: List<EmailRule>) {
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("keyword", r.keyword)
                    .put("matchField", r.matchField)
                    .put("targetCategory", r.targetCategory.key),
            )
        }
        prefs.edit().putString("rules_json", arr.toString()).apply()
    }

    fun loadLearnedDomains(): Map<String, EmailCategoryKey> {
        val raw = prefs.getString("learned_domains_json", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            obj.keys().asSequence().associateWith { k -> EmailCategoryKey.fromKey(obj.optString(k)) }
        }.getOrDefault(emptyMap())
    }

    fun recordDomainCorrection(domain: String, category: EmailCategoryKey) {
        val clean = domain.trim().lowercase()
        if (clean.isBlank() || clean in GENERIC_EMAIL_DOMAINS) return
        val current = loadLearnedDomains().toMutableMap()
        current[clean] = category
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v.key) }
        prefs.edit().putString("learned_domains_json", obj.toString()).apply()
    }

    fun clearLearnedDomains() {
        prefs.edit().remove("learned_domains_json").apply()
    }

    fun loadProcessedIds(): Set<String> =
        prefs.getStringSet("processed_gmail_ids", emptySet())?.toSet().orEmpty()

    fun markProcessed(id: String) = markProcessedBatch(listOf(id))

    fun markProcessedBatch(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val next = loadProcessedIds().toMutableSet()
        next.addAll(ids)
        val trimmed = if (next.size > 5000) next.toList().takeLast(5000).toSet() else next
        prefs.edit().putStringSet("processed_gmail_ids", trimmed).apply()
    }

    fun clearProcessedIds() {
        prefs.edit().remove("processed_gmail_ids").apply()
    }

    // Connected Gmail Accounts Registry (multi-account metadata, NO tokens stored here!)
    fun loadAccounts(): List<GmailAccountInfo> {
        val raw = prefs.getString("gmail_accounts_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                GmailAccountInfo(
                    email = o.optString("email"),
                    connectedAtMillis = o.optLong("connectedAt", System.currentTimeMillis()),
                    lastSyncTime = o.optString("lastSyncTime").ifBlank { null },
                    lastHistoryId = o.optString("lastHistoryId").ifBlank { null },
                    status = runCatching { GmailAccountStatus.valueOf(o.optString("status", "CONNECTED")) }
                        .getOrDefault(GmailAccountStatus.CONNECTED),
                    totalDiscovered = o.optInt("totalDiscovered", 0),
                    totalProcessed = o.optInt("totalProcessed", 0),
                    totalCategorized = o.optInt("totalCategorized", 0),
                    failedCount = o.optInt("failedCount", 0),
                    lastError = o.optString("lastError").ifBlank { null },
                )
            }
        }.getOrDefault(emptyList())
    }

    fun upsertAccount(account: GmailAccountInfo) {
        val list = loadAccounts().filterNot { it.email.equals(account.email, ignoreCase = true) } + account
        saveAccounts(list)
    }

    fun removeAccount(email: String) {
        saveAccounts(loadAccounts().filterNot { it.email.equals(email, ignoreCase = true) })
        prefs.edit().remove(checkpointKey(email)).apply()
    }

    private fun saveAccounts(list: List<GmailAccountInfo>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject()
                    .put("email", a.email.lowercase())
                    .put("connectedAt", a.connectedAtMillis)
                    .put("lastSyncTime", a.lastSyncTime.orEmpty())
                    .put("lastHistoryId", a.lastHistoryId.orEmpty())
                    .put("status", a.status.name)
                    .put("totalDiscovered", a.totalDiscovered)
                    .put("totalProcessed", a.totalProcessed)
                    .put("totalCategorized", a.totalCategorized)
                    .put("failedCount", a.failedCount)
                    .put("lastError", a.lastError.orEmpty()),
            )
        }
        prefs.edit().putString("gmail_accounts_json", arr.toString()).apply()
    }

    // Resumable Sync Checkpoint per connected Gmail account
    fun loadCheckpoint(accountEmail: String): GmailSyncCheckpoint? {
        val raw = prefs.getString(checkpointKey(accountEmail), null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val failedArr = o.optJSONArray("failedIds")
            val failed = if (failedArr != null) (0 until failedArr.length()).map { failedArr.optString(it) } else emptyList()
            GmailSyncCheckpoint(
                accountEmail = accountEmail.lowercase(),
                nextPageToken = o.optString("nextPageToken").ifBlank { null },
                lastHistoryId = o.optString("lastHistoryId").ifBlank { null },
                discovered = o.optInt("discovered", 0),
                processed = o.optInt("processed", 0),
                categorized = o.optInt("categorized", 0),
                failedIds = failed,
                initialScanComplete = o.optBoolean("initialScanComplete", false),
                lastUpdatedMillis = o.optLong("lastUpdatedMillis", System.currentTimeMillis()),
            )
        }.getOrNull()
    }

    fun saveCheckpoint(cp: GmailSyncCheckpoint) {
        val obj = JSONObject()
            .put("nextPageToken", cp.nextPageToken.orEmpty())
            .put("lastHistoryId", cp.lastHistoryId.orEmpty())
            .put("discovered", cp.discovered)
            .put("processed", cp.processed)
            .put("categorized", cp.categorized)
            .put("failedIds", JSONArray(cp.failedIds.takeLast(200)))
            .put("initialScanComplete", cp.initialScanComplete)
            .put("lastUpdatedMillis", cp.lastUpdatedMillis)
        prefs.edit().putString(checkpointKey(cp.accountEmail), obj.toString()).apply()
    }

    fun clearCheckpoint(accountEmail: String) {
        prefs.edit().remove(checkpointKey(accountEmail)).apply()
    }

    private fun checkpointKey(email: String) = "cp_" + email.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")

    // Automation Settings (autoArchive & autoDelete strictly OFF by default!)
    fun loadAutomationSettings(): EmailAutomationSettings {
        val raw = prefs.getString("email_automation_settings_json", null) ?: return EmailAutomationSettings()
        return runCatching {
            val o = JSONObject(raw)
            EmailAutomationSettings(
                autoCategorize = o.optBoolean("autoCategorize", true),
                historicalScanEnabled = o.optBoolean("historicalScanEnabled", true),
                newEmailMonitoring = o.optBoolean("newEmailMonitoring", true),
                autoCreateGmailLabels = o.optBoolean("autoCreateGmailLabels", true),
                aiSummariesEnabled = o.optBoolean("aiSummariesEnabled", true),
                importantNotifications = o.optBoolean("importantNotifications", true),
                urgentNotifications = o.optBoolean("urgentNotifications", true),
                aiPriorityDetection = o.optBoolean("aiPriorityDetection", true),
                replyDetectionEnabled = o.optBoolean("replyDetectionEnabled", true),
                autoArchiveEnabled = o.optBoolean("autoArchiveEnabled", false),
                autoDeleteEnabled = o.optBoolean("autoDeleteEnabled", false),
            )
        }.getOrDefault(EmailAutomationSettings())
    }

    fun saveAutomationSettings(s: EmailAutomationSettings) {
        val obj = JSONObject()
            .put("autoCategorize", s.autoCategorize)
            .put("historicalScanEnabled", s.historicalScanEnabled)
            .put("newEmailMonitoring", s.newEmailMonitoring)
            .put("autoCreateGmailLabels", s.autoCreateGmailLabels)
            .put("aiSummariesEnabled", s.aiSummariesEnabled)
            .put("importantNotifications", s.importantNotifications)
            .put("urgentNotifications", s.urgentNotifications)
            .put("aiPriorityDetection", s.aiPriorityDetection)
            .put("replyDetectionEnabled", s.replyDetectionEnabled)
            .put("autoArchiveEnabled", s.autoArchiveEnabled)
            .put("autoDeleteEnabled", s.autoDeleteEnabled)
        prefs.edit().putString("email_automation_settings_json", obj.toString()).apply()
    }

    // Security Audit Log (strictly action metadata only — NO email content or tokens)
    fun loadAuditLog(): List<EmailAuditEntry> {
        val raw = prefs.getString("audit_log_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                EmailAuditEntry(
                    timestampMillis = o.optLong("ts"),
                    action = o.optString("action"),
                    detail = o.optString("detail"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun appendAudit(action: String, detail: String) {
        val next = (listOf(EmailAuditEntry(System.currentTimeMillis(), action.take(60), detail.take(180))) + loadAuditLog())
            .take(50)
        val arr = JSONArray()
        next.forEach { e ->
            arr.put(JSONObject().put("ts", e.timestampMillis).put("action", e.action).put("detail", e.detail))
        }
        prefs.edit().putString("audit_log_json", arr.toString()).apply()
    }

    fun loadNewsPreferences(): NewsPreferences {
        val raw = prefs.getString("news_prefs_json", null) ?: return NewsPreferences()
        return runCatching {
            val o = JSONObject(raw)
            val followed = o.optJSONArray("followed")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
            val hidden = o.optJSONArray("hidden")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
            val pubs = o.optJSONArray("pubs")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
            NewsPreferences(
                radiusKm = o.optInt("radiusKm", 100).coerceIn(25, 500),
                followedCategories = followed,
                hiddenCategories = hidden,
                followedPublishers = pubs,
                breakingAlertsEnabled = o.optBoolean("breakingAlerts", true),
                autoRefreshMinutes = o.optInt("refreshMins", 5).coerceIn(2, 30),
            )
        }.getOrDefault(NewsPreferences())
    }

    fun saveNewsPreferences(p: NewsPreferences) {
        val obj = JSONObject()
            .put("radiusKm", p.radiusKm)
            .put("followed", JSONArray(p.followedCategories.toList()))
            .put("hidden", JSONArray(p.hiddenCategories.toList()))
            .put("pubs", JSONArray(p.followedPublishers.toList()))
            .put("breakingAlerts", p.breakingAlertsEnabled)
            .put("refreshMins", p.autoRefreshMinutes)
        prefs.edit().putString("news_prefs_json", obj.toString()).apply()
    }

    companion object {
        private val GENERIC_EMAIL_DOMAINS = setOf(
            "gmail.com", "yahoo.com", "outlook.com", "hotmail.com", "icloud.com", "proton.me", "protonmail.com",
        )
    }
}
