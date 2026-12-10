/* ==========================================================================
   DAILY REMINDERS & HABIT STREAK ENGINE VIEW
   ========================================================================== */
window.App = window.App || {};
window.App.Views = window.App.Views || {};

window.App.Views.Reminders = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;

  const freqLabel = (r) => {
    if (r.frequency === 'daily') return 'Every Day';
    if (r.frequency === 'weekdays') return 'Mon – Fri';
    if (r.frequency === 'weekends') return 'Sat & Sun';
    if (r.frequency === 'interval') return `Every ${r.intervalDays || 2} days`;
    if (r.frequency === 'custom') {
      const names = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
      return (r.daysOfWeek || []).map((d) => names[d]).join(', ') || 'Custom';
    }
    return 'Every Day';
  };

  const render = () => {
    const state = Store.get();
    const today = U.getTodayStr();
    const selectedDate = state.ui.selectedDate || today;
    const query = (state.ui.searchQuery || '').trim().toLowerCase();

    const reminders = state.reminders.filter(
      (r) => !query || r.title.toLowerCase().includes(query) || (r.category || '').toLowerCase().includes(query)
    );
    const dayLogs = state.reminderLogs[selectedDate] || {};
    const dueForDate = reminders.filter((r) => U.isReminderDueOnDate(r, selectedDate));
    const doneForDate = dueForDate.filter((r) => dayLogs[r.id]).length;

    // 14-day heatmap columns
    const heatDates = [];
    for (let i = 13; i >= 0; i--) heatDates.push(U.addDays(today, -i));

    const container = document.getElementById('viewContainer');
    container.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;margin-bottom:16px;">
        <h2 class="section-heading">
          EVERYDAY REMINDERS <span class="highlight-mark">${reminders.length}</span>
        </h2>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button class="nb-btn nb-btn-sm" id="enableDesktopNotifyBtn">🔔 Test & Enable Alerts</button>
          <button class="nb-btn nb-btn-mint" id="addReminderViewBtn">+ New Daily Reminder</button>
        </div>
      </div>

      <!-- TODAY / SELECTED DATE CHECKLIST -->
      <div class="nb-card" style="margin-bottom:16px;">
        <div class="nb-card-header">
          <div>
            <h3 class="nb-card-title">Check-Off for ${selectedDate === today ? 'Today' : U.formatHumanDate(selectedDate)}</h3>
            <div style="font-size:12.5px;color:var(--ink-muted);">
              ${doneForDate} of ${dueForDate.length} scheduled daily habits completed
            </div>
          </div>
          <span class="tag-badge bg-green">${dueForDate.length ? Math.round((doneForDate / dueForDate.length) * 100) : 0}% DONE</span>
        </div>

        <div style="display:flex;flex-direction:column;gap:9px;">
          ${
            reminders.length === 0
              ? `<div style="padding:20px;text-align:center;border:2px dashed var(--ink);border-radius:10px;">
                  No daily reminders yet. Add habits you never want to forget!
                </div>`
              : reminders
                  .map((r) => {
                    const isDue = U.isReminderDueOnDate(r, selectedDate);
                    const done = Boolean(dayLogs[r.id]);
                    const { current, best } = U.computeReminderStreak(r, state.reminderLogs);
                    return `
                      <div class="item-row ${done ? 'completed' : ''}" style="${!r.active ? 'opacity:0.55;' : ''}">
                        <div class="item-main">
                          <input type="checkbox" class="nb-check" ${done ? 'checked' : ''} ${!isDue ? 'disabled' : ''} data-rem-check="${r.id}" />
                          <div>
                            <div class="item-title">${U.esc(r.title)} ${!r.active ? '<span class="tag-badge bg-pink">PAUSED</span>' : ''}</div>
                            ${r.notes ? `<div style="font-size:12.5px;color:var(--ink-muted);margin-top:2px;">${U.esc(r.notes)}</div>` : ''}
                            <div class="item-meta">
                              <span class="tag-badge ${U.getColorClass(r.color)}">${U.esc(r.category)}</span>
                              <span class="tag-badge bg-cream">⏰ ${(r.times || []).join(', ')}</span>
                              <span>↻ ${U.esc(freqLabel(r))}</span>
                              <span class="tag-badge bg-yellow">🔥 ${current}d (Best ${best}d)</span>
                            </div>
                          </div>
                        </div>
                        <div class="item-actions">
                          <button class="nb-btn nb-btn-sm" data-rem-toggle-active="${r.id}">${r.active ? 'Pause' : 'Resume'}</button>
                          <button class="nb-btn nb-btn-icon nb-btn-sm" data-rem-edit="${r.id}" title="Edit">✎</button>
                          <button class="nb-btn nb-btn-icon nb-btn-sm bg-pink" data-rem-del="${r.id}" title="Delete">✕</button>
                        </div>
                      </div>
                    `;
                  })
                  .join('')
          }
        </div>
      </div>

      <!-- 14-DAY HABIT CONSISTENCY HEATMAP -->
      <div class="nb-card">
        <div class="nb-card-header">
          <div>
            <h3 class="nb-card-title">14-Day Consistency Matrix</h3>
            <div style="font-size:12px;color:var(--ink-muted);">Click any square to backfill or correct past completion history.</div>
          </div>
          <span class="tag-badge bg-lavender">HISTORY</span>
        </div>

        <div style="overflow-x:auto;">
          <table class="heatmap-table">
            <thead>
              <tr>
                <th style="min-width:170px;">Daily Reminder</th>
                ${heatDates
                  .map((d) => `<th style="text-align:center;">${d.slice(8)}</th>`)
                  .join('')}
                <th style="text-align:right;">Streak</th>
              </tr>
            </thead>
            <tbody>
              ${reminders
                .map((r) => {
                  const { current } = U.computeReminderStreak(r, state.reminderLogs);
                  return `
                    <tr>
                      <td style="font-weight:700;">${U.esc(r.title)}</td>
                      ${heatDates
                        .map((d) => {
                          const due = U.isReminderDueOnDate(r, d);
                          const done = Boolean(state.reminderLogs[d]?.[r.id]);
                          const cls = !due ? 'na' : done ? 'done' : 'miss';
                          return `<td style="text-align:center;">
                            <button class="heat-cell ${cls}" title="${d}" ${!due ? 'disabled' : ''} data-heat-rem="${r.id}" data-heat-date="${d}">
                              ${done ? '✓' : ''}
                            </button>
                          </td>`;
                        })
                        .join('')}
                      <td style="text-align:right;font-family:var(--font-display);font-weight:800;">${current}d</td>
                    </tr>
                  `;
                })
                .join('')}
            </tbody>
          </table>
        </div>
      </div>
    `;

    container.querySelector('#addReminderViewBtn').onclick = () => window.App.Modals.openReminderModal();
    container.querySelector('#enableDesktopNotifyBtn').onclick = async () => {
      const perm = await U.requestDesktopNotifications();
      if (perm === 'granted') Store.setProfile({ desktopNotify: true });
      window.App.ReminderEngine.triggerTestAlarm();
    };

    container.querySelectorAll('[data-rem-check]').forEach((cb) => {
      cb.onchange = () => Store.toggleReminderLog(cb.getAttribute('data-rem-check'), selectedDate);
    });
    container.querySelectorAll('[data-rem-toggle-active]').forEach((btn) => {
      btn.onclick = () => {
        const id = btn.getAttribute('data-rem-toggle-active');
        const rem = Store.get().reminders.find((x) => x.id === id);
        if (rem) Store.updateReminder(id, { active: !rem.active });
      };
    });
    container.querySelectorAll('[data-rem-edit]').forEach((btn) => {
      btn.onclick = () => window.App.Modals.openReminderModal(btn.getAttribute('data-rem-edit'));
    });
    container.querySelectorAll('[data-rem-del]').forEach((btn) => {
      btn.onclick = () => Store.deleteReminder(btn.getAttribute('data-rem-del'));
    });
    container.querySelectorAll('[data-heat-rem]').forEach((btn) => {
      btn.onclick = () => {
        Store.toggleReminderLog(btn.getAttribute('data-heat-rem'), btn.getAttribute('data-heat-date'));
      };
    });
  };

  return { render };
})();
