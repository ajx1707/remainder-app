/* ==========================================================================
   DAILY TO-DOS VIEW (Day-to-Day Planner, Rollover, Matrix View, Subtasks)
   ========================================================================== */
window.App = window.App || {};
window.App.Views = window.App.Views || {};

window.App.Views.Todos = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;

  let scopeFilter = 'selected'; // 'selected' | 'upcoming' | 'overdue' | 'all'
  let categoryFilter = 'ALL';

  const renderTaskRow = (t) => {
    const subtasks = Array.isArray(t.subtasks) ? t.subtasks : [];
    const doneSub = subtasks.filter((s) => s.done).length;

    return `
      <div class="item-row ${t.completed ? 'completed' : ''}">
        <div class="item-main">
          <input type="checkbox" class="nb-check" ${t.completed ? 'checked' : ''} data-todo-toggle="${t.id}" />
          <div style="flex:1;min-width:0;">
            <div class="item-title">${U.esc(t.title)}</div>
            ${t.notes ? `<div style="font-size:12.5px;color:var(--ink-muted);margin-top:2px;">${U.esc(t.notes)}</div>` : ''}
            <div class="item-meta">
              <span class="tag-badge ${U.getColorClass(t.color)}">${U.esc(t.category)}</span>
              <span class="tag-badge">${U.esc(t.priority)}</span>
              <span>📅 ${U.formatShortDate(t.date)}</span>
              ${t.startTime ? `<span>🕒 ${U.esc(t.startTime)}${t.endTime ? `–${U.esc(t.endTime)}` : ''}</span>` : ''}
              ${subtasks.length ? `<span class="tag-badge bg-cream">✓ ${doneSub}/${subtasks.length} steps</span>` : ''}
            </div>
            ${
              subtasks.length
                ? `<div style="margin-top:8px;display:flex;flex-direction:column;gap:4px;padding-left:4px;">
                    ${subtasks
                      .map(
                        (st) => `
                        <label style="display:flex;align-items:center;gap:7px;font-size:12.5px;cursor:pointer;">
                          <input type="checkbox" class="nb-check" style="width:16px;height:16px;" ${st.done ? 'checked' : ''}
                            data-sub-todo="${t.id}" data-sub-id="${st.id}" />
                          <span style="${st.done ? 'text-decoration:line-through;color:var(--ink-muted);' : ''}">${U.esc(st.text)}</span>
                        </label>`
                      )
                      .join('')}
                  </div>`
                : ''
            }
          </div>
        </div>
        <div class="item-actions">
          <button class="nb-btn nb-btn-icon nb-btn-sm" data-todo-edit="${t.id}" title="Edit">✎</button>
          <button class="nb-btn nb-btn-icon nb-btn-sm bg-pink" data-todo-del="${t.id}" title="Delete">✕</button>
        </div>
      </div>
    `;
  };

  const renderMatrix = (items) => {
    const quadrants = [
      { title: 'Do First (Urgent)', color: 'bg-pink', list: items.filter((t) => t.priority === 'urgent') },
      { title: 'High Impact', color: 'bg-yellow', list: items.filter((t) => t.priority === 'high') },
      { title: 'Schedule & Steady', color: 'bg-blue', list: items.filter((t) => t.priority === 'medium') },
      { title: 'Quick Wins / Low', color: 'bg-mint', list: items.filter((t) => t.priority === 'low') },
    ];

    return `
      <div class="two-col-grid">
        ${quadrants
          .map(
            (q) => `
          <div class="nb-card">
            <div class="nb-card-header">
              <h3 class="nb-card-title">${q.title}</h3>
              <span class="tag-badge ${q.color}">${q.list.length}</span>
            </div>
            <div style="display:flex;flex-direction:column;gap:8px;">
              ${
                q.list.length === 0
                  ? `<div style="font-size:12.5px;color:var(--ink-muted);padding:10px;border:1.5px dashed var(--ink);border-radius:8px;">Empty quadrant</div>`
                  : q.list.map(renderTaskRow).join('')
              }
            </div>
          </div>`
          )
          .join('')}
      </div>
    `;
  };

  const render = () => {
    const state = Store.get();
    const today = U.getTodayStr();
    const selectedDate = state.ui.selectedDate || today;
    const query = (state.ui.searchQuery || '').trim().toLowerCase();
    const viewMode = state.ui.todoViewMode || 'list';

    const overdueCount = state.todos.filter((t) => !t.completed && t.date < today).length;
    const categories = ['ALL', ...Array.from(new Set(state.todos.map((t) => t.category || 'Personal')))];

    let filtered = state.todos.filter((t) => {
      if (scopeFilter === 'selected') return t.date === selectedDate;
      if (scopeFilter === 'upcoming') return t.date >= today;
      if (scopeFilter === 'overdue') return !t.completed && t.date < today;
      return true;
    });

    if (categoryFilter !== 'ALL') {
      filtered = filtered.filter((t) => t.category === categoryFilter);
    }
    if (query) {
      filtered = filtered.filter(
        (t) =>
          t.title.toLowerCase().includes(query) ||
          (t.notes || '').toLowerCase().includes(query) ||
          (t.category || '').toLowerCase().includes(query)
      );
    }

    // Sort: incomplete first, then startTime, then priority
    const prioRank = { urgent: 0, high: 1, medium: 2, low: 3 };
    filtered.sort((a, b) => {
      if (a.completed !== b.completed) return a.completed ? 1 : -1;
      if (a.date !== b.date) return a.date.localeCompare(b.date);
      if ((a.startTime || '99:99') !== (b.startTime || '99:99')) {
        return (a.startTime || '99:99').localeCompare(b.startTime || '99:99');
      }
      return (prioRank[a.priority] ?? 2) - (prioRank[b.priority] ?? 2);
    });

    const container = document.getElementById('viewContainer');
    container.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;margin-bottom:16px;">
        <h2 class="section-heading">
          DAILY TO-DOS <span class="highlight-mark">${filtered.length}</span>
        </h2>

        <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
          <input type="date" class="nb-input" id="todoDatePicker" value="${selectedDate}" style="width:auto;" />
          <div class="tab-group">
            <button class="tab-btn ${viewMode === 'list' ? 'active' : ''}" data-vmode="list">List</button>
            <button class="tab-btn ${viewMode === 'matrix' ? 'active' : ''}" data-vmode="matrix">Matrix</button>
          </div>
          <button class="nb-btn nb-btn-yellow" id="newTodoPageBtn">+ Add To-Do</button>
        </div>
      </div>

      ${
        overdueCount > 0
          ? `<div class="nb-card bg-pink" style="margin-bottom:16px;padding:12px 16px;display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;">
              <div>
                <strong>${overdueCount} unfinished task(s)</strong> from previous days are still open.
              </div>
              <div style="display:flex;gap:8px;">
                <button class="nb-btn nb-btn-sm" id="viewOverdueBtn">Inspect</button>
                <button class="nb-btn nb-btn-yellow nb-btn-sm" id="rolloverAllBtn">Roll Over to Today</button>
              </div>
            </div>`
          : ''
      }

      <div style="display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;margin-bottom:16px;">
        <div class="tab-group">
          <button class="tab-btn ${scopeFilter === 'selected' ? 'active' : ''}" data-scope="selected">${
            selectedDate === today ? 'Today' : U.formatShortDate(selectedDate)
          }</button>
          <button class="tab-btn ${scopeFilter === 'upcoming' ? 'active' : ''}" data-scope="upcoming">Planned Ahead</button>
          <button class="tab-btn ${scopeFilter === 'overdue' ? 'active' : ''}" data-scope="overdue">Overdue (${overdueCount})</button>
          <button class="tab-btn ${scopeFilter === 'all' ? 'active' : ''}" data-scope="all">All History</button>
        </div>

        <select class="nb-select" id="catFilterSelect" style="width:auto;min-width:140px;">
          ${categories.map((c) => `<option value="${U.esc(c)}" ${c === categoryFilter ? 'selected' : ''}>${c === 'ALL' ? 'All Categories' : U.esc(c)}</option>`).join('')}
        </select>
      </div>

      ${
        viewMode === 'matrix'
          ? renderMatrix(filtered)
          : `<div style="display:flex;flex-direction:column;gap:10px;">
              ${
                filtered.length === 0
                  ? `<div class="nb-card" style="text-align:center;padding:34px;">
                      <div style="font-family:var(--font-display);font-weight:800;font-size:17px;">Nothing here yet</div>
                      <p style="color:var(--ink-muted);margin:6px 0 14px;">Add a task for ${U.formatHumanDate(selectedDate)} or switch filter scope.</p>
                      <button class="nb-btn nb-btn-yellow" id="emptyAddTodoBtn">+ Create To-Do</button>
                    </div>`
                  : filtered.map(renderTaskRow).join('')
              }
            </div>`
      }
    `;

    // Listeners
    container.querySelector('#todoDatePicker').onchange = (e) => {
      if (e.target.value) {
        scopeFilter = 'selected';
        Store.setUI({ selectedDate: e.target.value, calMonth: e.target.value.slice(0, 7) });
      }
    };
    container.querySelectorAll('[data-vmode]').forEach((b) => {
      b.onclick = () => Store.setUI({ todoViewMode: b.getAttribute('data-vmode') });
    });
    container.querySelectorAll('[data-scope]').forEach((b) => {
      b.onclick = () => {
        scopeFilter = b.getAttribute('data-scope');
        render();
      };
    });
    container.querySelector('#catFilterSelect').onchange = (e) => {
      categoryFilter = e.target.value;
      render();
    };
    container.querySelector('#newTodoPageBtn').onclick = () => window.App.Modals.openTodoModal(null, selectedDate);
    const emptyBtn = container.querySelector('#emptyAddTodoBtn');
    if (emptyBtn) emptyBtn.onclick = () => window.App.Modals.openTodoModal(null, selectedDate);

    const viewOverdueBtn = container.querySelector('#viewOverdueBtn');
    if (viewOverdueBtn) {
      viewOverdueBtn.onclick = () => {
        scopeFilter = 'overdue';
        render();
      };
    }
    const rolloverBtn = container.querySelector('#rolloverAllBtn');
    if (rolloverBtn) {
      rolloverBtn.onclick = () => {
        const n = Store.rolloverUnfinishedToToday();
        scopeFilter = 'selected';
        Store.setUI({ selectedDate: today });
        window.App.ReminderEngine.showToast(`Moved ${n} task(s) to Today!`, 'bg-green');
      };
    }

    container.querySelectorAll('[data-todo-toggle]').forEach((cb) => {
      cb.onchange = () => Store.toggleTodo(cb.getAttribute('data-todo-toggle'));
    });
    container.querySelectorAll('[data-todo-edit]').forEach((btn) => {
      btn.onclick = () => window.App.Modals.openTodoModal(btn.getAttribute('data-todo-edit'));
    });
    container.querySelectorAll('[data-todo-del]').forEach((btn) => {
      btn.onclick = () => Store.deleteTodo(btn.getAttribute('data-todo-del'));
    });
    container.querySelectorAll('[data-sub-todo]').forEach((cb) => {
      cb.onchange = () => {
        const todoId = cb.getAttribute('data-sub-todo');
        const subId = cb.getAttribute('data-sub-id');
        const todo = Store.get().todos.find((x) => x.id === todoId);
        if (!todo) return;
        const nextSubs = (todo.subtasks || []).map((s) => (s.id === subId ? { ...s, done: !s.done } : s));
        Store.updateTodo(todoId, { subtasks: nextSubs });
      };
    });
  };

  return { render };
})();
