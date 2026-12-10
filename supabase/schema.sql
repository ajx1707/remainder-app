-- ============================================================================
-- DAYBLOCK SUPABASE SCHEMA (True WebSocket Real-Time Sync)
-- Run this once in your Supabase SQL Editor.
-- ============================================================================

create table if not exists public.dayblock_items (
  workspace_id text not null default 'default',
  entity_type  text not null, -- 'todos' | 'reminders' | 'reminder_logs' | 'focus_sessions' | 'daily_notes'
  id           text not null,
  payload      jsonb,
  deleted      boolean not null default false,
  updated_at   timestamptz not null default now(),
  primary key (workspace_id, entity_type, id)
);

-- Enable Row Level Security (open to workspace key; tighten with Supabase Auth if multi-user)
alter table public.dayblock_items enable row level security;

create policy "Allow anon workspace access"
  on public.dayblock_items
  for all
  using (true)
  with check (true);

-- Enable PostgreSQL Realtime publications for live cross-device sync
alter publication supabase_realtime add table public.dayblock_items;
