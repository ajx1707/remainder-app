package com.dayblock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayblock.app.data.DateUtils
import com.dayblock.app.model.AppState
import com.dayblock.app.model.DailyNote
import com.dayblock.app.model.ToolboxTool
import com.dayblock.app.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun ToolboxScreen(
    state: AppState,
    onSelectTool: (ToolboxTool) -> Unit,
    onLogFocus: (Int, String, String) -> Unit,
    onSaveDailyNote: (String, (DailyNote) -> DailyNote) -> Unit,
    onConvertBrainDumpLine: (String, String) -> Unit,
    onApplyTemplate: (String, String) -> Unit,
    onCreateTemplate: (String, String) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onExportJson: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val today = DateUtils.todayStr()
    val selDate = state.selectedDate.ifBlank { today }
    val todayFocusMins = state.focusSessions.filter { it.date == today }.sumOf { it.minutes }

    // Focus timer state
    var timerIsBreak by remember { mutableStateOf(false) }
    var durationSec by remember { mutableIntStateOf(25 * 60) }
    var remainingSec by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }
    var linkedTodoId by remember { mutableStateOf("") }

    LaunchedEffect(running) {
        while (running && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (remainingSec <= 0) {
                running = false
                val mins = (durationSec / 60).coerceAtLeast(1)
                if (!timerIsBreak) {
                    val linked = state.todos.firstOrNull { it.id == linkedTodoId }
                    onLogFocus(mins, linkedTodoId, linked?.title ?: "Deep Focus Block")
                    onShowToast("Focus complete! Logged ${mins}m")
                } else {
                    onShowToast("Break finished!")
                }
                remainingSec = durationSec
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Heading matching Screenshot 2 ("BROWSE 5 PRODUCTIVITY TOOLS")
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("BROWSE", fontWeight = FontWeight.Black, fontSize = 19.sp, color = NbColors.Ink)
                NbHighlightMark("5")
                Text("PRODUCTIVITY TOOLS", fontWeight = FontWeight.Black, fontSize = 19.sp, color = NbColors.Ink)
            }
        }

        // 2-Column Neo-Brutalist Tool Grid (Screenshot 2)
        item {
            val tiles = listOf(
                Triple(ToolboxTool.FOCUS, NbIconType.CLOCK, DateUtils.formatDurationMin(todayFocusMins)) to NbColors.Lavender,
                Triple(ToolboxTool.BRAINDUMP, NbIconType.NOTE, (state.dailyNotes[selDate]?.brainDump.orEmpty().lines().count { it.isNotBlank() }).toString()) to NbColors.Yellow,
                Triple(ToolboxTool.TEMPLATES, NbIconType.BLOCKS, state.templates.size.toString()) to NbColors.Mint,
                Triple(ToolboxTool.REVIEW, NbIconType.SPARK, state.dailyNotes.size.toString()) to NbColors.Peach,
                Triple(ToolboxTool.ANALYTICS, NbIconType.CHART, (state.todos.size + state.reminders.size).toString()) to NbColors.Blue
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (triple, badgeBg) ->
                            val (tool, toolIcon, countStr) = triple
                            val active = state.activeTool == tool
                            NbCard(
                                modifier = Modifier.weight(1f),
                                containerColor = if (active) Color(0xFFFFF7D1) else NbColors.Surface,
                                shadowOffset = if (active) 6.dp else 4.dp,
                                contentPadding = PaddingValues(13.dp),
                                onClick = { onSelectTool(tool) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NbIconBadge(containerColor = badgeBg, size = 34.dp) {
                                        NbVectorIcon(type = toolIcon, size = 18.dp)
                                    }
                                    Text(countStr, fontWeight = FontWeight.Black, fontSize = 17.sp, color = NbColors.Ink)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(tool.title, fontWeight = FontWeight.Black, fontSize = 12.5.sp, color = NbColors.Ink)
                                Text(tool.desc, fontSize = 11.5.sp, color = NbColors.InkMuted, lineHeight = 15.sp)
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // ACTIVE TOOL WORKSPACE
        item {
            when (state.activeTool) {
                ToolboxTool.FOCUS -> {
                    val todayTodos = state.todos.filter { it.date == today && !it.completed }
                    val todaySessions = state.focusSessions.filter { it.date == today }
                    val mm = (remainingSec / 60).toString().padStart(2, '0')
                    val ss = (remainingSec % 60).toString().padStart(2, '0')

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NbCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NbButton("25m Pomo", onClick = {
                                        running = false; timerIsBreak = false; durationSec = 25 * 60; remainingSec = durationSec
                                    }, containerColor = if (!timerIsBreak && durationSec == 1500) NbColors.Yellow else NbColors.Surface, compact = true)
                                    NbButton("50m Deep", onClick = {
                                        running = false; timerIsBreak = false; durationSec = 50 * 60; remainingSec = durationSec
                                    }, containerColor = if (!timerIsBreak && durationSec == 3000) NbColors.Yellow else NbColors.Surface, compact = true)
                                    NbButton("5m Break", onClick = {
                                        running = false; timerIsBreak = true; durationSec = 5 * 60; remainingSec = durationSec
                                    }, containerColor = if (timerIsBreak) NbColors.Mint else NbColors.Surface, compact = true)
                                }

                                Text("$mm:$ss", fontWeight = FontWeight.Black, fontSize = 54.sp, color = NbColors.Ink)

                                if (todayTodos.isNotEmpty()) {
                                    Text("LINK TO TODAY'S TASK", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = NbColors.InkMuted)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                        todayTodos.take(4).forEach { t ->
                                            NbTag(
                                                text = (if (linkedTodoId == t.id) "✓ " else "") + t.title,
                                                containerColor = if (linkedTodoId == t.id) NbColors.Lavender else NbColors.SurfaceAlt,
                                                onClick = { linkedTodoId = if (linkedTodoId == t.id) "" else t.id }
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NbButton(if (running) "⏸ Pause" else "▶ Start", onClick = { running = !running }, containerColor = NbColors.Green)
                                    NbButton("↺ Reset", onClick = { running = false; remainingSec = durationSec })
                                    NbButton("+ Log", onClick = {
                                        val elapsed = ((durationSec - remainingSec) / 60).coerceAtLeast(15)
                                        val linked = state.todos.firstOrNull { it.id == linkedTodoId }
                                        onLogFocus(elapsed, linkedTodoId, linked?.title ?: "Focus Block")
                                        onShowToast("Logged ${elapsed}m focus session!")
                                    }, containerColor = NbColors.Lavender)
                                }
                            }
                        }

                        NbCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TODAY'S FOCUS SESSIONS", fontWeight = FontWeight.Black, fontSize = 13.5.sp)
                                NbTag(DateUtils.formatDurationMin(todayFocusMins), containerColor = NbColors.Lavender)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (todaySessions.isEmpty()) {
                                DashedEmptyBox("Start a focus block to log deep work minutes!")
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    todaySessions.forEach { s ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(NbColors.SurfaceAlt)
                                                .border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
                                                .padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(s.label, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                            NbTag("${s.minutes}m", containerColor = NbColors.Green)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ToolboxTool.BRAINDUMP -> {
                    val note = state.dailyNotes[selDate] ?: DailyNote()
                    var text by remember(selDate, note.brainDump) { mutableStateOf(note.brainDump) }
                    val lines = text.lines().map { it.removePrefix("-").removePrefix("*").trim() }.filter { it.isNotBlank() }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NbCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("BRAIN DUMP · ${DateUtils.formatShort(selDate).uppercase()}", fontWeight = FontWeight.Black, fontSize = 13.5.sp)
                                NbTag("SCRATCHPAD", containerColor = NbColors.Yellow)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            NbTextField(
                                value = text,
                                onValueChange = { text = it },
                                placeholder = "- Draft proposal\n- Buy coffee filters",
                                singleLine = false,
                                minLines = 5
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            NbButton("Save Scratchpad", onClick = {
                                onSaveDailyNote(selDate) { it.copy(brainDump = text) }
                                onShowToast("Scratchpad saved!")
                            }, containerColor = NbColors.Green)
                        }

                        NbCard {
                            Text("1-CLICK CONVERT TO TO-DO (${lines.size})", fontWeight = FontWeight.Black, fontSize = 13.5.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            if (lines.isEmpty()) {
                                DashedEmptyBox("Write lines above to turn them into tasks.")
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    lines.forEach { line ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(NbColors.SurfaceAlt)
                                                .border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
                                                .padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(line, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                            NbButton("+ To-Do", onClick = {
                                                onConvertBrainDumpLine(line, selDate)
                                                onShowToast("Added \"$line\" to To-Dos!")
                                            }, containerColor = NbColors.Yellow, compact = true)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ToolboxTool.TEMPLATES -> {
                    var newName by remember { mutableStateOf("") }
                    var newTask by remember { mutableStateOf("") }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NbCard {
                            Text("ROUTINE BLUEPRINTS", fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Text("Stamp reusable tasks directly onto ${DateUtils.formatHuman(selDate)}.", fontSize = 12.sp, color = NbColors.InkMuted)
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                state.templates.forEach { tpl ->
                                    NbCard(containerColor = NbColors.pastel(tpl.color), shadowOffset = 3.dp, contentPadding = PaddingValues(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(tpl.name, fontWeight = FontWeight.Black, fontSize = 15.sp)
                                            NbButton("✕", onClick = { onDeleteTemplate(tpl.id) }, compact = true)
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        tpl.tasks.forEach { tk ->
                                            Text("• ${tk.startTime} ${tk.title}", fontSize = 12.5.sp)
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        NbButton(
                                            text = "Apply to ${DateUtils.formatShort(selDate)}",
                                            onClick = { onApplyTemplate(tpl.id, selDate) },
                                            compact = true
                                        )
                                    }
                                }
                            }
                        }

                        NbCard {
                            Text("+ NEW BLUEPRINT", fontWeight = FontWeight.Black, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            NbTextField(newName, { newName = it }, "Blueprint name (e.g. Morning Deep Work)")
                            Spacer(modifier = Modifier.height(8.dp))
                            NbTextField(newTask, { newTask = it }, "Starter task title")
                            Spacer(modifier = Modifier.height(8.dp))
                            NbButton("Save Blueprint", onClick = {
                                if (newName.isNotBlank()) {
                                    onCreateTemplate(newName, newTask)
                                    newName = ""; newTask = ""
                                }
                            }, containerColor = NbColors.Yellow, compact = true)
                        }
                    }
                }

                ToolboxTool.REVIEW -> {
                    val note = state.dailyNotes[selDate] ?: DailyNote()
                    var mood by remember(selDate, note.mood) { mutableStateOf(note.mood) }
                    var win by remember(selDate, note.win) { mutableStateOf(note.win) }
                    var tomorrowTop by remember(selDate, note.tomorrowTop) { mutableStateOf(note.tomorrowTop) }
                    val moods = listOf(
                        listOf("great", "Peak", NbColors.Green, NbIconType.FLAME),
                        listOf("good", "Steady", NbColors.Yellow, NbIconType.MOOD_STEADY),
                        listOf("okay", "Neutral", NbColors.Blue, NbIconType.MOOD_NEUTRAL),
                        listOf("tired", "Low", NbColors.Pink, NbIconType.MOOD_LOW)
                    )

                    NbCard {
                        Text("END-OF-DAY CHECK-IN · ${DateUtils.formatShort(selDate).uppercase()}", fontWeight = FontWeight.Black, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("MOOD & ENERGY", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            moods.forEach { row ->
                                val id = row[0] as String
                                val label = row[1] as String
                                val col = row[2] as Color
                                val mIcon = row[3] as NbIconType
                                NbButton(
                                    text = label,
                                    onClick = { mood = id },
                                    containerColor = if (mood == id) col else NbColors.Surface,
                                    icon = mIcon,
                                    compact = true
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("TODAY'S #1 WIN", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        NbTextField(win, { win = it }, "What moved the needle today?")
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("TOMORROW'S TOP PRIORITY", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        NbTextField(tomorrowTop, { tomorrowTop = it }, "First thing to tackle tomorrow...")
                        Spacer(modifier = Modifier.height(12.dp))
                        NbButton("Save Check-In", onClick = {
                            onSaveDailyNote(selDate) { it.copy(mood = mood, win = win, tomorrowTop = tomorrowTop) }
                            onShowToast("Daily check-in saved!")
                        }, containerColor = NbColors.Green)
                    }
                }

                ToolboxTool.ANALYTICS -> {
                    val catStats = state.todos.groupBy { it.category.ifBlank { "Personal" } }
                    val totalFocus = state.focusSessions.sumOf { it.minutes }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NbCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("CATEGORY BREAKDOWN", fontWeight = FontWeight.Black, fontSize = 14.sp)
                                NbTag("${state.todos.count { it.completed }}/${state.todos.size} DONE", containerColor = NbColors.Blue)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (catStats.isEmpty()) {
                                DashedEmptyBox("Complete tasks to see category insights.")
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    catStats.forEach { (cat, list) ->
                                        val done = list.count { it.completed }
                                        val pct = if (list.isNotEmpty()) done.toFloat() / list.size else 0f
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(cat, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Text("$done/${list.size}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            }
                                            NbProgressBar(progress = pct)
                                        }
                                    }
                                }
                            }
                        }

                        NbCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("BACKUP & PORTABILITY", fontWeight = FontWeight.Black, fontSize = 14.sp)
                                NbTag("${DateUtils.formatDurationMin(totalFocus)} FOCUS", containerColor = NbColors.Green)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Share or save a full JSON backup of your tasks, habits, and history.", fontSize = 12.5.sp, color = NbColors.InkMuted)
                            Spacer(modifier = Modifier.height(10.dp))
                            NbButton("⬇ Share / Export JSON Backup", onClick = onExportJson, containerColor = NbColors.Yellow)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
