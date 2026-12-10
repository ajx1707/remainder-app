# DAYBLOCK — Pastel Neo-Brutalist To-Do, Daily Reminder & Productivity Suite

A zero-build, static **HTML + CSS + Vanilla JS** productivity workspace combining:
- **Day-to-Day To-Dos**: Variable daily tasks with time-blocks, priorities, subtasks, Eisenhower Matrix view, and 1-click overdue rollover.
- **Everyday Reminders & Habits**: Recurring daily/weekday/custom-day habits with scheduled alert times, snooze, Web Audio chimes, browser notifications, streaks, and a 14-day consistency heatmap.
- **Calendar & Time Travel**: Click any past date to inspect historical completions, focus minutes, and reflections—or click any future date to plan ahead.
- **Productivity Suite**: Pomodoro Focus Timer (tied to tasks), Daily Brain Dump (1-click convert lines to To-Dos), Routine Blueprints/Templates, End-of-Day Review, and JSON/CSV export.
- **Dual Real-Time Cloud Sync**:
  - **Supabase (Recommended)**: True WebSocket Realtime (`postgres_changes`) across devices.
  - **Google Sheets (Alternative)**: Apps Script Web App (`google-apps-script/Code.gs`) with 12s auto-sync polling.

## Quick Local Preview
```bash
python -m http.server 8080
```
Open `http://localhost:8080`.

## Free Hosting (Anytime Access)
Because DAYBLOCK is pure static HTML/CSS/JS with no build step:
1. **Netlify Drop**: Drag and drop this folder onto [app.netlify.com/drop](https://app.netlify.com/drop).
2. **Vercel / Cloudflare Pages / GitHub Pages**: Push this folder to a repository and deploy with root directory `.` and no build command.

## Connecting Real-Time Database
Click the **LOCAL** status pill in the top bar (or the Database icon in the left rail):
- **Option A — Supabase**: Run `supabase/schema.sql` in your Supabase SQL Editor, paste your Project URL + Anon Key, and click **Save & Connect**.
- **Option B — Google Sheets**: Open a Google Sheet → `Extensions → Apps Script`, paste `google-apps-script/Code.gs`, deploy as a Web App ("Anyone" access), and paste the `/exec` URL into `js/config.js`.
  - **Closed-tab Phone/Email Reminders**: Inside `Code.gs`, fill `NOTIFY_CONFIG` (e.g. `NTFY_TOPIC` for free iOS/Android push via `ntfy.sh`, or `NOTIFY_EMAIL`), then run `installFiveMinuteTrigger()` once in Apps Script!

## Keyboard Shortcuts
- `/` — Focus search
- `N` — New Daily To-Do
- `R` — New Everyday Reminder
- `T` — Jump to Today
- `Esc` — Close modal / mobile agenda drawer
