package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveFocusSession
import com.example.data.AdherenceEvent
import com.example.data.AiPerformanceMetrics
import com.example.data.CompanionMessage
import com.example.data.ContactItem
import com.example.data.DEFAULT_VAULT_PIN_HASH
import com.example.data.DailyQuote
import com.example.data.DailyQuoteCatalog
import com.example.data.DailyQuoteStore
import com.example.data.DayToDechRepository
import com.example.data.EmailAuditEntry
import com.example.data.EmailAutomationSettings
import com.example.data.EmailAutomationStore
import com.example.data.EmailCategoryKey
import com.example.data.EmailMessage
import com.example.data.EmailPriorityLevel
import com.example.data.EmailRule
import com.example.data.GeminiAiRepository
import com.example.data.GmailAccountInfo
import com.example.data.GmailAccountStatus
import com.example.data.GmailApiService
import com.example.data.GmailAuthOutcome
import com.example.data.GmailOAuthManager
import com.example.data.GmailSyncEngine
import com.example.data.GmailSyncPhase
import com.example.data.GmailSyncState
import com.example.data.GmailSyncWorker
import com.example.data.HabitLog
import com.example.data.InsightDataset
import com.example.data.LiveNewsEngine
import com.example.data.LocalNewsItem
import com.example.data.LocationSuggestion
import com.example.data.LocationWeatherService
import com.example.data.NewsPipeline
import com.example.data.NewsPreferences
import com.example.data.NoteItem
import com.example.data.PriorityTier
import com.example.data.SecureTokenStore
import com.example.data.ReminderItem
import com.example.data.SavedNewsItem
import com.example.data.TabKey
import com.example.data.TaskCategory
import com.example.data.ToastMessage
import com.example.data.UserProfile
import com.example.data.WeatherMetrics
import com.example.data.WorkSession
import com.example.data.buildInsightDataset
import com.example.data.classifyEmailLocal
import com.example.data.extractSenderDomain
import com.example.data.formatShortTime
import com.example.data.hashVaultPin
import com.example.data.sampleEmailSeeds
import com.example.data.verifyVaultPin
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Date
import java.util.UUID

private const val TAG = "DayToDechVM"

