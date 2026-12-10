package com.dayblock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
import com.dayblock.app.model.TodoItem
import com.dayblock.app.ui.theme.*

@Composable
fun TodosScreen(
    state: AppState,
    onSetDate: (String) -> Unit,
    onSetMatrixMode: (Boolean) -> Unit,
    onOpenNewTodo: () -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onToggleTodo: (String) -> Unit,
    onToggleSubtask: (String, String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onRolloverAll: () -> Unit
) {
    val today = DateUtils.todayStr()
    val selDate = state.selectedDate.ifBlank { today }
    val query = state.searchQuery.trim().lowercase()

    var scopeIdx by remember { mutableIntStateOf(0) } // 0:Selected, 1:Planned, 2:Overdue, 3:All
    var catFilter by remember { mutableStateOf("ALL") }

    val overdueCount = state.todos.count { !it.completed && it.date < today }
    val categories = remember(state.todos) {
        listOf("ALL") + state.todos.map { it.category.ifBlank { "Personal" } }.distinct()
    }

    val filtered = remember(state.todos, selDate, today, scopeIdx, catFilter, query) {
        val prioRank = mapOf("urgent" to 0, "high" to 1, "medium" to 2, "low" to 3)
        state.todos.filter { t ->
            val scopeMatch = when (scopeIdx) {
                0 -> t.date == selDate
                1 -> t.date >= today
                2 -> !t.completed && t.date < today
                else -> true
            }
            val catMatch = catFilter == "ALL" || t.category == catFilter
            val qMatch = query.isBlank() ||
                t.title.lowercase().contains(query) ||
                t.notes.lowercase().contains(query) ||
                t.category.lowercase().contains(query)
            scopeMatch && catMatch && qMatch
        }.sortedWith(
            compareBy<TodoItem> { it.completed }
                .thenBy { it.date }
                .thenBy { it.startTime.ifBlank { "99:99" } }
                .thenBy { prioRank[it.priority] ?: 2 }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("DAILY TO-DOS", fontWeight = FontWeight.Black, fontSize = 20.sp, color = NbColors.Ink)
                        NbHighlightMark(filtered.size.toString())
                    }
                    NbButton("+ Add To-Do", onClick = onOpenNewTodo, containerColor = NbColors.Yellow, compact = true)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        NbButton("‹", onClick = { scopeIdx = 0; onSetDate(DateUtils.addDays(selDate, -1)) }, compact = true)
                        NbTag(
                            text = if (selDate == today) "Today · ${DateUtils.formatShort(selDate)}" else DateUtils.formatShort(selDate),
                            containerColor = NbColors.Surface
                        )
                        NbButton("›", onClick = { scopeIdx = 0; onSetDate(DateUtils.addDays(selDate, 1)) }, compact = true)
                    }
                    NbSegmentedTabs(
                        options = listOf("List", "Matrix"),
                        selectedIndex = if (state.todoMatrixMode) 1 else 0,
                        onSelect = { onSetMatrixMode(it == 1) }
                    )
                }
            }
        }

        // Overdue Rollover Banner
        if (overdueCount > 0) {
            item {
                NbCard(containerColor = NbColors.Pink, contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = "$overdueCount unfinished task(s) from previous days are still open.",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = NbColors.Ink
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NbButton("Inspect", onClick = { scopeIdx = 2 }, compact = true)
                        NbButton("Roll Over to Today", onClick = {
                            onRolloverAll()
                            scopeIdx = 0
                        }, containerColor = NbColors.Yellow, compact = true)
                    }
                }
            }
        }

        // Scope & Category Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    NbSegmentedTabs(
                        options = listOf(
                            if (selDate == today) "Today" else DateUtils.formatShort(selDate),
                            "Planned",
                            "Overdue ($overdueCount)",
                            "History"
                        ),
                        selectedIndex = scopeIdx,
                        onSelect = { scopeIdx = it }
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        NbTag(
                            text = if (cat == "ALL") "All Categories" else cat,
                            containerColor = if (catFilter == cat) NbColors.Yellow else NbColors.Surface,
                            onClick = { catFilter = cat }
                        )
                    }
                }
            }
        }

        // Matrix View or List View
        if (state.todoMatrixMode) {
            val quadrants = listOf(
                Triple("Do First (Urgent)", NbColors.Pink, filtered.filter { it.priority == "urgent" }),
                Triple("High Impact", NbColors.Yellow, filtered.filter { it.priority == "high" }),
                Triple("Schedule & Steady", NbColors.Blue, filtered.filter { it.priority == "medium" }),
                Triple("Quick Wins / Low", NbColors.Mint, filtered.filter { it.priority == "low" })
            )
            items(quadrants) { (title, badgeColor, qList) ->
                NbCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title.uppercase(), fontWeight = FontWeight.Black, fontSize = 13.5.sp, color = NbColors.Ink)
                        NbTag(qList.size.toString(), containerColor = badgeColor)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (qList.isEmpty()) {
                        DashedEmptyBox("Empty quadrant")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            qList.forEach { t ->
                                FullTodoCardRow(t, onToggleTodo, onToggleSubtask, onEditTodo, onDeleteTodo)
                            }
                        }
                    }
                }
            }
        } else {
            if (filtered.isEmpty()) {
                item {
                    NbCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Nothing here yet", fontWeight = FontWeight.Black, fontSize = 17.sp, color = NbColors.Ink)
                            Text("Add a task for ${DateUtils.formatHuman(selDate)} or switch filter scope.", fontSize = 13.sp, color = NbColors.InkMuted)
                            NbButton("+ Create To-Do", onClick = onOpenNewTodo, containerColor = NbColors.Yellow)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { t ->
                    FullTodoCardRow(t, onToggleTodo, onToggleSubtask, onEditTodo, onDeleteTodo)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun FullTodoCardRow(
    t: TodoItem,
    onToggleTodo: (String) -> Unit,
    onToggleSubtask: (String, String) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onDeleteTodo: (String) -> Unit
) {
    val doneSubs = t.subtasks.count { it.done }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (t.completed) Color(0xFFF4EFE6) else NbColors.Surface)
            .border(2.dp, NbColors.Ink, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NbCheckbox(checked = t.completed, onCheckedChange = { onToggleTodo(t.id) })
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = t.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = NbColors.Ink,
                    textDecoration = if (t.completed) TextDecoration.LineThrough else TextDecoration.None
                )
                if (t.notes.isNotBlank()) {
                    Text(t.notes, fontSize = 12.5.sp, color = NbColors.InkMuted)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NbTag(t.category, containerColor = NbColors.pastel(t.color))
                    NbTag(t.priority)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        NbVectorIcon(type = NbIconType.CALENDAR, size = 11.dp, tint = NbColors.InkMuted)
                        Text(DateUtils.formatShort(t.date), fontSize = 11.5.sp, color = NbColors.InkMuted)
                    }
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
                    if (t.subtasks.isNotEmpty()) {
                        NbTag("✓ $doneSubs/${t.subtasks.size} steps", containerColor = NbColors.Surface)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NbButton("✎", onClick = { onEditTodo(t) }, compact = true)
                NbButton("✕", onClick = { onDeleteTodo(t.id) }, containerColor = NbColors.Pink, compact = true)
            }
        }

        if (t.subtasks.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(start = 32.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                t.subtasks.forEach { st ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NbCheckbox(checked = st.done, onCheckedChange = { onToggleSubtask(t.id, st.id) }, size = 18.dp)
                        Text(
                            text = st.text,
                            fontSize = 12.5.sp,
                            color = if (st.done) NbColors.InkMuted else NbColors.Ink,
                            textDecoration = if (st.done) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
            }
        }
    }
}
