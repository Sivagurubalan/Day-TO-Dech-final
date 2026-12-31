package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Deterministic salted hash for Email Vault PINs matching Day-2-Dech web implementation.
 */
fun hashVaultPin(pin: String): String {
    val input = "dtd_vault_salt_v1::${pin.trim()}"
    var h1 = 0x811c9dc5u
    var h2 = 0x9e3779b9u
    for (i in input.indices) {
        val code = input[i].code.toUInt()
        h1 = (h1 xor code) * 0x01000193u
        h2 = (h2 xor (code + ((i + 1).toUInt() shl 3))) * 0x85ebca6bu
    }
    return "dtd_v1_${h1.toString(16).padStart(8, '0')}${h2.toString(16).padStart(8, '0')}"
}

val DEFAULT_VAULT_PIN_HASH: String = hashVaultPin("2468")

fun verifyVaultPin(storedHash: String?, candidate: String): Boolean {
    val trimmed = candidate.trim()
    if (trimmed.isEmpty()) return false
    val target = if (!storedHash.isNullOrBlank()) storedHash else DEFAULT_VAULT_PIN_HASH
    return hashVaultPin(trimmed) == target
}

fun formatTimer(totalSec: Long): String {
    val s = totalSec.coerceAtLeast(0L)
    val mins = s / 60L
    val secs = s % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

fun formatDurationMinutes(minutes: Int): String {
    val m = minutes.coerceAtLeast(1)
    if (m < 60) return "$m min"
    val hrs = m / 60
    val rem = m % 60
    return if (rem == 0) "$hrs hr" else "${hrs}h ${rem}m"
}

fun isCurrentlyQuietHours(enabled: Boolean, start: String, end: String): Boolean {
    if (!enabled) return false
    val cal = Calendar.getInstance()
    val nowMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val sParts = start.split(":")
    val eParts = end.split(":")
    val startMins = (sParts.getOrNull(0)?.toIntOrNull() ?: 22) * 60 + (sParts.getOrNull(1)?.toIntOrNull() ?: 0)
    val endMins = (eParts.getOrNull(0)?.toIntOrNull() ?: 7) * 60 + (eParts.getOrNull(1)?.toIntOrNull() ?: 0)
    return if (startMins <= endMins) nowMins in startMins..endMins else nowMins >= startMins || nowMins <= endMins
}

fun formatRelativeMinutes(isoOrMillis: Long?): String {
    if (isoOrMillis == null) return "Just now"
    val diffMins = ((System.currentTimeMillis() - isoOrMillis) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMins < 1 -> "Just now"
        diffMins < 60 -> "${diffMins}m ago"
        diffMins < 1440 -> "${diffMins / 60}h ago"
        else -> "${diffMins / 1440}d ago"
    }
}

fun formatShortTime(date: Date?): String {
    if (date == null) return ""
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

fun formatShortDateTime(date: Date?): String {
    if (date == null) return ""
    return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(date)
}

fun extractSenderDomain(sender: String): String {
    val match = Regex("@([a-zA-Z0-9.-]+)").find(sender.lowercase(Locale.US))
    return match?.groupValues?.getOrNull(1)?.trim().orEmpty()
}

data class LocalEmailClassification(
    val categoryKey: String,
    val secondaryCategories: List<String> = emptyList(),
    val verdict: String,
    val priority: String,
    val priorityLevel: String = "normal",
    val trustScore: Int,
    val importanceScore: Int,
    val confidence: Int = 82,
    val important: Boolean,
    val needsReply: Boolean,
    val replyReason: String? = null,
    val summary: String,
    val recommendedAction: String,
    val estimatedMinutes: Int,
    val deadline: String?,
    val spamSignals: List<String>,
    val urgentSignals: List<String>,
    val analysisEngine: String = "local-rules",
)

fun naturalSearchToGmailQueryLocal(natural: String): String {
    val q = natural.trim().lowercase(Locale.US)
    return when {
        "bank statement" in q && "year" in q -> "subject:(bank OR statement) newer_than:365d"
        "bank statement" in q -> "subject:(bank OR statement)"
        "university" in q || "college" in q || "academic" in q -> "(university OR college OR professor OR exam OR lecture)"
        "pending order" in q || "order confirmation" in q -> "(order confirmed OR awaiting shipment OR tracking)"
        "invoice" in q || "receipt" in q -> "(invoice OR receipt OR payment confirmation)"
        "travel" in q || "flight" in q || "booking" in q -> "(flight OR hotel OR itinerary OR boarding pass OR PNR)"
        "important" in q && "week" in q -> "is:important newer_than:7d"
        "need" in q && "reply" in q -> "is:unread -category:promotions -category:social"
        q.startsWith("from ") -> "from:${q.removePrefix("from ").trim()}"
        else -> natural.trim()
    }
}

fun classifyEmailLocal(
    sender: String,
    subject: String,
    body: String,
    customRules: List<EmailRule> = emptyList(),
    learnedDomains: Map<String, EmailCategoryKey> = emptyMap(),
): LocalEmailClassification {
    val senderClean = sender.trim().lowercase(Locale.US)
    val subjectClean = subject.trim().lowercase(Locale.US)
    val fullBody = body.trim()
    val text = "$sender $subject $fullBody".lowercase(Locale.US)
    val domain = extractSenderDomain(sender)

    val spamSignals = mutableListOf<String>()
    if (Regex("(lottery|jackpot|claim prize|you have won|winner|inheritance|million dollars)").containsMatchIn(text)) {
        spamSignals.add("Prize or lottery bait wording")
    }
    if (Regex("(wire transfer|western union|gift card|crypto wallet|send bitcoin|processing fee|advance fee)").containsMatchIn(text)) {
        spamSignals.add("Suspicious payment or wire transfer request")
    }
    if (Regex("(share your password|send your otp|confirm your pin|enter cvv|verify your bank pin|credit card details)").containsMatchIn(text)) {
        spamSignals.add("Requests sensitive credentials or PIN")
    }
    if (Regex("(account.*suspended|locked permanently|final warning.*24|click here immediately|verify immediately)").containsMatchIn(text)) {
        spamSignals.add("Coercive urgency tactic")
    }
    if (Regex("(@[a-z0-9-]*(paypa1|micros0ft|amaz0n|g00gle|app1e|bank-secure|verify-login|unknown-portal)[a-z0-9-]*\\.)").containsMatchIn(senderClean)) {
        spamSignals.add("Lookalike or untrusted sender domain")
    }
    if (Regex("\\.(xyz|top|click|gq|tk|ml|cf|buzz|loan)\\b").containsMatchIn(senderClean)) {
        spamSignals.add("High-risk top-level domain")
    }
    if (Regex("(bit\\.ly|tinyurl\\.com|rb\\.gy|http://\\d{1,3}\\.\\d{1,3}\\.)").containsMatchIn(text)) {
        spamSignals.add("Shortened or raw IP link inside body")
    }

    val deadlineMatch = Regex(
        "\\b(due today|by today|tomorrow(?: at \\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?)?|within \\d+\\s*(?:hours?|hrs?|days?)|(?:by|before|on) (?:monday|tuesday|wednesday|thursday|friday|saturday|sunday))\\b",
        RegexOption.IGNORE_CASE,
    ).find("$subject $fullBody")
    val deadline = deadlineMatch?.value?.replaceFirstChar { it.uppercase() }

    val urgentSignals = mutableListOf<String>()
    if (deadline != null) urgentSignals.add("Deadline: $deadline")
    if (Regex("(urgent|asap|action required|immediate|overdue|final notice)").containsMatchIn(text)) {
        urgentSignals.add("Urgent request detected")
    }

    val isAutomatedSender = Regex("(no-?reply|noreply|donotreply|automated|notifications?@|newsletter|mailer-daemon)").containsMatchIn(senderClean)
    val explicitQuestion = Regex(
        "(could you|please reply|please confirm|let me know|can you|waiting for your|send over|respond by|your feedback|what do you think|\\?)",
    ).containsMatchIn("$subjectClean ${fullBody.lowercase(Locale.US)}")
    val needsReply = spamSignals.size < 2 && !isAutomatedSender && explicitQuestion
    val replyReason = if (needsReply) "Sender asked a direct question or requested confirmation" else null

    val words = fullBody.split(Regex("\\s+")).filter { it.isNotBlank() }.size
    val readingMins = (words / 180 + 1).coerceAtLeast(1)
    val summaryBase = fullBody.ifBlank { subject }.take(180)

    // 1) Suspicious/phishing safety detection (never auto-deletes!)
    if (spamSignals.size >= 2) {
        return LocalEmailClassification(
            categoryKey = EmailCategoryKey.SPAM.key,
            verdict = "fake_spam",
            priority = "Low",
            priorityLevel = "low",
            trustScore = (28 - spamSignals.size * 7).coerceAtLeast(4),
            importanceScore = 5,
            confidence = 90,
            important = false,
            needsReply = false,
            summary = "Flagged for review as likely Spam/Phishing: ${spamSignals.first()}.",
            recommendedAction = "Do not click links, share codes, or reply to this sender.",
            estimatedMinutes = 1,
            deadline = null,
            spamSignals = spamSignals,
            urgentSignals = emptyList(),
        )
    }

    val suspicious = spamSignals.size == 1
    val trustScore = if (suspicious) 54 else 91
    val verdict = if (suspicious) "suspicious" else "authentic"

    // 2) Apply user-defined custom rules
    val matchedRule = customRules.firstOrNull { rule ->
        val kw = rule.keyword.trim().lowercase(Locale.US)
        kw.isNotEmpty() && when (rule.matchField) {
            "sender" -> senderClean.contains(kw)
            "subject" -> subjectClean.contains(kw)
            else -> text.contains(kw)
        }
    }
    if (matchedRule != null) {
        val cat = matchedRule.targetCategory
        val isImp = cat in setOf(EmailCategoryKey.IMPORTANT, EmailCategoryKey.URGENT, EmailCategoryKey.SECURITY) || urgentSignals.isNotEmpty()
        return LocalEmailClassification(
            categoryKey = cat.key,
            verdict = verdict,
            priority = if (isImp) "High" else "Normal",
            priorityLevel = if (isImp) "high" else "normal",
            trustScore = trustScore,
            importanceScore = if (isImp) 88 else 60,
            confidence = 98,
            important = isImp && !suspicious,
            needsReply = needsReply,
            replyReason = replyReason,
            summary = summaryBase,
            recommendedAction = "Sorted via your custom rule \"${matchedRule.keyword}\".",
            estimatedMinutes = readingMins + 2,
            deadline = deadline,
            spamSignals = spamSignals,
            urgentSignals = urgentSignals,
            analysisEngine = "custom-rule",
        )
    }

    // 3) Apply learned correction from prior manual recategorizations (strictly per user!)
    val learnedCat = if (domain.isNotBlank()) learnedDomains[domain] else null
    if (learnedCat != null && learnedCat != EmailCategoryKey.SPAM) {
        val isImp = learnedCat in setOf(EmailCategoryKey.IMPORTANT, EmailCategoryKey.URGENT, EmailCategoryKey.SECURITY) || deadline != null
        return LocalEmailClassification(
            categoryKey = learnedCat.key,
            verdict = verdict,
            priority = if (isImp) "High" else "Normal",
            priorityLevel = if (isImp) "high" else "normal",
            trustScore = trustScore,
            importanceScore = if (isImp) 84 else 58,
            confidence = 92,
            important = isImp && !suspicious,
            needsReply = needsReply,
            replyReason = replyReason,
            summary = summaryBase,
            recommendedAction = "Sorted using your learned preference for @$domain.",
            estimatedMinutes = readingMins + 2,
            deadline = deadline,
            spamSignals = spamSignals,
            urgentSignals = urgentSignals,
            analysisEngine = "learned-preference",
        )
    }

    fun build(
        cat: EmailCategoryKey,
        sec: List<EmailCategoryKey> = emptyList(),
        pLevel: String = "normal",
        impScore: Int = 55,
        conf: Int = 80,
        imp: Boolean = false,
        reply: Boolean = needsReply,
        action: String = "Review at your convenience.",
        mins: Int = readingMins + 1,
    ) = LocalEmailClassification(
        categoryKey = if (suspicious && conf < 75) EmailCategoryKey.NEEDS_REVIEW.key else cat.key,
        secondaryCategories = sec.filter { it != cat }.map { it.key }.take(3),
        verdict = verdict,
        priority = when (pLevel) {
            "critical" -> "Critical"
            "high" -> "High"
            "low" -> "Low"
            else -> "Normal"
        },
        priorityLevel = pLevel,
        trustScore = trustScore,
        importanceScore = impScore,
        confidence = conf,
        important = imp && !suspicious,
        needsReply = reply,
        replyReason = if (reply) replyReason ?: "Message appears to expect your response" else null,
        summary = summaryBase,
        recommendedAction = action,
        estimatedMinutes = mins,
        deadline = deadline,
        spamSignals = spamSignals,
        urgentSignals = urgentSignals,
    )

    // 4) Full 22+1 category contextual rules
    return when {
        Regex("\\b(security alert|new sign-in|new device|2fa|two-factor|verification code|otp|password changed|unauthorized|suspicious login)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.SECURITY, listOf(EmailCategoryKey.URGENT), "critical", 95, 92, true, false, "Confirm whether you recognize this account activity.", 2)

        Regex("\\b(passport|visa|government|tax authority|irs|income tax|aadhaar|municipal|court notice|official notice|ministry)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.GOVERNMENT, listOf(EmailCategoryKey.IMPORTANT), "high", 90, 86, true, needsReply, "Read official notice carefully and note deadlines.", 5)

        Regex("\\b(interview|job offer|recruiter|hiring|application received|shortlisted|career|talent acquisition|open role)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.JOBS, listOf(EmailCategoryKey.IMPORTANT), if (needsReply || deadline != null) "high" else "normal", 84, 86, true, needsReply, "Review opportunity details and respond if interested.", 5)

        Regex("\\b(electricity|water bill|broadband|utility|bill due|payment due|overdue|autopay|late fee|rent due)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.BILLS, listOf(EmailCategoryKey.FINANCE), if (deadline != null || "overdue" in text) "critical" else "high", 90, 88, true, false, "Verify amount and pay before due date.", 4)

        Regex("\\b(receipt #|invoice #|tax invoice|payment received|order receipt|e-receipt|billing receipt)\\b|charged [\$₹]").containsMatchIn(text) ->
            build(EmailCategoryKey.RECEIPTS, listOf(EmailCategoryKey.FINANCE), "low", 46, 85, false, false, "Keep for accounting and warranty records.", 2)

        Regex("\\b(bank statement|salary|payroll|deposit|transaction|credit card|debit card|loan|mutual fund|refund|upi|dividend)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.FINANCE, emptyList(), if (urgentSignals.isNotEmpty()) "high" else "normal", 78, 86, urgentSignals.isNotEmpty(), false, "Review financial statement or transaction details.", 4)

        Regex("\\b(out for delivery|shipped|tracking number|courier|dispatched|parcel|fedex|dhl|ups|bluedart|delhivery)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.SHIPPING, listOf(EmailCategoryKey.SHOPPING), "normal", 52, 86, false, false, "Track your delivery status.", 2)

        Regex("\\b(order confirmed|purchase confirmation|amazon|flipkart|cart|your order #|shopping)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.SHOPPING, emptyList(), "low", 44, 82, false, false, "Review order confirmation details.", 2)

        Regex("\\b(flight|boarding pass|hotel|booking confirmation|itinerary|pnr|train ticket|reservation|airbnb|check-in)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.TRAVEL, listOf(EmailCategoryKey.EVENTS), if (deadline != null) "high" else "normal", 76, 86, deadline != null, false, "Save itinerary dates and verify check-in.", 3)

        Regex("\\b(invitation:|rsvp|webinar|calendar invite|zoom meeting|google meet|event ticket|conference pass)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.EVENTS, emptyList(), if (deadline != null) "high" else "normal", 72, 84, deadline != null, needsReply, "Check calendar availability and RSVP.", 3)

        Regex("\\b(university|college|course|exam|exams|assignment|syllabus|professor|lecture|grade|semester|scholarship|tuition)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.EDUCATION, emptyList(), if (deadline != null) "high" else "normal", if (deadline != null) 84 else 58, 86, deadline != null, needsReply, "Review academic details or schedule deadline.", 6)

        Regex("\\b(github|gitlab|jira|pull request|deployment|build failed|api key|server|cloud console|release notes|npm|android studio|docker)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.TECHNOLOGY, listOf(EmailCategoryKey.WORK), if ("failed" in text || urgentSignals.isNotEmpty()) "high" else "normal", 64, 84, "failed" in text, needsReply, "Inspect technical update or build alert.", 4)

        Regex("\\b(client|review|deliverable|project|contract|proposal|architecture|timeline|sprint|standup|stakeholder)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.WORK, if (needsReply) listOf(EmailCategoryKey.IMPORTANT) else emptyList(), if (needsReply || deadline != null) "high" else "normal", if (needsReply || deadline != null) 84 else 62, 84, needsReply || deadline != null, needsReply, if (needsReply) "Review details and draft your reply." else "Skim for project updates.", 6)

        Regex("\\b(doctor|clinic|lab results|prescription|hospital|emergency|medical|urgent notice|action required)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.URGENT, listOf(EmailCategoryKey.IMPORTANT), "critical", 92, 84, true, needsReply, "Review promptly and act on the notice.", 5)

        Regex("\\b(subscription renewed|membership|monthly plan|annual plan|billing cycle|auto-renew|manage subscription)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.SUBSCRIPTIONS, listOf(EmailCategoryKey.BILLS), "low", 40, 82, false, false, "Confirm you still want this active subscription.", 2)

        Regex("\\b(instagram|facebook|linkedin|twitter|x\\.com|youtube|reddit|mentioned you|liked your|commented on|friend request|new follower)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.SOCIAL, emptyList(), "low", 24, 86, false, false, "Optional social notification.", 1)

        Regex("\\b(digest|newsletter|weekly roundup|edition #|substack|morning brew|unsubscribe anytime|top stories)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.NEWSLETTERS, emptyList(), "low", 22, 86, false, false, "Read later during downtime.", 5)

        Regex("% off|\\b(sale|promo|discount|coupon|flash deal|limited time offer|special offer|clearance)\\b").containsMatchIn(text) ->
            build(EmailCategoryKey.PROMOTIONS, emptyList(), "low", 16, 84, false, false, "Optional promotional offer.", 1)

        needsReply ->
            build(EmailCategoryKey.PERSONAL, emptyList(), if (deadline != null) "high" else "normal", 66, 74, deadline != null, true, "Reply when convenient.", 4)

        else ->
            build(EmailCategoryKey.NEEDS_REVIEW, emptyList(), "low", 35, 48, false, false, "Uncertain category — review and move to teach the sorter.", 2)
    }
}

fun buildEmailDigest(emails: List<EmailMessage>): String {
    if (emails.isEmpty()) return "Connect your Gmail account to scan and categorize emails."
    val important = emails.count { it.important && it.verdict != "fake_spam" }
    val replyCount = emails.count { it.needsReply && it.verdict != "fake_spam" }
    val reviewCount = emails.count { it.categoryKey == EmailCategoryKey.NEEDS_REVIEW.key }
    return "${emails.size} sorted · $important urgent · $replyCount reply · $reviewCount review"
}

fun starterReminderSeeds(): List<ReminderItem> = listOf(
    ReminderItem(title = "Morning hydration & posture check", category = "health", tier = "important", time = "08:30", enabled = true),
    ReminderItem(title = "Evening vitamins & vitals log", category = "health", tier = "critical", time = "20:00", enabled = true),
    ReminderItem(title = "Review upcoming bills in Email Vault", category = "admin", tier = "routine", time = "18:00", enabled = true),
)

fun sampleEmailSeeds(): List<EmailMessage> {
    val seeds = listOf(
        Triple(
            "billing@citypower.example",
            "Electricity Bill Due Tomorrow",
            "Hello, your monthly utility statement #CP-2026-8841 for ₹1,480 is due tomorrow at 5:00 PM. Autopay is disabled. Please pay via your bank app to avoid a late fee.",
        ),
        Triple(
            "care@wellnessclinic.example",
            "Lab Results & Prescription Renewal Ready",
            "Hi there, your routine blood panel and blood pressure review are ready in the patient portal. Dr. Nair approved your prescription renewal—pickup instructions expire Friday at 8:30 PM.",
        ),
        Triple(
            "security@accounts.example",
            "Security Alert: New Device Sign-In Verification",
            "We detected a new sign-in to your account from Chrome on desktop using your verified session key. If this was not you, change your password and review 2FA immediately.",
        ),
        Triple(
            "pm@northstarclient.example",
            "Re: Architecture Proposal Deliverable Review",
            "Thanks for sending over the draft roadmap. Before our client meeting on Friday at 11:00 AM, could you review the updated timeline in section 3 and confirm the Phase 2 estimate?",
        ),
        Triple(
            "orders@storehub.example",
            "Your Order #SH-4920 Has Shipped",
            "Great news! Your order #SH-4920 (Mechanical Keyboard) has shipped and is out for delivery tomorrow. Tracking number: SH9981234IN.",
        ),
        Triple(
            "bookings@skyair.example",
            "Flight Booking Confirmation & Boarding Pass",
            "Your flight reservation SA-402 is confirmed for Monday 07:30 AM. Web check-in opens 48 hours before departure. PNR: X9K2LP.",
        ),
        Triple(
            "digest@morningpulse.example",
            "Weekly Design & Focus Roundup Newsletter",
            "Welcome to this week's Morning Pulse digest. Inside: calm productivity habits, architecture essays, and top weekend reads. Unsubscribe anytime.",
        ),
        Triple(
            "offers@megamart.example",
            "Flash Sale: 40% Off Weekend Clearance Promo",
            "Limited time offer! Save up to 40% off electronics and home essentials with coupon WEEKEND40.",
        ),
        Triple(
            "alerts@paypa1-verify-login.xyz",
            "URGENT ACCOUNT SUSPENDED!! Verify Password Immediately",
            "FINAL WARNING: Your account will be locked permanently within 24 hours unless you verify immediately. Click here immediately at http://198.51.100.42/secure and share your password, confirm your PIN, and send your OTP.",
        ),
    )
    val now = System.currentTimeMillis()
    return seeds.mapIndexed { idx, (sender, subject, body) ->
        val c = classifyEmailLocal(sender, subject, body)
        EmailMessage(
            sender = sender,
            subject = subject,
            snippet = body.take(140) + if (body.length > 140) "…" else "",
            body = body,
            categoryKey = c.categoryKey,
            verdict = c.verdict,
            priority = c.priority,
            trustScore = c.trustScore,
            importanceScore = c.importanceScore,
            important = c.important,
            read = false,
            needsReply = c.needsReply,
            summary = c.summary,
            recommendedAction = c.recommendedAction,
            estimatedMinutes = c.estimatedMinutes,
            deadline = c.deadline,
            spamSignals = c.spamSignals,
            urgentSignals = c.urgentSignals,
            analysisEngine = c.analysisEngine,
            receivedAt = formatRelativeMinutes(now - (idx * 55L + 20L) * 60_000L),
        )
    }
}

fun createFallbackLocalNews(city: String, district: String, state: String): List<LocalNewsItem> = emptyList()
