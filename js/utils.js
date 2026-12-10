/* ==========================================================================
   UTILITY HELPERS: Dates, Audio Chimes, Notifications, Formatting
   ========================================================================== */
window.App = window.App || {};

window.App.Utils = (() => {
  const uid = (prefix = 'id') =>
    `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 7)}`;

  const pad2 = (n) => String(n).padStart(2, '0');

  const toDateStr = (d = new Date()) => {
    const dt = typeof d === 'string' ? parseDate(d) : d;
    return `${dt.getFullYear()}-${pad2(dt.getMonth() + 1)}-${pad2(dt.getDate())}`;
  };

  const parseDate = (dateStr) => {
    if (!dateStr) return new Date();
    const [y, m, day] = dateStr.split('-').map(Number);
    return new Date(y, (m || 1) - 1, day || 1, 12, 0, 0);
  };

  const addDays = (dateStr, delta) => {
    const dt = parseDate(dateStr);
    dt.setDate(dt.getDate() + delta);
    return toDateStr(dt);
  };

  const getTodayStr = () => toDateStr(new Date());

  const formatHumanDate = (dateStr) => {
    const dt = parseDate(dateStr);
    return dt.toLocaleDateString(undefined, {
      weekday: 'long',
      month: 'short',
      day: 'numeric',
      year: 'numeric',
    });
  };

  const formatShortDate = (dateStr) => {
    const dt = parseDate(dateStr);
    return dt.toLocaleDateString(undefined, { month: 'short', day: 'numeric' });
  };

  const nowTimeHHMM = () => {
    const d = new Date();
    return `${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
  };

  const getGreeting = () => {
    const hr = new Date().getHours();
    if (hr < 12) return 'Good morning';
    if (hr < 17) return 'Good afternoon';
    return 'Good evening';
  };

  const esc = (str) =>
    String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');

  const getColorClass = (color) => {
    const map = {
      yellow: 'bg-yellow',
      green: 'bg-green',
      pink: 'bg-pink',
      lavender: 'bg-lavender',
      blue: 'bg-blue',
      mint: 'bg-mint',
      peach: 'bg-peach',
      cream: 'bg-cream',
    };
    return map[color] || 'bg-cream';
  };

  const CATEGORY_COLORS = {
    Work: 'lavender',
    Health: 'mint',
    Personal: 'yellow',
    Study: 'blue',
    Errands: 'peach',
    Habit: 'green',
  };

  const categoryColor = (cat) => CATEGORY_COLORS[cat] || 'cream';

  /**
   * Check whether a daily reminder is scheduled on a given YYYY-MM-DD date.
   * frequency: 'daily' | 'weekdays' | 'weekends' | 'custom' | 'interval'
   */
  const isReminderDueOnDate = (reminder, dateStr) => {
    if (!reminder || reminder.active === false) return false;
    const dt = parseDate(dateStr);
    const dow = dt.getDay(); // 0=Sun..6=Sat
    const startDate = reminder.createdAt ? reminder.createdAt.slice(0, 10) : dateStr;
    if (dateStr < startDate) return false;

    const freq = reminder.frequency || 'daily';
    if (freq === 'daily') return true;
    if (freq === 'weekdays') return dow >= 1 && dow <= 5;
    if (freq === 'weekends') return dow === 0 || dow === 6;
    if (freq === 'custom') {
      const days = Array.isArray(reminder.daysOfWeek) ? reminder.daysOfWeek : [];
      return days.includes(dow);
    }
    if (freq === 'interval') {
      const n = Math.max(1, Number(reminder.intervalDays) || 2);
      const diff = Math.round((parseDate(dateStr) - parseDate(startDate)) / 86400000);
      return diff >= 0 && diff % n === 0;
    }
    return true;
  };

  /**
   * Compute current and best streak for a recurring reminder up to today.
   */
  const computeReminderStreak = (reminder, logsByDate) => {
    const today = getTodayStr();
    let current = 0;
    let best = 0;
    let running = 0;

    // Scan last 90 days forward for best streak
    for (let i = 89; i >= 0; i--) {
      const d = addDays(today, -i);
      if (!isReminderDueOnDate(reminder, d)) continue;
      const done = Boolean(logsByDate?.[d]?.[reminder.id]);
      if (done) {
        running++;
        if (running > best) best = running;
      } else {
        // Don't reset current yet if d === today and not yet done today
        if (d !== today) running = 0;
      }
    }

    // Current streak backwards from today (if today isn't checked yet, start from yesterday)
    let checkDate = today;
    if (!logsByDate?.[today]?.[reminder.id]) {
      checkDate = addDays(today, -1);
    }
    for (let i = 0; i < 90; i++) {
      const d = addDays(checkDate, -i);
      if (!isReminderDueOnDate(reminder, d)) continue;
      if (logsByDate?.[d]?.[reminder.id]) {
        current++;
      } else {
        break;
      }
    }
    return { current, best: Math.max(best, current) };
  };

  /**
   * Play a gentle retro Neo-Brutalist chime using Web Audio API (no external mp3 needed).
   */
  const playChime = (type = 'reminder') => {
    try {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (!AudioCtx) return;
      const ctx = new AudioCtx();
      const notes =
        type === 'done'
          ? [523.25, 659.25, 783.99]
          : type === 'focus'
          ? [440, 554.37, 659.25, 880]
          : [587.33, 783.99, 587.33, 987.77];
      notes.forEach((freq, idx) => {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = 'triangle';
        osc.frequency.value = freq;
        const t = ctx.currentTime + idx * 0.11;
        gain.gain.setValueAtTime(0.001, t);
        gain.gain.exponentialRampToValueAtTime(0.14, t + 0.02);
        gain.gain.exponentialRampToValueAtTime(0.001, t + 0.22);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(t);
        osc.stop(t + 0.24);
      });
    } catch (_) {
      // AudioContext may be blocked before user gesture
    }
  };

  const requestDesktopNotifications = async () => {
    if (!('Notification' in window)) return 'unsupported';
    if (Notification.permission === 'granted') return 'granted';
    if (Notification.permission === 'denied') return 'denied';
    return await Notification.requestPermission();
  };

  const fireDesktopNotification = (title, body) => {
    if ('Notification' in window && Notification.permission === 'granted') {
      try {
        new Notification(title, { body, tag: `dayblock_${Date.now()}` });
      } catch (_) {}
    }
  };

  const downloadFile = (filename, content, mime = 'application/json') => {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  };

  const formatDurationMin = (mins) => {
    const m = Math.round(mins || 0);
    if (m < 60) return `${m}m`;
    const h = Math.floor(m / 60);
    const rem = m % 60;
    return rem ? `${h}h ${rem}m` : `${h}h`;
  };

  return {
    uid,
    pad2,
    toDateStr,
    parseDate,
    addDays,
    getTodayStr,
    formatHumanDate,
    formatShortDate,
    nowTimeHHMM,
    getGreeting,
    esc,
    getColorClass,
    categoryColor,
    isReminderDueOnDate,
    computeReminderStreak,
    playChime,
    requestDesktopNotifications,
    fireDesktopNotification,
    downloadFile,
    formatDurationMin,
  };
})();
