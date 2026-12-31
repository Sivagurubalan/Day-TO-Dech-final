package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WbSunny
import coil.compose.AsyncImage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.LocalNewsItem
import com.example.data.TabKey
import com.example.data.TaskCategory
import com.example.data.formatTimer
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DechBadge
import com.example.ui.components.DechCard
import com.example.ui.components.DechChip
import com.example.ui.components.DechPrimaryButton
import com.example.ui.components.DechScreenHeader
import com.example.ui.components.DechSecondaryButton
import com.example.ui.components.DechSectionTitle
import com.example.ui.components.DechStatTile
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import java.util.Locale

@Composable
fun TodayScreen(
    viewModel: DayToDechViewModel,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val sessionSeconds by viewModel.sessionSeconds.collectAsStateWithLifecycle()
    val lastFocusCategory by viewModel.lastFocusCategory.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val localNews by viewModel.localNews.collectAsStateWithLifecycle()
    val isNewsLoading by viewModel.isNewsLoading.collectAsStateWithLifecycle()
    val liveWeather by viewModel.liveWeather.collectAsStateWithLifecycle()
    val isLocationBusy by viewModel.isLocationBusy.collectAsStateWithLifecycle()
    val todayQuote by viewModel.todayQuote.collectAsStateWithLifecycle()
    val favoriteQuoteIds by viewModel.favoriteQuoteIds.collectAsStateWithLifecycle()

    var ritualNote by remember { mutableStateOf("") }
    var ritualCategory by remember { mutableStateOf(TaskCategory.FOCUS) }
    var selectedArticle by remember { mutableStateOf<LocalNewsItem?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) viewModel.detectGpsAndWeather()
        else viewModel.showToast("Location permission denied")
    }

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    val displayName = profile?.displayName?.split(" ")?.firstOrNull().orEmpty().ifBlank { "Member" }
    val pendingEvents = remember(events) { events.filter { it.choice.isNullOrBlank() } }
    val adherencePct = (insights.completionRate * 100f).toInt()
    val activeCat = activeSession?.category ?: lastFocusCategory

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("today_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            DechScreenHeader(
                eyebrow = "$greeting · One Life, One Ecosystem",
                title = displayName,
                subtitle = if (pendingEvents.isNotEmpty()) {
                    "${pendingEvents.size} pending alert${if (pendingEvents.size == 1) "" else "s"} waiting for check-in."
                } else {
                    "Your workspace is calm and synced."
                },
                trailing = {
                    if (liveWeather != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.WbSunny,
                                    contentDescription = "Weather",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${liveWeather!!.temperatureC.toInt()}°C",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                },
            )
        }

        // Daily Quote Highlight Card
        item {
            val isFav = todayQuote.id in favoriteQuoteIds
            DechCard(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { viewModel.openDailyQuoteModal() }
                    .testTag("today_quote_card"),
                contentPadding = 18.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.FormatQuote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        DechBadge(label = "Daily Quote · ${todayQuote.theme}", tone = "neutral")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.toggleFavoriteQuote(todayQuote.id) }) {
                            Icon(
                                imageVector = if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFav) "Remove favorite quote" else "Favorite quote",
                                tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "“${todayQuote.text}” — ${todayQuote.author}\n\nShared from Day-2-Dech",
                                    )
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share daily quote"))
                                }
                            },
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "Share daily quote",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "“${todayQuote.text}”",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "— ${todayQuote.author}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Circular Focus Timer Card
        item {
            val ringProgress = if (activeSession != null) {
                ((sessionSeconds % 1500L) / 1500f).coerceIn(0.02f, 1f)
            } else 0f
            val accentColor = Color(activeCat.colorHex)
            val trackColor = MaterialTheme.colorScheme.outlineVariant

            DechCard {
                DechSectionTitle(
                    title = "Focus Engine",
                    trailing = {
                        DechBadge(
                            label = if (activeSession != null) "Active" else "Ready",
                            tone = if (activeSession != null) "success" else "neutral",
                        )
                    },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(176.dp)) {
                        val stroke = 10.dp.toPx()
                        val diameter = size.minDimension - stroke
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                        if (ringProgress > 0f) {
                            drawArc(
                                color = accentColor,
                                startAngle = -90f,
                                sweepAngle = ringProgress * 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = Size(diameter, diameter),
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatTimer(sessionSeconds),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 38.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = activeCat.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TaskCategory.entries.forEach { cat ->
                        DechChip(
                            label = cat.label.substringBefore(" &"),
                            selected = activeCat == cat,
                            dotColor = Color(cat.colorHex),
                            onClick = {
                                if (activeSession == null) viewModel.selectFocusCategory(cat)
                            },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (activeSession == null) {
                        DechPrimaryButton(
                            text = "Start Focus",
                            onClick = { viewModel.startFocusSession(lastFocusCategory) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_focus_button"),
                        )
                    } else {
                        DechPrimaryButton(
                            text = "Complete & Save",
                            onClick = { viewModel.stopFocusSession() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stop_focus_button"),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (activeSession == null) viewModel.startFocusSession(lastFocusCategory)
                            else viewModel.stopFocusSession()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("toggle_focus_icon_button"),
                    ) {
                        Icon(
                            imageVector = if (activeSession == null) Icons.Outlined.PlayArrow else Icons.Outlined.Stop,
                            contentDescription = if (activeSession == null) "Start timer" else "Stop timer",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Live stats row
        item {
            DechCard(contentPadding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DechStatTile(label = "Streak", value = "${insights.streak}d", modifier = Modifier.weight(1f))
                    DechStatTile(label = "Adherence", value = "$adherencePct%", modifier = Modifier.weight(1f))
                    DechStatTile(label = "Focus", value = "${insights.totalMinutes}m", modifier = Modifier.weight(1f))
                    DechStatTile(label = "Habits", value = "${habits.size}", modifier = Modifier.weight(1f))
                }
            }
        }

        // Pending alerts preview
        if (pendingEvents.isNotEmpty()) {
            item {
                DechCard(tone = "critical") {
                    DechSectionTitle(
                        title = "Pending Alerts",
                        leading = {
                            Icon(
                                Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        trailing = {
                            TextButton(onClick = { viewModel.navigate(TabKey.ALERTS) }) {
                                Text("Open")
                            }
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        pendingEvents.take(3).forEach { ev ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ev.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Stage ${ev.escalationLevel} · ${ev.tier.uppercase(Locale.US)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        DechSecondaryButton(
                                            text = "Snooze",
                                            onClick = { viewModel.resolveAlert(ev, "snooze") },
                                        )
                                        DechSecondaryButton(
                                            text = "Done",
                                            onClick = { viewModel.resolveAlert(ev, "done") },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick habit check-ins
        item {
            DechCard {
                DechSectionTitle(
                    title = "Quick Check-Ins",
                    trailing = {
                        TextButton(onClick = { viewModel.navigate(TabKey.HABITS) }) {
                            Text("All")
                        }
                    },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TaskCategory.entries.forEach { cat ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { viewModel.quickLogHabit(cat) }
                                .testTag("quick_habit_${cat.key}"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex)),
                                )
                                Text(
                                    text = cat.label.substringBefore(" &"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = "Log ${cat.label}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily ritual note composer
        item {
            DechCard {
                DechSectionTitle(
                    title = "Ritual Capture",
                    trailing = {
                        TextButton(onClick = { viewModel.navigate(TabKey.HABITS) }) {
                            Text("Notes")
                        }
                    },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TaskCategory.entries.forEach { cat ->
                        DechChip(
                            label = cat.label.substringBefore(" &"),
                            selected = ritualCategory == cat,
                            dotColor = Color(cat.colorHex),
                            onClick = { ritualCategory = cat },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ritualNote,
                    onValueChange = { ritualNote = it },
                    placeholder = { Text("Capture a reflection, win, or intention…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ritual_note_input"),
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                )
                Spacer(Modifier.height(12.dp))
                DechPrimaryButton(
                    text = "Save Ritual Note",
                    enabled = ritualNote.isNotBlank(),
                    onClick = {
                        viewModel.addNote(ritualCategory, ritualNote.trim())
                        ritualNote = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_ritual_note_button"),
                )
            }
        }

        // Local News & Live Weather preview
        item {
            DechCard {
                DechSectionTitle(
                    title = "Local Briefing",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                },
                                enabled = !isLocationBusy,
                                modifier = Modifier.testTag("today_gps_button"),
                            ) {
                                if (isLocationBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        Icons.Outlined.LocationOn,
                                        contentDescription = "Detect GPS location",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            TextButton(onClick = { viewModel.navigate(TabKey.NEWS) }) {
                                Text("More")
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (localNews.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (isNewsLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = "Fetching verified live news…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = "No live stories cached yet. Tap More to refresh publisher feeds.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        localNews.take(2).forEachIndexed { idx, article ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedArticle = article }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!article.imageUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = article.imageUrl,
                                        contentDescription = article.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = newsDrawableFor(article.imageKey)),
                                        contentDescription = article.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = article.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${article.source} · ${article.publishedAt}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedArticle?.let { article ->
        AlertDialog(
            onDismissRequest = { selectedArticle = null },
            title = { Text(article.title, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${article.source} · ${article.locationLabel} · ${article.publishedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(article.body, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!article.url.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.url)))
                                }
                            },
                        ) { Text("Read Original") }
                    }
                    TextButton(
                        onClick = {
                            viewModel.saveNewsToBookmarks(article)
                            selectedArticle = null
                        },
                    ) { Text("Save") }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedArticle = null }) { Text("Close") }
            },
        )
    }
}

fun newsDrawableFor(imageKey: String): Int = when (imageKey) {
    "civic" -> R.drawable.news_civic
    "weather" -> R.drawable.news_weather
    else -> R.drawable.news_community
}
