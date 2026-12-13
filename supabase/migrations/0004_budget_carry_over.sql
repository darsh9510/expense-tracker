-- v1.4 spec 14.2: a budget can carry what's left into next month. 1 = on, 0 = off.
-- Run once in Supabase's SQL Editor, like 0003. Existing budgets start with carry-over off.
alter table public.budgets add column carry_over integer not null default 0;
