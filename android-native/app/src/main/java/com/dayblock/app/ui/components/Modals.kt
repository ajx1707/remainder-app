package com.dayblock.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dayblock.app.data.DateUtils
import com.dayblock.app.model.*
import com.dayblock.app.ui.theme.*

@Composable
fun TodoEditorDialog(
    existing: TodoItem?,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        date: String,
        startTime: String,
        endTime: String,
        priority: String,
        category: String,
        color: String,
        notes: String,
        subtasks: List<Subtask>
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var date by remember { mutableStateOf(existing?.date ?: defaultDate) }
    var startTime by remember { mutableStateOf(existing?.startTime ?: "") }
    var endTime by remember { mutableStateOf(existing?.endTime ?: "") }
    var priority by remember { mutableStateOf(existing?.priority ?: "medium") }
    var category by remember { mutableStateOf(existing?.category ?: "Personal") }
    var color by remember { mutableStateOf(existing?.color ?: "yellow") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var subsText by remember { mutableStateOf(existing?.subtasks?.joinToString("\n") { it.text } ?: "") }

    var pickStartClock by remember { mutableStateOf(false) }
    var pickEndClock by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            NbCard(containerColor = NbColors.Surface, shadowOffset = 6.dp) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (existing == null) "NEW DAILY TO-DO" else "EDIT DAILY TO-DO", fontWeight = FontWeight.Black, fontSize = 15.sp)
                        NbButton("✕", onClick = onDismiss, compact = true)
                    }

                    Text("TASK TITLE", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(title, { title = it }, "e.g. Ship landing page update")

                    Text("PLANNED DATE (YYYY-MM-DD)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(date, { date = it }, "2026-12-10")

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("START TIME", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            NbButton(
                                text = startTime.ifBlank { "Pick Clock" },
                                onClick = { pickStartClock = true },
                                containerColor = NbColors.SurfaceAlt,
                                compact = true,
                                fillWidth = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("END TIME", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            NbButton(
                                text = endTime.ifBlank { "Pick Clock" },
                                onClick = { pickEndClock = true },
                                containerColor = NbColors.SurfaceAlt,
                                compact = true,
                                fillWidth = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Text("CATEGORY", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Work", "Personal", "Health", "Study", "Errands").forEach { c ->
                            NbTag(c, containerColor = if (category == c) NbColors.Yellow else NbColors.SurfaceAlt, onClick = { category = c })
                        }
                    }

                    Text("PRIORITY", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("urgent", "high", "medium", "low").forEach { p ->
                            NbTag(p, containerColor = if (priority == p) NbColors.Pink else NbColors.SurfaceAlt, onClick = { priority = p })
                        }
                    }

                    Text("PASTEL COLOR", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("yellow", "lavender", "mint", "blue", "peach", "pink", "green").forEach { col ->
                            NbTag(
                                text = col,
                                containerColor = NbColors.pastel(col),
                                modifier = if (color == col) Modifier.border(2.dp, NbColors.Ink, RoundedCornerShape(6.dp)) else Modifier,
                                onClick = { color = col }
                            )
                        }
                    }

                    Text("SUBTASKS (ONE PER LINE)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(subsText, { subsText = it }, "Step 1\nStep 2", singleLine = false, minLines = 2)

                    Text("NOTES", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(notes, { notes = it }, "Optional context or links...")

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        NbButton("Cancel", onClick = onDismiss)
                        Spacer(modifier = Modifier.width(8.dp))
                        NbButton(
                            text = if (existing == null) "Create To-Do" else "Save",
                            onClick = {
                                if (title.isNotBlank()) {
                                    val prev = existing?.subtasks.orEmpty()
                                    val subs = subsText.lines().map { it.trim() }.filter { it.isNotBlank() }.mapIndexed { idx, txt ->
                                        val match = prev.getOrNull(idx)
                                        Subtask(
                                            id = match?.id ?: DateUtils.uid("st"),
                                            text = txt,
                                            done = if (match?.text == txt) match.done else false
                                        )
                                    }
                                    onSave(title, date, startTime, endTime, priority, category, color, notes, subs)
                                }
                            },
                            containerColor = NbColors.Green
                        )
                    }
                }
            }
        }
    }

    if (pickStartClock) {
        ClockPickerDialog(initial = startTime.ifBlank { "09:00" }, onDismiss = { pickStartClock = false }) { picked ->
            startTime = picked
            pickStartClock = false
        }
    }
    if (pickEndClock) {
        ClockPickerDialog(initial = endTime.ifBlank { "10:00" }, onDismiss = { pickEndClock = false }) { picked ->
            endTime = picked
            pickEndClock = false
        }
    }
}

@Composable
fun ReminderEditorDialog(
    existing: ReminderItem?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        times: List<String>,
        frequency: String,
        daysOfWeek: List<Int>,
        intervalDays: Int,
        category: String,
        color: String,
        notes: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    val timesState = remember { mutableStateListOf<String>().apply { addAll(existing?.times?.ifEmpty { listOf("09:00") } ?: listOf("09:00")) } }
    var freq by remember { mutableStateOf(existing?.frequency ?: "daily") }
    val selectedDays = remember { mutableStateListOf<Int>().apply { addAll(existing?.daysOfWeek ?: listOf(1, 2, 3, 4, 5)) } }
    var intervalStr by remember { mutableStateOf((existing?.intervalDays ?: 2).toString()) }
    var category by remember { mutableStateOf(existing?.category ?: "Habit") }
    var color by remember { mutableStateOf(existing?.color ?: "mint") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var editingTimeIndex by remember { mutableStateOf<Int?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            NbCard(containerColor = NbColors.Surface, shadowOffset = 6.dp) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (existing == null) "NEW EVERYDAY REMINDER" else "EDIT DAILY REMINDER", fontWeight = FontWeight.Black, fontSize = 15.sp)
                        NbButton("✕", onClick = onDismiss, compact = true)
                    }

                    Text("WHAT DO YOU NEED TO REMEMBER?", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(title, { title = it }, "e.g. Take vitamins & 500ml water")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ALERT TIME(S) · CLOCK PICKER", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                        NbButton("+ Add Time", onClick = { timesState.add("18:00") }, compact = true)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        timesState.forEachIndexed { idx, hhmm ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NbButton(
                                    text = hhmm,
                                    onClick = { editingTimeIndex = idx },
                                    containerColor = NbColors.SurfaceAlt,
                                    fillWidth = true,
                                    icon = NbIconType.CLOCK,
                                    modifier = Modifier.weight(1f)
                                )
                                if (timesState.size > 1) {
                                    NbButton("✕", onClick = { timesState.removeAt(idx) }, containerColor = NbColors.Pink, compact = true)
                                }
                            }
                        }
                    }

                    // Quick Time Presets
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("08:00" to "8:00 AM", "12:00" to "12:00 PM", "18:00" to "6:00 PM", "21:00" to "9:00 PM").forEach { (hhmm, lbl) ->
                            NbTag(lbl, containerColor = NbColors.Yellow, onClick = {
                                if (timesState.isNotEmpty()) timesState[timesState.lastIndex] = hhmm
                            })
                        }
                    }

                    Text("REPEAT SCHEDULE", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReminderFrequency.entries.forEach { f ->
                            NbTag(f.label, containerColor = if (freq == f.key) NbColors.Yellow else NbColors.SurfaceAlt, onClick = { freq = f.key })
                        }
                    }

                    if (freq == "custom") {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEachIndexed { idx, name ->
                                val active = selectedDays.contains(idx)
                                NbTag(name, containerColor = if (active) NbColors.Green else NbColors.SurfaceAlt, onClick = {
                                    if (active) selectedDays.remove(idx) else selectedDays.add(idx)
                                })
                            }
                        }
                    }

                    if (freq == "interval") {
                        Text("REPEAT EVERY N DAYS", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                        NbTextField(intervalStr, { intervalStr = it.filter(Char::isDigit) }, "2")
                    }

                    Text("CATEGORY", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Habit", "Health", "Work", "Study", "Personal").forEach { c ->
                            NbTag(c, containerColor = if (category == c) NbColors.Mint else NbColors.SurfaceAlt, onClick = { category = c })
                        }
                    }

                    Text("PASTEL COLOR", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("mint", "green", "yellow", "lavender", "blue", "peach").forEach { col ->
                            NbTag(col, containerColor = NbColors.pastel(col), onClick = { color = col })
                        }
                    }

                    Text("NOTES / CUE", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(notes, { notes = it }, "Trigger or reminder cue...")

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        NbButton("Cancel", onClick = onDismiss)
                        Spacer(modifier = Modifier.width(8.dp))
                        NbButton(
                            text = if (existing == null) "Create Reminder" else "Save Reminder",
                            onClick = {
                                if (title.isNotBlank()) {
                                    onSave(
                                        title,
                                        timesState.distinct().sorted(),
                                        freq,
                                        selectedDays.toList(),
                                        intervalStr.toIntOrNull() ?: 2,
                                        category,
                                        color,
                                        notes
                                    )
                                }
                            },
                            containerColor = NbColors.Mint
                        )
                    }
                }
            }
        }
    }

    editingTimeIndex?.let { idx ->
        val initial = timesState.getOrNull(idx) ?: "09:00"
        ClockPickerDialog(initial = initial, onDismiss = { editingTimeIndex = null }) { picked ->
            if (idx in timesState.indices) timesState[idx] = picked
            editingTimeIndex = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockPickerDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val parts = initial.split(":")
    val initH = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
    val initM = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val tpState = rememberTimePickerState(initialHour = initH, initialMinute = initM, is24Hour = false)

    Dialog(onDismissRequest = onDismiss) {
        NbCard(containerColor = NbColors.Surface, shadowOffset = 6.dp) {
            Text("SELECT REMINDER CLOCK TIME", fontWeight = FontWeight.Black, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = tpState)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                NbButton("Cancel", onClick = onDismiss, compact = true)
                Spacer(modifier = Modifier.width(8.dp))
                NbButton("Set Time", onClick = {
                    val hh = tpState.hour.toString().padStart(2, '0')
                    val mm = tpState.minute.toString().padStart(2, '0')
                    onConfirm("$hh:$mm")
                }, containerColor = NbColors.Green, compact = true)
            }
        }
    }
}

