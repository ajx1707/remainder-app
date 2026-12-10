/* ==========================================================================
   DASHBOARD VIEW (Matches Screenshot 1 + Pastel Neo-Brutalist Cards)
   ========================================================================== */
window.App = window.App || {};
window.App.Views = window.App.Views || {};

window.App.Views.Dashboard = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;

  const buildLast7DaysData = (state, today) => {
    const days = [];
    for (let i = 6; i >= 0; i--) {
      const d = U.addDays(today, -i);
      const dayTodos = state.todos.filter((t) => t.date === d);
      const todoDone = dayTodos.filter((t) => t.completed).length;
      const todoPct = dayTodos.length ? Math.round((todoDone / dayTodos.length) * 100) : 0;

      const dueRems = state.reminders.filter((r) => U.isReminderDueOnDate(r, d));
      const logs = state.reminderLogs[d] || {};
      const remDone = dueRems.filter((r) => logs[r.id]).length;
      const remPct = dueRems.length ? Math.round((remDone / dueRems.length) * 100) : 0;

      days.push({
        date: d,
        label: U.formatShortDate(d),
        todoDone,
        todoTotal: dayTodos.length,
        todoPct,
        remDone,
        remTotal: dueRems.length,
        remPct,
      });
    }
    return days;
  };

  const renderChartSVG = (days) => {
    const W = 540;
    const H = 175;
    const padL = 34;
    const padR = 16;
    const padT = 16;
    const padB = 28;
    const innerW = W - padL - padR;
    const innerH = H - padT - padB;

    const xAt = (idx) => padL + (idx / Math.max(1, days.length - 1)) * innerW;
    const yAt = (pct) => padT + innerH - (Math.min(100, Math.max(0, pct)) / 100) * innerH;

    const todoPts = days.map((d, i) => `${xAt(i)},${yAt(d.todoPct)}`).join(' ');
    const remPts = days.map((d, i) => `${xAt(i)},${yAt(d.remPct)}`).join(' ');

    const yGrid = [0, 50, 100]
      .map((v) => {
        const y = yAt(v);
        return `
          <line x1="${padL}" y1="${y}" x2="${W - padR}" y2="${y}" stroke="rgba(23,23,23,0.12)" stroke-dasharray="4 4"/>
          <text x="${padL - 8}" y="${y + 4}" text-anchor="end" font-size="10" font-family="Space Grotesk, sans-serif" font-weight="700" fill="#52504A">${v}%</text>
        `;
      })
      .join('');

    const xLabels = days
      .map(
        (d, i) =>
          `<text x="${xAt(i)}" y="${H - 6}" text-anchor="middle" font-size="10" font-family="Space Grotesk, sans-serif" font-weight="700" fill="#52504A">${U.esc(d.label)}</text>`
      )
      .join('');

    const dots = days
      .map(
        (d, i) => `
        <circle cx="${xAt(i)}" cy="${yAt(d.todoPct)}" r="5" fill="#C7B5F5" stroke="#171717" stroke-width="2"
          data-chart-idx="${i}" class="chart-dot"/>
        <circle cx="${xAt(i)}" cy="${yAt(d.remPct)}" r="5" fill="#A8F078" stroke="#171717" stroke-width="2"
          data-chart-idx="${i}" class="chart-dot"/>
      `
      )
      .join('');

    return `
      <svg viewBox="0 0 ${W} ${H}" style="width:100%;height:100%;overflow:visible;">
        ${yGrid}
        ${xLabels}
        <polyline fill="none" stroke="#8F6FE8" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" points="${todoPts}"/>
        <polyline fill="none" stroke="#42B834" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" points="${remPts}"/>
        ${dots}
      </svg>
    `;
  };

  const render = () => {
    const state = Store.get();
    const today = U.getTodayStr();
    const selectedDate = state.ui.selectedDate || today;
    const query = (state.ui.searchQuery || '').trim().toLowerCase();

    const dayTodos = state.todos.filter((t) => t.date === selectedDate);
    const doneTodos = dayTodos.filter((t) => t.completed).length;

    const dueRems = state.reminders.filter((r) => U.isReminderDueOnDate(r, selectedDate));
    const dayLogs = state.reminderLogs[selectedDate] || {};
    const doneRems = dueRems.filter((r) => dayLogs[r.id]).length;

    // Best active streak across reminders
    let topStreak = 0;
    let topHabitName = 'Start a habit';
    state.reminders.forEach((r) => {
      const { current } = U.computeReminderStreak(r, state.reminderLogs);
      if (current >= topStreak) {
        topStreak = current;
        topHabitName = r.title;
      }
    });

    const todayFocusMins = state.focusSessions
      .filter((f) => f.date === selectedDate)
      .reduce((acc, f) => acc + (Number(f.minutes) || 0), 0);
    const todayFocusSessions = state.focusSessions.filter((f) => f.date === selectedDate).length;

    const rolloverCount = state.todos.filter((t) => !t.completed && t.date < today).length;
    const days7 = buildLast7DaysData(state, today);
    const avgScore = Math.round(
      days7.reduce((s, d) => s + (d.todoPct + d.remPct) / 2, 0) / days7.length
    );

    const visibleTodos = dayTodos.filter((t) => !query || t.title.toLowerCase().includes(query));
    const visibleRems = dueRems.filter((r) => !query || r.title.toLowerCase().includes(query));

    const container = document.getElementById('viewContainer');
    container.innerHTML = `
      <!-- 1. FOUR PASTEL KPI CARDS (Screenshot 1) -->
      <div class="kpi-grid">
        <div class="kpi-card bg-yellow" data-nav="todos">
          <div class="kpi-top">
            <div class="icon-badge">
              <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="#171717" stroke-width="2.4"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
            </div>
            <span class="tag-badge bg-cream">${dayTodos.length ? Math.round((doneTodos / dayTodos.length) * 100) : 0}%</span>
          </div>
          <div>
            <div class="kpi-value">${doneTodos}/${dayTodos.length}</div>
            <div class="kpi-label">To-Dos for ${selectedDate === today ? 'Today' : U.formatShortDate(selectedDate)}</div>
          </div>
        </div>

        <div class="kpi-card bg-cream" data-nav="reminders">
          <div class="kpi-top">
            <div class="icon-badge bg-mint">
              <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="#171717" stroke-width="2.4"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
            </div>
            <span class="tag-badge bg-mint">EVERYDAY</span>
          </div>
          <div>
            <div class="kpi-value">${doneRems}/${dueRems.length}</div>
            <div class="kpi-label">Daily Reminders Checked</div>
          </div>
        </div>

        <div class="kpi-card bg-green" data-nav="reminders">
          <div class="kpi-top">
            <div class="icon-badge">
              <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="#171717" stroke-width="2.4"><path d="M12 2c1 4-2 6-2 10a4 4 0 0 0 8 0c0-3-2-5-2-8 2 2 4 5 4 8a8 8 0 1 1-16 0c0-4 3-7 8-10z"/></svg>
            </div>
            <span class="tag-badge bg-cream">STREAK</span>
          </div>
          <div>
            <div class="kpi-value">${topStreak} Days</div>
            <div class="kpi-label" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${U.esc(topHabitName)}</div>
          </div>
        </div>

        <div class="kpi-card bg-lavender" data-nav="toolbox">
          <div class="kpi-top">
            <div class="icon-badge">
              <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="#171717" stroke-width="2.4"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
            </div>
            <span class="tag-badge bg-cream">${todayFocusSessions} SESS</span>
          </div>
          <div>
            <div class="kpi-value">${U.formatDurationMin(todayFocusMins)}</div>
            <div class="kpi-label">Deep Focus Logged</div>
          </div>
        </div>
      </div>

      <!-- 2. MIDDLE SPLIT: STACKED METRICS + 7-DAY PULSE CHART (Screenshot 1) -->
      <div class="dash-middle-grid" style="margin-top:16px;">
        <div class="stacked-mini-col">
          <div class="nb-card interactive" style="display:flex;flex-direction:column;justify-content:space-between;gap:10px;">
            <div style="display:flex;justify-content:space-between;align-items:center;">
              <span class="nb-card-title">7-Day Score</span>
              <span class="tag-badge bg-green">${avgScore}%</span>
            </div>
            <div style="font-family:var(--font-display);font-size:32px;font-weight:800;line-height:1;">${avgScore}%</div>
            <div class="nb-progress">
              <div class="nb-progress-fill" style="width:${avgScore}%;"></div>
            </div>
          </div>

          <div class="nb-card interactive ${rolloverCount > 0 ? 'bg-pink' : 'bg-cream'}" style="display:flex;flex-direction:column;justify-content:space-between;gap:10px;">
            <div style="display:flex;justify-content:space-between;align-items:center;">
              <span class="nb-card-title">Overdue Tasks</span>
              <span class="tag-badge bg-cream">${rolloverCount > 0 ? 'ACTION' : 'CLEAR'}</span>
            </div>
            <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
              <div style="font-family:var(--font-display);font-size:32px;font-weight:800;line-height:1;">${rolloverCount}</div>
              ${
                rolloverCount > 0
                  ? `<button class="nb-btn nb-btn-sm nb-btn-yellow" id="dashRolloverBtn">Move to Today</button>`
                  : `<span style="font-size:12px;font-weight:700;">All caught up!</span>`
              }
            </div>
          </div>
        </div>

        <div class="nb-card">
          <div class="nb-card-header">
            <div>
              <h3 class="nb-card-title">Productivity Pulse</h3>
              <div style="font-size:12px;color:var(--ink-muted);">Last 7 days: To-Dos vs Daily Reminders</div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <span class="tag-badge bg-lavender">● To-Dos %</span>
              <span class="tag-badge bg-green">● Reminders %</span>
            </div>
          </div>
          <div class="chart-wrap" id="pulseChartWrap">
            ${renderChartSVG(days7)}
            <div class="chart-tooltip" id="pulseChartTip"></div>
          </div>
        </div>
      </div>

      <!-- 3. QUICK CAPTURE BAR -->
      <form class="nb-card pattern-stripes" id="dashQuickCaptureForm" style="margin-top:16px;padding:14px 16px;">
        <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center;">
          <select class="nb-select" id="qcType" style="width:auto;min-width:140px;font-weight:700;">
            <option value="todo">Daily To-Do (${selectedDate === today ? 'Today' : U.formatShortDate(selectedDate)})</option>
            <option value="reminder">Everyday Reminder</option>
          </select>
          <input class="nb-input" id="qcTitle" type="text" placeholder="Quick add a task or recurring daily reminder..." style="flex:1;min-width:200px;" required />
          <input class="nb-input" id="qcTime" type="time" value="09:00" style="width:120px;" title="Time / Reminder Alert Time" />
          <button type="submit" class="nb-btn nb-btn-primary">Add Item</button>
        </div>
      </form>

      <!-- 4. BOTTOM SPLIT: TODAY'S TO-DOS + EVERYDAY REMINDERS -->
      <div class="two-col-grid" style="margin-top:16px;">
        <div class="nb-card">
          <div class="nb-card-header">
            <h3 class="nb-card-title">To-Dos · ${selectedDate === today ? 'Today' : U.formatShortDate(selectedDate)}</h3>
            <button class="nb-btn nb-btn-sm nb-btn-yellow" data-nav="todos">View All</button>
          </div>
          <div style="display:flex;flex-direction:column;gap:9px;">
            ${
              visibleTodos.length === 0
                ? `<div style="padding:18px;text-align:center;color:var(--ink-muted);border:2px dashed var(--ink);border-radius:10px;">
                    No To-Dos for this date yet. Add one above or apply a Routine Blueprint!
                  </div>`
                : visibleTodos
                    .map(
                      (t) => `
                  <div class="item-row ${t.completed ? 'completed' : ''}">
                    <div class="item-main">
                      <input type="checkbox" class="nb-check" ${t.completed ? 'checked' : ''} data-toggle-todo="${t.id}" />
                      <div>
                        <div class="item-title">${U.esc(t.title)}</div>
                        <div class="item-meta">
                          <span class="tag-badge ${U.getColorClass(t.color)}">${U.esc(t.category)}</span>
                          ${t.startTime ? `<span>🕒 ${U.esc(t.startTime)}${t.endTime ? `–${U.esc(t.endTime)}` : ''}</span>` : ''}
                          <span class="tag-badge">${U.esc(t.priority)}</span>
                        </div>
                      </div>
                    </div>
                    <button class="nb-btn nb-btn-icon nb-btn-sm" data-edit-todo="${t.id}" title="Edit">✎</button>
                  </div>`
                    )
                    .join('')
            }
          </div>
        </div>

        <div class="nb-card">
          <div class="nb-card-header">
            <h3 class="nb-card-title">Daily Reminders (${doneRems}/${dueRems.length})</h3>
            <button class="nb-btn nb-btn-sm nb-btn-mint" data-nav="reminders">Manage</button>
          </div>
          <div style="display:flex;flex-direction:column;gap:9px;">
            ${
              visibleRems.length === 0
                ? `<div style="padding:18px;text-align:center;color:var(--ink-muted);border:2px dashed var(--ink);border-radius:10px;">
                    No recurring reminders scheduled for this day.
                  </div>`
                : visibleRems
                    .map((r) => {
                      const done = Boolean(dayLogs[r.id]);
                      const { current } = U.computeReminderStreak(r, state.reminderLogs);
                      return `
                        <div class="item-row ${done ? 'completed' : ''}">
                          <div class="item-main">
                            <input type="checkbox" class="nb-check" ${done ? 'checked' : ''} data-toggle-rem="${r.id}" />
                            <div>
                              <div class="item-title">${U.esc(r.title)}</div>
                              <div class="item-meta">
                                <span class="tag-badge ${U.getColorClass(r.color)}">🔔 ${(r.times || []).join(', ')}</span>
                                <span class="tag-badge bg-yellow">🔥 ${current}d</span>
                              </div>
                            </div>
                          </div>
                          <button class="nb-btn nb-btn-icon nb-btn-sm" data-edit-rem="${r.id}" title="Edit">✎</button>
                        </div>`;
                    })
                    .join('')
            }
          </div>
        </div>
      </div>
    `;

    // Bind navigation cards & buttons
    container.querySelectorAll('[data-nav]').forEach((el) => {
      el.onclick = () => Store.setUI({ activeView: el.getAttribute('data-nav') });
    });

    const rolloverBtn = container.querySelector('#dashRolloverBtn');
    if (rolloverBtn) {
      rolloverBtn.onclick = () => {
        const n = Store.rolloverUnfinishedToToday();
        window.App.ReminderEngine.showToast(`Rolled over ${n} task(s) to Today!`, 'bg-yellow');
      };
    }

    // Quick capture submit
    container.querySelector('#dashQuickCaptureForm').onsubmit = (e) => {
      e.preventDefault();
      const type = container.querySelector('#qcType').value;
      const title = container.querySelector('#qcTitle').value.trim();
      const time = container.querySelector('#qcTime').value;
      if (!title) return;

      if (type === 'todo') {
        Store.addTodo({ title, date: selectedDate, startTime: time || '' });
        window.App.ReminderEngine.showToast('To-Do added!', 'bg-yellow');
      } else {
        Store.addReminder({ title, times: [time || '09:00'], frequency: 'daily' });
        window.App.ReminderEngine.showToast('Everyday Reminder created!', 'bg-mint');
      }
    };

    // Checkboxes & Edit buttons
    container.querySelectorAll('[data-toggle-todo]').forEach((cb) => {
      cb.onchange = () => Store.toggleTodo(cb.getAttribute('data-toggle-todo'));
    });
    container.querySelectorAll('[data-edit-todo]').forEach((btn) => {
      btn.onclick = () => window.App.Modals.openTodoModal(btn.getAttribute('data-edit-todo'));
    });
    container.querySelectorAll('[data-toggle-rem]').forEach((cb) => {
      cb.onchange = () => Store.toggleReminderLog(cb.getAttribute('data-toggle-rem'), selectedDate);
    });
    container.querySelectorAll('[data-edit-rem]').forEach((btn) => {
      btn.onclick = () => window.App.Modals.openReminderModal(btn.getAttribute('data-edit-rem'));
    });

    // Chart hover tooltip
    const tip = container.querySelector('#pulseChartTip');
    const wrap = container.querySelector('#pulseChartWrap');
    container.querySelectorAll('.chart-dot').forEach((dot) => {
      dot.onmouseenter = (ev) => {
        const d = days7[Number(dot.getAttribute('data-chart-idx'))];
        if (!d || !tip) return;
        tip.textContent = `${d.label}: To-Dos ${d.todoPct}% (${d.todoDone}/${d.todoTotal}) · Reminders ${d.remPct}% (${d.remDone}/${d.remTotal})`;
        tip.style.display = 'block';
        const rect = wrap.getBoundingClientRect();
        tip.style.left = `${Math.min(rect.width - 210, Math.max(8, ev.clientX - rect.left - 80))}px`;
        tip.style.top = '8px';
      };
      dot.onmouseleave = () => {
        if (tip) tip.style.display = 'none';
      };
    });
  };

  return { render };
})();
