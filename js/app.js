/* ==========================================================================
   MAIN APPLICATION CONTROLLER, ROUTER, MODALS & CLOUD WIZARD
   ========================================================================== */
window.App = window.App || {};

window.App.Modals = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;

  const backdrop = () => document.getElementById('modalBackdrop');
  const card = () => document.getElementById('modalCard');

  const close = () => {
    backdrop().classList.remove('open');
    backdrop().setAttribute('aria-hidden', 'true');
    card().classList.remove('wide');
  };

  const openHTML = (html, wide = false) => {
    card().classList.toggle('wide', wide);
    card().innerHTML = html;
    backdrop().classList.add('open');
    backdrop().setAttribute('aria-hidden', 'false');
  };

  const openTodoModal = (todoId = null, defaultDate = null) => {
    const state = Store.get();
    const existing = todoId ? state.todos.find((t) => t.id === todoId) : null;
    const dateVal = existing?.date || defaultDate || state.ui.selectedDate || U.getTodayStr();
    const subtasksText = (existing?.subtasks || []).map((s) => s.text).join('\n');

    openHTML(`
      <div class="nb-card-header">
        <h3 class="nb-card-title">${existing ? 'Edit Daily To-Do' : 'New Daily To-Do'}</h3>
        <button class="nb-btn nb-btn-icon nb-btn-sm" id="modalCloseBtn">✕</button>
      </div>
      <form id="todoModalForm" style="display:flex;flex-direction:column;gap:12px;">
        <div>
          <label class="nb-label">Task Title</label>
          <input class="nb-input" id="tmTitle" required value="${U.esc(existing?.title || '')}" placeholder="e.g. Ship landing page update" />
        </div>
        <div class="form-grid">
          <div>
            <label class="nb-label">Planned Date</label>
            <input class="nb-input" type="date" id="tmDate" required value="${U.esc(dateVal)}" />
          </div>
          <div>
            <label class="nb-label">Category</label>
            <select class="nb-select" id="tmCategory">
              ${['Work', 'Personal', 'Health', 'Study', 'Errands']
                .map((c) => `<option value="${c}" ${existing?.category === c ? 'selected' : ''}>${c}</option>`)
                .join('')}
            </select>
          </div>
          <div>
            <label class="nb-label">Start Time (Timeline)</label>
            <input class="nb-input" type="time" id="tmStart" value="${U.esc(existing?.startTime || '')}" />
          </div>
          <div>
            <label class="nb-label">End Time</label>
            <input class="nb-input" type="time" id="tmEnd" value="${U.esc(existing?.endTime || '')}" />
          </div>
          <div>
            <label class="nb-label">Priority</label>
            <select class="nb-select" id="tmPriority">
              ${['urgent', 'high', 'medium', 'low']
                .map((p) => `<option value="${p}" ${(existing?.priority || 'medium') === p ? 'selected' : ''}>${p.toUpperCase()}</option>`)
                .join('')}
            </select>
          </div>
          <div>
            <label class="nb-label">Card Pastel Color</label>
            <select class="nb-select" id="tmColor">
              ${['yellow', 'lavender', 'mint', 'blue', 'peach', 'pink', 'green']
                .map((col) => `<option value="${col}" ${(existing?.color || 'yellow') === col ? 'selected' : ''}>${col.toUpperCase()}</option>`)
                .join('')}
            </select>
          </div>
        </div>
        <div>
          <label class="nb-label">Subtasks (One per line)</label>
          <textarea class="nb-textarea" id="tmSubs" style="min-height:66px;" placeholder="Step 1&#10;Step 2">${U.esc(subtasksText)}</textarea>
        </div>
        <div>
          <label class="nb-label">Notes</label>
          <input class="nb-input" id="tmNotes" value="${U.esc(existing?.notes || '')}" placeholder="Optional context or links..." />
        </div>
        <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:4px;">
          <button type="button" class="nb-btn" id="tmCancelBtn">Cancel</button>
          <button type="submit" class="nb-btn nb-btn-primary">${existing ? 'Save Changes' : 'Create To-Do'}</button>
        </div>
      </form>
    `);

    document.getElementById('modalCloseBtn').onclick = close;
    document.getElementById('tmCancelBtn').onclick = close;
    document.getElementById('todoModalForm').onsubmit = (e) => {
      e.preventDefault();
      const rawSubs = document
        .getElementById('tmSubs')
        .value.split('\n')
        .map((s) => s.trim())
        .filter(Boolean);
      const prevSubs = existing?.subtasks || [];
      const subtasks = rawSubs.map((text, idx) => ({
        id: prevSubs[idx]?.id || U.uid('st'),
        text,
        done: prevSubs[idx]?.text === text ? Boolean(prevSubs[idx].done) : false,
      }));

      const payload = {
        title: document.getElementById('tmTitle').value.trim(),
        date: document.getElementById('tmDate').value,
        category: document.getElementById('tmCategory').value,
        startTime: document.getElementById('tmStart').value,
        endTime: document.getElementById('tmEnd').value,
        priority: document.getElementById('tmPriority').value,
        color: document.getElementById('tmColor').value,
        notes: document.getElementById('tmNotes').value.trim(),
        subtasks,
      };
      if (existing) Store.updateTodo(existing.id, payload);
      else Store.addTodo(payload);
      close();
    };
  };

  const openReminderModal = (remId = null) => {
    const state = Store.get();
    const existing = remId ? state.reminders.find((r) => r.id === remId) : null;
    const freq = existing?.frequency || 'daily';
    const dows = existing?.daysOfWeek || [1, 2, 3, 4, 5];
    const dowNames = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    const initialTimes = Array.isArray(existing?.times) && existing.times.length ? [...existing.times] : ['09:00'];

    openHTML(`
      <div class="nb-card-header">
        <h3 class="nb-card-title">${existing ? 'Edit Daily Reminder' : 'New Everyday Reminder'}</h3>
        <button class="nb-btn nb-btn-icon nb-btn-sm" id="modalCloseBtn">✕</button>
      </div>
      <form id="remModalForm" style="display:flex;flex-direction:column;gap:12px;">
        <div>
          <label class="nb-label">What do you need to remember?</label>
          <input class="nb-input" id="rmTitle" required value="${U.esc(existing?.title || '')}" placeholder="e.g. Take vitamins & 500ml water" />
        </div>
        <div class="form-grid">
          <div>
            <div style="display:flex;align-items:center;justify-content:space-between;gap:6px;">
              <label class="nb-label" style="margin-bottom:5px;">Alert Time(s)</label>
              <button type="button" class="nb-btn nb-btn-sm" id="rmAddTimeBtn" style="padding:2px 8px;font-size:10.5px;">+ Add Time</button>
            </div>
            <div id="rmTimesList" style="display:flex;flex-direction:column;gap:6px;"></div>
            <div style="display:flex;gap:4px;flex-wrap:wrap;margin-top:6px;">
              <button type="button" class="tag-badge bg-yellow" data-rm-preset="08:00" style="cursor:pointer;">8:00 AM</button>
              <button type="button" class="tag-badge bg-mint" data-rm-preset="12:00" style="cursor:pointer;">12:00 PM</button>
              <button type="button" class="tag-badge bg-peach" data-rm-preset="18:00" style="cursor:pointer;">6:00 PM</button>
              <button type="button" class="tag-badge bg-lavender" data-rm-preset="21:00" style="cursor:pointer;">9:00 PM</button>
            </div>
          </div>
          <div>
            <label class="nb-label">Repeat Schedule</label>
            <select class="nb-select" id="rmFreq">
              <option value="daily" ${freq === 'daily' ? 'selected' : ''}>Every Day</option>
              <option value="weekdays" ${freq === 'weekdays' ? 'selected' : ''}>Weekdays (Mon–Fri)</option>
              <option value="weekends" ${freq === 'weekends' ? 'selected' : ''}>Weekends (Sat–Sun)</option>
              <option value="custom" ${freq === 'custom' ? 'selected' : ''}>Specific Days</option>
              <option value="interval" ${freq === 'interval' ? 'selected' : ''}>Every N Days</option>
            </select>
          </div>
        </div>

        <div id="rmCustomDaysRow" style="display:${freq === 'custom' ? 'block' : 'none'};">
          <label class="nb-label">Select Days</label>
          <div style="display:flex;gap:6px;flex-wrap:wrap;">
            ${dowNames
              .map(
                (name, idx) => `
              <label class="tag-badge" style="cursor:pointer;">
                <input type="checkbox" value="${idx}" class="rm-dow-cb" ${dows.includes(idx) ? 'checked' : ''} /> ${name}
              </label>`
              )
              .join('')}
          </div>
        </div>

        <div id="rmIntervalRow" style="display:${freq === 'interval' ? 'block' : 'none'};">
          <label class="nb-label">Repeat Every N Days</label>
          <input class="nb-input" type="number" min="1" max="30" id="rmInterval" value="${existing?.intervalDays || 2}" />
        </div>

        <div class="form-grid">
          <div>
            <label class="nb-label">Category</label>
            <select class="nb-select" id="rmCategory">
              ${['Habit', 'Health', 'Work', 'Study', 'Personal']
                .map((c) => `<option value="${c}" ${existing?.category === c ? 'selected' : ''}>${c}</option>`)
                .join('')}
            </select>
          </div>
          <div>
            <label class="nb-label">Pastel Color</label>
            <select class="nb-select" id="rmColor">
              ${['mint', 'green', 'yellow', 'lavender', 'blue', 'peach']
                .map((col) => `<option value="${col}" ${(existing?.color || 'mint') === col ? 'selected' : ''}>${col.toUpperCase()}</option>`)
                .join('')}
            </select>
          </div>
        </div>

        <div>
          <label class="nb-label">Notes / Cue</label>
          <input class="nb-input" id="rmNotes" value="${U.esc(existing?.notes || '')}" placeholder="Trigger or reminder cue..." />
        </div>

        <div style="display:flex;justify-content:flex-end;gap:8px;">
          <button type="button" class="nb-btn" id="rmCancelBtn">Cancel</button>
          <button type="submit" class="nb-btn nb-btn-mint">${existing ? 'Save Reminder' : 'Create Reminder'}</button>
        </div>
      </form>
    `);

    const timesListEl = document.getElementById('rmTimesList');
    let timesState = [...initialTimes];

    const renderTimePickers = () => {
      timesListEl.innerHTML = timesState
        .map(
          (val, idx) => `
          <div style="display:flex;gap:6px;align-items:center;">
            <input class="nb-input rm-time-input" type="time" required value="${U.esc(val)}" data-time-idx="${idx}" />
            ${
              timesState.length > 1
                ? `<button type="button" class="nb-btn nb-btn-icon nb-btn-sm bg-pink" data-rm-del-time="${idx}" title="Remove time">✕</button>`
                : ''
            }
          </div>`
        )
        .join('');

      timesListEl.querySelectorAll('.rm-time-input').forEach((inp) => {
        inp.onchange = (e) => {
          const idx = Number(e.target.getAttribute('data-time-idx'));
          timesState[idx] = e.target.value || '09:00';
        };
      });
      timesListEl.querySelectorAll('[data-rm-del-time]').forEach((btn) => {
        btn.onclick = () => {
          const idx = Number(btn.getAttribute('data-rm-del-time'));
          timesState.splice(idx, 1);
          renderTimePickers();
        };
      });
    };
    renderTimePickers();

    document.getElementById('rmAddTimeBtn').onclick = () => {
      timesState.push('18:00');
      renderTimePickers();
    };
    document.querySelectorAll('[data-rm-preset]').forEach((btn) => {
      btn.onclick = () => {
        const preset = btn.getAttribute('data-rm-preset');
        timesState[timesState.length - 1] = preset;
        renderTimePickers();
      };
    });

    document.getElementById('modalCloseBtn').onclick = close;
    document.getElementById('rmCancelBtn').onclick = close;
    document.getElementById('rmFreq').onchange = (e) => {
      document.getElementById('rmCustomDaysRow').style.display = e.target.value === 'custom' ? 'block' : 'none';
      document.getElementById('rmIntervalRow').style.display = e.target.value === 'interval' ? 'block' : 'none';
    };

    document.getElementById('remModalForm').onsubmit = (e) => {
      e.preventDefault();
      const inputs = Array.from(document.querySelectorAll('.rm-time-input'));
      const collected = inputs.length ? inputs.map((el) => el.value) : timesState;
      const times = Array.from(new Set(collected.filter((t) => /^\d{2}:\d{2}$/.test(t)))).sort();
      const daysOfWeek = Array.from(document.querySelectorAll('.rm-dow-cb:checked')).map((el) => Number(el.value));

      const payload = {
        title: document.getElementById('rmTitle').value.trim(),
        times: times.length ? times : ['09:00'],
        frequency: document.getElementById('rmFreq').value,
        daysOfWeek,
        intervalDays: Number(document.getElementById('rmInterval').value) || 2,
        category: document.getElementById('rmCategory').value,
        color: document.getElementById('rmColor').value,
        notes: document.getElementById('rmNotes').value.trim(),
      };
      if (existing) Store.updateReminder(existing.id, payload);
      else Store.addReminder(payload);
      close();
    };
  };

  const openSyncModal = () => {
    const { sync } = Store.get();
    const sqlSnippet = `create table if not exists public.dayblock_items (
  workspace_id text not null default 'default',
  entity_type text not null,
  id text not null,
  payload jsonb,
  deleted boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (workspace_id, entity_type, id)
);
alter table public.dayblock_items enable row level security;
create policy "Allow anon workspace access" on public.dayblock_items for all using (true) with check (true);
alter publication supabase_realtime add table public.dayblock_items;`;

    openHTML(
      `
      <div class="nb-card-header">
        <div>
          <h3 class="nb-card-title">Real-Time Cloud Sync & Database</h3>
          <div style="font-size:12.5px;color:var(--ink-muted);">Use Supabase (WebSocket Realtime, recommended) or Google Sheets (Apps Script).</div>
        </div>
        <button class="nb-btn nb-btn-icon nb-btn-sm" id="modalCloseBtn">✕</button>
      </div>

      <form id="syncModalForm" style="display:flex;flex-direction:column;gap:12px;">
        <div class="form-grid">
          <div>
            <label class="nb-label">Storage Backend</label>
            <select class="nb-select" id="smProvider">
              <option value="local" ${sync.provider === 'local' ? 'selected' : ''}>Local Browser Only (Zero Setup)</option>
              <option value="supabase" ${sync.provider === 'supabase' ? 'selected' : ''}>Supabase (True Real-Time WebSockets)</option>
              <option value="sheets" ${sync.provider === 'sheets' ? 'selected' : ''}>Google Sheets (Apps Script)</option>
            </select>
          </div>
          <div>
            <label class="nb-label">Workspace Key</label>
            <input class="nb-input" id="smWorkspace" value="${U.esc(sync.workspaceId || 'default')}" placeholder="e.g. ajith-personal" />
          </div>
        </div>

        <div id="smSupabaseBox" style="display:${sync.provider === 'supabase' ? 'block' : 'none'};">
          <div class="form-grid">
            <div>
              <label class="nb-label">Supabase Project URL</label>
              <input class="nb-input" id="smSupaUrl" value="${U.esc(sync.supabaseUrl || '')}" placeholder="https://xyz.supabase.co" />
            </div>
            <div>
              <label class="nb-label">Supabase Anon Public Key</label>
              <input class="nb-input" id="smSupaKey" value="${U.esc(sync.supabaseAnonKey || '')}" placeholder="eyJhbGciOi..." />
            </div>
          </div>
          <div style="margin-top:10px;">
            <div class="nb-label">Step 1: Run this SQL once in Supabase SQL Editor</div>
            <pre class="code-block">${U.esc(sqlSnippet)}</pre>
          </div>
        </div>

        <div id="smSheetsBox" style="display:${sync.provider === 'sheets' ? 'block' : 'none'};">
          <label class="nb-label">Google Apps Script Web App URL</label>
          <input class="nb-input" id="smSheetsUrl" value="${U.esc(sync.sheetsWebhookUrl || '')}" placeholder="https://script.google.com/macros/s/.../exec" />
          <p style="font-size:12px;color:var(--ink-muted);margin:6px 0 0;">
            Deploy <code>google-apps-script/Code.gs</code> inside your Google Sheet as a Web App ("Anyone" access) and paste the URL above. Polls every 12s for live sync.
          </p>
        </div>

        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-top:6px;">
          <button type="button" class="nb-btn nb-btn-yellow nb-btn-sm" id="smPushAllBtn">⬆ Push Local Data to Cloud</button>
          <div style="display:flex;gap:8px;">
            <button type="button" class="nb-btn" id="smCancelBtn">Close</button>
            <button type="submit" class="nb-btn nb-btn-primary">Save & Connect</button>
          </div>
        </div>
      </form>
    `,
      true
    );

    document.getElementById('modalCloseBtn').onclick = close;
    document.getElementById('smCancelBtn').onclick = close;
    document.getElementById('smProvider').onchange = (e) => {
      document.getElementById('smSupabaseBox').style.display = e.target.value === 'supabase' ? 'block' : 'none';
      document.getElementById('smSheetsBox').style.display = e.target.value === 'sheets' ? 'block' : 'none';
    };

    const saveFormValues = () => {
      Store.setSyncConfig({
        provider: document.getElementById('smProvider').value,
        workspaceId: document.getElementById('smWorkspace').value.trim() || 'default',
        supabaseUrl: document.getElementById('smSupaUrl')?.value.trim() || '',
        supabaseAnonKey: document.getElementById('smSupaKey')?.value.trim() || '',
        sheetsWebhookUrl: document.getElementById('smSheetsUrl')?.value.trim() || '',
      });
    };

    document.getElementById('syncModalForm').onsubmit = async (e) => {
      e.preventDefault();
      saveFormValues();
      await window.App.Sync.init();
      close();
      window.App.ReminderEngine.showToast('Sync configuration updated!', 'bg-mint');
    };

    document.getElementById('smPushAllBtn').onclick = async () => {
      saveFormValues();
      await window.App.Sync.init();
      await window.App.Sync.pushAllLocalToCloud();
      window.App.ReminderEngine.showToast('Uploaded local workspace to cloud!', 'bg-green');
    };
  };

  const openSettingsModal = () => {
    const { profile } = Store.get();
    openHTML(`
      <div class="nb-card-header">
        <h3 class="nb-card-title">Workspace Preferences</h3>
        <button class="nb-btn nb-btn-icon nb-btn-sm" id="modalCloseBtn">✕</button>
      </div>
      <form id="settingsForm" style="display:flex;flex-direction:column;gap:12px;">
        <div class="form-grid">
          <div>
            <label class="nb-label">Your Name</label>
            <input class="nb-input" id="pfName" value="${U.esc(profile.name || '')}" />
          </div>
          <div>
            <label class="nb-label">Avatar Initials</label>
            <input class="nb-input" id="pfInit" maxlength="3" value="${U.esc(profile.initials || 'AJ')}" />
          </div>
        </div>
        <label style="display:flex;align-items:center;gap:9px;cursor:pointer;font-weight:700;">
          <input type="checkbox" class="nb-check" id="pfSound" ${profile.soundEnabled ? 'checked' : ''} />
          Play retro audio chime on reminders & completions
        </label>
        <label style="display:flex;align-items:center;gap:9px;cursor:pointer;font-weight:700;">
          <input type="checkbox" class="nb-check" id="pfNotify" ${profile.desktopNotify ? 'checked' : ''} />
          Enable browser desktop notifications
        </label>
        <hr style="border:none;border-top:2px solid var(--ink);margin:4px 0;" />
        <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:space-between;">
          <div style="display:flex;gap:8px;">
            <button type="button" class="nb-btn nb-btn-sm" id="resetSampleBtn">Load Demo Data</button>
            <button type="button" class="nb-btn nb-btn-pink nb-btn-sm" id="clearAllBtn">Start Blank</button>
          </div>
          <button type="submit" class="nb-btn nb-btn-primary">Save</button>
        </div>
      </form>
    `);

    document.getElementById('modalCloseBtn').onclick = close;
    document.getElementById('resetSampleBtn').onclick = () => {
      Store.resetAllData(true);
      close();
      window.App.ReminderEngine.showToast('Demo data restored!', 'bg-yellow');
    };
    document.getElementById('clearAllBtn').onclick = () => {
      if (confirm('Clear all tasks and reminders to start completely fresh?')) {
        Store.resetAllData(false);
        close();
      }
    };
    document.getElementById('settingsForm').onsubmit = async (e) => {
      e.preventDefault();
      const desktopNotify = document.getElementById('pfNotify').checked;
      if (desktopNotify) await U.requestDesktopNotifications();
      Store.setProfile({
        name: document.getElementById('pfName').value.trim() || 'Friend',
        initials: (document.getElementById('pfInit').value.trim() || 'ME').toUpperCase(),
        soundEnabled: document.getElementById('pfSound').checked,
        desktopNotify,
      });
      close();
    };
  };

  return { close, openTodoModal, openReminderModal, openSyncModal, openSettingsModal };
})();

