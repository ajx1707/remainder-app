/* ==========================================================================
   REACTIVE LOCAL-FIRST STORE (Instant UI updates + Cloud Sync hooks)
   ========================================================================== */
window.App = window.App || {};

window.App.Store = (() => {
  const STORAGE_KEY = 'dayblock_state_v1';
  const CLEANED_DEMO_KEY = 'dayblock_demo_stripped_v1';
  const DEMO_TODO_IDS = new Set(['todo_1', 'todo_2', 'todo_3', 'todo_4', 'todo_5', 'todo_6', 'todo_7', 'todo_8', 'todo_9']);
  const DEMO_REM_IDS = new Set(['rem_hydrate', 'rem_standup', 'rem_workout', 'rem_read', 'rem_journal']);
  const DEMO_FOC_IDS = new Set(['foc_1', 'foc_2', 'foc_3']);
  const U = window.App.Utils;
  const listeners = new Set();

  const createBlankState = () => {
    const seed = createSeedState();
    seed.todos = [];
    seed.reminders = [];
    seed.reminderLogs = {};
    seed.focusSessions = [];
    seed.dailyNotes = {};
    return seed;
  };

  const createSeedState = () => {
    const cfg = window.DAYBLOCK_CONFIG || {};
    const preconfiguredSheetsUrl = (cfg.sheetsWebhookUrl || '').trim();
    const today = U.getTodayStr();
    const yesterday = U.addDays(today, -1);
    const twoDaysAgo = U.addDays(today, -2);
    const threeDaysAgo = U.addDays(today, -3);
    const tomorrow = U.addDays(today, 1);
    const inTwoDays = U.addDays(today, 2);

    const r1 = 'rem_hydrate';
    const r2 = 'rem_standup';
    const r3 = 'rem_workout';
    const r4 = 'rem_read';
    const r5 = 'rem_journal';

    const reminderLogs = {};
    for (let i = 6; i >= 1; i--) {
      const d = U.addDays(today, -i);
      reminderLogs[d] = {
        [r1]: true,
        [r2]: i !== 3,
        [r3]: i % 2 === 0,
        [r4]: i !== 5,
        [r5]: i <= 4,
      };
    }
    reminderLogs[today] = {
      [r1]: true,
      [r2]: true,
    };

    return {
      profile: {
        name: 'Ajith',
        initials: 'AJ',
        soundEnabled: true,
        desktopNotify: false,
        workdayStart: 6,
        workdayEnd: 22,
      },
      ui: {
        activeView: 'dashboard',
        selectedDate: today,
        calMonth: today.slice(0, 7), // YYYY-MM
        searchQuery: '',
        todoViewMode: 'list', // 'list' | 'matrix'
        activeTool: 'focus', // 'focus' | 'braindump' | 'templates' | 'review' | 'analytics'
      },
      sync: {
        provider: preconfiguredSheetsUrl ? 'sheets' : 'local', // 'local' | 'supabase' | 'sheets'
        supabaseUrl: '',
        supabaseAnonKey: '',
        workspaceId: cfg.workspaceId || 'default',
        sheetsWebhookUrl: preconfiguredSheetsUrl,
        lastSyncedAt: null,
        status: preconfiguredSheetsUrl ? 'syncing' : 'local', // 'local' | 'live' | 'syncing' | 'error'
        lastError: '',
      },
      todos: [
        {
          id: 'todo_1',
          title: 'Finalize Q4 sprint roadmap & priorities',
          date: today,
          startTime: '09:00',
          endTime: '10:30',
          priority: 'high',
          category: 'Work',
          color: 'yellow',
          completed: true,
          notes: 'Lock top 3 deliverables for the week.',
          subtasks: [
            { id: 'st_1', text: 'Review open blockers', done: true },
            { id: 'st_2', text: 'Share timeline update', done: true },
          ],
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'todo_2',
          title: 'Deep work: Build API integration tests',
          date: today,
          startTime: '11:00',
          endTime: '13:00',
          priority: 'urgent',
          category: 'Work',
          color: 'lavender',
          completed: false,
          notes: 'Focus timer recommended (2 pomodoros).',
          subtasks: [
            { id: 'st_3', text: 'Mock auth token refresh', done: true },
            { id: 'st_4', text: 'Verify edge case error codes', done: false },
          ],
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'todo_3',
          title: 'Grocery run & meal prep ingredients',
          date: today,
          startTime: '18:00',
          endTime: '19:00',
          priority: 'medium',
          category: 'Errands',
          color: 'peach',
          completed: false,
          notes: 'Oats, berries, spinach, coffee beans.',
          subtasks: [],
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'todo_4',
          title: 'Plan weekend hike & gear check',
          date: tomorrow,
          startTime: '10:00',
          endTime: '11:00',
          priority: 'low',
          category: 'Personal',
          color: 'mint',
          completed: false,
          notes: 'Check weather forecast before packing.',
          subtasks: [],
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'todo_5',
          title: 'Pay monthly internet & utility bills',
          date: inTwoDays,
          startTime: '09:30',
          endTime: '10:00',
          priority: 'high',
          category: 'Errands',
          color: 'pink',
          completed: false,
          notes: '',
          subtasks: [],
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'todo_6',
          title: 'Organize desktop downloads & archive invoices',
          date: yesterday,
          startTime: '16:00',
          endTime: '16:45',
          priority: 'medium',
          category: 'Personal',
          color: 'blue',
          completed: false, // Intentionally left open so Rollover banner showcases!
          notes: 'Can roll over to today in 1 click.',
          subtasks: [],
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'todo_7',
          title: 'Read system design chapter 5',
          date: yesterday,
          startTime: '20:00',
          endTime: '21:00',
          priority: 'medium',
          category: 'Study',
          color: 'blue',
          completed: true,
          notes: '',
          subtasks: [],
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'todo_8',
          title: 'Draft weekly product retro notes',
          date: twoDaysAgo,
          startTime: '15:00',
          endTime: '16:00',
          priority: 'medium',
          category: 'Work',
          color: 'yellow',
          completed: true,
          notes: '',
          subtasks: [],
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'todo_9',
          title: 'Dentist appointment follow-up',
          date: threeDaysAgo,
          startTime: '11:00',
          endTime: '12:00',
          priority: 'high',
          category: 'Health',
          color: 'mint',
          completed: true,
          notes: '',
          subtasks: [],
          updatedAt: new Date().toISOString(),
        },
      ],
      reminders: [
        {
          id: r1,
          title: 'Drink 500ml water + electrolytes',
          times: ['08:30', '14:00'],
          frequency: 'daily',
          daysOfWeek: [0, 1, 2, 3, 4, 5, 6],
          intervalDays: 1,
          category: 'Health',
          color: 'mint',
          active: true,
          notes: 'First thing after waking & post-lunch.',
          createdAt: U.addDays(today, -20),
          updatedAt: new Date().toISOString(),
        },
        {
          id: r2,
          title: 'Morning plan & top 3 daily priorities',
          times: ['09:00'],
          frequency: 'weekdays',
          daysOfWeek: [1, 2, 3, 4, 5],
          intervalDays: 1,
          category: 'Work',
          color: 'yellow',
          active: true,
          notes: 'Review today timeline before opening Slack.',
          createdAt: U.addDays(today, -20),
          updatedAt: new Date().toISOString(),
        },
        {
          id: r3,
          title: '30-min movement / stretch / walk',
          times: ['17:30'],
          frequency: 'daily',
          daysOfWeek: [0, 1, 2, 3, 4, 5, 6],
          intervalDays: 1,
          category: 'Health',
          color: 'green',
          active: true,
          notes: 'No zero days.',
          createdAt: U.addDays(today, -20),
          updatedAt: new Date().toISOString(),
        },
        {
          id: r4,
          title: 'Read 20 pages (non-fiction or tech)',
          times: ['21:00'],
          frequency: 'daily',
          daysOfWeek: [0, 1, 2, 3, 4, 5, 6],
          intervalDays: 1,
          category: 'Study',
          color: 'blue',
          active: true,
          notes: 'Phone away in another room.',
          createdAt: U.addDays(today, -20),
          updatedAt: new Date().toISOString(),
        },
        {
          id: r5,
          title: 'Evening brain dump & tomorrow prep',
          times: ['22:15'],
          frequency: 'daily',
          daysOfWeek: [0, 1, 2, 3, 4, 5, 6],
          intervalDays: 1,
          category: 'Habit',
          color: 'lavender',
          active: true,
          notes: 'Close open loops before sleep.',
          createdAt: U.addDays(today, -20),
          updatedAt: new Date().toISOString(),
        },
      ],
      reminderLogs,
      focusSessions: [
        { id: 'foc_1', date: today, minutes: 50, todoId: 'todo_1', label: 'Q4 Sprint Roadmap', createdAt: new Date().toISOString() },
        { id: 'foc_2', date: yesterday, minutes: 75, todoId: 'todo_7', label: 'System Design Study', createdAt: new Date().toISOString() },
        { id: 'foc_3', date: twoDaysAgo, minutes: 50, todoId: 'todo_8', label: 'Retro Notes', createdAt: new Date().toISOString() },
      ],
      dailyNotes: {
        [today]: {
          brainDump: '- Call bank about travel card\n- Research ergonomic split keyboard\n- Book train tickets next Friday',
          mood: 'great',
          energy: 4,
          win: 'Locked Q4 roadmap early in the morning.',
          tomorrowTop: 'Ship integration tests before noon.',
        },
        [yesterday]: {
          brainDump: '- Clean up local branches',
          mood: 'good',
          energy: 4,
          win: 'Finished Chapter 5 study notes.',
          tomorrowTop: 'Start API integration tests.',
        },
      },
      templates: [
        {
          id: 'tpl_deepwork',
          name: 'Deep Work Sprint Day',
          color: 'lavender',
          tasks: [
            { title: 'Zero-distraction 90m focus block', startTime: '09:00', endTime: '10:30', priority: 'urgent', category: 'Work' },
            { title: 'Inbox & messages triage batch', startTime: '11:30', endTime: '12:00', priority: 'medium', category: 'Work' },
            { title: 'Afternoon execution & wrap-up', startTime: '14:30', endTime: '16:30', priority: 'high', category: 'Work' },
          ],
        },
        {
          id: 'tpl_reset',
          name: 'Weekend Life Reset',
          color: 'mint',
          tasks: [
            { title: 'Laundry & room reset (30m)', startTime: '10:00', endTime: '10:45', priority: 'medium', category: 'Personal' },
            { title: 'Weekly grocery & meal prep', startTime: '11:30', endTime: '13:00', priority: 'high', category: 'Errands' },
            { title: 'Plan upcoming week calendar', startTime: '19:00', endTime: '19:30', priority: 'high', category: 'Personal' },
          ],
        },
      ],
      snoozedUntil: {}, // reminderId -> timestamp ms
    };
  };

  let state = (() => {
    const cfg = window.DAYBLOCK_CONFIG || {};
    const cfgSheets = (cfg.sheetsWebhookUrl || '').trim();
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        const blank = createBlankState();
        const mergedSync = { ...blank.sync, ...(parsed.sync || {}) };
        if (cfgSheets && !mergedSync.sheetsWebhookUrl) {
          mergedSync.provider = 'sheets';
          mergedSync.sheetsWebhookUrl = cfgSheets;
          mergedSync.workspaceId = cfg.workspaceId || mergedSync.workspaceId || 'default';
        }
        const loaded = {
          ...blank,
          ...parsed,
          profile: { ...blank.profile, ...(parsed.profile || {}) },
          ui: { ...blank.ui, ...(parsed.ui || {}), selectedDate: parsed.ui?.selectedDate || U.getTodayStr() },
          sync: mergedSync,
        };
        // One-time cleanup of initial v1 dummy sample records cached before live Sheet sync
        if (!localStorage.getItem(CLEANED_DEMO_KEY)) {
          loaded.todos = (loaded.todos || []).filter((t) => !DEMO_TODO_IDS.has(t.id));
          loaded.reminders = (loaded.reminders || []).filter((r) => !DEMO_REM_IDS.has(r.id));
          loaded.focusSessions = (loaded.focusSessions || []).filter((f) => !DEMO_FOC_IDS.has(f.id));
          const cleanedLogs = {};
          Object.entries(loaded.reminderLogs || {}).forEach(([d, map]) => {
            const nextMap = {};
            Object.entries(map || {}).forEach(([rid, val]) => {
              if (!DEMO_REM_IDS.has(rid) && val) nextMap[rid] = true;
            });
            if (Object.keys(nextMap).length) cleanedLogs[d] = nextMap;
          });
          loaded.reminderLogs = cleanedLogs;
          loaded.dailyNotes = {};
          localStorage.setItem(CLEANED_DEMO_KEY, '1');
        }
        return loaded;
      }
    } catch (_) {}
    localStorage.setItem(CLEANED_DEMO_KEY, '1');
    return createBlankState();
  })();

  const saveLocal = () => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (_) {}
  };

  const emit = (reason = 'update') => {
    saveLocal();
    listeners.forEach((fn) => {
      try {
        fn(state, reason);
      } catch (err) {
        console.error('Store listener error:', err);
      }
    });
  };

  const subscribe = (fn) => {
    listeners.add(fn);
    return () => listeners.delete(fn);
  };

  const get = () => state;

  const setUI = (patch) => {
    state.ui = { ...state.ui, ...patch };
    emit('ui');
  };

  const setProfile = (patch) => {
    state.profile = { ...state.profile, ...patch };
    emit('profile');
  };

  const setSyncConfig = (patch) => {
    state.sync = { ...state.sync, ...patch };
    emit('sync');
  };

  // ---- TO-DO CRUD ----
  const addTodo = (todo) => {
    const item = {
      id: U.uid('todo'),
      title: (todo.title || '').trim(),
      date: todo.date || state.ui.selectedDate || U.getTodayStr(),
      startTime: todo.startTime || '',
      endTime: todo.endTime || '',
      priority: todo.priority || 'medium',
      category: todo.category || 'Personal',
      color: todo.color || U.categoryColor(todo.category || 'Personal'),
      completed: Boolean(todo.completed),
      notes: todo.notes || '',
      subtasks: Array.isArray(todo.subtasks) ? todo.subtasks : [],
      updatedAt: new Date().toISOString(),
    };
    state.todos.unshift(item);
    emit('data');
    window.App.Sync?.pushEntity('todos', item);
    return item;
  };

  const updateTodo = (id, patch) => {
    const idx = state.todos.findIndex((t) => t.id === id);
    if (idx === -1) return null;
    state.todos[idx] = {
      ...state.todos[idx],
      ...patch,
      updatedAt: new Date().toISOString(),
    };
    emit('data');
    window.App.Sync?.pushEntity('todos', state.todos[idx]);
    return state.todos[idx];
  };

  const toggleTodo = (id) => {
    const item = state.todos.find((t) => t.id === id);
    if (!item) return;
    const nextDone = !item.completed;
    updateTodo(id, { completed: nextDone });
    if (nextDone && state.profile.soundEnabled) U.playChime('done');
  };

  const deleteTodo = (id) => {
    state.todos = state.todos.filter((t) => t.id !== id);
    emit('data');
    window.App.Sync?.deleteEntity('todos', id);
  };

  const rolloverUnfinishedToToday = () => {
    const today = U.getTodayStr();
    let count = 0;
    state.todos = state.todos.map((t) => {
      if (!t.completed && t.date < today) {
        count++;
        const updated = { ...t, date: today, updatedAt: new Date().toISOString() };
        window.App.Sync?.pushEntity('todos', updated);
        return updated;
      }
      return t;
    });
    if (count > 0) emit('data');
    return count;
  };

  // ---- DAILY REMINDER CRUD & LOGGING ----
  const addReminder = (rem) => {
    const item = {
      id: U.uid('rem'),
      title: (rem.title || '').trim(),
      times: Array.isArray(rem.times) && rem.times.length ? rem.times : ['09:00'],
      frequency: rem.frequency || 'daily',
      daysOfWeek: Array.isArray(rem.daysOfWeek) ? rem.daysOfWeek : [0, 1, 2, 3, 4, 5, 6],
      intervalDays: Number(rem.intervalDays) || 2,
      category: rem.category || 'Habit',
      color: rem.color || 'green',
      active: rem.active !== false,
      notes: rem.notes || '',
      createdAt: rem.createdAt || U.getTodayStr(),
      updatedAt: new Date().toISOString(),
    };
    state.reminders.push(item);
    emit('data');
    window.App.Sync?.pushEntity('reminders', item);
    return item;
  };

  const updateReminder = (id, patch) => {
    const idx = state.reminders.findIndex((r) => r.id === id);
    if (idx === -1) return null;
    state.reminders[idx] = {
      ...state.reminders[idx],
      ...patch,
      updatedAt: new Date().toISOString(),
    };
    emit('data');
    window.App.Sync?.pushEntity('reminders', state.reminders[idx]);
    return state.reminders[idx];
  };

  const deleteReminder = (id) => {
    state.reminders = state.reminders.filter((r) => r.id !== id);
    emit('data');
    window.App.Sync?.deleteEntity('reminders', id);
  };

  const toggleReminderLog = (reminderId, dateStr = U.getTodayStr(), forceVal) => {
    const dayLogs = { ...(state.reminderLogs[dateStr] || {}) };
    const next = typeof forceVal === 'boolean' ? forceVal : !dayLogs[reminderId];
    if (next) {
      dayLogs[reminderId] = true;
      if (state.profile.soundEnabled) U.playChime('done');
    } else {
      delete dayLogs[reminderId];
    }
    state.reminderLogs = { ...state.reminderLogs, [dateStr]: dayLogs };
    emit('data');
    window.App.Sync?.pushEntity('reminder_logs', {
      id: `${dateStr}__${reminderId}`,
      date: dateStr,
      reminderId,
      completed: next,
      updatedAt: new Date().toISOString(),
    });
    return next;
  };

  // ---- FOCUS SESSIONS, NOTES, TEMPLATES ----
  const logFocusSession = (minutes, todoId = '', label = 'Focus Session') => {
    const session = {
      id: U.uid('foc'),
      date: U.getTodayStr(),
      minutes: Number(minutes) || 25,
      todoId,
      label,
      createdAt: new Date().toISOString(),
    };
    state.focusSessions.unshift(session);
    emit('data');
    window.App.Sync?.pushEntity('focus_sessions', session);
    return session;
  };

  const saveDailyNote = (dateStr, patch) => {
    const existing = state.dailyNotes[dateStr] || {
      brainDump: '',
      mood: 'good',
      energy: 3,
      win: '',
      tomorrowTop: '',
    };
    const next = { ...existing, ...patch, updatedAt: new Date().toISOString() };
    state.dailyNotes[dateStr] = next;
    emit('data');
    window.App.Sync?.pushEntity('daily_notes', { id: dateStr, date: dateStr, ...next });
  };

  const addTemplate = (tpl) => {
    const item = {
      id: U.uid('tpl'),
      name: tpl.name || 'Custom Routine',
      color: tpl.color || 'yellow',
      tasks: Array.isArray(tpl.tasks) ? tpl.tasks : [],
    };
    state.templates.push(item);
    emit('data');
    return item;
  };

  const deleteTemplate = (id) => {
    state.templates = state.templates.filter((t) => t.id !== id);
    emit('data');
  };

  const applyTemplateToDate = (templateId, targetDate) => {
    const tpl = state.templates.find((t) => t.id === templateId);
    if (!tpl) return 0;
    tpl.tasks.forEach((task) => {
      addTodo({
        ...task,
        date: targetDate,
        color: tpl.color,
        completed: false,
      });
    });
    return tpl.tasks.length;
  };

  const mergeRemoteSnapshot = (remote) => {
    if (!remote) return;
    if (Array.isArray(remote.todos)) state.todos = remote.todos;
    if (Array.isArray(remote.reminders)) state.reminders = remote.reminders;
    if (remote.reminderLogs && typeof remote.reminderLogs === 'object') {
      state.reminderLogs = remote.reminderLogs;
    }
    if (Array.isArray(remote.focusSessions)) state.focusSessions = remote.focusSessions;
    if (remote.dailyNotes && typeof remote.dailyNotes === 'object') {
      state.dailyNotes = remote.dailyNotes;
    }
    emit('remote');
  };

  const resetAllData = (withSamples = false) => {
    if (withSamples) {
      state = createSeedState();
    } else {
      const blank = createSeedState();
      blank.todos = [];
      blank.reminders = [];
      blank.reminderLogs = {};
      blank.focusSessions = [];
      blank.dailyNotes = {};
      state = blank;
    }
    emit('reset');
  };

  const exportJSON = () => JSON.stringify(state, null, 2);

  const importJSON = (jsonText) => {
    const parsed = JSON.parse(jsonText);
    if (!parsed || !Array.isArray(parsed.todos) || !Array.isArray(parsed.reminders)) {
      throw new Error('Invalid DAYBLOCK backup JSON.');
    }
    state = { ...createSeedState(), ...parsed };
    emit('import');
  };

  return {
    get,
    subscribe,
    setUI,
    setProfile,
    setSyncConfig,
    addTodo,
    updateTodo,
    toggleTodo,
    deleteTodo,
    rolloverUnfinishedToToday,
    addReminder,
    updateReminder,
    deleteReminder,
    toggleReminderLog,
    logFocusSession,
    saveDailyNote,
    addTemplate,
    deleteTemplate,
    applyTemplateToDate,
    mergeRemoteSnapshot,
    resetAllData,
    exportJSON,
    importJSON,
  };
})();
