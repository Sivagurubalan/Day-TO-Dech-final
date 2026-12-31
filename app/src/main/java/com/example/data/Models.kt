package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class TabKey(val label: String, val shortLabel: String) {
    TODAY("Today", "Today"),
    NEWS("Smart News", "News"),
    INBOX("Inbox", "Inbox"),
    QUERIES("Queries", "Queries"),
    COMPANION("Companion", "AI"),
    ALERTS("Alerts", "Alerts"),
    SERVICES("Services", "Services"),
    HABITS("Rituals & Notes", "Rituals"),
    INSIGHTS("Insights", "Insights"),
    SETTINGS("Settings", "Settings"),
}

enum class TaskCategory(val key: String, val label: String, val colorHex: Long, val description: String) {
    HEALTH("health", "Health & Vitals", 0xFFDC2626, "Medication, hydration, stretching, and wellness"),
    WORK("work", "Deep Work", 0xFF2563EB, "Core tasks, coding, deliverables, and projects"),
    FOCUS("focus", "Focus & Learning", 0xFF0D9488, "Reading, studying, thinking, and skill building"),
    CHORES("chores", "Daily Chores", 0xFF16A34A, "Meal prep, tidy space, laundry, and upkeep"),
    ADMIN("admin", "Admin & Life Ops", 0xFFD97706, "Bills, inbox zero, appointments, and taxes"),
    SOCIAL("social", "Social & Family", 0xFF475569, "Catchups, check-ins, and community");

    companion object {
        fun fromKey(key: String?): TaskCategory =
            entries.firstOrNull { it.key == key } ?: FOCUS
    }
}

enum class PriorityTier(val key: String, val label: String, val policy: String) {
    CRITICAL("critical", "Critical", "Nudge -> 2 min reminder -> Caregiver escalation"),
    IMPORTANT("important", "Important", "Nudge -> Repeat after 15 min snooze"),
    ROUTINE("routine", "Routine", "Standard badge, silent in quiet hours");

    companion object {
        fun fromKey(key: String?): PriorityTier =
            entries.firstOrNull { it.key == key } ?: ROUTINE
    }
}

enum class EmailCategoryKey(val key: String, val label: String, val gmailLabel: String) {
    IMPORTANT("important", "Important", "Important"),
    URGENT("urgent", "Urgent", "Urgent"),
    WORK("work", "Work & Business", "Work"),
    PERSONAL("personal", "Personal", "Personal"),
    EDUCATION("education", "Education & Studies", "Education"),
    FINANCE("finance", "Finance & Banking", "Finance"),
    BILLS("bills", "Bills & Payments", "Bills"),
    SHOPPING("shopping", "Shopping & Orders", "Shopping"),
    SHIPPING("shipping", "Shipping & Deliveries", "Shipping"),
    TRAVEL("travel", "Travel & Bookings", "Travel"),
    PROMOTIONS("promotions", "Promotions & Offers", "Promotions"),
    SOCIAL("social", "Social Media", "Social"),
    NEWSLETTERS("newsletters", "Newsletters", "Newsletters"),
    TECHNOLOGY("technology", "Technology & Software", "Technology"),
    JOBS("jobs", "Job Opportunities", "Jobs"),
    GOVERNMENT("government", "Government & Official", "Government"),
    SECURITY("security", "Security Alerts", "Security"),
    SUBSCRIPTIONS("subscriptions", "Subscriptions", "Subscriptions"),
    EVENTS("events", "Events & Invitations", "Events"),
    RECEIPTS("receipts", "Receipts & Invoices", "Receipts"),
    SPAM("spam", "Spam & Suspicious", "Spam"),
    NEEDS_REVIEW("needs_review", "Needs Review", "Needs Review"),
    OTHER("other", "Other", "Other");

