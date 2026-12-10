/* ==========================================================================
   DUAL CLOUD SYNC ENGINE: SUPABASE REALTIME (WebSockets) + GOOGLE SHEETS
   ========================================================================== */
window.App = window.App || {};

window.App.Sync = (() => {
  const Store = window.App.Store;
  const QUEUE_KEY = 'dayblock_sync_queue_v1';

  let supaClient = null;
  let supaChannel = null;
  let sheetsTimer = null;

  const getQueue = () => {
    try {
      return JSON.parse(localStorage.getItem(QUEUE_KEY) || '[]');
    } catch (_) {
      return [];
    }
  };

  const setQueue = (q) => {
    try {
      localStorage.setItem(QUEUE_KEY, JSON.stringify(q));
    } catch (_) {}
  };

  const enqueue = (op) => {
    const q = getQueue().filter((x) => !(x.entityType === op.entityType && x.id === op.id));
    q.push(op);
    setQueue(q);
  };

  const updateBadge = (status, lastError = '') => {
    Store.setSyncConfig({
      status,
      lastError,
      lastSyncedAt: status === 'live' ? new Date().toISOString() : Store.get().sync.lastSyncedAt,
    });
  };

  const disconnect = () => {
    if (supaChannel && supaClient) {
      try {
        supaClient.removeChannel(supaChannel);
      } catch (_) {}
    }
    supaChannel = null;
    supaClient = null;
    if (sheetsTimer) {
      clearInterval(sheetsTimer);
      sheetsTimer = null;
    }
  };

  const applyRowsToStore = (rows) => {
    if (!Array.isArray(rows)) return;
    const state = Store.get();
    const todosMap = new Map(state.todos.map((t) => [t.id, t]));
    const remMap = new Map(state.reminders.map((r) => [r.id, r]));
    const logs = { ...state.reminderLogs };
    const focusMap = new Map(state.focusSessions.map((f) => [f.id, f]));
    const notes = { ...state.dailyNotes };

    rows.forEach((row) => {
      const type = row.entity_type;
      const id = row.id;
      const deleted = Boolean(row.deleted);
      const payload = typeof row.payload === 'string' ? JSON.parse(row.payload) : row.payload;

      if (type === 'todos') {
        if (deleted) todosMap.delete(id);
        else if (payload) todosMap.set(id, payload);
      } else if (type === 'reminders') {
        if (deleted) remMap.delete(id);
        else if (payload) remMap.set(id, payload);
      } else if (type === 'reminder_logs') {
        if (payload && payload.date && payload.reminderId) {
          const day = { ...(logs[payload.date] || {}) };
          if (deleted || !payload.completed) delete day[payload.reminderId];
          else day[payload.reminderId] = true;
          logs[payload.date] = day;
        }
      } else if (type === 'focus_sessions') {
        if (deleted) focusMap.delete(id);
        else if (payload) focusMap.set(id, payload);
      } else if (type === 'daily_notes') {
        if (deleted) delete notes[id];
        else if (payload) notes[id] = payload;
      }
    });

    Store.mergeRemoteSnapshot({
      todos: Array.from(todosMap.values()).sort((a, b) => (b.updatedAt || '').localeCompare(a.updatedAt || '')),
      reminders: Array.from(remMap.values()),
      reminderLogs: logs,
      focusSessions: Array.from(focusMap.values()),
      dailyNotes: notes,
    });
  };

  const init = async () => {
    disconnect();
    const { sync } = Store.get();
    if (sync.provider === 'local') {
      updateBadge('local', '');
      return;
    }

    if (sync.provider === 'supabase') {
      if (!sync.supabaseUrl || !sync.supabaseAnonKey) {
        updateBadge('error', 'Missing Supabase URL or Anon Key');
        return;
      }
      if (!window.supabase?.createClient) {
        updateBadge('error', 'Supabase SDK offline');
        return;
      }
      try {
        updateBadge('syncing', '');
        supaClient = window.supabase.createClient(sync.supabaseUrl.trim(), sync.supabaseAnonKey.trim());
        await pullAll();
        await flushQueue();

        // Subscribe to real-time WebSocket changes
        const ws = sync.workspaceId || 'default';
        supaChannel = supaClient
          .channel(`dayblock_${ws}`)
          .on(
            'postgres_changes',
            {
              event: '*',
              schema: 'public',
              table: 'dayblock_items',
              filter: `workspace_id=eq.${ws}`,
            },
            (payload) => {
              const row = payload.new || payload.old;
              if (row) applyRowsToStore([row]);
              updateBadge('live', '');
            }
          )
          .subscribe((status) => {
            if (status === 'SUBSCRIBED') updateBadge('live', '');
          });
      } catch (err) {
        updateBadge('error', err.message || 'Supabase connection failed');
      }
    } else if (sync.provider === 'sheets') {
      if (!sync.sheetsWebhookUrl) {
        updateBadge('error', 'Missing Google Apps Script URL');
        return;
      }
      await pullAll();
      await flushQueue();
      // Near-real-time smart polling every 12 seconds for Google Sheets
      sheetsTimer = setInterval(() => {
        pullAll(true);
      }, 12000);
    }
  };

  const pullAll = async (silent = false) => {
    const { sync } = Store.get();
    if (sync.provider === 'local') return;
    if (!silent) updateBadge('syncing', '');
    const ws = sync.workspaceId || 'default';

    try {
      if (sync.provider === 'supabase' && supaClient) {
        const { data, error } = await supaClient
          .from('dayblock_items')
          .select('*')
          .eq('workspace_id', ws);
        if (error) throw error;
        if (data && data.length > 0) applyRowsToStore(data);
        updateBadge('live', '');
      } else if (sync.provider === 'sheets' && sync.sheetsWebhookUrl) {
        const url = `${sync.sheetsWebhookUrl.trim()}?workspace_id=${encodeURIComponent(ws)}`;
        const res = await fetch(url);
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const json = await res.json();
        if (Array.isArray(json.rows) && json.rows.length > 0) {
          applyRowsToStore(json.rows);
        }
        updateBadge('live', '');
      }
    } catch (err) {
      updateBadge('error', err.message || 'Sync pull failed');
    }
  };

  const pushAllLocalToCloud = async () => {
    const state = Store.get();
    const { sync } = state;
    if (sync.provider === 'local') return;
    updateBadge('syncing', '');

    const rows = [];
    const ws = sync.workspaceId || 'default';
    state.todos.forEach((t) =>
      rows.push({ workspace_id: ws, entity_type: 'todos', id: t.id, payload: t, deleted: false, updated_at: t.updatedAt || new Date().toISOString() })
    );
    state.reminders.forEach((r) =>
      rows.push({ workspace_id: ws, entity_type: 'reminders', id: r.id, payload: r, deleted: false, updated_at: r.updatedAt || new Date().toISOString() })
    );
    Object.entries(state.reminderLogs || {}).forEach(([date, map]) => {
      Object.entries(map || {}).forEach(([reminderId, completed]) => {
        if (!completed) return;
        const id = `${date}__${reminderId}`;
        rows.push({
          workspace_id: ws,
          entity_type: 'reminder_logs',
          id,
          payload: { id, date, reminderId, completed: true },
          deleted: false,
          updated_at: new Date().toISOString(),
        });
      });
    });
    state.focusSessions.forEach((f) =>
      rows.push({ workspace_id: ws, entity_type: 'focus_sessions', id: f.id, payload: f, deleted: false, updated_at: f.createdAt || new Date().toISOString() })
    );
    Object.entries(state.dailyNotes || {}).forEach(([date, note]) => {
      rows.push({ workspace_id: ws, entity_type: 'daily_notes', id: date, payload: { id: date, date, ...note }, deleted: false, updated_at: note.updatedAt || new Date().toISOString() });
    });

    try {
      if (sync.provider === 'supabase' && supaClient && rows.length) {
        const { error } = await supaClient.from('dayblock_items').upsert(rows, { onConflict: 'workspace_id,entity_type,id' });
        if (error) throw error;
      } else if (sync.provider === 'sheets' && sync.sheetsWebhookUrl && rows.length) {
        const res = await fetch(sync.sheetsWebhookUrl.trim(), {
          method: 'POST',
          headers: { 'Content-Type': 'text/plain;charset=utf-8' },
          body: JSON.stringify({ action: 'upsertBatch', rows }),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
      }
      setQueue([]);
      updateBadge('live', '');
    } catch (err) {
      updateBadge('error', err.message || 'Upload failed');
    }
  };

  const pushEntity = async (entityType, item) => {
    const { sync } = Store.get();
    if (sync.provider === 'local') return;
    const row = {
      workspace_id: sync.workspaceId || 'default',
      entity_type: entityType,
      id: item.id,
      payload: item,
      deleted: false,
      updated_at: new Date().toISOString(),
    };
    await sendRow(row);
  };

  const deleteEntity = async (entityType, id) => {
    const { sync } = Store.get();
    if (sync.provider === 'local') return;
    const row = {
      workspace_id: sync.workspaceId || 'default',
      entity_type: entityType,
      id,
      payload: null,
      deleted: true,
      updated_at: new Date().toISOString(),
    };
    await sendRow(row);
  };

  const sendRow = async (row) => {
    const { sync } = Store.get();
    try {
      if (sync.provider === 'supabase' && supaClient) {
        const { error } = await supaClient
          .from('dayblock_items')
          .upsert(row, { onConflict: 'workspace_id,entity_type,id' });
        if (error) throw error;
        updateBadge('live', '');
      } else if (sync.provider === 'sheets' && sync.sheetsWebhookUrl) {
        const res = await fetch(sync.sheetsWebhookUrl.trim(), {
          method: 'POST',
          headers: { 'Content-Type': 'text/plain;charset=utf-8' },
          body: JSON.stringify({ action: 'upsertBatch', rows: [row] }),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        updateBadge('live', '');
      }
    } catch (err) {
      enqueue({ entityType: row.entity_type, id: row.id, row });
      updateBadge('error', 'Queued offline');
    }
  };

  const flushQueue = async () => {
    const q = getQueue();
    if (!q.length) return;
    const remaining = [];
    for (const op of q) {
      try {
        await sendRow(op.row);
      } catch (_) {
        remaining.push(op);
      }
    }
    setQueue(remaining);
  };

  window.addEventListener('online', () => {
    flushQueue();
    pullAll(true);
  });

  return {
    init,
    disconnect,
    pullAll,
    pushAllLocalToCloud,
    pushEntity,
    deleteEntity,
  };
})();
