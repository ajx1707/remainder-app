package com.dayblock.app.model

enum class NavTab(val label: String) {
    DASHBOARD("Home"),
    TODOS("To-Dos"),
    REMINDERS("Remind"),
    CALENDAR("Calendar"),
    TOOLBOX("Suite")
}

enum class ToolboxTool(val title: String, val desc: String) {
    FOCUS("FOCUS TIMER", "Pomodoro & deep work blocks tied to your To-Dos."),
    BRAINDUMP("BRAIN DUMP", "Fast scratchpad with 1-click convert into To-Dos."),
    TEMPLATES("BLUEPRINTS", "Reusable day routines you can stamp onto any date."),
    REVIEW("DAY REVIEW", "Mood, energy, daily win, and tomorrow's #1 priority."),
    ANALYTICS("INSIGHTS & EXPORT", "Category completion stats + JSON backup tools.")
}

enum class PastelColor(val key: String) {
    YELLOW("yellow"),
    GREEN("green"),
    PINK("pink"),
    LAVENDER("lavender"),
    BLUE("blue"),
    MINT("mint"),
    PEACH("peach"),
    CREAM("cream");

    companion object {
        fun fromKey(k: String?): PastelColor = entries.firstOrNull { it.key == k } ?: CREAM
    }
}

enum class TodoPriority(val key: String) {
    URGENT("urgent"),
    HIGH("high"),
    MEDIUM("medium"),
    LOW("low");

    companion object {
        fun fromKey(k: String?): TodoPriority = entries.firstOrNull { it.key == k } ?: MEDIUM
    }
}

enum class ReminderFrequency(val key: String, val label: String) {
    DAILY("daily", "Every Day"),
    WEEKDAYS("weekdays", "Mon - Fri"),
    WEEKENDS("weekends", "Sat & Sun"),
    CUSTOM("custom", "Specific Days"),
    INTERVAL("interval", "Every N Days");

    companion object {
        fun fromKey(k: String?): ReminderFrequency = entries.firstOrNull { it.key == k } ?: DAILY
    }
}

data class Subtask(
    val id: String,
    val text: String,
    val done: Boolean = false
)

data class TodoItem(
    val id: String,
    val title: String,
    val date: String,
    val startTime: String = "",
    val endTime: String = "",
    val priority: String = "medium",
    val category: String = "Personal",
    val color: String = "yellow",
    val completed: Boolean = false,
    val notes: String = "",
    val subtasks: List<Subtask> = emptyList(),
    val updatedAt: String = ""
)

data class ReminderItem(
    val id: String,
    val title: String,
    val times: List<String> = listOf("09:00"),
    val frequency: String = "daily",
    val daysOfWeek: List<Int> = listOf(0, 1, 2, 3, 4, 5, 6),
    val intervalDays: Int = 2,
    val category: String = "Habit",
    val color: String = "mint",
    val active: Boolean = true,
    val notes: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class FocusSession(
    val id: String,
    val date: String,
    val minutes: Int,
    val todoId: String = "",
    val label: String = "Focus Session",
    val createdAt: String = ""
)

data class DailyNote(
    val brainDump: String = "",
    val mood: String = "good",
    val energy: Int = 3,
    val win: String = "",
    val tomorrowTop: String = "",
    val updatedAt: String = ""
)

data class TemplateTask(
    val title: String,
    val startTime: String = "",
    val endTime: String = "",
    val priority: String = "medium",
    val category: String = "Work"
)

data class RoutineTemplate(
    val id: String,
    val name: String,
    val color: String = "lavender",
    val tasks: List<TemplateTask> = emptyList()
)

data class UserProfile(
    val name: String = "Ajith",
    val initials: String = "AJ",
    val soundEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true
)

enum class SyncStatus(val label: String) {
    LOCAL("LOCAL"),
    SYNCING("SYNCING"),
    LIVE("SUPABASE LIVE"),
    ERROR("SYNC ERROR")
}

data class SyncConfig(
    val enabled: Boolean = false,
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = "",
    val workspaceId: String = "default",
    val status: SyncStatus = SyncStatus.LOCAL,
    val lastError: String = ""
)

data class AppState(
    val profile: UserProfile = UserProfile(),
    val sync: SyncConfig = SyncConfig(),
    val activeTab: NavTab = NavTab.DASHBOARD,
    val activeTool: ToolboxTool = ToolboxTool.FOCUS,
    val selectedDate: String = "",
    val calMonth: String = "",
    val searchQuery: String = "",
    val todoMatrixMode: Boolean = false,
    val todos: List<TodoItem> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val reminderLogs: Map<String, Map<String, Boolean>> = emptyMap(),
    val focusSessions: List<FocusSession> = emptyList(),
    val dailyNotes: Map<String, DailyNote> = emptyMap(),
    val templates: List<RoutineTemplate> = emptyList()
)