class DayToDechViewModel(
    private val userId: String,
    private val userName: String,
    private val userEmail: String?,
    private val repository: DayToDechRepository,
    private val aiRepository: GeminiAiRepository,
    private val locationWeatherService: LocationWeatherService,
    private val liveNewsEngine: LiveNewsEngine,
    private val gmailApiService: GmailApiService,
    private val automationStore: EmailAutomationStore,
    private val tokenStore: SecureTokenStore,
    private val dailyQuoteStore: DailyQuoteStore,
    private val appContext: Context,
) : ViewModel() {

    private val syncEngine = GmailSyncEngine(appContext, repository, aiRepository, gmailApiService, automationStore)

    private fun <T> Flow<T>.safeFlow(fallback: T, label: String): Flow<T> = catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.e(TAG, "Stream error on $label", fsError ?: error)
        _errorBanner.value = (fsError ?: error).localizedMessage ?: "Failed to load $label"
        emit(fallback)
    }

    private val _activeTab = MutableStateFlow(TabKey.TODAY)
    val activeTab: StateFlow<TabKey> = _activeTab.asStateFlow()

    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast: StateFlow<ToastMessage?> = _toast.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _activeSession = MutableStateFlow<ActiveFocusSession?>(null)
    val activeSession: StateFlow<ActiveFocusSession?> = _activeSession.asStateFlow()

    private val _sessionSeconds = MutableStateFlow(0L)
    val sessionSeconds: StateFlow<Long> = _sessionSeconds.asStateFlow()

    private val _lastFocusCategory = MutableStateFlow(TaskCategory.WORK)
    val lastFocusCategory: StateFlow<TaskCategory> = _lastFocusCategory.asStateFlow()

    private val _liveWeather = MutableStateFlow<WeatherMetrics?>(null)
    val liveWeather: StateFlow<WeatherMetrics?> = _liveWeather.asStateFlow()

    // Real-time live news state (zero fabricated news!)
    private val _localNews = MutableStateFlow<List<LocalNewsItem>>(emptyList())
    val localNews: StateFlow<List<LocalNewsItem>> = _localNews.asStateFlow()

    private val _isNewsLoading = MutableStateFlow(false)
    val isNewsLoading: StateFlow<Boolean> = _isNewsLoading.asStateFlow()

    private val _newsStatus = MutableStateFlow("Fetching live publisher feeds…")
    val newsStatus: StateFlow<String> = _newsStatus.asStateFlow()

    private val _newsLastUpdated = MutableStateFlow<String?>(null)
    val newsLastUpdated: StateFlow<String?> = _newsLastUpdated.asStateFlow()

    private val _newsPreferences = MutableStateFlow(automationStore.loadNewsPreferences())
    val newsPreferences: StateFlow<NewsPreferences> = _newsPreferences.asStateFlow()

    private val _summarizingArticleId = MutableStateFlow<String?>(null)
    val summarizingArticleId: StateFlow<String?> = _summarizingArticleId.asStateFlow()

    private val _locationSuggestions = MutableStateFlow<List<LocationSuggestion>>(emptyList())
    val locationSuggestions: StateFlow<List<LocationSuggestion>> = _locationSuggestions.asStateFlow()

    private val _isSearchingLocation = MutableStateFlow(false)
    val isSearchingLocation: StateFlow<Boolean> = _isSearchingLocation.asStateFlow()

    private val _isLocationBusy = MutableStateFlow(false)
    val isLocationBusy: StateFlow<Boolean> = _isLocationBusy.asStateFlow()

    // High-speed AI metrics
    private val _aiMetrics = MutableStateFlow(AiPerformanceMetrics())
    val aiMetrics: StateFlow<AiPerformanceMetrics> = _aiMetrics.asStateFlow()

    // Email Vault, Rules, Learning & Gmail API OAuth Sync
    private val _isAnalyzingEmail = MutableStateFlow(false)
    val isAnalyzingEmail: StateFlow<Boolean> = _isAnalyzingEmail.asStateFlow()

    private val _isCategorizingAll = MutableStateFlow(false)
    val isCategorizingAll: StateFlow<Boolean> = _isCategorizingAll.asStateFlow()

    private val _emailRules = MutableStateFlow(automationStore.loadRules())
    val emailRules: StateFlow<List<EmailRule>> = _emailRules.asStateFlow()

    private val _learnedDomains = MutableStateFlow(automationStore.loadLearnedDomains())
    val learnedDomains: StateFlow<Map<String, EmailCategoryKey>> = _learnedDomains.asStateFlow()

    private val _gmailSyncState = MutableStateFlow(
        GmailSyncState(
            connected = automationStore.loadAccounts().any { it.status == GmailAccountStatus.CONNECTED },
            accountEmail = automationStore.loadAccounts().firstOrNull()?.email,
            accounts = automationStore.loadAccounts(),
            totalDiscovered = automationStore.loadAccounts().firstOrNull()?.totalDiscovered ?: 0,
            processedCount = automationStore.loadAccounts().firstOrNull()?.totalProcessed ?: 0,
            categorizedCount = automationStore.loadAccounts().firstOrNull()?.totalCategorized ?: 0,
            failedCount = automationStore.loadAccounts().firstOrNull()?.failedCount ?: 0,
            lastSyncTime = automationStore.loadAccounts().firstOrNull()?.lastSyncTime,
            phase = if (automationStore.loadAccounts().isNotEmpty()) GmailSyncPhase.MONITORING else GmailSyncPhase.IDLE,
            statusMessage = automationStore.loadAccounts().firstOrNull()?.let { "Connected to ${it.email}" }
                ?: "Connect your Gmail account to start real-time AI organization",
        ),
    )
    val gmailSyncState: StateFlow<GmailSyncState> = _gmailSyncState.asStateFlow()

    private val _automationSettings = MutableStateFlow(automationStore.loadAutomationSettings())
    val automationSettings: StateFlow<EmailAutomationSettings> = _automationSettings.asStateFlow()

    private val _auditLog = MutableStateFlow(automationStore.loadAuditLog())
    val auditLog: StateFlow<List<EmailAuditEntry>> = _auditLog.asStateFlow()

    private val _smartSearchQuery = MutableStateFlow("")
    val smartSearchQuery: StateFlow<String> = _smartSearchQuery.asStateFlow()

    private val _translatedGmailQuery = MutableStateFlow<String?>(null)
    val translatedGmailQuery: StateFlow<String?> = _translatedGmailQuery.asStateFlow()

    private val _searchResultExternalIds = MutableStateFlow<Set<String>?>(null)
    val searchResultExternalIds: StateFlow<Set<String>?> = _searchResultExternalIds.asStateFlow()

    private val _isSearchingEmails = MutableStateFlow(false)
    val isSearchingEmails: StateFlow<Boolean> = _isSearchingEmails.asStateFlow()

    private val _threadSummaryState = MutableStateFlow<Pair<String, String>?>(null) // emailId to summary
    val threadSummaryState: StateFlow<Pair<String, String>?> = _threadSummaryState.asStateFlow()

    private var activeGmailAccessToken: String? = null

    private val _isCompanionStreaming = MutableStateFlow(false)
    val isCompanionStreaming: StateFlow<Boolean> = _isCompanionStreaming.asStateFlow()

    private val _companionStreamingText = MutableStateFlow("")
    val companionStreamingText: StateFlow<String> = _companionStreamingText.asStateFlow()

    private val _companionError = MutableStateFlow<String?>(null)
    val companionError: StateFlow<String?> = _companionError.asStateFlow()

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    private val _verifiedGmail = MutableStateFlow<String?>(null)
    val verifiedGmail: StateFlow<String?> = _verifiedGmail.asStateFlow()

    // Daily Quote (shown automatically on first open each day)
    private val _todayQuote = MutableStateFlow(DailyQuoteCatalog.quoteForDate(DailyQuoteCatalog.todayDateKey()))
    val todayQuote: StateFlow<DailyQuote> = _todayQuote.asStateFlow()

    private val _showDailyQuoteModal = MutableStateFlow(dailyQuoteStore.shouldShowToday())
    val showDailyQuoteModal: StateFlow<Boolean> = _showDailyQuoteModal.asStateFlow()

    private val _dailyQuoteEnabled = MutableStateFlow(dailyQuoteStore.isEnabled())
    val dailyQuoteEnabled: StateFlow<Boolean> = _dailyQuoteEnabled.asStateFlow()

    private val _favoriteQuoteIds = MutableStateFlow(dailyQuoteStore.loadFavoriteIds())
    val favoriteQuoteIds: StateFlow<Set<Int>> = _favoriteQuoteIds.asStateFlow()

    val signedInEmail: String? get() = userEmail

    private var onPersistVerifiedGmail: ((String?) -> Unit)? = null
    private var lastLoadedWeatherKey: String = ""
    private var activeNewsRefreshJob: Job? = null

    val profile: StateFlow<UserProfile?> = repository.observeProfile()
        .safeFlow(null, "profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val sessions: StateFlow<List<WorkSession>> = repository.observeSessions()
        .safeFlow(emptyList(), "sessions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val habits: StateFlow<List<HabitLog>> = repository.observeHabits()
        .safeFlow(emptyList(), "habits")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notes: StateFlow<List<NoteItem>> = repository.observeNotes()
        .safeFlow(emptyList(), "notes")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reminders: StateFlow<List<ReminderItem>> = repository.observeReminders()
        .safeFlow(emptyList(), "reminders")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val events: StateFlow<List<AdherenceEvent>> = repository.observeEvents()
        .safeFlow(emptyList(), "events")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val emails: StateFlow<List<EmailMessage>> = repository.observeEmails()
        .safeFlow(emptyList(), "emails")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val contacts: StateFlow<List<ContactItem>> = repository.observeContacts()
        .safeFlow(emptyList(), "contacts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedNews: StateFlow<List<SavedNewsItem>> = repository.observeSavedNews()
        .safeFlow(emptyList(), "savedNews")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val companionMessages: StateFlow<List<CompanionMessage>> = repository.observeCompanionMessages()
        .safeFlow(emptyList(), "companion")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val insights: StateFlow<InsightDataset> = combine(sessions, habits, events) { s, h, e ->
        buildInsightDataset(s, h, e)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        buildInsightDataset(emptyList(), emptyList(), emptyList()),
    )

    // Derived personalized "News Near You" within selected radius (default 100 km)
    val nearYouNews: StateFlow<List<LocalNewsItem>> = combine(_localNews, profile, _newsPreferences) { stories, p, prefs ->
        NewsPipeline.filterLocalWithinRadius(
            stories = stories,
            userLat = p?.latitude,
            userLon = p?.longitude,
            radiusKm = prefs.radiusKm,
            city = p?.city.orEmpty(),
            state = p?.state.orEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private var timerJob: Job? = null
    private var companionJob: Job? = null
    private var toastJob: Job? = null
    private var autoNewsRefreshJob: Job? = null
    private var lastLoadedNewsKey: String = ""

    init {
        viewModelScope.launch {
            val res = repository.ensureUserInitialized(userName, userEmail)
            if (res.isFailure) {
                _errorBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to initialize profile"
            }
        }
        // Automatically fetch real live news & saved-location weather when profile hydrates or location changes
        viewModelScope.launch {
            profile.collect { p ->
                val newsKey = "${p?.city.orEmpty()}|${p?.district.orEmpty()}|${p?.state.orEmpty()}|${p?.country.orEmpty()}"
                if (lastLoadedNewsKey.isEmpty() || newsKey != lastLoadedNewsKey) {
                    lastLoadedNewsKey = newsKey
                    refreshLiveNews(forceRefresh = false)
                }
                val lat = p?.latitude
                val lon = p?.longitude
                if (lat != null && lon != null) {
                    val wKey = "${String.format(java.util.Locale.US, "%.2f,%.2f", lat, lon)}"
                    if (wKey != lastLoadedWeatherKey || _liveWeather.value == null) {
                        lastLoadedWeatherKey = wKey
                        locationWeatherService.fetchLiveWeather(lat, lon).onSuccess { w ->
                            _liveWeather.value = w
                        }
                    }
                }
            }
        }
        // Background periodic refresh loop for live news freshness
        startAutoNewsRefreshLoop()
    }

    private fun startAutoNewsRefreshLoop() {
        autoNewsRefreshJob?.cancel()
        autoNewsRefreshJob = viewModelScope.launch {
            while (true) {
                val mins = _newsPreferences.value.autoRefreshMinutes.coerceIn(2, 30)
                delay(mins * 60_000L)
                refreshLiveNews(forceRefresh = true, silent = true)
            }
        }
    }

    fun navigate(tab: TabKey) {
        _activeTab.value = tab
    }

    fun clearErrorBanner() {
        _errorBanner.value = null
    }

    fun showToast(text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        toastJob?.cancel()
        _toast.value = ToastMessage(text, actionLabel, onAction)
        toastJob = viewModelScope.launch {
            delay(3400L)
            _toast.value = null
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        _toast.value = null
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("themeMode" to mode))
                .onFailure { showToast(it.localizedMessage ?: "Could not save theme") }
        }
    }

    // Daily Quotes
    fun dismissDailyQuoteForToday() {
        dailyQuoteStore.markShownToday()
        _showDailyQuoteModal.value = false
    }

    fun openDailyQuoteModal() {
        _showDailyQuoteModal.value = true
    }

    fun shuffleDailyQuote() {
        _todayQuote.value = DailyQuoteCatalog.nextQuoteAfter(_todayQuote.value.id)
    }

    fun toggleFavoriteQuote(quoteId: Int = _todayQuote.value.id) {
        val next = dailyQuoteStore.toggleFavorite(quoteId)
        _favoriteQuoteIds.value = next
        val added = quoteId in next
        showToast(if (added) "Quote saved to favorites" else "Removed from favorite quotes")
    }

    fun saveQuoteToNotes(quote: DailyQuote = _todayQuote.value) {
        viewModelScope.launch {
            val noteBody = "“${quote.text}” — ${quote.author}\nIntention: ${quote.actionPrompt}"
            repository.addNote(TaskCategory.FOCUS, noteBody)
                .onSuccess { showToast("Saved quote to Ritual Notes") }
                .onFailure { showToast(it.localizedMessage ?: "Could not save quote") }
        }
    }

    fun setDailyQuoteEnabled(enabled: Boolean) {
        dailyQuoteStore.setEnabled(enabled)
        _dailyQuoteEnabled.value = enabled
        showToast(if (enabled) "Daily quote enabled on first open" else "Daily quote pop-up paused")
    }

    // Focus timer
    fun selectFocusCategory(cat: TaskCategory) {
        _lastFocusCategory.value = cat
    }

    fun startFocusSession(category: TaskCategory) {
        _lastFocusCategory.value = category
        val startMs = System.currentTimeMillis()
        _activeSession.value = ActiveFocusSession(category, startMs)
        _sessionSeconds.value = 0L
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_activeSession.value != null) {
                delay(1000L)
                _sessionSeconds.value = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
            }
        }
        showToast("Focus session started (${category.label})")
    }

    fun stopFocusSession() {
        val current = _activeSession.value ?: return
        val mins = ((_sessionSeconds.value + 59L) / 60L).toInt().coerceAtLeast(1)
        timerJob?.cancel()
        _activeSession.value = null
        _sessionSeconds.value = 0L
        viewModelScope.launch {
            repository.logSession(current.category, mins)
                .onSuccess { showToast("Saved ${mins}m ${current.category.label} session") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save session") }
        }
    }

    fun quickLogHabit(category: TaskCategory) {
        viewModelScope.launch {
            repository.logHabit(category)
                .onSuccess { hid ->
                    showToast("Logged ${category.label}", actionLabel = "Undo") {
                        viewModelScope.launch { repository.deleteHabit(hid) }
                    }
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to log habit") }
        }
    }

    fun addNote(category: TaskCategory, body: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            repository.addNote(category, body)
                .onSuccess { showToast("Note saved") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save note") }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId).onSuccess { showToast("Note deleted") }
        }
    }

    // Alerts & reminders
    fun addReminder(title: String, category: TaskCategory, tier: PriorityTier, time: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addReminder(title, category, tier, time)
                .onSuccess { showToast("Added reminder \"$title\"") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save reminder") }
        }
    }

    fun toggleReminder(reminder: ReminderItem) {
        viewModelScope.launch {
            repository.toggleReminder(reminder.id, !reminder.enabled)
                .onFailure { showToast(it.localizedMessage ?: "Failed to update reminder") }
        }
    }

    fun triggerReminderNow(reminder: ReminderItem) {
        viewModelScope.launch {
            repository.triggerEvent(reminder)
                .onSuccess { showToast("Triggered \"${reminder.title}\"") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to trigger alert") }
        }
    }

    fun resolveAlert(event: AdherenceEvent, choice: String, reason: String? = null) {
        viewModelScope.launch {
            repository.resolveEvent(event.id, choice, reason)
                .onSuccess {
                    val label = when (choice) {
                        "done" -> "Completed"
                        "snooze" -> "Snoozed 15m"
                        else -> "Skipped"
                    }
                    showToast("$label \"${event.title}\"", actionLabel = "Undo") {
                        viewModelScope.launch { repository.resolveEvent(event.id, null, null) }
                    }
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update alert") }
        }
    }

    fun escalateAlert(event: AdherenceEvent) {
        viewModelScope.launch {
            repository.escalateEvent(event.id, event.escalationLevel)
                .onSuccess {
                    val next = (event.escalationLevel + 1).coerceAtMost(2)
                    val msg = if (next >= 2) "Escalated to Caregiver Alert stage" else "Escalated to Stage $next"
                    showToast(msg)
                }
                .onFailure { showToast(it.localizedMessage ?: "Failed to escalate alert") }
        }
    }

    fun updateQuietHours(enabled: Boolean, start: String, end: String, criticalBypass: Boolean) {
        val timeRegex = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
        val cleanStart = start.trim()
        val cleanEnd = end.trim()
        if (!timeRegex.matches(cleanStart) || !timeRegex.matches(cleanEnd)) {
            showToast("Use valid 24-hour time format (HH:mm), e.g. 22:00")
            return
        }
        viewModelScope.launch {
            repository.updateProfileFields(
                mapOf(
                    "quietHoursEnabled" to enabled,
                    "quietHoursStart" to cleanStart,
                    "quietHoursEnd" to cleanEnd,
                    "criticalBypass" to criticalBypass,
                ),
            ).onSuccess { showToast("Quiet hours updated") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save quiet hours") }
        }
    }

    fun addContact(name: String, relation: String, email: String, phone: String?) {
        if (name.isBlank() || email.isBlank()) return
        viewModelScope.launch {
            repository.addContact(name, relation, email, phone)
                .onSuccess { showToast("Added trusted contact") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add contact") }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContact(contactId).onSuccess { showToast("Removed contact") }
        }
    }

    fun dispatchCaregiverCheckin(contact: ContactItem) {
        viewModelScope.launch {
            val rem = ReminderItem(
                title = "Caregiver check-in sent to ${contact.name}",
                category = "social",
                tier = "important",
            )
            repository.triggerEvent(rem).onSuccess { showToast("Check-in logged for ${contact.name}") }
        }
    }

    // Location, Weather & Live News Pipeline
    fun detectGpsAndWeather() {
        viewModelScope.launch {
            _isLocationBusy.value = true
            locationWeatherService.fetchCurrentGpsFix().onSuccess { fix ->
                repository.updateProfileFields(
                    mapOf(
                        "city" to fix.city,
                        "district" to fix.district,
                        "state" to fix.state,
                        "country" to fix.country,
                        "postalCode" to fix.postalCode,
                        "latitude" to fix.latitude,
                        "longitude" to fix.longitude,
                        "accuracyMeters" to fix.accuracyMeters,
                    ),
                )
                locationWeatherService.fetchLiveWeather(fix.latitude, fix.longitude).onSuccess { w ->
                    _liveWeather.value = w
                }
                showToast("Location locked · ${fix.city} (±${fix.accuracyMeters.toInt()} m)")
                refreshLiveNews(forceRefresh = true)
            }.onFailure {
                showToast(it.localizedMessage ?: "GPS unavailable")
            }
            _isLocationBusy.value = false
        }
    }

    fun searchLocations(query: String) {
        viewModelScope.launch {
            if (query.trim().length < 2) {
                _locationSuggestions.value = emptyList()
                return@launch
            }
            _isSearchingLocation.value = true
            locationWeatherService.searchLocationSuggestions(query)
                .onSuccess { _locationSuggestions.value = it }
                .onFailure { _locationSuggestions.value = emptyList() }
            _isSearchingLocation.value = false
        }
    }

    fun applyLocationSuggestion(suggestion: LocationSuggestion, postalCode: String = "") {
        viewModelScope.launch {
            repository.updateProfileFields(
                mapOf(
                    "city" to suggestion.city,
                    "district" to suggestion.city,
                    "state" to suggestion.state,
                    "country" to suggestion.country,
                    "postalCode" to postalCode.trim(),
                    "latitude" to suggestion.latitude,
                    "longitude" to suggestion.longitude,
                ),
            ).onSuccess {
                _locationSuggestions.value = emptyList()
                locationWeatherService.fetchLiveWeather(suggestion.latitude, suggestion.longitude).onSuccess { w ->
                    _liveWeather.value = w
                }
                showToast("News location set to ${suggestion.displayName}")
                refreshLiveNews(forceRefresh = true)
            }
        }
    }

    fun saveManualLocation(city: String, district: String, state: String, country: String = "", postalCode: String = "") {
        val cleanCity = city.trim()
        val cleanDist = district.trim().ifBlank { cleanCity }
        viewModelScope.launch {
            repository.updateProfileFields(
                mapOf(
                    "city" to cleanCity,
                    "district" to cleanDist,
                    "state" to state.trim(),
                    "country" to country.trim(),
                    "postalCode" to postalCode.trim(),
                ),
            ).onSuccess {
                showToast("Local briefing area updated")
                refreshLiveNews(forceRefresh = true)
            }
        }
    }

    fun clearLocationSuggestions() {
        _locationSuggestions.value = emptyList()
    }

    fun refreshLiveNews(forceRefresh: Boolean = true, silent: Boolean = false) {
        if (activeNewsRefreshJob?.isActive == true && !forceRefresh) return
        activeNewsRefreshJob?.cancel()
        activeNewsRefreshJob = viewModelScope.launch {
            if (!silent) _isNewsLoading.value = true
            val p = profile.value
            val result = liveNewsEngine.fetchLiveNews(
                city = p?.city.orEmpty(),
                district = p?.district.orEmpty(),
                state = p?.state.orEmpty(),
                country = p?.country.orEmpty(),
                userLat = p?.latitude,
                userLon = p?.longitude,
                forceRefresh = forceRefresh,
            )
            _localNews.value = result.stories
            _newsLastUpdated.value = formatShortTime(Date(result.fetchedAtMillis))
            _newsStatus.value = if (result.errorSummary != null) {
                result.errorSummary
            } else {
                "Live · ${result.feedsSucceeded}/${result.feedsAttempted} publisher feeds · ${result.stories.size} clustered stories"
            }
            if (!silent) {
                _isNewsLoading.value = false
                if (result.errorSummary != null) showToast(result.errorSummary)
            }
        }
    }

    fun summarizeArticleWithAi(article: LocalNewsItem) {
        if (_summarizingArticleId.value != null) return
        viewModelScope.launch {
            _summarizingArticleId.value = article.id
            val res = aiRepository.summarizeNewsArticle(article.title, article.source, article.body)
            _aiMetrics.value = aiRepository.lastMetrics
            res.onSuccess { summary ->
                _localNews.value = _localNews.value.map {
                    if (it.id == article.id) it.copy(aiSummary = summary) else it
                }
            }.onFailure {
                showToast("AI summary unavailable: ${it.localizedMessage ?: "retry"}")
            }
            _summarizingArticleId.value = null
        }
    }

    fun updateNewsPreferences(updated: NewsPreferences) {
        _newsPreferences.value = updated
        automationStore.saveNewsPreferences(updated)
        startAutoNewsRefreshLoop()
        showToast("News preferences updated")
    }

    fun saveNewsToBookmarks(item: LocalNewsItem) {
        viewModelScope.launch {
            repository.saveNewsItem(item)
                .onSuccess { showToast("Article saved") }
                .onFailure { showToast(it.localizedMessage ?: "Could not save article") }
        }
    }

    fun removeSavedNews(articleId: String) {
        viewModelScope.launch {
            repository.deleteSavedNews(articleId).onSuccess { showToast("Removed from saved") }
        }
    }

    // Gmail Verification & Vault
    fun hydrateVerifiedGmail(email: String?) {
        if (!email.isNullOrBlank() && _verifiedGmail.value == null) {
            _verifiedGmail.value = email.trim().lowercase()
        }
    }

    fun attachGmailPrefsPersister(persister: (String?) -> Unit) {
        onPersistVerifiedGmail = persister
    }

    fun confirmVerifiedGmail(enteredEmail: String, verifiedGoogleEmail: String): Pair<Boolean, String> {
        val cleanEntered = enteredEmail.trim().lowercase()
        val cleanVerified = verifiedGoogleEmail.trim().lowercase()
        if (cleanEntered.isEmpty() || !cleanEntered.contains("@")) {
            return false to "Please enter a valid Gmail address."
        }
        if (cleanEntered != cleanVerified) {
            return false to "Verified Google account ($cleanVerified) does not match $cleanEntered."
        }
        _verifiedGmail.value = cleanVerified
        _vaultUnlocked.value = true
        onPersistVerifiedGmail?.invoke(cleanVerified)
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("vaultLocked" to false, "email" to cleanVerified))
        }
        showToast("Gmail verified · 23-category automation ready")
        return true to "Verified $cleanVerified"
    }

    fun resetGmailVerification() {
        _verifiedGmail.value = null
        _vaultUnlocked.value = false
        _smartSearchQuery.value = ""
        _translatedGmailQuery.value = null
        _searchResultExternalIds.value = null
        _threadSummaryState.value = null
        onPersistVerifiedGmail?.invoke(null)
        disconnectGmailApi()
        viewModelScope.launch { repository.updateProfileFields(mapOf("vaultLocked" to true)) }
        showToast("Gmail unlinked. Verify again to access inbox.")
    }

    /**
     * Handles authorized OAuth access token obtained from official Google Play Services AuthorizationClient.
     * Encrypts token in Android Keystore, registers the account, triggers full paginated historical scan,
     * and schedules 15-minute WorkManager monitoring.
     */
    fun onGmailOAuthAuthorized(accessToken: String, preferredEmail: String? = null) {
        viewModelScope.launch {
            _isCategorizingAll.value = true
            val targetHint = preferredEmail?.trim()?.lowercase().orEmpty()
            val profile = gmailApiService.getProfile(accessToken).getOrNull()
            val accountEmail = profile?.emailAddress?.ifBlank { targetHint } ?: targetHint.ifBlank { _verifiedGmail.value ?: userEmail.orEmpty() }
            if (accountEmail.isBlank()) {
                _isCategorizingAll.value = false
                showToast("Could not determine connected Gmail account.")
                return@launch
            }
            activeGmailAccessToken = accessToken
            tokenStore.saveAccessToken(accountEmail, accessToken)
            _verifiedGmail.value = accountEmail
            _vaultUnlocked.value = true
            onPersistVerifiedGmail?.invoke(accountEmail)
            automationStore.appendAudit("GMAIL_CONNECTED", "Authorized $accountEmail via Google OAuth 2.0 (gmail.modify)")
            _auditLog.value = automationStore.loadAuditLog()

            val settings = _automationSettings.value
            val mode = if (settings.historicalScanEnabled) "full_scan" else "incremental"
            val state = syncEngine.runSyncBatch(
                accountEmail = accountEmail,
                accessToken = accessToken,
                mode = mode,
                maxMessagesPerRun = 40,
                useGemini = settings.autoCategorize,
                onProgress = { _gmailSyncState.value = it },
            )
            _gmailSyncState.value = state
            _auditLog.value = automationStore.loadAuditLog()
            _aiMetrics.value = aiRepository.lastMetrics

            if (settings.historicalScanEnabled && state.hasMorePages && state.phase != GmailSyncPhase.ERROR) {
                GmailSyncWorker.enqueueFullScan(appContext, accountEmail)
            }
            if (settings.newEmailMonitoring && state.phase != GmailSyncPhase.ERROR) {
                GmailSyncWorker.schedulePeriodicMonitoring(appContext, accountEmail)
            }
            _isCategorizingAll.value = false
            showToast(state.statusMessage)
        }
    }

    fun syncActiveGmailNow(mode: String = "incremental") {
        val account = _gmailSyncState.value.accountEmail ?: automationStore.loadAccounts().firstOrNull()?.email
        if (account.isNullOrBlank()) {
            showToast("Connect a Gmail account first.")
            return
        }
        viewModelScope.launch {
            _isCategorizingAll.value = true
            val token = when (val auth = GmailOAuthManager.requestOrRefreshAuthorization(appContext, account)) {
                is GmailAuthOutcome.Authorized -> {
                    tokenStore.saveAccessToken(account, auth.accessToken)
                    activeGmailAccessToken = auth.accessToken
                    auth.accessToken
                }
                else -> tokenStore.getAccessToken(account) ?: activeGmailAccessToken
            }
            if (token.isNullOrBlank()) {
                _gmailSyncState.value = _gmailSyncState.value.copy(
                    phase = GmailSyncPhase.ERROR,
                    errorReport = "Authorization expired. Tap Reconnect Gmail to refresh.",
                    statusMessage = "Authorization expired. Tap Reconnect Gmail to refresh.",
                )
                _isCategorizingAll.value = false
                showToast("Session expired — please tap Connect / Reconnect Gmail.")
                return@launch
            }
            val state = syncEngine.runSyncBatch(
                accountEmail = account,
                accessToken = token,
                mode = mode,
                maxMessagesPerRun = if (mode == "full_scan") 50 else 30,
                useGemini = _automationSettings.value.autoCategorize,
                onProgress = { _gmailSyncState.value = it },
            )
            _gmailSyncState.value = state
            _auditLog.value = automationStore.loadAuditLog()
            _aiMetrics.value = aiRepository.lastMetrics
            if (mode == "full_scan" && state.hasMorePages && state.phase != GmailSyncPhase.ERROR) {
                GmailSyncWorker.enqueueFullScan(appContext, account)
            }
            _isCategorizingAll.value = false
            showToast(state.statusMessage)
        }
    }

    fun connectAndSyncGmailApi(oauthAccessToken: String) {
        val token = oauthAccessToken.trim()
        if (token.length < 20) {
            showToast("Enter a valid Gmail OAuth 2.0 access token")
            return
        }
        onGmailOAuthAuthorized(token, _verifiedGmail.value ?: userEmail)
    }

    fun disconnectGmailApi(accountEmail: String? = null, deleteSyncedData: Boolean = false) {
        val targetEmail = accountEmail ?: _gmailSyncState.value.accountEmail ?: automationStore.loadAccounts().firstOrNull()?.email
        viewModelScope.launch {
            if (!targetEmail.isNullOrBlank()) {
                val storedTok = tokenStore.getAccessToken(targetEmail, allowExpired = true) ?: activeGmailAccessToken
                if (!storedTok.isNullOrBlank()) gmailApiService.revokeAccessToken(storedTok)
                tokenStore.clearToken(targetEmail)
                GmailSyncWorker.cancelForAccount(appContext, targetEmail)
                automationStore.removeAccount(targetEmail)
                if (deleteSyncedData) {
                    repository.clearEmailsForAccount(targetEmail)
                    automationStore.clearProcessedIds()
                }
                automationStore.appendAudit("GMAIL_DISCONNECTED", "Revoked & disconnected $targetEmail (deleted=$deleteSyncedData)")
            } else {
                activeGmailAccessToken?.let { gmailApiService.revokeAccessToken(it) }
                tokenStore.clearAll()
            }
            activeGmailAccessToken = null
            val remaining = automationStore.loadAccounts()
            _gmailSyncState.value = GmailSyncState(
                connected = remaining.any { it.status == GmailAccountStatus.CONNECTED },
                accountEmail = remaining.firstOrNull()?.email,
                accounts = remaining,
                phase = if (remaining.isEmpty()) GmailSyncPhase.IDLE else GmailSyncPhase.MONITORING,
                statusMessage = if (remaining.isEmpty()) "Disconnected & token revoked" else "Connected to ${remaining.first().email}",
            )
            _auditLog.value = automationStore.loadAuditLog()
            showToast(if (deleteSyncedData) "Gmail revoked & synced data deleted" else "Gmail disconnected & token revoked")
        }
    }

    fun updateAutomationSettings(next: EmailAutomationSettings) {
        _automationSettings.value = next
        automationStore.saveAutomationSettings(next)
        automationStore.appendAudit("SETTINGS_UPDATED", "autoCat=${next.autoCategorize}, monitor=${next.newEmailMonitoring}, labels=${next.autoCreateGmailLabels}")
        _auditLog.value = automationStore.loadAuditLog()
        val acct = _gmailSyncState.value.accountEmail
        if (!acct.isNullOrBlank()) {
            if (next.newEmailMonitoring) GmailSyncWorker.schedulePeriodicMonitoring(appContext, acct)
            else GmailSyncWorker.cancelForAccount(appContext, acct)
        }
        showToast("Automation settings saved")
    }

    fun resetLearnedPreferences() {
        automationStore.clearLearnedDomains()
        _learnedDomains.value = emptyMap()
        automationStore.appendAudit("LEARNING_RESET", "Cleared all per-user learned domain rules")
        _auditLog.value = automationStore.loadAuditLog()
        showToast("Learned classification preferences reset")
    }

    fun updateEmailPriority(email: EmailMessage, priorityLevel: EmailPriorityLevel) {
        val legacyPriority = when (priorityLevel) {
            EmailPriorityLevel.CRITICAL -> "Critical"
            EmailPriorityLevel.HIGH -> "High"
            EmailPriorityLevel.NORMAL -> "Normal"
            EmailPriorityLevel.LOW -> "Low"
        }
        viewModelScope.launch {
            repository.updateEmail(
                email.id,
                mapOf(
                    "priorityLevel" to priorityLevel.key,
                    "priority" to legacyPriority,
                    "important" to (priorityLevel == EmailPriorityLevel.CRITICAL || priorityLevel == EmailPriorityLevel.HIGH || email.important),
                ),
            ).onSuccess { showToast("Priority set to ${priorityLevel.label}") }
        }
    }

    fun runSmartSearch(query: String) {
        _smartSearchQuery.value = query
        if (query.trim().length < 2) {
            _translatedGmailQuery.value = null
            _searchResultExternalIds.value = null
            return
        }
        viewModelScope.launch {
            _isSearchingEmails.value = true
            val gmailQ = aiRepository.translateNaturalSearchToGmailQuery(query).getOrDefault(query)
            _translatedGmailQuery.value = gmailQ
            val acct = _gmailSyncState.value.accountEmail
            val tok = acct?.let { tokenStore.getAccessToken(it) } ?: activeGmailAccessToken
            if (!tok.isNullOrBlank()) {
                val res = gmailApiService.searchMessageIds(tok, gmailQ, 40)
                if (res.isSuccess) {
                    _searchResultExternalIds.value = res.getOrDefault(emptyList()).toSet()
                }
            }
            _isSearchingEmails.value = false
        }
    }

    fun summarizeEmailThread(email: EmailMessage) {
        val tid = email.threadId ?: return
        val acct = email.accountEmail ?: _gmailSyncState.value.accountEmail
        viewModelScope.launch {
            val tok = acct?.let { tokenStore.getAccessToken(it) } ?: activeGmailAccessToken
            if (tok.isNullOrBlank()) {
                _threadSummaryState.value = email.id to (email.summary ?: "Connect Gmail OAuth to fetch full thread messages.")
                return@launch
            }
            val msgs = gmailApiService.getThread(tok, tid).getOrNull().orEmpty()
            val summary = if (msgs.isNotEmpty()) {
                aiRepository.summarizeEmailThread(msgs).getOrElse { email.summary ?: "Could not summarize thread." }
            } else {
                email.summary ?: "No additional thread messages found."
            }
            _threadSummaryState.value = email.id to summary
        }
    }

    fun generateReplyDraft(email: EmailMessage, guidance: String = "", onDraftReady: (String) -> Unit) {
        viewModelScope.launch {
            val res = aiRepository.draftEmailReply(email.sender, email.subject, email.body.ifBlank { email.snippet }, guidance)
            res.onSuccess { draft ->
                repository.updateEmail(email.id, mapOf("suggestedReply" to draft))
                onDraftReady(draft)
            }.onFailure {
                showToast("Could not draft reply: ${it.localizedMessage ?: "retry"}")
            }
        }
    }

    /**
     * Sends a reply ONLY after explicit user confirmation inside the UI dialog.
     */
    fun sendUserApprovedReply(email: EmailMessage, approvedBody: String, onDone: (Boolean) -> Unit) {
        val cleanBody = approvedBody.trim()
        if (cleanBody.isEmpty()) {
            onDone(false)
            return
        }
        val acct = email.accountEmail ?: _gmailSyncState.value.accountEmail
        val recipient = Regex("<([^>]+)>").find(email.sender)?.groupValues?.getOrNull(1) ?: email.sender.trim()
        viewModelScope.launch {
            val tok = acct?.let { tokenStore.getAccessToken(it) } ?: activeGmailAccessToken
            if (tok.isNullOrBlank()) {
                showToast("Reconnect Gmail to send your approved reply.")
                onDone(false)
                return@launch
            }
            val res = gmailApiService.sendApprovedReply(tok, recipient, email.subject, cleanBody, email.threadId)
            res.onSuccess {
                repository.updateEmail(email.id, mapOf("needsReply" to false, "suggestedReply" to cleanBody))
                automationStore.appendAudit("REPLY_SENT", "User-approved reply sent for thread ${email.threadId ?: "single"}")
                _auditLog.value = automationStore.loadAuditLog()
                showToast("Approved reply sent via Gmail")
                onDone(true)
            }.onFailure {
                showToast("Failed to send reply: ${it.localizedMessage ?: "check OAuth permission"}")
                onDone(false)
            }
        }
    }

    fun unlockVault(pin: String): Boolean {
        val stored = profile.value?.vaultPinHash ?: DEFAULT_VAULT_PIN_HASH
        val ok = verifyVaultPin(stored, pin)
        if (ok) {
            _vaultUnlocked.value = true
            viewModelScope.launch { repository.updateProfileFields(mapOf("vaultLocked" to false)) }
            showToast("Email Vault unlocked")
        }
        return ok
    }

    fun lockVault() {
        _vaultUnlocked.value = false
        viewModelScope.launch { repository.updateProfileFields(mapOf("vaultLocked" to true)) }
        showToast("Email Vault locked")
    }

    fun updateVaultPin(
        currentPin: String,
        newPin: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ): Pair<Boolean, String> {
        val stored = profile.value?.vaultPinHash ?: DEFAULT_VAULT_PIN_HASH
        if (!verifyVaultPin(stored, currentPin)) {
            onResult(false, "Current PIN is incorrect.")
            return false to "Current PIN is incorrect."
        }
        val cleanNext = newPin.trim()
        if (cleanNext.length < 4 || cleanNext.length > 8 || !cleanNext.all { it.isDigit() }) {
            onResult(false, "New PIN must be 4–8 digits.")
            return false to "New PIN must be 4–8 digits."
        }
        val hash = hashVaultPin(cleanNext)
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("vaultPinHash" to hash))
                .onSuccess {
                    showToast("Vault PIN updated")
                    onResult(true, "Vault PIN updated successfully.")
                }
                .onFailure {
                    val msg = it.localizedMessage ?: "Failed to save new PIN."
                    showToast(msg)
                    onResult(false, msg)
                }
        }
        return true to "Updating Vault PIN…"
    }

    // Custom rules & correction learning
    fun addEmailRule(keyword: String, matchField: String, targetCategory: EmailCategoryKey) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return
        val updated = _emailRules.value + EmailRule(
            id = UUID.randomUUID().toString(),
            keyword = clean,
            matchField = matchField,
            targetCategory = targetCategory,
        )
        _emailRules.value = updated
        automationStore.saveRules(updated)
        showToast("Rule added: \"$clean\" → ${targetCategory.label}")
    }

    fun deleteEmailRule(ruleId: String) {
        val updated = _emailRules.value.filterNot { it.id == ruleId }
        _emailRules.value = updated
        automationStore.saveRules(updated)
        showToast("Rule removed")
    }

    private fun buildLearnedHintsString(): String =
        _learnedDomains.value.entries.take(10).joinToString("\n") { (d, c) -> "- @$d -> ${c.key}" }

    fun seedSampleEmails() {
        viewModelScope.launch {
            _isAnalyzingEmail.value = true
            sampleEmailSeeds().forEach { repository.addEmail(it) }
            _isAnalyzingEmail.value = false
            showToast("Loaded 9 sample emails across categories")
        }
    }

    fun analyzeAndAddEmail(sender: String, subject: String, body: String, useGemini: Boolean = true) {
        if (subject.isBlank() && body.isBlank()) return
        viewModelScope.launch {
            _isAnalyzingEmail.value = true
            val safeSender = sender.ifBlank { "unknown@sender" }
            val safeSubject = subject.ifBlank { "Untitled message" }
            val safeBody = body.ifBlank { subject }

            val local = classifyEmailLocal(safeSender, safeSubject, safeBody, _emailRules.value, _learnedDomains.value)
            val useAi = useGemini && local.analysisEngine != "custom-rule"

            if (useAi) {
                val aiRes = aiRepository.analyzeEmailWithGemini(safeSender, safeSubject, safeBody, buildLearnedHintsString())
                _aiMetrics.value = aiRepository.lastMetrics
                aiRes.onSuccess { a ->
                    repository.addEmail(
                        EmailMessage(
                            sender = safeSender,
                            subject = safeSubject,
                            snippet = safeBody.take(140),
                            body = safeBody,
                            categoryKey = a.categoryKey,
                            secondaryCategories = a.secondaryCategories,
                            verdict = a.verdict,
                            priority = a.priority,
                            priorityLevel = a.priorityLevel,
                            trustScore = a.trustScore,
                            importanceScore = a.importanceScore,
                            confidence = a.confidence,
                            important = a.important,
                            read = false,
                            needsReply = a.needsReply,
                            replyReason = a.replyReason,
                            suggestedReply = a.suggestedReply,
                            summary = a.summary,
                            recommendedAction = a.recommendedAction,
                            estimatedMinutes = a.estimatedMinutes,
                            deadline = a.deadline,
                            spamSignals = a.spamSignals,
                            urgentSignals = a.urgentSignals,
                            analysisEngine = a.modelUsed,
                            receivedAt = "Just now",
                        ),
                    )
                    showToast("Sorted into ${EmailCategoryKey.fromKey(a.categoryKey).label} (${a.modelUsed})")
                    _isAnalyzingEmail.value = false
                    return@launch
                }.onFailure { err ->
                    Log.w(TAG, "Gemini email analysis unavailable, using local classifier", err)
                    showToast("AI busy · sorted with local 23-category rules")
                }
            }

            repository.addEmail(
                EmailMessage(
                    sender = safeSender,
                    subject = safeSubject,
                    snippet = safeBody.take(140),
                    body = safeBody,
                    categoryKey = local.categoryKey,
                    secondaryCategories = local.secondaryCategories,
                    verdict = local.verdict,
                    priority = local.priority,
                    priorityLevel = local.priorityLevel,
                    trustScore = local.trustScore,
                    importanceScore = local.importanceScore,
                    confidence = local.confidence,
                    important = local.important,
                    read = false,
                    needsReply = local.needsReply,
                    replyReason = local.replyReason,
                    summary = local.summary,
                    recommendedAction = local.recommendedAction,
                    estimatedMinutes = local.estimatedMinutes,
                    deadline = local.deadline,
                    spamSignals = local.spamSignals,
                    urgentSignals = local.urgentSignals,
                    analysisEngine = local.analysisEngine,
                    receivedAt = "Just now",
                ),
            )
            _isAnalyzingEmail.value = false
        }
    }

    fun toggleEmailRead(email: EmailMessage) {
        viewModelScope.launch { repository.updateEmail(email.id, mapOf("read" to !email.read)) }
    }

    fun toggleEmailImportant(email: EmailMessage) {
        viewModelScope.launch { repository.updateEmail(email.id, mapOf("important" to !email.important)) }
    }

    fun markEmailSpam(email: EmailMessage, isSpam: Boolean) {
        val nextCat = if (isSpam) EmailCategoryKey.SPAM else EmailCategoryKey.PERSONAL
        recategorizeEmail(email, nextCat)
    }

    fun deleteEmail(emailId: String) {
        viewModelScope.launch { repository.deleteEmail(emailId).onSuccess { showToast("Email deleted") } }
    }

    /**
     * Manually recategorizes an email AND learns sender domain preference for future automation.
     */
    fun recategorizeEmail(email: EmailMessage, newCategory: EmailCategoryKey) {
        val isSpam = newCategory == EmailCategoryKey.SPAM
        val domain = extractSenderDomain(email.sender)
        if (domain.isNotBlank()) {
            automationStore.recordDomainCorrection(domain, newCategory)
            _learnedDomains.value = automationStore.loadLearnedDomains()
        }
        val updates = mutableMapOf<String, Any?>(
            "categoryKey" to newCategory.key,
            "verdict" to if (isSpam) "fake_spam" else if (email.verdict == "fake_spam") "authentic" else email.verdict,
            "important" to if (isSpam) false else (newCategory in setOf(EmailCategoryKey.IMPORTANT, EmailCategoryKey.URGENT) || email.important),
            "needsReply" to if (isSpam) false else email.needsReply,
            "priorityLevel" to when {
                isSpam -> "low"
                newCategory == EmailCategoryKey.URGENT -> "high"
                newCategory == EmailCategoryKey.IMPORTANT -> if (email.priorityLevel == "critical") "critical" else "high"
                else -> email.priorityLevel
            },
            "priority" to when {
                isSpam -> "Low"
                newCategory == EmailCategoryKey.URGENT -> "High"
                newCategory == EmailCategoryKey.IMPORTANT -> if (email.priorityLevel == "critical") "Critical" else "High"
                else -> email.priority
            },
            "trustScore" to when {
                isSpam -> email.trustScore.coerceAtMost(24)
                email.verdict == "fake_spam" -> 88
                else -> email.trustScore
            },
        )
        viewModelScope.launch {
            repository.updateEmail(email.id, updates)
                .onSuccess {
                    val learnHint = if (domain.isNotBlank()) " · learned @$domain" else ""
                    showToast("Moved to ${newCategory.label}$learnHint")
                }
                .onFailure { showToast(it.localizedMessage ?: "Could not update category") }
        }
    }

    /**
     * Parallelized batch categorization across all inbox emails with bounded concurrency (3 workers).
     */
    fun autoCategorizeAllEmails(useGemini: Boolean = true) {
        val list = emails.value
        if (list.isEmpty() || _isCategorizingAll.value) return
        viewModelScope.launch {
            _isCategorizingAll.value = true
            val gate = Semaphore(3)
            val hints = buildLearnedHintsString()
            val rules = _emailRules.value
            val learned = _learnedDomains.value

            val results = coroutineScope {
                list.map { email ->
                    async {
                        gate.withPermit {
                            val local = classifyEmailLocal(email.sender, email.subject, email.body.ifBlank { email.snippet }, rules, learned)
                            val aiAnalysis = if (useGemini && local.analysisEngine != "custom-rule") {
                                aiRepository.analyzeEmailWithGemini(email.sender, email.subject, email.body.ifBlank { email.snippet }, hints).getOrNull()
                            } else null

                            val ok = if (aiAnalysis != null) {
                                repository.updateEmail(
                                    email.id,
                                    mapOf(
                                        "categoryKey" to aiAnalysis.categoryKey,
                                        "secondaryCategories" to aiAnalysis.secondaryCategories,
                                        "verdict" to aiAnalysis.verdict,
                                        "priority" to aiAnalysis.priority,
                                        "priorityLevel" to aiAnalysis.priorityLevel,
                                        "trustScore" to aiAnalysis.trustScore,
                                        "importanceScore" to aiAnalysis.importanceScore,
                                        "confidence" to aiAnalysis.confidence,
                                        "important" to aiAnalysis.important,
                                        "needsReply" to aiAnalysis.needsReply,
                                        "replyReason" to aiAnalysis.replyReason,
                                        "suggestedReply" to aiAnalysis.suggestedReply,
                                        "summary" to aiAnalysis.summary,
                                        "recommendedAction" to aiAnalysis.recommendedAction,
                                        "estimatedMinutes" to aiAnalysis.estimatedMinutes,
                                        "deadline" to aiAnalysis.deadline,
                                        "spamSignals" to aiAnalysis.spamSignals,
                                        "urgentSignals" to aiAnalysis.urgentSignals,
                                        "analysisEngine" to aiAnalysis.modelUsed,
                                    ),
                                ).isSuccess
                            } else {
                                repository.updateEmail(
                                    email.id,
                                    mapOf(
                                        "categoryKey" to local.categoryKey,
                                        "secondaryCategories" to local.secondaryCategories,
                                        "verdict" to local.verdict,
                                        "priority" to local.priority,
                                        "priorityLevel" to local.priorityLevel,
                                        "trustScore" to local.trustScore,
                                        "importanceScore" to local.importanceScore,
                                        "confidence" to local.confidence,
                                        "important" to local.important,
                                        "needsReply" to local.needsReply,
                                        "replyReason" to local.replyReason,
                                        "summary" to local.summary,
                                        "recommendedAction" to local.recommendedAction,
                                        "estimatedMinutes" to local.estimatedMinutes,
                                        "deadline" to local.deadline,
                                        "spamSignals" to local.spamSignals,
                                        "urgentSignals" to local.urgentSignals,
                                        "analysisEngine" to local.analysisEngine,
                                    ),
                                ).isSuccess
                            }
                            ok to (aiAnalysis != null)
                        }
                    }
                }.awaitAll()
            }
            _aiMetrics.value = aiRepository.lastMetrics
            _isCategorizingAll.value = false
            val updated = results.count { it.first }
            val aiHits = results.count { it.second }
            val note = if (aiHits > 0) "$aiHits via AI" else "local rules"
            showToast("Sorted $updated emails across 23 categories ($note)")
        }
    }

    // High-Speed Companion AI (Streaming + Smart Routing + Cache)
    fun askCompanion(question: String) {
        val clean = question.trim()
        if (clean.isEmpty() || _isCompanionStreaming.value) return
        _companionError.value = null
        _companionStreamingText.value = ""
        _isCompanionStreaming.value = true

        val historySnapshot = companionMessages.value
        val pendingCount = events.value.count { it.choice.isNullOrBlank() }
        val impEmails = emails.value.count { it.important && it.verdict != "fake_spam" }
        val replyEmails = emails.value.count { it.needsReply && it.verdict != "fake_spam" }
        val spamEmails = emails.value.count { it.verdict == "fake_spam" }
        val loc = profile.value?.let { listOf(it.city, it.state, it.country).filter { s -> s.isNotBlank() }.joinToString(", ") }.orEmpty()
        val workspaceContext = """
            Workspace context (for user $userName):
            - Streak: ${insights.value.streak} days | Focus: ${insights.value.totalMinutes} min
            - Pending alerts: $pendingCount
            - Inbox: $impEmails urgent, $replyEmails need reply, $spamEmails spam
            - Location: ${loc.ifBlank { "not set" }}
        """.trimIndent()

        companionJob = viewModelScope.launch {
            repository.addCompanionMessage("user", clean, engine = "user")
            val result = aiRepository.streamCompanionReply(
                history = historySnapshot,
                userQuestion = clean,
                workspaceContext = workspaceContext,
                onDelta = { partial -> _companionStreamingText.value = partial },
            )
            _aiMetrics.value = aiRepository.lastMetrics
            result.onSuccess { fullReply ->
                repository.addCompanionMessage("assistant", fullReply, engine = aiRepository.lastMetrics.modelUsed)
            }.onFailure { err ->
                _companionError.value = err.localizedMessage ?: "Failed to reach Gemini AI. Please retry."
            }
            _companionStreamingText.value = ""
            _isCompanionStreaming.value = false
        }
    }

    fun stopCompanionStream() {
        companionJob?.cancel()
        val partial = _companionStreamingText.value
        if (partial.isNotBlank()) {
            viewModelScope.launch {
                repository.addCompanionMessage("assistant", partial, engine = aiRepository.lastMetrics.modelUsed)
            }
        }
        _companionStreamingText.value = ""
        _isCompanionStreaming.value = false
    }

    fun clearCompanionChat() {
        companionJob?.cancel()
        _companionStreamingText.value = ""
        _companionError.value = null
        _isCompanionStreaming.value = false
        viewModelScope.launch {
            repository.clearCompanionMessages().onSuccess { showToast("Companion chat cleared") }
        }
    }

    companion object {
        fun create(
            context: Context,
            userId: String,
            userName: String,
            userEmail: String?,
            useLocalMode: Boolean = false,
        ): DayToDechViewModel {
            val prefs = context.applicationContext.getSharedPreferences(
                "dtd_gmail_verify_$userId",
                Context.MODE_PRIVATE,
            )
            val appCtx = context.applicationContext
            return DayToDechViewModel(
                userId = userId,
                userName = userName,
                userEmail = userEmail,
                repository = DayToDechRepository(
                    context = appCtx,
                    useLocalMode = useLocalMode,
                    localUserId = userId,
                ),
                aiRepository = GeminiAiRepository(),
                locationWeatherService = LocationWeatherService(appCtx),
                liveNewsEngine = LiveNewsEngine(),
                gmailApiService = GmailApiService(),
                automationStore = EmailAutomationStore(appCtx, userId),
                tokenStore = SecureTokenStore(appCtx, userId),
                dailyQuoteStore = DailyQuoteStore(appCtx, userId),
                appContext = appCtx,
            ).also { vm ->
                vm.hydrateVerifiedGmail(prefs.getString("verified_gmail", null))
                vm.attachGmailPrefsPersister { email ->
                    if (email.isNullOrBlank()) prefs.edit().remove("verified_gmail").apply()
                    else prefs.edit().putString("verified_gmail", email).apply()
                }
            }
        }
    }
}
