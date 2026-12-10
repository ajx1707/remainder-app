package com.dayblock.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.dayblock.app.alarm.ReminderAlarmReceiver
import com.dayblock.app.alarm.ReminderScheduler
import com.dayblock.app.data.DateUtils
import com.dayblock.app.data.DayblockStore
import com.dayblock.app.data.SupabaseSyncEngine
import com.dayblock.app.model.*
import com.dayblock.app.ui.components.*
import com.dayblock.app.ui.screens.*
import com.dayblock.app.ui.theme.DayblockTheme
import com.dayblock.app.ui.theme.NbColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var store: DayblockStore
    private lateinit var syncEngine: SupabaseSyncEngine
    private var exactAlarmState by mutableStateOf(true)
    private var notifAllowedState by mutableStateOf(true)

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        notifAllowedState = ReminderScheduler.areNotificationsAllowed(applicationContext)
    }

    override fun onResume() {
        super.onResume()
        exactAlarmState = ReminderScheduler.canScheduleExact(applicationContext)
        notifAllowedState = ReminderScheduler.areNotificationsAllowed(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestMaxDisplayRefreshRate()

        store = DayblockStore(applicationContext)
        syncEngine = SupabaseSyncEngine(store)
        store.syncEngine = syncEngine
        syncEngine.connect()
        ReminderScheduler.scheduleAll(applicationContext, store.state.value.reminders)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            DayblockTheme {
                DayblockAppRoot(
                    store = store,
                    syncEngine = syncEngine,
                    exactAlarmAllowed = exactAlarmState,
                    notificationsAllowed = notifAllowedState,
                    onRequestExactAlarm = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ReminderScheduler.canScheduleExact(applicationContext)) {
                            startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:$packageName")
                                )
                            )
                        } else {
                            startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                                }
                            )
                        }
                    },
                    onShareJson = { json ->
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "dayblock-backup-${DateUtils.todayStr()}.json")
                            putExtra(Intent.EXTRA_TEXT, json)
                        }
                        startActivity(Intent.createChooser(sendIntent, "Export DAYBLOCK Backup"))
                    },
                    onTestAlarm = {
                        ReminderAlarmReceiver.showNotification(
                            context = applicationContext,
                            remId = "test_rem",
                            title = "Test Daily Reminder — Stay Consistent!",
                            notes = "Notifications are active!",
                            timeLabel = DateUtils.nowHHMM()
                        )
                    },
                    onTest10sAlarm = {
                        ReminderScheduler.scheduleDelayedTestAlarm(applicationContext, 10)
                    },
                    onFireForegroundReminder = { rem, hhmm ->
                        ReminderAlarmReceiver.showNotification(
                            context = applicationContext,
                            remId = rem.id,
                            title = rem.title,
                            notes = rem.notes,
                            timeLabel = hhmm
                        )
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        syncEngine.disconnect()
        super.onDestroy()
    }

    /**
     * Explicitly request the highest supported refresh rate mode (90Hz / 120Hz / 144Hz).
     */
    private fun requestMaxDisplayRefreshRate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                this.display
            } else {
                windowManager.defaultDisplay
            }
            val currentMode = currentDisplay?.mode
            val candidates = currentDisplay?.supportedModes
                ?.filter {
                    currentMode == null ||
                        (it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight)
                }
                .orEmpty()
                .ifEmpty { currentDisplay?.supportedModes?.toList().orEmpty() }
            val bestMode = candidates.maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = bestMode.modeId
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    attrs.preferredRefreshRate = bestMode.refreshRate
                }
                window.attributes = attrs
            }
        }
    }
}

