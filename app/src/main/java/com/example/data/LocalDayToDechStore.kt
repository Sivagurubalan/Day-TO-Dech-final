package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/**
 * Local on-device persistence store backing Day-2-Dech when Firebase / google-services.json
 * is unavailable or when the user chooses Local Workspace mode.
 *
 * Uses SharedPreferences + JSON with reactive StateFlows so every screen behaves identically
 * to the Firestore-backed workspace and preserves data across app restarts.
 */
class LocalDayToDechStore(
    context: Context,
    private val userId: String,
) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        "dtd_local_store_${userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}",
        Context.MODE_PRIVATE,
    )
    private val lock = Any()

    private val _profile = MutableStateFlow<UserProfile?>(loadProfile())
    private val _sessions = MutableStateFlow<List<WorkSession>>(loadSessions())
    private val _habits = MutableStateFlow<List<HabitLog>>(loadHabits())
    private val _notes = MutableStateFlow<List<NoteItem>>(loadNotes())
    private val _reminders = MutableStateFlow<List<ReminderItem>>(loadReminders())
    private val _events = MutableStateFlow<List<AdherenceEvent>>(loadEvents())
    private val _emails = MutableStateFlow<List<EmailMessage>>(loadEmails())
    private val _contacts = MutableStateFlow<List<ContactItem>>(loadContacts())
    private val _savedNews = MutableStateFlow<List<SavedNewsItem>>(loadSavedNews())
    private val _companion = MutableStateFlow<List<CompanionMessage>>(loadCompanion())

    fun observeProfile(): Flow<UserProfile?> = _profile.asStateFlow()
    fun observeSessions(): Flow<List<WorkSession>> = _sessions.asStateFlow()
    fun observeHabits(): Flow<List<HabitLog>> = _habits.asStateFlow()
    fun observeNotes(): Flow<List<NoteItem>> = _notes.asStateFlow()
    fun observeReminders(): Flow<List<ReminderItem>> = _reminders.asStateFlow()
    fun observeEvents(): Flow<List<AdherenceEvent>> = _events.asStateFlow()
    fun observeEmails(): Flow<List<EmailMessage>> = _emails.asStateFlow()
    fun observeContacts(): Flow<List<ContactItem>> = _contacts.asStateFlow()
    fun observeSavedNews(): Flow<List<SavedNewsItem>> = _savedNews.asStateFlow()
    fun observeCompanionMessages(): Flow<List<CompanionMessage>> = _companion.asStateFlow()

    private fun nowTs(): Timestamp = Timestamp(Date())

    fun ensureUserInitialized(displayName: String, email: String?) {
        synchronized(lock) {
            if (_profile.value == null) {
                val now = nowTs()
                val profile = UserProfile(
                    id = userId,
                    displayName = displayName.ifBlank { "Member" }.take(120),
                    email = email?.take(200),
                    themeMode = "dark",
                    quietHoursEnabled = false,
                    quietHoursStart = "22:00",
                    quietHoursEnd = "07:00",
                    criticalBypass = true,
                    city = "",
                    district = "",
                    state = "",
                    vaultPinHash = DEFAULT_VAULT_PIN_HASH,
                    vaultLocked = true,
                    createdAt = now,
                    updatedAt = now,
                )
                saveProfileLocked(profile)
                if (_reminders.value.isEmpty()) {
                    val seeds = starterReminderSeeds().map { rem ->
                        ReminderItem(
                            id = UUID.randomUUID().toString(),
                            title = rem.title,
                            category = rem.category,
                            tier = rem.tier,
                            time = rem.time,
                            enabled = true,
                            createdAt = now,
                            updatedAt = now,
                        )
                    }
                    saveRemindersLocked(seeds)
                }
            }
        }
    }

    fun updateProfileFields(fields: Map<String, Any?>) {
        synchronized(lock) {
            val current = _profile.value ?: UserProfile(id = userId, createdAt = nowTs())
            val updated = current.copy(
                displayName = (fields["displayName"] as? String) ?: current.displayName,
                email = if (fields.containsKey("email")) fields["email"] as? String else current.email,
                themeMode = (fields["themeMode"] as? String) ?: current.themeMode,
                quietHoursEnabled = (fields["quietHoursEnabled"] as? Boolean) ?: current.quietHoursEnabled,
                quietHoursStart = (fields["quietHoursStart"] as? String) ?: current.quietHoursStart,
                quietHoursEnd = (fields["quietHoursEnd"] as? String) ?: current.quietHoursEnd,
                criticalBypass = (fields["criticalBypass"] as? Boolean) ?: current.criticalBypass,
                city = (fields["city"] as? String) ?: current.city,
                district = (fields["district"] as? String) ?: current.district,
                state = (fields["state"] as? String) ?: current.state,
                country = (fields["country"] as? String) ?: current.country,
                postalCode = (fields["postalCode"] as? String) ?: current.postalCode,
                latitude = if (fields.containsKey("latitude")) (fields["latitude"] as? Number)?.toDouble() else current.latitude,
                longitude = if (fields.containsKey("longitude")) (fields["longitude"] as? Number)?.toDouble() else current.longitude,
                accuracyMeters = if (fields.containsKey("accuracyMeters")) (fields["accuracyMeters"] as? Number)?.toDouble() else current.accuracyMeters,
                vaultPinHash = (fields["vaultPinHash"] as? String) ?: current.vaultPinHash,
                vaultLocked = (fields["vaultLocked"] as? Boolean) ?: current.vaultLocked,
                updatedAt = nowTs(),
            )
            saveProfileLocked(updated)
        }
    }

    fun logSession(category: TaskCategory, minutes: Int): String {
        synchronized(lock) {
            val id = UUID.randomUUID().toString()
            val item = WorkSession(
                id = id,
                category = category.key,
                minutes = minutes.coerceIn(1, 1440),
                createdAt = nowTs(),
            )
            saveSessionsLocked(listOf(item) + _sessions.value)
            return id
        }
    }

    fun logHabit(category: TaskCategory, source: String): String {
        synchronized(lock) {
            val id = UUID.randomUUID().toString()
            val item = HabitLog(
                id = id,
                category = category.key,
                source = if (source == "manual") "manual" else "quick",
                createdAt = nowTs(),
            )
            saveHabitsLocked(listOf(item) + _habits.value)
            return id
        }
    }

    fun deleteHabit(habitId: String) {
        synchronized(lock) {
            saveHabitsLocked(_habits.value.filterNot { it.id == habitId })
        }
    }

    fun addNote(category: TaskCategory, body: String): String {
        synchronized(lock) {
            val clean = body.trim().take(4000)
            require(clean.isNotEmpty()) { "Note body cannot be empty" }
            val id = UUID.randomUUID().toString()
            val item = NoteItem(
                id = id,
                category = category.key,
                body = clean,
                createdAt = nowTs(),
            )
            saveNotesLocked(listOf(item) + _notes.value)
            return id
        }
    }

    fun deleteNote(noteId: String) {
        synchronized(lock) {
            saveNotesLocked(_notes.value.filterNot { it.id == noteId })
        }
    }

    fun addReminder(title: String, category: TaskCategory, tier: PriorityTier, time: String): String {
        synchronized(lock) {
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Reminder title cannot be empty" }
            val id = UUID.randomUUID().toString()
            val now = nowTs()
            val item = ReminderItem(
                id = id,
                title = cleanTitle,
                category = category.key,
                tier = tier.key,
                time = time.ifBlank { "09:00" }.take(10),
                enabled = true,
                createdAt = now,
                updatedAt = now,
            )
            saveRemindersLocked(listOf(item) + _reminders.value)
            return id
        }
    }

    fun toggleReminder(reminderId: String, enabled: Boolean) {
        synchronized(lock) {
            val now = nowTs()
            saveRemindersLocked(
                _reminders.value.map {
                    if (it.id == reminderId) it.copy(enabled = enabled, updatedAt = now) else it
                },
            )
        }
    }

    fun triggerEvent(reminder: ReminderItem): String {
        synchronized(lock) {
            val id = UUID.randomUUID().toString()
            val now = nowTs()
            val item = AdherenceEvent(
                id = id,
                reminderId = reminder.id.ifBlank { null },
                title = reminder.title.take(200),
                category = reminder.category,
                tier = reminder.tier,
                escalationLevel = 0,
                firedAt = now,
                createdAt = now,
                updatedAt = now,
            )
            saveEventsLocked(listOf(item) + _events.value)
            return id
        }
    }

    fun resolveEvent(eventId: String, choice: String?, reason: String?) {
        synchronized(lock) {
            val now = nowTs()
            saveEventsLocked(
                _events.value.map {
                    if (it.id == eventId) {
                        it.copy(
                            choice = choice,
                            reason = reason?.take(500),
                            resolvedAt = if (choice != null) now else null,
                            updatedAt = now,
                        )
                    } else it
                },
            )
        }
    }

    fun escalateEvent(eventId: String, currentLevel: Int) {
        synchronized(lock) {
            val now = nowTs()
            val nextLevel = (currentLevel + 1).coerceIn(0, 2)
            saveEventsLocked(
                _events.value.map {
                    if (it.id == eventId) it.copy(escalationLevel = nextLevel, updatedAt = now) else it
                },
            )
        }
    }

    fun addEmail(email: EmailMessage): String {
        synchronized(lock) {
            val deterministicId = email.externalMessageId
                ?.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                ?.take(100)
                ?.takeIf { it.isNotBlank() }
                ?.let { "gm_$it" }
            val id = deterministicId ?: UUID.randomUUID().toString()
            val now = nowTs()
            val item = email.copy(
                id = id,
                sender = email.sender.trim().take(300).ifBlank { "unknown@sender" },
                subject = email.subject.trim().take(500).ifBlank { "No subject" },
                snippet = email.snippet.take(1000),
                body = email.body.take(20000),
                receivedAt = (email.receivedAt ?: "Just now").take(80),
                createdAt = now,
                updatedAt = now,
            )
            val remaining = _emails.value.filterNot { it.id == id }
            saveEmailsLocked(listOf(item) + remaining)
            return id
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun updateEmail(emailId: String, updates: Map<String, Any?>) {
        synchronized(lock) {
            val now = nowTs()
            saveEmailsLocked(
                _emails.value.map { e ->
                    if (e.id != emailId) e
                    else e.copy(
                        categoryKey = (updates["categoryKey"] as? String) ?: e.categoryKey,
                        secondaryCategories = (updates["secondaryCategories"] as? List<String>) ?: e.secondaryCategories,
                        verdict = (updates["verdict"] as? String) ?: e.verdict,
                        priority = (updates["priority"] as? String) ?: e.priority,
                        priorityLevel = (updates["priorityLevel"] as? String) ?: e.priorityLevel,
                        trustScore = (updates["trustScore"] as? Number)?.toInt() ?: e.trustScore,
                        importanceScore = (updates["importanceScore"] as? Number)?.toInt() ?: e.importanceScore,
                        confidence = (updates["confidence"] as? Number)?.toInt() ?: e.confidence,
                        important = (updates["important"] as? Boolean) ?: e.important,
                        read = (updates["read"] as? Boolean) ?: e.read,
                        needsReply = (updates["needsReply"] as? Boolean) ?: e.needsReply,
                        replyReason = if (updates.containsKey("replyReason")) updates["replyReason"] as? String else e.replyReason,
                        suggestedReply = if (updates.containsKey("suggestedReply")) updates["suggestedReply"] as? String else e.suggestedReply,
                        gmailLabelApplied = (updates["gmailLabelApplied"] as? Boolean) ?: e.gmailLabelApplied,
                        summary = if (updates.containsKey("summary")) updates["summary"] as? String else e.summary,
                        recommendedAction = if (updates.containsKey("recommendedAction")) updates["recommendedAction"] as? String else e.recommendedAction,
                        estimatedMinutes = if (updates.containsKey("estimatedMinutes")) (updates["estimatedMinutes"] as? Number)?.toInt() else e.estimatedMinutes,
                        deadline = if (updates.containsKey("deadline")) updates["deadline"] as? String else e.deadline,
                        spamSignals = (updates["spamSignals"] as? List<String>) ?: e.spamSignals,
                        urgentSignals = (updates["urgentSignals"] as? List<String>) ?: e.urgentSignals,
                        analysisEngine = if (updates.containsKey("analysisEngine")) updates["analysisEngine"] as? String else e.analysisEngine,
                        updatedAt = now,
                    )
                },
            )
        }
    }

    fun deleteEmail(emailId: String) {
        synchronized(lock) {
            saveEmailsLocked(_emails.value.filterNot { it.id == emailId })
        }
    }

    fun clearEmailsForAccount(accountEmail: String?): Int {
        synchronized(lock) {
            val before = _emails.value
            val after = if (accountEmail.isNullOrBlank()) {
                emptyList()
            } else {
                val target = accountEmail.trim().lowercase()
                before.filterNot { it.accountEmail?.trim()?.lowercase() == target }
            }
            saveEmailsLocked(after)
            return before.size - after.size
        }
    }

    fun addContact(name: String, relation: String, email: String, phone: String?): String {
        synchronized(lock) {
            val id = UUID.randomUUID().toString()
            val item = ContactItem(
                id = id,
                name = name.trim().take(120),
                relation = relation.trim().ifBlank { "Trusted contact" }.take(80),
                email = email.trim().take(200),
                phone = phone?.trim()?.take(40)?.ifBlank { null },
                notifyOnCritical = true,
                createdAt = nowTs(),
            )
            saveContactsLocked(listOf(item) + _contacts.value)
            return id
        }
    }

    fun deleteContact(contactId: String) {
        synchronized(lock) {
            saveContactsLocked(_contacts.value.filterNot { it.id == contactId })
        }
    }

    fun saveNewsItem(item: LocalNewsItem): String {
        synchronized(lock) {
            val id = UUID.randomUUID().toString()
            val saved = SavedNewsItem(
                id = id,
                title = item.title.take(400),
                summary = item.summary.take(2000),
                source = item.source.take(160).ifBlank { "Local Desk" },
                category = item.category.take(80).ifBlank { "community" },
                scope = item.scope.take(40),
                url = item.url?.take(1000),
                locationLabel = item.locationLabel.take(200),
                imageKey = item.imageKey.take(40),
                publishedAt = item.publishedAt.take(80),
                createdAt = nowTs(),
            )
            saveSavedNewsLocked(listOf(saved) + _savedNews.value)
            return id
        }
    }

    fun deleteSavedNews(articleId: String) {
        synchronized(lock) {
            saveSavedNewsLocked(_savedNews.value.filterNot { it.id == articleId })
        }
    }

    fun addCompanionMessage(
        role: String,
        text: String,
        engine: String,
        suggestedActionLabel: String?,
        suggestedRoute: String?,
    ): String {
        synchronized(lock) {
            val id = UUID.randomUUID().toString()
            val msg = CompanionMessage(
                id = id,
                role = role,
                text = text.take(12000),
                engine = engine.take(60),
                suggestedActionLabel = suggestedActionLabel?.take(80),
                suggestedRoute = suggestedRoute?.take(60),
                createdAt = nowTs(),
            )
            saveCompanionLocked(_companion.value + msg)
            return id
        }
    }

    fun clearCompanionMessages() {
        synchronized(lock) {
            saveCompanionLocked(emptyList())
        }
    }

    // --- JSON serialization helpers ---

    private fun JSONObject.putTs(key: String, ts: Timestamp?) {
        if (ts != null) put(key, ts.toDate().time) else remove(key)
    }

    private fun JSONObject.optTs(key: String): Timestamp? =
        if (has(key) && !isNull(key)) Timestamp(Date(optLong(key))) else null

    private fun JSONObject.optStrOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key) else null

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotEmpty() } }

    private fun List<String>.toJsonArray(): JSONArray = JSONArray().also { arr ->
        forEach { arr.put(it) }
    }

    private fun loadProfile(): UserProfile? {
        val raw = prefs.getString("profile", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            UserProfile(
                id = o.optString("id", userId),
                displayName = o.optString("displayName", "Member"),
                email = o.optStrOrNull("email"),
                themeMode = o.optString("themeMode", "dark"),
                quietHoursEnabled = o.optBoolean("quietHoursEnabled", false),
                quietHoursStart = o.optString("quietHoursStart", "22:00"),
                quietHoursEnd = o.optString("quietHoursEnd", "07:00"),
                criticalBypass = o.optBoolean("criticalBypass", true),
                city = o.optString("city", ""),
                district = o.optString("district", ""),
                state = o.optString("state", ""),
                country = o.optString("country", ""),
                postalCode = o.optString("postalCode", ""),
                latitude = if (o.has("latitude") && !o.isNull("latitude")) o.optDouble("latitude") else null,
                longitude = if (o.has("longitude") && !o.isNull("longitude")) o.optDouble("longitude") else null,
                accuracyMeters = if (o.has("accuracyMeters") && !o.isNull("accuracyMeters")) o.optDouble("accuracyMeters") else null,
                vaultPinHash = o.optString("vaultPinHash", DEFAULT_VAULT_PIN_HASH),
                vaultLocked = o.optBoolean("vaultLocked", true),
                createdAt = o.optTs("createdAt"),
                updatedAt = o.optTs("updatedAt"),
            )
        }.getOrNull()
    }

    private fun saveProfileLocked(p: UserProfile) {
        val o = JSONObject().apply {
            put("id", p.id)
            put("displayName", p.displayName)
            put("email", p.email)
            put("themeMode", p.themeMode)
            put("quietHoursEnabled", p.quietHoursEnabled)
            put("quietHoursStart", p.quietHoursStart)
            put("quietHoursEnd", p.quietHoursEnd)
            put("criticalBypass", p.criticalBypass)
            put("city", p.city)
            put("district", p.district)
            put("state", p.state)
            put("country", p.country)
            put("postalCode", p.postalCode)
            put("latitude", p.latitude)
            put("longitude", p.longitude)
            put("accuracyMeters", p.accuracyMeters)
            put("vaultPinHash", p.vaultPinHash)
            put("vaultLocked", p.vaultLocked)
            putTs("createdAt", p.createdAt)
            putTs("updatedAt", p.updatedAt)
        }
        prefs.edit().putString("profile", o.toString()).apply()
        _profile.value = p
    }

    private fun <T> loadList(key: String, mapper: (JSONObject) -> T): List<T> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                runCatching { mapper(arr.getJSONObject(i)) }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    private fun <T> saveList(key: String, items: List<T>, mapper: (T) -> JSONObject): List<T> {
        val arr = JSONArray()
        items.forEach { arr.put(mapper(it)) }
        prefs.edit().putString(key, arr.toString()).apply()
        return items
    }

    private fun loadSessions() = loadList("sessions") { o ->
        WorkSession(
            id = o.optString("id"),
            category = o.optString("category", "work"),
            minutes = o.optInt("minutes", 25),
            startedAt = o.optTs("startedAt"),
            endedAt = o.optTs("endedAt"),
            createdAt = o.optTs("createdAt"),
        )
    }

    private fun saveSessionsLocked(items: List<WorkSession>) {
        _sessions.value = saveList("sessions", items) { s ->
            JSONObject().apply {
                put("id", s.id); put("category", s.category); put("minutes", s.minutes)
                putTs("startedAt", s.startedAt); putTs("endedAt", s.endedAt); putTs("createdAt", s.createdAt)
            }
        }
    }

    private fun loadHabits() = loadList("habits") { o ->
        HabitLog(
            id = o.optString("id"),
            category = o.optString("category", "health"),
            source = o.optString("source", "quick"),
            createdAt = o.optTs("createdAt"),
        )
    }

    private fun saveHabitsLocked(items: List<HabitLog>) {
        _habits.value = saveList("habits", items) { h ->
            JSONObject().apply {
                put("id", h.id); put("category", h.category); put("source", h.source)
                putTs("createdAt", h.createdAt)
            }
        }
    }

    private fun loadNotes() = loadList("notes") { o ->
        NoteItem(
            id = o.optString("id"),
            category = o.optString("category", "focus"),
            body = o.optString("body"),
            createdAt = o.optTs("createdAt"),
        )
    }

    private fun saveNotesLocked(items: List<NoteItem>) {
        _notes.value = saveList("notes", items) { n ->
            JSONObject().apply {
                put("id", n.id); put("category", n.category); put("body", n.body)
                putTs("createdAt", n.createdAt)
            }
        }
    }

    private fun loadReminders() = loadList("reminders") { o ->
        ReminderItem(
            id = o.optString("id"),
            title = o.optString("title"),
            category = o.optString("category", "health"),
            tier = o.optString("tier", "important"),
            time = o.optString("time", "09:00"),
            enabled = o.optBoolean("enabled", true),
            createdAt = o.optTs("createdAt"),
            updatedAt = o.optTs("updatedAt"),
        )
    }

    private fun saveRemindersLocked(items: List<ReminderItem>) {
        _reminders.value = saveList("reminders", items) { r ->
            JSONObject().apply {
                put("id", r.id); put("title", r.title); put("category", r.category)
                put("tier", r.tier); put("time", r.time); put("enabled", r.enabled)
                putTs("createdAt", r.createdAt); putTs("updatedAt", r.updatedAt)
            }
        }
    }

    private fun loadEvents() = loadList("events") { o ->
        AdherenceEvent(
            id = o.optString("id"),
            reminderId = o.optStrOrNull("reminderId"),
            title = o.optString("title"),
            category = o.optString("category", "health"),
            tier = o.optString("tier", "important"),
            choice = o.optStrOrNull("choice"),
            reason = o.optStrOrNull("reason"),
            escalationLevel = o.optInt("escalationLevel", 0),
            firedAt = o.optTs("firedAt"),
            resolvedAt = o.optTs("resolvedAt"),
            createdAt = o.optTs("createdAt"),
            updatedAt = o.optTs("updatedAt"),
        )
    }

    private fun saveEventsLocked(items: List<AdherenceEvent>) {
        _events.value = saveList("events", items) { e ->
            JSONObject().apply {
                put("id", e.id); put("reminderId", e.reminderId); put("title", e.title)
                put("category", e.category); put("tier", e.tier); put("choice", e.choice)
                put("reason", e.reason); put("escalationLevel", e.escalationLevel)
                putTs("firedAt", e.firedAt); putTs("resolvedAt", e.resolvedAt)
                putTs("createdAt", e.createdAt); putTs("updatedAt", e.updatedAt)
            }
        }
    }

    private fun loadEmails() = loadList("emails") { o ->
        EmailMessage(
            id = o.optString("id"),
            sender = o.optString("sender"),
            subject = o.optString("subject"),
            snippet = o.optString("snippet"),
            body = o.optString("body"),
            categoryKey = o.optString("categoryKey", "personal"),
            secondaryCategories = o.optJSONArray("secondaryCategories")?.toStringList().orEmpty(),
            verdict = o.optString("verdict", "authentic"),
            priority = o.optString("priority", "Medium"),
            priorityLevel = o.optString("priorityLevel", "normal"),
            trustScore = o.optInt("trustScore", 90),
            importanceScore = o.optInt("importanceScore", 50),
            confidence = o.optInt("confidence", 85),
            important = o.optBoolean("important", false),
            read = o.optBoolean("read", false),
            needsReply = o.optBoolean("needsReply", false),
            replyReason = o.optStrOrNull("replyReason"),
            suggestedReply = o.optStrOrNull("suggestedReply"),
            gmailLabelApplied = o.optBoolean("gmailLabelApplied", false),
            externalMessageId = o.optStrOrNull("externalMessageId"),
            threadId = o.optStrOrNull("threadId"),
            recipients = o.optStrOrNull("recipients"),
            cc = o.optStrOrNull("cc"),
            gmailLabels = o.optJSONArray("gmailLabels")?.toStringList().orEmpty(),
            attachmentNames = o.optJSONArray("attachmentNames")?.toStringList().orEmpty(),
            accountEmail = o.optStrOrNull("accountEmail"),
            gmailUrl = o.optStrOrNull("gmailUrl"),
            summary = o.optStrOrNull("summary"),
            recommendedAction = o.optStrOrNull("recommendedAction"),
            estimatedMinutes = if (o.has("estimatedMinutes") && !o.isNull("estimatedMinutes")) o.optInt("estimatedMinutes") else null,
            deadline = o.optStrOrNull("deadline"),
            spamSignals = o.optJSONArray("spamSignals")?.toStringList().orEmpty(),
            urgentSignals = o.optJSONArray("urgentSignals")?.toStringList().orEmpty(),
            analysisEngine = o.optStrOrNull("analysisEngine"),
            receivedAt = o.optStrOrNull("receivedAt"),
            createdAt = o.optTs("createdAt"),
            updatedAt = o.optTs("updatedAt"),
        )
    }

    private fun saveEmailsLocked(items: List<EmailMessage>) {
        _emails.value = saveList("emails", items) { e ->
            JSONObject().apply {
                put("id", e.id); put("sender", e.sender); put("subject", e.subject)
                put("snippet", e.snippet); put("body", e.body); put("categoryKey", e.categoryKey)
                put("secondaryCategories", e.secondaryCategories.toJsonArray())
                put("verdict", e.verdict); put("priority", e.priority); put("priorityLevel", e.priorityLevel)
                put("trustScore", e.trustScore); put("importanceScore", e.importanceScore)
                put("confidence", e.confidence); put("important", e.important); put("read", e.read)
                put("needsReply", e.needsReply); put("replyReason", e.replyReason)
                put("suggestedReply", e.suggestedReply); put("gmailLabelApplied", e.gmailLabelApplied)
                put("externalMessageId", e.externalMessageId); put("threadId", e.threadId)
                put("recipients", e.recipients); put("cc", e.cc)
                put("gmailLabels", e.gmailLabels.toJsonArray())
                put("attachmentNames", e.attachmentNames.toJsonArray())
                put("accountEmail", e.accountEmail); put("gmailUrl", e.gmailUrl)
                put("summary", e.summary); put("recommendedAction", e.recommendedAction)
                put("estimatedMinutes", e.estimatedMinutes); put("deadline", e.deadline)
                put("spamSignals", e.spamSignals.toJsonArray())
                put("urgentSignals", e.urgentSignals.toJsonArray())
                put("analysisEngine", e.analysisEngine); put("receivedAt", e.receivedAt)
                putTs("createdAt", e.createdAt); putTs("updatedAt", e.updatedAt)
            }
        }
    }

    private fun loadContacts() = loadList("contacts") { o ->
        ContactItem(
            id = o.optString("id"),
            name = o.optString("name"),
            relation = o.optString("relation", "Caregiver"),
            email = o.optString("email"),
            phone = o.optStrOrNull("phone"),
            notifyOnCritical = o.optBoolean("notifyOnCritical", true),
            createdAt = o.optTs("createdAt"),
        )
    }

    private fun saveContactsLocked(items: List<ContactItem>) {
        _contacts.value = saveList("contacts", items) { c ->
            JSONObject().apply {
                put("id", c.id); put("name", c.name); put("relation", c.relation)
                put("email", c.email); put("phone", c.phone); put("notifyOnCritical", c.notifyOnCritical)
                putTs("createdAt", c.createdAt)
            }
        }
    }

    private fun loadSavedNews() = loadList("savedNews") { o ->
        SavedNewsItem(
            id = o.optString("id"),
            title = o.optString("title"),
            summary = o.optStrOrNull("summary"),
            source = o.optString("source"),
            category = o.optString("category", "community"),
            scope = o.optStrOrNull("scope"),
            url = o.optStrOrNull("url"),
            locationLabel = o.optStrOrNull("locationLabel"),
            imageKey = o.optStrOrNull("imageKey"),
            publishedAt = o.optStrOrNull("publishedAt"),
            createdAt = o.optTs("createdAt"),
        )
    }

    private fun saveSavedNewsLocked(items: List<SavedNewsItem>) {
        _savedNews.value = saveList("savedNews", items) { n ->
            JSONObject().apply {
                put("id", n.id); put("title", n.title); put("summary", n.summary)
                put("source", n.source); put("category", n.category); put("scope", n.scope)
                put("url", n.url); put("locationLabel", n.locationLabel)
                put("imageKey", n.imageKey); put("publishedAt", n.publishedAt)
                putTs("createdAt", n.createdAt)
            }
        }
    }

    private fun loadCompanion() = loadList("companion") { o ->
        CompanionMessage(
            id = o.optString("id"),
            role = o.optString("role", "user"),
            text = o.optString("text"),
            engine = o.optString("engine", "gemini"),
            suggestedActionLabel = o.optStrOrNull("suggestedActionLabel"),
            suggestedRoute = o.optStrOrNull("suggestedRoute"),
            createdAt = o.optTs("createdAt"),
        )
    }

    private fun saveCompanionLocked(items: List<CompanionMessage>) {
        _companion.value = saveList("companion", items) { m ->
            JSONObject().apply {
                put("id", m.id); put("role", m.role); put("text", m.text)
                put("engine", m.engine); put("suggestedActionLabel", m.suggestedActionLabel)
                put("suggestedRoute", m.suggestedRoute); putTs("createdAt", m.createdAt)
            }
        }
    }
}
