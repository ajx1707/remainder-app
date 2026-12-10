/* ==========================================================================
   PERSISTENT RIGHT PANEL: MINI CALENDAR + HOURLY TIME-BLOCKED TIMELINE
   ========================================================================== */
window.App = window.App || {};

window.App.RightPanel = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;

  const renderMiniCalendar = () => {
    const mount = document.getElementById('miniCalendarMount');
    if (!mount) return;

    const state = Store.get();
    const selectedDate = state.ui.selectedDate || U.getTodayStr();
    const today = U.getTodayStr();
    const monthStr = state.ui.calMonth || selectedDate.slice(0, 7);
    const [year, month] = monthStr.split('-').map(Number);

    const firstOfMonth = new Date(year, month - 1, 1);
    const monthLabel = firstOfMonth.toLocaleDateString(undefined, { month: 'long', year: 'numeric' });
    const startDow = firstOfMonth.getDay(); // 0=Sun
    const daysInMonth = new Date(year, month, 0).getDate();
    const prevMonthDays = new Date(year, month - 1, 0).getDate();

    // Set of dates that have todos or completed reminders
    const activeDates = new Set();
    state.todos.forEach((t) => activeDates.add(t.date));
    Object.keys(state.reminderLogs || {}).forEach((d) => {
      if (Object.values(state.reminderLogs[d] || {}).some(Boolean)) activeDates.add(d);
    });

    const cells = [];
    // Leading days
    for (let i = startDow - 1; i >= 0; i--) {
      const dayNum = prevMonthDays - i;
      const d = new Date(year, month - 2, dayNum);
      cells.push({ dateStr: U.toDateStr(d), dayNum, other: true });
    }
    // Current month days
    for (let d = 1; d <= daysInMonth; d++) {
      cells.push({
        dateStr: `${year}-${U.pad2(month)}-${U.pad2(d)}`,
        dayNum: d,
        other: false,
      });
    }
    // Trailing days to complete grid
    const rem = cells.length % 7;
    if (rem !== 0) {
      for (let d = 1; d <= 7 - rem; d++) {
        const dt = new Date(year, month, d);
        cells.push({ dateStr: U.toDateStr(dt), dayNum: d, other: true });
      }
    }

    const dows = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

    mount.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
        <div style="font-family:var(--font-display);font-weight:800;font-size:15px;">
          ${U.esc(monthLabel)}
        </div>
        <div style="display:flex;gap:4px;">
          <button class="nb-btn nb-btn-icon nb-btn-sm" data-cal-prev title="Previous Month">‹</button>
          <button class="nb-btn nb-btn-icon nb-btn-sm" data-cal-next title="Next Month">›</button>
        </div>
      </div>
      <div class="mini-cal-grid">
        ${dows.map((d) => `<div class="mini-cal-dow">${d}</div>`).join('')}
        ${cells
          .map((c) => {
            const cls = [
              'mini-cal-day',
              c.other ? 'other-month' : '',
              c.dateStr === today ? 'is-today' : '',
              c.dateStr === selectedDate ? 'is-selected' : '',
              activeDates.has(c.dateStr) ? 'has-items' : '',
            ]
              .filter(Boolean)
              .join(' ');
            return `<button class="${cls}" data-pick-date="${c.dateStr}">${c.dayNum}</button>`;
          })
          .join('')}
      </div>
    `;

    mount.querySelector('[data-cal-prev]').onclick = () => {
      const d = new Date(year, month - 2, 1);
      Store.setUI({ calMonth: `${d.getFullYear()}-${U.pad2(d.getMonth() + 1)}` });
    };
    mount.querySelector('[data-cal-next]').onclick = () => {
      const d = new Date(year, month, 1);
      Store.setUI({ calMonth: `${d.getFullYear()}-${U.pad2(d.getMonth() + 1)}` });
    };
    mount.querySelectorAll('[data-pick-date]').forEach((btn) => {
      btn.onclick = () => {
        const picked = btn.getAttribute('data-pick-date');
        Store.setUI({ selectedDate: picked, calMonth: picked.slice(0, 7) });
      };
    });
  };

  const renderTimeline = () => {
    const mount = document.getElementById('rightTimelineMount');
    if (!mount) return;

    const state = Store.get();
    const selectedDate = state.ui.selectedDate || U.getTodayStr();
    const today = U.getTodayStr();
    const isToday = selectedDate === today;

    const dayTodos = state.todos.filter((t) => t.date === selectedDate);
    const dayReminders = state.reminders.filter((r) => U.isReminderDueOnDate(r, selectedDate));
    const dayLogs = state.reminderLogs[selectedDate] || {};

    // Collect timed items by starting hour (6..22)
    const hourBuckets = {};
    for (let h = 6; h <= 22; h++) hourBuckets[h] = [];

    const untimedTodos = [];

    dayTodos.forEach((t) => {
      if (t.startTime && /^\d{2}:\d{2}$/.test(t.startTime)) {
        const hr = Math.min(22, Math.max(6, parseInt(t.startTime.slice(0, 2), 10)));
        hourBuckets[hr].push({
          kind: 'todo',
          id: t.id,
          title: t.title,
          timeRange: t.endTime ? `${t.startTime} - ${t.endTime}` : t.startTime,
          color: t.color || 'yellow',
          completed: t.completed,
        });
      } else {
        untimedTodos.push(t);
      }
    });

    dayReminders.forEach((r) => {
      (r.times || []).forEach((time) => {
        if (/^\d{2}:\d{2}$/.test(time)) {
          const hr = Math.min(22, Math.max(6, parseInt(time.slice(0, 2), 10)));
          hourBuckets[hr].push({
            kind: 'reminder',
            id: r.id,
            title: `🔔 ${r.title}`,
            timeRange: `${time} · Daily`,
            color: r.color || 'mint',
            completed: Boolean(dayLogs[r.id]),
          });
        }
      });
    });

    const dateTag = isToday
      ? 'Today'
      : selectedDate > today
      ? `Planned · ${U.formatShortDate(selectedDate)}`
      : `History · ${U.formatShortDate(selectedDate)}`;

    const slotsHtml = [];
    for (let h = 6; h <= 22; h++) {
      const hh = `${U.pad2(h)}:00`;
      const items = hourBuckets[h];
      // Show active hours + key anchor hours so timeline stays crisp & scannable
      const showAlways = h >= 8 && h <= 21;
      if (!showAlways && items.length === 0) continue;

      slotsHtml.push(`
        <div class="timeline-slot">
          <div class="timeline-hour">${hh}</div>
          <div class="timeline-lane">
            ${items
              .map(
                (item) => `
              <div class="timeline-block ${U.getColorClass(item.color)}"
                   style="${item.completed ? 'opacity:0.6;text-decoration:line-through;' : ''}"
                   data-tl-kind="${item.kind}" data-tl-id="${item.id}">
                <div class="timeline-block-title">${U.esc(item.title)}</div>
                <div class="timeline-block-time">${U.esc(item.timeRange)}</div>
              </div>
            `
              )
              .join('')}
          </div>
        </div>
      `);
    }

    mount.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
        <div>
          <div style="font-family:var(--font-display);font-weight:800;font-size:15px;">My To-Do List</div>
          <div style="font-size:11.5px;color:var(--ink-muted);font-weight:600;">${U.esc(dateTag)}</div>
        </div>
        <button class="nb-btn nb-btn-yellow nb-btn-sm" id="tlAddBtn">+ Block</button>
      </div>

      ${
        untimedTodos.length
          ? `<div style="margin-top:8px;display:flex;flex-wrap:wrap;gap:5px;">
              ${untimedTodos
                .slice(0, 4)
                .map(
                  (t) =>
                    `<span class="tag-badge ${U.getColorClass(t.color)}" style="cursor:pointer;${
                      t.completed ? 'text-decoration:line-through;opacity:0.6;' : ''
                    }" data-tl-kind="todo" data-tl-id="${t.id}">${U.esc(t.title.slice(0, 22))}${
                      t.title.length > 22 ? '…' : ''
                    }</span>`
                )
                .join('')}
            </div>`
          : ''
      }

      <div class="timeline-scroll">
        ${slotsHtml.join('')}
      </div>
    `;

    mount.querySelector('#tlAddBtn').onclick = () => {
      window.App.Modals?.openTodoModal(null, selectedDate);
    };
    mount.querySelectorAll('[data-tl-id]').forEach((el) => {
      el.onclick = () => {
        const kind = el.getAttribute('data-tl-kind');
        const id = el.getAttribute('data-tl-id');
        if (kind === 'todo') Store.toggleTodo(id);
        else Store.toggleReminderLog(id, selectedDate);
      };
    });
  };

  const render = () => {
    renderMiniCalendar();
    renderTimeline();
  };

  return { render };
})();
