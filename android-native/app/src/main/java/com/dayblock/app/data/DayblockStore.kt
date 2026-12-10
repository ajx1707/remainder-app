package com.dayblock.app.data

import android.content.Context
import com.dayblock.app.alarm.ReminderScheduler
import com.dayblock.app.config.SupabaseConfig
import com.dayblock.app.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

class DayblockStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("dayblock_native_v1", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    var syncEngine: SupabaseSyncEngine? = null

    private fun defaultTemplates(): List<RoutineTemplate> = listOf(
        RoutineTemplate(
            id = "tpl_deepwork",
            name = "Deep Work Sprint Day",
            color = "lavender",
            tasks = listOf(
                TemplateTask("Zero-distraction 90m focus block", "09:00", "10:30", "urgent", "Work"),
                TemplateTask("Inbox & messages triage batch", "11:30", "12:00", "medium", "Work"),
                TemplateTask("Afternoon execution & wrap-up", "14:30", "16:30", "high", "Work")
            )
        ),
        RoutineTemplate(
            id = "tpl_reset",
            name = "Weekend Life Reset",
            color = "mint",
            tasks = listOf(
                TemplateTask("Laundry & room reset (30m)", "10:00", "10:45", "medium", "Personal"),
                TemplateTask("Weekly grocery & meal prep", "11:30", "13:00", "high", "Errands"),
                TemplateTask("Plan upcoming week calendar", "19:00", "19:30", "high", "Personal")
            )
        )
    )

    private fun createBlankState(): AppState {
        val today = DateUtils.todayStr()
        val hasPreconfig = SupabaseConfig.SUPABASE_URL.isNotBlank() && SupabaseConfig.SUPABASE_ANON_KEY.isNotBlank()
        return AppState(
            profile = UserProfile(),
            sync = SyncConfig(
                enabled = hasPreconfig,
                supabaseUrl = SupabaseConfig.SUPABASE_URL.trim(),
                supabaseAnonKey = SupabaseConfig.SUPABASE_ANON_KEY.trim(),
                workspaceId = SupabaseConfig.DEFAULT_WORKSPACE_ID,
                status = if (hasPreconfig) SyncStatus.SYNCING else SyncStatus.LOCAL
            ),
            selectedDate = today,
            calMonth = today.take(7),
            templates = defaultTemplates()
        )
    }

    private fun loadInitialState(): AppState {
        val raw = prefs.getString("state_json", null)
        if (raw.isNullOrBlank()) return createBlankState()
        return runCatching { decodeStateJson(raw) }.getOrElse { createBlankState() }
    }

    private fun persist(next: AppState) {
        prefs.edit().putString("state_json", encodeStateJson(next)).apply()
    }

    private fun mutate(transform: (AppState) -> AppState) {
        _state.update { current ->
            val next = transform(current)
            persist(next)
            next
        }
    }

    // ---- UI Navigation & Preferences ----
    fun setTab(tab: NavTab) = mutate { it.copy(activeTab = tab) }
    fun setTool(tool: ToolboxTool) = mutate { it.copy(activeTool = tool) }
    fun setSelectedDate(dateStr: String) = mutate { it.copy(selectedDate = dateStr, calMonth = dateStr.take(7)) }
    fun setCalMonth(ym: String) = mutate { it.copy(calMonth = ym) }
    fun setSearch(q: String) = mutate { it.copy(searchQuery = q) }
    fun setMatrixMode(matrix: Boolean) = mutate { it.copy(todoMatrixMode = matrix) }

    fun updateProfile(profile: UserProfile) = mutate { it.copy(profile = profile) }

    fun updateSyncConfig(url: String, anonKey: String, workspaceId: String, enabled: Boolean) {
        mutate {
            it.copy(
                sync = it.sync.copy(
                    enabled = enabled,
                    supabaseUrl = url.trim(),
                    supabaseAnonKey = anonKey.trim(),
                    workspaceId = workspaceId.trim().ifBlank { "default" },
                    status = if (enabled) SyncStatus.SYNCING else SyncStatus.LOCAL,
                    lastError = ""
                )
            )
        }
        syncEngine?.reconnect()
    }

    fun setSyncStatus(status: SyncStatus, error: String = "") {
        mutate { it.copy(sync = it.sync.copy(status = status, lastError = error)) }
    }

    // ---- TO-DO CRUD ----
    fun addTodo(
        title: String,
        date: String = _state.value.selectedDate,
        startTime: String = "",
        endTime: String = "",
        priority: String = "medium",
        category: String = "Personal",
        color: String = DateUtils.categoryColor(category),
        notes: String = "",
        subtasks: List<Subtask> = emptyList()
    ): TodoItem {
        val item = TodoItem(
            id = DateUtils.uid("todo"),
            title = title.trim(),
            date = date,
            startTime = startTime,
            endTime = endTime,
            priority = priority,
            category = category,
            color = color,
            completed = false,
            notes = notes,
            subtasks = subtasks,
            updatedAt = DateUtils.nowIso()
        )
        mutate { it.copy(todos = listOf(item) + it.todos) }
        syncEngine?.pushEntity("todos", item.id, todoToJson(item))
        return item
    }

    fun updateTodo(updated: TodoItem) {
        val stamped = updated.copy(updatedAt = DateUtils.nowIso())
        mutate { s -> s.copy(todos = s.todos.map { if (it.id == stamped.id) stamped else it }) }
        syncEngine?.pushEntity("todos", stamped.id, todoToJson(stamped))
    }

    fun toggleTodo(id: String) {
        val found = _state.value.todos.firstOrNull { it.id == id } ?: return
        updateTodo(found.copy(completed = !found.completed))
    }

    fun toggleSubtask(todoId: String, subId: String) {
        val found = _state.value.todos.firstOrNull { it.id == todoId } ?: return
        val nextSubs = found.subtasks.map { if (it.id == subId) it.copy(done = !it.done) else it }
        updateTodo(found.copy(subtasks = nextSubs))
    }

    fun deleteTodo(id: String) {
        mutate { s -> s.copy(todos = s.todos.filterNot { it.id == id }) }
        syncEngine?.deleteEntity("todos", id)
    }

    fun rolloverUnfinishedToToday(): Int {
        val today = DateUtils.todayStr()
        var count = 0
        val changed = mutableListOf<TodoItem>()
        mutate { s ->
            val nextTodos = s.todos.map { t ->
                if (!t.completed && t.date < today) {
                    count++
                    val u = t.copy(date = today, updatedAt = DateUtils.nowIso())
                    changed.add(u)
                    u
                } else t
            }
            s.copy(todos = nextTodos)
        }
        changed.forEach { syncEngine?.pushEntity("todos", it.id, todoToJson(it)) }
        return count
    }

    // ---- REMINDERS CRUD & LOGS ----
    fun addReminder(
        title: String,
        times: List<String>,
        frequency: String,
        daysOfWeek: List<Int>,
        intervalDays: Int,
        category: String,
        color: String,
        notes: String
    ): ReminderItem {
        val item = ReminderItem(
            id = DateUtils.uid("rem"),
            title = title.trim(),
            times = times.ifEmpty { listOf("09:00") },
            frequency = frequency,
            daysOfWeek = daysOfWeek,
            intervalDays = intervalDays.coerceAtLeast(1),
            category = category,
            color = color,
            active = true,
            notes = notes,
            createdAt = DateUtils.todayStr(),
            updatedAt = DateUtils.nowIso()
        )
        mutate { s -> s.copy(reminders = s.reminders + item) }
        syncEngine?.pushEntity("reminders", item.id, reminderToJson(item))
        ReminderScheduler.scheduleAll(context, _state.value.reminders)
        return item
    }

    fun updateReminder(updated: ReminderItem) {
        val stamped = updated.copy(updatedAt = DateUtils.nowIso())
        mutate { s -> s.copy(reminders = s.reminders.map { if (it.id == stamped.id) stamped else it }) }
        syncEngine?.pushEntity("reminders", stamped.id, reminderToJson(stamped))
        ReminderScheduler.scheduleAll(context, _state.value.reminders)
    }

    fun deleteReminder(id: String) {
        mutate { s -> s.copy(reminders = s.reminders.filterNot { it.id == id }) }
        syncEngine?.deleteEntity("reminders", id)
        ReminderScheduler.scheduleAll(context, _state.value.reminders)
    }

    fun toggleReminderLog(reminderId: String, dateStr: String = DateUtils.todayStr(), forceValue: Boolean? = null) {
        var finalState = false
        mutate { s ->
            val currentMap = s.reminderLogs[dateStr]?.toMutableMap() ?: mutableMapOf()
            finalState = forceValue ?: !(currentMap[reminderId] ?: false)
            if (finalState) currentMap[reminderId] = true else currentMap.remove(reminderId)
            val nextLogs = s.reminderLogs.toMutableMap()
            if (currentMap.isEmpty()) nextLogs.remove(dateStr) else nextLogs[dateStr] = currentMap
            s.copy(reminderLogs = nextLogs)
        }
        val logId = "${dateStr}__${reminderId}"
        val payload = JSONObject().apply {
            put("id", logId)
            put("date", dateStr)
            put("reminderId", reminderId)
            put("completed", finalState)
            put("updatedAt", DateUtils.nowIso())
        }
        syncEngine?.pushEntity("reminder_logs", logId, payload)
    }

    // ---- FOCUS, DAILY NOTES, TEMPLATES ----
    fun logFocusSession(minutes: Int, todoId: String, label: String) {
        val session = FocusSession(
            id = DateUtils.uid("foc"),
            date = DateUtils.todayStr(),
            minutes = minutes,
            todoId = todoId,
            label = label,
            createdAt = DateUtils.nowIso()
        )
        mutate { s -> s.copy(focusSessions = listOf(session) + s.focusSessions) }
        syncEngine?.pushEntity("focus_sessions", session.id, focusToJson(session))
    }

    fun saveDailyNote(dateStr: String, patch: (DailyNote) -> DailyNote) {
        lateinit var updated: DailyNote
        mutate { s ->
            val cur = s.dailyNotes[dateStr] ?: DailyNote()
            updated = patch(cur).copy(updatedAt = DateUtils.nowIso())
            val nextMap = s.dailyNotes.toMutableMap()
            nextMap[dateStr] = updated
            s.copy(dailyNotes = nextMap)
        }
        syncEngine?.pushEntity("daily_notes", dateStr, noteToJson(dateStr, updated))
    }

    fun addTemplate(name: String, firstTask: String) {
        val tpl = RoutineTemplate(
            id = DateUtils.uid("tpl"),
            name = name.trim(),
            color = "yellow",
            tasks = listOf(TemplateTask(firstTask.trim().ifBlank { "Focus Block" }, "09:00", "10:00", "high", "Work"))
        )
        mutate { it.copy(templates = it.templates + tpl) }
    }

    fun deleteTemplate(id: String) {
        mutate { s -> s.copy(templates = s.templates.filterNot { it.id == id }) }
    }

    fun applyTemplateToDate(templateId: String, dateStr: String): Int {
        val tpl = _state.value.templates.firstOrNull { it.id == templateId } ?: return 0
        tpl.tasks.forEach { task ->
            addTodo(
                title = task.title,
                date = dateStr,
                startTime = task.startTime,
                endTime = task.endTime,
                priority = task.priority,
                category = task.category,
                color = tpl.color
            )
        }
        return tpl.tasks.size
    }

    fun resetBlank() {
        mutate { s ->
            s.copy(
                todos = emptyList(),
                reminders = emptyList(),
                reminderLogs = emptyMap(),
                focusSessions = emptyList(),
                dailyNotes = emptyMap()
            )
        }
        ReminderScheduler.scheduleAll(context, emptyList())
    }

    fun loadDemoData() {
        val today = DateUtils.todayStr()
        val yesterday = DateUtils.addDays(today, -1)
        val tomorrow = DateUtils.addDays(today, 1)
        val r1 = ReminderItem("rem_hydrate", "Drink 500ml water + electrolytes", listOf("08:30", "14:00"), "daily", category = "Health", color = "mint", createdAt = DateUtils.addDays(today, -10))
        val r2 = ReminderItem("rem_walk", "30-min movement / walk", listOf("17:30"), "daily", category = "Habit", color = "green", createdAt = DateUtils.addDays(today, -10))
        val t1 = TodoItem("todo_1", "Finalize sprint roadmap", today, "09:00", "10:30", "high", "Work", "yellow", true)
        val t2 = TodoItem("todo_2", "Deep work: API sync check", today, "11:00", "13:00", "urgent", "Work", "lavender", false)
        val t3 = TodoItem("todo_3", "Plan weekend hike", tomorrow, "10:00", "11:00", "low", "Personal", "mint", false)
        val t4 = TodoItem("todo_4", "Archive old invoices", yesterday, "16:00", "16:30", "medium", "Personal", "blue", false)
        mutate { s ->
            s.copy(
                todos = listOf(t1, t2, t3, t4),
                reminders = listOf(r1, r2),
                reminderLogs = mapOf(
                    yesterday to mapOf("rem_hydrate" to true, "rem_walk" to true),
                    today to mapOf("rem_hydrate" to true)
                ),
                focusSessions = listOf(FocusSession("foc_1", today, 50, "todo_1", "Sprint Roadmap", DateUtils.nowIso()))
            )
        }
        ReminderScheduler.scheduleAll(context, _state.value.reminders)
    }

    fun applyRemoteRows(rows: List<RemoteRow>) {
        if (rows.isEmpty()) return
        mutate { s ->
            val todosMap = s.todos.associateBy { it.id }.toMutableMap()
            val remMap = s.reminders.associateBy { it.id }.toMutableMap()
            val logs = s.reminderLogs.mapValues { it.value.toMutableMap() }.toMutableMap()
            val focusMap = s.focusSessions.associateBy { it.id }.toMutableMap()
            val notes = s.dailyNotes.toMutableMap()

            rows.forEach { row ->
                val p = row.payload
                when (row.entityType) {
                    "todos" -> if (row.deleted) todosMap.remove(row.id) else if (p != null) todosMap[row.id] = jsonToTodo(p)
                    "reminders" -> if (row.deleted) remMap.remove(row.id) else if (p != null) remMap[row.id] = jsonToReminder(p)
                    "reminder_logs" -> if (p != null) {
                        val d = p.optString("date")
                        val rid = p.optString("reminderId")
                        val comp = p.optBoolean("completed", false)
                        if (d.isNotBlank() && rid.isNotBlank()) {
                            val day = logs[d] ?: mutableMapOf()
                            if (row.deleted || !comp) day.remove(rid) else day[rid] = true
                            if (day.isEmpty()) logs.remove(d) else logs[d] = day
                        }
                    }
                    "focus_sessions" -> if (row.deleted) focusMap.remove(row.id) else if (p != null) focusMap[row.id] = jsonToFocus(p)
                    "daily_notes" -> if (row.deleted) notes.remove(row.id) else if (p != null) notes[row.id] = jsonToNote(p)
                }
            }

            s.copy(
                todos = todosMap.values.sortedByDescending { it.updatedAt },
                reminders = remMap.values.toList(),
                reminderLogs = logs,
                focusSessions = focusMap.values.sortedByDescending { it.createdAt },
                dailyNotes = notes
            )
        }
        ReminderScheduler.scheduleAll(context, _state.value.reminders)
    }

    fun exportJson(): String = encodeStateJson(_state.value)

    fun importJson(jsonText: String) {
        val decoded = decodeStateJson(jsonText)
        mutate { decoded }
        ReminderScheduler.scheduleAll(context, _state.value.reminders)
    }

    // ---- JSON Serialization ----
    fun todoToJson(t: TodoItem): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("date", t.date)
        put("startTime", t.startTime)
        put("endTime", t.endTime)
        put("priority", t.priority)
        put("category", t.category)
        put("color", t.color)
        put("completed", t.completed)
        put("notes", t.notes)
        put("updatedAt", t.updatedAt)
        put("subtasks", JSONArray().apply {
            t.subtasks.forEach { st ->
                put(JSONObject().apply {
                    put("id", st.id)
                    put("text", st.text)
                    put("done", st.done)
                })
            }
        })
    }

    private fun jsonToTodo(o: JSONObject): TodoItem {
        val subs = mutableListOf<Subtask>()
        val arr = o.optJSONArray("subtasks")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                subs.add(Subtask(s.optString("id"), s.optString("text"), s.optBoolean("done", false)))
            }
        }
        return TodoItem(
            id = o.optString("id"),
            title = o.optString("title"),
            date = o.optString("date"),
            startTime = o.optString("startTime"),
            endTime = o.optString("endTime"),
            priority = o.optString("priority", "medium"),
            category = o.optString("category", "Personal"),
            color = o.optString("color", "yellow"),
            completed = o.optBoolean("completed", false),
            notes = o.optString("notes"),
            subtasks = subs,
            updatedAt = o.optString("updatedAt")
        )
    }

    fun reminderToJson(r: ReminderItem): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("title", r.title)
        put("times", JSONArray(r.times))
        put("frequency", r.frequency)
        put("daysOfWeek", JSONArray(r.daysOfWeek))
        put("intervalDays", r.intervalDays)
        put("category", r.category)
        put("color", r.color)
        put("active", r.active)
        put("notes", r.notes)
        put("createdAt", r.createdAt)
        put("updatedAt", r.updatedAt)
    }

    private fun jsonToReminder(o: JSONObject): ReminderItem {
        val times = mutableListOf<String>()
        val tArr = o.optJSONArray("times")
        if (tArr != null) for (i in 0 until tArr.length()) times.add(tArr.optString(i))
        val dows = mutableListOf<Int>()
        val dArr = o.optJSONArray("daysOfWeek")
        if (dArr != null) for (i in 0 until dArr.length()) dows.add(dArr.optInt(i))
        return ReminderItem(
            id = o.optString("id"),
            title = o.optString("title"),
            times = times.ifEmpty { listOf("09:00") },
            frequency = o.optString("frequency", "daily"),
            daysOfWeek = dows.ifEmpty { listOf(0, 1, 2, 3, 4, 5, 6) },
            intervalDays = o.optInt("intervalDays", 2),
            category = o.optString("category", "Habit"),
            color = o.optString("color", "mint"),
            active = o.optBoolean("active", true),
            notes = o.optString("notes"),
            createdAt = o.optString("createdAt"),
            updatedAt = o.optString("updatedAt")
        )
    }

    fun focusToJson(f: FocusSession): JSONObject = JSONObject().apply {
        put("id", f.id)
        put("date", f.date)
        put("minutes", f.minutes)
        put("todoId", f.todoId)
        put("label", f.label)
        put("createdAt", f.createdAt)
    }

    private fun jsonToFocus(o: JSONObject): FocusSession = FocusSession(
        id = o.optString("id"),
        date = o.optString("date"),
        minutes = o.optInt("minutes", 25),
        todoId = o.optString("todoId"),
        label = o.optString("label", "Focus Session"),
        createdAt = o.optString("createdAt")
    )

    fun noteToJson(date: String, n: DailyNote): JSONObject = JSONObject().apply {
        put("id", date)
        put("date", date)
        put("brainDump", n.brainDump)
        put("mood", n.mood)
        put("energy", n.energy)
        put("win", n.win)
        put("tomorrowTop", n.tomorrowTop)
        put("updatedAt", n.updatedAt)
    }

    private fun jsonToNote(o: JSONObject): DailyNote = DailyNote(
        brainDump = o.optString("brainDump"),
        mood = o.optString("mood", "good"),
        energy = o.optInt("energy", 3),
        win = o.optString("win"),
        tomorrowTop = o.optString("tomorrowTop"),
        updatedAt = o.optString("updatedAt")
    )

    private fun encodeStateJson(s: AppState): String {
        val root = JSONObject()
        root.put("profile", JSONObject().apply {
            put("name", s.profile.name)
            put("initials", s.profile.initials)
            put("soundEnabled", s.profile.soundEnabled)
            put("notificationsEnabled", s.profile.notificationsEnabled)
        })
        root.put("sync", JSONObject().apply {
            put("enabled", s.sync.enabled)
            put("supabaseUrl", s.sync.supabaseUrl)
            put("supabaseAnonKey", s.sync.supabaseAnonKey)
            put("workspaceId", s.sync.workspaceId)
        })
        root.put("todos", JSONArray().apply { s.todos.forEach { put(todoToJson(it)) } })
        root.put("reminders", JSONArray().apply { s.reminders.forEach { put(reminderToJson(it)) } })
        root.put("reminderLogs", JSONObject().apply {
            s.reminderLogs.forEach { (d, map) ->
                put(d, JSONObject().apply { map.forEach { (rid, v) -> put(rid, v) } })
            }
        })
        root.put("focusSessions", JSONArray().apply { s.focusSessions.forEach { put(focusToJson(it)) } })
        root.put("dailyNotes", JSONObject().apply {
            s.dailyNotes.forEach { (d, note) -> put(d, noteToJson(d, note)) }
        })
        root.put("templates", JSONArray().apply {
            s.templates.forEach { tpl ->
                put(JSONObject().apply {
                    put("id", tpl.id)
                    put("name", tpl.name)
                    put("color", tpl.color)
                    put("tasks", JSONArray().apply {
                        tpl.tasks.forEach { tk ->
                            put(JSONObject().apply {
                                put("title", tk.title)
                                put("startTime", tk.startTime)
                                put("endTime", tk.endTime)
                                put("priority", tk.priority)
                                put("category", tk.category)
                            })
                        }
                    })
                })
            }
        })
        return root.toString(2)
    }

    private fun decodeStateJson(raw: String): AppState {
        val root = JSONObject(raw)
        val blank = createBlankState()
        val pObj = root.optJSONObject("profile")
        val profile = if (pObj != null) {
            UserProfile(
                name = pObj.optString("name", "Ajith"),
                initials = pObj.optString("initials", "AJ"),
                soundEnabled = pObj.optBoolean("soundEnabled", true),
                notificationsEnabled = pObj.optBoolean("notificationsEnabled", true)
            )
        } else blank.profile

        val sObj = root.optJSONObject("sync")
        val sync = if (sObj != null) {
            val url = sObj.optString("supabaseUrl", blank.sync.supabaseUrl)
            val key = sObj.optString("supabaseAnonKey", blank.sync.supabaseAnonKey)
            val en = sObj.optBoolean("enabled", blank.sync.enabled)
            SyncConfig(
                enabled = en,
                supabaseUrl = url,
                supabaseAnonKey = key,
                workspaceId = sObj.optString("workspaceId", "default"),
                status = if (en && url.isNotBlank()) SyncStatus.SYNCING else SyncStatus.LOCAL
            )
        } else blank.sync

        val todos = mutableListOf<TodoItem>()
        root.optJSONArray("todos")?.let { arr ->
            for (i in 0 until arr.length()) todos.add(jsonToTodo(arr.getJSONObject(i)))
        }
        val reminders = mutableListOf<ReminderItem>()
        root.optJSONArray("reminders")?.let { arr ->
            for (i in 0 until arr.length()) reminders.add(jsonToReminder(arr.getJSONObject(i)))
        }
        val logs = mutableMapOf<String, Map<String, Boolean>>()
        root.optJSONObject("reminderLogs")?.let { obj ->
            obj.keys().forEach { date ->
                val dayObj = obj.optJSONObject(date) ?: return@forEach
                val dayMap = mutableMapOf<String, Boolean>()
                dayObj.keys().forEach { rid -> if (dayObj.optBoolean(rid)) dayMap[rid] = true }
                if (dayMap.isNotEmpty()) logs[date] = dayMap
            }
        }
        val focus = mutableListOf<FocusSession>()
        root.optJSONArray("focusSessions")?.let { arr ->
            for (i in 0 until arr.length()) focus.add(jsonToFocus(arr.getJSONObject(i)))
        }
        val notes = mutableMapOf<String, DailyNote>()
        root.optJSONObject("dailyNotes")?.let { obj ->
            obj.keys().forEach { date ->
                obj.optJSONObject(date)?.let { notes[date] = jsonToNote(it) }
            }
        }
        val templates = mutableListOf<RoutineTemplate>()
        root.optJSONArray("templates")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val tks = mutableListOf<TemplateTask>()
                o.optJSONArray("tasks")?.let { ta ->
                    for (j in 0 until ta.length()) {
                        val tk = ta.getJSONObject(j)
                        tks.add(TemplateTask(tk.optString("title"), tk.optString("startTime"), tk.optString("endTime"), tk.optString("priority", "medium"), tk.optString("category", "Work")))
                    }
                }
                templates.add(RoutineTemplate(o.optString("id"), o.optString("name"), o.optString("color", "lavender"), tks))
            }
        }

        return blank.copy(
            profile = profile,
            sync = sync,
            todos = todos,
            reminders = reminders,
            reminderLogs = logs,
            focusSessions = focus,
            dailyNotes = notes,
            templates = templates.ifEmpty { defaultTemplates() }
        )
    }
}

data class RemoteRow(
    val workspaceId: String,
    val entityType: String,
    val id: String,
    val payload: JSONObject?,
    val deleted: Boolean,
    val updatedAt: String
)
