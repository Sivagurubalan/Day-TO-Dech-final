package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.TabKey
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DailyQuoteFirstOpenDialog
import com.example.ui.components.DechBrandMark
import com.example.ui.components.WorkspaceTransitionOverlay
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompanionScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.QueriesScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.signOutGoogle
import com.example.ui.theme.DayToDechTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)

        val firebaseReady = FirebaseApp.getApps(this).isNotEmpty()
        val sessionPrefs = getSharedPreferences("dtd_session_mode", MODE_PRIVATE)

        setContent {
            var currentUser by remember {
                mutableStateOf(if (firebaseReady) Firebase.auth.currentUser else null)
            }
            var localModeActive by remember {
                mutableStateOf(sessionPrefs.getBoolean("use_local_workspace", false))
            }
            if (firebaseReady) {
                DisposableEffect(Unit) {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose { Firebase.auth.removeAuthStateListener(listener) }
                }
            }

            if (currentUser == null && !localModeActive) {
                DayToDechTheme(themeMode = "dark") {
                    AuthScreen(
                        onAuthSuccess = {
                            if (firebaseReady) {
                                sessionPrefs.edit().putBoolean("use_local_workspace", false).apply()
                                localModeActive = false
                                currentUser = Firebase.auth.currentUser
                            }
                        },
                        onContinueLocal = {
                            sessionPrefs.edit().putBoolean("use_local_workspace", true).apply()
                            localModeActive = true
                        },
                    )
                }
            } else {
                val user = currentUser
                val useLocalMode = user == null || !firebaseReady
                val activeUid = if (useLocalMode) "local_member" else user!!.uid
                val activeName = if (useLocalMode) "Local Member" else (user?.displayName ?: "Member")
                val activeEmail = if (useLocalMode) "On-device workspace" else user?.email.orEmpty()

                key(activeUid) {
                    val context = LocalContext.current
                    val vm: DayToDechViewModel = viewModel(
                        key = activeUid,
                        factory = viewModelFactory {
                            initializer {
                                DayToDechViewModel.create(
                                    context = context.applicationContext,
                                    userId = activeUid,
                                    userName = activeName,
                                    userEmail = if (useLocalMode) null else user?.email,
                                    useLocalMode = useLocalMode,
                                )
                            }
                        },
                    )
                    val profile by vm.profile.collectAsStateWithLifecycle()
                    DayToDechTheme(themeMode = profile?.themeMode ?: "dark") {
                        WorkspaceShell(
                            viewModel = vm,
                            userDisplayName = profile?.displayName ?: activeName,
                            userEmail = activeEmail,
                            isLocalMode = useLocalMode,
                            onSignOut = {
                                if (useLocalMode) {
                                    sessionPrefs.edit().putBoolean("use_local_workspace", false).apply()
                                    localModeActive = false
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun iconForTab(tab: TabKey): ImageVector = when (tab) {
    TabKey.TODAY -> Icons.Outlined.Home
    TabKey.NEWS -> Icons.Outlined.Newspaper
    TabKey.INBOX -> Icons.Outlined.MailOutline
    TabKey.QUERIES -> Icons.Outlined.Search
    TabKey.COMPANION -> Icons.Outlined.SmartToy
    TabKey.ALERTS -> Icons.Outlined.NotificationsActive
    TabKey.SERVICES -> Icons.Outlined.Explore
    TabKey.HABITS -> Icons.Outlined.TaskAlt
    TabKey.INSIGHTS -> Icons.Outlined.BarChart
    TabKey.SETTINGS -> Icons.Outlined.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkspaceShell(
    viewModel: DayToDechViewModel,
    userDisplayName: String,
    userEmail: String,
    isLocalMode: Boolean = false,
    onSignOut: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val showDailyQuoteModal by viewModel.showDailyQuoteModal.collectAsStateWithLifecycle()
    val todayQuote by viewModel.todayQuote.collectAsStateWithLifecycle()
    val favoriteQuoteIds by viewModel.favoriteQuoteIds.collectAsStateWithLifecycle()

    // Smooth workspace transition state: "Continuing <page name> workspace"
    var displayedTab by remember { mutableStateOf(activeTab) }
    var transitionTarget by remember { mutableStateOf(activeTab) }
    var showTransitionOverlay by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab) {
        if (activeTab != displayedTab) {
            transitionTarget = activeTab
            showTransitionOverlay = true
            delay(260L)
            displayedTab = activeTab
            delay(360L)
            showTransitionOverlay = false
        }
    }

    val pendingCount = remember(events) { events.count { it.choice.isNullOrBlank() } }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val bottomTabs = remember {
        listOf(TabKey.TODAY, TabKey.NEWS, TabKey.INBOX, TabKey.COMPANION, TabKey.ALERTS)
    }

    BackHandler(enabled = drawerState.isOpen || activeTab != TabKey.TODAY) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            viewModel.navigate(TabKey.TODAY)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 20.dp),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        DechBrandMark(height = 28.dp)
                    }
                    Text(
                        text = userDisplayName,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                    )
                    if (userEmail.isNotBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    TabKey.entries.forEach { tab ->
                        NavigationDrawerItem(
                            label = { Text(tab.label) },
                            icon = { Icon(iconForTab(tab), contentDescription = null) },
                            selected = activeTab == tab,
                            onClick = {
                                viewModel.navigate(tab)
                                scope.launch { drawerState.close() }
                            },
                            badge = if (tab == TabKey.ALERTS && pendingCount > 0) {
                                { Text("$pendingCount") }
                            } else null,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationDrawerItem(
                        label = { Text(if (isLocalMode) "Exit Local Workspace" else "Sign Out") },
                        icon = { Icon(Icons.Outlined.Logout, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            if (isLocalMode) {
                                onSignOut()
                            } else {
                                signOutGoogle(credentialManager, scope)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("drawer_menu_button"),
                        ) {
                            Icon(Icons.Outlined.Menu, contentDescription = "Open menu")
                        }
                    },
                    title = {
                        DechBrandMark(height = 24.dp)
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (vaultUnlocked) viewModel.lockVault()
                                else viewModel.navigate(TabKey.INBOX)
                            },
                            modifier = Modifier.testTag("topbar_vault_button"),
                        ) {
                            Icon(
                                imageVector = if (vaultUnlocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                contentDescription = if (vaultUnlocked) "Lock Email Vault" else "Open Email Vault",
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = if (isDark) "light" else "dark"
                                viewModel.setThemeMode(next)
                            },
                            modifier = Modifier.testTag("topbar_theme_button"),
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                            )
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = { viewModel.navigate(tab) },
                            icon = {
                                if (tab == TabKey.ALERTS && pendingCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$pendingCount") } }) {
                                        Icon(iconForTab(tab), contentDescription = tab.label)
                                    }
                                } else {
                                    Icon(iconForTab(tab), contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.shortLabel, maxLines = 1) },
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                val screenPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())

                AnimatedContent(
                    targetState = displayedTab,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                            slideInVertically(animationSpec = tween(260, easing = FastOutSlowInEasing)) { it / 28 })
                            .togetherWith(fadeOut(animationSpec = tween(160)))
                    },
                    label = "workspace_screen_content",
                ) { tab ->
                    when (tab) {
                        TabKey.TODAY -> TodayScreen(viewModel, screenPadding)
                        TabKey.NEWS -> NewsScreen(viewModel, screenPadding)
                        TabKey.INBOX -> InboxScreen(viewModel, screenPadding)
                        TabKey.QUERIES -> QueriesScreen(viewModel, screenPadding)
                        TabKey.COMPANION -> CompanionScreen(viewModel, screenPadding)
                        TabKey.ALERTS -> AlertsScreen(viewModel, screenPadding)
                        TabKey.SERVICES -> ServicesScreen(viewModel, screenPadding)
                        TabKey.HABITS -> HabitsScreen(viewModel, screenPadding)
                        TabKey.INSIGHTS -> InsightsScreen(viewModel, screenPadding)
                        TabKey.SETTINGS -> SettingsScreen(viewModel, screenPadding)
                    }
                }

                // Smooth loading overlay showing "Continuing <page name> workspace"
                WorkspaceTransitionOverlay(
                    visible = showTransitionOverlay,
                    targetTab = transitionTarget,
                    targetIcon = iconForTab(transitionTarget),
                    modifier = Modifier.fillMaxSize(),
                )

                // Dismissible Error Banner
                AnimatedVisibility(
                    visible = errorBanner != null,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = errorBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { viewModel.clearErrorBanner() }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Dismiss error",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }

                // Floating Toast with optional Undo action
                AnimatedVisibility(
                    visible = toast != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = innerPadding.calculateBottomPadding() + 12.dp,
                        ),
                ) {
                    toast?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 6.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    start = 18.dp,
                                    end = if (msg.onAction != null) 8.dp else 18.dp,
                                    top = 10.dp,
                                    bottom = 10.dp,
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                if (msg.actionLabel != null && msg.onAction != null) {
                                    TextButton(
                                        onClick = {
                                            msg.onAction.invoke()
                                            viewModel.dismissToast()
                                        },
                                    ) {
                                        Text(
                                            msg.actionLabel,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDailyQuoteModal) {
        DailyQuoteFirstOpenDialog(
            quote = todayQuote,
            isFavorite = todayQuote.id in favoriteQuoteIds,
            onDismiss = { viewModel.dismissDailyQuoteForToday() },
            onShuffle = { viewModel.shuffleDailyQuote() },
            onToggleFavorite = { viewModel.toggleFavoriteQuote(todayQuote.id) },
            onSaveToNotes = {
                viewModel.saveQuoteToNotes(todayQuote)
                viewModel.dismissDailyQuoteForToday()
            },
            onShare = {
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        android.content.Intent.EXTRA_TEXT,
                        "“${todayQuote.text}” — ${todayQuote.author}\n\nShared from Day-2-Dech",
                    )
                }
                runCatching {
                    context.startActivity(android.content.Intent.createChooser(shareIntent, "Share daily quote"))
                }
            },
        )
    }
}