    companion object {
        fun fromKey(key: String?): EmailCategoryKey {
            val normalized = key?.trim()?.lowercase()?.removePrefix("cat-")?.replace("-", "_").orEmpty()
            return when (normalized) {
                "work_business", "work and business" -> WORK
                "education_studies", "education and studies" -> EDUCATION
                "finance_banking", "finance and banking" -> FINANCE
                "bills_payments", "bills and payments" -> BILLS
                "shopping_orders", "shopping and orders" -> SHOPPING
                "shipping_deliveries", "shipping and deliveries", "delivery" -> SHIPPING
                "travel_bookings", "travel and bookings" -> TRAVEL
                "promotions_offers", "promotions and offers" -> PROMOTIONS
                "social_media", "social media" -> SOCIAL
                "technology_software", "technology and software", "tech" -> TECHNOLOGY
                "job_opportunities", "job opportunities", "career" -> JOBS
                "government_official", "government and official", "official" -> GOVERNMENT
                "security_alerts", "security alerts" -> SECURITY
                "events_invitations", "events and invitations", "calendar" -> EVENTS
                "receipts_invoices", "receipts and invoices", "invoice" -> RECEIPTS
                "updates", "updates_notifications", "updates and notifications" -> SUBSCRIPTIONS
                "spam_suspicious", "spam and suspicious", "spam and suspicious emails" -> SPAM
                "needs review", "review", "uncertain" -> NEEDS_REVIEW
                else -> entries.firstOrNull { it.key == normalized } ?: OTHER
            }
        }
    }
}

enum class EmailPriorityLevel(val key: String, val label: String) {
    CRITICAL("critical", "Critical"),
    HIGH("high", "High"),
    NORMAL("normal", "Normal"),
    LOW("low", "Low");

    companion object {
        fun fromKey(key: String?): EmailPriorityLevel = when (key?.trim()?.lowercase()) {
            "critical" -> CRITICAL
            "high" -> HIGH
            "low" -> LOW
            else -> NORMAL
        }
    }
}

enum class NewsCategory(val key: String, val label: String) {
    BREAKING("breaking", "Breaking News"),
    LOCAL("local", "Local News"),
    NATIONAL("national", "National News"),
    INTERNATIONAL("international", "International News"),
    TECHNOLOGY("technology", "Technology"),
    AI("ai", "Artificial Intelligence"),
    BUSINESS("business", "Business & Finance"),
    SCIENCE("science", "Science"),
    EDUCATION("education", "Education"),
    POLITICS("politics", "Politics"),
    SPORTS("sports", "Sports"),
    HEALTH("health", "Health"),
    ENVIRONMENT("environment", "Environment"),
    ENTERTAINMENT("entertainment", "Entertainment");

    companion object {
        fun fromKey(key: String?): NewsCategory =
            entries.firstOrNull { it.key == key?.trim()?.lowercase() } ?: NATIONAL
    }
}

enum class NewsVerificationStatus(val label: String) {
    INDEPENDENTLY_VERIFIED("Independently Verified"),
    ESTABLISHED_SOURCE("Established Source"),
    DEVELOPING("Developing Report"),
}

enum class EmailVerdict(val key: String, val label: String) {
    AUTHENTIC("authentic", "Verified"),
    SUSPICIOUS("suspicious", "Suspicious"),
    FAKE_SPAM("fake_spam", "Spam / Fake");

