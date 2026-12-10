/**
 * ============================================================================
 * DAYBLOCK GOOGLE SHEETS BACKEND + BACKGROUND PUSH NOTIFICATIONS
 * ============================================================================
 * Setup (Sync):
 * 1. Create a Google Sheet and open Extensions -> Apps Script.
 * 2. Paste this entire file and Save.
 * 3. Click Deploy -> New deployment -> Web app:
 *      - Execute as: Me
 *      - Who has access: Anyone
 * 4. Copy the Web App URL (ending in /exec) into js/config.js (sheetsWebhookUrl).
 *
 * Setup (Closed-Tab Phone / Email Push Alerts):
 * 5. Set NTFY_TOPIC (recommended: free ntfy app on Android/iOS) and/or NOTIFY_EMAIL below.
 * 6. In Apps Script editor, select "installFiveMinuteTrigger" in the top bar and click Run.
 * 7. Select "testPushNotification" and click Run to verify your phone/email receives it!
 */

const SHEET_NAME = 'dayblock_items';

// ---- BACKGROUND REMINDER PUSH CONFIGURATION ----
const NOTIFY_CONFIG = {
  // Recommended: Free phone push via ntfy.sh (install ntfy app on iOS/Android & subscribe to your secret topic)
  NTFY_TOPIC: '', // e.g. 'dayblock-ajith-9482'
  // Optional: Your hosted DAYBLOCK URL (tapping the push notification opens your app)
  APP_URL: '',    // e.g. 'https://your-site.netlify.app'
  // Optional: Receive reminder emails via built-in Gmail/MailApp
  NOTIFY_EMAIL: '', // e.g. 'you@gmail.com'
  // Optional: Telegram Bot push
  TELEGRAM_BOT_TOKEN: '',
  TELEGRAM_CHAT_ID: '',
  // Timezone used for evaluating HH:MM reminder times (defaults to Script Timezone, e.g. 'Asia/Kolkata')
  TIMEZONE: 'Asia/Kolkata',
  // Workspace to monitor
  WORKSPACE_ID: 'default',
};

function getOrCreateSheet_() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  let sheet = ss.getSheetByName(SHEET_NAME);
  if (!sheet) {
    sheet = ss.insertSheet(SHEET_NAME);
    sheet.appendRow(['workspace_id', 'entity_type', 'id', 'payload', 'deleted', 'updated_at', 'summary']);
    sheet.setFrozenRows(1);
  }
  return sheet;
}

function summarizePayload_(type, payload) {
  if (!payload) return '(deleted)';
  if (type === 'todos') return `${payload.date || ''} | ${payload.completed ? '[DONE]' : '[OPEN]'} ${payload.title || ''}`;
  if (type === 'reminders') return `Everyday: ${payload.title || ''} (${(payload.times || []).join(', ')})`;
  if (type === 'reminder_logs') return `${payload.date || ''} | Habit ${payload.reminderId || ''}: ${payload.completed ? 'Done' : 'Open'}`;
  if (type === 'focus_sessions') return `${payload.date || ''} | ${payload.minutes || 0}m - ${payload.label || ''}`;
  if (type === 'daily_notes') return `${payload.date || ''} | Mood: ${payload.mood || '-'} | Win: ${payload.win || ''}`;
  return '';
}

function doGet(e) {
  const ws = (e && e.parameter && e.parameter.workspace_id) || 'default';
  const sheet = getOrCreateSheet_();
  const data = sheet.getDataRange().getValues();
  const rows = [];

  for (let i = 1; i < data.length; i++) {
    const [workspace_id, entity_type, id, payloadStr, deleted, updated_at] = data[i];
    if (String(workspace_id) !== String(ws)) continue;
    let payload = null;
    try {
      payload = payloadStr ? JSON.parse(payloadStr) : null;
    } catch (_) {}
    rows.push({
      workspace_id,
      entity_type,
      id,
      payload,
      deleted: deleted === true || deleted === 'TRUE',
      updated_at,
    });
  }

  return ContentService.createTextOutput(JSON.stringify({ ok: true, rows }))
    .setMimeType(ContentService.MimeType.JSON);
}

function doPost(e) {
  const body = JSON.parse(e.postData.contents || '{}');
  const incoming = Array.isArray(body.rows) ? body.rows : [];
  const sheet = getOrCreateSheet_();
  const values = sheet.getDataRange().getValues();

  // Build index: "workspace|type|id" -> 1-based row number
  const rowIndex = {};
  for (let i = 1; i < values.length; i++) {
    const key = `${values[i][0]}|${values[i][1]}|${values[i][2]}`;
    rowIndex[key] = i + 1;
  }

  incoming.forEach((row) => {
    const key = `${row.workspace_id}|${row.entity_type}|${row.id}`;
    const record = [
      row.workspace_id || 'default',
      row.entity_type,
      row.id,
      row.payload ? JSON.stringify(row.payload) : '',
      Boolean(row.deleted),
      row.updated_at || new Date().toISOString(),
      summarizePayload_(row.entity_type, row.payload),
    ];
    if (rowIndex[key]) {
      sheet.getRange(rowIndex[key], 1, 1, 7).setValues([record]);
    } else {
      sheet.appendRow(record);
      rowIndex[key] = sheet.getLastRow();
    }
  });

  return ContentService.createTextOutput(JSON.stringify({ ok: true, count: incoming.length }))
    .setMimeType(ContentService.MimeType.JSON);
}

// ============================================================================
// BACKGROUND REMINDER SCHEDULER (Runs via Apps Script Time-Driven Trigger)
// ============================================================================

