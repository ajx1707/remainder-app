package com.dayblock.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayblock.app.data.DateUtils
import com.dayblock.app.model.AppState
import com.dayblock.app.model.NavTab
import com.dayblock.app.ui.theme.*
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DayblockTopBar(
    state: AppState,
    onSearchChange: (String) -> Unit,
    onOpenTodoModal: () -> Unit,
    onOpenReminderModal: () -> Unit,
    onOpenSettingsModal: () -> Unit,
    onOpenAgendaDrawer: () -> Unit
) {
    val today = remember { DateUtils.todayStr() }
    val heroMetrics = remember(state.todos, state.reminders, state.reminderLogs, today) {
        val todayTodos = state.todos.filter { it.date == today }
        val doneTodos = todayTodos.count { it.completed }
        val dueRems = state.reminders.filter { DateUtils.isReminderDueOnDate(it, today) }
        val todayLogs = state.reminderLogs[today].orEmpty()
        val doneRems = dueRems.count { todayLogs[it.id] == true }

        val totalToday = todayTodos.size + dueRems.size
        val doneToday = doneTodos + doneRems
        val momentumPct = if (totalToday > 0) (doneToday.toFloat() / totalToday) else 0f
        val topStreak = state.reminders.maxOfOrNull { DateUtils.computeStreak(it, state.reminderLogs).first } ?: 0
        listOf(totalToday, doneToday, momentumPct, topStreak)
    }
    val totalToday = heroMetrics[0] as Int
    val doneToday = heroMetrics[1] as Int
    val momentumPct = heroMetrics[2] as Float
    val topStreak = heroMetrics[3] as Int

    val vibeTag = when {
        totalToday == 0 -> Triple("READY TO PLAN", NbColors.Yellow, NbIconType.BOLT)
        doneToday == totalToday -> Triple("100% CONQUERED", NbColors.Green, NbIconType.SPARK)
        momentumPct >= 0.5f -> Triple("ON A ROLL", NbColors.Peach, NbIconType.FLAME)
        else -> Triple("LOCK IN TODAY", NbColors.Lavender, NbIconType.TARGET)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Neo-Brutalist Hero Banner (No date/time clutter, no exposed sync badge)
        NbCard(
            containerColor = NbColors.Surface,
            shadowOffset = 4.dp,
            stripes = true,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NbTag(vibeTag.first, containerColor = vibeTag.second, icon = vibeTag.third)
                        if (topStreak > 0) {
                            NbTag("${topStreak}D STREAK", containerColor = NbColors.Green, icon = NbIconType.FLAME)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${DateUtils.getGreeting()}, ${state.profile.name}!",
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp,
                        color = NbColors.Ink
                    )
                }

                // Profile Initials Avatar
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NbColors.Yellow)
                        .border(2.dp, NbColors.Ink, RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenSettingsModal)
                ) {
                    Text(
                        text = state.profile.initials,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = NbColors.Ink
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    NbProgressBar(progress = momentumPct)
                }
                Text(
                    text = if (totalToday > 0) "$doneToday/$totalToday DONE" else "FRESH SLATE",
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    color = NbColors.Ink
                )
            }
        }

        // Full-width Search Box
        NbTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = "Search tasks, reminders..."
        )

        // Action Row: + To-Do | + Reminder | Agenda Drawer (Fixed shadow fillWidth!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NbButton(
                text = "+ To-Do",
                onClick = onOpenTodoModal,
                containerColor = NbColors.Yellow,
                compact = true,
                fillWidth = true,
                modifier = Modifier.weight(1f)
            )
            NbButton(
                text = "+ Reminder",
                onClick = onOpenReminderModal,
                containerColor = NbColors.Mint,
                compact = true,
                fillWidth = true,
                modifier = Modifier.weight(1f)
            )
            NbIconBadge(containerColor = NbColors.Surface, size = 36.dp) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onOpenAgendaDrawer)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DateRange,
                        contentDescription = "Agenda Timeline",
                        tint = NbColors.Ink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DayblockBottomNav(
    state: AppState,
    onSelectTab: (NavTab) -> Unit
) {
    val today = DateUtils.todayStr()
    val openTodos = state.todos.count { it.date == today && !it.completed }
    val dueRems = state.reminders.count {
        DateUtils.isReminderDueOnDate(it, today) && state.reminderLogs[today]?.get(it.id) != true
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NbColors.Surface)
            .border(width = 2.dp, color = NbColors.Ink)
            .navigationBarsPadding()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        NavTab.entries.forEach { tab ->
            val active = state.activeTab == tab
            val icon: ImageVector = when (tab) {
                NavTab.DASHBOARD -> Icons.Outlined.Home
                NavTab.TODOS -> Icons.Outlined.CheckBox
                NavTab.REMINDERS -> Icons.Outlined.Notifications
                NavTab.CALENDAR -> Icons.Outlined.CalendarMonth
                NavTab.TOOLBOX -> Icons.Outlined.GridView
            }
            val badgeCount = when (tab) {
                NavTab.TODOS -> openTodos
                NavTab.REMINDERS -> dueRems
                else -> 0
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) NbColors.Yellow else Color.Transparent)
                    .then(
                        if (active) Modifier.border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
                        else Modifier
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 6.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = NbColors.Ink,
                            modifier = Modifier.size(20.dp)
                        )
                        if (badgeCount > 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-4).dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(NbColors.Pink)
                                    .border(1.5.dp, NbColors.Ink, CircleShape)
                            ) {
                                Text(
                                    text = badgeCount.toString(),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    color = NbColors.Ink
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = NbColors.Ink
                    )
                }
            }
        }
    }
}

