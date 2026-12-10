package com.dayblock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayblock.app.data.DateUtils
import com.dayblock.app.model.AppState
import com.dayblock.app.model.ReminderFrequency
import com.dayblock.app.model.ReminderItem
import com.dayblock.app.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun RemindersScreen(
    state: AppState,
    exactAlarmAllowed: Boolean,
    notificationsAllowed: Boolean,
    onRequestExactAlarm: () -> Unit,
    onOpenNewReminder: () -> Unit,
    onEditReminder: (ReminderItem) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onToggleActive: (ReminderItem) -> Unit,
    onToggleLog: (String, String) -> Unit,
    onTestNotification: () -> Unit,
    onTest10sAlarm: () -> Unit
) {
    val today = DateUtils.todayStr()
    val selDate = state.selectedDate.ifBlank { today }
    val query = state.searchQuery.trim().lowercase()

    val reminders = state.reminders.filter {
        query.isBlank() || it.title.lowercase().contains(query) || it.category.lowercase().contains(query)
    }
    val dayLogs = state.reminderLogs[selDate].orEmpty()
    val dueForDate = reminders.filter { DateUtils.isReminderDueOnDate(it, selDate) }
    val doneForDate = dueForDate.count { dayLogs[it.id] == true }
    val donePct = if (dueForDate.isNotEmpty()) ((doneForDate.toFloat() / dueForDate.size) * 100).roundToInt() else 0

    val heatDates = (13 downTo 0).map { DateUtils.addDays(today, -it.toLong()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("EVERYDAY REMINDERS", fontWeight = FontWeight.Black, fontSize = 19.sp, color = NbColors.Ink)
                        NbHighlightMark(reminders.size.toString())
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NbButton("Test Alert", onClick = onTestNotification, icon = NbIconType.BELL, compact = true)
                    NbButton("10s Alarm", onClick = onTest10sAlarm, icon = NbIconType.CLOCK, compact = true)
                    NbButton("+ New", onClick = onOpenNewReminder, containerColor = NbColors.Mint, compact = true)
                }
            }
        }

        if (!exactAlarmAllowed || !notificationsAllowed) {
            item {
                NbCard(containerColor = NbColors.Yellow, contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = if (!notificationsAllowed) "NOTIFICATIONS BLOCKED IN SYSTEM SETTINGS"
                        else "ALLOW EXACT ALARMS FOR ON-TIME REMINDERS",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = NbColors.Ink
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Android requires Alarms & Reminders permission (and Unrestricted battery) so reminders ring on time when the app is closed.",
                        fontSize = 12.sp,
                        color = NbColors.InkMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    NbButton("Enable Permission", onClick = onRequestExactAlarm, containerColor = NbColors.Surface, compact = true)
                }
            }
        }

        // Check-Off Card
        item {
            NbCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CHECK-OFF · ${if (selDate == today) "TODAY" else DateUtils.formatShort(selDate).uppercase()}",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = NbColors.Ink
                        )
                        Text(
                            text = "$doneForDate of ${dueForDate.size} scheduled daily habits completed",
                            fontSize = 12.sp,
                            color = NbColors.InkMuted
                        )
                    }
                    NbTag("$donePct% DONE", containerColor = NbColors.Green)
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (reminders.isEmpty()) {
                    DashedEmptyBox("No daily reminders yet. Add habits you never want to forget!")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        reminders.forEach { r ->
                            val isDue = DateUtils.isReminderDueOnDate(r, selDate)
                            val done = dayLogs[r.id] == true
                            val (cur, best) = DateUtils.computeStreak(r, state.reminderLogs)
                            val freqText = when (r.frequency) {
                                "custom" -> {
                                    val names = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                                    r.daysOfWeek.mapNotNull { names.getOrNull(it) }.joinToString(", ").ifBlank { "Custom" }
                                }
                                "interval" -> "Every ${r.intervalDays} days"
                                else -> ReminderFrequency.fromKey(r.frequency).label
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (done) Color(0xFFF4EFE6) else NbColors.Surface)
                                    .border(2.dp, NbColors.Ink, RoundedCornerShape(10.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    NbCheckbox(
                                        checked = done,
                                        onCheckedChange = { if (isDue) onToggleLog(r.id, selDate) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = r.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.5.sp,
                                                color = NbColors.Ink,
                                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            if (!r.active) NbTag("PAUSED", containerColor = NbColors.Pink)
                                        }
                                        if (r.notes.isNotBlank()) {
                                            Text(r.notes, fontSize = 12.5.sp, color = NbColors.InkMuted)
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            NbTag(r.category, containerColor = NbColors.pastel(r.color))
                                            NbTag(r.times.joinToString(", "), containerColor = NbColors.Surface, icon = NbIconType.CLOCK)
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                NbVectorIcon(type = NbIconType.REPEAT, size = 11.dp, tint = NbColors.InkMuted)
                                                Text(freqText, fontSize = 11.5.sp, color = NbColors.InkMuted)
                                            }
                                            NbTag("${cur}d (Best ${best}d)", containerColor = NbColors.Yellow, icon = NbIconType.FLAME)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NbButton(
                                        text = if (r.active) "Pause" else "Resume",
                                        onClick = { onToggleActive(r) },
                                        compact = true
                                    )
                                    NbButton("Edit", onClick = { onEditReminder(r) }, compact = true)
                                    NbButton("Delete", onClick = { onDeleteReminder(r.id) }, containerColor = NbColors.Pink, compact = true)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 14-Day Consistency Matrix Heatmap
        if (reminders.isNotEmpty()) {
            item {
                NbCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("14-DAY CONSISTENCY MATRIX", fontWeight = FontWeight.Black, fontSize = 14.sp, color = NbColors.Ink)
                            Text("Tap any square to backfill history.", fontSize = 12.sp, color = NbColors.InkMuted)
                        }
                        NbTag("HISTORY", containerColor = NbColors.Lavender)
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Header row
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("HABIT", fontWeight = FontWeight.Black, fontSize = 11.sp, modifier = Modifier.width(120.dp))
                            heatDates.forEach { d ->
                                Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                                    Text(d.takeLast(2), fontWeight = FontWeight.Bold, fontSize = 10.5.sp, color = NbColors.InkMuted)
                                }
                            }
                            Text("STREAK", fontWeight = FontWeight.Black, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
                        }

                        reminders.forEach { r ->
                            val (cur, _) = DateUtils.computeStreak(r, state.reminderLogs)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = r.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    modifier = Modifier.width(120.dp).padding(end = 6.dp)
                                )
                                heatDates.forEach { d ->
                                    val due = DateUtils.isReminderDueOnDate(r, d)
                                    val done = state.reminderLogs[d]?.get(r.id) == true
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .width(28.dp)
                                            .padding(horizontal = 2.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(
                                                    when {
                                                        !due -> Color.Transparent
                                                        done -> NbColors.Green
                                                        else -> NbColors.SurfaceAlt
                                                    }
                                                )
                                                .border(
                                                    1.5.dp,
                                                    if (due) NbColors.Ink else NbColors.InkSubtle,
                                                    RoundedCornerShape(5.dp)
                                                )
                                                .clickable(enabled = due) { onToggleLog(r.id, d) }
                                        ) {
                                            if (done) Text("✓", fontWeight = FontWeight.Black, fontSize = 11.sp, color = NbColors.Ink)
                                        }
                                    }
                                }
                                Text(
                                    text = "${cur}d",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
