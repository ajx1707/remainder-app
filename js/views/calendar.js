/* ==========================================================================
   CALENDAR VIEW (Inspect Past History + Plan Ahead Into Future Dates)
   ========================================================================== */
window.App = window.App || {};
window.App.Views = window.App.Views || {};

window.App.Views.Calendar = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;
  let calMode = 'month'; // 'month' | 'week'

  const getWeekDates = (anchorDateStr) => {
    const dt = U.parseDate(anchorDateStr);
    const start = new Date(dt);
    start.setDate(dt.getDate() - dt.getDay()); // Sunday
    const list = [];
    for (let i = 0; i < 7; i++) {
      const d = new Date(start);
      d.setDate(start.getDate() + i);
      list.push(U.toDateStr(d));
    }
    return list;
  };

  const render = () => {
    const state = Store.get();
    const today = U.getTodayStr();
    const selectedDate = state.ui.selectedDate || today;
    const monthStr = state.ui.calMonth || selectedDate.slice(0, 7);
    const [year, month] = monthStr.split('-').map(Number);

    const firstOfMonth = new Date(year, month - 1, 1);
    const monthLabel = firstOfMonth.toLocaleDateString(undefined, { month: 'long', year: 'numeric' });
    const startDow = firstOfMonth.getDay();
    const daysInMonth = new Date(year, month, 0).getDate();
    const prevMonthDays = new Date(year, month - 1, 0).getDate();

    const cells = [];
    for (let i = startDow - 1; i >= 0; i--) {
      const dt = new Date(year, month - 2, prevMonthDays - i);
      cells.push({ dateStr: U.toDateStr(dt), dayNum: dt.getDate(), other: true });
    }
    for (let d = 1; d <= daysInMonth; d++) {
      cells.push({ dateStr: `${year}-${U.pad2(month)}-${U.pad2(d)}`, dayNum: d, other: false });
    }
    const rem = cells.length % 7;
    if (rem !== 0) {
      for (let d = 1; d <= 7 - rem; d++) {
        const dt = new Date(year, month, d);
        cells.push({ dateStr: U.toDateStr(dt), dayNum: d, other: true });
      }
    }

    // Selected Day Inspector Summary
    const dayTodos = state.todos.filter((t) => t.date === selectedDate);
    const dueRems = state.reminders.filter((r) => U.isReminderDueOnDate(r, selectedDate));
    const dayLogs = state.reminderLogs[selectedDate] || {};
    const dayFocus = state.focusSessions
      .filter((f) => f.date === selectedDate)
      .reduce((s, f) => s + (Number(f.minutes) || 0), 0);
    const dayNote = state.dailyNotes[selectedDate] || {};

    const dows = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    const isPast = selectedDate < today;
    const isFuture = selectedDate > today;

    const container = document.getElementById('viewContainer');
    container.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;margin-bottom:16px;">
        <h2 class="section-heading">
          CALENDAR & TIME TRAVEL <span class="highlight-mark">${U.esc(monthLabel)}</span>
        </h2>

        <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
          <div class="tab-group">
            <button class="tab-btn ${calMode === 'month' ? 'active' : ''}" data-cal-mode="month">Month</button>
            <button class="tab-btn ${calMode === 'week' ? 'active' : ''}" data-cal-mode="week">Week</button>
          </div>
          <button class="nb-btn nb-btn-sm" id="bigCalPrev">‹ Prev</button>
          <button class="nb-btn nb-btn-yellow nb-btn-sm" id="bigCalToday">Today</button>
          <button class="nb-btn nb-btn-sm" id="bigCalNext">Next ›</button>
          <button class="nb-btn nb-btn-primary nb-btn-sm" id="calPlanTodoBtn">+ Plan To-Do on ${U.formatShortDate(selectedDate)}</button>
        </div>
      </div>

      ${
        calMode === 'week'
          ? `<div class="nb-card" style="margin-bottom:16px;padding:14px;">
              <div class="cal-week-list">
                ${getWeekDates(selectedDate)
                  .map((dateStr) => {
                    const dt = U.parseDate(dateStr);
                    const dayName = dt.toLocaleDateString(undefined, { weekday: 'short' });
                    const dayLabel = dt.toLocaleDateString(undefined, { month: 'short', day: 'numeric' });
                    const todos = state.todos.filter((t) => t.date === dateStr);
                    const remsDue = state.reminders.filter((r) => U.isReminderDueOnDate(r, dateStr));
                    const remsDone = remsDue.filter((r) => state.reminderLogs[dateStr]?.[r.id]).length;
                    const cls = [
                      'cal-week-row',
                      dateStr === today ? 'is-today' : '',
                      dateStr === selectedDate ? 'is-selected' : '',
                    ]
                      .filter(Boolean)
                      .join(' ');
                    return `
                      <div class="${cls}" data-big-date="${dateStr}">
                        <div>
                          <div style="font-family:var(--font-display);font-weight:800;font-size:13px;text-transform:uppercase;">${dayName} · ${dayLabel}</div>
                          ${
                            remsDue.length
                              ? `<span class="tag-badge ${remsDone === remsDue.length ? 'bg-green' : 'bg-cream'}" style="margin-top:4px;">🔔 ${remsDone}/${remsDue.length}</span>`
                              : ''
                          }
                        </div>
                        <div style="display:flex;flex-wrap:wrap;gap:6px;align-items:center;">
                          ${
                            todos.length === 0
                              ? `<span style="font-size:12.5px;color:var(--ink-muted);">No To-Dos planned</span>`
                              : todos
                                  .map(
                                    (t) =>
                                      `<span class="tag-badge ${U.getColorClass(t.color)}" style="${
                                        t.completed ? 'text-decoration:line-through;opacity:0.65;' : ''
                                      }">${t.startTime ? `${U.esc(t.startTime)} ` : ''}${U.esc(t.title)}</span>`
                                  )
                                  .join('')
                          }
                        </div>
                      </div>
                    `;
                  })
                  .join('')}
              </div>
            </div>`
          : `<div class="nb-card" style="margin-bottom:16px;padding:12px;">
              <div style="display:grid;grid-template-columns:repeat(7,1fr);gap:5px;margin-bottom:8px;">
                ${dows
                  .map(
                    (d) =>
                      `<div style="font-family:var(--font-display);font-weight:800;font-size:11.5px;text-transform:uppercase;text-align:center;">${d}</div>`
                  )
                  .join('')}
              </div>
              <div class="big-cal-grid">
                ${cells
                  .map((c) => {
                    const todos = state.todos.filter((t) => t.date === c.dateStr);
                    const doneCount = todos.filter((t) => t.completed).length;
                    const remsDue = state.reminders.filter((r) => U.isReminderDueOnDate(r, c.dateStr));
                    const remsDone = remsDue.filter((r) => state.reminderLogs[c.dateStr]?.[r.id]).length;
                    const cls = [
                      'big-cal-cell',
                      c.other ? 'other-month' : '',
                      c.dateStr === today ? 'is-today' : '',
                      c.dateStr === selectedDate ? 'is-selected' : '',
                    ]
                      .filter(Boolean)
                      .join(' ');
                    return `
                      <div class="${cls}" data-big-date="${c.dateStr}">
                        <div class="cal-cell-head">
                          <span style="font-family:var(--font-display);font-weight:800;font-size:13px;">${c.dayNum}</span>
                          ${
                            remsDue.length
                              ? `<span class="cal-rem-pill" style="background:${
                                  remsDone === remsDue.length && remsDue.length > 0 ? 'var(--pastel-green)' : 'var(--bg-surface-alt)'
                                };">${remsDone}/${remsDue.length}</span>`
                              : ''
                          }
                        </div>
                        ${todos
                          .slice(0, 2)
                          .map(
                            (t) =>
                              `<div class="cal-chip ${U.getColorClass(t.color)}" style="${
                                t.completed ? 'text-decoration:line-through;opacity:0.65;' : ''
                              }">${U.esc(t.title)}</div>`
                          )
                          .join('')}
                        ${
                          todos.length > 2
                            ? `<div class="cal-more-label">+${todos.length - 2} more (${doneCount}/${todos.length})</div>`
                            : ''
                        }
                        <div class="cal-mobile-dots">
                          ${todos
                            .slice(0, 3)
                            .map((t) => `<span class="cal-mobile-dot ${U.getColorClass(t.color)}"></span>`)
                            .join('')}
                          ${
                            remsDue.length && remsDone === remsDue.length
                              ? `<span class="cal-mobile-dot bg-green" title="All habits done"></span>`
                              : ''
                          }
                        </div>
                      </div>
                    `;
                  })
                  .join('')}
              </div>
            </div>`
      }

      <!-- DAY INSPECTOR (History or Future Planning) -->
      <div class="nb-card">
        <div class="nb-card-header">
          <div>
            <h3 class="nb-card-title">
              ${isPast ? '📜 Historical Log' : isFuture ? '🗓️ Future Plan' : '⚡ Today Snapshot'} · ${U.formatHumanDate(selectedDate)}
            </h3>
            <div style="font-size:12.5px;color:var(--ink-muted);">
              Focus logged: <strong>${U.formatDurationMin(dayFocus)}</strong>
              ${dayNote.mood ? ` · Mood: <strong>${U.esc(dayNote.mood.toUpperCase())}</strong>` : ''}
            </div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button class="nb-btn nb-btn-sm nb-btn-lavender" id="applyBlueprintCalBtn">Apply Routine Blueprint</button>
            <button class="nb-btn nb-btn-sm nb-btn-yellow" id="inspectorAddBtn">+ Add To-Do</button>
          </div>
        </div>

        <div class="two-col-grid">
          <div>
            <div class="nb-label">To-Dos for ${U.formatShortDate(selectedDate)} (${dayTodos.filter((t) => t.completed).length}/${dayTodos.length})</div>
            <div style="display:flex;flex-direction:column;gap:8px;">
              ${
                dayTodos.length === 0
                  ? `<div style="padding:14px;border:1.5px dashed var(--ink);border-radius:8px;color:var(--ink-muted);">No To-Dos planned for this date.</div>`
                  : dayTodos
                      .map(
                        (t) => `
                      <div class="item-row ${t.completed ? 'completed' : ''}">
                        <div class="item-main">
                          <input type="checkbox" class="nb-check" ${t.completed ? 'checked' : ''} data-cal-todo="${t.id}" />
                          <div>
                            <div class="item-title">${U.esc(t.title)}</div>
                            <div class="item-meta">
                              <span class="tag-badge ${U.getColorClass(t.color)}">${U.esc(t.category)}</span>
                              ${t.startTime ? `<span>🕒 ${U.esc(t.startTime)}</span>` : ''}
                            </div>
                          </div>
                        </div>
                        <button class="nb-btn nb-btn-icon nb-btn-sm" data-cal-edit="${t.id}">✎</button>
                      </div>`
                      )
                      .join('')
              }
            </div>
          </div>

          <div>
            <div class="nb-label">Daily Reminders Due (${dueRems.filter((r) => dayLogs[r.id]).length}/${dueRems.length})</div>
            <div style="display:flex;flex-direction:column;gap:8px;">
              ${
                dueRems.length === 0
                  ? `<div style="padding:14px;border:1.5px dashed var(--ink);border-radius:8px;color:var(--ink-muted);">No reminders due on this date.</div>`
                  : dueRems
                      .map((r) => {
                        const done = Boolean(dayLogs[r.id]);
                        return `
                          <div class="item-row ${done ? 'completed' : ''}">
                            <div class="item-main">
                              <input type="checkbox" class="nb-check" ${done ? 'checked' : ''} data-cal-rem="${r.id}" />
                              <div>
                                <div class="item-title">${U.esc(r.title)}</div>
                                <div class="item-meta"><span>⏰ ${(r.times || []).join(', ')}</span></div>
                              </div>
                            </div>
                          </div>`;
                      })
                      .join('')
              }
            </div>
            ${
              dayNote.win || dayNote.brainDump
                ? `<div style="margin-top:12px;padding:10px 12px;background:var(--bg-surface-alt);border:var(--border);border-radius:8px;font-size:12.5px;">
                    ${dayNote.win ? `<div><strong>Daily Win:</strong> ${U.esc(dayNote.win)}</div>` : ''}
                    ${dayNote.brainDump ? `<div style="margin-top:4px;white-space:pre-line;"><strong>Notes:</strong>\n${U.esc(dayNote.brainDump)}</div>` : ''}
                  </div>`
                : ''
            }
          </div>
        </div>
      </div>
    `;

    container.querySelectorAll('[data-cal-mode]').forEach((btn) => {
      btn.onclick = () => {
        calMode = btn.getAttribute('data-cal-mode');
        render();
      };
    });
    container.querySelector('#bigCalPrev').onclick = () => {
      if (calMode === 'week') {
        const prev = U.addDays(selectedDate, -7);
        Store.setUI({ selectedDate: prev, calMonth: prev.slice(0, 7) });
      } else {
        const d = new Date(year, month - 2, 1);
        Store.setUI({ calMonth: `${d.getFullYear()}-${U.pad2(d.getMonth() + 1)}` });
      }
    };
    container.querySelector('#bigCalNext').onclick = () => {
      if (calMode === 'week') {
        const next = U.addDays(selectedDate, 7);
        Store.setUI({ selectedDate: next, calMonth: next.slice(0, 7) });
      } else {
        const d = new Date(year, month, 1);
        Store.setUI({ calMonth: `${d.getFullYear()}-${U.pad2(d.getMonth() + 1)}` });
      }
    };
    container.querySelector('#bigCalToday').onclick = () => {
      Store.setUI({ selectedDate: today, calMonth: today.slice(0, 7) });
    };
    container.querySelector('#calPlanTodoBtn').onclick = () => window.App.Modals.openTodoModal(null, selectedDate);
    container.querySelector('#inspectorAddBtn').onclick = () => window.App.Modals.openTodoModal(null, selectedDate);
    container.querySelector('#applyBlueprintCalBtn').onclick = () => {
      Store.setUI({ activeView: 'toolbox', activeTool: 'templates' });
    };

    container.querySelectorAll('[data-big-date]').forEach((cell) => {
      cell.onclick = () => {
        const picked = cell.getAttribute('data-big-date');
        Store.setUI({ selectedDate: picked, calMonth: picked.slice(0, 7) });
      };
    });
    container.querySelectorAll('[data-cal-todo]').forEach((cb) => {
      cb.onchange = () => Store.toggleTodo(cb.getAttribute('data-cal-todo'));
    });
    container.querySelectorAll('[data-cal-edit]').forEach((btn) => {
      btn.onclick = () => window.App.Modals.openTodoModal(btn.getAttribute('data-cal-edit'));
    });
    container.querySelectorAll('[data-cal-rem]').forEach((cb) => {
      cb.onchange = () => Store.toggleReminderLog(cb.getAttribute('data-cal-rem'), selectedDate);
    });
  };

  return { render };
})();