window.App.Bootstrap = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;

  const renderHeaderAndNav = () => {
    const state = Store.get();
    const today = U.getTodayStr();

    // Greeting & live date
    const greetEl = document.getElementById('greetingTitle');
    if (greetEl) greetEl.textContent = `${U.getGreeting()}, ${state.profile.name || 'Friend'}!`;

    const dateLine = document.getElementById('greetingDateLine');
    if (dateLine) {
      dateLine.textContent = `${U.formatHumanDate(state.ui.selectedDate || today)} · ${U.nowTimeHHMM()}`;
    }

    const avatarEl = document.getElementById('avatarProfileBtn');
    if (avatarEl) avatarEl.textContent = state.profile.initials || 'AJ';

    // Sync status pill
    const dot = document.getElementById('syncStatusDot');
    const txt = document.getElementById('syncStatusText');
    if (dot && txt) {
      const { provider, status } = state.sync;
      dot.className = 'status-dot';
      if (status === 'syncing') dot.classList.add('syncing');
      if (status === 'error') dot.classList.add('offline');
      txt.textContent =
        provider === 'local'
          ? 'LOCAL'
          : provider === 'supabase'
          ? status === 'live'
            ? 'SUPABASE LIVE'
            : 'SUPABASE'
          : status === 'live'
          ? 'SHEETS SYNCED'
          : 'SHEETS';
    }

    // Active nav buttons (desktop left rail + mobile bottom bar)
    const activeView = state.ui.activeView || 'dashboard';
    document.querySelectorAll('[data-view]').forEach((btn) => {
      btn.classList.toggle('active', btn.getAttribute('data-view') === activeView);
    });

    // Badges for open today items
    const openTodosToday = state.todos.filter((t) => t.date === today && !t.completed).length;
    const dueRemsToday = state.reminders.filter(
      (r) => U.isReminderDueOnDate(r, today) && !(state.reminderLogs[today] || {})[r.id]
    ).length;

    const bt = document.getElementById('badgeTodos');
    if (bt) {
      bt.textContent = openTodosToday;
      bt.style.display = openTodosToday > 0 ? 'grid' : 'none';
    }
    const br = document.getElementById('badgeReminders');
    if (br) {
      br.textContent = dueRemsToday;
      br.style.display = dueRemsToday > 0 ? 'grid' : 'none';
    }
  };

  const renderAll = () => {
    renderHeaderAndNav();
    const view = Store.get().ui.activeView || 'dashboard';
    const Views = window.App.Views;
    if (view === 'dashboard') Views.Dashboard.render();
    else if (view === 'todos') Views.Todos.render();
    else if (view === 'reminders') Views.Reminders.render();
    else if (view === 'calendar') Views.Calendar.render();
    else if (view === 'toolbox') Views.Toolbox.render();
    window.App.RightPanel.render();
  };

  const bindGlobalEvents = () => {
    document.querySelectorAll('[data-view]').forEach((btn) => {
      btn.onclick = () => Store.setUI({ activeView: btn.getAttribute('data-view') });
    });

    document.getElementById('brandBtn').onclick = () => Store.setUI({ activeView: 'dashboard' });
    document.getElementById('quickNewTodoBtn').onclick = () => window.App.Modals.openTodoModal();
    document.getElementById('quickNewReminderBtn').onclick = () => window.App.Modals.openReminderModal();
    document.getElementById('openSyncBtn').onclick = () => window.App.Modals.openSyncModal();
    document.getElementById('syncStatusPill').onclick = () => window.App.Modals.openSyncModal();
    document.getElementById('openSettingsBtn').onclick = () => window.App.Modals.openSettingsModal();
    document.getElementById('avatarProfileBtn').onclick = () => window.App.Modals.openSettingsModal();

    document.getElementById('jumpTodayBtn').onclick = () => {
      const today = U.getTodayStr();
      Store.setUI({ selectedDate: today, calMonth: today.slice(0, 7) });
    };
    document.getElementById('manualSyncBtn').onclick = () => {
      if (Store.get().sync.provider === 'local') window.App.Modals.openSyncModal();
      else window.App.Sync.pullAll();
    };
    document.getElementById('testChimeBtn').onclick = async () => {
      const perm = await U.requestDesktopNotifications();
      if (perm === 'granted') Store.setProfile({ desktopNotify: true });
      window.App.ReminderEngine.triggerTestAlarm();
    };

    const searchInput = document.getElementById('globalSearch');
    searchInput.oninput = (e) => Store.setUI({ searchQuery: e.target.value });

    // Mobile right panel drawer toggle
    const rightPanel = document.getElementById('rightPanel');
    document.getElementById('toggleRightPanelBtn').onclick = () => rightPanel.classList.add('open');
    document.getElementById('closeRightPanelBtn').onclick = () => rightPanel.classList.remove('open');

    // Modal backdrop click to close
    document.getElementById('modalBackdrop').onclick = (e) => {
      if (e.target.id === 'modalBackdrop') window.App.Modals.close();
    };

    // Keyboard shortcuts (ignored while typing in inputs)
    document.addEventListener('keydown', (e) => {
      const tag = document.activeElement?.tagName;
      if (e.key === 'Escape') {
        window.App.Modals.close();
        rightPanel.classList.remove('open');
        return;
      }
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
      if (e.key === '/') {
        e.preventDefault();
        searchInput.focus();
      } else if (e.key.toLowerCase() === 'n') {
        e.preventDefault();
        window.App.Modals.openTodoModal();
      } else if (e.key.toLowerCase() === 'r') {
        e.preventDefault();
        window.App.Modals.openReminderModal();
      } else if (e.key.toLowerCase() === 't') {
        const today = U.getTodayStr();
        Store.setUI({ selectedDate: today, calMonth: today.slice(0, 7) });
      }
    });
  };

  const init = () => {
    bindGlobalEvents();
    Store.subscribe(renderAll);
    renderAll();
    window.App.ReminderEngine.start();
    window.App.Sync.init();
    // Refresh header clock every 30s
    setInterval(renderHeaderAndNav, 30000);
  };

  return { init };
})();

document.addEventListener('DOMContentLoaded', () => {
  window.App.Bootstrap.init();
});