@Composable
fun DayblockAppRoot(
    store: DayblockStore,
    syncEngine: SupabaseSyncEngine,
    exactAlarmAllowed: Boolean,
    notificationsAllowed: Boolean,
    onRequestExactAlarm: () -> Unit,
    onShareJson: (String) -> Unit,
    onTestAlarm: () -> Unit,
    onTest10sAlarm: () -> Unit,
    onFireForegroundReminder: (ReminderItem, String) -> Unit
) {
    val state by store.state.collectAsState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showTodoModal by remember { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
    var modalDefaultDate by remember { mutableStateOf(state.selectedDate) }

    var showRemModal by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderItem?>(null) }

    var showSyncModal by remember { mutableStateOf(false) }
    var showSettingsModal by remember { mutableStateOf(false) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    // Foreground 10s reminder check while app is open
    val firedForegroundKeys = remember { mutableSetOf<String>() }
    LaunchedEffect(Unit) {
        while (true) {
            val s = store.state.value
            val today = DateUtils.todayStr()
            val hhmm = DateUtils.nowHHMM()
            val todayLogs = s.reminderLogs[today].orEmpty()
            s.reminders.forEach { rem ->
                if (DateUtils.isReminderDueOnDate(rem, today) && todayLogs[rem.id] != true) {
                    rem.times.forEach { t ->
                        if (t == hhmm) {
                            val key = "${today}_${rem.id}_$t"
                            if (firedForegroundKeys.add(key)) {
                                onFireForegroundReminder(rem, t)
                                toastMsg = "Reminder: ${rem.title}"
                            }
                        }
                    }
                }
            }
            delay(10_000L)
        }
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(2600)
            toastMsg = null
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            AgendaDrawerContent(
                state = state,
                onJumpToday = { store.setSelectedDate(DateUtils.todayStr()) },
                onSyncNow = {
                    if (state.sync.enabled) {
                        syncEngine.pullAll()
                        toastMsg = "Synced with cloud!"
                    }
                },
                onTestNotify = {
                    onTestAlarm()
                    toastMsg = "Test alarm notification sent!"
                },
                onClose = { scope.launch { drawerState.close() } },
                onPickDate = { store.setSelectedDate(it) },
                onChangeMonth = { store.setCalMonth(it) },
                onAddTimedTodo = {
                    editingTodo = null
                    modalDefaultDate = state.selectedDate
                    showTodoModal = true
                },
                onToggleTodo = { store.toggleTodo(it) },
                onToggleReminder = { store.toggleReminderLog(it, state.selectedDate) }
            )
        }
    ) {
        Scaffold(
            containerColor = NbColors.Canvas,
            topBar = {
                Box(modifier = Modifier.statusBarsPadding()) {
                    DayblockTopBar(
                        state = state,
                        onSearchChange = { store.setSearch(it) },
                        onOpenTodoModal = {
                            editingTodo = null
                            modalDefaultDate = state.selectedDate
                            showTodoModal = true
                        },
                        onOpenReminderModal = {
                            editingReminder = null
                            showRemModal = true
                        },
                        onOpenSettingsModal = { showSettingsModal = true },
                        onOpenAgendaDrawer = { scope.launch { drawerState.open() } }
                    )
                }
            },
            bottomBar = {
                DayblockBottomNav(
                    state = state,
                    onSelectTab = { store.setTab(it) }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (state.activeTab) {
                    NavTab.DASHBOARD -> DashboardScreen(
                        state = state,
                        onNavigate = { store.setTab(it) },
                        onRolloverToToday = {
                            val n = store.rolloverUnfinishedToToday()
                            toastMsg = "Moved $n task(s) to Today!"
                        },
                        onQuickAddTodo = { title, time ->
                            store.addTodo(title = title, date = state.selectedDate, startTime = time)
                            toastMsg = "To-Do added!"
                        },
                        onQuickAddReminder = { title, time ->
                            store.addReminder(
                                title = title,
                                times = listOf(time.ifBlank { "09:00" }),
                                frequency = "daily",
                                daysOfWeek = listOf(0, 1, 2, 3, 4, 5, 6),
                                intervalDays = 1,
                                category = "Habit",
                                color = "mint",
                                notes = ""
                            )
                            toastMsg = "Everyday Reminder created!"
                        },
                        onToggleTodo = { store.toggleTodo(it) },
                        onEditTodo = { editingTodo = it; showTodoModal = true },
                        onToggleReminder = { store.toggleReminderLog(it, state.selectedDate) },
                        onEditReminder = { editingReminder = it; showRemModal = true }
                    )

                    NavTab.TODOS -> TodosScreen(
                        state = state,
                        onSetDate = { store.setSelectedDate(it) },
                        onSetMatrixMode = { store.setMatrixMode(it) },
                        onOpenNewTodo = {
                            editingTodo = null
                            modalDefaultDate = state.selectedDate
                            showTodoModal = true
                        },
                        onEditTodo = { editingTodo = it; showTodoModal = true },
                        onToggleTodo = { store.toggleTodo(it) },
                        onToggleSubtask = { todoId, subId -> store.toggleSubtask(todoId, subId) },
                        onDeleteTodo = { store.deleteTodo(it) },
                        onRolloverAll = {
                            val n = store.rolloverUnfinishedToToday()
                            store.setSelectedDate(DateUtils.todayStr())
                            toastMsg = "Moved $n task(s) to Today!"
                        }
                    )

                    NavTab.REMINDERS -> RemindersScreen(
                        state = state,
                        exactAlarmAllowed = exactAlarmAllowed,
                        notificationsAllowed = notificationsAllowed,
                        onRequestExactAlarm = onRequestExactAlarm,
                        onOpenNewReminder = { editingReminder = null; showRemModal = true },
                        onEditReminder = { editingReminder = it; showRemModal = true },
                        onDeleteReminder = { store.deleteReminder(it) },
                        onToggleActive = { r -> store.updateReminder(r.copy(active = !r.active)) },
                        onToggleLog = { rid, d -> store.toggleReminderLog(rid, d) },
                        onTestNotification = {
                            onTestAlarm()
                            toastMsg = "Test alarm notification sent!"
                        },
                        onTest10sAlarm = {
                            onTest10sAlarm()
                            toastMsg = "10s background alarm scheduled! Minimize app to test."
                        }
                    )

                    NavTab.CALENDAR -> CalendarScreen(
                        state = state,
                        onSelectDate = { store.setSelectedDate(it) },
                        onChangeMonth = { store.setCalMonth(it) },
                        onPlanTodoForDate = { d ->
                            editingTodo = null
                            modalDefaultDate = d
                            showTodoModal = true
                        },
                        onEditTodo = { editingTodo = it; showTodoModal = true },
                        onToggleTodo = { store.toggleTodo(it) },
                        onToggleReminderLog = { rid, d -> store.toggleReminderLog(rid, d) },
                        onOpenBlueprints = {
                            store.setTool(ToolboxTool.TEMPLATES)
                            store.setTab(NavTab.TOOLBOX)
                        }
                    )

                    NavTab.TOOLBOX -> ToolboxScreen(
                        state = state,
                        onSelectTool = { store.setTool(it) },
                        onLogFocus = { mins, tid, lbl -> store.logFocusSession(mins, tid, lbl) },
                        onSaveDailyNote = { d, patch -> store.saveDailyNote(d, patch) },
                        onConvertBrainDumpLine = { line, d -> store.addTodo(title = line, date = d) },
                        onApplyTemplate = { tid, d ->
                            val cnt = store.applyTemplateToDate(tid, d)
                            toastMsg = "Added $cnt routine tasks!"
                        },
                        onCreateTemplate = { n, first -> store.addTemplate(n, first) },
                        onDeleteTemplate = { store.deleteTemplate(it) },
                        onExportJson = { onShareJson(store.exportJson()) },
                        onShowToast = { toastMsg = it }
                    )
                }

                // Floating Neo-Brutalist Toast Banner
                AnimatedVisibility(
                    visible = toastMsg != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NbColors.Yellow)
                            .border(2.dp, NbColors.Ink, RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = toastMsg.orEmpty(),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = NbColors.Ink
                        )
                    }
                }
            }
        }
    }

    if (showTodoModal) {
        TodoEditorDialog(
            existing = editingTodo,
            defaultDate = modalDefaultDate,
            onDismiss = { showTodoModal = false },
            onSave = { title, date, start, end, prio, cat, col, notes, subs ->
                val cur = editingTodo
                if (cur == null) {
                    store.addTodo(title, date, start, end, prio, cat, col, notes, subs)
                } else {
                    store.updateTodo(
                        cur.copy(
                            title = title,
                            date = date,
                            startTime = start,
                            endTime = end,
                            priority = prio,
                            category = cat,
                            color = col,
                            notes = notes,
                            subtasks = subs
                        )
                    )
                }
                showTodoModal = false
            }
        )
    }

    if (showRemModal) {
        ReminderEditorDialog(
            existing = editingReminder,
            onDismiss = { showRemModal = false },
            onSave = { title, times, freq, dows, interval, cat, col, notes ->
                val cur = editingReminder
                if (cur == null) {
                    store.addReminder(title, times, freq, dows, interval, cat, col, notes)
                } else {
                    store.updateReminder(
                        cur.copy(
                            title = title,
                            times = times,
                            frequency = freq,
                            daysOfWeek = dows,
                            intervalDays = interval,
                            category = cat,
                            color = col,
                            notes = notes
                        )
                    )
                }
                showRemModal = false
            }
        )
    }

    if (showSyncModal) {
        SupabaseSyncDialog(
            current = state.sync,
            onDismiss = { showSyncModal = false },
            onSaveAndConnect = { url, key, ws, en ->
                store.updateSyncConfig(url, key, ws, en)
                showSyncModal = false
                toastMsg = if (en) "Connecting to Supabase..." else "Switched to Local storage"
            },
            onPushAll = { url, key, ws ->
                store.updateSyncConfig(url, key, ws, true)
                syncEngine.pushAllLocal()
                toastMsg = "Uploading local workspace to Supabase..."
            }
        )
    }

    if (showSettingsModal) {
        SettingsDialog(
            profile = state.profile,
            onDismiss = { showSettingsModal = false },
            onSave = {
                store.updateProfile(it)
                showSettingsModal = false
            },
            onLoadDemo = {
                store.loadDemoData()
                showSettingsModal = false
                toastMsg = "Demo data loaded!"
            },
            onResetBlank = {
                store.resetBlank()
                showSettingsModal = false
                toastMsg = "Workspace cleared!"
            }
        )
    }
}
