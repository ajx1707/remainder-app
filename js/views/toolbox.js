/* ==========================================================================
   PRODUCTIVITY SUITE / TOOLBOX VIEW (Inspired by Screenshot 2 Jellykit Grid)
   ========================================================================== */
window.App = window.App || {};
window.App.Views = window.App.Views || {};

window.App.Views.Toolbox = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;

  // Persistent Focus Timer State across re-renders
  let timer = {
    mode: 'focus', // 'focus' | 'break'
    durationSec: 25 * 60,
    remainingSec: 25 * 60,
    running: false,
    linkedTodoId: '',
    intervalId: null,
  };

  const formatMMSS = (sec) => {
    const m = Math.floor(sec / 60);
    const s = sec % 60;
    return `${U.pad2(m)}:${U.pad2(s)}`;
  };

  const stopTimerInterval = () => {
    if (timer.intervalId) {
      clearInterval(timer.intervalId);
      timer.intervalId = null;
    }
    timer.running = false;
  };

  const startTimerInterval = () => {
    if (timer.intervalId) return;
    timer.running = true;
    timer.intervalId = setInterval(() => {
      timer.remainingSec -= 1;
      const clockEl = document.getElementById('focusClockDisplay');
      if (clockEl) clockEl.textContent = formatMMSS(Math.max(0, timer.remainingSec));

      if (timer.remainingSec <= 0) {
        stopTimerInterval();
        const mins = Math.round(timer.durationSec / 60);
        if (timer.mode === 'focus') {
          const todo = Store.get().todos.find((t) => t.id === timer.linkedTodoId);
          Store.logFocusSession(mins, timer.linkedTodoId, todo ? todo.title : 'Deep Focus Block');
          window.App.ReminderEngine.showToast(`Focus complete! Logged ${mins}m`, 'bg-green');
        } else {
          window.App.ReminderEngine.showToast('Break finished! Ready for next block.', 'bg-yellow');
        }
        if (Store.get().profile.soundEnabled) U.playChime('focus');
        if (Store.get().profile.desktopNotify) {
          U.fireDesktopNotification('DAYBLOCK Timer Complete', `${mins}m ${timer.mode} session finished.`);
        }
        timer.remainingSec = timer.durationSec;
        if (Store.get().ui.activeView === 'toolbox') render();
      }
    }, 1000);
  };

  const renderFocusTool = (state) => {
    const today = U.getTodayStr();
    const todayTodos = state.todos.filter((t) => t.date === today && !t.completed);
    const todaySessions = state.focusSessions.filter((f) => f.date === today);

    return `
      <div class="two-col-grid">
        <div class="nb-card pattern-dots" style="display:flex;flex-direction:column;gap:14px;align-items:center;text-align:center;">
          <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:center;">
            <button class="nb-btn nb-btn-sm ${timer.durationSec === 1500 && timer.mode === 'focus' ? 'nb-btn-yellow' : ''}" data-preset="focus:25">25m Pomodoro</button>
            <button class="nb-btn nb-btn-sm ${timer.durationSec === 3000 && timer.mode === 'focus' ? 'nb-btn-yellow' : ''}" data-preset="focus:50">50m Deep Work</button>
            <button class="nb-btn nb-btn-sm ${timer.mode === 'break' ? 'nb-btn-mint' : ''}" data-preset="break:5">5m Break</button>
          </div>

          <div class="timer-display" id="focusClockDisplay">${formatMMSS(timer.remainingSec)}</div>

          <div style="width:100%;max-width:340px;">
            <label class="nb-label" style="text-align:left;">Link to Today's Task (Optional)</label>
            <select class="nb-select" id="focusLinkTodo">
              <option value="">— General Deep Focus —</option>
              ${todayTodos
                .map(
                  (t) =>
                    `<option value="${t.id}" ${t.id === timer.linkedTodoId ? 'selected' : ''}>${U.esc(t.title)}</option>`
                )
                .join('')}
            </select>
          </div>

          <div style="display:flex;gap:10px;flex-wrap:wrap;justify-content:center;">
            <button class="nb-btn nb-btn-primary" id="focusToggleBtn">${timer.running ? '⏸ Pause' : '▶ Start Focus'}</button>
            <button class="nb-btn" id="focusResetBtn">↺ Reset</button>
            <button class="nb-btn nb-btn-lavender" id="focusLogNowBtn">+ Log Elapsed</button>
          </div>
        </div>

        <div class="nb-card">
          <div class="nb-card-header">
            <h3 class="nb-card-title">Today's Focus Sessions</h3>
            <span class="tag-badge bg-lavender">${U.formatDurationMin(
              todaySessions.reduce((s, f) => s + f.minutes, 0)
            )}</span>
          </div>
          <div style="display:flex;flex-direction:column;gap:8px;">
            ${
              todaySessions.length === 0
                ? `<div style="padding:18px;border:1.5px dashed var(--ink);border-radius:8px;color:var(--ink-muted);text-align:center;">
                    Start your first timer block to log deep work minutes!
                  </div>`
                : todaySessions
                    .map(
                      (s) => `
                    <div class="item-row">
                      <div>
                        <div class="item-title">${U.esc(s.label)}</div>
                        <div class="item-meta"><span>🕒 ${new Date(s.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span></div>
                      </div>
                      <span class="tag-badge bg-green">${s.minutes}m</span>
                    </div>`
                    )
                    .join('')
            }
          </div>
        </div>
      </div>
    `;
  };

  const renderBrainDumpTool = (state) => {
    const selectedDate = state.ui.selectedDate || U.getTodayStr();
    const note = state.dailyNotes[selectedDate] || {};
    const lines = (note.brainDump || '')
      .split('\n')
      .map((l) => l.replace(/^[-*]\s*/, '').trim())
      .filter(Boolean);

    return `
      <div class="two-col-grid">
        <div class="nb-card">
          <div class="nb-card-header">
            <h3 class="nb-card-title">Brain Dump · ${U.formatShortDate(selectedDate)}</h3>
            <span class="tag-badge bg-yellow">AUTO-SAVED</span>
          </div>
          <p style="font-size:12.5px;color:var(--ink-muted);margin-top:0;">
            Write loose thoughts, errands, or ideas—one per line. Turn any line into a To-Do on the right!
          </p>
          <textarea class="nb-textarea" id="brainDumpArea" style="min-height:210px;" placeholder="- Draft proposal&#10;- Buy coffee filters&#10;- Call Alex at 4pm">${U.esc(
            note.brainDump || ''
          )}</textarea>
          <div style="margin-top:10px;display:flex;justify-content:flex-end;">
            <button class="nb-btn nb-btn-primary nb-btn-sm" id="saveBrainDumpBtn">Save Scratchpad</button>
          </div>
        </div>

        <div class="nb-card">
          <div class="nb-card-header">
            <h3 class="nb-card-title">1-Click Convert to To-Do</h3>
            <span class="tag-badge bg-mint">${lines.length} LINES</span>
          </div>
          <div style="display:flex;flex-direction:column;gap:8px;">
            ${
              lines.length === 0
                ? `<div style="padding:18px;border:1.5px dashed var(--ink);border-radius:8px;color:var(--ink-muted);">Type lines in your Brain Dump to convert them into scheduled tasks.</div>`
                : lines
                    .map(
                      (line, i) => `
                    <div class="item-row">
                      <div class="item-title" style="font-size:13.5px;">${U.esc(line)}</div>
                      <button class="nb-btn nb-btn-yellow nb-btn-sm" data-dump-convert="${i}">+ To-Do</button>
                    </div>`
                    )
                    .join('')
            }
          </div>
        </div>
      </div>
    `;
  };

  const renderTemplatesTool = (state) => {
    const selectedDate = state.ui.selectedDate || U.getTodayStr();
    return `
      <div class="nb-card" style="margin-bottom:16px;">
        <div class="nb-card-header">
          <div>
            <h3 class="nb-card-title">Routine Blueprints (Day Templates)</h3>
            <div style="font-size:12.5px;color:var(--ink-muted);">
              Apply a curated bundle of To-Dos directly onto <strong>${U.formatHumanDate(selectedDate)}</strong>.
            </div>
          </div>
          <button class="nb-btn nb-btn-yellow nb-btn-sm" id="createBlueprintBtn">+ New Blueprint</button>
        </div>

        <div class="two-col-grid">
          ${state.templates
            .map(
              (tpl) => `
            <div class="nb-card ${U.getColorClass(tpl.color)}" style="box-shadow:var(--shadow-sm);">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                <div style="font-family:var(--font-display);font-weight:800;font-size:16px;">${U.esc(tpl.name)}</div>
                <button class="nb-btn nb-btn-icon nb-btn-sm bg-cream" data-del-tpl="${tpl.id}" title="Delete">✕</button>
              </div>
              <ul style="margin:0 0 12px;padding-left:18px;font-size:13px;">
                ${tpl.tasks
                  .map(
                    (t) =>
                      `<li><strong>${U.esc(t.startTime || '')}</strong> ${U.esc(t.title)}</li>`
                  )
                  .join('')}
              </ul>
              <button class="nb-btn bg-cream nb-btn-sm" data-apply-tpl="${tpl.id}">
                Apply to ${U.formatShortDate(selectedDate)}
              </button>
            </div>`
            )
            .join('')}
        </div>
      </div>
    `;
  };

  const renderReviewTool = (state) => {
    const selectedDate = state.ui.selectedDate || U.getTodayStr();
    const note = state.dailyNotes[selectedDate] || {};
    const moods = [
      { id: 'great', label: '🔥 Peak', color: 'bg-green' },
      { id: 'good', label: '😊 Steady', color: 'bg-yellow' },
      { id: 'okay', label: '😐 Neutral', color: 'bg-blue' },
      { id: 'tired', label: '🪫 Low', color: 'bg-pink' },
    ];

    return `
      <form class="nb-card" id="dailyReviewForm">
        <div class="nb-card-header">
          <div>
            <h3 class="nb-card-title">End-of-Day Check-In · ${U.formatHumanDate(selectedDate)}</h3>
            <div style="font-size:12.5px;color:var(--ink-muted);">Stored in your calendar history so you can review patterns over time.</div>
          </div>
          <span class="tag-badge bg-peach">REFLECTION</span>
        </div>

        <div style="margin-bottom:14px;">
          <label class="nb-label">Mood & Energy</label>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            ${moods
              .map(
                (m) => `
              <button type="button" class="nb-btn nb-btn-sm ${note.mood === m.id ? m.color : ''}" data-mood="${m.id}">
                ${m.label}
              </button>`
              )
              .join('')}
          </div>
        </div>

        <div class="form-grid" style="margin-bottom:14px;">
          <div>
            <label class="nb-label">Today's #1 Win</label>
            <input class="nb-input" id="revWin" value="${U.esc(note.win || '')}" placeholder="What moved the needle today?" />
          </div>
          <div>
            <label class="nb-label">Tomorrow's Top Priority</label>
            <input class="nb-input" id="revTomorrow" value="${U.esc(note.tomorrowTop || '')}" placeholder="First thing to tackle tomorrow..." />
          </div>
        </div>

        <button type="submit" class="nb-btn nb-btn-primary">Save Check-In</button>
      </form>
    `;
  };

  const renderAnalyticsTool = (state) => {
    const totalTodos = state.todos.length;
    const doneTodos = state.todos.filter((t) => t.completed).length;
    const totalFocus = state.focusSessions.reduce((s, f) => s + (Number(f.minutes) || 0), 0);

    // Category breakdown
    const catCounts = {};
    state.todos.forEach((t) => {
      const c = t.category || 'Personal';
      if (!catCounts[c]) catCounts[c] = { total: 0, done: 0 };
      catCounts[c].total++;
      if (t.completed) catCounts[c].done++;
    });

    return `
      <div class="two-col-grid">
        <div class="nb-card">
          <div class="nb-card-header">
            <h3 class="nb-card-title">Category Breakdown</h3>
            <span class="tag-badge bg-blue">${doneTodos}/${totalTodos} DONE</span>
          </div>
          <div style="display:flex;flex-direction:column;gap:10px;">
            ${Object.entries(catCounts)
              .map(([cat, stats]) => {
                const pct = stats.total ? Math.round((stats.done / stats.total) * 100) : 0;
                return `
                  <div>
                    <div style="display:flex;justify-content:space-between;font-size:13px;font-weight:700;margin-bottom:4px;">
                      <span>${U.esc(cat)}</span>
                      <span>${stats.done}/${stats.total} (${pct}%)</span>
                    </div>
                    <div class="nb-progress">
                      <div class="nb-progress-fill" style="width:${pct}%;"></div>
                    </div>
                  </div>
                `;
              })
              .join('')}
          </div>
        </div>

        <div class="nb-card">
          <div class="nb-card-header">
            <h3 class="nb-card-title">Data Portability & Backups</h3>
            <span class="tag-badge bg-green">${U.formatDurationMin(totalFocus)} FOCUS</span>
          </div>
          <p style="font-size:13px;color:var(--ink-muted);margin-top:0;">
            Export all To-Dos, Daily Reminders, Streak Logs, and Focus History anytime.
          </p>
          <div style="display:flex;gap:10px;flex-wrap:wrap;">
            <button class="nb-btn nb-btn-yellow nb-btn-sm" id="exportJsonBtn">⬇ Export JSON</button>
            <button class="nb-btn nb-btn-mint nb-btn-sm" id="exportCsvBtn">⬇ Export To-Dos CSV</button>
            <label class="nb-btn nb-btn-sm" style="cursor:pointer;">
              ⬆ Import JSON
              <input type="file" id="importJsonInput" accept="application/json" style="display:none;" />
            </label>
          </div>
        </div>
      </div>
    `;
  };

  const render = () => {
    const state = Store.get();
    const activeTool = state.ui.activeTool || 'focus';
    const today = U.getTodayStr();
    const todayFocusMins = state.focusSessions
      .filter((f) => f.date === today)
      .reduce((s, f) => s + f.minutes, 0);

    const tiles = [
      {
        id: 'focus',
        title: 'FOCUS TIMER',
        count: U.formatDurationMin(todayFocusMins),
        desc: 'Pomodoro & deep work blocks tied to your To-Dos.',
        badgeColor: 'bg-lavender',
        icon: '⏱️',
      },
      {
        id: 'braindump',
        title: 'BRAIN DUMP',
        count: (state.dailyNotes[state.ui.selectedDate]?.brainDump || '').split('\n').filter(Boolean).length,
        desc: 'Fast scratchpad with 1-click convert into To-Dos.',
        badgeColor: 'bg-yellow',
        icon: '📝',
      },
      {
        id: 'templates',
        title: 'BLUEPRINTS',
        count: state.templates.length,
        desc: 'Reusable day routines you can stamp onto any date.',
        badgeColor: 'bg-mint',
        icon: '🧩',
      },
      {
        id: 'review',
        title: 'DAY REVIEW',
        count: Object.keys(state.dailyNotes || {}).length,
        desc: 'Mood, energy, daily win, and tomorrow’s #1 priority.',
        badgeColor: 'bg-peach',
        icon: '✨',
      },
      {
        id: 'analytics',
        title: 'INSIGHTS & EXPORT',
        count: state.todos.length + state.reminders.length,
        desc: 'Category completion stats + JSON/CSV backup tools.',
        badgeColor: 'bg-blue',
        icon: '📊',
      },
    ];

    const container = document.getElementById('viewContainer');
    container.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;margin-bottom:16px;">
        <h2 class="section-heading">
          BROWSE <span class="highlight-mark">${tiles.length}</span> PRODUCTIVITY TOOLS
        </h2>
      </div>

      <!-- SCREENSHOT 2 INSPIRED TOOL GRID -->
      <div class="tools-grid" style="margin-bottom:18px;">
        ${tiles
          .map(
            (t) => `
          <div class="tool-tile" data-select-tool="${t.id}" style="${
              activeTool === t.id ? 'background: #FFF7D1; box-shadow: var(--shadow-lg);' : ''
            }">
            <div class="tool-tile-top">
              <div class="icon-badge ${t.badgeColor}" style="font-size:18px;">${t.icon}</div>
              <div class="tool-tile-count">${U.esc(t.count)}</div>
            </div>
            <div>
              <div class="tool-tile-title">${t.title}</div>
              <p class="tool-tile-desc">${t.desc}</p>
            </div>
          </div>`
          )
          .join('')}
      </div>

      <!-- ACTIVE TOOL WORKSPACE -->
      <div id="activeToolMount">
        ${
          activeTool === 'focus'
            ? renderFocusTool(state)
            : activeTool === 'braindump'
            ? renderBrainDumpTool(state)
            : activeTool === 'templates'
            ? renderTemplatesTool(state)
            : activeTool === 'review'
            ? renderReviewTool(state)
            : renderAnalyticsTool(state)
        }
      </div>
    `;

    container.querySelectorAll('[data-select-tool]').forEach((card) => {
      card.onclick = () => Store.setUI({ activeTool: card.getAttribute('data-select-tool') });
    });

    // Bind active tool events
    if (activeTool === 'focus') {
      container.querySelectorAll('[data-preset]').forEach((b) => {
        b.onclick = () => {
          stopTimerInterval();
          const [mode, mins] = b.getAttribute('data-preset').split(':');
          timer.mode = mode;
          timer.durationSec = Number(mins) * 60;
          timer.remainingSec = timer.durationSec;
          render();
        };
      });
      container.querySelector('#focusLinkTodo').onchange = (e) => {
        timer.linkedTodoId = e.target.value;
      };
      container.querySelector('#focusToggleBtn').onclick = () => {
        if (timer.running) stopTimerInterval();
        else startTimerInterval();
        render();
      };
      container.querySelector('#focusResetBtn').onclick = () => {
        stopTimerInterval();
        timer.remainingSec = timer.durationSec;
        render();
      };
      container.querySelector('#focusLogNowBtn').onclick = () => {
        const elapsedMins = Math.max(1, Math.round((timer.durationSec - timer.remainingSec) / 60) || 15);
        const todo = Store.get().todos.find((t) => t.id === timer.linkedTodoId);
        Store.logFocusSession(elapsedMins, timer.linkedTodoId, todo ? todo.title : 'Focus Block');
        window.App.ReminderEngine.showToast(`Logged ${elapsedMins}m focus session!`, 'bg-lavender');
      };
    } else if (activeTool === 'braindump') {
      const selectedDate = state.ui.selectedDate || U.getTodayStr();
      const area = container.querySelector('#brainDumpArea');
      container.querySelector('#saveBrainDumpBtn').onclick = () => {
        Store.saveDailyNote(selectedDate, { brainDump: area.value });
        window.App.ReminderEngine.showToast('Scratchpad saved!', 'bg-yellow');
      };
      container.querySelectorAll('[data-dump-convert]').forEach((btn) => {
        btn.onclick = () => {
          const idx = Number(btn.getAttribute('data-dump-convert'));
          const lines = area.value
            .split('\n')
            .map((l) => l.replace(/^[-*]\s*/, '').trim())
            .filter(Boolean);
          if (lines[idx]) {
            Store.addTodo({ title: lines[idx], date: selectedDate });
            window.App.ReminderEngine.showToast(`Added "${lines[idx]}" to To-Dos!`, 'bg-green');
          }
        };
      });
    } else if (activeTool === 'templates') {
      const selectedDate = state.ui.selectedDate || U.getTodayStr();
      container.querySelectorAll('[data-apply-tpl]').forEach((btn) => {
        btn.onclick = () => {
          const count = Store.applyTemplateToDate(btn.getAttribute('data-apply-tpl'), selectedDate);
          window.App.ReminderEngine.showToast(`Added ${count} routine tasks to ${U.formatShortDate(selectedDate)}!`, 'bg-mint');
        };
      });
      container.querySelectorAll('[data-del-tpl]').forEach((btn) => {
        btn.onclick = () => Store.deleteTemplate(btn.getAttribute('data-del-tpl'));
      });
      container.querySelector('#createBlueprintBtn').onclick = () => {
        const name = prompt('Blueprint Name (e.g. Morning Deep Work):');
        if (!name) return;
        const firstTask = prompt('First task title (e.g. 60m Deep Work Block):') || 'Focus Block';
        Store.addTemplate({
          name,
          color: 'yellow',
          tasks: [{ title: firstTask, startTime: '09:00', endTime: '10:00', priority: 'high', category: 'Work' }],
        });
      };
    } else if (activeTool === 'review') {
      const selectedDate = state.ui.selectedDate || U.getTodayStr();
      let pickedMood = (state.dailyNotes[selectedDate] || {}).mood || 'good';
      container.querySelectorAll('[data-mood]').forEach((btn) => {
        btn.onclick = () => {
          pickedMood = btn.getAttribute('data-mood');
          Store.saveDailyNote(selectedDate, { mood: pickedMood });
        };
      });
      container.querySelector('#dailyReviewForm').onsubmit = (e) => {
        e.preventDefault();
        Store.saveDailyNote(selectedDate, {
          mood: pickedMood,
          win: container.querySelector('#revWin').value.trim(),
          tomorrowTop: container.querySelector('#revTomorrow').value.trim(),
        });
        window.App.ReminderEngine.showToast('Daily check-in saved to history!', 'bg-green');
      };
    } else if (activeTool === 'analytics') {
      container.querySelector('#exportJsonBtn').onclick = () => {
        U.downloadFile(`dayblock-backup-${U.getTodayStr()}.json`, Store.exportJSON(), 'application/json');
      };
      container.querySelector('#exportCsvBtn').onclick = () => {
        const rows = [['Date', 'Title', 'Category', 'Priority', 'StartTime', 'EndTime', 'Completed']];
        Store.get().todos.forEach((t) => {
          rows.push([
            t.date,
            `"${(t.title || '').replace(/"/g, '""')}"`,
            t.category,
            t.priority,
            t.startTime || '',
            t.endTime || '',
            t.completed ? 'TRUE' : 'FALSE',
          ]);
        });
        U.downloadFile(`dayblock-todos-${U.getTodayStr()}.csv`, rows.map((r) => r.join(',')).join('\n'), 'text/csv');
      };
      container.querySelector('#importJsonInput').onchange = (e) => {
        const file = e.target.files?.[0];
        if (!file) return;
        const reader = new FileReader();
        reader.onload = () => {
          try {
            Store.importJSON(String(reader.result));
            window.App.ReminderEngine.showToast('Backup imported!', 'bg-green');
          } catch (err) {
            window.App.ReminderEngine.showToast(err.message, 'bg-pink');
          }
        };
        reader.readAsText(file);
      };
    }
  };

  return { render };
})();