@Composable
fun SupabaseSyncDialog(
    current: SyncConfig,
    onDismiss: () -> Unit,
    onSaveAndConnect: (url: String, anonKey: String, workspaceId: String, enabled: Boolean) -> Unit,
    onPushAll: (url: String, anonKey: String, workspaceId: String) -> Unit
) {
    var enabled by remember { mutableStateOf(current.enabled) }
    var url by remember { mutableStateOf(current.supabaseUrl) }
    var anonKey by remember { mutableStateOf(current.supabaseAnonKey) }
    var workspace by remember { mutableStateOf(current.workspaceId) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            NbCard(containerColor = NbColors.Surface, shadowOffset = 6.dp) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SUPABASE REAL-TIME SYNC", fontWeight = FontWeight.Black, fontSize = 15.sp)
                        NbButton("✕", onClick = onDismiss, compact = true)
                    }
                    Text("Uses Supabase REST + WebSockets on `public.dayblock_items`.", fontSize = 12.sp, color = NbColors.InkMuted)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.clickable { enabled = !enabled }
                    ) {
                        NbCheckbox(checked = enabled, onCheckedChange = { enabled = it })
                        Text("Enable Supabase Cloud Sync", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }

                    Text("SUPABASE PROJECT URL", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(url, { url = it }, "https://xyzcompany.supabase.co")

                    Text("SUPABASE ANON PUBLIC KEY", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(anonKey, { anonKey = it }, "eyJhbGciOi...", singleLine = false, minLines = 2)

                    Text("WORKSPACE KEY", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(workspace, { workspace = it }, "default")

                    if (current.lastError.isNotBlank()) {
                        NbTag("Last Error: ${current.lastError}", containerColor = NbColors.Pink)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        NbButton("Push Local", onClick = { onPushAll(url, anonKey, workspace) }, containerColor = NbColors.Yellow, icon = NbIconType.UPLOAD, compact = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NbButton("Close", onClick = onDismiss, compact = true)
                            NbButton("Save & Sync", onClick = { onSaveAndConnect(url, anonKey, workspace, enabled) }, containerColor = NbColors.Green, compact = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit,
    onLoadDemo: () -> Unit,
    onResetBlank: () -> Unit
) {
    var name by remember { mutableStateOf(profile.name) }
    var initials by remember { mutableStateOf(profile.initials) }
    var sound by remember { mutableStateOf(profile.soundEnabled) }
    var notify by remember { mutableStateOf(profile.notificationsEnabled) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            NbCard(containerColor = NbColors.Surface, shadowOffset = 6.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("WORKSPACE PREFERENCES", fontWeight = FontWeight.Black, fontSize = 15.sp)
                        NbButton("✕", onClick = onDismiss, compact = true)
                    }

                    Text("YOUR NAME", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(name, { name = it }, "Ajith")

                    Text("AVATAR INITIALS", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    NbTextField(initials, { initials = it.take(3).uppercase() }, "AJ")

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NbCheckbox(sound, { sound = it })
                        Text("Enable alarm sound & vibration", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NbCheckbox(notify, { notify = it })
                        Text("Enable exact background alarm notifications", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NbButton("Load Demo", onClick = onLoadDemo, compact = true)
                            NbButton("Start Blank", onClick = onResetBlank, containerColor = NbColors.Pink, compact = true)
                        }
                        NbButton("Save", onClick = {
                            onSave(profile.copy(name = name.ifBlank { "Ajith" }, initials = initials.ifBlank { "AJ" }, soundEnabled = sound, notificationsEnabled = notify))
                        }, containerColor = NbColors.Green, compact = true)
                    }
                }
            }
        }
    }
}