/**
 * Right Mint/Lime Panel Drawer (Screenshot 1) with Mini Calendar + Time-Blocked "My To-Do List".
 */
@Composable
fun AgendaDrawerContent(
    state: AppState,
    onJumpToday: () -> Unit,
    onSyncNow: () -> Unit,
    onTestNotify: () -> Unit,
    onClose: () -> Unit,
    onPickDate: (String) -> Unit,
    onChangeMonth: (String) -> Unit,
    onAddTimedTodo: () -> Unit,
    onToggleTodo: (String) -> Unit,
    onToggleReminder: (String) -> Unit
) {
    val today = DateUtils.todayStr()
    val ym = runCatching { YearMonth.parse(state.calMonth) }.getOrElse { YearMonth.now() }
    val monthLabel = "${ym.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${ym.year}"
    val firstDay = ym.atDay(1)
    val leadDays = DateUtils.jsDayOfWeek(firstDay)
    val gridStart = firstDay.minusDays(leadDays.toLong())
    val cells = (0 until 42).map { gridStart.plusDays(it.toLong()) }

    val activeDates = buildSet {
        state.todos.forEach { add(it.date) }
        state.reminderLogs.forEach { (d, map) -> if (map.values.any { it }) add(d) }
    }

    val dayTodos = state.todos.filter { it.date == state.selectedDate }
    val dayRems = state.reminders.filter { DateUtils.isReminderDueOnDate(it, state.selectedDate) }
    val dayLogs = state.reminderLogs[state.selectedDate].orEmpty()

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 340.dp)
            .background(Brush.verticalGradient(listOf(NbColors.RailMintTop, NbColors.RailMintBot)))
            .border(2.dp, NbColors.Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header utility icons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NbButton("Today", onClick = onJumpToday, compact = true)
                NbButton("Sync", onClick = onSyncNow, compact = true)
                NbButton("Bell", onClick = onTestNotify, compact = true)
            }
            NbButton("✕", onClick = onClose, containerColor = NbColors.Pink, compact = true)
        }

        // Mini Calendar Card
        NbCard(containerColor = NbColors.Surface, shadowOffset = 3.dp, contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(monthLabel, fontWeight = FontWeight.Black, fontSize = 14.5.sp, color = NbColors.Ink)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    NbButton("‹", onClick = { onChangeMonth(ym.minusMonths(1).toString()) }, compact = true)
                    NbButton("›", onClick = { onChangeMonth(ym.plusMonths(1).toString()) }, compact = true)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { d ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(d, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = NbColors.InkMuted)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    week.forEach { dt ->
                        val dateStr = dt.toString()
                        val isToday = dateStr == today
                        val isSel = dateStr == state.selectedDate
                        val other = dt.monthValue != ym.monthValue
                        val hasItems = activeDates.contains(dateStr)

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    when {
                                        isSel -> NbColors.Lavender
                                        isToday -> NbColors.Yellow
                                        else -> Color.Transparent
                                    }
                                )
                                .then(
                                    if (isSel || isToday) Modifier.border(2.dp, NbColors.Ink, RoundedCornerShape(7.dp))
                                    else Modifier
                                )
                                .clickable { onPickDate(dateStr) }
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dt.dayOfMonth.toString(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = if (other) NbColors.InkSubtle else NbColors.Ink
                                )
                                if (hasItems) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(NbColors.Ink)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Time-Blocked "My To-Do List"
        NbCard(
            modifier = Modifier.weight(1f),
            containerColor = Color(0xCCFFFDF5),
            shadowOffset = 3.dp,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("My To-Do List", fontWeight = FontWeight.Black, fontSize = 15.sp, color = NbColors.Ink)
                    Text(
                        text = if (state.selectedDate == today) "Today" else DateUtils.formatShort(state.selectedDate),
                        fontSize = 11.sp,
                        color = NbColors.InkMuted
                    )
                }
                NbButton("+ Block", onClick = onAddTimedTodo, containerColor = NbColors.Yellow, compact = true)
            }

            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(17) { idx ->
                    val hour = 6 + idx
                    val hhPrefix = hour.toString().padStart(2, '0')
                    val hourTodos = dayTodos.filter { it.startTime.startsWith("$hhPrefix:") }
                    val hourRems = dayRems.filter { rem -> rem.times.any { it.startsWith("$hhPrefix:") } }
                    if (hour !in 8..21 && hourTodos.isEmpty() && hourRems.isEmpty()) return@items

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Text(
                            text = "$hhPrefix:00",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = NbColors.InkMuted,
                            modifier = Modifier.width(44.dp)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, Color(0x33171717))
                                .padding(start = 6.dp, top = 4.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            hourTodos.forEach { t ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(NbColors.pastel(t.color))
                                        .border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
                                        .clickable { onToggleTodo(t.id) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = t.title,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            textDecoration = if (t.completed) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = NbColors.Ink
                                        )
                                        Text(
                                            text = if (t.endTime.isNotBlank()) "${t.startTime} - ${t.endTime}" else t.startTime,
                                            fontSize = 10.sp,
                                            color = NbColors.InkMuted
                                        )
                                    }
                                }
                            }
                            hourRems.forEach { r ->
                                val done = dayLogs[r.id] == true
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(NbColors.pastel(r.color))
                                        .border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
                                        .clickable { onToggleReminder(r.id) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        NbVectorIcon(type = NbIconType.BELL, size = 12.dp)
                                        Text(
                                            text = r.title,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = NbColors.Ink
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
}
