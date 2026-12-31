package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DayToDechRepository private constructor(
    private val db: FirebaseFirestore?,
    private val localStore: LocalDayToDechStore?,
) {

    constructor(db: FirebaseFirestore) : this(db = db, localStore = null)

    constructor(
        context: Context,
        useLocalMode: Boolean = false,
        localUserId: String = "local_member",
    ) : this(
        db = if (!useLocalMode && FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id),
            )
        } else {
            null
        },
        localStore = if (useLocalMode || FirebaseApp.getApps(context.applicationContext).isEmpty()) {
            LocalDayToDechStore(context.applicationContext, localUserId)
        } else {
            null
        },
    )

    val isLocalMode: Boolean get() = localStore != null

    private val auth by lazy { Firebase.auth }

    private fun requireDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Firestore is unavailable in local workspace mode.")

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your Day-2-Dech workspace.")

    private fun userDoc(uid: String) = requireDb().collection("users").document(uid)

    private inline fun <T> Flow<T>.guardFirestore(
        uid: String,
        path: String,
        op: OperationType,
    ): Flow<T> = catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
        throw error
    }

    fun observeProfile(): Flow<UserProfile?> = localStore?.observeProfile() ?: flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, path, OperationType.GET),
        )
    }

    fun observeSessions(): Flow<List<WorkSession>> = localStore?.observeSessions() ?: observeList("sessions", WorkSession::class.java)
    fun observeHabits(): Flow<List<HabitLog>> = localStore?.observeHabits() ?: observeList("habits", HabitLog::class.java)
    fun observeNotes(): Flow<List<NoteItem>> = localStore?.observeNotes() ?: observeList("notes", NoteItem::class.java)
    fun observeReminders(): Flow<List<ReminderItem>> = localStore?.observeReminders() ?: observeList("reminders", ReminderItem::class.java)
    fun observeEvents(): Flow<List<AdherenceEvent>> = localStore?.observeEvents() ?: observeList("events", AdherenceEvent::class.java)
    fun observeEmails(): Flow<List<EmailMessage>> = localStore?.observeEmails() ?: observeList("emails", EmailMessage::class.java)
    fun observeContacts(): Flow<List<ContactItem>> = localStore?.observeContacts() ?: observeList("contacts", ContactItem::class.java)
    fun observeSavedNews(): Flow<List<SavedNewsItem>> = localStore?.observeSavedNews() ?: observeList("savedNews", SavedNewsItem::class.java)
    fun observeCompanionMessages(): Flow<List<CompanionMessage>> = localStore?.observeCompanionMessages() ?: flow {
        val uid = requireUserId()
        val path = "users/$uid/companion"
        emitAll(
            userDoc(uid).collection("companion")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(CompanionMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, path, OperationType.LIST),
        )
    }

    private fun <T> observeList(subcollection: String, clazz: Class<T>): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subcollection"
        emitAll(
            userDoc(uid).collection(subcollection)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, path, OperationType.LIST),
        )
    }

    suspend fun ensureUserInitialized(displayName: String, email: String?): Result<Unit> {
        localStore?.let { store ->
            return runCatching { store.ensureUserInitialized(displayName, email) }
        }
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "displayName" to displayName.ifBlank { "Member" }.take(120),
                    "email" to email?.take(200),
                    "themeMode" to "dark",
                    "quietHoursEnabled" to false,
                    "quietHoursStart" to "22:00",
                    "quietHoursEnd" to "07:00",
                    "criticalBypass" to true,
                    "city" to "",
                    "district" to "",
                    "state" to "",
                    "vaultPinHash" to DEFAULT_VAULT_PIN_HASH,
                    "vaultLocked" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()

                // Seed starter reminders for immediate utility
                starterReminderSeeds().forEach { rem ->
                    addReminder(rem.title, TaskCategory.fromKey(rem.category), PriorityTier.fromKey(rem.tier), rem.time)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(fields: Map<String, Any?>): Result<Unit> {
        localStore?.let { store ->
            return runCatching { store.updateProfileFields(fields) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val payload = fields.filterValues { it != null }.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logSession(category: TaskCategory, minutes: Int): Result<String> {
        localStore?.let { store ->
            return runCatching { store.logSession(category, minutes) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("sessions").document()
            path = ref.path
            val safeMinutes = minutes.coerceIn(1, 1440)
            ref.set(
                mapOf(
                    "category" to category.key,
                    "minutes" to safeMinutes,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun logHabit(category: TaskCategory, source: String = "quick"): Result<String> {
        localStore?.let { store ->
            return runCatching { store.logHabit(category, source) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/habits"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("habits").document()
            path = ref.path
            ref.set(
                mapOf(
                    "category" to category.key,
                    "source" to if (source == "manual") "manual" else "quick",
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(habitId: String): Result<Unit> =
        localStore?.let { store -> runCatching { store.deleteHabit(habitId) } } ?: deleteDoc("habits", habitId)

    suspend fun addNote(category: TaskCategory, body: String): Result<String> {
        localStore?.let { store ->
            return runCatching { store.addNote(category, body) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
        return try {
            val uid = requireUserId()
            val clean = body.trim().take(4000)
            require(clean.isNotEmpty()) { "Note body cannot be empty" }
            val ref = userDoc(uid).collection("notes").document()
            path = ref.path
            ref.set(
                mapOf(
                    "category" to category.key,
                    "body" to clean,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> =
        localStore?.let { store -> runCatching { store.deleteNote(noteId) } } ?: deleteDoc("notes", noteId)

    suspend fun addReminder(
        title: String,
        category: TaskCategory,
        tier: PriorityTier,
        time: String,
    ): Result<String> {
        localStore?.let { store ->
            return runCatching { store.addReminder(title, category, tier, time) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Reminder title cannot be empty" }
            val ref = userDoc(uid).collection("reminders").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to cleanTitle,
                    "category" to category.key,
                    "tier" to tier.key,
                    "time" to time.ifBlank { "09:00" }.take(10),
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReminder(reminderId: String, enabled: Boolean): Result<Unit> {
        localStore?.let { store ->
            return runCatching { store.toggleReminder(reminderId, enabled) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("reminders").document(reminderId)
            path = ref.path
            ref.update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun triggerEvent(reminder: ReminderItem): Result<String> {
        localStore?.let { store ->
            return runCatching { store.triggerEvent(reminder) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/events"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("events").document()
            path = ref.path
            val payload = mapOf(
                "reminderId" to reminder.id.ifBlank { null },
                "title" to reminder.title.take(200),
                "category" to reminder.category,
                "tier" to reminder.tier,
                "escalationLevel" to 0,
                "firedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveEvent(eventId: String, choice: String?, reason: String? = null): Result<Unit> {
        localStore?.let { store ->
            return runCatching { store.resolveEvent(eventId, choice, reason) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/events/$eventId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("events").document(eventId)
            path = ref.path
            val updates = mutableMapOf<String, Any?>(
                "choice" to choice,
                "reason" to reason?.take(500),
                "resolvedAt" to if (choice != null) FieldValue.serverTimestamp() else null,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun escalateEvent(eventId: String, currentLevel: Int): Result<Unit> {
        localStore?.let { store ->
            return runCatching { store.escalateEvent(eventId, currentLevel) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/events/$eventId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("events").document(eventId)
            path = ref.path
            val nextLevel = (currentLevel + 1).coerceIn(0, 2)
            ref.update(mapOf("escalationLevel" to nextLevel, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addEmail(email: EmailMessage): Result<String> {
        localStore?.let { store ->
            return runCatching { store.addEmail(email) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/emails"
        return try {
            val uid = requireUserId()
            val deterministicId = email.externalMessageId
                ?.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                ?.take(100)
                ?.takeIf { it.isNotBlank() }
                ?.let { "gm_$it" }
            val ref = if (deterministicId != null) {
                userDoc(uid).collection("emails").document(deterministicId)
            } else {
                userDoc(uid).collection("emails").document()
            }
            path = ref.path
            val payload = mapOf(
                "sender" to email.sender.trim().take(300).ifBlank { "unknown@sender" },
                "subject" to email.subject.trim().take(500).ifBlank { "No subject" },
                "snippet" to email.snippet.take(1000),
                "body" to email.body.take(20000),
                "categoryKey" to email.categoryKey,
                "secondaryCategories" to email.secondaryCategories.take(6),
                "verdict" to email.verdict,
                "priority" to email.priority,
                "priorityLevel" to email.priorityLevel.take(20),
                "trustScore" to email.trustScore.coerceIn(0, 100),
                "importanceScore" to email.importanceScore.coerceIn(0, 100),
                "confidence" to email.confidence.coerceIn(0, 100),
                "important" to email.important,
                "read" to email.read,
                "needsReply" to email.needsReply,
                "replyReason" to email.replyReason?.take(500),
                "suggestedReply" to email.suggestedReply?.take(4000),
                "gmailLabelApplied" to email.gmailLabelApplied,
                "externalMessageId" to email.externalMessageId?.take(160),
                "threadId" to email.threadId?.take(160),
                "recipients" to email.recipients?.take(500),
                "cc" to email.cc?.take(500),
                "gmailLabels" to email.gmailLabels.take(25),
                "attachmentNames" to email.attachmentNames.take(25),
                "accountEmail" to email.accountEmail?.take(200),
                "gmailUrl" to email.gmailUrl?.take(500),
                "summary" to email.summary?.take(2000),
                "recommendedAction" to email.recommendedAction?.take(1000),
                "estimatedMinutes" to email.estimatedMinutes?.coerceIn(0, 600),
                "deadline" to email.deadline?.take(200),
                "spamSignals" to email.spamSignals.take(15),
                "urgentSignals" to email.urgentSignals.take(15),
                "analysisEngine" to email.analysisEngine?.take(60),
                "receivedAt" to (email.receivedAt ?: "Just now").take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmail(emailId: String, updates: Map<String, Any?>): Result<Unit> {
        localStore?.let { store ->
            return runCatching { store.updateEmail(emailId, updates) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/emails/$emailId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("emails").document(emailId)
            path = ref.path
            val payload = updates.toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEmail(emailId: String): Result<Unit> =
        localStore?.let { store -> runCatching { store.deleteEmail(emailId) } } ?: deleteDoc("emails", emailId)

    suspend fun clearEmailsForAccount(accountEmail: String?): Result<Int> {
        localStore?.let { store ->
            return runCatching { store.clearEmailsForAccount(accountEmail) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/emails"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("emails")
            val snap = if (accountEmail.isNullOrBlank()) {
                col.get().await()
            } else {
                col.whereEqualTo("accountEmail", accountEmail.trim().lowercase()).get().await()
            }
            var deleted = 0
            snap.documents.chunked(400).forEach { chunk ->
                val batch = requireDb().batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
                deleted += chunk.size
            }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addContact(name: String, relation: String, email: String, phone: String?): Result<String> {
        localStore?.let { store ->
            return runCatching { store.addContact(name, relation, email, phone) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/contacts"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("contacts").document()
            path = ref.path
            val payload = mapOf(
                "name" to name.trim().take(120),
                "relation" to relation.trim().ifBlank { "Trusted contact" }.take(80),
                "email" to email.trim().take(200),
                "phone" to phone?.trim()?.take(40)?.ifBlank { null },
                "notifyOnCritical" to true,
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactId: String): Result<Unit> =
        localStore?.let { store -> runCatching { store.deleteContact(contactId) } } ?: deleteDoc("contacts", contactId)

    suspend fun saveNewsItem(item: LocalNewsItem): Result<String> {
        localStore?.let { store ->
            return runCatching { store.saveNewsItem(item) }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/savedNews"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("savedNews").document()
            path = ref.path
            val payload = mapOf(
                "title" to item.title.take(400),
                "summary" to item.summary.take(2000),
                "source" to item.source.take(160).ifBlank { "Local Desk" },
                "category" to item.category.take(80).ifBlank { "community" },
                "scope" to item.scope.take(40),
                "url" to item.url?.take(1000),
                "locationLabel" to item.locationLabel.take(200),
                "imageKey" to item.imageKey.take(40),
                "publishedAt" to item.publishedAt.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedNews(articleId: String): Result<Unit> =
        localStore?.let { store -> runCatching { store.deleteSavedNews(articleId) } } ?: deleteDoc("savedNews", articleId)

    suspend fun addCompanionMessage(
        role: String,
        text: String,
        engine: String = "gemini",
        suggestedActionLabel: String? = null,
        suggestedRoute: String? = null,
    ): Result<String> {
        localStore?.let { store ->
            return runCatching {
                store.addCompanionMessage(role, text, engine, suggestedActionLabel, suggestedRoute)
            }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companion"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("companion").document()
            path = ref.path
            val payload = mapOf(
                "role" to role,
                "text" to text.take(12000),
                "engine" to engine.take(60),
                "suggestedActionLabel" to suggestedActionLabel?.take(80),
                "suggestedRoute" to suggestedRoute?.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearCompanionMessages(): Result<Unit> {
        localStore?.let { store ->
            return runCatching { store.clearCompanionMessages() }
        }
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/companion"
        return try {
            val uid = requireUserId()
            val snap = userDoc(uid).collection("companion").get().await()
            val batch = requireDb().batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteDoc(subcollection: String, docId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$subcollection/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection(subcollection).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
