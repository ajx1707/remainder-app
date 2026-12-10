package com.dayblock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayblock.app.data.DateUtils
import com.dayblock.app.model.AppState
import com.dayblock.app.model.TodoItem
import com.dayblock.app.ui.theme.*
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(
    state: AppState,
    onSelectDate: (String) -> Unit,
    onChangeMonth: (String) -> Unit,
    onPlanTodoForDate: (String) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onToggleTodo: (String) -> Unit,
    onToggleReminderLog: (String, String) -> Unit,
    onOpenBlueprints: () -> Unit
) {
    val today = DateUtils.todayStr()
    val selDate = state.selectedDate.ifBlank { today }
    var weekMode by remember { mutableStateOf(false) }

    val ym = runCatching { YearMonth.parse(state.calMonth) }.getOrElse { YearMonth.now() }
    val monthLabel = "${ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${ym.year}"
    val firstDay = ym.atDay(1)
    val lead = DateUtils.jsDayOfWeek(firstDay)
    val gridStart = firstDay.minusDays(lead.toLong())
    val cells = (0 until 42).map { gridStart.plusDays(it.toLong()) }
    val trimmedCells = if (cells.drop(35).all { it.monthValue != ym.monthValue }) cells.take(35) else cells

    val selLocal = DateUtils.parseDate(selDate)
    val weekStart = selLocal.minusDays(DateUtils.jsDayOfWeek(selLocal).toLong())
    val weekDates = (0 until 7).map { weekStart.plusDays(it.toLong()).toString() }

    val dayTodos = state.todos.filter { it.date == selDate }
    val dueRems = state.reminders.filter { DateUtils.isReminderDueOnDate(it, selDate) }
    val dayLogs = state.reminderLogs[selDate].orEmpty()
    val dayFocus = state.focusSessions.filter { it.date == selDate }.sumOf { it.minutes }
    val dayNote = state.dailyNotes[selDate]

    val isPast = selDate < today
    val isFuture = selDate > today

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CALENDAR & TIME TRAVEL", fontWeight = FontWeight.Black, fontSize = 18.sp, color = NbColors.Ink)
                }
                NbHighlightMark(monthLabel.uppercase())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NbSegmentedTabs(
                        options = listOf("Month", "Week"),
                        selectedIndex = if (weekMode) 1 else 0,
                        onSelect = { weekMode = it == 1 }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NbButton("‹ Prev", onClick = {
                            if (weekMode) onSelectDate(DateUtils.addDays(selDate, -7))
                            else onChangeMonth(ym.minusMonths(1).toString())
                        }, compact = true)
                        NbButton("Today", onClick = { onSelectDate(today) }, containerColor = NbColors.Yellow, compact = true)
                        NbButton("Next ›", onClick = {
                            if (weekMode) onSelectDate(DateUtils.addDays(selDate, 7))
                            else onChangeMonth(ym.plusMonths(1).toString())
                        }, compact = true)
                    }
                }

                NbButton(
                    text = "+ Plan To-Do on ${DateUtils.formatShort(selDate)}",
                    onClick = { onPlanTodoForDate(selDate) },
                    containerColor = NbColors.Green,
                    compact = true
                )
            }
        }

        // MONTH GRID (Clean Mobile Dots) OR WEEK AGENDA
        item {
            NbCard(contentPadding = PaddingValues(10.dp)) {
                if (!weekMode) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT").forEach { d ->
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(d, fontWeight = FontWeight.Black, fontSize = 10.5.sp, color = NbColors.Ink)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        trimmedCells.chunked(7).forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                week.forEach { dt ->
                                    val dateStr = dt.toString()
                                    val other = dt.monthValue != ym.monthValue
                                    val isToday = dateStr == today
                                    val isSel = dateStr == selDate
                                    val todos = state.todos.filter { it.date == dateStr }
                                    val remsDue = state.reminders.filter { DateUtils.isReminderDueOnDate(it, dateStr) }
                                    val remsDone = remsDue.count { state.reminderLogs[dateStr]?.get(it.id) == true }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                            .alpha(if (other) 0.45f else 1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    isToday -> Color(0xFFFFF9DC)
                                                    other -> NbColors.SurfaceAlt
                                                    else -> NbColors.Surface
                                                }
                                            )
                                            .border(
                                                width = if (isSel) 3.dp else 2.dp,
                                                color = if (isSel) NbColors.Lavender else NbColors.Ink,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { onSelectDate(dateStr) }
                                            .padding(vertical = 6.dp, horizontal = 3.dp)
                                    ) {
                                        Text(
                                            text = dt.dayOfMonth.toString(),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp,
                                            color = NbColors.Ink
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            todos.take(3).forEach { t ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(NbColors.pastel(t.color))
                                                        .border(1.5.dp, NbColors.Ink, CircleShape)
                                                )
                                            }
                                            if (remsDue.isNotEmpty() && remsDone == remsDue.size) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(NbColors.Green)
                                                        .border(1.5.dp, NbColors.Ink, CircleShape)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        weekDates.forEach { dStr ->
                            val dt = DateUtils.parseDate(dStr)
                            val dayName = dt.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                            val todos = state.todos.filter { it.date == dStr }
                            val remsDue = state.reminders.filter { DateUtils.isReminderDueOnDate(it, dStr) }
                            val remsDone = remsDue.count { state.reminderLogs[dStr]?.get(it.id) == true }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (dStr == today) Color(0xFFFFF9DC) else NbColors.Surface)
                                    .border(
                                        width = if (dStr == selDate) 3.dp else 2.dp,
                                        color = if (dStr == selDate) NbColors.Lavender else NbColors.Ink,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectDate(dStr) }
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${dayName.uppercase()} · ${DateUtils.formatShort(dStr).uppercase()}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp,
                                        color = NbColors.Ink
                                    )
                                    if (remsDue.isNotEmpty()) {
                                        NbTag(
                                            text = "$remsDone/${remsDue.size}",
                                            containerColor = if (remsDone == remsDue.size) NbColors.Green else NbColors.SurfaceAlt,
                                            icon = NbIconType.BELL
                                        )
                                    }
                                }
                                if (todos.isEmpty()) {
                                    Text("No To-Dos planned", fontSize = 12.sp, color = NbColors.InkMuted)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        todos.forEach { t ->
                                            NbTag(
                                                text = (if (t.startTime.isNotBlank()) "${t.startTime} " else "") + t.title,
                                                containerColor = NbColors.pastel(t.color)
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

        // DAY INSPECTOR CARD
        item {
            NbCard {
                val prefixInfo = when {
                    isPast -> "Historical Log" to NbIconType.HISTORY
                    isFuture -> "Future Plan" to NbIconType.CALENDAR
                    else -> "Today Snapshot" to NbIconType.BOLT
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NbVectorIcon(type = prefixInfo.second, size = 15.dp)
                    Text(
                        text = "${prefixInfo.first} · ${DateUtils.formatHuman(selDate)}",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = NbColors.Ink
                    )
                }
                Text(
                    text = "Focus logged: ${DateUtils.formatDurationMin(dayFocus)}" +
                        (dayNote?.mood?.takeIf { it.isNotBlank() }?.let { " · Mood: ${it.uppercase()}" } ?: ""),
                    fontSize = 12.5.sp,
                    color = NbColors.InkMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NbButton("Apply Blueprint", onClick = onOpenBlueprints, containerColor = NbColors.Lavender, compact = true)
                    NbButton("+ Add To-Do", onClick = { onPlanTodoForDate(selDate) }, containerColor = NbColors.Yellow, compact = true)
                }

                Spacer(modifier = Modifier.height(14.dp))
                val doneTodos = dayTodos.count { it.completed }
                Text("TO-DOS FOR ${DateUtils.formatShort(selDate).uppercase()} ($doneTodos/${dayTodos.size})", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                Spacer(modifier = Modifier.height(6.dp))
                if (dayTodos.isEmpty()) {
                    DashedEmptyBox("No To-Dos planned for this date.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dayTodos.forEach { t ->
                            TodoCompactRow(t, onToggle = { onToggleTodo(t.id) }, onEdit = { onEditTodo(t) })
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                val doneRems = dueRems.count { dayLogs[it.id] == true }
                Text("DAILY REMINDERS DUE ($doneRems/${dueRems.size})", fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                Spacer(modifier = Modifier.height(6.dp))
                if (dueRems.isEmpty()) {
                    DashedEmptyBox("No reminders due on this date.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dueRems.forEach { r ->
                            val done = dayLogs[r.id] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (done) Color(0xFFF4EFE6) else NbColors.Surface)
                                    .border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NbCheckbox(checked = done, onCheckedChange = { onToggleReminderLog(r.id, selDate) })
                                Column {
                                    Text(
                                        text = r.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        NbVectorIcon(type = NbIconType.CLOCK, size = 11.dp, tint = NbColors.InkMuted)
                                        Text(r.times.joinToString(", "), fontSize = 11.5.sp, color = NbColors.InkMuted)
                                    }
                                }
                            }
                        }
                    }
                }

                if (dayNote != null && (dayNote.win.isNotBlank() || dayNote.brainDump.isNotBlank())) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(NbColors.SurfaceAlt)
                            .border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (dayNote.win.isNotBlank()) Text("Daily Win: ${dayNote.win}", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        if (dayNote.brainDump.isNotBlank()) Text("Notes:\n${dayNote.brainDump}", fontSize = 12.sp, color = NbColors.InkMuted)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
