package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.LocalNewsItem
import com.example.data.NewsCategory
import com.example.data.NewsPreferences
import com.example.data.NewsVerificationStatus
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DechBadge
import com.example.ui.components.DechCard
import com.example.ui.components.DechChip
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechScreenHeader
import com.example.ui.components.DechSecondaryButton
import com.example.ui.components.DechSectionTitle
import com.example.ui.theme.MonoFontFamily

@Composable
fun NewsScreen(
    viewModel: DayToDechViewModel,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val allStories by viewModel.localNews.collectAsStateWithLifecycle()
    val nearYouStories by viewModel.nearYouNews.collectAsStateWithLifecycle()
    val savedNews by viewModel.savedNews.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val isLocationBusy by viewModel.isLocationBusy.collectAsStateWithLifecycle()
    val isNewsLoading by viewModel.isNewsLoading.collectAsStateWithLifecycle()
    val newsStatus by viewModel.newsStatus.collectAsStateWithLifecycle()
    val newsLastUpdated by viewModel.newsLastUpdated.collectAsStateWithLifecycle()
    val newsPrefs by viewModel.newsPreferences.collectAsStateWithLifecycle()
    val summarizingId by viewModel.summarizingArticleId.collectAsStateWithLifecycle()
    val locationSuggestions by viewModel.locationSuggestions.collectAsStateWithLifecycle()
    val isSearchingLocation by viewModel.isSearchingLocation.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showPrefsDialog by remember { mutableStateOf(false) }
    var selectedArticle by remember { mutableStateOf<LocalNewsItem?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) viewModel.detectGpsAndWeather()
        else viewModel.showToast("Location permission denied — use manual search instead")
    }

    val openUrl: (String?) -> Unit = { url ->
        if (!url.isNullOrBlank() && (url.startsWith("https://") || url.startsWith("http://"))) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onFailure { viewModel.showToast("No browser found for link") }
        }
    }

    val locationHeader = listOfNotNull(
        profile?.city?.takeIf { it.isNotBlank() },
        profile?.state?.takeIf { it.isNotBlank() },
        profile?.country?.takeIf { it.isNotBlank() },
    ).joinToString(", ").ifBlank { "Location not set" }

    val savedTitles = remember(savedNews) { savedNews.map { it.title }.toSet() }
    val breakingStories = remember(allStories) { allStories.filter { it.isBreaking }.take(5) }

    val filteredStories = remember(allStories, searchQuery, selectedCategory, newsPrefs) {
        val q = searchQuery.trim().lowercase()
        allStories.filter { item ->
            val hidden = newsPrefs.hiddenCategories.contains(item.category) && !item.isBreaking
            val catOk = when (selectedCategory) {
                "all" -> !hidden
                "breaking" -> item.isBreaking
                "local" -> item.scope == "nearby" || item.scope == "district"
                "national" -> item.scope == "national"
                "international" -> item.scope == "international"
                else -> item.category == selectedCategory
            }
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.summary.lowercase().contains(q) ||
                item.source.lowercase().contains(q)
            catOk && queryOk
        }.sortedWith(
            compareByDescending<LocalNewsItem> { newsPrefs.followedCategories.contains(it.category) }
                .thenByDescending { it.isBreaking }
                .thenByDescending { it.publishedEpochMs },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("news_screen"),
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
                eyebrow = "Verified Multi-Source Live Engine",
                title = "Live News",
                subtitle = newsLastUpdated?.let { "$newsStatus · Updated $it" } ?: newsStatus,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.refreshLiveNews(forceRefresh = true) },
                            enabled = !isNewsLoading,
                            modifier = Modifier.testTag("news_refresh_button"),
                        ) {
                            if (isNewsLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Outlined.Refresh, contentDescription = "Refresh live news")
                        }
                        IconButton(
                            onClick = { showPrefsDialog = true },
                            modifier = Modifier.testTag("news_prefs_button"),
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Personalize news")
                        }
                    }
                },
            )
        }

        // 1. NEWS NEAR YOU — TOP PRIORITY (100 km Haversine Radius)
        item {
            DechCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("News Near You", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = locationHeader,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (profile?.city.isNullOrBlank()) {
                                "Enable GPS or search your city for local news within ${newsPrefs.radiusKm} km."
                            } else {
                                "Prioritizing local news within ${newsPrefs.radiusKm} km."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (liveWeather != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Outlined.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                "${liveWeather!!.temperatureC.toInt()}°C",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DechPrimaryButton(
                        text = if (isLocationBusy) "Locating…" else "Use GPS",
                        enabled = !isLocationBusy,
                        onClick = {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("news_gps_button"),
                    )
                    DechSecondaryButton(
                        text = "Search Area",
                        onClick = { showLocationDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("news_edit_area_button"),
                    )
                }
                Spacer(Modifier.height(10.dp))
                // Adjustable radius selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(25, 50, 100, 250, 500).forEach { km ->
                        DechChip(
                            label = "$km km",
                            selected = newsPrefs.radiusKm == km,
                            onClick = { viewModel.updateNewsPreferences(newsPrefs.copy(radiusKm = km)) },
                        )
                    }
                }
            }
        }

        // Local stories preview right beneath News Near You header
        if (selectedCategory == "all" && nearYouStories.isNotEmpty()) {
            items(nearYouStories.take(4), key = { "near_${it.id}" }) { story ->
                LiveNewsCard(
                    story = story,
                    isSaved = savedTitles.contains(story.title),
                    isSummarizing = summarizingId == story.id,
                    onClick = { selectedArticle = story },
                    onSave = { viewModel.saveNewsToBookmarks(story) },
                    onOpenSource = { openUrl(story.url) },
                    onSummarize = { viewModel.summarizeArticleWithAi(story) },
                )
            }
        }

        // Search & 14 Categories filter bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text("Search live headlines or publishers…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("news_search_input"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DechChip(label = "All", selected = selectedCategory == "all", onClick = { selectedCategory = "all" })
                    DechChip(label = "Saved (${savedNews.size})", selected = selectedCategory == "saved", onClick = { selectedCategory = "saved" })
                    NewsCategory.entries.forEach { cat ->
                        DechChip(
                            label = cat.label,
                            selected = selectedCategory == cat.key,
                            onClick = { selectedCategory = cat.key },
                        )
                    }
                }
            }
        }

        // Skeleton loading placeholders
        if (isNewsLoading && allStories.isEmpty()) {
            items(3) {
                DechCard(contentPadding = 16.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.4f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
            }
        }

        if (selectedCategory == "saved") {
            if (savedNews.isEmpty()) {
                item {
                    DechCard {
                        Text(
                            "No saved articles yet. Bookmark any verified report to keep it in Firestore.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(savedNews, key = { it.id }) { saved ->
                    DechCard(contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                DechBadge(label = saved.category, tone = "primary")
                                Spacer(Modifier.height(6.dp))
                                Text(saved.title, style = MaterialTheme.typography.titleMedium)
                                if (!saved.summary.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        saved.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "${saved.source} · ${saved.publishedAt.orEmpty()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!saved.url.isNullOrBlank()) {
                                    IconButton(onClick = { openUrl(saved.url) }) {
                                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open saved article")
                                    }
                                }
                                IconButton(onClick = { viewModel.removeSavedNews(saved.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove saved article")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (selectedCategory == "all" && breakingStories.isNotEmpty()) {
                item {
                    DechSectionTitle(title = "Breaking & Developing")
                }
            }
            if (!isNewsLoading && filteredStories.isEmpty()) {
                item {
                    DechCard {
                        Text(
                            "No live stories match this filter right now. Tap Refresh to poll publishers.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(filteredStories, key = { it.id }) { story ->
                    LiveNewsCard(
                        story = story,
                        isSaved = savedTitles.contains(story.title),
                        isSummarizing = summarizingId == story.id,
                        onClick = { selectedArticle = story },
                        onSave = { viewModel.saveNewsToBookmarks(story) },
                        onOpenSource = { openUrl(story.url) },
                        onSummarize = { viewModel.summarizeArticleWithAi(story) },
                    )
                }
            }
        }
    }

    selectedArticle?.let { current ->
        val live = allStories.firstOrNull { it.id == current.id } ?: current
        AlertDialog(
            onDismissRequest = { selectedArticle = null },
            title = { Text(live.title, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DechBadge(
                            label = live.verificationStatus.label,
                            tone = when (live.verificationStatus) {
                                NewsVerificationStatus.INDEPENDENTLY_VERIFIED -> "success"
                                NewsVerificationStatus.ESTABLISHED_SOURCE -> "primary"
                                NewsVerificationStatus.DEVELOPING -> "warning"
                            },
                        )
                        if (live.isBreaking) DechBadge(label = "Breaking", tone = "critical")
                        if (live.expandedRadius) DechBadge(label = "Expanded Region", tone = "warning")
                    }
                    Text(
                        "Published ${live.publishedAt}${live.updatedAt?.let { " · $it" } ?: ""} · ${live.locationLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!live.aiSummary.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "AI-GENERATED SUMMARY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(live.aiSummary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        DechSecondaryButton(
                            text = if (summarizingId == live.id) "Summarizing…" else "Generate AI Summary",
                            enabled = summarizingId == null,
                            onClick = { viewModel.summarizeArticleWithAi(live) },
                        )
                    }
                    Text(live.body, style = MaterialTheme.typography.bodyMedium)
                    if (live.sourceRefs.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Sources (${live.sourceRefs.size})", style = MaterialTheme.typography.labelMedium)
                        live.sourceRefs.forEach { ref ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { openUrl(ref.url) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${ref.publisher} · ${ref.publishedAt}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open source", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveNewsToBookmarks(live)
                        selectedArticle = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (!live.url.isNullOrBlank()) {
                        TextButton(onClick = { openUrl(live.url) }) { Text("Read Original") }
                    }
                    TextButton(onClick = { selectedArticle = null }) { Text("Close") }
                }
            },
        )
    }

    if (showLocationDialog) {
        LocationSearchDialog(
            currentCity = profile?.city.orEmpty(),
            currentState = profile?.state.orEmpty(),
            currentCountry = profile?.country.orEmpty(),
            currentPostal = profile?.postalCode.orEmpty(),
            suggestions = locationSuggestions,
            isSearching = isSearchingLocation,
            onSearch = viewModel::searchLocations,
            onSelectSuggestion = { s, postal ->
                viewModel.applyLocationSuggestion(s, postal)
                showLocationDialog = false
            },
            onSaveManual = { c, s, co, p ->
                viewModel.saveManualLocation(c, c, s, co, p)
                viewModel.clearLocationSuggestions()
                showLocationDialog = false
            },
            onDismiss = {
                viewModel.clearLocationSuggestions()
                showLocationDialog = false
            },
        )
    }

    if (showPrefsDialog) {
        NewsPreferencesDialog(
            prefs = newsPrefs,
            onSave = {
                viewModel.updateNewsPreferences(it)
                showPrefsDialog = false
            },
            onDismiss = { showPrefsDialog = false },
        )
    }
}

@Composable
private fun LiveNewsCard(
    story: LocalNewsItem,
    isSaved: Boolean,
    isSummarizing: Boolean,
    onClick: () -> Unit,
    onSave: () -> Unit,
    onOpenSource: () -> Unit,
    onSummarize: () -> Unit,
) {
    DechCard(
        modifier = Modifier.clickable(onClick = onClick),
        tone = if (story.isBreaking) "critical" else "default",
        contentPadding = 0.dp,
    ) {
        if (!story.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = story.imageUrl,
                contentDescription = story.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
            )
        }
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (story.isBreaking) DechBadge(label = "Breaking", tone = "critical")
                    DechBadge(
                        label = when (story.verificationStatus) {
                            NewsVerificationStatus.INDEPENDENTLY_VERIFIED -> "${story.sourceRefs.size} Sources Verified"
                            NewsVerificationStatus.ESTABLISHED_SOURCE -> "Established"
                            NewsVerificationStatus.DEVELOPING -> "Developing"
                        },
                        tone = when (story.verificationStatus) {
                            NewsVerificationStatus.INDEPENDENTLY_VERIFIED -> "success"
                            NewsVerificationStatus.ESTABLISHED_SOURCE -> "primary"
                            NewsVerificationStatus.DEVELOPING -> "warning"
                        },
                    )
                    if (story.expandedRadius) DechBadge(label = "Expanded", tone = "warning")
                }
                IconButton(onClick = onSave) {
                    Icon(
                        imageVector = if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isSaved) "Saved" else "Save article",
                    )
                }
            }
            Text(
                story.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                story.aiSummary ?: story.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (!story.aiSummary.isNullOrBlank()) {
                Text(
                    "AI Summary · Grounded in publisher report",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (story.verificationStatus == NewsVerificationStatus.INDEPENDENTLY_VERIFIED) {
                        Icon(
                            Icons.Outlined.Verified,
                            contentDescription = "Verified",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        "${story.source} · ${story.publishedAt} · ${story.locationLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row {
                    IconButton(onClick = onSummarize, enabled = !isSummarizing) {
                        if (isSummarizing) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.AutoAwesome, contentDescription = "AI Summary", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onOpenSource) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open original report", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationSearchDialog(
    currentCity: String,
    currentState: String,
    currentCountry: String,
    currentPostal: String,
    suggestions: List<com.example.data.LocationSuggestion>,
    isSearching: Boolean,
    onSearch: (String) -> Unit,
    onSelectSuggestion: (com.example.data.LocationSuggestion, String) -> Unit,
    onSaveManual: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf(currentCity) }
    var city by remember { mutableStateOf(currentCity) }
    var state by remember { mutableStateOf(currentState) }
    var country by remember { mutableStateOf(currentCountry) }
    var postal by remember { mutableStateOf(currentPostal) }

    LaunchedEffect(search) {
        kotlinx.coroutines.delay(300L)
        if (search != currentCity || suggestions.isEmpty()) {
            onSearch(search)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.MyLocation, contentDescription = null)
                Text("Select Your Location")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search city worldwide") },
                    trailingIcon = {
                        if (isSearching) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (suggestions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        suggestions.forEach { s ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSuggestion(s, postal) },
                            ) {
                                Text(
                                    s.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Or enter manually", style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State / Region") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = postal, onValueChange = { postal = it }, label = { Text("Postal Code (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            DechPrimaryButton(
                text = "Save Area",
                enabled = city.isNotBlank(),
                onClick = { onSaveManual(city, state, country, postal) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun NewsPreferencesDialog(
    prefs: NewsPreferences,
    onSave: (NewsPreferences) -> Unit,
    onDismiss: () -> Unit,
) {
    var followed by remember { mutableStateOf(prefs.followedCategories) }
    var hidden by remember { mutableStateOf(prefs.hiddenCategories) }
    var breakingAlerts by remember { mutableStateOf(prefs.breakingAlertsEnabled) }
    var refreshMins by remember { mutableStateOf(prefs.autoRefreshMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personalize News Feed") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Prioritize Breaking News", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = breakingAlerts, onCheckedChange = { breakingAlerts = it })
                }
                Text("Auto-refresh interval", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 5, 10, 15).forEach { m ->
                        DechChip(label = "${m}m", selected = refreshMins == m, onClick = { refreshMins = m })
                    }
                }
                Text("Follow Topics (boosted first)", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NewsCategory.entries.forEach { cat ->
                        val isFollowed = cat.key in followed
                        DechChip(
                            label = cat.label,
                            selected = isFollowed,
                            onClick = {
                                followed = if (isFollowed) followed - cat.key else followed + cat.key
                                hidden = hidden - cat.key
                            },
                        )
                    }
                }
                Text("Hide Categories (never hides Breaking News)", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NewsCategory.entries.filter { it != NewsCategory.BREAKING }.forEach { cat ->
                        val isHidden = cat.key in hidden
                        DechChip(
                            label = cat.label,
                            selected = isHidden,
                            onClick = {
                                hidden = if (isHidden) hidden - cat.key else hidden + cat.key
                                followed = followed - cat.key
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            DechPrimaryButton(
                text = "Save",
                onClick = {
                    onSave(
                        prefs.copy(
                            followedCategories = followed,
                            hiddenCategories = hidden,
                            breakingAlertsEnabled = breakingAlerts,
                            autoRefreshMinutes = refreshMins,
                        ),
                    )
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