function isReminderDueToday_(rem, todayStr, dow) {
  if (!rem || rem.active === false) return false;
  const startDate = rem.createdAt ? String(rem.createdAt).slice(0, 10) : todayStr;
  if (todayStr < startDate) return false;

  const freq = rem.frequency || 'daily';
  if (freq === 'daily') return true;
  if (freq === 'weekdays') return dow >= 1 && dow <= 5;
  if (freq === 'weekends') return dow === 0 || dow === 6;
  if (freq === 'custom') {
    return Array.isArray(rem.daysOfWeek) && rem.daysOfWeek.includes(dow);
  }
  if (freq === 'interval') {
    const n = Math.max(1, Number(rem.intervalDays) || 2);
    const d1 = new Date(`${startDate}T12:00:00Z`);
    const d2 = new Date(`${todayStr}T12:00:00Z`);
    const diffDays = Math.round((d2 - d1) / 86400000);
    return diffDays >= 0 && diffDays % n === 0;
  }
  return true;
}

function dispatchNotification_(title, body) {
  if (NOTIFY_CONFIG.NTFY_TOPIC) {
    const headers = {
      Title: title,
      Priority: 'high',
      Tags: 'bell,alarm_clock',
    };
    if (NOTIFY_CONFIG.APP_URL) {
      headers.Click = NOTIFY_CONFIG.APP_URL;
    }
    UrlFetchApp.fetch(`https://ntfy.sh/${encodeURIComponent(NOTIFY_CONFIG.NTFY_TOPIC)}`, {
      method: 'post',
      payload: body,
      headers,
      muteHttpExceptions: true,
    });
  }

  if (NOTIFY_CONFIG.NOTIFY_EMAIL) {
    const linkLine = NOTIFY_CONFIG.APP_URL ? `\n\nOpen DAYBLOCK: ${NOTIFY_CONFIG.APP_URL}` : '';
    MailApp.sendEmail(NOTIFY_CONFIG.NOTIFY_EMAIL, title, `${body}${linkLine}`);
  }

  if (NOTIFY_CONFIG.TELEGRAM_BOT_TOKEN && NOTIFY_CONFIG.TELEGRAM_CHAT_ID) {
    const url = `https://api.telegram.org/bot${NOTIFY_CONFIG.TELEGRAM_BOT_TOKEN}/sendMessage`;
    UrlFetchApp.fetch(url, {
      method: 'post',
      contentType: 'application/json',
      payload: JSON.stringify({
        chat_id: NOTIFY_CONFIG.TELEGRAM_CHAT_ID,
        text: `${title}\n${body}`,
      }),
      muteHttpExceptions: true,
    });
  }
}

function checkRemindersAndNotify() {
  const tz = NOTIFY_CONFIG.TIMEZONE || Session.getScriptTimeZone() || 'UTC';
  const now = new Date();
  const todayStr = Utilities.formatDate(now, tz, 'yyyy-MM-dd');
  const hhmm = Utilities.formatDate(now, tz, 'HH:mm');
  const dow = Number(Utilities.formatDate(now, tz, 'u')) % 7; // 0=Sun..6=Sat

  const [nowH, nowM] = hhmm.split(':').map(Number);
  const nowTotalMin = nowH * 60 + nowM;

  const sheet = getOrCreateSheet_();
  const data = sheet.getDataRange().getValues();
  const reminders = [];
  const completedToday = {};

  for (let i = 1; i < data.length; i++) {
    const [ws, type, _id, payloadStr, deleted] = data[i];
    if (String(ws) !== String(NOTIFY_CONFIG.WORKSPACE_ID)) continue;
    if (deleted === true || deleted === 'TRUE' || !payloadStr) continue;

    let payload = null;
    try {
      payload = JSON.parse(payloadStr);
    } catch (_) {
      continue;
    }
    if (!payload) continue;

    if (type === 'reminders') {
      reminders.push(payload);
    } else if (type === 'reminder_logs' && payload.date === todayStr && payload.completed) {
      completedToday[payload.reminderId] = true;
    }
  }

  const props = PropertiesService.getScriptProperties();

  // Prune sent flags from previous days
  const allProps = props.getProperties();
  Object.keys(allProps).forEach((k) => {
    if (k.startsWith('sent_') && !k.startsWith(`sent_${todayStr}_`)) {
      props.deleteProperty(k);
    }
  });

  reminders.forEach((rem) => {
    if (!isReminderDueToday_(rem, todayStr, dow)) return;
    if (completedToday[rem.id]) return; // Already checked off in DAYBLOCK today!

    (rem.times || []).forEach((t) => {
      if (!/^\d{2}:\d{2}$/.test(t)) return;
      const [h, m] = t.split(':').map(Number);
      const schedMin = h * 60 + m;
      const diff = nowTotalMin - schedMin;

      // Match within a 0..5 minute window so a 5-minute trigger never misses an alert
      if (diff >= 0 && diff <= 5) {
        const sentKey = `sent_${todayStr}_${rem.id}_${t}`;
        if (!props.getProperty(sentKey)) {
          const title = `DAYBLOCK Reminder (${t})`;
          const body = rem.notes ? `${rem.title}\n${rem.notes}` : rem.title;
          dispatchNotification_(title, body);
          props.setProperty(sentKey, '1');
        }
      }
    });
  });
}

function testPushNotification() {
  dispatchNotification_('DAYBLOCK Test Alert', 'Your Google Sheets background reminder push is working!');
}

function installFiveMinuteTrigger() {
  // Remove existing triggers for this handler to avoid duplicates
  ScriptApp.getProjectTriggers().forEach((trig) => {
    if (trig.getHandlerFunction() === 'checkRemindersAndNotify') {
      ScriptApp.deleteTrigger(trig);
    }
  });
  ScriptApp.newTrigger('checkRemindersAndNotify').timeBased().everyMinutes(5).create();
}
