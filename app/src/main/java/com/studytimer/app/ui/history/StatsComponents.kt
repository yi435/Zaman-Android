package com.studytimer.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studytimer.app.domain.learning.WeeklyGoalProgress
import com.studytimer.app.domain.stats.StatsRange
import com.studytimer.app.domain.stats.StudyStatisticsCalculator
import com.studytimer.app.domain.stats.StudyStatisticsSnapshot
import com.studytimer.app.domain.stats.SubjectBreakdownItem
import com.studytimer.app.domain.stats.TimeBucket
import com.studytimer.app.ui.theme.StudyColors
import kotlin.math.roundToInt

private enum class ChartGranularity(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
}

@Composable
fun StatsRangeSelector(
    selectedRange: StatsRange,
    onSelectRange: (StatsRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(StatsRange.entries, key = { it.name }) { range ->
            FilterChip(
                selected = range == selectedRange,
                onClick = { onSelectRange(range) },
                label = { Text(range.label, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StudyColors.FocusAccentDim,
                    selectedLabelColor = StudyColors.TextPrimary,
                    containerColor = StudyColors.Surface,
                    labelColor = StudyColors.TextSecondary,
                ),
            )
        }
    }
}

@Composable
fun StatsSummarySection(
    stats: StudyStatisticsSnapshot,
    weeklyGoalProgress: WeeklyGoalProgress,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Primary total card + transparent contribution breakdown
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StudyColors.Surface,
            border = BorderStroke(1.dp, StudyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${stats.range.label} Total",
                        style = MaterialTheme.typography.labelLarge,
                        color = StudyColors.TextSecondary,
                    )
                    if (stats.range != StatsRange.THIS_WEEK) {
                        Text(
                            text = "This week: ${stats.thisWeekActualMinutes} min",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudyColors.TextMuted,
                        )
                    }
                }
                Text(
                    text = if (stats.totalDurationMs == 0L) "0m" else formatReadableDuration(stats.totalDurationMs),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 30.sp),
                    color = StudyColors.FocusAccent,
                )
                val breakdownLine = if (stats.savedSessionCount == 0) {
                    "No saved sessions in this period yet."
                } else {
                    val parts = buildList {
                        add("${stats.savedSessionCount} saved")
                        add("${stats.completedSessionCount} completed")
                        if (stats.finishedEarlyCount > 0) add("${stats.finishedEarlyCount} early")
                        if (stats.manualSessionCount > 0) add("${stats.manualSessionCount} manual")
                    }
                    "Total includes ${parts.joinToString(" • ")}. Completed count excludes early stops."
                }
                Text(
                    text = breakdownLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextSecondary,
                )
            }
        }

        // Secondary KPIs: Completed count & Average saved session duration
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricTile(
                label = "Completed",
                value = stats.completedSessionCount.toString(),
                subtitle = if (stats.finishedEarlyCount > 0) {
                    "${stats.finishedEarlyCount} finished early"
                } else {
                    "of ${stats.savedSessionCount} saved"
                },
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Avg Session",
                value = if (stats.savedSessionCount > 0) {
                    formatReadableDuration(stats.averageSessionDurationMs)
                } else {
                    "—"
                },
                subtitle = if (stats.savedSessionCount > 0) {
                    "across ${stats.savedSessionCount} saved"
                } else {
                    "no sessions"
                },
                modifier = Modifier.weight(1f),
            )
        }

        // Only display weekly goal progress once WeeklyGoalProgressCalculator returns Computed.
        if (weeklyGoalProgress is WeeklyGoalProgress.Computed) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StudyColors.Surface,
                border = BorderStroke(1.dp, StudyColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Weekly Goal",
                            style = MaterialTheme.typography.labelLarge,
                            color = StudyColors.TextPrimary,
                        )
                        Text(
                            text = "${weeklyGoalProgress.actualWeeklyMinutes} / ${weeklyGoalProgress.targetWeeklyMinutes} min (${weeklyGoalProgress.percentComplete}%)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (weeklyGoalProgress.isGoalMet) StudyColors.BreakAccent else StudyColors.FocusAccent,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (weeklyGoalProgress.percentComplete / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (weeklyGoalProgress.isGoalMet) StudyColors.BreakAccent else StudyColors.FocusAccent,
                        trackColor = StudyColors.SurfaceElevated,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudyColors.Surface,
        border = BorderStroke(1.dp, StudyColors.BorderSubtle),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = StudyColors.TextSecondary)
            Text(value, style = MaterialTheme.typography.headlineSmall, color = StudyColors.TextPrimary)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = StudyColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun StatsChartCard(
    stats: StudyStatisticsSnapshot,
    modifier: Modifier = Modifier,
) {
    var granularity by rememberSaveable { mutableStateOf(ChartGranularity.DAILY) }
    val buckets: List<TimeBucket>
    val caption: String
    when (granularity) {
        ChartGranularity.DAILY -> {
            buckets = stats.dailyBuckets
            caption = when (stats.range) {
                StatsRange.TODAY -> "Today (local calendar day)"
                StatsRange.THIS_WEEK -> "Mon–Sun (local calendar days)"
                StatsRange.THIS_MONTH -> "Calendar days of this month"
                StatsRange.ALL_TIME -> "Chronological days with saved sessions"
            }
        }

        ChartGranularity.WEEKLY -> {
            val useRollingTrend = stats.range == StatsRange.TODAY || stats.range == StatsRange.THIS_WEEK
            buckets = if (useRollingTrend) stats.recentWeeklyTrendBuckets else stats.weeklyBuckets
            caption = if (useRollingTrend) {
                "Last 4 weeks (Monday–Sunday)"
            } else {
                "Chronological weeks starting Monday"
            }
        }
    }

    val maxDurationMs = remember(buckets) {
        buckets.maxOfOrNull { it.totalDurationMs } ?: 0L
    }
    val hasAnyStudyTime = maxDurationMs > 0L
    val bucketSetKey = remember(stats.range, granularity, buckets) {
        Triple(
            stats.range,
            granularity,
            buckets.map { it.startDate to it.endDateExclusive },
        )
    }
    val defaultSelectedIndex = remember(bucketSetKey, hasAnyStudyTime) {
        StudyStatisticsCalculator.defaultHighlightedBucketIndex(buckets)
    }
    var selectedIndex by remember(bucketSetKey, hasAnyStudyTime) {
        mutableStateOf(defaultSelectedIndex)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudyColors.Surface,
        border = BorderStroke(1.dp, StudyColors.BorderSubtle),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Study Activity",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudyColors.TextPrimary,
                    )
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextMuted,
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ChartGranularity.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = granularity == item,
                        onClick = { granularity = item },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ChartGranularity.entries.size,
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = StudyColors.SurfaceElevated,
                            activeContentColor = StudyColors.TextPrimary,
                            inactiveContainerColor = StudyColors.Canvas,
                            inactiveContentColor = StudyColors.TextSecondary,
                            activeBorderColor = StudyColors.BorderSubtle,
                            inactiveBorderColor = StudyColors.BorderSubtle,
                        ),
                    ) {
                        Text(item.label)
                    }
                }
            }

            if (!hasAnyStudyTime || buckets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No study time recorded for this chart period.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudyColors.TextMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                // Selected bucket detail strip (accessible numeric readout)
                val highlighted = selectedIndex?.let { idx -> buckets.getOrNull(idx) }
                if (highlighted != null) {
                    val valueText = if (highlighted.totalDurationMs == 0L) {
                        "0m"
                    } else {
                        formatReadableDuration(highlighted.totalDurationMs)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StudyColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${highlighted.accessibleLabel} • $valueText • ${highlighted.sessionCount} session(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudyColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                if (buckets.size <= 7) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        buckets.forEachIndexed { index, bucket ->
                            ChartBarColumn(
                                bucket = bucket,
                                maxDurationMs = maxDurationMs,
                                selected = selectedIndex == index,
                                onSelect = { selectedIndex = index },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    val initialAnchor = remember(bucketSetKey, hasAnyStudyTime) {
                        StudyStatisticsCalculator.initialScrollAnchorIndex(
                            selectedIndex = defaultSelectedIndex,
                            bucketCount = buckets.size,
                        )
                    }
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = initialAnchor,
                    )
                    LaunchedEffect(bucketSetKey) {
                        listState.scrollToItem(initialAnchor)
                    }
                    LazyRow(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        itemsIndexed(buckets, key = { _, b -> "${b.startDate}_${b.endDateExclusive}" }) { index, bucket ->
                            ChartBarColumn(
                                bucket = bucket,
                                maxDurationMs = maxDurationMs,
                                selected = selectedIndex == index,
                                onSelect = { selectedIndex = index },
                                modifier = Modifier.width(44.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartBarColumn(
    bucket: TimeBucket,
    maxDurationMs: Long,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = if (maxDurationMs > 0L) {
        (bucket.totalDurationMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val valueLabel = if (bucket.totalDurationMs == 0L) "" else formatCompactBarValue(bucket.totalDurationMs)
    val a11yValue = if (bucket.totalDurationMs == 0L) "0 minutes" else formatReadableDuration(bucket.totalDurationMs)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect)
            .semantics(mergeDescendants = true) {
                contentDescription = "${bucket.accessibleLabel}: $a11yValue across ${bucket.sessionCount} sessions"
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
            color = if (selected) StudyColors.TextPrimary else StudyColors.TextMuted,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.height(16.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val barHeightDp = if (bucket.totalDurationMs == 0L) {
                4.dp
            } else {
                (fraction * 92f).dp.coerceAtLeast(8.dp)
            }
            val barColor = when {
                bucket.totalDurationMs == 0L -> StudyColors.SurfaceElevated
                selected -> StudyColors.FocusAccent
                bucket.isCurrent -> StudyColors.FocusAccent.copy(alpha = 0.8f)
                else -> StudyColors.FocusAccent.copy(alpha = 0.55f)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(barHeightDp)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                    .background(barColor)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = bucket.shortLabel,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 11.sp,
                fontWeight = if (selected || bucket.isCurrent) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected || bucket.isCurrent) StudyColors.TextPrimary else StudyColors.TextSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun SubjectBreakdownCard(
    items: List<SubjectBreakdownItem>,
    rangeLabel: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudyColors.Surface,
        border = BorderStroke(1.dp, StudyColors.BorderSubtle),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Subject Breakdown",
                style = MaterialTheme.typography.titleMedium,
                color = StudyColors.TextPrimary,
            )

            if (items.isEmpty()) {
                Text(
                    text = "No study sessions recorded for $rangeLabel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudyColors.TextMuted,
                )
            } else {
                items.forEach { item ->
                    val pct = (item.shareFraction * 100f).roundToInt()
                    val durationText = formatReadableDuration(item.totalDurationMs)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${item.subjectName}: $durationText, $pct percent, ${item.sessionCount} sessions"
                            },
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(item.colorHex))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.subjectName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = StudyColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$durationText • $pct%",
                                style = MaterialTheme.typography.labelLarge,
                                color = StudyColors.TextSecondary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { item.shareFraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = Color(item.colorHex),
                            trackColor = StudyColors.SurfaceElevated,
                        )
                        Text(
                            text = "${item.sessionCount} session(s)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = StudyColors.TextMuted,
                        )
                    }
                }
            }
        }
    }
}

private fun formatCompactBarValue(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
    if (totalSeconds < 60L) return "${totalSeconds}s"
    val totalMinutes = totalSeconds / 60L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes == 0L -> "${hours}h"
        hours > 0L -> "${hours}h${minutes}m"
        else -> "${minutes}m"
    }
}
