package com.dayblock.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayblock.app.data.DateUtils
import com.dayblock.app.model.AppState
import com.dayblock.app.model.NavTab
import com.dayblock.app.model.ReminderItem
import com.dayblock.app.model.TodoItem
import com.dayblock.app.ui.theme.*
import kotlin.math.roundToInt

private data class DayPulsePoint(
    val label: String,
    val todoPct: Int,
    val remPct: Int
)

@Composable
fun DashboardScreen(
    state: AppState,
    onNavigate: (NavTab) -> Unit,
    onRolloverToToday: () -> Unit,
    onQuickAddTodo: (String, String) -> Unit,
    onQuickAddReminder: (String, String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onToggleReminder: (String) -> Unit,
    onEditReminder: (ReminderItem) -> Unit
) {
    val today = remember { DateUtils.todayStr() }
    val selDate = state.selectedDate.ifBlank { today }
    val query = state.searchQuery.trim().lowercase()

    val dayTodos = remember(state.todos, selDate) { state.todos.filter { it.date == selDate } }
    val doneTodos = remember(dayTodos) { dayTodos.count { it.completed } }
    val dueRems = remember(state.reminders, selDate) { state.reminders.filter { DateUtils.isReminderDueOnDate(it, selDate) } }
    val dayLogs = state.reminderLogs[selDate].orEmpty()
    val doneRems = remember(dueRems, dayLogs) { dueRems.count { dayLogs[it.id] == true } }

    val streakSummary = remember(state.reminders, state.reminderLogs) {
        var best = 0
        var habit = "Start a habit"
        state.reminders.forEach { r ->
            val (cur, _) = DateUtils.computeStreak(r, state.reminderLogs)
            if (cur >= best) {
                best = cur
                habit = r.title
            }
        }
        best to habit
    }
    val topStreak = streakSummary.first
    val topHabit = streakSummary.second

    val focusMins = remember(state.focusSessions, selDate) { state.focusSessions.filter { it.date == selDate }.sumOf { it.minutes } }
    val focusCount = remember(state.focusSessions, selDate) { state.focusSessions.count { it.date == selDate } }
    val overdueCount = remember(state.todos, today) { state.todos.count { !it.completed && it.date < today } }

    val pulsePoints = remember(state.todos, state.reminders, state.reminderLogs, today) {
        (6 downTo 0).map { offset ->
            val d = DateUtils.addDays(today, -offset.toLong())
            val dtodos = state.todos.filter { it.date == d }
            val tdDone = dtodos.count { it.completed }
            val tdPct = if (dtodos.isNotEmpty()) ((tdDone.toFloat() / dtodos.size) * 100).roundToInt() else 0

            val drems = state.reminders.filter { DateUtils.isReminderDueOnDate(it, d) }
            val logs = state.reminderLogs[d].orEmpty()
            val rDone = drems.count { logs[it.id] == true }
            val rPct = if (drems.isNotEmpty()) ((rDone.toFloat() / drems.size) * 100).roundToInt() else 0
            DayPulsePoint(DateUtils.formatShort(d), tdPct, rPct)
        }
    }
    val avgScore = (pulsePoints.sumOf { (it.todoPct + it.remPct) / 2.0 } / pulsePoints.size).roundToInt()

    var qcTypeIsReminder by remember { mutableStateOf(false) }
    var qcTitle by remember { mutableStateOf("") }
    var qcTime by remember { mutableStateOf("09:00") }

    val visibleTodos = dayTodos.filter { query.isBlank() || it.title.lowercase().contains(query) }
    val visibleRems = dueRems.filter { query.isBlank() || it.title.lowercase().contains(query) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 4 PASTEL KPI CARDS (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val todoPctLabel = if (dayTodos.isNotEmpty()) "${((doneTodos.toFloat() / dayTodos.size) * 100).roundToInt()}%" else "0%"
                    KpiCard(
                        modifier = Modifier.weight(1f),
                        color = NbColors.Yellow,
                        badgeText = todoPctLabel,
                        value = "$doneTodos/${dayTodos.size}",
                        label = "To-Dos for ${if (selDate == today) "Today" else DateUtils.formatShort(selDate)}",
                        icon = Icons.Outlined.CheckBox,
                        onClick = { onNavigate(NavTab.TODOS) }
                    )
                    KpiCard(
                        modifier = Modifier.weight(1f),
                        color = NbColors.Surface,
                        badgeColor = NbColors.Mint,
                        iconBg = NbColors.Mint,
                        badgeText = "EVERYDAY",
                        value = "$doneRems/${dueRems.size}",
                        label = "Daily Reminders Checked",
                        icon = Icons.Outlined.Notifications,
                        onClick = { onNavigate(NavTab.REMINDERS) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiCard(
                        modifier = Modifier.weight(1f),
                        color = NbColors.Green,
                        badgeText = "STREAK",
                        value = "$topStreak Days",
                        label = topHabit,
                        icon = Icons.Outlined.LocalFireDepartment,
                        onClick = { onNavigate(NavTab.REMINDERS) }
                    )
                    KpiCard(
                        modifier = Modifier.weight(1f),
                        color = NbColors.Lavender,
                        badgeText = "$focusCount SESS",
                        value = DateUtils.formatDurationMin(focusMins),
                        label = "Deep Focus Logged",
                        icon = Icons.Outlined.Schedule,
                        onClick = { onNavigate(NavTab.TOOLBOX) }
                    )
                }
            }
        }

        // 2. 7-DAY SCORE + OVERDUE ROLLOVER MINI CARDS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NbCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("7-DAY SCORE", fontWeight = FontWeight.Black, fontSize = 13.sp, color = NbColors.Ink)
                        NbTag("$avgScore%", containerColor = NbColors.Green)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("$avgScore%", fontWeight = FontWeight.Black, fontSize = 30.sp, color = NbColors.Ink)
                    Spacer(modifier = Modifier.height(8.dp))
                    NbProgressBar(progress = avgScore / 100f)
                }

                NbCard(containerColor = if (overdueCount > 0) NbColors.Pink else NbColors.Surface) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("OVERDUE TASKS", fontWeight = FontWeight.Black, fontSize = 13.sp, color = NbColors.Ink)
                        NbTag(if (overdueCount > 0) "ACTION" else "CLEAR", containerColor = NbColors.Surface)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(overdueCount.toString(), fontWeight = FontWeight.Black, fontSize = 30.sp, color = NbColors.Ink)
                        if (overdueCount > 0) {
                            NbButton("Move to Today", onClick = onRolloverToToday, containerColor = NbColors.Yellow, compact = true)
                        } else {
                            Text("All caught up!", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NbColors.Ink)
                        }
                    }
                }
            }
        }

        // 3. PRODUCTIVITY PULSE 7-DAY DUAL-LINE CHART
        item {
            NbCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PRODUCTIVITY PULSE", fontWeight = FontWeight.Black, fontSize = 14.sp, color = NbColors.Ink)
                        Text("Last 7 days: To-Dos vs Daily Reminders", fontSize = 12.sp, color = NbColors.InkMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NbTag("● To-Dos", containerColor = NbColors.Lavender)
                        NbTag("● Habits", containerColor = NbColors.Green)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                PulseChartCanvas(points = pulsePoints)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    pulsePoints.forEach { p ->
                        Text(p.label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NbColors.InkMuted)
                    }
                }
            }
        }

        // 4. QUICK CAPTURE BAR (With Diagonal Stripes)
        item {
            NbCard(stripes = true, contentPadding = PaddingValues(14.dp)) {
                NbSegmentedTabs(
                    options = listOf("Daily To-Do", "Everyday Reminder"),
                    selectedIndex = if (qcTypeIsReminder) 1 else 0,
                    onSelect = { qcTypeIsReminder = it == 1 }
                )
                Spacer(modifier = Modifier.height(10.dp))
                NbTextField(
                    value = qcTitle,
                    onValueChange = { qcTitle = it },
                    placeholder = if (qcTypeIsReminder) "Quick add recurring reminder..." else "Quick add task for ${DateUtils.formatShort(selDate)}..."
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NbTextField(
                        value = qcTime,
                        onValueChange = { qcTime = it },
                        placeholder = "09:00",
                        modifier = Modifier.weight(1f)
                    )
                    NbButton(
                        text = "Add Item",
                        onClick = {
                            if (qcTitle.isNotBlank()) {
                                if (qcTypeIsReminder) onQuickAddReminder(qcTitle, qcTime)
                                else onQuickAddTodo(qcTitle, qcTime)
                                qcTitle = ""
                            }
                        },
                        containerColor = NbColors.Green
                    )
                }
            }
        }

        // 5. TODAY'S TO-DOS LIST
        item {
            NbCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TO-DOS · ${if (selDate == today) "TODAY" else DateUtils.formatShort(selDate).uppercase()}",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = NbColors.Ink
                    )
                    NbButton("View All", onClick = { onNavigate(NavTab.TODOS) }, containerColor = NbColors.Yellow, compact = true)
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (visibleTodos.isEmpty()) {
                    DashedEmptyBox("No To-Dos for this date yet. Tap + To-Do or use Quick Capture above.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleTodos.forEach { t ->
                            TodoCompactRow(t, onToggle = { onToggleTodo(t.id) }, onEdit = { onEditTodo(t) })
                        }
                    }
                }
            }
        }

        // 6. DAILY REMINDERS LIST
        item {
            NbCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DAILY REMINDERS ($doneRems/${dueRems.size})",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = NbColors.Ink
                    )
                    NbButton("Manage", onClick = { onNavigate(NavTab.REMINDERS) }, containerColor = NbColors.Mint, compact = true)
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (visibleRems.isEmpty()) {
                    DashedEmptyBox("No recurring reminders scheduled for this day.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleRems.forEach { r ->
                            val done = dayLogs[r.id] == true
                            val (streak, _) = DateUtils.computeStreak(r, state.reminderLogs)
                            ReminderCompactRow(
                                reminder = r,
                                done = done,
                                streak = streak,
                                onToggle = { onToggleReminder(r.id) },
                                onEdit = { onEditReminder(r) }
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun KpiCard(
    modifier: Modifier,
    color: Color,
    badgeText: String,
    value: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeColor: Color = NbColors.Surface,
    iconBg: Color = NbColors.Surface,
    onClick: () -> Unit
) {
    NbCard(
        modifier = modifier,
        containerColor = color,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NbIconBadge(containerColor = iconBg, size = 34.dp) {
                Icon(icon, contentDescription = null, tint = NbColors.Ink, modifier = Modifier.size(18.dp))
            }
            NbTag(badgeText, containerColor = badgeColor)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(value, fontWeight = FontWeight.Black, fontSize = 24.sp, color = NbColors.Ink)
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = NbColors.InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PulseChartCanvas(points: List<DayPulsePoint>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        val w = size.width
        val h = size.height
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = h * frac
            drawLine(
                color = Color(0x22171717),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 2f,
                pathEffect = dashEffect
            )
        }

        if (points.size < 2) return@Canvas
        val stepX = w / (points.size - 1)
        fun xAt(i: Int) = i * stepX
        fun yAt(pct: Int) = h - (pct.coerceIn(0, 100) / 100f) * h

        val todoPath = Path()
        val remPath = Path()
        points.forEachIndexed { idx, pt ->
            val x = xAt(idx)
            val ty = yAt(pt.todoPct)
            val ry = yAt(pt.remPct)
            if (idx == 0) {
                todoPath.moveTo(x, ty)
                remPath.moveTo(x, ry)
            } else {
                todoPath.lineTo(x, ty)
                remPath.lineTo(x, ry)
            }
        }

        drawPath(todoPath, color = Color(0xFF8F6FE8), style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(remPath, color = Color(0xFF42B834), style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        points.forEachIndexed { idx, pt ->
            val x = xAt(idx)
            val ty = yAt(pt.todoPct)
            val ry = yAt(pt.remPct)
            drawCircle(NbColors.Lavender, radius = 11f, center = Offset(x, ty))
            drawCircle(NbColors.Ink, radius = 11f, center = Offset(x, ty), style = Stroke(width = 4f))
            drawCircle(NbColors.Green, radius = 11f, center = Offset(x, ry))
            drawCircle(NbColors.Ink, radius = 11f, center = Offset(x, ry), style = Stroke(width = 4f))
        }
    }
}

@Composable
fun TodoCompactRow(t: TodoItem, onToggle: () -> Unit, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (t.completed) Color(0xFFF4EFE6) else NbColors.Surface)
            .border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NbCheckbox(checked = t.completed, onCheckedChange = { onToggle() })
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = t.title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = NbColors.Ink,
                textDecoration = if (t.completed) TextDecoration.LineThrough else TextDecoration.None
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                NbTag(t.category, containerColor = NbColors.pastel(t.color))
                if (t.startTime.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        NbVectorIcon(type = NbIconType.CLOCK, size = 11.dp, tint = NbColors.InkMuted)
                        Text(
                            text = if (t.endTime.isNotBlank()) "${t.startTime}-${t.endTime}" else t.startTime,
                            fontSize = 11.5.sp,
                            color = NbColors.InkMuted
                        )
                    }
                }
                NbTag(t.priority, containerColor = NbColors.SurfaceAlt)
            }
        }
        NbButton("✎", onClick = onEdit, compact = true)
    }
}

@Composable
fun ReminderCompactRow(
    reminder: ReminderItem,
    done: Boolean,
    streak: Int,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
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
        NbCheckbox(checked = done, onCheckedChange = { onToggle() })
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = reminder.title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = NbColors.Ink,
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NbTag(reminder.times.joinToString(", "), containerColor = NbColors.pastel(reminder.color), icon = NbIconType.CLOCK)
                NbTag("${streak}d", containerColor = NbColors.Yellow, icon = NbIconType.FLAME)
            }
        }
        NbButton("✎", onClick = onEdit, compact = true)
    }
}

@Composable
fun DashedEmptyBox(message: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(NbColors.SurfaceAlt)
            .border(1.5.dp, NbColors.InkSubtle, RoundedCornerShape(10.dp))
            .padding(16.dp)
    ) {
        Text(
            text = message,
            fontSize = 13.sp,
            color = NbColors.InkMuted
        )
    }
}