    companion object {
        fun fromKey(key: String?): EmailVerdict =
            entries.firstOrNull { it.key == key } ?: AUTHENTIC
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val displayName: String = "Member",
    val email: String? = null,
    val themeMode: String = "dark",
    val quietHoursEnabled: Boolean = false,
    val quietHoursStart: String = "22:00",
    val quietHoursEnd: String = "07:00",
    val criticalBypass: Boolean = true,
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val country: String = "",
    val postalCode: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val vaultPinHash: String = DEFAULT_VAULT_PIN_HASH,
    val vaultLocked: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkSession(
    @DocumentId val id: String = "",
    val category: String = "work",
    val minutes: Int = 25,
    val startedAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class HabitLog(
    @DocumentId val id: String = "",
    val category: String = "health",
    val source: String = "quick",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NoteItem(
    @DocumentId val id: String = "",
    val category: String = "focus",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReminderItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "health",
    val tier: String = "important",
    val time: String = "09:00",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdherenceEvent(
    @DocumentId val id: String = "",
    val reminderId: String? = null,
    val title: String = "",
    val category: String = "health",
    val tier: String = "important",
    val choice: String? = null,
    val reason: String? = null,
    val escalationLevel: Int = 0,
    val firedAt: Timestamp? = null,
    val resolvedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EmailMessage(
    @DocumentId val id: String = "",
    val sender: String = "",
    val subject: String = "",
    val snippet: String = "",
    val body: String = "",
    val categoryKey: String = "personal",
    val secondaryCategories: List<String> = emptyList(),
    val verdict: String = "authentic",
    val priority: String = "Medium",
    val priorityLevel: String = "normal",
    val trustScore: Int = 90,
    val importanceScore: Int = 50,
    val confidence: Int = 85,
    val important: Boolean = false,
    val read: Boolean = false,
    val needsReply: Boolean = false,
    val replyReason: String? = null,
    val suggestedReply: String? = null,
    val gmailLabelApplied: Boolean = false,
    val externalMessageId: String? = null,
    val threadId: String? = null,
    val recipients: String? = null,
    val cc: String? = null,
    val gmailLabels: List<String> = emptyList(),
    val attachmentNames: List<String> = emptyList(),
    val accountEmail: String? = null,
    val gmailUrl: String? = null,
    val summary: String? = null,
    val recommendedAction: String? = null,
    val estimatedMinutes: Int? = 5,
    val deadline: String? = null,
    val spamSignals: List<String> = emptyList(),
    val urgentSignals: List<String> = emptyList(),
    val analysisEngine: String? = "local-rules",
    val receivedAt: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContactItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val relation: String = "Caregiver",
    val email: String = "",
    val phone: String? = null,
    val notifyOnCritical: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedNewsItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val summary: String? = null,
    val source: String = "",
    val category: String = "community",
    val scope: String? = "nearby",
    val url: String? = null,
    val locationLabel: String? = null,
    val imageKey: String? = "community",
    val publishedAt: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CompanionMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    val engine: String = "gemini",
    val suggestedActionLabel: String? = null,
    val suggestedRoute: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class WeatherMetrics(
    val temperatureC: Double,
    val feelsLikeC: Double? = null,
    val humidityPct: Int? = null,
    val windKmh: Double? = null,
    val condition: String = "Clear",
    val aqiUs: Int? = null,
)

data class LocalNewsItem(
    val id: String,
    val scope: String, // "nearby", "district", "national", "international"
    val category: String,
    val title: String,
    val summary: String,
    val body: String,
    val source: String,
    val url: String? = null,
    val imageUrl: String? = null,
    val locationLabel: String,
    val distanceKm: Double? = null,
    val publishedAt: String,
    val publishedEpochMs: Long = 0L,
    val updatedAt: String? = null,
    val imageKey: String = "community", // "civic", "weather", "community"
    val weatherMetrics: WeatherMetrics? = null,
    val isLive: Boolean = false,
    val verificationStatus: NewsVerificationStatus = NewsVerificationStatus.ESTABLISHED_SOURCE,
    val sourceRefs: List<NewsSourceRef> = emptyList(),
    val aiSummary: String? = null,
    val isBreaking: Boolean = false,
    val hasConflictWarning: Boolean = false,
    val expandedRadius: Boolean = false,
)

data class NewsSourceRef(
    val publisher: String,
    val url: String,
    val publishedAt: String,
    val isEstablished: Boolean = true,
)

data class LocationSuggestion(
    val displayName: String,
    val city: String,
    val state: String,
    val country: String,
    val postalCode: String = "",
    val latitude: Double,
    val longitude: Double,
)

data class EmailRule(
    val id: String,
    val keyword: String,
    val matchField: String = "any", // "sender", "subject", "any"
    val targetCategory: EmailCategoryKey,
)

data class AiPerformanceMetrics(
    val modelUsed: String = "ready",
    val lastLatencyMs: Long = 0L,
    val cacheHit: Boolean = false,
    val cacheSize: Int = 0,
)

data class NewsPreferences(
    val radiusKm: Int = 100,
    val followedCategories: Set<String> = emptySet(),
    val hiddenCategories: Set<String> = emptySet(),
    val followedPublishers: Set<String> = emptySet(),
    val breakingAlertsEnabled: Boolean = true,
    val autoRefreshMinutes: Int = 5,
)

enum class GmailAccountStatus(val label: String) {
    CONNECTED("Connected"),
    EXPIRED("Token Expired"),
    REVOKED("Permission Revoked"),
    ERROR("Sync Error"),
}

enum class GmailSyncPhase(val label: String) {
    IDLE("Idle"),
    DISCOVERING("Discovering Mailbox"),
    SCANNING("Scanning History"),
    MONITORING("Monitoring"),
    PAUSED("Paused"),
    ERROR("Action Needed"),
}

data class GmailAccountInfo(
    val email: String,
    val connectedAtMillis: Long = System.currentTimeMillis(),
    val lastSyncTime: String? = null,
    val lastHistoryId: String? = null,
    val status: GmailAccountStatus = GmailAccountStatus.CONNECTED,
    val totalDiscovered: Int = 0,
    val totalProcessed: Int = 0,
    val totalCategorized: Int = 0,
    val failedCount: Int = 0,
    val lastError: String? = null,
)

data class GmailSyncState(
    val connected: Boolean = false,
    val accountEmail: String? = null,
    val accounts: List<GmailAccountInfo> = emptyList(),
    val phase: GmailSyncPhase = GmailSyncPhase.IDLE,
    val lastSyncTime: String? = null,
    val totalDiscovered: Int = 0,
    val processedCount: Int = 0,
    val categorizedCount: Int = 0,
    val failedCount: Int = 0,
    val labelsSynced: Int = 0,
    val hasMorePages: Boolean = false,
    val errorReport: String? = null,
    val statusMessage: String = "Connect your Gmail account to start real-time AI organization",
) {
    val remainingCount: Int get() = (totalDiscovered - processedCount).coerceAtLeast(0)
}

data class EmailAutomationSettings(
    val autoCategorize: Boolean = true,
    val historicalScanEnabled: Boolean = true,
    val newEmailMonitoring: Boolean = true,
    val autoCreateGmailLabels: Boolean = true,
    val aiSummariesEnabled: Boolean = true,
    val importantNotifications: Boolean = true,
    val urgentNotifications: Boolean = true,
    val aiPriorityDetection: Boolean = true,
    val replyDetectionEnabled: Boolean = true,
    val autoArchiveEnabled: Boolean = false, // OFF by default for safety
    val autoDeleteEnabled: Boolean = false,  // OFF by default for safety
)

data class EmailAuditEntry(
    val timestampMillis: Long = System.currentTimeMillis(),
    val action: String,
    val detail: String,
)

data class GmailSyncCheckpoint(
    val accountEmail: String,
    val nextPageToken: String? = null,
    val lastHistoryId: String? = null,
    val discovered: Int = 0,
    val processed: Int = 0,
    val categorized: Int = 0,
    val failedIds: List<String> = emptyList(),
    val initialScanComplete: Boolean = false,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
)

data class GmailThreadSummary(
    val threadId: String,
    val messageCount: Int,
    val participants: List<String>,
    val summary: String,
)

data class InsightDay(
    val dateKey: String,
    val dayLabel: String,
    val minutes: Int,
    val completions: Int,
)

data class InsightSlice(
    val category: TaskCategory,
    val minutes: Int,
    val completions: Int,
    val share: Float,
)

data class InsightDataset(
    val slices: List<InsightSlice>,
    val thisWeek: List<InsightDay>,
    val lastWeek: List<InsightDay>,
    val streak: Int,
    val completionRate: Float,
    val totalMinutes: Int,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActiveFocusSession(
    val category: TaskCategory,
    val startedAtMillis: Long,
)

data class ToastMessage(
    val text: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

private fun dayKeyFormat(): SimpleDateFormat =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getDefault() }

private fun dayLabelFormat(): SimpleDateFormat =
    SimpleDateFormat("EEE", Locale.US).apply { timeZone = TimeZone.getDefault() }

fun buildInsightDataset(
    sessions: List<WorkSession>,
    habits: List<HabitLog>,
    events: List<AdherenceEvent>,
): InsightDataset {
    val fmt = dayKeyFormat()
    val lbl = dayLabelFormat()
    val cal = Calendar.getInstance()
    val todayKey = fmt.format(cal.time)

    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val diffToMonday = if (dayOfWeek == Calendar.SUNDAY) -6 else Calendar.MONDAY - dayOfWeek
    cal.add(Calendar.DAY_OF_MONTH, diffToMonday)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)

    val thisWeekMutable = (0..6).map { offset ->
        val c = cal.clone() as Calendar
        c.add(Calendar.DAY_OF_MONTH, offset)
        MutableDay(fmt.format(c.time), lbl.format(c.time))
    }
    val lastWeekMutable = (0..6).map { offset ->
        val c = cal.clone() as Calendar
        c.add(Calendar.DAY_OF_MONTH, offset - 7)
        MutableDay(fmt.format(c.time), lbl.format(c.time))
    }
    val index = (thisWeekMutable + lastWeekMutable).associateBy { it.key }

    val minsByCat = mutableMapOf<TaskCategory, Int>()
    val compByCat = mutableMapOf<TaskCategory, Int>()
    TaskCategory.entries.forEach {
        minsByCat[it] = 0
        compByCat[it] = 0
    }

    val datesWithDone = mutableSetOf<String>()

    sessions.forEach { s ->
        val cat = TaskCategory.fromKey(s.category)
        minsByCat[cat] = (minsByCat[cat] ?: 0) + s.minutes
        val d = s.startedAt?.toDate() ?: s.createdAt?.toDate()
        if (d != null) {
            index[fmt.format(d)]?.let { it.minutes += s.minutes }
        }
    }

    habits.forEach { h ->
        val cat = TaskCategory.fromKey(h.category)
        compByCat[cat] = (compByCat[cat] ?: 0) + 1
        val d = h.createdAt?.toDate() ?: Date()
        val key = fmt.format(d)
        datesWithDone.add(key)
        index[key]?.let { it.completions += 1 }
    }

    events.filter { it.choice == "done" }.forEach { e ->
        val cat = TaskCategory.fromKey(e.category)
        compByCat[cat] = (compByCat[cat] ?: 0) + 1
        val d = e.resolvedAt?.toDate() ?: e.firedAt?.toDate() ?: e.createdAt?.toDate()
        if (d != null) {
            val key = fmt.format(d)
            datesWithDone.add(key)
            index[key]?.let { it.completions += 1 }
        }
    }

    val totalMinutes = minsByCat.values.sum()
    val slices = TaskCategory.entries.mapNotNull { cat ->
        val mins = minsByCat[cat] ?: 0
        val comps = compByCat[cat] ?: 0
        if (mins == 0 && comps == 0) null
        else InsightSlice(
            category = cat,
            minutes = mins,
            completions = comps,
            share = if (totalMinutes == 0) 0f else mins.toFloat() / totalMinutes.toFloat(),
        )
    }

    var streak = 0
    val cursor = Calendar.getInstance()
    while (datesWithDone.contains(fmt.format(cursor.time))) {
        streak++
        cursor.add(Calendar.DAY_OF_MONTH, -1)
    }
    if (streak == 0 && datesWithDone.contains(todayKey)) streak = 1

    val resolved = events.filter { !it.choice.isNullOrBlank() }
    val done = resolved.count { it.choice == "done" }
    val rate = if (resolved.isEmpty()) 0f else done.toFloat() / resolved.size.toFloat()

    return InsightDataset(
        slices = slices,
        thisWeek = thisWeekMutable.map { InsightDay(it.key, it.label, it.minutes, it.completions) },
        lastWeek = lastWeekMutable.map { InsightDay(it.key, it.label, it.minutes, it.completions) },
        streak = streak,
        completionRate = rate,
        totalMinutes = totalMinutes,
    )
}

private data class MutableDay(
    val key: String,
    val label: String,
    var minutes: Int = 0,
    var completions: Int = 0,
)
