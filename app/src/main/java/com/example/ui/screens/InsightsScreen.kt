package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TaskCategory
import com.example.data.formatDurationMinutes
import com.example.data.formatShortDateTime
import com.example.ui.DayToDechViewModel
import com.example.ui.components.DechCard
import com.example.ui.components.DechScreenHeader
import com.example.ui.components.DechSectionTitle
import com.example.ui.components.DechStatTile
import com.example.ui.theme.MonoFontFamily

@Composable
fun InsightsScreen(
    viewModel: DayToDechViewModel,
    contentPadding: PaddingValues = PaddingValues(bottom = 104.dp),
) {
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()

    val adherencePct = (insights.completionRate * 100f).toInt()
    val thisWeekColor = MaterialTheme.colorScheme.primary
    val lastWeekColor = MaterialTheme.colorScheme.outlineVariant

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("insights_screen"),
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
                eyebrow = "Telemetry & Analytics",
                title = "Insights",
                subtitle = "Live focus balance, streak momentum, and adherence trends.",
            )
        }

        // 4 Stat Tiles
        item {
            DechCard(contentPadding = 18.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DechStatTile(label = "Streak", value = "${insights.streak}d", modifier = Modifier.weight(1f))
                    DechStatTile(label = "Adherence", value = "$adherencePct%", modifier = Modifier.weight(1f))
                    DechStatTile(label = "Focus", value = "${insights.totalMinutes}m", modifier = Modifier.weight(1f))
                    DechStatTile(label = "Sessions", value = "${sessions.size}", modifier = Modifier.weight(1f))
                }
            }
        }

        // Category Share Donut Chart
        item {
            DechCard {
                DechSectionTitle(title = "Category Share")
                if (insights.slices.isEmpty() || insights.totalMinutes == 0) {
                    Text(
                        "Complete a focus session to visualize your category distribution.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(132.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 18.dp.toPx()
                                val diameter = size.minDimension - stroke
                                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                                var startAngle = -90f
                                insights.slices.filter { it.share > 0f }.forEach { slice ->
                                    val sweep = (slice.share * 360f).coerceAtLeast(3f)
                                    drawArc(
                                        color = Color(slice.category.colorHex),
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = Size(diameter, diameter),
                                        style = Stroke(width = stroke, cap = StrokeCap.Butt),
                                    )
                                    startAngle += sweep
                                }
                            }
                            Text(
                                text = formatDurationMinutes(insights.totalMinutes),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            insights.slices.forEach { slice ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(slice.category.colorHex)),
                                        )
                                        Text(
                                            slice.category.label.substringBefore(" &"),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    Text(
                                        "${(slice.share * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Weekly comparison bar chart
        item {
            DechCard {
                DechSectionTitle(title = "This Week vs Last Week")
                val maxVal = (insights.thisWeek + insights.lastWeek)
                    .maxOfOrNull { it.minutes + it.completions * 10 }
                    ?.coerceAtLeast(1) ?: 1

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                ) {
                    val count = insights.thisWeek.size.coerceAtLeast(1)
                    val slotW = size.width / count
                    val barW = (slotW * 0.28f).coerceAtLeast(6f)
                    for (i in 0 until count) {
                        val lastScore = insights.lastWeek.getOrNull(i)?.let { it.minutes + it.completions * 10 } ?: 0
                        val thisScore = insights.thisWeek.getOrNull(i)?.let { it.minutes + it.completions * 10 } ?: 0
                        val lastH = (lastScore.toFloat() / maxVal) * (size.height - 16f)
                        val thisH = (thisScore.toFloat() / maxVal) * (size.height - 16f)
                        val cx = slotW * i + slotW / 2f
                        drawRoundRect(
                            color = lastWeekColor,
                            topLeft = Offset(cx - barW - 2f, size.height - lastH.coerceAtLeast(4f)),
                            size = Size(barW, lastH.coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        drawRoundRect(
                            color = thisWeekColor,
                            topLeft = Offset(cx + 2f, size.height - thisH.coerceAtLeast(4f)),
                            size = Size(barW, thisH.coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    insights.thisWeek.forEach { d ->
                        Text(
                            d.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Recent focus sessions
        item {
            DechSectionTitle(title = "Recent Focus Sessions")
        }
        if (sessions.isEmpty()) {
            item {
                DechCard {
                    Text(
                        "No focus sessions saved yet. Start the timer on Today to record your first block.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(sessions.take(10), key = { it.id }) { s ->
                val cat = TaskCategory.fromKey(s.category)
                DechCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(cat.colorHex)),
                            )
                            Column {
                                Text(cat.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    formatShortDateTime(s.startedAt?.toDate() ?: s.createdAt?.toDate()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            formatDurationMinutes(s.minutes),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        )
                    }
                }
            }
        }
    }
}
