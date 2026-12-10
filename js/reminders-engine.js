/* ==========================================================================
   DAILY REMINDER & ALARM ENGINE (Time-matching, Snooze, Chime, Desktop Push)
   ========================================================================== */
window.App = window.App || {};

window.App.ReminderEngine = (() => {
  const Store = window.App.Store;
  const U = window.App.Utils;

  const firedKeys = new Set(); // `${date}_${reminderId}_${HH:MM}`
  const snoozeMap = new Map(); // reminderId -> timestamp ms
  let ticker = null;

  const showToast = (message, bgClass = 'bg-cream') => {
    const stack = document.getElementById('toastStack');
    if (!stack) return;
    const el = document.createElement('div');
    el.className = `info-toast ${bgClass}`;
    el.textContent = message;
    stack.appendChild(el);
    setTimeout(() => el.remove(), 3400);
  };

  const showAlarmCard = (reminder, timeLabel) => {
    const stack = document.getElementById('toastStack');
    if (!stack) return;
    const existing = document.getElementById(`alarm_${reminder.id}`);
    if (existing) existing.remove();

    const card = document.createElement('div');
    card.id = `alarm_${reminder.id}`;
    card.className = 'alarm-toast';
    card.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;">
        <div>
          <span class="tag-badge bg-cream">DAILY REMINDER · ${U.esc(timeLabel)}</span>
          <div style="font-family:var(--font-display);font-weight:800;font-size:16px;margin-top:6px;">
            ${U.esc(reminder.title)}
          </div>
          ${reminder.notes ? `<div style="font-size:12.5px;color:var(--ink-muted);margin-top:3px;">${U.esc(reminder.notes)}</div>` : ''}
        </div>
        <button class="nb-btn nb-btn-icon nb-btn-sm" data-dismiss aria-label="Dismiss">✕</button>
      </div>
      <div style="display:flex;gap:8px;margin-top:12px;flex-wrap:wrap;">
        <button class="nb-btn nb-btn-primary nb-btn-sm" data-done>✓ Done Today</button>
        <button class="nb-btn nb-btn-sm" data-snooze="5">Snooze 5m</button>
        <button class="nb-btn nb-btn-sm" data-snooze="15">15m</button>
      </div>
    `;

    card.querySelector('[data-dismiss]').onclick = () => card.remove();
    card.querySelector('[data-done]').onclick = () => {
      Store.toggleReminderLog(reminder.id, U.getTodayStr(), true);
      card.remove();
      showToast(`Completed: ${reminder.title}`, 'bg-green');
    };
    card.querySelectorAll('[data-snooze]').forEach((btn) => {
      btn.onclick = () => {
        const mins = Number(btn.getAttribute('data-snooze')) || 5;
        snoozeMap.set(reminder.id, Date.now() + mins * 60000);
        card.remove();
        showToast(`Snoozed "${reminder.title}" for ${mins}m`, 'bg-lavender');
      };
    });

    stack.appendChild(card);

    const { profile } = Store.get();
    if (profile.soundEnabled) U.playChime('reminder');
    if (profile.desktopNotify) {
      U.fireDesktopNotification(`DAYBLOCK Reminder (${timeLabel})`, reminder.title);
    }
  };

  const checkTick = () => {
    const state = Store.get();
    const today = U.getTodayStr();
    const nowHHMM = U.nowTimeHHMM();
    const nowMs = Date.now();
    const todayLogs = state.reminderLogs[today] || {};

    state.reminders.forEach((rem) => {
      if (!U.isReminderDueOnDate(rem, today)) return;
      if (todayLogs[rem.id]) return; // Already completed today!

      // Check snooze wakeup
      const snoozeAt = snoozeMap.get(rem.id);
      if (snoozeAt && nowMs >= snoozeAt) {
        snoozeMap.delete(rem.id);
        showAlarmCard(rem, `Snoozed · ${nowHHMM}`);
        return;
      }

      // Check scheduled HH:MM times
      (rem.times || []).forEach((t) => {
        if (t === nowHHMM) {
          const key = `${today}_${rem.id}_${t}`;
          if (!firedKeys.has(key)) {
            firedKeys.add(key);
            showAlarmCard(rem, t);
          }
        }
      });
    });
  };

  const triggerTestAlarm = () => {
    const state = Store.get();
    const sample = state.reminders[0] || {
      id: 'test_rem',
      title: 'Test Daily Reminder — Stay Consistent!',
      notes: 'Chimes + desktop alerts are working.',
    };
    showAlarmCard(sample, U.nowTimeHHMM());
  };

  const start = () => {
    if (ticker) clearInterval(ticker);
    checkTick();
    ticker = setInterval(checkTick, 10000);
  };

  return { start, showToast, triggerTestAlarm, showAlarmCard };
})();
